package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.security.LockoutTracker;

import java.util.Arrays;

public class UnlockViewModel extends DearestViewModel {

    public static final int MIN_PASSPHRASE_LENGTH = 8;

    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<Long> lockoutRemainingMs = new MutableLiveData<>(0L);

    private final LockoutTracker lockout;

    public UnlockViewModel(@NonNull Application application) {
        super(application);
        lockout = new LockoutTracker(application);
        lockoutRemainingMs.setValue(lockout.remainingMs());
    }

    public LiveData<Boolean> busy() { return busy; }
    public LiveData<String> error() { return error; }
    public LiveData<Long> lockoutRemainingMs() { return lockoutRemainingMs; }

    public void unlock(char[] passphrase) {
        error.setValue(null);

        if (lockout.isLockedOut()) {
            Arrays.fill(passphrase, '\0');
            lockoutRemainingMs.setValue(lockout.remainingMs());
            error.setValue(string(R.string.error_too_many_attempts));
            return;
        }

        busy.setValue(true);
        io.execute(() -> {
            boolean ok = keyManager().unlock(passphrase);
            main.post(() -> {
                busy.setValue(false);
                if (ok) {
                    lockout.reset();
                    lockoutRemainingMs.setValue(0L);
                    app().onUnlocked();
                } else {
                    long wait = lockout.recordFailure();
                    lockoutRemainingMs.setValue(wait);
                    error.setValue(string(wait > 0L
                            ? R.string.error_passphrase_incorrect_wait
                            : R.string.error_passphrase_incorrect));
                }
            });
        });
    }

    private String string(int res) {
        return getApplication().getString(res);
    }
}
