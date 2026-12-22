package com.idm.fotaagent.enabler.ui.userinit;

import java.util.Locale;

final class RomWords {
    private RomWords() {}

    static String blocked() {
        return QaLocale.text(Locale.getDefault(),
            "커널 변경이 완료되지 않았거나 상태를 확인할 수 없습니다. 커널 설정에서 상태를 확인한 뒤 다시 시도하세요.",
            "The kernel change is incomplete or its status could not be verified. Check its status in Kernel settings, then try again.",
            "カーネルの変更が完了していないか、状態を確認できませんでした。「カーネル設定」で状態を確認してから、もう一度お試しください。",
            "内核更换尚未完成，或无法确认其状态。请在“内核设置”中查看状态后重试。",
            "核心更換尚未完成，或無法確認其狀態。請在「核心設定」中查看狀態後再試一次。",
            "Quá trình đổi nhân chưa hoàn tất hoặc không thể xác minh trạng thái. Hãy kiểm tra trạng thái trong Cài đặt nhân rồi thử lại.",
            "Смена ядра не завершена или не удалось проверить её состояние. Проверьте состояние в разделе «Настройки ядра» и повторите попытку.");
    }

    static String conflict() {
        return QaLocale.text(Locale.getDefault(),
            "설치 대기 파일을 확인하세요. OTA 폴더에 다른 ZIP 또는 복원 요청이 있으면 설치할 수 없습니다.",
            "Check the pending installation files. Installation is blocked if the OTA folder contains another ZIP file or a restore request.",
            "インストール待ちのファイルを確認してください。OTA フォルダに別の ZIP ファイルまたは復元リクエストがある場合は、インストールできません。",
            "请检查待安装的文件。如果 OTA 文件夹中有其他 ZIP 文件或恢复请求，则无法安装。",
            "請查看等待安裝的檔案。如果 OTA 資料夾中有其他 ZIP 檔案或還原要求，便無法安裝。",
            "Hãy kiểm tra các tệp đang chờ cài đặt. Không thể cài đặt nếu thư mục OTA có tệp ZIP khác hoặc yêu cầu khôi phục.",
            "Проверьте файлы, ожидающие установки. Если в папке OTA есть другой ZIP-файл или запрос на восстановление, установка невозможна.");
    }

    static String failed() {
        return QaLocale.text(Locale.getDefault(),
            "설치 파일을 확인할 수 없습니다. 업데이트를 다시 다운로드하세요.",
            "The installation file could not be verified. Download the update again.",
            "インストールファイルを確認できませんでした。更新ファイルをダウンロードし直してください。",
            "无法验证安装文件。请重新下载更新。",
            "無法驗證安裝檔案。請重新下載更新。",
            "Không thể xác minh tệp cài đặt. Hãy tải lại bản cập nhật.",
            "Не удалось проверить установочный файл. Скачайте обновление заново.");
    }
}
