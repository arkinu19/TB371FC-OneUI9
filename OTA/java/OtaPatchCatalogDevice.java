package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;
import android.system.StructStat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.FileDescriptor;
import java.io.FileInputStream;
import java.security.MessageDigest;

/** Read-only file comparison in current app's namespace, never a service or boot attestation. */
final class OtaPatchCatalogDevice {
    static final long FILE_CAP=128L*1024*1024,SCAN_MS=10000;
    // Operational value omitted from the public source.
    private static final String CERT="",WAKE_CERT="",WAKE_SHA="";
    static boolean target(){return "TB371FC".equalsIgnoreCase(Build.DEVICE);}
    private static OtaPatchCatalogSource.Ref local(){
        FileDescriptor fd=null;
        try{
            String path=OtaPatchCatalogCore.Part.OTA_APPLY.path;
            fd=Os.open(path,OsConstants.O_RDONLY|OsConstants.O_CLOEXEC|OsConstants.O_NOFOLLOW|OsConstants.O_NONBLOCK,0);
            try(java.io.DataInputStream in=new java.io.DataInputStream(new FileInputStream(fd))){
                StructStat a=Os.fstat(fd);
                if(!OsConstants.S_ISREG(a.st_mode)||a.st_size<500||a.st_size>2097152)throw new java.io.IOException();
                byte[] file=new byte[(int)a.st_size];in.readFully(file);
                if(in.read()!=-1||!same(a,Os.lstat(path)))throw new java.io.IOException();
                return new OtaPatchCatalogSource.Ref("r11_local",R11Pins.catalog(file));
            }
        }catch(Exception e){return new OtaPatchCatalogSource.Ref("r11_invalid",null);}
        finally{if(fd!=null&&fd.valid())try{Os.close(fd);}catch(Exception ignored){}}
    }
    static JSONObject check(Context c,boolean online){
        OtaVersionIdentity current=OtaLocalVersion.read();
        boolean r11=ReleaseInfo.matches(current.code,current.name);
        OtaPatchCatalogSource.Ref ref;
        if(!target()){
            ref=new OtaPatchCatalogSource.Ref("device_unsupported",null);
        }else{
            ref=online?OtaPatchCatalogSource.lookup(c,current):OtaPatchCatalogSource.cached(c,current);
            if(ref.catalog==null&&r11)ref=local();
        }
        JSONObject out=new JSONObject();
        JSONArray rows=new JSONArray();
        LocalDiagnosticSnapshot.put(out,"items",rows);
        LocalDiagnosticSnapshot.put(out,"catalog",ref.status);
        LocalDiagnosticSnapshot.put(out,"device_catalog_match",target());
        LocalDiagnosticSnapshot.put(out,"sdk",Build.VERSION.SDK_INT);
        LocalDiagnosticSnapshot.put(out,"installed_ota_record",!current.known()?"not_observed":
            OtaPatchCatalogCore.supported(current.code,current.name)?"supported_release":"older_or_test_release");
        for(String capability:new String[]{"other_process_mapped_bytes","binder_registration",
                "face_camera_frames_or_hal_result","ap500u_battery_or_pen_pressure","active_media_apex"})
            LocalDiagnosticSnapshot.put(out,capability,"not_observed");
        LocalDiagnosticSnapshot.put(out,"audio_outputs_are_availability_only",true);
        if(ref.catalog==null)return out;
        boolean extended=r11||(current.code==27 && "R10".equals(current.name)
                && ref.catalog.code==27 && "R10".equals(ref.catalog.release));
        KernelIdentity id=extended?KernelIdentity.read(c):null;
        if(extended){
            LocalDiagnosticSnapshot.put(out,"kernel_kind",id.kind.name());
            if(id.image!=null)LocalDiagnosticSnapshot.put(out,"kernel_series",KernelReleaseNotes.displaySeries(id.image.variant,id.image.build));
            LocalDiagnosticSnapshot.put(out,"kernel_optimized","KSU_OPTIMIZED".equals(id.displayKey()) || id.kind==KernelIdentity.Kind.NONROOT);
        }
        OtaVersionIdentity now=OtaLocalVersion.read();
        if(now.code!=current.code||!now.name.equals(current.name)){
            LocalDiagnosticSnapshot.put(out,"catalog","installation_changed");return out;
        }
        long deadline=SystemClock.elapsedRealtime()+(extended?12000:SCAN_MS);
        rows.put(active(c,ref.catalog.expected(OtaPatchCatalogCore.Part.OTA_SYSTEM_APK),deadline));
        for(OtaPatchCatalogCore.Part p:OtaPatchCatalogCore.Part.values()){
            String exp=ref.catalog.expected(p);
            if(exp==null)continue;
            OtaPatchCatalogCore.Result measured=measure(p.path,exp,deadline);
            rows.put(row(p.id,measured,"system_path"));
        }
        if(r11){
            rows.put(companion(c,"r11_pen","com.tb371fc.pencompanion",CERT,
                ReleaseInfo.PEN_SHA,deadline));
            if(id.wakeSupported)rows.put(companion(c,"r11_wake","kr.tb371.svamanager",
                WAKE_CERT,WAKE_SHA,deadline));
        }
        now=OtaLocalVersion.read();
        if(now.code!=current.code||!now.name.equals(current.name)){
            LocalDiagnosticSnapshot.put(out,"catalog","installation_changed");
            LocalDiagnosticSnapshot.put(out,"items",new JSONArray());
        }
        return out;
    }
    private static JSONObject companion(Context c,String id,String pkg,String cert,String digest,long deadline) {
        OtaPatchCatalogCore.Result result=OtaPatchCatalogCore.Result.READ_FAILED;
        try {
            PackageInfo p=c.getPackageManager().getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES);
            if(!pkg.equals(p.packageName)||p.signingInfo==null||p.signingInfo.getApkContentsSigners().length!=1||
              !cert.equals(OtaPatchCatalogCore.sha(p.signingInfo.getApkContentsSigners()[0].toByteArray())))
                result=OtaPatchCatalogCore.Result.SIGNER_DIFF;
            else if(p.applicationInfo.splitSourceDirs!=null&&p.applicationInfo.splitSourceDirs.length>0)
                result=OtaPatchCatalogCore.Result.DIFF;
            else result=measure(p.applicationInfo.sourceDir,digest,deadline);
        }catch(PackageManager.NameNotFoundException e){result=OtaPatchCatalogCore.Result.MISSING;}
        catch(SecurityException e){result=OtaPatchCatalogCore.Result.ACCESS_DENIED;}
        catch(Exception ignored){}
        return row(id,result,"package_update");
    }
    private static JSONObject row(String id,OtaPatchCatalogCore.Result result,String origin){
        JSONObject r=new JSONObject();
        LocalDiagnosticSnapshot.put(r,"id",id);
        LocalDiagnosticSnapshot.put(r,"result",OtaPatchCatalogCore.wire(result));
        LocalDiagnosticSnapshot.put(r,"effective_origin",origin);
        return r;
    }
    private static JSONObject active(Context c,String expected,long deadline){
        String origin="not_observed";
        OtaPatchCatalogCore.Result result=OtaPatchCatalogCore.Result.READ_FAILED;
        try {
            PackageInfo p=c.getPackageManager().getPackageInfo("com.wssyncmldm",PackageManager.GET_SIGNING_CERTIFICATES);
            String path=p.applicationInfo.sourceDir;
            if(path!=null&&path.equals(OtaPatchCatalogCore.Part.OTA_SYSTEM_APK.path))origin="system_path";
            else if(path!=null&&path.startsWith("/data/app/")&&path.endsWith("/base.apk"))origin="package_update";
            if(!"com.wssyncmldm".equals(c.getPackageName())||p.applicationInfo==null||
                    p.applicationInfo.splitSourceDirs!=null&&p.applicationInfo.splitSourceDirs.length>0||
                    p.signingInfo==null||p.signingInfo.getApkContentsSigners().length!=1||
                    !CERT.equals(OtaPatchCatalogCore.sha(p.signingInfo.getApkContentsSigners()[0].toByteArray()))) {
                result=OtaPatchCatalogCore.Result.SIGNER_DIFF;
            }else if(path==null||!path.equals(c.getApplicationInfo().sourceDir)){
                result=OtaPatchCatalogCore.Result.CHANGED;
            }else if(!"not_observed".equals(origin)){result=measure(path,expected,deadline);}
        }catch(SecurityException denied){result=OtaPatchCatalogCore.Result.ACCESS_DENIED;}
        catch(Exception ignored){}
        return row(OtaPatchCatalogCore.ACTIVE,result,origin);
    }
    private static OtaPatchCatalogCore.Result measure(String fixedPath,String expected,long deadline){
        if(expected==null)return OtaPatchCatalogCore.Result.NO_BASELINE;
        if(SystemClock.elapsedRealtime()>=deadline)return OtaPatchCatalogCore.Result.READ_LIMIT;
        FileDescriptor fd=null;
        try{
            fd=Os.open(fixedPath,OsConstants.O_RDONLY|OsConstants.O_CLOEXEC|OsConstants.O_NOFOLLOW|OsConstants.O_NONBLOCK,0);
            try(FileInputStream input=new FileInputStream(fd)){
                StructStat a=Os.fstat(fd);
                if(!OsConstants.S_ISREG(a.st_mode)||a.st_size<1)return OtaPatchCatalogCore.Result.READ_FAILED;
                if(a.st_size>FILE_CAP)return OtaPatchCatalogCore.Result.READ_LIMIT;
                long read=0;int n;byte[] buffer=new byte[32768];MessageDigest h=MessageDigest.getInstance("SHA-256");
                while((n=input.read(buffer))>=0){
                    read+=n;
                    if(read>FILE_CAP||SystemClock.elapsedRealtime()>=deadline)return OtaPatchCatalogCore.Result.READ_LIMIT;
                    h.update(buffer,0,n);
                }
                if(read!=a.st_size||!same(a,Os.fstat(fd))||!same(a,Os.lstat(fixedPath)))
                    return OtaPatchCatalogCore.Result.CHANGED;
                return OtaPatchCatalogCore.compare(OtaPatchCatalogCore.hex(h.digest()),expected);
            }
        }catch(ErrnoException e){
            if(e.errno==OsConstants.ENOENT||e.errno==OsConstants.ENOTDIR)return OtaPatchCatalogCore.Result.MISSING;
            if(e.errno==OsConstants.EACCES||e.errno==OsConstants.EPERM)return OtaPatchCatalogCore.Result.ACCESS_DENIED;
            return OtaPatchCatalogCore.Result.READ_FAILED;
        }catch(SecurityException denied){return OtaPatchCatalogCore.Result.ACCESS_DENIED;}
        catch(Exception ignored){return OtaPatchCatalogCore.Result.READ_FAILED;}
        finally{if(fd!=null&&fd.valid())try{Os.close(fd);}catch(Exception ignored){}}
    }
    private static boolean same(StructStat a,StructStat b) {
        return a.st_dev==b.st_dev&&a.st_ino==b.st_ino&&a.st_size==b.st_size&&
            a.st_mtime==b.st_mtime&&a.st_ctime==b.st_ctime;
    }
}
