"""
TB371FC One UI 9.0 Bug Report Discord Bot (Always-On Server)
- Keeps initial Webhook reports in the inbox and moves confirmed user follow-ups to their existing ticket
- Creates per-ticket channels under a configured Discord Category with persistent [Close Ticket] / [Reopen] buttons
- Syncs developer replies (text + attached images) directly to GitHub bug_replies.json via GitHub Contents API
- Sends instant 1-2s push notifications to the user's tablet via Firebase Cloud Messaging (FCM HTTP v1)
"""
import asyncio
import base64
import datetime
import hashlib
import hmac
import io
import json
import logging
import os
import re
import tempfile
import time
from pathlib import Path
from typing import Optional

import aiohttp
from aiohttp import web
import discord
from discord.ext import commands
import ai_ticket_records
import diag_request

try:
    from google.oauth2 import service_account
    from google.auth.transport.requests import Request as GoogleAuthRequest
except ImportError:
    service_account = None
    GoogleAuthRequest = None

logging.basicConfig(level=logging.INFO, format="[%(asctime)s] %(levelname)s %(name)s: %(message)s")
log = logging.getLogger("TB371FCBugBot")

BASE_DIR = Path(__file__).resolve().parent
CONFIG_PATH = BASE_DIR / "config.json"
STATE_PATH = BASE_DIR / "tickets_state.json"
REPLIES_CACHE_PATH = BASE_DIR / "bug_replies.json"
AI_RECORDS_DIR = BASE_DIR / "ai-ticket-records"
AI_RECORDS_POLL_SECONDS = 20

TICKET_ID_RE = re.compile(r"#(\d{6}-[A-Z0-9]{4})")
FCM_TOKEN_RE = re.compile(r"fcm:([A-Za-z0-9_\-:]+)")
CAT_RE = re.compile(r"`([^`#]+)`\s*\(`#\d{6}-[A-Z0-9]{4}`\)")
AUTHOR_RE = re.compile(r"\*\*작성자:\*\*\s*(.+)")
VER_RE = re.compile(r"\*\*버전:\*\*\s*(.+)")
BODY_RE = re.compile(r"```\n?(.*?)\n?```", re.DOTALL)

USER_FOLLOWUP_HEADER = "**[TB371FC 추가 답변 / 재문의]**"


CODEX_REPLY_TTL_MINUTES = 10
_CODEX_REPLY_NONCE = re.compile(r"c1([0-9a-f]{7})([0-9a-f]{5})([A-Za-z0-9_-]{11})")
MAX_CATEGORY_CHANNELS = 50


def _overflow_category_index(name: str, base_name: str) -> Optional[int]:
    if not isinstance(name, str) or not isinstance(base_name, str) or not base_name:
        return None
    m = re.fullmatch(re.escape(base_name) + r" ([2-9]|[1-9][0-9]+)", name)
    return int(m.group(1)) if m else None


def verified_codex_reply_minute(nonce, bot_token, guild_id, channel_id, content, now_minute):
    """Authenticate an explicitly approved message without changing its visible text."""
    if not isinstance(nonce, str) or not bot_token or not content or not content.strip():
        return None
    m = _CODEX_REPLY_NONCE.fullmatch(nonce)
    if not m:
        return None
    stamp, salt, tag = m.groups()
    sent_minute = int(stamp, 16)
    if not -1 <= now_minute - sent_minute <= CODEX_REPLY_TTL_MINUTES:
        return None
    text = content.replace("\r\n", "\n").replace("\r", "\n")
    payload = f"tb371fc-codex-reply-v1\n{guild_id}\n{channel_id}\n{stamp}{salt}\n{text}"
    digest = hmac.new(bot_token.encode("utf-8"), payload.encode("utf-8"), hashlib.sha256).digest()
    expected_tag = base64.urlsafe_b64encode(digest[:8]).decode("ascii").rstrip("=")
    return sent_minute if hmac.compare_digest(expected_tag, tag) else None


def load_json(path: Path, default):
    if not path.is_file():
        return default
    return json.loads(path.read_text(encoding="utf-8"))


