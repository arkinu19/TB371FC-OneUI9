package com.idm.fotaagent.enabler.ui.userinit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.json.JSONObject;

final class RomRestore {
    static final String SELECT="selected_rollback_v1";
    // Operational value omitted from the public source.
    private static final String BASE_RECORD="";
    static int base(){
        if(BASE_RECORD.isEmpty())return 0;
        File f=new File(BASE_RECORD);
        try(FileInputStream in=new FileInputStream(f)){
            if(f.length()<2||f.length()>4096)return 0;
            byte[] data=new byte[(int)f.length()];
            new DataInputStream(in).readFully(data);
            return new JSONObject(new String(data,StandardCharsets.UTF_8)).getInt("version_code");
        }catch(Exception unavailable){return 0;}
    }
    static boolean eligible(JSONObject r,int current){
        return r!=null&&!r.has("install_kind")&&!r.has("patch_id")&&!r.optBoolean("manual_only")&&!r.optBoolean(OtaTestInstallPolicy.DIRECT)
                &&RollbackCatalog.matches(current,base(),r.optInt("version_code"),r.optString("version_name"),
                        r.optString("file_name"),r.optLong("size_bytes"),r.optString("sha256"));
    }
    static boolean selected(JSONObject r,int current){
        return r!=null&&r.optInt(SELECT,0)==current&&eligible(r,current);
    }
    static final String FORCE="force_reinstall_v1";
    /** The person chose "force reinstall" for this row, in this release. Never an older release or a patch. */
    static boolean forced(JSONObject r,int current){
        return r!=null&&current>0&&r.optInt(FORCE,0)==current&&!r.has("patch_id")&&!r.has("install_kind")
                &&!r.optBoolean(OtaTestInstallPolicy.DIRECT)&&r.optInt("version_code",0)>=current;
    }
    /** The service answered with a reason instead of doing it. */
    static final class Refused extends IOException {
        final String code;
        Refused(String code){super(code);this.code=code;}
    }
    private static void request(int source,int target,String id,JSONObject update)throws Exception{
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }
    static long WAIT=180000;
    private static boolean now(String id){
        // The privileged service exchange is omitted from the public source.
        return false;
    }
    /** {id, version, title} of every installed patch. */
    static java.util.List<String[]> patches()throws Exception{
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }
    static void run(int source,int target,RomInstall.Restart reboot)throws Exception{
        run(source,target,null,reboot);
    }
    static void run(int source,int target,JSONObject update,RomInstall.Restart reboot)throws Exception{
        String id=UUID.randomUUID().toString();
        boolean requested=false;
        try{
            request(source,target,id,update);
            if(update!=null&&now(id)){
                // The boot service prepares the files and restarts, also when that fails.
                requested=true;
                Thread.sleep(WAIT);
            }
            reboot.request();
            requested=true;
        }finally{
            if(!requested)request(source,-1,id,null);
        }
    }
}
