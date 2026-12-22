package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

final class PenSettingsPreview {
    static final String PKG="com.tb371fc.pencompanion";
    static final Uri URI=Uri.parse("content://com.tb371fc.pencompanion.preview.settings");
    private final Activity a;
    private final Dialog page;
    private final boolean ko,night;
    private final int ink,muted,bg,card,line,accent;
    private Bundle state=new Bundle();
    private boolean online;
    private LinearLayout body,group;
    private FrameLayout root;
    private ScrollView scroll;

    private final String[] actions;
    private int dp(int n){return Math.round(n*a.getResources().getDisplayMetrics().density);}
    private String t(String k,String e){return ko?k:e;}
    private LinearLayout box(boolean col){
        LinearLayout v=new LinearLayout(a);v.setOrientation(col?1:0);if(!col)v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private GradientDrawable fill(int c,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));if(!night&&c==card)g.setStroke(dp(1),line);return g;
    }
    private TextView label(String s,int sz,int c,boolean med){
        TextView v=new TextView(a);v.setText(s);v.setTextSize(sz);v.setTextColor(c);
        v.setTypeface(Typeface.create(med?"sans-serif-medium":"sans-serif",0));v.setIncludeFontPadding(false);
        v.setLineSpacing(dp(2),1);return v;
    }
    PenSettingsPreview(Activity activity){
        a=activity;ko="ko".equals(a.getResources().getConfiguration().getLocales().get(0).getLanguage());
        night=(a.getResources().getConfiguration().uiMode&48)==32;
        bg=night?0xff151922:0xffeef2f7; ink=night?0xfff4f6fc:0xff0f172a; muted=night?0xffb0bbce:0xff475569;
        card=night?0xff202632:Color.WHITE;line=night?0xff353d4c:0xffd6dfec;accent=night?0xff99dfd6:0xff006c6b;
        actions=new String[]{t("동작 없음","None"),t("빠른 메뉴","Quick menu"),t("새 노트","New note"),t("모든 노트","All notes")};
        page=new Dialog(a,android.R.style.Theme_DeviceDefault_NoActionBar){
            @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&body!=null)refresh();}
        };
    }
    private boolean trusted(){
        PackageManager pm=a.getPackageManager();
        ProviderInfo info=pm.resolveContentProvider(URI.getAuthority(),0);
        return info!=null&&PKG.equals(info.packageName)&&pm.checkSignatures(a.getPackageName(),PKG)==PackageManager.SIGNATURE_MATCH;
    }
    private Bundle call(String method,String key,Bundle input){
        try{if(trusted())return a.getContentResolver().call(URI,method,key,input);}catch(RuntimeException ignored){}
        return null;
    }
    private void refresh(){
        Bundle b=call("get",null,null); online=b!=null&&b.getBoolean("ok",false);
        state=online?b:new Bundle(); render();
    }
    private void save(String key,Object value){
        Bundle input=new Bundle();
        if(value instanceof Boolean)input.putBoolean("value",(Boolean)value);else input.putInt("value",(Integer)value);
        Bundle b=call("set",key,input);refresh();
        if(b==null||!b.getBoolean("ok")||!online||!value.equals(state.get(key)))
            Toast.makeText(a,t("설정을 저장하지 못했습니다. 펜 앱과 권한을 확인하세요.","Could not save. Check Pen Companion and permissions."),Toast.LENGTH_SHORT).show();
    }
    private void section(String title){
        TextView v=label(title,14,accent,true);v.setPadding(dp(13),dp(20),0,dp(9));v.setAccessibilityHeading(true);body.addView(v);
        group=box(true);group.setBackground(fill(card,23));group.setClipToOutline(true);body.addView(group,-1,-2);
    }
    private LinearLayout row(String title,String sub,boolean enabled){
        if(group.getChildCount()>0){View hr=new View(a);hr.setBackgroundColor(line);LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,1);l.leftMargin=l.rightMargin=dp(20);group.addView(hr,l);}
        LinearLayout v=box(false);v.setPadding(dp(21),dp(13),dp(21),dp(13));v.setMinimumHeight(dp(60));v.setFocusable(enabled);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x245d91cf),null,fill(Color.WHITE,0)));
        LinearLayout ll=box(true);ll.setPadding(0,0,dp(14),0);ll.addView(label(title,16,ink,true));
        if(sub!=null&&!sub.isEmpty()){TextView n=label(sub,13,muted,false);n.setPadding(0,dp(4),0,0);ll.addView(n);}
        v.addView(ll,new LinearLayout.LayoutParams(0,-2,1));v.setEnabled(enabled);if(!enabled)v.setAlpha(.5f);group.addView(v,-1,-2);return v;
    }
    private void toggle(String key,String title,String sub){
        boolean on=state.getBoolean(key);LinearLayout v=row(title,sub,online);
        Switch sw=new Switch(a);sw.setChecked(on);sw.setClickable(false);sw.setFocusable(false);sw.setEnabled(online);
        sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setContentDescription(title);v.setStateDescription(on?t("켜짐","On"):t("꺼짐","Off"));v.addView(sw);
        if(online)v.setOnClickListener(q->save(key,!on));
    }
    private void link(String title,String sub,Runnable action){
        LinearLayout v=row(title,sub,true);v.addView(label("›",25,muted,false));v.setOnClickListener(q->action.run());
    }
    private void select(String key,String name,String[] options,boolean enabled){
        int current=state.getInt(key,0);if(current<0||current>=options.length)current=0;
        final int pre=current;
        LinearLayout v=row(name,null,enabled);v.addView(label(online?options[pre]+"   ›":"—",15,accent,true));
        if(enabled)v.setOnClickListener(q->OtaPicker.show(a,q,name,options,pre,i->save(key,i)));
    }
    private void open(Intent i){
        try{a.startActivity(i);}catch(RuntimeException ex){Toast.makeText(a,t("이 화면을 열 수 없습니다.","Unavailable on this device."),Toast.LENGTH_SHORT).show();}
    }
    private final String[] previewStates={"connecting","connected","in_use","charging","charged"};
    private String previewTitle(int i){
        switch(i){
            case 0:return t("펜 연결 중","Connecting pen");
            case 1:return t("펜 연결됨","Pen connected");
            case 2:return t("펜 사용 중","Pen in use");
            case 3:return t("펜 충전 중","Pen charging");
            default:return t("펜 충전 완료","Pen fully charged");
        }
    }
    private void choosePreview(int style){
        String[] options=new String[previewStates.length];
        for(int i=0;i<options.length;i++)options[i]=previewTitle(i);
        OtaPicker.show(a,page.getWindow().getDecorView(),style==1?t("ZUI 상태 배너 시험","Test ZUI status banner"):t("One UI 상태 배너 미리보기","Preview One UI status banner"),options,-1,i->preview(i,style));
    }
    private void preview(int i,int style){
        if(online&&state.getBoolean("overlay")){
            Bundle options=new Bundle();options.putString("status",previewStates[i]);options.putInt("style",style);
            Bundle b=call("preview",null,options);
            if(b!=null&&b.getBoolean("ok"))return;
        }
        Toast.makeText(a,t("미리보기를 표시하지 못했습니다. 상태 배너와 다른 앱 위 표시 설정을 확인하세요.",
                "Couldn't show the banner. Check the status banner and display-over-other-apps settings."),
                Toast.LENGTH_LONG).show();
    }
    private final Handler lossHandler = new Handler(Looper.getMainLooper());
    private int lossPollRemain;
    private final Runnable lossPoll = this::pollLoss;
    private void pollLoss(){
        if(!page.isShowing())return;
        refresh();
        if(lossPollRemain-->0 && "pending".equals(state.getString("penLossTestState")))
            lossHandler.postDelayed(lossPoll,400);
    }
    private boolean lossTestAvailable(){
        return online&&state.getBoolean("penLossTestAvailable")&&state.containsKey("penLossTestState")&&"ranchu".equals(Build.HARDWARE)
            &&(Build.MODEL.startsWith("sdk_gphone")||Build.PRODUCT.startsWith("sdk_gphone"));
    }
    private String lossStatus(){
        switch(state.getString("penLossTestState","idle")){
            case "pending": return t("재연결을 기다리는 중","Waiting for reconnect");
            case "notified": return t("시험 알림 게시됨","Test notification posted");
            case "suppressed": return t("시험 조건에 따라 알림 안 보냄","Test condition suppressed the alert");
            case "notification_blocked": return t("지금은 시험 알림을 표시할 수 없음. 잠금 상태 또는 알림 설정을 확인하세요.","Test alert unavailable. Check lock state and notification settings.");
            default:return t("시험 대기","Ready");
        }
    }
    private void runLossTest(String scenario){
        Bundle b=call("penLossTest",scenario,null);
        lossHandler.removeCallbacks(lossPoll);
        lossPollRemain=25;
        pollLoss();
        if(b==null||!b.getBoolean("ok"))
            Toast.makeText(a,t("시험을 실행할 수 없습니다.","Could not start the test."),Toast.LENGTH_SHORT).show();
    }
    private void chooseLossTest(){
        if(!lossTestAvailable())return;
        String[] keys={"unexpected","same_reconnect","other_reconnect","normal_disconnect","pen_button",
                       "bluetooth_off","unpaired","low_voltage","firmware_update","unknown","duplicate"};
        String[] labels={t("예상치 못한 연결 끊김","Unexpected disconnect"),
                         t("같은 펜이 2초 안에 다시 연결","Same pen reconnects within 2 seconds"),
                         t("다른 펜이 다시 연결","A different pen reconnects"),
                         t("정상 연결 해제","Normal disconnect"),
                         t("펜 버튼에 의한 연결 해제","Pen button disconnect"),
                         t("블루투스 끄기","Bluetooth turned off"),
                         t("페어링 해제","Unpaired"),
                         t("펜 배터리 전압 낮음","Low pen battery voltage"),
                         t("펌웨어 업데이트","Firmware update"),
                         t("해제 사유 알 수 없음","Unknown reason"),t("중복 해제 신호","Duplicate disconnect signal")};
        OtaPicker.show(a,page.getWindow().getDecorView(),t("에뮬레이터 분실 방지 시험","Emulator pen loss test"),labels,-1,i->runLossTest(keys[i]));
    }
    private void addLossSection(){
        if(!online||!state.containsKey("penLossLiveSupported"))return;
        section(t("분실 방지","Pen loss protection"));
        if(state.getBoolean("penLossLiveSupported")){
            toggle("penLossEnabled",t("분실 방지 알림","Pen loss warning"),null);
        }else{
            row(t("분실 방지 알림","Pen loss warning"),
                t("이 ROM에서 순정과 같은 감지 신호가 확인되지 않아 실제 경고는 켤 수 없습니다.",
                  "Live warnings are unavailable because the stock detection signal isn't verified on this ROM."),false);
        }
        if(lossTestAvailable()){
            link(t("분실 방지 시험","Test pen loss warning"),
                t("에뮬레이터에서만 실행. 실제 펜과 연결 상태는 바뀌지 않습니다.",
                  "Emulator only. Does not change a real pen or its connection."),this::chooseLossTest);
            row(t("시험 결과","Test result"),lossStatus(),true);
            if("pending".equals(state.getString("penLossTestState"))){
                link(t("시험 취소","Cancel test"),null,()->runLossTest("cancel"));
            }
            if("notification_blocked".equals(state.getString("penLossTestState"))){
                link(t("펜 앱 알림 설정","Pen notification settings"),null,
                    ()->open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,PKG)));
            }
        }
    }
    void show(){
        root=new FrameLayout(a);root.setBackgroundColor(bg);root.setFitsSystemWindows(true);
        scroll=new ScrollView(a);scroll.setFillViewport(true);
        body=box(true);body.setPadding(dp(20),dp(10),dp(20),dp(38));
        FrameLayout wrapper=new FrameLayout(a);wrapper.addView(body,new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER_HORIZONTAL));
        scroll.addView(wrapper,-1,-2);root.addView(scroll,-1,-1);
        wrapper.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{int width=Math.min(dp(800),r-l);if(width>0&&body.getLayoutParams().width!=width){ViewGroup.LayoutParams lp=body.getLayoutParams();lp.width=width;body.setLayoutParams(lp);}});
        page.setOnDismissListener(d->lossHandler.removeCallbacks(lossPoll));page.setContentView(root);page.show();
        Window win=page.getWindow();win.setLayout(-1,-1);win.setStatusBarColor(bg);win.setNavigationBarColor(bg);
        WindowInsetsController ic=win.getInsetsController();int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(ic!=null)ic.setSystemBarsAppearance(night?0:mask,mask);
        refresh();
    }
    private void render(){
        int y=scroll.getScrollY(); body.removeAllViews();
        LinearLayout top=box(false);TextView back=label("‹",36,ink,false);back.setGravity(Gravity.CENTER);back.setContentDescription(t("뒤로","Back"));
        OtaSurface.control(back,t("뒤로","Back"),night);back.setOnClickListener(v->page.dismiss());top.addView(back,dp(48),dp(48));TextView hd=label(t("펜 설정","Pen settings"),22,ink,true);
        OtaSurface.header(hd,night);hd.setPadding(dp(12),0,0,0);top.addView(hd,new LinearLayout.LayoutParams(0,-2,1));
        TextView reload=label(t("새로고침","Refresh"),14,accent,true);reload.setGravity(Gravity.CENTER);reload.setOnClickListener(v->refresh());top.addView(reload,dp(92),dp(48));body.addView(top);
        LinearLayout cardView=box(false);cardView.setPadding(dp(22),dp(19),dp(22),dp(19));
        GradientDrawable band=new GradientDrawable(GradientDrawable.Orientation.TL_BR,night?new int[]{0xff20314a,0xff173b3b}:new int[]{0xffdceaff,0xffd9f5ef});band.setCornerRadius(dp(25));cardView.setBackground(band);
        LinearLayout info=box(true);boolean linked=state.getBoolean("connected");int level=state.getInt("level",-1);
        info.addView(label(online?(linked?t("펜 연결됨","Pen connected"):t("연결된 펜 없음","No pen connected")):t("펜 앱 연결 필요","Pen Companion unavailable"),20,ink,true));
        TextView status=label(online?(linked&&level>=0&&level<=100?t("배터리 ","Battery ")+level+"%":t("배터리 정보 없음","Battery unavailable")):t("호환되는 펜 앱을 확인하세요.","Check your Pen Companion version."),14,muted,false);
        status.setPadding(0,dp(5),0,0);info.addView(status);cardView.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView sample=label(t("One UI 배너 미리보기","Preview One UI banner"),14,accent,true);sample.setPadding(dp(14),dp(13),dp(14),dp(13));sample.setBackground(fill(night?0xff203f42:0xeeffffff,24));sample.setOnClickListener(v->choosePreview(0));cardView.addView(sample);body.addView(cardView,-1,-2);
        section(t("연결 알림","Connection alerts"));toggle("banner",t("연결 배너","Connection banner"),t("펜이 연결될 때 화면 위에 표시","Show when a pen connects"));
        row(t("One UI 상태 배너","One UI status banner"),t("기존 화면 배너 · 소리 없음","Existing on-screen banner · Silent"),online);
        if(online&&state.getBoolean("zuiOverlayAvailable")&&state.getBoolean("zuiOverlayTestOnly")) {
            link(t("ZUI 순정 리소스 미리보기","Preview stock ZUI assets"),
                t("에뮬레이터 시험 · 순정 외형 일치 미검증 · 실제 펜 상태는 바뀌지 않음",
                  "Emulator test only. Stock appearance not verified. Live pen state is unchanged."),
                ()->choosePreview(1));
        } else {
            row(t("ZUI 순정 리소스 미리보기","Preview stock ZUI assets"),
                t("이 환경에서는 시험을 사용할 수 없습니다.","Not available in this environment."),false);
        }
        toggle("notification",t("상태 알림","Persistent notification"),t("알림창에 펜 상태 표시","Show pen status in notifications"));
        link(t("다른 앱 위에 표시","Display over other apps"),state.getBoolean("overlay")?t("허용됨","Allowed"):t("시스템 배너와 빠른 메뉴에 필요","Needed for system banners and the floating menu"),()->open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+PKG))));
        addLossSection();
        section(t("빠른 메뉴","Quick menu"));toggle("menu",t("펜 빠른 메뉴","Floating pen menu"),state.getBoolean("overlay")?"":t("다른 앱 위에 표시 권한이 필요합니다.","Requires display over other apps."));
        select("style",t("빠른 패널 스타일","Quick panel style"),new String[]{"One UI","ZUI"},online);
        toggle("newNote",t("새 노트","New note"),null);toggle("allNotes",t("모든 노트","All notes"),null);toggle("capture",t("화면 캡처","Screen capture"),null);
        toggle("jot",t("간편 메모","Easy Jot"),t("실행할 때 화면 캡처 동의를 요청합니다.","Screen capture consent is requested when used."));
        section(t("원격 버튼","Remote button"));toggle("custom",t("버튼 동작 직접 설정","Customize button actions"),null);
        for(int i=1;i<=3;i++)select("click"+i,ko?i+"회 누르기":i+(i==1?" press":" presses"),actions,online&&state.getBoolean("custom"));
        link(t("접근성 설정","Accessibility settings"),state.getBoolean("accessibility")?t("사용 중","On"):t("원격 버튼을 사용하려면 펜 서비스를 켜세요.","Enable the pen service to use remote buttons."),()->open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        section(t("추가 설정","More"));link(t("펜 앱 열기","Open Pen Companion"),t("펜 선택 · 노트 앱 · 바로가기","Select pen, notes app and shortcuts"),()->open(new Intent().setClassName(PKG,PKG+".MainActivity")));
        scroll.post(()->scroll.scrollTo(0,y));
    }
}
