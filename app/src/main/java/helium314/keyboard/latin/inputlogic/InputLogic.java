/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.latin.inputlogic;

import dev.agentkeyboard.core.ApplyOutcome;

import static helium314.keyboard.latin.common.SuggestionSpanUtilsKt.getTextWithSuggestionSpan;

import android.graphics.Color;
import android.os.Build;
import android.os.SystemClock;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.BackgroundColorSpan;
import android.text.style.SuggestionSpan;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import helium314.keyboard.compat.AppWorkarounds;
import helium314.keyboard.event.Event;
import helium314.keyboard.event.InputTransaction;
import helium314.keyboard.keyboard.Keyboard;
import helium314.keyboard.keyboard.KeyboardElement;
import helium314.keyboard.keyboard.KeyboardLayoutSet;
import helium314.keyboard.keyboard.KeyboardSwitcher;
import helium314.keyboard.keyboard.emoji.RecentEmojis;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.CapsMode;
import helium314.keyboard.latin.dictionary.Dictionary;
import helium314.keyboard.latin.DictionaryFacilitator;
import helium314.keyboard.latin.dictionary.DictionaryFactory;
import helium314.keyboard.latin.LastComposedWord;
import helium314.keyboard.latin.LatinIME;
import helium314.keyboard.latin.NgramContext;
import helium314.keyboard.latin.RichInputConnection;
import helium314.keyboard.latin.SingleDictionaryFacilitator;
import helium314.keyboard.latin.Suggest;
import helium314.keyboard.latin.Suggest.OnGetSuggestedWordsCallback;
import helium314.keyboard.latin.SuggestedWords;
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo;
import helium314.keyboard.latin.WordComposer;
import helium314.keyboard.latin.common.Constants;
import helium314.keyboard.latin.common.InputPointers;
import helium314.keyboard.latin.common.StringUtils;
import helium314.keyboard.latin.common.StringUtilsKt;
import helium314.keyboard.latin.common.SuggestionSpanUtilsKt;
import helium314.keyboard.latin.define.DebugFlags;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.settings.SettingsValues;
import helium314.keyboard.latin.settings.SpacingAndPunctuations;
import helium314.keyboard.latin.suggestions.SuggestionStripViewAccessor;
import helium314.keyboard.latin.utils.AsyncResultHolder;
import helium314.keyboard.latin.utils.DictionaryInfoUtils;
import helium314.keyboard.latin.utils.GestureDataGatheringKt;
import helium314.keyboard.latin.utils.InputTypeUtils;
import helium314.keyboard.latin.utils.IntentUtils;
import helium314.keyboard.latin.utils.Log;
import helium314.keyboard.latin.utils.BackgroundGatheringCache;
import helium314.keyboard.latin.utils.RecapitalizeMode;
import helium314.keyboard.latin.utils.RecapitalizeStatus;
import helium314.keyboard.latin.utils.ScriptUtils;
import helium314.keyboard.latin.utils.StatsUtils;
import helium314.keyboard.latin.utils.TextPlacement;
import helium314.keyboard.latin.utils.TextRange;
import helium314.keyboard.latin.utils.TimestampKt;

import java.util.ArrayList;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

/**
 * This class manages the input logic.
 */
public final class InputLogic {
    private static final String TAG = InputLogic.class.getSimpleName();
    private static final char INLINE_EMOJI_SEARCH_MARKER = ':';
    private static final int[] EMPTY_CODE_POINTS = new int[0];

    // TODO : Remove this member when we can.
    final LatinIME mLatinIME;
    private final SuggestionStripViewAccessor mSuggestionStripViewAccessor;

    @NonNull private final InputLogicHandler mInputLogicHandler;

    // TODO : make all these fields private as soon as possible.
    // Current space state of the input method. This can be any of the above constants.
    private int mSpaceState;
    // Never null
    public SuggestedWords mSuggestedWords = SuggestedWords.getEmptyInstance();
    public Suggest mSuggest; // non-final for active gesture data gathering, revert when data gathering phase is done (end of 2026 latest)
    public DictionaryFacilitator mDictionaryFacilitator; // non-final for active gesture data gathering, revert when data gathering phase is done (end of 2026 latest)
    private SingleDictionaryFacilitator mEmojiDictionaryFacilitator;
    public void setFacilitator(DictionaryFacilitator facilitator) { // only for active gesture data gathering, remove when data gathering phase is done (end of 2026 latest)
        if (mDictionaryFacilitator == facilitator) return;
        mDictionaryFacilitator = facilitator;
        mSuggest = new Suggest(mDictionaryFacilitator);
    }

    public LastComposedWord mLastComposedWord = LastComposedWord.NOT_A_COMPOSED_WORD;
    // fork, stage 48: automatic corrections of this field, for the typed word first in the strip
    public final helium314.keyboard.agent.TypedWordFirst mTypedWordFirst = new helium314.keyboard.agent.TypedWordFirst();
    // fork, stage 96: the word before the delete key removed its characters, for a long press on the left word
    public final helium314.keyboard.agent.WordBeforeDelete mWordBeforeDelete = new helium314.keyboard.agent.WordBeforeDelete();
    /** Fork, stages 104/105: corrections of the sentence after a word ended (see RetroCorrections). */
    public final helium314.keyboard.agent.RetroCorrections mRetroCorrections = new helium314.keyboard.agent.RetroCorrections(this);
    /** Fork, stages 104/105: this key's sentence correction (or its revert) moved the private ranges itself. */
    private boolean mRetroEditedThisKey;
    private static final int VERB_CONTEXT_CHARS = 24;
    private static final long VERB_CONTEXT_SLOW_MS = 40;
    private static final long VERB_CONTEXT_PAUSE_MS = 4000;
    private volatile long mVerbContextReadAfter;
    // fork, stage 49: later corrections anywhere in this field
    // fork, third review 44/45/49: a change in or at a private text is never a correction to learn
    public final helium314.keyboard.agent.FieldCorrectionWatcher mFieldCorrections = new helium314.keyboard.agent.FieldCorrectionWatcher(
            (from, to) -> this.mPrivateRanges.touches(from, to, this.mPrivateEditor));
    // This has package visibility so it can be accessed from InputLogicHandler.
    /* package */ final WordComposer mWordComposer;
    public final RichInputConnection mConnection;
    private final RecapitalizeStatus mRecapitalizeStatus = new RecapitalizeStatus();

    private int mDeleteCount;
    /** Fork, stage 94: the last key was the delete key (read by the suggestion thread). */
    private volatile boolean mLastKeyWasDelete;
    /** Fork, stage 114: the app reported a cursor that did not fit our composition, which it may have ended; see [restoreComposition]. */
    private boolean mCompositionDoubtful;
    /** Fork, stage 114: see [readAgainAfterFailure]. */
    private static final int MAX_READS_AFTER_FAILURE = 5;
    private static final long FIRST_READ_AFTER_FAILURE_MILLIS = 100;
    private static final int MAX_TOUCHED_WORD = 48;
    private int mReportedSelectionStart = -1;
    private int mReportedSelectionEnd = -1;
    private int mReadsAfterFailure;
    private boolean mAgentHistorySuppressed;
    // fork, stage 84: the strip work of a separator waits until the batch edit of the key has ended
    private boolean mCodeInputBatchOpen;
    private boolean mNeutralStripPending;

    public boolean hasActiveComposition() { return mWordComposer.isComposingWord() || mInputLogicHandler.hasPendingBatchInput(); }

    /**
     * Fork, stage 96: the form [shown] had before the delete key removed its characters, or null. [shown] is the word in the left
     * slot of the strip; it must be the composing word with the cursor at its end.
     */
    @Nullable
    public String wordBeforeDelete(final String shown) {
        if (shown == null || !mWordComposer.isComposingWord() || mWordComposer.isBatchMode()
                || mWordComposer.isCursorFrontOrMiddleOfComposingWord() || mConnection.hasSelection()) return null;
        final String typed = mWordComposer.getTypedWord();
        if (!typed.equals(shown)) return null;
        return mWordBeforeDelete.originalFor(mConnection.getExpectedSelectionStart() - typed.length(), typed);
    }

    /**
     * Fork, stage 96: the letters (and apostrophes) that end at the cursor, from the text the connection knows; empty when the
     * cursor does not follow a word, there is a selection or the text is unknown. Only for [mWordBeforeDelete]; never logged.
     */
    private String wordEndingAtCursor() {
        // a long run of deletes (the key held) is no editing of one word; it also keeps this off the app once the connection's
        // cache has run short in a long text (review: one read per delete in a slow app)
        if (mConnection.hasSelection() || mDeleteCount > 24) return "";
        final CharSequence before = mConnection.getTextBeforeCursor(MAX_TOUCHED_WORD, 0);
        if (before == null) return "";
        final int start = wordStartIn(before);
        return before.subSequence(start, before.length()).toString();
    }

    /** Fork, stage 96: a delete outside a composing word is about to remove a character of the word that ends at the cursor. */
    private void noteWordBeforePlainDelete() {
        final String word = wordEndingAtCursor();
        if (word.isEmpty()) return; // a space or punctuation is deleted: the word before it is untouched, nothing to remember yet
        mWordBeforeDelete.beforeDelete(mConnection.getExpectedSelectionStart() - word.length(), word);
    }

