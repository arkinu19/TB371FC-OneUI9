package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;

public final class LocalDiagnosticActivity extends Activity {
    static final String SCOPE="diagnostic_scope", DIGEST="diagnostic_digest";
    private static final String[][] WORDS={
        {"title","기기 진단","Device diagnostics","デバイス診断","设备诊断","裝置診斷","Chẩn đoán thiết bị","Диагностика устройства"},
        {"back","닫기","Close","閉じる","关闭","關閉","Đóng","Закрыть"},
        {"repro","재현 기록","Reproduction recording","再現記録","复现记录","重現記錄","Ghi lại sự cố","Запись проблемы"},
        {"reproHint","문제가 생기는 화면에서 다시 시도해 보세요. 최대 3분 동안 기록합니다.","Reproduce the issue on the affected screen. Records for up to 3 minutes.","問題が起きる画面で再現してください。最大3分間記録します。","请在出现问题的界面重现问题。最多记录 3 分钟。","請在發生問題的畫面重現問題。最多記錄 3 分鐘。","Hãy tái hiện sự cố trên màn hình gặp lỗi. Ghi tối đa 3 phút.","Воспроизведите проблему на нужном экране. Запись длится до трёх минут."},
        {"start","기록 시작","Start recording","記録を開始","开始记录","開始記錄","Bắt đầu ghi","Начать запись"},
        {"stop","기록 중지","Stop recording","記録を停止","停止记录","停止記錄","Dừng ghi","Остановить запись"},
        {"patch","패치 상태","Patch status","パッチの状態","补丁状态","修補狀態","Trạng thái bản vá","Состояние патча"},
        {"patchHint","현재 설치 상태만 확인합니다. 재현 기록은 시작하지 않습니다.","Check the current installation without starting a recording.","記録を開始せず、現在の適用状況だけ確認します。","仅检查当前安装状态，不开始记录。","只檢查目前的安裝狀態，不會開始記錄。","Chỉ kiểm tra bản cài hiện tại, không bắt đầu ghi.","Проверить состояние установки без записи."},
        {"check","패치 상태 확인","Check patch status","パッチの状態を確認","检查补丁状态","檢查修補狀態","Kiểm tra bản vá","Проверить состояние патча"},
        {"last","이전 진단","Previous diagnostic","前回の診断","上次诊断","上次診斷","Chẩn đoán trước","Предыдущая диагностика"},
        {"none","이 문의에 저장된 진단이 없습니다.","No diagnostic saved for this draft.","この下書きに保存された診断はありません。","此草稿没有已保存的诊断。","這份草稿沒有已儲存的診斷。","Chưa có chẩn đoán nào cho bản nháp này.","Для этого черновика нет сохранённой диагностики."},
        {"available","결과를 확인한 뒤 이 문의에 붙일 수 있습니다.","Review the result before attaching it to this draft.","結果を確認してから、この下書きに添付できます。","查看结果后可将其附加到此草稿。","檢視結果後可附加到這份草稿。","Xem kết quả trước khi đính kèm vào bản nháp.","Просмотрите результат перед добавлением в черновик."},
        {"view","결과 보기","View result","結果を表示","查看结果","查看結果","Xem kết quả","Посмотреть результат"},
        {"delete","기록 삭제","Delete record","記録を削除","删除记录","刪除記錄","Xóa bản ghi","Удалить запись"},
        {"rec","기록 중","Recording","記録中","正在记录","記錄中","Đang ghi","Идёт запись"},
        {"other","다른 문의에서 기록 중입니다.","Another draft is recording.","別の下書きで記録中です。","另一份草稿正在记录。","另一份草稿正在記錄。","Một bản nháp khác đang ghi.","Запись уже идёт в другом черновике."},
        {"preparing","결과 준비 중","Preparing results","結果を準備中","正在准备结果","正在準備結果","Đang chuẩn bị kết quả","Подготовка результата"},
        {"retry","기록을 완료하지 못했습니다. 다시 시도해 주세요.","Could not complete the diagnostic. Please try again.","診断を完了できませんでした。もう一度お試しください。","未能完成诊断。请重试。","無法完成診斷，請再試一次。","Không thể hoàn tất chẩn đoán. Hãy thử lại.","Не удалось завершить диагностику. Попробуйте ещё раз."},
        {"privacy","로그 원문과 화면·입력·생체 정보는 저장하지 않습니다. 전송을 직접 누르기 전에는 보내지 않습니다.","Raw logs, screen data, typing and biometrics are not saved. Nothing is sent until you tap Send.","ログ原文、画面、入力内容、生体情報は保存しません。送信を押すまで共有されません。","不会保存原始日志、屏幕内容、输入内容或生物识别信息。手动点击发送前不会上传。","不會儲存原始日誌、畫面、輸入內容或生物辨識資訊。手動點選傳送前不會上傳。","Không lưu nhật ký thô, màn hình, nội dung nhập hay dữ liệu sinh trắc. Chỉ gửi khi bạn nhấn Gửi.","Исходные журналы, экран, ввод и биометрия не сохраняются. Данные отправляются только вручную."},
        {"selective","기기와 권한에 따라 기록되지 않는 항목이 있습니다. 일반 로그는 이 진단에 포함되지 않습니다.","Available signals depend on the device and permissions. This diagnostic does not include standard logs.","記録できる項目は端末や権限によって異なります。通常のログはこの診断に含まれません。","可记录的内容取决于设备和权限。此诊断不包含普通日志。","可記錄的項目依裝置和權限而異。此診斷不包含一般日誌。","Dữ liệu tùy thiết bị và quyền truy cập. Chẩn đoán này không gồm nhật ký thông thường.","Доступные события зависят от устройства и разрешений. Обычные журналы не прикладываются."},
        {"allow","다른 화면에서 중지하려면 알림을 허용한 뒤 다시 시작하세요.","Allow notifications so you can stop from another screen, then try again.","他の画面から停止するには通知を許可して、もう一度お試しください。","请允许通知后重试，以便在其他界面停止记录。","請允許通知後再試，以便從其他畫面停止記錄。","Hãy cho phép thông báo để dừng từ màn hình khác, rồi thử lại.","Разрешите уведомления, чтобы остановить запись с другого экрана, и повторите попытку."},
        {"replace","이전 진단을 새 결과로 바꿀까요?","Replace the previous result?","前回の診断を新しい結果で置き換えますか？","替换上次的诊断结果？","要以新結果取代上次診斷嗎？","Thay kết quả trước bằng kết quả mới?","Заменить предыдущий результат?"},
        {"preview","진단 결과","Diagnostic result","診断結果","诊断结果","診斷結果","Kết quả chẩn đoán","Результат диагностики"},
        {"attach","이 문의에 첨부","Attach to this draft","この下書きに添付","附加到此草稿","附加到這份草稿","Đính kèm bản nháp","Прикрепить к черновику"}
    };
    private String scope;
    private TextView status, remaining, lastHint;
    private LinearLayout commandRow, archiveRow;
    private Button start, fullStart, stop, snapshot, review, discard, patchCheck;
    private boolean checkingPatch;
    private ProgressBar progress;
    private int pageColor,cardColor,textColor,muted,accent,primary,sub,divider;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){
        @Override public void run(){render(); main.postDelayed(this,500);}
    };
    static String text(Context ctx,String ko,String en){
        return ReportWords.get(ctx.getResources().getConfiguration().getLocales().get(0),ko,en);
    }
    private String label(String key){
        Locale l=getResources().getConfiguration().getLocales().get(0);
        int n=QaLocale.column(l);
        for(String[] row:WORDS)if(row[0].equals(key))return row[n];
        throw new IllegalArgumentException("Unknown UI label");
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private void colors(){
        boolean dark=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        pageColor=dark?0xff151922:0xffeef2f7; cardColor=dark?0xff202632:Color.WHITE;
        textColor=dark?0xfff4f6fc:0xff0f172a; muted=dark?0xffb0bbce:0xff475569;
        accent=dark?0xff9bc3ff:0xff1d4ed8; primary=dark?0xff2563eb:0xff1d4ed8;
        sub=dark?0xff2b3342:0xffe2e8f0; divider=dark?0xff2e3748:0xffd6dfec;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null)exporting=state.getString("save_digest");
        scope=getIntent().getStringExtra(SCOPE);
        if(scope==null||!scope.matches("[a-f0-9-]{36}")){finish();return;}
        colors();
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(pageColor);
        scroll.setClipToPadding(false);
        FrameLayout shell=new FrameLayout(this); scroll.addView(shell,new ScrollView.LayoutParams(-1,-2));
        LinearLayout page=new LinearLayout(this){
            @Override protected void onMeasure(int w,int h){
                int width=Math.min(View.MeasureSpec.getSize(w),dp(605));
                super.onMeasure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),h);
            }
        };
        page.setOrientation(LinearLayout.VERTICAL);page.setPaddingRelative(dp(16),dp(10),dp(16),dp(22));
        shell.addView(page,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));

        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
        Button back=action("\u2039",false,this::finish);back.setTextSize(24);
        back.setMinHeight(dp(44));back.setMinimumHeight(dp(44));back.setPadding(0,0,0,0);
        back.setBackground(new RippleDrawable(ColorStateList.valueOf(0x285478b9),shape(cardColor,24,true),null));
        back.setContentDescription(label("back"));
        heading.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView title=name(label("title"),22,textColor,true);title.setAccessibilityHeading(true);
        LinearLayout.LayoutParams header=new LinearLayout.LayoutParams(0,-2,1);header.setMarginStart(dp(12));heading.addView(title,header);
        page.addView(heading,new LinearLayout.LayoutParams(-1,-2));

        LinearLayout rec=card(page,"repro","reproHint");
        commandRow=new LinearLayout(this);commandRow.setGravity(Gravity.CENTER_VERTICAL);commandRow.setOrientation(LinearLayout.HORIZONTAL);
        status=name("",14,textColor,true);
        commandRow.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        remaining=name("",15,accent,true);remaining.setGravity(Gravity.END);remaining.setTypeface(Typeface.MONOSPACE);
        commandRow.addView(remaining,new LinearLayout.LayoutParams(-2,-2));
        gap(rec,commandRow,10);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setProgressTintList(ColorStateList.valueOf(accent));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(divider));
        progress.setMax(180); progress.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams bar=new LinearLayout.LayoutParams(-1,dp(4));bar.topMargin=dp(8);rec.addView(progress,bar);
        fullStart=action(text(this,"전체 로그로 기록","Record full logs"),true,this::confirmFull);
        gap(rec,fullStart,14);
        start=action(text(this,"요약만 기록","Record summary only"),false,()->request(true,false));gap(rec,start,7);
        stop=action(label("stop"),true,()->LocalDiagnosticService.stop(this));gap(rec,stop,14);

        LinearLayout patch=card(page,"patch",null);
        gap(patch,name(catalogText("intro"),14,muted,false),5);
        patchCheck=action(label("check"),false,this::checkPatch);gap(patch,patchCheck,10);
        snapshot=action(catalogText("save"),false,()->request(false,false));gap(patch,snapshot,7);

        LinearLayout archive=card(page,"last",null);
        lastHint=name("",14,muted,false);gap(archive,lastHint,5);
        archiveRow=new LinearLayout(this);archiveRow.setOrientation(LinearLayout.VERTICAL);
        review=action(label("view"),false,this::preview);gap(archiveRow,review,0);
        discard=action(label("delete"),false,()->{LocalDiagnosticStore.discardScoped(this,scope);render();});
        gap(archiveRow,discard,7);gap(archive,archiveRow,11);

        TextView privacy=name(text(this,"요약은 원문을 저장하지 않습니다. 전체 기록에는 다른 앱의 로그와 개인정보가 포함될 수 있습니다. 결과를 확인하고 전송을 누른 경우에만 공유됩니다.","Summary mode omits raw logs. Full logs may include other apps and personal information. Review the file before sending."),13,muted,false);privacy.setPaddingRelative(dp(4),0,dp(4),0);gap(page,privacy,12);
        TextView selective=name(text(this,"로그 권한이 있으면 기록 중 발생한 커널 이벤트도 종류별 횟수로 저장합니다. 전체 기록은 최대 3분, 원문 64 MiB까지 저장합니다.","With log access, both modes include counts of kernel events during recording. Full recording is limited to 3 minutes and 64 MiB of log data."),13,muted,false);selective.setPaddingRelative(dp(4),0,dp(4),0);gap(page,selective,5);
        setContentView(scroll);
        applySystemBarsWhenAttached(scroll);
        render();
    }
    private void applySystemBarsWhenAttached(View content){
        // A Samsung Settings-embedded activity can be created before its DecorView exists.
        // View.post queues work through attachment. A detached/late callback keeps platform defaults.
        content.post(()->{
            if(!content.isAttachedToWindow()||isFinishing()||isDestroyed())return;
            try {
                android.view.Window window=getWindow();
                if(window==null)return;
                window.setStatusBarColor(pageColor);
                window.setNavigationBarColor(pageColor);
                if(android.os.Build.VERSION.SDK_INT<30)return;
                WindowInsetsController controller=content.getWindowInsetsController();
                if(controller==null)return;
                int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                boolean dark=(getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
                controller.setSystemBarsAppearance(dark?0:mask,mask);
            } catch(RuntimeException ignored) {
                // Appearance is optional; lack of embedded-window APIs must never block diagnostics.
            }
        });
    }
    private TextView name(String value,int sp,int color,boolean medium){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(sp);v.setTextColor(color);
        v.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        return v;
    }
    private GradientDrawable shape(int color,int radius,boolean line){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));
        if(line)d.setStroke(dp(1),divider);return d;
    }
    private LinearLayout card(LinearLayout page,String title,String hint){
        LinearLayout c=new LinearLayout(this);c.setOrientation(LinearLayout.VERTICAL);
        c.setPaddingRelative(dp(18),dp(16),dp(18),dp(16));c.setBackground(shape(cardColor,21,true));gap(page,c,12);
        TextView tv=name(label(title),17,textColor,true);tv.setAccessibilityHeading(true);gap(c,tv,0);
        if(hint!=null)gap(c,name(label(hint),14,muted,false),5);
        return c;
    }
    private Button action(String text,boolean first,Runnable pressed){
        Button b=new Button(this); b.setAllCaps(false);b.setText(text);b.setTextSize(15);
        b.setTextColor(first?Color.WHITE:textColor);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPaddingRelative(dp(12),dp(8),dp(12),dp(8));b.setGravity(Gravity.CENTER);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(first?0x35ffffff:0x28788ba5),shape(first?primary:sub,14,false),null));
        b.setOnClickListener(v->pressed.run());return b;
    }
    private void gap(LinearLayout parent,View child,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);parent.addView(child,p);
    }
    private static void textIfChanged(TextView v,String text){if(!text.contentEquals(v.getText()))v.setText(text);}
    private void confirmFull(){
        String notice=text(this,
            "기록 시작부터 최대 3분 동안 앱·시스템·이벤트·충돌 로그를 태그 제한 없이 저장합니다. 계정, 기기 정보, 메시지와 같은 민감한 내용이 들어갈 수 있습니다. 재현 중에는 비밀번호를 입력하지 마세요. 중지 후 내용을 검토하고 직접 첨부할 수 있습니다.",
            "Collect visible app, system, event and crash logs across all tags for up to 3 minutes. These may contain accounts, messages or device details. Avoid entering passwords. Stop and review before attaching.");
        if(checkSelfPermission(android.Manifest.permission.READ_LOGS)!=PackageManager.PERMISSION_GRANTED)
            notice+="\n\n"+text(this,"시스템 로그 권한이 없어 이 앱 기록만 보일 수 있습니다.","System log access is missing. Only this app may be visible.");
        OtaSurface.dialog(this).setTitle(text(this,"전체 로그를 기록할까요?","Record full logs?"))
            .setMessage(notice).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(label("start"),(d,w)->request(true,true)).show();
    }
    private void request(boolean timed,boolean full){
        if(scope==null||LocalDiagnosticService.active||LocalDiagnosticStore.busy)return;
        if(timed&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},709);info(label("allow"));return;
        }
        if(timed&&!getSystemService(NotificationManager.class).areNotificationsEnabled()){info(label("allow"));return;}
        Runnable work=()->{
            if(timed){
                try {startForegroundService(new Intent(this,LocalDiagnosticService.class).setAction(LocalDiagnosticService.START).putExtra(SCOPE,scope).putExtra(LocalDiagnosticService.FULL,full));}
                catch(RuntimeException e){info(label("retry"));}
            } else LocalDiagnosticStore.snapshot(this,scope);
            render();
        };
        if(LocalDiagnosticStore.ready(this,scope)){
            OtaSurface.dialog(this).setMessage(label("replace")).setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(android.R.string.ok,(d,w)->work.run()).show();
        }else work.run();
    }
    private void render(){
        if(scope==null||status==null)return;
        boolean active=LocalDiagnosticService.active,busy=LocalDiagnosticStore.busy,ready=LocalDiagnosticStore.ready(this,scope);
        boolean own=active&&scope.equals(LocalDiagnosticService.captureScope);
        int seconds=(int)Math.max(0,Math.min(180,(LocalDiagnosticService.endsAt-SystemClock.elapsedRealtime()+999)/1000));
        String state=own?label("rec"):active?label("other"):busy?label("preparing"):LocalDiagnosticStore.failed&&!ready?label("retry"):"";
        textIfChanged(status,state);
        commandRow.setVisibility(state.isEmpty()?View.GONE:View.VISIBLE);
        remaining.setVisibility(own?View.VISIBLE:View.GONE);
        progress.setVisibility(own?View.VISIBLE:View.GONE);
        if(own){textIfChanged(remaining,String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60));progress.setProgress(180-seconds);}
        start.setVisibility(own?View.GONE:View.VISIBLE);start.setEnabled(!active&&!busy);start.setAlpha(active||busy?0.56f:1f);
        fullStart.setVisibility(own?View.GONE:View.VISIBLE);fullStart.setEnabled(!active&&!busy);
        stop.setVisibility(own?View.VISIBLE:View.GONE);stop.setEnabled(own);
        snapshot.setEnabled(!active&&!busy&&!checkingPatch);snapshot.setAlpha(active||busy||checkingPatch?0.56f:1f);
        patchCheck.setEnabled(!active&&!busy&&!checkingPatch);patchCheck.setAlpha(active||busy||checkingPatch?0.56f:1f);
        if(checkingPatch)textIfChanged(patchCheck,label("preparing"));else textIfChanged(patchCheck,label("check"));
        textIfChanged(lastHint,ready?label("available"):label("none"));
        archiveRow.setVisibility(ready&&!active&&!busy?View.VISIBLE:View.GONE);
    }
    private String catalogText(String key){
        return OtaPatchCatalogText.get(getResources().getConfiguration().getLocales().get(0),key);
    }
    private void checkPatch(){
        if(checkingPatch||scope==null||LocalDiagnosticService.active||LocalDiagnosticStore.busy)return;
        checkingPatch=true;render();
        PatchView.start(this,()->{checkingPatch=false;render();});
    }
    private void info(String message){
        if(!isFinishing())OtaSurface.dialog(this).setMessage(message).setPositiveButton(android.R.string.ok,null).show();
    }
    private static final int SAVE_ZIP=710;
    private String exporting;
    private boolean loading;
    private void preview(){
        if(loading)return;
        loading=true;
        new Thread(()->{
            LocalDiagnosticStore.Preview reviewed=LocalDiagnosticStore.preview(this,scope);
            main.post(()->{
                loading=false;
                if(isFinishing()||isDestroyed())return;
                if(reviewed==null){render();info(label("retry"));return;}
                showReview(reviewed);
            });
        },"TB371FCReview").start();
    }
    private void showReview(LocalDiagnosticStore.Preview reviewed){
        boolean large=reviewed.size>LocalDiagnosticChatZip.DIAG_MAX;
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPaddingRelative(dp(20),dp(5),dp(20),dp(14));sc.addView(list);
        String summary=reviewed.full?text(this,"전체 기록 · 원문 포함 여부와 개인정보를 확인하세요.","Full session · Check the contents for personal information."):label("selective");
        if("empty".equals(reviewed.result))summary+="\n"+(reviewed.full
            ? text(this,"저장된 로그가 없습니다. 권한을 확인하고 다시 기록하세요.","No saved log entries. Check permissions and record again.")
            : text(this,"요약할 이벤트가 없어 상태만 저장했습니다. 문제를 다시 재현할 수 있다면 전체 로그로 기록하세요.","No matching events. State data only. Try recording full logs while reproducing the issue."));
        if("partial".equals(reviewed.result))summary+="\n"+text(this,"일부만 기록됐습니다. 수집 상태와 누락 건수를 확인하세요.","Partial log. Check capture details and skipped counts.");
        if(large)summary+="\n"+text(this,"전송 한도 8 MiB를 넘었습니다. ZIP 전체를 파일로 저장할 수 있습니다.","Over 8 MiB. Save the full ZIP locally.");
        summary+=String.format(Locale.ROOT,"\nZIP %.2f MiB",reviewed.size/1048576d);
        gap(list,name(summary,14,textColor,true),0);
        if(reviewed.raw>0)gap(list,action(text(this,"원문 보기","View raw log"),false,()->showRaw(reviewed.digest)),9);
        gap(list,action(text(this,"ZIP 파일로 저장","Save ZIP"),false,()->{
            exporting=reviewed.digest;
            try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/zip").putExtra(Intent.EXTRA_TITLE,"TB371FC-diagnostic-"+System.currentTimeMillis()+".zip"),SAVE_ZIP);}
            catch(RuntimeException e){exporting=null;info(label("retry"));}
        }),7);
        TextView contents=name("",12,textColor,false);contents.setTypeface(Typeface.MONOSPACE);contents.setTextIsSelectable(true);
        final int size=10000;final int[] page={0};
        LinearLayout paging=new LinearLayout(this);
        Button prev=action("‹",false,()->{}),next=action("›",false,()->{});
        TextView position=name("",13,muted,false);position.setGravity(Gravity.CENTER);
        paging.addView(prev,new LinearLayout.LayoutParams(0,-2,1));paging.addView(position,new LinearLayout.LayoutParams(0,-2,1));
        paging.addView(next,new LinearLayout.LayoutParams(0,-2,1));gap(list,paging,9);gap(list,contents,9);
        Runnable show=()->{
            int begin=page[0]*size,end=Math.min(reviewed.text.length(),begin+size);
            contents.setText(reviewed.text.substring(begin,end));
            position.setText((page[0]+1)+" / "+((reviewed.text.length()+size-1)/size));
            prev.setEnabled(begin>0);next.setEnabled(end<reviewed.text.length());sc.scrollTo(0,0);
        };
        prev.setOnClickListener(v->{page[0]--;show.run();});next.setOnClickListener(v->{page[0]++;show.run();});show.run();
        AlertDialog.Builder dialog=OtaSurface.dialog(this).setTitle(label("preview")).setView(sc).setNegativeButton(android.R.string.cancel,null);
        if(getCallingActivity()!=null&&!large&&!(reviewed.full&&"empty".equals(reviewed.result)))
            dialog.setPositiveButton(label("attach"),(v,which)->{
                Runnable accept=()->{setResult(RESULT_OK,new Intent().putExtra(SCOPE,scope).putExtra(DIGEST,reviewed.digest));finish();};
                if(reviewed.raw==0){accept.run();return;}
                OtaSurface.dialog(this).setMessage(text(this,"로그 원문이 포함된 ZIP을 문의에 첨부합니다. 민감한 정보가 없는지 확인하셨나요?","Attach this ZIP with raw log data? Check for sensitive information first."))
                    .setNegativeButton(android.R.string.cancel,null).setPositiveButton(label("attach"),(d,x)->accept.run()).show();
            });
        else dialog.setPositiveButton(android.R.string.ok,null);
        dialog.show();
    }
    private void showRaw(String digest){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),0,dp(16),0);
        ScrollView sc=new ScrollView(this);TextView body=name(label("preparing"),12,textColor,false);
        body.setTypeface(Typeface.MONOSPACE);body.setTextIsSelectable(true);sc.addView(body);
        Button next=action(text(this,"다음 부분","Next section"),false,()->{});
        next.setEnabled(false);box.addView(next);box.addView(sc,new LinearLayout.LayoutParams(-1,dp(330)));
        AlertDialog dialog=OtaSurface.dialog(this).setTitle("logcat_session.txt").setView(box)
            .setNegativeButton(label("back"),null).create();
        class Pages implements Runnable {
            volatile boolean closed;java.io.Reader reader;
            synchronized void release(){closed=true;if(reader!=null)try{reader.close();}catch(Exception ignored){}}
            void load(){next.setEnabled(false);new Thread(this,"TB371FCReadPage").start();}
            public synchronized void run(){
                if(closed)return;
                try {
                    if(reader==null)reader=new java.io.InputStreamReader(LocalDiagnosticStore.openRaw(LocalDiagnosticActivity.this,scope,digest),java.nio.charset.StandardCharsets.UTF_8);
                    char[] page=new char[12288];int used=0,n;
                    while(used<page.length&&(n=reader.read(page,used,page.length-used))>0)used+=n;
                    final String chunk=new String(page,0,used);boolean more=used==page.length;
                    main.post(()->{if(!closed&&dialog.isShowing()){
                        if(!chunk.isEmpty()){body.setText(chunk);sc.scrollTo(0,0);}next.setEnabled(more);
                    }});
                } catch(Exception e){main.post(()->{if(!closed)body.setText(label("retry"));});}
            }
        }
        Pages pages=new Pages();next.setOnClickListener(v->pages.load());
        dialog.setOnDismissListener(d->{pages.closed=true;new Thread(pages::release,"TB371FCClosePage").start();});
        dialog.show();pages.load();
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("save_digest",exporting);}
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=SAVE_ZIP)return;
        String digest=exporting;exporting=null;
        if(result!=RESULT_OK||data==null||digest==null)return;
        new Thread(()->{
            try{LocalDiagnosticStore.save(this,scope,digest,data.getData());main.post(()->{if(!isDestroyed())info(text(this,"ZIP 파일을 저장했습니다.","ZIP saved."));});}
            catch(Exception failure){main.post(()->{if(!isDestroyed())info(label("retry"));});}
        },"TB371FCExport").start();
    }
    @Override protected void onStart(){super.onStart();main.post(refresh);}
    @Override protected void onStop(){main.removeCallbacks(refresh);super.onStop();}
}
