"""Opt-in TB371FC intake. No HTTP forwarding or caller-selected destination."""
import asyncio
import hashlib
import hmac
import ipaddress
import json
import os
import stat
import re
import sqlite3
import time
from collections import OrderedDict
from dataclasses import dataclass

from aiohttp import web
from aiohttp.web_log import AccessLogger

ROUTE = '/api/v1/tb371fc/reports'
EDGE = 'X-TB371FC-Relay-Edge'
CLIENT = 'X-TB371FC-Client-IP'
ZIP_MAX = 8 * 1024 * 1024
IMAGE_MAX = 3 * 1024 * 1024
META_MAX = 8192
BODY_MAX = ZIP_MAX + IMAGE_MAX + 2 * META_MAX
TICKET = re.compile(r'[0-9]{6}-[A-Z0-9]{4}\Z')
OPERATION = re.compile(r'[a-f0-9]{32}\Z')
CAP = re.compile(r'[a-f0-9]{64}\Z')
FCM = re.compile(r'[A-Za-z0-9_:\-]{0,512}\Z')
USER_ID = re.compile(r'[A-Z0-9\-]{0,32}\Z')
REQUIRED_FIELDS = {'ticket_id','request_id','kind','capability','category','author','version','body','fcm_token'}
OPTIONAL_FIELDS = {'kernel','user_id','file_sha256'}
FIELDS = REQUIRED_FIELDS
FILES = {'image': ('image/jpeg', 'attachment.jpg', IMAGE_MAX, (b'\xff\xd8\xff',)),
         'logs': ('application/zip', 'logs.zip', ZIP_MAX, (b'PK\x03\x04', b'PK\x05\x06'))}

class PrivateAccessLogger(AccessLogger):
    def log(self, request, response, time):
        if request.path != ROUTE:
            super().log(request,response,time)

class Reject(Exception):
    def __init__(self, status, reason):
        self.status = status
        self.reason = reason
        super().__init__(reason)

@dataclass(frozen=True)
class Report:
    ticket_id: str
    request_id: str
    kind: str
    capability: str
    category: str
    author: str
    version: str
    body: str
    fcm_token: str
    kernel: str = ''
    user_id: str = ''
    file_sha256: str = ''

