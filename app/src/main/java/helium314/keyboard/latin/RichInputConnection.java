/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.latin;

import dev.agentkeyboard.core.ApplyOutcome;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.style.CharacterStyle;

import helium314.keyboard.keyboard.KeyboardSwitcher;
import helium314.keyboard.latin.common.ConstantsKt;
import helium314.keyboard.latin.define.DebugFlags;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.utils.Log;
import android.view.KeyEvent;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CorrectionInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.inputmethod.InputConnectionCompat;
import androidx.core.view.inputmethod.InputContentInfoCompat;

import helium314.keyboard.latin.common.Constants;
import helium314.keyboard.latin.common.StringUtils;
import helium314.keyboard.latin.common.StringUtilsKt;
import helium314.keyboard.latin.common.UnicodeSurrogate;
import helium314.keyboard.latin.inputlogic.PrivateCommandPerformer;
import helium314.keyboard.latin.settings.SpacingAndPunctuations;
import helium314.keyboard.latin.utils.CapsModeUtils;
import helium314.keyboard.latin.utils.DebugLogUtils;
import helium314.keyboard.latin.utils.NgramContextUtils;
import helium314.keyboard.latin.utils.StatsUtils;
import helium314.keyboard.latin.utils.TextRange;

import java.util.concurrent.TimeUnit;

/**
 * Enrichment class for InputConnection to simplify interaction and add functionality.
 * <p>
 * This class serves as a wrapper to be able to simply add hooks to any calls to the underlying
 * InputConnection. It also keeps track of a number of things to avoid having to call upon IPC
 * all the time to find out what text is in the buffer, when we need it to determine caps mode
 * for example.
 */
public final class RichInputConnection implements PrivateCommandPerformer {
    private static final String TAG = "RichInputConnection";
    private static final boolean DBG = false;
    private static final boolean DEBUG_PREVIOUS_TEXT = false;
    private static final boolean DEBUG_BATCH_NESTING = false;
    private static final int NUM_CHARS_TO_GET_BEFORE_CURSOR = 40;
    private static final int NUM_CHARS_TO_GET_AFTER_CURSOR = 40;
    private static final int INVALID_CURSOR_POSITION = -1;

    /**
     * The amount of time a {@link #reloadTextCache} call needs to take for the keyboard to enter
     * the {@link #hasSlowInputConnection} state.
     */
    private static final long SLOW_INPUT_CONNECTION_ON_FULL_RELOAD_MS = 1000;
    /**
     * The amount of time a {@link #getTextBeforeCursor} or {@link #getTextAfterCursor} call needs
     * to take for the keyboard to enter the {@link #hasSlowInputConnection} state.
     */
    private static final long SLOW_INPUT_CONNECTION_ON_PARTIAL_RELOAD_MS = 200;

    private static final int OPERATION_GET_TEXT_BEFORE_CURSOR = 0;
    private static final int OPERATION_GET_TEXT_AFTER_CURSOR = 1;
    private static final int OPERATION_GET_WORD_RANGE_AT_CURSOR = 2;
    private static final int OPERATION_RELOAD_TEXT_CACHE = 3;
    private static final String[] OPERATION_NAMES = new String[] {
            "GET_TEXT_BEFORE_CURSOR",
            "GET_TEXT_AFTER_CURSOR",
            "GET_WORD_RANGE_AT_CURSOR",
            "RELOAD_TEXT_CACHE"};

    /**
     * The amount of time the keyboard will persist in the {@link #hasSlowInputConnection} state
     * after observing a slow InputConnection event.
     */
    private static final long SLOW_INPUTCONNECTION_PERSIST_MS = TimeUnit.MINUTES.toMillis(10);

    /**
     * This variable contains an expected value for the selection start position. This is where the
     * cursor or selection start may end up after all the keyboard-triggered updates have passed. We
     * keep this to compare it to the actual selection start to guess whether the move was caused by
     * a keyboard command or not.
     * It's not really the selection start position: the selection start may not be there yet, and
     * in some cases, it may never arrive there.
     */
    private int mExpectedSelStart = INVALID_CURSOR_POSITION; // in chars, not code points
    /**
     * The expected selection end.  Only differs from mExpectedSelStart if a non-empty selection is
     * expected.  The same caveats as mExpectedSelStart apply.
     */
    private int mExpectedSelEnd = INVALID_CURSOR_POSITION; // in chars, not code points
    /**
     * This contains the committed text immediately preceding the cursor and the composing
     * text, if any. It is refreshed when the cursor moves by calling upon the TextView.
     */
    private final StringBuilder mCommittedTextBeforeComposingText = new StringBuilder();
    /**
     * This contains the currently composing text, as LatinIME thinks the TextView is seeing it.
     */
    private final StringBuilder mComposingText = new StringBuilder();

    /**
     * This variable is a temporary object used in {@link #commitText(CharSequence,int)}
     * to avoid object creation.
     */
    private final SpannableStringBuilder mTempObjectForCommitText = new SpannableStringBuilder();

    private final InputMethodService mParent;
    private InputConnection mIC;
    private int mNestLevel;

    /**
     * The timestamp of the last slow InputConnection operation
     */
    private long mLastSlowInputConnectionTime = -SLOW_INPUTCONNECTION_PERSIST_MS;

    public RichInputConnection(final InputMethodService parent) {
        mParent = parent;
        mIC = null;
        mNestLevel = 0;
    }

    public boolean isConnected() {
        return mIC != null;
    }

    /**
     * Returns whether or not the underlying InputConnection is slow. When true, we want to avoid
     * calling InputConnection methods that trigger an IPC round-trip (e.g., getTextAfterCursor).
     */
    public boolean hasSlowInputConnection() {
        return (SystemClock.uptimeMillis() - mLastSlowInputConnectionTime)
                        <= SLOW_INPUTCONNECTION_PERSIST_MS;
    }

    public void onStartInput() {
        mLastSlowInputConnectionTime = -SLOW_INPUTCONNECTION_PERSIST_MS;
    }

    private void checkConsistencyForDebug() {
        final ExtractedTextRequest r = new ExtractedTextRequest();
        r.hintMaxChars = 0;
        r.hintMaxLines = 0;
        r.token = 1;
        r.flags = 0;
        final ExtractedText et = mIC.getExtractedText(r, 0);
        final CharSequence beforeCursor = getTextBeforeCursor(Constants.EDITOR_CONTENTS_CACHE_SIZE,
                0);
        final StringBuilder internal = new StringBuilder(mCommittedTextBeforeComposingText)
                .append(mComposingText);
        if (null == et || null == beforeCursor) return;
        final int actualLength = Math.min(beforeCursor.length(), internal.length());
        if (internal.length() > actualLength) {
            internal.delete(0, internal.length() - actualLength);
        }
        final String reference = (beforeCursor.length() <= actualLength) ? beforeCursor.toString()
                : beforeCursor.subSequence(beforeCursor.length() - actualLength,
                        beforeCursor.length()).toString();
        if (et.selectionStart != mExpectedSelStart
                || !(reference.equals(internal.toString()))) {
            final String context = "Expected selection start = " + mExpectedSelStart
                    + "\nActual selection start = " + et.selectionStart
                    + "\nExpected text = " + internal.length() + " " + internal
                    + "\nActual text = " + reference.length() + " " + reference;
            ((LatinIME)mParent).debugDumpStateAndCrashWithException(context);
        } else {
            Log.e(TAG, DebugLogUtils.getStackTrace(2));
            Log.e(TAG, "Exp <> Actual : " + mExpectedSelStart + " <> " + et.selectionStart);
        }
    }

    public void beginBatchEdit() {
        if (++mNestLevel == 1) {
            mIC = mParent.getCurrentInputConnection();
            if (isConnected()) {
                mIC.beginBatchEdit();
            }
        } else {
            if (DBG) {
                throw new RuntimeException("Nest level too deep");
            }
            Log.e(TAG, "Nest level too deep : " + mNestLevel);
        }
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
    }

    public void endBatchEdit() {
        if (mNestLevel <= 0) Log.e(TAG, "Batch edit not in progress!"); // TODO: exception instead
        if (--mNestLevel == 0 && isConnected()) {
            mIC.endBatchEdit();
        }
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
    }

