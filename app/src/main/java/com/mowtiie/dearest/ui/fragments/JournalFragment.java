package com.mowtiie.dearest.ui.fragments;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.List;
import com.google.android.material.color.MaterialColors;
import java.util.Set;
import java.util.HashSet;

import com.mowtiie.dearest.DearestApp;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.ui.FabMenu;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.NameDialogs;
import com.mowtiie.dearest.ui.PageSearch;
import com.mowtiie.dearest.ui.SearchHost;
import com.mowtiie.dearest.databinding.FragmentJournalBinding;
import com.mowtiie.dearest.ui.activities.EntryEditorActivity;
import com.mowtiie.dearest.ui.adapters.EntryAdapter;
import com.mowtiie.dearest.ui.viewmodel.ChangePassphraseViewModel.Mode;
import com.mowtiie.dearest.ui.viewmodel.JournalViewModel;
import com.mowtiie.dearest.ui.viewmodel.JournalViewModel.Sort;
import com.mowtiie.dearest.ui.viewmodel.NotebookViewModel;
import com.mowtiie.dearest.ui.viewmodel.TagViewModel;

public class JournalFragment extends Fragment implements EntryEditorFragment.Host {

    private static final String DETAIL_TAG = "entry_detail";

    private FragmentJournalBinding binding;
    private JournalViewModel viewModel;
    private EntryAdapter adapter;
    private EntryAdapter resultsAdapter;
    private PageSearch search;
    private MenuItem filterMenuItem;
    private final Set<String> shownIds = new HashSet<>();
    private Sort shownSort;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentJournalBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(JournalViewModel.class);

        binding.entriesList.setLayoutManager(new LinearLayoutManager(requireContext()));
        InsetsUtil.limitContentWidth(binding.entriesList);
        removeStaleDetail();
        adapter = new EntryAdapter(entry -> openEntry(entry.getId(), null));
        binding.entriesList.setAdapter(adapter);

        setupFabMenu();
        setupSearch();

        shownSort = null;
        shownIds.clear();
        viewModel.entries().observe(getViewLifecycleOwner(), entries -> {
            // A list keeps its place by default, which hides what a new order or entry puts first.
            Sort sort = viewModel.sort().getValue();
            boolean toTop = shownSort != null && (sort != shownSort
                    || (!entries.isEmpty() && !shownIds.isEmpty()
                            && !shownIds.contains(entries.get(0).getId())));
            shownSort = sort;
            shownIds.clear();
            for (Entry entry : entries) shownIds.add(entry.getId());
            adapter.submitList(entries, () -> {
                if (toTop && binding != null) binding.entriesList.scrollToPosition(0);
            });
            resultsAdapter.submitList(entries);
            updateEmptyState();
        });
        viewModel.filtering().observe(getViewLifecycleOwner(), filtering -> updateEmptyState());
        viewModel.journalEmpty().observe(getViewLifecycleOwner(), known -> updateEmptyState());

        viewModel.selectedNotebookId().observe(getViewLifecycleOwner(), id -> updateFilterIcon());
        viewModel.selectedTagIds().observe(getViewLifecycleOwner(), ids -> updateFilterIcon());

