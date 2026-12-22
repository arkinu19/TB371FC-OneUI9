package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.KeyguardManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.UserManager;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import static com.idm.fotaagent.enabler.ui.userinit.FaceScoreText.*;

final class FaceScorePanel {
    private static final Executor IO=Executors.newSingleThreadExecutor();
    // Service command names are omitted from the public source.
    private static final String CHANGE="",ERASE="";
    private final Activity a;
    private final boolean night;
    private final Locale locale;
    private Dialog page;
    private AlertDialog confirm;
    private LinearLayout controls,history;
    private TextView status;
    private int generation;
    private boolean busy;

    FaceScorePanel(Activity activity){
        a=activity;
        night=OtaSurface.night(a);
        locale=a.getResources().getConfiguration().getLocales().get(0);
    }
    private boolean available(){
        try{
            UserManager u=a.getSystemService(UserManager.class);
            KeyguardManager k=a.getSystemService(KeyguardManager.class);
            return !a.isFinishing() && !a.isDestroyed() && u!=null && u.isSystemUser()
                    && u.isUserUnlocked() && k!=null && !k.isDeviceLocked();
        }catch(RuntimeException e){return false;}
    }
    private int dp(int n){return OtaSurface.dp(a,n);}
    private LinearLayout box(boolean horizontal){
        LinearLayout row=new LinearLayout(a);
        row.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horizontal)row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }
    private TextView label(String value,int size,boolean bold){
        TextView v=new TextView(a);
        v.setTextSize(size);v.setText(value);v.setTextColor(bold?OtaSurface.ink(night):OtaSurface.muted(night));
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        v.setPadding(0,dp(4),0,dp(4));return v;
    }
    private TextView button(String value,Runnable click){
        TextView v=label(value,15,true);v.setTextColor(OtaSurface.accent(night));
        OtaSurface.control(v,null,night);
        v.setGravity(Gravity.CENTER);v.setPadding(dp(8),dp(8),dp(8),dp(8));
        v.setFilterTouchesWhenObscured(true);
        v.setOnClickListener(view->click.run());return v;
    }
    private LinearLayout card(LinearLayout parent){
        LinearLayout b=box(false);b.setPadding(dp(18),dp(12),dp(18),dp(12));
        b.setBackground(OtaSurface.shape(a,OtaSurface.card(night),22,OtaSurface.border(night)));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=dp(8);parent.addView(b,params);return b;
    }
    private static void pair(LinearLayout row,View first,View second){
        row.addView(first,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1);
        params.leftMargin=OtaSurface.dp(row.getContext(),8);row.addView(second,params);
    }
    void dismiss(){
        ++generation;
        if(confirm!=null){confirm.dismiss();confirm=null;}
        if(page!=null){page.dismiss();page=null;}
        history=null;controls=null;status=null;
    }
    void show(){
        if(!available() || (page!=null && page.isShowing()))return;
        Dialog dialog=new Dialog(a,android.R.style.Theme_DeviceDefault_NoActionBar);
        page=dialog;
        Window window=dialog.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setBackgroundDrawable(new ColorDrawable(OtaSurface.page(night)));
        LinearLayout root=box(false);
        root.setOnApplyWindowInsetsListener((v,in)->{
            Insets bars=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return in;
        });
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int inset=Math.max(dp(18),(r-l-root.getPaddingLeft()-root.getPaddingRight()-dp(644))/2);
            for(int i=0;i<root.getChildCount();++i){
                View child=root.getChildAt(i);
                if(child.getPaddingLeft()!=inset)child.setPadding(inset,dp(10),inset,dp(10));
            }
        });
        LinearLayout top=box(true);
        TextView back=button("‹",this::dismiss);back.setTextSize(30);
        back.setContentDescription(QaLocale.get(locale,"back"));
        top.addView(back,dp(48),dp(48));back.setPadding(0,0,0,0);
        TextView title=label(TITLE.get(a),22,true);OtaSurface.header(title,night);
        title.setPadding(dp(12),0,0,0);top.addView(title);
        root.addView(top,-1,-2);
        ScrollView scroll=new ScrollView(a);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=box(false);scroll.addView(body,-1,-2);
        controls=box(false);body.addView(controls);
        status=label("",14,false);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        body.addView(status);
        body.addView(button(REFRESH.get(a),()->query("",0)));
        history=box(false);body.addView(history);
        dialog.setContentView(root);
        dialog.setOnDismissListener(d->{if(page==dialog)dismiss();});
        dialog.show();window.setLayout(-1,-1);
        WindowInsetsController bars=window.getInsetsController();
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if(bars!=null)bars.setSystemBarsAppearance(night?0:mask,mask);
        busy=false;query("",0);
    }

    private static final class Attempt {
        final long time;
        final int original,score,threshold;
        final FaceScoreText result;
        Attempt(String line)throws IOException{
            String[] p=line.split(" ",-1);
            if(p.length!=6)throw new IOException();
            time=Long.parseLong(p[0]);
            original=Integer.parseInt(p[2]);score=Integer.parseInt(p[3]);
            threshold=limit(p[4]);
            int comparisons=Integer.parseInt(p[5]);
            switch(p[1]){
                case "ok": result=PASS;break;
                case "low": result=FAIL;break;
                case "no_face": result=NO_FACE;break;
                case "quality": result=QUALITY;break;
                case "camera": result=CAMERA;break;
                case "cancel": result=CANCEL;break;
                case "changed": result=CHANGED;break;
                case "storage": result=STORAGE;break;
                case "empty": result=EMPTY;break;
                case "callback": result=CALLBACK;break;
                case "timeout": result=TIMEOUT;break;
                case "error": result=OTHER;break;
                default: throw new IOException();
            }
            if(time<0 || comparisons<0 || (comparisons==0?
                    original!=-1 || score!=-1 || result==PASS || result==FAIL:
                    original<0 || score<0 || original>1000000 || score>1000000))throw new IOException();
        }
    }
    // Selectable range. Older history rows may still show 0.60..0.77.
    private static final int LOWEST=78,HIGHEST=90;
    private static int limit(String value)throws IOException{
        int n=Integer.parseInt(value);
        if(n<60 || n>90)throw new IOException();
        return n;
    }
    private static final class Report {
        final int current;
        final ArrayList<Attempt> attempts=new ArrayList<>();
        final int[] ok=new int[31],low=new int[31];
        Report(String text)throws IOException{
            String[] lines=text.split("\n");
            if(lines.length<1 || lines.length>101 || !lines[0].matches("FACE [0-9]{2}"))throw new IOException();
            current=limit(lines[0].substring(5));
            if(current<LOWEST)throw new IOException();
            for(int i=lines.length-1;i>=1;--i){
                Attempt item=new Attempt(lines[i]);
                attempts.add(item);
                if(item.result==PASS)++ok[item.threshold-60];
                if(item.result==FAIL)++low[item.threshold-60];
            }
        }
    }
    private static Report request(String suffix)throws Exception{
        // The privileged service exchange is omitted from the public source.
        throw new IOException("NOT_CONFIGURED");
    }
    private boolean active(int token){
        return generation==token && page!=null && page.isShowing() && available();
    }
    private void query(String suffix,int target){
        if(busy || !active(generation))return;
        busy=true;
        int token=++generation;
        controls.removeAllViews();history.removeAllViews();status.setText(WAIT.get(a));
        IO.execute(()->{
            Report report=null;boolean ok=false;
            try{
                report=request(suffix);
                ok=target==0 || report.current==target;
                if(!ok)report=request("");
            }catch(Exception failed){
                if(!suffix.isEmpty())try{report=request("");}catch(Exception ignored){}
            }
            Report value=report;boolean success=ok;
            a.runOnUiThread(()->{
                if(token!=generation)return;
                busy=false;
                if(!active(token)){dismiss();return;}
                status.setText(success?"":ERROR.get(a));
                if(value!=null)render(value);
            });
        });
    }
    private String level(int value){return String.format(locale,"%.2f",value/100.0);}
    private String score(int value){return String.format(locale,"%.6f",value/1000000.0);}
    private void ask(FaceScoreText action,String message,Runnable yes){
        int token=generation;
        if(!active(token) || busy || (confirm!=null && confirm.isShowing()))return;
        confirm=OtaSurface.dialog(a).setTitle(action.get(a)).setMessage(message)
            .setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(action.get(a),(dlg,id)->{if(active(token))yes.run();}).create();
        confirm.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        confirm.show();
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }
    private void save(int old,int value){
        if(value==old || value<LOWEST || value>HIGHEST)return;
        int token=generation;
        Runnable apply=()->{if(active(token))query(CHANGE,value);};
        if(value<old){
            ask(LOWER,level(old)+" → "+level(value)+"\n\n"+WARNING.get(a),
                ()->FaceCredential.confirm(a,apply));
        }else apply.run();
    }
    private void render(Report r){
        LinearLayout box=card(controls);
        box.addView(label(CURRENT.get(a)+"   "+level(r.current),17,true));
        TextView selected=label("",16,true);
        selected.setTextColor(OtaSurface.accent(night));selected.setGravity(Gravity.CENTER);
        box.addView(selected);
        SeekBar scale=new SeekBar(a);
        scale.setMax(HIGHEST-LOWEST);scale.setProgress(r.current-LOWEST);scale.setKeyProgressIncrement(1);
        scale.setContentDescription(LIMIT.get(a));scale.setFilterTouchesWhenObscured(true);
        box.addView(scale,-1,dp(48));
        LinearLayout range=box(true);
        TextView end=label(level(HIGHEST),14,false);end.setGravity(Gravity.END);
        pair(range,label(level(LOWEST),14,false),end);box.addView(range);
        box.addView(label(WARNING.get(a),14,false));
        LinearLayout buttons=box(true);
        TextView reset=button(RESET.get(a)+" · "+level(80),()->{
            scale.setProgress(80-LOWEST);
            save(r.current,80);
        });
        TextView apply=button(APPLY.get(a),()->save(r.current,LOWEST+scale.getProgress()));
        pair(buttons,reset,apply);box.addView(buttons);
        Runnable update=()->{
            int next=LOWEST+scale.getProgress();
            selected.setText(LIMIT.get(a)+"   "+level(next));
            scale.setStateDescription(level(next));
            apply.setEnabled(next!=r.current);apply.setAlpha(apply.isEnabled()?1f:.45f);
        };
        scale.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int p,boolean user){update.run();}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        update.run();

        TextView h=label(HISTORY.get(a),17,true);
        h.setPadding(0,dp(20),0,dp(6));h.setAccessibilityHeading(true);history.addView(h);
        if(r.attempts.isEmpty()){history.addView(label(NONE.get(a),15,false));return;}
        LinearLayout stats=card(history);
        stats.addView(label(NOTE.get(a),14,false));
        for(int i=0;i<r.ok.length;i++){
            int count=r.ok[i]+r.low[i];
            if(count==0)continue;
            stats.addView(label(level(60+i)+"   ·   "+STATS.get(a)+"   "+count,15,true));
            stats.addView(label(String.format(locale,"%s  %d  (%.1f%%)    ·    %s  %d  (%.1f%%)",
                PASS.get(a),r.ok[i],100.0*r.ok[i]/count,FAIL.get(a),r.low[i],100.0*r.low[i]/count),14,false));
        }
        stats.addView(button(CLEAR.get(a),()->ask(CLEAR,QUESTION.get(a),()->query(ERASE,0))));
        java.text.DateFormat date=java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.SHORT,java.text.DateFormat.MEDIUM,locale);
        for(Attempt item:r.attempts){
            LinearLayout row=card(history);
            row.addView(label(item.result.get(a)+"    ·    "+date.format(new Date(item.time)),15,true));
            String scores=item.score<0 ? NO_SCORE.get(a) :
                RAW.get(a)+" "+score(item.original)+"    ·    "+FINAL.get(a)+" "+score(item.score);
            row.addView(label(scores+"    ·    "+LIMIT.get(a)+" "+level(item.threshold),14,false));
        }
    }
}
