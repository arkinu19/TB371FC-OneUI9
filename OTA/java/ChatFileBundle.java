package com.idm.fotaagent.enabler.ui.userinit;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

final class ChatFileBundle {
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final String DEFAULT_NAME = "attachment";
    private static final String MESSAGE_ENTRY = "message.txt";
    private static final String LOGS_ENTRY = "logs.zip";

    private ChatFileBundle() {}

    static final class Limit extends IOException {
        Limit(String message) {
            super(message);
        }
    }

    // The caller owns the returned temporary file. There is no bundle with no inputs.
    static File create(Context ctx, String fullText, File logs) throws IOException {
        if(fullText==null && logs==null)return null;
        File archive = File.createTempFile("chat-attachment-", ".zip", ctx.getCacheDir());
        boolean complete = false;
        try {
            try (ZipOutputStream zip = new ZipOutputStream(
                    new LimitedOutput(new FileOutputStream(archive)))) {
                if (fullText != null) writeMessage(zip, fullText);
                if (logs != null) {
                    try (InputStream input = new FileInputStream(logs)) {
                        copyEntry(zip, LOGS_ENTRY, input, "Log ZIP exceeds 8 MiB");
                    }
                }
            }
            complete = true;
            return archive;
        } finally {
            if (!complete) archive.delete();
        }
    }

    static String name(Context ctx, Uri uri) {
        if (uri == null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) {
            return DEFAULT_NAME;
        }
        try (Cursor metadata = ctx.getContentResolver().query(uri,
                new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (metadata != null && metadata.moveToFirst()) {
                int index = metadata.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return safeName(metadata.getString(index));
            }
        } catch (RuntimeException ignored) {
            // Some providers allow opening the content but omit or deny metadata.
        }
        return DEFAULT_NAME;
    }

    private static String safeName(String displayName) {
        if (displayName == null) return DEFAULT_NAME;

        StringBuilder cleaned = new StringBuilder();
        int offset = 0;
        for (int count = 0; count < 60 && offset < displayName.length(); count++) {
            int point = displayName.codePointAt(offset);
            offset += Character.charCount(point);
            if (Character.isISOControl(point) || Character.getType(point) == Character.FORMAT
                    || Character.getType(point) == Character.SURROGATE
                    || "/\\:<>\"|?*".indexOf(point) >= 0) {
                cleaned.append('_');
            } else {
                cleaned.appendCodePoint(point);
            }
        }
        String filename = cleaned.toString().replaceAll("^[. ]+|[. ]+$", "");
        if (filename.isEmpty()) return DEFAULT_NAME;
        if (MESSAGE_ENTRY.equalsIgnoreCase(filename) || LOGS_ENTRY.equalsIgnoreCase(filename)
                || filename.matches("(?i)(con|prn|aux|nul|com[1-9¹²³]|lpt[1-9¹²³]) *(\\..*)?")) {
            return "file-" + filename;
        }
        return filename;
    }

    private static void copyEntry(ZipOutputStream zip, String name, InputStream input,
            String limitMessage) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        byte[] buffer = new byte[8192];
        int total = 0;
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (count > MAX_BYTES - total) throw new Limit(limitMessage);
            zip.write(buffer, 0, count);
            total += count;
        }
        zip.closeEntry();
    }

    private static void writeMessage(ZipOutputStream zip, String fullText) throws IOException {
        zip.putNextEntry(new ZipEntry(MESSAGE_ENTRY));
        // Finish encoding this entry while keeping the ZIP open for the other entries.
        OutputStream entry = new FilterOutputStream(zip) {
            @Override public void write(byte[] bytes, int offset, int length) throws IOException {
                out.write(bytes, offset, length);
            }

            @Override public void close() throws IOException {
                flush();
            }
        };
        try (OutputStreamWriter writer = new OutputStreamWriter(entry, StandardCharsets.UTF_8)) {
            for (int offset = 0; offset < fullText.length(); ) {
                int length = Math.min(4096, fullText.length() - offset);
                writer.write(fullText, offset, length);
                offset += length;
            }
        }
        zip.closeEntry();
    }

    private static final class LimitedOutput extends FilterOutputStream {
        private int remaining = MAX_BYTES;

        LimitedOutput(OutputStream output) {
            super(output);
        }

        @Override public void write(int value) throws IOException {
            requireSpace(1);
            out.write(value);
            remaining--;
        }

        @Override public void write(byte[] bytes, int offset, int length) throws IOException {
            requireSpace(length);
            out.write(bytes, offset, length);
            remaining -= length;
        }

        private void requireSpace(int count) throws Limit {
            if (count > remaining) throw new Limit("Chat attachment ZIP exceeds 8 MiB");
        }
    }
}
