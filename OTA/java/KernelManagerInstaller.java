package com.idm.fotaagent.enabler.ui.userinit;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Bundle;
import android.os.UserManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

final class KernelManagerInstaller {
    private static final String ASSET = "KSU-Manager.apk";
    // The expected APK digest and signing certificate are omitted from the public source.
    private static final String CONTENT = "";
    private static final int INSTALL_APK = 0x4b57;
    private static final String INSTALL_STATE = "ksuManagerInstallerFile";
    private static final String MANAGER = "com.rifsxd.ksunext";
    // The certificate expected by KernelSU-Next in this project's legacy kernel build.
    private static final String SIGNER = "";
    private static final long MAX_APK = 64L * 1024 * 1024;
    private static final long MAX_CACHE_AGE = 24L * 60 * 60 * 1000;
    private final Activity host;
    private final Executor io;
    private final BooleanSupplier ownerReady;
    private boolean working;
    private File installing;

    KernelManagerInstaller(Activity host, Executor io, BooleanSupplier ownerReady) {
        this.host = host;
        this.io = io;
        this.ownerReady = ownerReady;
    }

    void restore(Bundle state) {
        if (state == null) return;
        String name = state.getString(INSTALL_STATE);
        if (KernelManagerApkProvider.isStagedName(name)) {
            installing = new File(KernelManagerApkProvider.directory(host), name);
        }
    }

    void save(Bundle state) {
        if (installing != null) state.putString(INSTALL_STATE, installing.getName());
    }

    private String text(String key) {
        return QaLocale.get(host.getResources().getConfiguration().getLocales().get(0), key);
    }

    private boolean active() {
        return !host.isFinishing() && !host.isDestroyed();
    }

    private boolean allowed() {
        UserManager users = host.getSystemService(UserManager.class);
        return active() && ownerReady.getAsBoolean() && users != null
                && !users.hasUserRestriction(UserManager.DISALLOW_INSTALL_APPS)
                && !users.hasUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
                && !users.hasUserRestriction(UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES_GLOBALLY);
    }

    private String title() {
        return text("manager_install");
    }

    private void notice(String message) {
        if (active()) KernelPanel.message(host,title(),message,host.getString(android.R.string.ok),null);
    }

    private void blocked() {
        notice(text("manager_permission"));
    }

    private android.app.Dialog wait;
    private void finishProgress(){
        working=false;
        if(wait!=null){if(wait.isShowing())wait.dismiss();wait=null;}
    }
    void choose() {
        if (working || installing != null) return;
        if (!allowed()) {
            blocked();
            return;
        }
        working = true;
        wait=KernelPanel.loading(host,title(),KernelWords.text("패키지 서명 확인 중…","Verifying signature…"));
        io.execute(this::prepare);
    }

    void onActivityResult(int request, int result, Intent data) {
        if (request == INSTALL_APK) {
            if (installing == null) return;
            File file = installing;
            installing = null;
            host.revokeUriPermission(KernelManagerApkProvider.uri(file), Intent.FLAG_GRANT_READ_URI_PERMISSION);
            file.delete();
            if (result == Activity.RESULT_OK && active()) {
                notice(text("manager_done"));
            }
            return;
        }
    }

    private void prepare() {
        File directory = KernelManagerApkProvider.directory(host);
        File candidate = new File(directory, "manager-" + UUID.randomUUID() + ".apk");
        try {
            Files.createDirectories(directory.toPath());
            prune(directory);
            try (InputStream in = host.getAssets().open(ASSET);
                 OutputStream out = Files.newOutputStream(candidate.toPath(),
                         StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                if (in == null) throw new IOException("No APK source");
                MessageDigest hash = MessageDigest.getInstance("SHA-256");
                copyApk(new java.security.DigestInputStream(in, hash), out, MAX_APK);
                if (!CONTENT.equals(OtaPatchCatalogCore.hex(hash.digest()))) throw new IOException("APK digest");
            }
            PackageInfo info = host.getPackageManager().getPackageArchiveInfo(candidate.getPath(),
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES));
            if (info == null || info.signingInfo == null) throw new IOException("Unsigned APK");
            Signature[] signers = info.signingInfo.getApkContentsSigners();
            if (signers == null || signers.length != 1
                    || !approved(info.packageName, signers[0].toByteArray())) throw new IOException("Wrong APK");
            if (info.getLongVersionCode() != KernelSeed.MANAGER_CODE) throw new IOException("Manager version");
            try {
                PackageInfo live = host.getPackageManager().getPackageInfo(MANAGER, 0);
                if (live.getLongVersionCode() > info.getLongVersionCode()) {
                    candidate.delete();
                    host.runOnUiThread(() -> {
                        finishProgress();
                        notice(text("manager_newer"));
                    });
                    return;
                }
            } catch (PackageManager.NameNotFoundException absent) {
                // First installation.
            }
        } catch (Exception failure) {
            candidate.delete();
            host.runOnUiThread(() -> {
                finishProgress();
                notice(text("manager_signature"));
            });
            return;
        }
        host.runOnUiThread(() -> {
            finishProgress();
            try { launch(candidate); }
            finally { if (!candidate.equals(installing)) candidate.delete(); }
        });
    }

    private static void prune(File directory) {
        File[] files = directory.listFiles((dir, name) -> KernelManagerApkProvider.isStagedName(name));
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - MAX_CACHE_AGE;
        for (File file : files) {
            if (file.lastModified() < cutoff) file.delete();
        }
    }

    static void copyApk(InputStream in, OutputStream out, long limit) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long size = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            size += read;
            if (size > limit) throw new IOException("APK is too large");
            out.write(buffer, 0, read);
        }
        if (size == 0) throw new IOException("Empty APK");
    }

    static boolean approved(String name, byte[] encodedCertificate) throws Exception {
        if (!MANAGER.equals(name) || encodedCertificate.length != 0x3e6) return false;
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(encodedCertificate);
        char[] hex = "0123456789abcdef".toCharArray();
        StringBuilder actual = new StringBuilder(64);
        for (byte value : hash) actual.append(hex[(value & 255) >>> 4]).append(hex[value & 15]);
        return SIGNER.contentEquals(actual);
    }

    @SuppressWarnings("deprecation") // Standard Android confirmation and per-source installation policy.
    private void launch(File file) {
        if (!allowed()) {
            blocked();
            return;
        }
        Uri uri = KernelManagerApkProvider.uri(file);
        Intent request = new Intent(Intent.ACTION_INSTALL_PACKAGE)
                .setDataAndType(uri, KernelManagerApkProvider.MIME)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                .putExtra(Intent.EXTRA_RETURN_RESULT, true);
        try {
            ResolveInfo systemInstaller = host.getPackageManager().resolveActivity(request,
                    PackageManager.MATCH_SYSTEM_ONLY | PackageManager.MATCH_DEFAULT_ONLY);
            if (systemInstaller == null || systemInstaller.activityInfo == null) throw new IOException("Installer");
            request.setComponent(new ComponentName(systemInstaller.activityInfo.packageName,
                    systemInstaller.activityInfo.name));
            installing = file;
            host.startActivityForResult(request, INSTALL_APK);
        } catch (Exception unavailable) {
            installing = null;
            notice(text("manager_error"));
        }
    }
}
