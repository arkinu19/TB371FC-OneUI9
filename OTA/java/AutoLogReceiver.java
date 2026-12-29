package com.idm.fotaagent.enabler.ui.userinit;

import android.content.*;

public final class AutoLogReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(i==null)return;
        String action=i.getAction();
        if(AutoLog.STOP.equals(action)){
            String g=i.getStringExtra("session");
            if(g!=null&&AutoLog.live(c,g))AutoLog.setEnabled(c,false);
        }else if(Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)){
            if(Intent.ACTION_BOOT_COMPLETED.equals(action))R14KernelJob.schedule(c);
            LiftToWakeTile.sync(c);
            AdaptiveToneTile.sync(c);
            AutoLog.resume(c);
        }
    }
}