def save_json(path: Path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")


def kst_now_str() -> str:
    kst = datetime.timezone(datetime.timedelta(hours=9))
    return datetime.datetime.now(kst).strftime("%Y-%m-%d %H:%M:%S")


class GitHubRepliesSync:
    """Updates bug_replies.json on GitHub via REST Contents API (no local git required)."""

    def __init__(self, owner: str, repo: str, token: str, branch: str = "main", path: str = "bug_replies.json"):
        self.owner = owner
        self.repo = repo
        self.token = token if owner and repo else ""
        self.branch = branch
        self.path = path
        self._lock = asyncio.Lock()

    @property
    def api_url(self) -> str:
        return f"https://api.github.com/repos/{self.owner}/{self.repo}/contents/{self.path}"

    def load_local_doc(self) -> dict:
        doc = load_json(REPLIES_CACHE_PATH, None)
        if isinstance(doc, dict) and isinstance(doc.get("replies"), dict):
            return doc
        return {"updated_at": kst_now_str(), "replies": {}}

    async def bootstrap_local_cache(self):
        if REPLIES_CACHE_PATH.is_file() or not (self.owner and self.repo):
            return
        url = self.api_url if self.token else f"https://raw.githubusercontent.com/{self.owner}/{self.repo}/{self.branch}/{self.path}"
        headers = {"User-Agent": "TB371FC-BugBot/1.0"}
        if self.token:
            headers["Authorization"] = f"Bearer {self.token}"
            headers["Accept"] = "application/vnd.github.raw+json"
        try:
            async with aiohttp.ClientSession(headers=headers, timeout=aiohttp.ClientTimeout(total=10)) as session:
                async with session.get(url) as resp:
                    if resp.status == 200:
                        doc = json.loads(await resp.text())
                        if isinstance(doc, dict) and isinstance(doc.get("replies"), dict):
                            save_json(REPLIES_CACHE_PATH, doc)
                            log.info("Bootstrapped local %s (%d tickets)", REPLIES_CACHE_PATH.name, len(doc["replies"]))
                            return
        except Exception as exc:
            log.warning("Bootstrap bug_replies.json skipped: %s", exc)
        save_json(REPLIES_CACHE_PATH, {"updated_at": kst_now_str(), "replies": {}})

    async def update_ticket(
        self,
        ticket_id: str,
        reply_text: Optional[str] = None,
        image_url: Optional[str] = None,
        status: str = "답변 완료",
    ) -> bool:
        async with self._lock:
            sha = None
            doc = self.load_local_doc()
            headers = {
                "Accept": "application/vnd.github+json",
                "User-Agent": "TB371FC-BugBot/1.0",
            }
            if self.token:
                headers["Authorization"] = f"Bearer {self.token}"

            async with aiohttp.ClientSession(headers=headers, timeout=aiohttp.ClientTimeout(total=15)) as session:
                if self.token:
                    async with session.get(self.api_url, params={"ref": self.branch}) as resp:
                        if resp.status == 200:
                            data = await resp.json()
                            sha = data.get("sha")
                            raw = base64.b64decode(data["content"]).decode("utf-8")
                            doc = json.loads(raw)
                        elif resp.status != 404:
                            txt = await resp.text()
                            log.warning("GitHub GET failed (%s), using local cache: %s", resp.status, txt[:200])

                replies = doc.setdefault("replies", {})
                entry = replies.get(ticket_id, {})
                history = entry.get("history", [])
                if not history and entry.get("reply"):
                    history.append({
                        "reply": entry.get("reply", ""),
                        "replied_at": entry.get("replied_at", ""),
                        "status": entry.get("status", "답변 완료"),
                        "image_url": entry.get("image_url", ""),
                    })

                now = kst_now_str()
                if (reply_text and reply_text.strip()) or (image_url and image_url.strip()):
                    item = {
                        "reply": (reply_text or "").strip(),
                        "replied_at": now,
                        "status": status,
                        "image_url": (image_url or "").strip(),
                    }
                    history.append(item)
                    entry["reply"] = item["reply"] or "(사진 첨부)"
                    entry["image_url"] = item["image_url"]
                    entry["replied_at"] = now
                else:
                    entry.setdefault("reply", "")
                    entry["replied_at"] = now

                entry["status"] = status
                entry["history"] = history
                replies[ticket_id] = entry
                doc["updated_at"] = now
                save_json(REPLIES_CACHE_PATH, doc)
                log.info("Saved #%s (%s) to local %s", ticket_id, status, REPLIES_CACHE_PATH.name)

                if not self.token:
                    return True

                encoded = base64.b64encode(
                    json.dumps(doc, ensure_ascii=False, indent=2).encode("utf-8")
                ).decode("ascii")

                payload = {
                    "message": f"Bug reply #{ticket_id} ({status})",
                    "content": encoded,
                    "branch": self.branch,
                }
                if sha:
                    payload["sha"] = sha

                async with session.put(self.api_url, json=payload) as put_resp:
                    if 200 <= put_resp.status < 300:
                        log.info("Synced #%s (%s) to GitHub bug_replies.json", ticket_id, status)
                        return True
                    txt = await put_resp.text()
                    log.error("GitHub PUT failed (%s): %s", put_resp.status, txt[:300])
                    return True  # Local HTTP API still has the update!


class FcmSender:
    """Sends instant push notifications via Firebase Cloud Messaging HTTP v1 API."""

    def __init__(self, project_id: str, service_account_file: str, topics: Optional[dict[str, str]] = None):
        self.project_id = project_id.strip()
        self.topics = topics if isinstance(topics, dict) else {}
        self.sa_path = Path(service_account_file) if service_account_file else None
        self._creds = None
        if self.project_id and self.sa_path and self.sa_path.is_file() and service_account is not None:
            self._creds = service_account.Credentials.from_service_account_file(
                str(self.sa_path),
                scopes=["https://www.googleapis.com/auth/firebase.messaging"],
            )
            log.info("FCM HTTP v1 initialized for project=%s", self.project_id)
        else:
            log.warning("FCM disabled (configure firebase_project_id & firebase_service_account_json to enable)")

    def _get_access_token(self) -> Optional[str]:
        if not self._creds:
            return None
        if not self._creds.valid or self._creds.expired:
            self._creds.refresh(GoogleAuthRequest())
        return self._creds.token

    async def send(
        self,
        fcm_token: str,
        ticket_id: str,
        title: str,
        body: str,
        closed: bool = False,
        image_url: str = "",
    ) -> bool:
        return await self._send_data(
            {"token": fcm_token},
            {
                "ticket_id": ticket_id,
                "title": title,
                "body": body[:1500],
                "image_url": (image_url or "")[:500],
                "replied_at": kst_now_str(),
                "status": "closed" if closed else "replied",
                "closed": "true" if closed else "false",
            },
            f"ticket #{ticket_id}",
        )

    async def send_ota(self, fcm_token: str, track: str) -> bool:
        if track not in {"official", "test"}:
            raise ValueError("OTA track must be official or test")
        return await self._send_data(
            {"token": fcm_token}, {"type": "ota_update", "track": track}, f"OTA {track}"
        )

    async def send_ota_topic(self, track: str) -> bool:
        if track not in {"official", "test"}:
            raise ValueError("OTA track must be official or test")
        topic = self.topics.get(track)
        if not isinstance(topic, str) or not topic.strip():
            return False
        return await self._send_data(
            {"topic": topic.strip()},
            {"type": "ota_update", "track": track},
            f"OTA topic {track}",
        )

    async def _send_data(self, target: dict, data: dict, description: str) -> bool:
        if not (target.get("token") or target.get("topic")) or not self._creds:
            log.warning("FCM skipped for %s: target or credentials unavailable", description)
            return False
        started = asyncio.get_running_loop().time()
        try:
            access_token = await asyncio.wait_for(asyncio.to_thread(self._get_access_token), timeout=12)
            if not access_token:
                return False
            url = f"https://fcm.googleapis.com/v1/projects/{self.project_id}/messages:send"
            payload = {"message": {**target, "android": {"priority": "HIGH"}, "data": data}}
            headers = {"Authorization": f"Bearer {access_token}", "Content-Type": "application/json"}
            async with aiohttp.ClientSession(headers=headers, timeout=aiohttp.ClientTimeout(total=12)) as session:
                async with session.post(url, json=payload) as resp:
                    elapsed = asyncio.get_running_loop().time() - started
                    if 200 <= resp.status < 300:
                        log.info("FCM accepted %s in %.2fs", description, elapsed)
                        return True
                    error_code = ""
                    try:
                        error = (await resp.json()).get("error", {})
                        error_code = error.get("status", "")
                        for detail in error.get("details", []):
                            if detail.get("errorCode"):
                                error_code = detail["errorCode"]
                                break
                    except (ValueError, aiohttp.ClientError):
                        pass
                    log.warning("FCM rejected %s in %.2fs: HTTP %s %s",
                                description, elapsed, resp.status, error_code)
                    return False
        except Exception as exc:
            log.warning("FCM failed for %s: %s", description, type(exc).__name__)
            return False


class TicketTransitionError(RuntimeError):
    """A safe explanation for an incomplete ticket state change."""


class TicketControlView(discord.ui.View):
    """Persistent [Close Ticket] / [Reopen Ticket] buttons pinned in each ticket channel."""

    def __init__(self, bot_ref: "BugReportBot"):
        super().__init__(timeout=None)
        self.bot_ref = bot_ref

    async def change_status(self, interaction: discord.Interaction, *, closed: bool):
        await interaction.response.defer(ephemeral=True, thinking=True)
        channel = interaction.channel
        ticket_id = self.bot_ref.find_ticket_id_by_channel(channel.id) if isinstance(channel, discord.TextChannel) else None
        if not ticket_id:
            await interaction.followup.send("이 채널에 연결된 티켓 정보를 찾을 수 없습니다.", ephemeral=True)
            return
        try:
            changed = await self.bot_ref.set_ticket_closed(channel, ticket_id, closed=closed)
        except TicketTransitionError as exc:
            await interaction.followup.send(str(exc), ephemeral=True)
            return
        if not changed:
            await interaction.followup.send("이미 요청한 상태입니다.", ephemeral=True)
            return
        action = "종료했습니다." if closed else "다시 열었습니다."
        await interaction.followup.send(
            f"티켓 `#{ticket_id}`를 {action} 디스코드 카테고리와 앱 상태를 반영했습니다.",
            ephemeral=True,
        )

    @discord.ui.button(label="🔒 티켓 접기 (종료)", style=discord.ButtonStyle.danger, custom_id="tb371fc:close_ticket")
    async def close_ticket(self, interaction: discord.Interaction, button: discord.ui.Button):
        await self.change_status(interaction, closed=True)

    @discord.ui.button(label="🔓 다시 열기", style=discord.ButtonStyle.secondary, custom_id="tb371fc:reopen_ticket")
    async def reopen_ticket(self, interaction: discord.Interaction, button: discord.ui.Button):
        await self.change_status(interaction, closed=False)


class BugReportBot(commands.Bot):
    def __init__(self, cfg: dict):
        intents = discord.Intents.default()
        intents.message_content = True
        intents.guilds = True
        super().__init__(command_prefix="!", intents=intents)
        self.cfg = cfg
        self.state = load_json(STATE_PATH, {"tickets": {}})
        self._ticket_locks: dict[int, asyncio.Lock] = {}
        self.gh = GitHubRepliesSync(
            owner=cfg.get("github_owner") or "",
            repo=cfg.get("github_repo") or "",
            token=cfg.get("github_token", ""),
            branch=cfg.get("github_branch", "main"),
        )
        self.fcm = FcmSender(
            project_id=cfg.get("firebase_project_id", ""),
            service_account_file=cfg.get("firebase_service_account_json", ""),
            topics=cfg.get("firebase_ota_topics"),
        )

        self.http_runner = None
        self._ai_records_task: Optional[asyncio.Task] = None

    async def setup_hook(self):
        self.add_view(TicketControlView(self))
        await self.gh.bootstrap_local_cache()
        await self.start_http_server()
        self._ai_records_task = asyncio.create_task(self._ai_records_loop())

    async def close(self):
        task = getattr(self, "_ai_records_task", None)
        if task is not None and not task.done():
            task.cancel()
            try:
                await task
            except asyncio.CancelledError:
                pass
        await super().close()

    async def start_http_server(self):
        port = int(os.environ.get("SERVER_PORT") or self.cfg.get("api_port") or 0)
        bind_host = self.cfg.get("api_bind_host") or "127.0.0.1"
        app = web.Application()

        async def handle_replies(_request):
            doc = self.gh.load_local_doc()
            return web.json_response(doc, headers={"Cache-Control": "no-store"})

        async def handle_health(_request):
            return web.json_response({"ok": True, "updated_at": self.gh.load_local_doc().get("updated_at", "")})

        app.router.add_get("/bug_replies.json", handle_replies)
        app.router.add_get("/api/replies", handle_replies)
        app.router.add_get("/health", handle_health)

        if self.cfg.get("report_relay_enabled") is True:
            import sqlite3
            try:
                from report_relay import PrivateAccessLogger, edge_credential, register
                from report_relay_discord import submitter
                register(app, submitter(self, TicketControlView), BASE_DIR / "report_relay.sqlite3",
                         edge_secret=edge_credential(BASE_DIR / ".tb371fc-report-edge",
                                                     os.environ.get("TB371FC_REPORT_EDGE_SECRET", "")))
                runner = web.AppRunner(app, access_log_class=PrivateAccessLogger)
            except (ImportError, ValueError, OSError, sqlite3.Error, SyntaxError, TypeError, AttributeError):
                log.error("Bug report intake disabled: optional module, credentials, or journal misconfigured")
                runner = web.AppRunner(app)
        else:
            runner = web.AppRunner(app)

        self.http_runner = runner
        await self.http_runner.setup()
        site = web.TCPSite(self.http_runner, bind_host, port)
        await site.start()
        log.info("Direct BugReply HTTP server ready")

    def save_state(self):
        # Keep ticket routing and accepted reply IDs intact on an interrupted write.
        tmp_path = None
        try:
            with tempfile.NamedTemporaryFile(
                mode="w", encoding="utf-8", dir=STATE_PATH.parent,
                prefix=".tickets-state-", delete=False,
            ) as tmp:
                tmp_path = Path(tmp.name)
                json.dump(self.state, tmp, ensure_ascii=False, indent=2)
                tmp.flush()
                os.fsync(tmp.fileno())
            os.replace(tmp_path, STATE_PATH)
            tmp_path = None
        finally:
            if tmp_path is not None:
                tmp_path.unlink(missing_ok=True)

    def find_ticket_id_by_channel(self, channel_id: int) -> Optional[str]:
        for tid, info in self.state.get("tickets", {}).items():
            if info.get("channel_id") == channel_id:
                return tid
        return None

    async def on_ready(self):
        log.info("Logged in as %s (id=%s)", self.user, self.user.id)

    async def handle_codex_reply(self, message: discord.Message):
        # Other bots, ordinary bot posts, internal notes, and closed tickets stay excluded.
        if self.user is None or message.author.id != self.user.id or not message.author.bot:
            return
        if getattr(message, "webhook_id", None) is not None or message.attachments:
            return
        configured_guild = self.cfg.get("codex_reply_guild_id")
        if isinstance(configured_guild, bool):
            return
        try:
            allowed_guild_id = int(configured_guild)
        except (TypeError, ValueError, OverflowError):
            return
        if allowed_guild_id <= 0 or message.guild is None or message.guild.id != allowed_guild_id:
            return
        active_category_id = int(self.cfg.get("ticket_category_id") or 0)
        if not active_category_id or getattr(message.channel, "category_id", None) != active_category_id:
            return
        ticket_id = self.find_ticket_id_by_channel(message.channel.id)
        if not ticket_id or self.state.get("tickets", {}).get(ticket_id, {}).get("status") != "open":
            return
        if not message.content or message.content.lstrip().startswith("//"):
            return

        now_minute = int(time.time()) // 60
        nonce = getattr(message, "nonce", None)
        sent_minute = verified_codex_reply_minute(
            nonce, self.cfg.get("discord_bot_token", ""), message.guild.id,
            message.channel.id, message.content, now_minute,
        )
        if sent_minute is None:
            return

        # Claim before awaiting any send or save to prevent replay and concurrent duplicates.
        previous = self.state.get("codex_reply_nonces", {})
        if nonce in previous:
            return
        seen = {
            key: minute for key, minute in previous.items()
            if isinstance(minute, int) and minute >= now_minute - CODEX_REPLY_TTL_MINUTES
        }
        seen[nonce] = sent_minute
        self.state["codex_reply_nonces"] = seen
        try:
            self.save_state()
        except OSError:
            self.state["codex_reply_nonces"] = previous
            log.exception("Could not claim Codex reply for #%s; not forwarding", ticket_id)
            return
        await self.handle_developer_reply(message, ticket_id, indicate_push=True)

    async def on_message(self, message: discord.Message):
        # Only signed and explicitly approved Codex replies can use our own account here.
        if self.user is not None and message.author.id == self.user.id:
            await self.handle_codex_reply(message)
            return

        inbox_id = int(self.cfg.get("inbox_channel_id", 0))

        # 1. Incoming webhook report/follow-up in the Inbox channel
        if message.channel.id == inbox_id and (message.webhook_id is not None or "[TB371FC" in message.content):
            await self.handle_inbox_message(message)
            return

        # 2. Developer reply inside an active ticket channel
        ticket_id = self.find_ticket_id_by_channel(message.channel.id)
        if ticket_id and not message.author.bot:
            ai_ticket_records.mark_admin_if_applicable(self, message, ticket_id)
            # Lines starting with "//" are treated as internal notes (not sent to user)
            if message.content.startswith("//"):
                return
            # Keep near-misses local too. A malformed command must not become a reply.
            if message.content.lstrip().lower().startswith("!diag"):
                await self.handle_diag_command(message, ticket_id)
                return
            await self.handle_developer_reply(message, ticket_id)
            return

        await self.process_commands(message)

    async def handle_inbox_message(self, message: discord.Message):
        content = message.content or ""
        first_line = content.split("\n", 1)[0]
        is_followup = first_line.startswith(USER_FOLLOWUP_HEADER + " ")
        m_id = TICKET_ID_RE.search(first_line if is_followup else content)
        if not m_id:
            return
        ticket_id = m_id.group(1)
        fcm_m = FCM_TOKEN_RE.search(message.content or "")
        fcm_token = fcm_m.group(1) if fcm_m else ""
        cat_m = CAT_RE.search(message.content or "")
        category = cat_m.group(1) if cat_m else "일반/기타"
        author_m = AUTHOR_RE.search(message.content or "")
        author = author_m.group(1).strip() if author_m else "익명"
        ver_m = VER_RE.search(message.content or "")
        version = ver_m.group(1).strip() if ver_m else ""
        body_m = BODY_RE.search(message.content or "")
        body = body_m.group(1).strip() if body_m else "(내용 없음)"

        tickets = self.state.setdefault("tickets", {})
        info = tickets.get(ticket_id)

        guild = message.guild
        channel: Optional[discord.TextChannel] = None
        if info and info.get("channel_id"):
            ch = guild.get_channel(info["channel_id"])
            if is_followup and not isinstance(ch, discord.TextChannel):
                try:
                    ch = await asyncio.wait_for(guild.fetch_channel(info["channel_id"]), timeout=8)
                except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
                    log.warning("Cannot find the ticket for follow-up #%s: %s",
                                ticket_id, type(exc).__name__)
            if isinstance(ch, discord.TextChannel) and ch.id == info["channel_id"]:
                channel = ch

        if is_followup and channel is None:
            log.warning("Keeping follow-up #%s in inbox: no existing ticket channel", ticket_id)
            return

        # Download attachments from inbox message so they can be mirrored into the ticket channel
        files_to_send = []
        for att in message.attachments:
            try:
                raw = await att.read()
                files_to_send.append(discord.File(io.BytesIO(raw), filename=att.filename))
            except Exception as e:
                log.warning("Failed to mirror attachment %s: %s", att.filename, e)

        if channel is None:
            cat_id = int(self.cfg.get("ticket_category_id", 0))
            cat_obj = guild.get_channel(cat_id) if cat_id else None
            ch_name = f"ticket-{ticket_id.lower()}"
            channel = await guild.create_text_channel(
                name=ch_name,
                category=cat_obj if isinstance(cat_obj, discord.CategoryChannel) else None,
                topic=f"TB371FC Ticket #{ticket_id} | {category} | {author} | {version}",
            )
            tickets[ticket_id] = {
                "channel_id": channel.id,
                "fcm_token": fcm_token,
                "category": category,
                "author": author,
                "status": "open",
            }
            self.save_state()

            embed = discord.Embed(
                title=f"🎫 새 문의 #{ticket_id} ({category})",
                description=body[:4000],
                color=discord.Color.blue(),
            )
            embed.add_field(name="작성자", value=author, inline=True)
            if version:
                embed.add_field(name="버전", value=version[:100], inline=True)
            embed.add_field(name="FCM 푸시", value="연결됨 ✅" if fcm_token else "미등록 (주기 확인)", inline=True)
            embed.set_footer(text="이 채널에 메시지를 입력하면 유저 기기로 즉시 답장이 전송됩니다. ('//'로 시작하면 내부 메모)")

            pinned = await channel.send(embed=embed, view=TicketControlView(self), files=files_to_send)
            try:
                await pinned.pin()
            except Exception:
                pass
            log.info("Created ticket channel #%s for ticket %s", channel.name, ticket_id)
        else:
            if fcm_token:
                info["fcm_token"] = fcm_token
                self.save_state()
            embed = discord.Embed(
                title=f"💬 유저 추가 메시지 (#{ticket_id})",
                description=body[:4000],
                color=discord.Color.teal(),
            )
            sent = await channel.send(embed=embed, files=files_to_send)
            log.info("Forwarded follow-up for #%s into #%s", ticket_id, channel.name)
            if is_followup:
                await self.remove_forwarded_inbox_copy(message, sent, channel, ticket_id, body_m, files_to_send)

    async def remove_forwarded_inbox_copy(self, source, sent, channel, ticket_id, body_match, files_to_send):
        # Only the app's explicit webhook follow-up type can be cleaned up; never erase
        # an initial report, an operator post, or a reply that was only partially copied.
        if (source.webhook_id is None
                or source.channel.id != int(self.cfg.get("inbox_channel_id") or 0)
                or source.channel.id == channel.id):
            return
        payload_ok = (body_match is not None and len(body_match.group(1).strip()) <= 4000)
        copied_count = len(source.attachments)
        if (not payload_ok or sent is None or not getattr(sent, "id", None)
                or getattr(getattr(sent, "channel", None), "id", None) != channel.id
                or len(files_to_send) != copied_count
                or len(getattr(sent, "attachments", ())) != copied_count):
            log.warning("Keeping follow-up #%s in inbox: complete ticket copy not confirmed", ticket_id)
            return
        try:
            await source.delete()
        except discord.NotFound:
            # A concurrent moderator may already have removed the copied message.
            return
        except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
            log.warning("Could not remove forwarded inbox copy #%s: %s",
                        ticket_id, type(exc).__name__)
        else:
            log.info("Removed the forwarded inbox copy for #%s", ticket_id)

    def _ticket_lock(self, channel_id: int) -> asyncio.Lock:
        return self._ticket_locks.setdefault(channel_id, asyncio.Lock())

    def _admin_user_ids(self) -> set[int]:
        cfg = getattr(self, "cfg", None) or {}
        return ai_ticket_records.parse_admin_user_ids(cfg.get("admin_user_ids"))

    def _is_admin_author(self, message) -> bool:
        return ai_ticket_records.is_admin_message(message, self._admin_user_ids())

    async def _channel_has_admin_message(self, channel, ticket_id: str, own_replies=None) -> Optional[bool]:
        info = self.state.get("tickets", {}).get(ticket_id, {})
        if info.get("admin_replied"):
            return True

        async def _scan_history() -> bool:
            async for hist_msg in channel.history(limit=100):
                if (own_replies is not None and self.user is not None
                        and getattr(hist_msg.author, "id", None) == self.user.id
                        and not getattr(hist_msg, "webhook_id", None)):
                    body = (getattr(hist_msg, "content", None) or "").strip()
                    if body:
                        own_replies.add(body)
                if self._is_admin_author(hist_msg):
                    return True
            return False

        try:
            found = await asyncio.wait_for(_scan_history(), timeout=10)
        except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
            log.warning("Could not verify ticket channel history for #%s: %s", ticket_id, type(exc).__name__)
            return None

        if found:
            info["admin_replied"] = True
            try:
                self.save_state()
            except OSError as exc:
                log.warning("Could not save admin_replied state for #%s: %s", ticket_id, exc)
            return True
        return False

    async def _ai_records_loop(self):
        await self.wait_until_ready()
        interval = float((getattr(self, "cfg", None) or {}).get("ai_records_poll_seconds") or AI_RECORDS_POLL_SECONDS)
        if interval < 1:
            interval = float(AI_RECORDS_POLL_SECONDS)
        while not self.is_closed():
            try:
                await self.poll_ai_ticket_records()
            except asyncio.CancelledError:
                raise
            except Exception:
                log.exception("AI ticket records polling cycle failed")
            await asyncio.sleep(interval)

    async def poll_ai_ticket_records(self):
        if not AI_RECORDS_DIR.is_dir():
            return
        for path in sorted(AI_RECORDS_DIR.glob("*.txt")):
            record = ai_ticket_records.parse_record_file(path)
            if record is None or not record.entries:
                continue

            info = self.state.get("tickets", {}).get(record.ticket_id)
            if not isinstance(info, dict) or info.get("status") != "open" or info.get("status_sync_pending"):
                continue

            channel_id = info.get("channel_id")
            if not channel_id:
                continue
            if record.channel_id is not None and record.channel_id != channel_id:
                log.warning(
                    "Skipping AI record #%s: file channel %s != ticket channel %s",
                    record.ticket_id, record.channel_id, channel_id,
                )
                continue

            rec_state = self.state.get("ai_ticket_records", {}).get(record.ticket_id, {})
            identity = ai_ticket_records.delivery_id
            sent_set = {identity(key) for key in rec_state.get("sent_keys", [])}
            # Keep the final draft for an edited ID, in original message order.
            pending = {identity(e.key): e for e in record.entries if identity(e.key) not in sent_set}
            if not pending:
                continue

            channel = self.get_channel(channel_id)
            if channel is None:
                try:
                    channel = await asyncio.wait_for(self.fetch_channel(channel_id), timeout=8)
                except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
                    log.warning("Could not fetch channel %s for AI record #%s: %s", channel_id, record.ticket_id, type(exc).__name__)
                    continue
            if channel is None:
                continue

            async with self._ticket_lock(channel_id):
                info = self.state.get("tickets", {}).get(record.ticket_id, {})
                if info.get("channel_id") != channel_id or info.get("status") != "open" or info.get("status_sync_pending"):
                    continue

                own_replies = set()
                has_admin = await self._channel_has_admin_message(channel, record.ticket_id, own_replies)
                if has_admin is not False:
                    continue

                rec_entry = self.state.setdefault("ai_ticket_records", {}).setdefault(record.ticket_id, {})
                sent_keys = rec_entry.setdefault("sent_keys", [])
                sent_set = {identity(key) for key in sent_keys}
                # Reconcile missing or partially persisted state before any outbound side effect.
                if any(key not in sent_set for key in pending):
                    try:
                        cached = load_json(REPLIES_CACHE_PATH, {}) or {}
                        ticket = cached.get("replies", {}).get(record.ticket_id, {})
                        if not isinstance(ticket, dict) or not isinstance(ticket.get("history", []), list):
                            raise ValueError("invalid reply history")
                    except (ValueError, OSError, AttributeError) as exc:
                        log.warning("Cannot verify prior AI replies for #%s: %s", record.ticket_id, type(exc).__name__)
                        continue
                    known_bodies = {key.rsplit(":", 1)[-1] for key in sent_keys}
                    previous = {str(item.get("reply") or "").strip()
                                for item in [ticket, *(ticket.get("history") or [])]
                                if isinstance(item, dict)}
                    recovered = []
                    for key, entry in pending.items():
                        if key in sent_set or entry.key.rsplit(":", 1)[-1] in known_bodies:
                            continue
                        if entry.body in previous or entry.body[:1950].strip() in own_replies:
                            recovered.append(entry.key)
                    if recovered:
                        sent_keys.extend(recovered)
                        sent_set.update(identity(key) for key in recovered)
                        self.save_state()
                        log.info("Recovered %d prior AI replies for #%s", len(recovered), record.ticket_id)

                for delivery_id, entry in pending.items():
                    if delivery_id in sent_set:
                        continue
                    try:
                        ok = await asyncio.wait_for(
                            self.gh.update_ticket(record.ticket_id, reply_text=entry.body, image_url="", status="답변 완료"),
                            timeout=20,
                        )
                    except (asyncio.TimeoutError, aiohttp.ClientError, OSError) as exc:
                        log.warning("AI record sync failed for #%s (%s): %s", record.ticket_id, entry.key, type(exc).__name__)
                        ok = False
                    if not ok:
                        log.warning("Stopping AI record delivery for #%s until next cycle (sync failed)", record.ticket_id)
                        break

                    sent_keys.append(entry.key)
                    sent_set.add(delivery_id)
                    try:
                        self.save_state()
                    except OSError as exc:
                        log.warning("Could not persist AI record sent state for #%s: %s", record.ticket_id, exc)

                    sent_msg = None
                    try:
                        sent_msg = await channel.send(
                            entry.body[:1950],
                            allowed_mentions=discord.AllowedMentions.none(),
                        )
                    except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
                        log.warning("Could not post AI record to Discord channel for #%s: %s", record.ticket_id, type(exc).__name__)

                    fcm_token = info.get("fcm_token", "")
                    push_ok = False
                    if fcm_token:
                        push_ok = await self.fcm.send(
                            fcm_token=fcm_token,
                            ticket_id=record.ticket_id,
                            title=f"개발자 답변 도착 (#{record.ticket_id})",
                            body=entry.body,
                            closed=False,
                            image_url="",
                        )

                    if sent_msg is not None:
                        try:
                            await sent_msg.add_reaction("✅" if (push_ok or not fcm_token) else "⚠️")
                        except Exception:
                            pass

    async def handle_diag_command(self, message: discord.Message, ticket_id: str):
        raw = (message.content or "").strip()
        parts = raw.split(None, 1)
        arg = parts[1].strip() if len(parts) > 1 else ""
        if (not parts or parts[0].lower() != "!diag" or "\n" in raw or "\r" in raw
                or not arg or arg.lower() in ("help", "-h", "--help", "?", "도움말")):
            await message.channel.send(diag_request.help_text(), allowed_mentions=discord.AllowedMentions.none())
            return
        ok, norm_or_err = diag_request.resolve_request(arg)
        if not ok:
            await message.channel.send(
                f"❌ 허용되지 않은 진단 요청 (`{norm_or_err}`). `!diag help`로 허용 목록을 확인하세요. *(사용자에게 전송되지 않음)*",
                allowed_mentions=discord.AllowedMentions.none(),
            )
            return
        async with self._ticket_lock(message.channel.id):
            info = self.state.get("tickets", {}).get(ticket_id, {})
            if (info.get("channel_id") != message.channel.id or info.get("status") != "open"
                    or info.get("status_sync_pending")):
                await message.channel.send("⚠️ 종료되었거나 동기화 중인 티켓에는 진단을 요청할 수 없습니다.")
                return
            rid, reply_text = diag_request.build_request_reply(norm_or_err)
            try:
                synced = await asyncio.wait_for(
                    self.gh.update_ticket(ticket_id, reply_text=reply_text, image_url="", status="답변 완료"),
                    timeout=20,
                )
            except (asyncio.TimeoutError, aiohttp.ClientError) as exc:
                log.warning("Diag request sync failed for #%s: %s", ticket_id, type(exc).__name__)
                synced = False
            fcm_token = info.get("fcm_token", "")
            push_ok = False
            if synced and fcm_token:
                push_ok = await self.fcm.send(
                    fcm_token=fcm_token,
                    ticket_id=ticket_id,
                    title=f"추가 진단 요청 도착 (#{ticket_id})",
                    body=diag_request.describe_spec(norm_or_err),
                    closed=False,
                    image_url="",
                )
            try:
                await message.add_reaction("✅" if synced and (push_ok or not fcm_token) else "⚠️")
            except Exception:
                pass
            status = "📤 진단 요청 저장됨" if synced else "⚠️ 진단 요청 저장을 확인하지 못했습니다."
            await message.channel.send(
                f"{status} (`{rid}` · `{norm_or_err}` · GitHub={synced} · FCM={push_ok})",
                allowed_mentions=discord.AllowedMentions.none(),
            )

    async def handle_developer_reply(
        self, message: discord.Message, ticket_id: str, *, indicate_push: bool = False
    ):
        async with self._ticket_lock(message.channel.id):
            info = self.state.get("tickets", {}).get(ticket_id, {})
            if info.get("channel_id") != message.channel.id or info.get("status") != "open":
                return
            if info.get("status_sync_pending"):
                return
            await self._deliver_developer_reply(message, ticket_id, indicate_push=indicate_push)

    async def _deliver_developer_reply(
        self, message: discord.Message, ticket_id: str, *, indicate_push: bool = False
    ):
        reply_text = (message.content or "").strip()
        image_url = ""
        for att in message.attachments:
            if (att.content_type or "").startswith("image/") or att.filename.lower().endswith((".png", ".jpg", ".jpeg", ".webp")):
                image_url = att.url
                break
        if not reply_text and not image_url:
            return

        started = asyncio.get_running_loop().time()
        try:
            ok = await asyncio.wait_for(
                self.gh.update_ticket(ticket_id, reply_text=reply_text, image_url=image_url, status="답변 완료"),
                timeout=20,
            )
        except (asyncio.TimeoutError, aiohttp.ClientError) as exc:
            log.warning("Reply sync failed for #%s: %s", ticket_id, type(exc).__name__)
            ok = False
        log.info("Reply sync for #%s: saved=%s elapsed=%.2fs",
                 ticket_id, ok, asyncio.get_running_loop().time() - started)
        info = self.state.get("tickets", {}).get(ticket_id, {})
        fcm_token = info.get("fcm_token", "")
        if ok and not fcm_token:
            log.warning("No FCM token for ticket #%s; device will rely on polling", ticket_id)
        push_ok = False
        if ok and fcm_token:
            push_ok = await self.fcm.send(
                fcm_token=fcm_token,
                ticket_id=ticket_id,
                title=f"개발자 답변 도착 (#{ticket_id})",
                body=reply_text or "사진이 첨부되었습니다.",
                closed=False,
                image_url=image_url or "",
            )
        try:
            await message.add_reaction("✅" if ok and (push_ok or not indicate_push) else "⚠️")
        except Exception:
            pass

    async def _resolve_closed_category(
        self,
        guild: discord.Guild,
        base_closed: discord.CategoryChannel,
        current_category_id: Optional[int],
    ) -> tuple[discord.CategoryChannel, bool]:
        channels = None
        raw_channels = None
        fetch = getattr(guild, "fetch_channels", None)
        if callable(fetch):
            try:
                channels = await asyncio.wait_for(fetch(), timeout=8)
            except discord.InvalidData:
                raw_channels = await asyncio.wait_for(guild._state.http.get_all_guild_channels(guild.id), timeout=8)
        else:
            cached = getattr(guild, "channels", None)
            if isinstance(cached, (list, tuple)):
                channels = cached
        if channels is None and raw_channels is None:
            return base_closed, current_category_id == base_closed.id

        base_name = getattr(base_closed, "name", "")
        closed_cats: list[tuple[int, discord.CategoryChannel]] = [(1, base_closed)]
        seen_ids = {base_closed.id}
        if raw_channels is None:
            for ch in channels:
                if not isinstance(ch, discord.CategoryChannel) or ch.id in seen_ids:
                    continue
                idx = _overflow_category_index(getattr(ch, "name", ""), base_name)
                if idx is not None:
                    closed_cats.append((idx, ch))
                    seen_ids.add(ch.id)
            closed_cats.sort(key=lambda item: item[0])
            for _, cat in closed_cats:
                if current_category_id == cat.id:
                    return cat, True
            counts: dict[int, int] = {cat.id: 0 for _, cat in closed_cats}
            for ch in channels:
                if isinstance(ch, discord.CategoryChannel):
                    continue
                parent_id = getattr(ch, "category_id", None)
                if parent_id in counts:
                    counts[parent_id] += 1
        else:
            for raw in raw_channels:
                if raw.get("type") != 4:
                    continue
                cid = int(raw["id"])
                if cid in seen_ids:
                    continue
                idx = _overflow_category_index(raw.get("name", ""), base_name)
                if idx is not None:
                    cat_obj = await asyncio.wait_for(guild.fetch_channel(cid), timeout=8)
                    if isinstance(cat_obj, discord.CategoryChannel):
                        closed_cats.append((idx, cat_obj))
                        seen_ids.add(cid)
            closed_cats.sort(key=lambda item: item[0])
            for _, cat in closed_cats:
                if current_category_id == cat.id:
                    return cat, True
            counts = {cat.id: 0 for _, cat in closed_cats}
            for raw in raw_channels:
                if raw.get("type") == 4 or not raw.get("parent_id"):
                    continue
                parent_id = int(raw["parent_id"])
                if parent_id in counts:
                    counts[parent_id] += 1

        for _, cat in closed_cats:
            if counts[cat.id] < MAX_CATEGORY_CHANNELS:
                return cat, False

        next_idx = max(idx for idx, _ in closed_cats) + 1
        new_name = f"{base_name} {next_idx}" if base_name else f"Closed {next_idx}"
        overwrites = getattr(base_closed, "overwrites", {}) or {}
        new_cat = await asyncio.wait_for(
            guild.create_category(
                new_name,
                overwrites=overwrites,
                reason="Closed tickets overflow category",
            ),
            timeout=12,
        )
        return new_cat, False

    async def set_ticket_closed(self, channel: discord.TextChannel, ticket_id: str, *, closed: bool) -> bool:
        async with self._ticket_lock(channel.id):
            info = self.state.get("tickets", {}).get(ticket_id)
            if info is None or info.get("channel_id") != channel.id:
                raise TicketTransitionError("이 채널에 연결된 티켓 정보를 찾을 수 없습니다.")

            guild = channel.guild
            try:
                active_id = int(self.cfg.get("ticket_category_id") or 0)
                closed_id = int(self.cfg.get("closed_category_id") or 0)
            except (TypeError, ValueError):
                active_id = closed_id = 0
            target_id = closed_id if closed else active_id
            target = guild.get_channel(target_id) if target_id else None
            if not active_id or not closed_id or active_id == closed_id or not isinstance(target, discord.CategoryChannel):
                raise TicketTransitionError("디스코드 티켓 카테고리 설정을 확인해 주세요. 앱 상태는 바꾸지 않았습니다.")

            # Button interactions may carry a cached channel left over from a previous move.
            try:
                current = await asyncio.wait_for(guild.fetch_channel(channel.id), timeout=8)
            except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
                log.warning("Could not confirm ticket channel #%s: %s", ticket_id, type(exc).__name__)
                raise TicketTransitionError("디스코드 채널을 확인하지 못했습니다. 앱 상태는 바꾸지 않았습니다.") from exc
            if not isinstance(current, discord.TextChannel) or current.id != channel.id:
                raise TicketTransitionError("디스코드 티켓 채널을 확인하지 못했습니다. 앱 상태는 바꾸지 않았습니다.")

            if closed:
                try:
                    target, already_closed = await self._resolve_closed_category(guild, target, current.category_id)
                except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
                    log.warning("Could not resolve closed ticket category for #%s: %s", ticket_id, type(exc).__name__)
                    raise TicketTransitionError(
                        "종료 티켓 카테고리를 준비하지 못했습니다. 앱 상태는 바꾸지 않았습니다. 잠시 뒤 다시 시도해 주세요."
                    ) from exc
                target_id = target.id
                moved = not already_closed
            else:
                moved = current.category_id != target_id
            if moved:
                try:
                    # Do not rename: Discord rate-limits channel-name changes separately.
                    # Keep the existing channel's private permission overwrites unchanged.
                    changed = await asyncio.wait_for(
                        current.edit(category=target, sync_permissions=False, reason=f"Ticket #{ticket_id}: {'close' if closed else 'reopen'}"),
                        timeout=12,
                    )
                except (discord.DiscordException, OSError, asyncio.TimeoutError) as exc:
                    log.warning("Discord ticket category move failed for #%s: %s", ticket_id, type(exc).__name__)
                    raise TicketTransitionError(
                        "디스코드 카테고리 이동을 확인하지 못했습니다. 앱 상태는 바꾸지 않았습니다. 잠시 뒤 다시 시도해 주세요."
                    ) from exc
                if changed is None or changed.category_id != target_id:
                    log.warning("Discord did not confirm ticket category for #%s", ticket_id)
                    raise TicketTransitionError("디스코드 카테고리 이동을 확인하지 못했습니다. 앱 상태는 바꾸지 않았습니다.")

            new_status = "closed" if closed else "open"
            if not moved and info.get("status") == new_status and not info.get("status_sync_pending"):
                return False

            prior = info.copy()
            info.update(status=new_status, status_sync_pending=True)
            try:
                self.save_state()
            except OSError as exc:
                info.clear()
                info.update(prior)
                log.warning("Failed to store ticket status for #%s: %s", ticket_id, type(exc).__name__)
                raise TicketTransitionError(
                    "디스코드 카테고리는 반영됐지만 봇에 상태를 저장하지 못했습니다. 같은 버튼으로 다시 시도해 주세요."
                ) from exc

            try:
                synced = await asyncio.wait_for(
                    self.gh.update_ticket(ticket_id, status="closed" if closed else "답변 완료"),
                    timeout=20,
                )
            except (aiohttp.ClientError, OSError, ValueError, asyncio.TimeoutError) as exc:
                log.warning("App ticket status sync failed for #%s: %s", ticket_id, type(exc).__name__)
                synced = False
            if not synced:
                raise TicketTransitionError(
                    "디스코드 카테고리는 반영됐지만 앱 상태 동기화는 확인되지 않았습니다. 같은 버튼으로 다시 시도해 주세요."
                )

            info.pop("status_sync_pending", None)
            try:
                self.save_state()
            except OSError as exc:
                info["status_sync_pending"] = True
                log.warning("Failed to finalize ticket status for #%s: %s", ticket_id, type(exc).__name__)
                raise TicketTransitionError(
                    "카테고리와 앱 상태는 반영됐지만 봇에 최종 상태를 저장하지 못했습니다. 같은 버튼으로 다시 시도해 주세요."
                ) from exc

            fcm_token = info.get("fcm_token", "")
            if fcm_token and closed:
                push_ok = await self.fcm.send(
                    fcm_token=fcm_token, ticket_id=ticket_id,
                    title=f"문의가 종료되었습니다 (#{ticket_id})",
                    body="개발자가 이 문의를 해결 완료(종료) 처리했습니다.", closed=True,
                )
                if not push_ok:
                    log.warning("Close notification not accepted for #%s; saved app status is unchanged", ticket_id)
            return True


def main():
    import argparse
    import getpass

    parser = argparse.ArgumentParser(description="TB371FC bug report bot")
    target = parser.add_mutually_exclusive_group()
    target.add_argument("--send-ota", choices=("official", "test"),
                        help="Send an OTA manifest check to one FCM token")
    target.add_argument("--send-ota-topic", choices=("official", "test"),
                        help="Send an OTA manifest check to the selected release topic")
    args = parser.parse_args()
    if not CONFIG_PATH.is_file():
        raise SystemExit(f"config.json not found! Copy config.example.json to {CONFIG_PATH} and fill in your values.")
    cfg = load_json(CONFIG_PATH, {})
    if args.send_ota or args.send_ota_topic:
        account = cfg.get("firebase_service_account_json", "")
        if account:
            account = str(BASE_DIR / account)
        sender = FcmSender(cfg.get("firebase_project_id", ""), account, cfg.get("firebase_ota_topics"))
        if args.send_ota_topic:
            sent = asyncio.run(sender.send_ota_topic(args.send_ota_topic))
        else:
            token = getpass.getpass("Target device FCM token: ").strip()
            sent = asyncio.run(sender.send_ota(token, args.send_ota))
        raise SystemExit(0 if sent else 1)

    token = cfg.get("discord_bot_token", "").strip()
    if not token:
        raise SystemExit("discord_bot_token is missing in config.json")
    bot = BugReportBot(cfg)
    bot.run(token)


if __name__ == "__main__":
    main()
