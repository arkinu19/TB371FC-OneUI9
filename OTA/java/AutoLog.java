package com.idm.fotaagent.enabler.ui.userinit;

import android.content.*;
import android.os.UserHandle;
import java.io.File;
import javax.net.ssl.HttpsURLConnection;

/** Explicit local opt-in. Receipt of a broadcast or a profile cannot enable collection. */
final class AutoLog {
    static final String STOP="com.wssyncmldm.autolog.STOP";
    static final String PREFS="tb371_autolog_consent_v1";
    // Old sessions never granted scoped consent or remote control.
    static final String GROUP="consentV3";
    private static HttpsURLConnection active;
    private static boolean revoked;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    static File folder(Context c){return new File(c.getNoBackupFilesDir(),"hourly-v1");}
    private static File marker(Context c,String token){return new File(c.getNoBackupFilesDir(),"autolog-on-"+token);}
    static synchronized String group(Context c){
        if(revoked||!android.os.Process.myUserHandle().equals(UserHandle.getUserHandleForUid(0)))return "";
        if(allowed(c)<1||allowed(c)>63)return "";
        String token=prefs(c).getString(GROUP,"");
        return token.matches("[a-f0-9]{16}")&&marker(c,token).isFile()?token:"";
    }
    static boolean enabled(Context c){return !group(c).isEmpty();}
    static synchronized boolean live(Context c,String token){return !token.isEmpty()&&token.equals(group(c));}
    private static int boot(Context c){
        return android.provider.Settings.Global.getInt(c.getContentResolver(),"boot_count",-1);
    }
    static long clock(Context c){
        SharedPreferences p=prefs(c);
        return AutoLogData.time(p.getLong("anchor",0),p.getLong("anchorElapsed",-1),p.getInt("boot",-1),
            System.currentTimeMillis(),android.os.SystemClock.elapsedRealtime(),boot(c));
    }
    static long due(Context c){
        long value=prefs(c).getLong("due",0);
        return value==0?0:System.currentTimeMillis()+Math.max(0,value-clock(c));
    }
    static long lastSuccess(Context c){return prefs(c).getLong("success",0);}
    static synchronized int pending(Context c){
        String g=group(c);
        return g.isEmpty()?0:new AutoLogQueue(folder(c),g).pending(clock(c));
    }
    static int allowed(Context c){return prefs(c).getInt("allowed",0);}
    static boolean events(Context c){return prefs(c).getInt("events",0)==1;}
    static boolean remote(Context c){return prefs(c).getInt("remote",0)==1;}
    static boolean protectedMode(Context c){return prefs(c).getInt("protected",0)==1;}
    private static SharedPreferences.Editor resetPlans(SharedPreferences.Editor edit){
        return edit.putString("allPlan","").putString("devicePlan","").putString("activePlan","")
            .putString("oncePlan","").putString("extraPlan","").putString("pendingPlan","").putLong("focusedUntil",0);
    }
    static synchronized boolean setRemote(Context c,boolean permit){
        if(!enabled(c))return false;
        SharedPreferences.Editor edit=prefs(c).edit().putInt("remote",permit?1:0).putLong("policyTime",0);
        if(!permit)resetPlans(edit).putString("controlState","stopped").putInt("suppressLegacy",1);
        else edit.putInt("suppressLegacy",0);
        if(!edit.commit()){setEnabled(c,false);return false;}
        return resume(c);
    }
    private static SharedPreferences.Editor store(SharedPreferences.Editor edit,String key,AutoLogPlan a,long deadline){
        return edit.putInt(key+"Revision",a.revision).putString(key+"Plan",a.text).putLong(key+"End",deadline);
    }
    private static void activate(SharedPreferences.Editor edit,AutoLogPlan plan,long deadline){
        String key=plan.mode.equals("once")?"once":plan.mode.equals("expand")?"extra":"active";
        if(key.equals("active"))edit.putString("extraPlan","");
        store(edit,key,plan,deadline);
        edit.putString("controlState","pending").putString("pendingPlan","");
    }
    static synchronized boolean accept(Context c,String g,String target,String wire){
        if(!live(c,g)||(!target.equals("all")&&!target.equals(AutoLogData.channel(g))))return false;
        try{
            AutoLogPlan plan=AutoLogPlan.verify(wire,target,System.currentTimeMillis()/1000);
            SharedPreferences p=prefs(c);
            long deadline=clock(c)+Math.min(86400000L,plan.expires*1000L-System.currentTimeMillis());
            if(!plan.delegated){
                String key=target.equals("all")?"all":"device";
                if(!remote(c)||p.getInt("suppressLegacy",0)!=0||(plan.groups&~allowed(c))!=0||
                    plan.revision<=p.getInt(key+"Revision",0))return false;
                return store(p.edit(),key,plan,deadline).commit();
            }
            if(plan.revision<=p.getInt("controlRevision",0))return false;
            SharedPreferences.Editor edit=p.edit().putInt("controlRevision",plan.revision)
                .putLong("controlEnd",deadline).putString("pendingPlan","").putString("oncePlan","");
            if(plan.mode.equals("stop")||plan.mode.equals("reset")){
                resetPlans(edit).putString("controlState","stopped").putInt("suppressLegacy",1);
            }else if(((plan.groups&~allowed(c))!=0&&!plan.mode.equals("expand")) ||
                (protectedMode(c)&&(plan.mode.equals("focus")||plan.mode.equals("once")))){
                edit.putString("controlState","blocked");
            }else if(remote(c)&&(plan.groups&~allowed(c))==0){
                activate(edit,plan,deadline);
            }else{
                store(edit,"pending",plan,deadline).putString("controlState","pending");
            }
            return edit.commit();
        }catch(Exception rejected){return false;}
    }
    private static AutoLogPlan read(Context c,String g,String key){
        SharedPreferences p=prefs(c);
        String wire=p.getString(key+"Plan","");
        if(wire.isEmpty())return null;
        try{
            AutoLogPlan plan=AutoLogPlan.verify(wire,key.equals("all")?"all":AutoLogData.channel(g),System.currentTimeMillis()/1000);
            if(plan.revision==p.getInt(key+"Revision",0)&&clock(c)<p.getLong(key+"End",0)
                &&((plan.groups&~allowed(c))==0||(plan.mode.equals("expand")&&(key.equals("pending")||key.equals("extra"))))
                &&(plan.delegated||remote(c)))return plan;
        }catch(Exception invalid){/* Discard invalid and expired records, retain revision. */}
        SharedPreferences.Editor edit=p.edit().putString(key+"Plan","");
        if((key.equals("pending")||key.equals("active")||key.equals("extra")||key.equals("once"))&&
            p.getInt(key+"Revision",-1)==p.getInt("controlRevision",0))edit.putString("controlState","expired");
        edit.apply();
        return null;
    }
    static synchronized AutoLogPlan pendingPlan(Context c){
        String g=group(c);
        return g.isEmpty()?null:read(c,g,"pending");
    }
    static synchronized boolean decide(Context c,AutoLogPlan shown,int choice){
        AutoLogPlan a=pendingPlan(c);
        if(shown==null||a==null||choice<0||choice>2||(choice==2&&(a.groups&~allowed(c))!=0)||!a.text.equals(shown.text))return false;
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor edit=p.edit().putString("pendingPlan","").putLong("policyTime",0);
        if(choice==0)edit.putString("controlState","denied");
        else if(protectedMode(c)&&(a.mode.equals("focus")||a.mode.equals("once")))edit.putString("controlState","blocked");
        else{
            activate(edit,a,p.getLong("pendingEnd",0));
            if(choice==2)edit.putInt("remote",1).putInt("suppressLegacy",0);
        }
        if(!edit.commit()){setEnabled(c,false);return false;}
        return resume(c);
    }
    static synchronized AutoLogPlan selected(Context c,String g){
        if(!live(c,g))return null;
        for(String key:new String[]{"once","extra","active","device","all"}){
            AutoLogPlan plan=read(c,g,key);
            if(plan!=null)return plan;
        }
        return null;
    }
    static synchronized String status(Context c,String g){
        if(!live(c,g))return "";
        pendingPlan(c);selected(c,g);
        SharedPreferences p=prefs(c);
        return "3|"+p.getInt("controlRevision",0)+"|"+p.getString("controlState","idle")+"|"+allowed(c)
            +"|"+(events(c)?1:0)+"|"+(remote(c)?1:0)+"|"+(protectedMode(c)?1:0)+"|"+g;
    }
    static int scope(Context c){return AutoLogEngine.scope(selected(c,group(c)));}
    static long expires(Context c){
        AutoLogPlan a=selected(c,group(c));
        if(a==null)return 0;
        String key=a.delegated?(a.mode.equals("once")?"onceEnd":a.mode.equals("expand")?"extraEnd":"activeEnd"):(a.target.equals("all")?"allEnd":"deviceEnd");
        return Math.min(a.expires*1000L,System.currentTimeMillis()+Math.max(0,prefs(c).getLong(key,0)-clock(c)));
    }
    static boolean focused(Context c){
        AutoLogPlan a=selected(c,group(c));
        return !protectedMode(c)&&enabled(c)&&((a!=null&&a.mode.equals("focus"))||prefs(c).getLong("focusedUntil",0)>clock(c))
            &&prefs(c).getString("engine","").equals(AutoLogEngine.identity(selected(c,group(c))));
    }
    static int available(Context c){
        return enabled(c)&&prefs(c).getString("engine","").equals(AutoLogEngine.identity(selected(c,group(c))))?
            prefs(c).getInt("available",-1):-1;
    }
    static boolean setEnabled(Context c,boolean value){
        return !value&&setEnabled(c,false,0,false,false);
    }
    static synchronized boolean setEnabled(Context c,boolean value,int mask,boolean events,boolean remote){
        if(value&&(mask<1||mask>63||enabled(c)))return false;
        if(!value){
            String old=prefs(c).getString(GROUP,"");
            revoked=true;
            AutoLogDetail.clear(c);
            cancelDetail();
            if(old.matches("[a-f0-9]{16}"))marker(c,old).delete();
            boolean ok=prefs(c).edit().clear().commit();
            HttpsURLConnection prior=active;
            active=null;
            if(prior!=null)new Thread(()->{try{prior.disconnect();}catch(Exception ignored){}},"diag-cancel").start();
            try{c.stopService(new Intent(c,AutoLogService.class));}catch(RuntimeException ignored){}
            AutoLogQueue.clear(folder(c));
            return ok;
        }
        if(!android.os.Process.myUserHandle().equals(UserHandle.getUserHandleForUid(0)))return false;
        if(!AutoLogService.notifications(c))return false;
        if(!enabled(c)){
            AutoLogQueue.clear(folder(c));
            revoked=false;
            long now=System.currentTimeMillis();
            String fresh=AutoLogData.random().substring(0,16);
            try{if(!marker(c,fresh).createNewFile())return false;}catch(Exception unavailable){return false;}
            if(!prefs(c).edit().clear().putString(GROUP,fresh)
                .putInt("allowed",mask).putInt("events",events?1:0).putInt("remote",remote?1:0)
                .putLong("anchor",now).putLong("anchorElapsed",android.os.SystemClock.elapsedRealtime()).putInt("boot",boot(c))
                .putLong("apexSince",now/1000+1).putLong("since",now/1000+1).putLong("due",now+AutoLogData.HOUR).commit()){
                setEnabled(c,false);return false;
            }
        }
        return resume(c);
    }
    static synchronized boolean resume(Context c){
        if(!enabled(c)){
            for(String key:new String[]{"consent","consentV2"}){
                String old=prefs(c).getString(key,"");
                if(old.matches("[a-f0-9]{16}")){
                    marker(c,old).delete();prefs(c).edit().clear().commit();
                }
            }
            AutoLogQueue.clear(folder(c));return false;
        }
        int current=boot(c);
        if(prefs(c).getInt("boot",-1)!=current){
            long now=System.currentTimeMillis();
            SharedPreferences.Editor edit=prefs(c).edit().putInt("boot",current).putLong("anchor",now)
                .putLong("anchorElapsed",android.os.SystemClock.elapsedRealtime());
            if(prefs(c).getLong("due",0)>now+10800000L)edit.putLong("due",now+AutoLogData.HOUR);
            edit.apply();
        }
        try{
            if(AutoLogService.notifications(c)){
                c.startForegroundService(new Intent(c,AutoLogService.class));return true;
            }
        }catch(RuntimeException unavailable){}
        setEnabled(c,false);return false;
    }
    private static HttpsURLConnection detailConnection;
    static synchronized void cancelDetail(){
        HttpsURLConnection old=detailConnection;
        detailConnection=null;
        if(old!=null)new Thread(()->{try{old.disconnect();}catch(Exception ignored){}},"detail-cancel").start();
    }
    static synchronized boolean attachDetail(Context c,String token,HttpsURLConnection connection,String id){
        if(!(id+"|ready").equals(AutoLogDetail.status(c,token))||!attach(c,token,connection))return false;
        detailConnection=connection;
        return true;
    }
    static synchronized boolean attach(Context c,String token,HttpsURLConnection connection){
        if(!live(c,token)||active!=null)return false;
        active=connection;return true;
    }
    static synchronized void detach(HttpsURLConnection connection){if(active==connection)active=null;if(detailConnection==connection)detailConnection=null;}
}
