package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.JSONObject;

/** Shared in-app reading surface for public notices and update feeds. */
final class OtaFeedPanel {
    final Activity host;
    final Dialog dialog;
    final int mode;
    final boolean night;
    private final LinearLayout cards,footer;
    private final ScrollView scroll;
    private final TextView title,back;
    private final String heading;
    private List<JSONObject> entries;
    private int listY;
    private int render;
    private boolean detail;
    private int dp(int v){return OtaSurface.dp(host,v);}
    private int ink(){return OtaSurface.ink(night);}
    private int muted(){return OtaSurface.muted(night);}
    private Locale locale(){return host.getResources().getConfiguration().getLocales().get(0);}
    private String word(String ko,String en,String ja,String cn,String tw,String vi,String ru){return QaLocale.text(locale(),ko,en,ja,cn,tw,vi,ru);}
    private LinearLayout column(){LinearLayout v=new LinearLayout(host);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private TextView text(String value,int size,int color,boolean bold){
        TextView v=new TextView(host);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        v.setLineSpacing(dp(3),1);return v;
    }
    OtaFeedPanel(Activity activity,int feedMode){
        host=activity;mode=feedMode;night=OtaSurface.night(host);
        heading=OtaPublicFeed.label(host,mode==0?8:mode==1?9:2);
        dialog=new Dialog(host,android.R.style.Theme_DeviceDefault_Dialog_NoActionBar){
            @Override public void onBackPressed(){navigateBack();}
        };
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOwnerActivity(host);
        LinearLayout frame=column();frame.setPadding(dp(16),dp(10),dp(16),dp(12));
        frame.setBackground(OtaSurface.shape(host,OtaSurface.page(night),28,OtaSurface.border(night)));
        frame.setClipToOutline(true);
        LinearLayout header=new LinearLayout(host);header.setGravity(Gravity.CENTER_VERTICAL);
        back=text("‹",32,ink(),false);back.setGravity(Gravity.CENTER);
        OtaSurface.control(back,QaLocale.get(locale(),"back"),night);
        back.setOnClickListener(v->navigateBack());
        header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));back.setVisibility(View.GONE);
        title=text(heading,22,ink(),true);OtaSurface.header(title,night);
        title.setPadding(dp(10),0,dp(10),0);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView close=text("×",26,ink(),false);close.setGravity(Gravity.CENTER);
        OtaSurface.control(close,word("닫기","Close","閉じる","关闭","關閉","Đóng","Закрыть"),night);
        close.setOnClickListener(v->dialog.dismiss());
        header.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));
        frame.addView(header,new LinearLayout.LayoutParams(-1,-2));
        scroll=new ScrollView(host);scroll.setFillViewport(false);scroll.setAccessibilityPaneTitle(heading);
        cards=column();cards.setPadding(0,dp(8),0,dp(8));scroll.addView(cards,new FrameLayout.LayoutParams(-1,-2));
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        footer=new LinearLayout(host);footer.setGravity(Gravity.END);
        if(host.getResources().getConfiguration().fontScale>=1.3f||host.getResources().getConfiguration().screenWidthDp<385)
            footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(0,dp(8),0,0);
        frame.addView(footer,new LinearLayout.LayoutParams(-1,-2));footer.setVisibility(View.GONE);
        dialog.setContentView(frame);
    }
    void show(){
        Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));OtaSurface.panel(w,host);
        status(OtaPublicFeed.label(host,10));dialog.show();
        android.graphics.Rect bounds=host.getWindowManager().getCurrentWindowMetrics().getBounds();
        w.setLayout(Math.max(1,Math.min(dp(640),bounds.width()-dp(18))),Math.max(1,Math.min(dp(720),bounds.height()-dp(60))));
        dialog.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::navigateBack);
    }
    boolean active(){return dialog.isShowing()&&!host.isFinishing()&&!host.isDestroyed();}
    private LinearLayout card(){
        LinearLayout v=column();v.setPadding(dp(16),dp(13),dp(16),dp(13));
        v.setBackground(OtaSurface.shape(host,OtaSurface.card(night),20,OtaSurface.border(night)));
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,-2);size.bottomMargin=dp(9);
        cards.addView(v,size);return v;
    }
    void status(String value){
        cards.removeAllViews();footer.removeAllViews();footer.setVisibility(View.GONE);
        card().addView(text(value,15,ink(),false));
    }
    void list(List<JSONObject> rows){entries=rows;renderList();}
    private void renderList(){
        render++;detail=false;
        title.setText(heading);scroll.setAccessibilityPaneTitle(heading);back.setVisibility(View.GONE);
        cards.removeAllViews();footer.removeAllViews();footer.setVisibility(View.GONE);
        if(mode==2)warning(OtaPublicFeed.label(host,3));
        if(entries==null||entries.isEmpty())card().addView(text(OtaPublicFeed.label(host,6),15,ink(),false));
        else for(JSONObject row:entries){
            String name=titleOf(row),date=dateOf(row);LinearLayout entry=card();
            TextView tv=text(name,17,ink(),true);tv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);entry.addView(tv,new LinearLayout.LayoutParams(-1,-2));
            if(!date.isEmpty()){TextView ts=text(date,13,muted(),false);ts.setPadding(0,dp(3),0,0);ts.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);entry.addView(ts);}
            entry.setMinimumHeight(dp(56));entry.setForeground(new RippleDrawable(ColorStateList.valueOf(0x335478B9),null,
                OtaSurface.shape(host,Color.WHITE,20,0)));
            entry.setFocusable(true);
            entry.setContentDescription(date.isEmpty()?name:date+" · "+name);
            entry.setOnClickListener(v->{listY=scroll.getScrollY();openRow(row);});
        }
        scroll.post(()->{if(!detail)scroll.scrollTo(0,listY);});
    }
    private void warning(String value){
        TextView w=text(value,14,ink(),true);card().addView(w);
    }
    private String titleOf(JSONObject j){return OtaPublicFeed.localized(j,mode==0?"title":"version_name",OtaPublicFeed.lang(host));}
    private static String dateOf(JSONObject j){return j.optString("release_date",j.optString("published_at"));}
    private void navigateBack(){if(detail)renderList();else dialog.dismiss();}
    private void openRow(JSONObject row){
        detail=true;
        String name=titleOf(row),date=dateOf(row);
        title.setText(heading);scroll.setAccessibilityPaneTitle(name);back.setVisibility(View.VISIBLE);
        cards.removeAllViews();footer.removeAllViews();
        footer.setVisibility(mode==2?View.VISIBLE:View.GONE);
        final boolean allowed=mode==2&&host instanceof UserInitEntryActivity&&((UserInitEntryActivity)host).canStartPublicTest(row);
        if(mode==2){
            warning(OtaPublicFeed.label(host,3));
            if(!allowed)warning(OtaPublicFeed.testUnavailable(host));
        }
        LinearLayout article=card();
        TextView itemTitle=text(name,21,ink(),true);
        itemTitle.setAccessibilityHeading(true);itemTitle.setPadding(0,0,0,dp(8));article.addView(itemTitle,new LinearLayout.LayoutParams(-1,-2));
        if(!date.isEmpty()){TextView ts=text(date,13,muted(),true);ts.setPadding(0,0,0,dp(12));article.addView(ts);}
        String value=OtaPublicFeed.localized(row,mode==0?"body":"changelog",OtaPublicFeed.lang(host));
        final int generation=++render;
        String display=value.isEmpty()?OtaPublicFeed.label(host,6):value;
        if(mode==0){
            LinearLayout markdown=column();
            article.addView(markdown,new LinearLayout.LayoutParams(-1,-2));
            OtaNoticeMarkdown.show(host,markdown,row,display,OtaPublicFeed.noticeRoot(),()->active()&&detail&&render==generation);
        }else{
            LinearLayout markdown=column();
            article.addView(markdown,new LinearLayout.LayoutParams(-1,-2));
            ReleaseMarkdown.bind(host,markdown,row,"",display,mode==2,()->active()&&detail&&render==generation,()->{});
        }
        if(mode==2){
            button(host.getString(android.R.string.cancel),true,this::navigateBack);
            button(OtaPublicFeed.testInstall(host),allowed,()->{
                if(host instanceof UserInitEntryActivity)OtaPublicFeed.confirmTest((UserInitEntryActivity)host,row,dialog::dismiss);
            });
        }
        scroll.scrollTo(0,0);
    }
    private void button(String label,boolean enabled,Runnable action){
        Button b=new Button(host);b.setText(label);b.setAllCaps(false);b.setMinHeight(dp(48));
        b.setEnabled(enabled);b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(footer.getOrientation()==LinearLayout.VERTICAL?-1:0,-2,
            footer.getOrientation()==LinearLayout.VERTICAL?0:1f);lp.setMargins(dp(3),0,dp(3),0);footer.addView(b,lp);
    }
}
