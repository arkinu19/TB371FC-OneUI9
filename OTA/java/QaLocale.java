package com.idm.fotaagent.enabler.ui.userinit;

import java.util.Locale;

/** One-based columns match OtaPatchCatalogText. Explicit scripts take priority over regions. */
final class QaLocale {
    private QaLocale() {}

    static int column(Locale locale) {
        if (locale == null) return 2;
        switch (locale.getLanguage()) {
            case "ko": return 1;
            case "ja": return 3;
            case "zh":
                if ("Hans".equals(locale.getScript())) return 4;
                if ("Hant".equals(locale.getScript())) return 5;
                String country = locale.getCountry();
                return "TW".equals(country) || "HK".equals(country) || "MO".equals(country) ? 5 : 4;
            case "vi": return 6;
            case "ru": return 7;
            default: return 2;
        }
    }

    static String text(Locale locale, String ko, String en, String ja, String zhHans,
                       String zhHant, String vi, String ru) {
        switch (column(locale)) {
            case 1: return ko;
            case 3: return ja;
            case 4: return zhHans;
            case 5: return zhHant;
            case 6: return vi;
            case 7: return ru;
            default: return en;
        }
    }

    static String get(Locale locale, String key) {
        switch (key) {
            case "mirror":
                return text(locale, "화면 공유 프레임레이트",
                        "Mirroring frame rate",
                        "画面共有のフレームレート",
                        "投屏帧率",
                        "螢幕鏡像更新率",
                        "Tốc độ khung hình khi chiếu màn hình",
                        "Частота кадров при трансляции");
            case "back":
                return text(locale, "뒤로",
                        "Back",
                        "戻る",
                        "返回",
                        "返回",
                        "Quay lại",
                        "Назад");
            case "device":
                return text(locale, "기기 설정",
                        "Device settings",
                        "端末設定",
                        "设备设置",
                        "裝置設定",
                        "Cài đặt thiết bị",
                        "Настройки устройства");
            case "voice":
                return text(locale, "음성과 입력",
                        "Voice and input",
                        "音声と入力",
                        "语音和输入",
                        "語音與輸入",
                        "Giọng nói và nhập liệu",
                        "Голос и ввод");
            case "power":
                return text(locale, "빅스비 및 전원 버튼",
                        "Bixby and power button",
                        "Bixby と電源ボタン",
                        "Bixby 和电源键",
                        "Bixby 與電源鍵",
                        "Bixby và phím nguồn",
                        "Bixby и кнопка питания");
            case "power_hint":
                return text(locale, "길게 누르기 설정 · 저장 상태 확인",
                        "Long press action and saved settings",
                        "長押しの動作と保存した設定の確認",
                        "设置长按操作并查看已保存的设置",
                        "設定長按動作並查看已儲存的設定",
                        "Thao tác nhấn giữ và cài đặt đã lưu",
                        "Долгое нажатие и сохранённые настройки");
            case "wake":
                return text(locale, "호출어 관리", "Wake word manager", "ウェイクワード管理",
                        "唤醒词管理", "喚醒詞管理", "Quản lý từ đánh thức", "Управление фразами активации");
            case "wake_hint":
                return text(locale, "오케이 구글 · 하이 빅스비 · 점수 설정",
                        "OK Google, Hi Bixby and sensitivity",
                        "「OK Google」「Hi Bixby」の感度設定",
                        "设置“OK Google”和“Hi Bixby”的灵敏度",
                        "設定「OK Google」與「Hi Bixby」的靈敏度",
                        "Độ nhạy của “OK Google” và “Hi Bixby”",
                        "Чувствительность к «OK Google» и «Hi Bixby»");
            case "pen":
                return text(locale, "펜 연결 및 관리",
                        "Pen settings",
                        "ペン設定",
                        "手写笔设置",
                        "觸控筆設定",
                        "Cài đặt bút",
                        "Настройки пера");
            case "pen_hint":
                return text(locale, "연결 상태 · 버튼 설정",
                        "Connection and button settings",
                        "接続状態とボタン設定",
                        "连接状态和按键设置",
                        "連線狀態與按鍵設定",
                        "Trạng thái kết nối và cài đặt nút",
                        "Подключение и настройка кнопок");
            case "display":
                return text(locale, "화면과 사진",
                        "Display and photos",
                        "画面と写真",
                        "显示和照片",
                        "顯示與相片",
                        "Màn hình và ảnh",
                        "Экран и фото");
            case "photo":
                return text(locale, "빅스비 포토 어시스트",
                        "Bixby Photo Assist",
                        "Bixby フォトアシスト",
                        "Bixby 照片助手",
                        "Bixby 相片助理",
                        "Trợ lý ảnh Bixby",
                        "Фотоассистент Bixby");
            case "photo_hint":
                return text(locale, "포토 에디터 버전 확인 · 내장판 복원",
                        "Check Photo Editor or restore the built-in version",
                        "フォトエディターのバージョン確認と内蔵版への復元",
                        "检查照片编辑器版本或恢复内置版本",
                        "檢查相片編輯器版本或還原內建版本",
                        "Kiểm tra phiên bản Trình sửa ảnh hoặc khôi phục bản tích hợp",
                        "Проверка версии фоторедактора и возврат к встроенной версии");
            case "performance":
                return text(locale, "성능",
                        "Performance",
                        "パフォーマンス",
                        "性能",
                        "效能",
                        "Hiệu năng",
                        "Производительность");
            case "memory":
                return text(locale, "메모리 설정",
                        "Memory settings",
                        "メモリ設定",
                        "内存设置",
                        "記憶體設定",
                        "Cài đặt bộ nhớ",
                        "Настройки памяти");
            case "updates":
                return text(locale, "업데이트 설정",
                        "Update settings",
                        "更新設定",
                        "更新设置",
                        "更新設定",
                        "Cài đặt cập nhật",
                        "Настройки обновлений");
            case "test_build":
                return text(locale, "현재 시험 버전",
                        "Installed test build",
                        "インストール済みのテスト版",
                        "已安装的测试版本",
                        "已安裝的測試版本",
                        "Bản thử nghiệm đã cài",
                        "Установленная тестовая версия");
            case "power_set":
                return text(locale, "전원 버튼 길게 누르기 설정",
                        "Set the power-button long press",
                        "電源ボタン長押し時の動作を設定",
                        "设置长按电源键的操作",
                        "設定長按電源鍵的動作",
                        "Đặt thao tác nhấn giữ phím nguồn",
                        "Настроить долгое нажатие кнопки питания");
            case "power_check":
                return text(locale, "전원 버튼 저장 상태 확인",
                        "Check the saved power-button action",
                        "保存した電源ボタンの動作を確認",
                        "查看已保存的电源键操作",
                        "查看已儲存的電源鍵動作",
                        "Xem thao tác phím nguồn đã lưu",
                        "Проверить сохранённое действие кнопки питания");
            case "photo_check":
                return text(locale, "버전 확인 및 복구",
                        "Check version and restore",
                        "バージョン確認と復元",
                        "检查版本并恢复",
                        "檢查版本並還原",
                        "Kiểm tra phiên bản và khôi phục",
                        "Проверить версию и восстановить");
            case "unavailable":
                return text(locale, "이 기기에서 해당 기능을 열 수 없습니다.",
                        "This feature is unavailable on this device.",
                        "この端末ではこの機能を開けません。",
                        "此设备无法打开该功能。",
                        "此裝置無法開啟這項功能。",
                        "Không thể mở tính năng này trên thiết bị.",
                        "На этом устройстве функция недоступна.");
            case "select_bixby":
                return text(locale, "길게 누르기 목록에 빅스비가 있으면 선택하세요.",
                        "Select Bixby under Long press if it is available.",
                        "長押しの一覧に Bixby があれば選択してください。",
                        "如果长按操作列表中有 Bixby，请选择它。",
                        "如果長按動作清單中有 Bixby，請選取它。",
                        "Chọn Bixby nếu có trong danh sách thao tác nhấn giữ.",
                        "Выберите Bixby в списке действий при долгом нажатии, если этот пункт доступен.");
            case "bixby_match":
                return text(locale, "전원 버튼의 빅스비 설정값이 일치합니다. 실제 버튼 동작은 확인하지 않았습니다.",
                        "Saved Bixby settings match. Button behavior has not been tested.",
                        "電源ボタンの Bixby 設定は一致しています。実際のボタン動作は未確認です。",
                        "电源键的 Bixby 设置匹配。尚未测试按键的实际操作。",
                        "電源鍵的 Bixby 設定相符。尚未測試實際按鍵動作。",
                        "Cài đặt Bixby cho phím nguồn khớp. Chưa kiểm tra thao tác thực tế.",
                        "Настройки Bixby для кнопки питания совпадают. Работа кнопки не проверялась.");
            case "bixby_unknown":
                return text(locale, "빅스비 등록을 확인하지 못했습니다. 기존 선택을 다시 눌러도 재등록되지 않을 수 있습니다.",
                        "Bixby assignment unconfirmed. Selecting the same option may not register it again.",
                        "Bixby の割り当てを確認できません。同じ項目を選び直しても再登録されない場合があります。",
                        "无法确认是否已分配 Bixby。再次选择相同选项可能不会重新注册。",
                        "無法確認是否已指派 Bixby。再次選取相同選項可能不會重新註冊。",
                        "Chưa xác nhận được việc gán Bixby. Chọn lại cùng một mục có thể không đăng ký lại được.",
                        "Не удалось подтвердить назначение Bixby. Повторный выбор того же пункта может не обновить назначение.");
            case "photo_checking":
                return text(locale, "포토 에디터 버전과 내장 APK 확인 중…",
                        "Checking Photo Editor and the built-in APK…",
                        "フォトエディターのバージョンと内蔵 APK を確認中…",
                        "正在检查照片编辑器版本和内置 APK…",
                        "正在檢查相片編輯器版本與內建 APK…",
                        "Đang kiểm tra phiên bản Trình sửa ảnh và APK tích hợp…",
                        "Проверка версии фоторедактора и встроенного APK…");
            case "photo_unconfirmed":
                return text(locale, "복원을 확인하지 못했습니다. 현재 버전은 3.9.10.15입니다.",
                        "Restore unconfirmed. Photo Editor is still at 3.9.10.15.",
                        "復元を確認できません。現在のバージョンは 3.9.10.15 です。",
                        "无法确认是否已恢复。当前版本仍为 3.9.10.15。",
                        "無法確認是否已還原。目前版本仍為 3.9.10.15。",
                        "Chưa xác nhận được việc khôi phục. Phiên bản hiện tại vẫn là 3.9.10.15.",
                        "Восстановление не подтверждено. По-прежнему установлена версия 3.9.10.15.");
            case "photo_restore":
                return text(locale, "포토 어시스트 복구",
                        "Restore Photo Assist",
                        "フォトアシストの復元",
                        "恢复照片助手",
                        "還原相片助理",
                        "Khôi phục Trợ lý ảnh",
                        "Восстановить фотоассистент");
            case "photo_conditions":
                return text(locale, "복원 조건을 확인할 수 없습니다. 설치·내장 버전, 권한, 사용자 프로필과 기기 정책을 확인하세요.",
                        "Cannot verify restore conditions. Check versions, permissions, profiles and device policy.",
                        "復元条件を確認できません。インストール済みのバージョンと内蔵版、権限、ユーザープロファイル、端末ポリシーを確認してください。",
                        "无法确认恢复条件。请检查已安装版本、内置版本、权限、用户配置和设备政策。",
                        "無法確認還原條件。請檢查已安裝版本、內建版本、權限、使用者設定檔與裝置政策。",
                        "Không thể xác minh điều kiện khôi phục. Hãy kiểm tra bản đã cài, bản tích hợp, quyền, hồ sơ người dùng và chính sách thiết bị.",
                        "Не удалось подтвердить условия восстановления. Проверьте установленную и встроенную версии, разрешения, профили пользователей и политику устройства.");
            case "photo_warning":
                return text(locale, "포토 에디터 3.9.10.15의 업데이트만 삭제하고 내장 3.9.10.8로 복원합니다.\n\n모든 사용자의 편집 중인 작업, 앱 데이터와 설정이 사라질 수 있습니다. 먼저 작업을 저장하세요.\n\n다음 시스템 화면에 포토 에디터의 ‘업데이트 삭제’ 또는 ‘기본 버전으로 복원’이라고 표시될 때만 확인하세요. 그 외에는 취소하세요.",
                        "Remove only the Photo Editor 3.9.10.15 update to restore the built-in 3.9.10.8.\n\nAll users may lose unfinished edits, app data and settings. Save your work first.\n\nOnly confirm if the system prompt says to uninstall updates or restore the factory version of Photo Editor. Otherwise cancel.",
                        "フォトエディターの更新 3.9.10.15 のみを削除し、内蔵版 3.9.10.8 に戻します。\n\nすべてのユーザーの編集中の内容、アプリデータ、設定が失われる場合があります。先に作業を保存してください。\n\n次のシステム画面で、フォトエディターの更新のアンインストールまたは出荷時のバージョンへの復元と表示された場合のみ承認してください。それ以外はキャンセルしてください。",
                        "仅卸载照片编辑器 3.9.10.15 更新，恢复到内置版本 3.9.10.8。\n\n所有用户尚未完成的编辑、应用数据和设置都可能丢失。请先保存工作。\n\n仅当接下来的系统提示明确要求卸载照片编辑器的更新或恢复其出厂版本时，才可确认。其他情况请取消。",
                        "只解除安裝相片編輯器 3.9.10.15 的更新，還原至內建版本 3.9.10.8。\n\n所有使用者尚未完成的編輯、應用程式資料與設定都可能遺失。請先儲存工作。\n\n只有在下一個系統畫面顯示解除安裝相片編輯器的更新或將其還原為原廠版本時才確認。其他情況請取消。",
                        "Chỉ gỡ bản cập nhật Trình sửa ảnh 3.9.10.15 để khôi phục bản tích hợp 3.9.10.8.\n\nMọi người dùng có thể mất các chỉnh sửa chưa hoàn tất, dữ liệu và cài đặt ứng dụng. Hãy lưu công việc trước.\n\nChỉ xác nhận nếu màn hình hệ thống tiếp theo yêu cầu gỡ các bản cập nhật hoặc khôi phục phiên bản gốc của Trình sửa ảnh. Nếu không, hãy hủy.",
                        "Будет удалено только обновление фоторедактора 3.9.10.15 и восстановлена встроенная версия 3.9.10.8.\n\nВсе пользователи могут потерять незавершённые правки, данные и настройки приложения. Сначала сохраните работу.\n\nПодтвердите действие, только если на следующем системном экране предложено удалить обновления фоторедактора или восстановить его заводскую версию. В остальных случаях нажмите «Отмена».");
            case "photo_review":
                return text(locale, "동의하고 시스템 확인",
                        "Agree and review",
                        "同意して確認へ",
                        "同意并查看",
                        "同意並查看",
                        "Đồng ý và xem lại",
                        "Согласиться и проверить");
            case "photo_verified":
                return text(locale, "내장 포토 에디터를 확인했습니다. 버전 ",
                        "Built-in Photo Editor verified. Version ",
                        "内蔵版を確認しました。バージョン ",
                        "已验证内置照片编辑器。版本 ",
                        "已驗證內建相片編輯器。版本 ",
                        "Đã xác minh Trình sửa ảnh tích hợp. Phiên bản ",
                        "Встроенный фоторедактор проверен. Версия ");
            case "photo_store":
                return text(locale, "Galaxy Store에서 포토 에디터 상세 화면의 더보기 → 자동 업데이트 체크를 해제하세요. 다시 열어 해제 상태를 확인하세요. 이 앱만 적용되며 수동 업데이트는 가능합니다.",
                        "In Galaxy Store, open More on the Photo Editor page and uncheck Auto update. Reopen the page to check it. This affects only this app. Manual updates remain available.",
                        "Galaxy Store のフォトエディターの詳細画面で「その他」から「自動更新」のチェックを外し、画面を開き直して確認してください。このアプリにのみ適用され、手動更新は引き続き可能です。",
                        "在 Galaxy Store 的照片编辑器详情页，打开“更多”并取消勾选“自动更新”。重新打开页面确认。此设置仅影响该应用，仍可手动更新。",
                        "在 Galaxy Store 的相片編輯器詳細頁面，開啟「更多」並取消勾選「自動更新」。重新開啟頁面確認。此設定僅影響這個應用程式，仍可手動更新。",
                        "Trên trang Trình sửa ảnh trong Galaxy Store, chọn Thêm rồi bỏ chọn Tự động cập nhật. Mở lại trang để kiểm tra. Chỉ ứng dụng này bị ảnh hưởng. Bạn vẫn có thể cập nhật thủ công.",
                        "В Galaxy Store на странице фоторедактора откройте «Ещё» и снимите флажок «Автообновление». Откройте страницу снова для проверки. Настройка действует только для этого приложения. Обновление вручную доступно.");
            case "photo_open":
                return text(locale, "상세 화면 열기",
                        "Open app page",
                        "詳細を開く",
                        "打开详情页",
                        "開啟詳細頁面",
                        "Mở trang ứng dụng",
                        "Открыть страницу");
            case "photo_search":
                return text(locale, "Galaxy Store에서 포토 에디터를 직접 검색하세요.",
                        "Search Galaxy Store for Photo Editor.",
                        "Galaxy Store でフォトエディターを検索してください。",
                        "请在 Galaxy Store 中搜索照片编辑器。",
                        "請在 Galaxy Store 中搜尋相片編輯器。",
                        "Hãy tìm Trình sửa ảnh trong Galaxy Store.",
                        "Найдите фоторедактор в Galaxy Store.");
            case "manager_install":
                return text(locale, "KSU-Manager.apk 설치",
                        "Install KSU-Manager.apk",
                        "KSU-Manager.apk をインストール",
                        "安装 KSU-Manager.apk",
                        "安裝 KSU-Manager.apk",
                        "Cài đặt KSU-Manager.apk",
                        "Установить KSU-Manager.apk");
            case "manager_permission":
                return text(locale, "기기 소유자와 앱 설치 권한을 확인하세요.",
                        "Check the device owner and app installation policy.",
                        "端末の所有者とアプリのインストール権限を確認してください。",
                        "请检查设备所有者和应用安装权限。",
                        "請檢查裝置擁有者與應用程式安裝權限。",
                        "Kiểm tra chủ sở hữu thiết bị và quyền cài đặt ứng dụng.",
                        "Проверьте владельца устройства и разрешение на установку приложений.");
            case "manager_done":
                return text(locale, "시스템이 매니저 설치를 완료했습니다.",
                        "Android installed the manager.",
                        "Android がマネージャーをインストールしました。",
                        "Android 已安装管理器。",
                        "Android 已安裝管理員應用程式。",
                        "Android đã cài đặt trình quản lý.",
                        "Android установил менеджер.");
            case "manager_newer":
                return text(locale, "더 최신 버전의 매니저가 설치되어 있습니다.",
                        "A newer manager is already installed.",
                        "より新しいマネージャーがすでにインストールされています。",
                        "已安装更新版本的管理器。",
                        "已安裝較新版本的管理員應用程式。",
                        "Đã cài đặt phiên bản trình quản lý mới hơn.",
                        "Уже установлена более новая версия менеджера.");
            case "manager_signature":
                return text(locale, "내장된 KernelSU Next APK의 파일과 공식 서명을 확인할 수 없습니다.",
                        "Could not verify the built-in KernelSU Next APK and its signature.",
                        "内蔵の KernelSU Next APK と公式署名を検証できませんでした。",
                        "无法验证内置的 KernelSU Next APK 及其官方签名。",
                        "無法驗證內建的 KernelSU Next APK 與官方簽章。",
                        "Không thể xác minh APK KernelSU Next tích hợp và chữ ký chính thức.",
                        "Не удалось проверить встроенный APK KernelSU Next и его официальную подпись.");
            case "manager_error":
                return text(locale, "시스템 설치 화면을 열지 못했습니다. 앱 설치 권한을 확인하세요.",
                        "Android's installation screen could not be opened. Check app installation permissions.",
                        "システムのインストール画面を開けません。アプリのインストール権限を確認してください。",
                        "无法打开系统安装界面。请检查应用安装权限。",
                        "無法開啟系統安裝畫面。請檢查應用程式安裝權限。",
                        "Không thể mở màn hình cài đặt của hệ thống. Hãy kiểm tra quyền cài ứng dụng.",
                        "Не удалось открыть системное окно установки. Проверьте разрешение на установку приложений.");
            case "diag_logcat":
                return text(locale, "지정 logcat 태그",
                        "Logcat tags",
                        "指定した logcat タグ",
                        "指定的 logcat 标签",
                        "指定的 logcat 標記",
                        "Thẻ logcat",
                        "Теги logcat");
            case "diag_dumpsys":
                return text(locale, "시스템 서비스 상태",
                        "System service status",
                        "システムサービスの状態",
                        "系统服务状态",
                        "系統服務狀態",
                        "Trạng thái dịch vụ hệ thống",
                        "Состояние системной службы");
            case "diag_file":
                return text(locale, "지정 파일 읽기",
                        "Read file",
                        "指定ファイルの読み取り",
                        "读取指定文件",
                        "讀取指定檔案",
                        "Đọc tệp",
                        "Чтение файла");
            case "diag_ls":
                return text(locale, "지정 폴더 목록 조회",
                        "List directory contents",
                        "指定フォルダの内容一覧",
                        "列出指定文件夹的内容",
                        "列出指定資料夾的內容",
                        "Liệt kê nội dung thư mục",
                        "Список содержимого папки");
            case "diag_wqdb_battery":
                return text(locale, "배터리 사용량 수집기(WQDB boot.log·스냅샷·배터리 상태)",
                        "Battery usage collector (WQDB boot.log, snapshots and battery status)",
                        "バッテリー使用量の収集（WQDB boot.log、スナップショット、バッテリー状態）",
                        "电池用量收集器（WQDB boot.log、快照和电池状态）",
                        "電池用量收集器（WQDB boot.log、快照與電池狀態）",
                        "Bộ thu thập mức dùng pin (WQDB boot.log, bản ghi nhanh và trạng thái pin)",
                        "Сбор данных о расходе заряда (WQDB boot.log, снимки состояния и сведения о батарее)");
            case "diag_dolby_audio":
                return text(locale, "Dolby Atmos·삼성 이퀄라이저 상태 및 오디오 로그",
                        "Dolby Atmos and Samsung equalizer status and audio logs",
                        "Dolby Atmos と Samsung イコライザーの状態、音声ログ",
                        "Dolby Atmos 和三星均衡器状态及音频日志",
                        "Dolby Atmos 與三星等化器狀態及音訊記錄",
                        "Trạng thái Dolby Atmos, bộ chỉnh âm Samsung và nhật ký âm thanh",
                        "Состояние Dolby Atmos и эквалайзера Samsung, журналы аудио");
            case "diag_usb_mtp":
                return text(locale, "USB/MTP/PTP 연결 상태 및 관련 로그",
                        "USB/MTP/PTP connection status and logs",
                        "USB/MTP/PTP の接続状態と関連ログ",
                        "USB/MTP/PTP 连接状态和相关日志",
                        "USB/MTP/PTP 連線狀態與相關記錄",
                        "Trạng thái kết nối và nhật ký USB/MTP/PTP",
                        "Состояние подключения и журналы USB/MTP/PTP");
            case "diag_zram_mem":
                return text(locale, "zRAM·메모리·스왑 상태",
                        "zRAM, memory and swap status",
                        "zRAM、メモリ、スワップの状態",
                        "zRAM、内存和交换空间状态",
                        "zRAM、記憶體與交換空間狀態",
                        "Trạng thái zRAM, bộ nhớ và vùng hoán đổi",
                        "Состояние zRAM, памяти и подкачки");
            case "diag_face_hal":
                return text(locale, "얼굴 인식 HAL·잠금 화면 재조회 상태",
                        "Face recognition HAL and lock screen refresh status",
                        "顔認証 HAL とロック画面の再照会状態",
                        "人脸识别 HAL 和锁屏重新查询状态",
                        "臉部辨識 HAL 與鎖定畫面重新查詢狀態",
                        "HAL nhận diện khuôn mặt và trạng thái truy vấn lại màn hình khóa",
                        "HAL распознавания лица и состояние повторного запроса с экрана блокировки");
            case "diag_full_r91":
                return text(locale, "전체 진단 리포트(Dolby·zRAM·USB·WQDB·커널·호출어)",
                        "Full diagnostic report (Dolby, zRAM, USB, WQDB, kernel and wake word)",
                        "総合診断レポート（Dolby、zRAM、USB、WQDB、カーネル、ウェイクワード）",
                        "完整诊断报告（Dolby、zRAM、USB、WQDB、内核和唤醒词）",
                        "完整診斷報告（Dolby、zRAM、USB、WQDB、核心與喚醒詞）",
                        "Báo cáo chẩn đoán đầy đủ (Dolby, zRAM, USB, WQDB, nhân và từ đánh thức)",
                        "Полный отчёт о диагностике (Dolby, zRAM, USB, WQDB, ядро и фраза активации)");
            case "fps30":
                return text(locale, "30fps (안정성 · 배터리 절약)",
                        "30 fps (stable, saves battery)",
                        "30 fps（安定性・省電力）",
                        "30 fps（稳定、省电）",
                        "30 fps（穩定、省電）",
                        "30 fps (ổn định, tiết kiệm pin)",
                        "30 кадр/с (стабильность и экономия заряда)");
            case "fps60":
                return text(locale, "60fps (부드러움 · 저지연)",
                        "60 fps (smooth, low latency)",
                        "60 fps（滑らか・低遅延）",
                        "60 fps（流畅、低延迟）",
                        "60 fps（流暢、低延遲）",
                        "60 fps (mượt, độ trễ thấp)",
                        "60 кадр/с (плавность и низкая задержка)");
            case "smart30":
                return text(locale, "Smart View 30fps로 설정했습니다. 다음 연결부터 적용됩니다.",
                        "Smart View will use 30 fps from the next connection.",
                        "次回の接続から Smart View に 30 fps を適用します。",
                        "Smart View 将从下次连接起使用 30 fps。",
                        "Smart View 將從下次連線起使用 30 fps。",
                        "Smart View sẽ dùng 30 fps từ lần kết nối tiếp theo.",
                        "При следующем подключении Smart View будет использовать 30 кадр/с.");
            case "smart60":
                return text(locale, "Smart View 60fps로 설정했습니다. 다음 연결부터 적용됩니다.",
                        "Smart View will use 60 fps from the next connection.",
                        "次回の接続から Smart View に 60 fps を適用します。",
                        "Smart View 将从下次连接起使用 60 fps。",
                        "Smart View 將從下次連線起使用 60 fps。",
                        "Smart View sẽ dùng 60 fps từ lần kết nối tiếp theo.",
                        "При следующем подключении Smart View будет использовать 60 кадр/с.");
            case "smart_frame":
                return text(locale, "Smart View 프레임레이트",
                        "Smart View frame rate",
                        "Smart View のフレームレート",
                        "Smart View 帧率",
                        "Smart View 影格率",
                        "Tốc độ khung hình Smart View",
                        "Частота кадров Smart View");
            case "save_failed":
                return text(locale, "설정을 저장하지 못했습니다.",
                        "Could not save settings.",
                        "設定を保存できませんでした。",
                        "无法保存设置。",
                        "無法儲存設定。",
                        "Không thể lưu cài đặt.",
                        "Не удалось сохранить настройки.");
            default: throw new IllegalArgumentException(key);
        }
    }
}
