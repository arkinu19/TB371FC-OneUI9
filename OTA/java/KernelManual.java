package com.idm.fotaagent.enabler.ui.userinit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** An in-memory view of the signed families and the service-eligible package routes. */
final class KernelManual {
    final Locale locale;
    final KernelIdentity current;
    final String restriction;

    KernelManual(Locale locale,KernelIdentity current,boolean ready){
        this.locale=locale;
        this.current=current;
        if(current.image==null){
            restriction=t("현재 부팅 이미지가 아직 측정되지 않았습니다. 다시 확인하세요.",
                "The current boot image has not been measured. Check again.",
                "現在の起動イメージが未計測です。もう一度確認してください。","尚未测量当前启动镜像。请重新检查。",
                "尚未量測目前的開機映像。請重新檢查。","Ảnh khởi động hiện tại chưa được đo. Hãy kiểm tra lại.",
                "Текущий загрузочный образ ещё не измерен. Повторите проверку.");
        }else if(families().isEmpty()){
            restriction=t("현재 부팅 이미지는 측정했지만 일치하는 서명 계열이 없습니다. 최신 서명 목록으로 다시 확인하세요.",
                "The current boot image was measured, but no signed family matches. Check again with the latest signed catalog.",
                "現在の起動イメージは計測済みですが、一致する署名済み系列がありません。最新の署名済み一覧で再確認してください。",
                "已测量当前启动镜像，但没有匹配的签名系列。请用最新的签名列表重新检查。",
                "已量測目前的開機映像，但沒有相符的簽署系列。請使用最新的簽署清單重新檢查。",
                "Đã đo ảnh khởi động hiện tại, nhưng không có dòng có chữ ký phù hợp. Hãy kiểm tra lại với danh mục mới nhất.",
                "Текущий загрузочный образ измерен, но в подписанном каталоге нет совпадающей серии. Обновите каталог и повторите проверку.");
        }else{
            restriction=ready?"":t("현재 상태에서는 커널을 변경할 수 없습니다. 기기 상태를 다시 확인하세요.",
                "The device is not ready for a kernel change. Check its state again.",
                "現在の状態ではカーネルを変更できません。端末の状態を再確認してください。",
                "设备当前无法更换内核。请重新检查设备状态。","裝置目前無法變更核心。請重新檢查裝置狀態。",
                "Thiết bị chưa sẵn sàng để đổi nhân. Hãy kiểm tra lại trạng thái thiết bị.",
                "Устройство пока не готово к смене ядра. Проверьте его состояние ещё раз.");
        }
    }

    static String title(Locale l){
        return QaLocale.text(l,"고급 수동 계열 선택","Advanced manual family selection","詳細設定で系列を手動選択","高级手动选择系列",
            "進階手動選擇系列","Chọn dòng nhân thủ công nâng cao","Расширенный ручной выбор серии");
    }

    String retry(){
        return t("다시 확인","Check again","再確認","重新检查","重新檢查","Kiểm tra lại","Проверить снова");
    }

    List<String> families(){
        List<String> names=new ArrayList<>();
        if(current.index==null||current.image==null||"rom".equals(current.image.name))return names;
        for(KernelBundle.Image image:current.index.images.values()){
            if(inBase(image)){
                names.add(current.image.name);
                break;
            }
        }
        return names;
    }

    private boolean inBase(KernelBundle.Image image){
        return current.image!=null && image!=null && !"unknown".equals(image.variant)
            && current.image.family.equals(image.family)
            && (current.image.name.equals(image.name)||(current.index.policy!=null
                && current.index.policy.sameBase(current.image,image)));
    }

    static final class Row {
        final String title,detail;
        final KernelBundle.Profile route;
        Row(String title,String detail,KernelBundle.Profile route){
            this.title=title;this.detail=detail;this.route=route;
        }
    }

    List<Row> candidates(String family){
        Map<String,KernelBundle.Profile> direct=new HashMap<>();
        if(!families().contains(family))return new ArrayList<>();
        Set<String> directPairs=new HashSet<>();
        if(restriction.isEmpty())for(KernelBundle.Profile route:KernelChoices.manual(current.index,current.image,family)){
            KernelBundle.Image actual=current.index.images.get(route.catalogTarget);
            if(!inBase(actual))continue;
            direct.put(actual.digest,route);
            directPairs.add(actual.boot+actual.vbmeta);
        }
        Set<String> used=new HashSet<>();
        Set<String> seen=new HashSet<>();
        List<Row> rows=new ArrayList<>();
        for(KernelBundle.Image image:current.index.images.values()){
            if(!inBase(image)||!seen.add(image.boot+image.vbmeta))continue;
            KernelBundle.Profile route=direct.get(image.digest);
            String reason=KernelDiagnostics.basicExclusion(locale,current,image,true);
            if(reason.isEmpty()&&route==null){
                if(!restriction.isEmpty())reason=restriction;
                else if(directPairs.contains(image.boot+image.vbmeta))reason=KernelDiagnostics.equivalent(locale);
                else reason=KernelDiagnostics.noRoute(locale);
            }
            if(reason.isEmpty()&&!used.add(route.catalogTarget))reason=KernelDiagnostics.equivalent(locale);
            KernelBundle.Image shown=image;
            String policy=KernelDiagnostics.badge(locale,shown);
            String detail=policy.isEmpty()?"":policy+" · ";
            if(reason.isEmpty()){
                detail+=KernelDiagnostics.wake(locale,shown)+" · "+String.format(locale,"%.1f MB",route.size/1000000.0);
            }else{
                detail+=reason;
                route=null;
            }
            String label=KernelMenu.display(image.variant,image.build,locale);
            rows.add(new Row(label,detail,route));
        }
        return rows;
    }

    String warning(){
        return t("부팅 이미지가 바뀌면 부팅에 실패해 PC 복구가 필요할 수 있습니다. 이 이미지의 다운로드를 계속할까요?",
            "Changing the boot image can prevent startup and require PC recovery. Continue downloading this image?",
            "起動イメージを変更すると、起動できなくなり PC での復旧が必要になる場合があります。このイメージをダウンロードしますか？",
            "更换启动镜像可能导致无法启动并需要使用电脑恢复。继续下载此镜像？",
            "更換開機映像可能導致裝置無法啟動，並需要使用電腦復原。要繼續下載此映像嗎？",
            "Đổi ảnh khởi động có thể làm thiết bị không khởi động và cần khôi phục bằng máy tính. Tiếp tục tải ảnh này?",
            "Смена загрузочного образа может помешать загрузке и потребовать восстановления с ПК. Продолжить скачивание этого образа?");
    }

    private String t(String ko,String en,String ja,String cn,String tw,String vi,String ru){
        return QaLocale.text(locale,ko,en,ja,cn,tw,vi,ru);
    }
}
