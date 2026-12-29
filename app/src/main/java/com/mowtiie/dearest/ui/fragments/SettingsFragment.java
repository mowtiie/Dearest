package com.mowtiie.dearest.ui.fragments;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.display.DisplayPrefs;
import com.mowtiie.dearest.notification.ReminderPrefs;
import com.mowtiie.dearest.notification.ReminderScheduler;
import com.mowtiie.dearest.security.BiometricGate;
import com.mowtiie.dearest.ui.activities.LicenseActivity;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel.Mode;
import com.google.android.material.color.DynamicColors;
import com.mowtiie.dearest.ui.SecureDialogBuilder;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.util.Calendar;

import javax.crypto.Cipher;

public class SettingsFragment extends PreferenceFragmentCompat {

    private static final String TAG = "SettingsFragment";
    private static final String TIME_PICKER_TAG = "reminder_time_picker";

    private ReminderPrefs reminderPrefs;
    private DisplayPrefs displayPrefs;
    private int versionTapCount;
    private final BackupFlow backupFlow = new BackupFlow(this);

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                SwitchPreferenceCompat toggle = findPreference("pref_daily_reminder");
                if (granted) {
                    enableReminder(toggle);
                } else {
                    if (toggle != null) toggle.setChecked(false);
                    Toast.makeText(requireContext(), R.string.reminder_permission_denied,
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preferences, rootKey);

        DearestApp app = DearestApp.from(requireContext());
        reminderPrefs = new ReminderPrefs(requireContext());
        displayPrefs = app.displayPrefs();

        wireAppearance(app);
        wireLockTimeout(app);
        wireBiometric(app);
        wirePrivacyScreen();
        wirePassphrase();
        wireBackup();
        wireDailyReminder();
        wireVersion();
        wireAboutLinks();
    }

