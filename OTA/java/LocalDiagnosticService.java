package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;

public final class LocalDiagnosticService extends Service {
    static final String START="com.wssyncmldm.diag.USER_START", STOP="com.wssyncmldm.diag.USER_STOP";
    static final String RUN="run", FULL="full_session";
    static final long DURATION=180000L;
    static final String CHANNEL="tb371fc_user_diagnostic_recording";
    static final int NOTIFICATION=0x54424431;
    static volatile boolean active;
    static volatile String captureScope;
    static volatile long endsAt, runId;
    private final Handler main=new Handler(Looper.getMainLooper());
    private long began;
    private JSONObject before;
    private JSONObject last;
    private JSONArray events;
    private int dropped;
    private boolean finishing;
    private PowerManager.WakeLock wake;
    private DiagnosticLogCapture signalCapture;
    private AdaptiveDiagnosticCore.Ledger adaptive;
    private final Runnable tick=new Runnable() {
        public void run() {
            if(!active||finishing) return;
            long now=SystemClock.elapsedRealtime();
            if(now>=endsAt) { finish("timeout"); return; }
            observe(now);
            main.postDelayed(this,Math.min(2000,Math.max(1,endsAt-now)));
        }
    };
    static void stop(Context c) {
        if(active) try { c.startService(new Intent(c,LocalDiagnosticService.class).setAction(STOP).putExtra(RUN,runId)); }
        catch(RuntimeException ignored){}
    }
    private void observe(long now) {
        JSONObject value=LocalDiagnosticSnapshot.sample(this);
        long elapsed=Math.min(DURATION,Math.max(0,now-began));
        adaptive.accept(AdaptiveDiagnosticOutput.frame(value),elapsed);
        if(last!=null&&last.toString().equals(value.toString())) return;
        last=value;
        if(events.length()>=AdaptiveDiagnosticCore.MAX_SAMPLES){dropped++;return;}
        try {
            JSONObject e=new JSONObject(); e.put("elapsed_ms",Math.min(DURATION,Math.max(0,now-began)));
            e.put("state",value); events.put(e);
        } catch(Exception ignored){}
    }
    @Override public int onStartCommand(Intent i,int flags,int id) {
        if(i==null){if(!active)stopSelf();return START_NOT_STICKY;}
        String a=i.getAction();
        if(STOP.equals(a)) {
            if(active && i.getLongExtra(RUN,-1)==runId) finish("user_stop");
            else if(!active && !finishing) stopSelf();
            return START_NOT_STICKY;
        }
        if(!START.equals(a)||active||finishing||LocalDiagnosticStore.busy){
            if(!active&&!finishing)stopSelf();
            return START_NOT_STICKY;
        }
        String requested=i.getStringExtra(LocalDiagnosticActivity.SCOPE);
        if(requested==null||!requested.matches("[a-f0-9-]{36}")){stopSelf();return START_NOT_STICKY;}
        captureScope=requested;
        NotificationManager nm=getSystemService(NotificationManager.class);
        createChannel(nm);
        NotificationChannel ch=nm.getNotificationChannel(CHANNEL);
        if(!nm.areNotificationsEnabled()||ch==null||ch.getImportance()==NotificationManager.IMPORTANCE_NONE){
            LocalDiagnosticStore.failed=true;stopSelf();return START_NOT_STICKY;
        }
        began=SystemClock.elapsedRealtime(); endsAt=began+DURATION; runId=began; 
        try { startForeground(NOTIFICATION,notification(began),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE); }
        catch(RuntimeException e){LocalDiagnosticStore.failed=true;stopSelf();return START_NOT_STICKY;}
        LocalDiagnosticStore.newOwner(this,captureScope);
        LocalDiagnosticStore.failed=false; finishing=false; active=true; dropped=0;
        signalCapture=new DiagnosticLogCapture(this,began,i.getBooleanExtra(FULL,false));
        events=new JSONArray();last=null; before=LocalDiagnosticSnapshot.sample(this);
        adaptive=new AdaptiveDiagnosticCore.Ledger();
        adaptive.accept(AdaptiveDiagnosticOutput.frame(before),0);
        try {
            wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TB371FC:UserDiagnostic");
            wake.setReferenceCounted(false);wake.acquire(DURATION+5000);
        } catch(RuntimeException ignored){}
        main.post(tick);
        return START_NOT_STICKY;
    }
    static void createChannel(NotificationManager nm) {
        NotificationChannel c=new NotificationChannel(CHANNEL,"Device diagnostic recording",NotificationManager.IMPORTANCE_LOW);
        c.setSound(null,null); c.enableVibration(false); c.setShowBadge(false); nm.createNotificationChannel(c);
    }
    private Notification notification(long start) {
        Intent view=new Intent(this,LocalDiagnosticActivity.class).putExtra(LocalDiagnosticActivity.SCOPE,captureScope).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open=PendingIntent.getActivity(this,731,view,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Intent stop=new Intent(this,LocalDiagnosticService.class).setAction(STOP).putExtra(RUN,runId);
        PendingIntent end=PendingIntent.getService(this,(int)runId,stop,PendingIntent.FLAG_CANCEL_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(LocalDiagnosticActivity.text(this,"기기 진단 · 재현 기록 중","Device diagnostic recording"))
            .setContentText(LocalDiagnosticActivity.text(this,"기록만 저장됩니다. 자동으로 전송하지 않습니다.","Recording locally. Nothing is sent automatically."))
            .setWhen(System.currentTimeMillis()+DURATION).setShowWhen(true)
            .setUsesChronometer(true).setChronometerCountDown(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open).addAction(new Notification.Action.Builder(null,
                LocalDiagnosticActivity.text(this,"기록 중지","Stop recording"),end).build()).build();
    }
    private void finish(String reason) {
        if(!active||finishing)return;
        finishing=true; main.removeCallbacks(tick);
        long now=SystemClock.elapsedRealtime();
        DiagnosticLogCapture result=signalCapture;
        if(result!=null)result.stop();
        observe(now);
        JSONObject after=last==null?before:last;
        long elapsed=Math.min(DURATION,Math.max(0,SystemClock.elapsedRealtime()-began));
        signalCapture=null;
        AdaptiveDiagnosticCore.Ledger completed=adaptive;
        adaptive=null;
        LocalDiagnosticStore.record(this,captureScope,reason,elapsed,before,after,events,dropped,result,completed,()->{
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf();
        });
        active=false;endsAt=0;
        if(wake!=null&&wake.isHeld())wake.release();
    }
    @Override public void onDestroy() {
        main.removeCallbacks(tick);
        if(wake!=null&&wake.isHeld())wake.release();
        if(signalCapture!=null){signalCapture.discard();signalCapture=null;}
        if(active&&!finishing)LocalDiagnosticStore.failed=true;
        active=false;endsAt=0; super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
