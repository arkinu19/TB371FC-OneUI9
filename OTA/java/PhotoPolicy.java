package com.idm.fotaagent.enabler.ui.userinit;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** KU3X. The two versions and the exact system APK are the full allowlist. */
final class PhotoPolicy {
    static final String TARGET = "com.sec.android.mimage.photoretouching";
    static final String FACTORY = "/system/priv-app/PhotoEditor_AIFull/PhotoEditor_AIFull.apk";
    static final String DIGEST = "039dab616853e495f6a2b7cb2c7e34ce317a9d758aa92d3a36ffc72e360aac0a";
    static final String OLD = "3.9.10.8", BROKEN = "3.9.10.15";
    enum State { BLOCKED, UPDATED, RESTORED }

    final String pkg, version, path;
    final long code, changed;
    final boolean system, updated;

    PhotoPolicy(String pkg, String version, long code, String path, long changed,
                boolean system, boolean updated) {
        this.pkg = pkg;
        this.version = version;
        this.code = code;
        this.path = path;
        this.changed = changed;
        this.system = system;
        this.updated = updated;
    }

    static String sha256(InputStream in) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[65536];
        for (int n; (n = in.read(buffer)) != -1; ) {
            if (Thread.currentThread().isInterrupted()) throw new IOException("Interrupted");
            digest.update(buffer, 0, n);
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte b : digest.digest()) hex.append(Integer.toHexString((b & 255) + 256).substring(1));
        return hex.toString();
    }

    static boolean validFactory(String pkg, String version, long code, String path, String digest) {
        return TARGET.equals(pkg) && OLD.equals(version) && code == 391008100L
                && FACTORY.equals(path) && DIGEST.equals(digest);
    }

    State state(boolean validFactory) {
        if (!validFactory || !system || !TARGET.equals(pkg)) return State.BLOCKED;
        if (!updated && OLD.equals(version) && code == 391008100L && FACTORY.equals(path)) {
            return State.RESTORED;
        }
        if (updated && BROKEN.equals(version) && code == 391015100L && path != null
                && path.startsWith("/data/app/") && path.endsWith("/base.apk")
                && !path.contains("/../") && !path.contains("/./")) return State.UPDATED;
        return State.BLOCKED;
    }

    // Called only from the warning's positive button. Detect replacement during the dialog.
    boolean mayOpenUninstaller(PhotoPolicy current, boolean verifiedFactory, boolean allowed) {
        return allowed && current != null && state(verifiedFactory) == State.UPDATED
                && current.state(verifiedFactory) == State.UPDATED && path.equals(current.path)
                && changed == current.changed;
    }
}
