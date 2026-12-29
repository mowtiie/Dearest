package com.mowtiie.dearest.ui.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.NameDialogs;
import com.mowtiie.dearest.ui.PageSearch;
import com.mowtiie.dearest.ui.SearchHost;
import com.mowtiie.dearest.data.model.Notebook;
import com.mowtiie.dearest.databinding.DialogMoveEntriesBinding;
import com.mowtiie.dearest.databinding.FragmentNotebooksBinding;
import com.mowtiie.dearest.ui.adapters.NotebookAdapter;
import com.mowtiie.dearest.ui.viewmodel.NotebookViewModel;
import com.mowtiie.dearest.ui.viewmodel.NotebookViewModel.Sort;
import com.mowtiie.dearest.ui.SecureDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public class NotebooksFragment extends Fragment implements NotebookAdapter.Listener {

    private FragmentNotebooksBinding binding;
    private NotebookViewModel viewModel;
    private NotebookAdapter adapter;
    private NotebookAdapter resultsAdapter;
    private PageSearch search;
    private ItemTouchHelper touchHelper;
    private boolean dragging;
    private boolean reorderEnabled = true;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNotebooksBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(this).get(NotebookViewModel.class);
        adapter = new NotebookAdapter(this);

        binding.notebooksList.setLayoutManager(new LinearLayoutManager(requireContext()));
        InsetsUtil.limitContentWidth(binding.notebooksList);
        binding.notebooksList.setAdapter(adapter);

        touchHelper = new ItemTouchHelper(dragCallback());
        touchHelper.attachToRecyclerView(binding.notebooksList);

        binding.fabAddNotebook.setOnClickListener(v ->
                NameDialogs.notebook(requireContext(), R.string.add_notebook_title, null, null,
                        (name, description) -> viewModel.createNotebook(name, description)));

        setupSearch();

        viewModel.notebooks().observe(getViewLifecycleOwner(), notebooks -> {
            if (!dragging) adapter.setItems(notebooks);
            // An open journal always has a notebook, so none at all means not loaded yet.
            boolean empty = (notebooks == null || notebooks.isEmpty())
                    && viewModel.allNotebooks() != null && !viewModel.allNotebooks().isEmpty();
            binding.notebooksEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            resultsAdapter.setItems(notebooks);
            search.showEmpty(empty, R.string.notebooks_empty);
        });
        viewModel.canReorder().observe(getViewLifecycleOwner(), can -> {
            reorderEnabled = Boolean.TRUE.equals(can);
            adapter.setReorderEnabled(reorderEnabled);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        search.detach();
        binding = null;
    }

    private void setupSearch() {
        SearchHost host = (SearchHost) requireActivity();
        resultsAdapter = new NotebookAdapter(this);
        resultsAdapter.setReorderEnabled(false);
        search = new PageSearch(host, R.string.notebooks_search_hint, resultsAdapter, viewModel::setQuery);
        search.setMenu(R.menu.menu_notebooks, this::onMenuItem);
        checkCurrentSort(host.searchBar().getMenu());
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.sort_manual)    { viewModel.setSort(Sort.MANUAL);    item.setChecked(true); return true; }
        if (id == R.id.sort_name_asc)  { viewModel.setSort(Sort.NAME_ASC);  item.setChecked(true); return true; }
        if (id == R.id.sort_name_desc) { viewModel.setSort(Sort.NAME_DESC); item.setChecked(true); return true; }
        return false;
    }

    private void checkCurrentSort(Menu menu) {
        Sort current = viewModel.sort().getValue();
        if (current == null) current = Sort.MANUAL;
        int itemId;
        switch (current) {
            case NAME_ASC:  itemId = R.id.sort_name_asc;  break;
            case NAME_DESC: itemId = R.id.sort_name_desc; break;
            default:        itemId = R.id.sort_manual;    break;
        }
        MenuItem item = menu.findItem(itemId);
        if (item != null) item.setChecked(true);
    }

    @Override
    public void onRename(Notebook notebook) {
        NameDialogs.notebook(requireContext(), R.string.rename_notebook_title,
                notebook.getName(), notebook.getDescription(),
                (name, description) -> viewModel.updateNotebook(notebook, name, description));
    }

    @Override
    public void onDelete(Notebook notebook) {
        // Every notebook, not only those a search has left on screen.
        List<Notebook> all = viewModel.allNotebooks();
        if (all != null && all.size() <= 1) {
            toast(getString(R.string.cannot_delete_last));
            return;
        }
        viewModel.countEntries(notebook.getId(), count -> {
            // The answer can arrive after the screen has gone.
            if (getContext() == null) return;
            if (count == 0) {
                confirmDeleteEmpty(notebook);
            } else {
                promptMoveThenDelete(notebook, count, all);
            }
        });
    }

    @Override
    public void onStartDrag(RecyclerView.ViewHolder holder) {
        touchHelper.startDrag(holder);
    }

    private void confirmDeleteEmpty(Notebook notebook) {
        new SecureDialogBuilder(requireContext())
                .setTitle(R.string.delete_notebook_title)
                .setMessage(R.string.delete_notebook_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.editor_delete,
                        (d, w) -> deleteNotebook(notebook.getId(), null))
                .show();
    }

    private void promptMoveThenDelete(Notebook notebook, int count, List<Notebook> all) {
        List<Notebook> others = new ArrayList<>();
        if (all != null) {
            for (Notebook n : all) {
                if (!n.getId().equals(notebook.getId())) others.add(n);
            }
        }
        DialogMoveEntriesBinding view = DialogMoveEntriesBinding.inflate(getLayoutInflater());
        view.moveMessage.setText(getResources().getQuantityString(
                R.plurals.delete_notebook_move_message, count, count));
        AlertDialog dialog = new SecureDialogBuilder(requireContext())
                .setTitle(R.string.delete_notebook_move_title)
                .setView(view.getRoot())
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        for (Notebook other : others) {
            TextView option = (TextView) getLayoutInflater()
                    .inflate(R.layout.item_move_option, view.moveOptions, false);
            option.setText(other.getName());
            option.setOnClickListener(v -> {
                dialog.dismiss();
                deleteNotebook(notebook.getId(), other.getId());
            });
            view.moveOptions.addView(option);
        }
        dialog.show();
    }

    private void deleteNotebook(String id, @Nullable String moveToId) {
        viewModel.deleteNotebook(id, moveToId, (success, error) -> {
            if (getContext() == null) return;
            if (success) {
                toast(getString(R.string.notebook_deleted));
            } else if (error != null) {
                toast(error);
            }
        });
    }

    private ItemTouchHelper.Callback dragCallback() {
        return new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {

            @Override public boolean isLongPressDragEnabled() {
                return false;
            }

            @Override public int getDragDirs(@NonNull RecyclerView rv,
                                             @NonNull RecyclerView.ViewHolder vh) {
                return reorderEnabled ? (ItemTouchHelper.UP | ItemTouchHelper.DOWN) : 0;
            }

            @Override public boolean onMove(@NonNull RecyclerView rv,
                                            @NonNull RecyclerView.ViewHolder vh,
                                            @NonNull RecyclerView.ViewHolder target) {
                adapter.onItemMove(vh.getBindingAdapterPosition(),
                        target.getBindingAdapterPosition());
                return true;
            }

            @Override public void onSelectedChanged(@Nullable RecyclerView.ViewHolder vh,
                                                    int actionState) {
                super.onSelectedChanged(vh, actionState);
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) dragging = true;
            }

            @Override public void clearView(@NonNull RecyclerView rv,
                                            @NonNull RecyclerView.ViewHolder vh) {
                super.clearView(rv, vh);
                dragging = false;
                viewModel.saveOrder(adapter.getItems());
            }

            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) { }
        };
    }

    private void toast(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
    }
}