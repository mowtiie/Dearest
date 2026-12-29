package com.mowtiie.dearest.ui.fragments;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.WindowManager;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.mowtiie.dearest.display.SecureWindow;
import com.mowtiie.dearest.ui.viewmodel.EntryEditorViewModel;

import java.util.function.Consumer;

/** A searchable sheet that chooses something for the entry open in the editor behind it. */
public abstract class PickerBottomSheet extends BottomSheetDialogFragment {

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        BottomSheetDialog dialog = (BottomSheetDialog) super.onCreateDialog(savedInstanceState);
        SecureWindow.apply(requireContext(), dialog.getWindow());
        // Fully open, and shrinking for the keyboard, so results stay visible while searching.
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        return dialog;
    }

    protected EntryEditorViewModel editor() {
        return new ViewModelProvider(requireParentFragment()).get(EntryEditorViewModel.class);
    }

    protected static void onTextChanged(EditText input, Consumer<String> listener) {
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { listener.accept(s.toString()); }
        });
    }
}
