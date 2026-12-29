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

/** Compare readable files here. The authenticated installer may hash its two fixed audio paths. */
final class OtaPatchCatalogDevice {
    static final long FILE_CAP=128L*1024*1024,APK_FILE_CAP=384L*1024*1024,SCAN_MS=10000,EXTENDED_SCAN_MS=60000;
    // The measured R14 file catalog, signer digests and companion digests are omitted from the public source.
    static final String[][] R14_PINS={};
    static final int MAX_ITEMS=3+OtaPatchCatalogCore.Part.values().length+R14_PINS.length+R14Files.ALL.length+257;
    private static final String CERT="";
    private static final String WAKE_CERT="", WAKE_SHA="";
    static boolean target(){return "TB371FC".equalsIgnoreCase(Build.DEVICE);}
    static boolean hasVerifiedLocalR14(){return local().catalog!=null;}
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
        OtaPatchCatalogCore localCatalog=null;
        if(!target()){
            ref=new OtaPatchCatalogSource.Ref("device_unsupported",null);
        }else{
            ref=online?OtaPatchCatalogSource.lookup(c,current):OtaPatchCatalogSource.cached(c,current);
            if(ref.catalog==null&&r11){
                ref=local();
                localCatalog=ref.catalog;
            }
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
        boolean r14Expected=r11&&R14Files.EXTRAS.length>0;
        boolean r14Delta=false;
        if(r14Expected){
            if(localCatalog==null)localCatalog=local().catalog;
            String expectedApk=ref.catalog.expected(OtaPatchCatalogCore.Part.OTA_SYSTEM_APK);
            r14Delta=localCatalog!=null&&expectedApk!=null
                &&expectedApk.equals(localCatalog.expected(OtaPatchCatalogCore.Part.OTA_SYSTEM_APK));
            if(!r14Delta)LocalDiagnosticSnapshot.put(out,"catalog",localCatalog==null?"r11_invalid":"baseline_rejected");
        }
        long deadline=SystemClock.elapsedRealtime()+(extended?EXTENDED_SCAN_MS:45000);
        rows.put(active(c,ref.catalog.expected(OtaPatchCatalogCore.Part.OTA_SYSTEM_APK),deadline));
        for(OtaPatchCatalogCore.Part p:OtaPatchCatalogCore.Part.values()){
            String exp=ref.catalog.expected(p);
            if(exp==null)continue;
            long cap=p==OtaPatchCatalogCore.Part.OTA_SYSTEM_APK?APK_FILE_CAP:FILE_CAP;
            OtaPatchCatalogCore.Result measured=measure(p.path,exp,deadline,cap);
            if(r14Delta && measured==OtaPatchCatalogCore.Result.ACCESS_DENIED && SystemClock.elapsedRealtime()<deadline
                && (p==OtaPatchCatalogCore.Part.DOLBY_EFFECTS_32||p==OtaPatchCatalogCore.Part.DOLBY_EFFECTS_64)){
                String hash=installerRead(p==OtaPatchCatalogCore.Part.DOLBY_EFFECTS_64?"verify-effects64-v1":"verify-effects32-v1");
                if(OtaPatchCatalogCore.isSha(hash)){
                    rows.put(row(p.id,OtaPatchCatalogCore.compare(hash,exp),"installer_audio"));
                    continue;
                }
            }
            rows.put(row(p.id,measured,"system_path"));
        }
        boolean extraRestartNeeded=false;
        if(r14Expected){
            for(String[] pin:R14_PINS){
                String expected=ref.catalog.extra(pin[0]);
                rows.put(row(pin[0],r14Delta?measure(pin[1],expected!=null?expected:pin[2],deadline):
                        OtaPatchCatalogCore.Result.NO_BASELINE,"system_path"));
            }
            extraRestartNeeded=addDetails(rows,deadline,r14Delta);
        }
        LocalDiagnosticSnapshot.put(out,"extra_restart_needed",extraRestartNeeded);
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
            LocalDiagnosticSnapshot.put(out,"extra_restart_needed",false);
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
    private static boolean addDetails(JSONArray rows,long deadline,boolean verified){
        String reply=verified?installerRead("verify-files-v1"):"";
        java.util.HashMap<String,String> actual=new java.util.HashMap<>();
        java.util.ArrayList<String[]> patches=new java.util.ArrayList<>();
        boolean ok=reply.startsWith("R14\n");
        if(ok)for(String line:reply.substring(4).split("\n")){
            String[] f=line.split("\t",-1);
            if("patch".equals(f[0])){
                if(f.length==3&&!f[1].isEmpty())patches.add(f);
                else ok=false;
            }else if(f.length!=2||f[1].isEmpty()||actual.put(f[0],f[1])!=null)ok=false;
        }
        boolean baked="native".equals(actual.get("storage"));
        ok=ok&&(baked||"overlay".equals(actual.get("storage")))
                &&("yes".equals(actual.get("restart"))||"no".equals(actual.get("restart")));
        for(String[] f:R14Files.ALL){
            String id=f[0],observed=actual.get(id);
            boolean model="model".equals(f[5]),voice="voice".equals(f[5]);
            if(voice&&observed==null)continue;
            if(observed==null)ok=false;
            String want=model&&baked?f[4]:f[2];
            OtaPatchCatalogCore.Result result;
            if(!verified){
                result=OtaPatchCatalogCore.Result.NO_BASELINE;
            }else if(OtaPatchCatalogCore.isSha(observed)){
                result=OtaPatchCatalogCore.compare(observed,want);
                if("overlay".equals(f[5])&&baked&&observed.equals(f[4]))result=OtaPatchCatalogCore.Result.MATCH;
            }else{
                result=measureAny(model&&baked?f[3]:f[1],want,baked?f[4]:"",deadline,FILE_CAP);
            }

            JSONObject report=row(id,result,"system_path");
            LocalDiagnosticSnapshot.put(report,"display_file",new java.io.File(f[1]).getName());
            rows.put(report);
        }
        if(verified&&!ok)rows.put(row("individual",OtaPatchCatalogCore.Result.READ_FAILED,"system_path"));
        for(String[] f:patches){
            OtaPatchCatalogCore.Result result;
            try{result=OtaPatchCatalogCore.Result.valueOf(f[2].toUpperCase(java.util.Locale.ROOT));}
            catch(Exception ignored){result=OtaPatchCatalogCore.Result.READ_FAILED;}
            JSONObject item=row("individual",result,"system_path");
            LocalDiagnosticSnapshot.put(item,"display_file",f[1]);
            rows.put(item);
        }
        return ok&&"yes".equals(actual.get("restart"));
    }
    static String selinuxMode(){
        try(FileInputStream in=new FileInputStream("/sys/fs/selinux/enforce")){
            int value=in.read();
            if(in.read()==-1){
                if(value=='1')return "Enforcing";
                if(value=='0')return "Permissive";
            }
        }catch(Exception ignored){}
        String s=installerRead("verify-selinux-v1");
        return "Enforcing".equals(s)||"Permissive".equals(s)||"Disabled".equals(s)?s:"";
    }
    static String installerRead(String request){
        // The privileged service exchange is omitted from the public source.
        return "";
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
            }else if(!"not_observed".equals(origin)){result=measure(path,expected,deadline,APK_FILE_CAP);}
        }catch(SecurityException denied){result=OtaPatchCatalogCore.Result.ACCESS_DENIED;}
        catch(Exception ignored){}
        return row(OtaPatchCatalogCore.ACTIVE,result,origin);
    }
    private static OtaPatchCatalogCore.Result measure(String fixedPath,String expected,long deadline){
        return measure(fixedPath,expected,deadline,FILE_CAP);
    }
    private static OtaPatchCatalogCore.Result measure(String fixedPath,String expected,long deadline,long cap){
        return measureAny(fixedPath,expected,"",deadline,cap);
    }
    static OtaPatchCatalogCore.Result measureAny(String fixedPath,String expected,String altExpected,long deadline,long cap){
        if(expected==null)return OtaPatchCatalogCore.Result.NO_BASELINE;
        if(cap<1||cap>APK_FILE_CAP||SystemClock.elapsedRealtime()>=deadline)return OtaPatchCatalogCore.Result.READ_LIMIT;
        FileDescriptor fd=null;
        try{
            fd=Os.open(fixedPath,OsConstants.O_RDONLY|OsConstants.O_CLOEXEC|OsConstants.O_NOFOLLOW|OsConstants.O_NONBLOCK,0);
            try(FileInputStream input=new FileInputStream(fd)){
                StructStat a=Os.fstat(fd);
                if(!OsConstants.S_ISREG(a.st_mode)||a.st_size<1)return OtaPatchCatalogCore.Result.READ_FAILED;
                if(a.st_size>cap)return OtaPatchCatalogCore.Result.READ_LIMIT;
                long read=0;int n;byte[] buffer=new byte[65536];MessageDigest h=MessageDigest.getInstance("SHA-256");
                while((n=input.read(buffer))>=0){
                    read+=n;
                    if(read>cap||SystemClock.elapsedRealtime()>=deadline)return OtaPatchCatalogCore.Result.READ_LIMIT;
                    h.update(buffer,0,n);
                }
                if(read!=a.st_size||!same(a,Os.fstat(fd))||!same(a,Os.lstat(fixedPath)))
                    return OtaPatchCatalogCore.Result.CHANGED;
                String measured=OtaPatchCatalogCore.hex(h.digest());
                OtaPatchCatalogCore.Result primary=OtaPatchCatalogCore.compare(measured,expected);
                if(primary==OtaPatchCatalogCore.Result.MATCH||altExpected==null||altExpected.isEmpty())return primary;
                return OtaPatchCatalogCore.compare(measured,altExpected);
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
