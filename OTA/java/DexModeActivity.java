package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class DexModeActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    // Service command names are omitted from the public source.
    private static final String READ = "", ENABLE = "", DISABLE = "";
    private Switch toggle;
    private TextView status;
    private Snapshot snapshot;
    private boolean rendering;

    private static final class Snapshot {
        final boolean selected, observed, pending;
        // Parsing of the service reply is omitted together with its protocol.
        Snapshot(boolean selected, boolean observed) {
            this.selected = selected;
            this.observed = observed;
            pending = selected != observed;
        }
    }

    private Locale loc() { return getResources().getConfiguration().getLocales().get(0); }
    private String t(String ko, String en, String ja, String zhCn, String zhTw, String vi, String ru) {
        return QaLocale.text(loc(), ko, en, ja, zhCn, zhTw, vi, ru);
    }

    public static String label(Activity a) {
        Locale l = a.getResources().getConfiguration().getLocales().get(0);
        return QaLocale.text(l,
                "외부/무선 DeX 사용",
                "Use external/wireless DeX",
                "外部・ワイヤレス DeX を使用",
                "使用外接／无线 DeX",
                "使用外接／無線 DeX",
                "Dùng DeX ngoài / không dây",
                "Внешний / беспроводной DeX");
    }

    public static String reboot(Activity a) {
        Locale l = a.getResources().getConfiguration().getLocales().get(0);
        return QaLocale.text(l,
                "변경 사항은 태블릿을 재부팅한 뒤 적용됩니다.",
                "Restart the tablet to apply the change.",
                "変更はタブレットを再起動した後に適用されます。",
                "更改将在重启平板电脑后生效。",
                "變更將在重新啟動平板電腦後套用。",
                "Thay đổi sẽ được áp dụng sau khi khởi động lại máy tính bảng.",
                "Изменения вступят в силу после перезагрузки планшета.");
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle(label(this));
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(pad, pad, pad, pad);
        scroll.addView(body, new ViewGroup.LayoutParams(-1, -2));
        TextView intro = new TextView(this);
        intro.setText(t(
                "켜면 내장 DeX 대신 외부/무선 디스플레이용 DeX 모드를 활성화합니다. (기본값: 꺼짐 · 내장 DeX 사용)",
                "Turn this on to enable external/wireless DeX mode instead of built-in DeX. (Default: Off · Built-in DeX)",
                "オンにすると内蔵 DeX の代わりに外部・ワイヤレスディスプレイ用 DeX を有効にします。（既定: オフ・内蔵 DeX）",
                "开启后将启用外接／无线显示器 DeX 模式以替代内置 DeX。（默认：关闭 · 内置 DeX）",
                "開啟後將啟用外接／無線顯示器 DeX 模式以取代內建 DeX。（預設：關閉 · 內建 DeX）",
                "Bật để kích hoạt chế độ DeX ngoài / không dây thay cho DeX tích hợp. (Mặc định: Tắt · DeX tích hợp)",
                "Включите для режима DeX на внешнем/беспроводном экране вместо встроенного DeX. (По умолчанию: Выкл · Встроенный DeX)"));
        body.addView(intro);
        toggle = new Switch(this);
        toggle.setText(label(this));
        toggle.setPadding(0, pad, 0, pad);
        body.addView(toggle, new LinearLayout.LayoutParams(-1, -2));
        status = new TextView(this);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(status);
        TextView notice = new TextView(this);
        notice.setText(reboot(this));
        body.addView(notice);
        toggle.setOnCheckedChangeListener((button, selected) -> {
            if (!rendering && snapshot != null) change(snapshot.selected, selected);
        });
        setContentView(scroll);
        change(null, false);
    }

    private static Snapshot request(String op) throws Exception {
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }

    private void change(Boolean before, boolean selected) {
        toggle.setEnabled(false);
        status.setText(t("설정 확인 중…", "Checking profile…", "設定を確認中…", "正在检查设置…", "正在檢查設定…", "Đang kiểm tra cài đặt…", "Проверка настроек…"));
        io.execute(() -> {
            Snapshot result = null;
            boolean failed = false;
            try {
                if (before == null) result = request(READ);
                else {
                    result = request(selected ? ENABLE : DISABLE);
                    if (result.selected != selected) failed = true;
                }
            } catch (Exception unavailable) {
                failed = true;
                if (before != null) {
                    try { result = request(READ); }
                    catch (Exception ignored) { /* show unavailable */ }
                }
            }
            Snapshot confirmed = result;
            boolean error = failed;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                render(confirmed, error && before != null);
            });
        });
    }

    private void render(Snapshot result, boolean error) {
        snapshot = result;
        rendering = true;
        if (result != null) toggle.setChecked(result.selected);
        rendering = false;
        toggle.setEnabled(result != null);
        toggle.setStateDescription(result == null
                ? t("확인할 수 없음", "Unavailable", "確認できません", "无法确认", "無法確認", "Không khả dụng", "Недоступно")
                : result.pending
                    ? t("재부팅 대기", "Restart required", "再起動待ち", "等待重启", "等待重新啟動", "Chờ khởi động lại", "Требуется перезагрузка")
                    : null);
        if (result == null) {
            toggle.setVisibility(android.view.View.GONE);
            status.setText(t("설정 상태를 확인할 수 없습니다.", "The DeX setting is unavailable.", "DeX 設定を確認できません。",
                    "无法查看 DeX 设置状态。", "無法查看 DeX 設定狀態。", "Không thể kiểm tra cài đặt DeX.", "Настройка DeX недоступна."));
            return;
        }
        toggle.setVisibility(android.view.View.VISIBLE);
        String confirmed = result.observed
                ? t("이번 부팅에서 확인: 외부/무선 DeX", "Observed this boot: external/wireless DeX", "今回の起動で適用中: 外部・ワイヤレス DeX",
                    "本次启动生效：外接／无线 DeX", "本次開機生效：外接／無線 DeX", "Đang áp dụng lần khởi động này: DeX ngoài / không dây", "Активно в этой загрузке: внешний / беспроводной DeX")
                : t("이번 부팅에서 확인: 내장 DeX (기본)", "Observed this boot: built-in DeX (default)", "今回の起動で適用中: 内蔵 DeX（既定）",
                    "本次启动生效：内置 DeX（默认）", "本次開機生效：內建 DeX（預設）", "Đang áp dụng lần khởi động này: DeX tích hợp (mặc định)", "Активно в этой загрузке: встроенный DeX (по умолчанию)");
        String pending = result.pending
                ? "\n" + t("재부팅 대기", "Restart required", "再起動待ち", "等待重启", "等待重新啟動", "Chờ khởi động lại", "Требуется перезагрузка")
                : "";
        String warning = error
                ? t("변경을 확인하지 못했습니다.\n", "The change could not be confirmed.\n", "変更を確認できませんでした。\n",
                    "未能确认更改。\n", "未能確認變更。\n", "Không thể xác nhận thay đổi.\n", "Не удалось подтвердить изменение.\n")
                : "";
        status.setText(warning + confirmed + pending);
    }

    @Override protected void onDestroy() {
        io.shutdown();
        super.onDestroy();
    }
}
