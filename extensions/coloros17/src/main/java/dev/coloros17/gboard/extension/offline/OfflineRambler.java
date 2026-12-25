package dev.coloros17.gboard.extension.offline;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;

import java.io.File;
import java.io.InputStream;
import java.util.Locale;

/** Called by the patched SpeechRecognitionFactory only for a Rambler voice session. */
public final class OfflineRambler {
    private OfflineRambler() {}

    static File directory(Context context) {
        return new File(context.getNoBackupFilesDir(), "offline-rambler");
    }

    static File preferLocal(File dir) {
        return new File(dir, "prefer-local");
    }

    public static boolean available(Context context) {
        try {
            return Build.VERSION.SDK_INT >= 28 && android.os.Process.is64Bit()
                    && SpeechPack.installed(directory(context)) != null;
        } catch (RuntimeException locked) {
            return false;
        }
    }

    public static boolean useLocal(Context context) {
        if (!available(context)) return false;
        try {
            if (preferLocal(directory(context)).exists()) return true;
            ConnectivityManager cm = context.getSystemService(ConnectivityManager.class);
            NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
            return caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (RuntimeException unavailable) {
            return true;
        }
    }

    public static boolean begin(Context context, InputStream audio, Locale locale,
                                RamblerHost host, Object result) {
        if (!available(context)) return false;
        File dir = directory(context);
        SpeechPack pack = SpeechPack.installed(dir);
        if (pack == null) return false;
        new OfflineSession(pack.file(dir), audio, locale, host, result).start();
        return true;
    }
}
