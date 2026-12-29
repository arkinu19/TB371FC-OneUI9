package com.idm.fotaagent.enabler.ui.userinit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Public release baseline format. Never accepts a path, a command, or device output. */
final class OtaPatchCatalogCore {
    static final int LIMIT=20*1024*1024;
    private static final Pattern CODE=Pattern.compile("[1-9][0-9]{0,8}");
    private static final Pattern NAME=Pattern.compile("R[1-9][0-9]{0,2}(?:\\.(?:0|[1-9][0-9]{0,2})){0,3}");
    private static final Pattern HEX=Pattern.compile("[0-9a-f]{64}");
    private static final Pattern EXTRA_KEY=Pattern.compile("[a-z0-9_]{1,64}");
    private static final int V5_MAX_EXTRA=512;
    enum Part {
        OTA_SYSTEM_APK("ota_system_apk","system/priv-app/FotaAgent/FotaAgent.apk"),
        AUDIO_BRIDGE("audio_bridge","system/bin/xgsi-bt-audio-bridge"),
        TOUCH_SERVICE("touch_service","system/bin/xgsi-sec-touchpad"),
        OTA_APPLY("ota_apply","system/bin/x810-ota-apply"),
        FRAMEWORK("framework","system/framework/framework.jar"),
        SYSTEM_SERVICES("system_services","system/framework/services.jar"),
        SAMSUNG_AUDIO_POLICY("samsung_audio_policy","system/etc/audio_policy_configuration_sec.xml"),
        BASE_AUDIO_POLICY("base_audio_policy","system/etc/audio_policy_configuration_base.xml"),
        DEVICE_HAL_MANIFEST("device_hal_manifest","vendor/etc/vintf/manifest.xml"),
        KEYLAYOUT("keylayout","system/usr/keylayout/Generic.kl"),
        PAIRED_KEYLAYOUT("paired_keylayout","system/usr/keylayout/Vendor_17ef_Product_6175.kl"),
        PAIRED_INPUT_CONFIG("paired_input_config","system/usr/idc/Vendor_17ef_Product_6175.idc"),
        WIRELESS_DISPLAY("wireless_display","system/lib64/libremotedisplay_wfd.so"),
        AUDIO_MIXER("audio_mixer","vendor/etc/mixer_paths_qrd.xml"),
        VULKAN_MANAGER("vulkan_manager","system/lib64/libvkmanager.so"),
        GAME_DRIVER("game_driver","system/priv-app/GameDriver-SM8550/GameDriver-SM8550.apk"),
        ZRAM_SCRIPT("zram_script","system/bin/xgsi-zram12g.sh"),
        DOLBY_EFFECTS_32("dolby_effects_32","vendor/lib/libeffects.so"),
        DOLBY_EFFECTS_64("dolby_effects_64","vendor/lib64/libeffects.so"),
        LEGACY_EFFECTS_64("legacy_effects_64","system/lib64/liblegacyeffects.so"),
        AUDIO_EFFECTS_COMMON("audio_effects_common","system/etc/audio_effects_common.conf"),
        COREFX_64("corefx_64","system/lib64/libcorefx.so"),
        ROTATION_BRIDGE("rotation_bridge","system/framework/x810-rotation-bridge.jar"),
        SSRM("ssrm","system/framework/ssrm.jar"),
        BIXBY_MENU("bixby_menu","system/etc/sysconfig/bixbyagent.xml"),
        TETHER_PERMISSIONS("tether_permissions","system/etc/permissions/GoogleNetworkStack_permissions.xml"),
        SEMWIFI("semwifi","system/framework/semwifi-service.jar");
        final String id,path;
        Part(String id,String relative){this.id=id;path="/"+relative;}
    }
    static final int V1_COUNT=16, V2_COUNT=23;
    enum Result { MATCH, DIFF, MISSING, ACCESS_DENIED, NO_BASELINE, READ_LIMIT, READ_FAILED, CHANGED, SIGNER_DIFF }
    static final String ACTIVE="ota_active_apk";
    final int code;
    final String release;
    final String archive;
    private final EnumMap<Part,String> hashes;
    private final Map<String,String> extras;
    OtaPatchCatalogCore(int code,String release,String archive,EnumMap<Part,String> hashes){
        this(code,release,archive,hashes,Collections.emptyMap());
    }
    OtaPatchCatalogCore(int code,String release,String archive,EnumMap<Part,String> hashes,Map<String,String> extras){
        this.code=code;this.release=release;this.archive=archive;this.hashes=hashes;
        this.extras=extras==null||extras.isEmpty()?Collections.emptyMap():Collections.unmodifiableMap(new LinkedHashMap<>(extras));
    }
    static boolean supported(int code,String name){
        if(code<=0||name==null||!NAME.matcher(name).matches())return false;
        String[] v=name.substring(1).split("\\.");
        int major=Integer.parseInt(v[0]);int minor=v.length<2?0:Integer.parseInt(v[1]);
        return major>8||major==8&&minor>=2;
    }
    static boolean isCode(String v){return v!=null&&CODE.matcher(v).matches();}
    static boolean isSha(String v){return v!=null&&HEX.matcher(v).matches();}
    static String sha(byte[] data)throws Exception{return hex(MessageDigest.getInstance("SHA-256").digest(data));}
    static String hex(byte[] data){
        char[] map="0123456789abcdef".toCharArray(),s=new char[data.length*2];
        for(int i=0;i<data.length;i++){int v=data[i]&255;s[i*2]=map[v>>>4];s[i*2+1]=map[v&15];}
        return new String(s);
    }
    String expected(Part f){return hashes.get(f);}
    String extra(String id){return extras.get(id);}
    Map<String,String> extras(){return extras;}
    static Result compare(String measured,String expected){
        return !isSha(measured)?Result.READ_FAILED:expected==null?Result.NO_BASELINE:
            !isSha(expected)?Result.READ_FAILED:measured.equals(expected)?Result.MATCH:Result.DIFF;
    }
    static String wire(Result value){return value.name().toLowerCase(Locale.ROOT);}
    static OtaPatchCatalogCore parse(byte[] data,int code,String name,String archive,String digest){
        return parse(data,code,name,archive,digest,null);
    }
    static OtaPatchCatalogCore parse(byte[] data,int code,String name,String archive,String digest,Map<String,String> expectedExtras){
        if(data==null||data.length<30||data.length>LIMIT||!supported(code,name)||!isSha(archive)||!isSha(digest))return null;
        try {
            if(!MessageDigest.isEqual(sha(data).getBytes(StandardCharsets.US_ASCII),digest.getBytes(StandardCharsets.US_ASCII)))return null;
            for(byte b:data)if(b!='\n'&&(b<0x20||b>0x7e))return null;
            String[] lines=new String(data,StandardCharsets.US_ASCII).split("\n",-1);
            Part[] parts=Part.values();
            int extra=0;
            int expectedCount;
            boolean v5=false;
            if("tb371fc.patch-catalog.v1".equals(lines[0]))expectedCount=V1_COUNT;
            else if("tb371fc.patch-catalog.v2".equals(lines[0]))expectedCount=V2_COUNT;
            else if("tb371fc.patch-catalog.v3".equals(lines[0]))expectedCount=26;
            else if("tb371fc.patch-catalog.v4".equals(lines[0])&&code>=28)expectedCount=parts.length;
            else if("tb371fc.patch-catalog.v5".equals(lines[0])&&code>=37){
                v5=true;
                expectedCount=parts.length;
                extra=lines.length-7-expectedCount;
                if(extra<=0||extra>V5_MAX_EXTRA)return null;
            }
            else return null;
            if((expectedExtras!=null&&!v5)||lines.length!=7+expectedCount+extra
                    ||!lines[1].equals("device=TB371FC")||!lines[2].equals("channel=official")
                    ||!lines[3].equals("version_code="+code)||!lines[4].equals("version_name="+name)
                    ||!lines[5].equals("archive_sha256="+archive)||!lines[lines.length-1].isEmpty())return null;
            EnumMap<Part,String> values=new EnumMap<>(Part.class);
            Set<String> partIds=v5?new HashSet<>(expectedCount*2):null;
            for(int i=0;i<expectedCount;i++){
                String prefix=parts[i].id+"=";String line=lines[6+i];
                if(!line.startsWith(prefix)||!isSha(line.substring(prefix.length())))return null;
                values.put(parts[i],line.substring(prefix.length()));
                if(partIds!=null)partIds.add(parts[i].id);
            }
            Map<String,String> parsedExtras=Collections.emptyMap();
            if(v5){
                LinkedHashMap<String,String> map=new LinkedHashMap<>(extra*2);
                for(int i=0;i<extra;i++){
                    String line=lines[6+expectedCount+i];
                    int eq=line.indexOf('=');
                    if(eq<=0)return null;
                    String key=line.substring(0,eq),val=line.substring(eq+1);
                    if(!EXTRA_KEY.matcher(key).matches()||!isSha(val)||partIds.contains(key)||map.put(key,val)!=null)return null;
                }
                if(expectedExtras==null&&ReleaseInfo.matches(code,name)){
                    expectedExtras=new LinkedHashMap<>();
                    for(String[] pin:R14Files.EXTRAS)expectedExtras.put(pin[0],pin[1]);
                }
                if(expectedExtras!=null){
                    if(expectedExtras.isEmpty()||map.size()!=expectedExtras.size())return null;
                    for(Map.Entry<String,String> pin:expectedExtras.entrySet()){
                        String want=pin.getValue(),got=map.get(pin.getKey());
                        if(!isSha(want)||got==null||!MessageDigest.isEqual(got.getBytes(StandardCharsets.US_ASCII),want.getBytes(StandardCharsets.US_ASCII)))return null;
                    }
                }
                parsedExtras=map;
            }
            return new OtaPatchCatalogCore(code,name,archive,values,parsedExtras);
        }catch(Exception ignored){return null;}
    }
}
