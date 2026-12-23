/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.keyboard.emoji;

import java.util.HashMap;
import java.util.Map;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;

import helium314.keyboard.event.HapticEvent;
import helium314.keyboard.keyboard.Key;
import helium314.keyboard.keyboard.Keyboard;
import helium314.keyboard.keyboard.KeyboardActionListener;
import helium314.keyboard.keyboard.KeyboardElement;
import helium314.keyboard.keyboard.KeyboardLayoutSet;
import helium314.keyboard.keyboard.KeyboardSwitcher;
import helium314.keyboard.keyboard.KeyboardView;
import helium314.keyboard.keyboard.MainKeyboardView;
import helium314.keyboard.keyboard.PointerTracker;
import helium314.keyboard.keyboard.internal.KeyDrawParams;
import helium314.keyboard.keyboard.internal.KeyVisualAttributes;
import helium314.keyboard.keyboard.internal.keyboard_parser.EmojiParserKt;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.AudioAndHapticFeedbackManager;
import helium314.keyboard.latin.dictionary.Dictionary;
import helium314.keyboard.latin.dictionary.DictionaryFactory;
import helium314.keyboard.latin.R;
import helium314.keyboard.latin.RichInputMethodManager;
import helium314.keyboard.latin.RichInputMethodSubtype;
import helium314.keyboard.latin.SingleDictionaryFacilitator;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.common.Colors;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.settings.SettingsValues;
import helium314.keyboard.latin.utils.DictionaryInfoUtils;
import helium314.keyboard.latin.utils.ResourceUtils;

import static helium314.keyboard.latin.common.Constants.NOT_A_COORDINATE;

/**
 * View class to implement Emoji palettes.
 * The Emoji keyboard consists of group of views layout/emoji_palettes_view.
 * <ol>
 * <li> Emoji category tabs.
 * <li> Delete button.
 * <li> Emoji keyboard pages that can be scrolled by swiping horizontally or by selecting a tab.
 * <li> Back to main keyboard button and enter button.
 * </ol>
 * Because of the above reasons, this class doesn't extend {@link KeyboardView}.
 */
