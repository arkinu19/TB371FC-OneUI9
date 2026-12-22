package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import java.util.Locale;

final class KernelDiagnostics {
    private enum Detection { MATCHED, NO_DIGEST, NO_CATALOG, NO_CHAIN, UNLISTED, VERSION_MISMATCH }

    final Locale locale;
    final KernelIdentity current;
    private final Detection detection;
    private boolean invalidPolicy;
    private final KernelLockGate.State boot;

    private KernelDiagnostics(Context context, KernelBundle.Index index, KernelBundle.Image image,
            Detection detection) {
        locale=context.getResources().getConfiguration().getLocales().get(0);
        current=new KernelIdentity(index,image,false,"");
        this.detection=detection;
        boot=KernelLockGate.read();
    }

    static KernelDiagnostics collect(Context context){
        String digest;
        try{
            digest=KernelIdentity.digest();
        }catch(Exception unavailable){
            digest="";
        }
        KernelBundle.Index index;
        KernelIndex feed;
        try{
            feed=KernelIndex.forDisplay(context,true,true);
            index=feed.index;
        }catch(Exception unavailable){
            return new KernelDiagnostics(context,null,null,
                digest.matches("[a-f0-9]{64}")?Detection.NO_CATALOG:Detection.NO_DIGEST);
        }
        if(!digest.matches("[a-f0-9]{64}"))
            return new KernelDiagnostics(context,index,null,Detection.NO_DIGEST);
        KernelBundle.Image image=index.images.get(digest);
        if(image==null)return new KernelDiagnostics(context,index,null,Detection.NO_CHAIN);
        try{
            if(!image.matchesVersion(android.system.Os.uname().version))
                return new KernelDiagnostics(context,index,null,Detection.VERSION_MISMATCH);
        }catch(RuntimeException unavailable){
            return new KernelDiagnostics(context,index,null,Detection.VERSION_MISMATCH);
        }
        KernelDiagnostics report=new KernelDiagnostics(context,index,image,
            "unknown".equals(image.variant)?Detection.UNLISTED:Detection.MATCHED);
        report.invalidPolicy=feed.invalidPolicy;
        return report;
    }

    static String title(Locale locale){
        return QaLocale.text(locale,"커널 진단","Kernel diagnostics","カーネル診断","内核诊断","核心診斷",
            "Chẩn đoán nhân","Диагностика ядра");
    }

    static String badge(Locale l,KernelBundle.Image image){
        if(image==null)return "";
        switch(image.status){
            case "recommended": return QaLocale.text(l,"권장","Recommended","推奨","推荐","推薦","Khuyến nghị","Рекомендуется");
            case "test": return QaLocale.text(l,"시험","Test","テスト","测试","測試","Thử nghiệm","Тестовая");
            case "revoked": return QaLocale.text(l,"회수됨","Revoked","取り消し済み","已撤回","已撤回","Đã thu hồi","Отозвана");
            default: return "";
        }
    }

    static String wake(Locale l,KernelBundle.Image image){
        if(KernelIdentity.supportsWake(image))return QaLocale.text(l,"음성 호출 지원","Voice wake supported",
            "音声起動対応","支持语音唤醒","支援語音喚醒","Hỗ trợ đánh thức bằng giọng nói","Голосовая активация поддерживается");
        return QaLocale.text(l,"음성 호출 미지원","Voice wake unsupported","音声起動非対応","不支持语音唤醒","不支援語音喚醒",
            "Không hỗ trợ đánh thức bằng giọng nói","Голосовая активация не поддерживается");
    }

