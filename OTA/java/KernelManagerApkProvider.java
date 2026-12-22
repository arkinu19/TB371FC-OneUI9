package com.idm.fotaagent.enabler.ui.userinit;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

/** Shares a single verified, app-private copy with the system installer via a temporary URI grant. */
public final class KernelManagerApkProvider extends ContentProvider {
    static final String AUTHORITY = "com.wssyncmldm.ksu-manager-apk";
    static final String MIME = "application/vnd.android.package-archive";

    static File directory(Context context) {
        return new File(context.getCacheDir(), "verified-ksu-manager");
    }

    static boolean isStagedName(String name) {
        return name != null && name.matches("manager-[a-f0-9-]{36}\\.apk");
    }

    static Uri uri(File apk) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(apk.getName()).build();
    }

    private File staged(Uri uri) throws FileNotFoundException {
        List<String> segments = uri.getPathSegments();
        if (!"content".equals(uri.getScheme()) || !AUTHORITY.equals(uri.getAuthority())
                || segments.size() != 1 || !isStagedName(segments.get(0))) {
            throw new FileNotFoundException();
        }
        File file = new File(directory(getContext()), segments.get(0));
        if (!file.isFile()) throw new FileNotFoundException();
        return file;
    }

    @Override public boolean onCreate() { return true; }

    @Override public String getType(Uri uri) { return MIME; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(staged(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
        File file;
        try {
            file = staged(uri);
        } catch (FileNotFoundException unavailable) {
            return null;
        }
        String[] columns = projection == null
                ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns, 1);
        MatrixCursor.RowBuilder row = cursor.newRow();
        for (String column : columns) {
            if (OpenableColumns.DISPLAY_NAME.equals(column)) row.add("KSU-Manager.apk");
            else if (OpenableColumns.SIZE.equals(column)) row.add(file.length());
            else row.add(null);
        }
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) {
        throw new UnsupportedOperationException();
    }
}
