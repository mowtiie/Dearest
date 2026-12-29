package com.mowtiie.dearest.ui.activities;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.databinding.ActivityUnlockBinding;
import com.mowtiie.dearest.security.BiometricGate;
import com.mowtiie.dearest.ui.LoadingDialog;
import com.mowtiie.dearest.ui.SecureDialogBuilder;
import com.mowtiie.dearest.ui.viewmodel.UnlockViewModel;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import javax.crypto.Cipher;

public class UnlockActivity extends DearestActivity {

    @Override
    protected boolean requiresUnlock() {
        return false;
    }

    private static final String STATE_PROMPTED = "promptedBiometric";

    private ActivityUnlockBinding binding;
    private UnlockViewModel viewModel;
    private LoadingDialog loadingDialog;

    private boolean cannotOpen;
    private CountDownTimer lockoutTimer;
    private boolean autoPromptedBiometric;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityUnlockBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        InsetsUtil.applyAll(binding.unlockRoot);
        InsetsUtil.limitContentWidth(binding.unlockContent);
        autoPromptedBiometric = savedInstanceState != null
                && savedInstanceState.getBoolean(STATE_PROMPTED);
        binding.passphraseInput.setOnEditorActionListener((v, actionId, event) -> {
            // A hardware Enter key arrives as a key event, not as the keyboard's Done.
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId != EditorInfo.IME_ACTION_DONE && !enter) return false;
            if (binding.primaryButton.isEnabled()) submit();
            return true;
        });

        loadingDialog = new LoadingDialog(this);

        clearErrorOnEdit(binding.passphraseInput, binding.passphraseLayout);

        viewModel = new ViewModelProvider(this).get(UnlockViewModel.class);
        viewModel.busy().observe(this, this::applyBusy);
        viewModel.error().observe(this, this::showError);
        viewModel.lockoutRemainingMs().observe(this, this::applyLockout);

        // Without a passphrase, this screen only appears when the journal could not be opened.
        cannotOpen = !DearestApp.from(this).keyManager().hasPassphrase()
                || DearestApp.from(this).databaseFailed();

        DearestApp.from(this).lockState().observe(this, locked -> {
            if (Boolean.FALSE.equals(locked)) {
                finish();
            } else if (!cannotOpen && DearestApp.from(this).databaseFailed()) {
                recreate();
            } else {
                setCannotOpenButtons(true);
            }
        });

        binding.primaryButton.setOnClickListener(v -> submit());
        binding.biometricButton.setOnClickListener(v -> tryBiometricUnlock());
        binding.startOverButton.setOnClickListener(v -> confirmStartOver());
        if (cannotOpen) {
            showCannotOpen();
        } else {
            offerBiometric();
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { moveTaskToBack(true); }
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_PROMPTED, autoPromptedBiometric);
    }

    private void showCannotOpen() {
        binding.heading.setText(R.string.cannot_open_heading);
        binding.cannotOpenMessage.setVisibility(View.VISIBLE);
        binding.passphraseLayout.setVisibility(View.GONE);
        binding.primaryButton.setText(R.string.cannot_open_retry);
        // Erasing is not offered to a journal behind a passphrase.
        boolean passphrase = DearestApp.from(this).keyManager().hasPassphrase();
        binding.startOverButton.setVisibility(passphrase ? View.GONE : View.VISIBLE);
        if (DearestApp.from(this).databaseFailed()) {
            binding.cannotOpenMessage.setText(passphrase
                    ? R.string.cannot_open_database_message
                    : R.string.cannot_open_database_message_start_over);
        }
    }

    private void setCannotOpenButtons(boolean enabled) {
        if (!cannotOpen) return;
        binding.primaryButton.setEnabled(enabled);
        binding.startOverButton.setEnabled(enabled);
    }

    private void confirmStartOver() {
        new SecureDialogBuilder(this)
                .setTitle(R.string.start_over_title)
                .setMessage(R.string.start_over_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.start_over_confirm, (d, w) -> {
                    setCannotOpenButtons(false);
                    DearestApp.from(this).startOver();
                })
                .show();
    }

    private void offerBiometric() {
        boolean biometricUsable = biometricUsable();
        binding.biometricButton.setVisibility(biometricUsable ? View.VISIBLE : View.GONE);
        if (biometricUsable && !autoPromptedBiometric) {
            autoPromptedBiometric = true;
            tryBiometricUnlock();
        }
    }

    private boolean biometricUsable() {
        BiometricGate gate = DearestApp.from(this).biometricGate();
        return gate.isEnrolled() && BiometricGate.isAvailable(this);
    }

    private void tryBiometricUnlock() {
        BiometricGate gate = DearestApp.from(this).biometricGate();
        if (!gate.isEnrolled() || !BiometricGate.isAvailable(this)) return;

        Cipher cipher;
        try {
            cipher = gate.getUnlockCipher();
        } catch (KeyPermanentlyInvalidatedException invalidated) {
            gate.disable();
            binding.biometricButton.setVisibility(View.GONE);
            showError(getString(R.string.biometric_reset));
            return;
        } catch (Exception e) {
            return;
        }

        BiometricPrompt prompt = new BiometricPrompt(this,
                ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(
                            @NonNull BiometricPrompt.AuthenticationResult result) {
                        DearestApp.from(UnlockActivity.this).setAutoLockSuppressed(false);
                        try {
                            BiometricPrompt.CryptoObject crypto = result.getCryptoObject();
                            gate.completeUnlock(crypto.getCipher());
                            DearestApp.from(UnlockActivity.this).onUnlocked();
                        } catch (Exception e) {
                            showError(getString(R.string.biometric_failed));
                        }
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        DearestApp.from(UnlockActivity.this).setAutoLockSuppressed(false);
                    }
                });

        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.biometric_title))
                .setSubtitle(getString(R.string.biometric_subtitle))
                .setNegativeButtonText(getString(R.string.biometric_use_passphrase))
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build();

        DearestApp.from(this).setAutoLockSuppressed(true);
        prompt.authenticate(info, new BiometricPrompt.CryptoObject(cipher));
    }

    private void applyBusy(Boolean busy) {
        boolean b = Boolean.TRUE.equals(busy);
        if (b) {
            loadingDialog.show();
        } else {
            loadingDialog.dismiss();
        }
        binding.primaryButton.setEnabled(!b);
        binding.passphraseInput.setEnabled(!b);
    }

    private void showError(@Nullable String message) {
        binding.passphraseLayout.setError(message);
    }

    private void applyLockout(Long remainingMs) {
        if (lockoutTimer != null) {
            lockoutTimer.cancel();
            lockoutTimer = null;
        }
        long ms = (remainingMs == null) ? 0L : remainingMs;
        if (ms <= 0L) {
            binding.primaryButton.setEnabled(true);
            return;
        }
        binding.primaryButton.setEnabled(false);
        lockoutTimer = new CountDownTimer(ms, 1000) {
            @Override public void onTick(long msLeft) {
                int seconds = (int) (msLeft / 1000) + 1;
                showError(getResources().getQuantityString(
                        R.plurals.unlock_locked_out, seconds, seconds));
            }
            @Override public void onFinish() {
                binding.primaryButton.setEnabled(true);
                showError(null);
            }
        }.start();
    }

    private void submit() {
        if (cannotOpen) {
            setCannotOpenButtons(false);
            DearestApp.from(this).retryOpening();
            // Back to the passphrase field, which is the way to try again.
            if (DearestApp.from(this).keyManager().hasPassphrase()) recreate();
            return;
        }
        binding.passphraseLayout.setError(null);

        char[] passphrase = extractChars(binding.passphraseInput.getText());
        binding.passphraseInput.setText("");

        if (passphrase.length == 0) {
            binding.passphraseLayout.setError(getString(R.string.unlock_error_empty_passphrase));
            return;
        }
        viewModel.unlock(passphrase);
    }

    private static void clearErrorOnEdit(TextInputEditText field, TextInputLayout layout) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { layout.setError(null); }
        });
    }

    private static char[] extractChars(Editable editable) {
        if (editable == null) return new char[0];
        char[] out = new char[editable.length()];
        editable.getChars(0, editable.length(), out, 0);
        return out;
    }

    @Override
    protected void onDestroy() {
        if (lockoutTimer != null) lockoutTimer.cancel();
        loadingDialog.dismiss();
        super.onDestroy();
    }
}