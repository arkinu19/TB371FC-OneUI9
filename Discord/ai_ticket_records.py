"""Parse and filter AI-generated ticket response drafts under bot/ai-ticket-records."""
from dataclasses import dataclass
import hashlib
import logging
from pathlib import Path
import re
from typing import Iterable, Optional

log = logging.getLogger("TB371FCBugBot")

TICKET_FILE_RE = re.compile(r"^(\d{6}-[A-Z0-9]{4})\.txt$")
SECTION_HEADER_RE = re.compile(r"^\[([^\[\]\r\n]+)\](?:\s*(.*))?$")
TOP_TICKET_RE = re.compile(r"^Ticket\s*:\s*(\d{6}-[A-Z0-9]{4})\s*$", re.IGNORECASE)
TOP_CHANNEL_RE = re.compile(r"^Channel\s*:\s*(\d+)\s*$", re.IGNORECASE)
SECTION_META_RE = re.compile(
    r"^(Message ID|Logs|Timestamp|Status|Ticket|Channel)\s*:\s*(.*)$",
    re.IGNORECASE,
)


@dataclass(frozen=True)
class RecordEntry:
    key: str
    section: str
    message_id: str
    body: str


@dataclass(frozen=True)
class ParsedTicketRecord:
    ticket_id: str
    channel_id: Optional[int]
    entries: tuple[RecordEntry, ...]


def parse_record_file(path: Path) -> Optional[ParsedTicketRecord]:
    """Extract deliverable message bodies from a ticket draft file, excluding headers/metadata."""
    name_match = TICKET_FILE_RE.fullmatch(path.name)
    if not name_match or not path.is_file():
        return None
    ticket_id = name_match.group(1)

    try:
        raw = path.read_text(encoding="utf-8-sig")
    except OSError as exc:
        log.warning("Could not read AI record %s: %s", path.name, exc)
        return None

    lines = raw.replace("\r\n", "\n").replace("\r", "\n").split("\n")
    declared_ticket: Optional[str] = None
    channel_id: Optional[int] = None

    sections: list[tuple[str, list[str]]] = []
    current_section: Optional[str] = None
    current_lines: list[str] = []

    for line in lines:
        sec_m = SECTION_HEADER_RE.match(line)
        if sec_m:
            if current_section is not None:
                sections.append((current_section, current_lines))
            current_section = sec_m.group(1).strip()
            current_lines = []
            continue

        if current_section is None:
            t_m = TOP_TICKET_RE.match(line.strip())
            if t_m:
                declared_ticket = t_m.group(1)
                continue
            c_m = TOP_CHANNEL_RE.match(line.strip())
            if c_m:
                try:
                    channel_id = int(c_m.group(1))
                except ValueError:
                    return None
            continue

        current_lines.append(line)

    if current_section is not None:
        sections.append((current_section, current_lines))

    if declared_ticket is not None and declared_ticket != ticket_id:
        log.warning("AI record %s declared mismatched Ticket %s; skipping", path.name, declared_ticket)
        return None

    entries: list[RecordEntry] = []
    for section_name, sec_lines in sections:
        message_id = ""
        body_lines: list[str] = []
        in_leading_meta = True

        for line in sec_lines:
            stripped = line.strip()
            if in_leading_meta:
                if not stripped:
                    continue
                meta_m = SECTION_META_RE.match(stripped)
                if meta_m:
                    if meta_m.group(1).lower() == "message id":
                        message_id = meta_m.group(2).strip()
                    continue
                in_leading_meta = False
            body_lines.append(line.rstrip())

        while body_lines and not body_lines[0].strip():
            body_lines.pop(0)
        while body_lines and not body_lines[-1].strip():
            body_lines.pop()

        body = "\n".join(body_lines).strip()
        if not body:
            continue

        digest = hashlib.sha256(body.encode("utf-8")).hexdigest()[:16]
        key = f"{section_name}:{message_id}:{digest}"
        entries.append(RecordEntry(key=key, section=section_name, message_id=message_id, body=body))

    return ParsedTicketRecord(ticket_id=ticket_id, channel_id=channel_id, entries=tuple(entries))


def delivery_id(key: str) -> str:
    """Normalize stored section:message_id:digest keys without rewriting old state."""
    parts = key.rsplit(":", 2)
    if len(parts) != 3:
        return key
    section, message_id, digest = parts
    if section.strip() == "인사":
        return "greeting"
    if message_id:
        return f"message:{message_id}"
    return f"body:{digest}"


def parse_admin_user_ids(raw) -> set[int]:
    """Parse optional admin_user_ids config (list of ints/strings or comma-separated string)."""
    ids: set[int] = set()
    if raw is None:
        return ids
    items: Iterable = raw.split(",") if isinstance(raw, str) else (raw if isinstance(raw, (list, tuple, set)) else ())
    for item in items:
        try:
            text = str(item).strip()
            if text:
                ids.add(int(text))
        except (TypeError, ValueError):
            continue
    return ids


def is_admin_message(message, admin_user_ids: Optional[set[int]] = None) -> bool:
    """Return True if a Discord message was posted by a human admin (not a bot or webhook)."""
    if message is None or getattr(message, "webhook_id", None) is not None:
        return False
    author = getattr(message, "author", None)
    if author is None or getattr(author, "bot", False):
        return False
    if admin_user_ids:
        return getattr(author, "id", None) in admin_user_ids
    return True


def mark_admin_if_applicable(bot_ref, message, ticket_id: str) -> bool:
    """Record admin participation on an active ticket from live on_message events."""
    cfg = getattr(bot_ref, "cfg", None) or {}
    admin_ids = parse_admin_user_ids(cfg.get("admin_user_ids"))
    if not is_admin_message(message, admin_ids):
        return False
    state = getattr(bot_ref, "state", None)
    if not isinstance(state, dict):
        return True
    info = state.get("tickets", {}).get(ticket_id)
    if isinstance(info, dict) and not info.get("admin_replied"):
        info["admin_replied"] = True
        save_fn = getattr(bot_ref, "save_state", None)
        if callable(save_fn):
            try:
                save_fn()
            except OSError as exc:
                log.warning("Could not persist admin_replied flag for #%s: %s", ticket_id, exc)
    return True
