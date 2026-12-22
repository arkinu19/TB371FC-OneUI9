package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.pm.PackageInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.util.Locale;

/** Independent checks for the active kernel and for the actual companion apps. */
final class KernelCompatibility {
    private static final String LEGACY_DISPLAY_DIGEST = "";
    private final Locale lang;
    private final Activity host;
    private final KernelIdentity current;
    KernelCompatibility(Activity host,KernelIdentity current){
        this.host=host; this.current=current;
        lang=host.getResources().getConfiguration().getLocales().get(0);
    }
    private String t(String ko,String en,String ja,String cn,String tw,String vi,String ru){
        return QaLocale.text(lang,ko,en,ja,cn,tw,vi,ru);
    }
    // Only the catalogued custom kernel #18 was compared with the stock ADC table.
    static boolean chargeWarning(KernelIdentity.Kind kind, int build) {
        return build == 18 && (kind == KernelIdentity.Kind.KSU || kind == KernelIdentity.Kind.NONROOT);
    }
    String warn(){
        if(current.image != null && chargeWarning(current.kind, current.image.build))
            return t("커널 #18에서 충전 온도 측정 오류로 고속 충전이 제한될 수 있습니다. 커널 설정에서 호환되는 최신 버전을 확인하세요.",
                "Kernel #18 may limit fast charging due to incorrect temperature readings. Check Kernel settings for a compatible update.",
                "カーネル #18 では温度の誤検出により急速充電が制限されることがあります。カーネル設定で対応する更新を確認してください。",
                "内核 #18 可能因温度读数错误而限制快充。请在内核设置中查看兼容更新。",
                "核心 #18 可能因溫度讀值錯誤而限制快充。請在核心設定中查看相容更新。",
                "Nhân #18 có thể hạn chế sạc nhanh do đo sai nhiệt độ. Hãy kiểm tra bản cập nhật tương thích trong cài đặt nhân.",
                "Ядро #18 может ограничивать быструю зарядку из-за ошибки измерения температуры. Проверьте обновления в настройках ядра.");
        if(current.optimized())return "";
        if(current.kind==KernelIdentity.Kind.UNKNOWN)return t("현재 커널을 확인할 수 없습니다. 커널 설정을 확인하세요.",
            "Kernel not recognized. Check Kernel settings.","現在のカーネルを識別できません。カーネル設定を確認してください。",
            "无法识别当前内核，请检查内核设置。","無法辨識目前核心，請檢查核心設定。",
            "Không nhận dạng được nhân. Hãy kiểm tra cài đặt nhân.","Ядро не распознано. Проверьте настройки ядра.");
        return KernelMenu.display(current.image)+"\n"+t(
            "최적화 커널을 사용하지 않아 일부 기능이 제한됩니다. 커널 설정에서 변경할 수 있습니다.",
            "Some features require an optimized kernel. You can switch in Kernel settings.",
            "最適化カーネルが必要な機能があります。カーネル設定で切り替えられます。",
            "部分功能需要优化版内核，可在内核设置中切换。","部分功能需要最佳化核心，可在核心設定中切換。",
            "Một số tính năng cần nhân tối ưu. Bạn có thể đổi trong phần cài đặt nhân.",
            "Для некоторых функций нужно оптимизированное ядро. Сменить его можно в настройках ядра.");
    }
    private long version(String pkg){
        try{
            PackageInfo p=host.getPackageManager().getPackageInfo(pkg,0);
            return p.applicationInfo!=null&&p.applicationInfo.enabled
                &&(p.applicationInfo.flags&ApplicationInfo.FLAG_SUSPENDED)==0?p.getLongVersionCode():-1;
        }catch(PackageManager.NameNotFoundException|SecurityException e){return -1;}
    }
    String unavailable(){return t("사용 불가 · 눌러서 이유 확인","Unavailable · Tap for details",
        "利用不可・タップして理由を確認","不可用 · 点按查看原因","無法使用 · 點選查看原因",
        "Không khả dụng · Chạm để xem lý do","Недоступно · Нажмите, чтобы узнать причину");}
    String reason(int id){
        if(id==2){
            if(!current.wakeSupported){
                return t("음성 호출에는 이를 지원하는 커널과 호출어 관리 앱이 필요합니다. 전원 버튼은 별도로 설정할 수 있습니다.",
                    "Voice wake requires a kernel that supports it and the wake word app. You can still configure the power button.",
                    "音声起動には対応するカーネルとウェイクワード管理アプリが必要です。電源ボタンは別途設定できます。",
                    "语音唤醒需要支持此功能的内核和唤醒词管理应用。电源键仍可单独设置。","語音喚醒需要支援此功能的核心及喚醒詞管理應用程式。電源鍵仍可單獨設定。",
                    "Đánh thức bằng giọng nói cần nhân hỗ trợ tính năng này và ứng dụng quản lý từ đánh thức. Bạn vẫn có thể đặt phím nguồn.",
                    "Для голосовой активации нужны ядро с поддержкой этой функции и приложение управления фразами активации. Кнопку питания можно настроить отдельно.");
            }
            long code=version("kr.tb371.svamanager");
            if(FactoryChain.romWake(current.image)&&code<26)
                return t("호출어 관리 1.24을 확인하고 재부팅하세요. 이 커널에서는 KSU 모듈이 필요하지 않습니다.",
                    "Check that Wake word manager 1.24 is installed and restart. This kernel works without a KSU module.",
                    "ウェイクワード管理 1.24 を確認して再起動してください。このカーネルに KSU モジュールは不要です。",
                    "请确认已安装唤醒词管理 1.24 并重启。此内核无需 KSU 模块。","請確認已安裝喚醒詞管理 1.24 並重新啟動。此核心無需 KSU 模組。",
                    "Kiểm tra ứng dụng quản lý từ đánh thức 1.24 rồi khởi động lại. Nhân này không cần mô-đun KSU.",
                    "Проверьте установку приложения управления фразами активации 1.24 и перезагрузите устройство. Для этого ядра модуль KSU не требуется.");
            if(code<(!LEGACY_DISPLAY_DIGEST.isEmpty() && LEGACY_DISPLAY_DIGEST.equals(current.image.digest)?21:22))
                return t("호출어 관리 1.24과 KSU 모듈 설치를 확인하고 재부팅하세요.",
                    "Check that Wake Manager 1.24 and its KSU module are installed, then restart.",
                    "ウェイクワード管理 1.24 と KSU モジュールのインストールを確認して再起動してください。",
                    "请确认已安装唤醒词管理 1.24 和 KSU 模块，然后重启。","請確認已安裝喚醒詞管理 1.24 與 KSU 模組，然後重新啟動。",
                    "Kiểm tra ứng dụng đánh thức 1.24 và mô-đun KSU rồi khởi động lại.",
                    "Проверьте установку приложения голосовой активации 1.24 и модуля KSU, затем перезагрузите устройство.");
        }
        if(id==3&&version("com.tb371fc.pencompanion")<0)return t("펜 도우미를 설치하거나 사용 설정하세요.",
            "Install or enable Pen Companion.","ペンアシスタントをインストールするか有効にしてください。",
            "请安装或启用手写笔助手。","請安裝或啟用觸控筆助手。","Hãy cài hoặc bật Trợ lý bút.","Установите или включите помощник пера.");
        if(id==5&&version("com.sec.android.mimage.photoretouching")<0)return t("포토 에디터를 설치하거나 사용 설정하세요.",
            "Install or enable Photo Editor.","フォトエディターをインストールするか有効にしてください。",
            "请安装或启用照片编辑器。","請安裝或啟用相片編輯器。","Hãy cài hoặc bật Trình sửa ảnh.","Установите или включите фоторедактор.");
        return "";
    }
    void explain(String name,String reason){
        KernelPanel.message(host,name,reason,host.getString(android.R.string.ok),null);
    }
}
