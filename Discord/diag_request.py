"""Allowlisted on-demand diagnostic log request builder and validator."""
import re
import secrets
from typing import Optional, Tuple

PRESETS = {
    "wqdb_battery": "배터리 사용량 수집기(WQDB boot.log·최신 스냅샷·배터리 상태)",
    "dolby_audio": "Dolby Atmos·삼성 이퀄라이저 상태 및 오디오 로그",
    "usb_mtp": "USB/MTP/PTP 연결 상태 및 관련 로그",
    "zram_mem": "zRAM·메모리·스왑 상태",
    "face_hal": "얼굴 인식 HAL 상태 및 서비스 목록",
    "full_r91": "전체 진단 요약 · QA05는 커널·호출어·펜 버전 포함",
}

# These shortcuts exist only in Discord. A v1 marker always holds one real spec.
SHORTCUTS = (
    ("full qa05 전체", "전체 진단 요약 · QA05는 커널·호출어·펜 버전 포함", "full_r91"),
    ("battery wqdb 배터리", "배터리 수집기 상태", "wqdb_battery"),
    ("battery16 v16 전류", "배터리 v16 전류 보완", "logcat:WqdbPairR8,WqdbArchiveModel,BatteryStatsService,BatteryUsageStatsProvider"),
    ("dolby audio 돌비", "돌비와 이퀄라이저", "dolby_audio"),
    ("usb mtp", "USB 연결", "usb_mtp"),
    ("zram 메모리", "메모리", "zram_mem"),
    ("face 얼굴", "얼굴 인식", "face_hal"),
    ("facewake facerefresh 얼굴잠금", "절전 해제 후 얼굴 인식", "logcat:TbFaceRefresh,TbFaceRecovery,XgsiFaceHal,FaceService,FaceProvider,BiometricScheduler,KeyguardUpdateMonitor"),
    ("fingerprint 지문", "지문 인식", "logcat:FingerprintProvider,FingerprintService,BiometricScheduler"),
    ("pen ap501u 펜", "펜 연결과 필기", "logcat:TB371FCPen,TbPenStroke,XgsiDisplayColor,InputReader,InputDispatcher"),
    ("voice wake bixby google 빅스비 음성", "빅스비·Google 음성 호출", "logcat:TB371Wake,SvaKeeper,TB371Boot,SoundTriggerService,VoiceInteractionManagerService"),
    ("smartview wfd 스마트뷰", "Smart View 연결", "logcat:WifiDisplayController,WifiDisplaySource,WFDNetworkSession,WFDSource,HDCPEncryptHandler,WifiP2pService"),
    ("hdmi 외부화면", "외부 화면과 유선 오디오", "logcat:ExternalDisplayUtils,WiredAccessoryManager,XgsiDisplayColor,AudioService"),
    ("bt bluetooth 블루투스", "블루투스 오디오", "logcat:XgsiBtAudioBridge,BluetoothManagerService,AudioService"),
    ("tether rndis 테더링", "USB 테더링", "logcat:XgsiDisplayColor,UsbDeviceManager,Tethering,IpServer"),
    ("ota 업데이트", "OTA 설치와 문의 전송", "logcat:X810LocalOTA,TB371FC_OTA,TB371FCOtaCheck,TB371FCBugReport,XgsiDisplayColor"),
    ("kernel 커널", "커널 설치와 부팅", "logcat:X810LocalOTA,TB371Boot,Watchdog"),
    ("input 입력", "입력 장치 상태", "dumpsys:input"),
    ("display 화면", "디스플레이 상태", "dumpsys:display"),
    ("power 절전", "전원과 절전 상태", "dumpsys:power"),
    ("wallpaper 배경화면", "배경화면 상태", "dumpsys:wallpaper"),
)
ALIASES = {name: spec for names, _, spec in SHORTCUTS for name in names.split()}

ALLOWED_DUMPSYS = frozenset({
    "battery",
    "batterystats",
    "audio",
    "media.audio_flinger",
    "usb",
    "face",
    "bluetooth_manager",
    "input",
    "wallpaper",
    "window",
    "activity",
    "power",
    "display",
    "meminfo",
})

_TAG_RE = re.compile(r"^[A-Za-z0-9._][A-Za-z0-9._-]{0,39}$")
_PATH_SEG_RE = re.compile(r"^[A-Za-z0-9._@+~-]+$")
_REQ_ID_RE = re.compile(r"^req_[0-9a-f]{8}$")
_MARKER_RE = re.compile(r"(?:^|\n)\[\[TB371FC_DIAG_REQ:v1:([^\[\]\n:]+(?::[^\[\]\n]+)?):(req_[0-9a-f]{8})\]\]\s*$")


def _is_valid_path(path: str, *, is_file: bool) -> bool:
    if not path or len(path) > 180 or not path.startswith("/"):
        return False
    if any(c.isspace() for c in path) or "//" in path:
        return False
    if is_file:
        if path.endswith("/") or path == "/dev" or path.startswith("/dev/"):
            return False
    if path == "/":
        return not is_file
    for seg in path.strip("/").split("/"):
        if not seg or seg in (".", "..") or not _PATH_SEG_RE.fullmatch(seg):
            return False
    return True


