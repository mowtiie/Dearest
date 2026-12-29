package com.mowtiie.dearest.ui;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.MenuRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.RecyclerView;

import java.util.function.Consumer;

/**
 * One page's use of the shared search bar and view. The activity empties both when the page changes;
 * the page only has to {@link #detach()} its own text listener.
 */
public class PageSearch {

    private final SearchHost host;
    private final EditText input;
    private final TextWatcher watcher;

    public PageSearch(@NonNull SearchHost host, @StringRes int hint,
                      @NonNull RecyclerView.Adapter<?> results, @NonNull Consumer<String> onQuery) {
        this.host = host;
        input = host.searchView().getEditText();
        host.searchBar().setHint(input.getResources().getString(hint));
        input.setHint(hint);
        host.searchResults().setAdapter(results);
        watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { onQuery.accept(s.toString()); }
        };
        input.addTextChangedListener(watcher);
        onQuery.accept(input.getText().toString());
    }

    /** Puts the page's actions, such as sorting, into the search bar. */
    public void setMenu(@MenuRes int menu, @NonNull Toolbar.OnMenuItemClickListener listener) {
        host.searchBar().getMenu().clear();
        host.searchBar().inflateMenu(menu);
        host.searchBar().setOnMenuItemClickListener(listener);
    }

    @NonNull
    public String query() {
        return input.getText().toString().trim();
    }

    public void showEmpty(boolean empty, @StringRes int message) {
        host.searchEmpty().setText(message);
        host.searchEmpty().setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    public void detach() {
        input.removeTextChangedListener(watcher);
    }
}
