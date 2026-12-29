package com.mowtiie.dearest.ui;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.databinding.DialogEditNameBinding;
import com.mowtiie.dearest.databinding.DialogEditNotebookBinding;

/** The dialogs that name a notebook or a tag, shared by the screens that create them. */
public final class NameDialogs {

    public interface NotebookCallback {
        void onSave(String name, @Nullable String description);
    }

    public interface TagCallback {
        void onSave(String name);
    }

    private NameDialogs() { }

    public static void notebook(@NonNull Context context, @StringRes int title,
                                @Nullable String name, @Nullable String description,
                                @NonNull NotebookCallback callback) {
        DialogEditNotebookBinding binding =
                DialogEditNotebookBinding.inflate(LayoutInflater.from(context));
        fill(binding.nameInput, name);
        if (description != null) binding.descriptionInput.setText(description);
        show(binding.nameInput, new SecureDialogBuilder(context)
                .setTitle(title)
                .setView(binding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> callback.onSave(
                        binding.nameInput.getText().toString(),
                        binding.descriptionInput.getText().toString())));
    }

    public static void tag(@NonNull Context context, @StringRes int title, @Nullable String name,
                           @NonNull TagCallback callback) {
        DialogEditNameBinding binding = DialogEditNameBinding.inflate(LayoutInflater.from(context));
        fill(binding.nameInput, name);
        show(binding.nameInput, new SecureDialogBuilder(context)
                .setTitle(title)
                .setView(binding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) ->
                        callback.onSave(binding.nameInput.getText().toString())));
    }

    /** Opens with the keyboard up, and with Save off until there is a name. */
    private static void show(EditText name, MaterialAlertDialogBuilder builder) {
        AlertDialog dialog = builder.create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        name.requestFocus();
        Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        save.setEnabled(!name.getText().toString().trim().isEmpty());
        name.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                save.setEnabled(!s.toString().trim().isEmpty());
            }
        });
    }

    private static void fill(EditText input, @Nullable String value) {
        if (value == null) return;
        input.setText(value);
        input.setSelection(input.getText().length());
    }
}
