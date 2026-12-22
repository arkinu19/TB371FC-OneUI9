"""Internal Discord adapter reusing the bot's ticket state and reply flow."""
import asyncio
import hmac
import io
import tempfile

import discord

from report_relay import CAP, TICKET, Reject, cap_hash

MAX_USER_FILE = 64 * 1024 * 1024
# Leave room for JSON, multipart headers and filenames in each request.
REQUEST_PAYLOAD = 24 * 1024 * 1024 - 64 * 1024

def cleaned(text):
    return discord.utils.escape_mentions(discord.utils.escape_markdown(text))

def submitter(bot, controls):
    stripes=tuple(asyncio.Lock() for _ in range(32))

    async def deliver(report, attachments):
        async with stripes[int(report.ticket_id[-4:],36)%len(stripes)]:
            await _deliver(bot,controls,report,attachments)

    def file_channel(ticket_id, capability):
        if (not isinstance(ticket_id, str) or not TICKET.fullmatch(ticket_id)
                or not isinstance(capability, str) or not CAP.fullmatch(capability)):
            raise Reject(403, 'ticket_unavailable')
        guild = _guild(bot)
        info = bot.state.get('tickets', {}).get(ticket_id)
        proof = info.get('relay_capability_sha256') if info else None
        if not isinstance(proof, str) or not proof.isascii() or not hmac.compare_digest(proof, cap_hash(capability)):
            raise Reject(403, 'ticket_unavailable')
        return _ticket_channel(bot, guild, info), info

    deliver.file_channel = file_channel
    return deliver


def _guild(bot):
    if not bot.is_ready():
        raise Reject(503, 'not_available')
    guild = bot.get_guild(int(bot.cfg.get('report_relay_guild_id') or 0))
    if guild is None:
        raise Reject(503, 'not_available')
    return guild


def _ticket_channel(bot, guild, info):
    channel = guild.get_channel(info.get('channel_id'))
    if (not isinstance(channel, discord.TextChannel)
            or channel.id == int(bot.cfg.get('inbox_channel_id') or 0)
            or channel.permissions_for(guild.default_role).view_channel):
        raise Reject(403, 'ticket_unavailable')
    return channel

async def _deliver(bot, controls, report, attachments):
    guild = _guild(bot)
    inbox_id=int(bot.cfg.get('inbox_channel_id') or 0)
    category=guild.get_channel(int(bot.cfg.get('ticket_category_id',0)))
    if (not isinstance(category, discord.CategoryChannel)
            or category.permissions_for(guild.default_role).view_channel):
        raise Reject(503,'not_available')

    ticket=report.ticket_id
    tickets=bot.state.setdefault('tickets',{})
    info=tickets.get(ticket)
    proof=cap_hash(report.capability)
    nick=(cleaned(report.author).strip() or '익명')[:100]
    kind=(cleaned(report.category).strip() or '일반/기타')[:100]
    version=cleaned(report.version)[:100]
    kernel=cleaned(report.kernel).strip()[:100]
    user_id=cleaned(report.user_id).strip()[:32]
    payload, user_file = _plan_upload(guild, report.kind, attachments)
    body=(cleaned(report.body).strip() or ('(파일 첨부)' if user_file else '(사진/로그 첨부)'))[:4000]
    mentions=discord.AllowedMentions.none()
    # Nothing from the request chooses a guild, channel, permission or Discord URL.
    if report.kind == 'new':
        if info is not None:
            raise Reject(409,'ticket_conflict')
        channel=await guild.create_text_channel(name=f'ticket-{ticket.lower()}',category=category,
                          topic='TB371FC support ticket',
                          reason='TB371FC OTA report intake')
        # Do not post any report data if Discord returned an unsafe destination.
        # Creation may have succeeded, so keep the idempotency reservation on failure.
        if (not isinstance(channel, discord.TextChannel) or channel.id==inbox_id
                or channel.permissions_for(guild.default_role).view_channel):
            raise RuntimeError('New ticket destination is not private')
        embed=discord.Embed(title=f'🆕 새 문의 #{ticket} ({kind})',description=body,color=discord.Color.blue())
        embed.add_field(name='작성자',value=nick,inline=True)
        if version:
            embed.add_field(name='버전',value=version,inline=True)
        if kernel:
            embed.add_field(name='커널',value=kernel,inline=True)
        if user_id:
            embed.add_field(name='사용자 ID',value=user_id,inline=True)
        embed.add_field(name='FCM 푸시',value='등록됨' if report.fcm_token else '미등록',inline=True)
        embed.set_footer(text="이 채널의 답장은 사용자에게 전달됩니다. ('//'로 시작하면 내부 메모)")
        sent=await channel.send(embed=embed,view=controls(bot),files=_files(attachments),allowed_mentions=mentions)
        _verify_message(sent,channel,attachments)
        ticket_state={'channel_id':channel.id,'fcm_token':report.fcm_token,'category':report.category,
                      'author':report.author,'status':'open','relay_capability_sha256':proof}
        if report.kernel:
            ticket_state['kernel']=report.kernel
        if report.user_id:
            ticket_state['user_id']=report.user_id
        tickets[ticket]=ticket_state
        bot.save_state()
        # The ticket is already confirmed. Neither pin nor an inbox summary can change acceptance.
        await _best_effort(sent.pin())
        # A missing/public inbox cannot block delivery to a known-private ticket.
        # It never receives messages or summaries from this relay.
        inbox=guild.get_channel(inbox_id)
        if isinstance(inbox,discord.TextChannel) and not inbox.permissions_for(guild.default_role).view_channel:
            summary=discord.Embed(title=f'🆕 새 문의 #{ticket}',description=f'<#{channel.id}>',color=discord.Color.blue())
            summary.add_field(name='분류',value=kind,inline=True)
            if kernel:
                summary.add_field(name='커널',value=kernel,inline=True)
            if user_id:
                summary.add_field(name='사용자 ID',value=user_id,inline=True)
            await _best_effort(inbox.send(embed=summary,allowed_mentions=mentions))
    else:
        if info is None:
            raise Reject(403,'ticket_unavailable')
        old=info.get('relay_capability_sha256') or ''
        # Legacy migration is opt-in. A stored FCM address is an old per-device bearer, not attestation.
        legacy=info.get('fcm_token') or ''
        owned=(hmac.compare_digest(old,proof) if old else
               bot.cfg.get('report_relay_legacy_fcm_proof') is True and bool(legacy) and
               bool(report.fcm_token) and hmac.compare_digest(legacy,report.fcm_token))
        if not owned:
            raise Reject(403,'ticket_unavailable')
        channel = _ticket_channel(bot, guild, info)
        async with bot._ticket_lock(channel.id):
            embed=discord.Embed(title=f'📩 사용자 추가 메시지 (#{ticket})',description=body,color=discord.Color.teal())
            prev_kernel=cleaned(info.get('kernel') or '').strip()[:100]
            if kernel and kernel!=prev_kernel:
                embed.add_field(name='커널',value=kernel,inline=True)
            if user_file:
                await _send_followup(channel, embed, mentions, attachments, payload, user_file)
            else:
                sent=await channel.send(embed=embed,files=_files(attachments),allowed_mentions=mentions)
                _verify_message(sent,channel,attachments)
            info['relay_capability_sha256']=proof
            if report.fcm_token:
                info['fcm_token']=report.fcm_token
            if report.kernel:
                info['kernel']=report.kernel
            if report.user_id and not info.get('user_id'):
                info['user_id']=report.user_id
            bot.save_state()

