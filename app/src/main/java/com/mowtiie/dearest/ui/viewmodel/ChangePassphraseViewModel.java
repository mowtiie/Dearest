package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.security.KeyManagerException;
import com.mowtiie.dearest.security.LockoutTracker;

import java.util.Arrays;

/** Sets, changes or removes the passphrase. Every method takes over and wipes its arrays. */
public class ChangePassphraseViewModel extends DearestViewModel {

    public enum Mode { SET, CHANGE, REMOVE }

    public enum ErrorField { CURRENT, NEW, CONFIRM }

    private final MutableLiveData<Boolean> busy    = new MutableLiveData<>(false);
    private final MutableLiveData<String>  error   = new MutableLiveData<>();
    private final MutableLiveData<ErrorField> errorField = new MutableLiveData<>();
    private final MutableLiveData<Boolean> success = new MutableLiveData<>(false);

    private final LockoutTracker lockout;

    public ChangePassphraseViewModel(@NonNull Application application) {
        super(application);
        lockout = new LockoutTracker(application);
    }

    public LiveData<Boolean>    busy()       { return busy; }
    public LiveData<String>     error()      { return error; }
    public LiveData<ErrorField> errorField() { return errorField; }
    public LiveData<Boolean>    success()    { return success; }

    public void set(char[] newPassphrase, char[] confirmation) {
        error.setValue(null);
        if (!acceptable(newPassphrase, confirmation)) {
            wipe(newPassphrase);
            wipe(confirmation);
            return;
        }
        wipe(confirmation);
        run(() -> {
            keyManager().setPassphrase(newPassphrase);
            return true;
        });
    }

    /** Guesses here and in {@link #remove} count towards the same wait as on the unlock screen. */
    public void change(char[] current, char[] newPassphrase, char[] confirmation) {
        error.setValue(null);
        if (!acceptable(newPassphrase, confirmation)) {
            wipe(current);
            wipe(newPassphrase);
            wipe(confirmation);
            return;
        }
        wipe(confirmation);
        if (lockedOut()) {
            wipe(current);
            wipe(newPassphrase);
            return;
        }
        run(() -> counted(keyManager().changePassphrase(current, newPassphrase)));
    }

    public void remove(char[] current) {
        error.setValue(null);
        if (lockedOut()) {
            wipe(current);
            return;
        }
        run(() -> {
            boolean removed = counted(keyManager().removePassphrase(current));
            if (removed) app().biometricGate().disable();
            return removed;
        });
    }

    private boolean lockedOut() {
        if (!lockout.isLockedOut()) return false;
        emitError(ErrorField.CURRENT, string(R.string.error_too_many_attempts));
        return true;
    }

    private boolean counted(boolean rightPassphrase) {
        if (rightPassphrase) lockout.reset();
        else lockout.recordFailure();
        return rightPassphrase;
    }

    private interface KeyWork {
        /** @return false if the current passphrase was wrong. */
        boolean run();
    }

    private void run(KeyWork work) {
        busy.setValue(true);
        io.execute(() -> {
            Boolean ok = null;
            try {
                ok = work.run();
            } catch (KeyManagerException failed) {
                // The old passphrase, or lack of one, is still in force.
            }
            Boolean result = ok;
            main.post(() -> {
                busy.setValue(false);
                if (result == null) {
                    emitError(ErrorField.CURRENT, string(R.string.error_generic));
                } else if (result) {
                    success.setValue(true);
                } else {
                    emitError(ErrorField.CURRENT, string(R.string.error_current_passphrase_incorrect));
                }
            });
        });
    }

    private boolean acceptable(char[] newPassphrase, char[] confirmation) {
        if (!Arrays.equals(newPassphrase, confirmation)) {
            emitError(ErrorField.CONFIRM, string(R.string.error_passphrases_differ));
            return false;
        }
        if (newPassphrase.length < UnlockViewModel.MIN_PASSPHRASE_LENGTH) {
            emitError(ErrorField.NEW, getApplication().getResources().getQuantityString(
                    R.plurals.error_passphrase_short, UnlockViewModel.MIN_PASSPHRASE_LENGTH,
                    UnlockViewModel.MIN_PASSPHRASE_LENGTH));
            return false;
        }
        return true;
    }

    private void emitError(ErrorField field, String message) {
        errorField.setValue(field);
        error.setValue(message);
    }

    private String string(int res) {
        return getApplication().getString(res);
    }

    private static void wipe(@Nullable char[] array) {
        if (array != null) Arrays.fill(array, '\0');
    }
}
