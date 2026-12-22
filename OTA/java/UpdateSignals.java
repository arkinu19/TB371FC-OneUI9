package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.content.*;
import java.util.UUID;


final class UpdateSignals {
    static final String NOTICE="notice_update", KERNEL="edge_kernel", ROM="edge_rom",
            UNREAD="edge_unread", TAP="com.wssyncmldm.OPEN_ANNOUNCEMENTS";
    private static final String TOKEN="edge_token", SEEN="edge_seen", CHANNEL="tb371fc_announcements";
    private static final int ID=3712750;

    static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("tb371fc_ota_prefs",0);
    }
    static boolean enabled(Context c){
        return "official".equals(OtaCheckJobService.getOtaPushTrack(c));
    }
    private static String title(Context c){
        return QaLocale.text(c.getResources().getConfiguration().getLocales().get(0),
            "새 공지사항","New announcement","新しいお知らせ","新公告","新公告","Thông báo mới","Новое объявление");
    }
    private static String detail(Context c){
        return QaLocale.text(c.getResources().getConfiguration().getLocales().get(0),
            "새 TB371FC 공지사항이 등록되면 알려줍니다.",
            "Notify when a new TB371FC announcement is posted.",
            "新しいTB371FCのお知らせが登録されたときに通知します。",
            "发布新的 TB371FC 公告时通知。",
            "發布新的 TB371FC 公告時通知。",
            "Thông báo khi có thông báo TB371FC mới.",
            "Уведомляет о новых объявлениях TB371FC.");
    }
    static String ensureChannel(Context c){
        String channelId=OtaNotificationChannels.ensure(c,CHANNEL,title(c),detail(c));
        if(!CHANNEL.equals(channelId)){
            NotificationManager nm=c.getSystemService(NotificationManager.class);
            if(nm!=null){
                try{nm.deleteNotificationChannel(CHANNEL);}catch(Throwable ignored){}
            }
        }
        return channelId;
    }
    static synchronized void push(Context c,String key,int revision){
        SharedPreferences p=prefs(c);
        if(!enabled(c)||!KernelPushPolicy.novel(revision,p.getInt(key,0)))return;
        SharedPreferences.Editor e=p.edit().putInt(key,revision);
        if(KERNEL.equals(key)){e.apply();return;}
        String token=UUID.randomUUID().toString();
        e.putBoolean(UNREAD,true).putString(TOKEN,token).apply();
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm==null||!nm.areNotificationsEnabled())return;
        String channelId=ensureChannel(c);
        NotificationChannel channel=nm.getNotificationChannel(channelId);
        if(channel!=null&&channel.getImportance()==NotificationManager.IMPORTANCE_NONE)return;
        String title=title(c);
        Intent i=new Intent(c,UserInitEntryActivity.class).setAction(TAP).putExtra(TOKEN,token)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap=PendingIntent.getActivity(c,ID,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(ID,new Notification.Builder(c,channelId).setContentTitle(title)
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setCategory(Notification.CATEGORY_STATUS)
                .setContentIntent(tap).setAutoCancel(true).build());
    }
    static boolean take(Context c,Intent i){
        if(i==null||!TAP.equals(i.getAction()))return false;
        SharedPreferences p=prefs(c);
        String token=p.getString(TOKEN,null);
        if(token==null||!token.equals(i.getStringExtra(TOKEN)))return false;
        p.edit().remove(TOKEN).apply();
        i.removeExtra(TOKEN);
        return true;
    }
    // An older in-flight response cannot acknowledge a later push or undo a read.
    static void feed(Context c,String id,boolean populated,int revision,String baseline,boolean viewed){
        SharedPreferences p=prefs(c);
        EdgePolicy.Feed result=EdgePolicy.feed(viewed,populated,revision,p.getInt(NOTICE,0),baseline,baseline(c),id);
        SharedPreferences.Editor e=p.edit();
        if(result==EdgePolicy.Feed.READ){
            e.putString(SEEN,id).putBoolean(UNREAD,false).remove(TOKEN).apply();
            NotificationManager nm=c.getSystemService(NotificationManager.class);
            if(nm!=null)nm.cancel(ID);
        }else if(result==EdgePolicy.Feed.BASELINE)e.putString(SEEN,id).apply();
        else if(result==EdgePolicy.Feed.NEW)e.putBoolean(UNREAD,true).apply();
    }
    static String fingerprint(org.json.JSONArray rows)throws Exception{
        byte[] bytes=rows.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return android.util.Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(bytes),
                android.util.Base64.NO_WRAP);
    }
    static String baseline(Context c){return prefs(c).getString(SEEN,"");}
    static boolean available(KernelIdentity id){
        if(id==null||id.index==null||id.image==null||"unknown".equals(id.image.variant))return false;
        for(KernelBundle.Profile route:KernelChoices.list(id.index,id.image,true)){
            KernelBundle.Image target=id.index.images.get(route.catalogTarget);
            if(target!=null&&!"test".equals(target.status))return true;
        }
        return false;
    }
}
