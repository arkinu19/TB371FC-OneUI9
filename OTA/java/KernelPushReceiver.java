package com.idm.fotaagent.enabler.ui.userinit;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** Data-only FCM; manifest sender permission is the same as the existing OTA receiver. */
public final class KernelPushReceiver extends BugFcmReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        try {
            if (!"com.google.android.c2dm.intent.RECEIVE".equals(intent.getAction())
                    || (!KernelPushPolicy.TYPE.equals(intent.getStringExtra("type"))
                    && !UpdateSignals.NOTICE.equals(intent.getStringExtra("type")))) {
                super.onReceive(context, intent);
                return;
            }
            Bundle data = intent.getExtras();
            if (data == null || data.size() > 64) return;
            boolean mixed = data.containsKey("ticket_id") || data.containsKey("track")
                    || data.containsKey("title") || data.containsKey("body")
                    || data.containsKey("url") || data.containsKey("click_action");
            for (String key : data.keySet()) {
                if (key.startsWith("gcm.n.") || key.startsWith("gcm.notification.")) mixed = true;
            }
            if(UpdateSignals.NOTICE.equals(data.getString("type"))){
                String raw=data.getString("revision");
                int notice=EdgePolicy.noticeRevision(raw,mixed||data.containsKey("rom"));
                if(notice>0)UpdateSignals.push(context,UpdateSignals.NOTICE,notice);
                return;
            }
            int revision = KernelPushPolicy.revision(
                    data.getString("type"), data.getString("rom"), data.getString("revision"), mixed);
            if (revision > 0 && KernelPush.supportsRom(context)) {
                UpdateSignals.push(context,UpdateSignals.KERNEL,revision);
                KernelPush.post(context, revision);
            }
        } catch (RuntimeException invalid) {
            // Malformed broadcast: no notification or service/OTA action.
        }
    }
}

