package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.util.Log;

/** Metadata entry for Samsung Usefulfeature. Launching it must never toggle a setting. */
public final class LiftToWakeTile extends Activity {
    private static final int WAKE_GESTURE = 23; // android.sensor.wake_gesture, hidden SDK constant
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        finish();
    }

    static void sync(Context context) {
        try {
            PackageManager pm = context.getPackageManager();
            ComponentName tile = new ComponentName(context, LiftToWakeTile.class);
            SensorManager sensors = context.getSystemService(SensorManager.class);
            Sensor wake = sensors == null ? null : sensors.getDefaultSensor(WAKE_GESTURE);
            boolean show = OtaPatchCatalogDevice.target() && wake != null && wake.isWakeUpSensor();
            int state = show ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                             : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
            if (pm.getComponentEnabledSetting(tile) != state)
                pm.setComponentEnabledSetting(tile, state, PackageManager.DONT_KILL_APP);
        } catch (RuntimeException unavailable) {
            Log.w("LiftToWakeTile", "Could not refresh Settings entry", unavailable);
        }
    }
}
