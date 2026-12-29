package com.idm.fotaagent.enabler.ui.userinit;

import static com.idm.fotaagent.enabler.ui.userinit.UiText.tr;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Environment;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BugReplyManager {
    private static final String TAG = "TB371FCBugReply";
    private static final String PREFS = "tb371fc_bug_tickets";
    private static final String KEY_TICKETS = "tickets_json";
    private static final String KEY_DEVICE_TOKEN = "device_token";
    private static final String KEY_FCM_TOKEN = "fcm_token";
    private static final int MAX_TICKETS = 40;

    static final String EXTRA_OPEN_BUG_REPLIES = "open_bug_replies";
    static final String EXTRA_OPEN_TICKET_ID = "open_ticket_id";
    public static final String ACTION_BUG_REPLY_PUSH = "com.wssyncmldm.ACTION_BUG_REPLY_PUSH";
    private static final int REPLY_NOTIF_ID = 37192;
    static final String REPLY_CHANNEL_ID = "tb371fc_bug_reply";

    // Bug reply feed locations are omitted from the public source.
    private static final String PRIMARY_REPLIES_URL = "";
    private static final String REPLIES_API_URL = "";
    private static final String REPLIES_RAW_URL = "";
    private static final String KEY_PUSH_CACHE = "fcm_push_replies_cache";

    // Read the validator and the body as one snapshot, even if two polls overlap.
    private static final class RepliesCache {
        final String etag;
        final String body;
        RepliesCache(String etag, String body) { this.etag = etag; this.body = body; }
    }
    private static volatile RepliesCache cachedReplies = new RepliesCache(null, null);

    private static final char[] ID_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toCharArray();
    private static final SecureRandom RNG = new SecureRandom();

    public static final class UserMessage {
        String relayRequestId;
        public String text;
        public String sentAt;
        public boolean withLogs;
        public String imageName;
    }

    public static final class Ticket {
        public String ticketId;
        public String deviceToken;
        public String category;
        public String nickname;
        public String symptom;
        public String sentAt;
        public String installedVersion;
        public boolean withLogs;
        public String imageName;
        public boolean closed;
        public String lastSeenReplyAt;
        public String lastNotifiedReplyAt;
        public List<UserMessage> followUps = new ArrayList<>();
    }

    public static final class DevReplyItem {
        public String reply;
        public String repliedAt;
        public String status;
        public String imageUrl;
        boolean pushOnly;
    }

    public static final class ReplyInfo {
        public String ticketId;
        public String reply;
        public String repliedAt;
        public String status;
        public List<DevReplyItem> history = new ArrayList<>();

        public boolean isClosed() {
            if (status == null) return false;
            String s = status.trim().toLowerCase(Locale.US);
            return s.equals("closed") || s.contains("종료") || s.equals("resolved") || s.equals("done");
        }
    }

    private BugReplyManager() {}

    public static synchronized String getOrCreateDeviceToken(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String tok = p.getString(KEY_DEVICE_TOKEN, null);
        if (tok != null && !tok.isEmpty()) return tok;
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(ID_ALPHABET[RNG.nextInt(ID_ALPHABET.length)]);
        }
        tok = sb.toString();
        p.edit().putString(KEY_DEVICE_TOKEN, tok).apply();
        return tok;
    }

    public static String generateTicketId() {
        String datePart = new SimpleDateFormat("yyMMdd", Locale.US).format(new Date());
        StringBuilder sb = new StringBuilder(11);
        sb.append(datePart).append('-');
        for (int i = 0; i < 4; i++) {
            sb.append(ID_ALPHABET[RNG.nextInt(ID_ALPHABET.length)]);
        }
        return sb.toString();
    }

    public static synchronized void saveFcmToken(Context ctx, String token) {
        if (token == null || token.trim().isEmpty()) return;
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FCM_TOKEN, token.trim())
                .apply();
    }

    public static synchronized String getFcmToken(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_FCM_TOKEN, "");
    }

    public static File getBugImagesDir() {
        File dir = new File(new File(Environment.getExternalStorageDirectory(), "OTA"), "bug_images");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static synchronized void saveTicket(
            Context ctx,
            String ticketId,
            String category,
            String nickname,
            String symptom,
            String sentAt,
            String installedVersion,
            boolean withLogs) {
        saveTicket(ctx, ticketId, category, nickname, symptom, sentAt, installedVersion, withLogs, null);
    }

    public static synchronized void saveTicket(
            Context ctx,
            String ticketId,
            String category,
            String nickname,
            String symptom,
            String sentAt,
            String installedVersion,
            boolean withLogs,
            String imageName) {
        List<Ticket> list = loadTickets(ctx);
        for (Ticket entry : list) if (ticketId.equals(entry.ticketId)) return;
        Ticket t = new Ticket();
        t.ticketId = ticketId;
        t.deviceToken = getOrCreateDeviceToken(ctx);
        t.category = category != null ? category : "일반/기타";
        t.nickname = nickname != null ? nickname : "익명";
        t.symptom = symptom != null ? symptom : "";
        t.sentAt = sentAt != null ? sentAt : "";
        t.installedVersion = installedVersion != null ? installedVersion : "";
        t.withLogs = withLogs;
        t.imageName = imageName != null ? imageName : "";
        t.closed = false;
        t.lastSeenReplyAt = "";
        t.lastNotifiedReplyAt = "";
        list.add(0, t);
        while (list.size() > MAX_TICKETS) {
            list.remove(list.size() - 1);
        }
        persistTickets(ctx, list);
        OtaCheckJobService.scheduleBugReplyCheck(ctx, 5L * 60_000L);
    }

    public static synchronized void appendFollowUp(
            Context ctx,
            String ticketId,
            String text,
            String sentAt,
            boolean withLogs) {
        appendFollowUp(ctx, ticketId, text, sentAt, withLogs, null);
    }

    public static synchronized void appendFollowUp(
            Context ctx,
            String ticketId,
            String text,
            String sentAt,
            boolean withLogs,
            String imageName) {
        appendRelayFollowUp(ctx, ticketId, text, sentAt, withLogs, imageName, null);
    }

    static synchronized void appendRelayFollowUp(Context ctx, String ticketId, String text,
            String sentAt, boolean withLogs, String imageName, String requestId) {
        List<Ticket> list = loadTickets(ctx);
        for (Ticket t : list) {
            if (ticketId.equals(t.ticketId)) {
                if (requestId != null)
                    for (UserMessage item : t.followUps) if (requestId.equals(item.relayRequestId)) return;
                UserMessage m = new UserMessage();
                m.relayRequestId = requestId;
                m.text = text != null ? text : "";
                m.sentAt = sentAt != null ? sentAt : "";
                m.withLogs = withLogs;
                m.imageName = imageName != null ? imageName : "";
                t.followUps.add(m);
                persistTickets(ctx, list);
                OtaCheckJobService.scheduleBugReplyCheck(ctx, 5L * 60_000L);
                return;
            }
        }
    }

    public static synchronized void updateTicketClosed(Context ctx, String ticketId, boolean closed) {
        if (ticketId == null) return;
        List<Ticket> list = loadTickets(ctx);
        boolean changed = false;
        for (Ticket t : list) {
            if (ticketId.equals(t.ticketId)) {
                if (t.closed != closed) {
                    t.closed = closed;
                    changed = true;
                }
                break;
            }
        }
        if (changed) persistTickets(ctx, list);
    }

    public static synchronized List<Ticket> loadTickets(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = p.getString(KEY_TICKETS, null);
        boolean restoredFromBackup = false;
        if (raw == null || raw.isEmpty()) {
            raw = readBackupFile();
            if (raw != null && !raw.isEmpty()) {
                restoredFromBackup = true;
                // Restore original device_token from backup BEFORE creating a new random token!
                String existingTok = p.getString(KEY_DEVICE_TOKEN, null);
                if (existingTok == null || existingTok.isEmpty()) {
                    try {
                        JSONArray bArr = new JSONArray(raw);
                        for (int i = 0; i < bArr.length(); i++) {
                            JSONObject bo = bArr.optJSONObject(i);
                            if (bo == null) continue;
                            String bTok = bo.optString("device_token", "");
                            if (!bTok.isEmpty()) {
                                p.edit().putString(KEY_DEVICE_TOKEN, bTok).apply();
                                break;
                            }
                        }
                    } catch (Throwable ignored) {}
                }
                p.edit().putString(KEY_TICKETS, raw).apply();
            }
        }
        String myToken = getOrCreateDeviceToken(ctx);
        List<Ticket> out = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("ticket_id", "");
                if (id.isEmpty()) continue;
                String tok = o.optString("device_token", "");
                // Only filter mismatched tokens when not restoring from this device's own backup
                if (!restoredFromBackup && !tok.isEmpty() && !tok.equals(myToken)) continue;
                Ticket t = new Ticket();
                t.ticketId = id;
                t.deviceToken = tok.isEmpty() ? myToken : tok;
                t.category = o.optString("category", "일반/기타");
                t.nickname = o.optString("nickname", "익명");
                t.symptom = o.optString("symptom", "");
                t.sentAt = o.optString("sent_at", "");
                t.installedVersion = o.optString("installed_version", "");
                t.withLogs = o.optBoolean("with_logs", true);
                t.imageName = o.optString("image_name", "");
                t.closed = o.optBoolean("closed", false);
                t.lastSeenReplyAt = o.optString("last_seen_reply_at", "");
                t.lastNotifiedReplyAt = o.optString("last_notified_reply_at", "");
                JSONArray fArr = o.optJSONArray("follow_ups");
                if (fArr != null) {
                    for (int j = 0; j < fArr.length(); j++) {
                        JSONObject fo = fArr.optJSONObject(j);
                        if (fo == null) continue;
                        UserMessage m = new UserMessage();
                        m.text = fo.optString("text", "");
                        m.sentAt = fo.optString("sent_at", "");
                        m.withLogs = fo.optBoolean("with_logs", false);
                        m.imageName = fo.optString("image_name", "");
                        m.relayRequestId = fo.optString("relay_request_id", "");
                        if (!m.text.isEmpty() || !m.imageName.isEmpty() || m.withLogs) t.followUps.add(m);
                    }
                }
                out.add(t);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Failed to parse local tickets: " + t.getMessage());
        }
        return out;
    }

    public static synchronized Ticket findTicket(Context ctx, String ticketId) {
        if (ticketId == null) return null;
        for (Ticket t : loadTickets(ctx)) {
            if (ticketId.equals(t.ticketId)) return t;
        }
        return null;
    }

    public static synchronized void markTicketReplySeen(Context ctx, String ticketId, ReplyInfo r) {
        if (ticketId == null || r == null || r.repliedAt == null || r.repliedAt.isEmpty()) return;
        List<Ticket> list = loadTickets(ctx);
        boolean changed = false;
        for (Ticket t : list) {
            if (ticketId.equals(t.ticketId)) {
                if (r.repliedAt.compareTo(t.lastSeenReplyAt) > 0) {
                    t.lastSeenReplyAt = r.repliedAt;
                    changed = true;
                }
                if (r.repliedAt.compareTo(t.lastNotifiedReplyAt) > 0) {
                    t.lastNotifiedReplyAt = r.repliedAt;
                    changed = true;
                }
                break;
            }
        }
        if (changed) persistTickets(ctx, list);
    }

    private static void persistTickets(Context ctx, List<Ticket> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Ticket t : list) {
                JSONObject o = new JSONObject();
                o.put("ticket_id", t.ticketId);
                o.put("device_token", t.deviceToken != null ? t.deviceToken : getOrCreateDeviceToken(ctx));
                o.put("category", t.category);
                o.put("nickname", t.nickname);
                o.put("symptom", t.symptom);
                o.put("sent_at", t.sentAt);
                o.put("installed_version", t.installedVersion);
                o.put("with_logs", t.withLogs);
                o.put("image_name", t.imageName != null ? t.imageName : "");
                o.put("closed", t.closed);
                o.put("last_seen_reply_at", t.lastSeenReplyAt != null ? t.lastSeenReplyAt : "");
                o.put("last_notified_reply_at", t.lastNotifiedReplyAt != null ? t.lastNotifiedReplyAt : "");
                JSONArray fArr = new JSONArray();
                for (UserMessage m : t.followUps) {
                    JSONObject fo = new JSONObject();
                    fo.put("text", m.text);
                    fo.put("sent_at", m.sentAt);
                    fo.put("with_logs", m.withLogs);
                    fo.put("image_name", m.imageName != null ? m.imageName : "");
                    if (m.relayRequestId != null) fo.put("relay_request_id", m.relayRequestId);
                    fArr.put(fo);
                }
                o.put("follow_ups", fArr);
                arr.put(o);
            }
            String json = arr.toString();
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_TICKETS, json)
                    .apply();
            writeBackupFile(json);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to persist tickets: " + t.getMessage());
        }
    }

    private static File getBackupFile() {
        return new File(new File(Environment.getExternalStorageDirectory(), "OTA"), "my_bug_tickets.json");
    }

    private static String readBackupFile() {
        File f = getBackupFile();
        if (!f.isFile()) return null;
        try (FileInputStream fis = new FileInputStream(f)) {
            return new String(readAllBytes(fis), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void writeBackupFile(String json) {
        try {
            File f = getBackupFile();
            File dir = f.getParentFile();
            if (dir != null && !dir.exists()) dir.mkdirs();
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(json.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {}
    }

    public static Map<String, ReplyInfo> fetchReplies() throws Exception {
        return fetchReplies(() -> true);
    }

    private static Map<String, ReplyInfo> fetchReplies(java.util.function.BooleanSupplier current) throws Exception {
        Map<String, ReplyInfo> map = new HashMap<>();
        String body = fetchRepliesJson(current);
        if (!current.getAsBoolean()) return map;
        if (body == null || body.trim().isEmpty()) return map;
        JSONObject root = new JSONObject(body);
        JSONObject repliesObj = root.optJSONObject("replies");
        if (repliesObj == null) return map;
        Iterator<String> it = repliesObj.keys();
        while (it.hasNext()) {
            String key = it.next();
            JSONObject item = repliesObj.optJSONObject(key);
            if (item == null) continue;
            ReplyInfo r = new ReplyInfo();
            r.ticketId = key;
            r.reply = item.optString("reply", "");
            r.repliedAt = item.optString("replied_at", "");
            r.status = item.optString("status", "답변 완료");
            JSONArray hArr = item.optJSONArray("history");
            if (hArr != null && hArr.length() > 0) {
                for (int i = 0; i < hArr.length(); i++) {
                    JSONObject ho = hArr.optJSONObject(i);
                    if (ho == null) continue;
                    DevReplyItem di = new DevReplyItem();
                    di.reply = ho.optString("reply", "");
                    di.repliedAt = ho.optString("replied_at", "");
                    di.status = ho.optString("status", "답변 완료");
                    di.imageUrl = ho.optString("image_url", "");
                    if (!di.reply.isEmpty() || !di.imageUrl.isEmpty()) r.history.add(di);
                }
            }
            if (r.history.isEmpty() && !r.reply.isEmpty()) {
                DevReplyItem di = new DevReplyItem();
                di.reply = r.reply;
                di.repliedAt = r.repliedAt;
                di.status = r.status;
                di.imageUrl = item.optString("image_url", "");
                r.history.add(di);
            }
            if (!r.history.isEmpty() || r.isClosed()) {
                if (!r.history.isEmpty()) {
                    DevReplyItem latest = r.history.get(r.history.size() - 1);
                    if (r.reply.isEmpty()) r.reply = latest.reply;
                    if (r.repliedAt.isEmpty()) r.repliedAt = latest.repliedAt;
                }
                map.put(key, r);
            }
        }
        return map;
    }

    public static boolean isUnread(Ticket t, ReplyInfo r) {
        if (t == null || r == null || r.repliedAt == null || r.repliedAt.isEmpty()) return false;
        return !r.repliedAt.equals(t.lastSeenReplyAt);
    }

    public static int countUnreadReplies(List<Ticket> tickets, Map<String, ReplyInfo> replies) {
        if (tickets == null || replies == null) return 0;
        int cnt = 0;
        for (Ticket t : tickets) {
            if (isUnread(t, replies.get(t.ticketId))) cnt++;
        }
        return cnt;
    }

    public static void checkAndNotifyNewReplies(Context ctx) {
        checkAndNotifyNewReplies(ctx, () -> true);
    }

    static void checkAndNotifyNewReplies(Context ctx, java.util.function.BooleanSupplier current) {
        // Polling can outlive the JobService start, even when its thread was interrupted.
        if (!current.getAsBoolean() || loadTickets(ctx).isEmpty() || !current.getAsBoolean()) return;
        try {
            Map<String, ReplyInfo> replies = fetchReplies(current);
            if (replies.isEmpty() || !current.getAsBoolean()) return;
            notifyNewReplies(ctx, replies, current);
        } catch (Exception t) {
            if (current.getAsBoolean())
                Log.w(TAG, "Background bug reply check failed: " + t.getClass().getSimpleName());
        }
    }

    private static synchronized void notifyNewReplies(Context ctx, Map<String, ReplyInfo> replies,
                                                       java.util.function.BooleanSupplier current) {
        // Recheck under the ticket lock just before committing the fetched result.
        if (!current.getAsBoolean()) return;
        List<Ticket> tickets = loadTickets(ctx);
        if (!current.getAsBoolean()) return;
        Ticket newestTicket = null;
        ReplyInfo newestReply = null;
        int newCount = 0;
        boolean changed = false;
        for (Ticket t : tickets) {
            ReplyInfo r = replies.get(t.ticketId);
            if (r == null) continue;
            String stamp = (r.repliedAt != null && !r.repliedAt.isEmpty()) ? r.repliedAt : "1";
            if (stamp.compareTo(t.lastNotifiedReplyAt) > 0) {
                t.lastNotifiedReplyAt = stamp;
                DevReplyItem latest = r.history.isEmpty() ? null : r.history.get(r.history.size()-1);
                if (latest != null && stamp.equals(latest.repliedAt) && latest.imageUrl != null && !latest.imageUrl.isEmpty() && !r.isClosed()) {
                    setLastPolledPhoto(ctx, t.ticketId, latest);
                }
                changed = true;
                newCount++;
                if (newestTicket == null) {
                    newestTicket = t;
                    newestReply = r;
                }
            }
        }
        if (changed) {
            persistTickets(ctx, tickets);
        }
        if (newCount > 0 && newestTicket != null && newestReply != null) {
            postReplyNotification(ctx, newestTicket, newestReply, newCount);
        }
    }

    private static synchronized boolean recordPushNotification(Context ctx, String ticketId, String repliedAt, String body, String imageUrl, boolean closed) {
        if (ticketId == null || ticketId.isEmpty() || repliedAt == null || repliedAt.trim().isEmpty()) return true;
        String stamp = repliedAt.trim();
        List<Ticket> tickets = loadTickets(ctx);
        for (Ticket ticket : tickets) {
            if (!ticketId.equals(ticket.ticketId)) continue;
            if (stamp.compareTo(ticket.lastNotifiedReplyAt) <= 0) return false;
            boolean alreadyShown = !closed && matchesLastPolledPhoto(ctx, ticketId, body, imageUrl, stamp);
            ticket.lastNotifiedReplyAt = stamp;
            persistTickets(ctx, tickets);
            return !alreadyShown;
        }
        return false;
    }

    private static PendingIntent replyNotificationClick(Context ctx, int requestCode, String ticketId) {
        Intent target = new Intent(ctx, BugReportActivity.class);
        boolean hasTicket = ticketId != null && !ticketId.isEmpty();
        if (hasTicket) target.putExtra(EXTRA_OPEN_TICKET_ID, ticketId);

        Intent embedded = new Intent(target).setClassName(ctx,
                BugReportActivity.class.getName() + "SettingsEntry");
        Intent launch = SettingsPaneIntent.forSoftwareUpdatePane(ctx, embedded);
        if (launch == null) {
            launch = target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        // Extras alone do not distinguish PendingIntents. Keep each alert bound to its own ticket.
        launch.setIdentifier(hasTicket ? "bug-reply:ticket:" + ticketId : "bug-reply:list");
        return PendingIntent.getActivity(ctx, requestCode, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void postReplyNotification(Context ctx, Ticket ticket, ReplyInfo reply, int newCount) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channelId = OtaNotificationChannels.ensure(ctx, REPLY_CHANNEL_ID, tr("버그 리포트 답변"),
                tr("이 기기에서 제출한 버그 리포트에 개발자 답변이 등록되면 알림을 표시합니다."));

        PendingIntent pi = replyNotificationClick(ctx, 37192, newCount == 1 ? ticket.ticketId : null);

        String title = (newCount > 1)
                ? UiText.format("버그 리포트 답변 %1$d건 도착", newCount)
                : (reply.isClosed()
                    ? UiText.format("문의가 종료되었습니다 (#%1$s)", ticket.ticketId)
                    : UiText.format("버그 리포트 답변 도착 (#%1$s)", ticket.ticketId));
        String bodyText = (reply.reply != null && !reply.reply.isEmpty())
                ? reply.reply
                : (reply.isClosed() ? tr("개발자가 이 문의를 종료(해결 완료) 처리했습니다.") : tr("새 메시지가 도착했습니다."));
        String preview = bodyText.length() > 160 ? (bodyText.substring(0, 160) + "…") : bodyText;

        Notification n = new Notification.Builder(ctx, channelId)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(title)
                .setContentText(preview)
                .setStyle(new Notification.BigTextStyle().bigText(
                        "[" + tr(ticket.category) + "] #" + ticket.ticketId + "\n" + bodyText))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(REPLY_NOTIF_ID, n);
            Log.i(TAG, "Posted device-scoped bug reply notification for #" + ticket.ticketId);
        } catch (SecurityException se) {
            Log.w(TAG, "POST_NOTIFICATIONS denied for bug reply: " + se.getMessage());
        }
    }

    public static void onFcmPushReceived(Context ctx, String ticketId, String title, String body, boolean closed) {
        onFcmPushReceived(ctx, ticketId, title, body, closed, "", "");
    }

    public static void onFcmPushReceived(Context ctx, String ticketId, String title, String body, boolean closed, String imageUrl, String repliedAt) {
        if (ticketId != null && !ticketId.isEmpty()) {
            if (closed) {
                updateTicketClosed(ctx, ticketId, true);
            }
            if (!closed && ((body != null && !body.trim().isEmpty()) || (imageUrl != null && !imageUrl.trim().isEmpty()))) {
                savePushReplyToCache(ctx, ticketId, body != null ? body.trim() : "", imageUrl != null ? imageUrl.trim() : "", repliedAt);
            }
        }
        boolean shouldNotify = recordPushNotification(ctx, ticketId, repliedAt, body, imageUrl, closed);
        // Notify active chat UI immediately
        Intent bc = new Intent(ACTION_BUG_REPLY_PUSH);
        bc.setPackage(ctx.getPackageName());
        if (ticketId != null) bc.putExtra(EXTRA_OPEN_TICKET_ID, ticketId);
        ctx.sendBroadcast(bc);

        if (!shouldNotify) return;
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String channelId = OtaNotificationChannels.ensure(ctx, REPLY_CHANNEL_ID, tr("버그 리포트 답변"),
                tr("이 기기에서 제출한 버그 리포트에 개발자 답변이 등록되면 즉시 알림을 표시합니다."));

        PendingIntent pi = replyNotificationClick(ctx, 37193, ticketId);

        String safeTitle = closed ? UiText.format("문의 종료 (#%1$s)", ticketId)
                : UiText.format("개발자 답변 도착 (#%1$s)", ticketId);
        String safeBody = closed ? tr("개발자가 이 문의를 종료 처리했습니다.")
                : ((body != null && !body.isEmpty()) ? body : tr("채팅창에서 새 답변을 확인하세요."));

        Notification n = new Notification.Builder(ctx, channelId)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setStyle(new Notification.BigTextStyle().bigText(safeBody))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(REPLY_NOTIF_ID + (ticketId != null ? Math.abs(ticketId.hashCode()) % 100 : 1), n);
        } catch (SecurityException se) {
            Log.w(TAG, "POST_NOTIFICATIONS denied on FCM push: " + se.getMessage());
        }
    }

    private static final java.time.format.DateTimeFormatter STAMP_FORMAT =
            java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
                    .withResolverStyle(java.time.format.ResolverStyle.STRICT);
    // Bot records the canonical timestamp before a GitHub PUT (20s hard timeout)
    // and generates its FCM timestamp after that operation. Both clocks are KST.
    private static final long MAX_PHOTO_DELAY_SECONDS = 22L;
    private static final String IMAGE_NOTICE = "사진이 첨부되었습니다.";
    static String attachmentKey(String url) {
        if (url == null || url.isEmpty()) return "";
        try {
            java.net.URI u = new java.net.URI(url);
            String host = u.getHost(), path = u.getRawPath();
            if ("https".equalsIgnoreCase(u.getScheme()) && u.getUserInfo() == null && u.getPort() == -1
                    && ("cdn.discordapp.com".equalsIgnoreCase(host) || "media.discordapp.net".equalsIgnoreCase(host))
                    && path != null) {
                String[] bits = path.split("/",5);
                if (bits.length == 5 && "attachments".equals(bits[1]) && bits[2].matches("[0-9]{1,20}")
                        && bits[3].matches("[0-9]{1,20}"))
                    return "discord:" + bits[2] + "/" + bits[3];
            }
        } catch (Exception ignored) {}
        return "url:" + url;
    }
    static boolean sameAttachment(String a, String b) {
        return attachmentKey(a).equals(attachmentKey(b));
    }
    static long delaySeconds(String canon, String push) {
        if (canon == null || push == null || canon.isEmpty() || push.isEmpty()) return -1;
        try {
            return java.time.Duration.between(java.time.LocalDateTime.parse(canon, STAMP_FORMAT),
                    java.time.LocalDateTime.parse(push, STAMP_FORMAT)).getSeconds();
        } catch (RuntimeException ignored) { return -1; }
    }
    // Python's [:1500] counts Unicode code points rather than UTF-16 units.
    static String pushCaption(String s) {
        if (s == null) return "";
        int n = s.codePointCount(0,s.length());
        return n > 1500 ? s.substring(0,s.offsetByCodePoints(0,1500)) : s;
    }
    static int bestCanonical(List<DevReplyItem> history, boolean[] used, String txt, String img, String ts) {
        int match = -1;
        long nearest = Long.MAX_VALUE;
        for (int i = 0; i < used.length; ++i) {
            if (used[i]) continue;
            DevReplyItem h = history.get(i);
            if (!sameAttachment(img, h.imageUrl)) continue;
            boolean image = img != null && !img.isEmpty();
            String canonicalText = h.reply == null ? "" : h.reply;
            boolean sameText = txt.equals(canonicalText) || txt.equals(pushCaption(canonicalText))
                    || (image && IMAGE_NOTICE.equals(txt) && (canonicalText.isEmpty() || "(사진 첨부)".equals(canonicalText)));
            if (!sameText) continue;
            long delta = delaySeconds(h.repliedAt, ts);
            if (delta < 0 || delta > (image ? MAX_PHOTO_DELAY_SECONDS : 2L) || delta >= nearest) continue;
            nearest = delta; match = i;
        }
        return match;
    }
    // Store fingerprints, not an extra copy of signed URLs or developer messages.
    private static String fingerprint(String s) {
        try {
            byte[] b = java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP);
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static void setLastPolledPhoto(Context ctx, String tid, DevReplyItem item) {
        String caption = item.reply == null || item.reply.isEmpty() ? IMAGE_NOTICE : pushCaption(item.reply);
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("last_polled_photo:" + tid,
                item.repliedAt + "|" + fingerprint(attachmentKey(item.imageUrl)) + "|" + fingerprint(caption)).apply();
    }
    private static boolean matchesLastPolledPhoto(Context ctx, String tid, String body, String img, String stamp) {
        if (img == null || img.isEmpty() || body == null) return false;
        String key = "last_polled_photo:" + tid;
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = prefs.getString(key, "");
        String[] p = raw.split("[|]",3);
        if (p.length != 3 || !p[1].equals(fingerprint(attachmentKey(img))) || !p[2].equals(fingerprint(body))) return false;
        long delta = delaySeconds(p[0], stamp);
        if (delta < 0 || delta > MAX_PHOTO_DELAY_SECONDS) return false;
        prefs.edit().remove(key).apply();
        return true;
    }

    private static synchronized void savePushReplyToCache(Context ctx, String ticketId, String replyText, String imageUrl, String repliedAt) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            String raw = sp.getString(KEY_PUSH_CACHE, "{}");
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray(ticketId);
            if (arr == null) arr = new JSONArray();
            String ts = (repliedAt != null && !repliedAt.trim().isEmpty())
                    ? repliedAt.trim()
                    : new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && replyText.equals(o.optString("reply", "")) && sameAttachment(imageUrl, o.optString("image_url", "")) && ts.equals(o.optString("replied_at", ""))) {
                    return;
                }
            }
            JSONObject item = new JSONObject();
            item.put("reply", replyText);
            item.put("replied_at", ts);
            item.put("image_url", imageUrl);
            item.put("status", "답변 완료");
            arr.put(item);
            if (arr.length() > 20) {
                JSONArray trimmed = new JSONArray();
                for (int i = arr.length() - 20; i < arr.length(); i++) trimmed.put(arr.get(i));
                arr = trimmed;
            }
            root.put(ticketId, arr);
            sp.edit().putString(KEY_PUSH_CACHE, root.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static void mergePushCache(Context ctx, Map<String, ReplyInfo> map) {
        if (ctx == null || map == null) return;
        try {
            String raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PUSH_CACHE, "{}");
            JSONObject root = new JSONObject(raw);
            Iterator<String> it = root.keys();
            while (it.hasNext()) {
                String tid = it.next();
                JSONArray arr = root.optJSONArray(tid);
                if (arr == null || arr.length() == 0) continue;
                ReplyInfo r = map.get(tid);
                if (r == null) {
                    r = new ReplyInfo();
                    r.ticketId = tid;
                    r.status = "답변 완료";
                    map.put(tid, r);
                }
                // Each refresh reprojects the cache. Never use yesterday's push-only
                // projections as authoritative records, or lose two genuine replies.
                for (int k = r.history.size() - 1; k >= 0; --k)
                    if (r.history.get(k).pushOnly) r.history.remove(k);
                int canonicalCount = r.history.size();
                boolean[] used = new boolean[canonicalCount];
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String txt = o.optString("reply", "");
                    String img = o.optString("image_url", "");
                    String ts = o.optString("replied_at", "");
                    int match = bestCanonical(r.history, used, txt, img, ts);
                    if (match >= 0) { used[match] = true; continue; }
                    if (!txt.isEmpty() || !img.isEmpty()) {
                        DevReplyItem di = new DevReplyItem();
                        di.pushOnly = true;
                        di.reply = txt;
                        di.imageUrl = img;
                        di.repliedAt = ts;
                        di.status = o.optString("status", "답변 완료");
                        r.history.add(di);
                        if (r.repliedAt == null || ts.compareTo(r.repliedAt) > 0) {
                            r.reply = txt.isEmpty() ? tr("(사진 첨부)") : txt;
                            r.repliedAt = ts;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static String fetchRepliesJson(java.util.function.BooleanSupplier current) throws Exception {
        if (PRIMARY_REPLIES_URL.isEmpty() && REPLIES_API_URL.isEmpty() && REPLIES_RAW_URL.isEmpty())
            throw new java.io.IOException("NOT_CONFIGURED");
        try {
            HttpURLConnection directConn = openConnection(current, PRIMARY_REPLIES_URL + "?t=" + System.currentTimeMillis(), null, null, 3500, 4500);
            try {
                int code = directConn.getResponseCode();
                if (code >= 200 && code < 300) {
                    try (InputStream in = directConn.getInputStream()) {
                        String body = new String(readAllBytes(in), StandardCharsets.UTF_8);
                        if (!body.trim().isEmpty()) return body;
                    }
                }
            } finally {
                directConn.disconnect();
            }
        } catch (Exception ignored) {}

        try {
            RepliesCache snapshot = cachedReplies;
            String etag = snapshot.etag;
            String cached = snapshot.body;
            HttpURLConnection apiConn = openConnection(current, REPLIES_API_URL, "application/vnd.github.raw+json", etag, 8000, 10000);
            try {
                int code = apiConn.getResponseCode();
                if (code == 304 && cached != null) {
                    return cached;
                }
                if (code == 404) return null;
                if (code >= 200 && code < 300) {
                    String newEtag = apiConn.getHeaderField("ETag");
                    try (InputStream in = apiConn.getInputStream()) {
                        String body = new String(readAllBytes(in), StandardCharsets.UTF_8);
                        synchronized (RepliesCache.class) {
                            if (current.getAsBoolean() && cachedReplies == snapshot) {
                                cachedReplies = new RepliesCache(newEtag, body);
                            }
                        }
                        return body;
                    }
                }
            } finally {
                apiConn.disconnect();
            }
        } catch (Exception ignored) {}

        HttpURLConnection conn = openConnection(current, REPLIES_RAW_URL + "?t=" + System.currentTimeMillis(), null, null, 8000, 10000);
        try {
            int code = conn.getResponseCode();
            if (code == 404) return null;
            if (code >= 200 && code < 300) {
                try (InputStream in = conn.getInputStream()) {
                    return new String(readAllBytes(in), StandardCharsets.UTF_8);
                }
            }
            throw new IllegalStateException("HTTP " + code);
        } finally {
            conn.disconnect();
        }
    }

    private static HttpURLConnection openConnection(java.util.function.BooleanSupplier active, String urlStr, String acceptHeader, String ifNoneMatch, int connectTimeoutMs, int readTimeoutMs) throws Exception {
        if (urlStr == null || !urlStr.startsWith("https://")) throw new java.io.IOException("NOT_CONFIGURED");
        String current = urlStr;
        for (int i = 0; i < 5; i++) {
            if (!active.getAsBoolean()) throw new java.io.InterruptedIOException("Stopped");
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "TB371FC-OneUI9-OTA/1.15");
            conn.setRequestProperty("Cache-Control", "no-cache");
            if (acceptHeader != null) conn.setRequestProperty("Accept", acceptHeader);
            if (ifNoneMatch != null && !ifNoneMatch.isEmpty()) {
                conn.setRequestProperty("If-None-Match", ifNoneMatch);
            }
            int code;
            try { code = conn.getResponseCode(); }
            catch (Exception e) { conn.disconnect(); throw e; }
            if (!active.getAsBoolean()) {
                conn.disconnect();
                throw new java.io.InterruptedIOException("Stopped");
            }
            if (code >= 300 && code < 400 && code != 304) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null) throw new IllegalStateException("Redirect without Location");
                current = loc;
                continue;
            }
            return conn;
        }
        throw new IllegalStateException("Too many redirects");
    }

    private static byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
        return bos.toByteArray();
    }
}
