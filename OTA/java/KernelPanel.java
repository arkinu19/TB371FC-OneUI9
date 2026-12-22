package com.idm.fotaagent.enabler.ui.userinit;
import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/** Presentation only. Download, approval and the installer remain in KernelMenu. */
final class KernelPanel {
    private final Activity a;
    final Dialog dlg;
    private final View close;
    private final TextView backButton;
    private final TextView headingView;
    private Runnable onNavigateBack;
    private final LinearLayout body,rows;
    private final boolean night;
    private final int ink,muted,base,card;
    private final Locale locale;
    private final IntConsumer pick;
    private int dp(int n){return Math.round(a.getResources().getDisplayMetrics().density*n);}
    private String t(String ko,String en,String ja,String cn,String tw,String vi,String ru){
        return QaLocale.text(locale,ko,en,ja,cn,tw,vi,ru);
    }
    private GradientDrawable bg(int c,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));
        if(!night && c==Color.WHITE && r>=20) g.setStroke(dp(1),0xffd6dfec);
        return g;
    }
    private LinearLayout box(boolean vertical){
        LinearLayout row=new LinearLayout(a);row.setOrientation(vertical?1:0);
        if(!vertical)row.setGravity(Gravity.CENTER_VERTICAL);return row;
    }
    private TextView text(String s,int sp,int c,boolean bold){
        TextView v=new TextView(a);v.setText(s);v.setTextColor(c);v.setTextSize(sp);
        v.setIncludeFontPadding(false);v.setLineSpacing(dp(2),1f);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        return v;
    }
    private LinearLayout.LayoutParams size(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private LinearLayout.LayoutParams expand(){return new LinearLayout.LayoutParams(0,-2,1);}
    private View graphic(int icon,int color){
        View v=new View(a){
            @Override protected void onDraw(Canvas canvas){
                float d=getWidth()/44f;
                canvas.scale(d,d);
                Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                if(icon<4){
                    p.setColor((color&0xffffff)|(night?0x33000000:0x19000000));
                    canvas.drawRoundRect(0,0,44,44,15,15,p);
                }
                p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.1f);
                switch(icon){
                    case 0:
                        canvas.drawArc(12,12,32,32,-55,285,false,p);
                        canvas.drawLine(15.6f,9,15.6f,14.5f,p);canvas.drawLine(15.6f,14.5f,10,14.5f,p);
                        canvas.drawLine(22,16,22,26,p);canvas.drawLine(18,22,22,26,p);canvas.drawLine(26,22,22,26,p);break;
                    case 1:
                        canvas.drawLine(12,17,32,17,p);canvas.drawLine(27,12,32,17,p);canvas.drawLine(27,22,32,17,p);
                        canvas.drawLine(32,27,12,27,p);canvas.drawLine(17,22,12,27,p);canvas.drawLine(17,32,12,27,p);break;
                    case 2:
                        canvas.drawRoundRect(12,12,32,32,5,5,p);
                        canvas.drawLine(22,17,22,27,p);canvas.drawLine(17,22,27,22,p);break;
                    case 4:
                        canvas.drawLine(15,15,29,29,p);canvas.drawLine(15,29,29,15,p);break;
                    case 5:
                        canvas.drawLine(16,9,29,22,p);canvas.drawLine(16,35,29,22,p);break;
                    default:
                        canvas.drawRoundRect(11,11,33,33,5,5,p);canvas.drawRoundRect(17,17,27,27,2,2,p);
                        for(int i=15;i<=29;i+=7){
                            canvas.drawLine(i,7,i,11,p);canvas.drawLine(i,33,i,37,p);
                            canvas.drawLine(7,i,11,i,p);canvas.drawLine(33,i,37,i,p);
                        }
                }
            }
        };
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;
    }
    private KernelPanel(Activity a,KernelIdentity current,String heading,String note,IntConsumer pick){
        this.a=a;this.pick=pick;
        Configuration config=a.getResources().getConfiguration();
        locale=config.getLocales().get(0);
        night=(config.uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        ink=OtaSurface.ink(night);muted=OtaSurface.muted(night);
        base=OtaSurface.page(night);card=OtaSurface.card(night);
        dlg=new Dialog(a,android.R.style.Theme_DeviceDefault_Dialog_NoActionBar){
            @Override public void onBackPressed(){
                if(onNavigateBack==null)super.onBackPressed();else onNavigateBack.run();
            }
        };
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCanceledOnTouchOutside(true);
        body=box(true);body.setPadding(dp(18),dp(14),dp(18),dp(18));
        LinearLayout top=box(false);top.setPadding(dp(7),0,0,dp(12));
        backButton=text("‹",32,ink,false);
        backButton.setGravity(Gravity.CENTER);
        OtaSurface.control(backButton,QaLocale.get(locale,"back"),night);
        backButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams backSize=size(dp(48),dp(48));backSize.setMarginEnd(dp(10));top.addView(backButton,backSize);
        headingView=text(heading,22,ink,true);OtaSurface.header(headingView,night);headingView.setIncludeFontPadding(true);top.addView(headingView,expand());
        close=graphic(4,muted);OtaSurface.control(close,t("닫기","Close","閉じる","关闭","關閉","Đóng","Закрыть"),night);
        close.setImportantForAccessibility(1);close.setFocusable(true);close.setOnClickListener(v->dlg.dismiss());
        top.addView(close,size(dp(48),dp(48)));body.addView(top);
        if(current!=null){
        LinearLayout hero=new LinearLayout(a){
            @Override protected void dispatchDraw(Canvas c){
                Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(0x23ffffff);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1));
                float edge=getWidth()-dp(10),cy=getHeight()*.5f;
                for(int i=0;i<5;i++)c.drawCircle(edge,cy,dp(27+13*i),p);
                super.dispatchDraw(c);
            }
        };
        hero.setGravity(Gravity.CENTER_VERTICAL);hero.setPadding(dp(19),dp(21),dp(16),dp(21));
        GradientDrawable band=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            current.optimized()?new int[]{0xff234397,0xff2860ba,0xff117983}:new int[]{0xff303f62,0xff435888,0xff426b91});
        band.setCornerRadius(dp(22));hero.setBackground(band);hero.setClipToOutline(true);
        LinearLayout info=box(true);
        info.addView(text(t("현재 커널","Current kernel","現在のカーネル","当前内核","目前核心","Nhân hiện tại","Текущее ядро"),13,0xffdcecff,true));
        boolean unknown=current.kind==KernelIdentity.Kind.UNKNOWN;
        String observed=unknown?KernelDisplayOnly.observed():"";
        String name=unknown?KernelDisplayOnly.unknownTitle(locale):KernelMenu.display(current.image);
        TextView label=text(name+KernelMenu.bootBase(current.image,locale),21,Color.WHITE,true);
        label.setTextDirection(View.TEXT_DIRECTION_LTR);label.setPadding(0,dp(6),0,0);info.addView(label);
        if(!observed.isEmpty()){
            TextView running=text(observed,15,0xffdcecff,false);
            running.setTextDirection(View.TEXT_DIRECTION_LTR);
            info.addView(running);
        }
        hero.addView(info,expand());
        if(config.screenWidthDp>=430&&config.fontScale<1.3f)hero.addView(graphic(6,0xffe3f6ff),size(dp(56),dp(56)));
        body.addView(hero,size(-1,-2));
        }

        if(!note.isEmpty()){
            TextView s=text(note,13,muted,false);s.setPadding(dp(9),dp(10),dp(9),0);body.addView(s);
        }
        rows=box(true);rows.setBackground(bg(card,21));rows.setClipToOutline(true);
        LinearLayout.LayoutParams rp=size(-1,-2);rp.topMargin=dp(14);body.addView(rows,rp);
        ScrollView scroll=new ScrollView(a);scroll.addView(body,new FrameLayout.LayoutParams(-1,-2));
        scroll.setAccessibilityPaneTitle(heading);scroll.setBackground(bg(base,29));scroll.setClipToOutline(true);
        dlg.setContentView(scroll);
        dlg.setOwnerActivity(a);
        View decor=a.getWindow().getDecorView();
        View.OnAttachStateChangeListener watcher=new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){if(dlg.isShowing())dlg.dismiss();}
        };
        dlg.setOnShowListener(d->decor.addOnAttachStateChangeListener(watcher));
        dlg.setOnDismissListener(d->{decor.removeOnAttachStateChangeListener(watcher);if(onClose!=null)onClose.run();});
    }
    private void item(int index,int icon,String title,String sub){
        item(index,icon,title,sub,null,null);
    }
    private void navigation(Runnable returnTo){
        onNavigateBack=returnTo;
        backButton.setVisibility(returnTo==null?View.GONE:View.VISIBLE);
        backButton.setOnClickListener(returnTo==null?null:v->returnTo.run());
    }
    private View item(int index,int icon,String title,String sub,String details,Runnable showDetails){
        if(rows.getChildCount()>0){
            View line=new View(a);line.setBackgroundColor(night?0xff353d4c:0xffdce3ee);
            LinearLayout.LayoutParams l=size(-1,1);l.leftMargin=dp(73);l.rightMargin=dp(20);rows.addView(line,l);
        }
        LinearLayout row=box(false);row.setPadding(dp(15),dp(16),dp(16),dp(16));row.setMinimumHeight(dp(78));
        int[] palette=night?new int[]{0xff89b6ff,0xff79dfca,0xffc5a6ff,0xff98beff}:
            new int[]{0xff285dc9,0xff087766,0xff7644bd,0xff3364ba};
        row.addView(graphic(icon,palette[icon]),size(dp(44),dp(44)));
        LinearLayout info=box(true);info.setPadding(dp(14),0,dp(8),0);
        TextView itemTitle=text(title,16,ink,true);itemTitle.setIncludeFontPadding(true);
        info.addView(itemTitle,size(-1,-2));
        TextView desc=text(sub,13,muted,false);desc.setPadding(0,dp(5),0,0);info.addView(desc);
        if(showDetails!=null){
            TextView more=action(details,false);
            more.setTextColor(accent());
            more.setIncludeFontPadding(true);
            more.setMinWidth(dp(48));
            more.setMinHeight(dp(48));
            more.setPadding(dp(12),dp(8),dp(12),dp(8));
            more.setOnClickListener(v->showDetails.run());
            LinearLayout.LayoutParams button=size(-2,-2);
            button.gravity=Gravity.START;
            button.topMargin=dp(6);
            info.addView(more,button);
        }
        row.addView(info,expand());row.addView(graphic(5,muted),size(dp(17),dp(17)));
        row.setFocusable(true);row.setImportantForAccessibility(1);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x254f82d9),null,bg(Color.WHITE,0)));
        row.setOnClickListener(v->{dlg.dismiss();pick.accept(index);});rows.addView(row,size(-1,-2));
        return row;
    }
    void show(){
        Window w=dlg.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(0.40f);w.setGravity(Gravity.CENTER);dlg.show();
        Rect bounds=a.getWindowManager().getCurrentWindowMetrics().getBounds();
        int width=Math.min(dp(518),Math.max(1,bounds.width()-dp(32)));
        w.setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
    }
    static Dialog firstUpgrade(Activity a,KernelIdentity id){
        return countdown(a,id,KernelWords.text("커널 업데이트","Kernel update"),()->KernelMenu.change(a),true);
    }
    static Dialog waiting(Activity a,KernelIdentity current,String title,Runnable retry){
        return countdown(a,current,title,retry,false);
    }
    private static Dialog countdown(Activity a,KernelIdentity id,String title,Runnable retry,boolean upgrade){
        KernelPanel p=new KernelPanel(a,id,title,"",ignored->{});
        p.dlg.setCanceledOnTouchOutside(false);
        String intro=p.t("R9.3에서 R10으로 업데이트했습니다. 현재 순정 커널에서는 일부 기능이 제한됩니다.",
            "Updated from R9.3 to R10. Some features are limited on the current stock kernel.",
            "R9.3 から R10 に更新しました。現在の標準カーネルでは一部の機能が制限されます。",
            "已从 R9.3 更新至 R10。当前原厂内核会限制部分功能。","已從 R9.3 更新至 R10。目前的原廠核心會限制部分功能。",
            "Đã cập nhật từ R9.3 lên R10. Một số tính năng bị giới hạn trên nhân gốc hiện tại.",
            "Система обновлена с R9.3 до R10. На штатном ядре некоторые функции ограничены.");
        String wait=p.t("첫 잠금 해제 후 2분 동안 시스템이 준비됩니다. 시간이 지나면 커널을 선택할 수 있습니다.",
            "Allow two minutes after the first unlock for the system to settle. You can then choose a kernel.",
            "初回のロック解除から 2 分間はシステムの準備中です。その後、カーネルを選択できます。",
            "首次解锁后，系统需要 2 分钟进行准备。之后即可选择内核。","首次解鎖後，系統需要 2 分鐘進行準備。之後即可選擇核心。",
            "Hệ thống cần 2 phút để chuẩn bị sau lần mở khóa đầu tiên. Sau đó bạn có thể chọn nhân.",
            "После первой разблокировки системе нужны 2 минуты на подготовку. Затем можно выбрать ядро.");
        String ready=p.t("이제 커널을 선택할 수 있습니다. 설치 전 확인을 요청합니다.",
            "You can now choose a kernel. You’ll be asked to confirm before installation.",
            "カーネルを選択できます。インストール前に確認が表示されます。","现在可以选择内核。安装前会请您确认。",
            "現在可以選擇核心。安裝前會請您確認。","Bạn có thể chọn nhân ngay bây giờ. Bạn sẽ được hỏi trước khi cài đặt.",
            "Теперь можно выбрать ядро. Перед установкой потребуется ваше подтверждение.");
        String failed=p.t("잠금 해제 시간을 확인 중입니다. 계속 표시되면 나중에 커널 설정에서 다시 시도하세요.",
            "Checking the unlock time. If this persists, try again later in Kernel settings.",
            "ロック解除時刻を確認中です。続く場合は後でカーネル設定からお試しください。",
            "正在确认解锁时间。若一直未完成，请稍后在内核设置中重试。","正在確認解鎖時間。若仍未完成，請稍後在核心設定中重試。",
            "Đang kiểm tra thời điểm mở khóa. Nếu tình trạng này kéo dài, hãy thử lại sau trong cài đặt nhân.",
            "Проверяем время разблокировки. Если ожидание затянется, повторите попытку позже в настройках ядра.");
        String later=p.t("나중에","Later","後で","稍后","稍後","Để sau","Позже");
        String choose=p.t("커널 선택","Choose kernel","カーネルを選択","选择内核","選擇核心","Chọn nhân","Выбрать ядро");
        if(!upgrade){
            intro=KernelWords.text("재부팅 후 처음 잠금을 해제한 시점부터 2분이 지나면 다시 확인하세요.",
                "Try again two minutes after the first unlock following a restart.");
            wait=p.t("남은 시간","Time remaining","残り時間","剩余时间","剩餘時間","Thời gian còn lại","Оставшееся время");
            ready=p.t("준비가 끝났습니다.","Ready to continue.","準備ができました。","准备就绪。","準備就緒。","Đã sẵn sàng.","Всё готово.");
            choose=title;
        }
        final String remaining=wait,done=ready;
        p.rows.setPadding(p.dp(22),p.dp(20),p.dp(22),p.dp(16));
        TextView lead=p.text(intro,17,p.ink,true);lead.setGravity(Gravity.CENTER);
        p.rows.addView(lead,p.size(-1,-2));
        int accent=p.night?0xff9bc3ff:0xff205ec8;
        KernelCountdown time=new KernelCountdown(a,accent,true);
        p.rows.addView(time,p.size(-1,p.dp(116)));
        ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(120);bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(p.night?0xff39475f:0xffe4edff));
        p.rows.addView(bar,p.size(-1,p.dp(10)));
        TextView message=p.text(wait,15,p.muted,false);message.setGravity(Gravity.CENTER);
        message.setPadding(0,p.dp(15),0,p.dp(10));p.rows.addView(message,p.size(-1,-2));
        p.controls(later,choose,retry);
        TextView next=p.positive;
        next.setEnabled(false);next.setAlpha(.45f);
        time.large(seconds->{
            if(seconds<0){message.setText(failed);return;}
            if(seconds>0&&message.getText().toString().equals(failed))message.setText(remaining);
            bar.setProgress(120-seconds);
            if(seconds==0){if(!upgrade)lead.setVisibility(View.GONE);message.setText(done);next.setEnabled(true);next.setAlpha(1f);}
        });
        p.show();
        return p.dlg;
    }
    static void settings(Activity a,KernelIdentity id,String[] actions,IntConsumer pick){
        KernelPanel p=new KernelPanel(a,id,KernelMenu.settingsTitle(a),"",pick);
        if(id!=null){
            TextView test=p.text("",14,p.muted,false);
            test.setPadding(p.dp(9),p.dp(8),p.dp(9),0);test.setVisibility(View.GONE);
            p.body.addView(test,2,p.size(-1,-2));
            test.post(()->TestKernelDisplay.attach(a,test,p.locale));
        }
        p.item(0,0,actions[0],p.t("현재 커널의 새 버전 찾기","Find a newer version of this kernel","現在のカーネルの更新を確認","查找当前内核的新版本","尋找目前核心的新版本","Tìm phiên bản mới của nhân này","Найти новую версию текущего ядра"));
        p.item(1,1,actions[1],p.t("다른 종류의 커널 선택","Choose a different kernel","別のカーネルを選択","选择其他内核","選擇其他核心","Chọn nhân khác","Выбрать другой вариант ядра"));
        p.item(2,2,actions[2],p.t("내장된 KernelSU Next 관리 앱 설치","Install the bundled KernelSU Next manager","内蔵の KernelSU Next 管理アプリをインストール","安装内置的 KernelSU Next 管理器","安裝內建的 KernelSU Next 管理程式","Cài trình quản lý KernelSU Next tích hợp","Установить встроенный менеджер KernelSU Next"));
        p.item(3,0,actions[3],p.t("모든 공개 내역 · 최신순","All published releases · newest first","公開された全履歴・新しい順","全部公开记录 · 最新优先","全部公開記錄 · 最新優先","Mọi bản phát hành · mới nhất trước","Все опубликованные версии · сначала новые"));
        p.item(4,0,actions[4],p.t("현재 커널 검증 상태","Current kernel verification","現在のカーネルの検証状態",
            "当前内核验证状态","目前核心驗證狀態","Trạng thái xác minh nhân hiện tại","Статус проверки текущего ядра"));
        p.show();
    }
    static void changeMode(Activity a,KernelIdentity current,IntConsumer pick,Runnable parent){
        Locale l=a.getResources().getConfiguration().getLocales().get(0);
        String heading=QaLocale.text(l,"커널 변경","Change kernel","カーネル変更","更换内核","變更核心","Thay đổi nhân","Смена ядра");
        KernelPanel p=new KernelPanel(a,current,heading,"",pick);
        p.navigation(parent==null?null:()->{p.dlg.dismiss();parent.run();});
        p.item(0,0,p.t("자동 선택","Automatic selection","自動選択","自动选择","自動選取","Tự động chọn","Автоматический выбор"),
            p.t("현재 부팅 체인에 맞는 목록","Show kernels compatible with the current boot chain","現在の起動チェーンに対応するカーネルを表示",
                "显示与当前启动链兼容的内核","顯示與目前開機鏈相容的核心","Hiện các nhân tương thích với chuỗi khởi động hiện tại",
                "Показать ядра, совместимые с текущей цепочкой загрузки"));
        p.item(1,3,KernelManual.title(l),p.t("현재 부팅 기반의 패키지와 설치 가능 여부 확인",
            "Check packages and eligibility for the current boot base","現在の起動ベースのパッケージとインストール可否を確認",
            "检查当前启动基底的软件包及安装资格","檢查目前啟動基底的套件及安裝資格",
            "Kiểm tra gói và khả năng cài đặt cho nền khởi động hiện tại","Пакеты и возможность установки для текущей базы загрузки"));
        p.show();
    }
    static void manualFamilies(Activity a,KernelManual report,String note,
            BiConsumer<String,KernelBundle.Profile> install,Runnable parent,Runnable retry){
        List<String> names=report.families();
        if(names.isEmpty()){
            KernelPanel p=new KernelPanel(a,report.current,KernelManual.title(report.locale),
                manualNote(note,report.restriction),null);
            p.navigation(parent==null?null:()->{p.dlg.dismiss();parent.run();});
            p.controls(null,report.retry(),retry);
            p.show();
            return;
        }
        String family=names.get(0);
        manualCandidates(a,report,note,family,route->install.accept(family,route),parent,retry);
    }
    private static void manualCandidates(Activity a,KernelManual report,String note,String family,
            java.util.function.Consumer<KernelBundle.Profile> install,Runnable parent,Runnable retry){
        List<KernelManual.Row> candidates=report.candidates(family);
        KernelPanel p=new KernelPanel(a,report.current,KernelManual.title(report.locale),
            manualNote(note,report.restriction),i->install.accept(candidates.get(i).route));
        p.navigation(parent==null?null:()->{p.dlg.dismiss();parent.run();});
        for(int i=0;i<candidates.size();i++){
            KernelManual.Row row=candidates.get(i);
            if(row.route!=null){
                p.item(i,3,row.title,row.detail);
            }else{
                LinearLayout entry=p.box(true);
                entry.setPadding(p.dp(15),p.dp(12),p.dp(16),p.dp(12));
                entry.addView(p.text(row.title,16,p.ink,true));
                TextView reason=p.text(row.detail,13,p.muted,false);
                reason.setPadding(0,p.dp(5),0,0);
                entry.addView(reason);
                p.rows.addView(entry,p.size(-1,-2));
            }
        }
        if(!report.restriction.isEmpty())p.controls(null,report.retry(),retry);
        p.show();
    }
    private static String manualNote(String note,String restriction){
        if(restriction.isEmpty())return note;
        return note.isEmpty()?restriction:restriction+"\n\n"+note;
    }

    static void diagnostics(Activity a,KernelDiagnostics report,Runnable parent){
        KernelPanel p=new KernelPanel(a,report.current,KernelDiagnostics.title(report.locale),"",null);
        p.navigation(()->{p.dlg.dismiss();parent.run();});
        p.pad();
        TextView overview=p.text(report.summary(),15,p.ink,false);
        overview.setLineSpacing(p.dp(4),1f);
        p.rows.addView(overview,p.size(-1,-2));
        p.controls(null,a.getString(android.R.string.ok),null);
        p.show();
    }

    private String choicePolicy(KernelIdentity id,KernelBundle.Profile choice){
        KernelBundle.Image image=id.index.images.get(choice.catalogTarget);
        String badge=KernelDiagnostics.badge(locale,image);
        return (badge.isEmpty()?"":badge+" · ")+KernelDiagnostics.wake(locale,image);
    }

    static void choices(Activity a,KernelIdentity id,boolean update,List<KernelBundle.Profile> choices,String title,String note,KernelReleaseNotes notes,IntConsumer pick,Runnable parent){
        KernelPanel p=new KernelPanel(a,id,title,note,pick);
        final int[] selected={-1};
        final Runnable[] categories=new Runnable[1];
        final IntConsumer showCategory=group->{
        selected[0]=group;p.rows.removeAllViews();
        p.headingView.setText(OtaPublicFeed.label(a,group==0?4:5));
        p.navigation(()->categories[0].run());
        for(int i=0;i<choices.size();i++){
            KernelBundle.Profile choice=choices.get(i);
            boolean rooted="ksu".equals(choice.variant)||"ksu_optimized".equals(choice.variant)||choice.variant.startsWith("ksu");
            if(rooted!=(group==1))continue;
            String s;
            switch(choice.variant){
                case "stock":s=p.t("순정 커널","Stock kernel","標準カーネル","原厂内核","原廠核心","Nhân gốc","Штатное ядро");break;
                case "nonroot":s=p.t("최적화된 순정 커널","Optimized stock kernel","標準カーネルの最適化版","优化的原厂内核","最佳化原廠核心","Nhân gốc tối ưu","Оптимизированное штатное ядро");break;
                case "ksu":s=p.t("KernelSU Next 기본형","Standard KernelSU Next","標準版 KernelSU Next","标准版 KernelSU Next","標準版 KernelSU Next","KernelSU Next tiêu chuẩn","Базовое ядро KernelSU Next");break;
                default:s=p.t("최적화된 KernelSU Next","Optimized KernelSU Next","最適化版 KernelSU Next","优化版 KernelSU Next","最佳化版 KernelSU Next","KernelSU Next tối ưu","Оптимизированное ядро KernelSU Next");
            }
            String online=notes.description(choice.variant,p.locale);
            if(!online.isEmpty())s=online;
            KernelReleaseNotes.Release release=notes.forProfile(choice);
            p.item(i,update?0:3,KernelMenu.display(id,choice),p.choicePolicy(id,choice)+"\n"+s+"  ·  "+String.format(p.locale,"%.1f MB",choice.size/1000000.0),
                p.notesTitle(),()->p.showRelease(release));
        }
        if(p.rows.getChildCount()==0){
            TextView status=p.text(OtaPublicFeed.label(a,6),15,p.muted,false);
            status.setPadding(p.dp(18),p.dp(20),p.dp(18),p.dp(20));p.rows.addView(status,p.size(-1,-2));
        }
        };
        categories[0]=()->{
            selected[0]=-1;p.rows.removeAllViews();p.headingView.setText(title);
            p.navigation(parent==null?null:()->{p.dlg.dismiss();parent.run();});
            for(int g=0;g<2;g++){
                final int group=g;
                p.item(g,g==0?0:3,OtaPublicFeed.label(a,g==0?4:5),
                    p.t("사용 가능한 커널 보기","View available kernels","利用できるカーネルを表示","查看可用内核","查看可用核心","Xem các nhân có sẵn","Показать доступные ядра"),null,null)
                    .setOnClickListener(v->showCategory.accept(group));
            }
        };
        if(update&&choices.size()==1){
            KernelBundle.Profile choice=choices.get(0);
            KernelReleaseNotes.Release release=notes.forProfile(choice);
            String sourceLabel=KernelMenu.display(id.image);
            String targetLabel=KernelMenu.display(id,choice);
            String detail=sourceLabel+" → "+targetLabel+"  ·  "+String.format(p.locale,"%.1f MB",choice.size/1000000.0);
            p.navigation(parent==null?null:()->{p.dlg.dismiss();parent.run();});
            p.item(0,0,targetLabel,p.choicePolicy(id,choice)+"\n"+detail,p.notesTitle(),()->p.showRelease(release));
        }else categories[0].run();
        p.show();
        p.dlg.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            ()->{if(p.onNavigateBack==null)p.dlg.dismiss();else p.onNavigateBack.run();});
    }

    static void readOnly(Activity a,KernelReleaseNotes notes,KernelLockGate.State boot,Runnable parent){
        Locale l=a.getResources().getConfiguration().getLocales().get(0);
        String heading=QaLocale.text(l,"커널 목록 · 읽기 전용","Kernel list · read-only","カーネル一覧・参照のみ",
            "内核列表 · 只读","核心清單 · 唯讀","Danh sách nhân · chỉ xem","Ядра · только просмотр");
        String explain=QaLocale.text(l,"부트로더의 잠금 및 검증 상태를 확인할 수 없어 커널을 설치할 수 없습니다.","Kernel installation is unavailable because the bootloader and verification status could not be confirmed.",
                "ブートローダーのロックと検証状態を確認できないため、インストールできません。","无法确认引导加载程序的锁定及验证状态，不能安装内核。",
                "無法確認開機載入程式的鎖定及驗證狀態，不能安裝核心。","Không thể xác minh trạng thái khóa và xác thực của bộ nạp khởi động nên không thể cài nhân.","Не удалось проверить состояние блокировки и верификации загрузчика; установка недоступна.");
        KernelPanel p=new KernelPanel(a,null,heading,explain,ignored->{});
        Runnable[] categories=new Runnable[1];
        categories[0]=()->{
            p.headingView.setText(heading);p.rows.removeAllViews();
            p.navigation(parent==null?null:()->{p.dlg.dismiss();parent.run();});
            for(int i=0;i<2;i++){
                final boolean root=i==1;String category=OtaPublicFeed.label(a,root?5:4);
                p.item(i,root?3:0,category,heading,null,null).setOnClickListener(v->{
                    p.headingView.setText(category);p.rows.removeAllViews();p.navigation(categories[0]);
                    for(String variant:KernelBundle.VARIANTS){
                        if(("ksu".equals(variant)||"ksunext".equals(variant))!=root)continue;
                        String description=notes.description(variant,l);
                        TextView row=p.text(KernelMenu.name(variant),17,p.ink,true);
                        row.setIncludeFontPadding(true);row.setPadding(p.dp(16),p.dp(14),p.dp(16),0);
                        p.rows.addView(row,p.size(-1,-2));
                        if(!description.isEmpty()){
                            TextView sub=p.text(description,14,p.muted,false);
                            sub.setPadding(p.dp(16),p.dp(6),p.dp(16),p.dp(12));
                            p.rows.addView(sub,p.size(-1,-2));
                        }
                    }
                    p.item(0,0,historyTitle(a),p.notesTitle(),null,null).setOnClickListener(v2->{
                        p.dlg.dismiss();history(a,notes,()->readOnly(a,notes,boot,parent));
                    });
                });
            }
        };
        categories[0].run();p.show();
        p.dlg.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            ()->{if(p.onNavigateBack==null)p.dlg.dismiss();else p.onNavigateBack.run();});
    }
    static String historyTitle(Activity a){
        return QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),
            "커널 패치내역","Kernel update history","カーネル更新履歴","内核更新记录","核心更新記錄","Lịch sử cập nhật nhân","История обновлений ядра");
    }
    private String notesTitle(){
        return t("패치노트","Patch notes","変更内容","更新说明","更新說明","Ghi chú bản vá","Примечания к выпуску");
    }
    private String missingNotes(){
        return t("공개된 커널 패치노트가 없습니다.","No published kernel notes are available.","公開されたカーネルの変更内容はありません。","没有公开的内核更新说明。","沒有公開的核心更新說明。","Chưa có ghi chú bản vá công khai.","Нет опубликованных примечаний к ядру.");
    }
    private void showRelease(KernelReleaseNotes.Release release){
        String description=release==null?missingNotes():release.published.toString().substring(0,10)+"  ·  "+release.title(locale)+"\n\n"+release.notes(locale);
        KernelPanel detail=new KernelPanel(a,null,notesTitle(),"",ignored->{});
        detail.pad();
        OtaNoticeMarkdown.render(a,detail.rows,description,null,null,()->detail.dlg.isShowing());
        detail.navigation(()->detail.dlg.dismiss());
        detail.close.setOnClickListener(v->{detail.dlg.dismiss();dlg.dismiss();});
        detail.show();
    }
    static void history(Activity a,KernelReleaseNotes notes,Runnable parent){
        KernelPanel p=new KernelPanel(a,null,historyTitle(a),"",index->{});
        if(parent!=null)p.navigation(()->{p.dlg.dismiss();parent.run();});
        if(notes.entries.isEmpty()){
            TextView empty=p.text(p.missingNotes(),15,p.muted,false);
            empty.setPadding(p.dp(16),p.dp(18),p.dp(16),p.dp(18));p.rows.addView(empty,p.size(-1,-2));p.show();
            return;
        }
        for(int i=0;i<notes.entries.size();i++){
            KernelReleaseNotes.Release release=notes.entries.get(i);
            p.item(i,0,release.title(p.locale),release.published.toString().substring(0,10),
                p.notesTitle(),()->p.showRelease(release)).setOnClickListener(v->p.showRelease(release));
        }
        p.show();
    }

    Runnable onClose;
    TextView positive,restore;
    static KernelPanel staged(Activity a,String title,String summary,String undo,Runnable revert,Runnable reboot){
        KernelPanel p=new KernelPanel(a,null,title,"",null);
        p.dlg.setCanceledOnTouchOutside(false);
        p.pad();
        p.rows.addView(p.graphic(0,p.accent()),p.size(p.dp(44),p.dp(44)));
        TextView content=p.text(summary,16,p.ink,false);
        content.setPadding(0,p.dp(14),0,p.dp(14));p.rows.addView(content,p.size(-1,-2));
        p.restore=p.action(undo,false);
        p.restore.setTextColor(p.night?0xffffb79d:0xff953916);
        p.restore.setOnClickListener(v->{p.dlg.dismiss();revert.run();});
        p.rows.addView(p.restore,p.size(-1,-2));
        p.controls(p.t("나중에","Later","後で","稍后","稍後","Để sau","Позже"),
            p.t("지금 재부팅","Restart now","今すぐ再起動","立即重启","立即重新啟動","Khởi động lại ngay","Перезагрузить сейчас"),reboot);
        p.show();return p;
    }
    private TextView action(String label,boolean primary){
        TextView v=text(label,16,primary?Color.WHITE:ink,true);
        v.setGravity(Gravity.CENTER);v.setMinHeight(dp(52));v.setPadding(dp(12),dp(12),dp(12),dp(12));
        v.setFocusable(true);v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33477ac3),
            bg(primary?0xff205ec8:card,27),null));
        v.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View view,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(view,info);info.setClassName("android.widget.Button");
            }
        });
        return v;
    }
    private void controls(String cancel,String accept,Runnable run){
        controls(cancel,accept,run,null);
    }
    private void controls(String cancel,String accept,Runnable run,Runnable secondary){
        boolean stack=cancel!=null&&(a.getResources().getConfiguration().screenWidthDp<380 ||
            a.getResources().getConfiguration().fontScale>1.25f || accept.length()>23);
        LinearLayout buttons=box(stack);
        if(cancel!=null){
            TextView back=action(cancel,false);
            back.setOnClickListener(v->{dlg.dismiss();if(secondary!=null)secondary.run();});
            buttons.addView(back,stack?size(-1,-2):expand());
        }
        positive=action(accept,true);
        positive.setOnClickListener(v->{dlg.dismiss();if(run!=null)run.run();});
        LinearLayout.LayoutParams go=stack?size(-1,-2):new LinearLayout.LayoutParams(0,-2,1.55f);
        if(cancel!=null){if(stack)go.topMargin=dp(8);else go.leftMargin=dp(10);}
        buttons.addView(positive,go);
        LinearLayout.LayoutParams bp=size(-1,-2);bp.topMargin=dp(14);body.addView(buttons,bp);
    }
    private int accent(){return night?0xff9bc3ff:0xff205ec8;}
    private void pad(){rows.setPadding(dp(21),dp(20),dp(21),dp(20));}
    static void catalogResult(Activity a,KernelIdentity current,String title,String result,Runnable check){
        KernelPanel p=new KernelPanel(a,current,title,"",null);
        p.pad();
        TextView content=p.text(result,16,p.ink,false);
        content.setLineSpacing(p.dp(4),1f);
        p.rows.addView(content,p.size(-1,-2));
        p.controls(check==null?null:KernelWords.text("커널 상태","Kernel status"),
            a.getString(android.R.string.ok),null,check);
        p.show();
    }
    static KernelPanel message(Activity a,String title,String message,String positive,Runnable action){
        return message(a,null,title,message,positive,action);
    }
    static KernelPanel message(Activity a,KernelIdentity current,String title,String message,String positive,Runnable action){
        KernelPanel p=new KernelPanel(a,current,title,"",null);
        if(action!=null)p.dlg.setCanceledOnTouchOutside(false);
        p.pad();
        if(current==null)p.rows.addView(p.graphic(0,p.accent()),p.size(p.dp(44),p.dp(44)));
        TextView content=p.text(message,16,p.ink,false);
        content.setLineSpacing(p.dp(4),1f);content.setPadding(0,current==null?p.dp(13):0,0,0);
        p.rows.addView(content,p.size(-1,-2));
        p.controls(action==null?null:a.getString(android.R.string.cancel),positive,action);
        p.show();return p;
    }
    static Dialog consent(Activity a,KernelIdentity current,String title,String message,String positive,
            Runnable accept,Runnable cancel){
        KernelPanel p=message(a,current,title,message,positive,accept);
        boolean[] accepted={false};
        p.onClose=()->{if(!accepted[0])cancel.run();};
        p.positive.setFilterTouchesWhenObscured(true);
        p.positive.setOnTouchListener((v,event)->(event.getFlags() &
            (android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED |
             android.view.MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED))!=0);
        p.positive.setOnClickListener(v->{
            if(!p.dlg.isShowing()||!p.dlg.getWindow().getDecorView().hasWindowFocus()
                    ||a.isFinishing()||a.isDestroyed())return;
            accepted[0]=true;
            p.dlg.dismiss();
            accept.run();
        });
        return p.dlg;
    }
    static Dialog loading(Activity a,String title,String progress){
        KernelPanel p=new KernelPanel(a,null,title,"",null);
        p.dlg.setCanceledOnTouchOutside(false);
        p.close.setVisibility(View.GONE);
        p.dlg.setCancelable(false);
        p.pad();
        LinearLayout line=p.box(false);
        ProgressBar spin=new ProgressBar(a);
        spin.setIndeterminateTintList(ColorStateList.valueOf(p.accent()));
        line.addView(spin,p.size(p.dp(36),p.dp(36)));
        TextView status=p.text(progress,17,p.ink,true);status.setPadding(p.dp(18),0,0,0);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        line.addView(status,p.expand());p.rows.addView(line,p.size(-1,-2));
        p.show();return p.dlg;
    }
    static KernelPanel confirmation(Activity a,KernelIdentity current,String title,String target,
            String warning,String instruction,String code,EditText input,String positive){
        KernelPanel p=new KernelPanel(a,current,title,"",null);
        p.dlg.setCanceledOnTouchOutside(false);
        p.pad();
        TextView key=p.text(p.t("변경할 커널","Target kernel","変更先のカーネル","目标内核","目標核心",
            "Nhân đích","Новое ядро"),14,p.muted,true);
        p.rows.addView(key);
        TextView name=p.text(target,20,p.accent(),true);name.setTextDirection(View.TEXT_DIRECTION_LTR);
        name.setPadding(0,p.dp(4),0,p.dp(15));p.rows.addView(name);
        TextView warn=p.text(warning,15,p.night?0xffffdcaa:0xff75440a,false);
        warn.setBackground(p.bg(p.night?0xff413323:0xfffff4dd,15));
        warn.setPadding(p.dp(15),p.dp(13),p.dp(15),p.dp(13));p.rows.addView(warn,p.size(-1,-2));
        TextView instructionView=p.text(instruction,15,p.ink,true);
        instructionView.setGravity(Gravity.CENTER);instructionView.setPadding(0,p.dp(18),0,p.dp(4));
        p.rows.addView(instructionView,p.size(-1,-2));
        TextView digits=p.text(code,33,p.accent(),true);
        digits.setGravity(Gravity.CENTER);digits.setLetterSpacing(.16f);digits.setTextDirection(View.TEXT_DIRECTION_LTR);
        digits.setPadding(0,0,0,p.dp(12));p.rows.addView(digits,p.size(-1,-2));
        input.setMinHeight(p.dp(56));input.setGravity(Gravity.CENTER);input.setTextColor(p.ink);
        input.setTextSize(23);input.setLetterSpacing(.16f);input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setHint("– – – –");input.setHintTextColor(p.muted);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        input.setSaveEnabled(false);
        instructionView.setLabelFor(input.getId()==View.NO_ID?assignId(input):input.getId());
        GradientDrawable edge=p.bg(p.base,16);edge.setStroke(p.dp(1),p.accent());input.setBackground(edge);
        p.rows.addView(input,p.size(-1,-2));
        p.controls(a.getString(android.R.string.cancel),positive,null);
        p.positive.setEnabled(false);p.positive.setAlpha(.45f);
        p.dlg.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        p.dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return p;
    }
    private static int assignId(View v){int id=View.generateViewId();v.setId(id);return id;}
}
