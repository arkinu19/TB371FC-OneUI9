package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class DexPanel {
    private static final Executor IO = Executors.newSingleThreadExecutor();
    // Service command names are omitted from the public source.
    private static final String READ = "", ENABLE = "", DISABLE = "";
    private final Activity a;
    private final DeviceSettingsPage page;
    private final TextView summary;
    private final Switch toggle;
    private int generation;
    private boolean rendering;
    private Boolean selected;
    private Boolean observed;

    DexPanel(Activity a, DeviceSettingsPage page, TextView summary, Switch toggle) {
        this.a = a;
        this.page = page;
        this.summary = summary;
        this.toggle = toggle;
        toggle.setEnabled(false);
        toggle.setOnCheckedChangeListener((btn, checked) -> {
            if (!rendering && selected != null) query(checked);
        });
    }

    private Locale loc() {
        return a.getResources().getConfiguration().getLocales().get(0);
    }

    private String t(String ko, String en, String ja, String zhCn, String zhTw, String vi, String ru) {
        return QaLocale.text(loc(), ko, en, ja, zhCn, zhTw, vi, ru);
    }

    static String request(String op) throws Exception {
        return exchange(op);
    }

    static String exchange(String op) throws Exception {
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }

    void toggleFromRow() {
        if (toggle.isEnabled()) toggle.toggle();
    }

    void query(Boolean change) {
        int g = ++generation;
        toggle.setEnabled(false);
        if (change == null) {
            summary.setText(t("설정 확인 중…", "Checking profile…", "設定を確認中…", "正在检查设置…", "正在檢查設定…", "Đang kiểm tra cài đặt…", "Проверка настроек…"));
        }
        IO.execute(() -> {
            String result = null;
            boolean ok = false;
            try {
                if (change != null) {
                    result = request(change ? ENABLE : DISABLE);
                    ok = (result.charAt(4) == '1') == change;
                } else {
                    result = request(READ);
                    ok = true;
                }
            } catch (Exception e) {
                try { result = request(READ); } catch (Exception ignored) {}
            }
            String value = result;
            boolean confirmed = ok;
            a.runOnUiThread(() -> {
                if (g != generation || !page.isOpen() || !summary.isAttachedToWindow()) return;
                if (value == null) {
                    selected = null;
                    observed = null;
                    toggle.setEnabled(false);
                    summary.setText(t("설정 상태를 확인할 수 없습니다.", "DeX setting unavailable.", "DeX 設定を確認できません。",
                            "无法查看 DeX 设置状态。", "無法查看 DeX 設定狀態。", "Không thể kiểm tra cài đặt DeX.", "Настройка DeX недоступна."));
                    return;
                }
                boolean sel = value.charAt(4) == '1';
                boolean obs = value.charAt(6) == '1';
                selected = sel;
                observed = obs;
                rendering = true;
                toggle.setChecked(sel);
                rendering = false;
                toggle.setEnabled(true);
                boolean pending = sel != obs;
                if (pending) {
                    summary.setText(t(
                            "재부팅 대기 · 변경 사항은 태블릿을 재부팅한 뒤 적용됩니다.",
                            "Restart required · Applies after reboot.",
                            "再起動待ち · 変更は再起動後に適用されます。",
                            "等待重启 · 更改将在重启后生效。",
                            "等待重新啟動 · 變更將在重新啟動後套用。",
                            "Chờ khởi động lại · Áp dụng sau khi khởi động lại.",
                            "Требуется перезагрузка · Применится после перезагрузки."));
                } else if (obs) {
                    summary.setText(t(
                            "현재: 외부/무선 DeX · 끄면 내장 DeX 사용",
                            "Active: wireless/external DeX · Turn off for built-in DeX",
                            "現在: 外部・ワイヤレス DeX · オフで内蔵 DeX",
                            "当前：外接／无线 DeX · 关闭则使用内置 DeX",
                            "目前：外接／無線 DeX · 關閉則使用內建 DeX",
                            "Hiện tại: DeX ngoài / không dây · Tắt để dùng DeX tích hợp",
                            "Сейчас: внешний / беспроводной DeX · Выкл для встроенного DeX"));
                } else {
                    summary.setText(t(
                            "현재: 내장 DeX (기본) · 켜면 외부/무선 DeX 사용",
                            "Active: built-in DeX (default) · Turn on for wireless/external DeX",
                            "現在: 内蔵 DeX（既定）· オンで外部・ワイヤレス DeX",
                            "当前：内置 DeX（默认）· 开启则使用外接／无线 DeX",
                            "目前：內建 DeX（預設）· 開啟則使用外接／無線 DeX",
                            "Hiện tại: DeX tích hợp (mặc định) · Bật để dùng DeX ngoài / không dây",
                            "Сейчас: встроенный DeX (по умолч.) · Вкл для внешнего / беспроводного DeX"));
                }
                if (change != null) {
                    Toast.makeText(a, confirmed
                            ? (pending
                                ? t("재부팅 후 적용됩니다.", "Applies after restart.", "再起動後に適用されます。", "重启后生效。", "重新啟動後套用。", "Áp dụng sau khi khởi động lại.", "Применится после перезагрузки.")
                                : t("현재 부팅 상태와 일치합니다.", "Matches current boot state.", "現在の起動状態と一致しています。", "与当前启动状态一致。", "與目前開機狀態一致。", "Khớp trạng thái khởi động hiện tại.", "Совпадает с текущим состоянием."))
                            : t("저장하지 못했습니다. 다시 확인하세요.", "Save failed. Check again.", "保存できませんでした。再度確認してください。", "保存失败，请重试。", "儲存失敗，請再確認。", "Lưu thất bại. Vui lòng kiểm tra lại.", "Не удалось сохранить. Проверьте снова."),
                            Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}
