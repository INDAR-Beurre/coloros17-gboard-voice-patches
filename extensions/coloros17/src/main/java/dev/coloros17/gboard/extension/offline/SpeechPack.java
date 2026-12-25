package dev.coloros17.gboard.extension.offline;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;

/** Only complete, verified speech packs ever appear at a path opened by JNI. */
enum SpeechPack {
    COMPACT("q4", "Compact", 188327616, "0f1036572d50b611f516eccf1de3cd6d575099112888f8439d3afc87f9b45363"),
    ACCURATE("q5", "Higher accuracy", 221505216, "a176517cae2ca659a5967fc6be2cbcef3713f7df712eb6e8c50facc065e1911b");

    private static final String BASE = "https://huggingface.co/qvac/TranscribePsy2-250M-EU-sub-ggufs/resolve/"
            + "f1e93df6b578d31f9f48a74b588f3de6c7206cab/transcribepsy2-250m-eu-sub-";
    final String id;
    final String label;
    final int size;
    final String sha256;

    SpeechPack(String id, String label, int size, String sha256) {
        this.id = id;
        this.label = label + " · " + Math.round(size / 1_000_000.0) + " MB";
        this.size = size;
        this.sha256 = sha256;
    }

    URL url() throws IOException {
        return new URL(BASE + id + "_0-imat.gguf");
    }

    File file(File dir) {
        return new File(dir, "transcribepsy2-" + id + ".gguf");
    }

    static SpeechPack installed(File dir) {
        for (SpeechPack pack : values()) {
            if (pack.file(dir).length() == pack.size) return pack;
        }
        return null;
    }

    void install(File dir, InputStream source, IntConsumer progress) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot create speech folder");
        File partial = new File(dir, "download.part");
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (FileOutputStream output = new FileOutputStream(partial)) {
                if (dir.getUsableSpace() < size + 8_000_000L) throw new IOException("Insufficient space");
                byte[] buffer = new byte[64 * 1024];
                int total = 0;
                for (int count; (count = source.read(buffer)) != -1;) {
                    if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                    total += count;
                    if (total > size) throw new IOException("Unexpected model size");
                    digest.update(buffer, 0, count);
                    output.write(buffer, 0, count);
                    progress.accept((int) (100L * total / size));
                }
                if (total != size) throw new IOException("Incomplete model");
                byte[] actual = digest.digest();
                for (int i = 0; i < actual.length; i++) {
                    if ((actual[i] & 255) != Integer.parseInt(sha256.substring(i * 2, i * 2 + 2), 16)) {
                        throw new IOException("Invalid model checksum");
                    }
                }
                output.getFD().sync();
            }
            if (Thread.currentThread().isInterrupted()) throw new CancellationException();
            Files.move(partial.toPath(), file(dir).toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            for (SpeechPack other : values()) {
                if (other != this) Files.deleteIfExists(other.file(dir).toPath());
            }
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        } finally {
            partial.delete();
        }
    }
}