public final class EmojiPalettesView extends LinearLayout
        implements View.OnClickListener, EmojiViewCallback {
    private static final class PagerViewHolder extends RecyclerView.ViewHolder {
        private long mCategoryId;

        private PagerViewHolder(View itemView) {
            super(itemView);
        }
    }

    /**
     * Fork, stage 93b (owner: "durchgängiger Scroll"): one page that holds every shown category one after the other
     * (ConcatAdapter of the per-category adapters), so scrolling goes on from one category into the next; the tab strip
     * jumps to a category and follows the scrolling. No sideways paging any more.
     */
    private final class PagerAdapter extends RecyclerView.Adapter<PagerViewHolder> {
        private final Map<Integer, RecyclerView> mViews = new HashMap<>(1);
        private RecyclerView mList;
        private EmojiPalettesAdapter mRecentsAdapter;
        // stage 97: heading above the recent emojis, shown only while there are recent emojis; stage 132: every section has a heading
        private EmojiHeadingAdapter mRecentsHeading;
        // stage 132: the emojis that match the text, above the recent ones
        private EmojiHeadingAdapter mMatchesHeading;
        private EmojiPalettesAdapter mMatchesAdapter;
        private EmojiSections mSections;
        /** A tab moved the list: the tab stays marked until the user scrolls himself (review M2: a short last category). */
        private boolean mJumped;

        private PagerAdapter(ViewPager2 pager) {
            setHasStableIds(true);
            pager.setUserInputEnabled(false); // a single page: nothing to swipe to
        }

        /** Positions in the continuous list, see EmojiSections. Kept until a section comes or goes. */
        private EmojiSections sections() {
            if (mSections == null) {
                final java.util.List<EmojiCategory.CategoryProperties> shown = mEmojiCategory.getShownCategories();
                final int[] pageCounts = new int[shown.size()];
                for (int i = 0; i < shown.size(); i++) {
                    pageCounts[i] = shown.get(i).getCategory() != EmojiCategory.Category.RECENTS ? shown.get(i).getPageCount()
                            : mRecentsHeading != null && mRecentsHeading.getVisible() ? 1 : 0;
                }
                mSections = new EmojiSections(mMatchesHeading != null && mMatchesHeading.getVisible(), pageCounts);
            }
            return mSections;
        }

        private int indexOf(EmojiCategory.Category category) {
            final java.util.List<EmojiCategory.CategoryProperties> shown = mEmojiCategory.getShownCategories();
            for (int i = 0; i < shown.size(); i++) if (shown.get(i).getCategory() == category) return i;
            return -1;
        }

        /** The category and the page within it of adapter position [position]. */
        int[] categoryAt(int position) {
            final int[] at = sections().at(position);
            if (at == null) return new int[] { mEmojiCategory.getCurrentCategory().ordinal(), 0 };
            return new int[] { mEmojiCategory.getShownCategories().get(at[0]).getCategory().ordinal(), at[1] };
        }

        void scrollTo(EmojiCategory.Category category, int page) {
            if (mList == null) return;
            mList.stopScroll(); // fork, stage 132: a list still gliding would glide on from there
            mJumped = true;
            final int index = indexOf(category);
            final int target = index < 0 ? 0 : sections().scrollTarget(index, page); // page 0 starts with the heading
            ((LinearLayoutManager) mList.getLayoutManager()).scrollToPositionWithOffset(target, 0);
        }

        private boolean hasRecents() {
            return !getRecentsKeyboard().getSortedKeys().isEmpty();
        }

        void recentsChanged() {
            if (mRecentsAdapter == null) return;
            // stage 97: the first recent emoji brings the heading, clearing them takes it away
            final boolean shown = hasRecents();
            mRecentsHeading.updateVisible(shown);
            mSections = null;
            mRecentsAdapter.setShown(shown);
            mRecentsAdapter.notifyItemRangeChanged(0, mRecentsAdapter.getItemCount());
        }

        /** Stage 132: the row above the recent emojis shows [emojis], none takes it away. */
        void showMatches(java.util.List<String> emojis) {
            if (mMatchesAdapter == null) return;
            mMatchesHeading.updateVisible(!emojis.isEmpty());
            mSections = null;
            mMatchesAdapter.setRow(emojis.isEmpty() ? null : mEmojiCategory.rowOf(emojis));
        }

        /** Stage 132: the start of the list is in sight, or the recent emojis below it. */
        boolean isAtTop() {
            return mEmojiCategory.isInRecentTab()
                    || (mList != null && ((LinearLayoutManager) mList.getLayoutManager()).findFirstVisibleItemPosition() == 0);
        }

        /** Stage 132: the tab of the top of the list: that of the recent emojis, or the first category if there is nothing above it. */
        EmojiCategory.Category topCategory() {
            return hasRecents() || !mMatches.isEmpty() ? EmojiCategory.Category.RECENTS : EmojiCategory.Category.SMILEYS;
        }

        @Override
        public void onAttachedToRecyclerView(@NonNull RecyclerView recyclerView) {
            recyclerView.setItemViewCacheSize(mEmojiCategory.getShownCategories().size());
        }

        @NonNull
        @Override
        public PagerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            var view = LayoutInflater.from(parent.getContext()).inflate(R.layout.emoji_category_view, parent, false);
            var viewHolder = new PagerViewHolder(view);
            var emojiRecyclerView = getRecyclerView(view);

            emojiRecyclerView.addOnScrollListener(new RecyclerView.OnScrollListener() {
                @Override
                public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                    if (dy != 0) mJumped = false; // fork, stage 132: also without a finger (TalkBack, mouse wheel); a jump has no way
                    updateState(recyclerView);
                }
            });

            emojiRecyclerView.setPersistentDrawingCache(PERSISTENT_NO_CACHE);
            final var block = helium314.keyboard.latin.suggestions.BlockStrip.INSTANCE.palette(); // fork, stage 132
            if (block != null) emojiRecyclerView.addItemDecoration(
                    new EmojiSlabs(parent.getContext(), block, position -> sections().edges(position)));
            return viewHolder;
        }

        @Override
        public void onBindViewHolder(PagerViewHolder holder, int position) {
            holder.mCategoryId = 0;
            var recyclerView = getRecyclerView(holder.itemView);
            mViews.put(position, recyclerView);
            mList = recyclerView;
            final var parts = new java.util.ArrayList<RecyclerView.Adapter<? extends RecyclerView.ViewHolder>>();
            mSections = null;
            mMatchesHeading = new EmojiHeadingAdapter(getContext().getString(R.string.emoji_heading_matches), false);
            mMatchesAdapter = new EmojiPalettesAdapter(mEmojiCategory, EmojiPalettesView.this);
            parts.add(mMatchesHeading);
            parts.add(mMatchesAdapter);
            for (EmojiCategory.CategoryProperties properties : mEmojiCategory.getShownCategories()) {
                final var adapter = new EmojiPalettesAdapter(mEmojiCategory, properties.getCategory(), EmojiPalettesView.this);
                final boolean recents = properties.getCategory() == EmojiCategory.Category.RECENTS;
                final var heading = new EmojiHeadingAdapter(mEmojiCategory.getHeading(properties.getCategory()), !recents || hasRecents());
                if (recents) {
                    mRecentsAdapter = adapter;
                    mRecentsHeading = heading;
                    adapter.setShown(heading.getVisible());
                }
                parts.add(heading);
                parts.add(adapter);
            }
            showMatches(mMatches);
            // one view type for all categories: the page views are shared while scrolling through them (the headings have a
            // view type of their own)
            recyclerView.setAdapter(new androidx.recyclerview.widget.ConcatAdapter(
                    new androidx.recyclerview.widget.ConcatAdapter.Config.Builder().setIsolateViewTypes(false).build(), parts));
            recyclerView.setItemViewCacheSize(4);

            // the list starts (and after a rebuild, e.g. clearKeyboardCache, goes back) where the user was
            scrollTo(mEmojiCategory.getCurrentCategory(), mEmojiCategory.getCurrentCategoryPageId());
        }

        @Override
        public int getItemCount() {
            return 1;
        }

        @Override
        public void onViewDetachedFromWindow(PagerViewHolder holder) {
            // the recent emojis are put in order when the user leaves them (see updateState), and here when the palette closes
            getRecentsKeyboard().flushPendingRecentKeys();
            recentsChanged();
        }

        @Override
        public long getItemId(int position) {
            return 0;
        }

        private static RecyclerView getRecyclerView(View view) {
            return view.findViewById(R.id.emoji_keyboard_list);
        }

        private void updateState(@NonNull RecyclerView recyclerView) {
            LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
            final int firstVisible = layoutManager.findFirstVisibleItemPosition();
            if (firstVisible == RecyclerView.NO_POSITION) return;
            final int[] at = categoryAt(firstVisible);
            final EmojiCategory.Category category = EmojiCategory.Category.getEntries().get(at[0]);
            if (mJumped) return; // the tab the user chose stays, even where the list cannot scroll that far
            if (category != mEmojiCategory.getCurrentCategory()) {
                final boolean leavingRecents = mEmojiCategory.isInRecentTab();
                setCurrentCategoryFromScroll(category);
                if (leavingRecents) { // out of sight now: put the recent emojis in order
                    getRecentsKeyboard().flushPendingRecentKeys();
                    recentsChanged();
                }
            }
            if (at[1] != mEmojiCategory.getCurrentCategoryPageId()) mEmojiCategory.setCurrentCategoryPageId(at[1]); // review L4: not on every pixel
            // the indicator shows where in the current category the list is
            final View first = layoutManager.findViewByPosition(firstVisible);
            final float within = first == null || first.getHeight() == 0 ? 0f : Math.min(1f, -first.getTop() / (float) first.getHeight());
            mEmojiCategoryPageIndicatorView.setCategoryPageId(mEmojiCategory.getCurrentCategoryPageCount(), at[1], within);
        }
    }

    private static SingleDictionaryFacilitator sDictionaryFacilitator;

    private boolean initialized = false;
    private final Colors mColors;
    private final EmojiLayoutParams mEmojiLayoutParams;
    private EmojiTabStrip mTabStrip;
    private EmojiCategoryPageIndicatorView mEmojiCategoryPageIndicatorView;
    private KeyboardActionListener mKeyboardActionListener = KeyboardActionListener.EMPTY_LISTENER;
    private final EmojiCategory mEmojiCategory;
    private ViewPager2 mPager;
    // fork, stage 25a: mixer mode behind the "Emoji-Mixer" key of the bottom row
    private helium314.keyboard.agent.EmojiMixPalette mMixer;
    // fork, stage 132: the emojis that match the text, found when the page opens; and whether it is open
    private java.util.List<String> mMatches = java.util.Collections.emptyList();
    private boolean mOpen;
    private boolean mTextUnread; // the text could not be read when the page opened: tried again when it starts once more
    private boolean mTouched; // fork, stage 136: since the page opened

    public EmojiPalettesView(final Context context, final AttributeSet attrs) {
        this(context, attrs, R.attr.emojiPalettesViewStyle);
    }

    public EmojiPalettesView(final Context context, final AttributeSet attrs, final int defStyle) {
        super(context, attrs, defStyle);
        mColors = Settings.getValues().mColors;
        final KeyboardLayoutSet.Builder builder = new KeyboardLayoutSet.Builder(context, null, null);
        final Resources res = context.getResources();
        mEmojiLayoutParams = new EmojiLayoutParams(res);
        builder.setSubtype(RichInputMethodSubtype.Companion.getEmojiSubtype());
        builder.setKeyboardGeometry(ResourceUtils.getKeyboardWidth(context, Settings.getValues()),
                mEmojiLayoutParams.getEmojiKeyboardHeight());
        final KeyboardLayoutSet layoutSet = builder.build();
        final TypedArray emojiPalettesViewAttr = context.obtainStyledAttributes(attrs,
                R.styleable.EmojiPalettesView, defStyle, R.style.EmojiPalettesView);
        mEmojiCategory = new EmojiCategory(context, layoutSet, emojiPalettesViewAttr);
        emojiPalettesViewAttr.recycle();
        setFitsSystemWindows(true);
        // fork, stage 132: the first row needs it when the page opens before a word was typed
        if (Settings.getValues().mSuggestEmojis) helium314.keyboard.agent.EmojiSuggestions.INSTANCE.ensureLoading(context);
    }

    @Override
    protected void onMeasure(final int widthMeasureSpec, final int heightMeasureSpec) {
        if (mMixer != null) mMixer.beforeMeasure(widthMeasureSpec); // the pages give up the mixer bar's height
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        final Resources res = getContext().getResources();
        // The main keyboard expands to the entire this {@link KeyboardView}.
        final int width = ResourceUtils.getKeyboardWidth(getContext(), Settings.getValues())
                + getPaddingLeft() + getPaddingRight();
        final int height = ResourceUtils.getSecondaryKeyboardHeight(res, Settings.getValues()) + EmojiOverview.extraHeight(getContext())
                + getPaddingTop() + getPaddingBottom();
        mEmojiCategoryPageIndicatorView.mWidth = width;
        setMeasuredDimension(width, height);
    }

    private void addTab(EmojiCategory.Category category) {
        final ImageView iconView = mTabStrip.addTab(category, mEmojiCategory.getCategoryTabIcon(category),
                mEmojiCategory.getAccessibilityDescription(category));
        iconView.setOnClickListener(this);
        if (category == EmojiCategory.Category.RECENTS) {
            iconView.setOnLongClickListener(v -> {
                AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_LONG_PRESS);
                mTabStrip.afterLongPress(() -> { // fork, stage 132
                    clearRecentKeys();
                    return kotlin.Unit.INSTANCE;
                });
                return true;
            });
        }
    }

    /** Fork, stage 132: more rows in sight, or the flat page again; the list stays where it is. */
    private void toggleOverview() {
        AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS);
        getRecentsKeyboard().flushPendingRecentKeys(); // another number of rows makes a new page of them
        EmojiOverview.toggle(getContext());
        applyOverview();
        helium314.keyboard.keyboard.BlockPanel.enter(mPager);
    }

    private void applyOverview() {
        final boolean on = EmojiOverview.isOn(getContext());
        mTabStrip.showOverview(EmojiOverview.isAvailable(getContext()), on);
        setPagerHeight();
        mEmojiCategory.setRecentRows(on ? 0 : EmojiCategory.RECENT_ROWS);
        recentsChanged();
        requestLayout();
    }

    /** The height of the list; the mixer takes that of its bar from it. */
    private void setPagerHeight() {
        new EmojiLayoutParams(getResources()).setEmojiListProperties(mPager); // necessary when floating
        mPager.getLayoutParams().height += EmojiOverview.extraHeight(getContext());
        if (mMixer != null) mMixer.pagesHeightChanged();
    }

    @SuppressLint("ClickableViewAccessibility")
    public void initialize() { // needs to be delayed for access to EmojiTabStrip, which is not a child of this view
        if (initialized) return;
        mEmojiCategory.initialize();
        mTabStrip = (EmojiTabStrip) KeyboardSwitcher.getInstance().getEmojiTabStrip();
        if (Settings.getValues().isSecondaryStripVisible()) {
            for (EmojiCategory.CategoryProperties properties : mEmojiCategory.getShownCategories()) {
                addTab(properties.getCategory());
            }
            mTabStrip.setOnLeaf(category -> { // fork, stage 132: the finger moves along the categories
                AudioAndHapticFeedbackManager.getInstance().performHapticFeedback(this, HapticEvent.GESTURE_MOVE);
                setCurrentCategory(category, false);
                return kotlin.Unit.INSTANCE;
            });
            mTabStrip.addOverviewButton(v -> toggleOverview());
        }

        mPager = findViewById(R.id.emoji_pager);
        mPager.setAdapter(new PagerAdapter(mPager));
        setPagerHeight();
        mEmojiCategoryPageIndicatorView = findViewById(R.id.emoji_category_page_id_view);
        mEmojiLayoutParams.setCategoryPageIdViewProperties(mEmojiCategoryPageIndicatorView);
        setCurrentCategory(mEmojiCategory.getCurrentCategory(), true);
        // fork, stage 132: the slabs and the lit stone show where the list is
        if (helium314.keyboard.latin.suggestions.BlockStrip.INSTANCE.palette() != null) mEmojiCategoryPageIndicatorView.setVisibility(INVISIBLE);
        mEmojiCategoryPageIndicatorView.setColors(mColors.get(ColorType.EMOJI_CATEGORY_SELECTED), mColors.get(ColorType.STRIP_BACKGROUND));
        mMixer = new helium314.keyboard.agent.EmojiMixPalette(this, mPager);
        initialized = true;
    }

    /**
     * Called from {@link EmojiPageKeyboardView} through {@link android.view.View.OnClickListener}
     * interface to handle non-canceled touch-up events from View-based elements such as the space
     * bar.
     */
    @Override
    public void onClick(View v) {
        final Object tag = v.getTag();
        if (tag instanceof EmojiCategory.Category category) {
            AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, this, HapticEvent.KEY_PRESS);
            if (category != mEmojiCategory.getCurrentCategory()) {
                setCurrentCategory(category, false);
            } else { // fork, stage 118: the marked tab goes back to the start of its category
                mEmojiCategory.setCurrentCategoryPageId(0);
                if (mPager.getAdapter() instanceof PagerAdapter adapter) adapter.scrollTo(category, 0);
            }
            updateEmojiCategoryPageIdView();
        }
    }

    /**
     * Called from {@link EmojiPageKeyboardView} through {@link EmojiViewCallback}
     * interface to handle touch events from non-View-based elements such as Emoji buttons.
     */
    @Override
    public void onPressKey(final Key key) {
        final int code = key.getCode();
        mKeyboardActionListener.onPressKey(code, 0, 1, HapticEvent.KEY_PRESS);
    }

    /**
     * Called from {@link EmojiPageKeyboardView} through {@link EmojiViewCallback}
     * interface to handle touch events from non-View-based elements such as Emoji buttons.
     * This may be called without any prior call to {@link EmojiViewCallback#onPressKey(Key)}.
     */
    @Override
    public void onReleaseKey(final Key key) {
        final int code = key.getCode();
        // in mixer mode a tapped emoji is chosen for the mix, not typed
        if (mMixer != null && mMixer.isActive() && (code > 0 || code == KeyCode.MULTIPLE_CODE_POINTS)) {
            final String emoji = code > 0 ? new String(Character.toChars(code)) : key.getOutputText();
            if (emoji != null && mMixer.onEmoji(emoji)) {
                mKeyboardActionListener.onReleaseKey(code, false);
                return;
            }
        }
        addRecentKey(key);
        if (code > 0 || code == KeyCode.MULTIPLE_CODE_POINTS) { // fork, stage 136: the row for the text learns from it
            final var ime = helium314.keyboard.agent.commands.EmojiMixer.INSTANCE.latinIme(getContext());
            if (ime != null) ime.onAgentEmojiPicked(code > 0 ? new String(Character.toChars(code)) : key.getOutputText());
        }
        if (code == KeyCode.MULTIPLE_CODE_POINTS) {
            // todo: when we enter some emoticons, e.g. :-D, inline emoji search is triggered and emoji view is closed
            //  (one more instance of "emoji search should recognize emoticons", but in this case could be fixed in other ways)
            mKeyboardActionListener.onTextInput(key.getOutputText());
        } else if (code != KeyCode.UNSPECIFIED) {
            mKeyboardActionListener.onCodeInput(code, NOT_A_COORDINATE, NOT_A_COORDINATE, false);
        }
        mKeyboardActionListener.onReleaseKey(code, false);
        if (Settings.getValues().mAlphaAfterEmojiInEmojiView)
            mKeyboardActionListener.onCodeInput(KeyCode.ALPHA, NOT_A_COORDINATE, NOT_A_COORDINATE, false);
    }

    @Override
    public void onRemoveRecentsKey(Key key)
    {
        getRecentsKeyboard().removeRecentsKey(key);
        // fork, stage 132: only the first rows are shown: the next one moves up, after the popup is gone
        post(() -> {
            if (!mOpen) return;
            mEmojiCategory.reloadRecents();
            recentsChanged();
        });
    }

    private void clearRecentKeys() {
        if (RecentEmojis.get().isEmpty()) return;
        RecentEmojis.clear();
        getRecentsKeyboard().removeAllKeys();
        ((PagerAdapter) mPager.getAdapter()).recentsChanged();
        KeyboardSwitcher.getInstance().showToast(getResources().getString(R.string.recent_emojis_cleared), true);
    }

    @Override
    public String getDescription(String emoji) {
        if (sDictionaryFacilitator == null) {
            return null;
        }

        var wordProperty = sDictionaryFacilitator.getWordProperty(EmojiParserKt.getEmojiNeutralVersion(emoji));
        if (wordProperty == null || ! wordProperty.mHasShortcuts) {
            return null;
        }

        return wordProperty.mShortcutTargets.get(0).mWord;
    }

    public void setHardwareAcceleratedDrawingEnabled(final boolean enabled) {
        if (!enabled) return;
        // TODO: Should use LAYER_TYPE_SOFTWARE when hardware acceleration is off?
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void startEmojiPalettes(final KeyVisualAttributes keyVisualAttr,
               final EditorInfo editorInfo, final KeyboardActionListener keyboardActionListener) {
        initialize();

        setupBottomRowKeyboard(editorInfo, keyboardActionListener);
        mMixer.start(editorInfo);
        final KeyDrawParams params = new KeyDrawParams();
        params.updateParams(mEmojiLayoutParams.getBottomRowKeyboardHeight(), keyVisualAttr);
        final boolean opens = !mOpen;
        mOpen = true;
        mEmojiCategory.reloadRecents(); // in case recents changed from outside emoji keyboards
        applyOverview();
        setupSidePadding();
        initDictionaryFacilitator();
        if (opens || mTextUnread) openAtItsPlace(!opens);
        // fork, stage 136: the page is faster than the first reading of what fits a text; a row that comes much later, or once a finger is
        // on the page, would move the emojis away from under it
        final long openedAt = android.os.SystemClock.uptimeMillis();
        if (opens) mTouched = false;
        if (opens) helium314.keyboard.agent.EmojiSuggestions.whenReady(getContext(), Settings.getValues(), () -> {
            if (mOpen && !mTouched && mMatches.isEmpty() && android.os.SystemClock.uptimeMillis() - openedAt < 1000) openAtItsPlace(true);
        });
    }

    @Override
    public boolean dispatchTouchEvent(final android.view.MotionEvent event) {
        mTouched = true;
        return super.dispatchTouchEvent(event);
    }

    /** Fork, stage 132: the page starts at the top with the emojis for the text, or goes on where it was (EmojiReturn). */
    private void openAtItsPlace(final boolean again) {
        final boolean returns = again || EmojiReturn.opened();
        final java.util.List<String> matches = matchesForText();
        mTextUnread = matches == null;
        mMatches = matches == null ? java.util.Collections.emptyList() : matches;
        if (!(mPager.getAdapter() instanceof PagerAdapter adapter)) return;
        final boolean top = !returns || adapter.isAtTop(); // a new first row would come up out of sight
        adapter.showMatches(mMatches);
        if (!top) return;
        final EmojiCategory.Category category = adapter.topCategory();
        highlightTab(category);
        mEmojiCategory.setCurrentCategory(category);
        mEmojiCategory.setCurrentCategoryPageId(0);
        adapter.scrollTo(category, 0);
    }

    /** Null if the text could not be read. */
    @androidx.annotation.Nullable
    private java.util.List<String> matchesForText() {
        final var ime = helium314.keyboard.agent.commands.EmojiMixer.INSTANCE.latinIme(getContext());
        if (ime == null) return java.util.Collections.emptyList();
        return helium314.keyboard.agent.EmojiSuggestions.INSTANCE.forText(
                RichInputMethodManager.getInstance().getCurrentSubtype().getLocale(), Settings.getValues(), getContext(), mEmojiCategory.getColumns(),
                ime::getAgentTextBeforeEmoji);
    }

    private void addRecentKey(Key key) {
        if (Settings.getValues().mIncognitoModeEnabled) {
            // We do not want to log recent keys while being in incognito
            return;
        }
        if (mEmojiCategory.isInRecentTab()) {
            getRecentsKeyboard().addPendingKey(key);
            return;
        }
        getRecentsKeyboard().addKeyFirst(key);
        ((PagerAdapter) mPager.getAdapter()).recentsChanged();
    }

    private void setupBottomRowKeyboard(EditorInfo editorInfo, KeyboardActionListener keyboardActionListener) {
        MainKeyboardView keyboardView = findViewById(R.id.bottom_row_keyboard);
        keyboardView.setKeyboardActionListener(keyboardActionListener);
        PointerTracker.switchTo(keyboardView);
        KeyboardLayoutSet kls = KeyboardLayoutSet.Builder.Companion.buildEmojiClipBottomRow(getContext(), editorInfo);
        Keyboard keyboard = kls.getKeyboard(KeyboardElement.EMOJI_BOTTOM_ROW);
        keyboardView.setKeyboard(keyboard);
    }

    private void setupSidePadding() {
        final SettingsValues sv = Settings.getValues();
        final int keyboardWidth = ResourceUtils.getKeyboardWidth(getContext(), sv);
        final TypedArray keyboardAttr = getContext().obtainStyledAttributes(
                null, R.styleable.Keyboard, R.attr.keyboardStyle, R.style.Keyboard);
        final float leftPadding = keyboardAttr.getFraction(R.styleable.Keyboard_keyboardLeftPadding,
                keyboardWidth, keyboardWidth, 0f) * sv.mSidePaddingScale;
        final float rightPadding =  keyboardAttr.getFraction(R.styleable.Keyboard_keyboardRightPadding,
                keyboardWidth, keyboardWidth, 0f) * sv.mSidePaddingScale;
        keyboardAttr.recycle();
        mPager.setPadding(
                (int) leftPadding,
                mPager.getPaddingTop(),
                (int) rightPadding,
                mPager.getPaddingBottom()
        );
        mEmojiCategoryPageIndicatorView.setPadding(
                (int) leftPadding,
                mEmojiCategoryPageIndicatorView.getPaddingTop(),
                (int) rightPadding,
                mEmojiCategoryPageIndicatorView.getPaddingBottom()
        );
        // setting width does not do anything, so we have some workaround in EmojiCategoryPageIndicatorView
    }

    public void stopEmojiPalettes() {
        if (!initialized) return;
        if (mOpen) EmojiReturn.closed(); // fork, stage 132
        mOpen = false;
        mMixer.stop(); // leaving the palette clears the mixer's choice
        getRecentsKeyboard().flushPendingRecentKeys();
        recentsChanged();
    }

    /** Fork, stage 118: the list shows what the recents hold now, with or without their heading. */
    private void recentsChanged() {
        if (mPager.getAdapter() instanceof PagerAdapter adapter) adapter.recentsChanged();
    }

    private DynamicGridKeyboard getRecentsKeyboard() {
        return mEmojiCategory.getKeyboard(EmojiCategory.Category.RECENTS, 0);
    }

    public void setKeyboardActionListener(final KeyboardActionListener listener) {
        mKeyboardActionListener = listener;
    }

    private void updateEmojiCategoryPageIdView() {
        if (mEmojiCategoryPageIndicatorView == null) {
            return;
        }
        mEmojiCategoryPageIndicatorView.setCategoryPageId(
                mEmojiCategory.getCurrentCategoryPageCount(),
                mEmojiCategory.getCurrentCategoryPageId(), 0.0f);
    }

    private void setCurrentCategory(EmojiCategory.Category category, boolean initial) {
        EmojiCategory.Category oldCategory = mEmojiCategory.getCurrentCategory();
        if (initial || oldCategory != category) {
            mEmojiCategory.setCurrentCategory(category);
            if (!initial) mEmojiCategory.setCurrentCategoryPageId(0); // fork, stage 118: the page of the category before stayed

            // stage 93b: a tab (or the start) moves the continuous list; scrolling calls setCurrentCategoryFromScroll instead
            if (oldCategory == EmojiCategory.Category.RECENTS && !initial && mPager.getAdapter() instanceof PagerAdapter) {
                // review M1: leaving the recents by a tab puts them in order, as leaving them by scrolling does
                getRecentsKeyboard().flushPendingRecentKeys();
                ((PagerAdapter) mPager.getAdapter()).recentsChanged();
            }
            if (mPager.getAdapter() instanceof PagerAdapter)
                ((PagerAdapter) mPager.getAdapter()).scrollTo(category, initial ? mEmojiCategory.getCurrentCategoryPageId() : 0);
            highlightTab(category);
        }
    }

    /** Stage 93b: the list scrolled into [category]: mark its tab, do not move the list. */
    private void setCurrentCategoryFromScroll(EmojiCategory.Category category) {
        EmojiCategory.Category oldCategory = mEmojiCategory.getCurrentCategory();
        if (oldCategory == category) return;
        mEmojiCategory.setCurrentCategory(category);
        highlightTab(category);
    }

    private void highlightTab(EmojiCategory.Category category) {
        if (Settings.getValues().isSecondaryStripVisible()) mTabStrip.mark(category);
    }

    public void clearKeyboardCache() {
        if (!initialized) {
            return;
        }

        getRecentsKeyboard().flushPendingRecentKeys(); // fork, stage 132: the waiting ones went with the keyboard
        mEmojiCategory.clearKeyboardCache();
        mPager.getAdapter().notifyDataSetChanged();
        closeDictionaryFacilitator();
    }

    private void initDictionaryFacilitator() {
        if (Settings.getValues().mShowEmojiDescriptions) {
            var locale = RichInputMethodManager.getInstance().getCurrentSubtype().getLocale();
            if (sDictionaryFacilitator == null || ! sDictionaryFacilitator.isForLocale(locale)) {
                closeDictionaryFacilitator();
                var dictFile = DictionaryInfoUtils.getCachedDictForLocaleAndType(locale, Dictionary.TYPE_EMOJI, getContext());
                var dictionary = dictFile != null? DictionaryFactory.getDictionary(dictFile, locale) : null;
                sDictionaryFacilitator = dictionary != null? new SingleDictionaryFacilitator(dictionary) : null;
            }
        } else {
            closeDictionaryFacilitator();
        }
    }

    public static void closeDictionaryFacilitator() {
        if (sDictionaryFacilitator != null) {
            sDictionaryFacilitator.closeDictionaries();
            sDictionaryFacilitator = null;
        }
    }
}
