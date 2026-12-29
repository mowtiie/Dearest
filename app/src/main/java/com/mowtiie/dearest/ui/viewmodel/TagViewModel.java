package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.mowtiie.dearest.data.model.Tag;
import com.mowtiie.dearest.data.model.TagUsage;
import com.mowtiie.dearest.data.repository.DearestRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class TagViewModel extends DearestViewModel {

    public interface RenameCallback {
        void onResult(boolean success, String error);
    }

    public enum Sort { NAME_ASC, NAME_DESC, MOST_USED }

    private static final String SORT_PAGE = "tags";

    private final LiveData<List<Tag>> tags;
    private final LiveData<Boolean> noTags;
    private final LiveData<Map<String, Set<String>>> entryTagLinks;
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MutableLiveData<Sort> sort = new MutableLiveData<>();
    private final MediatorLiveData<List<TagUsage>> listed = new MediatorLiveData<>();

    public TagViewModel(@NonNull Application application) {
        this(application, null);
    }

    @VisibleForTesting
    public TagViewModel(@NonNull Application application, DearestRepository repository) {
        super(application, repository);
        sort.setValue(savedSort(SORT_PAGE, Sort.NAME_ASC));
        tags = repository().observeTags();
        noTags = repository().observeHasNoTags();
        entryTagLinks = repository().observeEntryTagLinks();
        listed.addSource(tags, x -> recompute());
        listed.addSource(entryTagLinks, x -> recompute());
        listed.addSource(query, x -> recompute());
        listed.addSource(sort, x -> recompute());
    }

    /** The tags matching the search, in the chosen order, with how many entries have each. */
    public LiveData<List<TagUsage>> listed() {
        return listed;
    }

    /** True only once the open journal is known to have no tag. */
    public LiveData<Boolean> noTags() {
        return noTags;
    }

    public LiveData<Sort> sort() {
        return sort;
    }

    public void setQuery(@Nullable String q) {
        String v = (q == null) ? "" : q.trim();
        if (!v.equals(query.getValue())) query.setValue(v);
    }

    public void setSort(Sort s) {
        if (s != null && s != sort.getValue()) {
            sort.setValue(s);
            saveSort(SORT_PAGE, s);
        }
    }

    private void recompute() {
        List<Tag> all = tags.getValue();
        if (all == null) return;
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Set<String>> links = entryTagLinks.getValue();
        if (links != null) {
            for (Set<String> tagIds : links.values()) {
                for (String id : tagIds) counts.merge(id, 1, Integer::sum);
            }
        }
        String needle = query.getValue() == null ? "" : query.getValue().toLowerCase(Locale.getDefault());
        List<TagUsage> out = new ArrayList<>();
        for (Tag t : all) {
            if (!t.getName().toLowerCase(Locale.getDefault()).contains(needle)) continue;
            Integer count = counts.get(t.getId());
            out.add(new TagUsage(t, count == null ? 0 : count));
        }
        Comparator<TagUsage> byName = (a, b) -> a.tag.getName().compareToIgnoreCase(b.tag.getName());
        Sort s = sort.getValue();
        if (s == Sort.NAME_DESC) {
            out.sort(byName.reversed());
        } else if (s == Sort.MOST_USED) {
            Comparator<TagUsage> byCount = (a, b) -> Integer.compare(b.entryCount, a.entryCount);
            out.sort(byCount.thenComparing(byName));
        } else {
            out.sort(byName);
        }
        listed.setValue(out);
    }

    public void createTag(String name, RenameCallback cb) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            cb.onResult(false, null);
            return;
        }
        repository().createTag(trimmed, cb::onResult);
    }

    public void renameTag(Tag tag, String newName, RenameCallback cb) {
        String trimmed = newName == null ? "" : newName.trim();
        if (trimmed.isEmpty() || trimmed.equals(tag.getName())) {
            cb.onResult(true, null);
            return;
        }
        repository().renameTag(tag.getId(), trimmed, cb::onResult);
    }

    public void deleteTag(Tag tag) {
        repository().deleteTag(tag.getId());
    }
}