package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.io.*;

/** Boot work is read-only with respect to the device. The only writer is the normal, foreground kernel menu. */
public final class R14KernelJob extends JobService {
    private static final int ID=3714128;
    static final String PHASE="integrated_kota_"+ReleaseInfo.CODE;
    private static final String BATCH=PHASE+"_direct34_seen";
    private static final String SOURCE=PHASE+"_from", EXPECT=PHASE+"_to", REASON=PHASE+"_why";
    private static final String RETRIED=PHASE+"_retry";
    private static final String PROMPT=PHASE+"_prompt", TOKEN=PHASE+"_tap";
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("stock16",0);}
    static String phase(Context c){return prefs(c).getString(PHASE,"");}
    static boolean visible(Context c){return phase(c).matches("wait|ready|sent");}
    static boolean offered(Context c){return "ready".equals(phase(c))&&prefs(c).getBoolean(PROMPT,false);}
    static boolean tap(Context c,Intent intent){
        String saved=prefs(c).getString(TOKEN,"");
        return intent!=null&&visible(c)&&!saved.isEmpty()&&saved.equals(intent.getStringExtra(TOKEN))
            &&prefs(c).edit().remove(TOKEN).commit();
    }
    static String text(String ko,String en){return KernelWords.text(ko,en);}
    static String label(Context c){
        switch(phase(c)){
            case "ready":return text("커널 업데이트 준비 완료 · 확인 후 설치","Kernel update ready · Review and install");
            case "sent":return text("커널 설치 상태 확인 · 재부팅 또는 복원","Check kernel status · Restart or restore");
            default:
                String why=prefs(c).getString(REASON,"");
                if("BATTERY".equals(why))return text("충전 후 눌러서 다시 확인","Charge the tablet, then tap to retry");
                if("SPACE".equals(why))return text("여유 공간을 확보한 뒤 다시 확인","Free some space, then tap to retry");
                return text("커널 업데이트 · 눌러서 다시 확인","Kernel update · Tap to check again");
        }
    }
    static String title(){return ReleaseInfo.NAME+" · "+text("커널 업데이트 마무리","Finish kernel update");}

    // Earlier builds of this ROM offered V10 only on the R13 system. Keep the transaction keys
    // shared across versions so submitted installations can still be recovered.
    static boolean refreshIdle(Context c){
        SharedPreferences p=prefs(c);
        return R14KernelPlan.DUAL&&!p.getBoolean(BATCH,false)&&!p.getBoolean("pending",false)
                &&phase(c).matches("|done|skip|ready|wait");
    }
    static void schedule(Context c){
        // BOOT_COMPLETED is delivered after CE unlock. Never install on an APK replacement.
        if(android.os.Process.myUid()/100000!=0)return;
        try{
            if(refreshIdle(c)){
                if(!prefs(c).edit().putBoolean(BATCH,true).remove(PHASE).remove(SOURCE).remove(EXPECT)
                        .remove(REASON).remove(RETRIED).remove(PROMPT).remove(TOKEN).commit())return;
            }
            if(R14KernelPlan.DUAL&&"skip".equals(phase(c))&&prefs(c).contains(EXPECT)
                    &&prefs(c).contains(SOURCE)&&!prefs(c).getBoolean("pending",false)
                    &&!prefs(c).getString(SOURCE,"").isEmpty()){
                prefs(c).edit().putString(PHASE,"wait").remove(PROMPT).commit();
            }
            if (phase(c).matches("done|skip|ready|wait"))return;
            JobScheduler jobs=c.getSystemService(JobScheduler.class);
            if(jobs!=null&&jobs.getPendingJob(ID)==null){
                long delay=Math.max(0,130000-SystemClock.elapsedRealtime());
                jobs.schedule(new JobInfo.Builder(ID,new ComponentName(c,R14KernelJob.class))
                        .setMinimumLatency(delay).setOverrideDeadline(delay+170000)
                        .setBackoffCriteria(135000,JobInfo.BACKOFF_POLICY_LINEAR).build());
            }
        }catch(RuntimeException ignored){/* Entry in Software update remains available. */}
    }
    private static void notice(Context c,boolean done){
        try{
            NotificationManager m=c.getSystemService(NotificationManager.class);
            if(m==null||!m.areNotificationsEnabled())return;
            KernelPush.ensureChannel(c);
            Intent open=new Intent(c,UserInitEntryActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            if(!done){
                String token=java.util.UUID.randomUUID().toString();
                if(!prefs(c).edit().putString(TOKEN,token).commit())return;
                open.putExtra(TOKEN,token);
            }
            PendingIntent tap=PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            m.notify(ID,new Notification.Builder(c,KernelPush.CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle(done?text("커널 부팅 확인 완료","Kernel boot verified"):title())
                .setContentText(done?text("설치한 커널의 부팅과 기록을 확인했습니다.","Verified the installed kernel and its boot record."):label(c))
                .setAutoCancel(true).setOnlyAlertOnce(true).setContentIntent(tap).build());
        }catch(RuntimeException ignored){/* Notifications are optional. */}
    }
    static void dismiss(Context c){
        prefs(c).edit().remove(PROMPT).remove(TOKEN).apply();
        try{c.getSystemService(NotificationManager.class).cancel(ID);}catch(RuntimeException ignored){}
    }
    static final class Prepared {
        final R14KernelPlan plan;
        final File file;
        Prepared(R14KernelPlan p,File f){plan=p;file=f;}
        void discard(){file.delete();}
    }
    private static void require(boolean ok,String problem)throws IOException{if(!ok)throw new IOException(problem);}
    private static boolean owner(){
        return android.os.Process.myUid()/100000==0&&R14KernelPlan.DUAL;
    }
    private static R14KernelPlan plan(Context c)throws Exception{
        if(!owner())return null;
        boolean direct=KernelClient.factoryBase();
        KernelBundle.Index index=KernelIndex.load(c,false).index;
        if(index.policy==null||!index.policy.supportsBase(RomRestore.base()))return null;
        R14KernelPlan p=R14KernelPlan.choose(index,KernelIdentity.digest(),android.system.Os.uname().version,direct);
        if(p==null)return null;
        // A newer policy may replace the bundled target. It must then be downloaded through the regular menu.
        KernelBundle.Index bundled=KernelBundle.parseWith(R14KernelPlan.read(
            c.getAssets().open(R14KernelPlan.catalog(direct)),KernelBundle.LIST_CAP),"");
        KernelBundle.Image stored=bundled.images.get(p.route.catalogTarget);
        if(stored==null||!stored.hash.equals(p.route.hash)||stored.size!=p.route.size)return null;
        return p;
    }
    private static void check(Context c,R14KernelPlan p)throws Exception{
        require(R14KernelPlan.mayStart(phase(c),prefs(c).getBoolean("pending",false)),"BUSY");
        require(p.route.source.equals(prefs(c).getString(SOURCE,p.route.source)),"BASE");
        require(owner()&&p.route.source.equals(KernelIdentity.digest())&&
                p.route.matchesVersion(android.system.Os.uname().version),"BASE");
        KernelLockGate.requireInstall();
        File dir=new File(Environment.getExternalStorageDirectory(),"OTA");
        if(dir.exists())RomQueue.requireClear(dir);
        require(R11OtaAuthority.actual(ReleaseInfo.CODE)==ReleaseInfo.CODE,"VERSION");
        require(p.index.signed.equals(KernelIndex.load(c,false).index.signed),"REVISION");
        String state=KernelClient.request("romcheck",p.index,null,null);
        require(("ROMREADY "+p.route.name).equals(state),state.split(" ",2)[0]);
        state=KernelClient.request("check",p.index,null,null);
        require(("READY "+p.route.name).equals(state),state.split(" ",2)[0]);
        BatteryManager battery=c.getSystemService(BatteryManager.class);
        require(battery!=null,"BATTERY");
        int level=battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        boolean charging=battery.isCharging();
        require(R14KernelPlan.enough(level,charging,Long.MAX_VALUE,p.route.size),"BATTERY");
        require(R14KernelPlan.enough(level,charging,c.getCacheDir().getUsableSpace(),p.route.size),"SPACE");
    }
    // Caller holds KernelMenu's process-wide gate, including across the final recheck and SEND.
    static Prepared prepare(Context c)throws Exception{
        R14KernelPlan p=plan(c);
        if(p==null){
            if(R14KernelPlan.mayStart(phase(c),false))prefs(c).edit().putString(PHASE,"skip").commit();
            return null;
        }
        require(R14KernelPlan.mayStart(phase(c),false),"BUSY");
        require(p.route.source.equals(prefs(c).getString(SOURCE,p.route.source)),"BASE");
        if(!"ready".equals(phase(c))){
            require(prefs(c).edit().putString(SOURCE,p.route.source).putString(PHASE,"wait").commit(),"IO");
        }
        check(c,p);
        File f=File.createTempFile("r14-kernel-", ".part",c.getCacheDir());
        boolean ok=false;
        try{
            p.verify(f,c.getAssets().open(R14KernelPlan.PREFIX+p.route.filename()));
            require(prefs(c).edit().putString(PHASE,"ready").remove(REASON).commit(),"IO");
            ok=true;
            return new Prepared(p,f);
        }finally{if(!ok)f.delete();}
    }
    static void arm(Context c,R14KernelPlan p)throws Exception{
        require("ready".equals(phase(c))&&p.route.source.equals(prefs(c).getString(SOURCE,"")),"BUSY");
        check(c,p);
        // One synchronous preferences transaction before the first byte is sent.
        // Even on a disconnect or process death only a status/recovery check may follow.
        require(prefs(c).edit().putBoolean(BATCH,true).putString(PHASE,"sent").putString(EXPECT,p.expected)
            .remove(RETRIED).putBoolean("pending",true).commit(),"IO");
        dismiss(c);
    }
    static String confirmBoot(Context c)throws Exception{
        require(owner()&&"sent".equals(phase(c))&&R11OtaAuthority.actual(ReleaseInfo.CODE)==ReleaseInfo.CODE,"VERSION");
        String digest=KernelIdentity.digest();
        KernelBundle.Index index=KernelIndex.load(c,false).index;
        KernelBundle.Image live=index.find(digest);
        String reply=KernelClient.request("check",index,null,null);
        String expected=prefs(c).getString(EXPECT,"");
        if(R14KernelPlan.completed(expected,live,android.system.Os.uname().version,reply)){
            if(R14KernelPlan.DUAL){
                if(!java.util.Arrays.asList(Build.SUPPORTED_32_BIT_ABIS).contains("armeabi-v7a"))return "ABI";
                // This request also verifies both live services and the next-boot record.
                if(!("ABI_READY "+live.name).equals(KernelClient.request("abicheck",index,null,null)))return "ABI";
            }
            require(prefs(c).edit().putString(PHASE,"done").putBoolean("pending",false)
                .remove(PROMPT).remove(TOKEN).commit(),"IO");
            notice(c,true);
            return "DONE";
        }
        // The old pair is verified again after a declined write or successful rollback.
        if(R14KernelPlan.completed(prefs(c).getString(SOURCE,""),live,android.system.Os.uname().version,reply)){
            require(prefs(c).edit().putString(PHASE,R14KernelPlan.DUAL?"wait":"skip").putBoolean("pending",false).commit(),"IO");
            dismiss(c);
            return "RESTORED";
        }
        return reply.split(" ",2)[0];
    }
    private volatile Thread worker;
    private static boolean retry(Context c){
        return !prefs(c).getBoolean(RETRIED,false)&&prefs(c).edit().putBoolean(RETRIED,true).commit();
    }
    static boolean preflight(Context c){
        String old=phase(c);
        try{
            if("sent".equals(old)){
                String state=confirmBoot(c);
                if(state.matches("WAIT|BUSY|NO_SERVICE")&&retry(c))return true;
                if(visible(c))notice(c,false);
            }else if(old.isEmpty()||"wait".equals(old)){
                Prepared staged=prepare(c);
                if(staged!=null){
                    staged.discard();
                    if(R14KernelReceipt.recent(c))prefs(c).edit().putBoolean(PROMPT,true).commit();
                    notice(c,false);
                }
            }
        }catch(Exception failure){
            String code=failure.getMessage();
            if(code!=null&&code.matches("WAIT|BUSY|NO_SERVICE|VERSION")&&retry(c))return true;
            if("wait".equals(phase(c))){
                prefs(c).edit().putString(REASON,"BATTERY".equals(code)?"BATTERY":"SPACE".equals(code)?"SPACE":"WAIT").commit();
                notice(c,false);
            }else if("sent".equals(phase(c)))notice(c,false);
        }
        return false;
    }
    @Override public boolean onStartJob(JobParameters job){
        worker=new Thread(()->{
            Context c=getApplicationContext();
            boolean acquired=KernelMenu.beginRom();
            boolean again=false;
            try{
                again=acquired?preflight(c):retry(c);
            }finally{
                if(acquired)KernelMenu.endRom();
                if(worker==Thread.currentThread())jobFinished(job,again);
            }
        },"R14-KOTA-preflight");
        worker.start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters job){
        Thread t=worker;worker=null;
        if(t!=null)t.interrupt();
        return false; // Explicit retry only; no automatic write or reboot loops.
    }
}
