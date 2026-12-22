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
    private FaceScorePanel face;
    private final RegionPicker[] regions=new RegionPicker[RegionPicker.Field.values().length];
    private DeviceSettingsPage regionPage;
    private DeviceSettingsPage frames;
    private android.util.SparseArray<Switch> optionSwitches;
    private Switch rateSwitch;
    private TextView rateDetail;
    private int touchX, touchY;
    private View tappedRow;
    private final Dialog page;
    private final int ink,muted,bg,card,rule,accent;
    private final boolean night;
    private LinearLayout body,group;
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
                        c.drawRoundRect(9,11,31,27,3,3,p);c.drawLine(16,31,24,31,p);c.drawLine(20,27,20,31,p);break;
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
        if(id>=11 && id<11+regions.length)regions[id-11]=new RegionPicker(a,this,summary,RegionPicker.Field.values()[id-11]);
        if (id==6) memorySummary=summary;
        if (id==8) panel.bind(summary);
        
        summary.setPadding(0,dp(5),0,0);label.addView(summary);
        row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        if(id==10 && !limited){
            Switch sw=new Switch(a);
            sw.setFocusable(false);
            dex=new DexPanel(a,this,summary,sw);
            row.addView(sw,lp(-2,-2));
        }else{
            TextView arrow=type(limited?"ⓘ":"›",limited?19:24,muted,false);arrow.setImportantForAccessibility(2);row.addView(arrow);
        }
        group.addView(row,lp(-1,-2));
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
        if(frames!=null){frames.close();frames=null;panel.refresh();}
        if(face!=null){face.dismiss();face=null;}
        if(regionPage!=null){regionPage.close();regionPage=null;}
        for(RegionPicker r:regions)if(r!=null)r.dismiss();
    }
    boolean isOpen(){return page.isShowing();}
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
        if(owner)item(10,0xff5265ca,DexModeActivity.label(a),DexModeActivity.reboot(a));
        if(owner)item(5,0xffcf5175,t("photo"),t("photo_hint"));
        heading(t("performance"));
        if(owner)item(17,0xff3065ca,frameText(0),frameText(1));
        item(6,0xff3e8e62,t("memory"),mem);
        heading(PatchView.t(a,"pv_section"));
        item(9,0xff3464bf,PatchView.t(a,"pv_title"),PatchView.t(a,"pv_hint"));
        display(scroll,w);
        smart.query(null,null);
        if(dex!=null)dex.query(null);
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
