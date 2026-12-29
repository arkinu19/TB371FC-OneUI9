package com.idm.fotaagent.enabler.ui.userinit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DiagnosticSignals {
    enum Feature {SMART_VIEW,CONNECTIVITY,BLUETOOTH_AUDIO,MEDIA_CAMERA,EXTERNAL_DISPLAY,BIOMETRIC,PEN,OTA,BOOT_SYSTEM,WALLPAPER}
    enum Status {INPUT_NOT_REQUESTED,PERMISSION_NOT_GRANTED,STARTING,NO_MATCH_SCOPE_UNVERIFIED,OBSERVED,READER_FAILED,EARLY_EXIT,PLATFORM_DENIED}
    enum Value {NORMAL_OR_STAGE,FAILURE,DEAD_OBJECT,BAD_VALUE}
    static final class Rule {
        final String tag,event; final Feature feature; final Value value; final Pattern pattern;
        Rule(String tag,Feature feature,String event,Value value,String pattern){
            this.tag=tag;this.feature=feature;this.event=event;this.value=value;this.pattern=Pattern.compile(pattern);
        }
    }
    static final int MAX_LINE=768,MAX_EVENTS=2048,MAX_PER_FEATURE=1024,MAX_MS=180000;
    private static final Pattern LINE=Pattern.compile("^[VDIWEAF]/([A-Za-z0-9_.-]{1,48})[ ]*\\([0-9 ]{1,9}\\): (.{1,690})$");
    private static final Pattern DENIED=Pattern.compile("^(?:logcat: )?(?:(?:Unable|Failed) to (?:open|read)(?: [A-Za-z _/.'-]{0,76})?: )?(?:Permission denied|Operation not permitted)[.!]?$",Pattern.CASE_INSENSITIVE);
    static final List<Rule> RULES=Collections.unmodifiableList(Arrays.asList(
        new Rule("vold",Feature.BOOT_SYSTEM,"NTFS_UNSAFE",Value.FAILURE,"(?i)(?=.*ntfs).*(?:hibernated|unsafe state|unclean|not cleanly|logfile is not clean).*"),
        new Rule("vold",Feature.BOOT_SYSTEM,"NTFS_DIRTY",Value.FAILURE,"(?i)(?=.*ntfs).*(?:volume is dirty|volume dirty|dirty bit set|dirty volume).*"),
        new Rule("vold",Feature.BOOT_SYSTEM,"NTFS_RO",Value.NORMAL_OR_STAGE,"(?i)(?=.*ntfs).*(?:falling back to read-only|mounted read-only|mounted read only|mounting read-only|mounted ro|mounted with ro|read-only fallback).*"),
        new Rule("vold",Feature.BOOT_SYSTEM,"NTFS_RW",Value.NORMAL_OR_STAGE,"(?i)(?=.*ntfs).*(?:mounted read-write|mounted rw|mounted with rw).*"),
        new Rule("vold",Feature.BOOT_SYSTEM,"NTFS_ERROR",Value.FAILURE,"(?i)(?=.*ntfs).*(?:mount failed|failed to mount|failed to open|failed to load|i/o error|helper failed|exited with status 21|exited with code 21|failed with exit code|cannot mount).*"),
        new Rule("ntfs-3g",Feature.BOOT_SYSTEM,"NTFS_UNSAFE",Value.FAILURE,"(?i).*(?:hibernated|unsafe state|unclean|not cleanly|logfile is not clean).*"),
        new Rule("ntfs-3g",Feature.BOOT_SYSTEM,"NTFS_DIRTY",Value.FAILURE,"(?i).*(?:volume is dirty|volume dirty|dirty bit set|dirty volume).*"),
        new Rule("ntfs-3g",Feature.BOOT_SYSTEM,"NTFS_RO",Value.NORMAL_OR_STAGE,"(?i).*(?:falling back to read-only|mounted read-only|mounted read only|mounting read-only|mounted ro|mounted with ro|read-only fallback).*"),
        new Rule("ntfs-3g",Feature.BOOT_SYSTEM,"NTFS_RW",Value.NORMAL_OR_STAGE,"(?i).*(?:mounted read-write|mounted rw|mounted with rw).*"),
        new Rule("ntfs-3g",Feature.BOOT_SYSTEM,"NTFS_ERROR",Value.FAILURE,"(?i).*(?:mount failed|failed to mount|failed to open|failed to load|i/o error|helper failed|exited with status 21|exited with code 21|failed with exit code|cannot mount).*"),
        new Rule("TB14",Feature.BOOT_SYSTEM,"EARLY_START_SKIPPED",Value.FAILURE,"Early start skipped: [A-Za-z _-]{1,84} [(]waited [0-9]{1,5}[)]"),
        new Rule("TB14",Feature.BOOT_SYSTEM,"INPUT_BOOST_APPLIED",Value.NORMAL_OR_STAGE,"Input boost 480 ms"),
        new Rule("TB14Apex",Feature.BOOT_SYSTEM,"APEX_PRECHECK_INCOMPLETE",Value.FAILURE,"APEX precheck incomplete; retaining Android verification"),
        new Rule("TB14Apex",Feature.BOOT_SYSTEM,"APEX_CHECKED",Value.NORMAL_OR_STAGE,"APEX checked [0-9]{1,4} normal"),
        new Rule("TB14Apex",Feature.BOOT_SYSTEM,"APEX_RESTORED",Value.NORMAL_OR_STAGE,"APEX ueventd restored [a-z0-9-]{1,24} checked=[0-9]{1,4} polls=[0-9]{1,4}"),
        new Rule("TB14Apex",Feature.BOOT_SYSTEM,"APEX_MISMATCH",Value.FAILURE,"APEX mismatch [a-zA-Z0-9_:. -]{1,160}"),
        new Rule("TB14Art",Feature.BOOT_SYSTEM,"ART_CACHE_READY",Value.NORMAL_OR_STAGE,"Cache verified for next boot|Starting zygote with matching framework cache"),
        new Rule("TB14Art",Feature.BOOT_SYSTEM,"ART_CACHE_FALLBACK",Value.FAILURE,"Cache rollback failed|Previous start incomplete, using original cache|Cache unavailable, preserving original"),
        new Rule("TB14SELinux",Feature.BOOT_SYSTEM,"ION_LABEL_VERIFIED",Value.NORMAL_OR_STAGE,"verified ION label on R13"),
        new Rule("TB14SELinux",Feature.BOOT_SYSTEM,"ION_LABEL_FAILED",Value.FAILURE,"ION label verification failed"),
        new Rule("TB14SELinux",Feature.BOOT_SYSTEM,"POLICY_FALLBACK",Value.FAILURE,"the last start did not finish, Permissive this time|three failed starts, staying Permissive|start took too long, back to Permissive|restorecon failed|labels not applied|compile failed|load failed|files unavailable|policy error"),
        new Rule("TB14Net",Feature.CONNECTIVITY,"NETWORK_STATS_READY",Value.NORMAL_OR_STAGE,"Traffic counters started|Local network events ready [(][A-Za-z0-9_.-]{1,48}[)]"),
        new Rule("TB14Net",Feature.CONNECTIVITY,"NETWORK_STATS_FAILED",Value.FAILURE,"Traffic counters not started|Module file not mounted|Module file not prepared"),
        new Rule("TB14Vpp",Feature.MEDIA_CAMERA,"VPP_RECOVERED",Value.NORMAL_OR_STAGE,"OTA recovered [0-9]{1,10} [0-9]{1,10}|already normal [0-9]{1,10}"),
        new Rule("TB14Vpp",Feature.MEDIA_CAMERA,"VPP_ROUTE_FAILED",Value.FAILURE,"restart failed|normal route not confirmed|unknown route, skipped"),
        new Rule("BpfLoader-rs",Feature.BOOT_SYSTEM,"BPF_LOAD_ERROR",Value.FAILURE,"(?:Error when loading|Failed to load) [^\\p{Cc}\\p{Cf}]{1,360}"),
        new Rule("bpfloader",Feature.BOOT_SYSTEM,"BPF_LOAD_ERROR",Value.FAILURE,"(?:Error when loading|Failed to load) [^\\p{Cc}\\p{Cf}]{1,360}"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"RTSP_LISTENING",Value.NORMAL_OR_STAGE,"Listening for RTSP connection on [0-9.:\\[\\]a-fA-F]{3,76}"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"RTSP_STOPPED",Value.NORMAL_OR_STAGE,"Stopped listening for RTSP connection on [0-9.:\\[\\]a-fA-F]{3,76}"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"ACCOUNT_PREPARATION_FAILED",Value.FAILURE,"setPreparedAccountPin with (?:SmartThings Device ID|IRK), onFailure"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"ACCOUNT_PREPARATION_OK",Value.NORMAL_OR_STAGE,"setPreparedAccountPin with (?:SmartThings Device ID|IRK), onSuccess"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"HDCP_FAILED",Value.FAILURE,"HDCP connection error"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"HDCP_UNAVAILABLE",Value.FAILURE,"HDCP Key is no written"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"RTSP_TIMEOUT",Value.FAILURE,"Timed out waiting for Wifi display RTSP connection(?:(?: after [0-9]{1,4} seconds)?[.]?| after 30 seconds: [^\\p{Cc}\\p{Cf}]{0,140})"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"DISPLAY_SESSION_CONNECTED",Value.NORMAL_OR_STAGE,"Opened RTSP connection with Wifi display:[^\\p{Cc}\\p{Cf}]{0,250}"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"DISPLAY_SESSION_CLOSED",Value.NORMAL_OR_STAGE,"Closed RTSP connection with Wifi display:[^\\p{Cc}\\p{Cf}]{0,250}"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"DISPLAY_DISCONNECTED_CALLBACK",Value.NORMAL_OR_STAGE,"onDisplayDisconnected"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"DISPLAY_ERROR_CALLBACK",Value.FAILURE,"onDisplayError"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"DISPLAY_CONNECTION_TIMEOUT",Value.FAILURE,"Timed out waiting for Wifi display connection after 30 seconds: [^\\p{Cc}\\p{Cf}]{0,250}"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"DISPLAY_PLAYBACK_FAILED",Value.FAILURE,"Playback session initialization failed or died[.]?"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"RTSP_SINK_TIMEOUT",Value.FAILURE,"RTSP sink request/response time out[.]?"),
        new Rule("WifiDisplayController",Feature.SMART_VIEW,"RTSP_CONNECTION_LOST",Value.FAILURE,"Lost RTSP connection with Wifi display due to error -?[0-9]{1,5}: [^\\p{Cc}\\p{Cf}]{0,250}"),
        new Rule("WifiP2pService",Feature.CONNECTIVITY,"P2P_KEY_REUSE_FAILED",Value.FAILURE,"(?:P2P-PERSISTENT-PSK-FAIL(?: [A-Za-z0-9=:_-]{1,128})?|PSK_FAILURE)"),
        new Rule("WifiP2pService",Feature.CONNECTIVITY,"P2P_APPROVAL_REQUESTED",Value.NORMAL_OR_STAGE,"Received invitation - Send (?:WPS PIN or WFD R2 PIN/Password|WPS PIN) event to the approver ?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_GROUP_READY",Value.NORMAL_OR_STAGE,"P2P-GROUP-STARTED [ -~]{1,250}"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_GROUP_REMOVED",Value.NORMAL_OR_STAGE,"P2P-GROUP-REMOVED [ -~]{1,180}"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_GROUP_FAILED",Value.FAILURE,"P2P-GROUP-FORMATION-FAILURE(?: reason=[A-Z_]{1,30})?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_GROUP_NEGOTIATED",Value.NORMAL_OR_STAGE,"P2P-GO-NEG-SUCCESS(?: [ -~]{1,128})?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_NEGOTIATION_FAILED",Value.FAILURE,"P2P-GO-NEG-FAILURE(?: status=[0-9]{1,3})?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"WIFI_ASSOCIATION_REJECTED",Value.FAILURE,"CTRL-EVENT-ASSOC-REJECT(?: [ -~]{1,180})?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"WIFI_AUTHENTICATION_REJECTED",Value.FAILURE,"CTRL-EVENT-AUTH-REJECT(?: [ -~]{1,180})?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_WPS_ACCEPTED",Value.NORMAL_OR_STAGE,"WPS-SUCCESS"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"P2P_WPS_REJECTED",Value.FAILURE,"WPS-FAIL(?: [ -~]{1,128})?"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"WIFI_LINK_CONNECTED",Value.NORMAL_OR_STAGE,"CTRL-EVENT-CONNECTED [ -~]{1,180}"),
        new Rule("wpa_supplicant",Feature.CONNECTIVITY,"WIFI_LINK_DISCONNECTED",Value.NORMAL_OR_STAGE,"CTRL-EVENT-DISCONNECTED [ -~]{1,180}"),
        new Rule("WFDSource",Feature.SMART_VIEW,"RTSP_SETUP_SEEN",Value.NORMAL_OR_STAGE,"(?:Received|received) RTSP SETUP(?: request)?[.]?"),
        new Rule("WFDSource",Feature.SMART_VIEW,"RTSP_PLAY_SEEN",Value.NORMAL_OR_STAGE,"(?:Received|received) RTSP PLAY(?: request)?[.]?"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_SETUP_SEEN",Value.NORMAL_OR_STAGE,"(?:Received RTSP SETUP(?: request)?[.]?|==> SETUP Request from Sink-->Source = '[^\\p{Cc}\\p{Cf}]{0,620})"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_PLAY_SEEN",Value.NORMAL_OR_STAGE,"Received (?:RTSP )?PLAY request[.]?(?:---mPlaybackSessionEstablished=[01])?"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_PLAY_INVALID_STATE",Value.FAILURE,"Received PLAY request but we're in state [0-9]{1,3}"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_TEARDOWN_SEEN",Value.NORMAL_OR_STAGE,"Received (?:RTSP )?TEARDOWN request[.]?"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_TEARDOWN_SENT",Value.NORMAL_OR_STAGE,"==> Sending TEARDOWN Request '[^\\p{Cc}\\p{Cf}]{0,620}"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_TEARDOWN_SEND_FAILED",Value.FAILURE,"TEARDOWN send failed with result -?[0-9]{1,10} \\([^\\p{Cc}\\p{Cf}]{0,160}\\)"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_PLAY_TIMEOUT",Value.FAILURE,"(?:onDisplayError \\()?sink request message timed out, method : PLAY\\)?[.]?"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_SETUP_TIMEOUT",Value.FAILURE,"(?:onDisplayError \\()?sink request message timed out, method : SETUP\\)?[.]?"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_TEARDOWN_TIMEOUT",Value.FAILURE,"(?:TEARDOWN trigger timed out, forcing disconnection[.]|(?:onDisplayError \\()?sink request message timed out, method : TEARDOWN\\)?[.]?)"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_SINK_TIMEOUT",Value.FAILURE,"(?:onDisplayError \\()?sink (?:request|response) message timed out(?:, method : [A-Z_]{1,40})?\\)?[.]?"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_SETUP_DEFERRED_FOR_HDCP",Value.NORMAL_OR_STAGE,"Deferring SETUP (?:Request until HDCP completes|trigger until HDCP initialization completes)"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"RTSP_PLAY_DEFERRED",Value.NORMAL_OR_STAGE,"deferring PLAY request until (?:HDCP initialization completes|session established)[.]"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"HDCP_TIMEOUT",Value.FAILURE,"HDCP connection timeout received[.]"),
        new Rule("WifiDisplaySource",Feature.SMART_VIEW,"HDCP_AUTHENTICATED",Value.NORMAL_OR_STAGE,"HDCP authentication is success"),
        new Rule("WFDNetworkSession",Feature.SMART_VIEW,"WFD_SOCKET_FAILED",Value.FAILURE,"Failed to start WFDNetworkSession: -?[0-9]{1,5}"),
        new Rule("XgsiBtAudioBridge",Feature.BLUETOOTH_AUDIO,"BT_AUDIO_PROVIDER_DEAD",Value.DEAD_OBJECT,"(?:HIDL startSession transact failed: -32(?: \\(stale provider, refreshing\\))?|HIDL openProvider\\(type=[0-9]{1,3}\\) transact failed: -32(?: \\(stale provider, retrying\\))?)"),
        new Rule("XgsiBtAudioBridge",Feature.BLUETOOTH_AUDIO,"BT_BRIDGE_STARTED",Value.NORMAL_OR_STAGE,"Starting XgsiBtAudioBridge \\(AIDL V2 <-> HIDL 2[.]0\\)[.][.][.]"),
        new Rule("BluetoothManagerService",Feature.BLUETOOTH_AUDIO,"BT_SERVICE_CONNECTED",Value.NORMAL_OR_STAGE,"(?:Bluetooth|Adapter) service connected[.]?"),
        new Rule("BluetoothManagerService",Feature.BLUETOOTH_AUDIO,"BT_SERVICE_DISCONNECTED",Value.FAILURE,"(?:Bluetooth|Adapter) service disconnected[.]?"),
        new Rule("CameraService",Feature.MEDIA_CAMERA,"CAMERA_SERVER_DIED",Value.FAILURE,"CameraService (?:died|server died)[.]?"),
        new Rule("CameraService",Feature.MEDIA_CAMERA,"CAMERA_PROVIDER_DIED",Value.FAILURE,"Camera provider (?:HAL )?(?:died|has died)[.]?"),
        new Rule("MediaCodec",Feature.MEDIA_CAMERA,"MEDIA_CODEC_SERVICE_DIED",Value.DEAD_OBJECT,"Codec reported err 0xffffffe0(?:, actionCode [0-9]+, while in state [0-9]+(?:/[A-Z_]+)?)?"),
        new Rule("MediaCodec",Feature.MEDIA_CAMERA,"MEDIA_CODEC_STATUS",Value.BAD_VALUE,"Codec reported err 0xffffffea(?:, actionCode [0-9]+, while in state [0-9]+(?:/[A-Z_]+)?)?"),
        new Rule("CCodec",Feature.MEDIA_CAMERA,"MEDIA_CODEC_BAD_VALUE",Value.BAD_VALUE,"(?:configure|setParameters) (?:failed|returned) (?:BAD_VALUE|\\(BAD_VALUE\\))"),
        new Rule("WiredAccessoryManager",Feature.EXTERNAL_DISPLAY,"WIRED_AUDIO_EVENT",Value.NORMAL_OR_STAGE,"notifyWiredAccessoryChanged(?:[: ,][ -~]{1,160})?"),
        new Rule("ExternalDisplayUtils",Feature.EXTERNAL_DISPLAY,"EXTERNAL_DISPLAY_LINK",Value.NORMAL_OR_STAGE,"(?:DisplayPort|HDMI) (?:connected|disconnected)"),
        new Rule("TbFaceRefresh",Feature.BIOMETRIC,"FACE_REFRESH_REQUEST",Value.NORMAL_OR_STAGE,"biometric options refresh requested"),
        new Rule("TbFaceRefresh",Feature.BIOMETRIC,"FACE_REFRESH_ERROR",Value.FAILURE,"refresh unavailable"),
        new Rule("FcstFaceSettings",Feature.BIOMETRIC,"FACE_SETTINGS_OPENED",Value.NORMAL_OR_STAGE,"(?:onCreate|onResume)(?:\\(\\))?"),
        new Rule("FaceService",Feature.BIOMETRIC,"FACE_AIDL_DECLARED_NONE",Value.NORMAL_OR_STAGE,"After:getDeclaredInstances: a[.]length=0"),
        new Rule("FaceService",Feature.BIOMETRIC,"FACE_AIDL_DECLARED_PRESENT",Value.NORMAL_OR_STAGE,"After:getDeclaredInstances: a[.]length=[1-9][0-9]?"),
        new Rule("FaceProvider",Feature.BIOMETRIC,"FACE_HIDL_SELECTED",Value.NORMAL_OR_STAGE,"Adding HIDL configs[.]?"),
        new Rule("FaceProvider",Feature.BIOMETRIC,"FACE_AIDL_SELECTED",Value.NORMAL_OR_STAGE,"Adding AIDL configs[.]?"),
        new Rule("BiometricScheduler",Feature.BIOMETRIC,"BIOMETRIC_SCHEDULER_HELD",Value.FAILURE,"Cannot start next operation[.]?"),
        new Rule("FaceService",Feature.BIOMETRIC,"FACE_HAL_DIED",Value.DEAD_OBJECT,"(?:Face HAL|HAL) (?:died|died[.]|service died)"),
        new Rule("FingerprintService",Feature.BIOMETRIC,"FINGERPRINT_HAL_DIED",Value.DEAD_OBJECT,"(?:Fingerprint HAL|HAL) (?:died|died[.]|service died)"),
        new Rule("FingerprintProvider",Feature.BIOMETRIC,"FINGERPRINT_PROVIDER_STARTED",Value.NORMAL_OR_STAGE,"Adding (?:AIDL|HIDL) configs[.]?"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_ATTACHED",Value.NORMAL_OR_STAGE,"CTN730 pen attached \\(attached 0->1, cs=[0-9]{1,3}, lvl=[0-9]{1,3}\\)"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_DETACHED",Value.NORMAL_OR_STAGE,"CTN730 pen detached \\(attached 1->0, cs=[0-9]{1,3}, prevCs=[0-9]{1,3}, prevLvl=[0-9]{1,3}\\); scheduling stylus re-enable"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_SIGNAL_LOST",Value.FAILURE,"kmsg pen_lost detected; scheduling stylus verification"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_RECOVERY_ATTEMPTED",Value.NORMAL_OR_STAGE,"kmsg NVT 0x7B failed/ignored while detached; scheduling recovery"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_KERNEL_LOG_UNAVAILABLE",Value.FAILURE,"open\\(/dev/kmsg\\) failed: [^\\p{Cc}\\p{Cf}]{1,100} \\(using sysfs polling only\\)"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_MODE_APPLIED",Value.NORMAL_OR_STAGE,"Stylus pen mode applied \\([A-Za-z0-9 _-]{1,50}\\): (?:0|1)"),
        new Rule("XgsiDisplayColor",Feature.PEN,"PEN_RECOVERY_ATTEMPTED",Value.NORMAL_OR_STAGE,"Recovering stale kernel is_pen_chargering \\([A-Za-z0-9 _-]{1,50}\\): toggling ctn730 enable 0->1"),
        new Rule("TB371FCOtaCheck",Feature.OTA,"OTA_UPDATE_PUSH_CHECK",Value.NORMAL_OR_STAGE,"OTA manifest check requested by FCM for track=(?:official|test)"),
        new Rule("TB371FCOtaCheck",Feature.OTA,"OTA_VERSION_CHECKED",Value.NORMAL_OR_STAGE,"Checked OTA: installed=[0-9]{1,9} latest=[0-9]{1,9} lastNotified=-?[0-9]{1,9}"),
        new Rule("TB371FCBugReport",Feature.OTA,"OTA_REPORT_SEND_FAILED",Value.FAILURE,"Bug report relay failed: (?:Status|IOException|SocketTimeoutException|UnknownHostException|SSLException|SSLHandshakeException|Limit)"),
        new Rule("TB371FCBugReport",Feature.OTA,"OTA_TARGETED_DIAG_SEND_FAILED",Value.FAILURE,"Targeted diag relay failed: [A-Za-z][A-Za-z0-9]{0,59}: [^\\p{Cc}\\p{Cf}]{0,420}"),
        new Rule("X810LocalOTA",Feature.BOOT_SYSTEM,"OTA_OVERLAY_MOUNTED",Value.NORMAL_OR_STAGE,"Mounted OTA overlay: /[A-Za-z0-9_./-]{1,165}"),
        new Rule("X810LocalOTA",Feature.BOOT_SYSTEM,"DIAGNOSTIC_DAEMON_LAUNCHED",Value.NORMAL_OR_STAGE,"Exec xgsi-display-color \\([a-f0-9]{16}\\)"),
        new Rule("XgsiDisplayColor",Feature.BOOT_SYSTEM,"PEN_MONITOR_STARTED",Value.NORMAL_OR_STAGE,"Pen & CTN730 monitor thread started"),
        new Rule("WallpaperManagerService",Feature.WALLPAPER,"WALLPAPER_SERVICE_DISCONNECTED",Value.FAILURE,"(?:Wallpaper service disconnected|Wallpaper service crashed)(?:[: ,][ -~]{1,170})?"),
        new Rule("AndroidRuntime",Feature.BOOT_SYSTEM,"JAVA_CRASH_SEEN",Value.FAILURE,"FATAL EXCEPTION: [A-Za-z0-9_. :/-]{1,100}"),
        new Rule("Watchdog",Feature.BOOT_SYSTEM,"SYSTEM_WATCHDOG",Value.FAILURE,"(?:Watchdog killing system process|\\*\\*\\* WATCHDOG KILLING SYSTEM PROCESS:)[ -~]{0,160}|!@\\*\\*\\* WATCHDOG KILLING SYSTEM PROCESS: [^\\p{Cc}\\p{Cf}]{0,140}"),
        new Rule("XgsiBtAudioBridge",Feature.BLUETOOTH_AUDIO,"BT_AUDIO_SESSION_STATUS_OK",Value.NORMAL_OR_STAGE,"HIDL startSession result: hidlSt=0 btSt=0"),
        new Rule("XgsiBtAudioBridge",Feature.BLUETOOTH_AUDIO,"BT_AUDIO_FACTORY_BOUND",Value.NORMAL_OR_STAGE,"Connected to HIDL 2[.]0 IBluetoothAudioProvidersFactory/default! \\(handle=[0-9]{1,9}\\)"),
        new Rule("HDCPEncryptHandler",Feature.SMART_VIEW,"HDCP_AUTHENTICATED",Value.NORMAL_OR_STAGE,"HDCP authentication is success"),
        new Rule("WFDSource",Feature.SMART_VIEW,"HDCP_TIMEOUT",Value.FAILURE,"HDCP connection timeout received[.]"),
        new Rule("WFDSource",Feature.SMART_VIEW,"HDCP_AUTHENTICATED",Value.NORMAL_OR_STAGE,"HDCP authentication is success"),
        new Rule("XgsiDisplayColor",Feature.EXTERNAL_DISPLAY,"USB_MODE_REQUESTED",Value.NORMAL_OR_STAGE,"USB config requested: '(?:mtp|mtp,adb|ptp|ptp,adb|none|adb|rndis|rndis,adb)' \\(udc=[A-Za-z0-9._-]{1,64}\\)"),
        new Rule("XgsiDisplayColor",Feature.EXTERNAL_DISPLAY,"USB_STATE_APPLIED",Value.NORMAL_OR_STAGE,"USB state -> (?:none|'[a-z0-9_,]{1,40}' \\(links=[0-9]{1,3}\\))")
    ));
    private static final Map<String,List<Rule>> INDEX=new LinkedHashMap<>();
    static {for(Rule r:RULES)INDEX.computeIfAbsent(r.tag,key->new ArrayList<>()).add(r);}
    static String[] filterSpecs(){
        ArrayList<String> out=new ArrayList<>();
        for(String tag:INDEX.keySet())out.add(tag+":V");
        out.add("*:S");return out.toArray(new String[0]);
    }
    static boolean denied(String s){return s!=null&&s.length()<128&&DENIED.matcher(s).matches();}
    static Rule classify(String line){
        if(line==null||line.length()>MAX_LINE)return null;
        Matcher m=LINE.matcher(line); if(!m.matches())return null;
        List<Rule> choices=INDEX.get(m.group(1)); if(choices==null)return null;
        for(Rule r:choices)if(r.pattern.matcher(line).region(m.start(2),m.end(2)).matches())return r;
        return null;
    }
    static final class Event {
        final Rule rule; final long elapsed;
        Event(Rule r,long ms){rule=r;elapsed=ms;}
    }
    static final class Bag {
        private final ArrayList<Event> events=new ArrayList<>();
        private final EnumMap<Feature,Integer> counts=new EnumMap<>(Feature.class);
        private final EnumMap<Feature,Integer> droppedByFeature=new EnumMap<>(Feature.class);
        private int droppedOutsideWindow;
        private int droppedAtFeatureLimit;
        private int droppedAtTotalLimit;

        boolean add(Rule r,long elapsed){
            if(r==null)return false;
            int featureCount=count(r.feature);
            if(elapsed<0||elapsed>MAX_MS||events.size()>=MAX_EVENTS||featureCount>=MAX_PER_FEATURE){
                droppedByFeature.merge(r.feature,1,Integer::sum);
                if(elapsed<0||elapsed>MAX_MS)droppedOutsideWindow++;
                else if(events.size()>=MAX_EVENTS)droppedAtTotalLimit++;
                else droppedAtFeatureLimit++;
                return false;
            }
            counts.put(r.feature,featureCount+1);
            events.add(new Event(r,elapsed)); return true;
        }
        List<Event> copy(){return new ArrayList<>(events);}
        int count(Feature f){return counts.getOrDefault(f,0);}
        int dropped(){return droppedOutsideWindow+droppedAtFeatureLimit+droppedAtTotalLimit;}
        int dropped(Feature f){return droppedByFeature.getOrDefault(f,0);}
        int droppedOutsideWindow(){return droppedOutsideWindow;}
        int droppedAtFeatureLimit(){return droppedAtFeatureLimit;}
        int droppedAtTotalLimit(){return droppedAtTotalLimit;}
    }
}
