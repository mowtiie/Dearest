package com.mowtiie.dearest.data.model;

import java.util.List;

/** An entry with the names of its tags, read together so neither can be seen without the other. */
public final class TaggedEntry {

    public final Entry entry;
    public final List<String> tagNames;

    public TaggedEntry(Entry entry, List<String> tagNames) {
        this.entry = entry;
        this.tagNames = tagNames;
    }
}
