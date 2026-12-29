package com.idm.fotaagent.enabler.ui.userinit;

import android.app.*;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

final class PatchView {
    private static final AtomicBoolean busy=new AtomicBoolean();
    static String t(Activity a,String key){
        return OtaPatchCatalogText.get(a.getResources().getConfiguration().getLocales().get(0),key);
    }
    private static int unlockInk(boolean dark){return dark?0xffff9999:0xffb01422;}
    // Only the actionable line is red. The original confirmation stays readable.
    static CharSequence extraRestartText(Activity a,CharSequence message){
        android.text.SpannableStringBuilder text=new android.text.SpannableStringBuilder(message);
        text.append("\n\n");
        int start=text.length();
        text.append(t(a,"pv_extra_restart_unlock"));
        text.setSpan(new android.text.style.ForegroundColorSpan(unlockInk(OtaSurface.night(a))),
            start,text.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),
            start,text.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }
    static void start(Activity a,Runnable done) {
        if(LocalDiagnosticService.active||LocalDiagnosticStore.busy||!busy.compareAndSet(false,true)){
            done.run();OtaSurface.dialog(a).setMessage(t(a,"pv_busy")).setPositiveButton(android.R.string.ok,null).show();return;
        }
        AlertDialog wait=OtaSurface.dialog(a).setTitle(t(a,"pv_title")).setMessage(t(a,"pv_running")).setCancelable(false).show();
        new Thread(()->{
            JSONObject status;
            try{
                status=OtaPatchCatalogDevice.check(a.getApplicationContext(),true);
                LocalDiagnosticSnapshot.put(status,"selinux",OtaPatchCatalogDevice.selinuxMode());
            }
            catch(RuntimeException e){status=null;}
            final JSONObject result=status;
            busy.set(false);
            a.runOnUiThread(()->{
                if(a.isFinishing()||a.isDestroyed())return;
                wait.dismiss();done.run();
                if(result==null)OtaSurface.dialog(a).setMessage(t(a,"read_failed")).setPositiveButton(android.R.string.ok,null).show();
                else new PatchView(a).show(result);
            });
        },"TB371PatchCheck").start();
    }
    final Activity a;
    final LinearLayout list;
    final boolean night;
    PatchView(Activity host){
        a=host;night=OtaSurface.night(a);
        list=new LinearLayout(a);list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(21),dp(4),dp(21),dp(14));
    }
    int dp(int x){return OtaSurface.dp(a,x);}
    String label(String k){return t(a,k);}
    TextView text(CharSequence s,int sp,int color,boolean bold){
        TextView v=new TextView(a);v.setText(s);v.setTextSize(sp);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        v.setPadding(0,dp(5),0,dp(5));return v;
    }
    void show(JSONObject data){
        ScrollView sc=new ScrollView(a);sc.addView(list);
        String state=data.optString("catalog"),header=label(state);
        int ink=OtaSurface.ink(night),muted=OtaSurface.muted(night),accent=OtaSurface.accent(night);
        list.addView(text(header.isEmpty()?label("read_failed"):header,16,ink,true));
        if("older_or_test_release".equals(data.optString("installed_ota_record"))&&"no_baseline".equals(state))
            list.addView(text(label("from_r82"),14,muted,false));
        String kind=data.optString("kernel_kind");
        if(!kind.isEmpty()){
            String kernel=label("kernel_"+("KSU".equals(kind)&&data.optBoolean("kernel_optimized")?"KSU_OPTIMIZED":kind));
            String series=data.optString("kernel_series");if(series.matches("v[1-9][0-9]{0,4}(?:[.][0-9]{1,4}){0,2}"))kernel+=" "+series.toUpperCase(java.util.Locale.ROOT);
            list.addView(text(kernel,15,ink,true));
        }
        JSONArray rows=data.optJSONArray("items");
        int count=rows==null?0:Math.min(rows.length(),OtaPatchCatalogDevice.MAX_ITEMS);
        int ok=0;
        for(int i=0;i<count;i++)if(rows.optJSONObject(i)!=null&&"match".equals(rows.optJSONObject(i).optString("result")))ok++;
        int attention=night?0xffffb590:0xffa13700;
        String mode=data.optString("selinux");
        boolean enforcing="Enforcing".equals(mode);
        if(!enforcing&&!"Permissive".equals(mode)&&!"Disabled".equals(mode))mode=label("mode_unknown");
        list.addView(text("SELinux · "+mode,15,enforcing?ink:attention,true));
        if(count>0)list.addView(text(label("match")+"  "+ok+" / "+count,18,ok==count?accent:attention,true));
        if(data.optBoolean("extra_restart_needed")){
            LinearLayout notice=new LinearLayout(a);
            notice.setOrientation(LinearLayout.VERTICAL);
            notice.setPadding(dp(14),dp(11),dp(14),dp(11));
            notice.setBackground(OtaSurface.shape(a,night?0xff3e3021:0xfffff0d5,14,night?0xff5a452c:0xffe6c891));
            int warnInk=night?0xffffda98:0xff74440b;
            TextView nt=text(label("pv_extra_restart_title"),14,warnInk,true);
            nt.setPadding(0,0,0,dp(3));
            TextView nb=text(extraRestartText(a,label("pv_extra_restart_body")),13,warnInk,false);
            nb.setPadding(0,0,0,0);
            notice.addView(nt);
            notice.addView(nb);
            LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(-1,-2);
            nlp.topMargin=dp(6);
            nlp.bottomMargin=dp(6);
            list.addView(notice,nlp);
        }
        for(int pass=0;pass<2;pass++)for(int i=0;i<count;i++){
            JSONObject row=rows.optJSONObject(i);if(row==null)continue;
            String key=row.optString("id"),r=row.optString("result");
            boolean match="match".equals(r);
            if(match!=(pass==1))continue;
            String title=label(key),value=label(r);
            String file=row.optString("display_file");
            if(title.isEmpty())title=file.isEmpty()?key:file;
            if("individual".equals(key)&&!file.isEmpty())title+=" · "+file;
            if("ota_active_apk".equals(key)){
                String origin=label(row.optString("effective_origin"));if(!origin.isEmpty())title+=" ("+origin+")";
            }
            LinearLayout card=new LinearLayout(a);card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(12),dp(6),dp(12),dp(6));
            card.setBackground(OtaSurface.shape(a,OtaSurface.page(night),13,0));
            String hint="framework".equals(key)?"feature_framework":"touch_service".equals(key)?"feature_touch":
                "r14_game_manager".equals(key)?"feature_game":"r14_charge_limit".equals(key)?"feature_charge":"";
            if(!hint.isEmpty())title+="\n"+label(hint);
            card.addView(text(title,14,ink,true),new LinearLayout.LayoutParams(0,-2,1));
            TextView result=text(value,14,match?accent:attention,true);result.setMaxWidth(dp(124));
            result.setPaddingRelative(dp(12),dp(5),0,dp(5));card.addView(result);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(6);list.addView(card,lp);
        }
        list.addView(text(label("limit"),13,muted,false));
        OtaSurface.dialog(a).setTitle(label("pv_title")).setView(sc).setPositiveButton(android.R.string.ok,null).show();
    }
}