def _plan_upload(guild, kind, attachments):
    ordinary = [(name, data) for name, data in attachments if isinstance(data, bytes)]
    streams = [(name, data) for name, data in attachments if not isinstance(data, bytes)]
    if not streams:
        return ordinary, None
    if kind != 'followup' or len(streams) != 1:
        raise Reject(400, 'invalid_report')
    name, stream = streams[0]
    try:
        stream.seek(0, io.SEEK_END)
        size = stream.tell()
        stream.seek(0)
    except (AttributeError, OSError, TypeError, ValueError):
        raise Reject(400, 'invalid_report') from None
    if not 0 <= size <= MAX_USER_FILE:
        raise Reject(413, 'file_too_large')
    size_limit = guild.filesize_limit
    if size_limit <= 0 or len(ordinary) > 10 or any(len(data) > size_limit for _, data in ordinary):
        raise Reject(413, 'file_too_large')
    if sum(len(data) for _, data in ordinary) > REQUEST_PAYLOAD:
        raise Reject(413, 'file_too_large')
    return ordinary, (name, stream, size, min(size_limit, REQUEST_PAYLOAD))


async def _send_followup(channel, embed, mentions, attachments, ordinary, user_file):
    name, stream, size, part_size = user_file
    if size <= part_size and len(attachments) <= 10 and sum(len(data) for _, data in ordinary) + size <= REQUEST_PAYLOAD:
        sent = await channel.send(embed=embed, files=_files(attachments), allowed_mentions=mentions)
        _verify_message(sent, channel, attachments, sizes=[len(data) for _, data in ordinary] + [size])
        return
    count = max(1, (size + part_size - 1) // part_size)
    if count > 1:
        embed.add_field(name='첨부파일 조립', value=(
            f'분할 파일 {count}개를 모두 같은 폴더에 받으세요. '
            '7-Zip에서 .001 파일을 선택해 파일 결합을 실행하거나, '
            '.001부터 번호순으로 바이너리 연결한 뒤 결과 파일의 원래 확장자를 유지하세요.'
        ), inline=False)
    sent = await channel.send(embed=embed, files=_files(ordinary), allowed_mentions=mentions)
    _verify_message(sent, channel, ordinary)
    remaining = size
    for index in range(1, count + 1):
        length = min(part_size, remaining)
        part_name = name if count == 1 else f'{name}.{index:03d}'
        with tempfile.TemporaryFile() as part:
            while part.tell() < length:
                chunk = stream.read(min(1024 * 1024, length - part.tell()))
                if not chunk:
                    raise OSError('Incomplete staged attachment')
                part.write(chunk)
            part.seek(0)
            batch = [(part_name, part)]
            sent = await channel.send(
                content=f'첨부파일 {index}/{count}' if count > 1 else '첨부파일',
                files=_files(batch), allowed_mentions=mentions,
            )
            _verify_message(sent, channel, batch, sizes=[length])
        remaining -= length


def _files(attachments):
    return [discord.File(io.BytesIO(data) if isinstance(data, bytes) else getattr(data, 'file', data), filename=filename)
            for filename,data in attachments]

def _verify_message(message, channel, attachments, *, sizes=None):
    if (not getattr(message,'id',None) or getattr(getattr(message,'channel',None),'id',None)!=channel.id
            or len(getattr(message,'attachments',()))!=len(attachments)):
        raise RuntimeError('Unconfirmed Discord delivery')
    if sizes is not None:
        if sorted(item.size for item in message.attachments) != sorted(sizes):
            raise RuntimeError('Unconfirmed Discord attachment')

async def _best_effort(task):
    try:
        await asyncio.wait_for(task,1)
    except Exception:
        pass
