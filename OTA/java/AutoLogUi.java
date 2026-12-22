package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.Date;
import java.util.Locale;

final class AutoLogUi {
    static final String ACTION_OPEN="com.wssyncmldm.AUTO_LOG_SETTINGS";
    private final Activity owner;
    private final Runnable changed;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable refreshStatus=new Runnable(){
        @Override public void run(){
            if(status!=null&&status.isShowing()){
                render();
                main.postDelayed(this,5000);
            }
        }
    };
    private Dialog status;
    private TextView sharing,channel,toggle,developer;
    private LinearLayout facts;
    private AlertDialog confirmation;
    private AlertDialog detailDialog;
    private String detailState="";
    private boolean resumed;
    private String rendered="";

    AutoLogUi(Activity owner,Runnable changed){
        this.owner=owner;
        this.changed=changed;
    }

    static String title(Context context){
        return QaLocale.text(locale(context),"자동 로그 전송","Automatic log sharing","診断情報の自動送信",
            "自动发送诊断数据","自動傳送診斷資料","Tự động gửi dữ liệu chẩn đoán","Автоматическая отправка диагностики");
    }

    static String summary(Context context){
        boolean enabled=AutoLog.enabled(context);
        return state(context,enabled)+" · "+QaLocale.text(locale(context),"전송 상태 및 동의 설정","Delivery status and consent settings",
            "送信状況と同意設定","发送状态和同意设置","傳送狀態與同意設定","Trạng thái gửi và cài đặt đồng ý",
            "Состояние отправки и настройки согласия");
    }

    private static Locale locale(Context context){
        return context.getResources().getConfiguration().getLocales().get(0);
    }

    private static String state(Context context,boolean enabled){
        Locale l=locale(context);
        return enabled?QaLocale.text(l,"켜짐","On","オン","已开启","已開啟","Đang bật","Включено"):
            QaLocale.text(l,"꺼짐","Off","オフ","已关闭","已關閉","Đang tắt","Выключено");
    }

