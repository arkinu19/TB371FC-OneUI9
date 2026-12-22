package com.idm.fotaagent.enabler.ui.userinit;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.provider.Settings;
import java.util.Objects;

/** Signature-protected bridge allowing PenCompanion to adjust pen refresh rate limits. */
public final class PenRateBridgeProvider extends ContentProvider {
    // The caller package and certificate digest are omitted. Every call is rejected until both are set.
    private static final String CALLER_PKG = "";
    private static final String MIN_KEY = "min_refresh_rate";
    private static final String MAX_KEY = "peak_refresh_rate";
    private static final byte[] PEN_CERT_SHA256 = new byte[0];

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context ctx = getContext();
        String caller = getCallingPackage();
        if (ctx == null || CALLER_PKG.isEmpty() || PEN_CERT_SHA256.length != 32 || !CALLER_PKG.equals(caller)) {
            throw new SecurityException("Unauthorized caller");
        }
        PackageManager pm = ctx.getPackageManager();
        if (!pm.hasSigningCertificate(caller, PEN_CERT_SHA256, PackageManager.CERT_INPUT_SHA256)) {
            throw new SecurityException("Caller certificate mismatch");
        }
        Bundle out = new Bundle();
        if ("ping".equals(method)) {
            out.putBoolean("ok", true);
            return out;
        }
        if (!"put".equals(method)) {
            throw new IllegalArgumentException("Unsupported method");
        }
        if (!MIN_KEY.equals(arg) && !MAX_KEY.equals(arg)) {
            throw new IllegalArgumentException("Unsupported key");
        }
        String value = (extras != null && extras.containsKey("value")) ? extras.getString("value") : null;
        if (value != null && !value.matches("^[0-9]{1,3}(\\.[0-9]{1,4})?$")) {
            throw new IllegalArgumentException("Invalid refresh rate");
        }
        long token = Binder.clearCallingIdentity();
        try {
            ContentResolver cr = ctx.getContentResolver();
            Settings.System.putString(cr, arg, value);
            String readback = Settings.System.getString(cr, arg);
            out.putBoolean("ok", Objects.equals(readback, value));
            out.putString("value", readback);
            return out;
        } finally {
            Binder.restoreCallingIdentity(token);
        }
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
