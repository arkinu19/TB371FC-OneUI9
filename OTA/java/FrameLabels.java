package com.idm.fotaagent.enabler.ui.userinit;
import android.content.Context;

final class FrameLabels {
    private FrameLabels(){}
    static String get(Context c,int i){
        return TEXT[i][QaLocale.column(c.getResources().getConfiguration().getLocales().get(0))-1];
    }
    private static final String[][] TEXT={
        {"UI 프레임 최적화","UI frame optimization","UI フレームの最適化","界面帧优化","介面影格最佳化","Tối ưu khung hình","Оптимизация кадров"},
        {"144Hz 가변, 화면 효과 및 설정 앱 목록","Adaptive 144 Hz, visual effects and Settings lists","可変144 Hz、画面効果、設定リスト","自适应 144 Hz、视觉效果和设置列表","自適應 144 Hz、視覺效果和設定清單","144 Hz thích ứng, hiệu ứng và danh sách Cài đặt","Адаптивные 144 Гц, эффекты и списки настроек"},
        {"144Hz 가변","Adaptive 144 Hz","可変144 Hz","自适应 144 Hz","自適應 144 Hz","144 Hz thích ứng","Адаптивные 144 Гц"},
        {"화면에 따라 최대 144Hz로 조절합니다. 끄면 이전 설정이나 자동으로 돌아갑니다.","Adjust up to 144 Hz. Turning this off restores your previous rate or Automatic.","最大144 Hz。オフで以前の設定または自動に戻ります。","最高 144 Hz。关闭后恢复原设置或自动。","最高 144 Hz。關閉後恢復原設定或自動。","Tối đa 144 Hz. Tắt để trở về mức cũ hoặc Tự động.","До 144 Гц. При отключении вернётся прежний режим или автоматический."},
        {"설정 앱 · 애플리케이션 목록","Settings · Apps list","設定 · アプリ一覧","设置 · 应用列表","設定 · 應用程式清單","Cài đặt · Danh sách ứng dụng","Настройки · Список приложений"},
        {"모서리 캐시","Corner Cache","角のキャッシュ","圆角缓存","圓角快取","Bộ nhớ đệm góc","Кэш скруглений"},
        {"둥근 모서리를 그릴 때 같은 크기의 경로를 재사용합니다.","Reuse drawing paths for corners of the same size.","同じサイズの角の描画パスを再利用します。","重复使用相同大小的圆角路径。","重複使用相同大小的圓角路徑。","Dùng lại đường vẽ góc cùng cỡ.","Повторно использовать контуры одинаковых скруглений."},
        {"Settings Fling","Settings Fling","Settings Fling","Settings Fling","Settings Fling","Settings Fling","Settings Fling"},
        {"스크롤할 때 앱 항목을 새로 만드는 횟수를 줄입니다.","Reuse app rows during scrolling.","スクロール時に行を再利用します。","滚动时重复使用应用行。","捲動時重用應用程式列。","Dùng lại hàng ứng dụng khi cuộn.","Использовать строки повторно при прокрутке."},
        {"Settings Layout","Settings Layout","Settings Layout","Settings Layout","Settings Layout","Settings Layout","Settings Layout"},
        {"스크롤이 멈추면 최근에 본 항목을 더 보관합니다. 메모리 사용량이 늘 수 있습니다.","Keep more recent rows after scrolling stops. May use more memory.","停止後に行を多く保持します。メモリ使用量が増える場合があります。","停止滚动后保留更多项目，可能增加内存用量。","停止捲動後保留更多項目，可能增加記憶體用量。","Giữ thêm hàng khi dừng cuộn. Có thể tốn thêm bộ nhớ.","Хранить больше строк после остановки. Может потребоваться больше памяти."},
        {"목록 옵션을 바꾼 뒤 설정에서 애플리케이션 목록을 다시 여세요. 같은 기능의 LSPosed 모듈은 꺼 두세요.","Reopen the Apps list in Settings after changes. Keep matching LSPosed modules off.","変更後にアプリ一覧を開き直してください。同じ機能の LSPosed モジュールはオフにしてください。","更改后重新打开应用列表。请关闭相同功能的 LSPosed 模块。","變更後重新開啟應用程式清單。請關閉相同功能的 LSPosed 模組。","Mở lại danh sách sau khi thay đổi. Tắt mô-đun LSPosed tương ứng.","Откройте список заново. Отключите аналогичные модули LSPosed."},
        {"Wi-Fi 화살표 숨기기","Hide Wi-Fi arrows","Wi-Fi の矢印を隠す","隐藏 Wi-Fi 箭头","隱藏 Wi-Fi 箭頭","Ẩn mũi tên Wi-Fi","Скрыть стрелки Wi-Fi"},
        {"송수신 상태가 바뀌면 반영됩니다. 몇 초 걸릴 수 있습니다.","Applies when Wi-Fi activity changes. This may take a few seconds.","通信状態が変わると反映されます。数秒かかる場合があります。","收发状态变化时生效，可能需要几秒钟。","收發狀態變更時生效，可能需要幾秒鐘。","Áp dụng khi trạng thái truyền dữ liệu thay đổi. Có thể mất vài giây.","Применится при изменении сетевой активности. Это может занять несколько секунд."},
        {"최근 앱 블러 줄이기","Reduce Recents blur","履歴画面のぼかしを軽減","减弱最近任务模糊效果","減少最近使用的應用程式模糊效果","Giảm mờ ứng dụng gần đây","Уменьшить размытие в недавних приложениях"},
        {"알림창 블러 줄이기","Reduce notification shade blur","通知パネルのぼかしを軽減","减弱通知面板模糊效果","減少通知面板模糊效果","Giảm mờ bảng thông báo","Уменьшить размытие панели уведомлений"},
        {"일부 영역의 블러 반경을 절반으로 줄입니다. 배경이 더 선명해질 수 있습니다.","Halve the blur radius in selected areas. The background may look clearer.","一部のぼかし半径を半分にします。背景がより鮮明に見える場合があります。","部分区域模糊半径减半，背景可能更清晰。","部分區域模糊半徑減半，背景可能更清晰。","Giảm một nửa bán kính làm mờ ở một số vùng. Nền có thể rõ hơn.","Радиус размытия в отдельных областях уменьшится вдвое. Фон может стать чётче."},
        {"표시 지연을 줄이려면 120Hz 가변 권장","Adaptive 120 Hz recommended for fewer late frames","表示遅延を減らすには可変120 Hzを推奨","建议使用自适应 120 Hz 以减少帧延迟","建議使用自適應 120 Hz 以減少影格延遲","Nên dùng 120 Hz thích ứng để giảm số khung hình trễ","Для уменьшения задержек рекомендуем адаптивные 120 Гц"}
    };
}
