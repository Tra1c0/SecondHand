/*
 * Copyright (C) 2014 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.keyboard.emoji;

import helium314.keyboard.latin.utils.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import helium314.keyboard.keyboard.Keyboard;
import helium314.keyboard.latin.R;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

final class EmojiPalettesAdapter extends RecyclerView.Adapter<EmojiPalettesAdapter.ViewHolder>{
    private static final String TAG = EmojiPalettesAdapter.class.getSimpleName();
    private static final boolean DEBUG_PAGER = false;

    private final EmojiCategory.Category mCategory;
    private final EmojiViewCallback mEmojiViewCallback;
    private final EmojiCategory mEmojiCategory;

    public EmojiPalettesAdapter(EmojiCategory emojiCategory, EmojiCategory.Category category, EmojiViewCallback emojiViewCallback) {
        mEmojiCategory = emojiCategory;
        mCategory = category;
        mEmojiViewCallback = emojiViewCallback;
    }

    // fork, stage 132: the one row of emojis that match the text; an adapter without a category shows it
    private Keyboard mRow;
    // no recent emojis or no matching ones: no page
    private boolean mShown = true;

    EmojiPalettesAdapter(final EmojiCategory emojiCategory, final EmojiViewCallback emojiViewCallback) {
        this(emojiCategory, null, emojiViewCallback);
        mShown = false;
    }

    void setRow(final Keyboard row) {
        mRow = row;
        if (mShown && row != null) notifyItemChanged(0);
        setShown(row != null);
    }

    void setShown(final boolean shown) {
        if (shown == mShown) return;
        final int pages = shown ? 0 : getItemCount();
        mShown = shown;
        if (shown) notifyItemRangeInserted(0, getItemCount());
        else notifyItemRangeRemoved(0, pages);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        final LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        final EmojiPageKeyboardView keyboardView = (EmojiPageKeyboardView)inflater.inflate(
                R.layout.emoji_keyboard_page, parent, false);
        keyboardView.setEmojiViewCallback(mEmojiViewCallback);
        return new ViewHolder(keyboardView);
    }

    @Override
    public void onBindViewHolder(@NonNull EmojiPalettesAdapter.ViewHolder holder, int position) {
        if (DEBUG_PAGER) {
            Log.d(TAG, "instantiate item: " + position);
        }

        final Keyboard keyboard = mCategory == null ? mRow : mEmojiCategory.getKeyboardFromAdapterPosition(mCategory, position);
        holder.getKeyboardView().setKeyboard(keyboard);
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull ViewHolder holder) {
        holder.getKeyboardView().releaseCurrentKey(false);
        holder.getKeyboardView().deallocateMemory();
    }

    @Override
    public int getItemCount() {
        if (!mShown) return 0;
        return mCategory == null ? 1 : mEmojiCategory.getCategoryPageCount(mCategory);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final EmojiPageKeyboardView customView;

        public ViewHolder(View v) {
            super(v);
            customView = (EmojiPageKeyboardView) v;
        }

        public EmojiPageKeyboardView getKeyboardView() {
            return customView;
        }
    }
}

