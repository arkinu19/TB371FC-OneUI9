package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.UserManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Separate signed product lane using Android Recovery and the existing Fota grant. */
final class ProductSystemOta {
    private static final String APP = "com.wssyncmldm";
    static final int REQUEST_REVIEW = 0x254;
    private static final int PROTOCOL = 1;

    private ProductSystemOta() {}

    static final class Unsupported extends IOException {
        Unsupported() { super("authorized product Recovery unavailable"); }
    }

    static final class Release {
        final String kind,transport,model,source,target,file,url,sha,preservation;
        final String recoverySource,recoveryTarget,recoveryIncremental,recoveryDevice,recoveryType;
        final long size;
        final int baseVersion,version;
        Release(JSONObject obj) throws Exception {
            kind = string(obj,"install_kind");
            transport = string(obj,"transport");
            model = string(obj,"model");
            source = string(obj,"source_fingerprint");
            target = string(obj,"target_fingerprint");
            file = string(obj,"file_name");
            url = string(obj,"download_url");
            sha = string(obj,"sha256");
            preservation = string(obj,"user_data");
            recoverySource = string(obj,"recovery_source_fingerprint");
            recoveryTarget = string(obj,"recovery_target_fingerprint");
            recoveryIncremental = string(obj,"recovery_source_incremental");
            recoveryDevice = string(obj,"pre_device");
            recoveryType = string(obj,"recovery_ota_type");
            size = integer(obj,"size_bytes");
            long base = integer(obj,"source_version_code");
            long v = integer(obj,"version_code");
            if(base<29 || base>Integer.MAX_VALUE || v<=base || v>Integer.MAX_VALUE)
                throw new IOException("release version");
            baseVersion = (int)base;
            version = (int)v;
        }
        boolean permits(String device,int code) {
            return ProductSystemOtaPolicy.recoveryProfile(transport,recoveryType,recoveryDevice,recoverySource,
                recoveryTarget,recoveryIncremental)
                && ProductSystemOtaPolicy.admitted(kind,transport,model,preservation,source,target,
                baseVersion,version,file,url,size,sha,device,Build.BOARD,Build.FINGERPRINT,code);
        }
        String label() { return "v"+version+" · "+file; }
        Bundle review(int trustedSourceVersion) {
            Bundle b = new Bundle();
            b.putInt("protocol",PROTOCOL);
            b.putInt("source_version_code",trustedSourceVersion);
            b.putInt("version_code",version);
            b.putString("install_kind",kind);
            b.putString("transport",transport);
            b.putString("model",model);
            b.putString("source_fingerprint",source);
            b.putString("target_fingerprint",target);
            b.putString("file_name",file);
            b.putString("download_url",url);
            b.putString("sha256",sha);
            b.putLong("size_bytes",size);
            b.putString("user_data",preservation);
            b.putString("recovery_source_fingerprint",recoverySource);
            b.putString("recovery_target_fingerprint",recoveryTarget);
            b.putString("recovery_source_incremental",recoveryIncremental);
            b.putString("pre_device",recoveryDevice);
            b.putString("recovery_ota_type",recoveryType);
            return b;
        }
    }

    private static String string(JSONObject o,String field) throws Exception {
        Object v=o.get(field);
        if(!(v instanceof String) || ((String)v).length()>400)
            throw new IOException("release field");
        return (String)v;
    }
    private static long integer(JSONObject o,String field) throws Exception {
        Object v=o.get(field);
        if(!(v instanceof Integer) && !(v instanceof Long))throw new IOException("release field");
        return ((Number)v).longValue();
    }

    static List<Release> releases(JSONObject officialFeed,String device,int trustedCode) throws IOException {
        List<Release> out = new ArrayList<>();
        JSONArray items=officialFeed.optJSONArray("product_releases");
        if(items==null)return out;
        if(items.length()>64)throw new IOException("product feed size");
        HashSet<Integer> versions=new HashSet<>();
        HashSet<String> names=new HashSet<>();
        for(int i=0;i<items.length();i++){
            JSONObject row=items.optJSONObject(i);
            if(row==null || row.optBoolean("manual_only") || row.optBoolean(OtaTestInstallPolicy.DIRECT))continue;
            final Release r;
            try { r=new Release(row); } catch(Exception invalid) { continue; }
            if(!r.permits(device,trustedCode))continue;
            if(!versions.add(r.version)||!names.add(r.file))throw new IOException("ambiguous product release");
            out.add(r);
        }
        out.sort((a,b)->Integer.compare(b.version,a.version));
        return out;
    }

    static String device() throws Exception {
        Process p = new ProcessBuilder("/system/bin/getprop","ro.product.vendor.device").start();
        try {
            if(!p.waitFor(2,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("product device");
            try(BufferedReader b = new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.US_ASCII))){
                String dev=b.readLine();
                if(!ProductSystemOtaPolicy.MODEL.equals(dev) || b.readLine()!=null)throw new IOException("product device");
                return dev;
            }
        } finally { p.destroy(); }
    }

    static void requireRecovery(Context c) throws Unsupported {
        UserManager users=c.getSystemService(UserManager.class);
        ApplicationInfo app=c.getApplicationInfo();
        if(users==null || !users.isSystemUser() || !users.isUserUnlocked()
                || !ProductSystemOtaPolicy.BOARD.equals(Build.BOARD)
                || app==null || !APP.equals(c.getPackageName()) || !APP.equals(app.packageName)
                || app.uid!=android.os.Process.myUid()
                || (app.flags&(ApplicationInfo.FLAG_SYSTEM|ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))==0
                || c.checkSelfPermission("android.permission.RECOVERY")!=PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission("android.permission.REBOOT")!=PackageManager.PERMISSION_GRANTED)
            throw new Unsupported();
    }

    static PendingIntent prepare(Context c,Release r,int trustedCode) throws Exception {
        requireRecovery(c);
        if(!r.permits(device(),trustedCode))throw new IOException("product source changed");
        PendingIntent ticket=DirectProductRecoveryActivity.prepare(c,r,trustedCode);
        if(ticket==null||!ticket.isImmutable()||!ticket.isActivity()
                || !APP.equals(ticket.getCreatorPackage())
                || ticket.getCreatorUid()!=android.os.Process.myUid())
            throw new IOException("invalid private review ticket");
        requireRecovery(c);
        return ticket;
    }

    static String text(Activity a,String ko,String en) {
        return "ko".equals(a.getResources().getConfiguration().getLocales().get(0).getLanguage())?ko:en;
    }
    static String title(Activity a) { return text(a,"제품 시스템 업데이트","Product system update"); }
}
