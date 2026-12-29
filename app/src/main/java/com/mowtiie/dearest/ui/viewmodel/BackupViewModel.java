package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.backup.BackupManager;
import com.mowtiie.dearest.backup.BackupManager.Format;

import java.util.Arrays;
import java.util.function.BooleanSupplier;

/**
 * Runs exports and imports. The file picker sends the app to the background, so it can auto-lock
 * before the user has chosen a file; the work then waits here and runs once the journal is unlocked.
 */
public class BackupViewModel extends DearestViewModel {

    private final BackupManager backupManager;
    private final BooleanSupplier locked;

    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<String> message = new MutableLiveData<>();

    private char[] password;
    private Runnable waiting;

    public BackupViewModel(@NonNull Application application) {
        this(application, DearestApp.from(application).backupManager(),
                () -> !Boolean.FALSE.equals(DearestApp.from(application).lockState().getValue()));
    }

    @VisibleForTesting
    public BackupViewModel(@NonNull Application application, BackupManager backupManager,
                           BooleanSupplier locked) {
        super(application);
        this.backupManager = backupManager;
        this.locked = locked;
    }

    public LiveData<Boolean> busy() { return busy; }

    /** The outcome to show once, then clear with {@link #messageShown()}. */
    public LiveData<String> message() { return message; }

    public void messageShown() {
        message.setValue(null);
    }

    /** Takes ownership of the password for the backup whose file is about to be chosen. */
    public void setPassword(char[] newPassword) {
        wipePassword();
        password = newPassword;
    }

    /** @param target the chosen file, or null if the user backed out of the picker. */
    public void saveBackup(@Nullable Uri target) {
        if (target == null) {
            wipePassword();
            return;
        }
        if (password == null) {
            // The app was restarted while the picker was open, so the password is gone.
            message.setValue(getApplication().getString(R.string.error_generic));
            return;
        }
        runWhenUnlocked(() -> {
            char[] handedOver = password;
            password = null;
            backupManager.exportEncrypted(target, handedOver, (ok, error) -> finish(ok, error, R.string.backup_saved));
        });
    }

    public void savePlain(@Nullable Uri target, Format format) {
        if (target == null) return;
        runWhenUnlocked(() -> backupManager.exportPlain(target, format,
                (ok, error) -> finish(ok, error, R.string.export_saved)));
    }

    /**
     * @param filePassword the password of an encrypted backup, which this takes ownership of, or
     *                     null for a plain export.
     */
    public void importFile(@NonNull Uri source, @Nullable char[] filePassword, boolean replaceAll) {
        wipePassword();
        password = filePassword;
        boolean encrypted = filePassword != null;
        runWhenUnlocked(() -> {
            BackupManager.Callback done = (ok, error) -> finish(ok, error, R.string.backup_restored);
            if (encrypted) {
                char[] handedOver = password;
                password = null;
                backupManager.importEncrypted(source, handedOver, replaceAll, done);
            } else {
                backupManager.importPlain(source, replaceAll, done);
            }
        });
    }

    /** Starts what was waiting for the journal to be unlocked, if any. */
    public void onUnlocked() {
        if (waiting == null) return;
        Runnable work = waiting;
        waiting = null;
        start(work);
    }

    private void runWhenUnlocked(Runnable work) {
        if (locked.getAsBoolean()) {
            waiting = work;
        } else {
            start(work);
        }
    }

    private void start(Runnable work) {
        busy.setValue(true);
        work.run();
    }

    private void finish(boolean ok, @Nullable String error, int successRes) {
        busy.setValue(false);
        message.setValue(ok ? getApplication().getString(successRes)
                : error != null ? error : getApplication().getString(R.string.error_generic));
    }

    private void wipePassword() {
        if (password != null) Arrays.fill(password, '\0');
        password = null;
    }

    @Override
    protected void onCleared() {
        // A password still waiting for the picker or the unlock must not outlive the screen.
        waiting = null;
        wipePassword();
        super.onCleared();
    }
}
