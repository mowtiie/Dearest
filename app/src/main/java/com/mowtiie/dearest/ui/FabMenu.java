package com.mowtiie.dearest.ui;

import android.content.res.ColorStateList;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.OnBackPressedDispatcher;
import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.mowtiie.dearest.R;

/**
 * A FAB that opens a short list of actions above itself and turns into a close button while open.
 * A tap outside the list, choosing an action or going back closes it.
 */
public class FabMenu {

    private final FloatingActionButton fab;
    private final View scrim;
    private final ViewGroup items;
    private final View content;

    private final ShapeAppearanceModel closedShape;
    private final ColorStateList closedBackground;
    private final ColorStateList closedIconTint;

    private final OnBackPressedDispatcher backDispatcher;
    private final LifecycleOwner owner;
    private final OnBackPressedCallback closeOnBack = new OnBackPressedCallback(false) {
        @Override
        public void handleOnBackPressed() {
            close();
        }
    };

    /** @param content what the menu covers, hidden from screen readers while it is open. */
    public FabMenu(@NonNull FloatingActionButton fab, @NonNull View scrim, @NonNull ViewGroup items,
                   @NonNull View content, @NonNull OnBackPressedDispatcher backDispatcher,
                   @NonNull LifecycleOwner owner) {
        this.fab = fab;
        this.scrim = scrim;
        this.items = items;
        this.content = content;
        this.backDispatcher = backDispatcher;
        this.owner = owner;
        closedShape = fab.getShapeAppearanceModel();
        closedBackground = fab.getBackgroundTintList();
        closedIconTint = fab.getImageTintList();

        fab.setOnClickListener(v -> setOpen(!isOpen()));
        scrim.setOnClickListener(v -> close());
    }

    /** Runs the action for one of the items, closing the menu first. */
    public void setAction(@NonNull View item, @NonNull Runnable action) {
        item.setOnClickListener(v -> {
            close();
            action.run();
        });
    }

    public boolean isOpen() {
        return items.getVisibility() == View.VISIBLE;
    }

    public void close() {
        if (isOpen()) setOpen(false);
    }

    private void setOpen(boolean open) {
        scrim.setVisibility(open ? View.VISIBLE : View.GONE);
        items.setVisibility(open ? View.VISIBLE : View.GONE);
        content.setImportantForAccessibility(open
                ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);

        fab.setImageResource(open ? R.drawable.ic_close : R.drawable.ic_add);
        fab.setContentDescription(fab.getContext().getString(
                open ? R.string.cd_fab_menu_close : R.string.cd_fab_menu_open));
        if (open) {
            fab.setShapeAppearanceModel(closedShape.toBuilder()
                    .setAllCornerSizes(ShapeAppearanceModel.PILL).build());
            fab.setBackgroundTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(fab, androidx.appcompat.R.attr.colorPrimary)));
            fab.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(fab, com.google.android.material.R.attr.colorOnPrimary)));
            for (int i = 0; i < items.getChildCount(); i++) {
                View item = items.getChildAt(i);
                item.setAlpha(0f);
                item.setTranslationY(item.getResources().getDisplayMetrics().density * 16);
                item.animate().alpha(1f).translationY(0f).setDuration(150).start();
            }
            // Added again on each opening, so it is asked before anything registered since.
            closeOnBack.remove();
            backDispatcher.addCallback(owner, closeOnBack);
        } else {
            fab.setShapeAppearanceModel(closedShape);
            fab.setBackgroundTintList(closedBackground);
            fab.setImageTintList(closedIconTint);
        }
        closeOnBack.setEnabled(open);
    }
}
