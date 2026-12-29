package com.idm.fotaagent.enabler.ui.userinit;

import static com.idm.fotaagent.enabler.ui.userinit.OtaHomeText.tr;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.wssyncmldm.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Exact 1:1 recreation of stock One UI 9.0 Software Update (FotaAgent):
 * - Page 1 (Hero): Stock sec_software_update_bg.webp aurora glow + SamsungSharpSans-Bold "One UI 9.0"
 *   + bottom update button, overflow menu, and coffee button.
 * - Page 2 (Detail): Stock base_activity_template for Download Confirm / Download Progress /
 *   Install Confirm / Last Update.
 */
public class UserInitEntryActivity extends Activity {
    private static final String PREFS = "tb371fc_ota_prefs";
    private static final String COFFEE_OPENED = "coffee_link_opened";
    private TextView chipCoffee;
    private static final String KEY_MANIFEST_URL = "manifest_url";
    private static final String KEY_LAST_CHECK = "last_check_time";
    private static final String KEY_PENDING_VER = "pending_ver";
    private static final String KEY_PENDING_DATE = "pending_date";
    private static final String KEY_PENDING_SIZE = "pending_size";
    private static final String KEY_PENDING_CHANGELOG = "pending_changelog";
    private static final String KEY_PENDING_RELEASE = "pending_release";
    private static final String KEY_PENDING_FILE = "pending_file";
    // Written only after LocalPackage verified the signature of a copied file.
    private static final String KEY_LOCAL_HASH = "local_package_sha256";
    private boolean strayZipShown;

    private static final String DEFAULT_MANIFEST_URL = GithubOrigins.OTA_MANIFEST_URL;
    private static final String GITHUB_API_MANIFEST_URL = GithubOrigins.OTA_API_MANIFEST_URL;
    private static final String TEST_MANIFEST_URL = GithubOrigins.TEST_OTA_MANIFEST_URL;
    private static final String TEST_GITHUB_API_MANIFEST_URL = GithubOrigins.TEST_OTA_API_MANIFEST_URL;
    private static final String BOOSTY_DONATE_URL = "https://boosty.to/arkinu19/donate";
    private Button btnBoosty;

    private static final String BUY_ME_A_COFFEE_URL =
            "https://buymeacoffee.com/arkinu19";

    static final File OTA_DIR = new File(Environment.getExternalStorageDirectory(), "OTA");
    private static final File VERSION_FILE = OtaLocalVersion.file(); // Display only; never an install authority.
    private static final File ZRAM_CFG_FILE = new File(OTA_DIR, "zram_gb");

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    // Exact One UI 9.0 palette (matching stock screenshot)
    private boolean dark;
    private int cBgHero;
    private int cBgDetail;
    private int cCard;
    private int cCardBorder;
    private int cDivider;
    private int cTextPrimary;
    private int cTextSecondary;
    private int cAccent;
    private int cBtnSubBg;
    private int cBtnSubText;
    private Typeface tfOneUiBold;

    // Root 2-page container (Hero <-> Detail)
    private FrameLayout rootContainer;
    private View pageHero;
    private View pageDetail;
    private boolean showingDetail = false;

    // Hero Page views (KernelPanel-aligned renewal)
    private TextView tvHeroOneUi;
    private TextView tvHeroKicker;
    private TextView tvHeroKernelSub;
    private TextView tvKernelRowSub;
    private TextView kernelWarning;
    private LinearLayout extraRestartBanner;
    private TextView extraRestartTitle;
    private TextView extraRestartBody;
    private Button btnExtraRestartVerify;
    private Button btnExtraRestartNow;
    private final java.util.concurrent.atomic.AtomicBoolean extraRestartChecking = new java.util.concurrent.atomic.AtomicBoolean();
    private TextView tvUpdatesRowSub;
    private TextView tvAutoLogRowSub;
    private AutoLogUi autoLogUi;
    private boolean autoLogNoticePending;
    private TextView tvBugRowTitle;
    private LinearLayout heroBannerCard;
    private LinearLayout boxHeroStatus;
    private ProgressBar heroSpinner;
    private TextView tvHeroStatus;
    private TextView tvHeroSubStatus;
    private Button btnHeroAction;
    private Button btnBugReport;
    private DeviceSettingsPage devicePage;

    // Detail Page views (stock FotaAgent base_activity_template)
    private TextView tvToolbarTitle;
    private TextView tvMainTitle;
    private TextView tvMainBody;
    private LinearLayout boxProgress;
    private ProgressBar progressBar;
    private TextView tvProgressLeft;
    private TextView tvProgressRight;
    private TextView tvProgressBytes;
    private View divWhatsNew;
    private LinearLayout boxWhatsNew;
    private LinearLayout tvWhatsNewBody;
    private View divInfo;
    private LinearLayout boxInfo;
    private TextView tvInfoHeader;
    private TextView tvInfoBody;
    private LinearLayout boxButtons;
    private Button btnLeft;
    private Button btnRight;

    // State
    private int installedCode = 0;
    private String installedName = tr("순정 R7");
    private String installedDate = "";
    private JSONObject latestRelease = null;
    private JSONObject activeRelease = null;
    private List<JSONObject> allReleases = new ArrayList<>();
    private File pendingZip = null;
    private File reimportZip = null;
    private volatile boolean busy = false;
    private boolean kernelNoticePending, noticePending;
    private View kernelEdgeRow,noticeEdgeRow;
    private View r14KernelRow;
    private TextView r14KernelHint;
    private boolean r14Tap;
    private boolean offerR14(){
        if(!r14Tap&&!R14KernelJob.offered(this))return false;
        if(!guideResumed||!hasWindowFocus()||isFinishing()||isDestroyed()||busy||isDownloading
                ||isLastUpdateMode||showingDetail||pendingZip!=null||firstKernelDialog!=null
                ||!R14KernelJob.visible(this)||!KernelMenu.availableForR14())return false;
        r14Tap=false;
        KernelMenu.finishR14(this);
        return true;
    }
    private void renderR14Kernel(){
        if(r14KernelRow==null)return;
        r14KernelRow.setVisibility(R14KernelJob.visible(this)?View.VISIBLE:View.GONE);
        r14KernelHint.setText(R14KernelJob.label(this));
    }
    private boolean kernelAvailable, edgeRefreshing, pollingNotices;
    private int inspectedRevision=-1;
    private final SharedPreferences.OnSharedPreferenceChangeListener edgeChanged=(p,key)->{
        if(!this.guideResumed)return;
        if(key!=null&&key.startsWith(R14KernelJob.PHASE)){
            renderR14Kernel();
            if(R14KernelJob.offered(this))main.postDelayed(this::offerR14,500);
        }
        if(UpdateSignals.KERNEL.equals(key))refreshEdgeCatalogs();
        if("last_online_ms".equals(key)&&!edgeRefreshing&&!isDestroyed()){
            io.execute(()->{
                KernelIdentity id=KernelIdentity.read(getApplicationContext());
                boolean offered=UpdateSignals.available(id)&&KernelLockGate.read()!=KernelLockGate.State.UNVERIFIED;
                main.post(()->{if(!isDestroyed()){kernelAvailable=offered;renderEdges();}});
            });
        }
        if("last_notified_code".equals(key)&&UpdateSignals.enabled(this)
                && !this.busy&&!this.showingDetail&&!this.isDownloading)checkUpdates(false);
        renderEdges();
    };
    private void renderEdges(){
        boolean home=guideResumed&&!showingDetail;
        int code=prefs().getInt(UpdateSignals.ROM,0);
        int notified=prefs().getInt("last_notified_code",0);
        boolean available=EdgePolicy.rom(installedCode,code,notified,prefs().getInt("edge_checked_notification",0),
                UpdateSignals.enabled(this));
        UpdateEdge.show(btnHeroAction,home&&available,true);
        UpdateEdge.show(kernelEdgeRow,home&&kernelAvailable&&!getSharedPreferences("stock16",0).getBoolean("pending",false),false);
        UpdateEdge.show(noticeEdgeRow,home&&prefs().getBoolean(UpdateSignals.UNREAD,false),false);
        UpdateEdge.show(chipCoffee,guideResumed&&!prefs().getBoolean(COFFEE_OPENED,false),true);
    }
    private void refreshEdgeCatalogs(){
        if(R14KernelJob.visible(this))return;
        if(edgeRefreshing||!guideResumed||!UpdateSignals.enabled(this))return;
        int revision=prefs().getInt(UpdateSignals.KERNEL,0);
        int notice=prefs().getInt(UpdateSignals.NOTICE,0);
        String baseline=UpdateSignals.baseline(this);
        long elapsed=System.currentTimeMillis()-prefs().getLong("edge_poll",0);
        boolean due=elapsed<0||elapsed>=60000L*OtaCheckJobService.getIntervalMinutes(this);
        if(!due&&revision<=prefs().getInt("edge_catalog_checked",0))return;
        if(due&&!pollingNotices){
            pollingNotices=true;
            new Thread(()->{
                try{
                    String raw=OtaPublicFeed.read(OtaPublicFeed.noticeRoot()+"announcements.json",true);
                    JSONArray rows=raw==null?new JSONArray():new JSONObject(raw).getJSONArray("announcements");
                    for(int i=0;i<rows.length();i++)rows.getJSONObject(i);
                    String id=UpdateSignals.fingerprint(rows);
                    main.post(()->{
                        UpdateSignals.feed(getApplicationContext(),id,rows.length()>0,notice,baseline,false);
                        prefs().edit().putLong("edge_poll",System.currentTimeMillis()).apply();
                    });
                }catch(Exception ignored){}
                finally{main.post(()->pollingNotices=false);}
            },"ota-notice-refresh").start();
        }
        edgeRefreshing=true;
        new Thread(()->{
            try{
                KernelIdentity id=KernelIdentity.inspect(getApplicationContext(),true,false);
                boolean available=UpdateSignals.available(id)&&KernelLockGate.read()!=KernelLockGate.State.UNVERIFIED;
                main.post(()->{
                    if(isDestroyed())return;
                    if(activeKernel==null||activeKernel.kind==KernelIdentity.Kind.UNKNOWN)onKernelDiagnosed(id);
                    inspectedRevision=revision;
                    kernelAvailable=available;
                    if(id.online&&id.index.revision>=revision)prefs().edit().putInt("edge_catalog_checked",revision).apply();
                    renderEdges();
                });
            }catch(Exception ignored){}
            main.post(()->{
                edgeRefreshing=false;
                if(!isDestroyed()&&revision!=prefs().getInt(UpdateSignals.KERNEL,0))refreshEdgeCatalogs();
            });
        },"ota-edge-refresh").start();
    }
    private boolean openNotice(){
        if(!noticePending||!guideResumed||!hasWindowFocus()||isFinishing()||isDestroyed())return false;
        noticePending=false;
        OtaPublicFeed.list(this,0);
        return true;
    }
    private boolean isDownloading = false;
    private boolean isLastUpdateMode = false;
    private boolean hasCheckedOnce = false;
    private String lastError = null;
    private int latestReleaseCode = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        kernelManager.restore(savedInstanceState);
        recreateFirstGuide=savedInstanceState!=null&&savedInstanceState.getBoolean("r10KernelDialog");
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        initPalette();
        applySystemBars();
        buildUi();
        loadInstalledVersion();

        Intent entry = getIntent();
        r14Tap=R14KernelJob.tap(this,entry);
        boolean kernelNoticeAction = KernelPush.isTap(entry);
        noticePending=UpdateSignals.take(this,entry)||(savedInstanceState!=null&&savedInstanceState.getBoolean("edgeOpen"));
        kernelNoticePending = (savedInstanceState != null
                && savedInstanceState.getBoolean("r10KernelNoticePending"))
                || KernelPush.takeTap(this, entry);
        String action = entry != null ? entry.getAction() : null;
        autoLogNoticePending=AutoLogUi.ACTION_OPEN.equals(action);
        if(autoLogNoticePending)entry.setAction(null);
        boolean fromUpdateEntry = isFromUpdateEntry(getIntent());
        boolean openReplies = getIntent() != null
                && getIntent().getBooleanExtra(BugReplyManager.EXTRA_OPEN_BUG_REPLIES, false);
        String openTicketId = getIntent() != null
                ? getIntent().getStringExtra(BugReplyManager.EXTRA_OPEN_TICKET_ID)
                : null;
        if (!"com.wssyncmldm.KERNEL_GUIDE".equals(action)) ensureNotificationPermission();
        FcmHelper.ensureRegistered(this);
        OtaNotificationChannels.ensure(this, BugReplyManager.REPLY_CHANNEL_ID, tr("버그 리포트 답변"),
                tr("이 기기에서 제출한 버그 리포트에 개발자 답변이 등록되면 즉시 알림을 표시합니다."));
        OtaNotificationChannels.ensure(this, OtaCheckJobService.CHANNEL_ID, tr("소프트웨어 업데이트 알림"),
                tr("새 TB371FC One UI 9.0 OTA 업데이트가 등록되면 알려줍니다."));
        KernelPush.ensureChannel(this);
        UpdateSignals.ensureChannel(this);
        OtaCheckJobService.ensureScheduled(this);
        OtaCheckJobService.ensureBugReplyScheduled(this);

