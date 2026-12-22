package com.idm.fotaagent.enabler.ui.userinit;

import android.content.Context;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.TextView;
import java.util.Locale;

/** Shares the installer’s first-unlock clock. Expiry never starts a download, write or reboot. */
final class KernelCountdown extends TextView {
    private final boolean showReady;
    private java.util.function.IntConsumer progress;
    void large(java.util.function.IntConsumer update){
        progress=update;
        setTextDirection(TEXT_DIRECTION_LTR);
        setSingleLine(true);
        setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        setFontFeatureSettings("tnum");
        setAutoSizeTextTypeUniformWithConfiguration(30,74,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        refresh();
    }
    private static volatile long base=-1;
    private int attempts=0;
    private boolean loading;
    private final Runnable query=this::load;
    private void load(){
        if(!isAttachedToWindow()||base>=0||loading)return;
        loading=true;
        new Thread(()->{
            try{long value=KernelClient.unlockBase();if(value>=0&&value<=SystemClock.elapsedRealtime())base=value;}
            catch(Exception ignored){}
            post(()->{
                loading=false;
                if(!isAttachedToWindow())return;
                refresh();
                if(base<0){
                    if(++attempts<6)postDelayed(query,2000);
                    else if(progress!=null){progress.accept(-1);postDelayed(query,10000);}
                }
            });
        },"unlock-time").start();
    }
    private final Runnable repaint=this::refresh;
    KernelCountdown(Context c,int color,boolean showReady){
        super(c);
        this.showReady=showReady;
        setGravity(Gravity.CENTER);
        setTextColor(color);
        setTextSize(14);
        setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        int p=Math.round(9*c.getResources().getDisplayMetrics().density);
        setPadding(p,p,p,p);
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_NONE);
        refresh();
    }
    private void refresh(){
        removeCallbacks(repaint);
        if(base<0){
            if(progress!=null){setText("--:--");setVisibility(VISIBLE);}
            else setVisibility(GONE);
            return;
        }
        long ms=SystemClock.elapsedRealtime()-base;
        Locale lang=getResources().getConfiguration().getLocales().get(0);
        int seconds=(int)Math.max(0L,(120999L-ms)/1000L);
        String line=progress==null?BootTime.label(ms,lang,showReady):
            String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60);
        if(progress!=null)progress.accept(seconds);
        setText(line);
        setVisibility(line.isEmpty()?GONE:VISIBLE);
        if(ms<120000L&&isAttachedToWindow())postDelayed(repaint,1000L-ms%1000L);
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();refresh();load();}
    @Override protected void onDetachedFromWindow(){removeCallbacks(repaint);removeCallbacks(query);super.onDetachedFromWindow();}
}