    /**
     * Reset the cached text and retrieve it again from the editor.
     * <p>
     * This should be called when the cursor moved. It's possible that we can't connect to
     * the application when doing this; notably, this happens sometimes during rotation, probably
     * because of a race condition in the framework. In this case, we just can't retrieve the
     * data, so we empty the cache and note that we don't know the new cursor position, and we
     * return false so that the caller knows about this and can retry later.
     *
     * @param newSelStart the new position of the selection start, as received from the system.
     * @param newSelEnd the new position of the selection end, as received from the system.
     * @param shouldFinishComposition whether we should finish the composition in progress.
     * @return true if we were able to connect to the editor successfully, false otherwise. When
     *   this method returns false, the caches could not be correctly refreshed so they were only
     *   reset: the caller should try again later to return to normal operation.
     */
    public boolean resetCachesUponCursorMoveAndReturnSuccess(final int newSelStart,
            final int newSelEnd, final boolean shouldFinishComposition) {
        mComposingText.setLength(0);
        final boolean didReloadTextSuccessfully = reloadTextCache();
        if (!didReloadTextSuccessfully) {
            Log.d(TAG, "Will try to retrieve text later.");
            // selection is set to INVALID_CURSOR_POSITION if reloadTextCache return false
            return false;
        }
        if (mExpectedSelStart != newSelStart || mExpectedSelEnd != newSelEnd) {
            mExpectedSelStart = newSelStart;
            mExpectedSelEnd = newSelEnd;
            reloadTextCache();
            if (mExpectedSelStart != newSelStart || mExpectedSelEnd != newSelEnd) {
                Log.i(TAG, "resetCachesUponCursorMove: tried to set "+newSelStart+"/"+newSelEnd+", but input field has "+mExpectedSelStart+"/"+mExpectedSelEnd);
            }
        }
        if (isConnected() && shouldFinishComposition) {
            mIC.finishComposingText();
        }
        return true;
    }

    /**
     * Reload the cached text from the InputConnection.
     *
     * @return true if successful
     */
    private boolean reloadTextCache() {
        mCommittedTextBeforeComposingText.setLength(0);
        // Clearing composing text was not in original AOSP and OpenBoard, but why? should actually
        // be necessary when reloading text. Only when called by setSelection, mComposingText isn't
        // always empty, but looks like things still work normally
        mComposingText.setLength(0);
        mIC = mParent.getCurrentInputConnection();
        // Call upon the inputconnection directly since our own method is using the cache, and
        // we want to refresh it.
        final CharSequence textBeforeCursor = getTextBeforeCursorAndDetectLaggyConnection(
                OPERATION_RELOAD_TEXT_CACHE,
                SLOW_INPUT_CONNECTION_ON_FULL_RELOAD_MS,
                Constants.EDITOR_CONTENTS_CACHE_SIZE,
                0 /* flags */);
        if (null == textBeforeCursor) {
            // For some reason the app thinks we are not connected to it. This looks like a
            // framework bug... Fall back to ground state and return false.
            mExpectedSelStart = INVALID_CURSOR_POSITION;
            mExpectedSelEnd = INVALID_CURSOR_POSITION;
            Log.e(TAG, "Unable to connect to the editor to retrieve text.");
            return false;
        }
        mCommittedTextBeforeComposingText.append(textBeforeCursor);
        return true;
    }

    private void reloadCursorPosition() {
        if (!isConnected()) return;
        helium314.keyboard.agent.TypingPerf.app(); // fork, stage 64
        final ExtractedText et = mIC.getExtractedText(new ExtractedTextRequest(), 0);
        if (et == null) return;
        mExpectedSelStart = et.selectionStart + et.startOffset;
        mExpectedSelEnd = et.selectionEnd + et.startOffset;
    }

    private void checkBatchEdit() {
        if (mNestLevel != 1) {
            // TODO: exception instead
            Log.e(TAG, "Batch edit level incorrect : " + mNestLevel);
            Log.e(TAG, DebugLogUtils.getStackTrace(4));
        }
    }

    public void finishComposingText() {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        // TODO: this is not correct! The cursor is not necessarily after the composing text.
        // In the practice right now this is only called when input ends so it will be reset so
        // it works, but it's wrong and should be fixed.
        mCommittedTextBeforeComposingText.append(mComposingText);
        mComposingText.setLength(0);
        if (isConnected()) {
            mIC.finishComposingText();
        }
    }

    public void commitCodePoint(final int codePoint) {
        commitText(StringUtils.newSingleCodePointString(codePoint), 1);
    }

    /** One selected-text request, with no selection restoration, deletion fallback or retry. */
    public ApplyOutcome replaceSelectedTextIfUnchanged(final String expected, final String replacement,
            final int selectionStart, final int selectionEnd) {
        mLastInsertWasCut = false;
        final InputConnection connection = mParent.getCurrentInputConnection();
        if (connection == null || mComposingText.length() != 0 || selectionStart < 0 || selectionEnd <= selectionStart
                || expected.length() != (long) selectionEnd - selectionStart
                || (long) selectionStart + replacement.length() > Integer.MAX_VALUE
                || Math.min(mExpectedSelStart, mExpectedSelEnd) != selectionStart
                || Math.max(mExpectedSelStart, mExpectedSelEnd) != selectionEnd)
            return ApplyOutcome.REJECTED;
        boolean attempted = false;
        boolean accepted = false;
        boolean uncertain = false;
        try {
            connection.beginBatchEdit();
            final CharSequence selected = connection.getSelectedText(0);
            if (selected != null && expected.contentEquals(selected)) {
                attempted = true;
                accepted = connection.commitText(replacement, 1);
            }
        } catch (RuntimeException ignored) {
            uncertain = attempted;
        } finally {
            try { connection.endBatchEdit(); }
            catch (RuntimeException ignored) { uncertain = attempted; }
        }
        if (!attempted) return ApplyOutcome.REJECTED;
        if (!accepted || uncertain) {
            clearUncertainGeneratedTextCaches();
            return ApplyOutcome.UNKNOWN;
        }
        try {
            int cursor = selectionStart + replacement.length();
            // stage 120: like insertTextIfCursorUnchanged, a field may take only a part of the text
            if (!replacement.isEmpty() && Boolean.FALSE.equals(fieldShowsBeforeCursor(replacement))) {
                mLastInsertWasCut = Boolean.FALSE.equals(fieldTook(replacement));
                cursor = editorCursor(connection);
            }
            if (cursor < 0 || !resetCachesUponCursorMoveAndReturnSuccess(cursor, cursor, false))
                uncertain = true;
        } catch (RuntimeException ignored) {
            uncertain = true;
        }
        if (uncertain) clearUncertainGeneratedTextCaches();
        return uncertain ? ApplyOutcome.UNKNOWN : ApplyOutcome.SUBMITTED;
    }

    /**
     * Inserts generated text at the cursor, only while the cursor is where it was previewed and
     * nothing is selected or being composed. Exactly one commit; no fallback and no retry.
     * Only call this through InputLogic.insertGeneratedText: it also refuses while the editor still
     * holds a composing span, which commitText would replace.
     */
    public ApplyOutcome insertTextIfCursorUnchanged(final String text, final int position) {
        mLastInsertWasCut = false;
        final InputConnection connection = mParent.getCurrentInputConnection();
        if (connection == null || mComposingText.length() != 0 || position < 0 || text.isEmpty()
                || (long) position + text.length() > Integer.MAX_VALUE
                || mExpectedSelStart != position || mExpectedSelEnd != position)
            return ApplyOutcome.REJECTED;
        boolean attempted = false;
        boolean accepted = false;
        boolean uncertain = false;
        final CharSequence cachedBefore = getTextBeforeCursor(UNCHANGED_LOOKBACK, 0);
        try {
            connection.beginBatchEdit();
            // A null answer here means the editor did not respond (frozen app, dead connection,
            // unsupported call). Then a null "selected text" below proves nothing: do not commit.
            if (connection.getTextBeforeCursor(1, 0) != null) {
                final CharSequence selected = connection.getSelectedText(0);
                if (selected == null || selected.length() == 0) {
                    attempted = true;
                    accepted = connection.commitText(text, 1);
                }
            }
        } catch (RuntimeException ignored) {
            uncertain = attempted;
        } finally {
            try { connection.endBatchEdit(); }
            catch (RuntimeException ignored) { uncertain = attempted; }
        }
        if (!attempted) return ApplyOutcome.REJECTED;
        if (!accepted || uncertain) {
            clearUncertainGeneratedTextCaches();
            return ApplyOutcome.UNKNOWN;
        }
        try {
            // stage 119: an input filter may drop or cut the text although commitText says true; then the cursor is where the field says
            final Boolean taken = fieldShowsBeforeCursor(text);
            if (Boolean.FALSE.equals(taken)) {
                final CharSequence before = connection.getTextBeforeCursor(UNCHANGED_LOOKBACK, 0);
                final int actual = TextUtils.equals(cachedBefore, before) ? position : editorCursor(connection);
                if (actual < 0 || !resetCachesUponCursorMoveAndReturnSuccess(actual, actual, false)) uncertain = true;
                else if (actual == position) return ApplyOutcome.REJECTED; // nothing of it arrived
                else mLastInsertWasCut = Boolean.FALSE.equals(fieldTook(text));
            } else {
                final int cursor = position + text.length();
                if (!resetCachesUponCursorMoveAndReturnSuccess(cursor, cursor, false)) uncertain = true;
            }
        } catch (RuntimeException ignored) {
            uncertain = true;
        }
        if (uncertain) clearUncertainGeneratedTextCaches();
        return uncertain ? ApplyOutcome.UNKNOWN : ApplyOutcome.SUBMITTED;
    }

