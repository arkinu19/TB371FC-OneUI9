package com.idm.fotaagent.enabler.ui.userinit;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.json.JSONObject;
import java.util.UUID;

final class KernelPush {
    static final String CHANNEL = "tb371fc_kernel_updates";
    static final String TAP = "com.wssyncmldm.KERNEL_UPDATE_NOTICE";
    private static final String PREFS = "tb371fc_kernel_notice", EXTRA = "tb371fc.kernel.notice";
    private static final String REV = "last_revision", TOKEN = "tap_token";
    private static final int ID = 3712705;
    private KernelPush() {}

    private static String text(Context context, String ko, String en, String ja,
            String cn, String tw, String vi, String ru) {
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        return QaLocale.text(locale, ko, en, ja, cn, tw, vi, ru);
    }

    static boolean supportsRom(Context context) {
        try {
            File file = OtaLocalVersion.file();
            if (!file.isFile() || file.length() > 8192) return false;
            try (FileInputStream in = new FileInputStream(file);
                    ByteArrayOutputStream out = new ByteArrayOutputStream(1024)) {
                byte[] buf = new byte[1024];
                for (int n; (n = in.read(buf)) != -1;) {
                    if (out.size() + n > 8192) return false;
                    out.write(buf, 0, n);
                }
                JSONObject metadata = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
                return KernelPushPolicy.supports(metadata.optInt("version_code", 0),
                        metadata.optString("version_name", ""));
            }
        } catch (Exception unavailable) {
            return false;
        }
    }

    static void ensureChannel(Context context) {
        if (!supportsRom(context)) return;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        String name = text(context, "커널 업데이트 알림", "Kernel updates", "カーネル更新",
                "内核更新", "核心更新", "Cập nhật nhân", "Обновления ядра");
        String detail = text(context, "새 내역을 알려줍니다. 알림을 누르면 커널 변경 창이 열립니다.",
                "See new releases. Tap to open the kernel switch screen.",
                "更新を通知します。タップするとカーネル切り替え画面を開きます。",
                "提示新版本。点击打开内核切换页面。", "提示新版本。點選開啟核心切換畫面。",
                "Báo có bản mới. Chạm để mở màn hình đổi nhân.",
                "Показывает новые выпуски. Нажмите, чтобы открыть экран смены ядра.");
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        if (channel == null) channel = new NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT);
        channel.setName(name);
        channel.setDescription(detail);
        manager.createNotificationChannel(channel);
    }

    static synchronized boolean post(Context context, int revision) {
        if (!supportsRom(context)) return false;
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || !manager.areNotificationsEnabled()) return false;
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) return false;
        ensureChannel(context);
        NotificationChannel channel = manager.getNotificationChannel(CHANNEL);
        if (channel == null || channel.getImportance() == NotificationManager.IMPORTANCE_NONE) return false;

        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int previous = prefs.getInt(REV, 0);
        if (!KernelPushPolicy.novel(revision, previous)) return false;
        String oldToken = prefs.getString(TOKEN, "");
        String token = UUID.randomUUID().toString();
        if (!prefs.edit().putInt(REV, revision).putString(TOKEN, token).commit()) return false;

        Intent target = new Intent(context, UserInitEntryActivity.class).setAction(TAP)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA, token);
        PendingIntent tap = PendingIntent.getActivity(context, ID, target,
                PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_ONE_SHOT);
        try {
            manager.notify(ID, new Notification.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.stat_notify_sync)
                    .setContentTitle(text(context, "새 커널 업데이트", "New kernel update",
                            "新しいカーネル更新", "有新的内核更新", "有新的核心更新",
                            "Có bản cập nhật nhân mới", "Доступно обновление ядра"))
                    .setContentText(text(context, "눌러서 패치 노트와 커널 변경을 확인하세요.",
                            "Tap to view patch notes and kernel options.",
                            "タップして更新履歴とカーネルの選択肢を確認できます。",
                            "点击查看更新日志和可选内核。", "點選查看更新紀錄和可用核心。",
                            "Chạm để xem ghi chú và các lựa chọn nhân.",
                            "Нажмите, чтобы посмотреть изменения и доступные ядра."))
                    .setCategory(Notification.CATEGORY_SYSTEM)
                    .setVisibility(Notification.VISIBILITY_PRIVATE)
                    .setAutoCancel(true).setContentIntent(tap).build());
            return true;
        } catch (RuntimeException unavailable) {
            tap.cancel();
            prefs.edit().putInt(REV, previous).putString(TOKEN, oldToken).commit();
            return false;
        }
    }

    static boolean isTap(Intent intent) { return intent != null && TAP.equals(intent.getAction()); }

    static synchronized boolean takeTap(Context context, Intent intent) {
        if (!isTap(intent) || !supportsRom(context)) return false;
        try {
            String token = intent.getStringExtra(EXTRA);
            if (token == null || token.length() != 36) return false;
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (!token.equals(prefs.getString(TOKEN, "")) || !prefs.edit().remove(TOKEN).commit()) return false;
            intent.removeExtra(EXTRA);
            intent.setAction(Intent.ACTION_MAIN);
            return true;
        } catch (RuntimeException invalid) {
            return false;
        }
    }

    static String deferMessage(Context context) {
        return text(context, "진행 중인 작업이 끝나면 메뉴에서 커널 변경을 열어 주세요.",
                "Finish the current task, then open Kernel settings from the menu.",
                "処理が完了してから、メニューのカーネル設定を開いてください。",
                "当前任务结束后，请从菜单打开内核设置。", "目前工作結束後，請從選單開啟核心設定。",
                "Khi tác vụ hoàn tất, hãy mở cài đặt nhân từ trình đơn.",
                "Дождитесь завершения операции и откройте настройки ядра из меню.");
    }
}

