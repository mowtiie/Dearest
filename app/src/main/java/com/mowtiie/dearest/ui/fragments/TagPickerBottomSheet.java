package com.mowtiie.dearest.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Tag;
import com.mowtiie.dearest.databinding.BottomSheetTagPickerBinding;
import com.mowtiie.dearest.ui.NameDialogs;
import com.mowtiie.dearest.ui.viewmodel.EntryEditorViewModel;
import com.mowtiie.dearest.ui.viewmodel.TagPickerViewModel;

import java.util.List;

public class TagPickerBottomSheet extends PickerBottomSheet {

    public static final String TAG = "TagPickerBottomSheet";

    private BottomSheetTagPickerBinding binding;
    private EntryEditorViewModel editor;
    private TagPickerViewModel viewModel;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = BottomSheetTagPickerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        editor = editor();
        viewModel = new ViewModelProvider(this).get(TagPickerViewModel.class);
        onTextChanged(binding.searchInput, viewModel::setQuery);
        viewModel.matches().observe(getViewLifecycleOwner(), this::show);
        editor.tagNames().observe(getViewLifecycleOwner(), names -> {
            TagPickerViewModel.Matches matches = viewModel.matches().getValue();
            if (matches != null) show(matches);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void show(TagPickerViewModel.Matches matches) {
        List<String> chosen = editor.tagNames().getValue();
        binding.tagOptions.removeAllViews();
        for (Tag tag : matches.tags) {
            Chip chip = (Chip) getLayoutInflater()
                    .inflate(R.layout.item_filter_chip, binding.tagOptions, false);
            chip.setText(tag.getName());
            chip.setCheckedIconVisible(false);
            chip.setChecked(contains(chosen, tag.getName()));
            chip.setOnClickListener(v -> {
                if (chip.isChecked()) editor.addTag(tag.getName());
                else editor.removeTag(tag.getName());
            });
            binding.tagOptions.addView(chip);
        }

        // One button: it creates what was searched for, or else asks for a name.
        String newName = matches.newName;
        binding.createTagButton.setText(newName == null
                ? getString(R.string.picker_new_tag)
                : getString(R.string.tag_picker_create, newName));
        binding.createTagButton.setOnClickListener(v -> {
            if (newName == null) {
                NameDialogs.tag(requireContext(), R.string.add_tag_title, null, this::create);
            } else {
                create(newName);
            }
        });
        binding.emptyMessage.setVisibility(
                matches.tags.isEmpty() && newName == null ? View.VISIBLE : View.GONE);
    }

    private void create(@NonNull String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty() || !isAdded()) return;
        viewModel.createTag(trimmed);
        editor.addTag(trimmed);
        if (binding != null) binding.searchInput.setText(null);
    }

    private static boolean contains(@Nullable List<String> names, String name) {
        if (names == null) return false;
        for (String n : names) {
            if (n.equalsIgnoreCase(name)) return true;
        }
        return false;
    }
}
