package com.mowtiie.dearest.data.model;

/** A tag and the number of entries that have it. */
public class TagUsage {

    public final Tag tag;
    public final int entryCount;

    public TagUsage(Tag tag, int entryCount) {
        this.tag = tag;
        this.entryCount = entryCount;
    }
}
