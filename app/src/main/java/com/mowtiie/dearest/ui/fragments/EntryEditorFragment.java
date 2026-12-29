package com.mowtiie.dearest.ui.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.mowtiie.dearest.ui.SecureDialogBuilder;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Notebook;
import com.mowtiie.dearest.databinding.FragmentEntryEditorBinding;
import com.mowtiie.dearest.ui.InsetsUtil;
import com.mowtiie.dearest.ui.viewmodel.EntryEditorViewModel;

import java.util.List;

/**
 * Writes or edits one entry. Hosted full screen by {@code EntryEditorActivity}, or in the detail
 * pane of the Journal on wide screens. The host is told when the editor is done (saved, deleted).
 */
public class EntryEditorFragment extends Fragment {

    public interface Host {
        void onEditorFinished();
    }

    private static final String ARG_ENTRY_ID = "entryId";
    private static final String ARG_NOTEBOOK_ID = "notebookId";
    private static final String ARG_STANDALONE = "standalone";
    private static final String STATE_ENTRY_ID = "savedEntryId";
    private static final String STATE_UNFILLED = "unfilled";
    private static final long AUTOSAVE_DELAY_MS = 2000L;

    /**
     * @param standalone true when the editor owns the whole screen: it then applies the system bar
     *                   insets and shows an up button. False in a pane, where the parent does.
     */
    public static EntryEditorFragment newInstance(@Nullable String entryId,
                                                  @Nullable String notebookId, boolean standalone) {
        Bundle args = new Bundle();
        args.putString(ARG_ENTRY_ID, entryId);
        args.putString(ARG_NOTEBOOK_ID, notebookId);
        args.putBoolean(ARG_STANDALONE, standalone);
        EntryEditorFragment fragment = new EntryEditorFragment();
        fragment.setArguments(args);
        return fragment;
    }

    private FragmentEntryEditorBinding binding;
    private EntryEditorViewModel viewModel;

    private final Handler autosaveHandler = new Handler(Looper.getMainLooper());
    private final Runnable autosaveRunnable = this::autosave;
    private boolean shouldPopulate;
    private boolean finishing;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Fields that were never filled, because the entry had not loaded, still need it.
        shouldPopulate = savedInstanceState == null
                || savedInstanceState.getBoolean(STATE_UNFILLED);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEntryEditorBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Bundle args = requireArguments();
        boolean standalone = args.getBoolean(ARG_STANDALONE);

        if (standalone) {
            InsetsUtil.applyToolbarAndBottom(binding.editorRoot, binding.editorAppBar);
            binding.editorToolbar.setNavigationIcon(R.drawable.ic_arrow_back);
            binding.editorToolbar.setNavigationContentDescription(R.string.cd_navigate_up);
            binding.editorToolbar.setNavigationOnClickListener(v -> saveAndFinish());
        }
        InsetsUtil.limitContentWidth(binding.editorScroll);

        binding.editorToolbar.inflateMenu(R.menu.menu_entry_editor);
        binding.editorToolbar.setOnMenuItemClickListener(this::onMenuItemSelected);

        viewModel = new ViewModelProvider(this).get(EntryEditorViewModel.class);
        // A new entry that was already autosaved must be reopened, not written a second time.
        String savedId = savedInstanceState == null ? null : savedInstanceState.getString(STATE_ENTRY_ID);
        viewModel.init(savedId != null ? savedId : args.getString(ARG_ENTRY_ID),
                args.getString(ARG_NOTEBOOK_ID));
        binding.editorToolbar.setTitle(viewModel.isNew() ? R.string.editor_title_new : R.string.editor_title_edit);
        updateMenu();

        // A new entry is there to be written in.
        if (viewModel.isNew() && savedInstanceState == null) showKeyboard(binding.editorBody);

        viewModel.entry().observe(getViewLifecycleOwner(), entry -> {
            if (shouldPopulate && entry != null) {
                binding.editorTitle.setText(entry.getTitle());
                binding.editorBody.setText(entry.getBody());
                shouldPopulate = false;
            }
        });
        viewModel.error().observe(getViewLifecycleOwner(), message -> {
            if (message == null) return;
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            viewModel.errorShown();
        });
        viewModel.finished().observe(getViewLifecycleOwner(), done -> {
            if (Boolean.TRUE.equals(done)) {
                finishing = true;
                Host host = host();
                if (host != null) host.onEditorFinished();
            }
        });

        viewModel.notebooks().observe(getViewLifecycleOwner(), notebooks -> {
            viewModel.ensureNotebook(notebooks);
            showDetails();
        });
        viewModel.notebookId().observe(getViewLifecycleOwner(), id -> {
            showDetails();
            scheduleAutosave();
        });

        viewModel.tagNames().observe(getViewLifecycleOwner(), names -> {
            showDetails();
            scheduleAutosave();
        });