def validate_spec(spec: str) -> Tuple[bool, str]:
    """Return (ok, normalized_spec_or_reason). Strict allowlist; never permits shell metacharacters."""
    if not isinstance(spec, str):
        return False, "empty"
    s = spec.strip()
    if not s or len(s) > 200 or any(c.isspace() for c in s):
        return False, "invalid_format"
    if s in PRESETS:
        return True, s
    if s.startswith("logcat:"):
        raw_tags = s[len("logcat:"):]
        if not raw_tags:
            return False, "empty_logcat_tags"
        tags = raw_tags.split(",")
        if not (1 <= len(tags) <= 8):
            return False, "too_many_tags"
        if any(not _TAG_RE.fullmatch(t) for t in tags):
            return False, "invalid_tag"
        return True, "logcat:" + ",".join(tags)
    if s.startswith("dumpsys:"):
        svc = s[len("dumpsys:"):]
        if svc not in ALLOWED_DUMPSYS:
            return False, "disallowed_dumpsys"
        return True, "dumpsys:" + svc
    if s.startswith("file:"):
        path = s[len("file:"):]
        if not _is_valid_path(path, is_file=True):
            return False, "invalid_path"
        return True, "file:" + path
    if s.startswith("ls:"):
        path = s[len("ls:"):]
        if not _is_valid_path(path, is_file=False):
            return False, "invalid_path"
        return True, "ls:" + path
    return False, "unknown_spec"


def resolve_request(arg: str) -> Tuple[bool, str]:
    """Resolve only an entire shortcut. Preserve exact case in tags and paths."""
    if not isinstance(arg, str):
        return False, "empty"
    name = arg.strip()
    return validate_spec(ALIASES.get(name.lower(), name))


def describe_spec(spec: str) -> str:
    ok, norm = validate_spec(spec)
    if not ok:
        return ""
    if norm in PRESETS:
        return PRESETS[norm]
    if norm.startswith("logcat:"):
        topic = next((label for _, label, wire in SHORTCUTS if wire == norm), "지정 태그")
        return f"{topic} 로그 ({norm[len('logcat:'):]})"
    if norm.startswith("dumpsys:"):
        return f"시스템 서비스 상태 ({norm[len('dumpsys:'):]})"
    if norm.startswith("file:"):
        return f"지정 파일 읽기 ({norm[len('file:'):]})"
    if norm.startswith("ls:"):
        return f"지정 폴더 목록 조회 ({norm[len('ls:'):]})"
    return norm


def build_request_reply(spec: str, req_id: Optional[str] = None) -> Tuple[str, str]:
    ok, norm = resolve_request(spec)
    if not ok:
        raise ValueError(f"Invalid diagnostic spec: {norm}")
    rid = req_id if (req_id and _REQ_ID_RE.fullmatch(req_id)) else f"req_{secrets.token_hex(4)}"
    desc = describe_spec(norm)
    note = ("문제를 재현한 직후 승인하면 현재 남아 있는 지정 태그의 로그를 조회합니다.\n"
            if norm.startswith("logcat:") else "")
    text = (
        "📋 개발자가 추가 진단 로그 수집을 요청했습니다.\n"
        f"· 요청 항목: {desc} (`{norm}`)\n"
        f"{note}자료에 개인정보가 포함될 수 있습니다. [승인 후 전송]을 누르면 이 문의에 첨부됩니다. 원치 않으면 [거절]을 눌러 주세요.\n"
        f"[[TB371FC_DIAG_REQ:v1:{norm}:{rid}]]"
    )
    return rid, text


def parse_marker(text: str) -> Optional[Tuple[str, str, str]]:
    """Test helper mirroring client-side parsing: returns (clean_text, spec, req_id) or None."""
    if not text:
        return None
    m = _MARKER_RE.search(text)
    if not m:
        return None
    ok, norm = validate_spec(m.group(1))
    if not ok:
        return None
    clean = text[:m.start()].strip()
    return clean, norm, m.group(2)


def help_text() -> str:
    shortcuts = "\n".join(
        f"- `{names.replace(' ', ' / ')}` → {label} ({wire.split(':')[0]})"
        for names, label, wire in SHORTCUTS
    )
    svcs = ", ".join(sorted(ALLOWED_DUMPSYS))
    return (
        "**추가 진단 요청** · 이 도움말은 티켓 내부에만 표시됩니다.\n"
        "예시 `!diag pen` 또는 `!diag 전류` · 한 번에 한 항목만 요청하며 사용자가 승인한 뒤 수집합니다.\n"
        f"{shortcuts}\n"
        "**직접 지정** · 전체 항목은 공백 없이 최대 200자입니다.\n"
        "- `!diag logcat:Tag1,Tag2` · 최대 8개, 각 1~40자. 재현 직후 남은 기록을 조회합니다.\n"
        f"- `!diag dumpsys:서비스` · `{svcs}`\n"
        "- `!diag file:/절대경로` · 최대 512 KiB\n"
        "- `!diag ls:/절대경로` · 최대 200개. 경로는 최대 180자입니다."
    )
