package com.idm.fotaagent.enabler.ui.userinit;

import static com.idm.fotaagent.enabler.ui.userinit.UiText.tr;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Bug Report & Ticket Chat Activity (standalone or hosted in the Settings detail pane):
 * - Page 1: Ticket List (with open / replied / closed badges)
 * - Page 2: Chat Room (bubble UI, photo & log attachment, closed-ticket banner, live refresh)
 * - Page 3: New Ticket Composer (category chips, nickname, photo, optional log toggle)
 */
public class BugReportActivity extends Activity {
    public static final String EXTRA_INSTALLED_VERSION = "installed_version";
    private static final int REQ_PICK_IMAGE_NEW = 4001;
    private static final int REQ_PICK_IMAGE_CHAT = 4002;
    private static final int REQ_REMOTE_PEN_BT = 4003;
    private static final int REQ_PICK_FILE_CHAT = 4005;
    private static final long CHAT_POLL_MS = 8000L;

    private static final String[] CATEGORIES = new String[]{
            "일반/기타", "배경화면/UI", "카메라/미디어", "펜/터치패드", "블루투스/Wi-Fi", "성능/배터리", "잠금/보안"
    };

    private final ExecutorService io = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService photoIo = ChatPhotoViewer.executor();
    private final android.util.LruCache<String, Bitmap> photoThumbs = new android.util.LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap image) { return image.getAllocationByteCount(); }
    };

    // Theme colors
    private boolean dark;
    private int cBg, cCard, cCardBorder, cDivider, cTextPrimary, cTextSecondary, cAccent, cAccentText, cSubBg, cSubText;
    private int cBubbleMine, cBubbleDev, cClosedBg, cClosedText, cUnreadBg, cUnreadText, cDoneBg, cDoneText;

    // Pages
    private FrameLayout root;
    private LinearLayout pageList;
    private LinearLayout pageChat;
    private LinearLayout pageNew;
    private int currentPage = 0; // 0=list, 1=chat, 2=new

    // List views
    private LinearLayout listContainer;
    private TextView tvListSubtitle;
    private ProgressBar listSpinner;

    // Chat views
    private ChatFileDownloads downloads;
    private TextView tvChatTitle;
    private TextView tvChatBadge;
    private ScrollView chatScroll;
    private LinearLayout chatMessagesBox;
    private LinearLayout chatAttachPreview;
    private ImageView ivChatAttachThumb;
    private TextView tvChatAttachLabel;
    private LinearLayout chatFilePreview;
    private TextView chatFileLabel;
    private TextView btnChatFile;
    private TextView btnClearChatFile;
    private TextView chatLongMessageNotice;
    private LinearLayout chatInputBar;
    private LinearLayout chatClosedBanner;
    private TextView btnChatLogToggle;
    private EditText etChatInput;
    private Button btnChatSend;
    private ProgressBar chatSendSpinner;
    private TextView chatSend403;

    // New ticket views
    private String selectedCategory = CATEGORIES[0];
    private final List<TextView> categoryChips = new ArrayList<>();
    private EditText etNewNick;
    private EditText etNewSymptom;
    private CheckBox cbNewIncludeLogs;
    private CheckBox cbNewBootReport, cbChatBootReport;
    private LinearLayout newImgPreviewRow;
    private ImageView ivNewImgThumb;
    private TextView tvNewImgLabel;
    private Button btnNewSubmit;
    private TextView tvNewProgress;

    // State
    private OtaVersionIdentity installedOta = OtaVersionIdentity.UNKNOWN;
    private TextView tvNewOtaSubtitle;
    private List<BugReplyManager.Ticket> tickets = new ArrayList<>();
    private Map<String, BugReplyManager.ReplyInfo> replies = new HashMap<>();
    private BugReplyManager.Ticket activeTicket = null;
    private Uri pendingNewImageUri = null;
    private Uri pendingChatImageUri = null;
    private Uri pendingChatFile;
    private String pendingChatFileName;
    private String chatFilePickerScope;
    private String chatFileLoadingScope;
    private boolean chatIncludeLogs = false;
    private boolean sending = false;
    private Button newPenDiagnosticButton;
    private android.widget.PopupWindow newPenMenu;
    private Button chatPenDiagnosticButton;
    private long penDiagnosticDeadline;
    private boolean attachPenDiagnostic;
    private RemotePenDiagnosticDialog remotePenDialog;
    private String remotePenReport;
    private int remotePenEpoch;
    private int remotePermissionEpoch=-1;

    private static final int REQ_DIAGNOSTIC = 4004;
    private String draftScope;
    private TextView chatDiagnosticButton, newDiagnosticButton;
    private LocalDiagnosticChatZip.Attachment chatDiagnostic, newDiagnostic;

    private final Runnable chatPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentPage == 1 && activeTicket != null && !isFinishing()) {
                refreshServerReplies(false);
                downloads.poll();
                main.postDelayed(this, CHAT_POLL_MS);
            }
        }
    };

    private final BroadcastReceiver pushReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            BugReplyManager.mergePushCache(BugReportActivity.this, replies);
            tickets = BugReplyManager.loadTickets(BugReportActivity.this);
            if (currentPage == 0) {
                renderTicketList();
            } else if (currentPage == 1 && activeTicket != null) {
                BugReplyManager.Ticket fresh = BugReplyManager.findTicket(BugReportActivity.this, activeTicket.ticketId);
                if (fresh != null) activeTicket = fresh;
                renderChatRoom();
                downloads.refresh(true);
            }
            refreshServerReplies(false);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        initPalette();
        applySystemBars();

        installedOta = OtaLocalVersion.read();

        buildUi();
        registerPushReceiver();

        openTicketFromIntent(getIntent());
        refreshServerReplies(true);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openTicketFromIntent(intent);
        downloads.refresh(true);
        refreshServerReplies(false);
    }

    private void openTicketFromIntent(Intent intent) {
        String openId = intent == null ? null : intent.getStringExtra(BugReplyManager.EXTRA_OPEN_TICKET_ID);
        BugReplyManager.Ticket found = openId == null || openId.isEmpty()
                ? null : BugReplyManager.findTicket(this, openId);
        if (found != null) {
            if(currentPage==1&&activeTicket!=null&&found.ticketId.equals(activeTicket.ticketId))return;
            openChat(found);
        } else {
            showListPage();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        downloads.resume();
        installedOta = OtaLocalVersion.read();
        if(tvNewOtaSubtitle!=null)tvNewOtaSubtitle.setText(OtaLocalVersion.header(this,installedOta)+"\n"+BugReportMeta.uiSummaryLine(this));
        if(currentPage==0)renderTicketList();
        else if(currentPage==1&&activeTicket!=null)renderChatRoom();
        refreshServerReplies(false);
    }

    @Override
    protected void onDestroy() {
        downloads.destroy();
        photoIo.shutdownNow();
        photoThumbs.evictAll();
        resetRemotePen();
        super.onDestroy();
        main.removeCallbacks(chatPollRunnable);
        try {
            unregisterReceiver(pushReceiver);
        } catch (Throwable ignored) {}
        io.shutdownNow();
    }

    @Override
    public void onBackPressed() {
        if (sending) {
            Toast.makeText(this, tr("전송 중입니다. 잠시만 기다려 주세요."), Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentPage == 1 || currentPage == 2) {
            showListPage();
        } else {
            super.onBackPressed();
        }
    }

    private void registerPushReceiver() {
        IntentFilter f = new IntentFilter(BugReplyManager.ACTION_BUG_REPLY_PUSH);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(pushReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(pushReceiver, f);
        }
    }

    private void initPalette() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        dark = (mode == Configuration.UI_MODE_NIGHT_YES);
        // KernelPanel-aligned high-contrast light/dark palette
        cBg = dark ? Color.parseColor("#151922") : Color.parseColor("#EEF2F7");
        cCard = dark ? Color.parseColor("#202632") : Color.parseColor("#FFFFFF");
        cCardBorder = dark ? Color.parseColor("#2E3748") : Color.parseColor("#D6DFEC");
        cDivider = dark ? Color.parseColor("#353D4C") : Color.parseColor("#DCE3EE");
        cTextPrimary = dark ? Color.parseColor("#F4F6FC") : Color.parseColor("#0F172A");
        cTextSecondary = dark ? Color.parseColor("#B0BBCE") : Color.parseColor("#475569");
        cAccent = dark ? Color.parseColor("#2563EB") : Color.parseColor("#1D4ED8");
        cAccentText = dark ? Color.parseColor("#9BC3FF") : Color.parseColor("#1D4ED8");
        cSubBg = dark ? Color.parseColor("#2B3342") : Color.parseColor("#E2E8F0");
        cSubText = dark ? Color.parseColor("#F4F6FC") : Color.parseColor("#0F172A");
        cBubbleMine = cAccent;
        cBubbleDev = cCard;
        cClosedBg = dark ? Color.parseColor("#2B3342") : Color.parseColor("#E2E8F0");
        cClosedText = dark ? Color.parseColor("#B0BBCE") : Color.parseColor("#475569");
        cUnreadBg = dark ? Color.parseColor("#1E3A6E") : Color.parseColor("#DBEAFE");
        cUnreadText = dark ? Color.parseColor("#93C5FD") : Color.parseColor("#1D4ED8");
        cDoneBg = dark ? Color.parseColor("#163829") : Color.parseColor("#DCFCE7");
        cDoneText = dark ? Color.parseColor("#6EE7B7") : Color.parseColor("#15803D");
    }

    private void applySystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(cBg);
        w.setNavigationBarColor(cBg);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (!dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        else flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        decor.setSystemUiVisibility(flags);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable roundBg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private GradientDrawable roundStrokeBg(int color, int strokeColor, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(1), strokeColor);
        return d;
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(cBg);

        pageList = buildListPage();
        pageChat = buildChatPage();
        pageNew = buildNewTicketPage();

        pageChat.setVisibility(View.GONE);
        pageNew.setVisibility(View.GONE);

        root.addView(pageList, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(pageChat, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(pageNew, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    // ===================== PAGE 1: TICKET LIST =====================
    private LinearLayout buildListPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(cBg);

        // Top bar (KernelPanel aligned)
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(14), dp(20), dp(10));

        bar.addView(makeCircleIconBtn("←", 20, v -> finish()), new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(tr("버그 리포트 / 문의"));
        tvTitle.setTextSize(20);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(cTextPrimary);
        tvTitle.setPadding(dp(12), 0, dp(8), 0);
        bar.addView(tvTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        tvListSubtitle = new TextView(this);
        tvListSubtitle.setVisibility(View.GONE);

        listSpinner = new ProgressBar(this);
        listSpinner.setIndeterminateTintList(ColorStateList.valueOf(cAccentText));
        listSpinner.setVisibility(View.GONE);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        spLp.rightMargin = dp(10);
        bar.addView(listSpinner, spLp);

        bar.addView(makeCircleIconBtn("↻", 18, v -> refreshServerReplies(true)), new LinearLayout.LayoutParams(dp(42), dp(42)));

        page.addView(bar);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        FrameLayout outer = new FrameLayout(this);
        outer.setPadding(dp(20), dp(6), dp(20), dp(24));
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                getResources().getConfiguration().screenWidthDp > 780 ? dp(740) : FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;
        outer.addView(listContainer, colLp);
        scroll.addView(outer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        return page;
    }

    // ===================== PAGE 2: CHAT ROOM =====================
    private LinearLayout buildChatPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(cBg);

        // Top bar
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(14), dp(20), dp(10));

        bar.addView(makeCircleIconBtn("←", 20, v -> onBackPressed()), new LinearLayout.LayoutParams(dp(42), dp(42)));

        tvChatTitle = new TextView(this);
        tvChatTitle.setTextSize(17.5f);
        tvChatTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvChatTitle.setTextColor(cTextPrimary);
        tvChatTitle.setSingleLine(true);
        tvChatTitle.setEllipsize(TextUtils.TruncateAt.END);
        tvChatTitle.setPadding(dp(12), 0, dp(8), 0);
        bar.addView(tvChatTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        tvChatBadge = new TextView(this);
        tvChatBadge.setTextSize(11.5f);
        tvChatBadge.setTypeface(Typeface.DEFAULT_BOLD);
        tvChatBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(-2, -2);
        badgeLp.rightMargin = dp(8);
        bar.addView(tvChatBadge, badgeLp);

        bar.addView(makeCircleIconBtn("↻", 18, v -> refreshServerReplies(true)), new LinearLayout.LayoutParams(dp(42), dp(42)));

        page.addView(bar);
        page.addView(makeDivider());

        downloads=new ChatFileDownloads(this,main,cAccent,cSubBg);
        page.addView(downloads.view(),new LinearLayout.LayoutParams(-1,-2));

        // Chat scroll area
        chatScroll = new ScrollView(this);
        chatScroll.setFillViewport(true);
        FrameLayout chatOuter = new FrameLayout(this);
        chatOuter.setPadding(dp(16), dp(14), dp(16), dp(18));
        chatMessagesBox = new LinearLayout(this);
        chatMessagesBox.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams chatColLp = new FrameLayout.LayoutParams(
                getResources().getConfiguration().screenWidthDp > 780 ? dp(740) : FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        chatColLp.gravity = Gravity.CENTER_HORIZONTAL;
        chatOuter.addView(chatMessagesBox, chatColLp);
        chatScroll.addView(chatOuter, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(chatScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Attachment preview bar (hidden when empty)
        chatAttachPreview = new LinearLayout(this);
        chatAttachPreview.setOrientation(LinearLayout.HORIZONTAL);
        chatAttachPreview.setGravity(Gravity.CENTER_VERTICAL);
        chatAttachPreview.setBackground(roundStrokeBg(cCard, cCardBorder, 16));
        chatAttachPreview.setPadding(dp(14), dp(8), dp(14), dp(8));
        chatAttachPreview.setVisibility(View.GONE);

        ivChatAttachThumb = new ImageView(this);
        ivChatAttachThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        thLp.rightMargin = dp(10);
        chatAttachPreview.addView(ivChatAttachThumb, thLp);

        tvChatAttachLabel = new TextView(this);
        tvChatAttachLabel.setTextSize(13);
        tvChatAttachLabel.setTextColor(cTextPrimary);
        chatAttachPreview.addView(tvChatAttachLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnClearImg = makeIconBtn("✕", 16, v -> {
            if (sending) return;
            pendingChatImageUri = null;
            updateChatAttachPreview();
        });
        chatAttachPreview.addView(btnClearImg);
        LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(-1, -2);
        capLp.setMargins(dp(16), 0, dp(16), dp(8));
        page.addView(chatAttachPreview, capLp);

        chatFilePreview = new LinearLayout(this);
        chatFilePreview.setGravity(Gravity.CENTER_VERTICAL);
        chatFilePreview.setBackground(roundStrokeBg(cCard, cCardBorder, 16));
        chatFilePreview.setPadding(dp(14), dp(4), dp(8), dp(4));
        chatFilePreview.setVisibility(View.GONE);
        chatFileLabel = new TextView(this);
        chatFileLabel.setTextSize(13);
        chatFileLabel.setTextColor(cTextPrimary);
        chatFileLabel.setSingleLine(true);
        chatFileLabel.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        chatFilePreview.addView(chatFileLabel, new LinearLayout.LayoutParams(0, -2, 1f));
        btnClearChatFile = makeIconBtn("✕", 16, v -> {
            if (!sending) clearChatFile();
        });
        btnClearChatFile.setContentDescription(LocalDiagnosticActivity.text(this, "파일 첨부 제거", "Remove file attachment"));
        chatFilePreview.addView(btnClearChatFile, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout.LayoutParams filePreviewLp = new LinearLayout.LayoutParams(-1, -2);
        filePreviewLp.setMargins(dp(16), 0, dp(16), dp(8));
        page.addView(chatFilePreview, filePreviewLp);

        // Closed ticket banner
        chatClosedBanner = new LinearLayout(this);
        chatClosedBanner.setOrientation(LinearLayout.VERTICAL);
        chatClosedBanner.setGravity(Gravity.CENTER);
        chatClosedBanner.setBackground(roundStrokeBg(cCard, cCardBorder, 21));
        chatClosedBanner.setPadding(dp(18), dp(16), dp(18), dp(16));
        chatClosedBanner.setVisibility(View.GONE);

        TextView tvClosedMsg = new TextView(this);
        tvClosedMsg.setText(tr("🔒 개발자가 이 문의를 종료(해결 완료)했습니다."));
        tvClosedMsg.setTextSize(14);
        tvClosedMsg.setTypeface(Typeface.DEFAULT_BOLD);
        tvClosedMsg.setTextColor(cTextPrimary);
        tvClosedMsg.setGravity(Gravity.CENTER);
        chatClosedBanner.addView(tvClosedMsg);

        TextView tvClosedSub = new TextView(this);
        tvClosedSub.setText(tr("추가로 제보할 내용이 있다면 새 문의를 작성해 주세요."));
        tvClosedSub.setTextSize(12.5f);
        tvClosedSub.setTextColor(cTextSecondary);
        tvClosedSub.setGravity(Gravity.CENTER);
        tvClosedSub.setPadding(0, dp(4), 0, dp(12));
        chatClosedBanner.addView(tvClosedSub);

        Button btnNewFromClosed = new Button(this);
        btnNewFromClosed.setText(tr("+ 새 문의 작성"));
        btnNewFromClosed.setAllCaps(false);
        btnNewFromClosed.setTextSize(13.5f);
        btnNewFromClosed.setTypeface(Typeface.DEFAULT_BOLD);
        btnNewFromClosed.setTextColor(Color.WHITE);
        btnNewFromClosed.setBackground(roundBg(cAccent, 999));
        btnNewFromClosed.setPadding(dp(20), dp(6), dp(20), dp(6));
        btnNewFromClosed.setStateListAnimator(null);
        btnNewFromClosed.setOnClickListener(v -> showNewTicketPage());
        chatClosedBanner.addView(btnNewFromClosed, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)));
        LinearLayout.LayoutParams cbBannerLp = new LinearLayout.LayoutParams(-1, -2);
        cbBannerLp.setMargins(dp(16), dp(8), dp(16), dp(16));
        page.addView(chatClosedBanner, cbBannerLp);

        // Chat input bar
        page.addView(makeDivider());
        chatInputBar = new LinearLayout(this);
        chatInputBar.setOrientation(LinearLayout.VERTICAL);
        chatInputBar.setGravity(Gravity.CENTER_VERTICAL);
        chatInputBar.setBackgroundColor(cCard);
        chatInputBar.setPadding(dp(14), dp(10), dp(14), dp(12));

        LinearLayout chatActions = new LinearLayout(this);
        chatActions.setOrientation(LinearLayout.HORIZONTAL);
        chatActions.setGravity(Gravity.CENTER_VERTICAL);
        chatInputBar.addView(chatActions,new LinearLayout.LayoutParams(-1,dp(44)));

        TextView btnPhoto = makeIconBtn(ReportWords.tr("사진"), 12, v -> pickImage(REQ_PICK_IMAGE_CHAT));
        btnPhoto.setBackground(roundStrokeBg(cSubBg, cCardBorder, 14));
        addChatAction(chatActions,btnPhoto,false);

        btnChatFile = makeIconBtn(LocalDiagnosticActivity.text(this, "파일", "File"), 12, v -> pickChatFile());
        btnChatFile.setBackground(roundStrokeBg(cSubBg, cCardBorder, 14));
        btnChatFile.setContentDescription(LocalDiagnosticActivity.text(this, "파일 첨부", "Attach file"));
        addChatAction(chatActions, btnChatFile, false);

        btnChatLogToggle = new TextView(this);
        btnChatLogToggle.setOnClickListener(v -> {
            if (sending || chatDiagnostic != null) return;
            chatIncludeLogs = !chatIncludeLogs;
            updateChatLogToggleStyle();
        });
        addChatAction(chatActions,btnChatLogToggle,false);
        chatPenDiagnosticButton = createPenDiagnosticButton();
        chatPenDiagnosticButton.setBackground(roundStrokeBg(cSubBg, cCardBorder, 14));
        chatPenDiagnosticButton.setTextColor(cTextPrimary);
        chatPenDiagnosticButton.setStateListAnimator(null);
        addChatAction(chatActions,chatPenDiagnosticButton,false);
        chatDiagnosticButton = makeIconBtn(diagLabel(false),12,v->showGeneralDiagnostic());
        chatDiagnosticButton.setBackground(roundStrokeBg(cSubBg, cCardBorder, 14));
        addChatAction(chatActions,chatDiagnosticButton,true);
        updateChatLogToggleStyle();
        cbChatBootReport = createBootReportConsent();
        chatInputBar.addView(cbChatBootReport, new LinearLayout.LayoutParams(-1,-2));

        LinearLayout composer=new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams composerLp=new LinearLayout.LayoutParams(-1,-2);
        composerLp.topMargin=dp(8);
        chatInputBar.addView(composer,composerLp);

        etChatInput = new EditText(this);
        etChatInput.setHint(tr("메시지 입력…"));
        etChatInput.setHintTextColor(cTextSecondary);
        etChatInput.setTextColor(cTextPrimary);
        etChatInput.setTextSize(14.5f);
        etChatInput.setMaxLines(4);
        etChatInput.setBackground(roundStrokeBg(cBg, cCardBorder, 20));
        etChatInput.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams etLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        etLp.rightMargin = dp(8);
        composer.addView(etChatInput, etLp);

        chatSendSpinner = new ProgressBar(this);
        chatSendSpinner.setIndeterminateTintList(ColorStateList.valueOf(cAccentText));
        chatSendSpinner.setVisibility(View.GONE);
        composer.addView(chatSendSpinner, new LinearLayout.LayoutParams(dp(26), dp(26)));

        btnChatSend = new Button(this);
        btnChatSend.setText(tr("전송"));
        btnChatSend.setAllCaps(false);
        btnChatSend.setTextSize(13.5f);
        btnChatSend.setTypeface(Typeface.DEFAULT_BOLD);
        btnChatSend.setTextColor(Color.WHITE);
        btnChatSend.setBackground(roundBg(cAccent, 999));
        btnChatSend.setStateListAnimator(null);
        btnChatSend.setPadding(dp(16), 0, dp(16), 0);
        btnChatSend.setMinimumWidth(0);
        btnChatSend.setMinWidth(dp(64));
        btnChatSend.setSingleLine(true);
        btnChatSend.setMaxWidth(dp(128));
        btnChatSend.setEllipsize(android.text.TextUtils.TruncateAt.END);
        btnChatSend.setGravity(Gravity.CENTER);
        btnChatSend.setContentDescription(tr("전송"));
        btnChatSend.setOnClickListener(v -> sendChatMessage());
        composer.addView(btnChatSend, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(46)));

        chatLongMessageNotice = new TextView(this);
        chatLongMessageNotice.setText(LocalDiagnosticActivity.text(this,
                "긴 메시지의 전체 내용은 ZIP에 담아 보냅니다.",
                "The full text of this long message will be sent in a ZIP."));
        chatLongMessageNotice.setTextSize(12);
        chatLongMessageNotice.setTextColor(cTextSecondary);
        chatLongMessageNotice.setPadding(dp(4), dp(6), dp(4), 0);
        chatLongMessageNotice.setVisibility(View.GONE);
        chatInputBar.addView(chatLongMessageNotice, new LinearLayout.LayoutParams(-1, -2));
        etChatInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                updateChatLongMessageNotice(text.toString());
            }
            @Override public void afterTextChanged(Editable text) {}
        });

        chatSend403=new TextView(this);
        chatSend403.setTextSize(13);
        chatSend403.setTextColor(cTextPrimary);
        chatSend403.setSingleLine(false);
        chatSend403.setPaddingRelative(dp(12),dp(8),dp(12),dp(8));
        chatSend403.setBackground(roundStrokeBg(cSubBg, cCardBorder, 12));
        chatSend403.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        chatSend403.setVisibility(View.GONE);
        LinearLayout.LayoutParams errorLp=new LinearLayout.LayoutParams(-1,-2);
        errorLp.topMargin=dp(6);
        chatInputBar.addView(chatSend403,errorLp);

        page.addView(chatInputBar);
        return page;
    }

    // ===================== PAGE 3: NEW TICKET COMPOSER =====================
    private LinearLayout buildNewTicketPage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(cBg);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(14), dp(20), dp(10));
        bar.addView(makeCircleIconBtn("←", 20, v -> showListPage()), new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(tr("새 버그 리포트 / 문의"));
        tvTitle.setTextSize(19.5f);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(cTextPrimary);
        LinearLayout titleBox=new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setPadding(dp(12), 0, 0, 0);
        titleBox.addView(tvTitle);
        tvNewOtaSubtitle=new TextView(this);
        tvNewOtaSubtitle.setSingleLine(false);
        tvNewOtaSubtitle.setText(OtaLocalVersion.header(this,installedOta)+"\n"+BugReportMeta.uiSummaryLine(this));
        tvNewOtaSubtitle.setTextColor(cTextSecondary);
        tvNewOtaSubtitle.setTextSize(12);
        titleBox.addView(tvNewOtaSubtitle);
        bar.addView(titleBox,new LinearLayout.LayoutParams(0,-2,1));
        page.addView(bar);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        FrameLayout outer = new FrameLayout(this);
        outer.setPadding(dp(20), dp(8), dp(20), dp(28));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                getResources().getConfiguration().screenWidthDp > 780 ? dp(740) : FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;

        // Group 1 card: category + author + symptom
        LinearLayout formCard = new LinearLayout(this);
        formCard.setOrientation(LinearLayout.VERTICAL);
        formCard.setBackground(roundStrokeBg(cCard, cCardBorder, 21));
        formCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams fcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        fcLp.bottomMargin = dp(14);

        // Category label + chips
        formCard.addView(makeSectionLabel(tr("카테고리 선택")));
        android.widget.GridLayout categoryGrid = new android.widget.GridLayout(this);
        categoryGrid.setColumnCount(2);
        categoryGrid.setPadding(0, 0, 0, dp(10));
        for (int i = 0; i < CATEGORIES.length; i++) {
            final String cat = CATEGORIES[i];
            TextView chip = new TextView(this);
            chip.setText(tr(cat));
            chip.setTag(cat);
            chip.setTextSize(13);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            chip.setOnClickListener(v -> {
                selectedCategory = cat;
                refreshCategoryChips();
            });
            android.widget.GridLayout.LayoutParams clp = new android.widget.GridLayout.LayoutParams(
                    android.widget.GridLayout.spec(i / 2), android.widget.GridLayout.spec(i % 2, 1f));
            clp.width = 0;
            clp.rightMargin = dp(8);
            clp.bottomMargin = dp(8);
            categoryChips.add(chip);
            categoryGrid.addView(chip, clp);
        }
        formCard.addView(categoryGrid, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        refreshCategoryChips();

        // Nickname
        formCard.addView(makeSectionLabel(tr("작성자 / 닉네임 (선택)")));
        etNewNick = new EditText(this);
        etNewNick.setHint(tr("비워두면 '익명'으로 전송"));
        etNewNick.setHintTextColor(cTextSecondary);
        etNewNick.setTextColor(cTextPrimary);
        etNewNick.setTextSize(14.5f);
        etNewNick.setSingleLine(true);
        etNewNick.setBackground(roundStrokeBg(cBg, cCardBorder, 14));
        etNewNick.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nLp.bottomMargin = dp(14);
        formCard.addView(etNewNick, nLp);

        // Symptom text
        formCard.addView(makeSectionLabel(tr("증상 / 문의 내용")));
        etNewSymptom = new EditText(this);
        etNewSymptom.setHint(tr("어떤 상황에서 문제가 발생하는지 자세히 적어주세요.\n(전송 후 채팅방에서 사진·추가 대화도 이어갈 수 있습니다)"));
        etNewSymptom.setHintTextColor(cTextSecondary);
        etNewSymptom.setTextColor(cTextPrimary);
        etNewSymptom.setTextSize(14.5f);
        etNewSymptom.setMinLines(5);
        etNewSymptom.setGravity(Gravity.TOP | Gravity.START);
        etNewSymptom.setBackground(roundStrokeBg(cBg, cCardBorder, 14));
        etNewSymptom.setPadding(dp(14), dp(12), dp(14), dp(12));
        formCard.addView(etNewSymptom, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        body.addView(formCard, fcLp);

        // Photo attach button + preview
        LinearLayout attachCard = new LinearLayout(this);
        attachCard.setOrientation(LinearLayout.VERTICAL);
        attachCard.setBackground(roundStrokeBg(cCard, cCardBorder, 21));
        attachCard.setPadding(dp(18), dp(16), dp(18), dp(16));

        LinearLayout photoRow = new LinearLayout(this);
        photoRow.setOrientation(LinearLayout.HORIZONTAL);
        photoRow.setGravity(Gravity.CENTER_VERTICAL);
        Button btnPickPhoto = new Button(this);
        btnPickPhoto.setText(tr("📷 사진 / 스크린샷 첨부"));
        btnPickPhoto.setAllCaps(false);
        btnPickPhoto.setTextSize(13.5f);
        btnPickPhoto.setTextColor(cSubText);
        btnPickPhoto.setBackground(roundStrokeBg(cSubBg, cCardBorder, 14));
        btnPickPhoto.setStateListAnimator(null);
        btnPickPhoto.setPadding(dp(14), dp(6), dp(14), dp(6));
        btnPickPhoto.setOnClickListener(v -> pickImage(REQ_PICK_IMAGE_NEW));
        photoRow.addView(btnPickPhoto, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)));
        attachCard.addView(photoRow);

        newImgPreviewRow = new LinearLayout(this);
        newImgPreviewRow.setOrientation(LinearLayout.HORIZONTAL);
        newImgPreviewRow.setGravity(Gravity.CENTER_VERTICAL);
        newImgPreviewRow.setPadding(0, dp(10), 0, 0);
        newImgPreviewRow.setVisibility(View.GONE);
        ivNewImgThumb = new ImageView(this);
        ivNewImgThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams ntLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        ntLp.rightMargin = dp(10);
        newImgPreviewRow.addView(ivNewImgThumb, ntLp);
        tvNewImgLabel = new TextView(this);
        tvNewImgLabel.setTextColor(cTextPrimary);
        tvNewImgLabel.setTextSize(13);
        newImgPreviewRow.addView(tvNewImgLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        newImgPreviewRow.addView(makeIconBtn("✕", 16, v -> {
            pendingNewImageUri = null;
            updateNewImagePreview();
        }));
        attachCard.addView(newImgPreviewRow);

        cbNewIncludeLogs = new CheckBox(this);
        cbNewIncludeLogs.setText(ReportWords.tr("시스템·커널 로그 첨부 (개인정보 포함 가능, 단순 문의는 체크 해제)"));
        cbNewIncludeLogs.setChecked(true);
        cbNewIncludeLogs.setTextColor(cTextPrimary);
        cbNewIncludeLogs.setTextSize(13.5f);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = dp(10);
        attachCard.addView(cbNewIncludeLogs, cbLp);
        cbNewBootReport = createBootReportConsent();
        attachCard.addView(cbNewBootReport, new LinearLayout.LayoutParams(-1,-2));
        newPenDiagnosticButton = createPenDiagnosticButton();
        newPenDiagnosticButton.setText(newDiagnosticLabel(NewInquiryDiagnosticActions.Label.PEN));
        newPenDiagnosticButton.setOnClickListener(this::showNewInquiryPenMenu);
        newDiagnosticButton = new Button(this);
        newDiagnosticButton.setText(newDiagnosticLabel(NewInquiryDiagnosticActions.Label.DEVICE));
        newDiagnosticButton.setOnClickListener(v->showGeneralDiagnostic());
        styleNewDiagnosticButton(newPenDiagnosticButton,false);
        styleNewDiagnosticButton(newDiagnosticButton,false);
        LinearLayout newDiagnostics = newInquiryDiagnosticRow(newPenDiagnosticButton,newDiagnosticButton);
        LinearLayout.LayoutParams newDiagnosticRowParams = new LinearLayout.LayoutParams(-1,-2);
        newDiagnosticRowParams.topMargin=dp(8);
        attachCard.addView(newDiagnostics,newDiagnosticRowParams);

        LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        acLp.bottomMargin = dp(18);
        body.addView(attachCard, acLp);

        tvNewProgress = new TextView(this);
        tvNewProgress.setTextSize(13);
        tvNewProgress.setTextColor(cAccentText);
        tvNewProgress.setGravity(Gravity.CENTER);
        tvNewProgress.setVisibility(View.GONE);
        tvNewProgress.setPadding(0, 0, 0, dp(10));
        body.addView(tvNewProgress);

        btnNewSubmit = new Button(this);
        btnNewSubmit.setText(tr("전송하고 채팅방 열기"));
        btnNewSubmit.setAllCaps(false);
        btnNewSubmit.setTextSize(15.5f);
        btnNewSubmit.setTypeface(Typeface.DEFAULT_BOLD);
        btnNewSubmit.setTextColor(Color.WHITE);
        btnNewSubmit.setBackground(roundBg(cAccent, 999));
        btnNewSubmit.setStateListAnimator(null);
        btnNewSubmit.setOnClickListener(v -> submitNewTicket());
        body.addView(btnNewSubmit, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50)));

        outer.addView(body, colLp);
        scroll.addView(outer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
        page.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return page;
    }

    // ===================== NAVIGATION & RENDERING =====================
    private void showListPage() {
        resetRemotePen();
        currentPage = 0;
        downloads.bind("");
        resetGeneralDraft();
        activeTicket = null;
        main.removeCallbacks(chatPollRunnable);
        pageList.setVisibility(View.VISIBLE);
        pageChat.setVisibility(View.GONE);
        pageNew.setVisibility(View.GONE);
        tickets = BugReplyManager.loadTickets(this);
        renderTicketList();
    }

    private void showNewTicketPage() {
        resetRemotePen();
        currentPage = 2;
        downloads.bind("");
        resetGeneralDraft();
        main.removeCallbacks(chatPollRunnable);
        pendingNewImageUri = null;
        etNewSymptom.setText("");
        cbNewIncludeLogs.setChecked(true);
        tvNewProgress.setVisibility(View.GONE);
        btnNewSubmit.setEnabled(true);
        updateNewImagePreview();
        pageList.setVisibility(View.GONE);
        pageChat.setVisibility(View.GONE);
        pageNew.setVisibility(View.VISIBLE);
    }

    private void openChat(BugReplyManager.Ticket t) {
        resetRemotePen();
        currentPage = 1;
        clearChatSend403();
        resetGeneralDraft();
        activeTicket = t;
        downloads.bind(t.ticketId);
        pendingChatImageUri = null;
        chatIncludeLogs = false;
        etChatInput.setText("");
        updateChatAttachPreview();
        updateChatLogToggleStyle();

        pageList.setVisibility(View.GONE);
        pageNew.setVisibility(View.GONE);
        pageChat.setVisibility(View.VISIBLE);

        BugReplyManager.ReplyInfo r = replies.get(t.ticketId);
        if (r != null) {
            BugReplyManager.markTicketReplySeen(this, t.ticketId, r);
            if (r.isClosed()) {
                BugReplyManager.updateTicketClosed(this, t.ticketId, true);
                t.closed = true;
            }
        }
        renderChatRoom();
        main.removeCallbacks(chatPollRunnable);
        main.postDelayed(chatPollRunnable, CHAT_POLL_MS);
    }

    private void refreshServerReplies(boolean showSpinner) {
        if(showSpinner&&currentPage==1)downloads.refresh(true);
        if (showSpinner && listSpinner != null) listSpinner.setVisibility(View.VISIBLE);
        io.execute(() -> {
            try {
                Map<String, BugReplyManager.ReplyInfo> fetched = BugReplyManager.fetchReplies();
                main.post(() -> {
                    if (listSpinner != null) listSpinner.setVisibility(View.GONE);
                    if (fetched != null) {
                        replies = fetched;
                    }
                    BugReplyManager.mergePushCache(this, replies);
                    // Sync closed state into local storage
                    for (BugReplyManager.Ticket t : BugReplyManager.loadTickets(this)) {
                        BugReplyManager.ReplyInfo r = replies.get(t.ticketId);
                        if (r != null && r.isClosed() != t.closed) {
                            BugReplyManager.updateTicketClosed(this, t.ticketId, r.isClosed());
                        }
                    }
                    tickets = BugReplyManager.loadTickets(this);
                    if (currentPage == 0) {
                        renderTicketList();
                    } else if (currentPage == 1 && activeTicket != null) {
                        BugReplyManager.Ticket fresh = BugReplyManager.findTicket(this, activeTicket.ticketId);
                        if (fresh != null) activeTicket = fresh;
                        BugReplyManager.ReplyInfo r = replies.get(activeTicket.ticketId);
                        if (r != null) BugReplyManager.markTicketReplySeen(this, activeTicket.ticketId, r);
                        renderChatRoom();
                    }
                });
            } catch (Throwable ignored) {
                main.post(() -> {
                    if (listSpinner != null) listSpinner.setVisibility(View.GONE);
                });
            }
        });
    }

    private void renderTicketList() {
        listContainer.removeAllViews();
        int unread = BugReplyManager.countUnreadReplies(tickets, replies);
        String summaryLine = OtaLocalVersion.header(this, installedOta) + " · " + (tickets.isEmpty()
                ? tr("제출한 문의가 없습니다")
                : (UiText.format("총 %1$d건", tickets.size()) + (unread > 0 ? UiText.format(" · 새 답변 %1$d건", unread) : "")));
        tvListSubtitle.setSingleLine(false);
        tvListSubtitle.setText(summaryLine + "\n" + BugReportMeta.uiSummaryLine(this));

        // Signature KernelPanel concentric-ring gradient hero banner
        LinearLayout heroBanner = new LinearLayout(this) {
            @Override protected void dispatchDraw(android.graphics.Canvas c) {
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(0x24FFFFFF);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(dp(1));
                float edge = getWidth() - dp(10), cy = getHeight() * 0.5f;
                for (int i = 0; i < 5; i++) c.drawCircle(edge, cy, dp(30 + 14 * i), p);
                super.dispatchDraw(c);
            }
        };
        heroBanner.setOrientation(LinearLayout.HORIZONTAL);
        heroBanner.setGravity(Gravity.CENTER_VERTICAL);
        heroBanner.setPadding(dp(20), dp(20), dp(18), dp(20));
        GradientDrawable heroGrad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF234397, 0xFF2860BA, 0xFF117983});
        heroGrad.setCornerRadius(dp(22));
        heroBanner.setBackground(heroGrad);
        heroBanner.setClipToOutline(true);
        heroBanner.setElevation(dp(3));

        LinearLayout heroInfo = new LinearLayout(this);
        heroInfo.setOrientation(LinearLayout.VERTICAL);

        TextView heroKicker = new TextView(this);
        heroKicker.setText(summaryLine);
        heroKicker.setTextSize(12.5f);
        heroKicker.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heroKicker.setTextColor(0xFFDCEBFF);
        heroInfo.addView(heroKicker);

        TextView heroTitle = new TextView(this);
        heroTitle.setText(ReportWords.tr("실시간 문의 · 답장"));
        heroTitle.setTextSize(21);
        heroTitle.setTypeface(Typeface.DEFAULT_BOLD);
        heroTitle.setTextColor(Color.WHITE);
        heroTitle.setPadding(0, dp(4), 0, dp(4));
        heroInfo.addView(heroTitle);

        TextView heroMeta = new TextView(this);
        heroMeta.setText(BugReportMeta.uiSummaryLine(this));
        heroMeta.setTextSize(12);
        heroMeta.setTextColor(0xFFE6F0FF);
        heroInfo.addView(heroMeta);

        heroBanner.addView(heroInfo, new LinearLayout.LayoutParams(0, -2, 1f));

        Button btnHeroNew = new Button(this);
        btnHeroNew.setText(tr("+ 새 문의"));
        btnHeroNew.setAllCaps(false);
        btnHeroNew.setTextSize(13.5f);
        btnHeroNew.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnHeroNew.setTextColor(0xFF163A84);
        btnHeroNew.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x33163A84), roundBg(Color.WHITE, 999), null));
        btnHeroNew.setPadding(dp(18), dp(8), dp(18), dp(8));
        btnHeroNew.setMinimumHeight(dp(42));
        btnHeroNew.setMinHeight(dp(42));
        btnHeroNew.setStateListAnimator(null);
        btnHeroNew.setOnClickListener(v -> showNewTicketPage());
        LinearLayout.LayoutParams heroBtnLp = new LinearLayout.LayoutParams(-2, dp(42));
        heroBtnLp.setMarginStart(dp(12));
        heroBanner.addView(btnHeroNew, heroBtnLp);

        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, -2);
        heroLp.bottomMargin = dp(14);
        listContainer.addView(heroBanner, heroLp);

        if (tickets.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(roundStrokeBg(cCard, cCardBorder, 21));
            empty.setPadding(dp(24), dp(42), dp(24), dp(42));

            TextView tv1 = new TextView(this);
            tv1.setText(tr("💬 아직 등록된 문의가 없습니다"));
            tv1.setTextSize(16.5f);
            tv1.setTypeface(Typeface.DEFAULT_BOLD);
            tv1.setTextColor(cTextPrimary);
            tv1.setGravity(Gravity.CENTER);
            empty.addView(tv1);

            TextView tv2 = new TextView(this);
            tv2.setText(tr("버그 제보나 궁금한 점을 남기면\n채팅방처럼 개발자와 사진·로그를 주고받을 수 있습니다."));
            tv2.setTextSize(13.5f);
            tv2.setTextColor(cTextSecondary);
            tv2.setGravity(Gravity.CENTER);
            tv2.setLineSpacing(dp(3), 1f);
            tv2.setPadding(0, dp(8), 0, dp(22));
            empty.addView(tv2);

            Button btnStart = new Button(this);
            btnStart.setText(tr("+ 첫 버그 리포트 / 문의 작성"));
            btnStart.setAllCaps(false);
            btnStart.setTextSize(14.5f);
            btnStart.setTypeface(Typeface.DEFAULT_BOLD);
            btnStart.setTextColor(Color.WHITE);
            btnStart.setBackground(roundBg(cAccent, 999));
            btnStart.setStateListAnimator(null);
            btnStart.setPadding(dp(22), dp(8), dp(22), dp(8));
            btnStart.setOnClickListener(v -> showNewTicketPage());
            empty.addView(btnStart, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(46)));
            listContainer.addView(empty);
            return;
        }

        for (BugReplyManager.Ticket t : tickets) {
            BugReplyManager.ReplyInfo r = replies.get(t.ticketId);
            boolean isClosed = t.closed || (r != null && r.isClosed());
            boolean isUnread = BugReplyManager.isUnread(t, r);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(roundStrokeBg(cCard, isUnread ? cAccent : cCardBorder, 21));
            card.setPadding(dp(18), dp(16), dp(18), dp(16));
            card.setOnClickListener(v -> openChat(t));

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView tvId = new TextView(this);
            tvId.setText("#" + t.ticketId + "  ·  " + tr(t.category));
            tvId.setTextSize(15);
            tvId.setTypeface(Typeface.DEFAULT_BOLD);
            tvId.setTextColor(cTextPrimary);
            topRow.addView(tvId, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView badge = new TextView(this);
            badge.setTextSize(11.5f);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setPadding(dp(10), dp(4), dp(10), dp(4));
            if (isClosed) {
                badge.setText(tr("종료됨"));
                badge.setTextColor(cClosedText);
                badge.setBackground(roundBg(cClosedBg, 999));
            } else if (isUnread) {
                badge.setText(tr("새 답변"));
                badge.setTextColor(cUnreadText);
                badge.setBackground(roundBg(cUnreadBg, 999));
            } else if (r != null && !r.history.isEmpty()) {
                badge.setText(tr("답변 완료"));
                badge.setTextColor(cDoneText);
                badge.setBackground(roundBg(cDoneBg, 999));
            } else {
                badge.setText(tr("진행중"));
                badge.setTextColor(cTextSecondary);
                badge.setBackground(roundBg(cSubBg, 999));
            }
            topRow.addView(badge);
            card.addView(topRow);

            String lastPreview = t.symptom;
            if (r != null && r.reply != null && !r.reply.isEmpty()) {
                lastPreview = tr("개발자: ") + r.reply;
            } else if (!t.followUps.isEmpty()) {
                BugReplyManager.UserMessage lastM = t.followUps.get(t.followUps.size() - 1);
                lastPreview = !lastM.text.isEmpty() ? lastM.text : tr("(사진/로그 첨부)");
            }
            if (lastPreview == null || lastPreview.isEmpty()) lastPreview = tr("(사진/로그 첨부)");

            TextView tvPrev = new TextView(this);
            tvPrev.setText(HtmlText.plain(lastPreview));
            tvPrev.setTextSize(13.5f);
            tvPrev.setTextColor(cTextSecondary);
            tvPrev.setMaxLines(2);
            tvPrev.setEllipsize(TextUtils.TruncateAt.END);
            tvPrev.setPadding(0, dp(7), 0, dp(7));
            card.addView(tvPrev);

            TextView tvMeta = new TextView(this);
            tvMeta.setText(t.sentAt + "  ·  " + t.installedVersion);
            tvMeta.setTextSize(11.5f);
            tvMeta.setTextColor(cTextSecondary);
            card.addView(tvMeta);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(12);
            listContainer.addView(card, lp);
        }
    }

    private static class ChatItem {
        boolean isDev;
        String text;
        String time;
        boolean withLogs;
        String localImageName;
        String remoteImageUrl;
        int order;
    }

    private void renderChatRoom() {
        if (activeTicket == null) return;
        BugReplyManager.ReplyInfo r = replies.get(activeTicket.ticketId);
        boolean isClosed = activeTicket.closed || (r != null && r.isClosed());

        tvChatTitle.setText("#" + activeTicket.ticketId + " · " + tr(activeTicket.category));
        if (isClosed) {
            tvChatBadge.setText(tr("종료됨"));
            tvChatBadge.setTextColor(cClosedText);
            tvChatBadge.setBackground(roundBg(cClosedBg, 999));
            chatInputBar.setVisibility(View.GONE);
            chatAttachPreview.setVisibility(View.GONE);
            chatFilePreview.setVisibility(View.GONE);
            chatClosedBanner.setVisibility(View.VISIBLE);
        } else {
            tvChatBadge.setText(tr("진행중"));
            tvChatBadge.setTextColor(cDoneText);
            tvChatBadge.setBackground(roundBg(cDoneBg, 999));
            chatClosedBanner.setVisibility(View.GONE);
            chatInputBar.setVisibility(View.VISIBLE);
            updateChatAttachPreview();
            updateChatFilePreview();
        }

        List<ChatItem> items = new ArrayList<>();
        int seq = 0;

        // Initial user ticket message
        ChatItem first = new ChatItem();
        first.isDev = false;
        first.text = activeTicket.symptom;
        first.time = activeTicket.sentAt != null ? activeTicket.sentAt : "";
        first.withLogs = activeTicket.withLogs;
        first.localImageName = activeTicket.imageName;
        first.order = seq++;
        items.add(first);

        // User follow-ups
        for (BugReplyManager.UserMessage m : activeTicket.followUps) {
            ChatItem ci = new ChatItem();
            ci.isDev = false;
            ci.text = m.text;
            ci.time = m.sentAt != null ? m.sentAt : "";
            ci.withLogs = m.withLogs;
            ci.localImageName = m.imageName;
            ci.order = seq++;
            items.add(ci);
        }

        // Developer replies from GitHub / Discord bot
        if (r != null) {
            for (BugReplyManager.DevReplyItem di : r.history) {
                ChatItem ci = new ChatItem();
                ci.isDev = true;
                ci.text = di.reply;
                ci.time = di.repliedAt != null ? di.repliedAt : "";
                ci.remoteImageUrl = di.imageUrl;
                ci.order = seq++;
                items.add(ci);
            }
        }

        Collections.sort(items, new Comparator<ChatItem>() {
            @Override
            public int compare(ChatItem a, ChatItem b) {
                if (!a.time.isEmpty() && !b.time.isEmpty()) {
                    int c = a.time.compareTo(b.time);
                    if (c != 0) return c;
                }
                return Integer.compare(a.order, b.order);
            }
        });

        chatMessagesBox.removeAllViews();

        // Info header chip
        TextView infoChip = new TextView(this);
        infoChip.setText(tr("티켓 #") + activeTicket.ticketId + " · " + activeTicket.nickname + " · " + OtaLocalVersion.header(this,installedOta));
        infoChip.setTextSize(11.5f);
        infoChip.setTextColor(cTextSecondary);
        infoChip.setGravity(Gravity.CENTER);
        infoChip.setBackground(roundBg(cSubBg, 12));
        infoChip.setPadding(dp(12), dp(5), dp(12), dp(5));
        LinearLayout.LayoutParams icLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        icLp.gravity = Gravity.CENTER_HORIZONTAL;
        icLp.bottomMargin = dp(14);
        chatMessagesBox.addView(infoChip, icLp);

        for (ChatItem ci : items) {
            chatMessagesBox.addView(buildBubbleView(ci));
        }

        if (isClosed) {
            TextView closedPill = new TextView(this);
            closedPill.setText(tr("— 개발자가 이 문의를 종료했습니다 —"));
            closedPill.setTextSize(12);
            closedPill.setTextColor(cClosedText);
            closedPill.setGravity(Gravity.CENTER);
            closedPill.setPadding(0, dp(10), 0, dp(6));
            chatMessagesBox.addView(closedPill);
        }

        chatScroll.post(() -> chatScroll.scrollTo(0, chatMessagesBox.getHeight()));
    }

    private View buildBubbleView(ChatItem ci) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(ci.isDev ? Gravity.START : Gravity.END);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.bottomMargin = dp(10);
        row.setLayoutParams(rowLp);

        if (ci.isDev) {
            TextView lbl = new TextView(this);
            lbl.setText(tr("개발자"));
            lbl.setTextSize(11.5f);
            lbl.setTypeface(Typeface.DEFAULT_BOLD);
            lbl.setTextColor(cTextSecondary);
            lbl.setPadding(dp(4), 0, 0, dp(3));
            row.addView(lbl);
        }

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setBackground(ci.isDev
                ? roundStrokeBg(cBubbleDev, cCardBorder, 18)
                : roundBg(cBubbleMine, 18));
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));

        int maxW = Math.round(getResources().getDisplayMetrics().widthPixels * 0.74f);

        // Sent and received thumbnails use the same bounded photo pipeline.
        if (ci.localImageName != null && !ci.localImageName.isEmpty()) {
            File picture = ChatPhotoRules.local(BugReplyManager.getBugImagesDir(),ci.localImageName);
            if (picture!=null) addPhotoBubble(bubble,maxW,220,picture,null);
        }
        URL received = ChatPhotoRules.remote(ci.remoteImageUrl);
        if (received!=null) addPhotoBubble(bubble,maxW,240,null,received);

        if (ci.withLogs) {
            TextView logTag = new TextView(this);
            logTag.setText(tr("📋 시스템 로그 ZIP 첨부됨"));
            logTag.setTextSize(11.5f);
            logTag.setTypeface(Typeface.DEFAULT_BOLD);
            logTag.setTextColor(ci.isDev ? cAccentText : Color.parseColor("#DCEBFF"));
            logTag.setPadding(0, 0, 0, dp(4));
            bubble.addView(logTag, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        DiagRequestHelper.ParsedRequest diagReq = ci.isDev ? DiagRequestHelper.parse(ci.text) : null;
        String displayText = (diagReq != null) ? diagReq.cleanText : (ci.text != null ? ci.text.trim() : "");
        if (!displayText.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setTextSize(14.5f);
            tv.setLineSpacing(dp(3), 1.0f);
            tv.setTextColor(ci.isDev ? cTextPrimary : Color.WHITE);
            tv.setMaxWidth(maxW);
            tv.setTextIsSelectable(true);
            HtmlText.apply(tv, displayText, ci.isDev ? cAccentText : Color.parseColor("#E0F2FE"));
            bubble.addView(tv, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }

        if (diagReq != null) {
            addDiagActionRow(bubble, maxW, diagReq);
        }

        row.addView(bubble, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (ci.time != null && !ci.time.isEmpty()) {
            TextView tm = new TextView(this);
            tm.setText(ci.time);
            tm.setTextSize(10.5f);
            tm.setTextColor(cTextSecondary);
            tm.setGravity(ci.isDev ? Gravity.START : Gravity.END);
            tm.setPadding(dp(4), dp(3), dp(4), 0);
            LinearLayout.LayoutParams tmLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            tmLp.gravity = ci.isDev ? Gravity.START : Gravity.END;
            row.addView(tm, tmLp);
        }
        return row;
    }

    private void addPhotoBubble(LinearLayout bubble,int maxW,int maxHeight,File local,URL remote) {
        ImageView thumb=new ImageView(this);
        thumb.setAdjustViewBounds(true);
        thumb.setMaxWidth(Math.max(dp(64),maxW-dp(26)));
        thumb.setMaxHeight(dp(maxHeight));
        thumb.setMinimumWidth(dp(72));
        thumb.setMinimumHeight(dp(52));
        thumb.setScaleType(ImageView.ScaleType.FIT_CENTER);
        thumb.setContentDescription(ChatPhotoViewer.label(this,false));
        thumb.setFocusable(true);
        final String key=local!=null ? "file:"+local.getPath()+":"+local.lastModified() : "url:"+remote.toExternalForm();
        thumb.setOnClickListener(v -> {
            Bitmap cached=photoThumbs.get(key);
            if (cached==null && thumb.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)
                cached=((android.graphics.drawable.BitmapDrawable) thumb.getDrawable()).getBitmap();
            ChatPhotoViewer.open(this,local,remote,cached);
        });
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
        lp.bottomMargin=dp(6);
        bubble.addView(thumb,lp);
        Bitmap cached=photoThumbs.get(key);
        if (cached!=null) { thumb.setImageBitmap(cached); return; }
        java.lang.ref.WeakReference<ImageView> reference=new java.lang.ref.WeakReference<>(thumb);
        photoIo.execute(()->{
            Bitmap decoded=null;
            try { decoded=ChatPhotoViewer.load(local,remote,false); } catch (IOException | RuntimeException ignored) {}
            Bitmap found=decoded;
            if (found==null) return;
            main.post(()->{
                if (isFinishing() || isDestroyed()) return;
                photoThumbs.put(key,found);
                ImageView target=reference.get();
                if (target!=null && target.isAttachedToWindow()) target.setImageBitmap(found);
            });
        });
    }

    // ===================== ACTIONS =====================
    private void pickImage(int reqCode) {
        if (reqCode == REQ_PICK_IMAGE_CHAT && sending) return;
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(Intent.createChooser(i, tr("사진 선택")), reqCode);
        } catch (Throwable t) {
            Toast.makeText(this, tr("갤러리를 열 수 없습니다."), Toast.LENGTH_SHORT).show();
        }
    }

    private void pickChatFile() {
        if (sending || currentPage != 1 || isActiveTicketClosed() || chatFilePickerScope != null
                || draftScope.equals(chatFileLoadingScope)) return;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("*/*");
        chatFilePickerScope = draftScope;
        try {
            startActivityForResult(picker, REQ_PICK_FILE_CHAT);
        } catch (android.content.ActivityNotFoundException | SecurityException error) {
            chatFilePickerScope = null;
            Toast.makeText(this, LocalDiagnosticActivity.text(this,
                    "파일 선택기를 열 수 없습니다.", "Could not open the file picker."), Toast.LENGTH_SHORT).show();
        }
    }

    private void applyPickedChatFile(int resultCode, Intent data) {
        String scope = chatFilePickerScope;
        chatFilePickerScope = null;
        if (resultCode != RESULT_OK || data == null || !canEditChatFile(scope)) return;
        Uri uri = data.getData();
        if (uri == null || !"content".equals(uri.getScheme())) return;
        chatFileLoadingScope = scope;
        updateChatFilePreview();
        io.execute(() -> {
            String name;
            try {
                name = ChatFileBundle.name(this, uri);
            } catch (RuntimeException error) {
                name = null;
            }
            String pickedName = name;
            main.post(() -> {
                if (!scope.equals(chatFileLoadingScope)) return;
                chatFileLoadingScope = null;
                if (isFinishing() || isDestroyed()) return;
                if (canEditChatFile(scope)) {
                    if (pickedName == null) {
                        Toast.makeText(this, LocalDiagnosticActivity.text(this,
                                "파일을 읽을 수 없습니다.", "Could not read the file."), Toast.LENGTH_SHORT).show();
                    } else {
                        pendingChatFile = uri;
                        pendingChatFileName = pickedName;
                    }
                }
                updateChatFilePreview();
            });
        });
    }

    private boolean canEditChatFile(String scope) {
        return scope != null && scope.equals(draftScope) && currentPage == 1
                && !sending && !isActiveTicketClosed();
    }

    private void clearChatFile() {
        pendingChatFile = null;
        pendingChatFileName = null;
        updateChatFilePreview();
    }

    private void updateChatFilePreview() {
        boolean loading = draftScope != null && draftScope.equals(chatFileLoadingScope);
        chatFilePreview.setVisibility(pendingChatFile != null && !isActiveTicketClosed() ? View.VISIBLE : View.GONE);
        chatFileLabel.setText(pendingChatFileName);
        btnChatFile.setEnabled(!sending && !loading);
        btnClearChatFile.setEnabled(!sending && !loading);
        btnChatSend.setEnabled(!loading);
        updateChatLongMessageNotice(etChatInput.getText().toString());
    }

    private void updateChatLongMessageNotice(String text) {
        chatLongMessageNotice.setVisibility(ChatMessage.needsFile(text, pendingChatFileName)
                ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_FILE_CHAT) {
            applyPickedChatFile(resultCode, data);
            return;
        }
        if(requestCode==REQ_DIAGNOSTIC) {
            if(!sending && resultCode==RESULT_OK && data!=null && draftScope!=null
                  && draftScope.equals(data.getStringExtra(LocalDiagnosticActivity.SCOPE))
                  && (currentPage==2 || currentPage==1&&activeTicket!=null&&!activeTicket.closed)) {
                LocalDiagnosticChatZip.Attachment attach=LocalDiagnosticStore.take(this,draftScope,
                    data.getStringExtra(LocalDiagnosticActivity.DIGEST));
                if(attach==null){Toast.makeText(this,LocalDiagnosticActivity.text(this,"진단이 바뀌었거나 만료되었습니다. 결과를 다시 확인해 주세요.","Diagnostic changed or expired. Review it again."), Toast.LENGTH_LONG).show();}
                if(attach!=null){
                    if(currentPage==2)newDiagnostic=attach;else chatDiagnostic=attach;
                    updateGeneralDiagnostic();
                    Toast.makeText(this,LocalDiagnosticActivity.text(this,
                        "기기 진단만 로그로 첨부합니다. 일반·펜 로그는 함께 보내지 않습니다.",
                        "Only device diagnostics will be attached as logs. Standard and separate pen logs will not be sent."),
                        Toast.LENGTH_LONG).show();
                }
            }
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_PICK_IMAGE_NEW) {
            pendingNewImageUri = uri;
            updateNewImagePreview();
        } else if (requestCode == REQ_PICK_IMAGE_CHAT && !sending) {
            pendingChatImageUri = uri;
            updateChatAttachPreview();
        }
    }

    private void updateNewImagePreview() {
        if (pendingNewImageUri == null) {
            newImgPreviewRow.setVisibility(View.GONE);
            ivNewImgThumb.setImageDrawable(null);
            return;
        }
        newImgPreviewRow.setVisibility(View.VISIBLE);
        tvNewImgLabel.setText(tr("사진이 첨부되었습니다"));
        ivNewImgThumb.setImageURI(pendingNewImageUri);
    }

    private void updateChatAttachPreview() {
        if (pendingChatImageUri == null) {
            chatAttachPreview.setVisibility(View.GONE);
            ivChatAttachThumb.setImageDrawable(null);
            return;
        }
        chatAttachPreview.setVisibility(View.VISIBLE);
        tvChatAttachLabel.setText(tr("사진 1장 첨부됨 (전송 시 함께 업로드)"));
        ivChatAttachThumb.setImageURI(pendingChatImageUri);
    }

    private void addChatAction(LinearLayout row,TextView button,boolean last) {
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);
        if(!last)lp.setMarginEnd(dp(6));
        button.setGravity(Gravity.CENTER);button.setTextSize(12);button.setAllCaps(false);
        button.setIncludeFontPadding(false);button.setPadding(dp(4),0,dp(4),0);
        button.setMinWidth(0);button.setMinimumWidth(0);
        button.setMinHeight(0);button.setMinimumHeight(0);
        button.setMaxLines(2);button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(button,lp);
    }
    private String newDiagnosticLabel(NewInquiryDiagnosticActions.Label label) {
        return NewInquiryDiagnosticActions.label(label,
            UiText.language(getApplicationContext().getResources().getConfiguration().getLocales().get(0)));
    }
    private void styleNewDiagnosticButton(TextView button,boolean ready) {
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setMinWidth(0);button.setMinimumWidth(0);
        button.setMinHeight(dp(48));button.setMinimumHeight(dp(48));
        button.setPaddingRelative(dp(12),dp(9),dp(12),dp(9));
        button.setTextColor(ready?cAccentText:cTextPrimary);
        android.content.res.ColorStateList pressed=android.content.res.ColorStateList.valueOf(dark?0x38abc5ff:0x251d4ed8);
        button.setBackground(new android.graphics.drawable.RippleDrawable(pressed,
            roundStrokeBg(cSubBg,ready?cAccent:cCardBorder,14),null));
        // Setting a background may bring themed insets: reapply the shared interior padding.
        button.setPaddingRelative(dp(12),dp(9),dp(12),dp(9));
    }
    private LinearLayout newInquiryDiagnosticRow(TextView pen,TextView general) {
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        pen.setSingleLine(false);
        general.setSingleLine(false);
        row.addView(pen,new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams next=new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT);
        next.topMargin=dp(8);
        row.addView(general,next);
        return row;
    }
    private String diagLabel(boolean attached) {
        return LocalDiagnosticActivity.text(this,attached?"진단 첨부됨":"기기 진단",attached?"Diagnostic attached":"Device diagnostics");
    }
    private CheckBox createBootReportConsent() {
        CheckBox consent=new CheckBox(this);
        consent.setText(ReportWords.tr(BootReport.CONSENT));
        consent.setTextColor(cTextPrimary);
        consent.setTextSize(13.5f);
        consent.setChecked(false);
        return consent;
    }

    private void resetGeneralDraft() {
        draftScope=java.util.UUID.randomUUID().toString();
        chatFileLoadingScope = null;
        clearChatFile();
        chatDiagnostic=null;newDiagnostic=null;
        if(cbChatBootReport!=null)cbChatBootReport.setChecked(false);
        if(cbNewBootReport!=null)cbNewBootReport.setChecked(false);
        updateGeneralDiagnostic();
    }
    private void updateGeneralDiagnostic() {
        if(cbNewIncludeLogs!=null){
            cbNewIncludeLogs.setEnabled(newDiagnostic==null);
            if(newDiagnostic!=null)cbNewIncludeLogs.setChecked(false);
        }
        if(cbNewBootReport!=null){
            cbNewBootReport.setEnabled(newDiagnostic==null);
            if(newDiagnostic!=null)cbNewBootReport.setChecked(false);
        }
        if(cbChatBootReport!=null){
            cbChatBootReport.setEnabled(!sending && chatDiagnostic==null);
            if(chatDiagnostic!=null)cbChatBootReport.setChecked(false);
        }
        if(chatDiagnostic!=null)chatIncludeLogs=false;
        if(btnChatLogToggle!=null)updateChatLogToggleStyle();
        if(newDiagnosticButton!=null){
            boolean attached=newDiagnostic!=null;
            newDiagnosticButton.setText(newDiagnosticLabel(attached?NewInquiryDiagnosticActions.Label.DEVICE_ATTACHED:NewInquiryDiagnosticActions.Label.DEVICE));
            styleNewDiagnosticButton(newDiagnosticButton,attached);
        }
        if(chatDiagnosticButton!=null) {
            chatDiagnosticButton.setText(diagLabel(chatDiagnostic!=null));
            chatDiagnosticButton.setBackground(chatDiagnostic!=null?roundBg(cAccent,14):roundStrokeBg(cSubBg,cCardBorder,14));
            chatDiagnosticButton.setTextColor(chatDiagnostic!=null?Color.WHITE:cTextPrimary);
        }
    }
    private void showGeneralDiagnostic() {
        if(sending||penDiagnosticRunning()||draftScope==null||
           (currentPage!=2 && (currentPage!=1 || activeTicket==null || activeTicket.closed)))return;
        boolean chat=currentPage==1;
        if((chat?chatDiagnostic:newDiagnostic)!=null) {
            OtaSurface.dialog(this).setTitle(diagLabel(true))
                .setMessage(LocalDiagnosticActivity.text(this,"전송 버튼을 누르면 이 문의에만 첨부됩니다.","This attachment is sent only in this draft when you tap Send."))
                .setNegativeButton(android.R.string.cancel,null)
                .setNeutralButton(LocalDiagnosticActivity.text(this,"진단만 제거","Remove diagnostic only"),(d,w)->{
                    if(chat)chatDiagnostic=null; else newDiagnostic=null;updateGeneralDiagnostic();
                })
                .setPositiveButton(LocalDiagnosticActivity.text(this,"진단 다시 열기","Open diagnostics"),(d,w)->openGeneralDiagnostic())
                .show();
        } else openGeneralDiagnostic();
    }
    private void openGeneralDiagnostic() {
        Intent i=new Intent(this,LocalDiagnosticActivity.class).putExtra(LocalDiagnosticActivity.SCOPE,draftScope);
        startActivityForResult(i,REQ_DIAGNOSTIC);
    }

    private void updateChatLogToggleStyle() {
        btnChatLogToggle.setEnabled(chatDiagnostic==null);
        if(chatDiagnostic!=null) {
            btnChatLogToggle.setText(LocalDiagnosticActivity.text(this,"진단만","Diagnostic only"));
            btnChatLogToggle.setTextColor(cTextSecondary);
            btnChatLogToggle.setBackground(roundStrokeBg(cSubBg,cCardBorder,14));
        } else if (chatIncludeLogs) {
            btnChatLogToggle.setText(tr("📋 로그 ON"));
            btnChatLogToggle.setTextColor(Color.WHITE);
            btnChatLogToggle.setBackground(roundBg(cAccent, 14));
        } else {
            btnChatLogToggle.setText(tr("📋 로그"));
            btnChatLogToggle.setTextColor(cTextSecondary);
            btnChatLogToggle.setBackground(roundStrokeBg(cSubBg, cCardBorder, 14));
        }
    }

    private void refreshCategoryChips() {
        for (TextView chip : categoryChips) {
            boolean sel = selectedCategory.equals(chip.getTag());
            chip.setTextColor(sel ? Color.WHITE : cTextPrimary);
            chip.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            chip.setBackground(sel ? roundBg(cAccent, 999) : roundStrokeBg(cBg, cCardBorder, 999));
        }
    }

    private Button createPenDiagnosticButton() {
        Button button = new Button(this);
        button.setText(tr("펜 진단"));
        button.setAllCaps(false);
        button.setOnClickListener(v -> showPenDiagnosticMenu(v));
        return button;
    }

    private void showNewInquiryPenMenu(View anchor) {
        if(currentPage!=2||sending||penDiagnosticRunning()||remotePenDialog!=null
                ||anchor!=newPenDiagnosticButton)return;
        if(newPenMenu!=null&&newPenMenu.isShowing()){newPenMenu.dismiss();return;}
        final boolean ready=remotePenReport!=null;
        String title=tr(ready?"원격 펜 로그 준비됨":"펜 진단");
        String description=ready?tr("전송을 누르면 이 문의에만 진단 결과를 첨부합니다."):null;
        String[] actions=ready?new String[]{tr("첨부 제거"),getString(android.R.string.ok)}
            :new String[]{tr("필기·근접 버튼"),tr("원격 버튼 진단"),tr("취소")};
        newPenMenu=OtaPicker.choices(this,anchor,title,description,actions,-1,i->{
                if(currentPage!=2||isFinishing()||isDestroyed()||sending||penDiagnosticRunning()
                        ||remotePenDialog!=null||anchor!=newPenDiagnosticButton)return;
                if(ready){if(i==0&&remotePenReport!=null){remotePenReport=null;updatePenDiagnosticStatus();}return;}
                if(remotePenReport!=null)return;
                if(i==0)showNearPenDiagnostic();
                else if(i==1)showRemotePenConsent();
            });
    }

    private void showPenDiagnosticMenu(View anchor) {
        if(sending || penDiagnosticRunning() || remotePenDialog!=null) return;
        if(remotePenReport!=null) {
            OtaSurface.dialog(this)
                    .setTitle(tr("원격 펜 로그 준비됨"))
                    .setMessage(tr("전송을 누르면 이 문의에만 진단 결과를 첨부합니다."))
                    .setPositiveButton(android.R.string.ok,null)
                    .setNeutralButton(tr("첨부 제거"),(d,i)->{
                        remotePenReport=null; updatePenDiagnosticStatus();
                    })
                    .show();
            return;
        }
        OtaPicker.show(this,anchor,tr("펜 진단"),new String[]{tr("필기·근접 버튼"),tr("원격 버튼 진단")},-1,i->{
            if(i==0)showNearPenDiagnostic();else showRemotePenConsent();
        });
    }

    private void showNearPenDiagnostic() {
        OtaSurface.dialog(this)
                .setTitle(tr("펜 진단 기록"))
                .setMessage(tr("기록을 시작한 뒤 30초 안에 삼성노트에서 펜을 뒷면에서 떼고, 빈 노트에 선을 그어 주세요. 펜촉을 화면 가까이 둔 채 버튼을 눌렀다 떼 주세요. 펜 입력 종류와 횟수만 기록하며 좌표값은 저장하지 않습니다."))
                .setNegativeButton(tr("취소"),null)
                .setPositiveButton(tr("기록 시작"),(d,i)->startPenDiagnostic()).show();
    }

    private void showRemotePenConsent() {
        OtaSurface.dialog(this)
                .setTitle(tr("원격 버튼 진단"))
                .setMessage(tr("이미 연결된 펜의 블루투스 채널 정보와 펜 버튼만 20초 동안 확인합니다. 블루투스 권한을 허용하지 않아도 버튼 입력 시험은 할 수 있습니다."))
                .setNegativeButton(tr("취소"),null)
                .setPositiveButton(tr("기록 시작"),(d,i)->{
                    if(android.content.pm.PackageManager.PERMISSION_GRANTED!=checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)) {
                        remotePermissionEpoch=remotePenEpoch;
                        requestPermissions(new String[]{android.Manifest.permission.BLUETOOTH_CONNECT},REQ_REMOTE_PEN_BT);
                    } else startRemotePenDiagnostic();
                }).show();
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if(requestCode==REQ_REMOTE_PEN_BT) {
            int requested=remotePermissionEpoch; remotePermissionEpoch=-1;
            if(requested==remotePenEpoch && !isFinishing() && !isDestroyed())
                startRemotePenDiagnostic();
        }
    }

    private void startRemotePenDiagnostic() {
        if(sending || penDiagnosticRunning() || remotePenDialog!=null || (currentPage!=1 && currentPage!=2)
                || (currentPage==1 && (activeTicket==null || activeTicket.closed))) return;
        final int epoch=remotePenEpoch;
        remotePenDialog=new RemotePenDiagnosticDialog(this,main,new RemotePenDiagnosticDialog.Listener(){
            @Override public void ready(String report) {
                if(epoch!=remotePenEpoch || !RemotePenReport.valid(report)) return;
                remotePenReport=report;
                // Focused attachment by default; the existing system-log toggle remains independent.
                if(currentPage==2 && cbNewIncludeLogs!=null) cbNewIncludeLogs.setChecked(false);
                if(currentPage==1) { chatIncludeLogs=false; updateChatLogToggleStyle(); }
                updatePenDiagnosticStatus();
                Toast.makeText(BugReportActivity.this,tr("원격 펜 로그 준비됨"),Toast.LENGTH_SHORT).show();
            }
            @Override public void closed() {
                if(epoch==remotePenEpoch) remotePenDialog=null;
            }
        });
        remotePenDialog.show();
    }

    @Override protected void onStop(){
        downloads.pause();
        if(newPenMenu!=null){newPenMenu.dismiss();newPenMenu=null;}
        RemotePenDiagnosticDialog d=remotePenDialog;
        remotePenDialog=null;
        if(d!=null)d.close();
        super.onStop();
    }

    private void resetRemotePen(){
        remotePenEpoch++;
        remotePermissionEpoch=-1;
        remotePenReport=null;
        RemotePenDiagnosticDialog d=remotePenDialog;remotePenDialog=null;
        if(d!=null)d.close();
        if(newPenDiagnosticButton!=null||chatPenDiagnosticButton!=null)updatePenDiagnosticStatus();
    }

    private void startPenDiagnostic() {
        if (penDiagnosticRunning()) return;
        File dir = getExternalFilesDir(null);
        if (dir == null) {
            Toast.makeText(this, tr("펜 진단 저장소를 열 수 없습니다."), Toast.LENGTH_LONG).show();
            return;
        }
        File result = new File(dir, "pen-events.txt");
        try {
            Files.deleteIfExists(result.toPath());
            Files.createFile(new File(dir, ".record-pen-diagnostic").toPath());
        } catch (IOException error) {
            Toast.makeText(this, tr("펜 진단을 시작하지 못했습니다."), Toast.LENGTH_LONG).show();
            return;
        }
        attachPenDiagnostic = true;
        penDiagnosticDeadline = android.os.SystemClock.elapsedRealtime() + 36000;
        if (cbNewIncludeLogs != null) cbNewIncludeLogs.setChecked(true);
        chatIncludeLogs = true;
        updateChatLogToggleStyle();
        Toast.makeText(this, tr("펜 기록을 시작했습니다. 삼성노트로 이동해 재현해 주세요."), Toast.LENGTH_LONG).show();
        updatePenDiagnosticStatus();
    }

    private boolean penDiagnosticRunning() {
        File dir = getExternalFilesDir(null);
        return attachPenDiagnostic && dir != null
                && !new File(dir, "pen-events.txt").isFile()
                && android.os.SystemClock.elapsedRealtime() < penDiagnosticDeadline;
    }

    private void updatePenDiagnosticStatus() {
        boolean running = penDiagnosticRunning();
        boolean nearReady = !running && remotePenReport==null && readPenDiagnostic()!=null;
        String label = running ? tr("펜 기록 중…") : (remotePenReport!=null ? tr("원격 펜 로그 준비됨")
                : (nearReady ? tr("펜 로그 준비됨") : tr("펜 진단")));
        if(newPenDiagnosticButton!=null){
            NewInquiryDiagnosticActions.Label state=running?NewInquiryDiagnosticActions.Label.PEN_RECORDING
                :remotePenReport!=null?NewInquiryDiagnosticActions.Label.PEN_REMOTE_READY
                :nearReady?NewInquiryDiagnosticActions.Label.PEN_READY:NewInquiryDiagnosticActions.Label.PEN;
            newPenDiagnosticButton.setText(newDiagnosticLabel(state));
            styleNewDiagnosticButton(newPenDiagnosticButton,!running&&(remotePenReport!=null||nearReady));
            newPenDiagnosticButton.setEnabled(!running);
        }
        if(chatPenDiagnosticButton!=null){
            chatPenDiagnosticButton.setText(label);
            chatPenDiagnosticButton.setEnabled(!running);
        }
        if (running) main.postDelayed(this::updatePenDiagnosticStatus, 1000);
        else if (attachPenDiagnostic && readPenDiagnostic() == null) {
            attachPenDiagnostic = false;
            File dir = getExternalFilesDir(null);
            if (dir != null) new File(dir, ".record-pen-diagnostic").delete();
            Toast.makeText(this, tr("펜 로그를 받지 못했습니다. 데몬 버전을 확인해 주세요."), Toast.LENGTH_LONG).show();
        }
    }

    private String readPenDiagnostic() {
        if (!attachPenDiagnostic) return null;
        File dir = getExternalFilesDir(null);
        if (dir == null) return null;
        File file = new File(dir, "pen-events.txt");
        if (!file.isFile() || file.length() > 160 * 1024) return null;
        try {
            String report = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            return report.endsWith("capture_complete=1\n") ? report : null;
        } catch (IOException error) {
            return null;
        }
    }

    private void clearAttachedPenDiagnostic() {
        attachPenDiagnostic = false;
        File dir = getExternalFilesDir(null);
        if (dir != null) new File(dir, "pen-events.txt").delete();
        updatePenDiagnosticStatus();
    }

    private void submitNewTicket() {
        if (sending || penDiagnosticRunning()) return;
        String text = etNewSymptom.getText().toString().trim();
        boolean withLogs = LocalDiagnosticChatZip.useStandardLogs(cbNewIncludeLogs.isChecked(),newDiagnostic);
        boolean previousBoot = cbNewBootReport.isChecked() && newDiagnostic==null;
        if (text.isEmpty() && pendingNewImageUri == null && !withLogs && !previousBoot && remotePenReport==null && newDiagnostic==null) {
            Toast.makeText(this, tr("문의 내용이나 사진을 입력해 주세요."), Toast.LENGTH_SHORT).show();
            return;
        }
        String nick = etNewNick.getText().toString().trim();
        Uri imgUri = pendingNewImageUri;
        String penDiagnostic = withLogs ? readPenDiagnostic() : null;
        String remote = remotePenReport;
        sending = true;
        btnNewSubmit.setEnabled(false);
        tvNewProgress.setVisibility(View.VISIBLE);
        tvNewProgress.setText(tr("준비 중…"));

        BugReportUploader.collectAndUpload(this, selectedCategory, nick, text, installedOta.wire(), withLogs, imgUri, penDiagnostic, remote, newDiagnostic, previousBoot,
                new BugReportUploader.Callback() {
                    private String partialNotice;
                    @Override public void onPartial(String details) {
                        partialNotice=partialNotice==null?details:partialNotice+"\n"+details;
                    }
                    @Override
                    public void onProgress(String message) {
                        main.post(() -> tvNewProgress.setText(message));
                    }

                    @Override
                    public void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded) {
                        main.post(() -> {
                            if (penDiagnostic != null) clearAttachedPenDiagnostic();
                            if (remote!=null && remote.equals(remotePenReport)) {
                                remotePenReport=null;updatePenDiagnosticStatus();
                            }
                            sending = false;
                            btnNewSubmit.setEnabled(true);
                            tvNewProgress.setVisibility(View.GONE);
                            Toast.makeText(BugReportActivity.this, partialNotice==null ? UiText.format("티켓 #%1$s 전송 완료!", ticketId) : partialNotice, Toast.LENGTH_LONG).show();
                            tickets = BugReplyManager.loadTickets(BugReportActivity.this);
                            BugReplyManager.Ticket created = BugReplyManager.findTicket(BugReportActivity.this, ticketId);
                            if (created != null) openChat(created);
                            else showListPage();
                        });
                    }

                    @Override
                    public void onError(String error, File savedZip) {
                        main.post(() -> {
                            sending = false;
                            btnNewSubmit.setEnabled(true);
                            tvNewProgress.setText(tr("전송 실패: ") + error);
                            Toast.makeText(BugReportActivity.this, tr("전송 실패: ") + error, Toast.LENGTH_LONG).show();
                        });
                    }
                });
    }

    private boolean isActiveTicketClosed() {
        if (activeTicket == null) return true;
        BugReplyManager.ReplyInfo r = replies.get(activeTicket.ticketId);
        return activeTicket.closed || (r != null && r.isClosed());
    }

    private void addDiagActionRow(LinearLayout bubble, int maxW, final DiagRequestHelper.ParsedRequest diagReq) {
        String status = DiagRequestHelper.getStatus(this, diagReq.reqId);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        boxLp.topMargin = dp(8);
        box.setLayoutParams(boxLp);

        String scope = DiagRequestHelper.describe(getResources().getConfiguration().getLocales().get(0), diagReq.spec);
        if (scope != null && !scope.isEmpty()) {
            TextView description = new TextView(this);
            description.setText(scope);
            description.setTextSize(13);
            description.setMaxWidth(maxW);
            description.setPadding(0,0,0,dp(6));
            box.addView(description);
        }

        if (DiagRequestHelper.STATUS_APPROVED.equals(status) || "partial".equals(status)) {
            TextView done = new TextView(this);
            done.setText("partial".equals(status) ? LocalDiagnosticActivity.text(this,"일부 로그만 전송됨","Partial logs sent") : "✓ " + ReportWords.tr("진단 로그 전송 완료"));
            done.setTextSize(12.5f);
            done.setTypeface(Typeface.DEFAULT_BOLD);
            done.setTextColor(cDoneText);
            done.setBackground(roundBg(cDoneBg, 10));
            done.setPadding(dp(10), dp(5), dp(10), dp(5));
            box.addView(done);
            bubble.addView(box);
            return;
        }
        if (DiagRequestHelper.STATUS_DECLINED.equals(status)) {
            TextView dec = new TextView(this);
            dec.setText(ReportWords.tr("요청 거절됨"));
            dec.setTextSize(12.5f);
            dec.setTypeface(Typeface.DEFAULT_BOLD);
            dec.setTextColor(cClosedText);
            dec.setBackground(roundBg(cClosedBg, 10));
            dec.setPadding(dp(10), dp(5), dp(10), dp(5));
            box.addView(dec);
            bubble.addView(box);
            return;
        }
        if (isActiveTicketClosed()) {
            return;
        }

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);

        Button btnApprove = new Button(this);
        btnApprove.setAllCaps(false);
        btnApprove.setText(ReportWords.tr("승인 후 전송"));
        btnApprove.setTextSize(13f);
        btnApprove.setTypeface(Typeface.DEFAULT_BOLD);
        btnApprove.setTextColor(Color.WHITE);
        btnApprove.setBackground(roundBg(cAccent, 10));
        btnApprove.setMinimumHeight(dp(36));
        btnApprove.setMinHeight(dp(36));
        btnApprove.setPadding(dp(14), dp(6), dp(14), dp(6));
        btnApprove.setOnClickListener(v -> {
            if(!diagReq.spec.startsWith("logcat:")){approveDiagRequest(diagReq);return;}
            OtaSurface.dialog(this)
                .setTitle(LocalDiagnosticActivity.text(this,"지정 로그 전송","Send selected logs"))
                .setMessage(LocalDiagnosticActivity.text(this,
                    "문제를 재현한 직후 전송하세요. 현재 버퍼에 남은 지정 태그의 과거 로그를 검색합니다. 기록에 개인정보가 포함될 수 있습니다. 계속 기록하려면 기기 진단에서 전체 로그로 기록을 선택하세요.",
                    "Reproduce the issue first. This sends matching entries still in the log buffers and may include personal information. For live capture, choose Record full logs in Device diagnostics."))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(ReportWords.tr("승인 후 전송"),(d,b)->approveDiagRequest(diagReq)).show();
        });

        Button btnDecline = new Button(this);
        btnDecline.setAllCaps(false);
        btnDecline.setText(ReportWords.tr("거절"));
        btnDecline.setTextSize(13f);
        btnDecline.setTextColor(cTextSecondary);
        btnDecline.setBackground(roundBg(cSubBg, 10));
        btnDecline.setMinimumHeight(dp(36));
        btnDecline.setMinHeight(dp(36));
        btnDecline.setPadding(dp(14), dp(6), dp(14), dp(6));
        LinearLayout.LayoutParams decLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        decLp.leftMargin = dp(8);
        btnDecline.setOnClickListener(v -> declineDiagRequest(diagReq));

        btnRow.addView(btnApprove);
        btnRow.addView(btnDecline, decLp);
        box.addView(btnRow);
        bubble.addView(box);
    }

    private void sendDiagOutcomeToChat(final String statusMessage) {
        if (activeTicket == null || isActiveTicketClosed() || statusMessage == null || statusMessage.trim().isEmpty()) {
            return;
        }
        final BugReplyManager.Ticket target = activeTicket;
        BugReportUploader.sendFollowUp(this, target, statusMessage, installedOta.wire(), false, null,
                new BugReportUploader.Callback() {
                    private String partialNotice;
                    @Override public void onPartial(String details) {partialNotice=details;}
                    @Override
                    public void onProgress(String message) {}

                    @Override
                    public void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded) {
                        main.post(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            tickets = BugReplyManager.loadTickets(BugReportActivity.this);
                            BugReplyManager.Ticket fresh = BugReplyManager.findTicket(BugReportActivity.this, ticketId);
                            if (fresh != null && activeTicket != null && ticketId.equals(activeTicket.ticketId)) {
                                activeTicket = fresh;
                                renderChatRoom();
                            }
                        });
                    }

                    @Override
                    public void onError(String error, File savedZip) {}

                    @Override
                    public void onExistingTicket403(String error, File savedZip) {}
                });
    }

    private void declineDiagRequest(final DiagRequestHelper.ParsedRequest diagReq) {
        if (activeTicket == null || isActiveTicketClosed()) return;
        DiagRequestHelper.setStatus(this, diagReq.reqId, DiagRequestHelper.STATUS_DECLINED);
        renderChatRoom();
        sendDiagOutcomeToChat("[진단 요청 거절] " + diagReq.spec + " (" + diagReq.reqId + ")");
    }

    private void approveDiagRequest(final DiagRequestHelper.ParsedRequest diagReq) {
        if (sending || activeTicket == null || isActiveTicketClosed()) return;
        final String submittedTicket = activeTicket.ticketId;
        final String submittedDraft = draftScope;
        clearChatSend403();
        setChatSending(true);
        Toast.makeText(this, ReportWords.tr("요청된 진단 로그를 수집하는 중…"), Toast.LENGTH_SHORT).show();

        BugReportUploader.collectTargetedDiagAndSendFollowUp(this, activeTicket, diagReq.spec, diagReq.reqId, installedOta.wire(),
                new BugReportUploader.Callback() {
                    private String partialNotice;
                    @Override public void onPartial(String details) {partialNotice=details;}
                    @Override
                    public void onProgress(String message) {}

                    @Override
                    public void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded) {
                        main.post(() -> {
                            DiagRequestHelper.setStatus(BugReportActivity.this, diagReq.reqId, partialNotice==null ? DiagRequestHelper.STATUS_APPROVED : "partial");
                            setChatSending(false);
                            if (!isCurrentChatDraft(submittedTicket, submittedDraft)) return;
                            tickets = BugReplyManager.loadTickets(BugReportActivity.this);
                            BugReplyManager.Ticket fresh = BugReplyManager.findTicket(BugReportActivity.this, ticketId);
                            if (fresh != null) activeTicket = fresh;
                            renderChatRoom();
                            Toast.makeText(BugReportActivity.this, partialNotice==null ? ReportWords.tr("진단 로그를 전송했습니다.") : partialNotice, Toast.LENGTH_LONG).show();
                        });
                    }

                    @Override
                    public void onError(String error, File savedZip) {
                        main.post(() -> {
                            setChatSending(false);
                            if (!isCurrentChatDraft(submittedTicket, submittedDraft)) return;
                            Toast.makeText(BugReportActivity.this, tr("전송 실패: ") + error, Toast.LENGTH_LONG).show();
                            sendDiagOutcomeToChat("[진단 수집 실패] " + diagReq.spec + " (" + diagReq.reqId + ") · " + error);
                        });
                    }

                    @Override
                    public void onExistingTicket403(String error, File savedZip) {
                        main.post(() -> {
                            setChatSending(false);
                            if (!isCurrentChatDraft(submittedTicket, submittedDraft)) return;
                            chatSend403.setText(error);
                            chatSend403.setVisibility(View.VISIBLE);
                        });
                    }
                });
    }

    private boolean isCurrentChatDraft(String ticketId, String scope) {
        return !isFinishing() && !isDestroyed() && currentPage == 1 && activeTicket != null
                && ticketId.equals(activeTicket.ticketId) && java.util.Objects.equals(scope, draftScope);
    }

    private void setChatSending(boolean inProgress) {
        sending = inProgress;
        btnChatSend.setVisibility(inProgress ? View.GONE : View.VISIBLE);
        chatSendSpinner.setVisibility(inProgress ? View.VISIBLE : View.GONE);
        etChatInput.setEnabled(!inProgress);
        cbChatBootReport.setEnabled(!inProgress && chatDiagnostic == null);
        updateChatFilePreview();
    }

    private void sendChatMessage() {
        if (sending || isActiveTicketClosed() || penDiagnosticRunning() || draftScope.equals(chatFileLoadingScope)) return;
        String text = etChatInput.getText().toString();
        boolean withLogs = LocalDiagnosticChatZip.useStandardLogs(chatIncludeLogs,chatDiagnostic);
        Uri imgUri = pendingChatImageUri;
        Uri fileUri = pendingChatFile;
        boolean previousBoot = cbChatBootReport.isChecked() && chatDiagnostic==null;
        if (text.trim().isEmpty() && imgUri == null && fileUri == null
                && !withLogs && !previousBoot && remotePenReport == null && chatDiagnostic == null) {
            Toast.makeText(this, LocalDiagnosticActivity.text(this,
                    "메시지를 입력하거나 사진, 파일 또는 로그를 첨부해 주세요.",
                    "Enter a message or attach a photo, file, or logs."), Toast.LENGTH_SHORT).show();
            return;
        }
        String penDiagnostic = withLogs ? readPenDiagnostic() : null;
        String remote = remotePenReport;
        final String submittedTicket=activeTicket.ticketId;
        final String submittedDraft=draftScope;
        clearChatSend403();
        setChatSending(true);

        BugReportUploader.sendFollowUp(this, activeTicket, text, installedOta.wire(), withLogs, imgUri,
                penDiagnostic, remote, chatDiagnostic, previousBoot, fileUri,
                new BugReportUploader.Callback() {
                    private String partialNotice;
                    @Override public void onPartial(String details) {
                        partialNotice=partialNotice==null?details:partialNotice+"\n"+details;
                    }
                    @Override
                    public void onProgress(String message) {}

                    @Override
                    public void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded) {
                        main.post(() -> {
                            setChatSending(false);
                            if (!isCurrentChatDraft(submittedTicket, submittedDraft)) return;
                            if (penDiagnostic != null) clearAttachedPenDiagnostic();
                            if (remote!=null && remote.equals(remotePenReport)) {
                                remotePenReport=null;updatePenDiagnosticStatus();
                            }
                            etChatInput.setText("");
                            pendingChatImageUri = null;
                            clearChatFile();
                            chatDiagnostic=null;updateGeneralDiagnostic();
                            if(partialNotice!=null)Toast.makeText(BugReportActivity.this,partialNotice,Toast.LENGTH_LONG).show();
                            chatIncludeLogs = false;
                            cbChatBootReport.setChecked(false);
                            updateChatAttachPreview();
                            updateChatLogToggleStyle();
                            tickets = BugReplyManager.loadTickets(BugReportActivity.this);
                            BugReplyManager.Ticket fresh = BugReplyManager.findTicket(BugReportActivity.this, ticketId);
                            if (fresh != null) activeTicket = fresh;
                            renderChatRoom();
                        });
                    }

                    @Override
                    public void onError(String error, File savedZip) {
                        main.post(() -> {
                            setChatSending(false);
                            if (!isCurrentChatDraft(submittedTicket, submittedDraft)) return;
                            Toast.makeText(BugReportActivity.this, tr("전송 실패: ") + error, Toast.LENGTH_LONG).show();
                        });
                    }

                    @Override
                    public void onExistingTicket403(String error, File savedZip){
                        main.post(()->{
                            setChatSending(false);
                            if (!isCurrentChatDraft(submittedTicket, submittedDraft)) return;
                            chatSend403.setText(error);
                            chatSend403.setVisibility(View.VISIBLE);
                        });
                    }
                });
    }

    private void clearChatSend403(){
        if(chatSend403!=null){chatSend403.setVisibility(View.GONE);chatSend403.setText("");}
    }

    private TextView makeCircleIconBtn(String glyph, int spSize, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextSize(spSize);
        tv.setTextColor(cTextPrimary);
        tv.setGravity(Gravity.CENTER);
        OtaSurface.control(tv,"←".equals(glyph)?QaLocale.get(getResources().getConfiguration().getLocales().get(0),"back"):ReportWords.tr("새로고침"),dark);
        tv.setOnClickListener(l);
        return tv;
    }

    private TextView makeIconBtn(String glyph, int spSize, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(glyph);
        tv.setTextSize(spSize);
        tv.setTextColor(cTextPrimary);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        tv.setOnClickListener(l);
        return tv;
    }

    private TextView makeSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(cTextSecondary);
        tv.setPadding(dp(2), 0, 0, dp(6));
        return tv;
    }

    private View makeDivider() {
        View v = new View(this);
        v.setBackgroundColor(cDivider);
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }
}
