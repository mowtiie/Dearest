package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.data.model.Notebook;
import com.mowtiie.dearest.data.model.TaggedEntry;
import com.mowtiie.dearest.data.repository.DearestRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class EntryEditorViewModel extends DearestViewModel {

    private final MutableLiveData<Entry> entry = new MutableLiveData<>();
    private final MutableLiveData<Boolean> finished = new MutableLiveData<>(false);
    private final MutableLiveData<String> error = new MutableLiveData<>();
    private final MutableLiveData<String> notebookId = new MutableLiveData<>();
    private final MutableLiveData<List<String>> tagNames = new MutableLiveData<>(Collections.emptyList());
    private final LiveData<List<Notebook>> notebooks;

    private final Observer<TaggedEntry> onLoaded = this::load;
    private LiveData<TaggedEntry> loading;
    private boolean initialized;
    private boolean closing;
    private int pendingWrites;
    private String entryId;
    private Entry original;
    private List<String> originalTagNames = Collections.emptyList();

    public EntryEditorViewModel(@NonNull Application application) {
        this(application, null);
    }

    @VisibleForTesting
    public EntryEditorViewModel(@NonNull Application application, DearestRepository repository) {
        super(application, repository);
        notebooks = repository().observeNotebooks();
    }

    public void init(@Nullable String existingEntryId, @Nullable String targetNotebookId) {
        if (initialized) return;
        initialized = true;
        this.entryId = existingEntryId;

        if (existingEntryId == null) {
            entry.setValue(null);
            notebookId.setValue(targetNotebookId);
        } else {
            loading = repository().observeTaggedEntry(existingEntryId);
            loading.observeForever(onLoaded);
        }
    }

    /** Takes the first copy of the entry that arrives, which is only once the journal is open. */
    private void load(@Nullable TaggedEntry loaded) {
        if (loaded == null) return;
        loading.removeObserver(onLoaded);
        loading = null;
        original = loaded.entry;
        originalTagNames = loaded.tagNames;
        tagNames.setValue(new ArrayList<>(loaded.tagNames));
        notebookId.setValue(loaded.entry.getNotebookId());
        entry.setValue(loaded.entry);
    }

    @Override
    protected void onCleared() {
        if (loading != null) loading.removeObserver(onLoaded);
        super.onCleared();
    }

    public LiveData<Entry>          entry()      { return entry; }
    public LiveData<Boolean>        finished()   { return finished; }
    public LiveData<String>         notebookId() { return notebookId; }
    public LiveData<List<Notebook>> notebooks()  { return notebooks; }
    public LiveData<List<String>>   tagNames()   { return tagNames; }

    public boolean isNew() {
        return entryId == null;
    }

    /** The id of the entry being edited, which a new one gets when it is first saved. */
    @Nullable
    public String entryId() {
        return entryId;
    }

    /**
     * Keeps the entry in a notebook that exists. A new entry without one, or whose notebook was
     * deleted, goes into the first. An existing entry was moved when its notebook was deleted, so
     * it takes the one it is stored in.
     */
    public void ensureNotebook(@Nullable List<Notebook> available) {
        // An empty list says nothing: a locked journal returns one too.
        if (available == null || available.isEmpty()) return;
        String current = notebookId.getValue();
        for (Notebook n : available) {
            if (n.getId().equals(current)) return;
        }
        if (isNew()) {
            notebookId.setValue(available.get(0).getId());
        } else if (original != null) {
            repository().getEntry(entryId, stored -> {
                if (stored == null || original == null) return;
                original.setNotebookId(stored.getNotebookId());
                notebookId.setValue(stored.getNotebookId());
            });
        }
    }

    public void setNotebook(String id) {
        if (id != null && !id.equals(notebookId.getValue())) {
            notebookId.setValue(id);
        }
    }

    public void addTag(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) return;
        List<String> current = tagNames.getValue();
        List<String> next = new ArrayList<>(current == null ? Collections.emptyList() : current);
        for (String existing : next) {
            if (existing.equalsIgnoreCase(trimmed)) return;
        }
        next.add(trimmed);
        tagNames.setValue(next);
    }

    public void removeTag(String name) {
        List<String> current = tagNames.getValue();
        if (current == null) return;
        List<String> next = new ArrayList<>(current);
        next.removeIf(n -> n.equalsIgnoreCase(name));
        tagNames.setValue(next);
    }

    /** Saves and finishes, but only once the text is stored: a failure keeps the editor open. */
    public void save(String title, String body) {
        closing = true;
        // New text with no notebook to hold it would be dropped by closing now.
        if (isNew() && notebookId.getValue() == null
                && !(normalize(title).isEmpty() && normalize(body).isEmpty())) {
            closing = false;
            error.setValue(getApplication().getString(R.string.error_generic));
            return;
        }
        persist(title, body);
        finishWhenStored();
    }

    /** Saves without closing the editor. Safe to call repeatedly; no-ops when nothing changed. */
    public void autosave(String title, String body) {
        persist(title, body);
    }

    private void finishWhenStored() {
        if (closing && pendingWrites == 0) {
            closing = false;
            finished.setValue(true);
        }
    }

    private void persist(String title, String body) {
        // Until an existing entry has loaded, the fields do not hold it and must not replace it.
        if (!isNew() && original == null) return;

        String t = normalize(title);
        String b = normalize(body);
        String nb = notebookId.getValue();
        List<String> tags = tagNames.getValue();
        if (tags == null) tags = Collections.emptyList();

        final Entry previous = original;
        final List<String> previousTags = originalTagNames;
        final String previousId = entryId;

        Entry toSave;
        if (isNew()) {
            if ((t.isEmpty() && b.isEmpty()) || nb == null) return;
            toSave = Entry.createNew(nb, t, b);
            entryId = toSave.getId();
        } else {
            boolean notebookChanged = !equal(original.getNotebookId(), nb);
            boolean tagsChanged = !sameTags(originalTagNames, tags);
            if (!notebookChanged && !tagsChanged
                    && equal(original.getTitle(), t) && equal(original.getBody(), b)) {
                return;
            }
            long now = System.currentTimeMillis();
            toSave = new Entry(entryId, nb != null ? nb : original.getNotebookId(), t, b,
                    original.getCreatedAt(), now);
        }
        original = toSave;
        originalTagNames = tags;

        // Roll back the optimistic state if the write fails (e.g. the vault locked meanwhile),
        // so the next autosave or save retries instead of assuming the change is stored.
        pendingWrites++;
        repository().saveEntryWithTags(toSave, tags, (ok, err) -> {
            pendingWrites--;
            if (!ok) {
                if (original == toSave) {
                    original = previous;
                    originalTagNames = previousTags;
                    entryId = previousId;
                }
                if (closing) {
                    closing = false;
                    error.setValue(err);
                }
                return;
            }
            finishWhenStored();
        });
    }

    /** Deletes the entry and closes the editor once that has actually succeeded. */
    public void delete() {
        if (isNew() || entryId == null) {
            finished.setValue(true);
            return;
        }
        repository().deleteEntry(entryId, (ok, err) -> {
            if (ok) {
                finished.setValue(true);
            } else {
                error.setValue(err);
            }
        });
    }

    /** A message to show once for a failed save or delete; the editor stays open. */
    public LiveData<String> error() { return error; }

    public void errorShown() {
        error.setValue(null);
    }

    public boolean hasUnsavedChanges(String title, String body) {
        String t = normalize(title);
        String b = normalize(body);
        List<String> tags = tagNames.getValue();
        if (isNew()) {
            return !t.isEmpty() || !b.isEmpty() || (tags != null && !tags.isEmpty());
        }
        if (original == null) return false;
        return !equal(original.getTitle(), t)
                || !equal(original.getBody(), b)
                || !equal(original.getNotebookId(), notebookId.getValue())
                || !sameTags(originalTagNames, tags);
    }

    private static String normalize(@Nullable String s) {
        return s == null ? "" : s.trim();
    }

    private static boolean equal(@Nullable String a, @Nullable String b) {
        return normalize(a).equals(normalize(b));
    }

    private static boolean sameTags(@Nullable List<String> a, @Nullable List<String> b) {
        Set<String> sa = normalizeSet(a);
        Set<String> sb = normalizeSet(b);
        return sa.equals(sb);
    }

    private static Set<String> normalizeSet(@Nullable List<String> list) {
        Set<String> set = new LinkedHashSet<>();
        if (list != null) {
            for (String s : list) set.add(s.toLowerCase(Locale.getDefault()));
        }
        return set;
    }
}