    /** Shows the choices in the app's own dialog, which is themed and secured like the rest. */
    @Override
    public void onDisplayPreferenceDialog(@NonNull Preference preference) {
        if (!(preference instanceof ListPreference)) {
            super.onDisplayPreferenceDialog(preference);
            return;
        }
        ListPreference list = (ListPreference) preference;
        new SecureDialogBuilder(requireContext())
                .setTitle(list.getDialogTitle())
                .setSingleChoiceItems(list.getEntries(), list.findIndexOfValue(list.getValue()),
                        (dialog, which) -> {
                            // Closed first: applying a theme recreates the screen.
                            dialog.dismiss();
                            String value = list.getEntryValues()[which].toString();
                            if (list.callChangeListener(value)) list.setValue(value);
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public void onResume() {
        super.onResume();
        // A fingerprint may have been added in the system settings meanwhile.
        updatePassphraseSettings();
        if (reminderPrefs != null && reminderPrefs.isEnabled()) {
            ReminderScheduler.schedule(requireContext(), reminderPrefs.getHour(), reminderPrefs.getMinute());
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        DearestApp.from(requireContext()).passphraseState()
                .observe(getViewLifecycleOwner(), set -> updatePassphraseSettings());

        // A picker that survived rotation has lost its OK listener.
        Fragment picker = getParentFragmentManager().findFragmentByTag(TIME_PICKER_TAG);
        Preference timePref = findPreference("pref_reminder_time");
        if (picker instanceof MaterialTimePicker && timePref != null) {
            wireTimePicker((MaterialTimePicker) picker, timePref);
        }
    }

    private void wireAppearance(DearestApp app) {
        ListPreference theme = findPreference("pref_theme");
        if (theme != null) {
            theme.setValue(displayPrefs.getThemeMode());
            theme.setOnPreferenceChangeListener((pref, newValue) -> {
                app.setThemeMode((String) newValue);
                return true;
            });
        }

        ListPreference contrast = findPreference("pref_contrast");
        if (contrast != null) {
            contrast.setValue(displayPrefs.getContrast());
            contrast.setOnPreferenceChangeListener((pref, newValue) -> {
                displayPrefs.setContrast((String) newValue);
                requireActivity().recreate();
                return true;
            });
        }

        SwitchPreferenceCompat dynamicColor = findPreference("pref_dynamic_color");
        if (dynamicColor != null) {
            boolean available = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && DynamicColors.isDynamicColorAvailable();
            dynamicColor.setEnabled(available);
            dynamicColor.setChecked(displayPrefs.isDynamicColorEnabled());
            if (!available) dynamicColor.setSummary(R.string.settings_dynamic_color_unavailable);
            dynamicColor.setOnPreferenceChangeListener((pref, newValue) -> {
                displayPrefs.setDynamicColorEnabled((Boolean) newValue);
                requireActivity().recreate();
                return true;
            });
        }
    }

    private void wirePrivacyScreen() {
        SwitchPreferenceCompat privacyScreen = findPreference("pref_privacy_screen");
        if (privacyScreen == null) return;
        privacyScreen.setChecked(displayPrefs.isPrivacyScreenEnabled());
        privacyScreen.setOnPreferenceChangeListener((pref, newValue) -> {
            displayPrefs.setPrivacyScreenEnabled((Boolean) newValue);
            // The window takes the change when it is made again.
            requireActivity().recreate();
            return true;
        });
    }

    private void wireLockTimeout(DearestApp app) {
        androidx.preference.ListPreference timeout = findPreference("pref_lock_timeout");
        if (timeout == null) return;
        timeout.setValue(String.valueOf(app.getLockTimeoutMs()));
        timeout.setOnPreferenceChangeListener((pref, newValue) -> {
            app.setLockTimeoutMs(Long.parseLong((String) newValue));
            return true;
        });
    }

    private void wireBiometric(DearestApp app) {
        SwitchPreferenceCompat bio = findPreference("pref_biometric");
        if (bio == null) return;
        BiometricGate gate = app.biometricGate();
        bio.setOnPreferenceChangeListener((pref, newValue) -> {
            if ((Boolean) newValue) {
                enrollBiometric((SwitchPreferenceCompat) pref);
                return false;
            }
            gate.disable();
            return true;
        });
    }

    private void enrollBiometric(SwitchPreferenceCompat pref) {
        BiometricGate gate = DearestApp.from(requireContext()).biometricGate();
        Cipher cipher;
        try {
            cipher = gate.getEnrollCipher();
        } catch (Exception e) {
            Log.e(TAG, "getEnrollCipher failed", e);
            toast(R.string.biometric_enroll_failed);
            return;
        }

        DearestApp app = DearestApp.from(requireContext());
        BiometricPrompt prompt = new BiometricPrompt(this,
                ContextCompat.getMainExecutor(requireContext()),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            @NonNull BiometricPrompt.AuthenticationResult result) {
                        app.setAutoLockSuppressed(false);
                        try {
                            gate.completeEnroll(result.getCryptoObject().getCipher());
                            pref.setChecked(true);
                            toast(R.string.biometric_enabled);
                        } catch (Exception e) {
                            Log.e(TAG, "completeEnroll failed", e);
                            toast(R.string.biometric_enroll_failed);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        app.setAutoLockSuppressed(false);
                    }
                });

        app.setAutoLockSuppressed(true);
        prompt.authenticate(
                new BiometricPrompt.PromptInfo.Builder()
                        .setTitle(getString(R.string.biometric_title))
                        .setSubtitle(getString(R.string.biometric_subtitle))
                        .setNegativeButtonText(getString(R.string.biometric_use_passphrase))
                        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                        .build(),
                new BiometricPrompt.CryptoObject(cipher));
    }

    private void wirePassphrase() {
        openPassphraseSheet("pref_set_passphrase", Mode.SET);
        openPassphraseSheet("pref_change_passphrase", Mode.CHANGE);
        openPassphraseSheet("pref_remove_passphrase", Mode.REMOVE);
    }

    private void openPassphraseSheet(String key, Mode mode) {
        Preference p = findPreference(key);
        if (p == null) return;
        p.setOnPreferenceClickListener(pref -> {
            PassphraseBottomSheet.show(getChildFragmentManager(), mode);
            return true;
        });
    }

    /** Locking and biometrics fall back to the passphrase, so they need one. */
    private void updatePassphraseSettings() {
        DearestApp app = DearestApp.from(requireContext());
        boolean set = app.keyManager().hasPassphrase();
        setVisible("pref_set_passphrase", !set);
        setVisible("pref_change_passphrase", set);
        setVisible("pref_remove_passphrase", set);

        ListPreference timeout = findPreference("pref_lock_timeout");
        if (timeout != null) {
            timeout.setEnabled(set);
            timeout.setSummaryProvider(set ? ListPreference.SimpleSummaryProvider.getInstance() : null);
            if (!set) timeout.setSummary(R.string.settings_needs_passphrase);
        }

        SwitchPreferenceCompat bio = findPreference("pref_biometric");
        if (bio != null) {
            boolean available = BiometricGate.isAvailable(requireContext());
            bio.setEnabled(set && available);
            bio.setChecked(set && app.biometricGate().isEnrolled());
            bio.setSummary(!set ? R.string.settings_needs_passphrase
                    : available ? R.string.settings_biometric_summary
                    : R.string.settings_biometric_unavailable);
        }
    }

    private void setVisible(String key, boolean visible) {
        Preference p = findPreference(key);
        if (p != null) p.setVisible(visible);
    }

    private void wireBackup() {
        onClick("pref_import", backupFlow::startImport);
        onClick("pref_export", backupFlow::startExport);
    }

    private void onClick(String key, Runnable action) {
        Preference p = findPreference(key);
        if (p == null) return;
        p.setOnPreferenceClickListener(pref -> {
            action.run();
            return true;
        });
    }

    private void wireDailyReminder() {
        SwitchPreferenceCompat toggle = findPreference("pref_daily_reminder");
        Preference timePref = findPreference("pref_reminder_time");
        if (toggle == null || timePref == null) return;

        toggle.setChecked(reminderPrefs.isEnabled());
        timePref.setEnabled(reminderPrefs.isEnabled());
        updateTimeSummary(timePref);

        toggle.setOnPreferenceChangeListener((pref, newValue) -> {
            boolean turningOn = (Boolean) newValue;
            if (turningOn) {
                if (needsNotificationPermission()) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                    return false;
                }
                enableReminder((SwitchPreferenceCompat) pref);
                return false;
            } else {
                reminderPrefs.setEnabled(false);
                reminderPrefs.setPromptedExactAlarm(false);
                ReminderScheduler.cancel(requireContext());
                timePref.setEnabled(false);
                return true;
            }
        });

        timePref.setOnPreferenceClickListener(pref -> {
            showTimePicker(timePref);
            return true;
        });
    }

    private boolean needsNotificationPermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
    }

    private void enableReminder(@Nullable SwitchPreferenceCompat toggle) {
        reminderPrefs.setEnabled(true);
        ReminderScheduler.schedule(requireContext(), reminderPrefs.getHour(), reminderPrefs.getMinute());
        if (toggle != null) toggle.setChecked(true);
        Preference timePref = findPreference("pref_reminder_time");
        if (timePref != null) timePref.setEnabled(true);

        maybePromptForExactAlarm();
    }

    private void maybePromptForExactAlarm() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        if (ReminderScheduler.canScheduleExact(requireContext())) return;
        if (reminderPrefs.hasPromptedExactAlarm()) return;

        reminderPrefs.setPromptedExactAlarm(true);
        new SecureDialogBuilder(requireContext())
                .setTitle(R.string.exact_alarm_prompt_title)
                .setMessage(R.string.exact_alarm_prompt_message)
                .setNegativeButton(R.string.exact_alarm_prompt_not_now, null)
                .setPositiveButton(R.string.exact_alarm_prompt_grant, (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + requireContext().getPackageName()));
                    startActivity(intent);
                })
                .show();
    }

    private void showTimePicker(Preference timePref) {
        int format = DateFormat.is24HourFormat(requireContext())
                ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H;
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(format)
                .setHour(reminderPrefs.getHour())
                .setMinute(reminderPrefs.getMinute())
                .setTitleText(R.string.settings_reminder_time)
                .build();
        wireTimePicker(picker, timePref);
        picker.show(getParentFragmentManager(), TIME_PICKER_TAG);
    }

    private void wireTimePicker(MaterialTimePicker picker, Preference timePref) {
        picker.addOnPositiveButtonClickListener(v -> {
            reminderPrefs.setTime(picker.getHour(), picker.getMinute());
            if (reminderPrefs.isEnabled()) {
                ReminderScheduler.schedule(requireContext(), picker.getHour(), picker.getMinute());
            }
            updateTimeSummary(timePref);
        });
    }

    private void updateTimeSummary(Preference timePref) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, reminderPrefs.getHour());
        cal.set(Calendar.MINUTE, reminderPrefs.getMinute());
        timePref.setSummary(DateFormat.getTimeFormat(requireContext()).format(cal.getTime()));
    }


    private void wireVersion() {
        Preference version = findPreference("pref_version");
        if (version != null) {
            version.setSummary(appVersion());
            version.setOnPreferenceClickListener(p -> {
                versionTapCount++;
                if (versionTapCount >= 7) {
                    versionTapCount = 0;
                    Toast.makeText(requireContext(), R.string.app_easter_egg, Toast.LENGTH_LONG).show();
                }
                return true;
            });
        }
    }

    private String appVersion() {
        try {
            PackageManager pm = requireContext().getPackageManager();
            return pm.getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private void wireAboutLinks() {
        onClick("pref_license",
                () -> startActivity(new Intent(requireContext(), LicenseActivity.class)));

        wireExternalLink("pref_source_code", R.string.url_source_code);
        wireExternalLink("pref_privacy_policy", R.string.url_privacy_policy);
        wireExternalLink("pref_support", R.string.url_support);
        wireExternalLink("pref_author", R.string.url_author);
    }

    private void wireExternalLink(String key, int urlRes) {
        Preference p = findPreference(key);
        if (p == null) return;
        p.setOnPreferenceClickListener(pref -> {
            openUrl(getString(urlRes));
            return true;
        });
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            toast(R.string.link_open_failed);
        }
    }

    private void toast(int stringRes) {
        // The fingerprint prompt can answer after the screen was rebuilt.
        if (getContext() == null) return;
        Toast.makeText(requireContext(), stringRes, Toast.LENGTH_SHORT).show();
    }
}