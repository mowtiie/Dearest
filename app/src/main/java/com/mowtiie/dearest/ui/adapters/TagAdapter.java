package com.mowtiie.dearest.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;

import com.google.android.material.listitem.ListItemViewHolder;
import com.mowtiie.dearest.R;
import com.mowtiie.dearest.data.model.Tag;
import com.mowtiie.dearest.data.model.TagUsage;

import java.util.List;

public class TagAdapter extends ListAdapter<TagUsage, TagAdapter.TagViewHolder> {

    public interface Listener {
        void onRename(Tag tag);
        void onDelete(Tag tag);
    }

    private final Listener listener;

    public TagAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<TagUsage> DIFF = new DiffUtil.ItemCallback<TagUsage>() {
        @Override public boolean areItemsTheSame(@NonNull TagUsage a, @NonNull TagUsage b) {
            return a.tag.getId().equals(b.tag.getId());
        }
        @Override public boolean areContentsTheSame(@NonNull TagUsage a, @NonNull TagUsage b) {
            return a.entryCount == b.entryCount && a.tag.hasSameContentAs(b.tag);
        }
    };

    @NonNull
    @Override
    public TagViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_tag, parent, false);
        return new TagViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull TagViewHolder holder, int position) {
        holder.bind(position, getItemCount());
        holder.show(getItem(position), listener);
    }

    /** Rows that stay keep their old corners unless rebound when the list changes around them. */
    @Override
    public void onCurrentListChanged(@NonNull List<TagUsage> previous, @NonNull List<TagUsage> current) {
        notifyItemRangeChanged(0, current.size(), Boolean.TRUE);
    }

    static class TagViewHolder extends ListItemViewHolder {
        private final View card;
        private final TextView name;
        private final TextView count;
        private final ImageButton delete;

        TagViewHolder(@NonNull View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.item_card);
            name = itemView.findViewById(R.id.tag_name);
            count = itemView.findViewById(R.id.tag_count);
            delete = itemView.findViewById(R.id.delete_button);
        }

        void show(TagUsage usage, Listener listener) {
            Tag tag = usage.tag;
            name.setText(tag.getName());
            count.setText(count.getResources().getQuantityString(
                    R.plurals.tag_entry_count, usage.entryCount, usage.entryCount));
            card.setOnClickListener(v -> listener.onRename(tag));
            delete.setOnClickListener(v -> listener.onDelete(tag));
            delete.setContentDescription(
                    delete.getContext().getString(R.string.cd_delete_tag, tag.getName()));
        }
    }
}