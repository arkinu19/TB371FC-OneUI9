package com.idm.fotaagent.enabler.ui.userinit;

import static com.idm.fotaagent.enabler.ui.userinit.UiText.tr;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.util.Log;


import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class BugReportUploader {
    private static final String TAG = "TB371FCBugReport";
    private static final long MAX_RELAY_ZIP_BYTES = 8L * 1024L * 1024L;
    private static final Pattern LOG_ENTRY = Pattern.compile(
            "^(?:\\d{4}-)?\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}:\\d{2}\\.\\d+\\s+(?:\\S+\\s+)?\\d+\\s+\\d+\\s+[VDIWEFAS]\\s+[^:]+:");

    public interface Callback {
        void onProgress(String message);
        default void onPartial(String details) { onProgress(details); }
        void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded);
        void onError(String error, File savedZip);
        default void onExistingTicket403(String error,File savedZip){onError(error,savedZip);}
    }

    private BugReportUploader() {}

    public static void collectAndUpload(
            Context ctx,
            String category,
            String nickname,
            String symptom,
            String installedVersion,
            boolean includeLogs,
            Callback cb) {
        collectAndUpload(ctx, category, nickname, symptom, installedVersion, includeLogs, null, cb);
    }

    public static void collectAndUpload(
            Context ctx,
            String category,
            String nickname,
            String symptom,
            String installedVersion,
            boolean includeLogs,
            Uri imageUri,
            Callback cb) {
        collectAndUpload(ctx, category, nickname, symptom, installedVersion, includeLogs, imageUri, null, null, cb);
    }

    public static void collectAndUpload(
            Context ctx,
            String category,
            String nickname,
            String symptom,
            String installedVersion,
            boolean includeLogs,
            Uri imageUri,
            String penDiagnostic,
            String remotePenDiagnostic,
            Callback cb) {
        collectAndUpload(ctx, category, nickname, symptom, installedVersion, includeLogs, imageUri, penDiagnostic, remotePenDiagnostic, null, false, cb);
    }

    static void collectAndUpload(
            Context ctx,
            String category,
            String nickname,
            String symptom,
            String ignoredVersion,
            boolean includeLogs,
            Uri imageUri,
            String penDiagnostic,
            String remotePenDiagnostic,
            LocalDiagnosticChatZip.Attachment diagnostic,
            boolean previousBoot,
            Callback cb) {
        new Thread(() -> {
            File savedZip = null;
            File savedImage = null;
            File bundled = null;
            File chatZip = null;
            BugReportRelay.Pending pending = null;
            boolean standardLogs = LocalDiagnosticChatZip.useStandardLogs(includeLogs,diagnostic);
            boolean remote = diagnostic==null && RemotePenReport.valid(remotePenDiagnostic);
            boolean penOnly = remote && !standardLogs;
            try {
                String installedVersion=OtaLocalVersion.read().wire();
                String kernelSummary = BugReportMeta.readKernelSummary();
                String userId = BugReportMeta.getOrCreateUserId(ctx);
                URL endpoint = BugReportRelay.endpoint(ctx);
                String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                String humanTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(new Date());
                String cleanNick = (nickname == null || nickname.trim().isEmpty()) ? "익명" : nickname.trim();
                String cleanCat = (category == null || category.trim().isEmpty()) ? "일반/기타" : category.trim();
                String cleanSymptom = (symptom == null) ? "" : symptom.trim();
                byte[] bootReport=previousBoot && diagnostic==null ? BootReport.read() : null;
                if(previousBoot && bootReport==null && !standardLogs && !penOnly && diagnostic==null
                        && imageUri==null && cleanSymptom.isEmpty()) throw new DiagCollectFailure(bootReportUnavailable());
                pending = diagnostic==null ? beginWithBootReport(ctx, bootReport, "new", "", cleanCat, cleanNick, cleanSymptom, installedVersion,
                        Boolean.toString(includeLogs), String.valueOf(imageUri), penDiagnostic, remotePenDiagnostic)
                      : BugReportRelay.begin(ctx, "new", "", cleanCat, cleanNick, cleanSymptom, installedVersion,
                        Boolean.toString(false), String.valueOf(imageUri), null, null, "typed-diagnostic-v2", diagnostic.digest);
                String ticketId = pending.ticket;
                boolean rootReady = false;

                if (imageUri != null) {
                    cb.onProgress(tr("첨부 이미지를 최적화하는 중…"));
                    savedImage = saveResizedImage(ctx, imageUri, ticketId + "_" + ts + ".jpg");
                }

                if (standardLogs) {
                    boolean[] rootHolder = new boolean[2];
                    savedZip = collectLogsIntoZip(ctx, ticketId, ts, humanTime, cleanNick, cleanCat, cleanSymptom, installedVersion, kernelSummary, userId, penDiagnostic, remote?remotePenDiagnostic:null, bootReport, cb, rootHolder);
                    rootReady = rootHolder[0];
                    if (!rootHolder[1]) throw new DiagCollectFailure(ReportWords.tr("logcat에 유효한 기록이 없습니다. 수집 상태와 남은 자료를 다운로드 폴더의 ZIP에 저장했습니다."));
                } else if (penOnly || bootReport!=null) {
                    try {
                        savedZip=writeFocusedZip(ctx,penOnly?remotePenDiagnostic:null,bootReport);
                    } catch(IOException optionalFailure) {
                        if(bootReport==null)throw optionalFailure;
                        bootReport=null;
                        if(penOnly)savedZip=writeFocusedZip(ctx,remotePenDiagnostic,null);
                        else if(imageUri==null && cleanSymptom.isEmpty())throw new DiagCollectFailure(bootReportUnavailable());
                    }
                }
                if(previousBoot && bootReport==null)cb.onPartial(bootReportUnavailable());

                cb.onProgress(savedZip != null
                        ? String.format(Locale.US, ReportWords.tr("로그와 함께 전송 중… (%.1f KB)"), savedZip.length() / 1024.0)
                        : (savedImage != null ? tr("사진과 문의 내용을 전송 중…") : tr("문의 전송 중…")));

                if (standardLogs) checkRelayZipSize(savedZip);
                if(diagnostic!=null) bundled=LocalDiagnosticChatZip.compose(ctx.getCacheDir(),diagnostic,savedZip);
                File logs = bundled != null ? bundled : savedZip;
                boolean fullText = ChatMessage.needsFile(cleanSymptom, null);
                if (fullText) {
                    chatZip = ChatFileBundle.create(ctx, cleanSymptom, logs);
                }
                List<File> attachments = new ArrayList<>(2);
                if (savedImage != null) attachments.add(savedImage);
                if (chatZip != null) attachments.add(chatZip);
                else if (logs != null) attachments.add(logs);

                BugReportRelay.upload(endpoint, pending, cleanCat, cleanNick,
                        installedVersion + " (" + Build.DISPLAY + ")", ChatMessage.preview(cleanSymptom, null), BugReplyManager.getFcmToken(ctx),
                        kernelSummary, userId, attachments);
                BugReplyManager.saveTicket(ctx, ticketId, cleanCat, cleanNick, cleanSymptom, humanTime, installedVersion,
                        savedZip!=null||diagnostic!=null, savedImage != null ? savedImage.getName() : "");
                pending.finish();
                cb.onSuccess(ticketId, savedZip, rootReady);
            } catch (Throwable t) {
                if (t instanceof InterruptedException) Thread.currentThread().interrupt();
                Log.w(TAG, "Bug report relay failed: " + t.getClass().getSimpleName());
                String error = t instanceof DiagCollectFailure
                        ? t.getMessage() : ReportWords.tr("문의 전송에 실패했습니다.");
                if (t instanceof RelayTransport.Status) error += " (HTTP " + ((RelayTransport.Status)t).code + ")";
                if (t instanceof ChatFileBundle.Limit) error = QaLocale.text(ctx.getResources().getConfiguration().getLocales().get(0),
                        "메시지와 로그 ZIP이 8 MiB를 초과합니다. 나누어 보내 주세요.",
                        "The message and logs ZIP exceeds 8 MiB. Send them separately.",
                        "メッセージとログのZIPが8 MiBを超えています。分けて送信してください。",
                        "消息和日志压缩包超过8 MiB，请分开发送。","訊息與記錄壓縮檔超過8 MiB，請分開傳送。",
                        "Tin nhắn và nhật ký nén vượt 8 MiB. Hãy gửi riêng.","Архив сообщения и журналов больше 8 МиБ. Отправьте их отдельно.");
                if(t instanceof LocalDiagnosticChatZip.Limit) error=LocalDiagnosticActivity.text(ctx,"두 로그의 합계가 너무 큽니다. 기존 로그 또는 진단 중 하나를 빼고 다시 보내 주세요.","Combined logs exceed the size limit. Remove either log attachment and try again.");
                cb.onError(error, savedZip);
            } finally {
                if (pending != null) pending.close();
                if(!standardLogs && savedZip!=null)savedZip.delete();
                if(chatZip!=null)chatZip.delete();
                if(bundled!=null)bundled.delete();
            }
        }, "BugReportUploader").start();
    }

    public static void sendFollowUp(
            Context ctx,
            BugReplyManager.Ticket ticket,
            String followUpText,
            String installedVersion,
            boolean includeLogs,
            Callback cb) {
        sendFollowUp(ctx, ticket, followUpText, installedVersion, includeLogs, null, cb);
    }

    public static void sendFollowUp(
            Context ctx,
            BugReplyManager.Ticket ticket,
            String followUpText,
            String installedVersion,
            boolean includeLogs,
            Uri imageUri,
            Callback cb) {
        sendFollowUp(ctx, ticket, followUpText, installedVersion, includeLogs, imageUri, null, null, cb);
    }

    public static void sendFollowUp(
            Context ctx,
            BugReplyManager.Ticket ticket,
            String followUpText,
            String installedVersion,
            boolean includeLogs,
            Uri imageUri,
            String penDiagnostic,
            String remotePenDiagnostic,
            Callback cb) {
        sendFollowUp(ctx, ticket, followUpText, installedVersion, includeLogs, imageUri, penDiagnostic, remotePenDiagnostic, null, false, cb);
    }

    static void sendFollowUp(
            Context ctx,
            BugReplyManager.Ticket ticket,
            String followUpText,
            String ignoredVersion,
            boolean includeLogs,
            Uri imageUri,
            String penDiagnostic,
            String remotePenDiagnostic,
            LocalDiagnosticChatZip.Attachment diagnostic,
            boolean previousBoot,
            Callback cb) {
        sendFollowUp(ctx, ticket, followUpText, ignoredVersion, includeLogs, imageUri, penDiagnostic,
                remotePenDiagnostic, diagnostic, previousBoot, null, cb);
    }

    static void sendFollowUp(
            Context ctx,
            BugReplyManager.Ticket ticket,
            String followUpText,
            String ignoredVersion,
            boolean includeLogs,
            Uri imageUri,
            String penDiagnostic,
            String remotePenDiagnostic,
            LocalDiagnosticChatZip.Attachment diagnostic,
            boolean previousBoot,
            Uri fileUri,
            Callback cb) {
        new Thread(() -> {
            File savedZip = null;
            File savedImage = null;
            File bundled = null;
            File chatZip = null;
            ChatFileUpload original = null;
            BugReportRelay.Pending pending = null;
            boolean standardLogs = LocalDiagnosticChatZip.useStandardLogs(includeLogs,diagnostic);
            boolean remote = diagnostic==null && RemotePenReport.valid(remotePenDiagnostic);
            boolean penOnly = remote && !standardLogs;
            try {
                String installedVersion=OtaLocalVersion.read().wire();
                String kernelSummary = BugReportMeta.readKernelSummary();
                String userId = BugReportMeta.getOrCreateUserId(ctx);
                URL endpoint = BugReportRelay.endpoint(ctx);
                String ticketId = ticket.ticketId;
                String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                String humanTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(new Date());
                String cleanText = (followUpText == null) ? "" : followUpText;
                if(fileUri!=null){
                    Locale locale=ctx.getResources().getConfiguration().getLocales().get(0);
                    if(ticket.closed||!BugReportRelay.hasCapability(ctx,ticketId))
                        throw new DiagCollectFailure(QaLocale.text(locale,
                            "이전 문의의 파일 전송 권한이 없습니다. 새 문의를 작성한 뒤 파일을 첨부해 주세요.",
                            "File access is unavailable for this older ticket. Open a new ticket and attach the file there.",
                            "このお問い合わせではファイルを送信できません。新しいお問い合わせに添付してください。",
                            "旧工单没有文件发送权限，请新建工单后添加附件。","舊工單沒有檔案傳送權限，請建立新工單後附加檔案。",
                            "Phiếu cũ không có quyền gửi tệp. Hãy tạo phiếu mới rồi đính kèm tệp.",
                            "Для старого обращения нет разрешения на отправку файлов. Создайте новое и прикрепите файл."));
                    cb.onProgress(QaLocale.text(locale,"첨부 파일 준비 중…","Preparing attachment…","添付ファイルを準備中…",
                            "正在准备附件…","正在準備附件…","Đang chuẩn bị tệp…","Подготовка файла…"));
                    original=ChatFileUpload.stage(ctx,fileUri);
                }
                String fileName = original==null ? null : original.name;
                String fileKey = original==null ? "" : "\n"+fileUri+"\n"+original.sha256;
                String localText = fileName == null ? cleanText : ChatMessage.caption(fileName) + "\n" + cleanText;
                byte[] bootReport=previousBoot && diagnostic==null ? BootReport.read() : null;
                if(previousBoot && bootReport==null && !standardLogs && !penOnly && diagnostic==null
                        && imageUri==null && fileUri==null && cleanText.trim().isEmpty()) throw new DiagCollectFailure(bootReportUnavailable());
                pending = diagnostic==null ? beginWithBootReport(ctx, bootReport, "followup", ticketId, localText, installedVersion,
                        Boolean.toString(includeLogs), String.valueOf(imageUri) + fileKey, penDiagnostic, remotePenDiagnostic)
                      : BugReportRelay.begin(ctx, "followup", ticketId, localText, installedVersion,
                        Boolean.toString(false), String.valueOf(imageUri) + fileKey, null, null, "typed-diagnostic-v2", diagnostic.digest);
                boolean rootReady = false;

                if (imageUri != null) {
                    cb.onProgress(tr("첨부 이미지를 최적화하는 중…"));
                    savedImage = saveResizedImage(ctx, imageUri, ticketId + "_" + ts + ".jpg");
                }

                if (standardLogs) {
                    boolean[] rootHolder = new boolean[2];
                    savedZip = collectLogsIntoZip(ctx, ticketId, ts, humanTime, ticket.nickname, ticket.category,
                            "[추가 문의] " + cleanText, installedVersion, kernelSummary, userId, penDiagnostic, remote?remotePenDiagnostic:null, bootReport, cb, rootHolder);
                    rootReady = rootHolder[0];
                    if (!rootHolder[1]) throw new DiagCollectFailure(ReportWords.tr("logcat에 유효한 기록이 없습니다. 수집 상태와 남은 자료를 다운로드 폴더의 ZIP에 저장했습니다."));
                } else if (penOnly || bootReport!=null) {
                    try {
                        savedZip=writeFocusedZip(ctx,penOnly?remotePenDiagnostic:null,bootReport);
                    } catch(IOException optionalFailure) {
                        if(bootReport==null)throw optionalFailure;
                        bootReport=null;
                        if(penOnly)savedZip=writeFocusedZip(ctx,remotePenDiagnostic,null);
                        else if(imageUri==null && fileUri==null && cleanText.trim().isEmpty())throw new DiagCollectFailure(bootReportUnavailable());
                    }
                }
                if(previousBoot && bootReport==null)cb.onPartial(bootReportUnavailable());

                cb.onProgress(savedZip != null
                        ? String.format(Locale.US, tr("메시지 + 로그 전송 중… (%.1f KB)"), savedZip.length() / 1024.0)
                        : (savedImage != null ? tr("사진 전송 중…") : tr("메시지 전송 중…")));

                if (standardLogs) checkRelayZipSize(savedZip);
                if(diagnostic!=null) bundled=LocalDiagnosticChatZip.compose(ctx.getCacheDir(),diagnostic,savedZip);
                File logs = bundled != null ? bundled : savedZip;
                boolean fullText = ChatMessage.needsFile(cleanText, fileName);
                if (fullText) {
                    chatZip = ChatFileBundle.create(ctx, cleanText, logs);
                }
                List<File> attachments = new ArrayList<>(2);
                if (savedImage != null) attachments.add(savedImage);
                if (chatZip != null) attachments.add(chatZip);
                else if (logs != null) attachments.add(logs);

                BugReportRelay.upload(endpoint, pending, ticket.category, ticket.nickname,
                        installedVersion + " (" + Build.DISPLAY + ")", ChatMessage.preview(cleanText, fileName), BugReplyManager.getFcmToken(ctx),
                        kernelSummary, userId, attachments, original);
                BugReplyManager.appendRelayFollowUp(ctx, ticketId, localText, humanTime, savedZip!=null||diagnostic!=null,
                        savedImage != null ? savedImage.getName() : "", pending.request);
                pending.finish();
                cb.onSuccess(ticketId, savedZip, rootReady);
            } catch (Throwable t) {
                if (t instanceof InterruptedException) Thread.currentThread().interrupt();
                Log.w(TAG, "Bug report relay failed: " + t.getClass().getSimpleName());
                String error = t instanceof DiagCollectFailure
                        ? t.getMessage() : ReportWords.tr("문의 전송에 실패했습니다.");
                if (t instanceof RelayTransport.Status) error += " (HTTP " + ((RelayTransport.Status)t).code + ")";
                if (t instanceof ChatFileBundle.Limit) error = QaLocale.text(ctx.getResources().getConfiguration().getLocales().get(0),
                        "메시지와 로그 ZIP이 8 MiB를 초과합니다. 나누어 보내 주세요.",
                        "The message and logs ZIP exceeds 8 MiB. Send them separately.",
                        "メッセージとログのZIPが8 MiBを超えています。分けて送信してください。",
                        "消息和日志压缩包超过8 MiB，请分开发送。","訊息與記錄壓縮檔超過8 MiB，請分開傳送。",
                        "Tin nhắn và nhật ký nén vượt 8 MiB. Hãy gửi riêng.","Архив сообщения и журналов больше 8 МиБ. Отправьте их отдельно.");
                if(t instanceof ChatFileUpload.Limit)error=QaLocale.text(ctx.getResources().getConfiguration().getLocales().get(0),
                        "비어 있지 않은 64 MiB 이하의 파일을 선택해 주세요.","Select a nonempty file up to 64 MiB.",
                        "空でない64 MiB以下のファイルを選択してください。","请选择不超过64 MiB的非空文件。","請選取不超過64 MiB的非空檔案。",
                        "Chọn tệp không rỗng, tối đa 64 MiB.","Выберите непустой файл размером до 64 МиБ.");
                if(t instanceof LocalDiagnosticChatZip.Limit) error=LocalDiagnosticActivity.text(ctx,"두 로그의 합계가 너무 큽니다. 기존 로그 또는 진단 중 하나를 빼고 다시 보내 주세요.","Combined logs exceed the size limit. Remove either log attachment and try again.");
                if(t instanceof RelayTransport.Status && ((RelayTransport.Status)t).code==403){
                    Locale locale=ctx.getResources().getConfiguration().getLocales().get(0);
                    cb.onExistingTicket403(Ticket403Wording.forExisting(locale,403,diagnostic!=null,error),savedZip);
                }else cb.onError(error, savedZip);
            } finally {
                if (original != null) original.close();
                if (pending != null) pending.close();
                if(!standardLogs && savedZip!=null)savedZip.delete();
                if(chatZip!=null)chatZip.delete();
                if(bundled!=null)bundled.delete();
            }
        }, "BugFollowUpUploader").start();
    }

    static void collectTargetedDiagAndSendFollowUp(
            Context ctx,
            BugReplyManager.Ticket ticket,
            String spec,
            String reqId,
            String ignoredVersion,
            Callback cb) {
        new Thread(() -> {
            File savedZip = null;
            BugReportRelay.Pending pending = null;
            File otaDir = new File(Environment.getExternalStorageDirectory(), "OTA");
            ReportCollection collection = new ReportCollection(otaDir, true);
            File tmpDir = collection.output;
            boolean rootReady = false;
            try {
                if (ticket == null || ticket.ticketId == null || !ticket.ticketId.matches("[0-9]{6}-[A-Z0-9]{4}")) {
                    throw new IllegalArgumentException("Invalid ticket");
                }
                if (!DiagRequestHelper.isValidSpec(spec)) {
                    throw new IllegalArgumentException("Invalid diag spec");
                }
                String installedVersion = OtaLocalVersion.read().wire();
                String kernelSummary = BugReportMeta.readKernelSummary();
                String userId = BugReportMeta.getOrCreateUserId(ctx);
                URL endpoint = BugReportRelay.endpoint(ctx);
                String ticketId = ticket.ticketId;
                String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                String humanTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(new Date());
                String cleanMsg = "[진단 승인 전송] " + spec + " (" + reqId + ")";

                pending = BugReportRelay.begin(ctx, "followup", ticketId, cleanMsg, spec, reqId);
                cb.onProgress(ReportWords.tr("요청된 진단 로그를 수집하는 중…"));

                ReportCollection.State state = collection.collect(spec);
                rootReady = collection.isReady();
                if (!rootReady) throw new DiagCollectFailure(collectionDetails(state));

                File result = new File(tmpDir, "diag_result.txt");
                String diagErr = detectTargetedDiagError(result);
                if (diagErr == null && spec.startsWith("logcat:") && !hasLogEntry(result)) {
                    diagErr = ReportWords.tr("요청한 태그의 로그가 없습니다. 수집 상태를 ZIP에 저장했습니다.");
                }
                if (state == ReportCollection.State.ERROR || state == ReportCollection.State.INVALID_STATUS) {
                    diagErr = diagErr != null ? diagErr : collectionDetails(state);
                }
                boolean partial = diagErr == null && state != ReportCollection.State.OK;
                writeTextFile(new File(tmpDir, "app_collection_status.txt"),
                        "status=" + (diagErr != null ? "error" : partial ? "partial" : "ok")
                                + "\ndaemon_status=" + state + "\n"
                                + (diagErr != null ? "result_error=" + diagErr + "\n" : ""));
                StringBuilder meta = new StringBuilder();
                meta.append("=== TB371FC Targeted Diagnostic Report ===\n");
                meta.append("Ticket: #").append(ticketId).append("\n");
                meta.append("Request ID: ").append(reqId).append("\n");
                meta.append("Requested Spec: ").append(spec).append("\n");
                meta.append("Time: ").append(humanTime).append("\n");
                meta.append("Installed OTA: ").append(installedVersion).append("\n");
                meta.append("User ID: ").append(userId).append("\n");
                meta.append("Kernel: ").append(kernelSummary).append("\n");
                meta.append("Root Diag Ready: ").append(rootReady).append("\n");
                if(diagErr==null)V8Snapshot.append(meta,spec);
                meta.append("Collection Status: ").append(diagErr != null ? "error" : partial ? "partial" : "ok").append("\n");
                writeTextFile(new File(tmpDir, "report_summary.txt"), meta.toString());

                cb.onProgress(tr("증상 내용과 로그를 ZIP으로 압축하는 중…"));
                savedZip = saveArchive(tmpDir, "TB371FC_Diag_" + ts + "_" + collection.token);
                if (diagErr != null) throw new DiagCollectFailure(diagErr);
                checkRelayZipSize(savedZip);
                if (partial) cb.onPartial(collectionDetails(state));
                cb.onProgress(String.format(Locale.US, ReportWords.tr("진단 로그 전송 중… (%.1f KB)"), savedZip.length() / 1024.0));
                List<File> attachments = new ArrayList<>(1);
                attachments.add(savedZip);
                BugReportRelay.upload(endpoint, pending, ticket.category, ticket.nickname,
                        installedVersion + " (" + Build.DISPLAY + ")", cleanMsg, BugReplyManager.getFcmToken(ctx),
                        kernelSummary, userId, attachments);
                BugReplyManager.appendRelayFollowUp(ctx, ticketId, cleanMsg, humanTime, true, "", pending.request);
                pending.finish();
                cb.onSuccess(ticketId, savedZip, rootReady);
            } catch (Throwable t) {
                if (t instanceof InterruptedException) Thread.currentThread().interrupt();
                Log.w(TAG, "Targeted diag relay failed: " + t.getClass().getSimpleName() + ": " + t.getMessage());
                String error = (t instanceof DiagCollectFailure && t.getMessage() != null && !t.getMessage().isEmpty())
                        ? t.getMessage()
                        : ReportWords.tr("진단 로그 전송에 실패했습니다.");
                if (t instanceof RelayTransport.Status) error += " (HTTP " + ((RelayTransport.Status) t).code + ")";
                if (t instanceof RelayTransport.Status && ((RelayTransport.Status) t).code == 403) {
                    Locale locale = ctx.getResources().getConfiguration().getLocales().get(0);
                    cb.onExistingTicket403(Ticket403Wording.forExisting(locale, 403, false, error), savedZip);
                } else {
                    cb.onError(error, savedZip);
                }
            } finally {
                if (pending != null) pending.close();
                if (rootReady) {
                    if (savedZip != null) deleteRecursive(tmpDir);
                    collection.releaseReady();
                }
            }
        }, "TargetedDiagUploader").start();
    }

    private static final class DiagCollectFailure extends Exception {
        DiagCollectFailure(String message) { super(message); }
    }

    private static String detectTargetedDiagError(File diagResult) {
        if (diagResult == null || !diagResult.isFile()) {
            return ReportWords.tr("진단 결과 파일이 생성되지 않았습니다.");
        }
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(diagResult), StandardCharsets.UTF_8))) {
            String line1 = br.readLine();
            String line2 = br.readLine();
            if (line1 == null) {
                return ReportWords.tr("진단 결과가 비어 있습니다. 수집 상태를 ZIP에 저장했습니다.");
            }
            String trimmed1 = line1.trim();
            if (trimmed1.isEmpty() && line2 == null) {
                return ReportWords.tr("진단 결과가 비어 있습니다. 수집 상태를 ZIP에 저장했습니다.");
            }
            if (trimmed1.startsWith("Permission Denial") || trimmed1.startsWith("Permission denied")
                    || trimmed1.startsWith("Can't find service") || trimmed1.startsWith("DUMP TIMEOUT")) {
                return ReportWords.tr("요청한 시스템 진단 명령을 완료하지 못했습니다. 수집 상태를 ZIP에 저장했습니다.");
            }
            if ("INVALID_DIAG_SPEC".equals(trimmed1)) {
                return ReportWords.tr("지원하지 않는 진단 요청 형식입니다 (INVALID_DIAG_SPEC)");
            }
            if ((trimmed1.startsWith("=== FILE:") || trimmed1.startsWith("=== LS:"))
                    && line2 != null && line2.startsWith("ERROR: ")) {
                String detail = line2.substring("ERROR: ".length()).trim();
                if (detail.contains("No such file or directory")) {
                    return ReportWords.tr("파일 또는 경로를 찾을 수 없습니다") + " (" + detail + ")";
                }
                if (detail.contains("path is a directory")) {
                    return ReportWords.tr("대상 경로가 폴더입니다") + " (" + detail + ")";
                }
                if (detail.contains("Permission denied")) {
                    return ReportWords.tr("접근 권한이 없습니다") + " (" + detail + ")";
                }
                return detail;
            }
        } catch (Throwable ignored) {
            return ReportWords.tr("진단 결과를 읽을 수 없습니다.");
        }
        return null;
    }

    static void sendBluetoothFollowUp(Context ctx, BugReplyManager.Ticket requested,
                                      File attachment, boolean full, Callback cb) {
        new Thread(() -> {
            BugReportRelay.Pending pending = null;
            try {
                URL endpoint = BugReportRelay.endpoint(ctx);
                String id = requested == null ? null : requested.ticketId;
                if (id == null || !id.matches("[0-9]{6}-[A-Z0-9]{4}")) throw new IllegalArgumentException();
                BugReplyManager.Ticket ticket = BugReplyManager.findTicket(ctx, id);
                if (ticket == null || ticket.closed || attachment == null
                        || !attachment.isFile()
                        || !ctx.getCacheDir().getCanonicalFile().equals(attachment.getCanonicalFile().getParentFile())
                        || !attachment.getName().matches("tb371fc-bt-[0-9]+\\.zip")
                        || attachment.length() <= 0 || attachment.length() > ReportBluetoothExtractor.MAX_ATTACHMENT) {
                    throw new IOException("Invalid Bluetooth-only attachment");
                }
                String kind = full ? "블루투스 원본 로그" : "블루투스 요약 로그";
                List<File> attachments = new ArrayList<>(1);
                attachments.add(attachment);
                String savedMessage = kind + " 1개 첨부";
                String installedVersion=OtaLocalVersion.read().wire();
                String kernelSummary = BugReportMeta.readKernelSummary();
                String userId = BugReportMeta.getOrCreateUserId(ctx);
                pending = BugReportRelay.begin(ctx, "followup", id, savedMessage, attachment.getName(), Long.toString(attachment.length()));
                BugReportRelay.upload(endpoint, pending, ticket.category, ticket.nickname,
                        installedVersion + " (" + Build.DISPLAY + ")", savedMessage, BugReplyManager.getFcmToken(ctx),
                        kernelSummary, userId, attachments);
                String when = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(new Date());
                BugReplyManager.appendRelayFollowUp(ctx, id, savedMessage, when, false, "", pending.request);
                pending.finish();
                cb.onSuccess(id, null, false);
            } catch (Exception e) {
                if(e instanceof RelayTransport.Status && ((RelayTransport.Status)e).code==403)
                    cb.onExistingTicket403(Ticket403Wording.forExisting(
                        ctx.getResources().getConfiguration().getLocales().get(0),403,false,"Bluetooth log was not accepted."),null);
                else cb.onError("Bluetooth log was not accepted", null);
            } finally {
                if (pending != null) pending.close();
            }
        }, "BluetoothFollowUpUploader").start();
    }

    private static File saveResizedImage(Context ctx, Uri uri, String outName) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IllegalStateException(tr("이미지를 읽을 수 없습니다."));
            BitmapFactory.decodeStream(is, null, bounds);
        }
        int maxDim = 1600;
        int sample = 1;
        while ((bounds.outWidth / sample) > maxDim * 2 || (bounds.outHeight / sample) > maxDim * 2) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IllegalStateException(tr("이미지를 읽을 수 없습니다."));
            bmp = BitmapFactory.decodeStream(is, null, opts);
        }
        if (bmp == null) throw new IllegalStateException(tr("지원하지 않는 이미지 형식입니다."));
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w > maxDim || h > maxDim) {
            float scale = Math.min((float) maxDim / w, (float) maxDim / h);
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), true);
            if (scaled != bmp) bmp.recycle();
            bmp = scaled;
        }
        File outFile = new File(BugReplyManager.getBugImagesDir(), outName);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos);
        } finally {
            bmp.recycle();
        }
        return outFile;
    }

    private static BugReportRelay.Pending beginWithBootReport(
            Context ctx,byte[] bootReport,String operation,String ticket,String... fields) throws Exception {
        if(bootReport!=null){
            fields=java.util.Arrays.copyOf(fields,fields.length+1);
            fields[fields.length-1]=new String(bootReport,StandardCharsets.US_ASCII);
        }
        return BugReportRelay.begin(ctx,operation,ticket,fields);
    }

    private static String bootReportUnavailable() {
        return ReportWords.tr("직전 부팅 이벤트 기록을 첨부할 수 없습니다.");
    }

    private static File writeFocusedZip(Context ctx,String penReport,byte[] bootReport) throws IOException {
        if(penReport!=null&&!RemotePenReport.valid(penReport))throw new IOException("Invalid remote pen report");
        String prefix=penReport!=null?"tb371fc-pen-remote-":"tb371fc-previous-boot-";
        File zip=File.createTempFile(prefix,".zip",ctx.getCacheDir());
        try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(zip))) {
            if(penReport!=null){
                ZipEntry entry=new ZipEntry("pen-remote.txt");
                entry.setTime(0);
                out.putNextEntry(entry);
                out.write(penReport.getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            if(bootReport!=null)BootReport.writeEntry(out,bootReport);
        }catch(IOException|RuntimeException e) {
            zip.delete();
            throw e;
        }
        return zip;
    }

    private static File collectLogsIntoZip(
            Context ctx,
            String ticketId,
            String ts,
            String humanTime,
            String cleanNick,
            String cleanCat,
            String cleanSymptom,
            String installedVersion,
            String kernelSummary,
            String userId,
            String penDiagnostic,
            String remotePenDiagnostic,
            byte[] bootReport,
            Callback cb,
            boolean[] rootReadyOut) throws Exception {
        File otaDir = new File(Environment.getExternalStorageDirectory(), "OTA");
        ReportCollection collection = new ReportCollection(otaDir, false);
        cb.onProgress(tr("전체 시스템·커널 로그를 수집하는 중…"));
        ReportCollection.State state;
        try {
            state = collection.collect("1");
        } catch (IOException e) {
            Log.w(TAG, "Root collection setup failed", e);
            state = ReportCollection.State.ERROR;
        }

        boolean rootReady = collection.isReady();
        File tmpDir = rootReady ? collection.output : new File(otaDir, ".app_bugreport_tmp_" + collection.token);
        if (!tmpDir.isDirectory() && !tmpDir.mkdirs() && !tmpDir.isDirectory()) {
            throw new IOException("Could not create collection directory");
        }

        boolean rootLogcat = rootReady && hasLogEntry(new File(tmpDir, "logcat_all.txt"));
        boolean rootLogs = rootLogcat || (rootReady && state != ReportCollection.State.ERROR
                && (hasContent(new File(tmpDir, "dmesg.txt")) || hasContent(new File(tmpDir, "services_summary.txt"))
                || hasContent(new File(tmpDir, "system_info.txt")) || hasContent(new File(tmpDir, "r91_diagnostics.txt"))));
        boolean partial = state != ReportCollection.State.OK || !rootLogcat;
        String fallbackDetails = "";
        Capture appLogcat = Capture.EMPTY;
        if (!rootLogcat || state == ReportCollection.State.ERROR || state == ReportCollection.State.INVALID_STATUS) {
            appLogcat = runShellToFile(new String[]{"/system/bin/logcat", "-d", "-v", "threadtime", "-b", "main", "-b", "system", "-b", "events", "-b", "crash", "*:V"},
                    new File(tmpDir, "logcat_app.txt"));
            Capture appProperties = runShellToFile(new String[]{"/system/bin/getprop"}, new File(tmpDir, "getprop_app.txt"));
            copyIfExists(new File(otaDir, "ota_result.txt"), new File(tmpDir, "ota_result_app.txt"));
            copyIfExists(new File(otaDir, "current_version.json"), new File(tmpDir, "current_version_app.json"));
            fallbackDetails = "app_scope=log buffers visible to FotaAgent; entries rotate in logd\n"
                    + "app_read_logs_permission="
                    + (ctx.checkSelfPermission("android.permission.READ_LOGS") == 0) + "\n"
                    + "app_logcat=" + appLogcat + "\n"
                    + "app_getprop=" + appProperties + "\n";
        }
        // Keep kernel and state data in the local ZIP, but never call that a successful logcat.
        boolean hasLogs = rootLogcat || hasLogEntry(new File(tmpDir, "logcat_app.txt"));
        rootReadyOut[0] = rootLogs;
        rootReadyOut[1] = hasLogs;
        writeTextFile(new File(tmpDir, "app_collection_status.txt"),
                "status=" + (!hasLogs ? "error" : partial ? "partial" : "ok")
                        + "\ndaemon_status=" + state + "\nroot_logcat=" + rootLogcat + "\n" + fallbackDetails);

        cb.onProgress(tr("증상 내용과 로그를 ZIP으로 압축하는 중…"));
        StringBuilder meta = new StringBuilder();
        meta.append("=== TB371FC One UI 9.0 Bug Report ===\n");
        meta.append("Ticket: #").append(ticketId).append("\n");
        meta.append("Time: ").append(humanTime).append("\n");
        meta.append("Author: ").append(cleanNick).append("\n");
        meta.append("Category: ").append(cleanCat).append("\n");
        meta.append("Installed OTA: ").append(installedVersion).append("\n");
        meta.append("User ID: ").append(userId).append("\n");
        meta.append("Kernel: ").append(kernelSummary).append("\n");
        meta.append("Model: ").append(Build.MODEL).append(" (").append(Build.DEVICE).append(")\n");
        meta.append("Build: ").append(Build.DISPLAY).append(" / SDK ").append(Build.VERSION.SDK_INT).append("\n");
        meta.append("Root Logs Included: ").append(rootLogs).append("\n");
        V8Snapshot.append(meta,"full_r91");
        meta.append("Collection Status: ").append(!hasLogs ? "error" : partial ? "partial" : "ok").append("\n\n");
        meta.append("=== Symptom Description ===\n");
        meta.append(cleanSymptom).append("\n");
        writeTextFile(new File(tmpDir, "report_summary.txt"), meta.toString());
        if (penDiagnostic != null) {
            writeTextFile(new File(tmpDir, "pen-events.txt"), penDiagnostic);
        }
        if(RemotePenReport.valid(remotePenDiagnostic)) {
            writeTextFile(new File(tmpDir,"pen-remote.txt"),remotePenDiagnostic);
        }

        String archiveName="TB371FC_BugReport_" + ts + "_" + collection.token;
        File savedZip;
        try {
            savedZip=saveArchive(tmpDir,archiveName,bootReport);
        } catch(IOException optionalFailure) {
            if(bootReport==null)throw optionalFailure;
            savedZip=saveArchive(tmpDir,archiveName);
            cb.onPartial(bootReportUnavailable());
        }
        deleteRecursive(tmpDir);
        if (rootReady) collection.releaseReady();
        if (hasLogs && partial) cb.onPartial(state == ReportCollection.State.OK
                ? ReportWords.tr("루트 logcat이 비어 있어 앱에서 읽을 수 있는 범위를 추가했습니다.")
                : collectionDetails(state));
        return savedZip;
    }

    private static boolean hasContent(File file) {
        return file.isFile() && file.length() > 0L;
    }

    private static boolean hasLogEntry(File file) {
        if (!hasContent(file)) return false;
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (LOG_ENTRY.matcher(line).find()) return true;
            }
        } catch (IOException e) {
            Log.w(TAG, "Could not verify logcat output", e);
        }
        return false;
    }

    private enum Capture { COLLECTED, EMPTY, ERROR, TIMED_OUT }

    private static Capture runShellToFile(String[] command, File outFile) throws InterruptedException {
        Process process = null;
        try {
            File errors = new File(outFile.getParentFile(), outFile.getName() + ".stderr.txt");
            process = new ProcessBuilder(command).redirectOutput(outFile).redirectError(errors).start();
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor(1, TimeUnit.SECONDS);
                writeTextFile(errors, "Collection command timed out.\n", true);
                return Capture.TIMED_OUT;
            }
            if (process.exitValue() != 0) {
                writeTextFile(errors, "Collection command exited " + process.exitValue() + ".\n", true);
                return Capture.ERROR;
            }
            if (errors.length() == 0L) errors.delete();
            return hasContent(outFile) ? Capture.COLLECTED : Capture.EMPTY;
        } catch (IOException e) {
            Log.w(TAG, "Could not capture " + command[0], e);
            return Capture.ERROR;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    private static String collectionDetails(ReportCollection.State state) {
        switch (state) {
            case PARTIAL: return ReportWords.tr("로그 일부만 수집했습니다. 누락 사유는 ZIP의 collection_status.txt에 있습니다.");
            case ERROR: return ReportWords.tr("루트 수집기에 오류가 발생했습니다. 수집 상태를 확인해 주세요.");
            case NO_STATUS: return ReportWords.tr("구버전 또는 제한 모드로 수집 상태를 검증할 수 없습니다.");
            case INVALID_STATUS: return ReportWords.tr("수집기가 반환한 상태 형식을 읽을 수 없습니다.");
            case UNCLAIMED: return ReportWords.tr("루트 수집기가 요청을 받지 않았습니다. 구버전에서는 제한 모드로 작동합니다.");
            case TIMED_OUT: return ReportWords.tr("루트 수집 제한 시간이 지났습니다.");
            default: throw new IllegalArgumentException("No warning for successful collection");
        }
    }

    private static void checkRelayZipSize(File archive) throws DiagCollectFailure {
        if (archive != null && archive.length() > MAX_RELAY_ZIP_BYTES) {
            throw new DiagCollectFailure(ReportWords.tr("8MiB 전송 한도를 초과했습니다. 전체 로그 ZIP을 다운로드 폴더에 저장했습니다."));
        }
    }

    private static File saveArchive(File source, String name) throws IOException {
        return saveArchive(source,name,null);
    }

    private static File saveArchive(File source,String name,byte[] bootReport) throws IOException {
        File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        if (!downloads.isDirectory() && !downloads.mkdirs() && !downloads.isDirectory()) {
            throw new IOException("Could not create Downloads directory");
        }
        File staged = new File(downloads, "." + UUID.randomUUID() + ".zip.tmp");
        File archive = new File(downloads, name + ".zip");
        try {
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(staged))) {
                zip.setLevel(Deflater.BEST_COMPRESSION);
                zipDirectory(source, "", zip);
                if(bootReport!=null)BootReport.writeEntry(zip,bootReport);
            }
            if(bootReport!=null&&staged.length()>MAX_RELAY_ZIP_BYTES)
                throw new IOException("Optional boot report exceeds attachment limit");
            if (!staged.renameTo(archive)) throw new IOException("Could not publish collection ZIP");
            return archive;
        } finally {
            staged.delete();
        }
    }

    private static void copyIfExists(File src, File dst) {
        if (!src.isFile()) return;
        try (FileInputStream fis = new FileInputStream(src);
             FileOutputStream fos = new FileOutputStream(dst)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) != -1) fos.write(buf, 0, n);
        } catch (Throwable ignored) {}
    }

    private static void writeTextFile(File f, String text) throws IOException {
        writeTextFile(f, text, false);
    }

    private static void writeTextFile(File f, String text, boolean append) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(f, append)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void zipDirectory(File directory, String prefix, ZipOutputStream zip) throws IOException {
        File[] files = directory.listFiles();
        if (files == null) throw new IOException("Could not list collection directory");
        for (File file : files) {
            String name = prefix + file.getName();
            if (Files.isDirectory(file.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                zipDirectory(file, name + "/", zip);
            } else if (Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                zip.putNextEntry(new ZipEntry(name));
                try (InputStream input = Files.newInputStream(file.toPath(), LinkOption.NOFOLLOW_LINKS)) {
                    if ("logcat_all.txt".equals(name) || "logcat_app.txt".equals(name)) CaptureLog.copy(input,zip);
                    else input.transferTo(zip);
                }
                zip.closeEntry();
            }
        }
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (Files.isDirectory(f.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        f.delete();
    }
}
