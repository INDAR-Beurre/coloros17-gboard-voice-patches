package dev.coloros17.gboard.extension.offline;

import java.util.concurrent.Executor;

/** Implemented on Gboard's session resolver by OfflineRamblerPatch. */
public interface RamblerHost {
    CharSequence precedingText();
    void onSpeechStarted();
    void onAudioLevel(int level);
    void onCancelled(Object result, Runnable callback, Executor executor);
    void onTranscript(Object result, String transcript);
    void onFailure(Object result, Throwable failure);
}
