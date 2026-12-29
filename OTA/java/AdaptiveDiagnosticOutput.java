package com.idm.fotaagent.enabler.ui.userinit;

import android.app.ActivityManager;
import android.content.Context;
import android.os.PowerManager;
import android.os.UserManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Adapter plus final export checks. App input capabilities and meanings are fixed in code. */
final class AdaptiveDiagnosticOutput {
    private interface Probe {Object read();}
    private static void probe(JSONObject out,AdaptiveDiagnosticCore.Field key,Probe read){
        Object state;
        try{state=read.read();if(state==null)state="unsupported";}
        catch(SecurityException denied){state="restricted";}
        catch(RuntimeException failure){state="failed";}
        LocalDiagnosticSnapshot.put(out,key.id,state);
    }
    static JSONObject supplement(Context c,JSONObject observations){
        probe(observations,AdaptiveDiagnosticCore.Field.SYSTEM_POWER_SAVE,()->{
            PowerManager x=c.getSystemService(PowerManager.class);return x==null?null:x.isPowerSaveMode();
        });
        probe(observations,AdaptiveDiagnosticCore.Field.SYSTEM_INTERACTIVE,()->{
            PowerManager x=c.getSystemService(PowerManager.class);return x==null?null:x.isInteractive();
        });
        probe(observations,AdaptiveDiagnosticCore.Field.SYSTEM_THERMAL,()->{
            PowerManager x=c.getSystemService(PowerManager.class);return x==null?null:x.getCurrentThermalStatus();
        });
        probe(observations,AdaptiveDiagnosticCore.Field.SYSTEM_LOW_MEMORY,()->{
            ActivityManager x=c.getSystemService(ActivityManager.class);
            if(x==null)return null;
            ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();x.getMemoryInfo(m);
            return m.lowMemory;
        });
        probe(observations,AdaptiveDiagnosticCore.Field.SYSTEM_USER_STORAGE_AVAILABLE,()->{
            UserManager x=c.getSystemService(UserManager.class);return x==null?null:x.isUserUnlocked();
        });
        return new JSONObject(frame(observations).values());
    }
    static AdaptiveDiagnosticCore.Frame frame(JSONObject raw){
        Map<String,Object> input=new LinkedHashMap<>();
        if(raw!=null)for(AdaptiveDiagnosticCore.Field f:AdaptiveDiagnosticCore.Field.values()){
            Object v=raw.opt(f.id); if(v!=JSONObject.NULL)input.put(f.id,v);
        }
        return new AdaptiveDiagnosticCore.Frame(input);
    }
    static JSONObject normalized(JSONObject state){return new JSONObject(frame(state).values());}
    static JSONObject support(AdaptiveDiagnosticCore.Ledger ledger){return new JSONObject(ledger.explain());}
    private static final String[] IMPORTANCE={"permission_not_granted","starting","no_match_scope_unverified","observed",
        "reader_failed","early_exit","platform_denied","not_requested"};
    private static boolean allow(String s,String[] options){for(String x:options)if(x.equals(s))return true;return false;}
    private static String fixed(String s,String[] options,String fallback){for(String x:options)if(x.equals(s))return x;return fallback;}
    private static int boundedInt(Object value,int min,int max,int fallback){
        if(!(value instanceof Integer)&&!(value instanceof Long))return fallback;
        long n=((Number)value).longValue();return n>=min&&n<=max?(int)n:fallback;
    }
    static int elapsed(long n){return (int)Math.min(AdaptiveDiagnosticCore.MAX_MS,Math.max(0,n));}
    static final class Timeline {
        final JSONArray events;
        final JSONObject access;
        Timeline(JSONArray e,JSONObject a){events=e;access=a;}
    }
    static Timeline timeline(JSONArray states,DiagnosticLogCapture.Report logs,long elapsed){
        int last=elapsed(elapsed);
        ArrayList<JSONObject> rows=new ArrayList<>();
        for(int i=0;i<states.length()&&i<AdaptiveDiagnosticCore.MAX_SAMPLES;i++){
            JSONObject row=states.optJSONObject(i);
            if(row==null||row.optJSONObject("state")==null)continue;
            int at=boundedInt(row.opt("elapsed_ms"),0,last,-1);if(at<0)continue;
            JSONObject next=new JSONObject();
            LocalDiagnosticSnapshot.put(next,"elapsed_ms",at);
            LocalDiagnosticSnapshot.put(next,"state",normalized(row.optJSONObject("state")));
            rows.add(next);
        }
        Map<String,Integer> counts=new LinkedHashMap<>();
        for(DiagnosticSignals.Feature f:DiagnosticSignals.Feature.values())counts.put(AdaptiveDiagnosticCore.word(f),0);
        int accepted=0,appFamily=0,rejected=logs==null?0:Math.max(0,logs.signals.length()-DiagnosticSignals.MAX_EVENTS);
        if(logs!=null)for(int i=0,cap=Math.min(logs.signals.length(),DiagnosticSignals.MAX_EVENTS);i<cap;i++){
            JSONObject row=logs.signals.optJSONObject(i);
            int at=row==null?-1:boundedInt(row.opt("elapsed_ms"),0,last,-1);
            if(at<0){rejected++;continue;}
            DiagnosticSignals.Rule found=null;
            for(DiagnosticSignals.Rule r:DiagnosticSignals.RULES){
                if(r.event.equals(row.optString("event"))&&AdaptiveDiagnosticCore.word(r.feature).equals(row.optString("feature"))&&
                   AdaptiveDiagnosticCore.word(r.value).equals(row.optString("result"))){found=r;break;}
            }
            if(found==null){rejected++;continue;}
            String type=AdaptiveDiagnosticCore.word(found.feature);
            int used=counts.get(type);
            if(used>=DiagnosticSignals.MAX_PER_FEATURE){rejected++;continue;}
            counts.put(type,used+1);accepted++;
            if(found.feature==DiagnosticSignals.Feature.OTA)appFamily++;
            JSONObject next=new JSONObject();
            LocalDiagnosticSnapshot.put(next,"elapsed_ms",at);
            LocalDiagnosticSnapshot.put(next,"feature",type);
            LocalDiagnosticSnapshot.put(next,"event",found.event);
            LocalDiagnosticSnapshot.put(next,"result",AdaptiveDiagnosticCore.word(found.value));
            rows.add(next);
        }
        rows.sort(Comparator.comparingLong(o->o.optLong("elapsed_ms",0)));
        JSONArray result=new JSONArray();for(JSONObject row:rows)result.put(row);
        JSONObject summary=new JSONObject();
        String stream=logs==null?"not_requested":fixed(logs.scope.optString("stream_state"),IMPORTANCE,"not_observed");
        LocalDiagnosticSnapshot.put(summary,"stream_state",stream);
        LocalDiagnosticSnapshot.put(summary,"system_visibility","not_verified");
        LocalDiagnosticSnapshot.put(summary,"evidence_scope",accepted==0?"no_matching_event":
            accepted==appFamily?"app_family_only_seen":"more_than_app_family_seen_unverified");
        LocalDiagnosticSnapshot.put(summary,"accepted_events",accepted);
        LocalDiagnosticSnapshot.put(summary,"events_rejected_by_export_gate",rejected);
        LocalDiagnosticSnapshot.put(summary,"events_dropped_in_reader",logs==null?0:boundedInt(logs.scope.opt("typed_events_dropped"),0,Integer.MAX_VALUE,0));
        LocalDiagnosticSnapshot.put(summary,"feature_counts",new JSONObject(counts));
        return new Timeline(result,summary);
    }
    private static final String[] PATCH_RESULTS={"match","diff","not_observed","not_observed_budget","not_observed_type_or_size","missing",
      "stale_or_changed","signer_diff","known_previous_qa","observed_unpinned","qa_running_not_stock","match_same_signed_active_system_bytes",
      "diff_active_system_bytes","access_denied","no_baseline","read_limit","read_failed","changed"};
    private static final String[] ORIGINS={"not_observed","overlay_mount","individual_mount","subtree_mount","base_mount"};
    static JSONObject patchOnly(JSONObject raw){
        JSONObject out=new JSONObject();JSONArray safe=new JSONArray();
        Set<String> ids=new HashSet<>();
        for(OtaPatchCatalogCore.Part component:OtaPatchCatalogCore.Part.values())ids.add(component.id);
        ids.add("ota_active_apk");ids.add("qa05_wake");ids.add("qa05_pen");ids.add("r11_pen");ids.add("r11_wake");
        ids.add("r14_game_manager");ids.add("r14_wakeup_keylayout");ids.add("r14_hdcp_client");ids.add("r14_camera_dl_interface");
        for(String[] file:R14Files.ALL)ids.add(file[0]);
        JSONArray list=raw.optJSONArray("items");
        if(list!=null)for(int i=0;i<list.length()&&i<OtaPatchCatalogDevice.MAX_ITEMS;i++){
            JSONObject row=list.optJSONObject(i);if(row==null)continue;
            String id=row.optString("id");
            String key=null;for(String known:ids)if(known.equals(id)){key=known;break;}
            if(key==null)continue;
            JSONObject file=new JSONObject();
            LocalDiagnosticSnapshot.put(file,"id",key);
            LocalDiagnosticSnapshot.put(file,"result",fixed(row.optString("result"),PATCH_RESULTS,"not_observed"));
            LocalDiagnosticSnapshot.put(file,"origin",fixed(row.optString("origin"),ORIGINS,"not_observed"));
            LocalDiagnosticSnapshot.put(file,"effective_origin",fixed(row.optString("effective_origin"),
                new String[]{"package_update","system_path"},"not_observed"));
            safe.put(file);
        }
        LocalDiagnosticSnapshot.put(out,"items",safe);
        LocalDiagnosticSnapshot.put(out,"catalog",fixed(raw.optString("catalog"),new String[]{"official_online","verified_cache","r11_local","r11_invalid","qa05_local","qa05_partial",
            "no_baseline","version_unknown","device_unsupported","baseline_rejected","network_unavailable","installation_changed"},"not_observed"));
        LocalDiagnosticSnapshot.put(out,"installed_ota_record",fixed(raw.optString("installed_ota_record"),new String[]{"supported_release",
            "older_or_test_release"},"not_observed"));
        if(raw.has("kernel_kind"))LocalDiagnosticSnapshot.put(out,"kernel_kind",fixed(raw.optString("kernel_kind"),
            new String[]{"ORIGINAL","NONROOT","KSU","UNKNOWN"},"UNKNOWN"));
        String series=raw.optString("kernel_series");
        if(series.matches("v[1-9][0-9]{0,4}(?:[.][0-9]{1,4}){0,2}"))LocalDiagnosticSnapshot.put(out,"kernel_series",series);
        int sdk=boundedInt(raw.opt("sdk"),31,60,-1);
        if(sdk>=0)LocalDiagnosticSnapshot.put(out,"sdk",sdk);
        for(String b:new String[]{"kernel_optimized","device_catalog_match","ota_package_signer_expected","ota_process_has_diag_qa",
          "ota_running_source_matches_package_manager","ota_package_has_splits","audio_outputs_are_availability_only","extra_restart_needed"}){
            Object v=raw.opt(b);if(v instanceof Boolean)LocalDiagnosticSnapshot.put(out,b,v);
        }
        LocalDiagnosticSnapshot.put(out,"ota_process_executable",fixed(raw.optString("ota_process_executable"),
            new String[]{"app_process64","app_process32","other_or_stale"},"not_observed"));
        for(String k:new String[]{"other_process_mapped_bytes","binder_registration","face_camera_frames_or_hal_result",
           "ap500u_battery_or_pen_pressure","active_media_apex"})LocalDiagnosticSnapshot.put(out,k,"not_observed");
        return out;
    }
}
