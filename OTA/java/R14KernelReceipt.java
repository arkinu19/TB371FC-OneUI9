package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import org.json.JSONObject;

/** Only a hint for opening the completion dialog. Never an installation credential. */
final class R14KernelReceipt {
    private static final String NAME="TB371FC_OneUI9.0_"+ReleaseInfo.NAME+"_v"+ReleaseInfo.CODE+"_OTA.zip";
    private static boolean release(JSONObject row){
        return ReleaseInfo.matches(row.optInt("version_code"),row.optString("version_name"))
            &&!row.has("patch_id")&&!row.has("install_kind")&&!row.has(RomRestore.FORCE)&&!row.has(RomRestore.SELECT);
    }
    static boolean recent(Context c){
        try{
            SharedPreferences p=c.getSharedPreferences("tb371fc_ota_prefs",0);
            if(!NAME.equals(p.getString("pending_file","")))return false;
            JSONObject row=new JSONObject(p.getString("pending_release","{}"));
            if(!release(row)||!NAME.equals(row.optString("file_name")))return false;
            File dir=new File(Environment.getExternalStorageDirectory(),"OTA");
            File receipt=new File(dir,"current_version.json"),zip=new File(new File(dir,"applied"),NAME);
            if(receipt.length()<2||receipt.length()>4096||zip.length()!=row.optLong("size_bytes")
                    ||zip.length()!=p.getLong("pending_size",0)||new File(dir,NAME+".ready").exists())return false;
            try(InputStream in=new FileInputStream(receipt)){
                if(!release(new JSONObject(new String(in.readNBytes(4097),StandardCharsets.UTF_8))))return false;
            }
            JSONObject signed=LocalPackage.inspect(zip,LocalPackage.key());
            if(!release(signed)||!signed.getString("sha256").equalsIgnoreCase(row.optString("sha256")))return false;
            try(ZipFile z=new ZipFile(zip)){
                ZipEntry e=z.getEntry("system/priv-app/FotaAgent/FotaAgent.apk");
                File running=new File(c.getPackageCodePath());
                return e!=null&&e.getSize()==running.length()
                    &&KernelBundle.hash(z.getInputStream(e),e.getSize()).equals(
                        KernelBundle.hash(new FileInputStream(running),running.length()));
            }
        }catch(Exception ignored){return false;}
    }
}