def _unique_pairs(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError('duplicate')
        result[key] = value
    return result

def decode_metadata(raw):
    try:
        data = json.loads(raw.decode('utf-8'), object_pairs_hook=_unique_pairs)
    except (ValueError, RecursionError) as exc:
        raise Reject(400, 'invalid_report') from exc
    if not isinstance(data, dict) or not (REQUIRED_FIELDS <= set(data) <= (REQUIRED_FIELDS | OPTIONAL_FIELDS)) or any(not isinstance(v,str) for v in data.values()):
        raise Reject(400, 'invalid_report')
    if 'file_sha256' in data and (not CAP.fullmatch(data['file_sha256']) or data['kind']!='followup'):
        raise Reject(400,'invalid_attachment')
    kernel = data.get('kernel', '')
    user_id = data.get('user_id', '')
    if not (TICKET.fullmatch(data['ticket_id']) and OPERATION.fullmatch(data['request_id'])
            and CAP.fullmatch(data['capability']) and FCM.fullmatch(data['fcm_token'])
            and USER_ID.fullmatch(user_id)
            and data['kind'] in ('new','followup')):
        raise Reject(400, 'invalid_report')
    for field, limit in [('category',80), ('author',80), ('version',160), ('body',1600), ('kernel',120)]:
        value = data.get(field, '')
        try:
            value.encode('utf-8')
        except UnicodeEncodeError as exc:
            raise Reject(400, 'invalid_report') from exc
        if len(value)>limit or any(ord(c)<32 and not (field=='body' and c in '\n\t') for c in value):
            raise Reject(400, 'invalid_report')
    return Report(**{**data, 'kernel': kernel, 'user_id': user_id})

def edge_credential(path, env=""):
    # Production Linux file: fail closed on symlink, FIFO, shared hard-link, owner, mode or size mismatch.
    if env and not CAP.fullmatch(env):
        raise ValueError("Invalid configured edge credential")
    flags=os.O_RDONLY | getattr(os,"O_NOFOLLOW",0) | getattr(os,"O_NONBLOCK",0) | getattr(os,"O_CLOEXEC",0)
    try:
        fd=os.open(path,flags)
    except FileNotFoundError:
        if env:
            return env
        raise ValueError("Missing configured edge credential") from None
    try:
        st=os.fstat(fd)
        if (not stat.S_ISREG(st.st_mode) or st.st_nlink != 1 or st.st_uid != os.geteuid()
                or stat.S_IMODE(st.st_mode) != 0o600 or st.st_size not in (64,65)):
            raise ValueError("Unsafe edge credential file")
        raw=os.read(fd,66)
    finally:
        os.close(fd)
    if len(raw)==65 and raw.endswith(b"\n"):
        raw=raw[:-1]
    try:
        file_secret=raw.decode("ascii")
    except UnicodeError:
        raise ValueError("Invalid edge credential format") from None
    if not CAP.fullmatch(file_secret) or (env and not hmac.compare_digest(env,file_secret)):
        raise ValueError("Invalid or conflicting edge credential")
    return file_secret


def cap_hash(value):
    return hashlib.sha256(value.encode('ascii')).hexdigest()

async def read_report(request):
    # Require an explicit Content-Length, reject chunked/gzip inputs and any query fields.
    size = request.content_length
    if size is None:
        raise Reject(411, 'length_required')
    if size<1 or size>BODY_MAX:
        raise Reject(413, 'too_large')
    if request.query_string or 'Content-Encoding' in request.headers or 'Transfer-Encoding' in request.headers:
        raise Reject(400, 'invalid_report')
    if request.content_type == 'application/json':
        if size > META_MAX:
            raise Reject(413, 'too_large')
        return decode_metadata(await request.read()), []
    if request.content_type != 'multipart/form-data':
        raise Reject(415, 'invalid_type')
    try:
        reader = await request.multipart()
        fields = {}
        files = {}
        async for part in reader:
            name = part.name
            if name in fields or name in files or len(fields) + len(files) >= 3:
                raise Reject(400, 'invalid_part')
            if any(h in part.headers for h in ('Content-Encoding','Content-Transfer-Encoding')):
                raise Reject(400, 'invalid_part')
            if name == 'report' and not part.filename and part.headers.get('Content-Type') == 'application/json':
                limit = META_MAX
            elif name in FILES:
                mime, expected, limit, magic = FILES[name]
                if part.filename != expected or part.headers.get('Content-Type') != mime:
                    raise Reject(400, 'invalid_part')
            else:
                raise Reject(400, 'invalid_part')
            body = bytearray()
            while True:
                chunk = await part.read_chunk()
                if not chunk:
                    break
                if len(body) + len(chunk) > limit:
                    raise Reject(413, 'too_large')
                body.extend(chunk)
            if name == 'report':
                fields[name] = decode_metadata(body)
            else:
                if not any(body.startswith(prefix) for prefix in magic):
                    raise Reject(400, 'invalid_attachment')
                files[name] = (expected, bytes(body))
        if 'report' not in fields or not files:
            raise Reject(400, 'invalid_part')
        return fields['report'], list(files.values())
    except (ValueError, AssertionError, AttributeError, TypeError) as exc:
        raise Reject(400, 'invalid_part') from exc

class Journal:
    # Only request ID, irreversible binding digest, delivery state and time (no logs or tokens).
    def __init__(self, path):
        self.db = sqlite3.connect(path)
        self.db.execute('CREATE TABLE IF NOT EXISTS relay (id TEXT PRIMARY KEY, binding TEXT NOT NULL, state TEXT NOT NULL, updated INTEGER NOT NULL)')
        self.db.commit()

    def acquire(self, report):
        now = int(time.time())
        binding = hashlib.sha256((report.ticket_id+':'+report.kind+':'+report.capability).encode('ascii')).hexdigest()
        with self.db:
            self.db.execute("DELETE FROM relay WHERE updated < ? AND state = 'accepted'", (now-30*86400,))
            row = self.db.execute('SELECT binding,state FROM relay WHERE id=?',(report.request_id,)).fetchone()
            if row:
                if not hmac.compare_digest(row[0], binding):
                    raise Reject(409, 'request_conflict')
                if row[1] == 'accepted':
                    return False
                raise Reject(409, 'delivery_uncertain')
            if self.db.execute('SELECT count(*) FROM relay').fetchone()[0] >= 10000:
                raise Reject(503, 'not_available')
            self.db.execute("INSERT INTO relay VALUES (?,?,?,?)",(report.request_id,binding,'pending',now))
        return True

    def release(self, report):
        with self.db:
            self.db.execute("DELETE FROM relay WHERE id=? AND state='pending'",(report.request_id,))

    def accept(self, report):
        with self.db:
            self.db.execute("UPDATE relay SET state='accepted' WHERE id=?",(report.request_id,))

class Window:
    def __init__(self, limit, seconds=60, keys=1024):
        self.limit=limit
        self.seconds=seconds
        self.keys=keys
        self.entries=OrderedDict()

    def allow(self, key):
        now=time.monotonic()
        while self.entries and next(iter(self.entries.values()))[0] + self.seconds <= now:
            self.entries.popitem(last=False)
        if key not in self.entries:
            if len(self.entries)>=self.keys:
                return False
            self.entries[key]=[now,0]
        item=self.entries[key]
        if item[1]>=self.limit:
            return False
        item[1]+=1
        return True

# File bytes never enter the public reply cache, FCM payload or ticket journal.
import tempfile
import unicodedata
from urllib.parse import urlsplit
import aiohttp

PART = 7 * 1024 * 1024
MAX_UPLOAD = 64 * 1024 * 1024
MAX_REPLY = 100 * 1024 * 1024
FILE_HEADER = 'X-TB371FC-Files'
FID = re.compile(r'[0-9]{1,20}\Z')

def file_name(text):
    if not isinstance(text,str):
        raise Reject(400,'invalid_name')
    name=''.join('_' if unicodedata.category(c).startswith('C') or c in '/\\:*?"<>|' else c for c in text[:160]).strip(' .')
    while len(name.encode())>215:
        name=name[:-1]
    return name.strip(' .') or 'attachment.bin'

def file_fields(raw, action):
    try:
        doc=json.loads(raw.decode('utf-8'),object_pairs_hook=_unique_pairs)
    except (ValueError,RecursionError):
        raise Reject(400,'invalid_metadata') from None
    expected={'ticket_id','capability'}
    if action=='part':
        expected.update(('name','request_id','sha256','size','index'))
    if action=='get':
        expected.add('file_id')
    if not isinstance(doc,dict) or set(doc)!=expected:
        raise Reject(400,'invalid_metadata')
    patterns={'ticket_id':TICKET,'capability':CAP,'request_id':OPERATION,'sha256':CAP,'file_id':FID}
    for k,v in doc.items():
        if k in patterns and (not isinstance(v,str) or not patterns[k].fullmatch(v)):
            raise Reject(400,'invalid_metadata')
    if action=='part':
        if type(doc['size'])!=int or not 0<doc['size']<=MAX_UPLOAD:
            raise Reject(413,'file_size')
        if type(doc['index'])!=int or not 0<=doc['index']*PART<doc['size']:
            raise Reject(400,'invalid_part')
        doc['name']=file_name(doc['name'])
    return doc

class TicketFiles:
    def __init__(self, submit):
        self.submit=submit
        self.pending={}
        self.busy=set()
        self.ip=Window(48)
        self.total=Window(240)
        self.transfers=0
        self.downloads=Window(8)

    def discard(self,key):
        entry=self.pending.pop(key,None)
        if entry:
            entry['expire'].cancel()
            entry['file'].close()

    def close(self):
        for key in list(self.pending):
            self.discard(key)

    def finish(self,report):
        key=(report.ticket_id,cap_hash(report.capability),report.request_id)
        entry=self.pending.get(key)
        if key in self.busy or not entry or entry['file'].tell()!=entry['size'] or entry['digest'].hexdigest()!=report.file_sha256:
            raise Reject(409,'incomplete_file')
        self.pending.pop(key)
        entry['expire'].cancel()
        entry['file'].seek(0)
        return entry['name'],entry['file']

    async def part(self, request, doc, remaining, active):
        index=doc['index']
        count=min(PART,doc['size']-index*PART)
        if remaining!=count:
            raise Reject(400,'part_length')
        op=doc['request_id']
        key=(doc['ticket_id'],cap_hash(doc['capability']),op)
        if op in active or key in self.busy:
            raise Reject(409,'in_progress')
        self.busy.add(key)
        try:
            data=await request.content.readexactly(count)
            if op in active:
                raise Reject(409,'in_progress')
            if index==0:
                self.discard(key)
                if len(self.pending)>=12 or sum(e['size'] for e in self.pending.values())+doc['size']>256*1024*1024:
                    raise Reject(429,'transfer_capacity')
                self.pending[key]=dict(name=doc['name'],size=doc['size'],sha256=doc['sha256'],
                    file=tempfile.TemporaryFile('w+b'),digest=hashlib.sha256(),
                    expire=asyncio.get_running_loop().call_later(600,self.discard,key))
            entry=self.pending.get(key)
            if not entry or any(entry[k]!=doc[k] for k in ('name','size','sha256')) or entry['file'].tell()!=index*PART:
                raise Reject(409,'part_order')
            if entry['file'].write(data)!=count:
                self.discard(key)
                raise Reject(503,'file_store')
            entry['digest'].update(data)
            entry['expire'].cancel()
            entry['expire']=asyncio.get_running_loop().call_later(600,self.discard,key)
            if entry['file'].tell()==entry['size'] and entry['digest'].hexdigest()!=entry['sha256']:
                self.discard(key)
                raise Reject(400,'invalid_file')
            return web.json_response(dict(ok=True,index=index,request_id=op),headers={'Cache-Control':'no-store'})
        finally:
            self.busy.discard(key)

    async def handle(self,request,mode,peer,active,headers):
        if mode not in ('list','get','part') or len(request.headers.getall(FILE_HEADER,[]))!=1:
            raise Reject(400,'file_operation')
        if not self.ip.allow(peer) or not self.total.allow('all') or self.transfers>=3:
            raise Reject(429,'rate_limited')
        if request.query_string or 'Content-Encoding' in request.headers or 'Transfer-Encoding' in request.headers:
            raise Reject(400,'invalid_file')
        size=request.content_length or 0
        if not 0<size<=(PART+4+META_MAX if mode=='part' else META_MAX):
            raise Reject(413,'file_size')
        self.transfers+=1
        try:
            async with asyncio.timeout(90):
                if mode=='part':
                    if request.content_type!='application/octet-stream' or size<6:
                        raise Reject(415,'file_type')
                    n=int.from_bytes(await request.content.readexactly(4),'big')
                    if n>META_MAX or n+4>=size:
                        raise Reject(400,'invalid_metadata')
                    doc=file_fields(await request.content.readexactly(n),mode)
                else:
                    if request.content_type!='application/json':
                        raise Reject(415,'file_type')
                    doc=file_fields(await request.read(),mode)
                channel,info=self.submit.file_channel(doc['ticket_id'],doc['capability'])
                if mode=='part':
                    return await self.part(request,doc,size-n-4,active)
                records=info.get('developer_files',[])[:20]
                if mode=='list':
                    files=[dict(id=item['id'],name=file_name(item['name']),size=item['size']) for item in records]
                    return web.json_response({'files':files},headers=headers)
                record=next((i for i in records if i['id']==doc['file_id']),None)
                if not record:
                    raise Reject(404,'file_missing')
                if not self.downloads.allow(peer):
                    raise Reject(429,'rate_limited')
                return await self.download(request,channel,record)
        finally:
            self.transfers-=1

    async def download(self,request,channel,record):
        try:
            # Resolve the current attachment only from the authenticated ticket's
            # recorded reply, never from a URL or channel supplied by a client.
            message=await channel.fetch_message(int(record['message_id']))
            if message.channel.id!=channel.id or message.author.bot or message.webhook_id or (message.content or '').lstrip().startswith('//'):
                raise Reject(404,'file_missing')
            item=next((a for a in message.attachments if str(a.id)==record['id']),None)
            if item is None or item.size!=record['size'] or not 0<item.size<=MAX_REPLY:
                raise Reject(404,'file_missing')
            u=urlsplit(item.url)
            if u.scheme!='https' or u.netloc!='cdn.discordapp.com' or not u.path.startswith(f'/attachments/{channel.id}/{item.id}/'):
                raise Reject(404,'file_missing')
        except Reject:
            raise
        except Exception:
            raise Reject(404,'file_missing') from None
        try:
            async with aiohttp.ClientSession(auto_decompress=False,timeout=aiohttp.ClientTimeout(total=75)) as client:
                async with client.get(item.url,allow_redirects=False,headers={'Accept-Encoding':'identity'}) as r:
                    if r.status!=200 or r.content_length not in (None,item.size) or 'Content-Encoding' in r.headers:
                        raise Reject(502,'download')
                    out=web.StreamResponse(headers={'Cache-Control':'private, no-store','Content-Type':'application/octet-stream',
                        'Content-Disposition':'attachment','X-Content-Type-Options':'nosniff','Content-Length':str(item.size)})
                    await out.prepare(request)
                    sent=0
                    try:
                        async for chunk in r.content.iter_chunked(65536):
                            sent+=len(chunk)
                            if sent>item.size:
                                raise IOError('size')
                            await out.write(chunk)
                        if sent!=item.size:
                            raise IOError('short_read')
                        await out.write_eof()
                    except (aiohttp.ClientError,TimeoutError,OSError,asyncio.CancelledError):
                        out.force_close()
                        if request.transport is not None:request.transport.close()
                    return out
        except aiohttp.ClientError:
            raise Reject(502,'download') from None



def register(app, submit, journal_path, *, edge_secret='', peer_limit=6, global_limit=30):
    # No anonymous origin mode. The site must inject a distinct 256-bit hexadecimal secret.
    if not isinstance(edge_secret,str) or not CAP.fullmatch(edge_secret):
        raise ValueError('Intake requires a distinct secret encoded as 64 lower-case hex characters')
    journal=Journal(journal_path)
    transfers=TicketFiles(submit)
    peer=Window(peer_limit)
    globe=Window(global_limit)
    in_flight=0
    active=set()

    async def intake(request):
        nonlocal in_flight
        headers={'Cache-Control':'no-store'}
        try:
            # Never trust a caller-supplied proxy header without authenticated edge proof.
            values=request.headers.getall(EDGE,[])
            if len(values)!=1 or not CAP.fullmatch(values[0]) or not hmac.compare_digest(values[0],edge_secret):
                raise Reject(401, 'unauthorized')
            ips=request.headers.getall(CLIENT,[])
            if len(ips)!=1 or len(ips[0])>45 or '%' in ips[0]:
                raise Reject(401, 'unauthorized')
            try:
                peer_key=ipaddress.ip_address(ips[0]).compressed
            except ValueError:
                raise Reject(401, 'unauthorized') from None
            if FILE_HEADER in request.headers:
                return await transfers.handle(request,request.headers[FILE_HEADER],peer_key,active,headers)
            if not globe.allow('global') or not peer.allow(peer_key) or in_flight>=3:
                raise Reject(429, 'rate_limited')
            in_flight+=1
            try:
                report, files=await asyncio.wait_for(read_report(request), 30)
                if not files and not report.body.strip() and not report.file_sha256:
                    raise Reject(400, 'invalid_report')
                if report.request_id in active:
                    raise Reject(409, 'in_progress')
                active.add(report.request_id)
                try:
                    upload=None
                    if journal.acquire(report):
                        try:
                            if report.file_sha256:
                                upload=transfers.finish(report)
                                files.append(upload)
                            await asyncio.wait_for(submit(report, files), 155 if upload else 18)
                        except Reject:
                            # Only pre-delivery deterministic rejections use Reject.
                            journal.release(report)
                            raise
                        except (Exception, asyncio.CancelledError):
                            # Request remains pending across restart. Never blindly duplicate after an uncertain Discord call.
                            raise Reject(503, 'delivery_uncertain') from None
                        journal.accept(report)
                finally:
                    if upload:upload[1].close()
                    if report.file_sha256:transfers.discard((report.ticket_id,cap_hash(report.capability),report.request_id))
                    active.discard(report.request_id)
                return web.json_response({'ok':True,'ticket_id':report.ticket_id,'request_id':report.request_id},
                                         dumps=lambda data:json.dumps(data,separators=(',',':')), headers=headers)
            finally:
                in_flight-=1
        except Reject as exc:
            return web.json_response({'ok':False,'error':exc.reason},status=exc.status,headers=headers)
        except asyncio.TimeoutError:
            return web.json_response({'ok':False,'error':'read_timeout'},status=408,headers=headers)
        except (OSError, web.HTTPException, sqlite3.Error, EOFError):
            return web.json_response({'ok':False,'error':'not_available'},status=503,headers=headers)

    async def cleanup(_app):
        transfers.close()
        journal.db.close()

    app.router.add_post(ROUTE, intake)
    app.on_cleanup.append(cleanup)
