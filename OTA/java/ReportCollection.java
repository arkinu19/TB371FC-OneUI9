package com.idm.fotaagent.enabler.ui.userinit;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class ReportCollection {
    private static final long REQUEST_WAIT_MS = 120_000;
    private static final long COLLECTION_WAIT_MS = 185_000;

    enum State { OK, PARTIAL, ERROR, NO_STATUS, INVALID_STATUS, UNCLAIMED, TIMED_OUT }

    final String token = UUID.randomUUID().toString();
    final File output;
    private final File request;
    private final File ready;
    private final File cancel;
    private boolean completed;

    ReportCollection(File directory, boolean targeted) {
        String prefix = targeted ? ".diag" : ".bugreport";
        request = new File(directory, targeted
                ? ".collect_diag_req_" + token : ".collect_bugreport_req_" + token);
        output = new File(directory, prefix + "_tmp_" + token);
        ready = new File(directory, prefix + "_ready_" + token);
        cancel = new File(directory, prefix + "_cancel_" + token);
    }

    State collect(String input) throws IOException, InterruptedException {
        File parent = request.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("Could not create OTA directory");
        }
        File stage = new File(parent, ".request_stage_" + token);
        boolean published = false;
        boolean removedPending = false;
        try {
            Files.write(stage.toPath(), (input + "\n").getBytes(StandardCharsets.UTF_8));
            if (!stage.renameTo(request)) throw new IOException("Could not publish collection request");
            published = true;
            long start = System.nanoTime();
            while (true) {
                if (ready.isFile()) {
                    completed = true;
                    return readStatus(output);
                }
                long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                if (elapsed >= REQUEST_WAIT_MS && request.delete()) {
                    removedPending = true;
                    return State.UNCLAIMED;
                }
                if (elapsed >= COLLECTION_WAIT_MS) return State.TIMED_OUT;
                Thread.sleep(250);
            }
        } finally {
            stage.delete();
            if (published && !removedPending && !request.delete() && !ready.isFile()) {
                signalCancellation();
            }
        }
    }

    private void signalCancellation() {
        try {
            cancel.createNewFile();
        } catch (IOException ignored) {
            // The daemon also enforces its own per-job timeout.
        }
    }

    boolean isReady() {
        return completed;
    }

    void releaseReady() {
        ready.delete();
    }

    static State readStatus(File directory) throws IOException {
        File status = new File(directory, "collection_status.txt");
        if (!status.isFile()) return State.NO_STATUS;
        try (BufferedReader reader = Files.newBufferedReader(status.toPath(), StandardCharsets.UTF_8)) {
            String value = reader.readLine();
            if ("status=ok".equals(value)) return State.OK;
            if ("status=partial".equals(value)) return State.PARTIAL;
            if ("status=error".equals(value)) return State.ERROR;
            return State.INVALID_STATUS;
        }
    }
}
