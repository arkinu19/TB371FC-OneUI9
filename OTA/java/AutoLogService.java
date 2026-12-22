package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static com.idm.fotaagent.enabler.ui.userinit.AutoLogData.*;

/** One visible, consent-bound sampler. No wake lock, raw dump, ticket or privileged network client. */
public final class AutoLogService extends Service {
    private static final String CHANNEL="tb371fc_hourly_diagnostics_v1";
    private static final String DETAIL_WAKE="com.wssyncmldm.autolog.DETAIL_WAKE";
    private static final int ID=0x54424432;
    private final ScheduledExecutorService serial=Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService network=Executors.newSingleThreadExecutor();
    private ScheduledFuture<?> scheduled;
    private long scheduleVersion;
    private volatile String session="";
    private AutoLogEngine engine;
    private String engineSession="";
    private long lastTick,previousSec,nextSample;
    private long nextDetailUpload;
    private long nextUploadRetry;
    private String detailUploadState="";
    private volatile boolean detailUploadQueued;
    private volatile boolean force;
    private String noticeState="";
    private static final long POLL=60000L;
    private int delay=20;
    private boolean registered;
    private final BroadcastReceiver power=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent){force=true;schedule(0);}
    };
    static boolean notifications(Context c){
        try{
            NotificationManager nm=c.getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,AutoLogUi.title(c),NotificationManager.IMPORTANCE_LOW));
            return nm.areNotificationsEnabled()&&nm.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;
        }catch(Exception failed){return false;}
    }
    static void wakeDetail(Context context){
        if(!AutoLog.enabled(context))return;
        try{context.startForegroundService(new Intent(context,AutoLogService.class).setAction(DETAIL_WAKE));}
        catch(RuntimeException deferred){/* The active service also observes the next local state on its timer. */}
    }
    private Notification notice(){
        int flags=PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open=PendingIntent.getActivity(this,ID,new Intent(this,UserInitEntryActivity.class)
            .setAction(AutoLogUi.ACTION_OPEN).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),flags);
        PendingIntent stop=PendingIntent.getBroadcast(this,ID,new Intent(this,AutoLogReceiver.class)
            .setAction(AutoLog.STOP).putExtra("session",session),flags);
        Locale l=getResources().getConfiguration().getLocales().get(0);
        String body=QaLocale.text(l,"자동 진단 중 · 기기별 비공개 Discord 채널","Diagnostics · Private Discord channel",
            "診断中 · 非公開 Discord","诊断中 · 私密 Discord","診斷中 · 私人 Discord","Chẩn đoán · Discord riêng","Диагностика · Закрытый Discord");
        if(AutoLog.pendingPlan(this)!=null)body=QaLocale.text(l,"개발자 진단 요청 · 눌러서 범위 확인 및 결정",
            "Developer request · Tap to review and decide","開発者の診断リクエスト · タップして確認",
            "开发者诊断请求 · 点按审核","開發者診斷請求 · 點按檢查","Yêu cầu từ nhà phát triển · Chạm để xem","Запрос разработчика · Нажмите для проверки");
        else if(AutoLog.protectedMode(this))body=QaLocale.text(l,"배터리·발열 보호 중 · 측정 간격 연장",
            "Battery or heat protection · Reduced sampling","電池・温度保護中","电池或温度保护中","電池或溫度保護中","Đang bảo vệ pin và nhiệt","Защита батареи и температуры");
        else if(AutoLog.focused(this))body=QaLocale.text(l,"집중 진단 중 · 눌러서 상태 확인","Focused diagnostics · Tap to review",
            "集中診断中","正在集中诊断","正在集中診斷","Đang chẩn đoán chuyên sâu","Интенсивная диагностика");
        else if(AutoLog.selected(this,session)!=null)body=QaLocale.text(l,"개발자 진단 설정 적용 중 · 눌러서 확인",
            "Developer diagnostic plan active","開発者の診断設定を適用中","已应用开发者诊断设置","已套用開發者診斷設定",
            "Đang áp dụng chẩn đoán của nhà phát triển","Применён план разработчика");
        String detail=AutoLogDetail.notice(this,session);
        if(!detail.isEmpty())body=detail;
        String off=QaLocale.text(l,"끄기","Turn off","オフ","关闭","關閉","Tắt","Отключить");
        return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(AutoLogUi.title(this)).setContentText(body).setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
            .addAction(new Notification.Action.Builder((android.graphics.drawable.Icon)null,off,stop).build()).build();
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        String group=AutoLog.group(this);
        if(group.isEmpty()){stopSelf();return START_NOT_STICKY;}
        if(group.equals(session)){
            if(i==null||!DETAIL_WAKE.equals(i.getAction()))force=true;
            schedule(0);return START_STICKY;
        }
        session=group;
        try{
            if(!notifications(this))throw new IllegalStateException();
            startForeground(ID,notice(),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            IntentFilter f=new IntentFilter(Intent.ACTION_POWER_CONNECTED);
            f.addAction(Intent.ACTION_POWER_DISCONNECTED);f.addAction(Intent.ACTION_SCREEN_ON);
            registerReceiver(power,f,Context.RECEIVER_NOT_EXPORTED);registered=true;
            schedule(0);
        }catch(Exception disabled){
            AutoLog.setEnabled(this,false);stopSelf();return START_NOT_STICKY;
        }
        return START_STICKY;
    }
    private synchronized void schedule(int seconds){
        if(serial.isShutdown()||session.isEmpty())return;
        if(scheduled!=null&&scheduled.getDelay(TimeUnit.MILLISECONDS)<=TimeUnit.SECONDS.toMillis(seconds))return;
        if(scheduled!=null)scheduled.cancel(false);
        long version=++scheduleVersion;
        scheduled=serial.schedule(()->{
            synchronized(this){
                if(version!=scheduleVersion)return;
                scheduled=null;
            }
            tick();
        },seconds,TimeUnit.SECONDS);
    }
    private void tick(){
        String g=session;
        if(!AutoLog.live(this,g))return;
        try{
            if(!notifications(this)){synchronized(AutoLog.class){if(AutoLog.live(this,g))AutoLog.setEnabled(this,false);}return;}
            long now=AutoLog.clock(this),elapsed=SystemClock.elapsedRealtime();
            if(lastTick>0&&elapsed-lastTick<5000){delay=5;return;}
            lastTick=elapsed;
            SharedPreferences pref=AutoLog.prefs(this);
            Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level=battery==null?-1:battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
            int scale=battery==null?0:battery.getIntExtra(BatteryManager.EXTRA_SCALE,0);
            int temp=battery==null?0:battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0);
            boolean guard=AutoLogEngine.guard(level>=0&&scale>0?(int)(100L*level/scale):-1,temp,
                getSystemService(PowerManager.class).getCurrentThermalStatus());
            AutoLogQueue queue=new AutoLogQueue(AutoLog.folder(this),g);
            boolean refresh,expired,measure;
            long poll=guard?180000L:POLL;
            synchronized(AutoLog.class){
                if(!AutoLog.live(this,g))return;
                SharedPreferences.Editor state=pref.edit().putInt("protected",guard?1:0);
                if(guard!=AutoLog.protectedMode(this))force=true;
                AutoLogPlan plan=AutoLog.selected(this,g);
                if(guard&&plan!=null&&plan.mode.equals("once")){
                    state.putString("oncePlan","").putString("controlState","blocked").apply();
                    state=pref.edit();
                    plan=AutoLog.selected(this,g);
                }
                String id=AutoLogEngine.identity(plan);
                boolean changed=!id.equals(pref.getString("engine","0:0"));
                if(engine==null||!engine.identity.equals(id)||!g.equals(engineSession)){
                    engine=new AutoLogEngine(plan,AutoLog.allowed(this),AutoLog.events(this));
                    if(!changed&&engine.events)engine.restore(now,pref.getLong("focusedUntil",0));
                    engineSession=g;previousSec=0;nextSample=0;
                }
                engine.protect=guard;
                long period=engine.period();
                long due=pref.getLong("due",now+period);
                expired=due<=now;
                if(!engine.once()&&period!=pref.getLong("period",HOUR)){
                    due=now+period;
                    state.putLong("period",period).putLong("due",due);
                }
                long age=now-pref.getLong("policyTime",0);
                refresh=expired||age>=poll||age<0;
                if(changed)queue.endPlan(now);
                else if(expired)queue.closePeriod(now);
                if(changed){
                    state.putLong("apexSince",System.currentTimeMillis()/1000+1).putLong("since",System.currentTimeMillis()/1000+1)
                        .putString("engine",id).putLong("focusedUntil",0).putInt("available",-1);
                }
                if((!engine.once()&&due-now>period)||expired)state.putLong("due",now+period);
                if(refresh)state.putLong("policyTime",now);
                state.apply();
                measure=force||changed||now>=nextSample;
                force=false;
            }
            boolean immediate=measure&&sample(g,engine,now,queue,battery);
            if(measure)nextSample=now+delay*1000L;
            if(!guard)sampleDetail(g);
            final boolean backlog;
            synchronized(AutoLog.class){
                if(!AutoLog.live(this,g)||!g.equals(session))return;
                backlog=!guard&&queue.pending(now)>0;
            }
            // New reports can send immediately. A retained packet retries after two minutes.
            final boolean send=expired||immediate||(backlog&&elapsed>=nextUploadRetry);
            if(send)nextUploadRetry=elapsed+120000L;
            String detail=AutoLogDetail.status(this,g);
            boolean detailReady=detail.endsWith("|ready");
            boolean uploadDetail=!guard&&detailReady&&!detailUploadQueued&&
                (!detail.equals(detailUploadState)||elapsed>=nextDetailUpload);
            if(uploadDetail){
                detailUploadQueued=true;
                detailUploadState=detail;
                nextDetailUpload=elapsed+30000L;
            }
            if(send||refresh||uploadDetail)network.execute(()->{
                try{
                    // Confirm the one-shot plan revision before its report is interpreted by the relay.
                    if(immediate)transfer(g,queue,false,true,false);
                    transfer(g,queue,send,true,uploadDetail);
                }finally{
                    if(uploadDetail){
                        detailUploadQueued=false;
                        if(g.equals(session)&&AutoLog.live(this,g))
                            schedule(detail.equals(AutoLogDetail.status(this,g))?30:0);
                    }
                }
            });
            synchronized(AutoLog.class){
                if(!AutoLog.live(this,g))return;
                String badge=AutoLog.pendingPlan(this)!=null?"pending":guard?"guard":AutoLog.focused(this)?"focus":engine.identity;
                badge+=":"+detail;
                if(!noticeState.equals(badge)){
                    getSystemService(NotificationManager.class).notify(ID,notice());
                    noticeState=badge;
                }
            }
            long current=AutoLog.clock(this);
            long left=Math.min(nextSample,pref.getLong("due",now+HOUR))-current;
            left=Math.min(left,pref.getLong("policyTime",now)+poll-current);
            if(engine.plan!=null)left=Math.min(left,AutoLog.expires(this)-System.currentTimeMillis());
            if(force||!engine.identity.equals(AutoLogEngine.identity(AutoLog.selected(this,g))))left=0;
            left=Math.min(left,AutoLogDetail.delay(this,g));
            if(backlog||(!guard&&send))
                left=Math.min(left,Math.max(0,nextUploadRetry-SystemClock.elapsedRealtime()));
            if(!guard&&detailReady&&!detailUploadQueued)
                left=Math.min(left,Math.max(0,nextDetailUpload-SystemClock.elapsedRealtime()));
            delay=(int)Math.max(5,(left+999)/1000);
        }catch(Exception unavailable){delay=60;}
        finally{if(g.equals(session)&&AutoLog.live(this,g))schedule(delay);}
    }
    private boolean sample(String g,AutoLogEngine e,long now,AutoLogQueue q,Intent battery)throws Exception{
        Policy p=e.policy;
        boolean scan=e.discover(now);
        int plugged=battery==null?0:battery.getIntExtra(BatteryManager.EXTRA_PLUGGED,0);
        boolean on=plugged>0;
        long sec=System.currentTimeMillis()/1000L,since=AutoLog.prefs(this).getLong("since",sec+1);
        // Outside event windows, compact counters at most once per minute; ADC readings remain independent.
        int mask=e.mask(now,sec,since);
        Map<String,Integer> values=new TreeMap<>();
        boolean measured=false;
        if(mask!=0&&AutoLog.live(this,g)){
            try{
                values=parse(probe(mask,since,scan,AutoLogData.channel(g),e.plan==null?"":e.plan.text,0),mask);
                measured=!values.isEmpty();
            }catch(Exception unavailable){/* The Android-level fallbacks never substitute for USB input. */}
        }
        long start=AutoLog.prefs(this).getLong("apexSince",since);
        Map<String,Integer> apex=null;
        if((mask&16)!=0&&start>0&&start<sec&&AutoLog.live(this,g)){
            try{
                String raw=probe(16,start,false,AutoLogData.channel(g),e.plan==null?"":e.plan.text,sec);
                Map<String,Integer> row=parse(raw,16);
                if(row.isEmpty()||(row.size()==10&&row.getOrDefault("x6",0)==114053)){
                    for(int i=6;!row.isEmpty()&&i<=15;i++)if(!row.containsKey("x"+i))throw new IOException("APEX");
                    apex=row;
                }
            }catch(Exception unavailable){/* Preserve the APEX cursor for a later poll. */}
        }
        if(!measured&&mask!=0)values.put("gaps",1);
        if(previousSec>0&&sec-previousSec>Math.max(300,Math.max(1,e.interval(on))*2))add(values,63,"gaps",sec-previousSec);
        previousSec=sec;
        if(battery!=null){
            add(values,mask,"plugged",plugged);
            int level=battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
            int scale=battery.getIntExtra(BatteryManager.EXTRA_SCALE,0);
            if(level>=0&&level<=scale&&scale>0)add(values,mask,"battery_pct",level*100L/scale);
            add(values,mask,"battery_mv",battery.getIntExtra(BatteryManager.EXTRA_VOLTAGE,Integer.MIN_VALUE));
            add(values,mask,"battery_dc",battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE));
            if((mask&1)!=0){
                int ua=getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
                if(ua!=Integer.MIN_VALUE)add(values,mask,"battery_ma",ua/1000);
            }
        }
        PowerManager pm=getSystemService(PowerManager.class);
        if((mask&4)!=0)add(values,mask,"screen_on",pm.isInteractive()?1:0);
        add(values,mask,"thermal_state",pm.getCurrentThermalStatus());
        on|=values.getOrDefault("usb_online",0)==1;
        if(values.isEmpty()){
            delay=e.once()?5:Math.min(60,e.interval(on));
            synchronized(AutoLog.class){
                if(AutoLog.live(this,g)&&since>sec+1)AutoLog.prefs(this).edit().putLong("since",sec+1).apply();
            }
            return false;
        }
        delay=e.observe(values,on,now,scan);
        if(!e.protect&&(p.groups&56)!=0&&(e.plan==null||e.plan.interval==0))delay=Math.min(values.getOrDefault("log_partial",0)==1?60:240,delay);
        synchronized(AutoLog.class){
            if(!AutoLog.live(this,g)||!g.equals(session))return false;
            if(!e.identity.equals(AutoLogEngine.identity(AutoLog.selected(this,g)))){delay=5;return false;}
            long next=cursor(since,sec,AutoLogEngine.collected(mask,values));
            if(apex!=null&&!apex.isEmpty())apex.put("scope",0);
            q.record(now,build(android.system.Os.uname().version),p.revision,KernelBundle.ROM_CODE,
                (int)getPackageManager().getPackageInfo(getPackageName(),0).getLongVersionCode(),values,e.protect?0:e.pre,apex);
            SharedPreferences.Editor state=AutoLog.prefs(this).edit().putString("engine",e.identity)
                .putLong("focusedUntil",e.focusedUntil()).putInt("available",e.available());
            if(next!=since)state.putLong("since",next);
            if(apex!=null){
                state.putLong("apexSince",sec);
            }else if(start>sec+1)state.putLong("apexSince",sec+1);
            else if(!AutoLog.prefs(this).contains("apexSince"))state.putLong("apexSince",since);
            if(e.plan!=null&&e.plan.delegated&&p.revision==AutoLog.prefs(this).getInt("controlRevision",0)){
                state.putString("controlState","applied");
                if(e.once()){
                    q.finish(now);
                    state.putString("oncePlan","").putInt("awaitAck",p.revision).putString("ackFile",q.lastReady());
                }
            }
            state.apply();
            return e.once();
        }
    }
    private void sampleDetail(String g){
        AutoLogDetailPlan plan=AutoLogDetail.active(this,g);
        if(plan==null)return;
        long since=AutoLogDetail.since(this,g,plan);
        if(since<0||since>System.currentTimeMillis()/1000)return;
        // The privileged service exchange is omitted from the public source.
        String rows="error unavailable";
        AutoLogDetail.record(this,g,plan,rows);
    }
    private String probe(int mask,long since,boolean scan,String channel,String wire,long end)throws Exception{
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }
    private void transfer(String g,AutoLogQueue queue,boolean upload,boolean refresh,boolean uploadDetail){
        if(!AutoLog.live(this,g)||!session.equals(g))return;
        List<File> outbound=Collections.emptyList();
        if(upload)synchronized(AutoLog.class){
            if(!AutoLog.live(this,g)||!session.equals(g))return;
            outbound=queue.outbound(AutoLog.clock(this));
        }
        boolean older=false;
        for(File file:outbound){
            try{
                AutoLogQueue.Packet packet;
                synchronized(AutoLog.class){
                    if(!AutoLog.live(this,g)||!session.equals(g))return;
                    if(!file.isFile())continue;
                    try{packet=queue.read(file);}catch(IOException invalid){file.delete();continue;}
                }
                boolean delivered;
                try{
                    if(older)packet=queue.read(file,true);
                    delivered=AutoLogTransport.send(this,g,packet);
                }catch(IOException refused){
                    // An older relay refuses the whole batch for one unknown counter. Ask again without them.
                    String code=String.valueOf(refused.getMessage());
                    if(older||!code.equals("http_400")&&!code.equals("http_409"))throw refused;
                    delivered=AutoLogTransport.send(this,g,queue.read(file,true));
                    older=true;
                }
                if(!delivered){
                    android.util.Log.w("TbAutoLog","upload ack_mismatch");
                    continue;
                }
                android.util.Log.i("TbAutoLog","upload ok");
                synchronized(AutoLog.class){
                    if(!AutoLog.live(this,g))return;
                    SharedPreferences pref=AutoLog.prefs(this);
                    SharedPreferences.Editor ack=pref.edit().putLong("success",System.currentTimeMillis());
                    if(file.getName().equals(pref.getString("ackFile",""))&&
                        pref.getInt("awaitAck",-1)==pref.getInt("controlRevision",0)&&
                        "applied".equals(pref.getString("controlState",""))){
                        ack.putString("controlState","completed").putString("ackFile","");
                    }
                    ack.apply();
                    if(!file.delete())break;
                }
            }catch(Exception offline){
                android.util.Log.w("TbAutoLog","upload failed: "+offline.getClass().getSimpleName()+": "+offline.getMessage());
                if(!AutoLog.live(this,g))return;
            }
        }
        if(refresh&&AutoLog.live(this,g)&&g.equals(session)){
            String device=AutoLogData.channel(g);
            String detail=AutoLogDetail.status(this,g);
            boolean disclosed=requestPlan(g,device,true,detail);
            if(uploadDetail&&disclosed&&detail.endsWith("|ready")&&AutoLog.live(this,g)&&g.equals(session)&&!AutoLog.protectedMode(this)){
                try{AutoLogTransport.sendDetail(this,g,detail);}catch(Exception retry){/* Bounded by signed expiry. */}
            }
            synchronized(AutoLog.class){
                if(!AutoLog.live(this,g)||!g.equals(session)||!AutoLog.remote(this))return;
                SharedPreferences pref=AutoLog.prefs(this);
                long age=AutoLog.clock(this)-pref.getLong("allTime",0);
                if(pref.getInt("suppressLegacy",0)!=0||(age>=0&&age<900000L))return;
                pref.edit().putLong("allTime",AutoLog.clock(this)).apply();
            }
            requestPlan(g,device,false,null);
            requestPlan(g,"all",false,null);
        }
    }
    private boolean requestPlan(String g,String target,boolean control,String detailState){
        if(!AutoLog.live(this,g)||!g.equals(session))return false;
        try{
            String wire=AutoLogTransport.plan(this,g,target,control,detailState);
            if(wire.isEmpty())return true;
            if(control&&(wire.contains("\nTBDIAG4|")||wire.contains("\nTBDIAG5|"))){
                if(AutoLogDetail.receive(this,g,wire))schedule(0);
                return true;
            }
            if(control==AutoLogPlan.isControl(wire)&&AutoLog.accept(this,g,target,wire)){
                force=true;schedule(5);
            }
            return true;
        }catch(Exception keepLast){return false;/* Local expiry also applies while offline. */}
    }
    @Override public void onDestroy(){
        session="";
        serial.shutdownNow();network.shutdownNow();
        if(registered)unregisterReceiver(power);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
