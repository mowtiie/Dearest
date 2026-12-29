package com.mowtiie.dearest.ui.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.databinding.ActivityChangePassphraseBinding;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.LoadingDialog;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel.ErrorField;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel.Mode;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Arrays;

public class ChangePassphraseActivity extends DearestActivity {

    private static final String EXTRA_MODE = "com.dearest.extra.PASSPHRASE_MODE";

    public static void open(Context context, Mode mode) {
        context.startActivity(new Intent(context, ChangePassphraseActivity.class)
                .putExtra(EXTRA_MODE, mode.name()));
    }

    private Mode mode = Mode.CHANGE;
    private ActivityChangePassphraseBinding binding;
    private ChangePassphraseViewModel viewModel;
    private LoadingDialog loadingDialog;

    @Nullable private ErrorField pendingErrorField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChangePassphraseBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.cpToolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        InsetsUtil.applyToolbarAndBottom(binding.cpRoot, binding.cpAppBar);
        InsetsUtil.limitContentWidth(binding.cpScroll);

        loadingDialog = new LoadingDialog(this);

        String requested = getIntent().getStringExtra(EXTRA_MODE);
        if (requested != null) mode = Mode.valueOf(requested);

        clearErrorOnEdit(binding.currentInput, binding.currentLayout);
        clearErrorOnEdit(binding.newInput, binding.newLayout);
        clearErrorOnEdit(binding.confirmInput, binding.confirmLayout);
        applyMode();

        viewModel = new ViewModelProvider(this).get(ChangePassphraseViewModel.class);
        viewModel.busy().observe(this, this::applyBusy);
        viewModel.errorField().observe(this, field -> pendingErrorField = field);
        viewModel.error().observe(this, this::showError);
        viewModel.success().observe(this, ok -> {
            if (Boolean.TRUE.equals(ok)) {
                int done = mode == Mode.SET ? R.string.passphrase_set
                        : mode == Mode.REMOVE ? R.string.passphrase_removed
                        : R.string.change_pass_success;
                Toast.makeText(this, done, Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        binding.changeButton.setOnClickListener(v -> submit());
    }

    private void submit() {
        binding.currentLayout.setError(null);
        binding.newLayout.setError(null);
        binding.confirmLayout.setError(null);

        char[] current = extractChars(binding.currentInput.getText());
        char[] next = extractChars(binding.newInput.getText());
        char[] confirm = extractChars(binding.confirmInput.getText());
        binding.currentInput.setText("");
        binding.newInput.setText("");
        binding.confirmInput.setText("");
        switch (mode) {
            case SET:
                Arrays.fill(current, '\0');
                viewModel.set(next, confirm);
                break;
            case REMOVE:
                Arrays.fill(next, '\0');
                Arrays.fill(confirm, '\0');
                viewModel.remove(current);
                break;
            default:
                viewModel.change(current, next, confirm);
        }
    }

    private void applyMode() {
        if (mode == Mode.SET) {
            binding.cpToolbar.setTitle(R.string.passphrase_set_title);
            setTitle(R.string.passphrase_set_title);
            binding.explainer.setText(R.string.setup_explainer);
            binding.currentLayout.setVisibility(View.GONE);
            binding.changeButton.setText(R.string.passphrase_set_title);
        } else if (mode == Mode.REMOVE) {
            binding.cpToolbar.setTitle(R.string.passphrase_remove_title);
            setTitle(R.string.passphrase_remove_title);
            binding.explainer.setText(R.string.passphrase_remove_explainer);
            binding.newLayout.setVisibility(View.GONE);
            binding.confirmLayout.setVisibility(View.GONE);
            binding.changeButton.setText(R.string.passphrase_remove_title);
        }
    }

    private void applyBusy(Boolean busy) {
        boolean b = Boolean.TRUE.equals(busy);
        if (b) {
            loadingDialog.show();
        } else {
            loadingDialog.dismiss();
        }
        binding.changeButton.setEnabled(!b);
        binding.currentInput.setEnabled(!b);
        binding.newInput.setEnabled(!b);
        binding.confirmInput.setEnabled(!b);
    }

    private void showError(@Nullable String message) {
        if (message == null || pendingErrorField == null) return;
        switch (pendingErrorField) {
            case CURRENT: binding.currentLayout.setError(message); break;
            case NEW:     binding.newLayout.setError(message); break;
            case CONFIRM: binding.confirmLayout.setError(message); break;
        }
    }

    private static void clearErrorOnEdit(TextInputEditText field, TextInputLayout layout) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { layout.setError(null); }
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private static char[] extractChars(Editable editable) {
        if (editable == null) return new char[0];
        char[] out = new char[editable.length()];
        editable.getChars(0, editable.length(), out, 0);
        return out;
    }

    @Override
    protected void onDestroy() {
        loadingDialog.dismiss();
        super.onDestroy();
    }
}