        if ("com.wssyncmldm.LastUpdateActivity".equals(action)) {
            isLastUpdateMode = true;
            showDetailPage();
            renderLastUpdateScreen();
            checkUpdates(false);
        } else {
            // Always greet with exact stock One UI 9.0 aurora hero screen
            showHeroPage();
            renderHeroIdle();
            if (!autoLogNoticePending && openReplies) {
                openFullScreenBugReport(openTicketId);
            } else if (!noticePending && !autoLogNoticePending && !kernelNoticeAction && !"com.wssyncmldm.KERNEL_GUIDE".equals(action)
                    && !R14KernelJob.visible(this)&&OtaEntryPolicy.shouldCheckOnEntry(fromUpdateEntry, action)) {
                checkUpdates(true);
            }
        }
        refreshBugReplyBadge();
    }

    @Override
    protected void onResume() {
        super.onResume();
        KernelMenu.refreshPending(this);
        if(R14KernelJob.phase(this).isEmpty()||R14KernelJob.refreshIdle(this))R14KernelJob.schedule(this);
        renderR14Kernel();
        guideResumed=true;
        prefs().registerOnSharedPreferenceChangeListener(edgeChanged);
        getSharedPreferences("stock16",0).registerOnSharedPreferenceChangeListener(edgeChanged);
        getSharedPreferences("kernel_catalog",0).registerOnSharedPreferenceChangeListener(edgeChanged);
        renderEdges();
        refreshEdgeCatalogs();
        refreshAutoLogRow();
        if(autoLogUi!=null)autoLogUi.resume();
        if (!openPendingAutoLogNotice() && !openPendingKernelNotice() && !openNotice() && !offerR14()) offerFirstGuide();
        refreshBoostyVisibility();
        if (checkBixbyOnReturn) {
            checkBixbyOnReturn = false;
            if (canOpenBixbyMenu()) showBixbyKeyStatus();
        }
        refreshBugReplyBadge();
        refreshExtraRestartBanner();
        attachDownload();
        showBootFailure();
        findCopiedPackage();
    }

    @Override
    public void onConfigurationChanged(Configuration updated) {
        super.onConfigurationChanged(updated);
        boolean nextDark = (updated.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (nextDark != dark) {
            recreate();
            return;
        }
        if(devicePage!=null)devicePage.closeMenu();
        refreshBoostyVisibility();
    }

    private static boolean isFromUpdateEntry(Intent intent) {
        return intent != null && (intent.getBooleanExtra(OtaCheckJobService.EXTRA_FROM_OTA_NOTIF, false)
                || intent.getBooleanExtra(OtaCheckJobService.EXTRA_FROM_SETTINGS, false));
    }

    private void openFullScreenBugReport(String openTicketId) {
        Intent i = new Intent(this, BugReportActivity.class);
        if (openTicketId != null && !openTicketId.isEmpty()) {
            i.putExtra(BugReplyManager.EXTRA_OPEN_TICKET_ID, openTicketId);
        }
        startActivity(i);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if(R14KernelJob.tap(this,intent)){
            r14Tap=true;
            if(!isDownloading&&!busy){isLastUpdateMode=false;showHeroPage();renderHeroIdle();offerR14();}
            return;
        }
        if(intent!=null&&AutoLogUi.ACTION_OPEN.equals(intent.getAction())){
            autoLogNoticePending=true;
            openPendingAutoLogNotice();
            return;
        }
        if(UpdateSignals.take(this,intent)){
            noticePending=true;
            openNotice();
            return;
        }
        if (KernelPush.isTap(intent)) {
            if (KernelPush.takeTap(this, intent)) {
                kernelNoticePending = true;
                openPendingKernelNotice();
            }
            return;
        }
        setIntent(intent);
        loadInstalledVersion();
        String action = intent != null ? intent.getAction() : null;
        boolean fromUpdateEntry = isFromUpdateEntry(intent);
        boolean openReplies = intent != null
                && intent.getBooleanExtra(BugReplyManager.EXTRA_OPEN_BUG_REPLIES, false);
        String openTicketId = intent != null
                ? intent.getStringExtra(BugReplyManager.EXTRA_OPEN_TICKET_ID)
                : null;
        if ("com.wssyncmldm.LastUpdateActivity".equals(action)) {
            isLastUpdateMode = true;
            showDetailPage();
            renderLastUpdateScreen();
        } else if (!isDownloading) {
            isLastUpdateMode = false;
            showHeroPage();
            renderHeroIdle();
            if ("com.wssyncmldm.KERNEL_GUIDE".equals(action))offerFirstGuide();
            if (openReplies) {
                openFullScreenBugReport(openTicketId);
            } else if (!R14KernelJob.visible(this)&&!"com.wssyncmldm.KERNEL_GUIDE".equals(action) && OtaEntryPolicy.shouldCheckOnEntry(fromUpdateEntry, action)) {
                checkUpdates(true);
            }
        }
        refreshBugReplyBadge();
    }

    @Override
    public void onBackPressed() {
        if (showingDetail) {
            if (isDownloading) {
                // The download goes on without this page.
                Toast.makeText(this, tr("다운로드가 진행 중입니다."), Toast.LENGTH_SHORT).show();
                moveTaskToBack(true);
                return;
            }
            isLastUpdateMode = false;
            showHeroPage();
            renderHeroIdle();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if(autoLogUi!=null)autoLogUi.close();
        if(romConsent!=null)romConsent.destroy();
        if(devicePage!=null)devicePage.close();
        if(firstKernelDialog!=null)firstKernelDialog.dismiss();
        super.onDestroy();
        io.shutdownNow();
    }

    private void initPalette() {
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        dark = (mode == Configuration.UI_MODE_NIGHT_YES);
        // KernelPanel-aligned high-contrast light/dark palette
        cBgHero = dark ? Color.parseColor("#151922") : Color.parseColor("#EEF2F7");
        cBgDetail = dark ? Color.parseColor("#151922") : Color.parseColor("#EEF2F7");
        cCard = dark ? Color.parseColor("#202632") : Color.parseColor("#FFFFFF");
        cCardBorder = dark ? Color.parseColor("#2E3748") : Color.parseColor("#D6DFEC");
        cDivider = dark ? Color.parseColor("#353D4C") : Color.parseColor("#DCE3EE");
        cTextPrimary = dark ? Color.parseColor("#F4F6FC") : Color.parseColor("#0F172A");
        cTextSecondary = dark ? Color.parseColor("#B0BBCE") : Color.parseColor("#475569");
        cAccent = dark ? Color.parseColor("#9BC3FF") : Color.parseColor("#1D4ED8");
        cBtnSubBg = dark ? Color.parseColor("#2B3342") : Color.parseColor("#E2E8F0");
        cBtnSubText = dark ? Color.parseColor("#F4F6FC") : Color.parseColor("#0F172A");
        try {
            tfOneUiBold = getResources().getFont(R.font.samsung_sharp_sans_bold);
        } catch (Throwable ignored) {
            tfOneUiBold = Typeface.DEFAULT_BOLD;
        }
    }

    private void applySystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(cBgHero);
        w.setNavigationBarColor(cBgHero);
        View decor = w.getDecorView();
        int flags = decor.getSystemUiVisibility();
        if (!dark) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        else flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        decor.setSystemUiVisibility(flags);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private String getManifestUrl() {
        return DEFAULT_MANIFEST_URL;
    }

    private GradientDrawable pillBg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private Drawable rippleBg() {
        TypedArray ta = obtainStyledAttributes(new int[]{android.R.attr.selectableItemBackgroundBorderless});
        Drawable d = ta.getDrawable(0);
        ta.recycle();
        return d;
    }

    private void buildUi() {
        rootContainer = new FrameLayout(this);
        rootContainer.setBackgroundColor(cBgHero);

        pageHero = buildHeroPage();
        pageDetail = buildDetailPage();
        pageDetail.setVisibility(View.GONE);

        rootContainer.addView(pageHero, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        rootContainer.addView(pageDetail, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(rootContainer);
    }

    private GradientDrawable cardBg(int color, int radiusDp, int strokeColor) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) d.setStroke(dp(1), strokeColor);
        return d;
    }

    private View heroIconGraphic(int kind, int color) {
        View v = new View(this) {
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float d = getWidth() / 44f;
                canvas.scale(d, d);
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                if (kind < 4) {
                    p.setColor((color & 0xffffff) | (dark ? 0x33000000 : 0x1D000000));
                    canvas.drawRoundRect(0, 0, 44, 44, 15, 15, p);
                }
                p.setColor(color);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(2.1f);
                switch (kind) {
                    case 0: // chip (Kernel)
                        canvas.drawRoundRect(13, 13, 31, 31, 4, 4, p);
                        canvas.drawRoundRect(18, 18, 26, 26, 1.5f, 1.5f, p);
                        for (int i = 16; i <= 28; i += 6) {
                            canvas.drawLine(i, 9, i, 13, p);
                            canvas.drawLine(i, 31, i, 35, p);
                            canvas.drawLine(9, i, 13, i, p);
                            canvas.drawLine(31, i, 35, i, p);
                        }
                        break;
                    case 1: // update / settings gear-circle
                        canvas.drawCircle(22, 22, 4.5f, p);
                        canvas.drawCircle(22, 22, 10f, p);
                        break;
                    case 2: // sliders (Device)
                        canvas.drawLine(12, 15, 32, 15, p);
                        canvas.drawLine(12, 22, 32, 22, p);
                        canvas.drawLine(12, 29, 32, 29, p);
                        p.setStyle(android.graphics.Paint.Style.FILL);
                        canvas.drawCircle(18, 15, 2.5f, p);
                        canvas.drawCircle(26, 22, 2.5f, p);
                        canvas.drawCircle(19, 29, 2.5f, p);
                        break;
                    case 3: // bug report
                        canvas.drawRoundRect(15, 15, 29, 31, 7, 7, p);
                        canvas.drawLine(22, 15, 22, 31, p);
                        canvas.drawLine(12, 20, 15, 20, p);
                        canvas.drawLine(29, 20, 32, 20, p);
                        canvas.drawLine(12, 26, 15, 26, p);
                        canvas.drawLine(29, 26, 32, 26, p);
                        canvas.drawLine(17, 11, 20, 15, p);
                        canvas.drawLine(27, 11, 24, 15, p);
                        break;
                    case 5: // close X
                        canvas.drawLine(15, 15, 29, 29, p);
                        canvas.drawLine(15, 29, 29, 15, p);
                        break;
                    default: // chevron
                        canvas.drawLine(16, 10, 28, 22, p);
                        canvas.drawLine(16, 34, 28, 22, p);
                        break;
                }
            }
        };
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return v;
    }

    private TextView addRenewalRow(LinearLayout group, int iconKind, int tintColor, String title, String sub, View.OnClickListener onClick, TextView[] outTitle, TextView[] outSub) {
        if (group.getChildCount() > 0) {
            View divider = new View(this);
            divider.setBackgroundColor(cDivider);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, 1);
            dlp.leftMargin = dp(73);
            dlp.rightMargin = dp(20);
            group.addView(divider, dlp);
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(15), dp(15), dp(16), dp(15));
        row.setMinimumHeight(dp(76));
        row.setFocusable(true);
        row.setClickable(true);
        row.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x254F82D9), null, pillBg(Color.WHITE, 0)));
        row.setOnClickListener(onClick);
        row.addView(heroIconGraphic(iconKind, tintColor), new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(14), 0, dp(8), 0);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(16);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvTitle.setTextColor(cTextPrimary);
        tvTitle.setIncludeFontPadding(false);
        info.addView(tvTitle);

        TextView tvSub = new TextView(this);
        tvSub.setText(sub);
        tvSub.setTextSize(13);
        tvSub.setTextColor(cTextSecondary);
        tvSub.setIncludeFontPadding(false);
        tvSub.setLineSpacing(dp(2), 1f);
        tvSub.setPadding(0, dp(5), 0, 0);
        info.addView(tvSub);

        if (outTitle != null) outTitle[0] = tvTitle;
        if (outSub != null) outSub[0] = tvSub;
        row.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(heroIconGraphic(4, cTextSecondary), new LinearLayout.LayoutParams(dp(17), dp(17)));
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return tvTitle;
    }

    // ===================== PAGE 1: KernelPanel-Aligned Renewal Home =====================
    private View buildHeroPage() {
        ScrollView rootScroll = new ScrollView(this);
        rootScroll.setFillViewport(true);
        rootScroll.setBackgroundColor(cBgHero);

        FrameLayout outer = new FrameLayout(this);
        outer.setPadding(dp(20), dp(16), dp(20), dp(28));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int maxCol = dp(740);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                getResources().getConfiguration().screenWidthDp > 780 ? maxCol : FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;

        // 1. Header bar
        LinearLayout topHeader = new LinearLayout(this);
        topHeader.setOrientation(LinearLayout.HORIZONTAL);
        topHeader.setGravity(Gravity.CENTER_VERTICAL);
        topHeader.setPadding(dp(4), 0, dp(2), dp(14));

        TextView tvHeaderTitle = new TextView(this);
        tvHeaderTitle.setText(PatchView.t(this,"settings_title"));
        tvHeaderTitle.setTextSize(22);
        tvHeaderTitle.setTypeface(tfOneUiBold);
        tvHeaderTitle.setTextColor(cTextPrimary);
        topHeader.addView(tvHeaderTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        int coffeeBg = dark ? Color.parseColor("#2F291E") : Color.parseColor("#FFF4CC");
        int coffeeText = dark ? Color.parseColor("#FFD56B") : Color.parseColor("#5C3D00");
        int coffeeStroke = dark ? Color.parseColor("#4C402B") : Color.parseColor("#E5CF80");
        chipCoffee = new TextView(this);
        chipCoffee.setText(tr("☕ 커피주기"));
        chipCoffee.setTextSize(13);
        chipCoffee.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        chipCoffee.setTextColor(coffeeText);
        chipCoffee.setBackground(cardBg(coffeeBg, 999, coffeeStroke));
        chipCoffee.setPadding(dp(14), dp(8), dp(14), dp(8));
        bindCoffee(chipCoffee, prefs(), this::openBuyMeACoffee);
        topHeader.addView(chipCoffee);

        if (usesRussianUi()) {
            btnBoosty = makePillButton("Boosty", coffeeBg, coffeeText);
            btnBoosty.setOnClickListener(v -> openBoosty());
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, dp(36));
            blp.setMarginStart(dp(8));
            topHeader.addView(btnBoosty, blp);
        } else {
            btnBoosty = null;
        }
        content.addView(topHeader);

        // 2. Signature KernelPanel Concentric-Ring Hero Banner
        heroBannerCard = new LinearLayout(this) {
            @Override protected void dispatchDraw(android.graphics.Canvas c) {
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(0x24FFFFFF);
                p.setStyle(android.graphics.Paint.Style.STROKE);
                p.setStrokeWidth(dp(1));
                float edge = getWidth() - dp(10), cy = getHeight() * 0.5f;
                for (int i = 0; i < 5; i++) c.drawCircle(edge, cy, dp(34 + 16 * i), p);
                super.dispatchDraw(c);
            }
        };
        heroBannerCard.setOrientation(LinearLayout.HORIZONTAL);
        heroBannerCard.setGravity(Gravity.CENTER_VERTICAL);
        heroBannerCard.setPadding(dp(22), dp(22), dp(20), dp(22));
        GradientDrawable heroGrad = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF234397, 0xFF2860BA, 0xFF117983});
        heroGrad.setCornerRadius(dp(22));
        heroBannerCard.setBackground(heroGrad);
        heroBannerCard.setClipToOutline(true);
        heroBannerCard.setElevation(dp(3));

        LinearLayout heroInfo = new LinearLayout(this);
        heroInfo.setOrientation(LinearLayout.VERTICAL);

        tvHeroKicker = new TextView(this);
        tvHeroKicker.setText("TB371FC · " + installedName);
        tvHeroKicker.setTextSize(13);
        tvHeroKicker.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvHeroKicker.setTextColor(0xFFDCEBFF);
        heroInfo.addView(tvHeroKicker);

        tvHeroOneUi = new TextView(this);
        tvHeroOneUi.setText("One UI 9.0");
        tvHeroOneUi.setTextSize(30);
        tvHeroOneUi.setTypeface(tfOneUiBold);
        tvHeroOneUi.setLetterSpacing(-0.02f);
        tvHeroOneUi.setTextColor(Color.WHITE);
        tvHeroOneUi.setPadding(0, dp(4), 0, dp(4));
        heroInfo.addView(tvHeroOneUi);

        tvHeroKernelSub = new TextView(this);
        tvHeroKernelSub.setText(KernelMenu.settingsTitle(this));
        tvHeroKernelSub.setTextSize(13);
        tvHeroKernelSub.setTextColor(0xFFE6F0FF);
        heroInfo.addView(tvHeroKernelSub);

        heroBannerCard.addView(heroInfo, new LinearLayout.LayoutParams(0, -2, 1f));

        btnHeroAction = new Button(this);
        btnHeroAction.setText(tr("업데이트 확인"));
        btnHeroAction.setTextSize(14.5f);
        btnHeroAction.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        btnHeroAction.setTextColor(0xFF163A84);
        btnHeroAction.setAllCaps(false);
        btnHeroAction.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x33163A84), pillBg(Color.WHITE, 999), null));
        btnHeroAction.setPadding(dp(20), dp(10), dp(20), dp(10));
        btnHeroAction.setMinHeight(dp(44));
        btnHeroAction.setElevation(dp(4));
        btnHeroAction.setOnClickListener(v -> onHeroButtonClick());
        LinearLayout.LayoutParams ctaLp = new LinearLayout.LayoutParams(-2, dp(44));
        ctaLp.setMarginStart(dp(12));
        heroBannerCard.addView(btnHeroAction, ctaLp);

        content.addView(heroBannerCard, new LinearLayout.LayoutParams(-1, -2));

        // 3. Inline status card (visible when checking / update ready / error)
        boxHeroStatus = new LinearLayout(this);
        boxHeroStatus.setOrientation(LinearLayout.VERTICAL);
        boxHeroStatus.setGravity(Gravity.CENTER_HORIZONTAL);
        boxHeroStatus.setBackground(cardBg(cCard, 18, cCardBorder));
        boxHeroStatus.setPadding(dp(20), dp(16), dp(20), dp(16));
        boxHeroStatus.setVisibility(View.GONE);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.topMargin = dp(12);

        LinearLayout spinRow = new LinearLayout(this);
        spinRow.setOrientation(LinearLayout.HORIZONTAL);
        spinRow.setGravity(Gravity.CENTER);

        heroSpinner = new ProgressBar(this);
        heroSpinner.setIndeterminateTintList(ColorStateList.valueOf(cAccent));
        heroSpinner.setVisibility(View.GONE);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dp(20), dp(20));
        spLp.rightMargin = dp(10);
        spinRow.addView(heroSpinner, spLp);

        tvHeroStatus = new TextView(this);
        tvHeroStatus.setTextSize(15);
        tvHeroStatus.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvHeroStatus.setTextColor(cTextPrimary);
        tvHeroStatus.setGravity(Gravity.CENTER);
        spinRow.addView(tvHeroStatus);
        boxHeroStatus.addView(spinRow);

        tvHeroSubStatus = new TextView(this);
        tvHeroSubStatus.setTextSize(13);
        tvHeroSubStatus.setTextColor(cTextSecondary);
        tvHeroSubStatus.setGravity(Gravity.CENTER);
        tvHeroSubStatus.setLineSpacing(dp(3), 1.0f);
        tvHeroSubStatus.setPadding(0, dp(6), 0, 0);
        tvHeroSubStatus.setVisibility(View.GONE);
        boxHeroStatus.addView(tvHeroSubStatus);
        content.addView(boxHeroStatus, stLp);

        // 4. Kernel warning banner (for non-optimized kernels)
        kernelWarning = new TextView(this);
        kernelWarning.setVisibility(View.GONE);
        kernelWarning.setGravity(Gravity.CENTER);
        kernelWarning.setTextSize(13.5f);
        kernelWarning.setLineSpacing(dp(3), 1f);
        kernelWarning.setTextColor(dark ? 0xFFFFDA98 : 0xFF74440B);
        kernelWarning.setBackground(cardBg(dark ? 0xFF3E3021 : 0xFFFFF0D5, 18, dark ? 0xFF5A452C : 0xFFE6C891));
        kernelWarning.setPadding(dp(18), dp(13), dp(18), dp(13));
        kernelWarning.setOnClickListener(v -> showKernelSettings());
        LinearLayout.LayoutParams kw = new LinearLayout.LayoutParams(-1, -2);
        kw.topMargin = dp(12);
        content.addView(kernelWarning, kw);

        // 4b. Extra restart banner (visible when verified R14 still has earlier system files active)
        int warnBg = dark ? 0xFF3E3021 : 0xFFFFF0D5;
        int warnStroke = dark ? 0xFF5A452C : 0xFFE6C891;
        int warnTitleInk = dark ? 0xFFFFDA98 : 0xFF74440B;
        int warnBodyInk = dark ? 0xFFF2D6A2 : 0xFF6B4210;
        extraRestartBanner = new LinearLayout(this);
        extraRestartBanner.setOrientation(LinearLayout.VERTICAL);
        extraRestartBanner.setBackground(cardBg(warnBg, 18, warnStroke));
        extraRestartBanner.setPadding(dp(18), dp(14), dp(18), dp(14));
        extraRestartBanner.setVisibility(View.GONE);

        extraRestartTitle = new TextView(this);
        extraRestartTitle.setText(PatchView.t(this, "pv_extra_restart_title"));
        extraRestartTitle.setTextSize(14.5f);
        extraRestartTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        extraRestartTitle.setTextColor(warnTitleInk);
        extraRestartBanner.addView(extraRestartTitle);

        extraRestartBody = new TextView(this);
        extraRestartBody.setText(PatchView.extraRestartText(this, PatchView.t(this, "pv_extra_restart_home_body")));
        extraRestartBody.setTextSize(13f);
        extraRestartBody.setLineSpacing(dp(2), 1f);
        extraRestartBody.setTextColor(warnBodyInk);
        extraRestartBody.setPadding(0, dp(4), 0, 0);
        extraRestartBanner.addView(extraRestartBody);

        LinearLayout restartActions = new LinearLayout(this);
        restartActions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ral = new LinearLayout.LayoutParams(-1, -2);
        ral.topMargin = dp(10);

        btnExtraRestartVerify = makePillButton(PatchView.t(this, "pv_title"),
                dark ? 0xFF513F2B : 0xFFF5DFB3, warnTitleInk);
        btnExtraRestartVerify.setMinHeight(dp(40));
        btnExtraRestartVerify.setOnClickListener(v -> PatchView.start(this, () -> {}));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        vlp.setMarginEnd(dp(8));
        restartActions.addView(btnExtraRestartVerify, vlp);

        btnExtraRestartNow = makePillButton(PatchView.t(this, "pv_extra_restart_now"),
                dark ? 0xFFD98B2B : 0xFFB85600, Color.WHITE);
        btnExtraRestartNow.setMinHeight(dp(40));
        btnExtraRestartNow.setOnClickListener(v -> confirmExtraRestart());
        restartActions.addView(btnExtraRestartNow, new LinearLayout.LayoutParams(0, dp(40), 1f));

        extraRestartBanner.addView(restartActions, ral);
        LinearLayout.LayoutParams erl = new LinearLayout.LayoutParams(-1, -2);
        erl.topMargin = dp(12);
        content.addView(extraRestartBanner, erl);

        // 5. Grouped List Card 1: 업데이트 및 커널
        TextView sec1 = new TextView(this);
        sec1.setText(tr("업데이트 및 커널"));
        sec1.setTextSize(13.5f);
        sec1.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sec1.setTextColor(cAccent);
        sec1.setPadding(dp(10), dp(18), dp(10), dp(8));

        LinearLayout card1 = new LinearLayout(this);
        card1.setOrientation(LinearLayout.VERTICAL);
        card1.setBackground(cardBg(cCard, 21, cCardBorder));
        card1.setClipToOutline(true);
        card1.setElevation(dp(1));

        TextView[] kernelSubRef = new TextView[1];
        TextView[] updatesSubRef = new TextView[1];
        int tintBlue = dark ? 0xFF89B6FF : 0xFF285DC9;
        int tintTeal = dark ? 0xFF79DFCA : 0xFF087766;
        int tintIndigo = dark ? 0xFF98BEFF : 0xFF3364BA;
        int tintPurple = dark ? 0xFFC5A6FF : 0xFF7644BD;
        int tintOrange = dark ? 0xFFFFB07A : 0xFFC85A17;

        // Separate group so that a hidden migration does not introduce a divider.
        LinearLayout r14Group=new LinearLayout(this);
        r14Group.setOrientation(LinearLayout.VERTICAL);
        TextView[] r14Sub=new TextView[1];
        addRenewalRow(r14Group,0,tintBlue,R14KernelJob.title(),R14KernelJob.label(this),
                v->KernelMenu.finishR14(this),null,r14Sub);
        r14KernelRow=r14Group;
        r14KernelHint=r14Sub[0];
        renderR14Kernel();
        addRenewalRow(card1, 0, tintTeal, KernelMenu.settingsTitle(this),
                tr("커널 업데이트 확인 · 커널 변경 · KSU 매니저"),
                v -> showKernelSettings(), null, kernelSubRef);
        tvKernelRowSub = kernelSubRef[0];
        kernelEdgeRow=card1.getChildAt(card1.getChildCount()-1);
        card1.addView(r14Group,0,new LinearLayout.LayoutParams(-1,-2));

        addRenewalRow(card1, 1, tintIndigo, bixbyText("updates"),
                tr("저장소: ") + getChannelShortLabel() + tr(" · 자동 확인 · 버전 선택"),
                this::showUpdateMenu, null, updatesSubRef);
        tvUpdatesRowSub = updatesSubRef[0];
        addRenewalRow(card1, 0, tintBlue, OtaPublicFeed.label(this,0), OtaPublicFeed.label(this,1),
                v -> OtaPublicFeed.open(this,v,false),null,null);
        noticeEdgeRow=card1.getChildAt(card1.getChildCount()-1);
        addRenewalRow(card1, 1, tintOrange, OtaPublicFeed.label(this,2), OtaPublicFeed.label(this,3),
                v -> OtaPublicFeed.open(this,v,true),null,null);

        // 6. Grouped List Card 2: 기기 및 지원
        TextView sec2 = new TextView(this);
        sec2.setText(tr("기기 및 지원"));
        sec2.setTextSize(13.5f);
        sec2.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sec2.setTextColor(cAccent);
        sec2.setPadding(dp(10), dp(18), dp(10), dp(8));
        content.addView(sec2);

        LinearLayout card2 = new LinearLayout(this);
        card2.setOrientation(LinearLayout.VERTICAL);
        card2.setBackground(cardBg(cCard, 21, cCardBorder));
        card2.setClipToOutline(true);
        card2.setElevation(dp(1));

        addRenewalRow(card2, 2, tintPurple, bixbyText("device"),
                tr("빅스비 · 호출어 · 펜 · Smart View · 포토 어시스트 · zRAM"),
                v -> showDeviceSettings(), null, null);

        TextView[] autoLogSubRef = new TextView[1];
        addRenewalRow(card2, 3, tintTeal, AutoLogUi.title(this), AutoLogUi.summary(this),
                v -> showAutoLog(), null, autoLogSubRef);
        tvAutoLogRowSub = autoLogSubRef[0];

        TextView[] bugTitleRef = new TextView[1];
        addRenewalRow(card2, 3, tintOrange, tr("버그 리포트"),
                tr("실시간 문의 · 답장 확인 · 기기 진단 및 패치 상태 확인"),
                v -> openFullScreenBugReport(null), bugTitleRef, null);
        tvBugRowTitle = bugTitleRef[0];
        content.addView(card2, new LinearLayout.LayoutParams(-1, -2));
        content.addView(sec1);
        content.addView(card1, new LinearLayout.LayoutParams(-1, -2));

        // Keep hidden btnBugReport reference compatible with legacy methods
        btnBugReport = new Button(this);
        btnBugReport.setVisibility(View.GONE);
        btnBugReport.setOnClickListener(v -> openFullScreenBugReport(null));
        content.addView(btnBugReport);

        io.execute(() -> {
            KernelIdentity current = KernelIdentity.read(this);
            boolean cachedAvailable=UpdateSignals.available(current)&&KernelLockGate.read()!=KernelLockGate.State.UNVERIFIED;
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if(inspectedRevision<0)kernelAvailable=cachedAvailable;
                if (activeKernel == null || activeKernel.kind == KernelIdentity.Kind.UNKNOWN) renderHomeKernel(current);
                renderEdges();
            });
        });

        outer.addView(content, colLp);
        rootScroll.addView(outer, new FrameLayout.LayoutParams(-1, -1));
        return rootScroll;
    }

    void onKernelDiagnosed(KernelIdentity current) {
        if (isFinishing() || isDestroyed() || current.kind == KernelIdentity.Kind.UNKNOWN) return;
        renderHomeKernel(current);
    }

    private void renderHomeKernel(KernelIdentity current) {
        activeKernel = current;
        GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                current.optimized() ? new int[]{0xFF234397, 0xFF2860BA, 0xFF117983}
                                    : new int[]{0xFF303F62, 0xFF435888, 0xFF426B91});
        gradient.setCornerRadius(dp(22));
        heroBannerCard.setBackground(gradient);
        String name = current.kind == KernelIdentity.Kind.UNKNOWN
                ? KernelDisplayOnly.unknownTitle(getResources().getConfiguration().getLocales().get(0))
                : KernelMenu.display(current.image);
        name+=KernelMenu.bootBase(current.image,getResources().getConfiguration().getLocales().get(0));
        if (tvHeroKernelSub != null) tvHeroKernelSub.setText(name);
        if (tvKernelRowSub != null) tvKernelRowSub.setText(name + " · " + tr("커널 업데이트 · 변경"));
        String message = new KernelCompatibility(this, current).warn();
        kernelWarning.setText(message);
        kernelWarning.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
        offerFirstGuide();
    }

    private void addHeroButtonRow(LinearLayout container, Button first, Button second) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams firstSlot = new LinearLayout.LayoutParams(0, dp(48), 1f);
        firstSlot.setMarginEnd(dp(10));
        fitHeroButtonLabel(first);
        fitHeroButtonLabel(second);
        row.addView(first, firstSlot);
        row.addView(second, new LinearLayout.LayoutParams(0, dp(48), 1f));
        LinearLayout.LayoutParams rowSlot = new LinearLayout.LayoutParams(-1, -2);
        if (container.getChildCount() != 0) rowSlot.topMargin = dp(10);
        container.addView(row, rowSlot);
    }

    static boolean showBoostyFor(Locale displayLocale) {
        return "ru".equals(UiText.language(displayLocale));
    }

    private boolean usesRussianUi() {
        // Same effective app resources UiText uses, not the selected device region
        // and not a scan of other entries in the device language preference list.
        android.os.LocaleList locales = getApplication().getResources().getConfiguration().getLocales();
        return showBoostyFor(locales.isEmpty() ? Locale.getDefault() : locales.get(0));
    }

    private void refreshBoostyVisibility() {
        if (btnBoosty != null) btnBoosty.setVisibility(usesRussianUi() ? View.VISIBLE : View.GONE);
    }

    private void openBoosty() {
        if (!usesRussianUi()) return;
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(BOOSTY_DONATE_URL));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException | SecurityException ignored) {
            Toast.makeText(this, "Не удалось открыть Boosty.", Toast.LENGTH_SHORT).show();
        }
    }

    static void bindCoffee(TextView chip, SharedPreferences settings, java.util.function.BooleanSupplier launch) {
        UpdateEdge.show(chip,!settings.getBoolean(COFFEE_OPENED,false),true);
        chip.setOnClickListener(v -> {
            if (!launch.getAsBoolean()) return;
            UpdateEdge.show(chip,false,true);
            settings.edit().putBoolean(COFFEE_OPENED,true).apply();
        });
    }

    private boolean openBuyMeACoffee() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(BUY_ME_A_COFFEE_URL));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return true;
        } catch (android.content.ActivityNotFoundException | SecurityException t) {
            Toast.makeText(this, tr("브라우저를 열 수 없습니다: ") + BUY_ME_A_COFFEE_URL, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private int readLiveZramGb() {
        try (FileInputStream fis = new FileInputStream("/sys/block/zram0/disksize")) {
            byte[] buf = new byte[64];
            int n = fis.read(buf);
            if (n > 0) {
                long bytes = Long.parseLong(new String(buf, 0, n, StandardCharsets.US_ASCII).trim());
                int gb = (int) Math.round(bytes / (1024.0 * 1024.0 * 1024.0));
                if (gb == 4 || gb == 6 || gb == 8 || gb == 12) return gb;
            }
        } catch (Throwable ignored) {}
        int saved = readSavedZramGb();
        return saved > 0 ? saved : 12;
    }

    private File zramDeFile() {
        return new File(createDeviceProtectedStorageContext().getFilesDir(), "zram_gb");
    }

    private int readZramFile(File f) {
        try {
            if (!f.isFile()) return -1;
            try (FileInputStream fis = new FileInputStream(f)) {
                byte[] buf = new byte[32];
                int n = fis.read(buf);
                if (n > 0) {
                    int gb = Integer.parseInt(new String(buf, 0, n, StandardCharsets.UTF_8).trim());
                    if (gb == 4 || gb == 6 || gb == 8 || gb == 12) return gb;
                }
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    private void writeZramRawFile(File f, int gb, boolean sync) throws Exception {
        File parent = f.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(f, false)) {
            fos.write((gb + "\n").getBytes(StandardCharsets.UTF_8));
            fos.flush();
            if (sync) fos.getFD().sync();
        }
    }

    private int readSavedZramGb() {
        int de = readZramFile(zramDeFile());
        if (de > 0) return de;
        int ce = readZramFile(ZRAM_CFG_FILE);
        if (ce > 0) {
            try { writeZramRawFile(zramDeFile(), ce, true); } catch (Throwable ignored) {}
            return ce;
        }
        return -1;
    }

    private String formatZramButtonLabel() {
        int live = readLiveZramGb();
        int saved = readSavedZramGb();
        if (saved > 0 && saved != live) {
            return UiText.format("zRAM 메모리 설정 (%dGB → %dGB)", live, saved);
        }
        return UiText.format("zRAM 메모리 설정 (현재 %dGB)", live);
    }

    private android.util.AtomicFile zramAlgorithmFile(){
        return new android.util.AtomicFile(new File(zramDeFile().getParentFile(),"zram_algo"));
    }

    private boolean supportsLz4(){
        return activeKernel!=null && KernelReleaseNotes.lz4Eligible(activeKernel.image,android.system.Os.uname().version);
    }

    private String readZramAlgorithm(){
        try(FileInputStream f=zramAlgorithmFile().openRead()){
            byte[] buf=new byte[270];
            int n=f.read(buf);
            if(n<=0)return "";
            String a=new String(buf,0,n,StandardCharsets.US_ASCII);
            if(a.equals("lzo\n"))return "lzo";
            if(supportsLz4()&&a.equals("lz4\n"+activeKernel.image.version+"\n"))return "lz4";
        }catch(java.io.IOException ignored){}
        return "";
    }

    private void saveZramAlgorithm(String algo)throws java.io.IOException{
        if("lz4".equals(algo)){
            if(!supportsLz4())throw new java.io.IOException("LZ4 · V4+");
            algo+="\n"+activeKernel.image.version;
        }
        android.util.AtomicFile file=zramAlgorithmFile();
        FileOutputStream out=file.startWrite();
        try{
            out.write((algo+"\n").getBytes(StandardCharsets.US_ASCII));
            out.getFD().sync();
            file.finishWrite(out);
        }catch(java.io.IOException e){file.failWrite(out);throw e;}
    }

    private boolean writeSavedZramGb(int gb,String algo) {
        try {
            String oldAlgo=readZramAlgorithm();
            if(algo!=null)saveZramAlgorithm(algo);
            try{writeZramRawFile(zramDeFile(), gb, true);}
            catch(Exception e){
                if(algo==null)throw e;
                if(oldAlgo.isEmpty())zramAlgorithmFile().delete();
                else saveZramAlgorithm(oldAlgo);
                throw e;
            }
            try {
                if (ensureStoragePermission()) {
                    writeZramRawFile(ZRAM_CFG_FILE, gb, false);
                }
            } catch (Throwable ignored) {}

            return true;
        } catch (Throwable e) {
            Toast.makeText(this, UiText.format("저장 실패: %s", String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void menuAction(LinearLayout content, String label, boolean prominent, Runnable action) {
        Button button=makePillButton(label,prominent?cAccent:cBtnSubBg,prominent?Color.WHITE:cBtnSubText);
        button.setMinimumHeight(dp(48));
        button.setSingleLine(false);
        button.setPadding(dp(12),dp(9),dp(12),dp(9));
        button.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(8);
        content.addView(button,lp);
    }

    private void showZramDialog(View row) {
        int liveGb = readLiveZramGb();
        int savedGb = readSavedZramGb();
        int initialGb = savedGb > 0 ? savedGb : liveGb;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(10));

        TextView tvCur = new TextView(this);
        StringBuilder status = new StringBuilder();
        status.append(UiText.format("현재 적용: %d GB (swappiness 80 고정)", liveGb));
        if (savedGb > 0 && savedGb != liveGb) {
            status.append("\n").append(UiText.format("재부팅 후 %d GB 적용 예정", savedGb));
        }
        String methods="";
        try(FileInputStream f=new FileInputStream("/sys/block/zram0/comp_algorithm")){
            byte[] buf=new byte[512];
            int n=f.read(buf);
            if(n>0)methods=new String(buf,0,n,StandardCharsets.US_ASCII);
        }catch(java.io.IOException ignored){}
        String liveAlgo=methods.contains("[lz4]")?"lz4":methods.contains("[lzo]")?"lzo":"";
        String chosen=readZramAlgorithm();
        if(chosen.isEmpty())chosen=supportsLz4()?liveAlgo:"lzo";
        if(!liveAlgo.isEmpty())status.append(" · ").append(liveAlgo.toUpperCase(java.util.Locale.ROOT));
        if(!chosen.isEmpty()&&!chosen.equals(liveAlgo))status.append(liveAlgo.isEmpty()?" · ":" → ").append(chosen.toUpperCase(java.util.Locale.ROOT));
        tvCur.setText(status.toString());
        tvCur.setTextColor(cTextSecondary);
        tvCur.setTextSize(13.5f);
        box.addView(tvCur);

        android.widget.RadioGroup rg = new android.widget.RadioGroup(this);
        rg.setOrientation(android.widget.RadioGroup.VERTICAL);
        LinearLayout.LayoutParams rgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rgLp.topMargin = dp(10);

        int[] values = new int[]{4, 6, 8, 12};
        String[] labels = new String[]{
                tr("4 GB (비추천 · 고부하 시 포화)"),
                tr("6 GB (추천 · 가장 빠르고 잔렉 최소)"),
                tr("8 GB (기기 RAM 1:1)"),
                tr("12 GB (기존 · 앱 유지 최우선)")
        };
        int[] btnIds = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(this);
            btnIds[i] = View.generateViewId();
            rb.setId(btnIds[i]);
            rb.setText(labels[i]);
            rb.setTextColor(cTextPrimary);
            rb.setTextSize(14.5f);
            rb.setPadding(dp(4), dp(6), dp(4), dp(6));
            rb.setMinimumHeight(dp(48));
            rg.addView(rb);
            if (values[i] == initialGb) rg.check(btnIds[i]);
        }
        box.addView(rg, rgLp);
        TextView type=new TextView(this);
        type.setText(QaLocale.text(getResources().getConfiguration().getLocales().get(0),
            "압축 방식 · 재부팅 후 적용","Compression · applied on restart","圧縮方式 · 再起動後に適用",
            "压缩方式 · 重启后生效","壓縮方式 · 重新啟動後套用","Kiểu nén · sau khi khởi động lại","Сжатие · после перезагрузки"));
        type.setTextColor(cTextSecondary);type.setPadding(0,dp(10),0,0);box.addView(type);
        android.widget.RadioGroup algorithms=new android.widget.RadioGroup(this);
        algorithms.setOrientation(LinearLayout.HORIZONTAL);
        if(!supportsLz4())type.append("  ·  LZ4 (V4+)");
        int lz4Id=View.generateViewId();
        for(String algo:new String[]{"lzo","lz4"}){
            if("lz4".equals(algo)&&!supportsLz4())continue;
            android.widget.RadioButton option=new android.widget.RadioButton(this);
            option.setId(algo.equals("lz4")?lz4Id:View.generateViewId());
            option.setText(algo.toUpperCase(java.util.Locale.ROOT));
            option.setTextColor(cTextPrimary);option.setMinimumHeight(dp(48));
            option.setEnabled(methods.isEmpty()||java.util.Arrays.asList(methods.replace("[","").replace("]","").trim().split("\\s+")).contains(algo));
            algorithms.addView(option,new android.widget.RadioGroup.LayoutParams(0,-2,1));
            if(option.isEnabled()&&algo.equals(chosen.isEmpty()?"lzo":chosen))algorithms.check(option.getId());
        }
        if(algorithms.getCheckedRadioButtonId()==-1){
            for(int i=0;i<algorithms.getChildCount();i++)if(algorithms.getChildAt(i).isEnabled()){
                algorithms.check(algorithms.getChildAt(i).getId());break;
            }
        }
        box.addView(algorithms);

        LinearLayout benchCard = new LinearLayout(this);
        benchCard.setOrientation(LinearLayout.VERTICAL);
        benchCard.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(dp(14));
        cardBg.setColor(dark ? Color.parseColor("#1E222A") : Color.parseColor("#F1F4F9"));
        benchCard.setBackground(cardBg);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = dp(12);

        TextView tvBenchTitle = new TextView(this);
        tvBenchTitle.setText(tr("TB371FC 실기기 벤치마크 (7개 앱 + 4GB 압박)"));
        tvBenchTitle.setTextColor(cTextPrimary);
        tvBenchTitle.setTextSize(13.5f);
        tvBenchTitle.setTypeface(null, Typeface.BOLD);
        benchCard.addView(tvBenchTitle);

        TextView tvBenchBody = new TextView(this);
        tvBenchBody.setText(
                tr("• 4 GB: 전환 2.30초 · 최악 멈칫 1.85초 · 막힘 10.79초 · 리로드 5/7") + "\n"
                + tr("• 6 GB (추천): 전환 1.03초 · 최악 멈칫 1.35초 · 막힘 5.97초 · 리로드 4/7") + "\n"
                + tr("• 8 GB: 전환 1.93초 · 최악 멈칫 3.50초 · 막힘 8.94초 · 리로드 6/7") + "\n"
                + tr("• 12 GB (기본): 전환 1.13초 · 최악 멈칫 2.60초 · 막힘 9.49초 · 리로드 1/7") + "\n"
                + tr("※ swappiness 80 고정 기준. 변경 사항은 재부팅 후 적용됩니다."));
        tvBenchBody.setTextColor(cTextSecondary);
        tvBenchBody.setTextSize(12.2f);
        tvBenchBody.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(6);
        benchCard.addView(tvBenchBody, bodyLp);
        menuAction(box,tr("저장만 하기"),true,()->saveMemory(rg,btnIds,values,algorithms,lz4Id,false));
        menuAction(box,tr("적용 후 재부팅"),false,()->saveMemory(rg,btnIds,values,algorithms,lz4Id,true));
        menuAction(box,tr("닫기"),false,devicePage::closeMenu);
        box.addView(benchCard,cardLp);
        devicePage.showMenu(row,box,tr("zRAM 메모리 설정"),400);
    }

    private void saveMemory(android.widget.RadioGroup group,int[] ids,int[] sizes,android.widget.RadioGroup algorithms,int lz4Id,boolean reboot) {
        int choice=algorithms.getCheckedRadioButtonId();
        String algo=choice==View.NO_ID?null:choice==lz4Id?"lz4":"lzo";
        int selected=group.getCheckedRadioButtonId();
        for(int i=0;i<ids.length;i++){
            if(ids[i]!=selected)continue;
            if(reboot && !KernelMenu.allowReboot(this))return;
            if(!writeSavedZramGb(sizes[i],algo))return;
            devicePage.closeMenu();
            devicePage.refresh(formatZramButtonLabel(),null);
            if(reboot)triggerReboot();
            else Toast.makeText(this,UiText.format("저장됨: 재부팅 시 %dGB가 적용됩니다.",sizes[i]),Toast.LENGTH_LONG).show();
            return;
        }
    }

    // ===================== PAGE 2: KernelPanel-Aligned Detail Screen =====================
    private View buildDetailPage() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBgDetail);

        // Top Toolbar
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(20), dp(14), dp(20), dp(10));

        TextView btnBack = new TextView(this);
        btnBack.setText("←");
        btnBack.setTextSize(20);
        btnBack.setTextColor(cTextPrimary);
        btnBack.setGravity(Gravity.CENTER);
        btnBack.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x285478B9), cardBg(cCard, 22, cCardBorder), null));
        btnBack.setOnClickListener(v -> onBackPressed());
        toolbar.addView(btnBack, new LinearLayout.LayoutParams(dp(42), dp(42)));

        tvToolbarTitle = new TextView(this);
        tvToolbarTitle.setText(tr("소프트웨어 업데이트"));
        tvToolbarTitle.setTextSize(20);
        tvToolbarTitle.setTypeface(tfOneUiBold);
        tvToolbarTitle.setTextColor(cTextPrimary);
        tvToolbarTitle.setPadding(dp(12), 0, dp(8), 0);
        toolbar.addView(tvToolbarTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView btnMore = new TextView(this);
        btnMore.setText("⋮");
        btnMore.setTextSize(20);
        btnMore.setTextColor(cTextPrimary);
        btnMore.setGravity(Gravity.CENTER);
        btnMore.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x285478B9), cardBg(cCard, 22, cCardBorder), null));
        btnMore.setOnClickListener(this::showOverflowMenu);
        toolbar.addView(btnMore, new LinearLayout.LayoutParams(dp(42), dp(42)));

        root.addView(toolbar);

        ScrollView scrollMain = new ScrollView(this);
        scrollMain.setFillViewport(true);
        FrameLayout outer = new FrameLayout(this);
        outer.setPadding(dp(20), dp(8), dp(20), dp(24));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams colLp = new FrameLayout.LayoutParams(
                getResources().getConfiguration().screenWidthDp > 780 ? dp(740) : FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        colLp.gravity = Gravity.CENTER_HORIZONTAL;

        // Top summary card
        LinearLayout boxSummary = new LinearLayout(this);
        boxSummary.setOrientation(LinearLayout.VERTICAL);
        boxSummary.setBackground(cardBg(cCard, 21, cCardBorder));
        boxSummary.setPadding(dp(20), dp(18), dp(20), dp(18));
        LinearLayout.LayoutParams sumLp = new LinearLayout.LayoutParams(-1, -2);
        sumLp.bottomMargin = dp(12);

        tvMainTitle = new TextView(this);
        tvMainTitle.setTextSize(24);
        tvMainTitle.setTypeface(tfOneUiBold);
        tvMainTitle.setTextColor(cTextPrimary);
        tvMainTitle.setLineSpacing(dp(4), 1.0f);
        tvMainTitle.setPadding(0, 0, 0, dp(8));
        boxSummary.addView(tvMainTitle);

        tvMainBody = new TextView(this);
        tvMainBody.setTextSize(14.5f);
        tvMainBody.setLineSpacing(dp(5), 1.0f);
        tvMainBody.setTextColor(cTextSecondary);
        boxSummary.addView(tvMainBody);
        content.addView(boxSummary, sumLp);

        // Progress block card
        boxProgress = new LinearLayout(this);
        boxProgress.setOrientation(LinearLayout.VERTICAL);
        boxProgress.setBackground(cardBg(cCard, 21, cCardBorder));
        boxProgress.setPadding(dp(20), dp(18), dp(20), dp(18));
        boxProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progCardLp = new LinearLayout.LayoutParams(-1, -2);
        progCardLp.bottomMargin = dp(12);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgressTintList(ColorStateList.valueOf(cAccent));
        boxProgress.addView(progressBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(6)));

        LinearLayout progRow = new LinearLayout(this);
        progRow.setOrientation(LinearLayout.HORIZONTAL);
        progRow.setPadding(0, dp(10), 0, 0);

        tvProgressLeft = new TextView(this);
        tvProgressLeft.setTextSize(13.5f);
        tvProgressLeft.setTextColor(cTextSecondary);
        progRow.addView(tvProgressLeft, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        tvProgressRight = new TextView(this);
        tvProgressRight.setTextSize(13.5f);
        tvProgressRight.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvProgressRight.setTextColor(cTextPrimary);
        progRow.addView(tvProgressRight);

        boxProgress.addView(progRow);

        tvProgressBytes = new TextView(this);
        tvProgressBytes.setTextSize(12.5f);
        tvProgressBytes.setTextColor(cTextSecondary);
        tvProgressBytes.setPadding(0, dp(4), 0, 0);
        boxProgress.addView(tvProgressBytes);

        content.addView(boxProgress, progCardLp);

        divWhatsNew = new View(this);
        divWhatsNew.setBackgroundColor(Color.TRANSPARENT);
        content.addView(divWhatsNew, new LinearLayout.LayoutParams(-1, 1));

        boxWhatsNew = new LinearLayout(this);
        boxWhatsNew.setOrientation(LinearLayout.VERTICAL);
        boxWhatsNew.setBackground(cardBg(cCard, 21, cCardBorder));
        boxWhatsNew.setPadding(dp(20), dp(18), dp(20), dp(18));
        LinearLayout.LayoutParams wnLp = new LinearLayout.LayoutParams(-1, -2);
        wnLp.bottomMargin = dp(12);

        TextView tvWnTitle = new TextView(this);
        tvWnTitle.setText(tr("새로운 기능"));
        tvWnTitle.setTextSize(15.5f);
        tvWnTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvWnTitle.setTextColor(cAccent);
        tvWnTitle.setPadding(0, 0, 0, dp(10));
        boxWhatsNew.addView(tvWnTitle);

        tvWhatsNewBody = new LinearLayout(this);
        tvWhatsNewBody.setOrientation(LinearLayout.VERTICAL);
        boxWhatsNew.addView(tvWhatsNewBody);

        content.addView(boxWhatsNew, wnLp);

        divInfo = new View(this);
        divInfo.setBackgroundColor(Color.TRANSPARENT);
        content.addView(divInfo, new LinearLayout.LayoutParams(-1, 1));

        boxInfo = new LinearLayout(this);
        boxInfo.setOrientation(LinearLayout.VERTICAL);
        boxInfo.setBackground(cardBg(cCard, 21, cCardBorder));
        boxInfo.setPadding(dp(20), dp(18), dp(20), dp(18));

        tvInfoHeader = new TextView(this);
        tvInfoHeader.setText(tr("소프트웨어 업데이트 정보"));
        tvInfoHeader.setTextSize(15.5f);
        tvInfoHeader.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvInfoHeader.setTextColor(cAccent);
        tvInfoHeader.setPadding(0, 0, 0, dp(10));
        boxInfo.addView(tvInfoHeader);

        tvInfoBody = new TextView(this);
        tvInfoBody.setTextSize(14);
        tvInfoBody.setLineSpacing(dp(5), 1.0f);
        tvInfoBody.setTextColor(cTextSecondary);
        boxInfo.addView(tvInfoBody);

        content.addView(boxInfo, new LinearLayout.LayoutParams(-1, -2));

        outer.addView(content, colLp);
        scrollMain.addView(outer, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scrollMain, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom Buttons
        boxButtons = new LinearLayout(this);
        boxButtons.setOrientation(LinearLayout.HORIZONTAL);
        boxButtons.setGravity(Gravity.CENTER);
        boxButtons.setPadding(dp(20), dp(12), dp(20), dp(20));

        int primaryBtnColor = dark ? Color.parseColor("#2563EB") : Color.parseColor("#1D4ED8");
        btnLeft = makePillButton(tr("나중에"), cBtnSubBg, cBtnSubText);
        btnRight = makePillButton(tr("다운로드"), primaryBtnColor, Color.WHITE);

        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        leftLp.rightMargin = dp(12);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, dp(48), 1f);

        boxButtons.addView(btnLeft, leftLp);
        boxButtons.addView(btnRight, rightLp);
        root.addView(boxButtons);

        return root;
    }

    private View makeDivider() {
        View v = new View(this);
        v.setBackgroundColor(cDivider);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
        return v;
    }

    private Button makePillButton(String text, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(15.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(textColor);
        b.setBackground(pillBg(bgColor, 24));
        b.setStateListAnimator(null);
        return b;
    }

    private void fitHeroButtonLabel(Button button) {
        button.setMaxLines(1);
        button.setHorizontallyScrolling(false);
        button.setPaddingRelative(dp(12), button.getPaddingTop(), dp(12), button.getPaddingBottom());
        button.setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, TypedValue.COMPLEX_UNIT_SP);
    }

    private void showHeroPage() {
        showingDetail = false;
        pageDetail.setVisibility(View.GONE);
        pageHero.setVisibility(View.VISIBLE);
        renderEdges();
    }

    private void showDetailPage() {
        showingDetail = true;
        pageHero.setVisibility(View.GONE);
        renderEdges();
        pageDetail.setVisibility(View.VISIBLE);
    }

    private boolean localTrial(){
        return false; // Local diagnostic sample releases are excluded from production.
    }

    private boolean hasNewRelease() {
        if(localTrial() && latestReleaseCode<=26)return false;
        return latestRelease != null && lastError == null
                && OtaEntryPolicy.hasNewerRelease(latestReleaseCode, installedCode);
    }

    private boolean pendingMatchesRelease(JSONObject release) {
        if (pendingZip == null || !pendingZip.isFile() || release == null) return false;
        if (!release.optString("sha256","").equalsIgnoreCase(savedRomHash())) return false;
        return OtaEntryPolicy.matchesPending(romName(pendingZip),
                prefs().getString(KEY_PENDING_FILE, ""), release.optString("file_name", ""));
    }

    private void renderHeroIdle() {
        loadInstalledVersion();
        if (tvHeroKicker != null) tvHeroKicker.setText("TB371FC · " + installedName);
        if (tvUpdatesRowSub != null) {
            tvUpdatesRowSub.setText(tr("저장소: ") + getChannelShortLabel() + tr(" · 자동 확인 · 버전 선택"));
        }
        heroSpinner.setVisibility(View.GONE);
        btnHeroAction.setEnabled(true);
        btnHeroAction.setAlpha(1f);

        if(localTrial() && pendingZip==null && !hasNewRelease()){
            boxHeroStatus.setVisibility(View.VISIBLE);
            tvHeroStatus.setText(bixbyText("test_build"));
            tvHeroSubStatus.setVisibility(View.VISIBLE);
            tvHeroSubStatus.setText(installedName+(lastError==null?"":"\n"+lastError));
            btnHeroAction.setText(tr("업데이트 확인"));
        } else if (hasNewRelease()) {
            boxHeroStatus.setVisibility(View.VISIBLE);
            tvHeroStatus.setText(tr("소프트웨어 업데이트 가능"));
            tvHeroSubStatus.setVisibility(View.VISIBLE);
            tvHeroSubStatus.setText(UiText.format("새 버전: %1$s", latestRelease.optString("version_name", "")));
            btnHeroAction.setText(tr("업데이트 적용"));
        } else if (pendingZip != null) {
            boxHeroStatus.setVisibility(View.VISIBLE);
            tvHeroStatus.setText(tr("업데이트 설치 준비 완료"));
            tvHeroSubStatus.setVisibility(View.VISIBLE);
            tvHeroSubStatus.setText(romName(pendingZip));
            btnHeroAction.setText(tr("업데이트 적용"));
        } else if (hasCheckedOnce && lastError != null) {
            boxHeroStatus.setVisibility(View.VISIBLE);
            tvHeroStatus.setText(tr("서버에 연결할 수 없습니다."));
            tvHeroSubStatus.setVisibility(View.VISIBLE);
            tvHeroSubStatus.setText(lastError);
            btnHeroAction.setText(tr("업데이트 확인"));
        } else if (hasCheckedOnce) {
            String lastChk = prefs().getString(KEY_LAST_CHECK, "");
            boxHeroStatus.setVisibility(View.VISIBLE);
            tvHeroStatus.setText(tr("소프트웨어가 최신 버전입니다."));
            tvHeroSubStatus.setVisibility(View.VISIBLE);
            tvHeroSubStatus.setText(tr("현재 버전: ") + installedName
                    + (lastChk.isEmpty() ? "" : (tr("\n마지막 확인: ") + lastChk)));
            btnHeroAction.setText(tr("업데이트 확인"));
        } else {
            // Pure stock One UI 9.0 idle look: ONLY "One UI 9.0" + aurora glow + "업데이트 확인"
            boxHeroStatus.setVisibility(View.GONE);
            btnHeroAction.setText(tr("업데이트 확인"));
        }
    }

    private void onHeroButtonClick() {
        if (busy) return;
        loadInstalledVersion();
        if(reimportZip!=null){findCopiedPackage();return;}
        if (hasNewRelease()) {
            isLastUpdateMode = false;
            activeRelease = latestRelease;
            showDetailPage();
            if (pendingMatchesRelease(activeRelease)) {
                renderInstallConfirmScreen();
            } else {
                renderDownloadConfirmOrProgress(activeRelease);
            }
        } else if (pendingZip != null) {
            isLastUpdateMode = false;
            activeRelease = null;
            showDetailPage();
            renderInstallConfirmScreen();
        } else {
            checkUpdates(true);
        }
    }

    private void showOverflowMenu(View anchor) {
        OtaPicker.show(this,anchor,tr("소프트웨어 업데이트"),
            new String[]{bixbyText("device"),bixbyText("updates"),KernelMenu.settingsTitle(this),
                ProductSystemOta.title(this)},-1,i->{
                if(i==0)showDeviceSettings();
                else if(i==1)anchor.post(()->showUpdateMenu(anchor));
                else if(i==2)showKernelSettings();
                else showProductSystemUpdates();
            });
    }

    private void showProductSystemUpdates() {
        if(busy||pendingZip!=null){
            productUpdateNotice(ProductSystemOta.text(this,
                "기존 업데이트 작업이 끝난 뒤 다시 확인해 주세요.","Finish the existing update before checking."));
            return;
        }
        loadInstalledVersion();
        final int visible=installedCode;
        busy=true;
        io.execute(()->{
            List<ProductSystemOta.Release> releases=null;
            String failure=null;
            try{
                ProductSystemOta.requireRecovery(this);
                String device=ProductSystemOta.device();
                int source=R11OtaAuthority.productSourceVersion(visible);
                if(source<=0)throw new java.io.IOException("unverified product source");
                releases=ProductSystemOta.releases(new JSONObject(fetchManifestJson(DEFAULT_MANIFEST_URL)),device,source);
            }catch(ProductSystemOta.Unsupported blocked){
                failure=ProductSystemOta.text(this,"이 시스템은 제품 업데이트에 필요한 공식 Recovery 권한을 부여하지 않았습니다.",
                    "This system has not granted the required official Recovery permission.");
            }catch(Exception unavailable){
                failure=ProductSystemOta.text(this,"현재 제품 버전 또는 배포 목록을 확인할 수 없습니다.",
                    "The current product build or official release list could not be verified.");
            }
            final List<ProductSystemOta.Release> list=releases;
            final String problem=failure;
            main.post(()->{
                busy=false;
                if(isFinishing()||isDestroyed())return;
                renderHeroIdle();
                if(problem!=null){productUpdateNotice(problem);return;}
                if(list==null||list.isEmpty()){
                    productUpdateNotice(ProductSystemOta.text(this,"이 빌드에 맞는 정식 제품 업데이트가 없습니다.",
                        "There is no official product update for this build."));
                    return;
                }
                String[] labels=new String[list.size()];
                for(int j=0;j<labels.length;j++)labels[j]=list.get(j).label();
                OtaSurface.dialog(this).setTitle(ProductSystemOta.title(this))
                    .setItems(labels,(d,j)->reviewProductSystemUpdate(list.get(j)))
                    .setNegativeButton(android.R.string.cancel,null).show();
            });
        });
    }

    private void reviewProductSystemUpdate(ProductSystemOta.Release r) {
        if(busy||pendingZip!=null||isDestroyed()||isFinishing())return;
        loadInstalledVersion();
        final int visible=installedCode;
        busy=true;
        io.execute(()->{
            android.app.PendingIntent ticket=null;
            boolean locked=KernelMenu.beginRom();
            try {
                if(locked){
                    int source=R11OtaAuthority.productSourceVersion(visible);
                    ticket=ProductSystemOta.prepare(this,r,source);
                }
            } catch(Exception unavailable) {
                // No legacy RomQueue fallback, no partition write, and no reboot here.
            } finally {
                if(locked)KernelMenu.endRom();
            }
            final android.app.PendingIntent review=ticket;
            main.post(()->{
                busy=false;
                if(isFinishing()||isDestroyed())return;
                if(review!=null)try{
                    startIntentSenderForResult(review.getIntentSender(),ProductSystemOta.REQUEST_REVIEW,
                        null,0,0,0);
                    return;
                }catch(Exception unavailable){/* A private review is never presumed to have started. */}
                productUpdateNotice(ProductSystemOta.text(this,"승인된 제품 업데이트 검토를 시작하지 못했습니다.",
                    "The approved product update review could not be opened."));
            });
        });
    }

    private void productUpdateNotice(String text) {
        OtaSurface.dialog(this).setTitle(ProductSystemOta.title(this)).setMessage(text)
            .setPositiveButton(android.R.string.ok,null).show();
    }

    private boolean openPendingKernelNotice() {
        if (!kernelNoticePending || !guideResumed || !hasWindowFocus()
                || isFinishing() || isDestroyed()) return false;
        kernelNoticePending = false;
        if (busy || isDownloading || firstKernelDialog != null) {
            Toast.makeText(this, KernelPush.deferMessage(this), Toast.LENGTH_SHORT).show();
        } else {
            KernelMenu.open(this);
        }
        return true;
    }

    private void showKernelSettings() {
        KernelMenu.settings(this, kernelManager::choose);
    }

    private KernelIdentity activeKernel;
    private android.app.Dialog firstKernelDialog;
    private boolean recreateFirstGuide,guideResumed,guideChecking,guideChecked;
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if (!focus || !guideResumed) return;
        refreshAutoLogRow();
        if (!openPendingAutoLogNotice() && !openPendingKernelNotice() && !openNotice() && !offerR14()) offerFirstGuide();
    }
    @Override protected void onPause(){
        guideResumed=false;
        prefs().unregisterOnSharedPreferenceChangeListener(edgeChanged);
        getSharedPreferences("stock16",0).unregisterOnSharedPreferenceChangeListener(edgeChanged);
        getSharedPreferences("kernel_catalog",0).unregisterOnSharedPreferenceChangeListener(edgeChanged);
        OtaDownload.watch(null);
        renderEdges();
        if(autoLogUi!=null)autoLogUi.pause();
        if(romConsent!=null)romConsent.dismissPrompt();
        super.onPause();
    }
    private boolean openPendingAutoLogNotice(){
        if(!autoLogNoticePending||!guideResumed||isFinishing()||isDestroyed()
                ||!getWindow().getDecorView().isAttachedToWindow())return false;
        autoLogNoticePending=false;
        showAutoLog();
        return true;
    }
    private void showAutoLog(){
        if(autoLogUi==null)autoLogUi=new AutoLogUi(this,this::refreshAutoLogRow);
        autoLogUi.show();
    }
    private void refreshAutoLogRow(){
        if(tvAutoLogRowSub!=null)tvAutoLogRowSub.setText(AutoLogUi.summary(this));
    }
    private void offerFirstGuide(){
        KernelIdentity current=activeKernel;
        if(!guideResumed||!hasWindowFocus()||guideChecking||guideChecked||current==null||current.kind!=KernelIdentity.Kind.ORIGINAL||isFinishing()||isDestroyed()
                ||pendingZip!=null||isDownloading||isLastUpdateMode||firstKernelDialog!=null
                ||(!recreateFirstGuide&&prefs().getBoolean(FirstUpgrade.SEEN,false)))return;
        String version=installedName;
        guideChecking=true;
        io.execute(()->{
            boolean eligible=FirstUpgrade.detect(version,OTA_DIR);
            main.post(()->{
                guideChecking=false;
                if(!eligible){guideChecked=true;return;}
                if(!guideResumed||!hasWindowFocus()||isFinishing()||isDestroyed()||firstKernelDialog!=null||isDownloading||pendingZip!=null
                        ||pageHero.getVisibility()!=View.VISIBLE||!version.equals(installedName))return;
                firstKernelDialog=KernelPanel.firstUpgrade(this,current);
                recreateFirstGuide=false;
                prefs().edit().putBoolean(FirstUpgrade.SEEN,true).apply();
            });
        });
    }
    private void showDeviceSettings(){
        if(activeKernel==null){
            io.execute(()->{
                KernelIdentity id=KernelIdentity.read(this);
                main.post(()->{
                    if (isFinishing() || isDestroyed()) return;
                    if (activeKernel == null) renderHomeKernel(id);
                    showDeviceSettings();
                });
            });
            return;
        }
        if(devicePage!=null)devicePage.close();
        devicePage=new DeviceSettingsPage(this, new KernelCompatibility(this,activeKernel), (id,row)->{
            if(id!=4 && id!=6 && id!=7 && !canOpenBixbyMenu()){bixbyUnavailable();return;}
            switch(id){
                case 1:showBixbyMenu(row);break;
                case 3:
                    Intent penLaunch=getPackageManager().getLaunchIntentForPackage("com.tb371fc.pencompanion");
                    if(penLaunch==null)penLaunch=new Intent().setClassName("com.tb371fc.pencompanion","com.tb371fc.pencompanion.MainActivity");
                    try{startActivity(penLaunch);}catch(android.content.ActivityNotFoundException | SecurityException ex){new PenSettingsPreview(this).show();}
                    break;
                case 2:
                    Intent launch=new Intent().setClassName("kr.tb371.svamanager","kr.tb371.svamanager.Guide");
                    try{startActivity(launch);}catch(android.content.ActivityNotFoundException | SecurityException ex){bixbyUnavailable();}
                    break;
                case 5:showPhotoAssistMenu(row);break;
                case 6:showZramDialog(row);break;
            }
        });
        devicePage.show(installedName,formatZramButtonLabel(),null,canOpenBixbyMenu());
    }
    private void showUpdateMenu(View anchor) {
        Dialog dlg = new Dialog(this, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);
        dlg.setOwnerActivity(this);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(14), dp(18), dp(18));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(7), 0, 0, dp(6));

        TextView title = new TextView(this);
        title.setText(bixbyText("updates"));
        title.setTextSize(22);
        title.setTextColor(cTextPrimary);
        title.setIncludeFontPadding(false);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        OtaSurface.header(title,dark);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        View closeBtn = heroIconGraphic(5, cTextSecondary);
        OtaSurface.control(closeBtn,getString(android.R.string.cancel),dark);
        closeBtn.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        closeBtn.setFocusable(true);
        closeBtn.setOnClickListener(v -> dlg.dismiss());
        top.addView(closeBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        body.addView(top);

        TextView subtitle = new TextView(this);
        subtitle.setText(installedName + " · " + getChannelShortLabel() + " · " + OtaCheckJobService.formatInterval(this));
        subtitle.setTextSize(13);
        subtitle.setTextColor(cTextSecondary);
        subtitle.setPadding(dp(7), 0, dp(7), dp(12));
        body.addView(subtitle);

        int tintBlue = dark ? 0xFF89B6FF : 0xFF285DC9;
        int tintTeal = dark ? 0xFF79DFCA : 0xFF087766;
        int tintIndigo = dark ? 0xFF98BEFF : 0xFF3364BA;
        int tintPurple = dark ? 0xFFC5A6FF : 0xFF7644BD;
        int tintOrange = dark ? 0xFFFFB07A : 0xFFC85A17;
        int tintDanger = dark ? 0xFFF87171 : 0xFFDC2626;

        // Group 1: Install & Download
        LinearLayout card1 = new LinearLayout(this);
        card1.setOrientation(LinearLayout.VERTICAL);
        card1.setBackground(cardBg(cCard, 21, cCardBorder));
        card1.setClipToOutline(true);
        card1.setElevation(dp(1));

        addRenewalRow(card1, 1, tintBlue, tr("마지막 업데이트"),
                tr("현재 설치된 버전과 변경 사항 확인"),
                v -> {
                    dlg.dismiss();
                    isLastUpdateMode = true;
                    showDetailPage();
                    renderLastUpdateScreen();
                    if (latestRelease == null) checkUpdates(false);
                }, null, null);

        addRenewalRow(card1, 0, tintTeal, tr("버전 선택 설치"),
                tr("이전 또는 특정 릴리스 버전 선택"),
                v -> {
                    dlg.dismiss();
                    requestRelease(anchor,false);
                }, null, null);

        addRenewalRow(card1, 1, tintIndigo, tr("최신 버전 다시 다운로드"),
                tr("최신 OTA 패키지를 처음부터 다시 받기"),
                v -> {
                    dlg.dismiss();
                    requestRelease(anchor,true);
                }, null, null);

        addRenewalRow(card1, 3, tintPurple, patchText(0), patchText(1),
                v -> {
                    dlg.dismiss();
                    showPatches(anchor);
                }, null, null);

        addRenewalRow(card1, 1, tintOrange, forceText(0), forceText(1),
                v -> {
                    dlg.dismiss();
                    forceReinstall(anchor);
                }, null, null);
        body.addView(card1, new LinearLayout.LayoutParams(-1, -2));

        // Group 2: Channel, Schedule, Support
        LinearLayout card2 = new LinearLayout(this);
        card2.setOrientation(LinearLayout.VERTICAL);
        card2.setBackground(cardBg(cCard, 21, cCardBorder));
        card2.setClipToOutline(true);
        card2.setElevation(dp(1));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(-1, -2);
        lp2.topMargin = dp(12);

        addRenewalRow(card2, 2, tintPurple, tr("업데이트 저장소"),
                getChannelShortLabel() + tr(" · 공식 / 테스트 / 직접 입력"),
                v -> {
                    dlg.dismiss();
                    showServerUrlDialog();
                }, null, null);

        addRenewalRow(card2, 1, tintBlue, tr("자동 확인 주기"),
                OtaCheckJobService.formatInterval(this),
                v -> {
                    showAutoCheckIntervalDialog(v,dlg);
                }, null, null);

        addRenewalRow(card2, 3, tintTeal, AutoLogUi.title(this), AutoLogUi.summary(this),
                v -> {dlg.dismiss();showAutoLog();}, null, null);

        addRenewalRow(card2, 3, tintOrange, tr("내 버그 리포트 / 답장 확인"),
                tr("문의 내역 조회 및 개발자 채팅"),
                v -> {
                    dlg.dismiss();
                    openFullScreenBugReport(null);
                }, null, null);
        body.addView(card2, lp2);


        ScrollView scroll = new ScrollView(this);
        scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
        scroll.setAccessibilityPaneTitle(bixbyText("updates"));
        scroll.setBackground(cardBg(cBgHero, 29, 0));
        scroll.setClipToOutline(true);
        dlg.setContentView(scroll);

        View decor = getWindow().getDecorView();
        View.OnAttachStateChangeListener watcher = new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) {}
            public void onViewDetachedFromWindow(View v) { if (dlg.isShowing()) dlg.dismiss(); }
        };
        dlg.setOnShowListener(d -> decor.addOnAttachStateChangeListener(watcher));
        dlg.setOnDismissListener(d -> decor.removeOnAttachStateChangeListener(watcher));

        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setDimAmount(0.40f);
            w.setGravity(Gravity.CENTER);
        }
        dlg.show();
        if (w != null) {
            android.graphics.Rect bounds = getWindowManager().getCurrentWindowMetrics().getBounds();
            int width = Math.min(dp(518), Math.max(1, bounds.width() - dp(32)));
            w.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private final KernelManagerInstaller kernelManager = new KernelManagerInstaller(this, io, this::canOpenBixbyMenu);
    private final PhotoAssist photoAssist = new PhotoAssist(this, io, this::canOpenBixbyMenu);

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("r10KernelNoticePending", kernelNoticePending);
        state.putBoolean("edgeOpen",noticePending);
        super.onSaveInstanceState(state);
        kernelManager.save(state);
        state.putBoolean("r10KernelDialog",firstKernelDialog!=null&&firstKernelDialog.isShowing());
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PhotoAssist.REQUEST) {
            photoAssist.inspect(true);
        } else if (requestCode == HomeUpdate.REQUEST) {
            if (devicePage != null) devicePage.homeReturned();
        } else {
            kernelManager.onActivityResult(requestCode, resultCode, data);
        }
    }

    // Bixby is a separate side-key action. Leave registration and policy to SecSettings.
    private boolean checkBixbyOnReturn;

    private String bixbyText(String key) {
        return QaLocale.get(getResources().getConfiguration().getLocales().get(0), key);
    }

    private boolean canOpenBixbyMenu() {
        try {
            android.os.UserManager users = getSystemService(android.os.UserManager.class);
            android.app.KeyguardManager lock = getSystemService(android.app.KeyguardManager.class);
            return users != null && users.isSystemUser() && users.isUserUnlocked()
                    && lock != null && !lock.isDeviceLocked()
                    && Settings.Global.getInt(getContentResolver(), Settings.Global.DEVICE_PROVISIONED, 0) == 1;
        } catch (RuntimeException unavailable) {
            return false;
        }
    }

    private LinearLayout deviceActionBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(14));
        return box;
    }

    private void showBixbyMenu(View row) {
        if (!canOpenBixbyMenu()) return;
        LinearLayout box = deviceActionBox();
        menuAction(box, bixbyText("power_set"),
                true, () -> {
                    devicePage.closeMenu();
                    if (canOpenBixbyMenu()) openBixbySideKey();
                });
        menuAction(box, bixbyText("power_check"),
                false, () -> {
                    devicePage.closeMenu();
                    if (canOpenBixbyMenu()) showBixbyKeyStatus();
                });
        devicePage.showMenu(row, box, bixbyText("power"), 400);
    }

    private void showPhotoAssistMenu(View row) {
        LinearLayout box = deviceActionBox();
        menuAction(box, bixbyText("photo_check"), true, () -> {
            devicePage.closeMenu();
            photoAssist.inspect(false);
        });
        devicePage.showMenu(row, box, bixbyText("photo"), 400);
    }

    private void bixbyUnavailable() {
        Toast.makeText(this, bixbyText("unavailable"), Toast.LENGTH_LONG).show();
    }

    private void openBixbySideKey() {
        try {
            if (Settings.System.getInt(getContentResolver(), "dedicated_app_side_switch", 0) != 0) {
                bixbyUnavailable();
                return;
            }
            Bundle args = new Bundle();
            args.putInt("pressType", 1);
            Intent choose = new Intent("com.samsung.android.intent.action.SIDE_KEY_LONG_PRESS_SETTINGS")
                    .setClassName("com.android.settings", "com.android.settings.Settings$FunctionKeyLongPressSettingsActivity")
                    .putExtra(":settings:show_fragment_args", args);
            try {
                startActivity(choose);
            } catch (android.content.ActivityNotFoundException missingPage) {
                startActivity(new Intent("com.samsung.android.intent.action.SIDE_KEY_SETTINGS")
                        .setClassName("com.android.settings", "com.android.settings.Settings$FunctionKeySettingsActivity"));
            }
            checkBixbyOnReturn = true;
            Toast.makeText(this, bixbyText("select_bixby"), Toast.LENGTH_LONG).show();
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            bixbyUnavailable();
        }
    }

    private static boolean matchesBixbyKey(String selected, String type, String value,
                                            int intentType, String component, String power) {
        return "long_press_wake_bixby".equals(selected) && "0".equals(type)
                && "wakeBixby/wakeBixby".equals(value) && intentType == 3
                && "wakeBixby/wakeBixby".equals(component) && "101".equals(power);
    }

    private boolean hasSavedBixbyKey() {
        try {
            android.content.ContentResolver cr = getContentResolver();
            String prefix = "function_key_config_longpress_";
            String raw = Settings.Global.getString(cr, prefix + "intent");
            if (raw == null || raw.length() > 8192) return false;
            JSONObject saved = new JSONObject(raw);
            // Inspect only. Never launch a URI from the settings database.
            Intent key = Intent.parseUri(saved.getString("intentUri"), Intent.URI_INTENT_SCHEME);
            android.content.ComponentName target = key.getComponent();
            return target != null && matchesBixbyKey(
                    Settings.Global.getString(cr, prefix + "selected_item"),
                    Settings.Global.getString(cr, prefix + "type"),
                    Settings.Global.getString(cr, prefix + "value"),
                    saved.getInt("type"), target.flattenToString(),
                    Settings.Global.getString(cr, "power_button_long_press"));
        } catch (JSONException | java.net.URISyntaxException | RuntimeException unavailable) {
            return false;
        }
    }

    private void showBixbyKeyStatus() {
        String message = hasSavedBixbyKey()
                ? bixbyText("bixby_match")
                : bixbyText("bixby_unknown");
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void ensureNotificationPermission() {
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1002);
            } catch (Throwable ignored) {}
        }
    }

    private void showBugReportDialog() {
        loadInstalledVersion();

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(22), dp(14), dp(22), dp(8));

        TextView tvGuide = new TextView(this);
        tvGuide.setText("증상이나 문의 내용을 적어 전송하세요. 단순 문의 시 로그 첨부를 끌 수 있습니다.");
        tvGuide.setTextSize(13f);
        tvGuide.setTextColor(cTextSecondary);
        tvGuide.setPadding(0, 0, 0, dp(12));
        layout.addView(tvGuide);

        final String[] categories = { "일반/기타", "블루투스", "펜/무선충전", "터치패드/키보드", "얼굴인식/화면", "OTA/업데이트" };
        final int[] selectedCatIdx = { 0 };

        TextView btnCat = new TextView(this);
        btnCat.setText("분류: " + categories[0] + "   ▾");
        btnCat.setTextSize(15f);
        btnCat.setTypeface(Typeface.DEFAULT_BOLD);
        btnCat.setTextColor(cTextPrimary);
        btnCat.setBackground(pillBg(cBtnSubBg, 14));
        btnCat.setPadding(dp(16), dp(12), dp(16), dp(12));
        btnCat.setOnClickListener(v -> {
            OtaPicker.show(this,v,"증상 분류 선택",categories,selectedCatIdx[0],which->{
                selectedCatIdx[0]=which;
                btnCat.setText("분류: " + categories[which] + "   ▾");
            });
        });
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        spLp.bottomMargin = dp(12);
        layout.addView(btnCat, spLp);

        EditText etNick = new EditText(this);
        etNick.setHint("닉네임 (선택)");
        etNick.setTextColor(cTextPrimary);
        etNick.setHintTextColor(cTextSecondary);
        etNick.setSingleLine(true);
        LinearLayout.LayoutParams nickLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nickLp.bottomMargin = dp(10);
        layout.addView(etNick, nickLp);

        EditText etSymptom = new EditText(this);
        etSymptom.setHint("발생한 증상이나 문의 내용을 적어주세요.");
        etSymptom.setTextColor(cTextPrimary);
        etSymptom.setHintTextColor(cTextSecondary);
        etSymptom.setMinLines(4);
        etSymptom.setGravity(Gravity.TOP | Gravity.START);
        layout.addView(etSymptom, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        CheckBox cbIncludeLogs = new CheckBox(this);
        cbIncludeLogs.setText("시스템·커널 로그(ZIP) 함께 첨부 (해제 시 단순 문의만 전송)");
        cbIncludeLogs.setChecked(true);
        cbIncludeLogs.setTextSize(13f);
        cbIncludeLogs.setTextColor(cTextPrimary);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = dp(10);
        layout.addView(cbIncludeLogs, cbLp);

        AlertDialog dialog = OtaSurface.dialog(this)
                .setTitle("버그 리포트 / 문의 전송")
                .setView(layout)
                .setNeutralButton("내 리포트 / 답장 보기", (d, w) -> showMyBugReportsDialog(null))
                .setNegativeButton("취소", null)
                .setPositiveButton("로그 수집 및 전송", null)
                .create();
        dialog.setOnShowListener(di -> {
            Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            cbIncludeLogs.setOnCheckedChangeListener((b, isChecked) ->
                    pos.setText(isChecked ? "로그 수집 및 전송" : "단순 문의 전송"));
            pos.setOnClickListener(v -> {
                String symptom = etSymptom.getText().toString().trim();
                if (symptom.isEmpty()) {
                    Toast.makeText(this, "내용을 간단히 입력해 주세요.", Toast.LENGTH_SHORT).show();
                    return;
                }
                String cat = categories[selectedCatIdx[0]];
                String nick = etNick.getText().toString().trim();
                boolean includeLogs = cbIncludeLogs.isChecked();
                if (includeLogs && !ensureStoragePermission()) return;
                dialog.dismiss();
                startBugReportUpload(cat, nick, symptom, includeLogs);
            });
        });
        dialog.show();
    }

    private void startBugReportUpload(String category, String nickname, String symptom, boolean includeLogs) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(24), dp(22), dp(24), dp(22));
        ProgressBar pb = new ProgressBar(this);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        pbLp.rightMargin = dp(16);
        box.addView(pb, pbLp);
        TextView tvMsg = new TextView(this);
        tvMsg.setText(includeLogs ? "로그 수집 준비 중…" : "문의 전송 준비 중…");
        tvMsg.setTextSize(14.5f);
        box.addView(tvMsg);

        AlertDialog progressDlg = OtaSurface.dialog(this)
                .setTitle(includeLogs ? "버그 리포트 전송 중" : "단순 문의 전송 중")
                .setView(box)
                .setCancelable(false)
                .create();
        progressDlg.show();

        BugReportUploader.collectAndUpload(
                this, category, nickname, symptom, installedName, includeLogs,
                new BugReportUploader.Callback() {
                    @Override
                    public void onProgress(String message) {
                        main.post(() -> tvMsg.setText(message));
                    }

                    @Override
                    public void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded) {
                        main.post(() -> {
                            progressDlg.dismiss();
                            String summaryLine = !includeLogs
                                    ? "단순 문의가 성공적으로 전송되었습니다."
                                    : ("증상과 " + (rootLogsIncluded ? "전체 루트 로그" : "앱 로그") + "가 성공적으로 전송되었습니다.");
                            String backupLine = (savedZip != null)
                                    ? ("\n\n백업 파일:\nDownload/" + savedZip.getName())
                                    : "";
                            OtaSurface.dialog(UserInitEntryActivity.this)
                                    .setTitle("전송 완료")
                                    .setMessage(summaryLine + "\n\n"
                                            + "티켓 ID: #" + ticketId + "\n"
                                            + "개발자 답변이 등록되면 이 기기로만 알림이 도착하며, [내 리포트 / 답장 보기]에서 추가 답변도 보낼 수 있습니다."
                                            + backupLine)
                                    .setNeutralButton("내 리포트 보기", (d, w) -> showMyBugReportsDialog(ticketId))
                                    .setPositiveButton("확인", null)
                                    .show();
                        });
                    }

                    @Override
                    public void onError(String error, File savedZip) {
                        main.post(() -> {
                            progressDlg.dismiss();
                            String extra = (savedZip != null && savedZip.isFile())
                                    ? ("\n\n로그 파일은 저장되었습니다:\nDownload/" + savedZip.getName())
                                    : "";
                            OtaSurface.dialog(UserInitEntryActivity.this)
                                    .setTitle("전송 실패")
                                    .setMessage("전송 중 오류가 발생했습니다:\n" + error + extra)
                                    .setPositiveButton("확인", null)
                                    .show();
                        });
                    }
                });
    }

    private void refreshBugReplyBadge() {
        List<BugReplyManager.Ticket> tickets = BugReplyManager.loadTickets(this);
        if (tickets.isEmpty()) {
            if (btnBugReport != null) btnBugReport.setText(tr("버그 리포트"));
            if (tvBugRowTitle != null) tvBugRowTitle.setText(tr("버그 리포트"));
            return;
        }
        io.execute(() -> {
            try {
                java.util.Map<String, BugReplyManager.ReplyInfo> replies = BugReplyManager.fetchReplies();
                int unread = BugReplyManager.countUnreadReplies(tickets, replies);
                main.post(() -> {
                    String title = tr("버그 리포트");
                    String label = unread > 0 ? title + " (" + unread + ")" : title;
                    if (btnBugReport != null) btnBugReport.setText(label);
                    if (tvBugRowTitle != null) tvBugRowTitle.setText(label);
                });
            } catch (Throwable ignored) {}
        });
    }

    private void showMyBugReportsDialog(String autoOpenTicketId) {
        List<BugReplyManager.Ticket> tickets = BugReplyManager.loadTickets(this);
        if (tickets.isEmpty()) {
            OtaSurface.dialog(this)
                    .setTitle("내 버그 리포트 / 답장")
                    .setMessage("아직 이 기기에서 전송한 버그 리포트나 문의가 없습니다.\n\n문의를 전송하면 티켓 ID가 발급되며, 개발자 답변이 등록될 때 이 기기로만 알림이 도착합니다.")
                    .setPositiveButton("새 리포트 작성", (d, w) -> showBugReportDialog())
                    .setNegativeButton("닫기", null)
                    .show();
            return;
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(18), dp(12), dp(18), dp(10));
        sv.addView(container);

        TextView tvLoading = new TextView(this);
        tvLoading.setText("서버에서 최신 답변을 확인하는 중…");
        tvLoading.setTextSize(14f);
        tvLoading.setTextColor(cTextSecondary);
        tvLoading.setPadding(0, dp(8), 0, dp(12));
        container.addView(tvLoading);

        AlertDialog listDlg = OtaSurface.dialog(this)
                .setTitle("내 버그 리포트 목록 (" + tickets.size() + ")")
                .setView(sv)
                .setNeutralButton("새 리포트 작성", (d, w) -> showBugReportDialog())
                .setNegativeButton("닫기", null)
                .create();
        listDlg.show();

        io.execute(() -> {
            java.util.Map<String, BugReplyManager.ReplyInfo> replies = null;
            String errMsg = null;
            try {
                replies = BugReplyManager.fetchReplies();
            } catch (Throwable t) {
                errMsg = t.getMessage() != null ? t.getMessage() : t.toString();
            }
            final java.util.Map<String, BugReplyManager.ReplyInfo> finalReplies = replies;
            final String finalErr = errMsg;
            main.post(() -> {
                if (autoOpenTicketId != null && !autoOpenTicketId.isEmpty()) {
                    BugReplyManager.Ticket target = BugReplyManager.findTicket(this, autoOpenTicketId);
                    if (target != null) {
                        listDlg.dismiss();
                        showTicketDetailDialog(target, finalReplies);
                        return;
                    }
                }
                container.removeAllViews();
                if (finalErr != null) {
                    TextView tvErr = new TextView(this);
                    tvErr.setText("답변 조회 실패 (오프라인): " + finalErr);
                    tvErr.setTextSize(12.5f);
                    tvErr.setTextColor(Color.parseColor("#E05A47"));
                    tvErr.setPadding(0, 0, 0, dp(10));
                    container.addView(tvErr);
                }
                TextView tvHint = new TextView(this);
                tvHint.setText("항목을 선택하면 상세 답변 확인 및 추가 답변 전송이 가능합니다.");
                tvHint.setTextSize(12.5f);
                tvHint.setTextColor(cTextSecondary);
                tvHint.setPadding(0, 0, 0, dp(10));
                container.addView(tvHint);

                for (BugReplyManager.Ticket t : tickets) {
                    BugReplyManager.ReplyInfo r = (finalReplies != null) ? finalReplies.get(t.ticketId) : null;
                    boolean unread = BugReplyManager.isUnread(t, r);

                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setBackground(pillBg(cBtnSubBg, 14));
                    row.setPadding(dp(15), dp(12), dp(15), dp(12));
                    row.setClickable(true);
                    LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    rowLp.bottomMargin = dp(10);

                    TextView tvTop = new TextView(this);
                    String statusBadge = (r != null)
                            ? ((unread ? " [NEW] " : " • ") + r.status)
                            : " • 답변 대기 중";
                    String kindTag = t.withLogs ? "" : " (단순문의)";
                    tvTop.setText("[" + t.category + "] #" + t.ticketId + kindTag + statusBadge);
                    tvTop.setTextSize(13.5f);
                    tvTop.setTypeface(Typeface.DEFAULT_BOLD);
                    tvTop.setTextColor(unread ? Color.parseColor("#FF7043") : (r != null ? cAccent : cTextPrimary));
                    row.addView(tvTop);

                    String snippet = t.symptom.replace("\n", " ").trim();
                    if (snippet.length() > 54) snippet = snippet.substring(0, 54) + "…";
                    TextView tvSnippet = new TextView(this);
                    tvSnippet.setText(snippet);
                    tvSnippet.setTextSize(13f);
                    tvSnippet.setTextColor(cTextPrimary);
                    tvSnippet.setPadding(0, dp(4), 0, dp(3));
                    row.addView(tvSnippet);

                    TextView tvSub = new TextView(this);
                    String followCnt = t.followUps.isEmpty() ? "" : ("  •  추가문의 " + t.followUps.size() + "건");
                    tvSub.setText(t.sentAt + followCnt + "   ›");
                    tvSub.setTextSize(11.5f);
                    tvSub.setTextColor(cTextSecondary);
                    row.addView(tvSub);

                    row.setOnClickListener(v -> {
                        listDlg.dismiss();
                        showTicketDetailDialog(t, finalReplies);
                    });
                    container.addView(row, rowLp);
                }
            });
        });
    }

    private void showTicketDetailDialog(
            BugReplyManager.Ticket ticket,
            java.util.Map<String, BugReplyManager.ReplyInfo> replies) {
        BugReplyManager.ReplyInfo r = (replies != null) ? replies.get(ticket.ticketId) : null;
        if (r != null) {
            BugReplyManager.markTicketReplySeen(this, ticket.ticketId, r);
            refreshBugReplyBadge();
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(14), dp(20), dp(12));
        sv.addView(body);

        // Ticket metadata header
        TextView tvMeta = new TextView(this);
        String statusStr = (r != null) ? r.status : "답변 대기 중";
        tvMeta.setText("분류: " + ticket.category
                + "  •  상태: " + statusStr
                + "\n전송: " + ticket.sentAt
                + (ticket.withLogs ? " (로그 첨부)" : " (단순 문의)"));
        tvMeta.setTextSize(12f);
        tvMeta.setTextColor(cTextSecondary);
        tvMeta.setPadding(0, 0, 0, dp(12));
        body.addView(tvMeta);

        // 1. Original user inquiry bubble (always first)
        addThreadBubble(body, "내 문의", ticket.sentAt, ticket.symptom, false);

        // 2. Merge all developer replies + user follow-ups in chronological order
        final class ThreadEntry {
            final String sender;
            final String time;
            final String text;
            final boolean isDev;
            final int order;
            ThreadEntry(String s, String tm, String tx, boolean d, int o) {
                sender = s; time = tm != null ? tm : ""; text = tx; isDev = d; order = o;
            }
        }
        List<ThreadEntry> timeline = new ArrayList<>();
        int seq = 0;
        if (r != null && !r.history.isEmpty()) {
            for (int i = 0; i < r.history.size(); i++) {
                BugReplyManager.DevReplyItem di = r.history.get(i);
                String label = "개발자 답변 #" + (i + 1) + " (" + di.status + ")";
                timeline.add(new ThreadEntry(label, di.repliedAt, di.reply, true, seq++));
            }
        }
        for (int i = 0; i < ticket.followUps.size(); i++) {
            BugReplyManager.UserMessage m = ticket.followUps.get(i);
            String label = "내 추가 답변 #" + (i + 1) + (m.withLogs ? " (로그 첨부)" : "");
            timeline.add(new ThreadEntry(label, m.sentAt, m.text, false, seq++));
        }
        timeline.sort((a, b) -> {
            int cmp = a.time.compareTo(b.time);
            return cmp != 0 ? cmp : Integer.compare(a.order, b.order);
        });

        if (timeline.isEmpty()) {
            TextView tvWait = new TextView(this);
            tvWait.setText("아직 개발자 답변이 등록되지 않았습니다. 답변이 올라오면 이 기기로 알림이 도착합니다.");
            tvWait.setTextSize(12.5f);
            tvWait.setTextColor(cTextSecondary);
            tvWait.setPadding(dp(4), dp(2), dp(4), dp(12));
            body.addView(tvWait);
        } else {
            for (ThreadEntry te : timeline) {
                addThreadBubble(body, te.sender, te.time, te.text, te.isDev);
            }
        }

        // 4. Inline follow-up reply composer
        View sep = new View(this);
        sep.setBackgroundColor(dark ? Color.parseColor("#33FFFFFF") : Color.parseColor("#22000000"));
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1);
        sepLp.topMargin = dp(8);
        sepLp.bottomMargin = dp(12);
        body.addView(sep, sepLp);

        TextView tvComposeLabel = new TextView(this);
        tvComposeLabel.setText("추가 답변 / 재문의 보내기");
        tvComposeLabel.setTextSize(13.5f);
        tvComposeLabel.setTypeface(Typeface.DEFAULT_BOLD);
        tvComposeLabel.setTextColor(cTextPrimary);
        tvComposeLabel.setPadding(0, 0, 0, dp(6));
        body.addView(tvComposeLabel);

        EditText etFollowUp = new EditText(this);
        etFollowUp.setHint("같은 티켓(#" + ticket.ticketId + ")으로 추가 내용을 보냅니다.");
        etFollowUp.setTextColor(cTextPrimary);
        etFollowUp.setHintTextColor(cTextSecondary);
        etFollowUp.setMinLines(3);
        etFollowUp.setGravity(Gravity.TOP | Gravity.START);
        body.addView(etFollowUp, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        CheckBox cbFollowLogs = new CheckBox(this);
        cbFollowLogs.setText("현재 시스템·커널 로그(ZIP) 함께 첨부");
        cbFollowLogs.setChecked(false);
        cbFollowLogs.setTextSize(12.5f);
        cbFollowLogs.setTextColor(cTextPrimary);
        LinearLayout.LayoutParams fcbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        fcbLp.topMargin = dp(6);
        body.addView(cbFollowLogs, fcbLp);

        AlertDialog detailDlg = OtaSurface.dialog(this)
                .setTitle("티켓 #" + ticket.ticketId)
                .setView(sv)
                .setNeutralButton("목록으로", (d, w) -> showMyBugReportsDialog(null))
                .setNegativeButton("닫기", null)
                .setPositiveButton("추가 답변 전송", null)
                .create();
        detailDlg.setOnShowListener(di -> {
            Button pos = detailDlg.getButton(AlertDialog.BUTTON_POSITIVE);
            pos.setOnClickListener(v -> {
                String msg = etFollowUp.getText().toString().trim();
                if (msg.isEmpty()) {
                    Toast.makeText(this, "추가 답변 내용을 입력해 주세요.", Toast.LENGTH_SHORT).show();
                    return;
                }
                boolean withLogs = cbFollowLogs.isChecked();
                if (withLogs && !ensureStoragePermission()) return;
                detailDlg.dismiss();
                startFollowUpUpload(ticket, msg, withLogs, replies);
            });
        });
        detailDlg.show();
    }

    private void addThreadBubble(LinearLayout parent, String sender, String time, String text, boolean isDev) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int bgColor = isDev
                ? (dark ? Color.parseColor("#1E3048") : Color.parseColor("#EAF2FF"))
                : cBtnSubBg;
        card.setBackground(pillBg(bgColor, 14));
        card.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);

        TextView tvHead = new TextView(this);
        tvHead.setText(sender + (time != null && !time.isEmpty() ? ("  •  " + time) : ""));
        tvHead.setTextSize(12f);
        tvHead.setTypeface(Typeface.DEFAULT_BOLD);
        tvHead.setTextColor(isDev ? cAccent : cTextSecondary);
        tvHead.setPadding(0, 0, 0, dp(4));
        card.addView(tvHead);

        TextView tvBody = new TextView(this);
        tvBody.setTextSize(13.5f);
        tvBody.setTextColor(cTextPrimary);
        tvBody.setTextIsSelectable(true);
        HtmlText.apply(tvBody, text, cAccent);
        card.addView(tvBody);

        parent.addView(card, lp);
    }

    private void startFollowUpUpload(
            BugReplyManager.Ticket ticket,
            String followUpText,
            boolean includeLogs,
            java.util.Map<String, BugReplyManager.ReplyInfo> replies) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(24), dp(22), dp(24), dp(22));
        ProgressBar pb = new ProgressBar(this);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        pbLp.rightMargin = dp(16);
        box.addView(pb, pbLp);
        TextView tvMsg = new TextView(this);
        tvMsg.setText(includeLogs ? "로그 수집 및 추가 답변 준비 중…" : "추가 답변 전송 중…");
        tvMsg.setTextSize(14.5f);
        box.addView(tvMsg);

        AlertDialog progressDlg = OtaSurface.dialog(this)
                .setTitle("추가 답변 전송 중 (#" + ticket.ticketId + ")")
                .setView(box)
                .setCancelable(false)
                .create();
        progressDlg.show();

        BugReportUploader.sendFollowUp(
                this, ticket, followUpText, installedName, includeLogs,
                new BugReportUploader.Callback() {
                    @Override
                    public void onProgress(String message) {
                        main.post(() -> tvMsg.setText(message));
                    }

                    @Override
                    public void onSuccess(String ticketId, File savedZip, boolean rootLogsIncluded) {
                        main.post(() -> {
                            progressDlg.dismiss();
                            Toast.makeText(UserInitEntryActivity.this, "추가 답변이 전송되었습니다.", Toast.LENGTH_SHORT).show();
                            BugReplyManager.Ticket updated = BugReplyManager.findTicket(UserInitEntryActivity.this, ticketId);
                            showTicketDetailDialog(updated != null ? updated : ticket, replies);
                        });
                    }

                    @Override
                    public void onError(String error, File savedZip) {
                        main.post(() -> {
                            progressDlg.dismiss();
                            OtaSurface.dialog(UserInitEntryActivity.this)
                                    .setTitle("추가 답변 전송 실패")
                                    .setMessage("전송 중 오류가 발생했습니다:\n" + error)
                                    .setPositiveButton("확인", null)
                                    .show();
                        });
                    }
                });
    }

    private void showAutoCheckIntervalDialog(View anchor,Dialog owner) {
        int cur = OtaCheckJobService.getIntervalMinutes(this);
        int checked = 2; // default 1시간
        for (int i = 0; i < OtaCheckJobService.INTERVAL_MINUTES.length; i++) {
            if (OtaCheckJobService.INTERVAL_MINUTES[i] == cur) {
                checked = i;
                break;
            }
        }
        OtaPicker.show(this,anchor,tr("자동 업데이트 확인 주기"),OtaCheckJobService.intervalLabels(),checked,which->{
                    int chosenMin = OtaCheckJobService.INTERVAL_MINUTES[which];
                    OtaCheckJobService.setIntervalMinutes(this, chosenMin);
                    if (chosenMin > 0) {
                        ensureNotificationPermission();
                        Toast.makeText(this,
                                UiText.format("자동 업데이트 확인 주기를 %1$s으로 설정했습니다.", OtaCheckJobService.formatInterval(this)),
                                Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, tr("자동 업데이트 확인 알림을 껐습니다."), Toast.LENGTH_SHORT).show();
                    }
            owner.dismiss();
        });
    }

    private void loadInstalledVersion() {
        // This app belongs to exactly one release. The shared file only adds the date.
        installedCode = ReleaseInfo.CODE;
        installedName = ReleaseInfo.NAME;
        installedDate = "";
        if (VERSION_FILE.isFile() && VERSION_FILE.length() <= OtaLocalVersion.LIMIT) {
            try {
                byte[] b = readAllBytes(new FileInputStream(VERSION_FILE));
                JSONObject obj = new JSONObject(new String(b, StandardCharsets.UTF_8));
                if (obj.optInt("version_code", 0) == installedCode) installedDate = obj.optString("applied_at", "");
            } catch (Throwable ignored) {}
        }
        pendingZip = null;
        reimportZip = null;
        // Track the file described by the saved manifest. Never select the
        // first arbitrary ZIP in the boot scanner's directory.
        String name=prefs().getString(KEY_PENDING_FILE,"");
        if(name.isEmpty()||savedRomHash().isEmpty())return;
        try{
            File deferred=RomQueue.ready(OTA_DIR,name);
            File legacy=new File(OTA_DIR,name);
            if(deferred.isFile())pendingZip=deferred;
            else if(legacy.isFile()){
                if(mayBeReimport(name))reimportZip=legacy;
                else pendingZip=legacy;
            }
        }catch(IllegalArgumentException invalid){/* unsafe saved name */}
    }
    // The old selection doubles as an installation receipt. Do not show a new
    // file under its hash while the worker checks the receipt and the new ZIP.
    private boolean mayBeReimport(String name){
        if(!name.equals("TB371FC_OneUI9.0_"+installedName+"_v"+installedCode+"_OTA.zip")
                ||!new File(new File(OTA_DIR,"applied"),name).isFile())return false;
        try{
            JSONObject saved=new JSONObject(prefs().getString(KEY_PENDING_RELEASE,""));
            return ReleaseInfo.matches(saved.getInt("version_code"),saved.getString("version_name"))
                    &&!saved.has("patch_id")&&!saved.has("install_kind")&&!saved.has(RomRestore.SELECT)
                    &&!saved.has(RomRestore.FORCE)&&!saved.optBoolean(OtaTestInstallPolicy.DIRECT);
        }catch(Exception invalid){return false;}
    }
    static boolean savePending(Context c,JSONObject row,boolean local){
        return c.getSharedPreferences(PREFS,MODE_PRIVATE).edit()
            .putString(KEY_PENDING_FILE,row.optString("file_name"))
            .putString(KEY_PENDING_RELEASE,row.toString())
            .putString(KEY_PENDING_VER,row.optString("version_name"))
            .putString(KEY_PENDING_DATE,row.optString("release_date","-"))
            .putLong(KEY_PENDING_SIZE,row.optLong("size_bytes"))
            .putString(KEY_PENDING_CHANGELOG,row.optString("changelog"))
            .putString(KEY_LOCAL_HASH,local?row.optString("sha256"):"").commit();
    }
    /** A package copied into the OTA folder. It only becomes the selected file; the user still confirms. */
    private void findCopiedPackage(){
        findCopiedPackage(false);
    }
    private void findCopiedPackage(boolean force){
        if(busy||isDownloading||(!force&&isLastUpdateMode)||!Environment.isExternalStorageManager())return;
        loadInstalledVersion();
        if(pendingZip!=null||(force&&reimportZip==null))return;
        final File reimport=reimportZip;
        final String previous=prefs().getString(KEY_PENDING_RELEASE,"");
        final List<File> copied=reimport==null?LocalPackage.all(OTA_DIR):java.util.Collections.singletonList(reimport);
        if(copied.isEmpty()){
            if(!strayZipShown&&LocalPackage.stray(OTA_DIR)){
                strayZipShown=true;
                Toast.makeText(this,RomWords.reason("SIGNATURE"),Toast.LENGTH_LONG).show();
            }
            return;
        }
        final int visible=installedCode;
        busy=true;
        Toast.makeText(this,tr("패키지 무결성 확인 중…"),Toast.LENGTH_SHORT).show();
        io.execute(()->{
            boolean locked=KernelMenu.beginRom(),ready=false;
            String problem="BUSY";
            try{
                if(locked&&R11OtaAuthority.actual(visible)!=visible)problem=R11OtaAuthority.problem;
                else if(locked)for(File file:copied){
                    // One bad file does not hide the next one.
                    try{
                        JSONObject row=LocalPackage.fit(LocalPackage.inspect(file,LocalPackage.key()),visible);
                        if(reimport!=null&&(!file.getName().equals(row.getString("file_name"))
                                ||!ReleaseInfo.matches(row.getInt("version_code"),row.getString("version_name"))
                                ||!R14KernelReceipt.recent(this))){
                            problem="STATE";break;
                        }
                        if(!previous.equals(prefs().getString(KEY_PENDING_RELEASE,""))){
                            problem="BUSY";break;
                        }
                        boolean restore=row.getInt("version_code")<visible;
                        if(restore)row.put(RomRestore.SELECT,visible);
                        if(restore&&!RomRestore.selected(row,visible)){problem="OLDER";continue;}
                        if(force)row.put(RomRestore.FORCE,visible);
                        LocalPackage.checkReserved(OTA_DIR,row);
                        LocalPackage.stage(OTA_DIR,file,row);
                        ready=savePending(this,row,!restore);
                        break;
                    }catch(Exception failure){
                        problem=failure instanceof OtaTransfer.Stopped?"":RomWords.code(failure);
                        Log.e("TB371FC_OTA","Copied package rejected",failure);
                    }
                }
            }finally{if(locked)KernelMenu.endRom();}
            final String message=ready?null:problem;
            main.post(()->{
                busy=false;
                if(isFinishing()||isDestroyed())return;
                loadInstalledVersion();
                if(message==null&&pendingZip!=null){
                    isLastUpdateMode=false;activeRelease=null;showDetailPage();renderInstallConfirmScreen();
                }else if(message!=null&&!strayZipShown){
                    strayZipShown=true;
                    Toast.makeText(this,RomWords.reason(message),Toast.LENGTH_LONG).show();
                }
            });
        });
    }
    /** The boot scan leaves one word behind when it had to give up. Show it once. */
    private void showBootFailure(){
        if(!Environment.isExternalStorageManager())return;
        File note=new File(OTA_DIR,".last_error");
        if(!note.isFile()||note.length()>64)return;
        String code;
        try{code=new String(readAllBytes(new FileInputStream(note)),StandardCharsets.US_ASCII).trim();}
        catch(Exception unreadable){return;}
        if(!note.delete()||!RomWords.fromBoot(code))return;
        OtaSurface.dialog(this).setTitle(tr("소프트웨어 업데이트")).setMessage(RomWords.bootReason(code))
            .setPositiveButton(android.R.string.ok,null).show();
    }
    private static String romName(File file){
        String name=file.getName();
        return name.endsWith(".zip.ready")?name.substring(0,name.length()-6):name;
    }
    private String savedRomHash(){
        try{
            JSONObject item=new JSONObject(prefs().getString(KEY_PENDING_RELEASE,""));
            String name=prefs().getString(KEY_PENDING_FILE,"");
            if(name.isEmpty()||!name.equals(item.optString("file_name","")))return "";
            String hash=item.optString("sha256","").trim().toLowerCase(Locale.US);
            return hash.matches("[0-9a-f]{64}")?hash:"";
        }catch(Exception invalid){return "";}
    }

    // ===================== Detail Screen Renderers =====================

    private void renderLastUpdateScreen() {
        tvToolbarTitle.setText(tr("마지막 업데이트"));
        boxProgress.setVisibility(View.GONE);
        boxButtons.setVisibility(View.GONE);

        tvMainTitle.setText(tr("마지막 업데이트"));
        String datePart = installedDate.isEmpty() ? tr("설치 날짜 기록 없음") : UiText.format("%1$s에 설치됨", installedDate);
        tvMainBody.setVisibility(View.VISIBLE);
        tvMainBody.setText(datePart);

        JSONObject installedRelease = null;
        for (JSONObject release : allReleases) {
            if (release.optInt("version_code") == installedCode) {
                installedRelease = release;
                break;
            }
        }
        String chg = UiText.changelog(installedRelease, installedName, "");
        boolean testNote = installedRelease!=null && (installedRelease.optInt("version_code",0)<0 || installedRelease.optBoolean("manual_only") || installedRelease.optBoolean(OtaTestInstallPolicy.DIRECT));
        boolean haveNote = !chg.isEmpty() || (installedRelease!=null && !installedName.isEmpty());
        divWhatsNew.setVisibility(haveNote ? View.VISIBLE : View.GONE);
        boxWhatsNew.setVisibility(haveNote ? View.VISIBLE : View.GONE);
        ReleaseMarkdown.bind(this,tvWhatsNewBody,installedRelease,installedName,chg,testNote,()->!isFinishing(),()->{divWhatsNew.setVisibility(View.VISIBLE);boxWhatsNew.setVisibility(View.VISIBLE);});

        divInfo.setVisibility(View.VISIBLE);
        boxInfo.setVisibility(View.VISIBLE);
        tvInfoHeader.setText(tr("소프트웨어 정보"));
        tvInfoBody.setText(
                tr("• 버전: ") + installedName + "\n"
                + tr("• One UI 버전: 9.0\n")
                + tr("• Android 버전: ") + Build.VERSION.RELEASE + "\n"
                + tr("• 모델: ") + Build.MODEL);
    }

    private void renderInstallConfirmScreen() {
        tvToolbarTitle.setText(tr("소프트웨어 업데이트"));
        boxProgress.setVisibility(View.GONE);
        boxButtons.setVisibility(View.VISIBLE);

        JSONObject rel = activeRelease != null ? activeRelease : latestRelease;
        if (pendingZip != null && romName(pendingZip).equals(prefs().getString(KEY_PENDING_FILE, ""))) {
            try {
                rel = new JSONObject(prefs().getString(KEY_PENDING_RELEASE, ""));
            } catch (JSONException ignored) {
                // Legacy downloads still use the saved plain-text notes.
            }
        }
        String verName = rel != null ? rel.optString("version_name", prefs().getString(KEY_PENDING_VER, pendingZip != null ? pendingZip.getName() : "OTA"))
                : prefs().getString(KEY_PENDING_VER, pendingZip != null ? pendingZip.getName() : "OTA");
        String date = rel != null ? rel.optString("release_date", prefs().getString(KEY_PENDING_DATE, "-"))
                : prefs().getString(KEY_PENDING_DATE, "-");
        long sz = rel != null ? rel.optLong("size_bytes", prefs().getLong(KEY_PENDING_SIZE, pendingZip != null ? pendingZip.length() : 0))
                : prefs().getLong(KEY_PENDING_SIZE, pendingZip != null ? pendingZip.length() : 0);
        String mb = sz > 0 ? String.format(Locale.US, "%.1f MB", sz / (1024.0 * 1024.0)) : "-";
        String chg = UiText.changelog(rel, verName, prefs().getString(KEY_PENDING_CHANGELOG, ""));

        final boolean readyToInstall = !savedOlderReleaseBlocked();
        tvMainTitle.setText(readyToInstall?tr("업데이트 설치 준비 완료"):tr("소프트웨어 업데이트"));
        tvMainBody.setVisibility(View.VISIBLE);
        tvMainBody.setText(readyToInstall&&RomRestore.selected(rel,installedCode)?restoreText(2):readyToInstall&&RomRestore.forced(rel,installedCode)?forceText(2):readyToInstall&&rel!=null&&rel.has("patch_id")?patchText(3):readyToInstall?tr("업데이트를 설치하는 동안 태블릿을 사용할 수 없습니다. 지금 설치하거나 나중에 설치할 수 있습니다."):R11OtaAuthority.status(this));

        boolean testNote = rel!=null && (rel.optInt("version_code",0)<0 || rel.optBoolean("manual_only") || rel.optBoolean(OtaTestInstallPolicy.DIRECT));
        boolean haveNote = !chg.isEmpty() || (rel!=null && !verName.isEmpty());
        divWhatsNew.setVisibility(haveNote ? View.VISIBLE : View.GONE);
        boxWhatsNew.setVisibility(haveNote ? View.VISIBLE : View.GONE);
        ReleaseMarkdown.bind(this,tvWhatsNewBody,rel,verName,chg,testNote,()->!isFinishing(),()->{divWhatsNew.setVisibility(View.VISIBLE);boxWhatsNew.setVisibility(View.VISIBLE);});

        divInfo.setVisibility(View.VISIBLE);
        boxInfo.setVisibility(View.VISIBLE);
        tvInfoHeader.setText(tr("소프트웨어 업데이트 정보"));
        tvInfoBody.setText(
                tr("• 버전: ") + verName + "\n"
                + tr("• 크기: ") + mb + "\n"
                + tr("• 배포일: ") + date + "\n"
                + tr("• 무결성 검증: SHA-256 통과"));

        btnLeft.setVisibility(View.VISIBLE);
        btnLeft.setText(tr("나중에"));
        btnLeft.setEnabled(true);
        btnLeft.setAlpha(1f);
        btnLeft.setOnClickListener(v -> {
            if(pendingZip!=null && pendingZip.getName().endsWith(".zip")){
                if(!KernelMenu.beginRom())return;
                try{
                    RomQueue.defer(OTA_DIR,pendingZip);
                }catch(Exception problem){
                    Toast.makeText(this,RomWords.reason(RomWords.code(problem)),Toast.LENGTH_LONG).show();
                    return;
                }finally{KernelMenu.endRom();}
            }
            // Keep the download, release the selection so another version or full removal is available.
            prefs().edit().remove(KEY_PENDING_FILE).remove(KEY_PENDING_RELEASE)
                .remove(KEY_PENDING_VER).remove(KEY_PENDING_DATE).remove(KEY_PENDING_SIZE)
                .remove(KEY_PENDING_CHANGELOG).apply();
            pendingZip=null;
            showHeroPage();
            renderHeroIdle();
        });

        btnRight.setVisibility(View.VISIBLE);
        btnRight.setText(RomRestore.selected(rel,installedCode)?restoreText(1):RomRestore.forced(rel,installedCode)?forceText(0):tr("지금 설치"));
        btnRight.setEnabled(readyToInstall);
        btnRight.setAlpha(readyToInstall?1f:.45f);
        btnRight.setOnClickListener(v -> confirmRebootToApply());
    }

    private void renderDownloadConfirmOrProgress(JSONObject target) {
        tvToolbarTitle.setText(tr("소프트웨어 업데이트"));
        String verName = target.optString("version_name", "Unknown");
        String date = target.optString("release_date", "-");
        long sizeBytes = target.optLong("size_bytes", 0);
        String mb = sizeBytes > 0 ? String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0)) : "-";
        String chg = UiText.changelog(target, "", "");

        boolean testNote = target!=null && (target.optInt("version_code",0)<0 || target.optBoolean("manual_only") || target.optBoolean(OtaTestInstallPolicy.DIRECT));
        boolean haveNote = !chg.isEmpty() || (target!=null && !verName.isEmpty());
        divWhatsNew.setVisibility(haveNote ? View.VISIBLE : View.GONE);
        boxWhatsNew.setVisibility(haveNote ? View.VISIBLE : View.GONE);
        ReleaseMarkdown.bind(this,tvWhatsNewBody,target,verName,chg,testNote,()->!isFinishing(),()->{divWhatsNew.setVisibility(View.VISIBLE);boxWhatsNew.setVisibility(View.VISIBLE);});

        divInfo.setVisibility(View.VISIBLE);
        boxInfo.setVisibility(View.VISIBLE);
        tvInfoHeader.setText(tr("소프트웨어 업데이트 정보"));
        tvInfoBody.setText(tr("• 버전: ") + verName + "\n" + tr("• 크기: ") + mb + "\n" + tr("• 배포일: ") + date);

        if (isDownloading) {
            tvMainTitle.setText(tr("업데이트 다운로드 중"));
            tvMainBody.setVisibility(View.VISIBLE);
            tvMainBody.setText(tr("다운로드하는 동안에도 태블릿을 계속 사용할 수 있습니다."));
            boxProgress.setVisibility(View.VISIBLE);
            boxButtons.setVisibility(View.VISIBLE);
            btnLeft.setVisibility(View.VISIBLE);btnLeft.setText(android.R.string.cancel);btnLeft.setEnabled(true);btnLeft.setAlpha(1f);
            btnRight.setVisibility(View.GONE);
            btnLeft.setOnClickListener(v->{OtaDownload.cancel();btnLeft.setEnabled(false);});
        } else {
            tvMainTitle.setText(tr("소프트웨어 업데이트"));
            tvMainBody.setVisibility(View.VISIBLE);
            boolean older=installedCode>0&&target.optInt("version_code",0)>0&&olderReleaseBlocked(target);
            boolean installable=!older&&R11OtaAuthority.allows(target,installedCode,android.os.Build.FINGERPRINT);
            tvMainBody.setText(installable&&RomRestore.selected(target,installedCode)?restoreText(2):installable&&RomRestore.forced(target,installedCode)?forceText(2):older?olderReleaseNotice():(!installable?R11OtaAuthority.status(this):tr("새 소프트웨어 업데이트를 다운로드할 수 있습니다.")));
            boxProgress.setVisibility(View.GONE);
            boxButtons.setVisibility(View.VISIBLE);

            btnLeft.setVisibility(View.VISIBLE);
            btnLeft.setText(tr("나중에"));
            btnLeft.setEnabled(true);
            btnLeft.setAlpha(1f);
            btnLeft.setOnClickListener(v -> {
                showHeroPage();
                renderHeroIdle();
            });

            btnRight.setVisibility(View.VISIBLE);
            btnRight.setText(tr("다운로드"));
            btnRight.setEnabled(installable);
            btnRight.setAlpha(installable?1f:.45f);
            btnRight.setOnClickListener(v -> startDownload(target));
        }
    }

    // ===================== Network & OTA Logic =====================

    private String fetchManifestJson(String configuredUrl) throws Exception {
        if (DEFAULT_MANIFEST_URL.isEmpty() || !DEFAULT_MANIFEST_URL.equals(configuredUrl)) throw new java.io.IOException("source");
        return OtaPublicFeed.read(configuredUrl,false);
    }

    private void checkUpdates(boolean userTriggered) {
        if (busy) return;
        busy = true;
        lastError = null;
        if (userTriggered && !showingDetail) {
            boxHeroStatus.setVisibility(View.VISIBLE);
            heroSpinner.setVisibility(View.VISIBLE);
            tvHeroStatus.setText(tr("업데이트 확인 중…"));
            tvHeroSubStatus.setVisibility(View.GONE);
            btnHeroAction.setEnabled(false);
            btnHeroAction.setAlpha(0.55f);
        }

        final String urlStr = getManifestUrl();
        io.execute(() -> {
            try {
                String json = fetchManifestJson(urlStr);
                JSONObject root = new JSONObject(json);
                JSONArray arr = root.optJSONArray("releases");
                List<JSONObject> list = new ArrayList<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject row=arr.getJSONObject(i);
                        row.remove(RomRestore.SELECT);row.remove(RomRestore.FORCE);
                        if(ProductSystemOtaPolicy.legacy(row.has("install_kind")))list.add(row);
                    }
                }
                boolean legacyRoot = ProductSystemOtaPolicy.legacy(root.has("install_kind"))
                    && (!root.has("product_releases") || root.has("file_name"));
                JSONObject latest = !list.isEmpty() ? list.get(0) : legacyRoot ? root : new JSONObject();
                latest.remove(RomRestore.SELECT);latest.remove(RomRestore.FORCE);
                if (list.isEmpty() && legacyRoot) list.add(root);

                int latestCode = latest.optInt("version_code",list.isEmpty()?0:root.optInt("latest_version_code", 0));
                String nowStr = UiText.timestamp();
                prefs().edit().putString(KEY_LAST_CHECK, nowStr).apply();

                main.post(() -> {
                    busy = false;
                    if (isDestroyed() || isFinishing()) return;
                    if (!urlStr.equals(getManifestUrl())) {
                        checkUpdates(userTriggered);
                        return;
                    }
                    hasCheckedOnce = true;
                    latestRelease = latest;
                    latestReleaseCode = latestCode;
                    boolean offered=hasNewRelease()&&!latest.optBoolean("manual_only")&&!latest.optBoolean(OtaTestInstallPolicy.DIRECT);
                    prefs().edit().putInt(UpdateSignals.ROM,offered?latestCode:0)
                            .putInt("edge_checked_notification",prefs().getInt("last_notified_code",0)).apply();
                    renderEdges();
                    allReleases = list;
                    if(releaseAction!=null){
                        Runnable next=releaseAction;releaseAction=null;
                        if(!showingDetail)renderHeroIdle();
                        next.run();return;
                    }

                    if (isLastUpdateMode && showingDetail) {
                        renderLastUpdateScreen();
                        return;
                    }
                    if (showingDetail && pendingZip != null && !isDownloading) {
                        renderInstallConfirmScreen();
                        return;
                    }
                    if (showingDetail) return;
                    showHeroPage();
                    renderHeroIdle();
                });
            } catch (Throwable e) {
                main.post(() -> {
                    busy = false;
                    if (isDestroyed() || isFinishing()) return;
                    if (!urlStr.equals(getManifestUrl())) {
                        checkUpdates(userTriggered);
                        return;
                    }
                    hasCheckedOnce = true;
                    lastError = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    if(releaseAction!=null){
                        releaseAction=null;
                        if(offlinePicker!=null&&offlinePicker.isAttachedToWindow()&&!showingDetail){
                            View anchor=offlinePicker;offlinePicker=null;
                            showVersionPicker(anchor);
                        }
                        Toast.makeText(this,tr("불러오기 실패: ")+lastError,Toast.LENGTH_LONG).show();
                    }
                    if (!showingDetail) renderHeroIdle();
                });
            }
        });
    }

    // Share a running feed request with the explicit action, but never a cached download.
    private Runnable releaseAction;
    private View offlinePicker;
    private void requestRelease(View anchor,boolean latest){
        if(isDownloading){
            Toast.makeText(this,tr("다운로드가 진행 중입니다."),Toast.LENGTH_SHORT).show();
            return;
        }
        offlinePicker=latest?null:anchor;
        releaseAction=()->{
            offlinePicker=null;
            if(!anchor.isAttachedToWindow()||showingDetail)return;
            if(!latest){showVersionPicker(anchor);return;}
            if(latestRelease==null||latestReleaseCode<=0||installedCode<=0){
                showUnverifiedInstall();return;
            }
            if(olderReleaseBlocked(latestRelease)&&RomRestore.eligible(latestRelease,installedCode)){
                // A test build is newer than the public release. Reinstalling the latest means going back to it.
                isLastUpdateMode=false;
                if(pendingZip!=null){activeRelease=null;showDetailPage();renderInstallConfirmScreen();return;}
                try{activeRelease=new JSONObject(latestRelease.toString()).put(RomRestore.SELECT,installedCode);}
                catch(JSONException invalid){showUnverifiedInstall();return;}
                showDetailPage();renderDownloadConfirmOrProgress(activeRelease);
                return;
            }
            if(olderReleaseBlocked(latestRelease)){
                String published=latestRelease.optString("version_name","v"+latestReleaseCode);
                String explanation=QaLocale.text(getResources().getConfiguration().getLocales().get(0),
                    "최신 공개 버전은 %1$s입니다. 현재 설치된 %2$s보다 이전 버전이므로 다시 설치할 수 없습니다.",
                    "The latest public version is %1$s. It is older than the installed %2$s and cannot be reinstalled.",
                    "最新の公開版 %1$s はインストール済みの %2$s より古いため、再インストールできません。",
                    "最新公开版 %1$s 早于已安装的 %2$s，无法重新安装。",
                    "最新公開版 %1$s 早於已安裝的 %2$s，無法重新安裝。",
                    "Bản công khai mới nhất %1$s cũ hơn bản %2$s đang dùng nên không thể cài đặt lại.",
                    "Последняя опубликованная версия %1$s старее установленной %2$s. Переустановка недоступна.");
                OtaSurface.dialog(this).setTitle(tr("최신 버전 다시 다운로드"))
                    .setMessage(String.format(explanation,published,installedName)).setPositiveButton(android.R.string.ok,null).show();
                return;
            }
            if(pendingZip!=null&&(!pendingZip.getName().endsWith(".zip.ready")||!pendingMatchesRelease(latestRelease))){
                isLastUpdateMode=false;activeRelease=null;showDetailPage();renderInstallConfirmScreen();return;
            }
            isLastUpdateMode=false;activeRelease=latestRelease;
            showDetailPage();renderDownloadConfirmOrProgress(activeRelease);
        };
        Toast.makeText(this,tr("버전 목록을 불러오는 중…"),Toast.LENGTH_SHORT).show();
        if(!busy)checkUpdates(false);
    }

    private boolean ensureStoragePermission() {
        if (Environment.isExternalStorageManager()) return true;
        Toast.makeText(this, tr("/sdcard/OTA 저장을 위해 '모든 파일 접근 권한'을 허용해 주세요."), Toast.LENGTH_LONG).show();
        Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        startActivity(i);
        return false;
    }

    private void showVersionPicker(View anchor) {

        final List<JSONObject> choices = new ArrayList<>(allReleases);
        if(lastError!=null){
            choices.clear();
            for(RollbackCatalog.Pin pin:RollbackCatalog.RELEASES){
                File f=new File(new File(OTA_DIR,"applied"),pin.file);
                if(!f.isFile()||f.length()!=pin.size)continue;
                try{
                    JSONObject r=new JSONObject().put("version_code",pin.code).put("version_name",pin.name)
                        .put("size_bytes",pin.size).put("sha256",pin.hash).put("file_name",pin.file)
                        .put("download_url",GithubOrigins.otaReleaseAsset(pin.code,pin.file));
                    if(RomRestore.eligible(r,installedCode))choices.add(r);
                }catch(JSONException ignored){}
            }
        }
        String[] labels = new String[choices.size()+1];
        labels[choices.size()]=restoreText(0);
        for (int i = 0; i < choices.size(); i++) {
            JSONObject r = choices.get(i);
            long sz = r.optLong("size_bytes", 0);
            String mb = sz > 0 ? String.format(Locale.US, " · %.1f MB", sz / (1024.0 * 1024.0)) : "";
            labels[i] = (RomRestore.eligible(r,installedCode)?restoreText(1)+" · ":"")+r.optString("version_name", "v" + r.optInt("version_code"))
                    + "  (#" + r.optInt("version_code") + " · " + r.optString("release_date", "") + mb + ")";
        }
        OtaPicker.show(this,anchor,tr("버전 선택 설치"),labels,-1,which->{
            isLastUpdateMode=false;
            if(which==choices.size()){confirmBaseRestore();return;}
            try{
                activeRelease=new JSONObject(choices.get(which).toString());
                activeRelease.remove(RomRestore.SELECT);
                if(RomRestore.eligible(activeRelease,installedCode)){
                    if(pendingZip!=null){showDetailPage();renderInstallConfirmScreen();return;}
                    activeRelease.put(RomRestore.SELECT,installedCode);
                }
            }catch(JSONException invalid){showUnverifiedInstall();return;}
            showDetailPage();
            renderDownloadConfirmOrProgress(activeRelease);
        });
    }

    private KernelMenu.RomConsent romConsent;
    static boolean olderReleaseBlocked(int installed,int target){
        return R11ReleaseDecision.blocksTarget(installed,target);
    }
    private boolean olderReleaseBlocked(JSONObject release){
        return release==null||(!release.optBoolean(OtaTestInstallPolicy.DIRECT)&&!RomRestore.selected(release,installedCode)&&olderReleaseBlocked(installedCode,release.optInt("version_code",0)));
    }
    private String olderReleaseNotice(){
        return QaLocale.text(getResources().getConfiguration().getLocales().get(0),
            "R11.1 이상에서 확인된 정식 복원 패키지만 설치할 수 있습니다. 이 버전은 내역만 볼 수 있습니다.",
            "Only verified official packages from R11.1 onward support restore. This release is view-only.",
            "安全なロールバックに対応するまで、以前のリリースは閲覧のみです。",
            "在支持安全回滚之前，旧版本仅供查看。",
            "支援安全回復之前，舊版本僅供查看。",
            "Các bản cũ chỉ xem được cho đến khi hỗ trợ quay lui an toàn.",
            "Старые версии доступны только для просмотра до поддержки безопасного отката.");
    }
    private boolean savedOlderReleaseBlocked(){
        try{
            JSONObject saved=new JSONObject(prefs().getString(KEY_PENDING_RELEASE,"{}"));
            if(olderReleaseBlocked(saved)||!LocalPackage.fits(saved,installedCode))return true;
            String local=prefs().getString(KEY_LOCAL_HASH,"");
            if(!local.isEmpty()&&local.equals(saved.optString("sha256")))
                return R11OtaAuthority.running(saved,installedCode)<=0;
            return !R11OtaAuthority.allows(saved,installedCode,android.os.Build.FINGERPRINT);
        }catch(Exception invalid){return true;}
    }
    int installedVersion(){return installedCode;}
    boolean canStartPublicTest(JSONObject row){
        return !busy&&!isDownloading&&R11OtaAuthority.publicTestMayShow(row,installedCode,android.os.Build.FINGERPRINT);
    }
    void startPublicTest(JSONObject row){
        if(!canStartPublicTest(row))return;
        try{
            JSONObject selected=new JSONObject(row.toString());selected.put(OtaTestInstallPolicy.DIRECT,true);
            activeRelease=selected;isLastUpdateMode=false;startDownload(selected);
        }catch(JSONException invalid){/* malformed test entry must not be installed */}
    }
    private void startDownload(JSONObject rel) {
        if (busy||isDownloading||isFinishing()||isDestroyed()||olderReleaseBlocked(rel)) return;
        if (!R11OtaAuthority.allows(rel,installedCode,android.os.Build.FINGERPRINT)) { showUnverifiedInstall(); return; }
        if (!ensureStoragePermission()) return;
        if (!OtaDownload.start(this,rel,installedCode)) return;
        attachDownload();
    }
    /** The download outlives this page. Show its state, or its result, whenever the page is visible. */
    private void attachDownload(){
        if(isFinishing()||isDestroyed())return;
        OtaDownload.watch(this::attachDownload);
        JSONObject row=OtaDownload.row();
        if(row!=null){
            if(!isDownloading){
                isDownloading=true;isLastUpdateMode=false;activeRelease=row;
                showDetailPage();
                renderDownloadConfirmOrProgress(row);
            }
            long done=OtaDownload.done(),total=row.optLong("size_bytes",0);
            int percent=total>0?(int)(done*100/total):0;
            progressBar.setProgress(percent);
            tvProgressLeft.setText(tr(OtaDownload.checking()?"패키지 무결성 확인 중…":done==0?"다운로드 준비 중…":"다운로드 중…"));
            tvProgressRight.setText(percent+"%");
            tvProgressBytes.setText(done==0?"":String.format(Locale.US,"%.1f MB / %.1f MB",done/(1024.0*1024.0),total/(1024.0*1024.0)));
            return;
        }
        isDownloading=false;
        OtaDownload.Result end=OtaDownload.take();
        if(end==null)return;
        loadInstalledVersion();
        isLastUpdateMode=false;
        showDetailPage();
        if(end.problem==null&&pendingZip!=null){activeRelease=null;renderInstallConfirmScreen();return;}
        activeRelease=end.row;
        if(end.row.optBoolean(OtaTestInstallPolicy.DIRECT)){activeRelease=null;showHeroPage();renderHeroIdle();}
        else renderDownloadConfirmOrProgress(end.row);
        if(end.cancelled)return;
        OtaSurface.dialog(this).setTitle(tr("다운로드 실패")).setMessage(RomWords.reason(end.problem==null?"IO":end.problem))
            .setPositiveButton(tr("확인"),null).show();
    }

    private void showUnverifiedInstall() {
        OtaSurface.dialog(this).setTitle(tr("소프트웨어 업데이트")).setMessage(R11OtaAuthority.status(this))
                .setPositiveButton(android.R.string.ok,null).show();
    }

    private String restoreText(int i){
        String[][] rows={
            {"전체 OTA 제거","Remove all OTA patches","全OTAを削除","移除所有 OTA","移除所有 OTA","Gỡ toàn bộ OTA","Удалить все OTA"},
            {"버전 복원","Restore version","バージョンを復元","恢复版本","還原版本","Khôi phục phiên bản","Восстановить версию"},
            {"선택한 버전의 시스템 파일과 OTA 앱으로 교체하고 재시작합니다. 이후 버전의 기능은 사라집니다. 커널과 개인 파일은 유지됩니다.",
             "Restart and replace system files and the OTA app with the selected version. Newer features will be lost. Kernel and personal files stay.",
             "再起動して選択した版に戻します。新機能は失われ、カーネルと個人ファイルは残ります。",
             "重启并恢复所选版本及其 OTA 应用。保留内核和个人文件。","重新啟動並還原選定版本及其 OTA 應用。保留核心與個人檔案。",
             "Khởi động lại để khôi phục phiên bản và ứng dụng OTA đã chọn. Giữ nhân và tệp cá nhân.",
             "После перезапуска система и приложение OTA вернутся к выбранной версии. Ядро и личные файлы сохранятся."},
            {"모든 OTA 패치를 제거하고 기기에 기록된 기본 롬으로 재시작합니다. 커널과 개인 파일은 유지됩니다.",
             "Remove every OTA patch and restart on the factory-installed ROM image. Kernel and personal files stay.",
             "全OTAを削除しベースROMで再起動します。カーネルと個人ファイルは残ります。",
             "移除所有 OTA 并重启至基础 ROM。保留内核和个人文件。","移除所有 OTA 並重新啟動至基礎 ROM。保留核心與個人檔案。",
             "Gỡ tất cả OTA và khởi động lại vào ROM gốc. Giữ nhân và tệp cá nhân.",
             "Удалить все OTA и перезапустить базовую систему. Ядро и личные файлы сохранятся."}
        };
        String[] s=rows[i];
        return QaLocale.text(getResources().getConfiguration().getLocales().get(0),s[0],s[1],s[2],s[3],s[4],s[5],s[6]);
    }
    private String forceText(int i){
        String[][] rows={
            {"강제 재설치","Force reinstall","強制再インストール","强制重新安装","強制重新安裝","Buộc cài lại","Принудительная переустановка"},
            {"업데이트가 막혔을 때 전체 파일을 새로 설치","Install every file again when updates are stuck","更新できないときに全ファイルを入れ直す","更新受阻时重新安装全部文件","更新受阻時重新安裝全部檔案",
             "Cài lại toàn bộ tệp khi cập nhật bị kẹt","Установить все файлы заново, если обновление не проходит"},
            {"버전 기록이나 설치된 파일이 어긋나 있어도 전체 파일을 새로 설치하고 재시작합니다. 개별 패치는 제거됩니다. 커널과 개인 파일은 유지됩니다.",
             "Every file is installed again and the tablet restarts, even if the version record or installed files do not match. Single patches are removed. Kernel and personal files stay.",
             "版の記録やファイルが一致しなくても、全ファイルを入れ直して再起動します。個別パッチは削除されます。カーネルと個人ファイルは残ります。",
             "即使版本记录或已安装的文件不一致，也会重新安装全部文件并重启。单项补丁会被移除。内核和个人文件会保留。",
             "即使版本記錄或已安裝的檔案不一致，也會重新安裝全部檔案並重新啟動。個別修補程式會被移除。核心與個人檔案會保留。",
             "Toàn bộ tệp được cài lại và máy khởi động lại, kể cả khi hồ sơ phiên bản hoặc tệp đã cài không khớp. Các bản vá riêng lẻ bị gỡ. Nhân và tệp cá nhân được giữ.",
             "Все файлы будут установлены заново, даже если запись о версии или файлы не совпадают. Планшет перезагрузится. Отдельные патчи удалятся. Ядро и личные файлы сохранятся."},
            {"설치된 버전 이상의 설치 파일을 찾지 못했습니다. 전체 버전 ZIP을 OTA 폴더에 복사한 뒤 다시 시도하세요.",
             "No installation file for the installed version or a newer one was found. Copy a full version ZIP into the OTA folder and try again.",
             "インストール済みの版以降のファイルが見つかりません。完全版の ZIP を OTA フォルダにコピーしてからお試しください。",
             "未找到已安装版本或更高版本的安装文件。请将完整版本 ZIP 复制到 OTA 文件夹后重试。",
             "找不到已安裝版本或更高版本的安裝檔案。請將完整版本 ZIP 複製到 OTA 資料夾後再試一次。",
             "Không tìm thấy tệp cài đặt của phiên bản hiện tại hoặc mới hơn. Hãy sao chép ZIP phiên bản đầy đủ vào thư mục OTA rồi thử lại.",
             "Не найден установочный файл текущей или более новой версии. Скопируйте ZIP полной версии в папку OTA и повторите попытку."}
        };
        String[] s=rows[i];
        return QaLocale.text(getResources().getConfiguration().getLocales().get(0),s[0],s[1],s[2],s[3],s[4],s[5],s[6]);
    }
    private void forceMessage(String text){
        OtaSurface.dialog(this).setTitle(forceText(0)).setMessage(text).setPositiveButton(android.R.string.ok,null).show();
    }
    private void forceReinstall(View anchor){
        if(busy||isDownloading){forceMessage(RomWords.reason("BUSY"));return;}
        if(!ensureStoragePermission())return;
        OtaSurface.dialog(this).setTitle(forceText(0)).setMessage(forceText(2))
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(tr("확인"),(d,w)->findForcePackage(anchor)).show();
    }
    /** A file already on the tablet comes first, so this also works without a network. */
    private void findForcePackage(View anchor){
        if(busy||isDownloading)return;
        loadInstalledVersion();
        if(pendingZip!=null){forceMessage(RomWords.reason("BUSY"));return;}
        if(reimportZip!=null){findCopiedPackage(true);return;}
        final int visible=installedCode;
        final boolean newer=latestRelease!=null&&latestReleaseCode>visible;
        busy=true;
        Toast.makeText(this,tr("패키지 무결성 확인 중…"),Toast.LENGTH_SHORT).show();
        io.execute(()->{
            boolean locked=KernelMenu.beginRom(),ready=false;
            String problem=locked?null:"BUSY";
            try{
                JSONObject row=locked&&!newer?LocalPackage.stageKept(OTA_DIR,visible,LocalPackage.key()):null;
                ready=row!=null&&savePending(this,row.put(RomRestore.FORCE,visible),true);
            }catch(Exception failure){
                problem=RomWords.code(failure);
                Log.e("TB371FC_OTA","Kept package rejected",failure);
            }finally{if(locked)KernelMenu.endRom();}
            final boolean staged=ready;final String message=problem;
            main.post(()->{
                busy=false;
                if(isFinishing()||isDestroyed())return;
                loadInstalledVersion();
                if(message!=null)forceMessage(RomWords.reason(message));
                else if(staged&&pendingZip!=null){
                    isLastUpdateMode=false;activeRelease=null;showDetailPage();renderInstallConfirmScreen();
                }else forceDownload(anchor);
            });
        });
    }
    private void forceDownload(View anchor){
        offlinePicker=null;
        releaseAction=()->{
            if(!anchor.isAttachedToWindow()||showingDetail)return;
            JSONObject row=null;
            try{if(latestRelease!=null)row=new JSONObject(latestRelease.toString()).put(RomRestore.FORCE,installedCode);}
            catch(JSONException invalid){/* handled below */}
            if(!RomRestore.forced(row,installedCode)||row.optBoolean("manual_only")){forceMessage(forceText(3));return;}
            isLastUpdateMode=false;activeRelease=row;
            showDetailPage();renderDownloadConfirmOrProgress(row);
        };
        if(!busy)checkUpdates(false);
    }
    private String patchText(int i){
        String[][] rows={
            {"개별 패치","Single patches","個別パッチ","单项补丁","個別修補程式","Bản vá riêng lẻ","Отдельные патчи"},
            {"설치된 개별 패치 확인 및 제거","View and remove installed patches","インストール済みパッチの確認と削除","查看并移除已安装的补丁","檢視並移除已安裝的修補程式","Xem và gỡ các bản vá đã cài","Просмотр и удаление установленных патчей"},
            {"설치된 개별 패치가 없습니다.","No patches are installed.","インストール済みのパッチはありません。","没有已安装的补丁。","沒有已安裝的修補程式。","Chưa cài bản vá nào.","Установленных патчей нет."},
            {"이 패치만 적용합니다. 설치된 버전은 그대로이며, 나중에 따로 제거할 수 있습니다. 전체 버전을 새로 설치하면 함께 사라집니다.",
             "Only this patch is applied. The installed version stays the same and you can remove the patch later. Installing a full version also removes it.",
             "このパッチだけを適用します。版は変わらず、後で個別に削除できます。完全版をインストールすると一緒に削除されます。",
             "仅应用此补丁。已安装的版本不变，之后可单独移除。安装完整版本时会一并移除。",
             "僅套用此修補程式。已安裝的版本不變，之後可單獨移除。安裝完整版本時會一併移除。",
             "Chỉ áp dụng bản vá này. Phiên bản đã cài giữ nguyên và bạn có thể gỡ bản vá sau. Cài phiên bản đầy đủ cũng sẽ gỡ nó.",
             "Применяется только этот патч. Версия не меняется, патч можно удалить позже. Установка полной версии также удалит его."},
            {"이 패치를 제거하고 원래 파일로 되돌립니다. 태블릿이 다시 시작됩니다.","Remove this patch and put the original files back. The tablet will restart.",
             "このパッチを削除して元のファイルに戻します。タブレットが再起動します。","移除此补丁并恢复原文件。平板电脑将重启。","移除此修補程式並還原原檔案。平板電腦將重新啟動。",
             "Gỡ bản vá này và khôi phục tệp gốc. Máy tính bảng sẽ khởi động lại.","Удалить этот патч и вернуть исходные файлы. Планшет перезагрузится."},
            {"제거","Remove","削除","移除","移除","Gỡ","Удалить"}
        };
        String[] s=rows[i];
        return QaLocale.text(getResources().getConfiguration().getLocales().get(0),s[0],s[1],s[2],s[3],s[4],s[5],s[6]);
    }
    private void showPatches(View anchor){
        if(busy||isDownloading)return;
        busy=true;
        io.execute(()->{
            List<String[]> found=null;
            String problem=null;
            try{found=RomRestore.patches();}catch(Exception failure){problem=RomWords.code(failure);}
            final List<String[]> rows=found;
            final String message=problem!=null?RomWords.reason(problem):rows.isEmpty()?patchText(2):null;
            main.post(()->{
                busy=false;
                if(isFinishing()||isDestroyed()||!anchor.isAttachedToWindow())return;
                if(message!=null){
                    OtaSurface.dialog(this).setTitle(patchText(0)).setMessage(message).setPositiveButton(android.R.string.ok,null).show();
                    return;
                }
                String[] labels=new String[rows.size()];
                for(int i=0;i<labels.length;i++)labels[i]=rows.get(i)[2]+" "+rows.get(i)[1];
                OtaPicker.show(this,anchor,patchText(0),labels,-1,which->OtaSurface.dialog(this).setTitle(labels[which])
                    .setMessage(patchText(4)).setNegativeButton(android.R.string.cancel,null)
                    .setPositiveButton(patchText(5),(d,w)->{if(!busy&&!isDownloading)installRom(null,"",0,rows.get(which)[0]);}).show());
            });
        });
    }
    private void confirmBaseRestore(){
        if(busy||isDownloading||pendingZip!=null||!ensureStoragePermission()){
            if(pendingZip!=null){showDetailPage();renderInstallConfirmScreen();}
            return;
        }
        int base=RomRestore.base();
        if(base<=0||base>installedCode||R11OtaAuthority.actual(installedCode)<=0){showUnverifiedInstall();return;}
        OtaSurface.dialog(this).setTitle(restoreText(0)+" · v"+base).setMessage(restoreText(3))
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(restoreText(0),(dialog,which)->{
                    if(!busy&&pendingZip==null&&base==RomRestore.base())installRom(null,"",0,null);
                }).show();
    }
    private void confirmRebootToApply() {
        if(busy||pendingZip==null)return;
        if(savedOlderReleaseBlocked()){
            showUnverifiedInstall();
            return;
        }
        final File selected=pendingZip;
        final String hash=savedRomHash();
        final long size=prefs().getLong(KEY_PENDING_SIZE,0);
        boolean restore,patch,force;
        try{
            JSONObject saved=new JSONObject(prefs().getString(KEY_PENDING_RELEASE,"{}"));
            restore=RomRestore.selected(saved,installedCode);patch=saved.has("patch_id");force=RomRestore.forced(saved,installedCode);
        }
        catch(Exception invalid){showUnverifiedInstall();return;}
        String action=restore?restoreText(1):force?forceText(0):tr("지금 설치");
        OtaSurface.dialog(this)
                .setTitle(restore?action+" · "+prefs().getString(KEY_PENDING_VER,""):action)
                .setMessage(restore?restoreText(2):force?forceText(2):(patch?patchText(3)+"\n\n":"")+tr("업데이트를 설치하기 위해 태블릿이 다시 시작됩니다."))
                .setPositiveButton(action, (d, w) -> installRom(selected,hash,size,null))
                .setNegativeButton(tr("나중에"), null)
                .show();
    }

    private void installRom(File selected,String hash,long size,String unpatch){
        if(busy||isDownloading||isDestroyed()||isFinishing())return;
        busy=true;
        btnRight.setEnabled(false);
        btnLeft.setEnabled(false);
        tvMainBody.setText(tr("패키지 무결성 확인 중…"));
        KernelMenu.RomConsent consent=new KernelMenu.RomConsent(this,true,()->guideResumed,()->false);
        romConsent=consent;
        io.execute(()->{
            boolean locked=KernelMenu.beginRom();
            String problem="BUSY";
            try{
                if(!locked)return;
                problem="";
                if(!KernelMenu.verifyRom(consent)){problem=consent.problem;return;}
                RomInstall.Restart restart=()->{
                    if(!consent.usable())throw new OtaTransfer.Stopped();
                    getSystemService(PowerManager.class).reboot(null);
                };
                if(selected==null){
                    RomQueue.requireClear(OTA_DIR);
                    if(R11OtaAuthority.actual(installedCode)<=0){problem=R11OtaAuthority.problem;return;}
                    if(unpatch==null&&(pendingZip!=null||RomRestore.base()<=0)||!consent.usable())return;
                    if(unpatch==null)RomRestore.run(installedCode,0,restart);
                    else RomRestore.run(installedCode,installedCode,new JSONObject().put("unpatch",unpatch),restart);
                    problem=null;return;
                }
                if(savedOlderReleaseBlocked()){problem=R11OtaAuthority.problem.isEmpty()?"OLDER":R11OtaAuthority.problem;return;}
                if(!hash.equals(savedRomHash())||!romName(selected).equals(prefs().getString(KEY_PENDING_FILE,""))){problem="STATE";return;}
                if(!consent.usable())return;
                JSONObject saved=new JSONObject(prefs().getString(KEY_PENDING_RELEASE,"{}"));
                boolean rollback=RomRestore.selected(saved,installedCode);
                RomInstall.verify(OTA_DIR,selected,hash,size,saved);
                if(!KernelMenu.verifyRom(consent)){problem=consent.problem;return;}
                RomRestore.run(installedCode,saved.getInt("version_code"),rollback?null:saved,restart);
                problem=null;
            }catch(Exception failure){
                problem=failure instanceof OtaTransfer.Stopped?"":RomWords.code(failure);
                Log.e("TB371FC_OTA","ROM install deferred: "+problem,failure);
            }
            finally{
                if(locked)KernelMenu.endRom();
                final String message=consent.declined()?null:problem;
                main.post(()->{
                    if(romConsent==consent)romConsent=null;
                    if(isFinishing()||isDestroyed())return;
                    busy=false;
                    if(message==null&&!consent.declined())return;
                    loadInstalledVersion();
                    if(pendingZip!=null)renderInstallConfirmScreen();
                    else {showHeroPage();renderHeroIdle();}
                    if(message!=null&&!message.isEmpty())OtaSurface.dialog(this).setTitle(tr("소프트웨어 업데이트"))
                        .setMessage(RomWords.reason(message)).setPositiveButton(tr("확인"),null).show();
                });
            }
        });
    }

    private void refreshExtraRestartBanner() {
        if (extraRestartBanner == null) return;
        if (!extraRestartChecking.compareAndSet(false, true)) return;
        new Thread(() -> {
            boolean needed = false;
            try {
                needed = R14SupplementalCatalog.needsExtraRestart();
            } catch (RuntimeException ignored) {
                needed = false;
            } finally {
                extraRestartChecking.set(false);
            }
            final boolean show = needed;
            main.post(() -> {
                if (isFinishing() || isDestroyed() || extraRestartBanner == null) return;
                if (show) {
                    extraRestartTitle.setText(PatchView.t(this, "pv_extra_restart_title"));
                    extraRestartBody.setText(PatchView.extraRestartText(this, PatchView.t(this, "pv_extra_restart_home_body")));
                    btnExtraRestartVerify.setText(PatchView.t(this, "pv_title"));
                    btnExtraRestartNow.setText(PatchView.t(this, "pv_extra_restart_now"));
                    extraRestartBanner.setVisibility(View.VISIBLE);
                } else {
                    extraRestartBanner.setVisibility(View.GONE);
                }
            });
        }, "TB371RestartCheck").start();
    }

    private void confirmExtraRestart() {
        OtaSurface.dialog(this)
                .setTitle(PatchView.t(this, "pv_extra_restart_title"))
                .setMessage(PatchView.extraRestartText(this, PatchView.t(this, "pv_extra_restart_confirm")))
                .setPositiveButton(PatchView.t(this, "pv_extra_restart_now"), (d, w) -> triggerReboot())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void triggerReboot() {
        if (!KernelMenu.allowReboot(this)) return;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                pm.reboot(null);
                return;
            }
        } catch (Throwable ignored) {}
        Toast.makeText(this, tr("전원 버튼으로 태블릿을 재부팅해 주세요."), Toast.LENGTH_LONG).show();
    }

    private String getChannelShortLabel() {
        String cur = getManifestUrl();
        if (DEFAULT_MANIFEST_URL.equals(cur)) return tr("공식");
        if (TEST_MANIFEST_URL.equals(cur)) return tr("테스트");
        return tr("기타");
    }

    private void showServerUrlDialog() {
        OtaSurface.dialog(this).setTitle(tr("업데이트 저장소"))
            .setMessage(tr("공식")+":\n"+DEFAULT_MANIFEST_URL+"\n\n"+OtaPublicFeed.label(this,2)+":\n"+TEST_MANIFEST_URL)
            .setPositiveButton(android.R.string.ok,null).show();
    }

    private static HttpURLConnection openFollowedConnection(String urlStr, String acceptHeader) throws Exception {
        return openFollowedConnection(urlStr,acceptHeader,false);
    }
    static HttpURLConnection openDownload(String url,long from)throws Exception{
        return openFollowedConnection(url,null,true,from);
    }
    private static HttpURLConnection openFollowedConnection(String urlStr, String acceptHeader,boolean testDirect) throws Exception {
        return openFollowedConnection(urlStr,acceptHeader,testDirect,0);
    }
    private static HttpURLConnection openFollowedConnection(String urlStr, String acceptHeader,boolean testDirect,long from) throws Exception {
        String current = urlStr;
        for (int hops = 0; hops < 6; hops++) {
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setRequestProperty("User-Agent", "TB371FC-OTA-Updater/1.4");
            if (testDirect) conn.setRequestProperty("Accept-Encoding", "identity");
            if (from > 0) conn.setRequestProperty("Range", "bytes=" + from + "-");
            if (acceptHeader != null && !acceptHeader.isEmpty()) {
                conn.setRequestProperty("Accept", acceptHeader);
                conn.setRequestProperty("Cache-Control", "no-cache");
            }
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new IllegalStateException("Empty redirect");
                if(testDirect&&!OtaTestInstallPolicy.allowedRedirect(loc))throw new java.io.IOException("Unexpected release asset redirect");
                current = loc;
                continue;
            }
            if (code < 200 || code >= 300) {
                conn.disconnect();
                throw new OtaTransfer.Http(code);
            }
            return conn;
        }
        throw new IllegalStateException("Too many redirects");
    }

    private static String httpGetText(String urlStr) throws Exception {
        HttpURLConnection conn = openFollowedConnection(urlStr, null);
        try (InputStream in = conn.getInputStream()) {
            return new String(readAllBytes(in), StandardCharsets.UTF_8);
        } finally {
            conn.disconnect();
        }
    }

    private static byte[] readAllBytes(InputStream in) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }
}
