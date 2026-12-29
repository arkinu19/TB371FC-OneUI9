package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import java.util.Locale;
import org.json.JSONObject;

/** Keeps the process running while a ROM download is active. It holds no state and makes no decision. */
public final class OtaDownloadService extends Service {
    private static final int ID=37197;
    private static final String CHANNEL="ota_download";
    private static long last;
    // Stopping a service that has not reached startForeground yet would crash the app.
    private static boolean up;
    private static String word(Context c,int i){
        Locale l=c.getResources().getConfiguration().getLocales().get(0);
        if(i==0)return QaLocale.text(l,"업데이트 다운로드 중","Downloading update","更新をダウンロード中","正在下载更新","正在下載更新","Đang tải bản cập nhật","Загрузка обновления");
        if(i==1)return QaLocale.text(l,"다운로드 완료. 눌러서 설치하세요.","Download complete. Tap to install.","ダウンロード完了。タップしてインストールします。","下载完成。点按即可安装。","下載完成。輕觸即可安裝。","Đã tải xong. Nhấn để cài đặt.","Загрузка завершена. Нажмите, чтобы установить.");
        return QaLocale.text(l,"다운로드가 중단되었습니다. 눌러서 이어받으세요.","The download stopped. Tap to continue it.","ダウンロードが中断しました。タップして続行します。","下载已中断。点按可继续。","下載已中斷。輕觸即可繼續。","Quá trình tải đã dừng. Nhấn để tiếp tục.","Загрузка прервана. Нажмите, чтобы продолжить.");
    }
    private static Notification.Builder notice(Context c,String text){
        c.getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL,word(c,0),NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(c,ID,new Intent(c,UserInitEntryActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(text).setContentIntent(open).setOnlyAlertOnce(true).setShowWhen(false);
    }
    private static Notification running(Context c){
        JSONObject row=OtaDownload.row();
        long size=row==null?0:row.optLong("size_bytes");
        int percent=size>0?(int)(OtaDownload.done()*100/size):0;
        return notice(c,word(c,0)).setOngoing(true).setContentText((row==null?"":row.optString("version_name")+" · ")+percent+"%")
            .setProgress(100,percent,size<=0).build();
    }
    static void start(Context c){
        last=0;
        try{c.startForegroundService(new Intent(c,OtaDownloadService.class));}
        catch(RuntimeException refused){android.util.Log.w("TB371FC_OTA","Download runs without a notification",refused);}
    }
    static void progress(Context c){
        long now=android.os.SystemClock.elapsedRealtime();
        if(OtaDownload.row()==null||now-last<1000)return;
        last=now;
        c.getSystemService(NotificationManager.class).notify(ID,running(c));
    }
    static void finish(Context c,OtaDownload.Result end){
        if(up)c.stopService(new Intent(c,OtaDownloadService.class));
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        nm.cancel(ID);
        if(!OtaDownload.watched()&&!end.cancelled)
            nm.notify(ID+1,notice(c,word(c,end.problem==null?1:2)).setSmallIcon(android.R.drawable.stat_sys_download_done).setAutoCancel(true).build());
    }
    @Override public void onDestroy(){up=false;super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        getSystemService(NotificationManager.class).cancel(ID+1);
        startForeground(ID,running(this),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        up=true;
        if(OtaDownload.row()==null)stopSelf();
        return START_NOT_STICKY;
    }
}
