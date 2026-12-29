package com.mowtiie.dearest;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ProcessLifecycleOwner;

import com.mowtiie.dearest.backup.BackupManager;
import com.mowtiie.dearest.crash.CrashHandler;
import com.mowtiie.dearest.data.db.DearestDatabase;
import com.mowtiie.dearest.data.repository.DearestRepository;
import com.mowtiie.dearest.display.DisplayPrefs;
import com.mowtiie.dearest.display.PrivacyScreenGuard;
import com.mowtiie.dearest.notification.ReminderScheduler;
import com.mowtiie.dearest.security.BiometricGate;
import com.mowtiie.dearest.security.KeyManager;
import com.mowtiie.dearest.security.KeyManagerException;
import com.mowtiie.dearest.security.LockoutTracker;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.DynamicColorsOptions;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DearestApp extends Application implements DefaultLifecycleObserver {

    public static final long LOCK_IMMEDIATELY = 0L;

    private static final String PREFS = "dearest_settings";
    private static final String KEY_LOCK_TIMEOUT_MS = "lock_timeout_ms";
    private static final long   DEFAULT_TIMEOUT_MS  = 60_000L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<Boolean> locked = new MutableLiveData<>(true);
    private final MutableLiveData<Boolean> passphraseSet = new MutableLiveData<>(false);
    private final Runnable lockRunnable = this::lockNow;
    private boolean autoLockSuppressed;
    private final ExecutorService keyExecutor = Executors.newSingleThreadExecutor();
    private boolean opening;
    private boolean openFailed;
    private boolean databaseFailed;

    private KeyManager keyManager;
    private DearestRepository repository;
    private BiometricGate biometricGate;
    private BackupManager backupManager;
    private DisplayPrefs displayPrefs;
    private SharedPreferences settings;

    @Override
    public void onCreate() {
        super.onCreate();

        CrashHandler.install(this);

        displayPrefs = new DisplayPrefs(this);

        applyThemeMode(displayPrefs.getThemeMode());
        DearestDatabase.loadLibrary();
        ReminderScheduler.ensureChannel(this);

        settings   = getSharedPreferences(PREFS, MODE_PRIVATE);
        keyManager = new KeyManager(this);
        passphraseSet.setValue(keyManager.hasPassphrase());
        repository = DearestRepository.getInstance(this, keyManager);
        biometricGate = new BiometricGate(this, keyManager);
        backupManager = new BackupManager(this, repository);

        DynamicColors.applyToActivitiesIfAvailable(this,
                new DynamicColorsOptions.Builder()
                        .setPrecondition((activity, provider) -> displayPrefs.isDynamicColorEnabled())
                        .build());

        PrivacyScreenGuard.install(this, displayPrefs);

        ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
    }

    private static void applyThemeMode(String mode) {
        int nightMode;
        switch (mode) {
            case DisplayPrefs.THEME_LIGHT: nightMode = AppCompatDelegate.MODE_NIGHT_NO; break;
            case DisplayPrefs.THEME_DARK:  nightMode = AppCompatDelegate.MODE_NIGHT_YES; break;
            default:                       nightMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM; break;
        }
        AppCompatDelegate.setDefaultNightMode(nightMode);
    }

    public static DearestApp from(Context context) {
        return (DearestApp) context.getApplicationContext();
    }

    public KeyManager keyManager() {
        return keyManager;
    }

    public DearestRepository repository() {
        return repository;
    }

    public BiometricGate biometricGate() {
        return biometricGate;
    }

    public BackupManager backupManager() {
        return backupManager;
    }

    public DisplayPrefs displayPrefs() {
        return displayPrefs;
    }

    public void setThemeMode(String mode) {
        displayPrefs.setThemeMode(mode);
        applyThemeMode(mode);
    }

    public LiveData<Boolean> lockState() {
        return locked;
    }

    /** Whether there is a passphrase, for screens that offer different things with one. */
    public LiveData<Boolean> passphraseState() {
        return passphraseSet;
    }

    /** Call on the main thread after setting, changing or removing the passphrase. */
    public void refreshPassphraseState() {
        passphraseSet.setValue(keyManager.hasPassphrase());
    }

    public void onUnlocked() {
        mainHandler.removeCallbacks(lockRunnable);
        repository.open(open -> {
            // Locked again while the database was opening.
            if (!keyManager.isUnlocked()) return;
            databaseFailed = !open;
            openFailed = !open;
            if (!open) keyManager.lock();
            // On failure this says "still locked" again, so the screen in front shows the problem.
            locked.setValue(!open);
        });
    }

    /** Whether the key was right but the journal file could not be opened. */
    public boolean databaseFailed() {
        return databaseFailed;
    }

    /**
     * Whether a person has to act before the journal opens. If not, which is the case without a
     * passphrase, this opens it.
     */
    public boolean requiresUnlockScreen() {
        if (keyManager.hasPassphrase() || openFailed) return true;
        openWithoutPassphrase();
        return false;
    }

    /** Tries again after the device key failed to open the journal. */
    public void retryOpening() {
        openFailed = false;
        databaseFailed = false;
        // With a passphrase there is nothing to try until it is entered again.
        if (!keyManager.hasPassphrase()) openWithoutPassphrase();
    }

    /** Erases a journal whose device key no longer works, and begins an empty one. */
    public void startOver() {
        if (opening || keyManager.hasPassphrase() || !openFailed) return;
        keyManager.resetVault();
        deleteDatabase(DearestDatabase.DB_NAME);
        biometricGate.disable();
        new LockoutTracker(this).reset();
        retryOpening();
    }

    private void openWithoutPassphrase() {
        if (opening) return;
        opening = true;
        keyExecutor.execute(() -> {
            boolean ok = openWithDeviceKey();
            mainHandler.post(() -> {
                opening = false;
                if (ok) {
                    onUnlocked();
                } else {
                    openFailed = true;
                    // Says "still locked" again, so the screen in front shows the problem.
                    locked.setValue(true);
                }
            });
        });
    }

    private boolean openWithDeviceKey() {
        try {
            if (keyManager.isUnlocked()) return true;
            if (keyManager.isInitialized()) return keyManager.unlockWithDeviceKey();
            // A journal whose key record is gone must not get a new key laid over it.
            if (getDatabasePath(DearestDatabase.DB_NAME).exists()) return false;
            keyManager.setupWithoutPassphrase();
            return true;
        } catch (KeyManagerException e) {
            return false;
        }
    }

    /** Does nothing without a passphrase, since there would be nothing to unlock with. */
    public void lockNow() {
        if (!keyManager.hasPassphrase()) return;
        mainHandler.removeCallbacks(lockRunnable);
        repository.close();
        keyManager.lock();
        locked.setValue(true);
    }

    public long getLockTimeoutMs() {
        return settings.getLong(KEY_LOCK_TIMEOUT_MS, DEFAULT_TIMEOUT_MS);
    }

    public void setLockTimeoutMs(long timeoutMs) {
        settings.edit().putLong(KEY_LOCK_TIMEOUT_MS, timeoutMs).apply();
    }

    public void setAutoLockSuppressed(boolean suppressed) {
        this.autoLockSuppressed = suppressed;
        if (!suppressed && !ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            onStop(ProcessLifecycleOwner.get());
        }
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        mainHandler.removeCallbacks(lockRunnable);
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        if (!keyManager.isUnlocked() || !keyManager.hasPassphrase()) return;
        if (autoLockSuppressed) return;

        long timeout = getLockTimeoutMs();
        if (timeout <= LOCK_IMMEDIATELY) {
            lockNow();
        } else {
            mainHandler.postDelayed(lockRunnable, timeout);
        }
    }
}