        TextWatcher autosaveWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { scheduleAutosave(); }
        };
        binding.editorTitle.addTextChangedListener(autosaveWatcher);
        binding.editorBody.addTextChangedListener(autosaveWatcher);
    }

    @Nullable
    private Host host() {
        Fragment parent = getParentFragment();
        if (parent instanceof Host) return (Host) parent;
        return requireActivity() instanceof Host ? (Host) requireActivity() : null;
    }

    private void showKeyboard(View field) {
        field.requestFocus();
        // Asked for once the window can take it.
        field.post(() -> {
            if (getActivity() == null) return;
            WindowCompat.getInsetsController(requireActivity().getWindow(), field)
                    .show(WindowInsetsCompat.Type.ime());
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (viewModel != null) outState.putString(STATE_ENTRY_ID, viewModel.entryId());
        outState.putBoolean(STATE_UNFILLED, shouldPopulate);
    }

    @Override
    public void onStop() {
        autosaveHandler.removeCallbacks(autosaveRunnable);
        if (!finishing) autosave();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        autosaveHandler.removeCallbacks(autosaveRunnable);
        super.onDestroyView();
        binding = null;
    }

    /** The entry being edited, or null for a new one. */
    @Nullable
    public String entryId() {
        return requireArguments().getString(ARG_ENTRY_ID);
    }

    /** Saves and closes the editor, as the up button and back do. */
    public void saveAndFinish() {
        if (binding == null) {
            // No view yet, so nothing typed to save; back must still leave the editor.
            Host host = host();
            if (host != null) host.onEditorFinished();
            return;
        }
        autosaveHandler.removeCallbacks(autosaveRunnable);
        viewModel.save(binding.editorTitle.getText().toString(), binding.editorBody.getText().toString());
    }

    /** The line under the title: the notebook, then any tags. */
    private void showDetails() {
        if (binding == null) return;
        StringBuilder details = new StringBuilder();
        List<Notebook> notebooks = viewModel.notebooks().getValue();
        String currentId = viewModel.notebookId().getValue();
        if (notebooks != null) {
            for (Notebook n : notebooks) {
                if (n.getId().equals(currentId)) details.append(n.getName());
            }
        }
        List<String> tags = viewModel.tagNames().getValue();
        if (tags != null && !tags.isEmpty()) {
            if (details.length() > 0) details.append(getString(R.string.editor_details_separator));
            details.append(TextUtils.join(getString(R.string.editor_tags_separator), tags));
        }
        binding.editorDetails.setText(details);
    }

    private void showSheet(BottomSheetDialogFragment sheet, String tag) {
        // A double tap must not stack two of them.
        if (getChildFragmentManager().findFragmentByTag(tag) == null) {
            sheet.showNow(getChildFragmentManager(), tag);
        }
    }

    private void scheduleAutosave() {
        autosaveHandler.removeCallbacks(autosaveRunnable);
        autosaveHandler.postDelayed(autosaveRunnable, AUTOSAVE_DELAY_MS);
    }

    private void autosave() {
        if (binding == null) return;
        boolean wasNew = viewModel.isNew();
        viewModel.autosave(binding.editorTitle.getText().toString(),
                binding.editorBody.getText().toString());
        if (wasNew && !viewModel.isNew()) updateMenu();
    }

    /** Share and delete only make sense once the entry exists. */
    private void updateMenu() {
        Menu menu = binding.editorToolbar.getMenu();
        boolean existingEntry = !viewModel.isNew();
        MenuItem share = menu.findItem(R.id.action_share);
        if (share != null) share.setVisible(existingEntry);
        MenuItem delete = menu.findItem(R.id.action_delete);
        if (delete != null) delete.setVisible(existingEntry);
    }

    private boolean onMenuItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_notebook) {
            showSheet(new NotebookPickerBottomSheet(), NotebookPickerBottomSheet.TAG);
            return true;
        }
        if (id == R.id.action_tags) {
            showSheet(new TagPickerBottomSheet(), TagPickerBottomSheet.TAG);
            return true;
        }
        if (id == R.id.action_share) {
            shareEntry();
            return true;
        }
        if (id == R.id.action_delete) {
            confirmDelete();
            return true;
        }
        return false;
    }

    private void shareEntry() {
        String title = binding.editorTitle.getText().toString().trim();
        String body = binding.editorBody.getText().toString().trim();

        StringBuilder text = new StringBuilder();
        if (!title.isEmpty()) text.append(title).append("\n\n");
        text.append(body);

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        if (!title.isEmpty()) shareIntent.putExtra(Intent.EXTRA_SUBJECT, title);
        shareIntent.putExtra(Intent.EXTRA_TEXT, text.toString());
        startActivity(Intent.createChooser(shareIntent, getString(R.string.editor_share)));
    }

    private void confirmDelete() {
        new SecureDialogBuilder(requireContext())
                .setTitle(R.string.editor_delete_confirm_title)
                .setMessage(R.string.editor_delete_confirm_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.editor_delete, (d, w) -> {
                    autosaveHandler.removeCallbacks(autosaveRunnable);
                    viewModel.delete();
                })
                .show();
    }
}
