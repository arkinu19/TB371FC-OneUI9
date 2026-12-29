package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import org.json.JSONObject;

/** The one ROM download of this process. It belongs to no screen, so closing the app page does not end it. */
final class OtaDownload {
    interface Watcher { void changed(); }
    static final class Result {
        final JSONObject row;final String problem;final boolean cancelled;
        Result(JSONObject row,String problem,boolean cancelled){this.row=row;this.problem=problem;this.cancelled=cancelled;}
    }
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static volatile JSONObject row;
    private static volatile boolean stop,checking;
    private static volatile long done;
    // Main thread only.
    private static Watcher watcher;
    private static Result result;
    private OtaDownload(){}

    static JSONObject row(){return row;}
    static long done(){return done;}
    static boolean checking(){return checking;}
    static void cancel(){stop=true;}
    static void watch(Watcher next){watcher=next;}
    static boolean watched(){return watcher!=null;}
    static Result take(){Result r=result;result=null;return r;}
    private static void changed(){if(watcher!=null)watcher.changed();}

    /** Main thread. */
    static boolean start(Context context,JSONObject rel,int installed){
        if(row!=null)return false;
        Context app=context.getApplicationContext();
        stop=false;checking=false;done=0;result=null;row=rel;
        OtaDownloadService.start(app);
        new Thread(()->{
            String problem=null;
            try{run(app,rel,installed);}
            catch(Throwable failure){
                problem=RomWords.code(failure);
                if(!(failure instanceof OtaTransfer.Stopped))Log.e("TB371FC_OTA","Download failed: "+problem,failure);
            }
            final Result end=new Result(rel,problem,problem!=null&&stop);
            MAIN.post(()->{
                row=null;result=end;
                OtaDownloadService.finish(app,end);
                changed();
            });
        },"ota-download").start();
        return true;
    }
    private static void run(Context app,JSONObject rel,int installed)throws Exception{
        File dir=UserInitEntryActivity.OTA_DIR;
        String name=rel.getString("file_name"),sha=rel.getString("sha256").trim().toLowerCase(java.util.Locale.US);
        long size=rel.getLong("size_bytes");
        boolean test=rel.optBoolean(OtaTestInstallPolicy.DIRECT);
        if(!KernelMenu.beginRom())throw new RomRestore.Refused("BUSY");
        try{
            if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("OTA folder");
            RomQueue.ready(dir,name);
            File ready=test?null:RomQueue.importMatching(dir,name,sha,size);
            JSONObject saved=rel;
            if(ready==null){
                RomQueue.requireClear(dir);
                File part=new File(dir,name+".part");
                File archive=RomRestore.selected(rel,installed)||RomRestore.forced(rel,installed)?RomQueue.archived(dir,name,sha,size):null;
                if(dir.getUsableSpace()<size-Math.min(size,part.length())+(64L<<20))throw new RomRestore.Refused("SPACE");
                if(archive!=null)Files.copy(archive.toPath(),part.toPath(),StandardCopyOption.REPLACE_EXISTING);
                else{
                    String url=rel.getString("download_url");
                    long[] shown={0};
                    OtaTransfer.fetch(part,size,sha,from->UserInitEntryActivity.openDownload(url,from),()->!stop,at->{
                        done=at;
                        if(at-shown[0]>=size/200||at==size||at<shown[0]){
                            shown[0]=at;
                            MAIN.post(()->{changed();OtaDownloadService.progress(app);});
                        }
                    });
                }
                checking=true;
                MAIN.post(OtaDownload::changed);
                if(test){
                    // The list says what to fetch. The signature inside says what it is.
                    saved=LocalPackage.fit(LocalPackage.inspect(part,LocalPackage.key()),installed);
                    if(!saved.optString("patch_id").equals(rel.optString("patch_id")))throw new IOException("Package identity");
                    for(String note:new String[]{"changelog","changelog_i18n","release_date"})
                        if(rel.has(note))saved.put(note,rel.get(note));
                    if(stop)throw new OtaTransfer.Stopped();
                    LocalPackage.stage(dir,part,saved);
                }else{
                    if(stop)throw new OtaTransfer.Stopped();
                    RomQueue.stage(dir,part,name,sha,size);
                    Files.deleteIfExists(part.toPath()); // An identical copy was already staged.
                }
            }
            if(!UserInitEntryActivity.savePending(app,saved,test))throw new IOException("preferences");
        }finally{KernelMenu.endRom();}
    }
}
