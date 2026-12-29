package com.mowtiie.dearest.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Tag;
import com.mowtiie.dearest.databinding.DialogEditNameBinding;
import com.mowtiie.dearest.databinding.FragmentTagsBinding;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.SecureDialogBuilder;
import com.mowtiie.dearest.ui.adapters.TagAdapter;
import com.mowtiie.dearest.ui.viewmodel.TagViewModel;

public class TagsFragment extends Fragment implements TagAdapter.Listener {

    private FragmentTagsBinding binding;
    private TagViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTagsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(TagViewModel.class);
        TagAdapter adapter = new TagAdapter(this);

        binding.tagsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        InsetsUtil.limitContentWidth(binding.tagsList);
        binding.tagsList.setAdapter(adapter);

        viewModel.tags().observe(getViewLifecycleOwner(), tags -> {
            adapter.submitList(tags);
            binding.tagsEmpty.setVisibility((tags == null || tags.isEmpty()) ? View.VISIBLE : View.GONE);
        });

        binding.fabAddTag.setOnClickListener(v -> showAddTagDialog());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void showAddTagDialog() {
        DialogEditNameBinding dialogBinding = DialogEditNameBinding.inflate(getLayoutInflater());

        new SecureDialogBuilder(requireContext())
                .setTitle(R.string.add_tag_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) ->
                        viewModel.createTag(dialogBinding.nameInput.getText().toString(), (ok, error) -> {
                            if (!ok && error != null) {
                                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    @Override
    public void onRename(Tag tag) {
        DialogEditNameBinding dialogBinding = DialogEditNameBinding.inflate(getLayoutInflater());
        dialogBinding.nameInput.setText(tag.getName());
        dialogBinding.nameInput.setSelection(dialogBinding.nameInput.getText().length());

        new SecureDialogBuilder(requireContext())
                .setTitle(R.string.rename_tag_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_save, (d, w) ->
                        viewModel.renameTag(tag, dialogBinding.nameInput.getText().toString(), (ok, error) -> {
                            if (!ok && error != null) {
                                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                            }
                        }))
                .show();
    }

    @Override
    public void onDelete(Tag tag) {
        new SecureDialogBuilder(requireContext())
                .setTitle(R.string.delete_tag_title)
                .setMessage(getString(R.string.delete_tag_message, tag.getName()))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.editor_delete, (d, w) -> viewModel.deleteTag(tag))
                .show();
    }
}
