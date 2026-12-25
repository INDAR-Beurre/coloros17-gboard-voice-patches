package dev.coloros17.gboard.extension.offline;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.concurrent.CancellationException;

import javax.net.ssl.HttpsURLConnection;

/** The download belongs to the process. Rotating or leaving Settings detaches the progress UI. */
public final class OfflineSettings {
    private static final int PICK_PACK = 0x4717;
    private static volatile Thread installing;
    private static volatile String message;
    private static volatile int percent;
    private final Activity activity;
    private final File directory;
    private final TextView status, compact, accurate, prefer, remove, action;
    private final Runnable refresh = this::refresh;

    public OfflineSettings(Activity activity, LinearLayout card, boolean dark, int accent) {
        this.activity = activity;
        directory = OfflineRambler.directory(activity);
        status = row(card, dark ? 0xffeeeeee : 0xff202020, null);
        compact = row(card, accent, v -> confirm(SpeechPack.COMPACT));
        accurate = row(card, accent, v -> confirm(SpeechPack.ACCURATE));
        prefer = row(card, accent, v -> {
            File flag = OfflineRambler.preferLocal(directory);
            try {
                if (flag.exists()) Files.delete(flag.toPath());
                else Files.createFile(flag.toPath());
                message = null;
            } catch (IOException e) {
                message = "Could not save your preference.";
            }
            refresh();
        });
        remove = row(card, accent, v -> new AlertDialog.Builder(activity)
                .setMessage("Remove the offline speech pack from this device?")
                .setNegativeButton("Cancel", null).setPositiveButton("Remove", (d, i) -> remove()).show());
        action = row(card, accent, v -> {
            Thread pending = installing;
            if (pending != null) {
                pending.interrupt();
                message = "Cancelling…";
            } else {
                Intent file = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*");
                try {
                    activity.startActivityForResult(file, PICK_PACK);
                } catch (android.content.ActivityNotFoundException e) {
                    message = "No file picker available.";
                }
            }
            refresh();
        });
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { refresh(); }
            @Override public void onViewDetachedFromWindow(View v) { status.removeCallbacks(refresh); }
        });
        refresh();
    }

    private TextView row(LinearLayout parent, int color, View.OnClickListener click) {
        TextView text = new TextView(activity);
        int pad = Math.round(16 * activity.getResources().getDisplayMetrics().density);
        text.setTextSize(15);
        text.setPadding(pad, pad, pad, pad);
        text.setMinHeight(3 * pad);
        text.setTextColor(color);
        if (click != null) {
            text.setOnClickListener(click);
            text.setFocusable(true);
        }
        parent.addView(text, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        return text;
    }

    private void refresh() {
        status.removeCallbacks(refresh);
        SpeechPack pack = SpeechPack.installed(directory);
        boolean local = OfflineRambler.preferLocal(directory).exists();
        boolean busy = installing != null;
        String state = pack == null ? "Download one pack for English, German and French."
                : pack.label + (local ? " · On-device preferred" : " · Automatic offline fallback");
        status.setText(state + "\n" + (message != null ? message + (busy ? "  " + percent + "%" : "")
                : "Rambler keeps its light bar. Local dictation formats numbers, lists and corrections on this phone."));
        compact.setVisibility(busy || pack == SpeechPack.COMPACT ? View.GONE : View.VISIBLE);
        accurate.setVisibility(busy || pack == SpeechPack.ACCURATE ? View.GONE : View.VISIBLE);
        compact.setText("Download " + SpeechPack.COMPACT.label);
        accurate.setText("Download " + SpeechPack.ACCURATE.label);
        prefer.setVisibility(pack == null || busy ? View.GONE : View.VISIBLE);
        prefer.setText(local ? "Use Google when online" : "Prefer on-device even when online");
        remove.setVisibility(pack == null || busy ? View.GONE : View.VISIBLE);
        remove.setText("Remove speech pack");
        action.setText(busy ? "Cancel" : "Import a downloaded GGUF file");
        if (busy && status.isAttachedToWindow()) status.postDelayed(refresh, 400);
    }

    private void confirm(SpeechPack pack) {
        new AlertDialog.Builder(activity).setTitle(pack.label)
                .setMessage("Download QVAC TranscribePsy2 from Hugging Face? This replaces any existing pack after verification. Mobile data charges may apply.")
                .setNegativeButton("Cancel", null).setPositiveButton("Download", (d, i) -> start(pack, null)).show();
    }

    public void onActivityResult(int request, int result, Intent data) {
        if (request != PICK_PACK || result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        new AlertDialog.Builder(activity).setTitle("Which pack did you download?")
                .setItems(new String[]{SpeechPack.COMPACT.label, SpeechPack.ACCURATE.label},
                        (d, i) -> start(SpeechPack.values()[i], uri)).show();
    }

    private void remove() {
        if (installing != null) return;
        OfflineSpeechEngine.unload();
        try {
            for (SpeechPack pack : SpeechPack.values()) Files.deleteIfExists(pack.file(directory).toPath());
            Files.deleteIfExists(OfflineRambler.preferLocal(directory).toPath());
            message = null;
        } catch (IOException e) {
            message = "Could not remove the speech pack.";
        }
        refresh();
    }

    private void start(SpeechPack pack, Uri uri) {
        if (installing != null) return;
        message = uri == null ? "Downloading…" : "Verifying file…";
        percent = 0;
        Context app = activity.getApplicationContext();
        installing = new Thread(() -> install(app, pack, uri), "Rambler model install");
        installing.start();
        refresh();
    }

    private static void install(Context app, SpeechPack pack, Uri uri) {
        HttpsURLConnection connection = null;
        try {
            if (uri == null) {
                connection = (HttpsURLConnection) pack.url().openConnection();
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setUseCaches(false);
                if (connection.getResponseCode() != 200) throw new IOException("Download failed");
            }
            try (InputStream in = uri == null ? connection.getInputStream() : app.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException("Cannot read model");
                pack.install(OfflineRambler.directory(app), in, value -> percent = value);
            }
            OfflineSpeechEngine.unload();
            message = null;
        } catch (CancellationException cancelled) {
            message = "Installation cancelled.";
        } catch (IOException | RuntimeException failed) {
            message = Thread.currentThread().isInterrupted() ? "Installation cancelled." : uri == null
                    ? "Download failed. Check storage and connection or import the verified file."
                    : "Import failed. Check storage and select the matching TranscribePsy2 file.";
        } finally {
            if (connection != null) connection.disconnect();
            installing = null;
        }
    }
}
