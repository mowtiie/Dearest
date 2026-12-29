package com.mowtiie.dearest.ui;

import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.search.SearchBar;
import com.google.android.material.search.SearchView;

/** The activity's search bar and search view, which the page on screen fills in. */
public interface SearchHost {

    @NonNull SearchBar searchBar();

    @NonNull SearchView searchView();

    @NonNull RecyclerView searchResults();

    @NonNull TextView searchEmpty();
}