    /**
     * Fork, stage 96 (owner): a long press on the left word while characters of it were deleted puts the word back as it was
     * before deleting began; the cursor goes to its end and the word stays the composing word. Returns false if there is nothing
     * to put back.
     */
    public boolean restoreWordBeforeDelete(final String shown) {
        final String original = wordBeforeDelete(shown);
        if (original == null) return false;
        mConnection.beginBatchEdit();
        final int[] codePoints = StringUtils.toCodePointArray(original);
        takeUp(original); // fork, stage 136
        mWordComposer.setComposingWord(codePoints, mLatinIME.getCoordinatesForCurrentKeyboard(codePoints));
        setComposingTextInternal(getTextWithUnderline(original), 1);
        mConnection.endBatchEdit();
        mWordBeforeDelete.clear();
        mLastKeyWasDelete = false;
        mLatinIME.mHandler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_TYPING);
        return true;
    }
    /** Stage 42: a gesture is still being processed; {@link #replaceCommandText} refuses until it is done. */
    public boolean hasPendingBatchInput() { return mInputLogicHandler.hasPendingBatchInput(); }
    public boolean acceptsTailBatchResult(long generation) { return mInputLogicHandler.acceptsTail(generation); }
    public void completeTailBatchResult(long generation) { mInputLogicHandler.completeTail(generation); }
    public boolean isAgentHistorySuppressed() { return mAgentHistorySuppressed; }
    public void onFreshEditorSession() { mAgentHistorySuppressed = false; mPrivateRanges.clear(); mSessionWords.clear(); mWordNotToLearn = mWordComposer.isComposingWord(); }

    // fork, review of stages 44/45 (B4) and its second review: where vault secrets, codes and "Meine
    // Daten" values the user inserted sit (positions and a salted hash, no text); they never become
    // the composing word and are never learned, nor are the words whose n-gram context they are
    private final dev.agentkeyboard.core.clip.PrivateRanges mPrivateRanges = new dev.agentkeyboard.core.clip.PrivateRanges();
    private final dev.agentkeyboard.core.clip.PrivateRanges.Editor mPrivateEditor = new dev.agentkeyboard.core.clip.PrivateRanges.Editor() {
        @Override public int getCursor() { return InputLogic.this.getCursor(); }
        @Override public CharSequence before(final int n) { return mConnection.getTextBeforeCursor(n, 0); }
        @Override public CharSequence after(final int n) { return mConnection.getTextAfterCursor(n, 0); }
    };

    /** Remembers [text], which the user just inserted and which ends at the cursor, as private. */
    public void markPrivateText(final String text) {
        final int cursor = mConnection.getExpectedSelectionStart();
        if (TextUtils.isEmpty(text) || cursor < text.length() || mConnection.hasSelection()) return;
        final CharSequence before = mConnection.getTextBeforeCursor(text.length(), 0);
        if (before == null || !TextUtils.equals(before, text)) return;
        markPrivateBeforeCursor(text.length());
    }

    /** The text {@link #onTextInput} just committed (after TLD processing) is private. */
    public void markEnteredTextPrivate() {
        if (mEnteredText != null) markPrivateBeforeCursor(mEnteredText.length());
    }

    private void markPrivateBeforeCursor(final int length) {
        final int cursor = mConnection.getExpectedSelectionStart();
        if (length > 0 && cursor >= length) mPrivateRanges.add(cursor - length, length, mPrivateEditor);
        // keep no copy of it: neither as the separator of the last composed word (a backspace would
        // revert that commit and compose it) nor as the entered text
        mLastComposedWord = LastComposedWord.NOT_A_COMPOSED_WORD;
        mEnteredText = null;
        mWordBeingCorrectedByCursor = null;
    }

    /**
     * The keyboard is about to edit at [selStart, selEnd) (third review): a private text whose head is
     * right there is checked first, so the edit hashes the right text after an unreported shift.
     */
    private void privateTextBeforeEdit(final int selStart, final int selEnd) {
        if (mPrivateRanges.isEmpty() || selStart < 0 || selEnd < selStart || mConnection.hasSelection()) return;
        mPrivateRanges.beforeEdit(selStart, selEnd, mPrivateEditor);
    }

    /** The keyboard edited at the cursor: was [selStart, selEnd) before, the cursor is now at [cursorAfter]. */
    private void privateTextEdited(final int selStart, final int selEnd, final int cursorAfter) {
        if (mPrivateRanges.isEmpty() || selStart < 0 || selEnd < selStart || cursorAfter < 0 || mConnection.hasSelection()) return;
        final int from = Math.min(selStart, cursorAfter);
        mPrivateRanges.edited(from, selEnd, cursorAfter - from, mPrivateEditor);
    }

    /** True when a private value overlaps or borders [chars before, chars after] the cursor. */
    private boolean privateTextAtCursor(final int before, final int after) {
        if (mPrivateRanges.isEmpty()) return false;
        final int cursor = mConnection.getExpectedSelectionStart();
        if (cursor < 0) return true;
        return mPrivateRanges.touches(cursor - before, cursor + after, mPrivateEditor);
    }
    // fork, stage 136: what the owner wrote in this field; only that is learned from with an emoji
    private final helium314.keyboard.agent.SessionWords mSessionWords = new helium314.keyboard.agent.SessionWords();

    /** Fork, stage 136: the message an emoji is about to be written after, with its last word as {@link #wordAsCommitted} has it. */
    @Nullable
    public CharSequence textBeforeEmoji(final SettingsValues settingsValues) {
        final CharSequence read = mConnection.getTextBeforeCursor(helium314.keyboard.agent.EmojiSuggestions.TEXT_LENGTH, 0);
        return read == null ? null : withLastWord(read, wordAsCommitted(settingsValues));
    }

    /**
     * Fork, stage 136: what may be learned from the message before the cursor: only words written here since the field was opened, with
     * [lastWord] in place of the word being written. Null with a private value in it and after generated text.
     */
    @Nullable
    public CharSequence writtenBeforeEmoji(final String lastWord) {
        final CharSequence read = mAgentHistorySuppressed ? null
                : mConnection.getTextBeforeCursor(helium314.keyboard.agent.EmojiSuggestions.TEXT_LENGTH, 0);
        if (read == null || privateTextAtCursor(read.length(), 0)) return null;
        keepAsWritten(lastWord);
        // the codes go first: "kaktus!77" without its digits would look like a word
        return mSessionWords.only(helium314.keyboard.agent.EmojiMemory.withoutCodes(withLastWord(read, lastWord)));
    }

    /** Fork, stage 136: [word] stands in place of the word being written; it is the owner's unless that one was taken up from the field. */
    private void keepAsWritten(final String word) {
        final boolean composing = mWordComposer.isComposingWord(); // the composer stays "resumed" when all letters are deleted
        mSessionWords.typed(word, composing && mWordComposer.isResumed(), composing && mWordNotToLearn || isInSecret(Settings.getValues()));
    }

    /** Fork, stage 136: [word], which stands in the field, is about to become the word being written in place of the one that is now. */
    private void takeUp(final String word) {
        if (mWordComposer.isComposingWord()) keepAsWritten(mWordComposer.getTypedWord());
        mSessionWords.takenUp(word);
        mWordNotToLearn = isInSecret(Settings.getValues());
    }

    /** Fork, stage 136: a key of the word being written came in incognito or while learning is paused, or the word belongs to the field before. */
    private boolean mWordNotToLearn;

    private static boolean isInSecret(final SettingsValues settings) { return settings.mIncognitoModeEnabled || settings.mLearningPaused; }

    /** The word being written as it stands in the field, without a correction. */
    public String wordAsTyped() { return mWordComposer.getTypedWord(); }

    /** The word being written as an emoji after it leaves it: with the correction the strip shows as taken. */
    public String wordAsCommitted(final SettingsValues settingsValues) {
        final String typedWord = mWordComposer.getTypedWord();
        if (!mWordComposer.isComposingWord() || mWordComposer.isCursorFrontOrMiddleOfComposingWord()) return typedWord;
        final SuggestedWordInfo correction = pendingCorrection(settingsValues, typedWord);
        return correction == null ? typedWord : correction.mWord;
    }

    /** [read], which ends in or behind the word being written, with [word] in its place. */
    private String withLastWord(final CharSequence read, final String word) {
        final String before = helium314.keyboard.agent.EmojiSuggestions.message(read);
        final String typed = mWordComposer.getTypedWord();
        final int cursor = Math.min(mWordComposer.getCursorPositionWithinWord(), typed.codePointCount(0, typed.length()));
        final String written = typed.substring(0, typed.offsetByCodePoints(0, cursor));
        return !typed.isEmpty() && before.endsWith(written) ? before.substring(0, before.length() - written.length()) + word : before;
    }

    public boolean refreshAgentEditorCaches(final int start, final int end) {
        resetComposingState(true);
        return mConnection.resetCachesUponCursorMoveAndReturnSuccess(start, end, false);
    }

    /** Generated text bypasses user typing, autocorrection, TLD handling and history. */
    public ApplyOutcome applyGeneratedText(final String expected, final String replacement,
            final int selectionStart, final int selectionEnd) {
        return applyGenerated(() -> mConnection.replaceSelectedTextIfUnchanged(expected, replacement, selectionStart, selectionEnd), true);
    }

    /** Fork, stage 120: whether the field took only a part of what {@link #applyGeneratedText} wrote last; asking forgets it. */
    public boolean takeInsertWasCut() { return mConnection.takeInsertWasCut(); }

    /**
     * Same guarantees as {@link #applyGeneratedText}, for text inserted at an unchanged cursor.
     * A pending automatic space (after a picked suggestion) is put in front under the same
     * conditions as for typed text, inside the same single commit; without it the inserted text
     * would stick to the previous word.
     */
    public ApplyOutcome insertGeneratedText(final String text, final int position) {
        final ApplyOutcome outcome = insertAfterPendingSpace(text, position);
        // stage 119: a field with a length limit or a filter took less than the user asked for
        if (mConnection.takeInsertWasCut() && outcome == ApplyOutcome.SUBMITTED)
            android.widget.Toast.makeText(mLatinIME, helium314.keyboard.latin.R.string.agent_insert_cut, android.widget.Toast.LENGTH_LONG).show();
        return outcome;
    }

    private ApplyOutcome insertAfterPendingSpace(final String text, final int position) {
        final boolean pendingSpace = SpaceState.PHANTOM == mSpaceState && automaticSpaceFitsHere(Settings.getValues());
        final String toInsert = pendingSpace ? " " + text : text;
        return applyGenerated(() -> mConnection.insertTextIfCursorUnchanged(toInsert, position), true);
    }

    /** The conditions of {@link #insertAutomaticSpaceIfOptionsAndTextAllow} for a text that is put in with one commit. */
    private boolean automaticSpaceFitsHere(final SettingsValues settingsValues) {
        return settingsValues.shouldInsertSpacesAutomatically()
                && settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces
                && !textBeforeCursorMayBeUrlOrSimilar(settingsValues, true)
                && !mConnection.textBeforeCursorLooksLikeURL()
                && !(mConnection.getCodePointBeforeCursor() == Constants.CODE_PERIOD && mConnection.wordBeforeCursorMayBeEmail());
    }

    /**
     * Fork, stage 135: puts a text the user has spoken in at the unchanged cursor like {@link #insertGeneratedText}, apart from the
     * words around it and with the capitals that typing gives there. What is typed next stands apart from it, and the strip goes on,
     * as after a picked suggestion. {@link #takeInsertWasCut} tells whether the field took all of it.
     */
    public ApplyOutcome insertSpokenText(final String text, final int position) {
        final SettingsValues settingsValues = Settings.getValues();
        final boolean spaces = !text.isEmpty() && automaticSpaceFitsHere(settingsValues);
        final boolean apart = spaces && standsApart(text, settingsValues);
        final int spaceState = mSpaceState;
        if (!apart) mSpaceState = SpaceState.NONE; // a comma that was spoken belongs to the word before it
        final boolean front = apart && SpaceState.PHANTOM != mSpaceState && somethingEndsBeforeCursor(text, settingsValues);
        final CharSequence following = mConnection.getTextAfterCursor(3, 0); // an emoji, or a sign and what it stands before
        final boolean behind = spaces && !TextUtils.isEmpty(following) && standsApart(following, settingsValues);
        final String spoken = withCapitals(text, settingsValues, front || SpaceState.PHANTOM == mSpaceState);
        final ApplyOutcome outcome = insertAfterPendingSpace((front ? " " : "") + spoken + (behind ? " " : ""), position);
        if (outcome == ApplyOutcome.REJECTED) mSpaceState = spaceState;
        if (outcome != ApplyOutcome.SUBMITTED) return outcome;
        if (spaces && !behind && settingsValues.mAutospaceAfterSuggestion) mSpaceState = SpaceState.PHANTOM;
        mLatinIME.mHandler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_NONE); // else a tap on the last word writes it once more
        return outcome;
    }

    /** Whether {@code text} and a word before it have a space between them: a word, an amount, an emoji, a sign that opens something, a dash. */
    private static boolean standsApart(final CharSequence text, final SettingsValues settingsValues) {
        final int first = Character.codePointAt(text, 0);
        final int type = Character.getType(first);
        if (Character.isLetterOrDigit(first) || settingsValues.isUsuallyPrecededBySpace(first) || StringUtilsKt.isEmoji(first)
                || type == Character.CURRENCY_SYMBOL || type == Character.OTHER_NUMBER && "\u00B9\u00B2\u00B3".indexOf(first) < 0 // "\u00BD", no "m\u00B2"
                || "\u201E\u201A\u00BF\u00A1\u00A7".indexOf(first) >= 0) return true;
        if (text.length() < 2) return false;
        final int second = Character.codePointAt(text, 1); // the signs below are single characters
        if ("-+\u2212".indexOf(first) >= 0 && Character.isDigit(second)) return true; // "-5 Grad", "+49"
        return "-\u2013\u2014".indexOf(first) >= 0 ? Character.isWhitespace(second) // no hyphen: "gut – aber"
                : "\"'\u201C\u201D\u2018\u2019\u00AB\u00BB#@".indexOf(first) >= 0 && Character.isLetterOrDigit(second); // a quote that opens, a tag
    }

    /** Languages that join a short word to the next one with an apostrophe. */
    private static final java.util.Set<String> ELISION_LANGUAGES = java.util.Set.of("fr", "it", "ca", "oc");
    private static final java.util.regex.Pattern OPEN_SINGLE_QUOTE = java.util.regex.Pattern.compile("(?:^|[\\s(\\[])['\u2018]");

    /** Whether something that {@code spoken} stands apart from ends right before the cursor: a word, a number, an emoji, a sign, a quote. */
    private boolean somethingEndsBeforeCursor(final String spoken, final SettingsValues settingsValues) {
        final CharSequence cached = mConnection.getTextBeforeCursor(32, 0); // long enough for an emoji of several code points
        String text = cached == null ? "" : cached.toString();
        final char sign = text.isEmpty() ? ' ' : text.charAt(text.length() - 1);
        if ("\"'\u201C\u201D\u2018\u2019\u00AB\u00BB".indexOf(sign) >= 0) {
            text = text.substring(0, text.length() - 1); // a quote closes when it stands directly behind something
            // but not here: 'he says:"Hello' (unless one is open already: '"part 1:"')
            if (text.endsWith(":") && sign == '"' && (text.length() - text.replace("\"", "").length()) % 2 == 0) return false;
            if (!text.isEmpty() && isApostrophe(sign) && Character.isLetter(text.codePointBefore(text.length()))
                    && ELISION_LANGUAGES.contains(settingsValues.mLocale.getLanguage())
                    && !OPEN_SINGLE_QUOTE.matcher(text).find()) return false; // "l'" + "homme"
        }
        if (text.isEmpty()) return false;
        final int last = text.codePointBefore(text.length());
        if (last == '-' && Character.isDigit(spoken.codePointAt(0))) return false; // it may be a minus
        if ("-\u2013\u2014".indexOf(last) >= 0) // a dash between words, not "10–20"
            return text.length() == 1 || Character.isWhitespace(text.charAt(text.length() - 2));
        final int type = Character.getType(last);
        return Character.isLetterOrDigit(last) || settingsValues.isUsuallyFollowedBySpace(last)
                || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK // part of a letter
                || type == Character.OTHER_NUMBER || "%\u2030\u00B0\u2026\u060C\u061B\u061F\u0964\u0965".indexOf(last) >= 0
                || StringUtils.mightBeEmoji(last) && StringUtilsKt.isEmoji(StringUtilsKt.getLastGrapheme(text));
    }

    /** {@code text} with the capitals that typing it here gives; {@code afterSpace}: a space will stand before it. */
    private String withCapitals(final String text, final SettingsValues settingsValues, final boolean afterSpace) {
        final EditorInfo ei = getCurrentInputEditorInfo();
        if (!settingsValues.mAutoCap || ei == null) return text;
        final java.util.Locale locale = settingsValues.mLocale;
        final int inputType = settingsValues.capsInputType(ei.inputType);
        final int caps = mConnection.getCursorCapsMode(inputType, settingsValues.mSpacingAndPunctuations, afterSpace);
        if ((caps & TextUtils.CAP_MODE_CHARACTERS) != 0) return text.toUpperCase(locale);
        final boolean names = (inputType & TextUtils.CAP_MODE_WORDS) != 0;
        final StringBuilder result = new StringBuilder();
        for (final String word : text.split("(?<=\\s)")) { // each with the space behind it
            final boolean capital = result.length() == 0 ? caps != 0 : names;
            // a word with capitals of its own stays ("iPhone")
            result.append(capital && word.equals(word.toLowerCase(locale)) ? StringUtils.capitalizeFirstCodePoint(word, locale) : word);
        }
        return result.toString();
    }

    /**
     * Fork, stage 135: a word that is still being typed, or that was taken up again by a tap into it, stays as it is shown: no
     * automatic correction, no space, nothing learned, and the cursor stays where it is, in the middle of the word too. For a
     * window that writes at the cursor. False while a gesture is still being worked out.
     */
    public boolean endWordAsShown() {
        if (hasPendingBatchInput()) return false;
        if (mWordComposer.isComposingWord()) {
            mConnection.beginBatchEdit();
            mConnection.finishComposingText();
            mConnection.endBatchEdit();
            resetComposingState(true);
        }
        return true;
    }

    /** Fork, stage 135: a cursor in the middle of a word goes to its end, where a text can be put in. */
    public void leaveWord() {
        final int cursor = getCursor();
        final CharSequence before = mConnection.getTextBeforeCursor(3, 0);
        if (cursor < 0 || TextUtils.isEmpty(before) || !Settings.getValues().mSpacingAndPunctuations.mCurrentLanguageHasSpaces) return;
        // an apostrophe belongs to the word between two letters only ("geht's"), at its beginning or end it is a quote
        final int last = before.length() - 1;
        final int inside = isApostrophe(before.charAt(last)) ? last : before.length();
        if (inside == 0 || isApostrophe(before.charAt(inside - 1)) || !isWordLetter(Character.codePointBefore(before, inside))) return;
        final String rest = wordLettersBehindCursor();
        int letters = rest.length();
        while (letters > 0 && isApostrophe(rest.charAt(letters - 1))) letters--;
        if (letters > 0) mConnection.setSelection(cursor + letters, cursor + letters);
    }

    /** Fork, stage 135: the text did not go in: the cursor goes back from the end of the word to where the user had it. */
    public void returnToWord(final int position) {
        if (position >= 0 && getCursor() > position) mConnection.setSelection(position, position);
    }

    /** Fork, stage 135: where the cursor is as far as the keyboard knows, -1 when something is selected or it does not know. */
    public int getCursor() {
        return mConnection.hasSelection() ? -1 : mConnection.getExpectedSelectionStart();
    }

    /**
     * Fork, stage 135: whether the cursor is at {@code position}. Where the keyboard does not think so, the field is asked itself: a
     * delete among late reports looks like a cursor the user moved, until the last of them has arrived.
     */
    public boolean isCursorAt(final int position) {
        return position >= 0 && (getCursor() == position || mConnection.readEditorCursor() == position);
    }

    /** Fork, stage 135: looks for a cursor the keyboard does not know, also in an app that reports none. */
    public void findCursor() {
        if (findCursorAgain() || mReportedSelectionStart >= 0) return;
        mConnection.tryFixIncorrectCursorPosition();
    }

    /**
     * Replaces a typed command right before the cursor after a tap on its chip (an empty
     * replacement deletes it). A word still being composed is first left as it is shown, without
     * autocorrection and without learning; then the same single-commit guarantees as for generated
     * text apply. Unlike generated text this does not stop learning for the rest of the session:
     * the user typed everything around the command.
     */
    public ApplyOutcome replaceCommandText(final String expected, final String replacement, final int position) {
        return replaceCommandText(expected, replacement, position, false);
    }

    /**
     * Same as {@link #replaceCommandText(String, String, int)}; with {@code generated} the replacement
     * is generated text (an AI answer of `@ki`, stage 24f) and stops learning for the rest of the
     * session like {@link #applyGeneratedText}.
     */
    public ApplyOutcome replaceCommandText(final String expected, final String replacement, final int position,
            final boolean generated) {
        if (mInputLogicHandler.hasPendingBatchInput()) return ApplyOutcome.REJECTED;
        // a chip built before the last keystroke: refuse before touching the word being typed
        if (expected.isEmpty() || position != mConnection.getExpectedSelectionStart() || mConnection.hasSelection())
            return ApplyOutcome.REJECTED;
        final CharSequence cached = mConnection.getTextBeforeCursor(expected.length(), 0);
        if (cached == null || !TextUtils.equals(expected, cached.toString())) return ApplyOutcome.REJECTED;
        if (mWordComposer.isComposingWord()) {
            if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) return ApplyOutcome.REJECTED;
            endWordAsShown();
        }
        return applyGenerated(() -> mConnection.replaceTextBeforeCursorIfUnchanged(expected, replacement, position), generated);
    }

    /**
     * Fork, stages 104/105: whether the sentence check may run or apply its result now: nothing composed or selected, no
     * gesture pending, and the automatic correction of the last word can no longer be taken back with Backspace (that one
     * comes first; the next word end checks again).
     */
    public boolean mayCheckRetro() {
        return mayCheckRetro(Constants.NOT_A_CODE);
    }

    public boolean mayCheckRetro(final int codePoint) {
        if (mWordComposer.isComposingWord() || mConnection.hasSelection() || mInputLogicHandler.hasPendingBatchInput()) return false;
        if (codePoint == Constants.CODE_ENTER) return true;
        return !(mLastComposedWord.canRevertCommit() && Settings.getValues().mBackspaceRevertsAutocorrect);
    }

    /**
     * Fork, review N3: whether a Backspace now takes back the last sentence edit ({@code sentenceEdit}) or the automatic
     * correction of the last word to {@code committed}, right before the cursor. The undo chip sends its Backspace only then;
     * anywhere else that Backspace would delete the character before the cursor.
     */
    public boolean canTakeBackCorrection(final boolean sentenceEdit, final String committed) {
        if (!Settings.getValues().mBackspaceRevertsAutocorrect) return false;
        if (mWordComposer.isComposingWord() || mConnection.hasSelection() || mInputLogicHandler.hasPendingBatchInput()) return false;
        if (sentenceEdit) return mRetroCorrections.canRevertHere();
        // a sentence edit still open would be taken back first
        if (mRetroCorrections.canRevert() || !mLastComposedWord.canRevertCommit()
                || !TextUtils.equals(committed, mLastComposedWord.mCommittedWord)) return false;
        // exactly the corrected word and its separator before the cursor; unlike revertTargetIsBeforeCursor, a text
        // that cannot be read or is too short is no match
        final String expected = mLastComposedWord.mCommittedWord.toString() + mLastComposedWord.mSeparatorString;
        final CharSequence before = mConnection.getTextBeforeCursor(expected.length(), 0);
        return before != null && TextUtils.equals(expected, before);
    }

    /**
     * Fork, stages 104/105: replaces the text before the cursor from [position - expected.length] for the sentence check, only
     * while the editor still shows [expected] there (RichInputConnection#replaceTextBeforeCursorIfUnchanged). The space state
     * and the last committed word stay as they are; the field watcher of stage 49 does not take the change for the user's.
     */
    public ApplyOutcome applyRetroEdit(final String expected, final String replacement, final int position) {
        if (mWordComposer.isComposingWord() || mInputLogicHandler.hasPendingBatchInput()) return ApplyOutcome.REJECTED;
        final ApplyOutcome outcome = mConnection.replaceTextBeforeCursorIfUnchanged(expected, replacement, position);
        if (outcome != ApplyOutcome.REJECTED) {
            // review of 104/105 (M1): a private value after the cursor moves with the changed length
            mPrivateRanges.edited(position - expected.length(), position, replacement.length(), mPrivateEditor);
            mRetroEditedThisKey = true;
            // the field watcher of stage 49 forgets its reference (and own edits not yet learned): the keyboard's change is no
            // correction of the user
            mFieldCorrections.untrusted();
        }
        return outcome;
    }

    /** Fork, stages 104/105: whether field positions [from, to) touch a private text (stages 44/45). */
    public boolean retroTouchesPrivateText(final int from, final int to) {
        return mPrivateRanges.touches(from, to, mPrivateEditor);
    }

    /** Fork, stages 104/105: runs [work] on the suggestion thread (after the suggestions already asked for). */
    public void postToSuggestionThread(final Runnable work) {
        mInputLogicHandler.mNonUIThreadHandler.post(work);
    }

    /** minSdk 21: no java.util.function. */
    private interface GeneratedCommit { ApplyOutcome run(); }

    private ApplyOutcome applyGenerated(final GeneratedCommit commit, final boolean suppressHistory) {
        if (hasActiveComposition()) return ApplyOutcome.REJECTED;
        final boolean previouslySuppressed = mAgentHistorySuppressed;
        if (suppressHistory) mAgentHistorySuppressed = true;
        mLatinIME.mHandler.cancelResumeSuggestions();
        mLatinIME.mHandler.cancelUpdateSuggestionStrip();
        mLateSuggestions = null; // fork, stage 126
        final ApplyOutcome outcome = commit.run();
        if (outcome == ApplyOutcome.REJECTED) {
            mAgentHistorySuppressed = previouslySuppressed;
            return outcome;
        }
        mFieldCorrections.untrusted(); // fork, stage 49: inserted text is never a correction of the user
        resetComposingState(true);
        mInputLogicHandler.reset();
        mEnteredText = null;
        mWordBeingCorrectedByCursor = null;
        mDeleteCount = 0;
        mSpaceState = SpaceState.NONE;
        mRecapitalizeStatus.disable();
        cancelDoubleSpacePeriodCountdown();
        mSuggestedWords = SuggestedWords.getEmptyInstance();
        mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
        GestureDataGatheringKt.useBackgroundGathering = false;
        BackgroundGatheringCache.INSTANCE.clear();
        return outcome;
    }
    private long mLastKeyTime;
    // todo: this is not used, so either remove it or do something with it
    public final TreeSet<Long> mCurrentlyPressedHardwareKeys = new TreeSet<>();

    // Keeps track of most recently inserted text (multi-character key) for reverting
    private String mEnteredText;

    // TODO: This boolean is persistent state and causes large side effects at unexpected times.
    // Find a way to remove it for readability.
    private boolean mIsAutoCorrectionIndicatorOn;
    private long mDoubleSpacePeriodCountdownStart;

    // The word being corrected while the cursor is in the middle of the word.
    // Note: This does not have a composing span, so it must be handled separately.
    private String mWordBeingCorrectedByCursor = null;

    private boolean mJustRevertedACommit = false;

    private long mCursorMoveExpectedUntil = 0L;

    /**
     * Create a new instance of the input logic.
     * @param latinIME the instance of the parent LatinIME. We should remove this when we can.
     * @param suggestionStripViewAccessor an object to access the suggestion strip view.
     * @param dictionaryFacilitator facilitator for getting suggestions and updating user history
     * dictionary.
     */
    public InputLogic(final LatinIME latinIME,
            final SuggestionStripViewAccessor suggestionStripViewAccessor,
            final DictionaryFacilitator dictionaryFacilitator) {
        mLatinIME = latinIME;
        mSuggestionStripViewAccessor = suggestionStripViewAccessor;
        mWordComposer = new WordComposer();
        mConnection = new RichInputConnection(latinIME);
        mInputLogicHandler = new InputLogicHandler(mLatinIME.mHandler, this);
        mSuggest = new Suggest(dictionaryFacilitator);
        mDictionaryFacilitator = dictionaryFacilitator;
    }

    /**
     * Initializes the input logic for input in an editor.
     * <p>
     * Call this when input starts or restarts in some editor (typically, in onStartInputView).
     *
     * @param combiningSpec the combining spec string for this subtype (from extra value)
     * @param settingsValues the current settings values
     */
    public void startInput(final String combiningSpec, final SettingsValues settingsValues) {
        mEnteredText = null;
        mWordBeingCorrectedByCursor = null;
        mTypedWordFirst.clear(); // fork, stage 48
        mWordBeforeDelete.clear(); // fork, stage 96
        mFieldCorrections.start(); // fork, stage 49
        mRetroCorrections.fieldStarted(); // fork, stages 104/105
        mLateSuggestions = null; // fork, stage 126
        mConnection.onStartInput();
        if (!mWordComposer.getTypedWord().isEmpty()) {
            // For messaging apps that offer send button, the IME does not get the opportunity
            // to capture the last word. This block should capture those uncommitted words.
            // The timestamp at which it is captured is not accurate but close enough.
            StatsUtils.onWordCommitUserTyped(mWordComposer.getTypedWord(), mWordComposer.isBatchMode());
        }
        mWordComposer.restartCombining(combiningSpec);
        resetComposingState(true /* alsoResetLastComposedWord */);
        mDeleteCount = 0;
        mSpaceState = SpaceState.NONE;
        mRecapitalizeStatus.disable(); // Do not perform recapitalize until the cursor is moved once
        mCurrentlyPressedHardwareKeys.clear();
        mSuggestedWords = SuggestedWords.getEmptyInstance();
        // In some cases (e.g. after rotation of the device, or when scrolling the text before bringing up keyboard)
        // editorInfo.initialSelStart is not the actual cursor position, so we try using some heuristics to find the correct position.
        mConnection.tryFixIncorrectCursorPosition();
        cancelDoubleSpacePeriodCountdown();
        mInputLogicHandler.reset();
        mConnection.requestCursorUpdates(true, true);
        helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.reset();
        setInlineEmojiSearchAction(false);
    }

    /**
     * Call this when the subtype changes.
     * @param combiningSpec the spec string for the combining rules
     * @param settingsValues the current settings values
     */
    public void onSubtypeChanged(final String combiningSpec, final SettingsValues settingsValues) {
        finishInput();
        startInput(combiningSpec, settingsValues);
    }

    /**
     * Call this when the orientation changes.
     * @param settingsValues the current values of the settings.
     */
    public void onOrientationChange(final SettingsValues settingsValues) {
        // If !isComposingWord, #commitTyped() is a no-op, but still, it's better to avoid
        // the useless IPC of {begin,end}BatchEdit.
        if (mWordComposer.isComposingWord()) {
            mConnection.beginBatchEdit();
            // If we had a composition in progress, we need to commit the word so that the
            // suggestionsSpan will be added. This will allow resuming on the same suggestions
            // after rotation is finished.
            commitTyped(settingsValues, LastComposedWord.NOT_A_SEPARATOR);
            mConnection.endBatchEdit();
        }
    }

    /**
     * Clean up the input logic after input is finished.
     */
    public void finishInput() {
        if (mWordComposer.isComposingWord()) {
            mConnection.finishComposingText();
            StatsUtils.onWordCommitUserTyped(mWordComposer.getTypedWord(), mWordComposer.isBatchMode());
        }
        resetComposingState(true);
        mInputLogicHandler.reset();
        mLateSuggestions = null; // fork, stage 126
        mSpaceState = SpaceState.NONE;
    }

    /**
     * React to a string input.
     * <p>
     * This is triggered by keys that input many characters at once, like the ".com" key or
     * some additional keys for example.
     *
     * @param settingsValues the current values of the settings.
     * @param event the input event containing the data.
     * @return the complete transaction object
     */
    public InputTransaction onTextInput(SettingsValues settingsValues, Event event, CapsMode keyboardCapsMode, LatinIME.UIHandler handler) {
        mLatinIME.invalidateAgentEditor();
        restoreComposition();
        String rawText = event.getTextToCommit().toString();
        InputTransaction inputTransaction = new InputTransaction(settingsValues, event,
                SystemClock.uptimeMillis(), mSpaceState,
                getActualCapsMode(settingsValues, keyboardCapsMode));
        mConnection.beginBatchEdit();
        final int privateSelStart = mConnection.getExpectedSelectionStart(), privateSelEnd = mConnection.getExpectedSelectionEnd(); // fork (B4)
        privateTextBeforeEdit(privateSelStart, privateSelEnd); // fork, third review 44/45
        if (GestureDataGatheringKt.useBackgroundGathering && mConnection.hasSelection())
            BackgroundGatheringCache.INSTANCE.onEditSelection(mConnection.getSelectedText(0), mConnection.getTextBeforeCursor(40, 0), mConnection.getTextAfterCursor(40, 0));
        if (mWordComposer.isComposingWord()) {
            if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) {
                if (GestureDataGatheringKt.useBackgroundGathering)
                    BackgroundGatheringCache.INSTANCE.onEditWord(mWordComposer.getTypedWord());

                // stop composing, otherwise the text will end up at the end of the current word
                mConnection.finishComposingText();
                resetComposingState(false);
            } else {
                commitCurrentAutoCorrection(settingsValues, rawText, handler);
                addToHistoryIfEmoji(rawText, settingsValues); // add emoji after committing text
            }
        } else {
            addToHistoryIfEmoji(rawText, settingsValues); // add emoji before resetting, otherwise lastComposedWord is empty
            resetComposingState(true /* alsoResetLastComposedWord */);
        }
        handler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_TYPING);
        final String text = performSpecificTldProcessingOnTextInput(rawText);
        if (SpaceState.PHANTOM == mSpaceState) {
            insertAutomaticSpaceIfOptionsAndTextAllow(settingsValues);
        }
        mConnection.commitText(text, 1);
        StatsUtils.onWordCommitUserTyped(mEnteredText, mWordComposer.isBatchMode());
        privateTextEdited(privateSelStart, privateSelEnd, mConnection.getExpectedSelectionStart()); // fork (B4): moves private texts after it
        mConnection.endBatchEdit();
        // Space state must be updated before calling updateShiftState
        mSpaceState = SpaceState.NONE;
        mEnteredText = text;
        mWordBeingCorrectedByCursor = null;
        mFieldCorrections.untrusted(); // fork, stage 49: inserted or pasted text is not learned
        inputTransaction.setDidAffectContents();
        inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
        return inputTransaction;
    }

    /**
     * A suggestion was picked from the suggestion strip.
     * @param settingsValues the current values of the settings.
     * @param suggestionInfo the suggestion info.
     * @param keyboardCapsMode the shift state of the keyboard, as returned by
     *     {@link helium314.keyboard.keyboard.KeyboardSwitcher#getKeyboardCapsMode()}
     * @return the complete transaction object
     */
    // Called from {@link SuggestionStripView} through the {@link SuggestionStripView#Listener}
    // interface
    public InputTransaction onPickSuggestionManually(SettingsValues settingsValues, SuggestedWordInfo suggestionInfo,
            CapsMode keyboardCapsMode, String currentKeyboardScript, LatinIME.UIHandler handler) {
        mLatinIME.invalidateAgentEditor();
        mFieldCorrections.ownEdit(mConnection.getExpectedSelectionStart()); // fork, stage 49 review N1: the user's pick
        restoreComposition();
        if (isInlineEmojiSearchAction() && suggestionInfo.isEmoji()) { // fork, stage 117: a word replaces a word, not the colon
            deleteTextReplacedByEmoji();
        } else if (!composeTouchedWordForPick(settingsValues, currentKeyboardScript)) {
            return new InputTransaction(settingsValues, Event.createSuggestionPickedEvent(suggestionInfo),
                    SystemClock.uptimeMillis(), mSpaceState, keyboardCapsMode);
        }

        SuggestedWords suggestedWords = mSuggestedWords;
        String suggestion = suggestionInfo.mWord;
        // If this is a punctuation picked from the suggestion strip, pass it to onCodeInput
        if (suggestion.length() == 1 && suggestedWords.isPunctuationSuggestions()) {
            // We still want to log a suggestion click.
            StatsUtils.onPickSuggestionManually(mSuggestedWords, suggestionInfo, mDictionaryFacilitator);
            // Word separators are suggested before the user inputs something.
            // Rely on onCodeInput to do the complicated swapping/stripping logic consistently.
            Event event = Event.createPunctuationSuggestionPickedEvent(suggestionInfo);
            return onCodeInput(settingsValues, event, keyboardCapsMode, currentKeyboardScript, handler);
        }
        if (GestureDataGatheringKt.useBackgroundGathering) {
            if (mWordComposer.isBatchMode())
                // should only happen selecting different suggestion for gesture typed word
                BackgroundGatheringCache.INSTANCE.onPickSuggestionAfterGesturing(suggestionInfo, mWordComposer.getTypedWord());
            else
                BackgroundGatheringCache.INSTANCE.onPickSuggestion(suggestionInfo, mWordComposer.getTypedWord());
        }

        Event event = Event.createSuggestionPickedEvent(suggestionInfo);
        InputTransaction inputTransaction = new InputTransaction(settingsValues, event,
            SystemClock.uptimeMillis(), mSpaceState, keyboardCapsMode);
        // Manual pick affects the contents of the editor, so we take note of this. It's important
        // for the sequence of language switching.
        inputTransaction.setDidAffectContents();
        mConnection.beginBatchEdit();
        if (SpaceState.PHANTOM == mSpaceState && suggestion.length() > 0
                // In the batch input mode, a manually picked suggested word should just replace
                // the current batch input text and there is no need for a phantom space.
                && !mWordComposer.isBatchMode()
                // fork, stage 135: a swiped word that a dictation has ended and that was taken up again is replaced as well
                && !mWordComposer.isComposingWord()
                // when a commit was reverted and user chose a different suggestion, we don't want
                // to insert a space before the picked word
                && !mJustRevertedACommit) {
            final int firstChar = Character.codePointAt(suggestion, 0);
            if (!settingsValues.isWordSeparator(firstChar)
                    || settingsValues.isUsuallyPrecededBySpace(firstChar)) {
                insertAutomaticSpaceIfOptionsAndTextAllow(settingsValues);
            }
        }
        mJustRevertedACommit = false;

        // TODO: We should not need the following branch. We should be able to take the same
        // code path as for other kinds, use commitChosenWord, and do everything normally. We will
        // however need to reset the suggestion strip right away, because we know we can't take
        // the risk of calling commitCompletion twice because we don't know how the app will react.
        if (suggestionInfo.isKindOf(SuggestedWordInfo.KIND_APP_DEFINED)) {
            mSuggestedWords = SuggestedWords.getEmptyInstance();
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
            inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
            resetComposingState(true /* alsoResetLastComposedWord */);
            mConnection.commitCompletion(suggestionInfo.mApplicationSpecifiedCompletionInfo);
            mConnection.endBatchEdit();
            return inputTransaction;
        }

        // fork, stage 20b: a word picked instead of the tap-typed one confirms "typed -> meant"
        final String typedBeforePick = mWordComposer.isComposingWord() && !mWordComposer.isBatchMode()
                && !mWordComposer.isResumed() && !suggestionInfo.isEmoji() ? mWordComposer.getTypedWord() : null;
        // stage 48: picking the typed form of a corrected word undoes the correction like backspace would
        final String undoneCorrection = mTypedWordFirst.correctionUndoneBy(suggestion, mWordComposer.getTypedWord(),
                mWordComposer.isResumed());
        keepAsWritten(mWordComposer.getTypedWord()); // fork, stage 136
        if (suggestionInfo.isEmoji()) // with the word it takes the place of
            helium314.keyboard.agent.EmojiMemory.picked(mLatinIME, suggestion, settingsValues,
                    mWordComposer.getTypedWord(), () -> writtenBeforeEmoji(mWordComposer.getTypedWord()));
        commitChosenWord(settingsValues, suggestion, LastComposedWord.COMMIT_TYPE_MANUAL_PICK, LastComposedWord.NOT_A_SEPARATOR);
        mConnection.endBatchEdit();
        if (undoneCorrection != null) {
            // (stage 46, second review: the picked typed word ends at the cursor)
            final int pickedCursor = mConnection.hasSelection() ? -1 : mConnection.getExpectedSelectionStart();
            mTypedWordFirst.rejectedAt(pickedCursor - suggestion.length(), suggestion, undoneCorrection);
            helium314.keyboard.agent.RejectedCorrections.remember(mLatinIME, suggestion, undoneCorrection, settingsValues,
                    pickedCursor < suggestion.length() ? -1 : pickedCursor - suggestion.length());
            helium314.keyboard.agent.TypoMemory.forget(mLatinIME, suggestion, undoneCorrection);
        }
        // fork, stage 130: a word picked as it was typed keeps its case in this field
        if (typedBeforePick != null && typedBeforePick.equals(suggestion))
            helium314.keyboard.agent.RetroCorrections.caseUndone(suggestion, StringUtils.capitalizeFirstCodePoint(suggestion, java.util.Locale.GERMAN));
        if (typedBeforePick != null) {
            final NgramContext context = mLastComposedWord.mNgramContext;
            final CharSequence previous = context != null && context.getPrevWordCount() >= 1
                    && !context.isNthPrevWordBeginningOfSentence(1) ? context.getNthPrevWord(1) : null;
            helium314.keyboard.agent.TypoMemory.confirm(mLatinIME, typedBeforePick, suggestion,
                    previous == null ? null : previous.toString(), settingsValues);
        }
        // Don't allow cancellation of manual pick
        mLastComposedWord.deactivate();

        if (suggestionInfo.isEmoji()) {
            RecentEmojis.addUnlessIncognito(suggestion, settingsValues); // fork, stage 118
            helium314.keyboard.agent.EmojiSuggestions.recordEmojiPicked(suggestion, settingsValues);
        }

        // Space state must be updated before calling updateShiftState
        if (settingsValues.mAutospaceAfterSuggestion)
            mSpaceState = SpaceState.PHANTOM;
        inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
        setInlineEmojiSearchAction(false);

        // If we're not showing the "Touch again to save", then update the suggestion strip.
        // That's going to be predictions (or punctuation suggestions), so INPUT_STYLE_NONE.
        handler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_NONE);

        StatsUtils.onPickSuggestionManually(mSuggestedWords, suggestionInfo, mDictionaryFacilitator);
        StatsUtils.onWordCommitSuggestionPickedManually(suggestionInfo.mWord, mWordComposer.isBatchMode());
        return inputTransaction;
    }

    /** indicates that the next selection update is expected to be a cursor move (though not needed for arrow keys) */
    public void setExpectCursorMove() {
        mCursorMoveExpectedUntil = SystemClock.elapsedRealtime() + 500;
    }

    private boolean mightBeExpectedCursorMove() {
        boolean isMove = mCursorMoveExpectedUntil > SystemClock.elapsedRealtime();
        mCursorMoveExpectedUntil = 0L;
        return isMove;
    }

    /**
     * Consider an update to the cursor position. Evaluate whether this update has happened as
     * part of normal typing or whether it was an explicit cursor move by the user. In any case,
     * do the necessary adjustments.
     * @param oldSelStart old selection start
     * @param oldSelEnd old selection end
     * @param newSelStart new selection start
     * @param newSelEnd new selection end
     * @param settingsValues the current values of the settings.
     * @return whether the cursor has moved as a result of user interaction.
     */
    public boolean onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart,
             int newSelEnd, int composingSpanStart, int composingSpanEnd, SettingsValues settingsValues) {
        selectionReported(newSelStart, newSelEnd);
        boolean expectCursorMove = mightBeExpectedCursorMove(); // reset the timer
        if (mConnection.isBelatedExpectedUpdate(oldSelStart, newSelStart, oldSelEnd, newSelEnd, composingSpanStart, composingSpanEnd)) {
            // return whether we expect a user-initiated explicit cursor move (i.e. not as result of other input, but e.g. space swipe)
            // note that arrow keys are not considered, because for them isBelatedExpectedUpdate returns false
            return expectCursorMove;
        }

        // if all text is gone, we treat it like onStartInput
        if (GestureDataGatheringKt.useBackgroundGathering && newSelStart == 0 && newSelEnd == 0 && !mConnection.hasTextAfterCursor())
            BackgroundGatheringCache.saveOrClear(mLatinIME);

        // TODO: the following is probably better done in resetEntireInputState().
        // it should only happen when the cursor moved, and the very purpose of the
        // test below is to narrow down whether this happened or not. Likewise with
        // the call to updateShiftState.
        // We set this to NONE because after a cursor move, we don't want the space
        // state-related special processing to kick in.
        mSpaceState = SpaceState.NONE;

        final boolean selectionChangedOrSafeToReset =
                oldSelStart != newSelStart || oldSelEnd != newSelEnd // selection changed
                || !mWordComposer.isComposingWord(); // safe to reset
        final boolean hasOrHadSelection = (oldSelStart != oldSelEnd || newSelStart != newSelEnd);
        final int moveAmount = newSelStart - oldSelStart;
        // As an added small gift from the framework, it happens upon rotation when there
        // is a selection that we get a wrong cursor position delivered to startInput() that
        // does not get reflected in the oldSel{Start,End} parameters to the next call to
        // onUpdateSelection. In this case, we may have set a composition, and when we're here
        // we realize we shouldn't have. In theory, in this case, selectionChangedOrSafeToReset
        // should be true, but that is if the framework had taken that wrong cursor position
        // into account, which means we have to reset the entire composing state whenever there
        // is or was a selection regardless of whether it changed or not.
        if (hasOrHadSelection || !settingsValues.needsToLookupSuggestions()
                || (selectionChangedOrSafeToReset
                        && !mWordComposer.moveCursorByAndReturnIfInsideComposingWord(moveAmount))) {
            // If we are composing a word and moving the cursor, we would want to set a
            // suggestion span for recorrection to work correctly. Unfortunately, that
            // would involve the keyboard committing some new text, which would move the
            // cursor back to where it was. Latin IME could then fix the position of the cursor
            // again, but the asynchronous nature of the calls results in this wreaking havoc
            // with selection on double tap and the like.
            // Another option would be to send suggestions each time we set the composing
            // text, but that is probably too expensive to do, so we decided to leave things
            // as is.
            // Also, we're posting a resume suggestions message, and this will update the
            // suggestions strip in a few milliseconds, so if we cleared the suggestion strip here
            // we'd have the suggestion strip noticeably janky. To avoid that, we don't clear
            // it here, which means we'll keep outdated suggestions for a split second but the
            // visual result is better.
            resetEntireInputState(newSelStart, newSelEnd, false /* clearSuggestionStrip */);
            // If the user is in the middle of correcting a word, we should learn it before moving
            // the cursor away.
            if (!TextUtils.isEmpty(mWordBeingCorrectedByCursor)) {
                performAdditionToUserHistoryDictionary(settingsValues, mWordBeingCorrectedByCursor,
                        NgramContext.EMPTY_PREV_WORDS_INFO, true);
            }
        } else {
            // resetEntireInputState calls resetCachesUponCursorMove, but forcing the
            // composition to end. But in all cases where we don't reset the entire input
            // state, we still want to tell the rich input connection about the new cursor
            // position so that it can update its caches.
            mConnection.resetCachesUponCursorMoveAndReturnSuccess(
                    newSelStart, newSelEnd, false /* shouldFinishComposition */);
            mCompositionDoubtful = mWordComposer.isComposingWord(); // fork, stage 114
        }

        // fork, stage 96: a cursor that left the word (or a selection) ends the deleting at it
        mWordBeforeDelete.cursorMovedTo(newSelStart != newSelEnd ? -1 : newSelStart);
        mRetroCorrections.cursorMoved(); // fork, stages 104/105: a move of the user ends the chance to take a correction back
        helium314.keyboard.agent.CorrectionUndoChip.clear(); // fork, review N3: and with it the undo chip
        // fork, stage 49: the user moved the cursor, maybe after changing a word earlier in the field
        // (review M1: not inside a composing word, a half-typed word is no state of the field)
        mFieldCorrections.checkpoint(mLatinIME, mConnection, settingsValues, mDictionaryFacilitator, mAgentHistorySuppressed, false,
                mWordComposer.isComposingWord(), null, null);
        // The cursor has been moved : we now accept to perform recapitalization
        mRecapitalizeStatus.enable();
        // We moved the cursor. If we are touching a word, we need to resume suggestion.
        mLatinIME.mHandler.postResumeSuggestions(true /* shouldDelay */);
        // Stop the last recapitalization, if started.
        mRecapitalizeStatus.stop();
        mWordBeingCorrectedByCursor = null;
        return true;
    }

    /**
     * fork, stage 49 second review: a cursor move the keyboard makes itself (space bar swipe) comes
     * back as an expected selection update, which returns before the checkpoint in onUpdateSelection.
     * Called right before such a move.
     */
    public void checkpointFieldCorrectionsBeforeOwnCursorMove(final SettingsValues settingsValues) {
        mRetroCorrections.cursorMoved(); // fork, stages 104/105: the keyboard's own cursor move (space bar) ends the take-back too
        helium314.keyboard.agent.CorrectionUndoChip.clear(); // fork, review N3: and with it the undo chip
        mFieldCorrections.checkpoint(mLatinIME, mConnection, settingsValues, mDictionaryFacilitator, mAgentHistorySuppressed, false,
                mWordComposer.isComposingWord(), null, null);
    }

    public boolean moveCursorByAndReturnIfInsideComposingWord(int distance) {
        return mWordComposer.moveCursorByAndReturnIfInsideComposingWord(distance);
    }

    /**
     * React to a code input. It may be a code point to insert, or a symbolic value that influences
     * the keyboard behavior.
     * <p>
     * Typically, this is called whenever a key is pressed on the software keyboard. This is not
     * the entry point for gesture input; see the onBatchInput* family of functions for this.
     *
     * @param settingsValues the current settings values.
     * @param event the event to handle.
     * @param keyboardCapsMode the current shift mode of the keyboard, as returned by
     *     {@link helium314.keyboard.keyboard.KeyboardSwitcher#getKeyboardCapsMode()}
     * @return the complete transaction object
     */
    public InputTransaction onCodeInput(SettingsValues settingsValues, @NonNull Event event,
            CapsMode keyboardCapsMode, String currentKeyboardScript, LatinIME.UIHandler handler) {
        mLatinIME.invalidateAgentEditor();
        restoreComposition();
        if (mConnection.hasSelection()) mFieldCorrections.untrusted(); // fork, stage 49: typing over a selection
        else if (event.getCodePoint() > 0 || event.getKeyCode() == KeyCode.DELETE) // stage 49 review N1: the user's own edit
            mFieldCorrections.ownEdit(mConnection.getExpectedSelectionStart());
        mWordBeingCorrectedByCursor = null;
        mJustRevertedACommit = false;

        if (GestureDataGatheringKt.useBackgroundGathering && mConnection.hasSelection())
            BackgroundGatheringCache.INSTANCE.onEditSelection(mConnection.getSelectedText(0), mConnection.getTextBeforeCursor(40, 0), mConnection.getTextAfterCursor(40, 0));
        if (GestureDataGatheringKt.useBackgroundGathering && mWordComposer.isComposingWord() && mWordComposer.isCursorFrontOrMiddleOfComposingWord())
            BackgroundGatheringCache.INSTANCE.onEditWord(mWordComposer.getTypedWord());

        mWordNotToLearn = isInSecret(settingsValues) || mWordComposer.isComposingWord() && mWordNotToLearn; // fork, stage 136
        Event processedEvent = mWordComposer.processEvent(event);
        InputTransaction inputTransaction = new InputTransaction(settingsValues,
                processedEvent, SystemClock.uptimeMillis(), mSpaceState,
                getActualCapsMode(settingsValues, keyboardCapsMode));
        final int eventKeyCode = processedEvent.getKeyCode();
        final boolean isNonEditingKey = eventKeyCode == KeyCode.SHIFT || eventKeyCode == KeyCode.CAPS_LOCK
                || eventKeyCode == KeyCode.SYMBOL || eventKeyCode == KeyCode.ALPHA || eventKeyCode == KeyCode.SYMBOL_ALPHA;
        if (!isNonEditingKey) {
            mLastKeyWasDelete = eventKeyCode == KeyCode.DELETE; // fork, stage 94
            if (!mLastKeyWasDelete) mWordBeforeDelete.clear(); // fork, stage 96: any other editing key ends the deleting
            helium314.keyboard.agent.CorrectionUndoChip.clear();
        }
        if (processedEvent.getKeyCode() != KeyCode.DELETE
                || inputTransaction.getTimestamp() > mLastKeyTime + Constants.LONG_PRESS_MILLISECONDS) {
            mDeleteCount = 0;
        }
        mLastKeyTime = inputTransaction.getTimestamp();
        mConnection.beginBatchEdit();
        mCodeInputBatchOpen = true; // fork, stage 84
        mNeutralStripPending = false;
        final int privateSelStart = mConnection.getExpectedSelectionStart(), privateSelEnd = mConnection.getExpectedSelectionEnd(); // fork (B4)
        mRetroEditedThisKey = false; // fork, stages 104/105
        if (!processedEvent.isFunctionalKeyEvent() || processedEvent.getKeyCode() == KeyCode.DELETE)
            privateTextBeforeEdit(privateSelStart, privateSelEnd); // fork, third review 44/45
        if (!mWordComposer.isComposingWord()) {
            // TODO: is this useful? It doesn't look like it should be done here, but rather after
            // a word is committed.
            mIsAutoCorrectionIndicatorOn = false;
        }

        // TODO: Consolidate the double-space period timer, mLastKeyTime, and the space state.
        if (processedEvent.getCodePoint() != Constants.CODE_SPACE) {
            cancelDoubleSpacePeriodCountdown();
        }

        Event currentEvent = processedEvent;
        while (null != currentEvent) {
            if (currentEvent.isConsumed()) {
                handleConsumedEvent(currentEvent, inputTransaction);
            } else if (currentEvent.isFunctionalKeyEvent()) {
                handleFunctionalEvent(currentEvent, inputTransaction, currentKeyboardScript, handler);
            } else {
                handleNonFunctionalEvent(currentEvent, inputTransaction, handler);
            }
            currentEvent = currentEvent.getNextEvent();
            if (currentEvent != null) flushNeutralStrip(); // fork, stage 84: the next event sees the strip as before
        }
        // fork (B4, second review): typing or deleting before a private text moves it, deleting in it shortens it
        if ((!processedEvent.isFunctionalKeyEvent() || processedEvent.getKeyCode() == KeyCode.DELETE)
                && !mRetroEditedThisKey) // fork, stages 104/105: a revert of a sentence correction moved them already
            privateTextEdited(privateSelStart, privateSelEnd, mConnection.getExpectedSelectionStart());
        if (!inputTransaction.didAutoCorrect() && processedEvent.getKeyCode() != KeyCode.SHIFT
                && processedEvent.getKeyCode() != KeyCode.CAPS_LOCK
                && processedEvent.getKeyCode() != KeyCode.SYMBOL_ALPHA
                && processedEvent.getKeyCode() != KeyCode.ALPHA
                && processedEvent.getKeyCode() != KeyCode.SYMBOL)
            mLastComposedWord.deactivate();
        if (KeyCode.DELETE != processedEvent.getKeyCode()) {
            mEnteredText = null;
        }
        // fork, stages 104/105: the sentence check after a word end, its change in the same batch edit as the key
        mRetroCorrections.afterKey(mLatinIME, processedEvent.getCodePoint(), processedEvent.getKeyCode(), settingsValues);
        mConnection.endBatchEdit();
        // fork, stage 84: what the app shows waits for endBatchEdit, so everything that only the keyboard needs comes after it
        mCodeInputBatchOpen = false;
        flushNeutralStrip();
        // Try to record the word being corrected when the user enters a word character or
        // the backspace key. (Stage 84: after the batch edit, the two reads of the editor in it delayed the end of it.)
        if (!mConnection.hasSlowInputConnection() && !mWordComposer.isComposingWord()
                && (settingsValues.isWordCodePoint(processedEvent.getCodePoint())
                    || processedEvent.getKeyCode() == KeyCode.DELETE)
                ) {
            mWordBeingCorrectedByCursor = getWordAtCursor(settingsValues, currentKeyboardScript);
            // fork (B4, second review): decided now, not when it is learned at the next cursor position
            final int wordLength = mWordBeingCorrectedByCursor.length();
            if (wordLength > 0 && privateTextAtCursor(wordLength, wordLength)) mWordBeingCorrectedByCursor = null;
        }
        return inputTransaction;
    }

    /** Fork, stage 84: the neutral strip of a separator at once, or, inside the batch edit of a key, after it (see {@link #flushNeutralStrip}). */
    private void setNeutralStripAfterBatch() {
        if (mCodeInputBatchOpen) mNeutralStripPending = true;
        else mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
    }

    private void flushNeutralStrip() {
        if (!mNeutralStripPending) return;
        mNeutralStripPending = false;
        mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
    }

    public void onStartBatchInput(final SettingsValues settingsValues,
            final KeyboardSwitcher keyboardSwitcher, final LatinIME.UIHandler handler) {
        mLatinIME.invalidateAgentEditor();
        restoreComposition();
        mWordBeingCorrectedByCursor = null;
        mInputLogicHandler.onStartBatchInput();
        handler.showGesturePreviewAndSetSuggestions(SuggestedWords.getEmptyBatchInstance(), false);
        handler.cancelUpdateSuggestionStrip();
        ++mAutoCommitSequenceNumber;

        if (GestureDataGatheringKt.useBackgroundGathering && mConnection.hasSelection())
            BackgroundGatheringCache.INSTANCE.onEditSelection(mConnection.getSelectedText(0), mConnection.getTextBeforeCursor(40, 0), mConnection.getTextAfterCursor(40, 0));
        if (GestureDataGatheringKt.useBackgroundGathering && mWordComposer.isComposingWord() && mWordComposer.isCursorFrontOrMiddleOfComposingWord())
            BackgroundGatheringCache.INSTANCE.onEditWord(mWordComposer.getTypedWord());

        mConnection.beginBatchEdit();
        if (mWordComposer.isComposingWord()) {
            if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) {
                // If we are in the middle of a recorrection, we need to commit the recorrection
                // first so that we can insert the batch input at the current cursor position.
                // We also need to unlearn the original word that is now being corrected.
                unlearnWord(mWordComposer.getTypedWord(), settingsValues, DictionaryFacilitator.UnlearnEvent.BACKSPACE);
                resetEntireInputState(mConnection.getExpectedSelectionStart(), mConnection.getExpectedSelectionEnd(), true);
            } else if (mWordComposer.isSingleLetter() && ! isInlineEmojiSearchAction()) {
                // We auto-correct the previous (typed, not gestured) string iff it's one character
                // long. The reason for this is, even in the middle of gesture typing, you'll still
                // tap one-letter words and you want them auto-corrected (typically, "i" in English
                // should become "I"). However for any longer word, we assume that the reason for
                // tapping probably is that the word you intend to type is not in the dictionary,
                // so we do not attempt to correct, on the assumption that if that was a dictionary
                // word, the user would probably have gestured instead.
                commitCurrentAutoCorrection(settingsValues, LastComposedWord.NOT_A_SEPARATOR,
                        handler);
            } else {
                commitTyped(settingsValues, LastComposedWord.NOT_A_SEPARATOR);
            }
        } else if (mConnection.hasSelection()) {
            final CharSequence selectedText = mConnection.getSelectedText(0);
            if (selectedText != null)
                // set selected text as rejected to avoid glide typing resulting in exactly the selected word again
                mWordComposer.setRejectedBatchModeSuggestion(selectedText.toString());
        }
        final int codePointBeforeCursor = mConnection.getCodePointBeforeCursor();
        if (Character.isLetterOrDigit(codePointBeforeCursor)
                || settingsValues.isUsuallyFollowedBySpace(codePointBeforeCursor)) {
            // autoShiftHasBeenOverridden is weird
            // before switching CapsMode to enum, it was CapsMode != autoCapsState
            // autoCapsState is 0 (off), 0x1000, 0x2000, 0x4000 or a combination
            // old CapsMode was 0 (off), 1, 3, 5, 7
            // meaning both were incompatible, and the check was just returning whether both were 0
            // todo: maybe adjust this?
            boolean autoShiftHasBeenOverridden =
                (keyboardSwitcher.getKeyboardCapsMode() == CapsMode.OFF) != (getCurrentAutoCapsState(settingsValues) == 0);
            if (settingsValues.mAutospaceBeforeGestureTyping)
                mSpaceState = SpaceState.PHANTOM; // influences autoCapsState
            if (!autoShiftHasBeenOverridden) {
                // When we change the space state, we need to update the shift state of the
                // keyboard unless it has been overridden manually. This is happening for example
                // after typing some letters and a period, then gesturing; the keyboard is not in
                // caps mode yet, but since a gesture is starting, it should go in caps mode,
                // unless the user explicitly said it should not.
                keyboardSwitcher.updateShiftState(getCurrentAutoCapsState(settingsValues), getCurrentRecapitalizeState());
            }
        }
        mConnection.endBatchEdit();
        mWordNotToLearn = isInSecret(settingsValues); // fork, stage 136: the word before was committed above
        mWordComposer.setCapitalizedModeAtStartComposingTime(
                getActualCapsMode(settingsValues, keyboardSwitcher.getKeyboardCapsMode()));
    }

    /* The sequence number member is only used in onUpdateBatchInput. It is increased each time
     * auto-commit happens. The reason we need this is, when auto-commit happens we trim the
     * input pointers that are held in a singleton, and to know how much to trim we rely on the
     * results of the suggestion process that is held in mSuggestedWords.
     * However, the suggestion process is asynchronous, and sometimes we may enter the
     * onUpdateBatchInput method twice without having recomputed suggestions yet, or having
     * received new suggestions generated from not-yet-trimmed input pointers. In this case, the
     * mIndexOfTouchPointOfSecondWords member will be out of date, and we must not use it lest we
     * remove an unrelated number of pointers (possibly even more than are left in the input
     * pointers, leading to a crash).
     * To avoid that, we increase the sequence number each time we auto-commit and trim the
     * input pointers, and we do not use any suggested words that have been generated with an
     * earlier sequence number.
     */
    private int mAutoCommitSequenceNumber = 1;
    public void onUpdateBatchInput(final InputPointers batchPointers) {
        mInputLogicHandler.onUpdateBatchInput(batchPointers, mAutoCommitSequenceNumber);
    }

    public void onEndBatchInput(final InputPointers batchPointers) {
        mInputLogicHandler.updateTailBatchInput(batchPointers, mAutoCommitSequenceNumber);
        ++mAutoCommitSequenceNumber;
    }

    public void onCancelBatchInput(final LatinIME.UIHandler handler) {
        mInputLogicHandler.onCancelBatchInput();
        handler.showGesturePreviewAndSetSuggestions(
                SuggestedWords.getEmptyInstance(), true /* dismissGestureFloatingPreviewText */);
    }

    // TODO: on the long term, this method should become private, but it will be difficult.
    // Especially, how do we deal with InputMethodService.onDisplayCompletions?
    public void setSuggestedWords(final SuggestedWords suggestedWords) {
        if (!suggestedWords.isEmpty()) {
            final SuggestedWordInfo suggestedWordInfo;
            if (suggestedWords.mWillAutoCorrect) {
                suggestedWordInfo = suggestedWords.getInfo(SuggestedWords.INDEX_OF_AUTO_CORRECTION);
            } else {
                // We can't use suggestedWords.getWord(SuggestedWords.INDEX_OF_TYPED_WORD)
                // because it may differ from mWordComposer.mTypedWord.
                suggestedWordInfo = suggestedWords.mTypedWordInfo;
            }
            mWordComposer.setAutoCorrection(suggestedWordInfo);
        }
        mSuggestedWords = suggestedWords;
        final boolean newAutoCorrectionIndicator = suggestedWords.mWillAutoCorrect;

        // Put a blue underline to a word in TextView which will be auto-corrected.
        if (mIsAutoCorrectionIndicatorOn != newAutoCorrectionIndicator && mWordComposer.isComposingWord()) {
            mIsAutoCorrectionIndicatorOn = newAutoCorrectionIndicator;
            final CharSequence textWithUnderline = getTextWithUnderline(mWordComposer.getTypedWord());
            // TODO: when called from an updateSuggestionStrip() call that results from a posted
            // message, this is called outside any batch edit. Potentially, this may result in some
            // janky flickering of the screen, although the display speed makes it unlikely in
            // the practice.
            setComposingTextInternal(textWithUnderline, 1);
        }
    }

    /**
     * Handle a consumed event.
     * <p>
     * Consumed events represent events that have already been consumed, typically by the
     * combining chain.
     *
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     */
    private void handleConsumedEvent(final Event event, final InputTransaction inputTransaction) {
        // A consumed event may have text to commit and an update to the composing state, so
        // we evaluate both. With some combiners, it's possible than an event contains both
        // and we enter both of the following if clauses.
        final CharSequence textToCommit = event.getTextToCommit();
        if (!TextUtils.isEmpty(textToCommit)) {
            mConnection.commitText(textToCommit, 1);
            inputTransaction.setDidAffectContents();
        }
        if (mWordComposer.isComposingWord()) {
            // Khipro auto-space after suggestion: when user picks a suggestion and starts composing the next word,
            // insert space automatically, but skip it if the next character is punctuation (. , ; : ! ?) or word connector.
            final int codePoint = event.getCodePoint();
            final SettingsValues settingsValues = inputTransaction.getSettingsValues();
            if (SpaceState.PHANTOM == inputTransaction.getSpaceState()
                    && "bn_khipro".equals(mWordComposer.getCombiningSpec())
                    && !settingsValues.isWordConnector(codePoint)
                    && !settingsValues.isUsuallyFollowedBySpace(codePoint)) {
                insertAutomaticSpaceIfOptionsAndTextAllow(settingsValues);
                mSpaceState = SpaceState.NONE;
            }
            setComposingTextInternal(mWordComposer.getTypedWord(), 1);
            inputTransaction.setDidAffectContents();
            inputTransaction.setRequiresUpdateSuggestions();
        }
    }

    /**
     * Handle a functional key event.
     * <p>
     * A functional event is a special key, like delete, shift, emoji, or the settings key.
     * Non-special keys are those that generate a single code point.
     * This includes all letters, digits, punctuation, separators, emoji. It excludes keys that
     * manage keyboard-related stuff like shift, language switch, settings, layout switch, or
     * any key that results in multiple code points like the ".com" key.
     *
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     */
    private void handleFunctionalEvent(Event event, InputTransaction inputTransaction, String currentKeyboardScript, LatinIME.UIHandler handler) {
        int keyCode = event.getKeyCode();
        SettingsValues sv = inputTransaction.getSettingsValues();
        if (sv.mIsLocked && KeyCode.isIsBlockedWhenLocked(keyCode)) {
            Log.w(TAG, "Blocked keycode while device was locked, this should not happen");
        }
        switch (keyCode) {
            case KeyCode.DELETE:
                handleBackspaceEvent(event, inputTransaction, currentKeyboardScript);
                // Backspace is a functional key, but it affects the contents of the editor.
                inputTransaction.setDidAffectContents();
                break;
            case KeyCode.SHIFT: {
                var keyboard = KeyboardSwitcher.getInstance().getKeyboard();
                if (keyboard != null) {
                    KeyboardElement element = keyboard.mId.getElement();
                    if (!element.isAlphabet() && element != KeyboardElement.DPAD) {
                        // recapitalization and follow-up code should only trigger for alphabet/d-pad shift, see #1256
                        break;
                    }
                }
                performRecapitalization(sv);
                inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
                inputTransaction.setRequiresUpdateSuggestions();
                if (mSpaceState == SpaceState.PHANTOM && sv.mShiftRemovesAutospace)
                    mSpaceState = SpaceState.NONE;
                break;
            }
            case KeyCode.CAPS_LOCK: {
                var keyboard = KeyboardSwitcher.getInstance().getKeyboard();
                if (keyboard == null || keyboard.mId.getElement().isAlphabet())
                    inputTransaction.setRequiresUpdateSuggestions();
                break;
            }
            case KeyCode.SETTINGS:
                onSettingsKeyPressed();
                break;
            case KeyCode.ACTION_NEXT:
                performEditorAction(EditorInfo.IME_ACTION_NEXT);
                break;
            case KeyCode.ACTION_PREVIOUS:
                performEditorAction(EditorInfo.IME_ACTION_PREVIOUS);
                break;
            case KeyCode.LANGUAGE_SWITCH:
                handleLanguageSwitchKey();
                break;
            case KeyCode.CLIPBOARD:
                // Note: If clipboard history is enabled, switching to clipboard keyboard
                // is being handled in {@link KeyboardState#onEvent(Event,int)}.
                // If disabled, current clipboard content is committed.
                if (!sv.mClipboardHistoryEnabled) {
                    paste(mLatinIME.getCurrentInputEditorInfo().packageName);
                }
                break;
            case KeyCode.CLIPBOARD_PASTE:
                paste(mLatinIME.getCurrentInputEditorInfo().packageName);
                break;
            case KeyCode.SHIFT_ENTER:
                // todo: try using sendDownUpKeyEventWithMetaState() and remove the key code maybe
                final Event tmpEvent = Event.createSoftwareKeypressEvent(Constants.CODE_ENTER,
                        keyCode, 0, event.getX(), event.getY(), event.isKeyRepeat());
                handleNonSpecialCharacterEvent(tmpEvent, inputTransaction, handler);
                // Shift + Enter is treated as a functional key but it results in adding a new
                // line, so that does affect the contents of the editor.
                inputTransaction.setDidAffectContents();
                break;
            case KeyCode.MULTIPLE_CODE_POINTS:
                // added in the hangul branch, createEventChainFromSequence
                // this introduces issues like space being added behind cursor, or input deleting
                // a word, but the keepCursorPosition applyProcessedEvent seems to help here
                mWordComposer.applyProcessedEvent(event, true);
                break;
            case KeyCode.CLIPBOARD_SELECT_ALL:
                mConnection.selectAll();
                break;
            case KeyCode.CLIPBOARD_SELECT_WORD:
                mConnection.selectWord(sv.mSpacingAndPunctuations, currentKeyboardScript);
                break;
            case KeyCode.CLIPBOARD_COPY:
                mConnection.copyText(true);
                break;
            case KeyCode.CLIPBOARD_COPY_ALL:
                mConnection.copyText(false);
                break;
            case KeyCode.CLIPBOARD_CLEAR_HISTORY:
                mLatinIME.getClipboardHistoryManager().clearHistory();
                break;
            case KeyCode.CLIPBOARD_CUT:
                if (mConnection.hasSelection()) {
                    mConnection.copyText(true);
                    // fake delete keypress to remove the text
                    final Event backspaceEvent = Event.createSoftwareKeypressEvent(KeyCode.DELETE, 0,
                            event.getX(), event.getY(), event.isKeyRepeat());
                    handleBackspaceEvent(backspaceEvent, inputTransaction, currentKeyboardScript);
                    inputTransaction.setDidAffectContents();
                }
                break;
            case KeyCode.WORD_LEFT:
                sendDownUpKeyEventWithMetaState(
                    ScriptUtils.isScriptRtl(currentKeyboardScript) ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.META_CTRL_ON | event.getMetaState());
                break;
            case KeyCode.WORD_RIGHT:
                sendDownUpKeyEventWithMetaState(
                    ScriptUtils.isScriptRtl(currentKeyboardScript) ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.META_CTRL_ON | event.getMetaState());
                break;
            case KeyCode.MOVE_START_OF_PAGE:
                final int selectionEnd1 = mConnection.getExpectedSelectionEnd();
                final int selectionStart1 = mConnection.getExpectedSelectionStart();
                sendDownUpKeyEventWithMetaState(KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_CTRL_ON | event.getMetaState());
                if (mConnection.getExpectedSelectionStart() == selectionStart1 && mConnection.getExpectedSelectionEnd() == selectionEnd1) {
                    // unchanged -> try a different method (necessary for compose fields)
                    final int newEnd = (event.getMetaState() & KeyEvent.META_SHIFT_MASK) != 0 ? selectionEnd1 : 0;
                    mConnection.setSelection(0, newEnd);
                }
                break;
            case KeyCode.MOVE_END_OF_PAGE:
                final int selectionStart2 = mConnection.getExpectedSelectionStart();
                final int selectionEnd2 = mConnection.getExpectedSelectionEnd();
                sendDownUpKeyEventWithMetaState(KeyEvent.KEYCODE_MOVE_END, KeyEvent.META_CTRL_ON | event.getMetaState());
                if (mConnection.getExpectedSelectionStart() == selectionStart2 && mConnection.getExpectedSelectionEnd() == selectionEnd2) {
                    // unchanged, try fallback e.g. for compose fields that don't care about ctrl + end
                    // we just move to a very large index, and hope the field is prepared to deal with this
                    // getting the actual length of the text for setting the correct position can be tricky for some apps...
                    try {
                        final int newStart = (event.getMetaState() & KeyEvent.META_SHIFT_MASK) != 0 ? selectionStart2 : Integer.MAX_VALUE;
                        mConnection.setSelection(newStart, Integer.MAX_VALUE);
                    } catch (Exception e) {
                        // better catch potential errors and just do nothing in this case
                        Log.i(TAG, "error when trying to move cursor to last position: " + e);
                    }
                }
                break;
            case KeyCode.UNDO:
                // fork, stages 104/105: Undo right after a correction of the sentence takes it back here, not in the app
                if (mRetroCorrections.revert(mLatinIME, sv)) break;
                if (GestureDataGatheringKt.useBackgroundGathering)
                    BackgroundGatheringCache.INSTANCE.onUndo(mWordComposer.isComposingWord() ? mWordComposer.getTypedWord() : mLastComposedWord.mCommittedWord);
                sendDownUpKeyEventWithMetaState(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON);
                mFieldCorrections.untrusted(); // fork, stage 49 review N1: the app changes the text
                break;
            case KeyCode.REDO:
                sendDownUpKeyEventWithMetaState(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON | KeyEvent.META_SHIFT_ON);
                mFieldCorrections.untrusted(); // fork, stage 49 review N1: the app changes the text
                break;
            case KeyCode.SPLIT_LAYOUT:
                KeyboardSwitcher.getInstance().toggleSplitKeyboardMode();
                break;
            case KeyCode.TIMESTAMP:
                mLatinIME.onTextInput(TimestampKt.getTimestamp(mLatinIME));
                break;
            case KeyCode.EMOJI_SEARCH:
                commitTyped(sv, LastComposedWord.NOT_A_SEPARATOR);
                mLatinIME.launchEmojiSearch();
                break;
            case KeyCode.SEND_INTENT_ONE, KeyCode.SEND_INTENT_TWO, KeyCode.SEND_INTENT_THREE:
                IntentUtils.handleSendIntentKey(mLatinIME, event.getKeyCode());
            case KeyCode.IME_HIDE_UI:
                mLatinIME.requestHideSelf(0);
                break;
            case KeyCode.INLINE_EMOJI_SEARCH_DONE:
                helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.dismiss(getInlineEmojiSearchMarker()); // fork, stage 117
                setInlineEmojiSearchAction(false);
                inputTransaction.setRequiresUpdateSuggestions();
                break;
            case KeyCode.SYSTEM_INPUT_METHOD_PICKER:
                mLatinIME.showInputPickerDialog();
                break;
            case KeyCode.VOICE_INPUT:
                // switching to shortcut IME, shift state, keyboard,... is handled by LatinIME,
                // {@link KeyboardSwitcher#onEvent(Event)}, or {@link #onPressKey(int,int,boolean)} and {@link #onReleaseKey(int,boolean)}.
                // We need to switch to the shortcut IME. This is handled by LatinIME since the
                // input logic has no business with IME switching.
            case KeyCode.EMOJI, KeyCode.TOGGLE_ONE_HANDED_MODE, KeyCode.SWITCH_ONE_HANDED_MODE, KeyCode.TOGGLE_FLOATING_WINDOW,
                 KeyCode.KEY_REPEAT: // can be configured on main layout using !code/-11000, and we shouldn't crash on this in debug mode
                break;
            default:
                if (KeyCode.INSTANCE.isModifier(keyCode))
                    return; // continuation of previous switch case above, but modifiers are held in a separate place
                final int keyEventCode = keyCode > 0
                    ? keyCode
                    : event.getCodePoint() >= 0
                        ? KeyCode.codePointToKeyEventCode(event.getCodePoint())
                        : KeyCode.keyCodeToKeyEventCode(keyCode);
                if (keyEventCode != KeyEvent.KEYCODE_UNKNOWN) {
                    sendDownUpKeyEventWithMetaState(keyEventCode, event.getMetaState());
                    return;
                }
                if (event.getMetaState() != 0 && event.getCodePoint() >= 32) {
                    // Try handling it as normal key event, this essentially just ignore the meta state.
                    // The conversion is good, as this way we are able to use e.g. ctrl + V. But if we don't have a codePointToKeyEventCode
                    // for that key, we will just input the normal key now, e.g. ctrl + @ will (probably) do nothing, but ctrl + _ will input _
                    // Maybe we should just return instead?
                    handleNonFunctionalEvent(event, inputTransaction, handler);
                    return;
                }
                // unknown event
                Log.e(TAG, "unknown event, key code: "+keyCode+", codepoint "+event.getCodePoint()+", meta: "+event.getMetaState());
                if (DebugFlags.DEBUG_ENABLED)
                    throw new RuntimeException("Unknown event");
        }
    }

    /**
     * Handle an event that is not a functional event.
     * <p>
     * These events are generally events that cause input, but in some cases they may do other
     * things like trigger an editor action.
     *
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     */
    private void handleNonFunctionalEvent(final Event event, final InputTransaction inputTransaction, final LatinIME.UIHandler handler) {
        inputTransaction.setDidAffectContents();
        if (event.getCodePoint() == Constants.CODE_ENTER) {
            final EditorInfo editorInfo = getCurrentInputEditorInfo();
            final int imeOptionsActionId = InputTypeUtils.getImeOptionsActionIdFromEditorInfo(editorInfo);
            if (InputTypeUtils.IME_ACTION_CUSTOM_LABEL == imeOptionsActionId) {
                // Either we have an actionLabel and we should performEditorAction with
                // actionId regardless of its value.
                performEditorAction(editorInfo.actionId);
            } else if (EditorInfo.IME_ACTION_NONE != imeOptionsActionId) {
                // We didn't have an actionLabel, but we had another action to execute.
                // EditorInfo.IME_ACTION_NONE explicitly means no action. In contrast,
                // EditorInfo.IME_ACTION_UNSPECIFIED is the default value for an action, so it
                // means there should be an action and the app didn't bother to set a specific
                // code for it - presumably it only handles one. It does not have to be treated
                // in any specific way: anything that is not IME_ACTION_NONE should be sent to
                // performEditorAction.
                performEditorAction(imeOptionsActionId);
            } else {
                // No action label, and the action from imeOptions is NONE: this is a regular
                // enter key that should input a carriage return.
                handleNonSpecialCharacterEvent(event, inputTransaction, handler);
            }
        } else {
            handleNonSpecialCharacterEvent(event, inputTransaction, handler);
        }
    }

    /**
     * Handle inputting a code point to the editor.
     * <p>
     * Non-special keys are those that generate a single code point.
     * This includes all letters, digits, punctuation, separators, emoji. It excludes keys that
     * manage keyboard-related stuff like shift, language switch, settings, layout switch, or
     * any key that results in multiple code points like the ".com" key.
     *
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     */
    private void handleNonSpecialCharacterEvent(final Event event,
            final InputTransaction inputTransaction,
            final LatinIME.UIHandler handler) {
        final int codePoint = event.getCodePoint();
        mSpaceState = SpaceState.NONE;
        final SettingsValues sv = inputTransaction.getSettingsValues();

        // wrap / unwrap selected text in codepoint pairs
        if (!mWordComposer.isComposingWord() && mConnection.hasSelection()) { // we should never be composing when something is selected
            final int pairedCodepoint = sv.mSpacingAndPunctuations.getSecondInSymbolPair(codePoint);
            if (pairedCodepoint != Constants.NOT_A_CODE) {
                wrapSelection(codePoint, pairedCodepoint);
                inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
                return;
            }
        }

        // don't treat separators as for handling URLs and similar
        //  otherwise it would work too, but whenever a separator is entered, the word is not selected
        //  until the next character is entered, and the word is added to history
        //  -> the changing selection would be confusing, and adding partial URLs to history is probably bad
        if (Character.getType(codePoint) == Character.OTHER_SYMBOL
                || (Character.getType(codePoint) == Character.UNASSIGNED && StringUtils.mightBeEmoji(codePoint)) // outdated java doesn't detect some emojis
                || (sv.isWordSeparator(codePoint)
                    && (Character.isWhitespace(codePoint) // whitespace is always a separator
                        || !textBeforeCursorMayBeUrlOrSimilar(sv, false) // if text before is not URL or similar, it's a separator
                        || (codePoint == '/' && mWordComposer.lastChar() == '/') // break composing at 2 consecutive slashes
                    )
                )
        ) {
            handleSeparatorEvent(event, inputTransaction, handler);
            addToHistoryIfEmoji(StringUtils.newSingleCodePointString(codePoint), sv);
        } else {
            if (SpaceState.PHANTOM == inputTransaction.getSpaceState()) {
                if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) {
                    // If we are in the middle of a recorrection, we need to commit the recorrection
                    // first so that we can insert the character at the current cursor position.
                    // We also need to unlearn the original word that is now being corrected.
                    unlearnWord(mWordComposer.getTypedWord(), sv, DictionaryFacilitator.UnlearnEvent.BACKSPACE);
                    resetEntireInputState(mConnection.getExpectedSelectionStart(),
                            mConnection.getExpectedSelectionEnd(), true /* clearSuggestionStrip */);
                } else {
                    commitTyped(sv, LastComposedWord.NOT_A_SEPARATOR);
                }
            }
            handleNonSeparatorEvent(event, sv, inputTransaction);
        }
    }

    /**
     * Handle a non-separator.
     * @param event The event to handle.
     * @param settingsValues The current settings values.
     * @param inputTransaction The transaction in progress.
     */
    private void handleNonSeparatorEvent(final Event event, final SettingsValues settingsValues,
            final InputTransaction inputTransaction) {
        final int codePoint = event.getCodePoint();
        // TODO: refactor this method to stop flipping isComposingWord around all the time, and
        // make it shorter (possibly cut into several pieces). Also factor
        // handleNonSpecialCharacterEvent which has the same name as other handle* methods but is
        // not the same.
        boolean isComposingWord = mWordComposer.isComposingWord();
        mWordComposer.unsetBatchMode(); // relevant in case we continue a batch word with normal typing

        // if we continue directly after a sometimesWordConnector, restart suggestions for the whole word
        // (only with URL detection and suggestions enabled)
        if (settingsValues.mUrlDetectionEnabled && settingsValues.needsToLookupSuggestions()
                && !isComposingWord && SpaceState.NONE == inputTransaction.getSpaceState()
                && settingsValues.mSpacingAndPunctuations.isSometimesWordConnector(mConnection.getCodePointBeforeCursor())
                // but not if there are two consecutive sometimesWordConnectors (e.g. "...bla")
                && !settingsValues.mSpacingAndPunctuations.isSometimesWordConnector(mConnection.getCharBeforeBeforeCursor())
                // and not if there is no letter before the separator
                && mConnection.hasLetterBeforeLastSpaceBeforeCursor()
        ) {
            final CharSequence text = mConnection.textBeforeCursorUntilLastWhitespaceOrDoubleSlash();
            // fork (B4, second review): not when that word is or touches a private text
            if (!privateTextAtCursor(text.length(), 0)) {
                final TextRange range = new TextRange(text, 0, text.length(), text.length(), false);
                isComposingWord = true;
                restartSuggestions(range);
            }
        }
        // TODO: remove isWordConnector() and use isUsuallyFollowedBySpace() instead.
        // See onStartBatchInput() to see how to do it.
        if (SpaceState.PHANTOM == inputTransaction.getSpaceState()
                && !settingsValues.isWordConnector(codePoint)
                && !settingsValues.isUsuallyFollowedBySpace(codePoint) // only relevant in rare cases
        ) {
            if (isComposingWord) {
                // Sanity check
                throw new RuntimeException("Should not be composing here");
            }
            insertAutomaticSpaceIfOptionsAndTextAllow(settingsValues);
        }

        if (mWordComposer.isCursorInFrontOfComposingWord()) {
            // we add something in front of the composing word, this is likely for adding something
            // and not for a correction
            // keep composing and don't unlearn word in this case
            resetEntireInputState(mConnection.getExpectedSelectionStart(), mConnection.getExpectedSelectionEnd(), false);
            isComposingWord = false;
        } else if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) {
            // If we are in the middle of a recorrection, we need to commit the recorrection
            // first so that we can insert the character at the current cursor position.
            // We also need to unlearn the original word that is now being corrected.
            unlearnWord(mWordComposer.getTypedWord(), inputTransaction.getSettingsValues(), DictionaryFacilitator.UnlearnEvent.BACKSPACE);
            final StringBuilder mended = new StringBuilder(mWordComposer.getTypedWord()); // fork, stage 136
            mended.insert(mended.offsetByCodePoints(0, mWordComposer.getCursorPositionWithinWord()), StringUtils.newSingleCodePointString(codePoint));
            resetEntireInputState(mConnection.getExpectedSelectionStart(), mConnection.getExpectedSelectionEnd(), true);
            mSessionWords.typed(mended, true, mWordNotToLearn); // fork, stage 136: the owner's if the word was
            isComposingWord = false;
        }
        // We want to find out whether to start composing a new word with this character. If so,
        // we need to reset the composing state and switch isComposingWord. The order of the
        // tests is important for good performance.
        // We only start composing if we're not already composing.
        if (!isComposingWord
        // We only start composing if this is a word code point. Essentially that means it's a
        // a letter or a word connector.
                && settingsValues.isWordCodePoint(codePoint)
        // We never go into composing state if suggestions are not requested.
                && settingsValues.needsToLookupSuggestions() &&
        // In languages with spaces, we only start composing a word when we are not already
        // in the middle or at the end of a word. In languages without spaces, the above conditions are sufficient.
        // NOTE: If the InputConnection is slow, we skip the text-after-cursor check since it
        // can incur a very expensive getTextAfterCursor() lookup, potentially making the
        // keyboard UI slow and non-responsive.
        // TODO: Cache the text after the cursor so we don't need to go to the InputConnection
        // each time. We are already doing this for getTextBeforeCursor().
                (!settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces
                        || !mConnection.isCursorTouchingWord(settingsValues.mSpacingAndPunctuations,
                                !mConnection.hasSlowInputConnection() /* checkTextAfter */)
                        || isCursorAtStartOrAfterSeparator(settingsValues))) {
            // Reset entirely the composing state anyway, then start composing a new word unless
            // the character is a word connector. The idea here is, word connectors are not
            // separators and they should be treated as normal characters, except in the first
            // position where they should not start composing a word.
            isComposingWord = !settingsValues.mSpacingAndPunctuations.isWordConnector(codePoint);
            // Here we don't need to reset the last composed word. It will be reset
            // when we commit this one, if we ever do; if on the other hand we backspace
            // it entirely and resume suggestions on the previous word, we'd like to still
            // have touch coordinates for it.
            resetComposingState(false /* alsoResetLastComposedWord */);
        }

        followInlineEmojiSearch(StringUtils.newSingleCodePointString(codePoint));

        if (isComposingWord) {
            mWordComposer.applyProcessedEvent(event);
            // If it's the first letter, make note of auto-caps state
            if (mWordComposer.isSingleLetter()) {
                mWordComposer.setCapitalizedModeAtStartComposingTime(inputTransaction.getShiftState());
            }
            setComposingTextInternal(getTextWithUnderline(mWordComposer.getTypedWord()), 1);
        } else {
            final boolean swapWeakSpace = tryStripSpaceAndReturnWhetherShouldSwapInstead(event, inputTransaction);

            if (swapWeakSpace && trySwapSwapperAndSpace(event, inputTransaction)) {
                mSpaceState = SpaceState.WEAK;
            } else if ((settingsValues.mInputAttributes.mInputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT
                    && codePoint >= '0' && codePoint <= '9') {
                // weird issue when committing text: https://github.com/HeliBorg/HeliBoard/issues/585
                // but at the same time we don't always want to do it for numbers because it might interfere with url detection
                // todo: consider always using sendDownUpKeyEvent for non-text-inputType
                sendDownUpKeyEvent(codePoint - '0' + KeyEvent.KEYCODE_0);
            } else {
                mConnection.commitCodePoint(codePoint);
            }
        }
        inputTransaction.setRequiresUpdateSuggestions();
    }

    private boolean isCursorAtStartOrAfterSeparator(SettingsValues settingsValues) {
        var codePointBeforeCursor = mConnection.getCodePointBeforeCursor();
        return codePointBeforeCursor == Constants.NOT_A_CODE
                || settingsValues.mSpacingAndPunctuations.isWordSeparator(codePointBeforeCursor);
    }

    /**
     * Handle input of a separator code point.
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     */
    private void handleSeparatorEvent(final Event event, final InputTransaction inputTransaction,
            final LatinIME.UIHandler handler) {
        final int codePoint = event.getCodePoint();
        final SettingsValues settingsValues = inputTransaction.getSettingsValues();
        final boolean wasComposingWord = mWordComposer.isComposingWord();
        // We avoid sending spaces in languages without spaces if we were composing.
        final boolean shouldAvoidSendingCode = Constants.CODE_SPACE == codePoint
                && !settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces
                && wasComposingWord;

        if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) {
            // If we are in the middle of a recorrection, we need to commit the recorrection
            // first so that we can insert the separator at the current cursor position.
            // We also need to unlearn the original word that is now being corrected.
            unlearnWord(mWordComposer.getTypedWord(), inputTransaction.getSettingsValues(), DictionaryFacilitator.UnlearnEvent.BACKSPACE);
            resetEntireInputState(mConnection.getExpectedSelectionStart(),
                    mConnection.getExpectedSelectionEnd(), true /* clearSuggestionStrip */);
        }
        // isComposingWord() may have changed since we stored wasComposing
        if (mWordComposer.isComposingWord()) {
            // fork, stage 117: ":D" and ":xD" are no words to correct
            if (settingsValues.mAutoCorrectEnabled && ! isInlineEmojiSearchAction()
                    && ! helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.isSmiley(getInlineEmojiSearchString(mConnection.getTextBeforeCursor(50, 0)))) {
                final String separator = shouldAvoidSendingCode ? LastComposedWord.NOT_A_SEPARATOR
                        : StringUtils.newSingleCodePointString(codePoint);
                // fork, stage 84: a symbol that is no space and no ':' (inline emoji search) shows the neutral strip right after
                // the commit, so the suggestions of the pending update do not need a strip of their own before it
                final boolean stripFollows = codePoint != Constants.CODE_SPACE && codePoint != INLINE_EMOJI_SEARCH_MARKER
                        && !Character.isWhitespace(codePoint) && !isInlineEmojiSearchAction();
                commitCurrentAutoCorrection(settingsValues, separator, handler, !stripFollows);
                inputTransaction.setDidAutoCorrect();
            } else {
                commitTyped(settingsValues, StringUtils.newSingleCodePointString(codePoint));
            }
        }

        final boolean swapWeakSpace = tryStripSpaceAndReturnWhetherShouldSwapInstead(event, inputTransaction);

        final boolean isInsideDoubleQuoteOrAfterDigit = Constants.CODE_DOUBLE_QUOTE == codePoint
                && mConnection.isInsideDoubleQuoteOrAfterDigit();

        final boolean needsPrecedingSpace;
        if (SpaceState.PHANTOM != inputTransaction.getSpaceState()) {
            needsPrecedingSpace = false;
        } else if (Constants.CODE_DOUBLE_QUOTE == codePoint) {
            // Double quotes behave like they are usually preceded by space iff we are
            // not inside a double quote or after a digit.
            needsPrecedingSpace = !isInsideDoubleQuoteOrAfterDigit;
        } else if (settingsValues.mSpacingAndPunctuations.isClusteringSymbol(codePoint)
                && settingsValues.mSpacingAndPunctuations.isClusteringSymbol(
                        mConnection.getCodePointBeforeCursor())) {
            needsPrecedingSpace = false;
        } else {
            needsPrecedingSpace = settingsValues.isUsuallyPrecededBySpace(codePoint) || StringUtilsKt.isEmoji(codePoint);
        }

        if (needsPrecedingSpace) {
            insertAutomaticSpaceIfOptionsAndTextAllow(settingsValues);
        }

        if (tryPerformDoubleSpacePeriod(event, inputTransaction)) {
            mSpaceState = SpaceState.DOUBLE;
            inputTransaction.setRequiresUpdateSuggestions();
            StatsUtils.onDoubleSpacePeriod();
        } else if (swapWeakSpace && trySwapSwapperAndSpace(event, inputTransaction)) {
            mSpaceState = SpaceState.SWAP_PUNCTUATION;
            setNeutralStripAfterBatch(); // fork, stage 84
        } else if (Constants.CODE_SPACE == codePoint) {
            if (!mSuggestedWords.isPunctuationSuggestions()) {
                mSpaceState = SpaceState.WEAK;
            }

            startDoubleSpacePeriodCountdown(inputTransaction);
            if (wasComposingWord || mSuggestedWords.isEmpty()) {
                inputTransaction.setRequiresUpdateSuggestions();
            }

            if (!shouldAvoidSendingCode) {
                mConnection.commitCodePoint(codePoint);
            }
        } else {
            if (SpaceState.PHANTOM == inputTransaction.getSpaceState()
                    && (settingsValues.isUsuallyFollowedBySpace(codePoint) || isInsideDoubleQuoteOrAfterDigit)) {
                // If we are in phantom space state, and the user presses a separator, we want to
                // stay in phantom space state so that the next keypress has a chance to add the
                // space. For example, if I type "Good dat", pick "day" from the suggestion strip
                // then insert a comma and go on to typing the next word, I want the space to be
                // inserted automatically before the next word, the same way it is when I don't
                // input the comma. Also when closing a quote the phantom state should be preserved.
                // The case is a little different if the separator is a space stripper. Such a
                // separator does not normally need a space on the right (that's the difference
                // between swappers and strippers), so we should not stay in phantom space state if
                // the separator is a stripper. Hence the additional test above.
                mSpaceState = SpaceState.PHANTOM;
            } else {
                // mSpaceState is still SpaceState.NONE, but some characters should typically
                // be followed by space. Set phantom space state for such characters if the user
                // enabled the setting and was not composing a word. The latter avoids setting
                // phantom space state when typing decimal numbers, with the drawback of not
                // setting phantom space state after ending a sentence with a non-word.
                // A double quote behaves like it's usually followed by space if we're inside
                // a double quote.
                if (wasComposingWord
                        && settingsValues.mAutospaceAfterPunctuation
                        && (settingsValues.isUsuallyFollowedBySpace(codePoint) || isInsideDoubleQuoteOrAfterDigit)) {
                    mSpaceState = SpaceState.PHANTOM;
                }
            }

            followInlineEmojiSearch(StringUtils.newSingleCodePointString(codePoint));

            mConnection.commitCodePoint(codePoint);

            if (isInlineEmojiSearchAction()) {
                inputTransaction.setRequiresUpdateSuggestions();
            } else {
                // Set punctuation right away. onUpdateSelection will fire but tests whether it is
                // already displayed or not, so it's okay.
                // (fork, stage 84: right away is right after the batch edit of this key, not inside it)
                setNeutralStripAfterBatch();
            }
        }

        inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
    }

    /**
     * Handle a press on the backspace key.
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     */
    private void handleBackspaceEvent(final Event event, final InputTransaction inputTransaction,
            final String currentKeyboardScript) {
        mSpaceState = SpaceState.NONE;
        mDeleteCount++;

        // In many cases after backspace, we need to update the shift state. Normally we need
        // to do this right away to avoid the shift state being out of date in case the user types
        // backspace then some other character very fast. However, in the case of backspace key
        // repeat, this can lead to flashiness when the cursor flies over positions where the
        // shift state should be updated, so if this is a key repeat, we update after a small delay.
        // Then again, even in the case of a key repeat, if the cursor is at start of text, it
        // can't go any further back, so we can update right away even if it's a key repeat.
        final int shiftUpdateKind = event.isKeyRepeat() && mConnection.getExpectedSelectionStart() > 0
                ? InputTransaction.SHIFT_UPDATE_LATER
                : InputTransaction.SHIFT_UPDATE_NOW;
        inputTransaction.requireShiftUpdate(shiftUpdateKind);

        if (mWordComposer.isCursorFrontOrMiddleOfComposingWord()) {
            // If we are in the middle of a recorrection, we need to commit the recorrection
            // first so that we can remove the character at the current cursor position.
            // We also need to unlearn the original word that is now being corrected.
            unlearnWord(mWordComposer.getTypedWord(), inputTransaction.getSettingsValues(), DictionaryFacilitator.UnlearnEvent.BACKSPACE);
            resetEntireInputState(mConnection.getExpectedSelectionStart(),
                    mConnection.getExpectedSelectionEnd(),
                    !inputTransaction.getSettingsValues().mReactiveDeleteLiveWord /* clearSuggestionStrip */);
            // When we exit this if-clause, mWordComposer.isComposingWord() will return false.
        }
        if (mWordComposer.isComposingWord()) {
            if (mWordComposer.isBatchMode()) {
                final String rejectedSuggestion = mWordComposer.getTypedWord();
                if (GestureDataGatheringKt.useBackgroundGathering)
                    BackgroundGatheringCache.INSTANCE.onRejectedSuggestion(rejectedSuggestion);
                mWordComposer.reset();
                mWordComposer.setRejectedBatchModeSuggestion(rejectedSuggestion);
                if (!TextUtils.isEmpty(rejectedSuggestion)) {
                    unlearnWord(rejectedSuggestion, inputTransaction.getSettingsValues(), DictionaryFacilitator.UnlearnEvent.REJECTION);
                }
                StatsUtils.onBackspaceWordDelete(rejectedSuggestion.length());
            } else {
                if (GestureDataGatheringKt.useBackgroundGathering)
                    BackgroundGatheringCache.INSTANCE.removeLast(mWordComposer.getTypedWord());
                // fork, stage 96: the word as it was before deleting began (the cursor is at its end here, see above)
                if (!mConnection.hasSelection())
                    mWordBeforeDelete.beforeDelete(mConnection.getExpectedSelectionStart() - mWordComposer.getTypedWord().length(),
                            mWordComposer.getTypedWord());
                mWordComposer.applyProcessedEvent(event);
                StatsUtils.onBackspacePressed(1);
            }
            if (mWordComposer.isComposingWord()) {
                setComposingTextInternal(getTextWithUnderline(mWordComposer.getTypedWord()), 1);
            } else {
                mConnection.commitText("", 1);
            }
            // fork, stage 96: the word as it stands now; a word deleted completely is forgotten
            final String liveRemaining = mWordComposer.isComposingWord() ? mWordComposer.getTypedWord() : "";
            mWordBeforeDelete.afterDelete(liveRemaining);
            if (inputTransaction.getSettingsValues().mReactiveDeleteLiveWord && !liveRemaining.isEmpty()) {
                showLiveDeleteWord(liveRemaining);
            }
            updateInlineEmojiSearch();
            inputTransaction.setRequiresUpdateSuggestions();
        } else {
            // fork, stages 104/105: Backspace right after a correction of the sentence takes it back (one unit)
            if (inputTransaction.getSettingsValues().mBackspaceRevertsAutocorrect
                    && mRetroCorrections.revert(mLatinIME, inputTransaction.getSettingsValues())) {
                inputTransaction.setRequiresUpdateSuggestions();
                return;
            }
            if (mLastComposedWord.canRevertCommit() && inputTransaction.getSettingsValues().mBackspaceRevertsAutocorrect
                    && revertTargetIsBeforeCursor()) { // fork, stage 92 (Codex P0): never delete text that is not the correction
                final String lastComposedWord = mLastComposedWord.mTypedWord;
                final boolean willRestart = inputTransaction.getSettingsValues().needsToLookupSuggestions()
                        && inputTransaction.getSettingsValues().mSpacingAndPunctuations.mCurrentLanguageHasSpaces;
                revertCommit(inputTransaction, !(willRestart && inputTransaction.getSettingsValues().mReactiveDeleteLiveWord));
                StatsUtils.onRevertAutoCorrect();
                StatsUtils.onWordCommitUserTyped(lastComposedWord, mWordComposer.isBatchMode());
                // Restart suggestions when backspacing into a reverted word. This is required for
                // the final corrected word to be learned, as learning only occurs when suggestions
                // are active.
                //
                // Note: restartSuggestionsOnWordTouchedByCursor is already called for normal
                // (non-revert) backspace handling.
                if (willRestart) {
                    restartSuggestionsOnWordTouchedByCursor(inputTransaction.getSettingsValues(), currentKeyboardScript);
                }
                return;
            }
            // todo: this is currently disabled, as it causes inconsistencies with textInput, depending whether the end
            //  is part of a word (where we start composing) or not (where we end in code below)
            //  see https://github.com/HeliBorg/HeliBoard/issues/1019
            //  with better emoji detection on backspace (getFullEmojiAtEnd), this functionality might not be necessary
            //  -> enable again if there are issues, otherwise delete the code, together with mEnteredText
            if (false && mEnteredText != null && mConnection.sameAsTextBeforeCursor(mEnteredText)) {
                // Cancel multi-character input: remove the text we just entered.
                // This is triggered on backspace after a key that inputs multiple characters,
                // like the smiley key or the .com key.
                mConnection.deleteTextBeforeCursor(mEnteredText.length());
                StatsUtils.onDeleteMultiCharInput(mEnteredText.length());
                mEnteredText = null;
                // If we have mEnteredText, then we know that mHasUncommittedTypedChars == false.
                // In addition we know that spaceState is false, and that we should not be
                // reverting any autocorrect at this point. So we can safely return.
                return;
            }
            if (SpaceState.DOUBLE == inputTransaction.getSpaceState()) {
                cancelDoubleSpacePeriodCountdown();
                if (mConnection.revertDoubleSpacePeriod(inputTransaction.getSettingsValues().mSpacingAndPunctuations)) {
                    // No need to reset mSpaceState, it has already be done (that's why we
                    // receive it as a parameter)
                    inputTransaction.setRequiresUpdateSuggestions();
                    mWordComposer.setCapitalizedModeAtStartComposingTime(CapsMode.OFF);
                    StatsUtils.onRevertDoubleSpacePeriod();
                    return;
                }
            } else if (SpaceState.SWAP_PUNCTUATION == inputTransaction.getSpaceState()) {
                if (mConnection.revertSwapPunctuation()) {
                    StatsUtils.onRevertSwapPunctuation();
                    // Likewise
                    return;
                }
            }

            boolean hasUnlearnedWordBeingDeleted = false;

            // No cancelling of commit/double space/swap: we have a regular backspace.
            // We should backspace one char and restart suggestion if at the end of a word.
            if (mConnection.hasSelection()) {
                // If there is a selection, remove it.
                // We also need to unlearn the selected text.
                final CharSequence selection = mConnection.getSelectedText(0 /* 0 for no styles */);
                if (!TextUtils.isEmpty(selection)) {
                    unlearnWord(selection.toString(), inputTransaction.getSettingsValues(), DictionaryFacilitator.UnlearnEvent.BACKSPACE);
                    hasUnlearnedWordBeingDeleted = true;
                }
                final int numCharsDeleted = mConnection.getExpectedSelectionEnd()
                        - mConnection.getExpectedSelectionStart();
                mConnection.setSelection(mConnection.getExpectedSelectionEnd(),
                        mConnection.getExpectedSelectionEnd());
                mConnection.deleteTextBeforeCursor(numCharsDeleted);
                StatsUtils.onBackspaceSelectedText(numCharsDeleted);
            } else {
                // There is no selection, just delete one character.
                if (inputTransaction.getSettingsValues().mInputAttributes.isTypeNull()
                        || Constants.NOT_A_CURSOR_POSITION == mConnection.getExpectedSelectionEnd()) {
                    // There are three possible reasons to send a key event: either the field has
                    // type TYPE_NULL, in which case the keyboard should send events, or we are
                    // running in backward compatibility mode, or we don't know the cursor position.
                    // Before Jelly bean, the keyboard would simulate a hardware keyboard event on
                    // pressing enter or delete. This is bad for many reasons (there are race
                    // conditions with commits) but some applications are relying on this behavior
                    // so we continue to support it for older apps, so we retain this behavior if
                    // the app has target SDK < JellyBean.
                    // As for the case where we don't know the cursor position, it can happen
                    // because of bugs in the framework. But the framework should know, so the next
                    // best thing is to leave it to whatever it thinks is best.
                    sendDownUpKeyEvent(KeyEvent.KEYCODE_DEL);
                    int totalDeletedLength = 1;
                    if (mDeleteCount > Constants.DELETE_ACCELERATE_AT) {
                        // If this is an accelerated (i.e., double) deletion, then we need to
                        // consider unlearning here because we may have already reached
                        // the previous word, and will lose it after next deletion.
                        hasUnlearnedWordBeingDeleted |= unlearnWordBeingDeleted(
                                inputTransaction.getSettingsValues(), currentKeyboardScript);
                        sendDownUpKeyEvent(KeyEvent.KEYCODE_DEL);
                        totalDeletedLength++;
                    }
                    StatsUtils.onBackspacePressed(totalDeletedLength);
                } else {
                    final int codePointBeforeCursor = mConnection.getCodePointBeforeCursor();
                    if (codePointBeforeCursor == Constants.NOT_A_CODE) {
                        // HACK for backward compatibility with broken apps that haven't realized
                        // yet that hardware keyboards are not the only way of inputting text.
                        // Nothing to delete before the cursor. We should not do anything, but many
                        // broken apps expect something to happen in this case so that they can
                        // catch it and have their broken interface react. If you need the keyboard
                        // to do this, you're doing it wrong -- please fix your app.
                        //  To make this more interesting, web browsers, and apps that are basically
                        // browsers under the hood, in too many cases don't understand "deleteSurroundingText".
                        // So we try to send a backspace keypress instead.
                        if ((getCurrentInputEditorInfo().inputType & InputType.TYPE_MASK_VARIATION)
                                == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT)
                            sendDownUpKeyEvent(KeyEvent.KEYCODE_DEL);
                        else mConnection.deleteTextBeforeCursor(1);
                        // TODO: Add a new StatsUtils method onBackspaceWhenNoText()
                        return;
                    }
                    // fork, stage 96 (owner, build 53: "tägliche" came back as "täglich"): a delete that reaches a word before the
                    // keyboard resumed it (fast deletes, a slow app) is a delete of that word too; remember its form before
                    noteWordBeforePlainDelete();
                    int lengthToDelete = mConnection.getCharCountToDeleteBeforeCursor();
                    mConnection.deleteTextBeforeCursor(lengthToDelete);
                    int totalDeletedLength = lengthToDelete;
                    if (mDeleteCount > Constants.DELETE_ACCELERATE_AT) {
                        // If this is an accelerated (i.e., double) deletion, then we need to
                        // consider unlearning here because we may have already reached
                        // the previous word, and will lose it after next deletion.
                        hasUnlearnedWordBeingDeleted |= unlearnWordBeingDeleted(
                                inputTransaction.getSettingsValues(), currentKeyboardScript);
                        final int codePointBeforeCursorToDeleteAgain =
                                mConnection.getCodePointBeforeCursor();
                        if (codePointBeforeCursorToDeleteAgain != Constants.NOT_A_CODE) {
                            noteWordBeforePlainDelete(); // fork, stage 96 (review): the second delete of this key may be the first of the word
                            int lengthToDeleteAgain = mConnection.getCharCountToDeleteBeforeCursor();
                            mConnection.deleteTextBeforeCursor(lengthToDeleteAgain);
                            totalDeletedLength += lengthToDeleteAgain;
                        }
                    }
                    StatsUtils.onBackspacePressed(totalDeletedLength);
                    final String remainingWord = wordEndingAtCursor();
                    mWordBeforeDelete.afterDelete(remainingWord); // fork, stage 96: empty (no word left) forgets it
                    if (inputTransaction.getSettingsValues().mReactiveDeleteLiveWord && !remainingWord.isEmpty()) {
                        showLiveDeleteWord(remainingWord);
                    }
                }
            }
            if (!hasUnlearnedWordBeingDeleted) {
                // Consider unlearning the word being deleted (if we have not done so already).
                unlearnWordBeingDeleted(
                        inputTransaction.getSettingsValues(), currentKeyboardScript);
            }
            if (mConnection.hasSlowInputConnection()) {
                if (!inputTransaction.getSettingsValues().mReactiveDeleteLiveWord || wordEndingAtCursor().isEmpty()) {
                    mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
                }
                // fork, stage 89b: a slow app no longer loses the word for ten minutes; resume once the deleting pauses (debounced, off the key)
                mLatinIME.mHandler.postResumeSuggestions(true /* shouldDelay */);
            } else if (inputTransaction.getSettingsValues().needsToLookupSuggestions()
                    && inputTransaction.getSettingsValues().mSpacingAndPunctuations.mCurrentLanguageHasSpaces) {
                restartSuggestionsOnWordTouchedByCursor(inputTransaction.getSettingsValues(), currentKeyboardScript);
            }
        }
    }

    /**
     * Reversible (mReactiveDeleteLiveWord): pushes the live edited/previous word stem to the left slot
     * immediately on Backspace without waiting for the 100ms suggestion debounce or dictionary thread.
     */
    private void showLiveDeleteWord(final String liveWord) {
        if (liveWord.isEmpty() || !Settings.getValues().needsToLookupSuggestions()) return;
        final SuggestedWords arranged = helium314.keyboard.agent.CurrentWordShown.arrange(
                SuggestedWords.getEmptyInstance(), liveWord, liveWord, null);
        mLatinIME.mHandler.setSuggestions(arranged);
    }

    String getWordAtCursor(final SettingsValues settingsValues, final String currentKeyboardScript) {
        if (!mConnection.hasSelection()
                && settingsValues.needsToLookupSuggestions()
                && settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces) {
            final TextRange range = mConnection.getWordRangeAtCursor(settingsValues.mSpacingAndPunctuations, currentKeyboardScript);
            if (range != null) {
                return range.mWord.toString();
            }
        }
        return "";
    }

    boolean unlearnWordBeingDeleted(
            final SettingsValues settingsValues, final String currentKeyboardScript) {
        if (mConnection.hasSlowInputConnection()) {
            // TODO: Refactor unlearning so that it does not incur any extra calls
            // to the InputConnection. That way it can still be performed on a slow
            // InputConnection.
            Log.w(TAG, "Skipping unlearning due to slow InputConnection.");
            return false;
        }
        // If we just started backspacing to delete a previous word (but have not
        // entered the composing state yet), unlearn the word.
        // TODO: Consider tracking whether or not this word was typed by the user.
        if (!mConnection.isCursorFollowedByWordCharacter(settingsValues.mSpacingAndPunctuations)) {
            final String wordBeingDeleted = getWordAtCursor(settingsValues, currentKeyboardScript);
            if (!TextUtils.isEmpty(wordBeingDeleted)) {
                unlearnWord(wordBeingDeleted, settingsValues, DictionaryFacilitator.UnlearnEvent.BACKSPACE);
                return true;
            }
        }
        return false;
    }

    void unlearnWord(String word, SettingsValues settingsValues, DictionaryFacilitator.UnlearnEvent event) {
        NgramContext ngramContext = mConnection.getNgramContextFromNthPreviousWord(settingsValues.mSpacingAndPunctuations, 2);
        long timeStampInSeconds = TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis());
        mDictionaryFacilitator.unlearnFromUserHistory(word, ngramContext, timeStampInSeconds, event);
    }

    /**
     * Handle a press on the language switch key (the "globe key")
     */
    private void handleLanguageSwitchKey() {
        mLatinIME.switchToNextSubtype();
    }

    /**
     * Swap a space with a space-swapping punctuation sign.
     * <p>
     * This method will check that there are two characters before the cursor and that the first
     * one is a space before it does the actual swapping.
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     * @return true if the swap has been performed, false if it was prevented by preliminary checks.
     */
    private boolean trySwapSwapperAndSpace(final Event event,
            final InputTransaction inputTransaction) {
        final int codePointBeforeCursor = mConnection.getCodePointBeforeCursor();
        if (Constants.CODE_SPACE != codePointBeforeCursor) {
            return false;
        }
        mConnection.deleteTextBeforeCursor(1);
        final String text = event.getTextToCommit() + " ";
        mConnection.commitText(text, 1);
        inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
        return true;
    }

    /*
     * Strip a trailing space if necessary and returns whether it's a swap weak space situation.
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     * @return whether we should swap the space instead of removing it.
     */
    private boolean tryStripSpaceAndReturnWhetherShouldSwapInstead(final Event event,
            final InputTransaction inputTransaction) {
        final int codePoint = event.getCodePoint();
        if (codePoint == INLINE_EMOJI_SEARCH_MARKER && mEmojiDictionaryFacilitator != null) {
            // Avoid interfering with inline emoji search
            return false;
        }

        final boolean isFromSuggestionStrip = event.isSuggestionStripPress();
        if (Constants.CODE_ENTER == codePoint &&
                SpaceState.SWAP_PUNCTUATION == inputTransaction.getSpaceState()) {
            mConnection.removeTrailingSpace();
            return false;
        }
        if ((SpaceState.WEAK == inputTransaction.getSpaceState()
                || SpaceState.SWAP_PUNCTUATION == inputTransaction.getSpaceState())
                && isFromSuggestionStrip) {
            if (inputTransaction.getSettingsValues().isUsuallyPrecededBySpace(codePoint)) {
                return false;
            }
            if (inputTransaction.getSettingsValues().isUsuallyFollowedBySpace(codePoint)) {
                return true;
            }
            mConnection.removeTrailingSpace();
        }
        return false;
    }

    public void startDoubleSpacePeriodCountdown(final InputTransaction inputTransaction) {
        mDoubleSpacePeriodCountdownStart = inputTransaction.getTimestamp();
    }

    public void cancelDoubleSpacePeriodCountdown() {
        mDoubleSpacePeriodCountdownStart = 0;
    }

    public boolean isDoubleSpacePeriodCountdownActive(final InputTransaction inputTransaction) {
        return inputTransaction.getTimestamp() - mDoubleSpacePeriodCountdownStart
                < inputTransaction.getSettingsValues().mDoubleSpacePeriodTimeout;
    }

    /**
     * Apply the double-space-to-period transformation if applicable.
     * <p>
     * The double-space-to-period transformation means that we replace two spaces with a
     * period-space sequence of characters. This typically happens when the user presses space
     * twice in a row quickly.
     * This method will check that the double-space-to-period is active in settings, that the
     * two spaces have been input close enough together, that the typed character is a space
     * and that the previous character allows for the transformation to take place. If all of
     * these conditions are fulfilled, this method applies the transformation and returns true.
     * Otherwise, it does nothing and returns false.
     *
     * @param event The event to handle.
     * @param inputTransaction The transaction in progress.
     * @return true if we applied the double-space-to-period transformation, false otherwise.
     */
    private boolean tryPerformDoubleSpacePeriod(final Event event,
            final InputTransaction inputTransaction) {
        // Check the setting, the typed character and the countdown. If any of the conditions is
        // not fulfilled, return false.
        if (!inputTransaction.getSettingsValues().mUseDoubleSpacePeriod
                || Constants.CODE_SPACE != event.getCodePoint()
                || !isDoubleSpacePeriodCountdownActive(inputTransaction)) {
            return false;
        }
        // We only do this when we see one space and an accepted code point before the cursor.
        // The code point may be a surrogate pair but the space may not, so we need 3 chars.
        final CharSequence lastTwo = mConnection.getTextBeforeCursor(3, 0);
        if (null == lastTwo) return false;
        final int length = lastTwo.length();
        if (length < 2) return false;
        if (lastTwo.charAt(length - 1) != Constants.CODE_SPACE) {
            return false;
        }
        // We know there is a space in pos -1, and we have at least two chars. If we have only two
        // chars, isSurrogatePairs can't return true as charAt(1) is a space, so this is fine.
        final int firstCodePoint = Character.isSurrogatePair(lastTwo.charAt(0), lastTwo.charAt(1))
                        ? Character.codePointAt(lastTwo, length - 3)
                        : lastTwo.charAt(length - 2);
        if (canBeFollowedByDoubleSpacePeriod(firstCodePoint)) {
            cancelDoubleSpacePeriodCountdown();
            mConnection.deleteTextBeforeCursor(1);
            final String textToInsert = inputTransaction.getSettingsValues().mSpacingAndPunctuations
                    .mSentenceSeparatorAndSpace;
            mConnection.commitText(textToInsert, 1);
            inputTransaction.requireShiftUpdate(InputTransaction.SHIFT_UPDATE_NOW);
            inputTransaction.setRequiresUpdateSuggestions();
            return true;
        }
        return false;
    }

    /**
     * Returns whether this code point can be followed by the double-space-to-period transformation.
     * <p>
     * See #maybeDoubleSpaceToPeriod for details.
     * Generally, most word characters can be followed by the double-space-to-period transformation,
     * while most punctuation can't. Some punctuation however does allow for this to take place
     * after them, like the closing parenthesis for example.
     *
     * @param codePoint the code point after which we may want to apply the transformation
     * @return whether it's fine to apply the transformation after this code point.
     */
    private static boolean canBeFollowedByDoubleSpacePeriod(final int codePoint) {
        // TODO: This should probably be a blacklist rather than a whitelist.
        // TODO: This should probably be language-dependant...
        return Character.isLetterOrDigit(codePoint)
                || codePoint == Constants.CODE_SINGLE_QUOTE
                || codePoint == Constants.CODE_DOUBLE_QUOTE
                || codePoint == Constants.CODE_CLOSING_PARENTHESIS
                || codePoint == Constants.CODE_CLOSING_SQUARE_BRACKET
                || codePoint == Constants.CODE_CLOSING_CURLY_BRACKET
                || codePoint == Constants.CODE_CLOSING_ANGLE_BRACKET
                || codePoint == Constants.CODE_PLUS
                || codePoint == Constants.CODE_PERCENT
                || Character.getType(codePoint) == Character.OTHER_SYMBOL;
    }

    /**
     * Performs a recapitalization event.
     * @param settingsValues The current settings values.
     */
    private void performRecapitalization(SettingsValues settingsValues) {
        if (!mConnection.hasSelection() || !mRecapitalizeStatus.isEnabled()) {
            return; // No selection or recapitalize is disabled for now
        }
        int selectionStart = mConnection.getExpectedSelectionStart();
        int selectionEnd = mConnection.getExpectedSelectionEnd();
        int numCharsSelected = selectionEnd - selectionStart;
        if (numCharsSelected > Constants.MAX_CHARACTERS_FOR_RECAPITALIZATION
                || numCharsSelected < -Constants.MAX_CHARACTERS_FOR_RECAPITALIZATION) {
            // We bail out if we have too many characters for performance reasons. We don't want
            // to suck possibly multiple-megabyte data.
            return;
        }
        // If we have a recapitalize in progress, use it; otherwise, start a new one.
        if (!mRecapitalizeStatus.isStarted()
                || !mRecapitalizeStatus.isSetAt(selectionStart, selectionEnd)) {
            CharSequence selectedText = mConnection.getSelectedText(0 /* flags, 0 for no styles */);
            if (TextUtils.isEmpty(selectedText)) return; // Race condition with the input connection
            mRecapitalizeStatus.start(selectedText.toString(), selectionStart, settingsValues.mLocale,
                    settingsValues.mSpacingAndPunctuations.mSortedWordSeparators);
        }
        mConnection.finishComposingText();
        mRecapitalizeStatus.rotate();
        mConnection.setSelection(selectionEnd, selectionEnd);
        mConnection.deleteTextBeforeCursor(numCharsSelected);
        TextPlacement replacement = mRecapitalizeStatus.textReplacement();
        mConnection.commitText(replacement.text, 0);
        mConnection.setSelection(replacement.startPosition, replacement.endPosition());
    }

    private void performAdditionToUserHistoryDictionary(final SettingsValues settingsValues,
            final String suggestion, @NonNull final NgramContext ngramContext) {
        performAdditionToUserHistoryDictionary(settingsValues, suggestion, ngramContext, false);
    }

    /**
     * [privateDecided] (fork, third review 44/45): the word was checked against private texts when it
     * was taken ({@link #mWordBeingCorrectedByCursor}, learned without n-gram context), so the text at
     * the new cursor does not block it; the memory still checks there, it reads that text.
     */
    private void performAdditionToUserHistoryDictionary(final SettingsValues settingsValues,
            final String suggestion, @NonNull final NgramContext ngramContext, final boolean privateDecided) {
        if (mAgentHistorySuppressed) return;
        // fork (B4, second review): neither a private text nor a word whose n-gram context it is (the
        // word before the cursor and the ones before it) is learned
        final boolean privateContext = mPrivateRanges.touchesLearningContext(mPrivateEditor, helium314.keyboard.latin.define.DecoderSpecificConstants.MAX_PREV_WORD_COUNT_FOR_N_GRAM + 1);
        if (privateContext && !privateDecided) return;
        // a typed command (e.g. "@math") is no word of the user's
        if (helium314.keyboard.agent.KeyboardCommands.isCommandWord(suggestion)
                || helium314.keyboard.agent.KeyboardCommands.guardsTextBefore(
                        mConnection.getTextBeforeCursor(dev.agentkeyboard.core.CommandSyntax.LOOKBACK + 1, 0))) return;
        // For addition to user history we want suggestions (even if just for autocorrect) or a gestured word.
        // That's to avoid unintended additions in some sensitive fields, or fields that
        // expect to receive non-words.
        if ((!settingsValues.needsToLookupSuggestions() && !mWordComposer.isBatchMode()) || TextUtils.isEmpty(suggestion))
            return;
        boolean wasAutoCapitalized = mWordComposer.wasAutoCapitalized() && !mWordComposer.isMostlyCaps();
        String word = StringUtilsKt.stripTrailingSeparatorsAndConnectors(suggestion, settingsValues.mSpacingAndPunctuations);
        if (settingsValues.mIncognitoModeEnabled) {
            // don't add to history, but still adjust confidences
            // otherwise incognito input fields can be very annoying when the wrong language is active
            mDictionaryFacilitator.adjustConfidences(word, wasAutoCapitalized);
            return;
        }
        if (mConnection.hasSlowInputConnection()) {
            // Since we don't unlearn when the user backspaces on a slow InputConnection,
            // turn off learning to guard against adding typos that the user later deletes.
            Log.w(TAG, "Skipping learning due to slow InputConnection.");
            // but we still want to adjust confidences for multilingual typing
            mDictionaryFacilitator.adjustConfidences(word, wasAutoCapitalized);
            return;
        }
        // fork, stage 46: the memory learns phrases, own words and abbreviations from the same committed words (opt-in, see Memory)
        if (!privateContext) helium314.keyboard.agent.Memory.onWordCommitted(mLatinIME, settingsValues, mLatinIME.getCurrentInputEditorInfo(), word,
                mWordComposer.isComposingWord() && !mWordComposer.isBatchMode() && !mWordComposer.isResumed() ? mWordComposer.getTypedWord() : null,
                () -> mConnection.getTextBeforeCursor(helium314.keyboard.agent.Memory.LOOKBACK, 0), mConnection.getExpectedSelectionStart());
        final int timeStampInSeconds = (int)TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis());
        mDictionaryFacilitator.addToUserHistory(word, wasAutoCapitalized, ngramContext,
                timeStampInSeconds, settingsValues.mBlockPotentiallyOffensive);
    }

    private void addToHistoryIfEmoji(final String text, final SettingsValues settingsValues) {
        if (mAgentHistorySuppressed) return;
        if (mLastComposedWord == LastComposedWord.NOT_A_COMPOSED_WORD // we want a last composed word, also to avoid storing consecutive emojis
            || mWordComposer.isComposingWord() // emoji will be part of the word in this case, better do nothing
            || !settingsValues.mBigramPredictionEnabled // this is only for next word suggestions, so they need to be enabled
            || settingsValues.mIncognitoModeEnabled
            || !settingsValues.needsToLookupSuggestions()
            || !StringUtilsKt.isEmoji(text)
            || mConnection.hasSlowInputConnection()
        ) return;
        mLastComposedWord = LastComposedWord.NOT_A_COMPOSED_WORD; // avoid storing consecutive emojis

        // commit emoji to dictionary, so it ends up in history and can be suggested as next word
        mDictionaryFacilitator.addToUserHistory(
            text,
            false,
            mConnection.getNgramContextFromNthPreviousWord(settingsValues.mSpacingAndPunctuations, 2),
            (int) TimeUnit.MILLISECONDS.toSeconds(System.currentTimeMillis()),
            settingsValues.mBlockPotentiallyOffensive
        );
    }

    public void performUpdateSuggestionStripSync(final SettingsValues settingsValues, final int inputStyle) {
        performUpdateSuggestionStripSync(settingsValues, inputStyle, true);
    }

    /**
     * @param showOnStrip fork, stage 84: false only for a separator that shows the neutral strip right after: the suggestions
     * are still taken (the autocorrection comes from them) but the strip is not built for them just to be replaced.
     */
    private void performUpdateSuggestionStripSync(final SettingsValues settingsValues, final int inputStyle,
            final boolean showOnStrip) {
        long startTimeMillis = 0;
        if (DebugFlags.DEBUG_ENABLED) {
            startTimeMillis = SystemClock.elapsedRealtime();
            Log.d(TAG, "performUpdateSuggestionStripSync()");
        }
        mLateSuggestions = null; // fork, stage 126: the answer to an older request is not wanted any more
        // Check if we have a suggestion engine attached.
        if (!settingsValues.needsToLookupSuggestions()) {
            if (mWordComposer.isComposingWord()) {
                Log.w(TAG, "Called updateSuggestionsOrPredictions but suggestions were not "
                        + "requested!");
            }
            // Clear the suggestions strip.
            mSuggestionStripViewAccessor.setSuggestions(SuggestedWords.getEmptyInstance());
            return;
        }

        // fork, stage 114: with the cursor at a word its own word is shown, not the next one ("agent|": "darf"); a picked word is done
        final SuggestedWords touched = mWordComposer.isComposingWord() || inputStyle == SuggestedWords.INPUT_STYLE_NONE || !showOnStrip
                ? null : touchedWordForStrip();
        if (touched != null) {
            mSuggestionStripViewAccessor.setSuggestions(touched);
            return;
        }

        if (!mWordComposer.isComposingWord() && !settingsValues.mBigramPredictionEnabled) {
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
            return;
        }

        final AsyncResultHolder<SuggestedWords> holder = new AsyncResultHolder<>("Suggest");
        final LateSuggestions request = new LateSuggestions(holder, mWordComposer.getTypedWord(),
                mConnection.getExpectedSelectionStart(), mConnection.getExpectedSelectionEnd());
        mInputLogicHandler.getSuggestedWords(() -> getSuggestedWords(
            inputStyle, SuggestedWords.NOT_A_SEQUENCE_NUMBER,
            suggestedWords -> {
                // fork, stage 113 (owner: "Arbeitgeber rechte" under "Arbeitgeberrechte"): the suggestions of an earlier
                // part of the word are not kept when the engine has none for it; the typed word stands alone
                holder.set(suggestedWords);
                if (request.mGivenUp) mLatinIME.mHandler.post(() -> showLateSuggestions(request)); // fork, stage 126
            }
        ));
        // This line may cause the current thread to wait.
        SuggestedWords suggestedWords = holder.get(null,
                Constants.GET_SUGGESTED_WORDS_TIMEOUT);
        if (suggestedWords == null) { // fork, stage 126
            mLateSuggestions = request;
            request.mChip = mLatinIME.getStripChip();
            request.mGivenUp = true;
            suggestedWords = holder.get(null, 0); // it came just now, before the engine could see that nobody waits
        }
        if (suggestedWords != null) {
            mLateSuggestions = null;
            showSuggestedWords(suggestedWords, settingsValues, showOnStrip);
        }
        if (DebugFlags.DEBUG_ENABLED) {
            long runTimeMillis = SystemClock.elapsedRealtime() - startTimeMillis;
            Log.d(TAG, "performUpdateSuggestionStripSync() : " + runTimeMillis + " ms to finish");
        }
    }

    private void showSuggestedWords(final SuggestedWords suggestedWords, final SettingsValues settingsValues, final boolean showOnStrip) {
        // Prefer clipboard suggestions (if available and setting is enabled) over beginning of sentence predictions.
        if (!showOnStrip) {
            setSuggestedWords(suggestedWords); // fork, stage 84: what LatinIME.setSuggestions does first, without the strip
        } else if (!(suggestedWords.mInputStyle == SuggestedWords.INPUT_STYLE_BEGINNING_OF_SENTENCE_PREDICTION
                && mLatinIME.tryShowClipboardSuggestion())) {
            mSuggestionStripViewAccessor.setSuggestions(withPickedWord(settingsValues, suggestedWords)); // fork, stage 128
        }
        if (!suggestedWords.isEmpty() && settingsValues.mSuggestionsEnabled && isInlineEmojiSearchAction()) {
            mSuggestionStripViewAccessor.showSuggestionStrip();
        }
    }

    /**
     * Fork, stage 126: suggestions the main thread stopped waiting for, with the word and the cursor they were asked for. Their
     * answer was thrown away: the strip kept the words of the letters before, and the space after the word corrected nothing.
     */
    private static final class LateSuggestions {
        final AsyncResultHolder<SuggestedWords> mHolder;
        final String mTypedWord;
        final int mSelectionStart, mSelectionEnd;
        /** The chip in the strip when the main thread gave up: a later one stays, this one goes like with an answer in time. */
        @Nullable View mChip;
        /** Set by the main thread, read by the suggestion thread after it has set the answer. */
        volatile boolean mGivenUp;

        LateSuggestions(final AsyncResultHolder<SuggestedWords> holder, final String typedWord, final int selectionStart, final int selectionEnd) {
            mHolder = holder;
            mTypedWord = typedWord;
            mSelectionStart = selectionStart;
            mSelectionEnd = selectionEnd;
        }
    }

    /** The late suggestions that are still wanted; null: none. Main thread only. */
    @Nullable private LateSuggestions mLateSuggestions;

    /** Whether [late] is the answer to the last request and the word and the cursor are still those it was asked for. */
    private boolean isStillWanted(@Nullable final LateSuggestions late) {
        return late != null && late == mLateSuggestions && late.mTypedWord.equals(mWordComposer.getTypedWord())
                && late.mSelectionStart == mConnection.getExpectedSelectionStart()
                && late.mSelectionEnd == mConnection.getExpectedSelectionEnd();
    }

    /** On the main thread, once the engine is done with suggestions nobody waited for any more. */
    private void showLateSuggestions(final LateSuggestions late) {
        // a bar in use stays as it is; the words are kept for the correction when the word is committed
        if (!isStillWanted(late) || mLatinIME.isStripInUse(late.mTypedWord.isEmpty(), late.mChip)) return;
        mLateSuggestions = null;
        final SuggestedWords suggestedWords = late.mHolder.get(null, 0);
        if (suggestedWords != null && !mLatinIME.mHandler.hasPendingUpdateSuggestions())
            showSuggestedWords(suggestedWords, Settings.getValues(), true);
    }

    /** Before a word is committed: its late suggestions, waited for once more when a correction can come from them. */
    private void waitForLateSuggestions(final SettingsValues settingsValues, final boolean showOnStrip) {
        final LateSuggestions late = mLateSuggestions;
        if (!isStillWanted(late)) return;
        final SuggestedWords suggestedWords = late.mHolder.get(null,
                settingsValues.mAutoCorrectEnabled ? Constants.GET_SUGGESTED_WORDS_TIMEOUT : 0);
        mLateSuggestions = null;
        if (suggestedWords != null) showSuggestedWords(suggestedWords, settingsValues, showOnStrip);
    }

    /**
     * Fork, stage 128 (owner: "beim schreiben|" showed only "können", over the whole strip): while the next words are suggested right
     * behind a word that was picked or swiped, that word stands left of them ({@link helium314.keyboard.agent.CurrentWordShown#besidePredictions}).
     */
    private SuggestedWords withPickedWord(final SettingsValues settingsValues, final SuggestedWords suggestedWords) {
        if (!suggestedWords.isPrediction() || suggestedWords.isEmpty()) return suggestedWords;
        final String word = touchedWord(settingsValues, true /* afterPick */);
        return word.isEmpty() || mTouchedLettersAfter > 0 || !isResumableWord(settingsValues, word) ? suggestedWords
                : helium314.keyboard.agent.CurrentWordShown.besidePredictions(suggestedWords, word);
    }

    /**
     * Fork, stage 128: a tap on the word beside the predictions resumes it (its alternatives appear) instead of writing it a
     * second time behind a space.
     * @return false if {@code suggestionInfo} is not that word: an ordinary pick.
     */
    public boolean resumeWordBesidePredictions(final SettingsValues settingsValues, final SuggestedWordInfo suggestionInfo,
            final String currentKeyboardScript) {
        if (mWordComposer.isComposingWord()
                || !helium314.keyboard.agent.CurrentWordShown.isWordBesidePredictions(mSuggestedWords, suggestionInfo)) return false;
        final TextRange range = mConnection.getWordRangeAtCursor(settingsValues.mSpacingAndPunctuations, currentKeyboardScript);
        // an umlaut written as two characters ends a word there: only its last letters would be resumed and replaced, so it stays as it is
        if (range != null && !suggestionInfo.mWord.contentEquals(range.mWord)) return true;
        final int spaceState = mSpaceState;
        mSpaceState = SpaceState.NONE; // the automatic space of the pick would come before an alternative
        restartSuggestionsOnWordTouchedByCursor(settingsValues, currentKeyboardScript);
        if (!mWordComposer.isComposingWord()) mSpaceState = spaceState; // a word in a link is not resumed: the next one still needs its space
        return true;
    }

    /**
     * Check if the cursor is touching a word. If so, restart suggestions on this word, else
     * do nothing.
     *
     * @param settingsValues the current values of the settings.
     */
    public void restartSuggestionsOnWordTouchedByCursor(final SettingsValues settingsValues,
            // TODO: remove this argument, put it into settingsValues
            final String currentKeyboardScript) {
        if (readAgainAfterFailure(settingsValues)) return;
        // HACK: We may want to special-case some apps that exhibit bad behavior in case of
        // recorrection. This is a temporary, stopgap measure that will be removed later.
        // TODO: remove this.
        if (!settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces
                // If no suggestions are requested, don't try restarting suggestions.
                || !settingsValues.needsToLookupSuggestions()
                // If we are currently in a batch input, we must not resume suggestions, or the result
                // of the batch input will replace the new composition. This may happen in the corner case
                // that the app moves the cursor on its own accord during a batch input.
                || mInputLogicHandler.isInBatchInput()
                // If the cursor is not touching a word, or if there is a selection, return right away.
                || mConnection.hasSelection()
                // If we don't know the cursor location, return.
                || mConnection.getExpectedSelectionStart() < 0) {
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
            return;
        }

        updateInlineEmojiSearch();
        if (isInlineEmojiSearchAction()) {
            mInputLogicHandler.getSuggestedWords(() -> getSuggestedWords(SuggestedWords.INPUT_STYLE_TYPING,
                SuggestedWords.NOT_A_SEQUENCE_NUMBER, this::doShowSuggestionsAndClearAutoCorrectionIndicator));
            return;
        }

        if (!mConnection.isCursorTouchingWord(settingsValues.mSpacingAndPunctuations, true /* checkTextAfter */)) {
            // Show predictions.
            mWordComposer.setCapitalizedModeAtStartComposingTime(CapsMode.OFF);
            mLatinIME.mHandler.postUpdateSuggestionStrip(SuggestedWords.INPUT_STYLE_RECORRECTION);
            // "unselect" the previous text
            mConnection.finishComposingText();
            return;
        }
        final TextRange range = mConnection.getWordRangeAtCursor(settingsValues.mSpacingAndPunctuations, currentKeyboardScript);
        if (null == range) return; // Happens if we don't have an input connection at all
        // fork (B4, second review): a word that is or touches a private text never becomes the composing word
        if (privateTextAtCursor(range.getNumberOfCharsInWordBeforeCursor(), range.getNumberOfCharsInWordAfterCursor())) {
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
            return;
        }
        if (range.length() <= 0) {
            // Race condition, or touching a word in a non-supported script.
            mLatinIME.setNeutralSuggestionStrip();
            mConnection.finishComposingText();
            return;
        }
        // If for some strange reason (editor bug or so) we measure the text before the cursor as
        // longer than what the entire text is supposed to be, the safe thing to do is bail out.
        if (range.mHasUrlSpans) {
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
            return;
        }
        // If there are links, we don't resume suggestions. Making
        // edits to a linkified text through batch commands would ruin the URL spans, and unless
        // we take very complicated steps to preserve the whole link, we can't do things right so
        // we just do not resume because it's safer.
        if (!isResumableWord(settingsValues, range.mWord.toString())) {
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
            // "unselect" the previous text
            mConnection.finishComposingText();
            return;
        }
        restartSuggestions(range);
    }

    /**
     * Fork, stage 114 (owner: the word stands left in the strip, a moment later the strip is empty): an app that rebuilds its field
     * (Compose) does not answer for a moment. The connection then forgets the cursor, and nothing asked again before the next key. Here
     * the text is read again at the cursor the app reported last, at most [MAX_READS_AFTER_FAILURE] times with growing pauses (0.1
     * to 1.6 seconds; the five tries of [retryResetCachesAndReturnSuccess] follow each other without a pause).
     *
     * @return whether the text still cannot be read and a further try is waiting (the strip stays as it is until then)
     */
    private boolean readAgainAfterFailure(final SettingsValues settingsValues) {
        if (mConnection.getExpectedSelectionStart() >= 0 || !settingsValues.needsToLookupSuggestions()) {
            mReadsAfterFailure = 0;
            return false;
        }
        if (findCursorAgain() || ++mReadsAfterFailure > MAX_READS_AFTER_FAILURE) {
            mReadsAfterFailure = 0;
            return false;
        }
        mLatinIME.mHandler.postResumeSuggestionsIn(FIRST_READ_AFTER_FAILURE_MILLIS << (mReadsAfterFailure - 1));
        return true;
    }

    /** Reads the text at the cursor the app reported last when the connection has forgotten it; whether the cursor is known now. */
    private boolean findCursorAgain() {
        if (mConnection.getExpectedSelectionStart() >= 0) return true;
        if (mReportedSelectionStart < 0 || !mConnection.resetCachesUponCursorMoveAndReturnSuccess(
                mReportedSelectionStart, mReportedSelectionEnd, false)) return false;
        mConnection.tryFixIncorrectCursorPosition();
        return mConnection.getExpectedSelectionStart() >= 0;
    }

    /**
     * Fork, stage 114: some apps end the composition on their own (Compose fields). The word is taken up again 100 ms later
     * ([restartSuggestions]), but the next key, pick or swipe can be faster and would write the whole word a second time behind the first
     * ("TestingTestings"). So before any input the region is set again when the text at the cursor is our word; otherwise our side of the
     * composition ends too.
     */
    private void restoreComposition() {
        if (!mCompositionDoubtful) return;
        mCompositionDoubtful = false;
        if (!mWordComposer.isComposingWord()) return;
        final String word = mWordComposer.getTypedWord();
        final int before = word.offsetByCodePoints(0, mWordComposer.isCursorFrontOrMiddleOfComposingWord()
                ? mWordComposer.getCursorPositionWithinWord() : word.codePointCount(0, word.length()));
        if (findCursorAgain() && !mConnection.hasSelection() && mConnection.getExpectedSelectionStart() >= before
                && TextUtils.equals(word.substring(0, before), before == 0 ? "" : mConnection.getTextBeforeCursor(before, 0))
                && TextUtils.equals(word.substring(before), before == word.length() ? "" : mConnection.getTextAfterCursor(word.length() - before, 0))) {
            final int start = mConnection.getExpectedSelectionStart() - before;
            mConnection.setComposingRegion(start, start + word.length());
            return;
        }
        mConnection.finishComposingText();
        resetComposingState(true /* alsoResetLastComposedWord */);
    }

    /** Fork, stage 114: the cursor the app reported (start of input, selection update); the connection forgets it when a read fails. */
    public void selectionReported(final int start, final int end) {
        mReportedSelectionStart = start;
        mReportedSelectionEnd = end;
        mReadsAfterFailure = 0;
    }

    /**
     * Fork, stage 114: the word that ends at or contains the cursor while no composition runs, or "". Only for the strip and only where
     * suggestions are allowed: none for a selection, a private text, a part of an address, or a word just picked or swiped (its space is
     * still to come, the next word is suggested). Reads the connection's cache; the app is asked only when a word ends at the cursor.
     */
    @NonNull private String touchedWord(final SettingsValues settingsValues) {
        return touchedWord(settingsValues, false);
    }

    /** [afterPick]: also a word just picked or swiped (stage 128), then with its hyphens, as a tap on it resumes it ("E-Mail", not "Mail"). */
    @NonNull private String touchedWord(final SettingsValues settingsValues, final boolean afterPick) {
        mTouchedLettersAfter = 0;
        if (!settingsValues.needsToLookupSuggestions() || !settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces
                || mWordComposer.isComposingWord() || mInputLogicHandler.isInBatchInput() || mConnection.hasSelection()
                || mConnection.getExpectedSelectionStart() < 0 || mSpaceState == SpaceState.PHANTOM && !afterPick || isInlineEmojiSearchAction()) return "";
        final CharSequence before = mConnection.getTextBeforeCursor(MAX_TOUCHED_WORD, 0);
        int start = before == null ? 0 : wordStartIn(before);
        while (afterPick && start > 1 && settingsValues.mSpacingAndPunctuations.isWordConnector(before.charAt(start - 1))
                && isWordLetter(Character.codePointBefore(before, start - 1))) start = wordStartIn(before.subSequence(0, start - 1));
        if (afterPick && start > 0 && (before.charAt(start - 1) == '.' || settingsValues.mSpacingAndPunctuations.isWordConnector(before.charAt(start - 1)))) return "";
        if (before == null || start == before.length() || privateTextAtCursor(before.length() - start, 0)) return "";
        if (start > 0 && (Character.isDigit(before.charAt(start - 1)) || "@/_#\\".indexOf(before.charAt(start - 1)) >= 0)) return "";
        final String word = before.subSequence(start, before.length()).toString();
        if (mConnection.hasSlowInputConnection()) return word;
        final String behind = wordLettersBehindCursor();
        mTouchedLettersAfter = behind.length();
        return word + behind;
    }
    /** How much of the last {@link #touchedWord} stands behind the cursor. */
    private int mTouchedLettersAfter = 0;

    /** Fork, stage 114: the rest of the word the cursor stands in, or "". */
    @NonNull private String wordLettersBehindCursor() {
        final CharSequence after = mConnection.getTextAfterCursor(MAX_TOUCHED_WORD, 0);
        int end = 0;
        while (after != null && end < after.length() && isWordLetter(Character.codePointAt(after, end)))
            end += Character.charCount(Character.codePointAt(after, end));
        return end == 0 ? "" : after.subSequence(0, end).toString();
    }

    private static boolean isApostrophe(final int codePoint) { return codePoint == '\'' || codePoint == '’'; }

    private static boolean isWordLetter(final int codePoint) {
        final int type = Character.getType(codePoint); // a mark belongs to its letter (Hindi vowels, an umlaut written as two characters)
        return Character.isLetter(codePoint) || isApostrophe(codePoint)
                || type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK;
    }

    private static int wordStartIn(final CharSequence before) {
        int start = before.length();
        while (start > 0 && isWordLetter(Character.codePointBefore(before, start)))
            start -= Character.charCount(Character.codePointBefore(before, start));
        return start;
    }

    /** Fork, stage 114: the strip for the word at the cursor that is not composed (yet), or null when there is none. */
    @Nullable public SuggestedWords touchedWordForStrip() {
        final String word = touchedWord(Settings.getValues());
        return word.isEmpty() ? null
                : helium314.keyboard.agent.CurrentWordShown.arrange(SuggestedWords.getEmptyInstance(), word, word, null);
    }

    /**
     * Fork, stage 114: the strip shows words for the word at the cursor, but the app has ended the composition: a picked word must replace
     * that word, not follow it ("TestingTesting"). Stage 123 (review): exactly the letters the strip shows are composed; what the resuming
     * counts as the word can be longer ("-Zimmer" in "5-Zimmer") or nothing (another script), and the word was written twice.
     * Returns false when the pick must not write anything: a word in a link stays as it is, and one that cannot be found may not be doubled.
     */
    private boolean composeTouchedWordForPick(final SettingsValues settingsValues, final String script) {
        final SuggestedWordInfo typed = mSuggestedWords.mTypedWordInfo;
        if (typed == null || mSuggestedWords.isPrediction() || mWordComposer.isComposingWord()) return true;
        if (!findCursorAgain()) return false;
        if (!typed.mWord.equals(touchedWord(settingsValues))) return true;
        final TextRange range = mConnection.getWordRangeAtCursor(settingsValues.mSpacingAndPunctuations, script);
        if (range != null && range.mHasUrlSpans) return false;
        final int cursor = mConnection.getExpectedSelectionStart();
        final int[] codePoints = StringUtils.toCodePointArray(typed.mWord);
        takeUp(typed.mWord); // fork, stage 136
        mWordComposer.setComposingWord(codePoints, mLatinIME.getCoordinatesForCurrentKeyboard(codePoints));
        final int before = typed.mWord.length() - mTouchedLettersAfter;
        mWordComposer.setCursorPositionWithinWord(typed.mWord.codePointCount(0, before));
        mConnection.setComposingRegion(cursor - before, cursor + mTouchedLettersAfter);
        return true;
    }

    private void restartSuggestions(final TextRange range) {
        mLateSuggestions = null; // fork, stage 126: a word the user went back to is not corrected
        final int numberOfCharsInWordBeforeCursor = range.getNumberOfCharsInWordBeforeCursor();
        final int expectedCursorPosition = mConnection.getExpectedSelectionStart();
        if (numberOfCharsInWordBeforeCursor > expectedCursorPosition) return;
        final ArrayList<SuggestedWordInfo> suggestions = new ArrayList<>();
        final String typedWordString = range.mWord.toString();
        final SuggestedWordInfo typedWordInfo = new SuggestedWordInfo(typedWordString,
                "" /* prevWordsContext */, SuggestedWords.MAX_SUGGESTIONS + 1,
                SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED,
                SuggestedWordInfo.NOT_AN_INDEX /* indexOfTouchPointOfSecondWord */,
                SuggestedWordInfo.NOT_A_CONFIDENCE /* autoCommitFirstWordConfidence */);
        suggestions.add(typedWordInfo);
        int i = 0;
        for (final SuggestionSpan span : range.getSuggestionSpansAtWord()) {
            for (final String s : span.getSuggestions()) {
                ++i;
                if (!TextUtils.equals(s, typedWordString)) {
                    suggestions.add(new SuggestedWordInfo(s,
                            "" /* prevWordsContext */, SuggestedWords.MAX_SUGGESTIONS - i,
                            SuggestedWordInfo.KIND_RESUMED, Dictionary.DICTIONARY_RESUMED,
                            SuggestedWordInfo.NOT_AN_INDEX /* indexOfTouchPointOfSecondWord */,
                            SuggestedWordInfo.NOT_A_CONFIDENCE
                                    /* autoCommitFirstWordConfidence */));
                }
            }
        }
        // fork, stage 48: the typed form of a corrected word comes first in the strip
        final int wordStart = expectedCursorPosition - numberOfCharsInWordBeforeCursor;
        final String typedFirst = mTypedWordFirst.resumed(wordStart, typedWordString);
        takeUp(typedWordString); // fork, stage 136
        final int[] codePoints = StringUtils.toCodePointArray(typedWordString);
        mWordComposer.setComposingWord(codePoints, mLatinIME.getCoordinatesForCurrentKeyboard(codePoints));
        mWordComposer.setCursorPositionWithinWord(typedWordString.codePointCount(0, numberOfCharsInWordBeforeCursor));
        mConnection.setComposingRegion(wordStart,
                expectedCursorPosition + range.getNumberOfCharsInWordAfterCursor());
        mCompositionDoubtful = false; // fork, stage 114
        if (suggestions.size() <= 1) {
            // If there weren't any suggestion spans on this word, suggestions#size() will be 1
            // if shouldIncludeResumedWordInSuggestions is true, 0 otherwise. In this case, we
            // have no useful suggestions, so we will try to compute some for it instead.
            mInputLogicHandler.getSuggestedWords(() -> getSuggestedWords(SuggestedWords.INPUT_STYLE_TYPING,
                SuggestedWords.NOT_A_SEQUENCE_NUMBER, this::doShowSuggestionsAndClearAutoCorrectionIndicator));
        } else {
            // We found suggestion spans in the word. We'll create the SuggestedWords out of
            // them, and make willAutoCorrect false. We make typedWordValid false, because the
            // color of the word in the suggestion strip changes according to this parameter,
            // and false gives the correct color.
            final SuggestedWords suggestedWords = new SuggestedWords(suggestions,
                    null /* rawSuggestions */, typedWordInfo, false /* typedWordValid */,
                    false /* willAutoCorrect */, false /* isObsoleteSuggestions */,
                    SuggestedWords.INPUT_STYLE_RECORRECTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER);
            // fork, stages 96/114: the word at the cursor stands left here too
            final String original = mWordComposer.isCursorFrontOrMiddleOfComposingWord() ? null
                    : mWordBeforeDelete.originalFor(wordStart, typedWordString);
            final String left = original != null ? typedWordString : typedFirst != null ? typedFirst : typedWordString;
            doShowSuggestionsAndClearAutoCorrectionIndicator(
                    helium314.keyboard.agent.CurrentWordShown.arrange(suggestedWords, typedWordString, left, typedFirst));
        }
    }

    private void doShowSuggestionsAndClearAutoCorrectionIndicator(final SuggestedWords suggestedWords) {
        mIsAutoCorrectionIndicatorOn = false;
        mLatinIME.mHandler.setSuggestions(suggestedWords);
    }

    /**
     * Fork, stage 92 (Codex analysis P0): the check of the debug branch of [revertCommit], in every build. The text before the
     * cursor must be the committed word and its separator; otherwise a revert would delete the wrong characters, so the backspace
     * acts as a normal one. When no text is known, the old behaviour stays. The text comes from the connection's cache when it
     * holds enough: an app that changes the text without telling the keyboard is not seen (review L1).
     */
    private boolean revertTargetIsBeforeCursor() {
        final String expected = mLastComposedWord.mCommittedWord.toString() + mLastComposedWord.mSeparatorString;
        final CharSequence before = mConnection.getTextBeforeCursor(expected.length(), 0);
        if (before == null || before.length() < expected.length()) return true;
        return TextUtils.equals(expected, before.toString());
    }

    /**
     * Reverts a previous commit with auto-correction.
     * <p>
     * This is triggered upon pressing backspace just after a commit with auto-correction.
     *
     * @param inputTransaction The transaction in progress.
     */
    private void revertCommit(final InputTransaction inputTransaction) {
        revertCommit(inputTransaction, true);
    }

    private void revertCommit(final InputTransaction inputTransaction, final boolean requestUpdateSuggestions) {
        final CharSequence originallyTypedWord = mLastComposedWord.mTypedWord;
        final CharSequence committedWord = mLastComposedWord.mCommittedWord;
        final String committedWordString = committedWord.toString();
        final int cancelLength = committedWord.length();
        final String separatorString = mLastComposedWord.mSeparatorString;
        // If our separator is a space, we won't actually commit it,
        // but set the space state to PHANTOM so that a space will be inserted
        // on the next keypress
        final boolean usePhantomSpace = separatorString.equals(Constants.STRING_SPACE);
        // We want java chars, not codepoints for the following.
        final int separatorLength = separatorString.length();
        // TODO: should we check our saved separator against the actual contents of the text view?
        final int deleteLength = cancelLength + separatorLength;
        if (DebugFlags.DEBUG_ENABLED) {
            if (mWordComposer.isComposingWord()) {
                throw new RuntimeException("revertCommit, but we are composing a word");
            }
            final CharSequence wordBeforeCursor =
                    mConnection.getTextBeforeCursor(deleteLength, 0).subSequence(0, cancelLength);
            if (!TextUtils.equals(committedWord, wordBeforeCursor)) {
                throw new RuntimeException("revertCommit check failed: we thought we were "
                        + "reverting \"" + committedWord
                        + "\", but before the cursor we found \"" + wordBeforeCursor + "\"");
            }
        }
        mConnection.deleteTextBeforeCursor(deleteLength);
        if (!TextUtils.isEmpty(committedWord)) {
            unlearnWord(committedWordString, inputTransaction.getSettingsValues(), DictionaryFacilitator.UnlearnEvent.REVERT);
            // fork, stage 20a: an undone correction is not applied automatically again
            // (gesture input only corrects capitalization, which remember() does not store)
            // (stage 46, second review: the typed word is put back where the cursor is now)
            helium314.keyboard.agent.RejectedCorrections.remember(mLatinIME, originallyTypedWord.toString(),
                    committedWordString, inputTransaction.getSettingsValues(),
                    mConnection.hasSelection() ? -1 : mConnection.getExpectedSelectionStart());
            // stage 20b: a learned pair that was just undone is dropped
            helium314.keyboard.agent.TypoMemory.forget(mLatinIME, originallyTypedWord.toString(), committedWordString);
        }
        final String stringToCommit = originallyTypedWord +
                (usePhantomSpace ? "" : separatorString);
        final SpannableString textToCommit = new SpannableString(stringToCommit);
        if (committedWord instanceof SpannableString committedWordWithSuggestionSpans) {
            final Object[] spans = committedWordWithSuggestionSpans.getSpans(0,
                    committedWord.length(), Object.class);
            final int lastCharIndex = textToCommit.length() - 1;
            // We will collect all suggestions in the following array.
            final ArrayList<String> suggestions = new ArrayList<>();
            // First, add the committed word to the list of suggestions.
            suggestions.add(committedWordString);
            for (final Object span : spans) {
                // If this is a suggestion span, we check that the word is not the committed word.
                // That should mostly be the case.
                // Given this, we add it to the list of suggestions, otherwise we discard it.
                if (span instanceof final SuggestionSpan suggestionSpan) {
                    for (final String suggestion : suggestionSpan.getSuggestions()) {
                        if (!suggestion.equals(committedWordString)) {
                            suggestions.add(suggestion);
                        }
                    }
                } else {
                    // If this is not a suggestion span, we just add it as is.
                    textToCommit.setSpan(span, 0, lastCharIndex, committedWordWithSuggestionSpans.getSpanFlags(span));
                }
            }
            // Add the suggestion list to the list of suggestions.
            textToCommit.setSpan(new SuggestionSpan(mLatinIME, inputTransaction.getSettingsValues().mLocale,
                    suggestions.toArray(new String[0]), 0, null),
                    0, lastCharIndex, 0);
        }

        if (inputTransaction.getSettingsValues().mSpacingAndPunctuations.mCurrentLanguageHasSpaces) {
            mTypedWordFirst.reverted(mConnection.getExpectedSelectionStart(), originallyTypedWord.toString()); // fork, stage 48
            mConnection.commitText(textToCommit, 1);
            if (usePhantomSpace) {
                mJustRevertedACommit = true;
                mSpaceState = SpaceState.PHANTOM;
            }
        } else {
            // For languages without spaces, we revert the typed string but the cursor is flush
            // with the typed word, so we need to resume suggestions right away.
            final int[] codePoints = StringUtils.toCodePointArray(stringToCommit);
            takeUp(stringToCommit); // fork, stage 136
            mWordComposer.setComposingWord(codePoints, mLatinIME.getCoordinatesForCurrentKeyboard(codePoints));
            setComposingTextInternal(textToCommit, 1);
        }
        // Don't restart suggestion yet. We'll restart if the user deletes the separator.
        mLastComposedWord = LastComposedWord.NOT_A_COMPOSED_WORD;

        // We have a separator between the word and the cursor: we should show predictions.
        if (requestUpdateSuggestions) {
            inputTransaction.setRequiresUpdateSuggestions();
        }
    }

    /**
     * Factor in auto-caps and manual caps and compute the current caps mode.
     * @param settingsValues the current settings values.
     * @param keyboardCapsMode the current shift mode of the keyboard. See
     *   KeyboardSwitcher#getKeyboardShiftMode() for possible values.
     * @return the actual caps mode the keyboard is in right now.
     */
    private CapsMode getActualCapsMode(SettingsValues settingsValues, CapsMode keyboardCapsMode) {
        if (keyboardCapsMode != CapsMode.AUTO) {
            return keyboardCapsMode;
        }
        int auto = getCurrentAutoCapsState(settingsValues);
        if (0 != (auto & TextUtils.CAP_MODE_CHARACTERS)) {
            return CapsMode.AUTO_LOCKED;
        }
        if (0 != auto) {
            return CapsMode.AUTO;
        }
        return CapsMode.OFF;
    }

    /**
     * Gets the current auto-caps state, factoring in the space state.
     * <p>
     * This method tries its best to do this in the most efficient possible manner. It avoids
     * getting text from the editor if possible at all.
     * This is called from the KeyboardSwitcher (through a trampoline in LatinIME) because it
     * needs to know auto caps state to display the right layout.
     *
     * @param settingsValues the relevant settings values
     * @return a caps mode from TextUtils.CAP_MODE_* or Constants.TextUtils.CAP_MODE_OFF.
     */
    public int getCurrentAutoCapsState(SettingsValues settingsValues) {
        if (!settingsValues.mAutoCap) return Constants.TextUtils.CAP_MODE_OFF;

        final EditorInfo ei = getCurrentInputEditorInfo();
        if (ei == null) return Constants.TextUtils.CAP_MODE_OFF;
        final int inputType = settingsValues.capsInputType(ei.inputType); // fork, stage 61: sentence capitals in a forced field
        // Warning: this depends on mSpaceState, which may not be the most current value. If
        // mSpaceState gets updated later, whoever called this may need to be told about it.
        return mConnection.getCursorCapsMode(inputType, settingsValues.mSpacingAndPunctuations,
                SpaceState.PHANTOM == mSpaceState);
    }

    @Nullable
    public RecapitalizeMode getCurrentRecapitalizeState() {
        if (!mRecapitalizeStatus.isStarted()
                || !mRecapitalizeStatus.isSetAt(mConnection.getExpectedSelectionStart(),
                        mConnection.getExpectedSelectionEnd())) {
            // Not recapitalizing at the moment
            return null;
        }
        return mRecapitalizeStatus.getCurrentMode();
    }

    /**
     * @return the editor info for the current editor
     */
    private EditorInfo getCurrentInputEditorInfo() {
        return mLatinIME.getCurrentInputEditorInfo();
    }

    /**
     * Get n-gram context from the nth previous word before the cursor as context
     * for the suggestion process.
     * @param spacingAndPunctuations the current spacing and punctuations settings.
     * @param nthPreviousWord reverse index of the word to get (1-indexed)
     * @return the information of previous words
     */
    public NgramContext getNgramContextFromNthPreviousWordForSuggestion(
            final SpacingAndPunctuations spacingAndPunctuations, final int nthPreviousWord) {
        if (spacingAndPunctuations.mCurrentLanguageHasSpaces) {
            // If we are typing in a language with spaces we can just look up the previous
            // word information from textview.
            return mConnection.getNgramContextFromNthPreviousWord(spacingAndPunctuations, nthPreviousWord);
        }
        if (LastComposedWord.NOT_A_COMPOSED_WORD == mLastComposedWord) {
            return NgramContext.BEGINNING_OF_SENTENCE;
        }
        return new NgramContext(new NgramContext.WordInfo(mLastComposedWord.mCommittedWord.toString()));
    }

    /**
     * Tests the passed word for resumability.
     * <p>
     * We can resume suggestions on words whose first code point is a word code point (with some
     * nuances: check the code for details).
     *
     * @param settings the current values of the settings.
     * @param word the word to evaluate.
     * @return whether it's fine to resume suggestions on this word.
     */
    private static boolean isResumableWord(final SettingsValues settings, final String word) {
        final int firstCodePoint = word.codePointAt(0);
        return settings.isWordCodePoint(firstCodePoint)
                && Constants.CODE_SINGLE_QUOTE != firstCodePoint
                && Constants.CODE_DASH != firstCodePoint;
    }

    /**
     * @param actionId the action to perform
     */
    private void performEditorAction(final int actionId) {
        mConnection.performEditorAction(actionId);
    }

    /**
     * Perform the processing specific to inputting TLDs.
     * <p>
     * Some keys input a TLD (specifically, the ".com" key) and this warrants some specific
     * processing. First, if this is a TLD, we ignore PHANTOM spaces -- this is done by type
     * of character in onCodeInput, but since this gets inputted as a whole string we need to
     * do it here specifically. Then, if the last character before the cursor is a period, then
     * we cut the dot at the start of ".com". This is because humans tend to type "www.google."
     * and then press the ".com" key and instinctively don't expect to get "www.google..com".
     *
     * @param text the raw text supplied to onTextInput
     * @return the text to actually send to the editor
     */
    private String performSpecificTldProcessingOnTextInput(final String text) {
        if (text.length() <= 1 || text.charAt(0) != Constants.CODE_PERIOD
                || !Character.isLetter(text.charAt(1))) {
            // Not a tld: do nothing.
            return text;
        }
        // We have a TLD (or something that looks like this): make sure we don't add
        // a space even if currently in phantom mode.
        mSpaceState = SpaceState.NONE;
        final int codePointBeforeCursor = mConnection.getCodePointBeforeCursor();
        // If no code point, #getCodePointBeforeCursor returns NOT_A_CODE_POINT.
        if (Constants.CODE_PERIOD == codePointBeforeCursor) {
            return text.substring(1);
        }
        return text;
    }

    /**
     * Handle a press on the settings key.
     */
    private void onSettingsKeyPressed() {
        mLatinIME.displaySettingsDialog();
    }

    /**
     * Resets the whole input state to the starting state.
     * <p>
     * This will clear the composing word, reset the last composed word, clear the suggestion
     * strip and tell the input connection about it so that it can refresh its caches.
     *
     * @param newSelStart the new selection start, in java characters.
     * @param newSelEnd the new selection end, in java characters.
     * @param clearSuggestionStrip whether this method should clear the suggestion strip.
     */
    // TODO: how is this different from startInput ?!
    private void resetEntireInputState(final int newSelStart, final int newSelEnd,
            final boolean clearSuggestionStrip) {
        final boolean shouldFinishComposition = mWordComposer.isComposingWord();
        resetComposingState(true /* alsoResetLastComposedWord */);
        if (clearSuggestionStrip) {
            mSuggestionStripViewAccessor.setNeutralSuggestionStrip();
        }
        mConnection.resetCachesUponCursorMoveAndReturnSuccess(newSelStart, newSelEnd, shouldFinishComposition);
    }

    /**
     * Resets only the composing state.
     * <p>
     * Compare #resetEntireInputState, which also clears the suggestion strip and resets the
     * input connection caches. This only deals with the composing state.
     *
     * @param alsoResetLastComposedWord whether to also reset the last composed word.
     */
    private void resetComposingState(final boolean alsoResetLastComposedWord) {
        if (mWordComposer.isComposingWord()) keepAsWritten(mWordComposer.getTypedWord()); // fork, stage 136: it stays in the field as typed
        mWordComposer.reset();
        mCompositionDoubtful = false; // fork, stage 114
        if (alsoResetLastComposedWord) {
            mLastComposedWord = LastComposedWord.NOT_A_COMPOSED_WORD;
        }
    }

    /**
     * @return the current {@link Locale} of the {@link #mDictionaryFacilitator} if available. Otherwise
     * {@link Locale#ROOT}.
     */
    @NonNull
    private Locale getDictionaryFacilitatorLocale() {
        return mDictionaryFacilitator != null ? mDictionaryFacilitator.getCurrentLocale() : Locale.ROOT;
    }

    /**
     * Gets a chunk of text with or the auto-correction indicator underline span as appropriate.
     * <p>
     * This method looks at the old state of the auto-correction indicator to put or not put
     * the underline span as appropriate. It is important to note that this does not correspond
     * exactly to whether this word will be auto-corrected to or not: what's important here is
     * to keep the same indication as before.
     * When we add a new code point to a composing word, we don't know yet if we are going to
     * auto-correct it until the suggestions are computed. But in the mean time, we still need
     * to display the character and to extend the previous underline. To avoid any flickering,
     * the underline should keep the same color it used to have, even if that's not ultimately
     * the correct color for this new word. When the suggestions are finished evaluating, we
     * will call this method again to fix the color of the underline.
     *
     * @param text the text on which to maybe apply the span.
     * @return the same text, with the auto-correction underline span if that's appropriate.
     */
    // TODO: Shouldn't this go in some *Utils class instead?
    private CharSequence getTextWithUnderline(final String text) {
        // TODO: Locale should be determined based on context and the text given.
        return mIsAutoCorrectionIndicatorOn
                ? SuggestionSpanUtilsKt.getTextWithAutoCorrectionIndicatorUnderline(
                        mLatinIME, text, getDictionaryFacilitatorLocale())
                : text;
    }

    /**
     * Sends a DOWN key event followed by an UP key event to the editor.
     * <p>
     * If possible at all, avoid using this method. It causes all sorts of race conditions with
     * the text view because it goes through a different, asynchronous binder. Also, batch edits
     * are ignored for key events. Use the normal software input methods instead.
     *
     * @param keyCode the key code to send inside the key event.
     */
    public void sendDownUpKeyEvent(final int keyCode) {
        sendDownUpKeyEventWithMetaState(keyCode, 0);
    }

    /**
     * Sends a DOWN key event followed by an UP key event to the editor.
     * <p>
     * If possible at all, avoid using this method. It causes all sorts of race conditions with
     * the text view because it goes through a different, asynchronous binder. Also, batch edits
     * are ignored for key events. Use the normal software input methods instead.
     *
     * @param keyCode the key code to send inside the key event.
     * @param metaState the meta state to send inside the key event, e.g. KeyEvent.META_CTRL_ON
     */
    public void sendDownUpKeyEventWithMetaState(final int keyCode, final int metaState) {
        final long eventTime = SystemClock.uptimeMillis();
        mConnection.sendKeyEvent(new KeyEvent(eventTime, eventTime,
                KeyEvent.ACTION_DOWN, keyCode, 0, metaState, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
        mConnection.sendKeyEvent(new KeyEvent(SystemClock.uptimeMillis(), eventTime,
                KeyEvent.ACTION_UP, keyCode, 0, metaState, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
    }

    /**
     * Insert an automatic space, if the options allow it.
     * <p>
     * This checks the options and the text before the cursor are appropriate before inserting
     * an automatic space.
     *
     * @param settingsValues the current values of the settings.
     */
    private void insertAutomaticSpaceIfOptionsAndTextAllow(final SettingsValues settingsValues) {
        if (settingsValues.shouldInsertSpacesAutomatically()
                && settingsValues.mSpacingAndPunctuations.mCurrentLanguageHasSpaces
                && !textBeforeCursorMayBeUrlOrSimilar(settingsValues, true)
                && !mConnection.textBeforeCursorLooksLikeURL() // adding this check to textBeforeCursorMayBeUrlOrSimilar might not be wanted for word continuation (see effect on unit tests)
                && !(mConnection.getCodePointBeforeCursor() == Constants.CODE_PERIOD && mConnection.wordBeforeCursorMayBeEmail())
        ) {
            mConnection.commitCodePoint(Constants.CODE_SPACE);
            // todo: why not remove phantom space state?
        }
    }

    private boolean textBeforeCursorMayBeUrlOrSimilar(final SettingsValues settingsValues, final Boolean forAutoSpace) {
        // URL / mail field and no space -> may be URL
        if (InputTypeUtils.isUriOrEmailType(settingsValues.mInputAttributes.mInputType) &&
                // we never want to commit the first part of the url, but we want to insert autospace if text might be a normal word
                (forAutoSpace ? mConnection.nonWordCodePointAndNoSpaceBeforeCursor(settingsValues.mSpacingAndPunctuations) // avoid detecting URL if it could be a word
                : !mConnection.spaceBeforeCursor()))
            return true;
        // already contains a SometimesWordConnector -> may be URL (not so sure, only do with detection enabled
        if (settingsValues.mUrlDetectionEnabled && settingsValues.mSpacingAndPunctuations.containsSometimesWordConnector(mWordComposer.getTypedWord()))
            return true;
        // "://" before typed word -> very much looks like URL
        final CharSequence textBeforeCursor = mConnection.getTextBeforeCursor(mWordComposer.getTypedWord().length() + 3, 0);
        if (textBeforeCursor != null && textBeforeCursor.toString().startsWith("://"))
            return true;
        return false;
    }

    /**
     * Do the final processing after a batch input has ended. This commits the word to the editor.
     * @param settingsValues the current values of the settings.
     * @param suggestedWords suggestedWords to use.
     */
    public void onUpdateTailBatchInputCompleted(final SettingsValues settingsValues,
            final SuggestedWords suggestedWords, final KeyboardSwitcher keyboardSwitcher) {
        mLatinIME.invalidateAgentEditor();
        final String batchInputText = suggestedWords.isEmpty() ? null : suggestedWords.getWord(0);
        if (TextUtils.isEmpty(batchInputText)) {
            return;
        }
        mConnection.beginBatchEdit();
        if (SpaceState.PHANTOM == mSpaceState) {
            insertAutomaticSpaceIfOptionsAndTextAllow(settingsValues);
            mSpaceState = SpaceState.NONE;
        }
        mWordComposer.setBatchInputWord(batchInputText);
        followInlineEmojiSearch(batchInputText);
        setComposingTextInternal(batchInputText, 1);
        mConnection.endBatchEdit();
        // Space state must be updated before calling updateShiftState
        if (settingsValues.mAutospaceAfterGestureTyping)
            mSpaceState = SpaceState.PHANTOM;
        keyboardSwitcher.updateShiftState(getCurrentAutoCapsState(settingsValues), getCurrentRecapitalizeState());

        if (isInlineEmojiSearchAction()) {
            searchForEmojiInline(SuggestedWords.NOT_A_SEQUENCE_NUMBER, mLatinIME::setSuggestions);
        }
    }

    /**
     * Commit the typed string to the editor.
     * <p>
     * This is typically called when we should commit the currently composing word without applying
     * auto-correction to it. Typically, we come here upon pressing a separator when the keyboard
     * is configured to not do auto-correction at all (because of the settings or the properties of
     * the editor). In this case, `separatorString' is set to the separator that was pressed.
     * We also come here in a variety of cases with external user action. For example, when the
     * cursor is moved while there is a composition, or when the keyboard is closed, or when the
     * user presses the Send button for an SMS, we don't auto-correct as that would be unexpected.
     * In this case, `separatorString' is set to NOT_A_SEPARATOR.
     *
     * @param settingsValues the current values of the settings.
     * @param separatorString the separator that's causing the commit, or NOT_A_SEPARATOR if none.
     */
    public void commitTyped(final SettingsValues settingsValues, final String separatorString) {
        restoreComposition(); // fork, stage 114
        if (!mWordComposer.isComposingWord()) return;
        final String typedWord = mWordComposer.getTypedWord();
        if (typedWord.length() > 0) {
            final boolean isBatchMode = mWordComposer.isBatchMode();
            commitChosenWord(settingsValues, typedWord, LastComposedWord.COMMIT_TYPE_USER_TYPED_WORD, separatorString);
            StatsUtils.onWordCommitUserTyped(typedWord, isBatchMode);
        }
    }

    /**
     * Commit the current auto-correction.
     * <p>
     * This will commit the best guess of the keyboard regarding what the user meant by typing
     * the currently composing word. The IME computes suggestions and assigns a confidence score
     * to each of them; when it's confident enough in one suggestion, it replaces the typed string
     * by this suggestion at commit time. When it's not confident enough, or when it has no
     * suggestions, or when the settings or environment does not allow for auto-correction, then
     * this method just commits the typed string.
     * Note that if suggestions are currently being computed in the background, this method will
     * block until the computation returns. This is necessary for consistency (it would be very
     * strange if pressing space would commit a different word depending on how fast you press).
     *
     * @param settingsValues the current value of the settings.
     * @param separator the separator that's causing the commit to happen.
     */
    private void commitCurrentAutoCorrection(final SettingsValues settingsValues,
            final String separator, final LatinIME.UIHandler handler) {
        commitCurrentAutoCorrection(settingsValues, separator, handler, true);
    }

    private void commitCurrentAutoCorrection(final SettingsValues settingsValues,
            final String separator, final LatinIME.UIHandler handler, final boolean showPendingSuggestions) {
        // Complete any pending suggestions query first
        if (handler.hasPendingUpdateSuggestions()) {
            handler.cancelUpdateSuggestionStrip();
            // To know the input style here, we should retrieve the in-flight "update suggestions"
            // message and read its arg1 member here. However, the Handler class does not let
            // us retrieve this message, so we can't do that. But in fact, we notice that
            // we only ever come here when the input style was typing. In the case of batch
            // input, we update the suggestions synchronously when the tail batch comes. Likewise
            // for application-specified completions. As for recorrections, we never auto-correct,
            // so we don't come here either. Hence, the input style is necessarily
            // INPUT_STYLE_TYPING.
            performUpdateSuggestionStripSync(settingsValues, SuggestedWords.INPUT_STYLE_TYPING, showPendingSuggestions);
        }
        waitForLateSuggestions(settingsValues, showPendingSuggestions); // fork, stage 126
        final String typedWord = mWordComposer.getTypedWord();
        final SuggestedWordInfo autoCorrectionOrNull = pendingCorrection(settingsValues, typedWord);
        final String stringToCommit = (autoCorrectionOrNull != null) ? autoCorrectionOrNull.mWord : typedWord;
        if (stringToCommit != null) {
            final boolean isBatchMode = mWordComposer.isBatchMode();
            commitChosenWord(settingsValues, stringToCommit, LastComposedWord.COMMIT_TYPE_DECIDED_WORD, separator);
            if (!typedWord.equals(stringToCommit)) {
                // fork, stage 48: remember the typed form for going back to the word (tap typing only)
                if (!isBatchMode) mTypedWordFirst.corrected(
                        mConnection.getExpectedSelectionEnd() - stringToCommit.length(), stringToCommit, typedWord);
                // fork, stage 49: changing it back later remembers "do not correct" like backspace
                if (!isBatchMode) mFieldCorrections.autoCorrected(typedWord, stringToCommit, settingsValues);
                if (!isBatchMode && settingsValues.mReactiveCorrectionUndoChip && settingsValues.mBackspaceRevertsAutocorrect) {
                    helium314.keyboard.agent.CorrectionUndoChip.offer(
                            typedWord, stringToCommit,
                            helium314.keyboard.agent.CorrectionUndoChip.Kind.AUTOCORRECT,
                            mLatinIME.getAgentEditorGeneration());
                }
                // This will make the correction flash for a short while as a visual clue
                // to the user that auto-correction happened. It has no other effect; in particular
                // note that this won't affect the text inside the text field AT ALL: it only makes
                // the segment of text starting at the supplied index and running for the length
                // of the auto-correction flash. At this moment, the "typedWord" argument is
                // ignored by TextView.
                mConnection.commitCorrection(new CorrectionInfo(
                        mConnection.getExpectedSelectionEnd() - stringToCommit.length(),
                        typedWord, stringToCommit));
                final String prevWordsContext = (autoCorrectionOrNull != null)
                        ? autoCorrectionOrNull.mPrevWordsContext
                        : "";
                StatsUtils.onAutoCorrection(typedWord, stringToCommit, isBatchMode,
                        mDictionaryFacilitator, prevWordsContext);
                StatsUtils.onWordCommitAutoCorrect(stringToCommit, isBatchMode);
            } else {
                StatsUtils.onWordCommitUserTyped(stringToCommit, isBatchMode);
            }
        }
    }

    /** Fork, stages 48/136: the correction [typedWord], the word being written, gets when it is committed now, or null. */
    @Nullable
    private SuggestedWordInfo pendingCorrection(final SettingsValues settingsValues, final String typedWord) {
        final SuggestedWordInfo candidate = mWordComposer.getAutoCorrectionOrNull();
        final int start = mConnection.getExpectedSelectionEnd() - typedWord.length();
        return candidate != null && settingsValues.mContextualAutocorrection
                && mTypedWordFirst.rejects(start, typedWord, candidate.mWord) ? null : candidate;
    }

    /**
     * Commits the chosen word to the text field and saves it for later retrieval.
     *
     * @param settingsValues the current values of the settings.
     * @param chosenWord the word we want to commit.
     * @param commitType the type of the commit, as one of LastComposedWord.COMMIT_TYPE_*
     * @param separatorString the separator that's causing the commit, or NOT_A_SEPARATOR if none.
     */
    private void commitChosenWord(final SettingsValues settingsValues, final String chosenWord,
            final int commitType, final String separatorString) {
        long startTimeMillis = 0;
        if (DebugFlags.DEBUG_ENABLED) {
            startTimeMillis = SystemClock.elapsedRealtime();
            Log.d(TAG, "commitChosenWord() : [" + chosenWord + "]");
        }
        // essentially reverted https://github.com/lineageos/android_packages_inputmethods_LatinIME/commit/ee6de1466bc98e27bd414c9a7451f2aee3f9e721
        // can't find any drawback (performance, neither when setting nor when reading)
        final CharSequence chosenWordWithSuggestions = getTextWithSuggestionSpan(mLatinIME, chosenWord,
                mSuggestedWords, getDictionaryFacilitatorLocale());
        if (DebugFlags.DEBUG_ENABLED) {
            long runTimeMillis = SystemClock.elapsedRealtime() - startTimeMillis;
            Log.d(TAG, "commitChosenWord() : " + runTimeMillis + " ms to run "
                    + "SuggestionSpanUtils.getTextWithSuggestionSpan()");
            startTimeMillis = SystemClock.elapsedRealtime();
        }
        // When we are composing word, get n-gram context from the 2nd previous word because the
        // 1st previous word is the word to be committed. Otherwise get n-gram context from the 1st
        // previous word.
        final NgramContext ngramContext = mConnection.getNgramContextFromNthPreviousWord(
                settingsValues.mSpacingAndPunctuations, mWordComposer.isComposingWord() ? 2 : 1);
        if (DebugFlags.DEBUG_ENABLED) {
            long runTimeMillis = SystemClock.elapsedRealtime() - startTimeMillis;
            Log.d(TAG, "commitChosenWord() : " + runTimeMillis + " ms to run "
                    + "Connection.getNgramContextFromNthPreviousWord()");
            Log.d(TAG, "commitChosenWord() : NgramContext = " + ngramContext);
            startTimeMillis = SystemClock.elapsedRealtime();
        }
        mConnection.commitText(chosenWordWithSuggestions, 1);
        if (DebugFlags.DEBUG_ENABLED) {
            long runTimeMillis = SystemClock.elapsedRealtime() - startTimeMillis;
            Log.d(TAG, "commitChosenWord() : " + runTimeMillis + " ms to run "
                    + "Connection.commitText");
            startTimeMillis = SystemClock.elapsedRealtime();
        }
        // Add the word to the user history dictionary
        performAdditionToUserHistoryDictionary(settingsValues, chosenWord, ngramContext);
        if (DebugFlags.DEBUG_ENABLED) {
            long runTimeMillis = SystemClock.elapsedRealtime() - startTimeMillis;
            Log.d(TAG, "commitChosenWord() : " + runTimeMillis + " ms to run "
                    + "performAdditionToUserHistoryDictionary()");
            startTimeMillis = SystemClock.elapsedRealtime();
        }
        // TODO: figure out here if this is an auto-correct or if the best word is actually
        // what user typed. Note: currently this is done much later in
        // LastComposedWord#didCommitTypedWord by string equality of the remembered
        // strings.
        // fork, stage 22b: tap positions of the word teach the personal hit zones (opt-in). Not for
        // resumed words (their positions are key centres, not touches) and not for an automatic
        // correction, which the user may still undo: only for the word as typed or as picked.
        final boolean tapTyped = mWordComposer.isComposingWord() && !mWordComposer.isBatchMode() && !mWordComposer.isResumed();
        final boolean confirmedWord = commitType == LastComposedWord.COMMIT_TYPE_MANUAL_PICK
                || chosenWord.equalsIgnoreCase(mWordComposer.getTypedWord());
        keepAsWritten(mWordComposer.getTypedWord()); // fork, stage 136: backspace may bring it back
        keepAsWritten(chosenWord);
        final String typedForTouch = tapTyped && confirmedWord && settingsValues.mAdaptTouch ? mWordComposer.getTypedWord() : null;
        // fork, stage 49 review M1: an automatic correction of this word is the keyboard's change, not the user's
        final String autoCorrectedFrom = helium314.keyboard.agent.FieldCorrectionWatcher.keyboardCorrectionFrom(
                commitType == LastComposedWord.COMMIT_TYPE_DECIDED_WORD, mWordComposer.getTypedWord(), chosenWord);
        mLastComposedWord = mWordComposer.commitWord(commitType, chosenWord, separatorString, ngramContext);
        // fork, stage 48 review N1: a remembered correction at this start belongs to text that is gone
        mTypedWordFirst.committedAt(mConnection.getExpectedSelectionEnd() - chosenWord.length(), chosenWord);
        // fork, stage 49: compare the field with the last checkpoint (a word fixed earlier in the field)
        mFieldCorrections.checkpoint(mLatinIME, mConnection, settingsValues, mDictionaryFacilitator, mAgentHistorySuppressed, true,
                false, autoCorrectedFrom, chosenWord);
        if (typedForTouch != null) {
            final InputPointers pointers = mLastComposedWord.mInputPointers; // keyboard coordinates already
            helium314.keyboard.agent.TouchModel.learnFromWord(mLatinIME, typedForTouch, chosenWord,
                    pointers.getXCoordinates(), pointers.getYCoordinates(), pointers.getPointerSize(),
                    KeyboardSwitcher.getInstance().getKeyboard(), 0, 0, settingsValues);
        }
        if (DebugFlags.DEBUG_ENABLED) {
            long runTimeMillis = SystemClock.elapsedRealtime() - startTimeMillis;
            Log.d(TAG, "commitChosenWord() : " + runTimeMillis + " ms to run "
                    + "WordComposer.commitWord()");
        }
    }

    /**
     *  Wraps the selected text into the codepoints. If the same codepoints are
     *  already present before and after the selection, they are removed instead.
     *  (unfortunately Android long-press selection may select one of those codepoints, so unwrap may not work well)
     */
    private void wrapSelection(final int start, final int end) {
        final CharSequence selected = mConnection.getSelectedText(0);
        if (mConnection.getCodePointBeforeCursor() == start) {
            // maybe we want to revert it
            final CharSequence afterCursor = mConnection.getTextAfterCursor(1, 0);
            if (afterCursor.length() > 0 && afterCursor.charAt(0) == end) {
                mConnection.setSelection(mConnection.getExpectedSelectionStart() - 1, mConnection.getExpectedSelectionEnd() + 1);
                mConnection.commitText(selected, 1);
                return;
            }
        }
        mConnection.commitText(StringUtils.newSingleCodePointString(start) + selected + StringUtils.newSingleCodePointString(end), 1);
    }

    /**
     * Retry resetting caches in the rich input connection.
     * <p>
     * When the editor can't be accessed we can't reset the caches, so we schedule a retry.
     * This method handles the retry, and re-schedules a new retry if we still can't access.
     * We only retry up to 5 times before giving up.
     *
     * @param tryResumeSuggestions Whether we should resume suggestions or not.
     * @param remainingTries How many times we may try again before giving up.
     * @return whether true if the caches were successfully reset, false otherwise.
     */
    public boolean retryResetCachesAndReturnSuccess(final boolean tryResumeSuggestions,
            final int remainingTries, final LatinIME.UIHandler handler) {
        final boolean shouldFinishComposition = mConnection.hasSelection()
                || !mConnection.isCursorPositionKnown();
        if (!mConnection.resetCachesUponCursorMoveAndReturnSuccess(
                mConnection.getExpectedSelectionStart(), mConnection.getExpectedSelectionEnd(),
                shouldFinishComposition)) {
            if (0 < remainingTries) {
                handler.postResetCaches(tryResumeSuggestions, remainingTries - 1);
                return false;
            }
            // If remainingTries is 0, we should stop waiting for new tries, however we'll still
            // return true as we need to perform other tasks (for example, loading the keyboard).
        }
        mConnection.tryFixIncorrectCursorPosition();
        if (tryResumeSuggestions) {
            handler.postResumeSuggestions(true /* shouldDelay */);
        }
        return true;
    }

    // we used to provide keyboard, settingsValues and keyboardShiftMode, but every time read it from current instance anyway
    void getSuggestedWords(final int inputStyle, final int sequenceNumber, final OnGetSuggestedWordsCallback callback) {
        final Keyboard keyboard = KeyboardSwitcher.getInstance().getKeyboard();
        if (keyboard == null) {
            callback.onGetSuggestedWords(SuggestedWords.getEmptyInstance());
            return;
        }
        if (inputStyle != SuggestedWords.INPUT_STYLE_UPDATE_BATCH && inputStyle != SuggestedWords.INPUT_STYLE_TAIL_BATCH
                        && isInlineEmojiSearchAction()) {
            searchForEmojiInline(sequenceNumber, callback);
            return;
        }
        final SettingsValues settingsValues = Settings.getValues();
        mWordComposer.adviseCapitalizedModeBeforeFetchingSuggestions(
                getActualCapsMode(settingsValues, KeyboardSwitcher.getInstance().getKeyboardCapsMode()));
        try {
            final WordComposer composer = mWordComposer.copy();
            final InputConnection editor = !settingsValues.mContextualAutocorrection
                    || settingsValues.mIncognitoModeEnabled || settingsValues.mIsLocked
                    || !settingsValues.mInputAttributes.mIsGeneralTextInput || !composer.isComposingWord()
                    || composer.isCursorFrontOrMiddleOfComposingWord() ? null : mLatinIME.getCurrentInputConnection();
            final int cursor = mConnection.getExpectedSelectionStart();
            SuggestedWords suggestedWords = mSuggest.getSuggestedWords(composer,
                    getNgramContextFromNthPreviousWordForSuggestion(
                    settingsValues.mSpacingAndPunctuations,
                    // Get the word on which we should search the bigrams. If we are composing
                    // a word, it's whatever is *before* the half-committed word in the buffer,
                    // hence 2; if we aren't, we should just skip whitespace if any, so 1.
                    mWordComposer.isComposingWord() ? 2 : 1),
                    keyboard,
                    settingsValues.mSettingsValuesForSuggestion,
                    settingsValues.mAutoCorrectEnabled,
                    inputStyle, sequenceNumber, () -> readAfterForVerbAgreement(editor, cursor));
            // fork, stage 48: the resumed corrected word shows its typed form first
            final String typedFirst = composer.isBatchMode() ? null
                    : mTypedWordFirst.typedFor(composer.getTypedWord(), composer.isResumed());
            // fork, stage 96 (replaces 94): while the word is resumed or edited with delete, the old word stands left (the typed form
            // of a corrected word, else the word); once characters of it were deleted, the word as it stands
            // stage 114 (owner): a freshly typed word stands there too, as long as the cursor is at it
            if (!composer.isBatchMode() && composer.isComposingWord()) {
                final String current = composer.getTypedWord();
                final String original = composer.isCursorFrontOrMiddleOfComposingWord() ? null
                        : mWordBeforeDelete.originalFor(cursor - current.length(), current);
                final String left = original != null ? current : typedFirst != null ? typedFirst : current;
                suggestedWords = helium314.keyboard.agent.CurrentWordShown.arrange(suggestedWords, current, left, typedFirst);
            }
            callback.onGetSuggestedWords(suggestedWords);
        } catch (Exception e) {
            // better go without suggestions than have the keyboard crash
            Log.e(TAG, "Error fetching suggested words, using empty words instead", e);
            callback.onGetSuggestedWords(SuggestedWords.getEmptyInstance());
            KeyboardSwitcher.getInstance().showToast("Error getting suggestions", true);
        }
    }

    @Nullable
    private CharSequence readAfterForVerbAgreement(@Nullable final InputConnection editor, final int cursor) {
        final long started = SystemClock.uptimeMillis();
        if (editor == null || cursor < 0 || mConnection.hasSelection() || mConnection.hasSlowInputConnection()
                || started < mVerbContextReadAfter
                || editor != mLatinIME.getCurrentInputConnection() || cursor != mConnection.getExpectedSelectionStart())
            return null;
        try {
            helium314.keyboard.agent.TypingPerf.app();
            final CharSequence after = editor.getTextAfterCursor(VERB_CONTEXT_CHARS, 0);
            return editor == mLatinIME.getCurrentInputConnection() && cursor == mConnection.getExpectedSelectionStart()
                    && !mConnection.hasSelection() ? after : null;
        } catch (RuntimeException ignored) {
            return null;
        } finally {
            final long now = SystemClock.uptimeMillis();
            if (now - started >= VERB_CONTEXT_SLOW_MS) mVerbContextReadAfter = now + VERB_CONTEXT_PAUSE_MS;
        }
    }

    /**
     * Used as an injection point for each call of
     * {@link RichInputConnection#setComposingText(CharSequence, int)}.
     *
     * <p>Currently using this method is optional and you can still directly call
     * {@link RichInputConnection#setComposingText(CharSequence, int)}, but it is recommended to
     * use this method whenever possible.<p>
     * <p>TODO: Should we move this mechanism to {@link RichInputConnection}?</p>
     *
     * @param newComposingText the composing text to be set
     * @param newCursorPosition the new cursor position
     */
    private void setComposingTextInternal(final CharSequence newComposingText,
            final int newCursorPosition) {
        setComposingTextInternalWithBackgroundColor(newComposingText, newCursorPosition,
                Color.TRANSPARENT, newComposingText.length());
    }

    /**
     * Equivalent to {@link #setComposingTextInternal(CharSequence, int)} except that this method
     * allows to set {@link BackgroundColorSpan} to the composing text with the given color.
     *
     * <p>TODO: Currently the background color is exclusive with the black underline, which is
     * automatically added by the framework. We need to change the framework if we need to have both
     * of them at the same time.</p>
     * <p>TODO: Should we move this method to {@link RichInputConnection}?</p>
     *
     * @param newComposingText the composing text to be set
     * @param newCursorPosition the new cursor position
     * @param backgroundColor the background color to be set to the composing text. Set
     * {@link Color#TRANSPARENT} to disable the background color.
     * @param coloredTextLength the length of text, in Java chars, which should be rendered with
     * the given background color.
     */
    private void setComposingTextInternalWithBackgroundColor(final CharSequence newComposingText,
            final int newCursorPosition, final int backgroundColor, final int coloredTextLength) {
        final CharSequence composingTextToBeSet;
        if (backgroundColor == Color.TRANSPARENT) {
            composingTextToBeSet = newComposingText;
        } else {
            final SpannableString spannable = new SpannableString(newComposingText);
            final BackgroundColorSpan backgroundColorSpan = new BackgroundColorSpan(backgroundColor);
            final int spanLength = Math.min(coloredTextLength, spannable.length());
            spannable.setSpan(backgroundColorSpan, 0, spanLength, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE | Spanned.SPAN_COMPOSING);
            composingTextToBeSet = spannable;
        }
        if (!mConnection.setComposingText(composingTextToBeSet, newCursorPosition))
            // inconsistency in set and found composing text, better cancel composing (should be restarted automatically)
            mWordComposer.reset();
    }

    /**
     * Gets an object allowing private IME commands to be sent to the
     * underlying editor.
     * @return An object for sending private commands to the underlying editor.
     */
    public PrivateCommandPerformer getPrivateCommandPerformer() {
        return mConnection;
    }

    /**
     * Gets the expected index of the first char of the composing span within the editor's text.
     * Returns a negative value in case there appears to be no valid composing span.
     *
     * @see #getComposingLength()
     * @see RichInputConnection#hasSelection()
     * @see RichInputConnection#isCursorPositionKnown()
     * @see RichInputConnection#getExpectedSelectionStart()
     * @see RichInputConnection#getExpectedSelectionEnd()
     * @return The expected index in Java chars of the first char of the composing span.
     */
    // TODO: try and see if we can get rid of this method. Ideally the users of this class should
    // never need to know this.
    public int getComposingStart() {
        if (!mConnection.isCursorPositionKnown() || mConnection.hasSelection()) {
            return -1;
        }
        return mConnection.getExpectedSelectionStart() - mWordComposer.size();
    }

    /**
     * Gets the expected length in Java chars of the composing span.
     * May be 0 if there is no valid composing span.
     * @see #getComposingStart()
     * @return The expected length of the composing span.
     */
    // TODO: try and see if we can get rid of this method. Ideally the users of this class should
    // never need to know this.
    public int getComposingLength() {
        return mWordComposer.size();
    }

    private void paste(String packageName) {
        // some apps ignore KeyEvent.KEYCODE_PASTE, other apps ignore CRTL+V
        // we try to deal with this by committing the text if the clipboard content is simply text,
        // and use KeyEvent.KEYCODE_PASTE otherwise except for apps that are known to ignore it
        String primaryClip = mLatinIME.getClipboardHistoryManager().getPrimaryClipIfText();
        mFieldCorrections.untrusted(); // fork, stage 49: pasted text is not learned
        if (primaryClip != null) {
            mConnection.commitText(primaryClip, 1);
            return;
        }
        Log.d(TAG, "pasting non-text content");
        if (AppWorkarounds.INSTANCE.doesntCareAboutKeycodePaste(packageName) || Build.VERSION.SDK_INT < Build.VERSION_CODES.N)
            sendDownUpKeyEventWithMetaState(KeyEvent.KEYCODE_V, KeyEvent.META_CTRL_ON);
        else sendDownUpKeyEvent(KeyEvent.KEYCODE_PASTE);
    }

    /**
     * Fork, stage 117: begins, goes on with or ends the search in the text field before [added] is written behind the cursor. HeliBoard
     * asked only at the first character behind the colon and never ended the search, see {@link helium314.keyboard.agent.InlineEmojiSearch}.
     */
    private void followInlineEmojiSearch(CharSequence added) {
        if (mEmojiDictionaryFacilitator == null) return;
        if (added.length() == 1 && added.charAt(0) == INLINE_EMOJI_SEARCH_MARKER) {
            helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.preload(mLatinIME);
            setInlineEmojiSearchAction(false);
            return;
        }
        final CharSequence before = mConnection.getTextBeforeCursor(50, 0);
        final boolean on = before != null && isInlineEmojiSearch(getInlineEmojiSearchString(before.toString() + added));
        if (on && !isInlineEmojiSearchAction() && mWordComposer.isBatchMode()) {
            // when entering inline emoji search with glide typing, the action is not set when the word is added
            // this means we don't detect inline search mode, so we remove to word now
            BackgroundGatheringCache.INSTANCE.removeLast(mWordComposer.getTypedWord());
        }
        setInlineEmojiSearchAction(on);
    }

    private boolean isInlineEmojiSearch(final String query) {
        return helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.isWordQuery(query)
                && !helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.isDismissed(getInlineEmojiSearchMarker())
                && !findInlineEmojis(query).isEmpty();
    }

    /** Where the last colon before the cursor stands, or -1. */
    private int getInlineEmojiSearchMarker() {
        final CharSequence before = mConnection.getTextBeforeCursor(50, 0);
        final int index = before == null ? -1 : before.toString().lastIndexOf(INLINE_EMOJI_SEARCH_MARKER);
        final int start = mConnection.getExpectedSelectionStart();
        return index < 0 || start < 0 ? -1 : start - before.length() + index;
    }

    private java.util.List<String> findInlineEmojis(final String query) {
        final String language = mEmojiDictionaryFacilitator.getMainLocale().getLanguage();
        final ArrayList<String> languages = new ArrayList<>(helium314.keyboard.keyboard.emoji.EmojiSearchIndex.INSTANCE.getLANGUAGES());
        if (languages.remove(language)) languages.add(0, language);
        return helium314.keyboard.agent.InlineEmojiSearch.INSTANCE.find(mLatinIME, query, languages, words -> {
            final ArrayList<String> found = new ArrayList<>();
            for (final SuggestedWordInfo info : mEmojiDictionaryFacilitator.getSuggestions(words)) if (info.isEmoji()) found.add(info.mWord);
            return found;
        });
    }

    private void updateInlineEmojiSearch() {
        // fork, stage 117: the emoji and clipboard views stay open (":-D" from the page of emoticons closed them)
        final KeyboardSwitcher switcher = KeyboardSwitcher.getInstance();
        if (!isInlineEmojiSearchAction() && (switcher.isShowingEmojiPalettes() || switcher.isShowingClipboardHistory())) return;
        setInlineEmojiSearchAction(mEmojiDictionaryFacilitator != null && isInlineEmojiSearch(getInlineEmojiSearchString()));
    }

    private void setInlineEmojiSearchAction(boolean on) {
        if (on != isInlineEmojiSearchAction()) {
            KeyboardSwitcher.getInstance().saveKeyboardState(); // fork, stage 117: the symbol page and caps lock stay
            KeyboardSwitcher.getInstance().loadKeyboard(mLatinIME.getCurrentInputEditorInfo(), Settings.getValues(),
                            mLatinIME.getCurrentAutoCapsState(), mLatinIME.getCurrentRecapitalizeState(),
                            on? new KeyboardLayoutSet.InternalAction(KeyCode.INLINE_EMOJI_SEARCH_DONE,"!icon/close_history") : null);
        }
    }

    private static boolean isInlineEmojiSearchAction() {
        var keyboard = KeyboardSwitcher.getInstance().getKeyboard();
        var internalAction = keyboard != null ? keyboard.mId.getInternalAction() : null;
        return internalAction != null && internalAction.getCode() == KeyCode.INLINE_EMOJI_SEARCH_DONE;
    }

    private void searchForEmojiInline(int sequenceNumber, OnGetSuggestedWordsCallback callback) {
        var input = getInlineEmojiSearchString();
        if (StringUtils.isEmpty(input)) {
            callback.onGetSuggestedWords(SuggestedWords.getEmptyInstance());
            return;
        }

        var emojis = findInlineEmojis(input);
        if (emojis.isEmpty()) {
            callback.onGetSuggestedWords(SuggestedWords.getEmptyInstance());
            return;
        }

        var typedWordInfo = new SuggestedWordInfo(input, "", SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_TYPED,
                                 Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE);
        var suggestedWordInfos = new ArrayList<SuggestedWordInfo>(emojis.size() + 1);
        suggestedWordInfos.add(typedWordInfo);
        int score = SuggestedWordInfo.MAX_SCORE;
        for (var emoji: emojis) {
            suggestedWordInfos.add(Suggest.useDefaultEmojiSkinTone(new SuggestedWordInfo(emoji, "", --score, SuggestedWordInfo.KIND_SHORTCUT,
                                     Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)));
        }
        callback.onGetSuggestedWords(new SuggestedWords(suggestedWordInfos, null /* rawSuggestions */, typedWordInfo,
                                     false /* typedWordValid */, false /* autoCorrectEnabled */,
                                     false /* isObsoleteSuggestions */, SuggestedWords.INPUT_STYLE_TYPING, sequenceNumber));
    }

    private void deleteTextReplacedByEmoji() {
        mConnection.finishComposingText();
        var inlineEmojiSearchString = getInlineEmojiSearchString();
        if (inlineEmojiSearchString != null) {
            mConnection.deleteTextBeforeCursor(inlineEmojiSearchString.length() + 1);
        } else {
            Log.e("inlineEmojiSearch", "Inconsistent state - inlineEmojiSearchString is null");
        }
    }

    private String getInlineEmojiSearchString() {
        if (mEmojiDictionaryFacilitator == null) {
            return null;
        }

        return getInlineEmojiSearchString(mConnection.getTextBeforeCursor(50, 0));
    }

    /**
     * Gets the inline emoji search string. Rules:
     * - string starts with last colon before the cursor
     * - the character before the colon has to be non-word, non-digit
     * - the character after the colon has to be non-space
     * - the string cannot contain newlines
     * <p>
     * Public for testing.
     */
    public static String getInlineEmojiSearchString(CharSequence textBeforeCursor) {
        if (textBeforeCursor == null) {
            return null;
        }

        var text = textBeforeCursor.toString();
        var markerIndex = text.lastIndexOf(INLINE_EMOJI_SEARCH_MARKER);
        if (markerIndex < 0 || text.length() < markerIndex + 2) {
            return null;
        }

        if (markerIndex > 0 && ! isValidInlineEmojiSearchPreviousChar(text.codePointAt(markerIndex - 1), Settings.getValues())) {
            return null;
        }

        if (Character.isWhitespace(text.codePointAt(markerIndex + 1))) {
            return null;
        }

        if (text.indexOf('\n', markerIndex + 2) >= 0) {
            return null;
        }

        return text.substring(markerIndex + 1);
    }

    // public for testing (fork, stage 117: only the test uses it any more, see followInlineEmojiSearch)
    public static boolean isStartOfInlineEmojiSearch(int codePoint, int codePointBeforeCursor, int charBeforeBeforeCursor,
                                                      SettingsValues settingsValues) {
        return codePointBeforeCursor == INLINE_EMOJI_SEARCH_MARKER && codePoint != INLINE_EMOJI_SEARCH_MARKER
                && ! Character.isWhitespace(codePoint) && isValidInlineEmojiSearchPreviousChar(charBeforeBeforeCursor, settingsValues);
    }

    private static boolean isValidInlineEmojiSearchPreviousChar(int charBeforeBeforeCursor, SettingsValues settingsValues) {
        return ! Character.isDigit(charBeforeBeforeCursor) && ! settingsValues.isWordCodePoint(charBeforeBeforeCursor);
    }

    public void updateEmojiDictionary(Locale locale) {
        if (Settings.getValues().mInlineEmojiSearch && Settings.getValues().needsToLookupSuggestions() && ! mLatinIME.isEmojiSearch()) {
            if (mEmojiDictionaryFacilitator == null || ! mEmojiDictionaryFacilitator.isForLocale(locale)) {
                closeEmojiDictionary();
                var dictFile = DictionaryInfoUtils.getCachedDictForLocaleAndType(locale, "emoji", mLatinIME);
                var dictionary = dictFile != null? DictionaryFactory.getDictionary(dictFile, locale) : null;
                mEmojiDictionaryFacilitator = dictionary != null? new SingleDictionaryFacilitator(dictionary) : null;
            }
        } else {
            closeEmojiDictionary();
        }
    }

    private void closeEmojiDictionary() {
        if (mEmojiDictionaryFacilitator != null) {
            mEmojiDictionaryFacilitator.closeDictionaries();
            mEmojiDictionaryFacilitator = null;
        }
    }
}
