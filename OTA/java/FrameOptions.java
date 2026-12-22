package com.idm.fotaagent.enabler.ui.userinit;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

// Read-only snapshot for the ROM Settings bridge. Only the owner UI edits its private preferences.
public final class FrameOptions extends ContentProvider {
    static final int CORNER=1, FLING=2, LAYOUT=4, WIFI=8, RECENT=16, SHADE=32;
    private static final Uri URI=Uri.parse("content://com.wssyncmldm.tb371fc.frames");
    private static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("frame_options",Context.MODE_PRIVATE);
    }
    static int flags(Context c){return prefs(c).getInt("mask",0)&63;}
    // A previous settings dialog can still be attached underneath a second one.
    // Keep just one listener per open panel, never poll while scrolling.
    static void watch(android.view.View panel,Runnable render){
        SharedPreferences store=prefs(panel.getContext());
        panel.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener(){
            final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,key)->{
                if(key==null || "mask".equals(key))render.run();
            };
            public void onViewAttachedToWindow(android.view.View v){
                store.registerOnSharedPreferenceChangeListener(listener);
                render.run();
            }
            public void onViewDetachedFromWindow(android.view.View v){
                store.unregisterOnSharedPreferenceChangeListener(listener);
            }
        });
    }
    static void set(Context c,int mask,boolean enabled){
        if(mask!=CORNER && mask!=FLING && mask!=LAYOUT && mask!=WIFI && mask!=RECENT && mask!=SHADE)throw new IllegalArgumentException();
        int before=flags(c);
        int after=enabled?(before|mask):(before&~mask);
        if(after==before)return;
        prefs(c).edit().putInt("mask",after).apply();
        if(mask>=WIFI)c.getContentResolver().notifyChange(URI,null,0);
    }
    @Override public boolean onCreate(){return true;}
    @Override public Bundle call(String method,String arg,Bundle extras){
        if(!"read".equals(method))return null;
        String caller=getCallingPackage();
        int scope;
        if("com.android.settings".equals(caller))scope=7;
        else if("com.android.systemui".equals(caller))scope=WIFI|SHADE;
        else if("com.sec.android.app.launcher".equals(caller))scope=RECENT;
        else return null;
        Bundle b=new Bundle();
        b.putInt("mask",flags(getContext())&scope);
        return b;
    }
    @Override public Cursor query(Uri u,String[] cols,String s,String[] args,String order){return null;}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] args){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[] args){throw new UnsupportedOperationException();}
}
