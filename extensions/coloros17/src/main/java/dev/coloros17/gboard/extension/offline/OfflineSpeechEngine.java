package dev.coloros17.gboard.extension.offline;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Serialize all inference and handle destruction. Only cancellation may run concurrently. */
final class OfflineSpeechEngine {
    private static final ScheduledThreadPoolExecutor WORKER = new ScheduledThreadPoolExecutor(1, r -> {
        Thread t = new Thread(r, "Rambler inference");
        t.setDaemon(true);
        return t;
    });
    private static final Object LOCK = new Object();
    private static boolean loaded;
    private static File current;
    private static long handle;
    private static AtomicBoolean owner;
    private static Future<?> release;

    private OfflineSpeechEngine() {}

    private static boolean supportsDotProduct() {
        // Use the baseline build on mixed-core phones unless all reported cores qualify.
        boolean found = false;
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (!line.startsWith("Features")) continue;
                if (!line.contains("asimddp") || !line.contains("asimdhp") || !line.contains("fphp")) return false;
                found = true;
            }
        } catch (IOException | SecurityException unavailable) {
            return false;
        }
        return found;
    }

    private static void open(File file) {
        if (handle != 0 && file.equals(current)) return;
        close();
        if (!loaded) {
            System.loadLibrary(supportsDotProduct() ? "coloros17_offline_v82" : "coloros17_offline_v80");
            loaded = true;
        }
        int cores = Runtime.getRuntime().availableProcessors();
        handle = nativeOpen(file.getAbsolutePath(), Math.min(4, Math.max(1, cores - 1)));
        if (handle == 0) throw new IllegalStateException("Cannot load speech model");
        current = file;
    }

    private static void close() {
        synchronized (LOCK) {
            if (handle != 0) nativeClose(handle);
            handle = 0;
            current = null;
        }
    }

    static void unload() {
        WORKER.execute(OfflineSpeechEngine::close);
    }

    static void cancel(AtomicBoolean flag) {
        synchronized (LOCK) {
            flag.set(true);
            if (owner == flag) nativeCancel(handle);
        }
    }

    // A null buffer preloads the model during speech, without blocking the microphone thread.
    static Future<String> submit(File file, AtomicBoolean flag, float[] buffer, int count) {
        return WORKER.submit(() -> {
            if (flag.get()) throw new CancellationException();
            if (release != null) release.cancel(false);
            try {
                open(file);
                if (buffer == null) return "";
                synchronized (LOCK) {
                    if (flag.get()) throw new CancellationException();
                    owner = flag;
                }
                byte[] utf8 = nativeTranscribe(handle, buffer, count);
                return new String(utf8, StandardCharsets.UTF_8).trim();
            } finally {
                synchronized (LOCK) { owner = null; }
                release = WORKER.schedule(OfflineSpeechEngine::close, 45, TimeUnit.SECONDS);
            }
        });
    }

    private static native long nativeOpen(String path, int threads);
    private static native byte[] nativeTranscribe(long handle, float[] audio, int length);
    private static native void nativeCancel(long handle);
    private static native void nativeClose(long handle);
}
