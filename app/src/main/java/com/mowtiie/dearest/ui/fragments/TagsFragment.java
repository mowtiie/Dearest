package com.mowtiie.dearest.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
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
import java.util.List;
import com.mowtiie.dearest.data.model.TagUsage;
import com.mowtiie.dearest.databinding.FragmentTagsBinding;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.NameDialogs;
import com.mowtiie.dearest.ui.PageSearch;
import com.mowtiie.dearest.ui.SearchHost;
import com.mowtiie.dearest.ui.SecureDialogBuilder;
import com.mowtiie.dearest.ui.adapters.TagAdapter;
import com.mowtiie.dearest.ui.viewmodel.TagViewModel;
import com.mowtiie.dearest.ui.viewmodel.TagViewModel.Sort;

public class TagsFragment extends Fragment implements TagAdapter.Listener {

    private FragmentTagsBinding binding;
    private TagViewModel viewModel;
    private PageSearch search;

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

        SearchHost host = (SearchHost) requireActivity();
        TagAdapter resultsAdapter = new TagAdapter(this);
        search = new PageSearch(host, R.string.tag_picker_search_hint, resultsAdapter, viewModel::setQuery);
        search.setMenu(R.menu.menu_tags, this::onMenuItem);
        checkCurrentSort(host.searchBar().getMenu());

        viewModel.listed().observe(getViewLifecycleOwner(), tags -> {
            adapter.submitList(tags);
            resultsAdapter.submitList(tags);
            updateEmptyState();
        });
        viewModel.noTags().observe(getViewLifecycleOwner(), none -> updateEmptyState());

        binding.fabAddTag.setOnClickListener(v -> showAddTagDialog());
    }

    private void updateEmptyState() {
        List<TagUsage> tags = viewModel.listed().getValue();
        boolean empty = tags != null && tags.isEmpty();
        // Without a search, an empty list may only mean the journal has not loaded yet.
        boolean none = empty && (!search.query().isEmpty()
                || Boolean.TRUE.equals(viewModel.noTags().getValue()));
        binding.tagsEmpty.setVisibility(none ? View.VISIBLE : View.GONE);
        search.showEmpty(none, R.string.tags_no_match);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        search.detach();
        binding = null;
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.sort_tag_name_asc)  { viewModel.setSort(Sort.NAME_ASC);  item.setChecked(true); return true; }
        if (id == R.id.sort_tag_name_desc) { viewModel.setSort(Sort.NAME_DESC); item.setChecked(true); return true; }
        if (id == R.id.sort_tag_most_used) { viewModel.setSort(Sort.MOST_USED); item.setChecked(true); return true; }
        return false;
    }

    private void checkCurrentSort(Menu menu) {
        Sort current = viewModel.sort().getValue();
        int itemId = current == Sort.NAME_DESC ? R.id.sort_tag_name_desc
                : current == Sort.MOST_USED ? R.id.sort_tag_most_used
                : R.id.sort_tag_name_asc;
        MenuItem item = menu.findItem(itemId);
        if (item != null) item.setChecked(true);
    }

    private void showAddTagDialog() {
        NameDialogs.tag(requireContext(), R.string.add_tag_title, null,
                name -> viewModel.createTag(name, this::showError));
    }

    @Override
    public void onRename(Tag tag) {
        NameDialogs.tag(requireContext(), R.string.rename_tag_title, tag.getName(),
                name -> viewModel.renameTag(tag, name, this::showError));
    }

    private void showError(boolean success, @Nullable String error) {
        // The answer comes from the database thread's queue and can outlive the screen.
        if (!success && error != null && getContext() != null) {
            Toast.makeText(getContext(), error, Toast.LENGTH_SHORT).show();
        }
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
