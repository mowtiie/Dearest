package com.mowtiie.dearest.backup;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.Nullable;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.repository.DearestRepository;
import com.mowtiie.dearest.security.BackupCrypto;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class BackupManager {

    /** Far above any real journal; stops a huge file from exhausting memory on import. */
    static final long MAX_BACKUP_BYTES = 64L * 1024 * 1024;

    public enum Format { JSON, CSV, TEXT }

    /** What a file chosen for import turned out to be. */
    public enum FileKind { ENCRYPTED, PLAIN, UNKNOWN }

    public interface KindCallback {
        void onResult(FileKind kind);
    }

    public interface Callback {
        void onComplete(boolean success, @Nullable String message);
    }

    private final Context appContext;
    private final DearestRepository repository;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    public BackupManager(Context context, DearestRepository repository) {
        this.appContext = context.getApplicationContext();
        this.repository = repository;
    }

    public void exportEncrypted(Uri target, char[] password, Callback cb) {
        loadUnlocked(cb, () -> Arrays.fill(password, '\0'), data -> io.execute(() -> {
            boolean ok = false;
            String message = null;
            try (OutputStream os = appContext.getContentResolver().openOutputStream(target, "wt")) {
                if (os == null) throw new IOException("Could not open the file");
                byte[] json = BackupSerializer.toJson(data)
                        .getBytes(StandardCharsets.UTF_8);
                String envelope = BackupCrypto.encrypt(json, password);
                os.write(envelope.getBytes(StandardCharsets.UTF_8));
                ok = true;
            } catch (Exception e) {
                message = appContext.getString(R.string.error_generic);
            } finally {
                // BackupCrypto wipes it once used; this covers a failure before that point.
                Arrays.fill(password, '\0');
            }
            done(cb, ok, message);
        }));
    }

    public void exportPlain(Uri target, Format format, Callback cb) {
        loadUnlocked(cb, () -> {}, data -> io.execute(() -> {
            boolean ok = false;
            String message = null;
            try (OutputStream os = appContext.getContentResolver().openOutputStream(target, "wt")) {
                if (os == null) throw new IOException("Could not open the file");                String content;
                switch (format) {
                    case JSON: content = BackupSerializer.toJson(data); break;
                    case CSV:  content = BackupSerializer.toCsv(data); break;
                    default:   content = BackupSerializer.toPlainText(data); break;
                }
                os.write(content.getBytes(StandardCharsets.UTF_8));
                ok = true;
            } catch (Exception e) {
                message = appContext.getString(R.string.error_generic);
            }
            done(cb, ok, message);
        }));
    }

    /**
     * Hands over the journal, or fails without touching the target file when it is locked. The app
     * can auto-lock while the user is still choosing where to save.
     */
    private void loadUnlocked(Callback cb, Runnable onLocked,
                              DearestRepository.ResultCallback<BackupData> export) {
        repository.loadAll(data -> {
            if (data == null) {
                onLocked.run();
                cb.onComplete(false, appContext.getString(R.string.error_vault_locked));
                return;
            }
            export.onResult(data);
        });
    }

    public void inspect(Uri source, KindCallback cb) {
        io.execute(() -> {
            FileKind kind = FileKind.UNKNOWN;
            try {
                String content = readAll(source);
                if (BackupCrypto.isEnvelope(content)) {
                    kind = FileKind.ENCRYPTED;
                } else {
                    BackupSerializer.fromJson(content);
                    kind = FileKind.PLAIN;
                }
            } catch (Exception e) {
                // Unreadable, too large or not ours: all the same to the person choosing it.
            }
            FileKind result = kind;
            main.post(() -> cb.onResult(result));
        });
    }

    public void importPlain(Uri source, boolean replaceAll, Callback cb) {
        io.execute(() -> {
            try {
                apply(BackupSerializer.fromJson(readAll(source)), replaceAll, cb);
            } catch (Exception e) {
                done(cb, false, appContext.getString(R.string.import_not_an_export));
            }
        });
    }

    /** A journal needs a notebook to write in, so nothing may replace it with none. */
    private void apply(BackupData data, boolean replaceAll, Callback cb) {
        if (replaceAll && data.notebooks.isEmpty()) {
            done(cb, false, appContext.getString(R.string.import_not_an_export));
            return;
        }
        repository.importAll(data, replaceAll, cb::onComplete);
    }

    public void importEncrypted(Uri source, char[] password, boolean replaceAll, Callback cb) {
        io.execute(() -> {
            try {
                String envelope = readAll(source);
                byte[] json = BackupCrypto.decrypt(envelope, password);
                BackupData data = BackupSerializer.fromJson(
                        new String(json, StandardCharsets.UTF_8));
                apply(data, replaceAll, cb);
            } catch (Exception e) {
                done(cb, false, appContext.getString(R.string.backup_import_failed));
            } finally {
                Arrays.fill(password, '\0');
            }
        });
    }

    private String readAll(Uri source) throws IOException {
        try (InputStream is = appContext.getContentResolver().openInputStream(source)) {
            if (is == null) throw new IOException("Could not open the file");
            return new String(readLimited(is, MAX_BACKUP_BYTES), StandardCharsets.UTF_8);
        }
    }

    /** Reads a stream fully, refusing anything larger than {@code max} bytes. */
    static byte[] readLimited(InputStream is, long max) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = is.read(buffer)) != -1) {
            total += read;
            if (total > max) throw new IOException("File is too large to be a Dearest backup");
            bos.write(buffer, 0, read);
        }
        return bos.toByteArray();
    }

    private void done(Callback cb, boolean ok, @Nullable String message) {
        main.post(() -> cb.onComplete(ok, message));
    }
}