    private int dp(int n){return OtaSurface.dp(owner,n);}
    private boolean night(){return OtaSurface.night(owner);}
    private LinearLayout box(boolean horizontal){
        LinearLayout row=new LinearLayout(owner);
        row.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horizontal)row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }
    private TextView label(String value,int size,boolean bold){
        TextView v=new TextView(owner);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(bold?OtaSurface.ink(night()):OtaSurface.muted(night()));
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        v.setLineSpacing(dp(2),1f);
        v.setPadding(0,dp(3),0,dp(3));
        return v;
    }
    private TextView control(String name,Runnable action){
        TextView v=label(name,15,true);
        OtaSurface.control(v,null,night());
        v.setTextColor(OtaSurface.accent(night()));
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12),dp(10),dp(12),dp(10));
        v.setMinimumHeight(dp(48));
        v.setFilterTouchesWhenObscured(true);
        v.setOnClickListener(view->action.run());
        return v;
    }
    private void append(LinearLayout parent,View child){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(10);
        parent.addView(child,p);
    }
    private LinearLayout card(LinearLayout parent){
        LinearLayout content=box(false);
        content.setPadding(dp(18),dp(12),dp(18),dp(12));
        content.setBackground(OtaSurface.shape(owner,OtaSurface.card(night()),22,OtaSurface.border(night())));
        append(parent,content);
        return content;
    }
    private ScrollView sheet(LinearLayout body){
        ScrollView scroll=new ScrollView(owner);
        scroll.setBackgroundColor(OtaSurface.page(night()));
        body.setPadding(dp(14),dp(4),dp(14),dp(14));
        scroll.addView(body,-1,-2);
        return scroll;
    }
    private ScrollView messageSheet(String message){
        LinearLayout body=box(false);
        card(body).addView(label(message,15,false),-1,-2);
        return sheet(body);
    }
    private void buildStatus(Dialog panel){
        Window w=panel.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(OtaSurface.page(night())));
        LinearLayout root=box(false);
        root.setOnApplyWindowInsetsListener((v,in)->{
            Insets bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return in;
        });
        LinearLayout top=box(true);
        TextView back=control("‹",panel::dismiss);
        back.setPadding(0,0,0,0);
        back.setTextSize(30);
        back.setContentDescription(QaLocale.get(locale(owner),"back"));
        top.addView(back,dp(48),dp(48));
        TextView heading=label(title(owner),22,true);
        OtaSurface.header(heading,night());
        heading.setPaddingRelative(dp(12),0,0,0);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        root.addView(top,-1,-2);
        ScrollView scroll=new ScrollView(owner);
        scroll.setAccessibilityPaneTitle(title(owner));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=box(false);
        scroll.addView(body,-1,-2);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int inset=Math.max(dp(18),(r-l-v.getPaddingLeft()-v.getPaddingRight()-dp(644))/2);
            if(top.getPaddingLeft()!=inset){
                top.setPadding(inset,dp(12),inset,dp(6));
                body.setPadding(inset,0,inset,dp(20));
            }
        });
        LinearLayout summary=card(body);
        sharing=label("",21,true);
        sharing.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        channel=label("",14,false);
        summary.addView(sharing,-1,-2);
        summary.addView(channel,-1,-2);
        toggle=control("",()->confirm(!AutoLog.enabled(owner)));
        append(summary,toggle);
        developer=control(developerTitle(),this::developerSettings);
        append(body,developer);
        facts=box(false);
        body.addView(facts,-1,-2);
        panel.setContentView(root);
    }

    void show(){
        if(!active()||!owner.getWindow().getDecorView().isAttachedToWindow())return;
        if(status!=null&&status.isShowing()){
            dismissConfirmation();
            render();
            main.post(this::reviewPending);
            return;
        }
        Dialog panel=new Dialog(owner,android.R.style.Theme_DeviceDefault_NoActionBar);
        buildStatus(panel);
        panel.setOwnerActivity(owner);
        panel.setOnDismissListener(d->{
            if(status!=panel)return;
            main.removeCallbacks(refreshStatus);
            status=null;
            sharing=channel=toggle=developer=null;
            facts=null;
            if(confirmation!=null)confirmation.dismiss();
        });
        panel.show();
        status=panel;
        rendered="";
        Window w=panel.getWindow();
        w.setLayout(-1,-1);
        WindowInsetsController bars=w.getInsetsController();
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(bars!=null)bars.setSystemBarsAppearance(night()?0:mask,mask);
        resume();
        main.post(this::reviewPending);
    }

    void resume(){
        resumed=true;
        main.removeCallbacks(refreshStatus);
        refreshStatus.run();
    }

    void pause(){
        resumed=false;
        main.removeCallbacks(refreshStatus);
        dismissConfirmation();
    }

    void close(){
        pause();
        if(status!=null)status.dismiss();
    }

    private void render(){
        boolean enabled=AutoLog.enabled(owner);
        String text=statusText(enabled);
        if(!rendered.equals(text)){
            rendered=text;
            String[] sections=text.split("\n\n");
            String[] summary=sections[0].split("\n",2);
            sharing.setText(summary[0]);
            sharing.setTextColor(enabled?OtaSurface.accent(night()):OtaSurface.ink(night()));
            channel.setText(summary.length>1?summary[1]:"");
            channel.setVisibility(summary.length>1?View.VISIBLE:View.GONE);
            toggle.setText(enabled?disableLabel():enableLabel());
            developer.setVisibility(enabled?View.VISIBLE:View.GONE);
            facts.removeAllViews();
            for(int i=1;i<sections.length;i++){
                String[] pair=sections[i].split("\n",2);
                LinearLayout row=card(facts);
                row.addView(label(pair[0],16,true),-1,-2);
                if(pair.length>1)row.addView(label(pair[1],15,false),-1,-2);
            }
        }
        if(detailDialog!=null&&confirmation==detailDialog){
            String g=AutoLog.group(owner);
            if(!detailState.equals(AutoLogDetail.status(owner,g))){
                dismissConfirmation();
                main.post(this::reviewPending);
            }
        }
    }

    private String statusText(boolean enabled){
        String last=t("마지막 전송 성공","Last successful delivery","最後に送信できた時刻","上次发送成功","上次成功傳送",
            "Lần gửi thành công gần nhất","Последняя успешная отправка");
        String next=t("다음 전송 예정","Next scheduled attempt","次回の送信予定","下次计划发送","下次預計傳送",
            "Lần gửi dự kiến tiếp theo","Следующая запланированная попытка");
        String waiting=t("대기 건수","Pending reports","送信待ちの件数","待发送报告数","待傳送報告數","Báo cáo đang chờ","Отчёты в очереди");
        return state(owner,enabled)+(enabled?"\n"+AutoLogData.channel(AutoLog.group(owner)):"")+"\n\n"+
            last+"\n"+time(AutoLog.lastSuccess(owner))+"\n\n"+
            next+"\n"+time(enabled?AutoLog.due(owner):0)+"\n\n"+
            waiting+"\n"+NumberFormat.getIntegerInstance(locale(owner)).format(AutoLog.pending(owner))+
            (enabled?"\n\n"+planStatus():"");
    }

    private String planStatus(){
        String plan=t("적용 중인 진단 계획","Active diagnostic plan","適用中の診断プラン","当前诊断计划","目前診斷計畫",
            "Kế hoạch chẩn đoán đang áp dụng","Активный план диагностики");
        String expires=t("계획 만료","Plan expiry","プランの有効期限","计划到期时间","計畫到期時間",
            "Hạn của kế hoạch","Срок действия плана");
        String focus=t("집중 측정","Focused sampling","集中計測","集中采样","集中取樣","Lấy mẫu tập trung","Интенсивный сбор");
        String available=t("이 동의 세션에서 관측 가능한 항목","Available readings for this consent session",
            "この同意セッションで計測可能な項目","本次同意会话可观测的项目","此同意工作階段可觀測的項目",
            "Số mục có thể đo trong phiên đồng ý này","Доступные показатели в рамках текущего согласия");
        int scope=AutoLog.scope(owner);
        int count=AutoLog.available(owner);
        String readings=count<0?t("미확인","Unknown","未確認","未确认","未確認","Chưa xác định","Не определено"):
            NumberFormat.getIntegerInstance(locale(owner)).format(count);
        String thermal=t("발열 보호","Thermal protection","温度保護","过热保护","過熱保護","Bảo vệ quá nhiệt","Защита от перегрева");
        int allowed=AutoLog.allowed(owner);
        String group=AutoLog.group(owner);
        AutoLogPlan selected=AutoLog.selected(owner,group);
        AutoLogDetail.Snapshot detail=AutoLogDetail.snapshot(owner,group);
        String selectedDetails=selected==null?"":"\n"+periods(selected)+temporaryGroups(selected.groups&~allowed)+"\n"+slots(selected);
        return plan+"\n"+scopeLabel(scope)+"\n\n"+expires+"\n"+time(AutoLog.expires(owner))+"\n\n"+
            focus+" · "+state(owner,AutoLog.focused(owner))+"\n"+available+" · "+readings+"\n"+
            thermal+" · "+state(owner,AutoLog.protectedMode(owner))+selectedDetails+"\n\n"+
            baseGroupsLabel()+"\n"+groupList(allowed)+"\n"+
            eventsLabel()+" · "+state(owner,AutoLog.events(owner))+"\n"+
            remoteLabel()+" · "+state(owner,AutoLog.remote(owner))+
            (AutoLog.pendingPlan(owner)==null?"":"\n\n"+requestTitle())+
            (detail==null?"":"\n\n"+detailTitle()+" · "+detailState(detail.state));
    }

    private String scopeLabel(int scope){
        switch(scope){
            case 2: return t("기기별 서명 계획","Device-specific signed plan","端末別の署名済みプラン","设备专属签名计划",
                "裝置專屬簽署計畫","Kế hoạch có chữ ký cho thiết bị","Подписанный план для устройства");
            case 1: return t("공통 서명 계획","Shared signed plan","共通の署名済みプラン","通用签名计划",
                "共用簽署計畫","Kế hoạch chung có chữ ký","Общий подписанный план");
            default: return t("기본 계획","Default plan","既定のプラン","默认计划","預設計畫","Kế hoạch mặc định","План по умолчанию");
        }
    }

    private String time(long epoch){
        return epoch>0?DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT,locale(owner)).format(new Date(epoch)):
            t("기록 없음","None","なし","无记录","沒有記錄","Chưa có","Нет данных");
    }

    private void confirm(boolean enabled){
        if(!canShowConfirmation())return;
        if(enabled){
            showConsent();
            return;
        }
        AlertDialog dialog=track(OtaSurface.dialog(owner).setTitle(disableLabel()).setView(messageSheet(disableNotice()))
            .setPositiveButton(disableLabel(),null).setNegativeButton(android.R.string.cancel,null).create());
        protect(dialog,AlertDialog.BUTTON_POSITIVE,()->finishChange(
            !AutoLog.enabled(owner)||AutoLog.setEnabled(owner,false),false));
    }

    private void showConsent(){
        String agree=t("동의하고 켜기","Agree and turn on","同意してオン","同意并开启","同意並開啟",
            "Đồng ý và bật","Согласиться и включить");
        LinearLayout body=box(false);
        ScrollView scroll=sheet(body);
        card(body).addView(label(disclosure(),15,false),-1,-2);
        LinearLayout content=card(body);
        TextView heading=label(choicesTitle(),16,true);
        heading.setAccessibilityHeading(true);
        content.addView(heading,-1,-2);
        String[] labels=groupLabels();
        CheckBox[] groups=new CheckBox[labels.length];
        for(int i=0;i<labels.length;i++)groups[i]=addChoice(content,labels[i]);
        content=card(body);
        CheckBox events=addChoice(content,eventsLabel());
        CheckBox remote=addChoice(content,remoteLabel());
        AlertDialog dialog=track(OtaSurface.dialog(owner).setTitle(enableLabel()).setView(scroll)
            .setPositiveButton(agree,null).setNegativeButton(android.R.string.cancel,null).create());
        Button confirm=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        confirm.setEnabled(false);
        for(CheckBox group:groups)group.setOnCheckedChangeListener((button,checked)->confirm.setEnabled(mask(groups)!=0));
        protect(dialog,AlertDialog.BUTTON_POSITIVE,()->{
            int mask=mask(groups);
            if(mask!=0&&!AutoLog.enabled(owner))finishChange(
                AutoLog.setEnabled(owner,true,mask,events.isChecked(),remote.isChecked()),true);
        });
    }

    private CheckBox addChoice(LinearLayout content,String label){
        CheckBox choice=new CheckBox(owner);
        choice.setText(label);
        choice.setTextSize(15);
        choice.setPaddingRelative(dp(6),dp(8),0,dp(8));
        choice.setFilterTouchesWhenObscured(true);
        choice.setButtonTintList(new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},
            new int[]{OtaSurface.accent(night()),OtaSurface.muted(night())}));
        choice.setTextColor(OtaSurface.ink(OtaSurface.night(owner)));
        choice.setChecked(false);
        choice.setMinHeight(OtaSurface.dp(owner,48));
        content.addView(choice,new LinearLayout.LayoutParams(-1,-2));
        return choice;
    }

    private int mask(CheckBox[] groups){
        int selected=0;
        for(int i=0;i<groups.length;i++)if(groups[i].isChecked())selected|=1<<i;
        return selected;
    }

    private boolean canShowConfirmation(){
        return resumed&&active()&&status!=null&&status.isShowing()&&confirmation==null;
    }

    private void dismissConfirmation(){
        AlertDialog dialog=confirmation;
        confirmation=null;
        if(dialog==detailDialog)detailDialog=null;
        if(dialog!=null)dialog.dismiss();
    }

    private AlertDialog track(AlertDialog dialog){
        dialog.setOwnerActivity(owner);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(d->{
            if(confirmation==dialog)confirmation=null;
            if(detailDialog==dialog)detailDialog=null;
        });
        dialog.show();
        confirmation=dialog;
        return dialog;
    }

    private void protect(AlertDialog dialog,int action,Runnable confirm){
        Button button=dialog.getButton(action);
        button.setFilterTouchesWhenObscured(true);
        button.setOnTouchListener((v,event)->(event.getFlags() &
            (MotionEvent.FLAG_WINDOW_IS_OBSCURED|MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED))!=0);
        button.setOnClickListener(v->{
            if(resumed&&active()&&confirmation==dialog&&dialog.isShowing()&&dialog.getWindow().getDecorView().hasWindowFocus())confirm.run();
        });
    }

    private void finishChange(boolean saved,boolean enabling){
        dismissConfirmation();
        if(status!=null&&status.isShowing())render();
        changed.run();
        if(!saved)track(OtaSurface.dialog(owner).setTitle(title(owner)).setView(messageSheet(enabling&&!AutoLogService.notifications(owner)?
            t("먼저 소프트웨어 업데이트 앱의 알림을 허용하세요.","Allow notifications for Software update first.",
              "ソフトウェア更新の通知を許可してください。","请先允许软件更新通知。","請先允許軟體更新通知。",
              "Hãy cho phép thông báo cập nhật phần mềm.","Разрешите уведомления обновления ПО."):changeFailed()))
            .setPositiveButton(android.R.string.ok,null).create());
    }

    private String developerTitle(){
        return t("개발자 진단","Developer diagnostics","開発者診断","开发者诊断","開發者診斷","Chẩn đoán của nhà phát triển","Диагностика разработчика");
    }

    private String remoteLabel(){
        return t("개발자 원격 진단을 미리 허용","Pre-approve developer remote diagnostics",
            "開発者のリモート診断を事前に許可","预先允许开发者远程诊断","預先允許開發者遠端診斷",
            "Cho phép trước chẩn đoán từ xa của nhà phát triển","Заранее разрешить удалённую диагностику разработчика");
    }

    private String eventsLabel(){
        return t("사건 전후 표본 및 자동 집중 측정 허용","Allow event samples and automatic focused sampling",
            "事象前後のサンプルと自動集中計測を許可","允许事件前后采样和自动集中测量","允許事件前後取樣和自動集中量測",
            "Cho phép lấy mẫu quanh sự cố và tự động lấy mẫu tập trung","Разрешить замеры вокруг событий и автоматический интенсивный сбор");
    }

    private String choicesTitle(){
        return t("수집할 항목을 하나 이상 선택하세요. 나중에 바꾸려면 자동 로그를 끈 뒤 새 항목으로 다시 켜세요.",
            "Select at least one category. To change categories later, turn sharing off, then turn it on with your new selection.",
            "収集項目を1つ以上選択してください。後から項目を変えるには、自動送信をオフにして、新しい選択内容でオンにしてください。",
            "请至少选择一项收集类别。之后如需更改，请先关闭自动发送，再按新选择重新开启。",
            "請至少選取一項收集類別。日後若要變更，請先關閉自動傳送，再以新選擇開啟。",
            "Chọn ít nhất một nhóm dữ liệu. Để thay đổi sau này, hãy tắt tự động gửi rồi bật lại với lựa chọn mới.",
            "Выберите хотя бы одну категорию. Чтобы изменить выбор позже, выключите автоотправку, затем включите её с новым набором категорий.");
    }

    private String[] groupLabels(){
        return new String[]{
            t("USB 및 전원","USB and power","USB と電源","USB 和电源","USB 和電源","USB và nguồn điện","USB и питание"),
            t("충전 협상","Charging negotiation","充電ネゴシエーション","充电协商","充電協商","Thương lượng sạc","Согласование зарядки"),
            t("온도 · CPU · GPU","Temperature, CPU and GPU","温度・CPU・GPU","温度、CPU 和 GPU","溫度、CPU 和 GPU",
                "Nhiệt độ, CPU và GPU","Температура, CPU и GPU"),
            t("커널 오류","Kernel errors","カーネルエラー","内核错误","核心錯誤","Lỗi nhân","Ошибки ядра"),
            t("ROM 오류 (APEX 포함)","ROM errors (including APEX)","ROM エラー（APEX を含む）","ROM 错误（含 APEX）","ROM 錯誤（含 APEX）","Lỗi ROM (gồm APEX)","Ошибки ROM (включая APEX)"),
            t("충전 오류","Charging errors","充電エラー","充电错误","充電錯誤","Lỗi sạc","Ошибки зарядки")
        };
    }

    private String groupList(int groups){
        String[] labels=groupLabels();
        StringBuilder out=new StringBuilder();
        for(int i=0;i<labels.length;i++)if((groups&(1<<i))!=0){
            if(out.length()!=0)out.append(" · ");
            out.append(labels[i]);
        }
        return out.length()==0?t("없음","None","なし","无","無","Không có","Нет"):out.toString();
    }

    private void developerSettings(){
        if(!canShowConfirmation()||!AutoLog.enabled(owner))return;
        boolean allowed=AutoLog.remote(owner);
        String change=allowed?t("개발자 사전 허용 철회","Withdraw developer pre-approval",
            "開発者の事前許可を取り消す","撤销开发者预先许可","撤銷開發者預先許可",
            "Thu hồi cho phép trước của nhà phát triển","Отозвать предварительное разрешение разработчику"):remoteLabel();
        String detail=t("사전 허용을 끄면 개발자 진단 요청마다 승인을 받습니다. 수집 항목과 사건 표본 허용 범위는 계속 적용됩니다.",
            "Without pre-approval, each developer request needs your approval. Your selected categories and event-sampling permissions still apply.",
            "事前許可をオフにすると、開発者のリクエストごとに承認が必要です。選択した項目と事象サンプルの許可範囲は引き続き適用されます。",
            "关闭预先许可后，每项开发者请求均需批准。所选类别和事件采样权限仍然适用。",
            "關閉預先許可後，每項開發者請求都需要核准。已選類別與事件取樣權限仍然適用。",
            "Khi tắt cho phép trước, mỗi yêu cầu của nhà phát triển cần được bạn phê duyệt. Nhóm dữ liệu và quyền lấy mẫu sự cố bạn đã chọn vẫn được áp dụng.",
            "При отключении предварительного разрешения каждый запрос разработчика требует одобрения. Выбор категорий и разрешение на замеры вокруг событий остаются в силе.");
        AlertDialog.Builder builder=OtaSurface.dialog(owner).setTitle(developerTitle())
            .setView(messageSheet(remoteLabel()+" · "+state(owner,allowed)+"\n\n"+detail+"\n\n"+expansionNotice()))
            .setPositiveButton(change,null).setNegativeButton(android.R.string.cancel,null);
        boolean extended=detailOpen(AutoLogDetail.snapshot(owner,AutoLog.group(owner)));
        boolean pending=extended||AutoLog.pendingPlan(owner)!=null;
        if(pending)builder.setNeutralButton(extended?detailTitle():requestTitle(),null);
        AlertDialog dialog=track(builder.create());
        protect(dialog,AlertDialog.BUTTON_POSITIVE,()->finishChange(AutoLog.setRemote(owner,!allowed),false));
        if(pending)protect(dialog,AlertDialog.BUTTON_NEUTRAL,()->{
            dismissConfirmation();
            reviewPending();
        });
    }

    private String requestTitle(){
        return t("개발자 진단 요청","Developer diagnostic request","開発者の診断リクエスト","开发者诊断请求","開發者診斷請求",
            "Yêu cầu chẩn đoán của nhà phát triển","Запрос диагностики от разработчика");
    }

    private void reviewPending(){
        if(!canShowConfirmation()||!AutoLog.enabled(owner))return;
        String group=AutoLog.group(owner);
        AutoLogDetail.Snapshot detail=AutoLogDetail.snapshot(owner,group);
        if(detailOpen(detail)){
            showDetail(group,detail);
            return;
        }
        AutoLogPlan plan=AutoLog.pendingPlan(owner);
        if(plan==null)return;
        int allowed=AutoLog.allowed(owner);
        boolean expands=(plan.groups&~allowed)!=0;
        String once=expands?t("만료까지 이번 계획만 허용","Allow this plan until expiry","期限までこのプランのみ許可",
            "仅允许此计划至到期","僅允許此計畫至到期","Chỉ cho phép kế hoạch này đến khi hết hạn",
            "Разрешить этот план до истечения срока"):
            t("이번만 허용","Allow once","今回のみ許可","仅允许这次","只允許這次","Chỉ cho phép lần này","Разрешить один раз");
        AlertDialog.Builder builder=OtaSurface.dialog(owner).setTitle(requestTitle()).setView(messageSheet(requestDetails(plan,allowed)))
            .setNegativeButton(t("거절","Decline","拒否","拒绝","拒絕","Từ chối","Отклонить"),null)
            .setPositiveButton(once,null);
        if(!expands)builder.setNeutralButton(t("향후도 허용","Allow future requests too","今後も許可","也允许今后的请求","也允許未來的請求",
            "Cho phép cả các yêu cầu sau","Разрешить будущие запросы"),null);
        AlertDialog dialog=track(builder.create());
        protect(dialog,AlertDialog.BUTTON_NEGATIVE,()->finishChange(AutoLog.decide(owner,plan,0),false));
        protect(dialog,AlertDialog.BUTTON_POSITIVE,()->finishChange(AutoLog.decide(owner,plan,1),false));
        if(!expands)protect(dialog,AlertDialog.BUTTON_NEUTRAL,()->finishChange(
            (plan.groups&~AutoLog.allowed(owner))==0&&AutoLog.decide(owner,plan,2),false));
    }

    private static boolean detailOpen(AutoLogDetail.Snapshot detail){
        return detail!=null&&(detail.state.equals("pending")||detail.state.equals("approved")||
            detail.state.equals("review")||detail.state.equals("ready"));
    }

    private String detailTitle(){
        return t("개발자 확장 진단","Extended developer diagnostics","開発者の拡張診断","开发者扩展诊断","開發者擴充診斷",
            "Chẩn đoán mở rộng của nhà phát triển","Расширенная диагностика разработчика");
    }

    private String detailState(String state){
        switch(state){
            case "pending": return t("별도 동의 대기","Awaiting separate consent","個別の同意待ち","等待单独同意","等待個別同意",
                "Đang chờ đồng ý riêng","Ожидается отдельное согласие");
            case "approved": return t("수집 중","Collecting","収集中","正在收集","正在收集","Đang thu thập","Идёт сбор");
            case "review": return t("전송 전 검토 대기","Awaiting review before sending","送信前の確認待ち","等待发送前审核","等待傳送前檢閱",
                "Đang chờ xem trước khi gửi","Ожидается проверка перед отправкой");
            case "ready": return t("전송 대기","Awaiting upload","送信待ち","等待发送","等待傳送","Đang chờ gửi","Ожидается отправка");
            case "sent": return t("전송 완료","Sent","送信済み","已发送","已傳送","Đã gửi","Отправлено");
            case "denied": return t("거절됨","Declined","拒否済み","已拒绝","已拒絕","Đã từ chối","Отклонено");
            case "cancelled": return t("취소됨","Cancelled","キャンセル済み","已取消","已取消","Đã huỷ","Отменено");
            default: return t("만료됨","Expired","期限切れ","已过期","已過期","Đã hết hạn","Срок истёк");
        }
    }

    private void showDetail(String group,AutoLogDetail.Snapshot detail){
        AutoLogDetailPlan plan=detail.plan;
        String state=detail.state;
        boolean pending=state.equals("pending"), review=state.equals("review");
        String decline=t("거절","Decline","拒否","拒绝","拒絕","Từ chối","Отклонить");
        String discard=t("취소하고 삭제","Cancel and discard","キャンセルして破棄","取消并删除","取消並刪除","Huỷ và xoá","Отменить и удалить");
        String collect=t("수집 후 검토","Collect and review","収集して確認","收集后审核","收集後檢閱","Thu thập rồi xem lại","Собрать и проверить");
        String once=t("한 번 수집·전송 허용","Approve one collection and upload","今回のみ収集と送信を許可",
            "仅批准本次收集并发送","僅核准此次收集並傳送","Chấp thuận thu thập và gửi một lần","Разрешить один сбор и отправку");
        String send=t("검토한 내용 전송","Send reviewed data","確認したデータを送信","发送已审核数据","傳送已檢閱資料",
            "Gửi dữ liệu đã xem","Отправить проверенные данные");
        String message=detailState(state)+"\n\n"+detailDescription(plan,group);
        if(review||state.equals("ready")){
            String preview=AutoLogDetail.sensorPlan(plan)?t("전송 미리보기 · 센서 토큰 숨김",
                "Upload preview · sensor tokens hidden","送信プレビュー・センサートークンは非表示",
                "发送预览 · 已隐藏传感器令牌","傳送預覽 · 已隱藏感測器權杖",
                "Xem trước dữ liệu gửi · Ẩn mã cảm biến","Предпросмотр отправки · токены датчиков скрыты"):
                t("전송 데이터 전체","Full upload preview","送信データの全内容","完整发送预览","完整傳送預覽",
                    "Xem toàn bộ dữ liệu sẽ gửi","Полное содержимое отправки");
            String empty=t("전송할 항목이 없습니다.","No rows to send.","送信できる行はありません。","没有可发送的记录。",
                "沒有可傳送的資料列。","Không có dòng dữ liệu để gửi.","Нет строк для отправки.");
            message+="\n\n"+preview+"\n"+(detail.rows.isEmpty()?empty:String.join("\n",detail.rows));
        }
        AlertDialog.Builder builder=OtaSurface.dialog(owner).setTitle(detailTitle()).setView(messageSheet(message))
            .setNegativeButton(pending?decline:discard,null);
        if(pending)builder.setPositiveButton(collect,null).setNeutralButton(once,null);
        else if(review&&!detail.rows.isEmpty())builder.setPositiveButton(send,null);
        else builder.setPositiveButton(android.R.string.ok,null);
        AlertDialog dialog=track(builder.create());
        detailDialog=dialog;
        detailState=plan.id+"|"+state;
        protect(dialog,AlertDialog.BUTTON_NEGATIVE,()->finishDetail(AutoLogDetail.discard(owner,group,plan.id),false));
        if(pending){
            protect(dialog,AlertDialog.BUTTON_POSITIVE,()->finishDetail(AutoLogDetail.approve(owner,group,plan.id,true),true));
            protect(dialog,AlertDialog.BUTTON_NEUTRAL,()->finishDetail(AutoLogDetail.approve(owner,group,plan.id,false),true));
        }else if(review&&!detail.rows.isEmpty()){
            protect(dialog,AlertDialog.BUTTON_POSITIVE,()->finishDetail(AutoLogDetail.confirmSend(owner,group,plan.id),true));
        }
    }

    private void finishDetail(boolean saved,boolean reopen){
        finishChange(saved,false);
        if(saved)AutoLogService.wakeDetail(owner);
        if(saved&&reopen)main.post(this::reviewPending);
    }

    private String detailDescription(AutoLogDetailPlan plan,String group){
        String to=t("전송 대상","Recipient","送信先","接收方","接收方","Nơi nhận","Получатель");
        String recipient=t("프로젝트 Discord의 기기별 비공개 진단 채널","The project’s private Discord diagnostics channel for this device",
            "プロジェクト Discord の端末別非公開診断チャンネル","项目 Discord 中该设备的私密诊断频道",
            "專案 Discord 的裝置專屬私人診斷頻道","Kênh chẩn đoán Discord riêng của dự án dành cho thiết bị này",
            "Закрытый диагностический канал этого устройства в Discord проекта");
        String purpose=t("진단 목적 및 범위","Diagnostic purpose and scope","診断の目的と範囲","诊断目的和范围","診斷目的與範圍",
            "Mục đích và phạm vi chẩn đoán","Цель и охват диагностики");
        String duration=t("동의 후 최대 수집 시간","Maximum collection after approval","承認後の最長収集時間","批准后的最长收集时间",
            "核准後的最長收集時間","Thời gian thu thập tối đa sau khi đồng ý","Предельное время сбора после одобрения");
        String units=t("분","min","分","分钟","分鐘","phút","мин");
        String expiry=t("요청 만료","Request expiry","リクエストの有効期限","请求到期","請求到期","Hạn của yêu cầu","Срок действия запроса");
        String separate=t("이 요청에만 동의합니다. 자동 로그 전송을 끄면 기기에 남은 데이터가 삭제됩니다.",
            "Approval applies to this request only. Turning off automatic sharing deletes this device’s retained data.",
            "同意はこのリクエスト限りです。自動送信をオフにすると端末内のデータを削除します。",
            "同意仅适用于本次请求。关闭自动发送会删除设备上保留的数据。",
            "同意僅適用於本次請求。關閉自動傳送會刪除裝置上保留的資料。",
            "Sự đồng ý chỉ áp dụng cho yêu cầu này. Tắt tự động gửi sẽ xoá dữ liệu còn trên thiết bị.",
            "Одобрение действует только для этого запроса. Отключение автоотправки удаляет данные с устройства.");
        String privacy=t(
            "원시 로그 대신 허용 목록으로 걸러낸 진단 단어와 숫자만 사용합니다. 일부 줄은 누락될 수 있습니다. ‘수집 후 검토’로 전송할 모든 내용을 확인할 수 있습니다. ‘한 번 수집·전송 허용’은 추가 확인 없이 이 요청의 데이터를 보냅니다. 전송 전에는 취소할 수 있습니다.",
            "Only allowlisted diagnostic words and numbers are used in place of raw logs. Filtering can omit lines. Collect and review shows all rows before sending. Approving one collection and upload sends this request’s data without a second confirmation. You can cancel before transmission.",
            "生ログの代わりに、許可リストの診断用語と数値のみを使います。フィルターで一部の行は省かれます。「収集して確認」では送信する全行を確認できます。「今回のみ収集と送信を許可」では再確認せず今回のデータを送信します。送信前にキャンセルできます。",
            "只使用允许列表中的诊断词和数值，原始日志不会发送。过滤可能省略部分行。“收集后审核”会显示全部待发送记录。“仅批准本次收集并发送”无需二次确认即可发送。发送前可取消。",
            "只使用允許清單中的診斷詞與數值，原始記錄不會傳送。篩選可能略過部分資料列。「收集後檢閱」會顯示所有待傳資料。「僅核准此次收集並傳送」會直接傳送此次資料。傳送前可取消。",
            "Chỉ dùng từ chẩn đoán và số nằm trong danh sách cho phép thay cho nhật ký thô. Bộ lọc có thể bỏ qua một số dòng. Thu thập rồi xem lại cho thấy toàn bộ dữ liệu sẽ gửi. Chấp thuận thu thập và gửi một lần sẽ gửi dữ liệu của yêu cầu này mà không hỏi lại. Bạn có thể huỷ trước khi gửi.",
            "Вместо сырых журналов используются только разрешённые диагностические слова и числа. Фильтр может пропустить часть строк. При выборе «Собрать и проверить» до отправки видны все строки. Разрешение на один сбор и отправку отправит данные запроса без повторного подтверждения. До передачи её можно отменить.");
        return to+"\n"+recipient+"\n"+AutoLogData.channel(group)+"\n\n"+purpose+"\n"+detailPurpose(plan)+"\n\n"+
            duration+" · "+NumberFormat.getIntegerInstance(locale(owner)).format(plan.minutes)+" "+units+"\n"+
            expiry+" · "+time(plan.expires*1000L)+"\n\n"+separate+"\n\n"+privacy;
    }

    private String detailPurpose(AutoLogDetailPlan plan){
        String sensorAreas="\n/sys/class/thermal/…\n/sys/devices/system/cpu/…\n/sys/class/power_supply/…";
        String batteryAreas="\n/sys/class/power_supply/battery/temp\n/sys/class/power_supply/battery/current_now";
        switch(plan.kind){
            case "scan": return sensorScanPurpose(plan.arg);
            case "meter": return sensorMeterPurpose(plan.rule);
            case "sensor": return t("지정된 센서의 숫자 값 확인","Read numeric values from the requested sensor",
                "指定したセンサーの数値を確認","读取指定传感器的数值","讀取指定感測器的數值",
                "Đọc số đo từ cảm biến được yêu cầu","Прочитать числа с указанного датчика")+"\n"+plan.arg;
            case "discover": return t("사용 가능한 센서 경로 확인","Check which supported sensor paths are available",
                "利用可能なセンサーパスを確認","检查可用的受支持传感器路径","檢查可用的支援感測器路徑",
                "Kiểm tra các đường dẫn cảm biến được hỗ trợ có sẵn","Проверить доступные пути поддерживаемых датчиков")+sensorAreas;
            case "boot": return t("이전 부팅 오류 단서 확인","Check filtered evidence from the previous boot",
                "前回起動のエラーの手掛かりを確認","检查上次启动的筛选后线索","檢查上次開機的篩選後線索",
                "Kiểm tra dấu hiệu đã lọc từ lần khởi động trước","Проверить отфильтрованные признаки прошлой загрузки")+"\n/sys/fs/pstore/…";
            case "bundle": return t("센서 및 부팅·시스템 진단을 함께 확인","Review sensors and filtered boot and system diagnostics",
                "センサーとフィルター済みの起動・システム診断をまとめて確認","一并检查传感器和筛选后的启动及系统诊断",
                "一併檢查感測器和篩選後的開機及系統診斷","Kiểm tra cảm biến cùng dữ liệu khởi động và hệ thống đã lọc",
                "Проверить датчики и отфильтрованную диагностику загрузки и системы")+sensorAreas+batteryAreas+"\n/sys/fs/pstore/…";
            case "trigger": return t("감지된 오류 전후의 제한된 표본 확인","Review a limited sample before and after a detected error",
                "検出したエラーの前後の限定サンプルを確認","查看检测到的错误前后的有限样本","檢視偵測到的錯誤前後有限樣本",
                "Xem mẫu giới hạn trước và sau lỗi phát hiện được","Проверить ограниченную выборку до и после обнаруженной ошибки")
                +"\n"+detailTopic(plan.arg)+batteryAreas;
            default: return t("선택한 기능의 오류 단서 확인","Check filtered error indicators for the requested feature",
                "指定した機能のエラーの手掛かりを確認","检查指定功能筛选后的错误指标","檢查指定功能篩選後的錯誤指標",
                "Kiểm tra dấu hiệu lỗi đã lọc của tính năng được yêu cầu","Проверить отфильтрованные признаки ошибок выбранной функции")
                +"\n"+detailTopic(plan.arg);
        }
    }

    private String sensorScanPurpose(String scope){
        String description=t("선택한 범위에서 숫자를 읽을 수 있는지 기기에서 한 번 확인합니다. 측정값은 전송하지 않습니다. 경로와 추정 단위 목록을 최대 120개 전송합니다.",
            "Check locally once for readable numeric sensors in this scope. Send up to 120 paths with estimated units. No readings are sent.",
            "選択範囲で数値を読み取れるか端末で一度確認します。測定値は送信せず、パスと推定単位を最大120件送信します。",
            "在设备上检查一次所选范围内的数值是否可读。最多发送 120 条路径及其推测单位，不发送读数。",
            "在裝置上檢查一次所選範圍內的數值是否可讀。最多傳送 120 條路徑及其推估單位，不傳送讀數。",
            "Kiểm tra một lần trên thiết bị xem có đọc được số trong phạm vi đã chọn không. Gửi tối đa 120 đường dẫn và đơn vị ước tính, không gửi số đo.",
            "Устройство один раз проверит чтение чисел в выбранной области. Будут отправлены до 120 путей с предполагаемыми единицами без показаний.");
        String path;
        switch(scope){
            case "hwmon": path="/sys/class/hwmon/…"; break;
            case "thermal": path="/sys/class/thermal/…"; break;
            case "power": path="/sys/class/power_supply/…"; break;
            case "cpu": path="/sys/devices/system/cpu/…"; break;
            case "devfreq": path="/sys/class/devfreq/…"; break;
            default: path="/sys/class/hwmon/…\n/sys/class/thermal/…\n/sys/class/power_supply/…\n"+
                "/sys/devices/system/cpu/…\n/sys/class/devfreq/…";
        }
        return description+"\n"+path;
    }

    private String sensorMeterPurpose(AutoLogSensorRule rule){
        String description=t("지정된 센서의 숫자 값을 계측합니다. 최근 표본을 최대 128개까지 보관합니다.",
            "Measure numeric readings from this sensor. Only the latest 128 samples are retained at most.",
            "指定したセンサーの数値を測定します。保持するのは最新の最大128件です。",
            "测量指定传感器的数值，最多保留最近的 128 个样本。",
            "量測指定感測器的數值，最多保留最近的 128 筆樣本。",
            "Đo giá trị số từ cảm biến này. Chỉ lưu tối đa 128 mẫu mới nhất.",
            "Снимаются числовые показания указанного датчика. Сохраняется не более 128 последних замеров.");
        String path=t("센서 경로","Sensor path","センサーパス","传感器路径","感測器路徑","Đường dẫn cảm biến","Путь датчика");
        String unit=t("원시 단위 → 표시 단위","Raw unit → display unit","元の単位 → 表示単位","原始单位 → 显示单位",
            "原始單位 → 顯示單位","Đơn vị gốc → đơn vị hiển thị","Исходная единица → единица отображения");
        String scale=t("원시값에 곱할 배율","Multiplier applied to raw readings","元の値に掛ける倍率","应用于原始读数的倍率",
            "套用至原始讀數的倍率","Hệ số nhân cho số đo gốc","Множитель исходных показаний");
        String interval=t("요청한 계측 간격","Requested sample interval","要求された計測間隔","请求的采样间隔",
            "請求的取樣間隔","Khoảng lấy mẫu được yêu cầu","Запрошенный интервал измерений");
        String comparator=t("배율 적용 후 비교","Comparison after applying the multiplier","倍率を適用した値の比較",
            "应用倍率后比较","套用倍率後比較","So sánh sau khi nhân hệ số","Сравнение после применения множителя");
        String op;
        switch(rule.op){
            case "gt": op=">"; break;
            case "ge": op="≥"; break;
            case "lt": op="<"; break;
            case "le": op="≤"; break;
            case "eq": op="="; break;
            default: op="";
        }
        String comparison=op.isEmpty()?t("비교 없음","No comparison","比較なし","不比较","不比較","Không so sánh","Без сравнения"):
            op+" "+rule.threshold+" "+rule.unit;
        return description+"\n\n"+path+"\n"+rule.path+"\n"+unit+" · "+AutoLogSensorRule.unit(rule.path)+" → "+rule.unit+
            "\n"+scale+" · ×"+rule.scale+"\n"+interval+" · "+seconds(rule.seconds)+"\n"+comparator+" · "+comparison;
    }

    private String detailTopic(String topic){
        switch(topic){
            case "pen": return t("펜·펌웨어","Pen and firmware","ペンとファームウェア","手写笔和固件","觸控筆與韌體","Bút và phần sụn","Перо и прошивка");
            case "touch": return t("터치","Touch","タッチ","触控","觸控","Cảm ứng","Сенсорный ввод");
            case "wifi": return "Wi-Fi";
            case "charge": return t("충전","Charging","充電","充电","充電","Sạc","Зарядка");
            case "gpu": return "GPU";
            case "system": return t("시스템","System","システム","系统","系統","Hệ thống","Система");
            default: return t("허용된 진단 항목 전체","All allowlisted diagnostic topics","許可リストの全診断項目","允许列表中的所有诊断主题",
                "允許清單中的所有診斷項目","Tất cả chủ đề chẩn đoán được phép","Все разрешённые темы диагностики");
        }
    }

    private String requestDetails(AutoLogPlan plan,int allowed){
        String groups=t("요청한 수집 항목","Requested categories","要求された収集項目","请求的收集类别","請求的收集類別",
            "Nhóm dữ liệu được yêu cầu","Запрошенные категории");
        String mode=t("진단 모드","Diagnostic mode","診断モード","诊断模式","診斷模式","Chế độ chẩn đoán","Режим диагностики");
        String expiry=t("요청 만료","Request expiry","リクエストの有効期限","请求到期时间","請求到期時間",
            "Hạn của yêu cầu","Срок действия запроса");
        String events=t("사건 이전 / 이후 표본","Samples before / after an event","事象の前／後のサンプル","事件之前／之后的样本","事件之前／之後的樣本",
            "Mẫu trước / sau sự cố","Замеры до / после события");
        String blocked=t("현재 동의에서는 사건 전후 표본과 자동 집중 측정을 사용할 수 없습니다.",
            "Your current consent excludes event samples and automatic focused sampling.",
            "現在の同意では事象前後のサンプルと自動集中計測は使えません。","当前同意范围不包含事件前后采样和自动集中测量。",
            "目前的同意範圍不包含事件前後取樣和自動集中量測。","Sự đồng ý hiện tại không bao gồm mẫu quanh sự cố hoặc lấy mẫu tập trung tự động.",
            "Текущее согласие не разрешает замеры вокруг событий и автоматический интенсивный сбор.");
        int additional=plan.groups&~allowed;
        String consent=additional==0?"":"\n\n"+baseGroupsLabel()+"\n"+groupList(allowed)+temporaryGroups(additional)+
            "\n\n"+expansionNotice();
        return groups+"\n"+groupList(plan.groups)+consent+"\n\n"+mode+" · "+modeLabel(plan.mode)+"\n"+periods(plan)+"\n"+
            expiry+" · "+time(plan.expires*1000L)+"\n"+events+" · "+seconds(plan.pre)+" / "+seconds(plan.post)+"\n"+
            slots(plan)+
            (AutoLog.events(owner)?"":"\n\n"+blocked);
    }

    private String baseGroupsLabel(){
        return t("기본 동의의 수집 항목","Categories in your base consent","基本同意の収集項目","基本同意的收集类别","基本同意的收集類別",
            "Nhóm dữ liệu trong sự đồng ý ban đầu","Категории в основном согласии");
    }

    private String temporaryGroups(int additional){
        if(additional==0)return "";
        String title=t("이 계획에서만 추가로 수집하는 항목","Additional categories for this plan only",
            "このプランだけで追加収集する項目","仅在此计划中额外收集的类别","僅在此計畫中額外收集的類別",
            "Nhóm dữ liệu bổ sung chỉ cho kế hoạch này","Дополнительные категории только для этого плана");
        return "\n"+title+"\n"+groupList(additional);
    }

    private String expansionNotice(){
        return t("개발자가 기본 범위를 넘어 수집을 요청하면 사전 허용 여부와 관계없이 별도 동의가 필요합니다. 추가 항목은 승인한 계획이 만료될 때까지만 수집합니다. 기본 동의는 유지됩니다.",
            "Developer requests outside your base consent always need separate approval. Extra categories are collected only until that plan expires. Your base consent stays in effect.",
            "開発者が基本同意の範囲外の収集を求める場合は、事前許可にかかわらず個別の承認が必要です。追加項目はそのプランの期限まで収集します。基本同意は維持されます。",
            "开发者请求收集超出基本同意范围的类别时，无论是否预先许可，始终需要单独批准。额外类别只收集到此计划到期。基本同意保持有效。",
            "開發者請求收集超出基本同意範圍的類別時，不論是否預先許可，一律需要個別核准。額外類別只會收集到該計畫到期。基本同意持續有效。",
            "Yêu cầu của nhà phát triển vượt phạm vi đồng ý ban đầu luôn cần phê duyệt riêng. Nhóm bổ sung chỉ được thu thập đến khi kế hoạch hết hạn. Sự đồng ý ban đầu vẫn có hiệu lực.",
            "Запрос разработчика за пределами основного согласия всегда требует отдельного одобрения. Дополнительные категории собираются только до истечения срока этого плана. Основное согласие сохраняется.");
    }

    private String slots(AutoLogPlan plan){
        String title=t("확장 계측 슬롯","Additional measurement slots","追加計測スロット","扩展测量槽位","擴充量測欄位",
            "Vị trí đo bổ sung","Дополнительные слоты измерений");
        StringBuilder sources=new StringBuilder();
        int count=0;
        for(int i=0;i<plan.sources.length;i++){
            String source=plan.sources[i];
            if(source==null||source.isEmpty())continue;
            count++;
            sources.append("\nx").append(i).append(" · ").append(source);
            if("kernel:pen_firmware".equals(source))sources.append("\n").append(t(
                "펜 펌웨어 오류 건수만 집계합니다. 원문 로그나 펜 좌표는 수집하지 않습니다.",
                "Counts pen firmware errors only. Raw logs and pen coordinates are excluded.",
                "ペンのファームウェアエラー件数のみを集計します。生ログとペンの座標は収集しません。",
                "仅统计手写笔固件错误次数。不会收集原始日志或手写笔坐标。",
                "只統計觸控筆韌體錯誤次數。不會收集原始記錄或觸控筆座標。",
                "Chỉ đếm lỗi phần sụn bút. Không thu thập nhật ký thô hoặc tọa độ bút.",
                "Учитывается только число ошибок прошивки пера. Сырые журналы и координаты пера не собираются."));
        }
        return title+" · "+NumberFormat.getIntegerInstance(locale(owner)).format(count)+sources;
    }

    private String periods(AutoLogPlan plan){
        String sample=t("계측 간격","Sampling interval","計測間隔","采样间隔","取樣間隔","Khoảng lấy mẫu","Интервал измерений");
        String upload=t("전송 간격","Upload interval","送信間隔","发送间隔","傳送間隔","Khoảng gửi","Интервал отправки");
        String automatic=t("자동","Automatic","自動","自动","自動","Tự động","Автоматически");
        return sample+" · "+(plan.interval==0?automatic:seconds(plan.interval))+"\n"+upload+" · "+seconds(plan.upload);
    }

    private String seconds(int count){
        return NumberFormat.getIntegerInstance(locale(owner)).format(count)+" "+t("초","sec","秒","秒","秒","giây","с");
    }

    private String modeLabel(String mode){
        switch(mode){
            case "focus": return t("집중 측정","Focused sampling","集中計測","集中采样","集中取樣","Lấy mẫu tập trung","Интенсивный сбор");
            case "once": return t("한 번 측정","One-time measurement","1回計測","单次测量","單次量測","Đo một lần","Разовое измерение");
            case "expand": return t("이 계획의 수집 범위 확장","Expand this plan’s categories","このプランの収集範囲を拡張",
                "扩大此计划的收集类别","擴大此計畫的收集類別","Mở rộng nhóm dữ liệu của kế hoạch này","Расширить категории этого плана");
            case "reset": return t("기본값으로 복귀","Restore defaults","既定値へ戻す","恢复默认设置","恢復預設值","Khôi phục mặc định","Сброс к настройкам по умолчанию");
            case "stop": return t("측정 중지","Stop measurements","計測を停止","停止测量","停止量測","Dừng đo","Остановить измерения");
            default: return t("설정 조정","Adjust settings","設定を調整","调整设置","調整設定","Điều chỉnh cài đặt","Настроить параметры");
        }
    }

    private boolean active(){
        return !owner.isFinishing()&&!owner.isDestroyed();
    }

    private String enableLabel(){
        return t("자동 로그 켜기","Turn on automatic sharing","自動送信をオンにする","开启自动发送","開啟自動傳送",
            "Bật tự động gửi","Включить автоотправку");
    }

    private String disableLabel(){
        return t("자동 로그 끄기","Turn off automatic sharing","自動送信をオフにする","关闭自动发送","關閉自動傳送",
            "Tắt tự động gửi","Выключить автоотправку");
    }

    private String disclosure(){
        String reason=t(
            "업데이트와 커널 문제를 진단하기 위해 선택한 항목의 계측값과 버전 정보를 수집합니다. 항목에는 충전 전력·협상·제한, 배터리와 기기 온도, 화면 상태, CPU·GPU 클록과 부하, ROM·커널·충전 오류 건수가 포함됩니다. 원시 로그, 앱 이름, 계정, 기기 번호, 위치, 메시지 등 직접 식별 정보는 보내지 않습니다.",
            "To diagnose update and kernel problems, this feature collects version information and readings from the categories you select. These can include charging power, negotiation and limits, battery and device temperatures, screen state, CPU/GPU clocks and load, and ROM, kernel and charging error counts. It does not send raw logs, app names, accounts, device numbers, location, messages, or other direct identifiers.",
            "更新やカーネルの問題を診断するため、バージョン情報と、選択した項目の計測値を収集します。対象は充電電力・交渉・制限、電池と本体の温度、画面状態、CPU/GPU周波数と負荷、ROM・カーネル・充電のエラー件数です。生ログ、アプリ名、アカウント、端末番号、位置情報、メッセージなどの直接識別情報は送信しません。",
            "为诊断更新和内核问题，会收集版本信息和所选类别的测量数据。项目可包括充电功率、协商和限制、电池及设备温度、屏幕状态、CPU/GPU 频率和负载，以及 ROM、内核及充电错误次数。不会发送原始日志、应用名称、账号、设备编号、位置、消息等直接标识信息。",
            "為診斷更新與核心問題，會收集版本資訊和所選類別的量測資料。項目可包含充電功率、協商和限制、電池及裝置溫度、螢幕狀態、CPU/GPU 頻率與負載，以及 ROM、核心及充電錯誤次數。不會傳送原始記錄、應用程式名稱、帳號、裝置編號、位置、訊息等直接識別資訊。",
            "Để chẩn đoán lỗi cập nhật và lỗi nhân, tính năng thu thập thông tin phiên bản và số đo trong nhóm bạn chọn. Mục đo có thể gồm công suất, thương lượng và giới hạn sạc, nhiệt độ pin và thiết bị, trạng thái màn hình, xung nhịp và tải CPU/GPU, cùng số lỗi ROM, nhân và sạc. Tính năng không gửi nhật ký thô, tên ứng dụng, tài khoản, số thiết bị, vị trí, tin nhắn hoặc thông tin nhận dạng trực tiếp khác.",
            "Для диагностики проблем с обновлением и ядром собираются сведения о версиях и замеры в выбранных категориях. Это могут быть мощность, протокол и ограничения зарядки, температура аккумулятора и устройства, состояние экрана, частота и нагрузка CPU/GPU, количество ошибок ROM, ядра и зарядки. Не отправляются сырые журналы, названия приложений, аккаунты, номера устройств, местоположение, сообщения и другие прямые идентификаторы.");
        reason+=t(" APEX는 마운트 대기 초과, 재시도와 복구, 실패, 재부팅 및 종료 요청 횟수와 오류 코드만 전송합니다.",
            " APEX reports include only timeout, retry, recovery, failure, restart and shutdown request counts and error codes.",
            " APEX はタイムアウト、再試行、復旧、失敗、再起動・終了要求の回数とエラーコードのみ送信します。",
            " APEX 仅发送超时、重试、恢复、失败、重启和关机请求次数及错误码。",
            " APEX 僅傳送逾時、重試、復原、失敗、重新啟動和關機要求次數及錯誤碼。",
            " APEX chỉ gửi mã lỗi và số lần hết hạn, thử lại, phục hồi, thất bại, yêu cầu khởi động lại và tắt máy.",
            " Для APEX отправляются только коды ошибок и число тайм-аутов, повторов, восстановлений, сбоев, запросов перезапуска и выключения.");
        String plan=t(
            "서명된 진단 계획은 기기에서 센서와 오류 항목의 지원 여부를 자동으로 확인합니다. 지원 여부와 관측 가능한 숫자 계측값·오류 키워드별 건수를 보내며, 사건 전후 표본을 포함할 수 있습니다. 원격으로 임의 명령을 실행하거나 임의 경로를 읽을 수 없습니다. 기기별 계획이 우선하며 만료하면 공통 또는 기본 계획을 적용합니다. 집중 측정은 최대 24시간 뒤 기본 측정으로 돌아갑니다.",
            "Signed diagnostic plans detect which sensors and error counters the device supports. Reports include support status and available readings or error keyword counts, which may cover the time before and after an event. Plans cannot remotely run arbitrary commands or read arbitrary paths. A device-specific plan takes priority, then falls back to the shared or default plan when it expires. Focused sampling returns to normal within 24 hours.",
            "署名済みの診断プランは、端末で使えるセンサーとエラー項目を自動検出します。対応状況と取得できる数値・エラーキーワード別の件数を送信します。事象前後のサンプルを含める場合があります。任意のコマンドの遠隔実行や任意のパスの読み取りはできません。端末別プランが優先され、失効すると共通または既定のプランに戻ります。集中計測は最長24時間で通常の計測に戻ります。",
            "已签名的诊断计划会自动检测设备支持哪些传感器和错误项目。报告会发送支持状态、可观测的数值和按错误关键字统计的次数，可包含事件前后的样本。计划无法远程执行任意命令或读取任意路径。设备专属计划优先，到期后改用通用或默认计划。集中采样会在 24 小时内恢复正常。",
            "已簽署的診斷計畫會自動偵測裝置支援哪些感測器與錯誤項目。報告會傳送支援狀態、可觀測數值和依錯誤關鍵字統計的次數，可包含事件前後的樣本。計畫無法遠端執行任意命令或讀取任意路徑。裝置專屬計畫優先，到期後會改用共用或預設計畫。集中取樣會在 24 小時內恢復正常。",
            "Kế hoạch chẩn đoán có chữ ký tự phát hiện cảm biến và mục lỗi được thiết bị hỗ trợ. Báo cáo gửi trạng thái hỗ trợ, số đo và số lỗi theo từ khóa có thể quan sát, kể cả mẫu trước và sau sự cố. Kế hoạch không thể chạy lệnh hoặc đọc đường dẫn tùy ý từ xa. Kế hoạch riêng cho thiết bị được ưu tiên. Khi hết hạn, kế hoạch chung hoặc mặc định sẽ được áp dụng. Lấy mẫu tập trung trở về bình thường trong vòng 24 giờ.",
            "Подписанные планы диагностики определяют, какие датчики и счётчики ошибок поддерживает устройство. В отчёт попадают сведения о поддержке, доступные замеры и счётчики ошибок по ключевым словам, в том числе до и после события. План не может удалённо запускать произвольные команды или читать произвольные пути. План устройства имеет приоритет, а после его истечения применяется общий или стандартный план. Обычная частота измерений восстанавливается в течение 24 часов.");
        String options=t(
            "이전 자동 로그 동의는 이전되지 않습니다. 수집 항목을 선택하고 사건 전후 표본 및 개발자 원격 진단 사전 허용은 각각 선택할 수 있습니다. 사전 허용이 없으면 개발자 요청마다 승인이 필요합니다. 사건 표본을 허용하지 않으면 개발자 요청을 승인해도 전후 표본과 자동 집중 측정을 사용하지 않습니다. 계측 간격은 5초, 전송 간격은 5분보다 짧아지지 않습니다. 발열 보호가 작동하면 측정을 제한합니다.",
            "Previous consent does not carry over. Choose data categories, with separate options for event samples and developer pre-approval. Without pre-approval, each developer request needs your approval. If event samples are off, event samples and automatic focused sampling remain off even for approved requests. Sampling is at least 5 seconds apart and uploads at least 5 minutes apart. Thermal protection limits sampling.",
            "以前の同意は引き継がれません。収集項目を選び、事象サンプルと開発者への事前許可は個別に設定できます。事前許可がなければリクエストごとに承認が必要です。事象サンプルを許可しない場合、承認したリクエストでも事象サンプルと自動集中計測は使えません。計測間隔は5秒以上、送信間隔は5分以上です。温度保護により計測を制限します。",
            "此前的同意不会沿用。请选择收集类别，并分别选择是否允许事件采样和预先允许开发者诊断。没有预先许可时，每项开发者请求都需要批准。如果关闭事件采样，即使批准开发者请求，仍不会采集事件前后样本或启用自动集中测量。采样至少间隔 5 秒，发送至少间隔 5 分钟。过热保护会限制测量。",
            "先前的同意不會沿用。請選取收集類別，並分別選擇是否允許事件取樣和預先允許開發者診斷。沒有預先許可時，每項開發者請求都需要核准。若關閉事件取樣，即使核准開發者請求，也不會收集事件前後樣本或啟用自動集中量測。取樣至少間隔 5 秒，傳送至少間隔 5 分鐘。過熱保護會限制量測。",
            "Sự đồng ý trước đây không được giữ lại. Chọn nhóm dữ liệu và tùy chọn riêng cho lấy mẫu sự cố và cho phép trước nhà phát triển. Nếu chưa cho phép trước, mỗi yêu cầu của nhà phát triển cần được phê duyệt. Khi tắt mẫu sự cố, yêu cầu đã duyệt vẫn không bật lấy mẫu quanh sự cố hoặc lấy mẫu tập trung tự động. Mỗi lần lấy mẫu cách ít nhất 5 giây, mỗi lần gửi cách ít nhất 5 phút. Bảo vệ quá nhiệt sẽ giới hạn đo.",
            "Прежнее согласие не переносится. Выберите категории данных. Замеры вокруг событий и предварительное разрешение разработчику настраиваются отдельно. Без предварительного разрешения каждый запрос разработчика требует одобрения. Если замеры вокруг событий выключены, они и автоматический интенсивный сбор останутся выключенными даже для одобренных запросов. Интервал измерений не менее 5 секунд, интервал отправки не менее 5 минут. Защита от перегрева ограничивает измерения.");
        String delivery=t(
            "프로젝트 Discord 비공개 카테고리의 기기별 채널로 기본 1시간 간격으로 전송합니다. 켤 때마다 새 무작위 그룹 코드와 채널을 만듭니다. 켜져 있는 동안 알림으로 상태를 표시합니다.",
            "Reports go to a device-specific channel in the project’s private Discord category, once an hour by default. Each time you turn sharing on, a new random group code and channel are created. A notification shows that sharing is on.",
            "既定では1時間ごとに、プロジェクトの Discord 非公開カテゴリにある端末別チャンネルへ送信します。有効にするたびに新しいランダムなグループコードとチャンネルを作成します。有効な間は通知で状態を表示します。",
            "默认每小时发送到项目 Discord 私密类别中该设备的专属频道。每次开启都会创建新的随机分组代码和频道。开启期间会显示通知。",
            "預設每小時傳送至專案 Discord 私人分類中的裝置專屬頻道。每次開啟都會建立新的隨機群組代碼和頻道。開啟期間會顯示通知。",
            "Theo mặc định, báo cáo được gửi mỗi giờ tới kênh của thiết bị trong danh mục Discord riêng tư của dự án. Mỗi lần bật sẽ tạo mã nhóm ngẫu nhiên mới và kênh mới. Thông báo sẽ hiển thị khi tính năng đang bật.",
            "По умолчанию отчёты отправляются раз в час в отдельный канал устройства в закрытой категории проекта в Discord. При каждом включении создаются новый случайный код группы и канал. Пока отправка включена, отображается уведомление.");
        String storage=t(
            "전송 대기 데이터는 기기에 최대 24시간 보관합니다. 언제든 끌 수 있습니다. 끄면 이후 수집과 전송을 중지하고 대기 데이터를 삭제합니다. 이미 전송한 보고서는 Discord 채널에 남습니다.",
            "Pending reports stay on the device for up to 24 hours. You can turn sharing off at any time. Turning it off stops collection and delivery and deletes pending reports. Reports already sent stay in the Discord channel.",
            "送信待ちの報告は端末に最長24時間保存されます。いつでも無効にできます。無効にすると収集と送信が停止し、送信待ちの報告が削除されます。送信済みの報告は Discord チャンネルに残ります。",
            "待发送的报告在设备上最多保留 24 小时。您可以随时关闭。关闭后将停止收集和发送，并删除待发送报告。已发送的报告会保留在 Discord 频道中。",
            "待傳送的報告在裝置上最多保留 24 小時。你可以隨時關閉。關閉後將停止收集與傳送，並刪除待傳送的報告。已傳送的報告會留在 Discord 頻道。",
            "Báo cáo đang chờ được giữ trên thiết bị tối đa 24 giờ. Bạn có thể tắt bất cứ lúc nào. Khi tắt, việc thu thập và gửi báo cáo sẽ dừng, đồng thời các báo cáo đang chờ sẽ bị xoá. Báo cáo đã gửi vẫn còn trong kênh Discord.",
            "Отчёты в очереди хранятся на устройстве до 24 часов. Отправку можно отключить в любой момент. Это остановит сбор и отправку и удалит отчёты из очереди. Уже отправленные отчёты останутся в канале Discord.");
        String detail=t(
            "확장 진단은 위 자동 수집과 별개입니다. 오류 발췌, 센서 경로 및 오류 전후 표본은 요청마다 수집 범위를 확인하고 따로 승인해야 합니다. 개발자 사전 허용은 적용되지 않습니다.",
            "Extended diagnostics are separate. Filtered excerpts, sensor paths and event samples require approval for each request, even with pre-approval on.",
            "拡張診断は別です。ログ抜粋、センサーパス、エラー前後の標本は事前許可にかかわらず毎回承認が必要です。",
            "扩展诊断需单独授权。日志摘录、传感器路径和事件前后样本均须逐次确认，预先授权不适用。",
            "擴充診斷需獨立授權。記錄摘錄、感測器路徑及事件前後樣本均須逐次確認，預先授權不適用。",
            "Chẩn đoán mở rộng cần xác nhận riêng từng lần cho trích đoạn, đường dẫn cảm biến và mẫu sự kiện, kể cả khi đã cho phép trước.",
            "Для расширенной диагностики каждый запрос фрагментов журналов, путей датчиков и образцов до и после события требует отдельного согласия.");
        return detail+"\n\n"+reason+"\n\n"+plan+"\n\n"+options+"\n\n"+expansionNotice()+"\n\n"+delivery+"\n\n"+storage;
    }

    private String disableNotice(){
        return t("끄면 수집과 전송을 즉시 중지하고 대기 데이터를 삭제합니다. 이미 전송한 보고서는 Discord 채널에 남습니다.",
            "Turning sharing off immediately stops collection and delivery and deletes pending reports. Reports already sent stay in the Discord channel.",
            "無効にすると収集と送信が直ちに停止し、送信待ちの報告が削除されます。送信済みの報告は Discord チャンネルに残ります。",
            "关闭后将立即停止收集和发送，并删除待发送报告。已发送的报告会保留在 Discord 频道中。",
            "關閉後將立即停止收集與傳送，並刪除待傳送的報告。已傳送的報告會留在 Discord 頻道。",
            "Tắt tính năng sẽ dừng thu thập và gửi ngay lập tức, đồng thời xoá các báo cáo đang chờ. Báo cáo đã gửi vẫn còn trong kênh Discord.",
            "Отключение немедленно остановит сбор и отправку и удалит отчёты из очереди. Уже отправленные отчёты останутся в канале Discord.");
    }

    private String changeFailed(){
        return t("설정을 변경하지 못했습니다. 현재 상태를 확인한 뒤 다시 시도하세요.",
            "The setting could not be changed. Check the current status and try again.",
            "設定を変更できませんでした。現在の状態を確認して再試行してください。",
            "无法更改设置。请检查当前状态后重试。","無法變更設定。請檢查目前狀態後再試一次。",
            "Không thay đổi được cài đặt. Hãy kiểm tra trạng thái hiện tại và thử lại.",
            "Не удалось изменить настройку. Проверьте текущее состояние и повторите попытку.");
    }

    private String t(String ko,String en,String ja,String cn,String tw,String vi,String ru){
        return QaLocale.text(locale(owner),ko,en,ja,cn,tw,vi,ru);
    }
}
