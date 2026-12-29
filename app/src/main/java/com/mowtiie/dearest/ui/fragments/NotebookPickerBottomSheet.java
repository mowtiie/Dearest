package com.mowtiie.dearest.ui.fragments;

import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.TextAppearanceSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.RadioButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Notebook;
import com.mowtiie.dearest.databinding.BottomSheetNotebookPickerBinding;
import com.mowtiie.dearest.ui.NameDialogs;
import com.mowtiie.dearest.ui.viewmodel.EntryEditorViewModel;
import com.mowtiie.dearest.ui.viewmodel.NotebookViewModel;

import java.util.List;
import java.util.Locale;

public class NotebookPickerBottomSheet extends PickerBottomSheet {

    public static final String TAG = "NotebookPickerBottomSheet";

    private BottomSheetNotebookPickerBinding binding;
    private EntryEditorViewModel editor;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetNotebookPickerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        editor = editor();
        onTextChanged(binding.searchInput, query -> showOptions());
        editor.notebooks().observe(getViewLifecycleOwner(), notebooks -> showOptions());

        NotebookViewModel creator = new ViewModelProvider(this).get(NotebookViewModel.class);
        // A new notebook goes after the last one, so the list has to be loaded to place it.
        creator.notebooks().observe(getViewLifecycleOwner(), notebooks -> { });
        binding.createNotebookButton.setOnClickListener(v -> NameDialogs.notebook(requireContext(),
                R.string.add_notebook_title, null, null, (name, description) -> {
                    String id = creator.createNotebook(name, description);
                    if (id == null || !isAdded()) return;
                    editor.setNotebook(id);
                    dismiss();
                }));
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        showOptions();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void showOptions() {
        if (binding == null) return;
        binding.notebookOptions.removeAllViews();
        List<Notebook> notebooks = editor.notebooks().getValue();
        if (notebooks == null) return;

        String query = String.valueOf(binding.searchInput.getText()).trim()
                .toLowerCase(Locale.getDefault());
        String current = editor.notebookId().getValue();
        for (Notebook notebook : notebooks) {
            if (!notebook.getName().toLowerCase(Locale.getDefault()).contains(query)) continue;
            RadioButton option = (RadioButton) getLayoutInflater()
                    .inflate(R.layout.item_notebook_option, binding.notebookOptions, false);
            option.setId(View.generateViewId());
            option.setText(label(notebook));
            option.setChecked(notebook.getId().equals(current));
            option.setOnClickListener(v -> {
                editor.setNotebook(notebook.getId());
                dismiss();
            });
            binding.notebookOptions.addView(option);
        }
        binding.emptyMessage.setVisibility(
                binding.notebookOptions.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    /** The name, with the description in smaller type under it. */
    private CharSequence label(Notebook notebook) {
        SpannableStringBuilder label = new SpannableStringBuilder(notebook.getName());
        String description = notebook.getDescription();
        if (description != null && !description.trim().isEmpty()) {
            int start = label.length();
            label.append('\n').append(description.trim());
            label.setSpan(new TextAppearanceSpan(requireContext(),
                            com.google.android.material.R.style.TextAppearance_Material3_BodySmall),
                    start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return label;
    }
}
