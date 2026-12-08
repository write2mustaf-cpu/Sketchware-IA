package com.besome.sketch.editor.manage.library;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Locale;

import pro.sketchware.databinding.ManageLibraryCategoryItemBinding;

public class LibraryCategoryView extends FrameLayout {

    private final ManageLibraryCategoryItemBinding binding;

    public LibraryCategoryView(@NonNull Context context) {
        super(context);
        binding = ManageLibraryCategoryItemBinding.inflate(LayoutInflater.from(context), this, true);
    }

    public void setTitle(@Nullable CharSequence charSequence) {
        if (charSequence == null) {
            binding.title.setVisibility(View.GONE);
            return;
        }
        binding.title.setText(charSequence);
    }

    public void addLibraryItem(LibraryItemView libraryItemView, boolean addDivider) {
        binding.container.addView(libraryItemView);
        libraryItemView.showDivider(addDivider);
    }

    /** Filters items by title or description and hides the category when nothing matches. */
    public boolean applySearchQuery(@NonNull String query) {
        String normalized = query.trim().toLowerCase(Locale.getDefault());
        boolean categoryMatches = normalized.isEmpty()
                || binding.title.getText().toString().toLowerCase(Locale.getDefault()).contains(normalized);
        int visibleCount = 0;
        for (int i = 0; i < binding.container.getChildCount(); i++) {
            View child = binding.container.getChildAt(i);
            if (!(child instanceof LibraryItemView item)) {
                continue;
            }
            boolean matches = categoryMatches
                    || item.title.getText().toString().toLowerCase(Locale.getDefault()).contains(normalized)
                    || item.description.getText().toString().toLowerCase(Locale.getDefault()).contains(normalized);
            item.setVisibility(matches ? View.VISIBLE : View.GONE);
            if (matches) {
                visibleCount++;
            }
        }
        boolean hasResults = normalized.isEmpty() || visibleCount > 0;
        setVisibility(hasResults ? View.VISIBLE : View.GONE);
        return hasResults;
    }
}
