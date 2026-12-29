package com.idm.fotaagent.enabler.ui.userinit;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.UserManager;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

import static com.idm.fotaagent.enabler.ui.userinit.PhotoPolicy.*;

/** Only the system uninstaller can perform a change, after a second confirmation. */
final class PhotoAssist {
    static final int REQUEST = 0x4b55;
    private final Activity host;
    private final Executor io;
    private final BooleanSupplier ready;
    private boolean checking;

    PhotoAssist(Activity host, Executor io, BooleanSupplier ready) {
        this.host = host;
        this.io = io;
        this.ready = ready;
    }

    private String text(String key) {
        return QaLocale.get(host.getResources().getConfiguration().getLocales().get(0), key);
    }

    private boolean active() {
        return !host.isFinishing() && !host.isDestroyed() && ready.getAsBoolean();
    }

    private boolean allowed() {
        UserManager users = host.getSystemService(UserManager.class);
        return active() && users != null && users.isSystemUser() && users.isUserUnlocked()
                // The system installer handles other profiles after the all-users warning.
                && !users.hasUserRestriction(UserManager.DISALLOW_UNINSTALL_APPS)
                && !users.hasUserRestriction(UserManager.DISALLOW_APPS_CONTROL)
                && host.checkSelfPermission(Manifest.permission.REQUEST_DELETE_PACKAGES)
                    == PackageManager.PERMISSION_GRANTED;
    }

    private PhotoPolicy current() throws Exception {
        PackageInfo p = host.getPackageManager().getPackageInfo(TARGET,
                PackageManager.PackageInfoFlags.of(PackageManager.MATCH_SYSTEM_ONLY));
        ApplicationInfo app = p.applicationInfo;
        if (app == null || !TARGET.equals(app.packageName) || !app.enabled
                || (app.flags & ApplicationInfo.FLAG_INSTALLED) == 0
                || (app.flags & ApplicationInfo.FLAG_SUSPENDED) != 0) return null;
        return new PhotoPolicy(p.packageName, p.versionName, p.getLongVersionCode(), app.sourceDir,
                p.lastUpdateTime, (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0,
                (app.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0);
    }

    // Read the known v26 image directly. No hidden package-manager flags or shell commands.
    private boolean verifyFactory() throws Exception {
        File apk = new File(FACTORY);
        if (!apk.isFile() || !FACTORY.equals(apk.getCanonicalPath())) return false;
        PackageInfo p = host.getPackageManager().getPackageArchiveInfo(FACTORY,
                PackageManager.PackageInfoFlags.of(0));
        if (p == null) return false;
        try (FileInputStream in = new FileInputStream(apk)) {
            return validFactory(p.packageName, p.versionName, p.getLongVersionCode(), FACTORY, sha256(in));
        }
    }

    void inspect(boolean returning) {
        if (!active() || checking) return;
        checking = true;
        Toast.makeText(host, text("photo_checking"), Toast.LENGTH_SHORT).show();
        io.execute(() -> {
            PhotoPolicy snapshot = null;
            try {
                if (verifyFactory()) snapshot = current();
            } catch (Exception unavailable) {
                // Missing package visibility, factory image or access all block the request.
            }
            PhotoPolicy checked = snapshot;
            host.runOnUiThread(() -> {
                checking = false;
                if (!active()) return;
                try {
                    if (checked == null || checked.state(true) == State.BLOCKED) {
                        blocked();
                    } else if (checked.state(true) == State.RESTORED) {
                        showStore(checked);
                    } else if (returning) {
                        // Never reopen a confirmation on cancellation, failure or a stale result.
                        notice(text("photo_unconfirmed"));
                    } else if (allowed()) {
                        confirm(checked);
                    } else {
                        blocked();
                    }
                } catch (RuntimeException unavailable) {
                    blocked();
                }
            });
        });
    }

    private AlertDialog.Builder dialog() {
        return OtaSurface.dialog(host).setTitle(text("photo_restore"));
    }

    private void notice(String message) {
        dialog().setMessage(message).setPositiveButton(android.R.string.ok, null).show();
    }

    private void blocked() {
        if (active()) notice(text("photo_conditions"));
    }

    private void confirm(PhotoPolicy checked) {
        AlertDialog dialog = dialog().setMessage(text("photo_warning"))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(text("photo_review"), (d, button) -> launch(checked))
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
    }

    @SuppressWarnings("deprecation") // v26 system confirmation, fixed component and exact package URI.
    private void launch(PhotoPolicy checked) {
        try {
            if (!checked.mayOpenUninstaller(current(), true, allowed())) {
                blocked();
                return;
            }
            Intent request = new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.fromParts("package", TARGET, null))
                    .setClassName("com.google.android.packageinstaller", "com.android.packageinstaller.UninstallerActivity")
                    .putExtra(Intent.EXTRA_RETURN_RESULT, true);
            host.startActivityForResult(request, REQUEST);
        } catch (Exception unavailable) {
            blocked();
        }
    }

    private void showStore(PhotoPolicy restored) {
        dialog().setMessage(text("photo_verified")
                + restored.version + "\n" + restored.path + "\n\n" + text("photo_store"))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(text("photo_open"), (d, button) -> {
                    if (!active()) return;
                    try {
                        host.startActivity(new Intent(Intent.ACTION_VIEW,
                                Uri.parse("samsungapps://ProductDetail/" + TARGET))
                                .setPackage("com.sec.android.app.samsungapps"));
                    } catch (RuntimeException unavailable) {
                        notice(text("photo_search"));
                    }
                }).show();
    }
}