    private boolean mLastInsertWasCut;
    /** How much text before the cursor tells that nothing was inserted (stage 119). */
    private static final int UNCHANGED_LOOKBACK = 64;

    /** Fork, stage 119: whether the field took only a part of the text inserted last, or changed it; asking forgets it. */
    public boolean takeInsertWasCut() {
        final boolean cut = mLastInsertWasCut;
        mLastInsertWasCut = false;
        return cut;
    }

    /**
     * Fork, stage 119: whether the field itself (not the cache) shows [text] right before the cursor, written as it is or all in capital or
     * small letters (some fields change the case); a line break may have become a space. Null while the field does not answer.
     */
    @Nullable
    public Boolean fieldShowsBeforeCursor(final String text) {
        final InputConnection connection = mParent.getCurrentInputConnection();
        if (connection == null) return null;
        final CharSequence before = connection.getTextBeforeCursor(text.length(), 0);
        if (before == null) return null;
        // an editor may answer a long read with less than asked for: then the end of the text has to match
        final String asked = before.length() == 0 ? text : text.substring(Math.max(0, text.length() - before.length()));
        return sameButForCase(asked.replace('\n', ' '), before.toString().replace('\n', ' '));
    }

    /**
     * Fork, stage 123 (review): whether the field took all of [text], also when it writes it in its own way ("4111 1111 …" for a card number,
     * an IBAN without its spaces): then the letters and digits have to be there. Null while the field does not answer, or when it is none that
     * keeps text (a terminal empties it after every commit).
     */
    @Nullable
    public Boolean fieldTook(final String text) {
        final android.view.inputmethod.EditorInfo editor = mParent.getCurrentInputEditorInfo();
        if (editor != null && editor.inputType == android.text.InputType.TYPE_NULL) return null;
        final Boolean shown = fieldShowsBeforeCursor(text);
        final String wanted = lettersAndDigits(text);
        if (!Boolean.FALSE.equals(shown) || wanted.isEmpty()) return shown;
        final InputConnection connection = mParent.getCurrentInputConnection();
        final CharSequence before = connection == null ? null : connection.getTextBeforeCursor(2 * text.length() + 16, 0);
        return before == null ? null : (Boolean) lettersAndDigits(before).endsWith(wanted);
    }

