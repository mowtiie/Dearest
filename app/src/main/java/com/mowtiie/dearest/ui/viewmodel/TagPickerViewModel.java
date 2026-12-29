package com.mowtiie.dearest.ui.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.mowtiie.dearest.data.model.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The tags offered while writing, narrowed by a search. Which are chosen belongs to the editor. */
public class TagPickerViewModel extends DearestViewModel {

    public static final class Matches {
        public final List<Tag> tags;
        /** The searched name, if no tag is called exactly that; otherwise null. */
        @Nullable public final String newName;

        private Matches(List<Tag> tags, @Nullable String newName) {
            this.tags = tags;
            this.newName = newName;
        }
    }

    private final LiveData<List<Tag>> allTags;
    private final MutableLiveData<String> query = new MutableLiveData<>("");
    private final MediatorLiveData<Matches> matches = new MediatorLiveData<>();

    public TagPickerViewModel(@NonNull Application application) {
        super(application);
        allTags = repository().observeTags();
        matches.addSource(allTags, tags -> recompute());
        matches.addSource(query, q -> recompute());
    }

    public LiveData<Matches> matches() {
        return matches;
    }

    public void setQuery(@Nullable String q) {
        String v = (q == null) ? "" : q.trim();
        if (!v.equals(query.getValue())) query.setValue(v);
    }

    /** Creates the tag now, so it stays even if the entry it was made for is never saved. */
    public void createTag(@NonNull String name) {
        repository().createTag(name, null);
    }

    private void recompute() {
        List<Tag> all = allTags.getValue();
        if (all == null) all = Collections.emptyList();
        String q = query.getValue() == null ? "" : query.getValue();
        String needle = q.toLowerCase(Locale.getDefault());

        List<Tag> found = new ArrayList<>();
        boolean exact = false;
        for (Tag t : all) {
            if (t.getName().equalsIgnoreCase(q)) exact = true;
            if (t.getName().toLowerCase(Locale.getDefault()).contains(needle)) found.add(t);
        }
        Collections.sort(found, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        matches.setValue(new Matches(found, q.isEmpty() || exact ? null : q));
    }
}
