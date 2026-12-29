package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.mowtiie.dearest.data.model.Entry;
import com.mowtiie.dearest.data.model.Notebook;
import com.mowtiie.dearest.data.model.Tag;
import com.mowtiie.dearest.data.repository.DearestRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class JournalViewModel extends DearestViewModel {

    public enum Sort { NEWEST, OLDEST, TITLE }

    private static final long SEARCH_DEBOUNCE_MS = 250L;

    private static final String SORT_PAGE = "journal";

    private final MutableLiveData<String> selectedNotebookId = new MutableLiveData<>();
    private final MutableLiveData<Set<String>> selectedTagIds = new MutableLiveData<>(new HashSet<>());
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MutableLiveData<Sort> sort = new MutableLiveData<>();

    private final LiveData<List<Notebook>> notebooks;
    private final LiveData<List<Tag>> tags;
    private final LiveData<Boolean> journalEmpty;
    private final LiveData<Map<String, Set<String>>> entryTagLinks;
    private final LiveData<List<Entry>> notebookEntries;
    private final LiveData<Notebook> selectedNotebook;
    private final MediatorLiveData<List<Entry>> entries = new MediatorLiveData<>();
    private final MediatorLiveData<Boolean> filtering = new MediatorLiveData<>();
    private final Runnable applyQuery = this::commitQuery;
    private final Runnable recompute = this::recompute;
    private String pendingQuery = "";

    public JournalViewModel(@NonNull Application application) {
        this(application, null);
    }

    @VisibleForTesting
    public JournalViewModel(@NonNull Application application, DearestRepository repository) {
        super(application, repository);
        sort.setValue(savedSort(SORT_PAGE, Sort.NEWEST));

        notebooks = repository().observeNotebooks();
        tags = repository().observeTags();
        journalEmpty = repository().observeHasNoEntries();
        entryTagLinks = repository().observeEntryTagLinks();

        LiveData<List<Entry>> allEntries = repository().observeAllEntries();
        notebookEntries = Transformations.switchMap(query, q ->
                q.isEmpty() ? allEntries : repository().observeSearch(q));

        selectedNotebook = Transformations.switchMap(selectedNotebookId, id ->
                Transformations.map(notebooks, list -> findById(list, id)));

        // notebooks() is a switchMap, so it only holds a value while something observes it. Keep it
        // active so notebookForNewEntry() can fall back to the first notebook.
        entries.addSource(notebooks, this::dropDeletedNotebook);
        entries.addSource(tags, this::dropDeletedTags);
        entries.addSource(notebookEntries, e -> scheduleRecompute());
        entries.addSource(entryTagLinks, m -> {
            // The links only change what is listed while a tag filter is on.
            Set<String> wanted = selectedTagIds.getValue();
            if (wanted != null && !wanted.isEmpty()) scheduleRecompute();
        });
        entries.addSource(selectedTagIds, s -> scheduleRecompute());
        entries.addSource(selectedNotebookId, id -> scheduleRecompute());
        entries.addSource(query, q -> scheduleRecompute());
        entries.addSource(sort, s -> scheduleRecompute());

        filtering.addSource(selectedNotebookId, id -> updateFiltering());
        filtering.addSource(selectedTagIds, ids -> updateFiltering());
        filtering.addSource(query, q -> updateFiltering());

        selectedNotebookId.setValue(null);
    }

    public LiveData<List<Notebook>>            notebooks()          { return notebooks; }
    public LiveData<List<Tag>>                 tags()               { return tags; }
    public LiveData<List<Entry>>               entries()            { return entries; }
    /** True only once the open journal is known to be empty. */
    public LiveData<Boolean>                   journalEmpty()       { return journalEmpty; }
    /** True while a search, notebook or tag filter is narrowing the list. */
    public LiveData<Boolean>                   filtering()          { return filtering; }
    public LiveData<Notebook>                  selectedNotebook()   { return selectedNotebook; }
    public LiveData<String>                    selectedNotebookId() { return selectedNotebookId; }
    public LiveData<Set<String>>               selectedTagIds()     { return selectedTagIds; }
    public LiveData<Sort>                      sort()               { return sort; }

    public void selectNotebook(@Nullable String notebookId) {
        if (!equal(notebookId, selectedNotebookId.getValue())) {
            selectedNotebookId.setValue(notebookId);
        }
    }

    public void toggleTag(String tagId) {
        Set<String> current = selectedTagIds.getValue();
        Set<String> next = new HashSet<>(current == null ? Collections.emptySet() : current);
        if (!next.remove(tagId)) {
            next.add(tagId);
        }
        selectedTagIds.setValue(next);
    }

    public void clearTagFilter() {
        if (selectedTagIds.getValue() != null && !selectedTagIds.getValue().isEmpty()) {
            selectedTagIds.setValue(new HashSet<>());
        }
    }

    public void setQuery(@Nullable String q) {
        String v = (q == null) ? "" : q.trim();
        main.removeCallbacks(applyQuery);
        pendingQuery = v;
        if (v.isEmpty()) {
            applyQuery.run();
        } else {
            main.postDelayed(applyQuery, SEARCH_DEBOUNCE_MS);
        }
    }

    public void setSort(Sort s) {
        if (s != null && s != sort.getValue()) {
            sort.setValue(s);
            saveSort(SORT_PAGE, s);
        }
    }

    @Nullable
    public String notebookForNewEntry() {
        String id = selectedNotebookId.getValue();
        if (id != null) return id;
        List<Notebook> list = notebooks.getValue();
        return (list != null && !list.isEmpty()) ? list.get(0).getId() : null;
    }

    // An empty list says nothing here: a locked journal returns one too.
    private void dropDeletedNotebook(@Nullable List<Notebook> list) {
        String id = selectedNotebookId.getValue();
        if (id != null && list != null && !list.isEmpty() && findById(list, id) == null) {
            selectedNotebookId.setValue(null);
        }
    }

    private void dropDeletedTags(@Nullable List<Tag> list) {
        Set<String> selected = selectedTagIds.getValue();
        if (selected == null || selected.isEmpty() || list == null || list.isEmpty()) return;
        Set<String> existing = new HashSet<>();
        for (Tag t : list) existing.add(t.getId());
        Set<String> kept = new HashSet<>(selected);
        if (kept.retainAll(existing)) selectedTagIds.setValue(kept);
    }

    private void updateFiltering() {
        Set<String> tagIds = selectedTagIds.getValue();
        String q = query.getValue();
        boolean active = selectedNotebookId.getValue() != null
                || (tagIds != null && !tagIds.isEmpty())
                || (q != null && !q.isEmpty());
        filtering.setValue(active);
    }

    private void commitQuery() {
        if (!pendingQuery.equals(query.getValue())) query.setValue(pendingQuery);
    }

    public void deleteEntry(String entryId) {
        repository().deleteEntry(entryId);
    }

    // Several inputs often change together; filter and sort once for all of them.
    private void scheduleRecompute() {
        main.removeCallbacks(recompute);
        main.post(recompute);
    }

    private void recompute() {
        String notebookId = selectedNotebookId.getValue();
        List<Entry> base = notebookEntries.getValue();
        if (base == null) {
            entries.setValue(Collections.emptyList());
            return;
        }

        Set<String> wantedTags = selectedTagIds.getValue();
        Map<String, Set<String>> links = entryTagLinks.getValue();

        List<Entry> out = new ArrayList<>();
        for (Entry e : base) {
            if (wantedTags != null && !wantedTags.isEmpty() && !matchesAnyTag(e, wantedTags, links)) {
                continue;
            }
            if (notebookId != null && !notebookId.equals(e.getNotebookId())) {
                continue;
            }
            out.add(e);
        }
        sortEntries(out, sort.getValue());
        entries.setValue(out);
    }

    private static boolean matchesAnyTag(Entry e, Set<String> wantedTags,
                                         @Nullable Map<String, Set<String>> links) {
        if (links == null) return false;
        Set<String> entryTags = links.get(e.getId());
        if (entryTags == null || entryTags.isEmpty()) return false;
        for (String tagId : wantedTags) {
            if (entryTags.contains(tagId)) return true;
        }
        return false;
    }

    private static void sortEntries(List<Entry> list, @Nullable Sort sort) {
        Sort s = (sort == null) ? Sort.NEWEST : sort;
        switch (s) {
            case OLDEST:
                Collections.sort(list, (a, b) -> Long.compare(a.getCreatedAt(), b.getCreatedAt()));
                break;
            case TITLE:
                Collections.sort(list, (a, b) -> title(a).compareToIgnoreCase(title(b)));
                break;
            default:
                Collections.sort(list, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
                break;
        }
    }

    private static String title(Entry e) {
        return e.getTitle() == null ? "" : e.getTitle();
    }

    @Nullable
    private static Notebook findById(@Nullable List<Notebook> list, @Nullable String id) {
        if (list == null || id == null) return null;
        for (Notebook n : list) {
            if (n.getId().equals(id)) return n;
        }
        return null;
    }

    private static boolean equal(@Nullable String a, @Nullable String b) {
        return a == null ? b == null : a.equals(b);
    }
}