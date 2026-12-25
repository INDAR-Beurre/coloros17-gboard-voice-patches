package dev.coloros17.gboard.extension.offline;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/** Reads the 16 kHz, signed little-endian mono stream owned by JetsonLiteRecognizer.
 * Gboard closes it on ✓. On ✕ it cancels the completion future before closing the stream. */
final class OfflineSession implements Runnable {
    private static final int RATE = 16000;
    private static final int FRAME = RATE / 50;
    private static final int MAX_CHUNK = 25 * RATE;
    private final File model;
    private final InputStream input;
    private final Locale locale;
    private final RamblerHost host;
    private final Object result;
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final List<Future<String>> segments = new ArrayList<>();

    OfflineSession(File model, InputStream input, Locale locale, RamblerHost host, Object result) {
        this.model = model;
        this.input = input;
        this.locale = locale;
        this.host = host;
        this.result = result;
    }

    void start() {
        host.onCancelled(result, () -> OfflineSpeechEngine.cancel(cancelled), Runnable::run);
        new Thread(this, "Rambler audio").start();
    }

    @Override public void run() {
        try {
            Future<String> preload = OfflineSpeechEngine.submit(model, cancelled, null, 0);
            capture();
            if (cancelled.get()) return;
            preload.get();
            StringBuilder transcript = new StringBuilder();
            for (Future<String> segment : segments) {
                String text = segment.get();
                if (text.isEmpty()) continue;
                if (transcript.length() > 0) transcript.append(' ');
                transcript.append(text);
            }
            if (cancelled.get()) return;
            String clean = DictationCleaner.clean(transcript.toString(), host.precedingText(), locale);
            if (clean.isEmpty()) throw new IOException("No speech recognized");
            if (!cancelled.get()) host.onTranscript(result, clean);
        } catch (Exception | LinkageError failure) {
            if (!cancelled.get()) {
                OfflineSpeechEngine.cancel(cancelled);
                host.onFailure(result, failure);
            }
        }
    }

    private void capture() throws IOException {
        byte[] frame = new byte[FRAME * 2];
        float[] samples = new float[MAX_CHUNK];
        int count = 0, voiced = 0, quiet = 0, frames = 0;
        double floor = 0.00012;
        boolean speaking = false;
        try (InputStream stream = input) {
            while (!cancelled.get()) {
                int bytes = 0;
                while (bytes < frame.length && !cancelled.get()) {
                    int n = stream.read(frame, bytes, frame.length - bytes);
                    if (n < 0) break;
                    bytes += n;
                }
                if (bytes < 2 || cancelled.get()) break;
                double sum = 0;
                for (int j = 1; j < bytes; j += 2) {
                    float value = ((frame[j] << 8) | (frame[j - 1] & 255)) / 32768f;
                    samples[count++] = value;
                    sum += value * value;
                }
                double rms = Math.sqrt(sum / (bytes / 2));
                // Quiet microphones can peak below -55 dBFS. Follow their noise floor
                // instead of rejecting an entire utterance at a fixed loudness cutoff.
                floor += (rms - floor) * (rms < floor ? 0.16 : 0.002);
                double threshold = Math.max(0.00020, Math.min(0.003, floor * 3));
                int level = (int) Math.max(0, Math.min(100, 20 + 42 * Math.log10((rms + 1e-7) / threshold)));
                if (++frames % 2 == 0) host.onAudioLevel(level);
                if (rms > threshold) {
                    quiet = 0;
                    if (++voiced >= 3 && !speaking) {
                        speaking = true;
                        host.onSpeechStarted();
                    }
                } else {
                    quiet++;
                }
                if (!speaking && frames >= 500) break;
                // Let Gboard determine the end of a turn. Start working on longer passages
                // during natural pauses and bound the size of a single inference graph.
                if (count == MAX_CHUNK || (count >= 10 * RATE && quiet >= 20)) {
                    if (voiced >= 3) queue(samples, count);
                    samples = new float[MAX_CHUNK];
                    count = voiced = quiet = 0;
                }
                if (bytes < frame.length) break;
            }
        }
        if (cancelled.get()) throw new CancellationException();
        if (voiced >= 3 && count >= FRAME * 3) queue(samples, count);
    }

    private void queue(float[] samples, int count) throws IOException {
        if (segments.size() >= 4 && !segments.get(segments.size() - 4).isDone()) {
            throw new IOException("Speech processing is falling behind");
        }
        segments.add(OfflineSpeechEngine.submit(model, cancelled, samples, count));
    }
}
