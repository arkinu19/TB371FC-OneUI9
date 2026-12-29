package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;


final class DeviceSettingsPage {
    private final Activity a;
    private final PanelRate panel;
    private final KernelCompatibility compatibility;
    interface Action { void select(int id, View row); }
    private final Action action;
    private PopupWindow popup;
    private TextView memorySummary;
    private SmartPanel smart;
    private DexPanel dex;
    private ClassicDexPanel classic;
    private MonitorPanel monitor;
    private SamsungPassPanel pass;
    private FaceScorePanel face;
    private final RegionPicker[] regions=new RegionPicker[RegionPicker.Field.values().length];
    private DeviceSettingsPage regionPage;
    private DeviceSettingsPage frames;
    private android.util.SparseArray<Switch> optionSwitches;
    private Switch rateSwitch;
    private Switch gamePause;
    private static final String PAUSE_KEY = "tb371fc_game_pause";
    private TextView rateDetail;
    private int touchX, touchY;
    private View tappedRow;
    private final Dialog page;
    private final int ink,muted,bg,card,rule,accent;
    private final boolean night;
    private LinearLayout body,group;
    private static final String SHEALTH = "com.sec.android.app.shealth";
    private boolean needsActivityPermission() {
        android.content.pm.PackageManager pm=a.getPackageManager();
        try {
            android.content.pm.PackageInfo app=pm.getPackageInfo(SHEALTH,android.content.pm.PackageManager.GET_PERMISSIONS);
            String permission=android.Manifest.permission.ACTIVITY_RECOGNITION;
            return app.applicationInfo!=null && app.applicationInfo.enabled && app.requestedPermissions!=null
                    && java.util.Arrays.asList(app.requestedPermissions).contains(permission)
                    && pm.checkPermission(permission,SHEALTH)!=android.content.pm.PackageManager.PERMISSION_GRANTED;
        } catch (android.content.pm.PackageManager.NameNotFoundException | SecurityException e) {
            return false;
        }
    }
    private String t(String key) {
        return QaLocale.get(a.getResources().getConfiguration().getLocales().get(0), key);
    }
    private int dp(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private GradientDrawable fill(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));
        if(!night && color==Color.WHITE && radius>=20) g.setStroke(dp(1),0xffd6dfec);
        return g;
    }
    private TextView type(String s,int size,int color,boolean bold){
        TextView v=new TextView(a);v.setText(s);v.setTextSize(TypedValue.COMPLEX_UNIT_SP,size);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));
        v.setTextColor(color);v.setIncludeFontPadding(false);v.setLineSpacing(dp(2),1f);return v;
    }
    private LinearLayout box(boolean column){
        LinearLayout v=new LinearLayout(a);v.setOrientation(column?1:0);if(!column)v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private void heading(String name){
        TextView h=type(name,14,accent,true);h.setPadding(dp(13),dp(24),0,dp(9));h.setAccessibilityHeading(true);
        body.addView(h);
        group=box(true);group.setBackground(fill(card,24));group.setClipToOutline(true);
        body.addView(group,lp(-1,-2));
    }
    private void item(int id,int tint,String name,String sub){
        if(group.getChildCount()!=0){
            View hair=new View(a);hair.setBackgroundColor(rule);LinearLayout.LayoutParams l=lp(-1,1);
            l.leftMargin=dp(72);l.rightMargin=dp(20);group.addView(hair,l);
        }
        LinearLayout row=box(false);row.setPadding(dp(17),dp(16),dp(19),dp(16));
        row.setMinimumHeight(dp(78));row.setFocusable(true);
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x245d91cf),null,fill(Color.WHITE,0)));
        row.setOnTouchListener((v,e)->{
            tappedRow = null;
            if (e.getActionMasked() == MotionEvent.ACTION_UP) {
                touchX = Math.round(e.getX());
                touchY = Math.round(e.getY());
                tappedRow = v;
            }
            return false;
        });
        String blocked=compatibility.reason(id);
        boolean limited=!blocked.isEmpty();
        if(limited){
            sub=compatibility.unavailable();
            row.setContentDescription(name+". "+sub);
            row.setStateDescription(sub);
        }
        row.setOnClickListener(v->{
            if(id==23){
                tappedRow=null;
                gamePause.performClick();
                return;
            }
            if(id==22){
                tappedRow=null;
                try {
                    a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package",SHEALTH,null)));
                } catch(android.content.ActivityNotFoundException | SecurityException e) {
                    Toast.makeText(a,compatibility.unavailable(),Toast.LENGTH_SHORT).show();
                }
                return;
            }
            if(id==17){
                if(frames==null||!frames.isOpen()){
                    frames=new DeviceSettingsPage(a,compatibility,action);
                    frames.showContent("","",true,false,true);
                }
                tappedRow=null;return;
            }
            if(id==16){
                if(face==null)face=new FaceScorePanel(a);
                face.show();tappedRow=null;return;
            }
            if(id==15){
                if(regionPage==null || !regionPage.isOpen()){
                    regionPage=new DeviceSettingsPage(a,compatibility,action);
                    regionPage.showContent("", "", true, true);
                }
                tappedRow=null;return;
            }
            if(id>=11 && id<11+regions.length){regions[id-11].open();tappedRow=null;return;}
            if(id==10){
                if(dex!=null)dex.toggleFromRow();
                tappedRow=null;return;
            }
            if(id==21){
                if(classic!=null)classic.toggleFromRow();
                tappedRow=null;return;
            }
            if(id==19){KernelPanel.message(a,name,BatteryHealth.hint(a),a.getString(android.R.string.ok),null);tappedRow=null;return;}
            if(id==18){monitor.open();tappedRow=null;return;}
            if(id==20){pass.open();tappedRow=null;return;}
            if(id==4){smart.query(v,null);tappedRow=null;return;}
            if(id==9){PatchView.start(a,()->{});tappedRow=null;return;}
            if(id==8){panel.show(this,v,false);tappedRow=null;return;}
            String why=compatibility.reason(id);
            if(!why.isEmpty())compatibility.explain(name,why);
            else action.select(id,v);
            tappedRow=null;
        });
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        
        View icon=new View(a){
            @Override protected void onDraw(Canvas c){
                float s=getWidth()/40f;c.scale(s,s);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(tint);c.drawRoundRect(0,0,40,40,14,14,p);p.setColor(Color.WHITE);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
                switch(id){
                    case 22:
                        c.drawLine(7,21,14,21,p);c.drawLine(14,21,18,12,p);
                        c.drawLine(18,12,23,29,p);c.drawLine(23,29,27,21,p);c.drawLine(27,21,33,21,p);break;
                    case 17:
                        c.drawRoundRect(8,10,32,30,4,4,p);
                        c.drawLine(14,25,14,19,p);c.drawLine(20,25,20,15,p);
                        c.drawLine(26,25,26,17,p);break;
                    case 16:
                        c.drawRoundRect(9,9,31,31,7,7,p);
                        c.drawLine(16,16,16,18,p);c.drawLine(24,16,24,18,p);
                        c.drawArc(15,19,25,26,20,140,false,p);break;
                    case 13:
                    case 14:
                        c.drawCircle(20,14,5,p);
                        c.drawArc(10,22,30,38,180,180,false,p);break;
                    case 15:
                    case 11:
                    case 12:
                        c.drawCircle(20,20,12,p);
                        c.drawOval(15,8,25,32,p);
                        c.drawLine(8,20,32,20,p);break;
                    case 9:
                        c.drawCircle(20,20,12,p);c.drawLine(14,20,18,24,p);c.drawLine(18,24,26,16,p);break;
                    case 1:
                        c.drawRoundRect(15,9,25,23,5,5,p);c.drawArc(11,11,29,28,0,180,false,p);
                        c.drawLine(20,28,20,32,p);break;
                    case 2:
                        for(int j=0;j<5;j++){float x=10+5*j,h=new int[]{3,7,11,6,3}[j];c.drawLine(x,20-h,x,20+h,p);}break;
                    case 3:
                        c.drawLine(13,27,25,11,p);c.drawLine(17,30,29,14,p);c.drawLine(25,11,29,14,p);
                        c.drawLine(13,27,12,31,p);c.drawLine(12,31,17,30,p);c.drawLine(23,29,30,29,p);break;
                    case 4:
                    case 8:
                    case 7:
                    case 18:
                        c.drawRoundRect(9,11,31,27,3,3,p);c.drawLine(16,31,24,31,p);c.drawLine(20,27,20,31,p);break;
                    case 21:
                        c.drawRoundRect(8,11,32,29,3,3,p);c.drawLine(8,25,32,25,p);
                        c.drawLine(12,15,12,16,p);c.drawLine(12,20,12,21,p);break;
                    case 23:
                    case 19:
                        c.drawRoundRect(9,14,29,26,3,3,p);c.drawLine(32,18,32,22,p);c.drawLine(14,18,14,22,p);c.drawLine(19,18,19,22,p);break;
                    case 5:
                        c.drawRoundRect(10,10,30,30,4,4,p);c.drawCircle(24,16,2,p);
                        c.drawLine(11,25,17,19,p);c.drawLine(17,19,27,29,p);break;
                    default:
                        c.drawRoundRect(11,11,29,29,3,3,p);c.drawRect(16,16,24,24,p);
                        for(int j=15;j<=25;j+=5){c.drawLine(j,8,j,11,p);c.drawLine(j,29,j,32,p);}
                }
            }
        };
        if(limited)icon.setAlpha(.38f);
        row.addView(icon,lp(dp(40),dp(40)));
        LinearLayout label=box(true);label.setPadding(dp(15),0,dp(9),0);
        label.addView(type(name,17,limited?muted:ink,true));TextView summary=type(sub,13,muted,false);
        if (id==4) smart=new SmartPanel(a,this,summary);
        if (id==18) monitor=new MonitorPanel(a,this,summary);
        if (id==20) pass=new SamsungPassPanel(a,summary);
        if(id>=11 && id<11+regions.length)regions[id-11]=new RegionPicker(a,this,summary,RegionPicker.Field.values()[id-11]);
        if (id==6) memorySummary=summary;
        if (id==8) panel.bind(summary);
        
        summary.setPadding(0,dp(5),0,0);label.addView(summary);
        row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        if(id==23){
            gamePause=new Switch(a);
            gamePause.setContentDescription(name);
            gamePause.setChecked(android.provider.Settings.System.getInt(a.getContentResolver(),PAUSE_KEY,0)==1);
            gamePause.setOnClickListener(v->{
                boolean requested=gamePause.isChecked();
                try{
                    if(android.provider.Settings.System.putInt(a.getContentResolver(),PAUSE_KEY,requested?1:0)
                            && android.provider.Settings.System.getInt(a.getContentResolver(),PAUSE_KEY,0)==(requested?1:0))return;
                }catch(SecurityException | IllegalArgumentException denied){}
                gamePause.setChecked(!requested);
                Toast.makeText(a,compatibility.unavailable(),Toast.LENGTH_SHORT).show();
            });
            row.addView(gamePause,lp(-2,-2));
        }else if(id==10 && !limited){
            Switch sw=new Switch(a);
            sw.setFocusable(false);
            dex=new DexPanel(a,this,summary,sw);
            row.addView(sw,lp(-2,-2));
        }else if(id==21){
            Switch sw=new Switch(a);
            sw.setFocusable(false);
            classic=new ClassicDexPanel(a,this,summary,sw);
            row.addView(sw,lp(-2,-2));
        }else{
            TextView arrow=type(limited?"ⓘ":"›",limited?19:24,muted,false);arrow.setImportantForAccessibility(2);row.addView(arrow);
        }
        group.addView(row,lp(-1,-2));
        if(id==21)classic.addSizes(group);
    }
    DeviceSettingsPage(Activity activity,KernelCompatibility compatibility,Action event){
        this.compatibility=compatibility;
        a=activity;action=event;panel=new PanelRate(a);
        night=(a.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        bg=OtaSurface.page(night);ink=OtaSurface.ink(night);muted=OtaSurface.muted(night);
        card=OtaSurface.card(night);rule=OtaSurface.divider(night);accent=OtaSurface.accent(night);
        page=new Dialog(a,android.R.style.Theme_DeviceDefault_NoActionBar);
    }
    void closeMenu(){
        if(popup!=null) popup.dismiss();
    }
    void close(){closeChildren();if(page.isShowing())page.dismiss();}
    private void closeChildren(){
        closeMenu();
        if(monitor!=null)monitor.dismiss();
        if(frames!=null){frames.close();frames=null;panel.refresh();}
        if(face!=null){face.dismiss();face=null;}
        if(regionPage!=null){regionPage.close();regionPage=null;}
        for(RegionPicker r:regions)if(r!=null)r.dismiss();
    }
    boolean isOpen(){return page.isShowing();}
    void homeReturned(){if(classic!=null&&isOpen())classic.returned();}
    void refresh(String mem, Boolean ignored){
        if(memorySummary!=null) memorySummary.setText(mem);
    }
    void showMenu(View row, LinearLayout content, String title, int preferredDp) {
        closeMenu();
        if (!page.isShowing() || !row.isAttachedToWindow()) return;
        popup=OtaPicker.open(a,row,content,title,preferredDp,
                tappedRow==row?touchX:-1,tappedRow==row?touchY:-1);
    }
    void show(String version,String mem,Boolean fast,boolean owner){
        showContent(version,mem,owner,false);
    }
    private void showContent(String version,String mem,boolean owner,boolean regionOnly){
        showContent(version,mem,owner,regionOnly,false);
    }
    private void showContent(String version,String mem,boolean owner,boolean regionOnly,boolean frameOnly){
        if(page.isShowing())return;
        Window w=page.getWindow();w.setBackgroundDrawable(new ColorDrawable(bg));
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        scroll.setOnApplyWindowInsetsListener((v,in)->{
            Insets bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return in;
        });
        body=box(true);body.setPadding(dp(18),dp(10),dp(18),dp(32));
        scroll.addView(body,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER_HORIZONTAL));
        scroll.addOnLayoutChangeListener((v,l,topEdge,r,b,ol,ot,or,ob)->{
            int extra=Math.max(0,(r-l-v.getPaddingLeft()-v.getPaddingRight()-dp(680))/2);
            int inset=dp(18)+extra;
            if(body.getPaddingLeft()!=inset)body.setPadding(inset,dp(10),inset,dp(32));
            if(r-l!=or-ol || b-topEdge!=ob-ot) closeMenu();
        });
        page.setOnDismissListener(ignored->closeChildren());
        LinearLayout top=box(false);
        TextView back=type("‹",36,ink,false);back.setGravity(Gravity.CENTER);back.setFocusable(true);
        OtaSurface.control(back,t("back"),night);back.setOnClickListener(v->page.dismiss());top.addView(back,lp(dp(48),dp(48)));
        TextView title=type(frameOnly?frameText(0):regionOnly?RegionPicker.menu(a):t("device"),22,ink,true);OtaSurface.header(title,night);title.setPadding(dp(12),0,0,0);top.addView(title);body.addView(top);
        if(frameOnly){
            optionSwitches=new android.util.SparseArray<>(6);
            heading(t("display"));
            frameSwitch(0,2,3);
            TextView recommendation=type(frameText(17)+"  ›",14,accent,true);
            recommendation.setPadding(dp(21),dp(9),dp(21),dp(12));
            recommendation.setMinHeight(dp(48));
            recommendation.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            recommendation.setFocusable(true);
            recommendation.setBackground(new RippleDrawable(ColorStateList.valueOf(0x245d91cf),null,fill(Color.WHITE,0)));
            recommendation.setOnClickListener(v->panel.show(this,v,false));
            group.addView(recommendation,lp(-1,-2));
            frameSwitch(FrameOptions.WIFI,12,13);
            frameSwitch(FrameOptions.RECENT,14,16);
            frameSwitch(FrameOptions.SHADE,15,16);
            heading(frameText(4));
            frameSwitch(FrameOptions.CORNER,5,6);
            frameSwitch(FrameOptions.FLING,7,8);
            frameSwitch(FrameOptions.LAYOUT,9,10);
            FrameOptions.watch(scroll,this::refreshOptions);
            scroll.getViewTreeObserver().addOnWindowFocusChangeListener(focused->{
                if(focused)refreshOptions();
            });
            TextView note=type(frameText(11),14,muted,false);
            note.setPadding(dp(14),dp(16),dp(14),dp(18));body.addView(note);
            display(scroll,w);
            return;
        }
        if(regionOnly){
            for(RegionPicker.Field field:RegionPicker.Field.values()){
                if(field.sales)heading(RegionPicker.appName(a,field.account));
                item(11+field.ordinal(),field.account?0xff3559bd:0xff3575bc,
                    field.sales?"CSC":"ISO",RegionPicker.hint(a,field));
            }
            display(scroll,w);
            for(RegionPicker region:regions)region.refresh();
            return;
        }
        LinearLayout hero=box(true);hero.setPadding(dp(23),dp(19),dp(23),dp(20));
        GradientDrawable band=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            night?new int[]{0xff20314a,0xff173b3b}:new int[]{0xffdceaff,0xffd9f5ef});
        band.setCornerRadius(dp(25));hero.setBackground(band);
        hero.addView(type("TB371FC    ·    One UI 9.0",13,muted,true));
        TextView ver=type(version,21,ink,true);ver.setPadding(0,dp(6),0,0);hero.addView(ver);
        LinearLayout.LayoutParams hl=lp(-1,-2);hl.topMargin=dp(10);body.addView(hero,hl);
        if(owner){
            heading(t("voice"));
            item(1,0xff416ddc,t("power"),t("power_hint"));
            item(15,0xff3575bc,RegionPicker.menu(a),RegionPicker.appName(a,false)+" · "+RegionPicker.appName(a,true));
            item(2,0xff8054cc,t("wake"),t("wake_hint"));
            item(3,0xff087e83,t("pen"),t("pen_hint"));
            heading(FaceScoreText.SECTION.get(a));
            item(16,0xff3266bc,FaceScoreText.TITLE.get(a),FaceScoreText.HINT.get(a));
        }
        heading(t("display"));
        item(8,0xff2167c8,panel.title(),panel.status());
        item(4,0xff137ac1,QaLocale.text(a.getResources().getConfiguration().getLocales().get(0),
            "Smart View · 무선 DeX","Smart View · Wireless DeX","Smart View・ワイヤレス DeX",
            "Smart View · 无线 DeX","Smart View · 無線 DeX","Smart View · DeX không dây","Smart View · Беспроводной DeX"),
            SmartViewWaitUi.status(a));
        if(owner)item(18,0xff2f6f9f,MonitorPanel.title(a),"");
        if(owner)item(10,0xff5265ca,DexModeActivity.label(a),DexModeActivity.reboot(a));
        if(owner)item(21,0xff4a57c4,ClassicDexPanel.title(a),ClassicDexPanel.hint(a));
        if(owner)item(5,0xffcf5175,t("photo"),t("photo_hint"));
        heading(t("performance"));
        if(owner){
            java.util.Locale l=a.getResources().getConfiguration().getLocales().get(0);
            item(23,0xff187567,QaLocale.text(l,"게임 중 충전 일시정지","Pause charging while gaming",
                "ゲーム中に充電を一時停止","玩游戏时暂停充电","遊戲時暫停充電","Tạm dừng sạc khi chơi game","Приостановить зарядку во время игры"),
                QaLocale.text(l,"PD PPS 충전기 연결 시 배터리가 20% 이상이면 게임을 하는 동안 충전을 멈춥니다. 배터리 보호 설정은 유지됩니다.",
                "With a PD PPS charger and at least 20% battery, pause charging while a game is active. Battery protection stays on.",
                "PD PPS 充電器接続時、残量が20%以上ならゲーム中は充電を停止します。バッテリー保護の設定は維持されます。",
                "连接 PD PPS 充电器且电量至少为 20% 时，游戏期间暂停充电。保留电池保护设置。",
                "接上 PD PPS 充電器且電量至少為 20% 時，遊戲期間暫停充電。保留電池保護設定。",
                "Khi dùng bộ sạc PD PPS và pin từ 20%, tạm dừng sạc trong lúc chơi. Giữ cài đặt bảo vệ pin.",
                "С зарядным устройством PD PPS при заряде от 20% зарядка приостанавливается на время игры. Настройки защиты батареи сохраняются."));
        }
        if(owner)item(17,0xff3065ca,frameText(0),frameText(1));
        item(6,0xff3e8e62,t("memory"),mem);
        int health=BatteryHealth.percent(a);
        if(health>0)item(19,0xff2f8f5b,BatteryHealth.title(a),health+"%");
        if(owner)item(20,0xff5a6b8c,SamsungPassPanel.title(a),"");
        if(owner && needsActivityPermission()){
            java.util.Locale l=a.getResources().getConfiguration().getLocales().get(0);
            item(22,0xff207f68,QaLocale.text(l,"삼성 헬스","Samsung Health","Samsung Health","三星健康","Samsung Health","Samsung Health","Samsung Health"),
                QaLocale.text(l,"걸음 수 측정 중 앱이 종료되면 권한에서 신체 활동을 허용하세요.",
                    "If step tracking stops the app, allow Physical activity under Permissions.",
                    "歩数の計測中にアプリが終了する場合は、権限で身体活動を許可してください。",
                    "若计步时应用退出，请在权限中允许身体活动。",
                    "若計步時應用程式關閉，請在權限中允許身體活動。",
                    "Nếu ứng dụng đóng khi đếm bước, hãy cho phép Hoạt động thể chất trong Quyền.",
                    "Если приложение закрывается при подсчёте шагов, разрешите физическую активность в настройках доступа."));
        }
        heading(PatchView.t(a,"pv_section"));
        item(9,0xff3464bf,PatchView.t(a,"pv_title"),PatchView.t(a,"pv_hint"));
        display(scroll,w);
        smart.query(null,null);
        if(dex!=null)dex.query(null);
        if(classic!=null)classic.query();
    }
    private String frameText(int id){
        return FrameLabels.get(a,id);
    }
    void refreshRateSwitch(){
        if(rateSwitch==null)return;
        rateSwitch.setChecked(panel.adaptive144());
        rateSwitch.setEnabled(panel.canToggle144());
        rateDetail.setText(frameText(3)+"\n"+panel.status());
    }
    private void refreshOptions(){
        int flags=FrameOptions.flags(a);
        for(int i=0;i<optionSwitches.size();i++){
            Switch toggle=optionSwitches.valueAt(i);
            boolean enabled=(flags&optionSwitches.keyAt(i))!=0;
            if(toggle.isChecked()!=enabled)toggle.setChecked(enabled);
        }
    }
    private void frameSwitch(int bit,int nameId,int hintId){
        if(group.getChildCount()!=0){
            View divider=new View(a);divider.setBackgroundColor(rule);
            LinearLayout.LayoutParams line=lp(-1,1);line.leftMargin=line.rightMargin=dp(18);
            group.addView(divider,line);
        }
        String label=frameText(nameId);
        LinearLayout row=box(false);row.setPadding(dp(21),dp(17),dp(18),dp(17));
        row.setMinimumHeight(dp(80));row.setBackground(new RippleDrawable(
            ColorStateList.valueOf(0x245d91cf),null,fill(Color.WHITE,0)));
        LinearLayout lines=box(true);
        lines.addView(type(label,17,ink,true));
        TextView hint=type(frameText(hintId),14,muted,false);
        hint.setPadding(0,dp(5),dp(12),0);lines.addView(hint);
        row.addView(lines,new LinearLayout.LayoutParams(0,-2,1));
        Switch toggle=new Switch(a);
        toggle.setContentDescription(label+". "+frameText(hintId));
        row.addView(toggle,lp(-2,-2));
        row.setOnClickListener(v->{if(toggle.isEnabled())toggle.performClick();});
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        lines.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(bit==0){
            rateSwitch=toggle;rateDetail=hint;
            toggle.setOnClickListener(v->{
                toggle.setEnabled(false);
                panel.toggle144(toggle.isChecked(),this::refreshRateSwitch);
            });
            panel.watch(toggle,this::refreshRateSwitch);
        }else{
            optionSwitches.put(bit,toggle);
            toggle.setOnClickListener(v->FrameOptions.set(a,bit,toggle.isChecked()));
        }
        group.addView(row,lp(-1,-2));
    }
    private void display(ScrollView scroll,Window w){
        page.setContentView(scroll);page.show();w.setLayout(-1,-1);
        WindowInsetsController controller=w.getInsetsController();
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(controller!=null)controller.setSystemBarsAppearance(night?0:mask,mask);
    }
}