    private static String lettersAndDigits(final CharSequence text) {
        final StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); ) { // not text.codePoints(): that needs Android 7
            final int codePoint = Character.codePointAt(text, i);
            if (Character.isLetterOrDigit(codePoint)) result.appendCodePoint(codePoint);
            i += Character.charCount(codePoint);
        }
        return result.toString().toLowerCase(java.util.Locale.ROOT);
    }

    /** Fork, stage 119: [shown] is [text], or all of it in capital or in small letters as fields with such a filter show it. */
    private static boolean sameButForCase(final String text, final String shown) {
        return shown.equals(text) || shown.equals(text.toUpperCase(java.util.Locale.ROOT)) || shown.equals(text.toLowerCase(java.util.Locale.ROOT));
    }

    /** Fork, stage 135: {@link #editorCursor} of the field now; asks the app. */
    public int readEditorCursor() {
        final InputConnection connection = mParent.getCurrentInputConnection();
        return connection == null ? -1 : editorCursor(connection);
    }

    /** The plain cursor the field reports, or -1 when it does not tell or something is selected. */
    private static int editorCursor(final InputConnection connection) {
        final ExtractedTextRequest request = new ExtractedTextRequest();
        request.hintMaxChars = 1;
        final ExtractedText extracted = connection.getExtractedText(request, 0);
        if (extracted == null || extracted.selectionStart != extracted.selectionEnd) return -1;
        return extracted.selectionStart + extracted.startOffset;
    }

    /**
     * Replaces the text right before the cursor (a typed command) in one commit, only while the
     * cursor is at [position], nothing is selected or composed and the editor itself still shows
     * [expected] there. An empty [replacement] deletes it. Only call this through
     * InputLogic.replaceCommandText, which finishes a composing word first.
     */
    public ApplyOutcome replaceTextBeforeCursorIfUnchanged(final String expected, final String replacement, final int position) {
        final InputConnection connection = mParent.getCurrentInputConnection();
        final int start = position - expected.length();
        if (connection == null || mComposingText.length() != 0 || expected.isEmpty() || start < 0
                || (long) start + replacement.length() > Integer.MAX_VALUE
                || mExpectedSelStart != position || mExpectedSelEnd != position)
            return ApplyOutcome.REJECTED;
        // the character before the command, from the cache: after the replacement it must still be
        // there, also in editors that report no extracted text
        final CharSequence cachedBefore = getTextBeforeCursor(expected.length() + 1, 0);
        final boolean hasPrevious = start > 0;
        if (hasPrevious && (cachedBefore == null || cachedBefore.length() != expected.length() + 1))
            return ApplyOutcome.REJECTED;
        final char previous = hasPrevious ? cachedBefore.charAt(0) : 0;
        boolean attempted = false;
        boolean accepted = false;
        boolean uncertain = false;
        try {
            connection.beginBatchEdit();
            // read from the editor, not from the cache: the app may have changed the text meanwhile
            final CharSequence before = connection.getTextBeforeCursor(expected.length(), 0);
            // stage 119: a field that writes everything in capitals shows the same command in another case
            if (before != null && sameButForCase(expected, before.toString())
                    && editorCursorMatches(connection, position)) {
                final CharSequence selected = connection.getSelectedText(0);
                if (selected == null || selected.length() == 0) {
                    attempted = true;
                    // a composing region plus commitText is one replacement, never delete plus insert
                    accepted = connection.setComposingRegion(start, position)
                            && connection.commitText(replacement, 1);
                    // an editor that ignored the region would have inserted instead of replaced
                    if (accepted) {
                        final CharSequence after = connection.getTextBeforeCursor(replacement.length() + 1, 0);
                        final String expectedAfter = hasPrevious ? previous + replacement : replacement;
                        if (after == null || !sameButForCase(expectedAfter, after.toString())
                                || !editorCursorMatches(connection, start + replacement.length()))
                            uncertain = true;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            uncertain = attempted;
        } finally {
            // never leave a composing region over the command: the next typed letter would replace it (P25)
            if (attempted && (!accepted || uncertain)) {
                try { connection.finishComposingText(); } catch (RuntimeException ignored) { }
            }
            try { connection.endBatchEdit(); }
            catch (RuntimeException ignored) { uncertain = attempted; }
        }
        if (!attempted) return ApplyOutcome.REJECTED;
        if (!accepted || uncertain) {
            clearUncertainGeneratedTextCaches();
            return ApplyOutcome.UNKNOWN;
        }
        try {
            final int cursor = start + replacement.length();
            if (!resetCachesUponCursorMoveAndReturnSuccess(cursor, cursor, false))
                uncertain = true;
        } catch (RuntimeException ignored) {
            uncertain = true;
        }
        if (uncertain) clearUncertainGeneratedTextCaches();
        return uncertain ? ApplyOutcome.UNKNOWN : ApplyOutcome.SUBMITTED;
    }

    /**
     * The absolute cursor the editor reports, where it reports one: the replacement uses absolute
     * positions, so a cursor that moved without the keyboard knowing yet must not pass. Editors
     * without extracted text are trusted with the relative check alone.
     */
    private static boolean editorCursorMatches(final InputConnection connection, final int position) {
        final ExtractedTextRequest request = new ExtractedTextRequest();
        request.hintMaxChars = 1;
        final ExtractedText extracted = connection.getExtractedText(request, 0);
        if (extracted == null) return true;
        return extracted.selectionStart + extracted.startOffset == position
                && extracted.selectionEnd + extracted.startOffset == position;
    }

    private void clearUncertainGeneratedTextCaches() {
        mCommittedTextBeforeComposingText.setLength(0);
        mComposingText.setLength(0);
        mExpectedSelStart = INVALID_CURSOR_POSITION;
        mExpectedSelEnd = INVALID_CURSOR_POSITION;
    }

    /**
     * Calls {@link InputConnection#commitText(CharSequence, int)}.
     *
     * @param text The text to commit. This may include styles.
     * @param newCursorPosition The new cursor position around the text.
     */
    public void commitText(final CharSequence text, final int newCursorPosition) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "committing "+text.length()+" characters");
        mCommittedTextBeforeComposingText.append(text);
        // TODO: the following is exceedingly error-prone. Right now when the cursor is in the
        //  middle of the composing word mComposingText only holds the part of the composing text
        //  that is before the cursor, so this actually works, but it's terribly confusing. Fix this.
        mExpectedSelStart += text.length() - mComposingText.length();
        mExpectedSelEnd = mExpectedSelStart;
        mComposingText.setLength(0);
        if (isConnected()) {
            mTempObjectForCommitText.clear();
            mTempObjectForCommitText.append(text);
            final CharacterStyle[] spans = mTempObjectForCommitText.getSpans(
                    0, text.length(), CharacterStyle.class);
            for (final CharacterStyle span : spans) {
                final int spanStart = mTempObjectForCommitText.getSpanStart(span);
                final int spanEnd = mTempObjectForCommitText.getSpanEnd(span);
                final int spanFlags = mTempObjectForCommitText.getSpanFlags(span);
                // We have to adjust the end of the span to include an additional character.
                // This is to avoid splitting a unicode surrogate pair.
                // See helium314.keyboard.latin.common.Constants.UnicodeSurrogate
                // See https://b.corp.google.com/issues/19255233
                if (0 < spanEnd && spanEnd < mTempObjectForCommitText.length()) {
                    final char spanEndChar = mTempObjectForCommitText.charAt(spanEnd - 1);
                    final char nextChar = mTempObjectForCommitText.charAt(spanEnd);
                    if (UnicodeSurrogate.isLowSurrogate(spanEndChar)
                            && UnicodeSurrogate.isHighSurrogate(nextChar)) {
                        mTempObjectForCommitText.setSpan(span, spanStart, spanEnd + 1, spanFlags);
                    }
                }
            }
            mIC.commitText(mTempObjectForCommitText, newCursorPosition);
        }
    }

    @Nullable
    public CharSequence getSelectedText(final int flags) {
        if (isConnected()) helium314.keyboard.agent.TypingPerf.app(); // fork, stage 64
        return isConnected() ?  mIC.getSelectedText(flags) : null;
    }

    public boolean canDeleteCharacters() {
        return mExpectedSelStart > 0;
    }

    public boolean hasTextAfterCursor() {
        final CharSequence after = getTextAfterCursor(1, 0);
        return !TextUtils.isEmpty(after);
    }

    /**
     * Gets the caps modes we should be in after this specific string.
     * <p>
     * This returns a bit set of TextUtils#CAP_MODE_*, masked by the inputType argument.
     * This method also supports faking an additional space after the string passed in argument,
     * to support cases where a space will be added automatically, like in phantom space
     * state for example.
     * Note that for English, we are using American typography rules (which are not specific to
     * American English, it's just the most common set of rules for English).
     *
     * @param inputType a mask of the caps modes to test for.
     * @param spacingAndPunctuations the values of the settings to use for locale and separators.
     * @param hasSpaceBefore if we should consider there should be a space after the string.
     * @return the caps modes that should be on as a set of bits
     */
    public int getCursorCapsMode(final int inputType,
            final SpacingAndPunctuations spacingAndPunctuations, final boolean hasSpaceBefore) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return Constants.TextUtils.CAP_MODE_OFF;
        }
        if (!TextUtils.isEmpty(mComposingText)) {
            if (hasSpaceBefore) {
                // If we have some composing text and a space before, then we should have
                // MODE_CHARACTERS and MODE_WORDS on.
                return (TextUtils.CAP_MODE_CHARACTERS | TextUtils.CAP_MODE_WORDS) & inputType;
            }
            // We have some composing text - we should be in MODE_CHARACTERS only.
            return TextUtils.CAP_MODE_CHARACTERS & inputType;
        }
        // TODO: this will generally work, but there may be cases where the buffer contains SOME
        //  information but not enough to determine the caps mode accurately. This may happen after
        //  heavy pressing of delete, for example DEFAULT_TEXT_CACHE_SIZE - 5 times or so.
        //  getCapsMode should be updated to be able to return a "not enough info" result so that
        //  we can get more context only when needed.
        if (TextUtils.isEmpty(mCommittedTextBeforeComposingText) && 0 != mExpectedSelStart) {
            if (!reloadTextCache()) {
                Log.w(TAG, "Unable to connect to the editor. "
                        + "Setting caps mode without knowing text.");
            }
        }
        // This never calls InputConnection#getCapsMode - in fact, it's a static method that
        // never blocks or initiates IPC.
        // TODO: don't call #toString() here. Instead, all accesses to
        //  mCommittedTextBeforeComposingText should be done on the main thread.
        return CapsModeUtils.getCapsMode(mCommittedTextBeforeComposingText.toString(), inputType,
                spacingAndPunctuations, hasSpaceBefore);
    }

    public int getCodePointBeforeCursor() {
        final CharSequence text = mComposingText.length() == 0 ? mCommittedTextBeforeComposingText : mComposingText;
        final int length = text.length();
        if (length < 1) return Constants.NOT_A_CODE;
        return Character.codePointBefore(text, length);
    }

    public int getCharBeforeBeforeCursor() {
        if (mComposingText.length() >= 2) return mComposingText.charAt(mComposingText.length() - 2);
        final int length = mCommittedTextBeforeComposingText.length();
        if (mComposingText.length() == 1) {
            if (length < 1) return Constants.NOT_A_CODE;
            return mCommittedTextBeforeComposingText.charAt(length - 1);
        }
        if (length < 2) return Constants.NOT_A_CODE;
        return mCommittedTextBeforeComposingText.charAt(length - 2);
    }

    /**
     * Fork, stage 64c (P3): read-only snapshot of the cached text before the cursor without IPC to
     * the edited app. Returns null when cursor position is unknown or text is selected.
     * Must only be called on the main thread (matches {@link #mCommittedTextBeforeComposingText} access).
     */
    @Nullable
    public String getCachedTextBeforeCursor() {
        if (INVALID_CURSOR_POSITION == mExpectedSelStart || hasSelection()) {
            return null;
        }
        final int committedLen = mCommittedTextBeforeComposingText.length();
        final int composingLen = mComposingText.length();
        if (committedLen == 0 && composingLen == 0) {
            return "";
        }
        final StringBuilder s = new StringBuilder(committedLen + composingLen);
        s.append(mCommittedTextBeforeComposingText);
        s.append(mComposingText);
        return s.toString();
    }

    @Nullable public CharSequence getTextBeforeCursor(final int n, final int flags) {
        final int cachedLength = mCommittedTextBeforeComposingText.length() + mComposingText.length();
        // If we have enough characters to satisfy the request, or if we have all characters in
        // the text field, then we can return the cached version right away.
        // However, if we don't have an expected cursor position, then we should always
        // go fetch the cache again (as it happens, INVALID_CURSOR_POSITION < 0, so we need to
        // test for this explicitly)
        if (INVALID_CURSOR_POSITION != mExpectedSelStart
                && (cachedLength >= n || cachedLength >= mExpectedSelStart)) {
            final StringBuilder s = new StringBuilder(mCommittedTextBeforeComposingText.toString());
            // We call #toString() here to create a temporary object.
            // In some situations, this method is called on a worker thread, and it's possible
            // the main thread touches the contents of mComposingText while this worker thread
            // is suspended, because mComposingText is a StringBuilder. This may lead to crashes,
            // so we call #toString() on it. That will result in the return value being strictly
            // speaking wrong, but since this is used for basing bigram probability off, and
            // it's only going to matter for one getSuggestions call, it's fine in the practice.
            s.append(mComposingText.toString());
            if (s.length() > n) {
                s.delete(0, s.length() - n);
            }
            return s;
        }
        return getTextBeforeCursorAndDetectLaggyConnection(
                OPERATION_GET_TEXT_BEFORE_CURSOR,
                SLOW_INPUT_CONNECTION_ON_PARTIAL_RELOAD_MS,
                n, flags);
    }

    @Nullable private CharSequence getTextBeforeCursorAndDetectLaggyConnection(
            final int operation, final long timeout, final int n, final int flags) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return null;
        }
        final long startTime = SystemClock.uptimeMillis();
        helium314.keyboard.agent.TypingPerf.app(); // fork, stage 64: one request to the app (a count, never text)
        final CharSequence result = mIC.getTextBeforeCursor(n, flags);
        detectLaggyConnection(operation, timeout, startTime);

        // only do the consistency check if we actually have text (i.e. we're not coming from some reload / reset)
        if ((mCommittedTextBeforeComposingText.length() > 0 || mComposingText.length() > 0)
                && result != null && !checkTextBeforeCursorConsistency(result)) {
            // inconsistent state can occur for (at least) two reasons
            // 1. the app actively changes text field content, e.g. joplin when deleting list markers like "2."
            // 2. the app has outdated contents in the text field, e.g. com.farmerbb.notepad returns the
            //     just deleted char right after deletion, instead of the correct one
            //     todo: understand where this inconsistent state comes from, is it really the other app's fault, or is it HeliBoard?
            Log.w(TAG, "cached text out of sync, reloading");
            reloadCursorPosition();
            reloadTextCache();
        }
        return result;
    }

    // checks whether the end of cached text before cursor is the same as end of the given CharSequence
    // this is done to find inconsistencies that arise in some text fields when characters are deleted, but also in some other cases
    // only checks the end for performance reasons
    // may need to check more than just the last character, because the text may end in e.g. rrrrr and even there a single car offset should be found
    private boolean checkTextBeforeCursorConsistency(final CharSequence textField) {
        final int lastIndex = textField.length() - 1;
        if (lastIndex == -1) return true;
        final char lastChar = textField.charAt(lastIndex);
        final int composingLength = mComposingText.length();
        for (int i = 0; i <= lastIndex; i++) {
            // get last minus i character and compare
            final char currentTextFieldChar = textField.charAt(lastIndex - i);
            final char currentCachedChar;
            if (i < composingLength) {
                // take char from composing text
                currentCachedChar = mComposingText.charAt(composingLength - 1 - i);
            } else {
                // take last char from mCommittedTextBeforeComposingText, consider composing length
                final int index = mCommittedTextBeforeComposingText.length() - 1 - (i - composingLength);
                if (index < mCommittedTextBeforeComposingText.length() && index >= 0)
                    // todo: this can still cause an exception if mCommittedTextBeforeComposingText changes just at the right time (different threads!)
                    currentCachedChar = mCommittedTextBeforeComposingText.charAt(index);
                else return lastIndex > 100; // still let it pass if the same character is repeated many times, but cached text too short
            }

            if (currentTextFieldChar != currentCachedChar)
                // different character -> inconsistent
                return false;

            if (lastChar != currentTextFieldChar)
                // not the same, and no inconsistency found so far -> unlikely there is one that won't be found later -> return early
                return true;
        }
        return true; // no inconsistency found after going through everything
    }

    @Nullable public CharSequence getTextAfterCursor(final int n, final int flags) {
        return getTextAfterCursorAndDetectLaggyConnection(
                OPERATION_GET_TEXT_AFTER_CURSOR,
                SLOW_INPUT_CONNECTION_ON_PARTIAL_RELOAD_MS,
                n, flags);
    }

    @Nullable private CharSequence getTextAfterCursorAndDetectLaggyConnection(
            final int operation, final long timeout, final int n, final int flags) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return null;
        }
        final long startTime = SystemClock.uptimeMillis();
        helium314.keyboard.agent.TypingPerf.app(); // fork, stage 64
        final CharSequence result = mIC.getTextAfterCursor(n, flags);
        detectLaggyConnection(operation, timeout, startTime);
        return result;
    }

    private void detectLaggyConnection(final int operation, final long timeout, final long startTime) {
        final long duration = SystemClock.uptimeMillis() - startTime;
        if (duration >= timeout) {
            final String operationName = OPERATION_NAMES[operation];
            Log.w(TAG, "Slow InputConnection: " + operationName + " took " + duration + " ms.");
            StatsUtils.onInputConnectionLaggy(operation, duration);
            mLastSlowInputConnectionTime = SystemClock.uptimeMillis();
        } else if (duration < timeout / 5 && hasSlowInputConnection()) {
            // we have a fast connection now, maybe the slowness was just a hickup
            mLastSlowInputConnectionTime -= SLOW_INPUTCONNECTION_PERSIST_MS / 2;
            Log.d(TAG, "InputConnection: much faster now, reducing persist time");
        }
    }

    public void deleteTextBeforeCursor(final int beforeLength) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        // TODO: the following is incorrect if the cursor is not immediately after the composition.
        //  Right now we never come here in this case because we reset the composing state before we
        //  come here in this case, but we need to fix this.
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "deleting "+beforeLength+" characters before cursor");
        final int remainingChars = mComposingText.length() - beforeLength;
        if (remainingChars >= 0) {
            mComposingText.setLength(remainingChars);
        } else {
            mComposingText.setLength(0);
            // Never cut under 0
            final int len = Math.max(mCommittedTextBeforeComposingText.length()
                    + remainingChars, 0);
            mCommittedTextBeforeComposingText.setLength(len);
        }
        if (mExpectedSelStart > beforeLength) {
            mExpectedSelStart -= beforeLength;
            mExpectedSelEnd -= beforeLength;
        } else {
            // There are fewer characters before the cursor in the buffer than we are being asked to
            // delete. Only delete what is there, and update the end with the amount deleted.
            mExpectedSelEnd -= mExpectedSelStart;
            mExpectedSelStart = 0;
        }
        if (isConnected()) {
            mIC.deleteSurroundingText(beforeLength, 0);
        }
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
    }

    public void performEditorAction(final int actionId) {
        mIC = mParent.getCurrentInputConnection();
        if (isConnected()) {
            mIC.performEditorAction(actionId);
        }
    }

    public void sendKeyEvent(final KeyEvent keyEvent) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DebugFlags.DEBUG_ENABLED) // no details, might be too sensitive
            Log.d(TAG, "key event with action "+keyEvent.getAction()+", is control: "+Character.isISOControl(keyEvent.getUnicodeChar()));
        if (keyEvent.getAction() == KeyEvent.ACTION_DOWN) {
            if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
            // This method is only called for enter or backspace when speaking to old applications
            // (target SDK <= 15 (Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1)), or for digits.
            // When talking to new applications we never use this method because it's inherently
            // racy and has unpredictable results, but for backward compatibility we continue
            // sending the key events for only Enter and Backspace because some applications
            // mistakenly catch them to do some stuff.
            switch (keyEvent.getKeyCode()) {
            case KeyEvent.KEYCODE_ENTER:
                mCommittedTextBeforeComposingText.append("\n");
                mExpectedSelStart += 1;
                mExpectedSelEnd = mExpectedSelStart;
                break;
            case KeyEvent.KEYCODE_DEL:
                if (0 == mComposingText.length()) {
                    if (mCommittedTextBeforeComposingText.length() > 0) {
                        mCommittedTextBeforeComposingText.delete(
                                mCommittedTextBeforeComposingText.length() - 1,
                                mCommittedTextBeforeComposingText.length());
                    }
                } else {
                    mComposingText.delete(mComposingText.length() - 1, mComposingText.length());
                }
                if (mExpectedSelStart > 0 && mExpectedSelStart == mExpectedSelEnd) {
                    // TODO: Handle surrogate pairs.
                    mExpectedSelStart -= 1;
                }
                mExpectedSelEnd = mExpectedSelStart;
                break;
            case KeyEvent.KEYCODE_UNKNOWN:
                if (null != keyEvent.getCharacters()) {
                    mCommittedTextBeforeComposingText.append(keyEvent.getCharacters());
                    mExpectedSelStart += keyEvent.getCharacters().length();
                    mExpectedSelEnd = mExpectedSelStart;
                }
                break;
            default:
                final int codePoint = keyEvent.getUnicodeChar();
                if (Character.isISOControl(codePoint))
                    break; // don't append text if there is no actual text
                final String text = StringUtils.newSingleCodePointString(codePoint);
                mCommittedTextBeforeComposingText.append(text);
                mExpectedSelStart += text.length();
                mExpectedSelEnd = mExpectedSelStart;
                break;
            }
        }
        if (isConnected()) {
            mIC.sendKeyEvent(keyEvent);
        }
    }

    public void setComposingRegion(final int start, final int end) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        final int moveBy = mExpectedSelStart - start; // determine now, as mExpectedSelStart may change in getTextBeforeCursor
        final CharSequence textBeforeCursor =
                getTextBeforeCursor(Constants.EDITOR_CONTENTS_CACHE_SIZE + (end - start), 0);
        mCommittedTextBeforeComposingText.setLength(0);
        // also clear composing text, otherwise we may append existing text
        // this can happen when we're a little out of sync with the editor
        mComposingText.setLength(0);
        if (!TextUtils.isEmpty(textBeforeCursor)) {
            // The cursor is not necessarily at the end of the composing text, but we have its
            // position in mExpectedSelStart and mExpectedSelEnd. In this case we want the start
            // of the text, so we should use mExpectedSelStart. In other words, the composing
            // text starts (mExpectedSelStart - start) characters before the end of textBeforeCursor
            final int indexOfStartOfComposingText = Math.max(textBeforeCursor.length() - moveBy, 0);
            mComposingText.append(textBeforeCursor.subSequence(indexOfStartOfComposingText,
                    textBeforeCursor.length()));
            mCommittedTextBeforeComposingText.append(
                    textBeforeCursor.subSequence(0, indexOfStartOfComposingText));
        }
        if (isConnected()) {
            mIC.setComposingRegion(start, end);
        }
    }

    // return whether the text was (probably) set correctly
    // unfortunately this is necessary in some cases
    public boolean setComposingText(final CharSequence text, final int newCursorPosition) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        mExpectedSelStart += text.length() - mComposingText.length();
        mExpectedSelEnd = mExpectedSelStart;
        mComposingText.setLength(0);
        mComposingText.append(text);
        // TODO: support values of newCursorPosition != 1. At this time, this is never called with
        //  newCursorPosition != 1.
        if (isConnected()) {
            if (DebugFlags.DEBUG_ENABLED)
                Log.d(TAG, "setting composing text of length "+text.length()); // don't log actual text
            mIC.setComposingText(text, newCursorPosition);
            if (!Settings.getValues().mInputAttributes.mShouldShowSuggestions && text.length() > 0) {
                // We have a field that disables suggestions, but still committed text is set.
                // This might lead to weird bugs (e.g. https://github.com/HeliBorg/HeliBoard/issues/225), so better do
                // a sanity check whether the wanted text has been set.
                // Note that the check may also fail because the text field is not yet updated, so we don't want to check everything!
                helium314.keyboard.agent.TypingPerf.app(); // fork, stage 64
                final CharSequence lastChar = mIC.getTextBeforeCursor(1, 0);
                if (lastChar == null || lastChar.length() == 0 || text.charAt(text.length() - 1) != lastChar.charAt(0)) {
                    // fork (stage 61): no field text in the log (length only), and the card "Letztes Feld" counts the refusal
                    Log.w(TAG, "composing text of length " + text.length() + " was not taken by the editor");
                    helium314.keyboard.agent.LastField.onComposingRefused();
                    // fork (stage 61): keep what the editor holds. InputLogic resets the word composer after this, so the
                    // next key would start a new composing text and the framework would replace the old composing region
                    // with it (an editor that changes the text, e.g. all caps, would lose the earlier letters).
                    finishComposingText();
                    return false;
                }
            }
        }
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        return true;
    }

    /**
     * Set the selection of the text editor.
     * <p>
     * Calls through to {@link InputConnection#setSelection(int, int)}.
     *
     * @param start the character index where the selection should start.
     * @param end the character index where the selection should end.
     * @return Returns true on success, false on failure: either the input connection is no longer
     * valid when setting the selection or when retrieving the text cache at that point, or
     * invalid arguments were passed.
     */
    public boolean setSelection(final int start, final int end) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "setting selection from "+start+" to "+end);

        if (start < 0 || end < 0) {
            return false;
        }
        if (start > end) {
            mExpectedSelStart = end;
            mExpectedSelEnd = start;
        } else {
            mExpectedSelStart = start;
            mExpectedSelEnd = end;
        }
        if (isConnected()) {
            final boolean isIcValid = mIC.setSelection(start, end);
            if (!isIcValid) {
                return false;
            }
        }
        return reloadTextCache();
    }

    public void selectAll() {
        if (!isConnected()) return;
        if (mExpectedSelStart != mExpectedSelEnd && mExpectedSelStart == 0 && !hasTextAfterCursor()) { // all text already selected
            mIC.setSelection(mExpectedSelEnd, mExpectedSelEnd);
        } else mIC.performContextMenuAction(android.R.id.selectAll);
    }

    public void selectWord(final SpacingAndPunctuations spacingAndPunctuations, final String script) {
        if (!isConnected()) return;
        if (mExpectedSelStart != mExpectedSelEnd) { // already something selected
            mIC.setSelection(mExpectedSelEnd, mExpectedSelEnd);
            return;
        }
        final TextRange range = getWordRangeAtCursor(spacingAndPunctuations, script);
        if (range == null) return;
        mIC.setSelection(mExpectedSelStart - range.getNumberOfCharsInWordBeforeCursor(), mExpectedSelStart + range.getNumberOfCharsInWordAfterCursor());
    }

    public void copyText(final boolean getSelection) {
        CharSequence text = null;
        if (getSelection) {
            // copy selected text, and if nothing is selected copy the whole text
            text = getSelectedText(InputConnection.GET_TEXT_WITH_STYLES);
        }
        if (text == null || text.length() == 0) {
            // we have no selection, get the whole text
            final ExtractedTextRequest etr = new ExtractedTextRequest();
            etr.flags = InputConnection.GET_TEXT_WITH_STYLES;
            etr.hintMaxChars = Integer.MAX_VALUE;
            final ExtractedText et = mIC.getExtractedText(etr, 0);
            if (et == null) return;
            text = et.text;
        }
        if (text == null || text.length() == 0) return;
        final ClipboardManager cm = (ClipboardManager) mParent.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("copied text", text));
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) {
            KeyboardSwitcher.getInstance().showToast(mParent.getString(R.string.toast_msg_clipboard_copy), true);
        }
    }

    public void commitCorrection(final CorrectionInfo correctionInfo) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        // This has no effect on the text field and does not change its content. It only makes
        // TextView flash the text for a second based on indices contained in the argument.
        if (isConnected()) {
            mIC.commitCorrection(correctionInfo);
        }
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
    }

    public void commitCompletion(final CompletionInfo completionInfo) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
        CharSequence text = completionInfo.getText();
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "committing completion of length "+text.length()); // don't log actual text
        // text should never be null, but just in case, it's better to insert nothing than to crash
        if (null == text) text = "";
        mCommittedTextBeforeComposingText.append(text);
        mExpectedSelStart += text.length() - mComposingText.length();
        mExpectedSelEnd = mExpectedSelStart;
        mComposingText.setLength(0);
        if (isConnected()) {
            mIC.commitCompletion(completionInfo);
        }
        if (DEBUG_PREVIOUS_TEXT) checkConsistencyForDebug();
    }

    @NonNull
    public NgramContext getNgramContextFromNthPreviousWord(
            final SpacingAndPunctuations spacingAndPunctuations, final int n) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return NgramContext.EMPTY_PREV_WORDS_INFO;
        }
        final CharSequence prev = getTextBeforeCursor(NUM_CHARS_TO_GET_BEFORE_CURSOR, 0);
        if (DEBUG_PREVIOUS_TEXT && null != prev) {
            final int checkLength = NUM_CHARS_TO_GET_BEFORE_CURSOR - 1;
            final String reference = prev.length() <= checkLength ? prev.toString()
                    : prev.subSequence(prev.length() - checkLength, prev.length()).toString();
            // TODO: right now the following works because mComposingText holds the part of the
            //  composing text that is before the cursor, but this is very confusing. We should
            //  fix it.
            final StringBuilder internal = new StringBuilder()
                    .append(mCommittedTextBeforeComposingText).append(mComposingText);
            if (internal.length() > checkLength) {
                internal.delete(0, internal.length() - checkLength);
                if (!(reference.equals(internal.toString()))) {
                    final String context = "Expected text = " + internal + "\nActual text = " + reference;
                    ((LatinIME)mParent).debugDumpStateAndCrashWithException(context);
                }
            }
        }
        return NgramContextUtils.getNgramContextFromNthPreviousWord(prev, spacingAndPunctuations, n);
    }

    /**
     * Returns the text surrounding the cursor.
     *
     * @param spacingAndPunctuations the rules for spacing and punctuation
     * @param script the script we consider to be writing words, as one of ScriptUtils.SCRIPT_*
     * @return a range containing the text surrounding the cursor (does NOT include the current selection, if any)
     */
    @Nullable public TextRange getWordRangeAtCursor(final SpacingAndPunctuations spacingAndPunctuations,
            final String script) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return null;
        }
        CharSequence before = getTextBeforeCursorAndDetectLaggyConnection(
                OPERATION_GET_WORD_RANGE_AT_CURSOR,
                SLOW_INPUT_CONNECTION_ON_PARTIAL_RELOAD_MS,
                NUM_CHARS_TO_GET_BEFORE_CURSOR,
                InputConnection.GET_TEXT_WITH_STYLES);
        final CharSequence after = getTextAfterCursorAndDetectLaggyConnection(
                OPERATION_GET_WORD_RANGE_AT_CURSOR,
                SLOW_INPUT_CONNECTION_ON_PARTIAL_RELOAD_MS,
                NUM_CHARS_TO_GET_AFTER_CURSOR,
                InputConnection.GET_TEXT_WITH_STYLES);
        if (before == null || after == null) {
            return null;
        }
        return StringUtilsKt.getTouchedWordRange(before, after, script, spacingAndPunctuations);
    }

    public boolean isCursorTouchingWord(final SpacingAndPunctuations spacingAndPunctuations,
            boolean checkTextAfter) {
        if (checkTextAfter && isCursorFollowedByWordCharacter(spacingAndPunctuations)) {
            // If what's after the cursor is a word character, then we're touching a word.
            return true;
        }
        if (mComposingText.length() > 0) {
            // a composing region should always count as a word
            return true;
        }
        return StringUtilsKt.endsWithWordCodepoint(mCommittedTextBeforeComposingText.toString(), spacingAndPunctuations);
    }

    public boolean isCursorFollowedByWordCharacter(
            final SpacingAndPunctuations spacingAndPunctuations) {
        final CharSequence after = getTextAfterCursor(1, 0);
        if (TextUtils.isEmpty(after)) {
            return false;
        }
        final int codePointAfterCursor = Character.codePointAt(after, 0);
        return !spacingAndPunctuations.isWordSeparator(codePointAfterCursor)
                && !spacingAndPunctuations.isWordConnector(codePointAfterCursor);
    }

    public void removeTrailingSpace() {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        final int codePointBeforeCursor = getCodePointBeforeCursor();
        if (Constants.CODE_SPACE == codePointBeforeCursor) {
            deleteTextBeforeCursor(1);
        }
    }

    public boolean sameAsTextBeforeCursor(final CharSequence text) {
        final CharSequence beforeText = getTextBeforeCursor(text.length(), 0);
        return TextUtils.equals(text, beforeText);
    }

    public boolean revertDoubleSpacePeriod(final SpacingAndPunctuations spacingAndPunctuations) {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        // Here we test whether we indeed have a period and a space before us. This should not
        // be needed, but it's there just in case something went wrong.
        final CharSequence textBeforeCursor = getTextBeforeCursor(2, 0);
        if (!TextUtils.equals(spacingAndPunctuations.mSentenceSeparatorAndSpace,
                textBeforeCursor)) {
            // Theoretically we should not be coming here if there isn't ". " before the
            // cursor, but the application may be changing the text while we are typing, so
            // anything goes. We should not crash.
            Log.d(TAG, "Tried to revert double-space combo but we didn't find \""
                    + spacingAndPunctuations.mSentenceSeparatorAndSpace
                    + "\" just before the cursor.");
            return false;
        }
        // Double-space results in ". ". A backspace to cancel this should result in a single
        // space in the text field, so we replace ". " with a single space.
        deleteTextBeforeCursor(2);
        final String singleSpace = " ";
        commitText(singleSpace, 1);
        return true;
    }

    public boolean revertSwapPunctuation() {
        if (DEBUG_BATCH_NESTING) checkBatchEdit();
        // Here we test whether we indeed have a space and something else before us. This should not
        // be needed, but it's there just in case something went wrong.
        final CharSequence textBeforeCursor = getTextBeforeCursor(2, 0);
        // NOTE: This does not work with surrogate pairs. Hopefully when the keyboard is able to
        // enter surrogate pairs this code will have been removed.
        if (TextUtils.isEmpty(textBeforeCursor)
                || (Constants.CODE_SPACE != textBeforeCursor.charAt(1))) {
            // We may only come here if the application is changing the text while we are typing.
            // This is quite a broken case, but not logically impossible, so we shouldn't crash,
            // but some debugging log may be in order.
            Log.d(TAG, "Tried to revert a swap of punctuation but we didn't "
                    + "find a space just before the cursor.");
            return false;
        }
        deleteTextBeforeCursor(2);
        final String text = " " + textBeforeCursor.subSequence(0, 1);
        commitText(text, 1);
        return true;
    }

    /**
     * Heuristic to determine if this is an expected update of the cursor.
     * <p>
     * Sometimes updates to the cursor position are late because of their asynchronous nature.
     * This method tries to determine if this update is one, based on the values of the cursor
     * position in the update, and the currently expected position of the cursor according to
     * LatinIME's internal accounting. If this is not a belated expected update, then it should
     * mean that the user moved the cursor explicitly.
     * This is quite robust, but of course it's not perfect. In particular, it will fail in the
     * case we get an update A, the user types in N characters so as to move the cursor to A+N but
     * we don't get those, and then the user places the cursor between A and A+N, and we get only
     * this update and not the ones in-between. This is almost impossible to achieve even trying
     * very very hard.
     *
     * @param oldSelStart The value of the old selection in the update.
     * @param newSelStart The value of the new selection in the update.
     * @param oldSelEnd The value of the old selection end in the update.
     * @param newSelEnd The value of the new selection end in the update.
     * @return whether this is a belated expected update or not.
     */
    public boolean isBelatedExpectedUpdate(final int oldSelStart, final int newSelStart,
            final int oldSelEnd, final int newSelEnd, final int composingSpanStart, final int composingSpanEnd) {
        // This update is "belated" if we are expecting it. That is, mExpectedSelStart and
        // mExpectedSelEnd match the new values that the TextView is updating TO.
        if (mExpectedSelStart == newSelStart && mExpectedSelEnd == newSelEnd) {
            if (composingSpanEnd - composingSpanStart < mComposingText.length()) {
                // composing span is smaller than expected, maybe changed by the app (see #1141)
                // larger composing span is ok, because mComposingText only contains the word up to the cursor
                return false;
            }
            return true;
        }
        // This update is not belated if mExpectedSelStart and mExpectedSelEnd match the old
        // values, and one of newSelStart or newSelEnd is updated to a different value. In this
        // case, it is likely that something other than the IME has moved the selection endpoint
        // to the new value.
        if (mExpectedSelStart == oldSelStart && mExpectedSelEnd == oldSelEnd
                && (oldSelStart != newSelStart || oldSelEnd != newSelEnd)) return false;
        // If neither of the above two cases hold, then the system may be having trouble keeping up
        // with updates. If 1) the selection is a cursor, 2) newSelStart is between oldSelStart
        // and mExpectedSelStart, and 3) newSelEnd is between oldSelEnd and mExpectedSelEnd, then
        // assume a belated update.
        return (newSelStart == newSelEnd)
                && (newSelStart - oldSelStart) * (mExpectedSelStart - newSelStart) >= 0
                && (newSelEnd - oldSelEnd) * (mExpectedSelEnd - newSelEnd) >= 0;
    }

    /**
     * Looks at the text just before the cursor to find out if it looks like a URL.
     * <p>
     * The weakest point here is, if we don't have enough text bufferized, we may fail to realize
     * we are in URL situation, but other places in this class have the same limitation and it
     * does not matter too much in the practice.
     */
    public boolean textBeforeCursorLooksLikeURL() {
        return StringUtils.lastPartLooksLikeURL(mCommittedTextBeforeComposingText);
    }

    public boolean nonWordCodePointAndNoSpaceBeforeCursor(final SpacingAndPunctuations spacingAndPunctuations) {
        return StringUtilsKt.nonWordCodePointAndNoSpaceBeforeCursor(mCommittedTextBeforeComposingText, spacingAndPunctuations);
    }

    public boolean spaceBeforeCursor() {
        return mCommittedTextBeforeComposingText.indexOf(" ") != -1;
    }

    public int getCharCountToDeleteBeforeCursor() {
        int lastCodePoint = getCodePointBeforeCursor();
        if (StringUtils.mightBeEmoji(lastCodePoint) || Character.isSupplementaryCodePoint(lastCodePoint) || ConstantsKt.getCombiningRange().contains(lastCodePoint)) {
            CharSequence text = getTextBeforeCursor(NUM_CHARS_TO_GET_BEFORE_CURSOR, 0);
            if (TextUtils.isEmpty(text)) return 1;
            return StringUtilsKt.getLastGrapheme(text.toString()).length();
        }
        return 1;
    }

    public boolean hasLetterBeforeLastSpaceBeforeCursor() {
        return StringUtilsKt.hasLetterBeforeLastSpaceBeforeCursor(mCommittedTextBeforeComposingText);
    }

    public boolean wordBeforeCursorMayBeEmail() {
        return mCommittedTextBeforeComposingText.lastIndexOf(" ") < mCommittedTextBeforeComposingText.lastIndexOf("@");
    }

    public CharSequence textBeforeCursorUntilLastWhitespaceOrDoubleSlash() {
        int startIndex = 0;
        boolean previousWasSlash = false;
        for (int i = mCommittedTextBeforeComposingText.length() - 1; i >= 0; i--) {
            final char c = mCommittedTextBeforeComposingText.charAt(i);
            if (Character.isWhitespace(c)) {
                startIndex = i + 1;
                break;
            }
            if (c == '/') {
                if (previousWasSlash) {
                    startIndex = i + 2;
                    break;
                }
                previousWasSlash = true;
            } else {
                previousWasSlash = false;
            }
        }
        return mCommittedTextBeforeComposingText.subSequence(startIndex, mCommittedTextBeforeComposingText.length());
    }

    /**
     * Looks at the text just before the cursor to find out if we are inside a double quote.
     * <p>
     * As with #textBeforeCursorLooksLikeURL, this is dependent on how much text we have cached.
     * However this won't be a concrete problem in most situations, as the cache is almost always
     * long enough for this use.
     */
    public boolean isInsideDoubleQuoteOrAfterDigit() {
        return StringUtils.isInsideDoubleQuoteOrAfterDigit(mCommittedTextBeforeComposingText);
    }

    /**
     * Try to get the text from the editor to expose lies the framework may have been
     * telling us. Concretely, when the device rotates and when the keyboard reopens in the same
     * text field after having been closed with the back key, the frameworks tells us about where
     * the cursor used to be initially in the editor at the time it first received the focus; this
     * may be completely different from the place it is upon rotation. Since we don't have any
     * means to get the real value, try at least to ask the text view for some characters and
     * detect the most damaging cases: when the cursor position is declared to be much smaller
     * than it really is.
     * (renamed the method, because we clearly ask the editorInfo to provide initial selection, no reason to complain about it
     * being initial and thus possibly outdated)
     */
    public void tryFixIncorrectCursorPosition() {
        mIC = mParent.getCurrentInputConnection();
        final CharSequence textBeforeCursor = getTextBeforeCursor(
                Constants.EDITOR_CONTENTS_CACHE_SIZE, 0);
        if (isConnected()) helium314.keyboard.agent.TypingPerf.app(); // fork, stage 64
        final CharSequence selectedText = isConnected() ? mIC.getSelectedText(0 /* flags */) : null;
        if (null == textBeforeCursor ||
                (!TextUtils.isEmpty(selectedText) && mExpectedSelEnd == mExpectedSelStart)) {
            // If textBeforeCursor is null, we have no idea what kind of text field we have or if
            // thinking about the "cursor position" actually makes any sense. In this case we
            // remember a meaningless cursor position. Contrast this with an empty string, which is
            // valid and should mean the cursor is at the start of the text.
            // Also, if we expect we don't have a selection but we DO have non-empty selected text,
            // then the framework lied to us about the cursor position. In this case, we should just
            // revert to the most basic behavior possible for the next action (backspace in
            // particular comes to mind), so we remember a meaningless cursor position which should
            // result in degraded behavior from the next input.
            // Interestingly, in either case, chances are any action the user takes next will result
            // in a call to onUpdateSelection, which should set things right.
            mExpectedSelStart = mExpectedSelEnd = Constants.NOT_A_CURSOR_POSITION;
        } else {
            final int textLength = textBeforeCursor.length();
            if (textLength < Constants.EDITOR_CONTENTS_CACHE_SIZE
                    && (textLength > mExpectedSelStart
                            ||  mExpectedSelStart < Constants.EDITOR_CONTENTS_CACHE_SIZE)) {
                // It should not be possible to have only one of those variables be
                // NOT_A_CURSOR_POSITION, so if they are equal, either the selection is zero-sized
                // (simple cursor, no selection) or there is no cursor/we don't know its pos
                final boolean wasEqual = mExpectedSelStart == mExpectedSelEnd;
                mExpectedSelStart = textLength;
                // We can't figure out the value of mLastSelectionEnd :(
                // But at least if it's smaller than mLastSelectionStart something is wrong,
                // and if they used to be equal we also don't want to make it look like there is a
                // selection.
                if (wasEqual || mExpectedSelStart > mExpectedSelEnd) {
                    mExpectedSelEnd = mExpectedSelStart;
                }
            } else {
                // better re-read the correct position instead of guessing from incomplete data
                reloadCursorPosition();
            }
        }
    }

    @Override
    public boolean performPrivateCommand(final String action, final Bundle data) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return false;
        }
        return mIC.performPrivateCommand(action, data);
    }

    public int getExpectedSelectionStart() {
        return mExpectedSelStart;
    }

    public int getExpectedSelectionEnd() {
        return mExpectedSelEnd;
    }

    /**
     * @return whether there is a selection currently active.
     */
    public boolean hasSelection() {
        return mExpectedSelEnd != mExpectedSelStart;
    }

    public boolean isCursorPositionKnown() {
        return INVALID_CURSOR_POSITION != mExpectedSelStart;
    }

    /**
     * Requests the editor to call back {@link InputMethodManager#updateCursorAnchorInfo}.
     * @param enableMonitor {@code true} to request the editor to call back the method whenever the
     * cursor/anchor position is changed.
     * @param requestImmediateCallback {@code true} to request the editor to call back the method
     * as soon as possible to notify the current cursor/anchor position to the input method.
     * @return {@code true} if the request is accepted. Returns {@code false} otherwise, which
     * includes "not implemented" or "rejected" or "temporarily unavailable" or whatever which
     * prevents the application from fulfilling the request. (TODO: Improve the API when it turns
     * out that we actually need more detailed error codes)
     */
    public boolean requestCursorUpdates(final boolean enableMonitor, final boolean requestImmediateCallback) {
        mIC = mParent.getCurrentInputConnection();
        if (!isConnected()) {
            return false;
        }
        final int cursorUpdateMode = (enableMonitor ? InputConnection.CURSOR_UPDATE_MONITOR : 0)
            | (requestImmediateCallback ? InputConnection.CURSOR_UPDATE_IMMEDIATE : 0);
        return mIC.requestCursorUpdates(cursorUpdateMode);
    }

    // doesn't work in many apps that support normal clipboard pasting, possibly just because they don't have mime types in editorInfo
    /** Fork, stage 119: returns whether the app took it. */
    public boolean commitContent(InputContentInfoCompat contentInfo, @NonNull EditorInfo editorInfo) {
        mIC = mParent.getCurrentInputConnection();
        return isConnected()
                && InputConnectionCompat.commitContent(mIC, editorInfo, contentInfo, InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null);
    }
}
