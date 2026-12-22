package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** A detail page for Dashboard variants that render an ordinary activity row. */
public final class AdaptiveToneTile extends Activity {
    private static final String KEY = "ead_enabled";
    private static final String TAG = "TbAdaptiveTone";
    private Switch toggle;

    static void sync(Context c) {
        try {
            SensorManager sm = c.getSystemService(SensorManager.class);
            boolean available = false;
            if (OtaPatchCatalogDevice.target() && sm != null) {
                for (Sensor sensor : sm.getSensorList(33171001)) {
                    if (!sensor.isWakeUpSensor() && "qti.sensor.rgb".equals(sensor.getStringType())) {
                        available = true;
                        break;
                    }
                }
            }
            ComponentName name = new ComponentName(c, AdaptiveToneTile.class);
            PackageManager pm = c.getPackageManager();
            int state = available ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                  : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
            if (pm.getComponentEnabledSetting(name) != state)
                pm.setComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP);
            Log.i(TAG, "ead_enabled refresh");
        } catch (RuntimeException e) {
            Log.w(TAG, "Display tile unavailable", e);
        }
    }

    private boolean korean() {
        return "ko".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (getActionBar() != null) getActionBar().setDisplayHomeAsUpEnabled(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        page.setPadding(pad, pad, pad, pad);
        toggle = new Switch(this);
        toggle.setText(getTitle());
        toggle.setTextSize(20);
        toggle.setMinimumHeight(pad * 3);
        toggle.setOnClickListener(v -> change());
        page.addView(toggle, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        TextView summary = new TextView(this);
        summary.setTextSize(16);
        summary.setText(korean() ? "주변 조명의 색에 맞춰 화면의 화이트밸런스를 자동으로 조절합니다."
                : "Automatically adjust screen white balance to the color of the surrounding light.");
        page.addView(summary);
        setContentView(page);
    }

    @Override public boolean onNavigateUp() { finish(); return true; }
    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        try {
            toggle.setChecked(Settings.System.getInt(getContentResolver(), KEY, 0) == 1);
        } catch (RuntimeException e) {
            toggle.setEnabled(false);
            Log.w(TAG, "Cannot read display setting", e);
        }
    }

    private void change() {
        try {
            if (!Settings.System.canWrite(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
                return;
            }
            int value = toggle.isChecked() ? 1 : 0;
            if (!Settings.System.putInt(getContentResolver(), KEY, value)
                    || Settings.System.getInt(getContentResolver(), KEY, -1) != value)
                throw new IllegalStateException("Setting not stored");
            Log.i(TAG, "ead_enabled refresh");
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot write display setting", e);
            Toast.makeText(this, korean() ? "색상 최적화 설정을 저장할 수 없습니다."
                    : "Could not save adaptive color tone.", Toast.LENGTH_LONG).show();
        } finally {
            refresh();
        }
    }
}
