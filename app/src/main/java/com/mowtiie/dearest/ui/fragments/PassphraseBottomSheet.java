package com.mowtiie.dearest.ui.fragments;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.databinding.BottomSheetPassphraseBinding;
import com.mowtiie.dearest.display.SecureWindow;
import com.mowtiie.dearest.ui.LoadingDialog;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel.ErrorField;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel.Mode;

import java.util.Arrays;

/** Sets, changes or removes the passphrase. */
public class PassphraseBottomSheet extends BottomSheetDialogFragment {

    public static final String TAG = "PassphraseBottomSheet";

    private static final String ARG_MODE = "mode";

    private BottomSheetPassphraseBinding binding;
    private ChangePassphraseViewModel viewModel;
    private LoadingDialog loadingDialog;
    private Mode mode;

    @Nullable private ErrorField pendingErrorField;

    public static void show(@NonNull FragmentManager manager, @NonNull Mode mode) {
        if (manager.findFragmentByTag(TAG) != null) return;
        PassphraseBottomSheet sheet = new PassphraseBottomSheet();
        Bundle args = new Bundle();
        args.putString(ARG_MODE, mode.name());
        sheet.setArguments(args);
        sheet.show(manager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        SecureWindow.apply(requireContext(), dialog.getWindow());
        // Fully open, and shrinking for the keyboard, so the field being typed in stays visible.
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        return dialog;
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetPassphraseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mode = Mode.valueOf(requireArguments().getString(ARG_MODE, Mode.CHANGE.name()));
        loadingDialog = new LoadingDialog(requireContext());

        clearErrorOnEdit(binding.currentInput, binding.currentLayout);
        clearErrorOnEdit(binding.newInput, binding.newLayout);
        clearErrorOnEdit(binding.confirmInput, binding.confirmLayout);
        applyMode();

        viewModel = new ViewModelProvider(this).get(ChangePassphraseViewModel.class);
        viewModel.busy().observe(getViewLifecycleOwner(), this::applyBusy);
        viewModel.errorField().observe(getViewLifecycleOwner(), field -> pendingErrorField = field);
        viewModel.error().observe(getViewLifecycleOwner(), this::showError);
        viewModel.success().observe(getViewLifecycleOwner(), ok -> {
            if (!Boolean.TRUE.equals(ok)) return;
            int done = mode == Mode.SET ? R.string.passphrase_set
                    : mode == Mode.REMOVE ? R.string.passphrase_removed
                    : R.string.change_pass_success;
            Toast.makeText(requireContext(), done, Toast.LENGTH_SHORT).show();
            DearestApp.from(requireContext()).refreshPassphraseState();
            dismiss();
        });

        binding.submitButton.setOnClickListener(v -> submit());
        TextInputEditText last = mode == Mode.REMOVE ? binding.currentInput : binding.confirmInput;
        last.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        last.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_DONE) return false;
            submit();
            return true;
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        loadingDialog.dismiss();
        binding = null;
    }

    private void applyMode() {
        if (mode == Mode.SET) {
            binding.title.setText(R.string.passphrase_set_title);
            binding.explainer.setText(R.string.setup_explainer);
            binding.currentLayout.setVisibility(View.GONE);
            binding.submitButton.setText(R.string.passphrase_set_title);
        } else if (mode == Mode.REMOVE) {
            binding.title.setText(R.string.passphrase_remove_title);
            binding.explainer.setText(R.string.passphrase_remove_explainer);
            binding.newLayout.setVisibility(View.GONE);
            binding.confirmLayout.setVisibility(View.GONE);
            binding.submitButton.setText(R.string.passphrase_remove_title);
        } else {
            binding.title.setText(R.string.change_pass_title);
            binding.explainer.setText(R.string.change_pass_explainer);
            binding.submitButton.setText(R.string.change_pass_action);
        }
    }

    private void submit() {
        if (!binding.submitButton.isEnabled()) return;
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

    private void applyBusy(Boolean busy) {
        boolean b = Boolean.TRUE.equals(busy);
        // The key is being rewrapped; the sheet stays until that is done.
        setCancelable(!b);
        if (b) {
            loadingDialog.show();
        } else {
            loadingDialog.dismiss();
        }
        binding.submitButton.setEnabled(!b);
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

    private static char[] extractChars(Editable editable) {
        if (editable == null) return new char[0];
        char[] out = new char[editable.length()];
        editable.getChars(0, editable.length(), out, 0);
        return out;
    }
}