    static String testWarning(Locale l){
        return QaLocale.text(l,
            "시험 커널은 검증 중입니다. 기능이 불안정하거나 설치 후 태블릿이 부팅되지 않을 수 있습니다. 이 시험 커널의 설치를 계속할까요?",
            "This test kernel is still being validated. Features may be unstable and the tablet may fail to boot after installation. Continue installing this test kernel?",
            "このテストカーネルは検証中です。機能が不安定になったり、インストール後にタブレットが起動しなくなったりする可能性があります。インストールを続けますか？",
            "此测试内核仍在验证中。功能可能不稳定，安装后平板电脑可能无法启动。继续安装此测试内核？",
            "此測試核心仍在驗證中。功能可能不穩定，安裝後平板電腦可能無法啟動。要繼續安裝測試核心嗎？",
            "Nhân thử nghiệm này vẫn đang được kiểm định. Một số tính năng có thể không ổn định hoặc máy tính bảng có thể không khởi động sau khi cài. Tiếp tục cài nhân thử nghiệm này?",
            "Это тестовое ядро ещё проверяется. Некоторые функции могут работать нестабильно, а планшет после установки может не загрузиться. Продолжить установку тестового ядра?");
    }

    String summary(){
        boolean verified=detection==Detection.MATCHED && !invalidPolicy
            && boot==KernelLockGate.State.LOCKED && !"revoked".equals(current.image.status);
        return verified
            ? t("검증됨","Verified","検証済み","已验证","已驗證","Đã xác minh","Проверено")
            : t("검증되지 않음","Not verified","未検証","未验证","未驗證","Chưa xác minh","Не проверено");
    }

    static String basicExclusion(Locale l,KernelIdentity current,KernelBundle.Image image,boolean packageRequired){
        if(samePair(current.image,image))return QaLocale.text(l,"현재 설치됨","Currently installed","インストール済み","当前已安装","目前已安裝",
            "Đang được cài đặt","Установлена");
        if("revoked".equals(image.status))return QaLocale.text(l,"설치 대상에서 회수됨","Withdrawn from installation","インストール対象から除外",
            "已撤回安装资格","已撤回安裝資格","Đã bị thu hồi khỏi danh sách cài đặt","Установка отозвана");
        if(image.minRom>KernelBundle.ROM_CODE)return QaLocale.text(l,"필요한 최소 ROM 버전","Minimum ROM version required","必要な最小ROMバージョン",
            "所需的最低 ROM 版本","所需的最低 ROM 版本","Phiên bản ROM tối thiểu yêu cầu","Минимальная требуемая версия ROM")+" "+image.minRom;
        if(packageRequired&&image.size<=0)return QaLocale.text(l,"목록에 확인된 설치 패키지가 없음","No verified installation package in the catalog",
            "一覧に確認済みのインストールパッケージがない","列表中没有经过验证的安装包","清單中沒有驗證過的安裝套件",
            "Danh mục không có gói cài đặt đã xác minh","В каталоге нет проверенного установочного пакета");
        if(current.image==null)return QaLocale.text(l,"현재 부팅 체인을 확인할 수 없음","Current boot chain could not be verified","現在の起動チェーンを確認できない",
            "无法确认当前启动链","無法確認目前的開機鏈","Không xác minh được chuỗi khởi động hiện tại","Текущая цепочка загрузки не подтверждена");
        return "";
    }

    static String noRoute(Locale l){
        return QaLocale.text(l,"현재 부팅 체인에서 허용된 전환 경로가 없음","No allowed route from the current boot chain",
            "現在の起動チェーンからの許可された切り替え経路がない","当前启动链没有获准的切换路径",
            "目前的開機鏈沒有獲准的切換路徑","Không có đường chuyển đổi được phép từ chuỗi khởi động hiện tại",
            "Нет разрешённого перехода с текущей цепочки загрузки");
    }

    static String equivalent(Locale l){
        return QaLocale.text(l,"같은 이미지 조합이 선택지에 이미 있음","An equivalent image pair is already listed",
            "同等のイメージの組み合わせが一覧にある","列表中已有等效的镜像组合","清單已有等效的映像組合",
            "Đã có cặp ảnh tương đương trong danh sách","Эквивалентная пара образов уже в списке");
    }

    private static boolean samePair(KernelBundle.Image a,KernelBundle.Image b){
        return a!=null&&(a.digest.equals(b.digest)||(a.boot.equals(b.boot)&&a.vbmeta.equals(b.vbmeta)));
    }

    private String t(String ko,String en,String ja,String cn,String tw,String vi,String ru){
        return QaLocale.text(locale,ko,en,ja,cn,tw,vi,ru);
    }
}
