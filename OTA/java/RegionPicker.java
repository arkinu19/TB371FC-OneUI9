package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.widget.PopupWindow;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class RegionPicker {
    private static final Executor IO=Executors.newSingleThreadExecutor();
    // Service command names are omitted from the public source.
    enum Field {
        BIXBY_CSC("",false,true), BIXBY_ISO("",false,false),
        ACCOUNT_CSC("",true,true), ACCOUNT_ISO("",true,false);
        final String op;
        final boolean account, sales;
        Field(String op,boolean account,boolean sales){this.op=op;this.account=account;this.sales=sales;}
    }
    private final Field field;
    private static final String[] SALES={"DEFAULT","CHN","KOO","XAR","XJP","BRI","SER"};
    private static final String[] COUNTRIES={"","CN","KR","US","JP","TW","RU"};
    private final boolean account;
    private final String[] codes;
    private final Activity a;
    private final DeviceSettingsPage page;
    private final TextView summary;
    private boolean busy;
    private PopupWindow picker;
    private int current=-1;

    RegionPicker(Activity a,DeviceSettingsPage page,TextView summary,Field field){
        this.field=field;this.account=field.account;
        codes=(field.sales?SALES:COUNTRIES).clone();
        codes[0]=account?"DEFAULT":"AUTO";
        this.a=a;this.page=page;this.summary=summary;
    }
    private static Locale locale(Activity a){return a.getResources().getConfiguration().getLocales().get(0);}
    static String menu(Activity a){
        return QaLocale.text(locale(a),"ISO·CSC 설정","ISO and CSC settings","ISO・CSC 設定","ISO 和 CSC 设置","ISO 與 CSC 設定","Cài đặt ISO và CSC","Настройки ISO и CSC");
    }
    static String appName(Activity a,boolean account){
        return account?QaLocale.text(locale(a),"삼성 계정","Samsung account","Samsungアカウント","三星帐号","三星帳號","Tài khoản Samsung","Samsung Account"):
            QaLocale.text(locale(a),"빅스비","Bixby","Bixby","Bixby","Bixby","Bixby","Bixby");
    }
    static String title(Activity a,Field field){
        return appName(a,field.account)+(field.sales?" CSC":" ISO");
    }
    static String hint(Activity a,Field field){
        if(!field.sales)return QaLocale.text(locale(a),
            "앱에 전달할 두 글자 국가 코드를 선택하세요. CSC는 그대로 유지됩니다.",
            "Choose the two-letter country code for this app. CSC stays unchanged.",
            "このアプリの2文字の国コードを選択します。CSCは変わりません。",
            "选择此应用使用的两位国家或地区代码。CSC 保持不变。",
            "選擇此應用程式使用的兩碼國家或地區代碼。CSC 維持不變。",
            "Chọn mã quốc gia gồm hai chữ cái cho ứng dụng này. CSC không đổi.",
            "Выберите двухбуквенный код страны для приложения. CSC не изменится.");
        if(field.account)return QaLocale.text(locale(a),
            "‘삼성 앱 및 서비스’에서 ‘처리 실패’가 표시될 때만 계정 국가에 맞는 CSC를 선택하세요. 삼성 계정 앱에만 적용되며 계정에 등록된 국가는 바뀌지 않습니다.",
            "If Samsung apps and services shows “Processing failed”, select the CSC for your account country. Only the Samsung account app is affected. Your registered country stays the same.",
            "「Samsungのアプリとサービス」で処理に失敗した場合のみ、アカウントの国に合うCSCを選択してください。アカウントアプリのみに適用され、登録国は変わりません。",
            "仅在“三星应用程序和服务”提示“处理失败”时，选择与帐号所在国家或地区匹配的 CSC。仅对三星帐号应用生效，不会更改帐号的注册国家或地区。",
            "僅在「三星應用程式與服務」顯示「處理失敗」時，選擇符合帳號國家或地區的 CSC。僅套用至三星帳號應用程式，不會變更註冊國家或地區。",
            "Chỉ chọn CSC theo quốc gia của tài khoản khi Ứng dụng và dịch vụ Samsung báo lỗi xử lý. Chỉ áp dụng cho ứng dụng tài khoản Samsung, không đổi quốc gia đã đăng ký.",
            "Выберите CSC страны аккаунта только при ошибке обработки в разделе «Приложения и службы Samsung». Изменение касается только приложения Samsung Account и не меняет страну регистрации.");
        return QaLocale.text(locale(a),
            "빅스비가 작동하지 않는 경우에만 변경하세요. 일부 빅스비 미지원 국가를 위한 옵션입니다.",
            "Change only if Bixby does not work. This option is for some countries where Bixby is unavailable.",
            "Bixby が動作しない場合のみ変更してください。Bixby 非対応の一部の国向けの設定です。",
            "仅在 Bixby 无法使用时更改。此选项适用于部分不支持 Bixby 的国家。",
            "僅在 Bixby 無法使用時變更。此選項適用於部分不支援 Bixby 的國家。",
            "Chỉ thay đổi khi Bixby không hoạt động. Tùy chọn này dành cho một số quốc gia chưa hỗ trợ Bixby.",
            "Меняйте только если Bixby не работает. Для некоторых стран, в которых Bixby недоступен.");
    }
    private String label(int i){
        if(account && i==0)return QaLocale.text(locale(a),"기기 기본값 (변경 안 함)","Device default (no override)","端末の標準設定","设备默认值（不更改）","裝置預設值（不變更）","Mặc định của thiết bị","По умолчанию на устройстве");
        if(i==0)return QaLocale.text(locale(a),"기기 언어 (기본값)","Device language (default)","端末の言語（標準）","设备语言（默认）","裝置語言（預設）","Ngôn ngữ thiết bị (mặc định)","Язык устройства (по умолчанию)");
        return new Locale("",COUNTRIES[i]).getDisplayCountry(locale(a))+"  ·  "+codes[i];
    }
    void refresh(){query(-1,false);}
    void dismiss(){if(picker!=null){picker.dismiss();picker=null;}}
    void open(){
        if(busy)return;
        if(current<0){query(-1,true);return;}
        String[] labels=new String[codes.length];
        for(int i=0;i<labels.length;i++)labels[i]=label(i);
        dismiss();
        picker=OtaPicker.choices(a,summary,title(a,field),hint(a,field),labels,current,index->{
            if(page.isOpen() && !busy && index!=current)query(index,false);
        });
    }
    private void query(int next,boolean show){
        busy=true;
        summary.setText("…\n"+hint(a,field));
        String op=field.op;
        String command=next<0?op:op+" "+codes[current]+" "+codes[next];
        IO.execute(()->{
            int result=-1;
            try{
                String reply=DexPanel.exchange(command);
                for(int i=0;i<codes.length;i++)if((op.toUpperCase(Locale.ROOT)+" "+codes[i]).equals(reply))result=i;
            }catch(Exception ignored){}
            final int value=result;
            a.runOnUiThread(()->{
                busy=false;
                if(!page.isOpen()||a.isFinishing()||a.isDestroyed())return;
                current=value;
                String retry=QaLocale.text(locale(a),"설정을 확인하지 못했습니다. 눌러서 다시 시도하세요.","Could not verify. Tap to retry.","確認できません。タップして再試行してください。","无法确认，点按重试。","無法確認，點按重試。","Chạm để thử lại.","Нажмите, чтобы повторить.");
                summary.setText((value<0?retry:label(value))+"\n"+hint(a,field));
                if(value<0)return;
                if(show)open();
                if(next>=0 && next==value)Toast.makeText(a,account?QaLocale.text(locale(a),
                    "삼성 계정 앱을 다시 실행하세요. 변경이 반영되지 않으면 기기를 재시작하세요.","Restart the Samsung account app. If needed, restart the device.","Samsungアカウントアプリを再起動してください。反映されない場合は端末を再起動してください。","请重新启动三星帐号应用。如未生效，请重启设备。","請重新啟動三星帳號應用程式。如未生效，請重新啟動裝置。","Mở lại ứng dụng tài khoản Samsung. Nếu cần, hãy khởi động lại thiết bị.","Перезапустите Samsung Account. При необходимости перезагрузите устройство."):QaLocale.text(locale(a),
                    "빅스비를 다시 실행하세요.","Restart Bixby.","Bixby を再起動してください。","请重新启动 Bixby。","請重新啟動 Bixby。","Hãy khởi động lại Bixby.","Перезапустите Bixby."),Toast.LENGTH_LONG).show();
            });
        });
    }
}
