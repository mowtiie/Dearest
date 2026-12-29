package com.mowtiie.dearest.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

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
        new SecureDialogBuilder(context)
                .setTitle(title)
                .setView(binding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) -> callback.onSave(
                        binding.nameInput.getText().toString(),
                        binding.descriptionInput.getText().toString()))
                .show();
    }

    public static void tag(@NonNull Context context, @StringRes int title, @Nullable String name,
                           @NonNull TagCallback callback) {
        DialogEditNameBinding binding = DialogEditNameBinding.inflate(LayoutInflater.from(context));
        fill(binding.nameInput, name);
        new SecureDialogBuilder(context)
                .setTitle(title)
                .setView(binding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) ->
                        callback.onSave(binding.nameInput.getText().toString()))
                .show();
    }

    private static void fill(EditText input, @Nullable String value) {
        if (value == null) return;
        input.setText(value);
        input.setSelection(input.getText().length());
    }
}
