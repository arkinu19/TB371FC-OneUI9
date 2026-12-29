package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;
import android.widget.Toast;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Removes or restores Samsung Pass, which has no uninstall button because it is part of the system image. */
final class SamsungPassPanel {
    private static final Executor IO=Executors.newSingleThreadExecutor();
    private final Activity a;
    private final TextView summary;
    private final Handler main=new Handler(Looper.getMainLooper());
    private String state;
    private boolean busy;

    SamsungPassPanel(Activity a,TextView summary){this.a=a;this.summary=summary;send("state",false);}
    private static String t(Activity a,String... text){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),text[0],text[1],text[2],text[3],text[4],text[5],text[6]);
    }
    static String title(Activity a){return t(a,"삼성 패스 삭제","Remove Samsung Pass","Samsung Passを削除","删除三星 Pass","刪除三星 Pass","Xóa Samsung Pass","Удалить Samsung Pass");}
    private void show(){
        if(busy)summary.setText(t(a,"처리 중…","Working…","処理中…","正在处理…","正在處理…","Đang xử lý…","Выполняется…"));
        else if("PASS ON".equals(state))summary.setText(t(a,"설치됨 · 눌러서 삭제","Installed · Tap to remove","インストール済み・タップして削除","已安装 · 点按删除","已安裝 · 輕觸刪除","Đã cài · Chạm để xóa","Установлен · Нажмите, чтобы удалить"));
        else if("PASS OFF".equals(state))summary.setText(t(a,"삭제됨 · 눌러서 다시 설치","Removed · Tap to install again","削除済み・タップして再インストール","已删除 · 点按重新安装","已刪除 · 輕觸重新安裝","Đã xóa · Chạm để cài lại","Удалён · Нажмите, чтобы установить снова"));
        else summary.setText(t(a,"상태를 확인하지 못했습니다.","Status unavailable.","状態を確認できません。","无法获取状态。","無法取得狀態。","Không đọc được trạng thái.","Состояние недоступно."));
    }
    void open(){
        if(busy)return;
        if(state==null){send("state",true);return;}
        boolean on=state.equals("PASS ON");
        OtaSurface.dialog(a).setTitle(on?title(a):t(a,"삼성 패스 다시 설치","Install Samsung Pass again","Samsung Passを再インストール","重新安装三星 Pass","重新安裝三星 Pass","Cài lại Samsung Pass","Установить Samsung Pass снова"))
            .setMessage(on?t(a,
                "삼성 패스와 자동 완성 앱을 삭제합니다. 이 태블릿에 저장된 삼성 패스 데이터도 지워집니다. 자동 완성을 삼성 패스로 쓰고 있었다면 Google로 바뀝니다. 나중에 여기에서 앱을 다시 설치할 수 있지만 지워진 데이터는 돌아오지 않습니다.",
                "Samsung Pass and its autofill app will be removed, with the Samsung Pass data stored on this tablet. If autofill uses Samsung Pass, it changes to Google. You can install the apps again here later, but the removed data does not come back.",
                "Samsung Passと自動入力アプリを、このタブレットに保存されたデータとともに削除します。自動入力に使用中の場合はGoogleに変わります。アプリは後でここから再インストールできますが、データは戻りません。",
                "将删除三星 Pass 及其自动填充应用，以及保存在此平板电脑上的三星 Pass 数据。若自动填充正在使用三星 Pass，将改为 Google。之后可在此重新安装应用，但已删除的数据无法恢复。",
                "將刪除三星 Pass 及其自動填入應用程式，以及儲存在此平板電腦上的三星 Pass 資料。若自動填入正在使用三星 Pass，將改為 Google。之後可在此重新安裝應用程式，但已刪除的資料無法復原。",
                "Samsung Pass và ứng dụng tự động điền sẽ bị xóa cùng dữ liệu Samsung Pass trên máy này. Nếu tự động điền đang dùng Samsung Pass, nó sẽ chuyển sang Google. Bạn có thể cài lại ứng dụng tại đây, nhưng dữ liệu đã xóa không khôi phục được.",
                "Samsung Pass и его приложение автозаполнения будут удалены вместе с данными на этом планшете. Если автозаполнение использует Samsung Pass, оно переключится на Google. Приложения можно установить здесь снова, но данные не вернутся.")
              :t(a,"기본 롬에 들어 있는 삼성 패스를 다시 설치합니다.","Installs the Samsung Pass that comes with the ROM again.","ROMに含まれるSamsung Passを再インストールします。","重新安装 ROM 自带的三星 Pass。","重新安裝 ROM 內建的三星 Pass。","Cài lại Samsung Pass có sẵn trong ROM.","Снова установить Samsung Pass из прошивки."))
            .setPositiveButton(on?t(a,"삭제","Remove","削除","删除","刪除","Xóa","Удалить"):t(a,"설치","Install","インストール","安装","安裝","Cài đặt","Установить"),(d,w)->send(on?"remove":"restore",true))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private void send(String command,boolean asked){
        busy=true;show();
        IO.execute(()->{
            String now=null;
            try{now=ask(command);}catch(Exception slow){
                // Removing can outlast the socket timeout. The service answers the next question when it is done.
                for(int i=0;i<5&&now==null;i++)try{Thread.sleep(1000);now=ask("state");}catch(Exception again){}
            }
            final String result=now;
            main.post(()->{
                busy=false;state=result;
                if(a.isFinishing()||a.isDestroyed())return;
                show();
                boolean ok=result!=null&&(command.equals("state")||result.equals(command.equals("remove")?"PASS OFF":"PASS ON"));
                if(asked&&!ok)Toast.makeText(a,t(a,"변경하지 못했습니다. 잠시 뒤 다시 시도하세요.","Could not change it. Try again shortly.","変更できませんでした。後でもう一度お試しください。","无法更改，请稍后重试。","無法變更，請稍後重試。","Không thể thay đổi. Hãy thử lại sau.","Не удалось изменить. Повторите позже."),Toast.LENGTH_LONG).show();
            });
        });
    }
    private static String ask(String command)throws Exception{
        String s=DexPanel.exchange("pass-v1 "+command);
        if(!s.equals("PASS ON")&&!s.equals("PASS OFF"))throw new java.io.IOException(s);
        return s;
    }
}
