package com.idm.fotaagent.enabler.ui.userinit;

import java.util.Locale;

/** One short code per cause, from the app, the boot service and the boot scan. The code is always shown. */
final class RomWords {
    private RomWords() {}

    static String code(Throwable failure) {
        for (Throwable t = failure; t != null; t = t.getCause()) {
            if (t instanceof RomRestore.Refused) return ((RomRestore.Refused) t).code;
            if (t instanceof RomQueue.Conflict) return "ROLLBACK";
            if (t instanceof OtaTransfer.Stopped) return "STOPPED";
            if (t instanceof OtaTransfer.Http) return "HTTP" + ((OtaTransfer.Http) t).code;
            if (t instanceof OtaTransfer.Damaged) return "DAMAGED";
            if (t instanceof LocalPackage.Unfit) return "BASE_VERSION";
            if (t instanceof LocalPackage.Unsigned) return "SIGNATURE";
            if (t instanceof java.net.UnknownHostException || t instanceof java.net.SocketException
                    || t instanceof java.net.SocketTimeoutException || t instanceof javax.net.ssl.SSLException
                    || t instanceof java.io.EOFException) return "NETWORK";
        }
        return OtaTransfer.full(failure) ? "SPACE" : "IO";
    }
    /** Written by the boot scan. Anything else in that shared file is ignored. */
    static boolean fromBoot(String code) {
        return code.matches("TICKET|STATE|PACKET|SPACE|ZIP|BASE|PATCH|CONFLICT|PROTECTED|FILES|COMMIT");
    }
    static String bootReason(String code) {
        return reason("BASE".equals(code) ? "BASE_VERSION" : code);
    }
    static String reason(String code) {
        String text = cause(code);
        return text + "\n\n" + word("오류 코드", "Error code", "エラーコード", "错误代码", "錯誤代碼", "Mã lỗi", "Код ошибки") + ": " + code;
    }
    private static String cause(String code) {
        switch (code) {
            case "NETWORK": return word("인터넷 연결이 끊겼습니다. 받은 부분은 남아 있으니 다시 다운로드하면 이어받습니다.",
                "The internet connection was lost. Download again to continue from where it stopped.",
                "インターネット接続が切れました。もう一度ダウンロードすると続きから再開します。",
                "网络连接已中断。重新下载即可从中断处继续。", "網路連線已中斷。重新下載即可從中斷處繼續。",
                "Mất kết nối Internet. Tải lại để tiếp tục từ chỗ đã dừng.",
                "Соединение с интернетом прервано. Запустите загрузку снова, и она продолжится.");
            case "SPACE": return word("저장 공간이 부족하거나 파일을 쓸 수 없습니다. 공간을 비운 뒤 다시 시도하세요.",
                "There is not enough storage, or a file could not be written. Free some space and try again.",
                "空き容量が不足しているか、ファイルを書き込めません。空き容量を増やしてからもう一度お試しください。",
                "存储空间不足或无法写入文件。请清理空间后重试。", "儲存空間不足或無法寫入檔案。請清出空間後再試一次。",
                "Không đủ bộ nhớ hoặc không ghi được tệp. Hãy giải phóng dung lượng rồi thử lại.",
                "Недостаточно памяти или не удалось записать файл. Освободите место и повторите попытку.");
            case "DAMAGED": case "PACKET": case "ASSET": return word("설치 파일이 손상되었거나 공개된 파일과 다릅니다. 다시 다운로드하세요.",
                "The installation file is damaged or differs from the published one. Download it again.",
                "インストールファイルが破損しているか、公開されたものと異なります。ダウンロードし直してください。",
                "安装文件已损坏或与发布的文件不同。请重新下载。", "安裝檔案已損壞或與發布的檔案不同。請重新下載。",
                "Tệp cài đặt bị hỏng hoặc khác với tệp đã phát hành. Hãy tải lại.",
                "Установочный файл повреждён или отличается от опубликованного. Скачайте его заново.");
            case "SIGNATURE": return word("ZIP의 서명을 확인할 수 없습니다. 복사가 끝났는지, 이 프로젝트에서 배포한 파일인지 확인하세요.",
                "The signature of the ZIP could not be verified. Check that copying has finished and that the file comes from this project.",
                "ZIP の署名を確認できません。コピーが完了しているか、このプロジェクトが配布したファイルか確認してください。",
                "无法验证 ZIP 的签名。请确认复制已完成，且文件由本项目发布。", "無法驗證 ZIP 的簽章。請確認複製已完成，且檔案由本專案發布。",
                "Không xác minh được chữ ký của ZIP. Hãy kiểm tra xem đã sao chép xong chưa và tệp có phải do dự án này phát hành không.",
                "Не удалось проверить подпись ZIP. Убедитесь, что копирование завершено и файл выпущен этим проектом.");
            case "OLDER": return word("설치된 버전보다 낮고 복원 목록에도 없는 버전입니다.",
                "This version is older than the installed one and is not in the restore list.",
                "インストール済みの版より古く、復元リストにもありません。",
                "该版本低于已安装版本，且不在恢复列表中。", "該版本低於已安裝版本，且不在還原清單中。",
                "Phiên bản này cũ hơn bản đã cài và không có trong danh sách khôi phục.",
                "Эта версия старше установленной и отсутствует в списке восстановления.");
            case "BASE_VERSION": return word("지금 설치된 버전용으로 만든 패치가 아닙니다.",
                "This patch was not made for the installed version.",
                "このパッチは現在インストールされている版用ではありません。",
                "此补丁不适用于当前安装的版本。", "此修補程式不適用於目前安裝的版本。",
                "Bản vá này không dành cho phiên bản đang cài.",
                "Этот патч не предназначен для установленной версии.");
            case "CONFLICT": return word("이미 설치된 다른 개별 패치와 같은 파일을 바꿉니다. 먼저 그 패치를 제거하세요.",
                "Another installed patch changes the same file. Remove that patch first.",
                "インストール済みの別のパッチが同じファイルを変更しています。先にそのパッチを削除してください。",
                "另一个已安装的补丁修改了相同的文件。请先移除该补丁。", "另一個已安裝的修補程式修改了相同的檔案。請先移除該修補程式。",
                "Một bản vá khác đã cài thay đổi cùng tệp này. Hãy gỡ bản vá đó trước.",
                "Другой установленный патч изменяет тот же файл. Сначала удалите его.");
            case "PROTECTED": return word("개별 패치로 바꿀 수 없는 시스템 파일이 들어 있습니다. 전체 버전으로만 바꿀 수 있습니다.",
                "The patch contains a system file that only a full version may replace.",
                "個別パッチでは変更できないシステムファイルが含まれています。変更できるのは完全版だけです。",
                "补丁包含只能通过完整版本替换的系统文件。", "修補程式包含只能透過完整版本替換的系統檔案。",
                "Bản vá chứa tệp hệ thống chỉ có thể thay bằng phiên bản đầy đủ.",
                "Патч содержит системный файл, который можно заменить только полной версией.");
            case "PATCH": return word("설치된 개별 패치의 기록을 처리하지 못했습니다. 기존 상태를 유지했습니다. 계속되면 최신 버전을 다시 설치하세요.",
                "The record of an installed patch could not be processed. Nothing was changed. If this continues, reinstall the latest version.",
                "インストール済みパッチの記録を処理できませんでした。変更はありません。続く場合は最新版を再インストールしてください。",
                "无法处理已安装补丁的记录。未作任何更改。如果问题持续，请重新安装最新版本。",
                "無法處理已安裝修補程式的記錄。未作任何變更。如果問題持續，請重新安裝最新版本。",
                "Không xử lý được hồ sơ của bản vá đã cài. Chưa có gì thay đổi. Nếu vẫn lỗi, hãy cài lại phiên bản mới nhất.",
                "Не удалось обработать запись установленного патча. Ничего не изменено. Если ошибка повторяется, переустановите последнюю версию.");
            case "ZIP": return word("이 버전으로 복원하려면 OTA 폴더의 다른 ZIP을 먼저 옮기세요. 예전 버전은 남아 있는 ZIP을 자동으로 설치합니다.",
                "Move the other ZIP files out of the OTA folder before restoring this version. Old versions install any ZIP they find.",
                "この版に復元する前に、OTA フォルダの他の ZIP を移動してください。古い版は残っている ZIP を自動的にインストールします。",
                "恢复到此版本前，请先移走 OTA 文件夹中的其他 ZIP。旧版本会自动安装找到的 ZIP。",
                "還原到此版本前，請先移走 OTA 資料夾中的其他 ZIP。舊版本會自動安裝找到的 ZIP。",
                "Trước khi khôi phục phiên bản này, hãy chuyển các ZIP khác ra khỏi thư mục OTA. Phiên bản cũ tự cài mọi ZIP tìm thấy.",
                "Перед восстановлением этой версии уберите другие ZIP из папки OTA. Старые версии устанавливают любой найденный ZIP.");
            case "ROLLBACK": return word("전체 제거 요청이 대기 중입니다. 재시작해 제거를 마치거나 OTA 폴더의 rollback 파일을 지우세요.",
                "A complete removal is waiting. Restart to finish it, or delete the rollback file in the OTA folder.",
                "完全削除の要求が待機中です。再起動して完了するか、OTA フォルダの rollback ファイルを削除してください。",
                "完全移除请求正在等待。请重启以完成，或删除 OTA 文件夹中的 rollback 文件。",
                "完整移除要求正在等待。請重新啟動以完成，或刪除 OTA 資料夾中的 rollback 檔案。",
                "Đang chờ gỡ toàn bộ. Hãy khởi động lại để hoàn tất hoặc xóa tệp rollback trong thư mục OTA.",
                "Ожидает полное удаление. Перезагрузите планшет или удалите файл rollback в папке OTA.");
            case "BUSY": case "WAIT": return word("다른 업데이트 작업이 진행 중입니다. 잠시 후 다시 시도하세요.",
                "Another update operation is running. Try again in a moment.",
                "別の更新処理が進行中です。しばらくしてからもう一度お試しください。",
                "其他更新操作正在进行。请稍后重试。", "其他更新操作正在進行。請稍後再試一次。",
                "Một thao tác cập nhật khác đang chạy. Hãy thử lại sau giây lát.",
                "Выполняется другая операция обновления. Повторите попытку чуть позже.");
            case "INCOMPLETE": case "STOP_RESCUE": case "BACKUP": case "JOURNAL": case "STAGED": case "UNCONFIRMED":
                return word("커널 변경이 아직 끝나지 않았습니다. 커널 설정에서 먼저 마무리하세요.",
                "A kernel change has not finished. Complete it in Kernel settings first.",
                "カーネルの変更が完了していません。先に「カーネル設定」で完了してください。",
                "内核更换尚未完成。请先在“内核设置”中完成。", "核心更換尚未完成。請先在「核心設定」中完成。",
                "Quá trình đổi nhân chưa hoàn tất. Hãy hoàn tất trong Cài đặt nhân trước.",
                "Смена ядра не завершена. Сначала завершите её в настройках ядра.");
            case "NO_SERVICE": case "AUTH": return word("부팅 서비스가 응답하지 않습니다. 태블릿을 다시 시작한 뒤 시도하세요.",
                "The boot service did not respond. Restart the tablet and try again.",
                "起動サービスが応答しません。タブレットを再起動してからお試しください。",
                "启动服务没有响应。请重启平板电脑后重试。", "啟動服務沒有回應。請重新啟動平板電腦後再試一次。",
                "Dịch vụ khởi động không phản hồi. Hãy khởi động lại máy tính bảng rồi thử lại.",
                "Служба загрузки не отвечает. Перезагрузите планшет и повторите попытку.");
            case "BOOT": case "SLOT": case "MODEL": return word("이 기기의 부팅 상태에서는 설치할 수 없습니다.",
                "Installation is not possible in the current boot state of this device.",
                "この端末の現在の起動状態ではインストールできません。",
                "在此设备当前的启动状态下无法安装。", "在此裝置目前的啟動狀態下無法安裝。",
                "Không thể cài đặt ở trạng thái khởi động hiện tại của thiết bị.",
                "Установка невозможна в текущем состоянии загрузки устройства.");
            case "VERSION": case "STATE": case "TICKET": return word("설치된 버전이 요청과 맞지 않습니다. 태블릿을 다시 시작한 뒤 다시 선택하세요.",
                "The installed version does not match the request. Restart the tablet and choose it again.",
                "インストール済みの版が要求と一致しません。タブレットを再起動してから選び直してください。",
                "已安装的版本与请求不符。请重启平板电脑后重新选择。", "已安裝的版本與要求不符。請重新啟動平板電腦後重新選擇。",
                "Phiên bản đã cài không khớp với yêu cầu. Hãy khởi động lại máy rồi chọn lại.",
                "Установленная версия не соответствует запросу. Перезагрузите планшет и выберите снова.");
            case "FILES": case "COMMIT": return word("새 파일을 준비하거나 교체하지 못했습니다. 기존 버전을 그대로 유지했습니다.",
                "The new files could not be prepared or swapped in. The previous version was kept.",
                "新しいファイルを準備または置き換えできませんでした。以前の版をそのまま維持しています。",
                "无法准备或替换新文件。已保留原有版本。", "無法準備或替換新檔案。已保留原有版本。",
                "Không chuẩn bị hoặc thay được tệp mới. Phiên bản trước vẫn được giữ nguyên.",
                "Не удалось подготовить или заменить файлы. Прежняя версия сохранена.");
            default:
                if (code.startsWith("HTTP")) return word("서버가 파일을 보내지 않았습니다. 잠시 후 다시 시도하세요.",
                    "The server did not send the file. Try again later.",
                    "サーバーからファイルを取得できませんでした。しばらくしてからお試しください。",
                    "服务器未发送文件。请稍后重试。", "伺服器未傳送檔案。請稍後再試一次。",
                    "Máy chủ không gửi tệp. Hãy thử lại sau.", "Сервер не отправил файл. Повторите попытку позже.");
                return word("파일을 읽거나 쓰는 중 문제가 생겼습니다. 다시 시도하고, 계속되면 버그 리포트로 알려 주세요.",
                    "A file could not be read or written. Try again, and send a bug report if it continues.",
                    "ファイルの読み書き中に問題が発生しました。もう一度試し、続く場合はバグ報告をお送りください。",
                    "读写文件时出现问题。请重试；如果仍然出现，请提交错误报告。",
                    "讀寫檔案時發生問題。請再試一次；如果仍然發生，請提交錯誤回報。",
                    "Đã xảy ra lỗi khi đọc hoặc ghi tệp. Hãy thử lại và gửi báo cáo lỗi nếu vẫn tiếp diễn.",
                    "Не удалось прочитать или записать файл. Повторите попытку, а если ошибка останется, отправьте отчёт.");
        }
    }
    private static String word(String ko, String en, String ja, String cn, String tw, String vi, String ru) {
        return QaLocale.text(Locale.getDefault(), ko, en, ja, cn, tw, vi, ru);
    }
}