        showDetailPlaceholderIfEmpty();
        setupPassphraseCard();
    }

    private void setupFabMenu() {
        NotebookViewModel notebooks = new ViewModelProvider(this).get(NotebookViewModel.class);
        TagViewModel tags = new ViewModelProvider(this).get(TagViewModel.class);
        // A new notebook goes after the last one, so the list has to be loaded to place it.
        notebooks.notebooks().observe(getViewLifecycleOwner(), list -> { });

        FabMenu menu = new FabMenu(binding.fabMenu.fabNewEntry,
                binding.fabMenu.fabMenuScrim, binding.fabMenu.fabMenuItems,
                binding.journalContent, requireActivity().getOnBackPressedDispatcher(),
                getViewLifecycleOwner());
        menu.setAction(binding.fabMenu.fabMenuEntry,
                () -> openEntry(null, viewModel.notebookForNewEntry()));
        menu.setAction(binding.fabMenu.fabMenuNotebook, () -> NameDialogs.notebook(requireContext(),
                R.string.add_notebook_title, null, null, (name, description) -> {
                    if (name.trim().isEmpty()) return;
                    notebooks.createNotebook(name, description);
                    toast(getString(R.string.notebook_created));
                }));
        menu.setAction(binding.fabMenu.fabMenuTag, () -> NameDialogs.tag(requireContext(),
                R.string.add_tag_title, null, name -> tags.createTag(name, (success, error) -> {
                    if (success) toast(getString(R.string.tag_created));
                    else if (error != null) toast(error);
                })));
    }

    private void toast(String message) {
        if (getContext() == null) return;
        Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
    }

    private void setupPassphraseCard() {
        InsetsUtil.limitContentWidth(binding.passphraseCard.getRoot());
        binding.passphraseCard.passphraseCardSet.setOnClickListener(v ->
                PassphraseBottomSheet.show(getChildFragmentManager(), Mode.SET));
        binding.passphraseCard.passphraseCardDismiss.setOnClickListener(v -> {
            DearestApp.from(requireContext()).displayPrefs().dismissPassphraseCard();
            updatePassphraseCard();
        });
        DearestApp.from(requireContext()).passphraseState()
                .observe(getViewLifecycleOwner(), set -> updatePassphraseCard());
    }

    private void updatePassphraseCard() {
        if (binding == null) return;
        DearestApp app = DearestApp.from(requireContext());
        boolean show = !app.keyManager().hasPassphrase()
                && !app.displayPrefs().isPassphraseCardDismissed();
        binding.passphraseCard.getRoot().setVisibility(show ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        search.detach();
        filterMenuItem = null;
        binding = null;
    }

    private boolean isTwoPane() {
        return binding != null && binding.detailContainer != null;
    }

    /** Opens an entry (or a new one in the given notebook) in the detail pane, or full screen. */
    private void openEntry(@Nullable String entryId, @Nullable String notebookId) {
        if (!isTwoPane()) {
            EntryEditorActivity.open(requireContext(), entryId, notebookId);
            return;
        }
        Fragment current = getChildFragmentManager().findFragmentByTag(DETAIL_TAG);
        if (current instanceof EntryEditorFragment && entryId != null
                && entryId.equals(((EntryEditorFragment) current).entryId())) {
            return;
        }
        getChildFragmentManager().beginTransaction()
                .replace(R.id.detail_container, EntryEditorFragment.newInstance(entryId, notebookId, false), DETAIL_TAG)
                .commit();
        binding.detailPlaceholder.setVisibility(View.GONE);
    }

    @Override
    public void onEditorFinished() {
        Fragment detail = getChildFragmentManager().findFragmentByTag(DETAIL_TAG);
        if (detail != null) {
            getChildFragmentManager().beginTransaction().remove(detail).commit();
        }
        if (binding != null && binding.detailPlaceholder != null) {
            binding.detailPlaceholder.setVisibility(View.VISIBLE);
        }
    }

    private void showDetailPlaceholderIfEmpty() {
        if (!isTwoPane()) return;
        boolean hasDetail = getChildFragmentManager().findFragmentByTag(DETAIL_TAG) != null;
        binding.detailPlaceholder.setVisibility(hasDetail ? View.GONE : View.VISIBLE);
    }

    /** A detail editor restored after the window shrank to one pane has no container to live in. */
    private void removeStaleDetail() {
        if (isTwoPane()) return;
        Fragment stale = getChildFragmentManager().findFragmentByTag(DETAIL_TAG);
        if (stale != null) {
            getChildFragmentManager().beginTransaction().remove(stale).commit();
        }
    }

    /** Tells "your journal is empty" apart from "nothing matches the search or filters". */
    private void updateEmptyState() {
        if (binding == null) return;
        List<Entry> entries = viewModel.entries().getValue();
        boolean empty = entries == null || entries.isEmpty();
        boolean filtering = Boolean.TRUE.equals(viewModel.filtering().getValue());
        // Unfiltered, an empty list may only mean the journal has not loaded yet.
        empty &= filtering || Boolean.TRUE.equals(viewModel.journalEmpty().getValue());
        search.showEmpty(empty, R.string.search_no_results);
        binding.emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (!empty) return;
        binding.emptyTitle.setText(filtering ? R.string.search_no_results : R.string.journal_empty_title);
        binding.emptySubtitle.setText(filtering ? R.string.search_no_results_hint : R.string.journal_empty_subtitle);
    }

    private void setupSearch() {
        SearchHost host = (SearchHost) requireActivity();
        resultsAdapter = new EntryAdapter(entry -> {
            // Two panes show the entry beside the list, which the search view would hide.
            if (isTwoPane()) host.searchView().hide();
            openEntry(entry.getId(), null);
        });
        search = new PageSearch(host, R.string.journal_search_hint, resultsAdapter, viewModel::setQuery);
        search.setMenu(R.menu.menu_journal, this::onMenuItem);
        Menu menu = host.searchBar().getMenu();
        filterMenuItem = menu.findItem(R.id.action_filter);
        updateFilterIcon();
        checkCurrentSort(menu);
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_filter) {
            new JournalFilterBottomSheet().show(getChildFragmentManager(), JournalFilterBottomSheet.TAG);
            return true;
        }
        if (id == R.id.sort_newest) { viewModel.setSort(Sort.NEWEST); item.setChecked(true); return true; }
        if (id == R.id.sort_oldest) { viewModel.setSort(Sort.OLDEST); item.setChecked(true); return true; }
        if (id == R.id.sort_title)  { viewModel.setSort(Sort.TITLE);  item.setChecked(true); return true; }
        return false;
    }

    private void updateFilterIcon() {
        if (filterMenuItem == null) return;
        boolean active = viewModel.selectedNotebookId().getValue() != null
                || (viewModel.selectedTagIds().getValue() != null
                && !viewModel.selectedTagIds().getValue().isEmpty());
        Drawable icon = filterMenuItem.getIcon();
        if (icon == null) return;
        Drawable wrapped = DrawableCompat.wrap(icon.mutate());
        int color = MaterialColors.getColor(binding.getRoot(), active
                ? androidx.appcompat.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorOnSurfaceVariant);
        DrawableCompat.setTint(wrapped, color);
        filterMenuItem.setIcon(wrapped);
    }

    private void checkCurrentSort(Menu menu) {
        Sort current = viewModel.sort().getValue();
        if (current == null) current = Sort.NEWEST;
        int itemId;
        switch (current) {
            case OLDEST: itemId = R.id.sort_oldest; break;
            case TITLE:  itemId = R.id.sort_title;  break;
            default:     itemId = R.id.sort_newest; break;
        }
        MenuItem item = menu.findItem(itemId);
        if (item != null) item.setChecked(true);
    }
}