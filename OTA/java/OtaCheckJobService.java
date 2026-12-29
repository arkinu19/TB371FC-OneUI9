package com.idm.fotaagent.enabler.ui.userinit;

import static com.idm.fotaagent.enabler.ui.userinit.UiText.tr;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class OtaCheckJobService extends JobService {
    private static final String TAG = "TB371FCOtaCheck";
    private static final int JOB_ID = 37190;
    private static final int JOB_ID_BUG_REPLY = 37195;
    private static final long BUG_REPLY_INTERVAL_MS = 5L * 60_000L;
    private static final int NOTIF_ID = 37191;
    static final String CHANNEL_ID = "tb371fc_ota_update";

    static final String PREFS = "tb371fc_ota_prefs";
    static final String KEY_MANIFEST_URL = "manifest_url";
    static final String KEY_LAST_CHECK = "last_check_time";
    static final String KEY_AUTO_CHECK_MINUTES = "auto_check_minutes";
    static final String KEY_LAST_NOTIFIED_CODE = "last_notified_code";
    static final String EXTRA_FROM_OTA_NOTIF = "from_ota_notif";
    static final String EXTRA_FROM_SETTINGS = "from_settings";

    // Manifest feed locations are omitted from the public source.
    static final String DEFAULT_MANIFEST_URL = "";
    static final String GITHUB_API_MANIFEST_URL = "";
    static final String TEST_MANIFEST_URL = "";
    static final String TEST_GITHUB_API_MANIFEST_URL = "";

    public static final int DEFAULT_INTERVAL_MINUTES = 60;
    public static final int[] INTERVAL_MINUTES = { 10, 30, 60, 180, 360, 720, 0 };
    public static String[] intervalLabels() {
        return new String[] {
                tr("10분"),
                tr("30분"),
                tr("1시간 (기본)"),
                tr("3시간"),
                tr("6시간"),
                tr("12시간"),
                tr("사용 안 함")
        };
    }

    // Only the main looper changes ownership. One stop must not cancel the other
    // job, or a later attempt with a fresh JobParameters instance.
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Slot OTA = new Slot();
    private static final Slot REPLIES = new Slot();

    private static final class Slot {
        volatile Attempt active;
        long revision;
        void invalidate() {
            revision++;
            Attempt previous = active;
            active = null;
            if (previous != null && previous.worker != null) previous.worker.interrupt();
        }
    }

    private static final class Attempt {
        final Slot slot;
        final JobParameters params;
        volatile boolean changedNetwork;
        Thread worker;
        final long revision;
        Boolean hasTickets;
        Attempt(Slot slot, JobParameters params) {
            this.slot = slot;
            this.params = params;
            this.revision = slot.revision;
        }
        boolean current() { return slot.active == this; }
    }

    private static void main(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) action.run();
        else MAIN.post(action);
    }

    public static int getIntervalMinutes(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, MODE_PRIVATE);
        return p.getInt(KEY_AUTO_CHECK_MINUTES, DEFAULT_INTERVAL_MINUTES);
    }

    public static void setIntervalMinutes(Context ctx, int minutes) {
        ctx.getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putInt(KEY_AUTO_CHECK_MINUTES, minutes)
                .apply();
        scheduleNext(ctx, -1L);
        FcmHelper.ensureRegistered(ctx);
    }

    public static String formatInterval(Context ctx) {
        int m = getIntervalMinutes(ctx);
        if (m <= 0) return tr("꺼짐");
        if (m < 60) return UiText.format("%1$d분", m);
        return UiText.format("%1$d시간", m / 60);
    }

    public static void ensureScheduled(Context ctx) {
        int m = getIntervalMinutes(ctx);
        if (m <= 0) return;
        JobScheduler js = (JobScheduler) ctx.getSystemService(JOB_SCHEDULER_SERVICE);
        if (js != null && js.getPendingJob(JOB_ID) == null) {
            scheduleNext(ctx, -1L);
        }
    }

    static String getOtaPushTrack(Context context) {
        if (getIntervalMinutes(context) <= 0) return "";
        String url = context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_MANIFEST_URL, DEFAULT_MANIFEST_URL);
        if (url == null || url.isEmpty()) return "";
        if (DEFAULT_MANIFEST_URL.equals(url) || GITHUB_API_MANIFEST_URL.equals(url)) return "official";
        if (TEST_MANIFEST_URL.equals(url) || TEST_GITHUB_API_MANIFEST_URL.equals(url)) return "test";
        return "";
    }

    static void onOtaPush(Context context, String track) {
        if (!track.isEmpty() && track.equals(getOtaPushTrack(context))) {
            Log.i(TAG, "OTA manifest check requested by FCM for track=" + track);
            scheduleNext(context, 0L);
        }
    }

    public static void scheduleNext(Context ctx, long delayMsOverride) {
        Context app = ctx.getApplicationContext();
        main(() -> request(app, OTA, delayMsOverride, true));
    }

    public static void ensureBugReplyScheduled(Context ctx) {
        Context app = ctx.getApplicationContext();
        main(() -> {
            JobScheduler js = (JobScheduler) app.getSystemService(JOB_SCHEDULER_SERVICE);
            if (REPLIES.active == null && js != null && js.getPendingJob(JOB_ID_BUG_REPLY) == null) {
                request(app, REPLIES, -1L, true);
            }
        });
    }

    public static void scheduleBugReplyCheck(Context ctx, long delayMsOverride) {
        Context app = ctx.getApplicationContext();
        main(() -> request(app, REPLIES, delayMsOverride, true));
    }

    // Do not overwrite a later user change, push or job start with a delayed retry.
    private static void request(Context app, Slot slot, long override, boolean retry) {
        long revision = ++slot.revision;
        if (slot == OTA) {
            schedule(app, slot, override, retry, revision, true);
            return;
        }
        // The ticket monitor also protects persistence and may read a recovery file.
        // Never make the UI or onStopJob wait behind it.
        new Thread(() -> {
            Boolean enabled = hasTickets(app);
            MAIN.post(() -> {
                if (slot.revision == revision)
                    schedule(app, slot, override, retry, revision, enabled);
            });
        }, "BugReplyScheduleWorker").start();
    }

    private static Boolean hasTickets(Context app) {
        try { return !BugReplyManager.loadTickets(app).isEmpty(); }
        catch (RuntimeException e) {
            Log.w(TAG, "Ticket check failed: " + e.getClass().getSimpleName());
            return null;
        }
    }

    private static void schedule(Context app, Slot slot, long override, boolean retry,
                                 long revision, Boolean enabled) {
        boolean ota = slot == OTA;
        int id = ota ? JOB_ID : JOB_ID_BUG_REPLY;
        try {
            JobScheduler jobs = (JobScheduler) app.getSystemService(JOB_SCHEDULER_SERVICE);
            if (jobs == null) throw new IllegalStateException("No job scheduler");
            int minutes = ota ? getIntervalMinutes(app) : 0;
            if (enabled == null) throw new IllegalStateException("Ticket status unavailable");
            if (ota ? minutes <= 0 : !enabled) {
                slot.invalidate();
                jobs.cancel(id);
                if (ota) Log.i(TAG, "Auto OTA check disabled (job cancelled)");
                return;
            }
            long delay = override >= 0L ? override : ota ? minutes * 60_000L : BUG_REPLY_INTERVAL_MS;
            long grace = ota ? Math.min(delay, 15L * 60_000L) : 2L * 60_000L;
            JobInfo job = new JobInfo.Builder(id, new ComponentName(app, OtaCheckJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setMinimumLatency(delay)
                    .setOverrideDeadline(delay + grace)
                    .setPersisted(true)
                    .build();
            int res = jobs.schedule(job);
            if (ota) Log.i(TAG, "Scheduled OTA check in " + (delay / 1000L) + "s (interval=" + minutes + "m, res=" + res + ")");
            else Log.i(TAG, "Scheduled bug reply check in " + (delay / 1000L) + "s (res=" + res + ")");
            if (res == JobScheduler.RESULT_SUCCESS) {
                // A same-ID replacement stops the previous instance in JobScheduler.
                slot.invalidate();
                return;
            }
        } catch (RuntimeException failure) {
            Log.e(TAG, "Failed to schedule check " + id + ": " + failure.getClass().getSimpleName());
        }
        if (retry) MAIN.postDelayed(() -> {
            if (slot.revision == revision) request(app, slot, override, false);
        }, 30_000L);
    }

    private static Slot slotFor(int id) {
        return id == JOB_ID ? OTA : id == JOB_ID_BUG_REPLY ? REPLIES : null;
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        Slot slot = slotFor(params.getJobId());
        if (slot == null) return false;
        slot.invalidate();
        Attempt attempt = new Attempt(slot, params);
        slot.active = attempt;
        attempt.worker = new Thread(() -> perform(attempt),
                slot == REPLIES ? "BugReplyCheckWorker" : "OtaCheckWorker");
        attempt.worker.start();
        return true;
    }

    @Override
    public void onNetworkChanged(JobParameters params) {
        Slot slot = slotFor(params.getJobId());
        Attempt attempt = slot == null ? null : slot.active;
        if (attempt != null) attempt.changedNetwork = true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        Slot slot = slotFor(params.getJobId());
        if (slot == null || slot.active == null) return false;
        slot.invalidate();
        return slot != OTA || getIntervalMinutes(this) > 0;
    }

    private void perform(Attempt a) {
        if (!a.current()) return;
        if (a.slot == OTA) {
            try {
                checkOnce(a);
            } catch (Exception failure) {
                if (a.current()) Log.w(TAG, "Background OTA check failed: " + failure.getClass().getSimpleName());
            }
        }
        try {
            if (a.current()) BugReplyManager.checkAndNotifyNewReplies(getApplicationContext(), a::current);
        } catch (Exception failure) {
            if (a.current()) Log.w(TAG, "Background bug reply check failed: " + failure.getClass().getSimpleName());
        } finally {
            if (a.slot == REPLIES && a.current())
                a.hasTickets = hasTickets(getApplicationContext());
            MAIN.post(() -> complete(a));
        }
    }

    private void complete(Attempt a) {
        if (!a.current()) return;
        Slot slot = a.slot;
        slot.active = null;
        Context app = getApplicationContext();
        jobFinished(a.params, false);
        // JobService posts the completion to the main queue. Queue the replacement
        // after it, and abandon it if another request wins the intervening turn.
        MAIN.post(() -> {
            if (slot.revision != a.revision) return;
            if (slot == REPLIES) schedule(app, slot, -1L, true, ++slot.revision, a.hasTickets);
            else request(app, slot, -1L, true);
        });
    }

    private void checkOnce(Attempt a) throws Exception {
        int installedCode = readInstalledVersionCode();
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String configuredUrl = p.getString(KEY_MANIFEST_URL, DEFAULT_MANIFEST_URL);

        if (!a.current() || getIntervalMinutes(this) <= 0) return;
        String json;
        try {
            json = fetchManifestJson(a, configuredUrl);
        } catch (java.io.IOException io) {
            // URLConnection uses the default network. A handover can invalidate
            // one existing socket; retry once only after that specific failure.
            if (!a.current() || !a.changedNetwork) throw io;
            json = fetchManifestJson(a, configuredUrl);
        }
        if (!a.current()) return;
        JSONObject root = new JSONObject(json);
        JSONArray arr = root.optJSONArray("releases");
        JSONObject latest = (arr != null && arr.length() > 0) ? arr.getJSONObject(0) : root;

        int latestCode = latest.optInt("version_code", root.optInt("latest_version_code", 0));
        String latestName = latest.optString("version_name", root.optString("latest_version_name", "v" + latestCode));
        String changelog = UiText.changelog(latest, latestName, "");

        String nowStr = UiText.timestamp();
        MAIN.post(() -> {
            if (!a.current() || getIntervalMinutes(this) <= 0 ||
                    !configuredUrl.equals(p.getString(KEY_MANIFEST_URL, DEFAULT_MANIFEST_URL))) return;
            try {
                int lastNotified = p.getInt(KEY_LAST_NOTIFIED_CODE, 0);
                p.edit().putString(KEY_LAST_CHECK, nowStr).apply();
                Log.i(TAG, "Checked OTA: installed=" + installedCode + " latest=" + latestCode + " lastNotified=" + lastNotified);
                if (latestCode > installedCode && latestCode > lastNotified) {
                    postUpdateNotification(latestName, changelog);
                    p.edit().putInt(KEY_LAST_NOTIFIED_CODE, latestCode).apply();
                }
            } catch (RuntimeException issue) {
                Log.w(TAG, "OTA check result unavailable: " + issue.getClass().getSimpleName());
            }
        });
    }

    private int readInstalledVersionCode() {
        File versionFile = new File(new File(Environment.getExternalStorageDirectory(), "OTA"), "current_version.json");
        if (!versionFile.isFile()) return 0;
        try (FileInputStream fis = new FileInputStream(versionFile)) {
            JSONObject obj = new JSONObject(new String(readAllBytes(fis), StandardCharsets.UTF_8));
            return obj.optInt("version_code", 0);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private String fetchManifestJson(Attempt a, String configuredUrl) throws Exception {
        if (configuredUrl == null || configuredUrl.isEmpty()) throw new java.io.IOException("NOT_CONFIGURED");
        String apiUrl = null;
        if (DEFAULT_MANIFEST_URL.equals(configuredUrl)) {
            apiUrl = GITHUB_API_MANIFEST_URL;
        } else if (TEST_MANIFEST_URL.equals(configuredUrl)) {
            apiUrl = TEST_GITHUB_API_MANIFEST_URL;
        }
        if (apiUrl != null && !apiUrl.isEmpty()) {
            try {
                HttpURLConnection apiConn = openConnection(a, apiUrl, "application/vnd.github.raw+json");
                try (InputStream in = apiConn.getInputStream()) {
                    return new String(readAllBytes(in), StandardCharsets.UTF_8);
                } finally {
                    apiConn.disconnect();
                }
            } catch (Exception ignored) {}
        }
        if (!a.current() || Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
        String sep = configuredUrl.contains("?") ? "&" : "?";
        HttpURLConnection conn = openConnection(a, configuredUrl + sep + "t=" + System.currentTimeMillis(), null);
        try (InputStream in = conn.getInputStream()) {
            return new String(readAllBytes(in), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }

    private HttpURLConnection openConnection(Attempt a, String urlStr, String acceptHeader) throws Exception {
        if (urlStr == null || !(urlStr.startsWith("https://") || urlStr.startsWith("http://"))) throw new java.io.IOException("NOT_CONFIGURED");
        String current = urlStr;
        for (int i = 0; i < 6; i++) {
            if (!a.current() || Thread.currentThread().isInterrupted()) throw new java.io.InterruptedIOException();
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(12000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "TB371FC-OneUI9-OTA/1.6");
            conn.setRequestProperty("Cache-Control", "no-cache");
            if (acceptHeader != null) conn.setRequestProperty("Accept", acceptHeader);
            int code;
            try { code = conn.getResponseCode(); }
            catch (Exception e) { conn.disconnect(); throw e; }
            if (!a.current()) {
                conn.disconnect();
                throw new java.io.InterruptedIOException("Stopped");
            }
            if (code >= 300 && code < 400) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new IllegalStateException("Empty redirect");
                current = loc;
                continue;
            }
            if (code < 200 || code >= 300) {
                conn.disconnect();
                throw new IllegalStateException("HTTP " + code);
            }
            return conn;
        }
        throw new IllegalStateException("Too many redirects");
    }

    private byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    static Intent buildUpdateNotificationIntent(Context context) {
        Intent embeddedUpdate = new Intent(context, UserInitEntryActivity.class)
                .setAction("com.wssyncmldm.SOFTWARE_UPDATE_SETTINGS")
                .putExtra(EXTRA_FROM_SETTINGS, true)
                .putExtra(EXTRA_FROM_OTA_NOTIF, true);
        Intent host = SettingsPaneIntent.forSoftwareUpdatePane(context, embeddedUpdate);
        if (host != null) return host;
        return new Intent(context, UserInitEntryActivity.class)
                .putExtra(EXTRA_FROM_OTA_NOTIF, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    private void postUpdateNotification(String verName, String changelog) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channelId = OtaNotificationChannels.ensure(this, CHANNEL_ID, tr("소프트웨어 업데이트 알림"),
                tr("새 TB371FC One UI 9.0 OTA 업데이트가 등록되면 알려줍니다."));

        PendingIntent pi = PendingIntent.getActivity(
                this, 0, buildUpdateNotificationIntent(this),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String shortText = UiText.format("%1$s 업데이트를 다운로드할 수 있습니다.", verName);
        String longText = (changelog == null || changelog.trim().isEmpty())
                ? shortText
                : (shortText + "\n\n" + changelog.trim());

        Notification notif = new Notification.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(tr("소프트웨어 업데이트 가능"))
                .setContentText(shortText)
                .setStyle(new Notification.BigTextStyle().bigText(longText))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build();
        nm.notify(NOTIF_ID, notif);
        Log.i(TAG, "Posted OTA update notification for " + verName);
    }
}
