/*
 * Copyright (C) 2008 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.latin;

import helium314.keyboard.agent.AgentEditorController;
import dev.agentkeyboard.core.ApplyOutcome;
import android.view.inputmethod.CursorAnchorInfo;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.inputmethodservice.InputMethodService;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.Message;
import android.os.Process;
import android.util.PrintWriterPrinter;
import android.util.Printer;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewParent;
import android.view.Window;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.view.inputmethod.InputMethodSubtype;

import helium314.keyboard.accessibility.AccessibilityUtils;
import helium314.keyboard.compat.ConfigurationCompatKt;
import helium314.keyboard.compat.EditorInfoCompatUtils;
import helium314.keyboard.compat.ImeCompat;
import helium314.keyboard.event.HapticEvent;
import helium314.keyboard.keyboard.KeyboardActionListener;
import helium314.keyboard.keyboard.KeyboardActionListenerImpl;
import helium314.keyboard.keyboard.KeyboardMode;
import helium314.keyboard.keyboard.emoji.EmojiPalettesView;
import helium314.keyboard.keyboard.emoji.EmojiSearchActivity;
import helium314.keyboard.keyboard.emoji.EmojiSearchActivityKt;
import helium314.keyboard.keyboard.internal.KeyboardIconsSet;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.common.InsetsOutlineProvider;
import helium314.keyboard.dictionarypack.DictionaryPackConstants;
import helium314.keyboard.event.Event;
import helium314.keyboard.event.InputTransaction;
import helium314.keyboard.keyboard.Keyboard;
import helium314.keyboard.keyboard.KeyboardId;
import helium314.keyboard.keyboard.KeyboardLayoutSet;
import helium314.keyboard.keyboard.KeyboardSwitcher;
import helium314.keyboard.keyboard.MainKeyboardView;
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.common.Constants;
import helium314.keyboard.latin.common.CoordinateUtils;
import helium314.keyboard.latin.common.InputPointers;
import helium314.keyboard.latin.common.ViewOutlineProviderUtilsKt;
import helium314.keyboard.latin.define.DebugFlags;
import helium314.keyboard.latin.inputlogic.InputLogic;
import helium314.keyboard.latin.personalization.PersonalizationHelper;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.settings.SettingsSubtype;
import helium314.keyboard.latin.settings.SettingsValues;
import helium314.keyboard.latin.suggestions.SuggestionStripView;
import helium314.keyboard.latin.suggestions.SuggestionStripViewAccessor;
import helium314.keyboard.latin.touchinputconsumer.GestureConsumer;
import helium314.keyboard.latin.utils.ColorUtilKt;
import helium314.keyboard.latin.utils.FloatingKeyboardUtils;
import helium314.keyboard.latin.utils.FoldableUtils;
import helium314.keyboard.latin.utils.GestureDataGatheringKt;
import helium314.keyboard.latin.utils.GestureDataGatheringSettings;
import helium314.keyboard.latin.utils.InlineAutofillUtils;
import helium314.keyboard.latin.utils.InputMethodPickerKt;
import helium314.keyboard.latin.utils.JniUtils;
import helium314.keyboard.latin.utils.KtxKt;
import helium314.keyboard.latin.utils.LeakGuardHandlerWrapper;
import helium314.keyboard.latin.utils.Log;
import helium314.keyboard.latin.utils.BackgroundGatheringCache;
import helium314.keyboard.latin.utils.RecapitalizeMode;
import helium314.keyboard.latin.utils.StatsUtils;
import helium314.keyboard.latin.utils.StatsUtilsManager;
import helium314.keyboard.latin.utils.SubtypeLocaleUtils;
import helium314.keyboard.latin.utils.SubtypeSettings;
import helium314.keyboard.latin.utils.SubtypeState;
import helium314.keyboard.latin.utils.ToolbarMode;
import helium314.keyboard.settings.SettingsActivity2;
import kotlin.Unit;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;

/**
 * Input method implementation for Qwerty'ish keyboard.
 */
public class LatinIME extends InputMethodService implements
        SuggestionStripView.Listener, SuggestionStripViewAccessor,
        DictionaryFacilitator.DictionaryInitializationListener {
    @Override
    protected void attachBaseContext(final android.content.Context base) {
        super.attachBaseContext(helium314.keyboard.agent.AgentStorageContexts.keyboard(base));
    }

    /**
     * Fork, stage 126: the inflater of the storage context gives its views that context and not this service. Android's own back button
     * below the keyboard (gesture navigation) asks whether its context is an input method and did nothing.
     */
    @Override
    public Object getSystemService(final String name) {
        final Object service = super.getSystemService(name);
        if (!LAYOUT_INFLATER_SERVICE.equals(name) || !(service instanceof android.view.LayoutInflater)) return service;
        if (mServiceInflater == null) mServiceInflater = ((android.view.LayoutInflater) service).cloneInContext(this);
        return mServiceInflater;
    }
    private volatile android.view.LayoutInflater mServiceInflater;

    static final String TAG = LatinIME.class.getSimpleName();
    private static final boolean TRACE = false;

    private static final int EXTENDED_TOUCHABLE_REGION_HEIGHT = 100;
    private static final int PERIOD_FOR_AUDIO_AND_HAPTIC_FEEDBACK_IN_KEY_REPEAT = 2;
    private static final int PENDING_IMS_CALLBACK_DURATION_MILLIS = 800;
    static final long DELAY_WAIT_FOR_DICTIONARY_LOAD_MILLIS = TimeUnit.SECONDS.toMillis(2);
    static final long DELAY_DEALLOCATE_MEMORY_MILLIS = TimeUnit.SECONDS.toMillis(10);

    /**
     * The name of the scheme used by the Package Manager to warn of a new package installation,
     * replacement or removal.
     */
    private static final String SCHEME_PACKAGE = "package";

    final Settings mSettings;
    public final KeyboardActionListener mKeyboardActionListener;
    private int mOriginalNavBarColor = 0;
    private int mOriginalNavBarFlags = 0;

    // UIHandler is needed when creating InputLogic
    public final UIHandler mHandler = new UIHandler(this);
    private DictionaryFacilitator mDictionaryFacilitator = // non-final for active gesture data gathering, revert when data gathering phase is done (end of 2026 latest)
            DictionaryFacilitatorProvider.getDictionaryFacilitator(false);
    private final DictionaryFacilitator mOriginalDictionaryFacilitator = mDictionaryFacilitator;
    final InputLogic mInputLogic = new InputLogic(this, this, mDictionaryFacilitator);
    private final AgentEditorController mAgentEditorController = new AgentEditorController(this, mInputLogic);

    private kotlin.jvm.functions.Function0<Unit> mDetachSensitiveClips;
    public AgentEditorController getAgentEditorController() { return mAgentEditorController; }
    public void invalidateAgentEditor() { mAgentEditorController.invalidate(); }
    /** Stage 24: the text before the cursor the keyboard already holds, for typed commands. */
    public CharSequence getAgentTextBeforeCursor(final int length) {
        return mInputLogic.mConnection.getTextBeforeCursor(length, 0);
    }
    /** Fork, stage 136: [emoji] is about to be written after the text it was picked for. */
    public void onAgentEmojiPicked(final String emoji) {
        if (mAgentEditorController.isBlockingInput()) return; // it is not written then
        final SettingsValues settings = mSettings.getCurrent();
        helium314.keyboard.agent.EmojiMemory.picked(this, emoji, settings,
                () -> mInputLogic.writtenBeforeEmoji(mInputLogic.wordAsCommitted(settings)));
    }
    /** Fork, stage 136: the message the emoji page shows emojis for; null if it cannot be read. */
    @Nullable
    public CharSequence getAgentTextBeforeEmoji() { return mInputLogic.textBeforeEmoji(mSettings.getCurrent()); }
    /** Stage 64c (P3): read-only snapshot of the cached text before the cursor (no IPC). */
    @Nullable
    public String getAgentCachedTextBeforeCursor() {
        return mInputLogic.mConnection.getCachedTextBeforeCursor();
    }
    /** Stage 24: the cursor for a typed command, or -1 while text is selected or the position is unknown. */
    public int getAgentCommandCursor() {
        final RichInputConnection connection = mInputLogic.mConnection;
        if (connection.hasSelection()) return -1;
        return connection.getExpectedSelectionStart();
    }
    /** Stage 24: replaces a typed command after a tap on its chip; see InputLogic.replaceCommandText. */
    public ApplyOutcome replaceCommandText(final String expected, final String replacement, final int position) {
        if (mAgentEditorController.isBlockingInput() || position < 0) return ApplyOutcome.REJECTED;
        final ApplyOutcome outcome = mInputLogic.replaceCommandText(expected, replacement, position);
        // like an unclear replacement in the panel: block input until the editor reports its state (P3)
        if (outcome == ApplyOutcome.UNKNOWN) mAgentEditorController.onUnclearEdit();
        return outcome;
    }
    /** Stage 119: false only if the field itself shows that text did not arrive as a whole (dropped or cut by a filter). */
    public boolean agentFieldTook(final String text) {
        return !Boolean.FALSE.equals(mInputLogic.mConnection.fieldTook(text));
    }
    /** Stage 42 after review: false while replaceCommandText would refuse for now (blocked input, a gesture still being processed). */
    public boolean canReplaceAgentCommand() {
        return !mAgentEditorController.isBlockingInput() && !mInputLogic.hasPendingBatchInput();
    }
    /** Stage 42: moves the plain cursor back by count characters, e.g. to the cursor mark of a snippet just inserted. */
    public boolean moveAgentCursorBack(final int count) {
        final RichInputConnection connection = mInputLogic.mConnection;
        if (mAgentEditorController.isBlockingInput() || count <= 0 || connection.hasSelection()
                || mInputLogic.hasActiveComposition()) return false;
        final int target = connection.getExpectedSelectionStart() - count;
        return target >= 0 && connection.setSelection(target, target);
    }
    private boolean tryShowCommandChips() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.CHIPS_COMMAND); // fork, stage 84: numbers only
        final boolean canShow = hasSuggestionStripView() && onEvaluateInputViewShown();
        final View chips = helium314.keyboard.agent.KeyboardCommands.updateForStrip(this, canShow ? mSuggestionStripView : null);
        if (chips == null) return false;
        mSuggestionStripView.setExternalSuggestionView(chips, false);
        // the chips live in the suggestion area, which an expandable toolbar may cover; a toolbar that
        // is always shown (keys only) has no suggestion area to give back
        if (mSettings.getCurrent().mToolbarMode == ToolbarMode.EXPANDABLE)
            mSuggestionStripView.setToolbarVisibility(false);
        return true;
    }
    /** Stage 27: the alternatives (or "Nicht erkannt") of the symbol drawn last, while the cursor stays. */
    private boolean tryShowSymbolChips() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.CHIPS_SYMBOL); // fork, stage 84: numbers only
        if (!hasSuggestionStripView() || !onEvaluateInputViewShown()) return false;
        final View chips = helium314.keyboard.agent.SymbolDrawing.createChipsView(this, mSuggestionStripView);
        if (chips == null) return false;
        mSuggestionStripView.setExternalSuggestionView(chips, false);
        if (mSettings.getCurrent().mToolbarMode == ToolbarMode.EXPANDABLE)
            mSuggestionStripView.setToolbarVisibility(false);
        return true;
    }
    /** Stage 82: the selected range (start, end) the keyboard knows, or null without a selection or while the position is unknown. */
    @Nullable
    public int[] getAgentSelection() {
        final RichInputConnection connection = mInputLogic.mConnection;
        if (!connection.isCursorPositionKnown() || !connection.hasSelection()) return null;
        return new int[]{connection.getExpectedSelectionStart(), connection.getExpectedSelectionEnd()};
    }
    /** Stage 82: the editor session of the field (a new one for every field start), for chips bound to a field. */
    public long getAgentEditorGeneration() { return mAgentEditorController.getEditor().getGeneration(); }
    /**
     * Stage 82: copy, cut, paste and delete chips for the selected text, see SelectionChips. They never change
     * the toolbar (an open one stays open and hides them like any suggestion; the Flat style and "auto hide
     * toolbar" treat them like every external suggestion), and not with "auto show toolbar": that user chose
     * the toolbar for a selection.
     */
    private boolean tryShowSelectionChips() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.CHIPS_SELECTION); // fork, stage 84: numbers only
        if (!hasSuggestionStripView() || !onEvaluateInputViewShown() || mSettings.getCurrent().mAutoShowToolbar) return false;
        if (mKeyboardActionListener instanceof KeyboardActionListenerImpl impl && impl.isDeleteSlideActive()) return false;
        final View chips = helium314.keyboard.agent.SelectionChips.createChipsView(this, mSuggestionStripView);
        if (chips == null) return false;
        mSuggestionStripView.setExternalSuggestionView(chips, false, true); // selection: the fixed bar keeps a chosen toolbar while it lasts
        return true;
    }

    /** Fork, review N3: whether a Backspace now takes back that correction ({@link InputLogic#canTakeBackCorrection}). */
    public boolean canTakeBackCorrection(final boolean sentenceEdit, final String committed) {
        return mInputLogic.canTakeBackCorrection(sentenceEdit, committed);
    }

    /** Reversible one-tap undo chip shown right after an automatic or retroactive correction. */
    private boolean tryShowCorrectionUndoChip() {
        if (!hasSuggestionStripView() || !onEvaluateInputViewShown() || mInputLogic.hasActiveComposition()) return false;
        final View chip = helium314.keyboard.agent.CorrectionUndoChip.createChipView(this, mSuggestionStripView);
        if (chip == null) return false;
        mInputLogic.setSuggestedWords(SuggestedWords.getEmptyInstance());
        mSuggestionStripView.setExternalSuggestionView(chip, false);
        return true;
    }

    /** Reversible one-tap email domain chips shown when typing <name>@... */
    private boolean tryShowEmailDomainChips() {
        if (!hasSuggestionStripView() || !onEvaluateInputViewShown()) return false;
        final View chips = helium314.keyboard.agent.EmailDomainChips.createChipsView(this, mSuggestionStripView, mInputLogic.mConnection);
        if (chips == null) return false;
        mSuggestionStripView.setExternalSuggestionView(chips, false);
        return true;
    }
    public void onAgentTextSubmitted() {
        mGestureConsumer = GestureConsumer.NULL_GESTURE_CONSUMER;
        setGestureDataGatheringMode(getCurrentInputEditorInfo(), true);
        if (mKeyboardSwitcher.getKeyboard() != null)
            mKeyboardSwitcher.updateShiftState(getCurrentAutoCapsState(), getCurrentRecapitalizeState());
    }

    // TODO: Move these {@link View}s to {@link KeyboardSwitcher}.
    private View mInputView;
    private InsetsOutlineProvider mInsetsUpdater;
    private SuggestionStripView mSuggestionStripView;

    private RichInputMethodManager mRichImm;
    final KeyboardSwitcher mKeyboardSwitcher;
    private final SubtypeState mSubtypeState = new SubtypeState((InputMethodSubtype subtype) -> { switchToSubtype(subtype); return Unit.INSTANCE; });
    private final StatsUtilsManager mStatsUtilsManager;
    // Working variable for {@link #startShowingInputView()} and
    // {@link #onEvaluateInputViewShown()}.
    private boolean mIsExecutingStartShowingInputView;

    // Used for re-initialize keyboard layout after onConfigurationChange.
    @Nullable
    private Context mDisplayContext;

    // Object for reacting to adding/removing a dictionary pack.
    private final BroadcastReceiver mDictionaryPackInstallReceiver =
            new DictionaryPackInstallBroadcastReceiver(this);

    private final BroadcastReceiver mDictionaryDumpBroadcastReceiver =
            new DictionaryDumpBroadcastReceiver(this);

    FoldableUtils.FoldableObserver foldableObserver;

    private final BroadcastReceiver mEmojiSearchReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            onEmojiSearchDone(intent);
        }
    };

    final static class RestartAfterDeviceUnlockReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            final String action = intent.getAction();
            // Restart the keyboard if credential encrypted storage is unlocked. This reloads the
            // dictionary and other data from credential-encrypted storage (with the onCreate()
            // method).
            if (Intent.ACTION_USER_UNLOCKED.equals(action)) {
                final int myPid = Process.myPid();
                Log.i(TAG, "Killing my process: pid=" + myPid);
                Process.killProcess(myPid);
            } else {
                Log.e(TAG, "Unexpected intent " + intent);
            }
        }
    }
    final RestartAfterDeviceUnlockReceiver mRestartAfterDeviceUnlockReceiver = new RestartAfterDeviceUnlockReceiver();

    private AlertDialog mOptionsDialog;

    private final boolean mIsHardwareAcceleratedDrawingEnabled;

    private GestureConsumer mGestureConsumer = GestureConsumer.NULL_GESTURE_CONSUMER;

    private final ClipboardHistoryManager mClipboardHistoryManager = new ClipboardHistoryManager(this);

    public static final class UIHandler extends LeakGuardHandlerWrapper<LatinIME> {
        private static final int MSG_UPDATE_SHIFT_STATE = 0;
        private static final int MSG_PENDING_IMS_CALLBACK = 1;
        private static final int MSG_UPDATE_SUGGESTION_STRIP = 2;
        private static final int MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS = 3;
        private static final int MSG_RESUME_SUGGESTIONS = 4;
        private static final int MSG_REOPEN_DICTIONARIES = 5;
        private static final int MSG_UPDATE_TAIL_BATCH_INPUT_COMPLETED = 6;
        private static final int MSG_RESET_CACHES = 7;
        private static final int MSG_WAIT_FOR_DICTIONARY_LOAD = 8;
        private static final int MSG_DEALLOCATE_MEMORY = 9;
        private static final int MSG_SWITCH_LANGUAGE_AUTOMATICALLY = 10;
        // Update this when adding new messages
        private static final int MSG_LAST = MSG_SWITCH_LANGUAGE_AUTOMATICALLY;

        private static final int ARG1_NOT_GESTURE_INPUT = 0;
        private static final int ARG1_DISMISS_GESTURE_FLOATING_PREVIEW_TEXT = 1;
        private static final int ARG1_SHOW_GESTURE_FLOATING_PREVIEW_TEXT = 2;
        private static final int ARG2_UNUSED = 0;
        private static final int ARG1_TRUE = 1;

        private int mDelayInMillisecondsToUpdateSuggestions;
        private int mDelayInMillisecondsToUpdateShiftState;

        public UIHandler(@NonNull final LatinIME ownerInstance) {
            super(ownerInstance);
        }

        public void onCreate() {
            final LatinIME latinIme = getOwnerInstance();
            if (latinIme == null) {
                return;
            }
            final Resources res = latinIme.getResources();
            mDelayInMillisecondsToUpdateSuggestions = res.getInteger(
                    R.integer.config_delay_in_milliseconds_to_update_suggestions);
            mDelayInMillisecondsToUpdateShiftState = res.getInteger(
                    R.integer.config_delay_in_milliseconds_to_update_shift_state);
        }

        @Override
        public void handleMessage(@NonNull final Message msg) {
            final LatinIME latinIme = getOwnerInstance();
            if (latinIme == null) {
                return;
            }
            switch (msg.what) {
                case MSG_UPDATE_SUGGESTION_STRIP:
                    cancelUpdateSuggestionStrip();
                    latinIme.mInputLogic.performUpdateSuggestionStripSync(
                            latinIme.mSettings.getCurrent(), msg.arg1 /* inputStyle */);
                    break;
                case MSG_UPDATE_SHIFT_STATE:
                    latinIme.mKeyboardSwitcher.updateShiftState(latinIme.getCurrentAutoCapsState(),
                            latinIme.getCurrentRecapitalizeState());
                    break;
                case MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS:
                    if (msg.arg1 == ARG1_NOT_GESTURE_INPUT) {
                        final SuggestedWords suggestedWords = (SuggestedWords) msg.obj;
                        latinIme.setSuggestedWords(suggestedWords);
                    } else {
                        latinIme.showGesturePreviewAndSetSuggestions((SuggestedWords) msg.obj,
                                msg.arg1 == ARG1_DISMISS_GESTURE_FLOATING_PREVIEW_TEXT);
                    }
                    break;
                case MSG_RESUME_SUGGESTIONS:
                    latinIme.mInputLogic.restartSuggestionsOnWordTouchedByCursor(
                            latinIme.mSettings.getCurrent(),
                            latinIme.mKeyboardSwitcher.getCurrentKeyboardScript());
                    break;
                case MSG_REOPEN_DICTIONARIES:
                    // We need to re-evaluate the currently composing word in case the script has
                    // changed.
                    postWaitForDictionaryLoad();
                    latinIme.resetDictionaryFacilitatorIfNecessary();
                    break;
                case MSG_UPDATE_TAIL_BATCH_INPUT_COMPLETED:
                    final TailBatchResult tail = (TailBatchResult) msg.obj;
                    if (!latinIme.mInputLogic.acceptsTailBatchResult(tail.generation)) break;
                    final SuggestedWords suggestedWords = tail.words;
                    try {
                    latinIme.mInputLogic.onUpdateTailBatchInputCompleted(
                            latinIme.mSettings.getCurrent(),
                            suggestedWords, latinIme.mKeyboardSwitcher);
                    latinIme.onTailBatchInputResultShown(suggestedWords);
                    } finally {
                        latinIme.mInputLogic.completeTailBatchResult(tail.generation);
                    }
                    break;
                case MSG_RESET_CACHES:
                    final SettingsValues settingsValues = latinIme.mSettings.getCurrent();
                    if (latinIme.mInputLogic.retryResetCachesAndReturnSuccess(
                            msg.arg1 == ARG1_TRUE /* tryResumeSuggestions */,
                            msg.arg2 /* remainingTries */, this /* handler */)) {
                        latinIme.tellAgentEditorTheCursor(); // fork, stage 120
                        // If we were able to reset the caches, then we can reload the keyboard.
                        // Otherwise, we'll do it when we can.
                        latinIme.mKeyboardSwitcher.reloadMainKeyboard();
                    }
                    break;
                case MSG_WAIT_FOR_DICTIONARY_LOAD:
                    Log.i(TAG, "Timeout waiting for dictionary load");
                    break;
                case MSG_DEALLOCATE_MEMORY:
                    latinIme.deallocateMemory();
                    break;
                case MSG_SWITCH_LANGUAGE_AUTOMATICALLY:
                    latinIme.switchToSubtype((InputMethodSubtype) msg.obj);
                    break;
            }
        }

        public void postUpdateSuggestionStrip(final int inputStyle) {
            sendMessageDelayed(obtainMessage(MSG_UPDATE_SUGGESTION_STRIP, inputStyle,
                    0 /* ignored */), mDelayInMillisecondsToUpdateSuggestions);
        }

        public void postReopenDictionaries() {
            sendMessage(obtainMessage(MSG_REOPEN_DICTIONARIES));
        }

        public void postResumeSuggestions(final boolean shouldDelay) {
            final LatinIME latinIme = getOwnerInstance();
            if (latinIme == null) {
                return;
            }
            if (!latinIme.mSettings.getCurrent().needsToLookupSuggestions()) {
                return;
            }
            removeMessages(MSG_RESUME_SUGGESTIONS);
            final int message = MSG_RESUME_SUGGESTIONS;
            if (shouldDelay) {
                sendMessageDelayed(obtainMessage(message),
                        mDelayInMillisecondsToUpdateSuggestions);
            } else {
                sendMessage(obtainMessage(message));
            }
        }

        /** Fork, stage 114: like [postResumeSuggestions], after [delayMillis]. */
        public void postResumeSuggestionsIn(final long delayMillis) {
            removeMessages(MSG_RESUME_SUGGESTIONS);
            sendMessageDelayed(obtainMessage(MSG_RESUME_SUGGESTIONS), delayMillis);
        }

        public void postResetCaches(final boolean tryResumeSuggestions, final int remainingTries) {
            removeMessages(MSG_RESET_CACHES);
            sendMessage(obtainMessage(MSG_RESET_CACHES, tryResumeSuggestions ? 1 : 0,
                    remainingTries, null));
        }

        public void postWaitForDictionaryLoad() {
            sendMessageDelayed(obtainMessage(MSG_WAIT_FOR_DICTIONARY_LOAD),
                    DELAY_WAIT_FOR_DICTIONARY_LOAD_MILLIS);
        }

        public void cancelWaitForDictionaryLoad() {
            removeMessages(MSG_WAIT_FOR_DICTIONARY_LOAD);
        }

        public boolean hasPendingWaitForDictionaryLoad() {
            return hasMessages(MSG_WAIT_FOR_DICTIONARY_LOAD);
        }

        public void cancelUpdateSuggestionStrip() {
            removeMessages(MSG_UPDATE_SUGGESTION_STRIP);
        }

        public void cancelResumeSuggestions() {
            removeMessages(MSG_RESUME_SUGGESTIONS);
        }

        public boolean hasPendingUpdateSuggestions() {
            return hasMessages(MSG_UPDATE_SUGGESTION_STRIP);
        }

        public boolean hasPendingResumeSuggestions() {
            return hasMessages(MSG_RESUME_SUGGESTIONS);
        }

        public boolean hasPendingReopenDictionaries() {
            return hasMessages(MSG_REOPEN_DICTIONARIES);
        }

        public void postUpdateShiftState() {
            removeMessages(MSG_UPDATE_SHIFT_STATE);
            sendMessageDelayed(obtainMessage(MSG_UPDATE_SHIFT_STATE),
                    mDelayInMillisecondsToUpdateShiftState);
        }

        public void postDeallocateMemory() {
            sendMessageDelayed(obtainMessage(MSG_DEALLOCATE_MEMORY),
                    DELAY_DEALLOCATE_MEMORY_MILLIS);
        }

        public void cancelDeallocateMemory() {
            removeMessages(MSG_DEALLOCATE_MEMORY);
        }

        public boolean hasPendingDeallocateMemory() {
            return hasMessages(MSG_DEALLOCATE_MEMORY);
        }

        public void removeAllMessages() {
            for (int i = 0; i <= MSG_LAST; ++i) {
                removeMessages(i);
            }
        }

        public void showGesturePreviewAndSetSuggestions(final SuggestedWords suggestedWords,
                                                        final boolean dismissGestureFloatingPreviewText) {
            removeMessages(MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS);
            final int arg1 = dismissGestureFloatingPreviewText
                    ? ARG1_DISMISS_GESTURE_FLOATING_PREVIEW_TEXT
                    : ARG1_SHOW_GESTURE_FLOATING_PREVIEW_TEXT;
            obtainMessage(MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS, arg1,
                    ARG2_UNUSED, suggestedWords).sendToTarget();
        }

        public void setSuggestions(final SuggestedWords suggestedWords) {
            removeMessages(MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS);
            obtainMessage(MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS,
                    ARG1_NOT_GESTURE_INPUT, ARG2_UNUSED, suggestedWords).sendToTarget();
        }

        private static final class TailBatchResult {
            final SuggestedWords words;
            final long generation;
            TailBatchResult(SuggestedWords words, long generation) { this.words = words; this.generation = generation; }
        }

        public void cancelPendingBatchInput() {
            removeMessages(MSG_SHOW_GESTURE_PREVIEW_AND_SET_SUGGESTIONS);
            removeMessages(MSG_UPDATE_TAIL_BATCH_INPUT_COMPLETED);
        }

        public void showTailBatchInputResult(final SuggestedWords suggestedWords, final long generation) {
            obtainMessage(MSG_UPDATE_TAIL_BATCH_INPUT_COMPLETED, new TailBatchResult(suggestedWords, generation)).sendToTarget();
        }

        public void postSwitchLanguage(final InputMethodSubtype subtype) {
            obtainMessage(MSG_SWITCH_LANGUAGE_AUTOMATICALLY, subtype).sendToTarget();
        }

        // Working variables for the following methods.
        private boolean mIsOrientationChanging;
        private boolean mPendingSuccessiveImsCallback;
        private boolean mHasPendingStartInput;
        private boolean mHasPendingFinishInputView;
        private boolean mHasPendingFinishInput;
        private EditorInfo mAppliedEditorInfo;

        public void startOrientationChanging() {
            removeMessages(MSG_PENDING_IMS_CALLBACK);
            resetPendingImsCallback();
            mIsOrientationChanging = true;
            final LatinIME latinIme = getOwnerInstance();
            if (latinIme == null) {
                return;
            }
            if (latinIme.isInputViewShown()) {
                latinIme.mKeyboardSwitcher.saveKeyboardState();
            }
        }

        private void resetPendingImsCallback() {
            mHasPendingFinishInputView = false;
            mHasPendingFinishInput = false;
            mHasPendingStartInput = false;
        }

        private void executePendingImsCallback(final LatinIME latinIme, final EditorInfo editorInfo,
                                               boolean restarting) {
            if (mHasPendingFinishInputView) {
                latinIme.onFinishInputViewInternal(mHasPendingFinishInput);
            }
            if (mHasPendingFinishInput) {
                latinIme.onFinishInputInternal();
            }
            if (mHasPendingStartInput) {
                latinIme.onStartInputInternal(editorInfo, restarting);
            }
            resetPendingImsCallback();
        }

        public void onStartInput(final EditorInfo editorInfo, final boolean restarting) {
            if (hasMessages(MSG_PENDING_IMS_CALLBACK)) {
                // Typically this is the second onStartInput after orientation changed.
                mHasPendingStartInput = true;
            } else {
                if (mIsOrientationChanging && restarting) {
                    // This is the first onStartInput after orientation changed.
                    mIsOrientationChanging = false;
                    mPendingSuccessiveImsCallback = true;
                }
                final LatinIME latinIme = getOwnerInstance();
                if (latinIme != null) {
                    executePendingImsCallback(latinIme, editorInfo, restarting);
                    latinIme.onStartInputInternal(editorInfo, restarting);
                }
            }
        }

        public void onStartInputView(final EditorInfo editorInfo, final boolean restarting) {
            if (hasMessages(MSG_PENDING_IMS_CALLBACK)
                    && KeyboardId.Companion.equivalentEditorInfoForKeyboard(editorInfo, mAppliedEditorInfo)) {
                // Typically this is the second onStartInputView after orientation changed.
                resetPendingImsCallback();
            } else {
                if (mPendingSuccessiveImsCallback) {
                    // This is the first onStartInputView after orientation changed.
                    mPendingSuccessiveImsCallback = false;
                    resetPendingImsCallback();
                    sendMessageDelayed(obtainMessage(MSG_PENDING_IMS_CALLBACK),
                            PENDING_IMS_CALLBACK_DURATION_MILLIS);
                }
                final LatinIME latinIme = getOwnerInstance();
                if (latinIme != null) {
                    executePendingImsCallback(latinIme, editorInfo, restarting);
                    latinIme.onStartInputViewInternal(editorInfo, restarting);
                    mAppliedEditorInfo = editorInfo;
                }
                cancelDeallocateMemory();
            }
        }

        public void onFinishInputView(final boolean finishingInput) {
            if (hasMessages(MSG_PENDING_IMS_CALLBACK)) {
                // Typically this is the first onFinishInputView after orientation changed.
                mHasPendingFinishInputView = true;
            } else {
                final LatinIME latinIme = getOwnerInstance();
                if (latinIme != null) {
                    latinIme.onFinishInputViewInternal(finishingInput);
                    mAppliedEditorInfo = null;
                }
                if (!hasPendingDeallocateMemory()) {
                    postDeallocateMemory();
                }
            }
        }

        public void onFinishInput() {
            if (hasMessages(MSG_PENDING_IMS_CALLBACK)) {
                // Typically this is the first onFinishInput after orientation changed.
                mHasPendingFinishInput = true;
            } else {
                final LatinIME latinIme = getOwnerInstance();
                if (latinIme != null) {
                    executePendingImsCallback(latinIme, null, false);
                    latinIme.onFinishInputInternal();
                }
            }
        }
    }

    // Loading the native library eagerly to avoid unexpected UnsatisfiedLinkError at the initial
    // JNI call as much as possible.
    static {
        JniUtils.loadNativeLibrary();
    }

    public LatinIME() {
        super();
        mSettings = Settings.getInstance();
        mKeyboardSwitcher = KeyboardSwitcher.getInstance();
        mStatsUtilsManager = StatsUtilsManager.getInstance();
        mKeyboardActionListener = new KeyboardActionListenerImpl(this, mInputLogic);
        mIsHardwareAcceleratedDrawingEnabled = this.enableHardwareAcceleration();
        Log.i(TAG, "Hardware accelerated drawing: " + mIsHardwareAcceleratedDrawingEnabled);
    }

    @Override
    public void onCreate() {
        mSettings.startListener();
        KeyboardIconsSet.Companion.getInstance().loadIcons(this);
        mRichImm = RichInputMethodManager.getInstance();
        AudioAndHapticFeedbackManager.init(this);
        AccessibilityUtils.init(this);
        mStatsUtilsManager.onCreate(this, mDictionaryFacilitator);
        mDisplayContext = KtxKt.getDisplayContext(this);
        KeyboardSwitcher.init(this);
        super.onCreate();

        loadSettings();
        mClipboardHistoryManager.onCreate();
        // the history stores clips without their sensitive mark: remember which ones were (for @clip)
        mDetachSensitiveClips = helium314.keyboard.agent.commands.SensitiveClips.attach(this,
                this::getCurrentInputEditorInfo);
        mHandler.onCreate();
        if (FoldableUtils.INSTANCE.isFoldable())
            foldableObserver = new FoldableUtils.FoldableObserver(this);

        // Register to receive ringer mode change.
        final IntentFilter filter = new IntentFilter();
        filter.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        registerReceiver(mRingerModeChangeReceiver, filter);

        // Register to receive installation and removal of a dictionary pack.
        final IntentFilter packageFilter = new IntentFilter();
        packageFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
        packageFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packageFilter.addDataScheme(SCHEME_PACKAGE);
        registerReceiver(mDictionaryPackInstallReceiver, packageFilter);

        final IntentFilter newDictFilter = new IntentFilter();
        newDictFilter.addAction(DictionaryPackConstants.NEW_DICTIONARY_INTENT_ACTION);
        // RECEIVER_EXPORTED is necessary because apparently Android 15 (and others?) don't recognize if the sender and receiver are the same app, see https://github.com/HeliBorg/HeliBoard/pull/1756
        ContextCompat.registerReceiver(this, mDictionaryPackInstallReceiver, newDictFilter, ContextCompat.RECEIVER_EXPORTED);

        final IntentFilter dictDumpFilter = new IntentFilter();
        dictDumpFilter.addAction(DictionaryDumpBroadcastReceiver.DICTIONARY_DUMP_INTENT_ACTION);
        ContextCompat.registerReceiver(this, mDictionaryDumpBroadcastReceiver, dictDumpFilter, ContextCompat.RECEIVER_NOT_EXPORTED);

        final IntentFilter restartAfterUnlockFilter = new IntentFilter();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            restartAfterUnlockFilter.addAction(Intent.ACTION_USER_UNLOCKED);
        registerReceiver(mRestartAfterDeviceUnlockReceiver, restartAfterUnlockFilter);

        final IntentFilter emojiSearchFilter = new IntentFilter();
        emojiSearchFilter.addAction(EmojiSearchActivity.EMOJI_SEARCH_DONE_ACTION);
        ContextCompat.registerReceiver(this, mEmojiSearchReceiver, emojiSearchFilter, ContextCompat.RECEIVER_NOT_EXPORTED);

        StatsUtils.onCreate(mSettings.getCurrent(), mRichImm);
    }

    private void loadSettings() {
        final Locale locale = mRichImm.getCurrentSubtypeLocale();
        final EditorInfo editorInfo = getCurrentInputEditorInfo();
        final InputAttributes inputAttributes = new InputAttributes(
                editorInfo, isFullscreenMode(), getPackageName());
        mSettings.loadSettings(this, locale, inputAttributes);
        final SettingsValues currentSettingsValues = mSettings.getCurrent();
        AudioAndHapticFeedbackManager.getInstance().onSettingsChanged(currentSettingsValues);
        // This method is called on startup and language switch, before the new layout has
        // been displayed. Opening dictionaries never affects responsivity as dictionaries are
        // asynchronously loaded.
        if (!mHandler.hasPendingReopenDictionaries()) {
            resetDictionaryFacilitatorIfNecessary();
        }
        refreshPersonalizationDictionarySession(currentSettingsValues);
        mInputLogic.mSuggest.clearNextWordSuggestionsCache();
        mInputLogic.updateEmojiDictionary(locale);
        mStatsUtilsManager.onLoadSettings(this, currentSettingsValues);
    }

    private void refreshPersonalizationDictionarySession(
            final SettingsValues currentSettingsValues) {
        if (!currentSettingsValues.mUsePersonalizedDicts) {
            // Remove user history dictionaries.
            PersonalizationHelper.removeAllUserHistoryDictionaries(this);
            mDictionaryFacilitator.clearUserHistoryDictionary(this);
        }
    }

    // Note that this method is called from a non-UI thread.
    @Override
    public void onUpdateMainDictionaryAvailability(final boolean isMainDictionaryAvailable) {
        final MainKeyboardView mainKeyboardView = mKeyboardSwitcher.getMainKeyboardView();
        if (mainKeyboardView != null) {
            mainKeyboardView.setMainDictionaryAvailability(isMainDictionaryAvailable);
        }
        if (mHandler.hasPendingWaitForDictionaryLoad()) {
            mHandler.cancelWaitForDictionaryLoad();
            mHandler.postResumeSuggestions(false /* shouldDelay */);
        }
    }

    void resetDictionaryFacilitatorIfNecessary() {
        final Locale subtypeSwitcherLocale = mRichImm.getCurrentSubtypeLocale();
        final Locale subtypeLocale;
        if (subtypeSwitcherLocale == null) {
            // This happens in very rare corner cases - for example, immediately after a switch
            // to LatinIME has been requested, about a frame later another switch happens. In this
            // case, we are about to go down but we still don't know it, however the system tells
            // us there is no current subtype.
            Log.e(TAG, "System is reporting no current subtype.");
            subtypeLocale = ConfigurationCompatKt.locale(getResources().getConfiguration());
        } else {
            subtypeLocale = subtypeSwitcherLocale;
        }
        final ArrayList<Locale> locales = new ArrayList<>();
        locales.add(subtypeLocale);
        locales.addAll(mSettings.getCurrent().mSecondaryLocales);
        if (mDictionaryFacilitator.usesSameSettings(
                locales,
                mSettings.getCurrent().mUseContactsDictionary,
                mSettings.getCurrent().mUseAppsDictionary,
                mSettings.getCurrent().mUsePersonalizedDicts
        )) {
            return;
        }
        resetDictionaryFacilitator(subtypeLocale);
    }

    /**
     * Reset the facilitator by loading dictionaries for the given locale and
     * the current settings values.
     *
     * @param locale the locale
     */
    // TODO: make sure the current settings always have the right locales, and read from them.
    private void resetDictionaryFacilitator(@NonNull final Locale locale) {
        final SettingsValues settingsValues = mSettings.getCurrent();
        // fork, stage 113: the spelling lexicons of the enabled languages, before the first word needs them
        final java.util.Set<String> languages = new java.util.HashSet<>();
        languages.add(locale.getLanguage());
        for (final Locale enabled : helium314.keyboard.agent.ForeignWords.getEnabledLocales().invoke()) languages.add(enabled.getLanguage());
        helium314.keyboard.agent.SpellingGuard.preload(this, languages);
        try {
            mDictionaryFacilitator.resetDictionaries(this, locale,
                settingsValues.mUseContactsDictionary, settingsValues.mUseAppsDictionary,
                settingsValues.mUsePersonalizedDicts, false, "", this);
        } catch (Throwable e) {
            // this should not happen, but in case it does we at least want to show a keyboard
            Log.e(TAG, "Could not reset dictionary facilitator, please fix ASAP", e);
        }
        mInputLogic.mSuggest.setAutoCorrectionThreshold(settingsValues.mAutoCorrectionThreshold);
    }

    /**
     * Reset suggest by loading the main dictionary of the current locale.
     */
    /* package private */ void resetSuggestMainDict() {
        final SettingsValues settingsValues = mSettings.getCurrent();
        mDictionaryFacilitator.resetDictionaries(this, mDictionaryFacilitator.getMainLocale(),
                settingsValues.mUseContactsDictionary, settingsValues.mUseAppsDictionary,
                settingsValues.mUsePersonalizedDicts, true, "", this);
        mKeyboardSwitcher.setThemeNeedsReload(); // necessary for emoji search
        EmojiPalettesView.closeDictionaryFacilitator();
        EmojiSearchActivity.Companion.closeDictionaryFacilitator();
        helium314.keyboard.agent.ForeignWords.closeDictionaries(); // fork, second review of stage 51: a dictionary was added or removed
    }

    // used for debug
    public String getLocaleAndConfidenceInfo() {
        return mDictionaryFacilitator.localesAndConfidences();
    }

    @Override
    public void onDestroy() {
        mAgentEditorController.destroy();
        mClipboardHistoryManager.onDestroy();
        if (mDetachSensitiveClips != null) mDetachSensitiveClips.invoke();
        mDictionaryFacilitator.closeDictionaries();
        mSettings.onDestroy();
        if (foldableObserver != null)
            foldableObserver.unregister(this);
        unregisterReceiver(mRingerModeChangeReceiver);
        unregisterReceiver(mDictionaryPackInstallReceiver);
        unregisterReceiver(mDictionaryDumpBroadcastReceiver);
        unregisterReceiver(mRestartAfterDeviceUnlockReceiver);
        unregisterReceiver(mEmojiSearchReceiver);
        mStatsUtilsManager.onDestroy(this /* context */);
        super.onDestroy();
        mHandler.removeCallbacksAndMessages(null);
        deallocateMemory();
    }

    private boolean isImeSuppressedByHardwareKeyboard() {
        return !onEvaluateInputViewShown() && mKeyboardSwitcher.isImeSuppressedByHardwareKeyboard(
                mSettings.getCurrent(), mKeyboardSwitcher.getKeyboardSwitchState());
    }

    @Override
    public void onConfigurationChanged(final Configuration conf) {
        SettingsValues settingsValues = mSettings.getCurrent();
        Log.i(TAG, "onConfigurationChanged");
        SubtypeSettings.INSTANCE.reloadSystemLocales(this);
        if (settingsValues.mDisplayOrientation != conf.orientation) {
            mHandler.startOrientationChanging();
            mInputLogic.onOrientationChange(mSettings.getCurrent());
        }
        if (settingsValues.mHasHardwareKeyboard != Settings.readHasHardwareKeyboard(conf)) {
            // If the state of having a hardware keyboard changed, then we want to reload the
            // settings to adjust for that.
            // TODO: we should probably do this unconditionally here, rather than only when we
            // have a change in hardware keyboard configuration.
            loadSettings();
            if (isImeSuppressedByHardwareKeyboard()) {
                // We call cleanupInternalStateForFinishInput() because it's the right thing to do;
                // however, it seems at the moment the framework is passing us a seemingly valid
                // but actually non-functional InputConnection object. So if this bug ever gets
                // fixed we'll be able to remove the composition, but until it is this code is
                // actually not doing much.
                cleanupInternalStateForFinishInput();
            }
        }
        // KeyboardSwitcher will check by itself if theme update is necessary
        mKeyboardSwitcher.updateKeyboardTheme(KtxKt.getDisplayContext(this));
        super.onConfigurationChanged(conf);
    }

    @Override
    public void onInitializeInterface() {
        mDisplayContext = KtxKt.getDisplayContext(this);
        Log.d(TAG, "onInitializeInterface");
        mKeyboardSwitcher.updateKeyboardTheme(mDisplayContext);
    }

    @Override
    public View onCreateInputView() {
        StatsUtils.onCreateInputView();
        return mKeyboardSwitcher.onCreateInputView(KtxKt.getDisplayContext(this), mIsHardwareAcceleratedDrawingEnabled);
    }

    @Override
    public void setInputView(final View view) {
        mAgentEditorController.invalidate();
        super.setInputView(view);
        mInputView = view;
        mInsetsUpdater = ViewOutlineProviderUtilsKt.setInsetsOutlineProvider(view);
        KtxKt.updateSoftInputWindowLayoutParameters(this, mInputView);
        updateSuggestionStripView(view);
        mAgentEditorController.attach(view);
    }

    @Override
    public void onUpdateCursorAnchorInfo(final CursorAnchorInfo info) {
        super.onUpdateCursorAnchorInfo(info);
        if (info != null) mAgentEditorController.cursorPositionUpdated(info.getSelectionStart(), info.getSelectionEnd());
    }

    public void updateSuggestionStripView(View view) {
        mSuggestionStripView = mSettings.getCurrent().mToolbarMode == ToolbarMode.HIDDEN || isEmojiSearch()?
                        null : view.findViewById(R.id.suggestion_strip_view);
        if (hasSuggestionStripView()) {
            mSuggestionStripView.setRtl(mRichImm.getCurrentSubtype().isRtlSubtype());
            mSuggestionStripView.setListener(this, view);
        }
    }

    @Override
    public void setCandidatesView(final View view) {
        // To ensure that CandidatesView will never be set.
    }

    @Override
    public void onStartInput(final EditorInfo editorInfo, final boolean restarting) {
        mAgentEditorController.startEditor(editorInfo, restarting);
        if (!restarting) mInputLogic.onFreshEditorSession();
        mHandler.onStartInput(editorInfo, restarting);
    }

    /**
     * Fork, stage 120: when the keyboard was closed with back and opens again in the same field, Android repeats the cursor of the first
     * focus and the app reports nothing. The engine reads the real one from the text; without this the text actions kept the old one and
     * refused everything they were to insert (dictation, clips, calculator, character pictures) until the next key.
     */
    private void tellAgentEditorTheCursor() {
        final RichInputConnection connection = mInputLogic.mConnection;
        if (connection.getExpectedSelectionStart() < 0 || connection.getExpectedSelectionEnd() < 0) return;
        mAgentEditorController.cursorKnown(connection.getExpectedSelectionStart(), connection.getExpectedSelectionEnd());
    }

    @Override
    public void onStartInputView(final EditorInfo editorInfo, final boolean restarting) {
        mAgentEditorController.startEditor(editorInfo, restarting);
        mHandler.onStartInputView(editorInfo, restarting);
        mStatsUtilsManager.onStartInputView();
    }

    @Override
    public void onFinishInputView(final boolean finishingInput) {
        mAgentEditorController.finishEditor();
        // fork (review of stage 45, B7): the decrypted "Meine Daten" live only while the keyboard is shown
        // (screen off and lock hide it first)
        helium314.keyboard.agent.MyDataCache.INSTANCE.drop();
        StatsUtils.onFinishInputView();
        mHandler.onFinishInputView(finishingInput);
        mStatsUtilsManager.onFinishInputView();
        mGestureConsumer = GestureConsumer.NULL_GESTURE_CONSUMER;
        BackgroundGatheringCache.saveOrClear(this);
    }

    @Override
    public void onFinishInput() {
        mAgentEditorController.finishEditor();
        mHandler.onFinishInput();
        BackgroundGatheringCache.saveOrClear(this);
    }

    @Override
    public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype) {
        // Note that the calling sequence of onCreate() and onCurrentInputMethodSubtypeChanged()
        // is not guaranteed. It may even be called at the same time on a different thread.
        if (subtype.hashCode() == 0x7000000f) {
            // For some reason sometimes the system wants to set the dummy subtype, which messes with the currently enabled subtype.
            // Now that the dummy subtype has a fixed id, we can easily avoid enabling it.
            return;
        }
        InputMethodSubtype oldSubtype = mRichImm.getCurrentSubtype().getRawSubtype();
        if (subtype.equals(oldSubtype)) {
            // onStartInput may be called more than once, resulting in duplicate subtype switches
            return;
        }

        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "switching to subtype " + SettingsSubtype.Companion.toSettingsSubtype(subtype));
        helium314.keyboard.agent.SubtypeSwitchLog.onSwitched(subtype); // stage 30: why, for the diagnose page
        mSubtypeState.onSubtypeChanged(oldSubtype, subtype);
        StatsUtils.onSubtypeChanged(oldSubtype, subtype);
        mRichImm.onSubtypeChanged(subtype);
        mInputLogic.onSubtypeChanged(SubtypeLocaleUtils.getCombiningRulesExtraValue(subtype),
                mSettings.getCurrent());
        loadKeyboard();
        if (hasSuggestionStripView()) {
            mSuggestionStripView.setRtl(mRichImm.getCurrentSubtype().isRtlSubtype());
        }
        mSettings.saveSubtypeForApp(mRichImm.getCurrentSubtype(), getCurrentInputEditorInfo().packageName);
        // fork, review of stage 52 (P219): with "language per app" off, a switch in a field of an app with a command language survives the app restarting that field
        helium314.keyboard.agent.commands.CommandAppSettings.onSwitchedInField(this, getCurrentInputEditorInfo(), subtype);
    }

    /** alias to onCurrentInputMethodSubtypeChanged with a better name, as it's also used for internal switching */
    public void switchToSubtype(final InputMethodSubtype subtype) {
        helium314.keyboard.agent.SubtypeSwitchLog.internalSwitch(subtype); // stage 30: not the system
        onCurrentInputMethodSubtypeChanged(subtype);
    }

    /**
     * fork, stage 24g fix: the switch of a language command chip. The same switch as the language
     * key, but the choice is kept when the app restarts this field (P66).
     */
    public void switchToSubtypeByCommand(final InputMethodSubtype subtype) {
        helium314.keyboard.agent.SubtypeSwitchLog.expectCommand(subtype); // stage 30
        switchToSubtype(subtype);
        if (subtype.equals(mRichImm.getCurrentSubtype().getRawSubtype()))
            helium314.keyboard.agent.commands.SubtypeChoice.remember(getCurrentInputEditorInfo(), subtype);
    }

    private void onStartInputInternal(EditorInfo editorInfo, boolean restarting) {
        super.onStartInput(editorInfo, restarting);
        openInlineAutofillGeneration(); // fork, stage 79: re-opens after a finish; a restart leaves the response in flight alone

        // fork, stage 24g fix (P66): a language command's choice survives the app restarting the same field
        if (helium314.keyboard.agent.commands.SubtypeChoice.holds(editorInfo, mRichImm.getCurrentSubtype().getRawSubtype(), () -> mSubtypeState.getSubtypeForLocales(
                mRichImm, EditorInfoCompatUtils.getHintLocales(editorInfo), helium314.keyboard.agent.commands.CommandAppSettings.subtypeForApp(this, mSettings, editorInfo.packageName), true))) // stage 30 fix: peek, for the diagnose page
            return;
        RichInputMethodSubtype subtypeForApp = editorInfo == null
            ? null :
            // fork, stage 52: a language a command set for the app applies also with "language per app" off
            helium314.keyboard.agent.commands.CommandAppSettings.subtypeForApp(this, mSettings, editorInfo.packageName);
        List<Locale> hintLocales = EditorInfoCompatUtils.getHintLocales(editorInfo);
        InputMethodSubtype subtypeForLocales = mSubtypeState.getSubtypeForLocales(mRichImm, hintLocales, subtypeForApp);
        if (DebugFlags.DEBUG_ENABLED)
            Log.d(TAG, "onStartInputInternal: hint locales " + hintLocales + ", found matching subtype: " + (subtypeForLocales != null));
        if (subtypeForLocales != null) {
            // found a better subtype using hint locales and saved-per-app subtype, that we should switch to.
            helium314.keyboard.agent.SubtypeSwitchLog.expectFromStart(subtypeForLocales, subtypeForApp, hintLocales); // stage 30
            mHandler.postSwitchLanguage(subtypeForLocales);
        }
    }

    /** Fork, stage 93a: the field of the app is back after the emoji search: insert what was picked (at most 5 s later). */
    private void deliverPendingEmojiSearchDone() {
        final Intent pending = mPendingEmojiSearchDone;
        if (pending == null || isEmojiSearch()) return;
        mPendingEmojiSearchDone = null;
        if (android.os.SystemClock.uptimeMillis() - mPendingEmojiSearchDoneAt > 5000) return;
        onEmojiSearchDone(pending);
    }

    void onStartInputViewInternal(final EditorInfo editorInfo, final boolean restarting) {
        mKeyboardActionListener.onCursorTrackEnd(-1); // fork, stage 87: no trackpad owner or drag carries over to another field
        if (mPendingEmojiSearchDone != null) mHandler.post(this::deliverPendingEmojiSearchDone); // fork, stage 93a: after the field is set up
        // fork, stage 22: personal hit boxes, and the calibration field of our own settings
        helium314.keyboard.agent.TouchModel.load(this, mSettings.getCurrent(), editorInfo, restarting); // stage 50: field and app for the dynamic zones
        helium314.keyboard.agent.KeyboardCommands.load(this);
        helium314.keyboard.agent.SymbolDrawing.reset(); // stage 27: no drawing carries over to another editor
        helium314.keyboard.agent.TouchCalibration.setActive(editorInfo != null
                && getPackageName().equals(editorInfo.packageName)
                && helium314.keyboard.agent.AgentPreferences.TOUCH_CALIBRATION_FIELD.equals(editorInfo.privateImeOptions));
        super.onStartInputView(editorInfo, restarting);

        setGestureDataGatheringMode(editorInfo, restarting);

        mDictionaryFacilitator.onStartInput();
        // Switch to the null consumer to handle cases leading to early exit below, for which we
        // also wouldn't be consuming gesture data.
        mGestureConsumer = GestureConsumer.NULL_GESTURE_CONSUMER;
        mRichImm.refreshSubtypeCaches();
        final KeyboardSwitcher switcher = mKeyboardSwitcher;

        // If we are starting input in a different text field from before, we'll have to reload
        // settings, so currentSettingsValues can't be final.
        SettingsValues currentSettingsValues = mSettings.getCurrent();
        boolean inputTypeChanged = !currentSettingsValues.isSameInputType(editorInfo);
        boolean isDifferentTextField = !restarting || inputTypeChanged;

        // we want to reload the settings before calling updateKeyboardTheme, because updateKeyboardTheme reads SettingsValues.mToolbarMode
        if (isDifferentTextField || !currentSettingsValues.hasSameOrientation(getResources().getConfiguration())) {
            loadSettings();
            if (hasSuggestionStripView())
                mSuggestionStripView.updateVoiceKey();
        }
        // stage 85: a new field must not start under an open tool grid or edit mode (hideWindow is not always called in between)
        if (isDifferentTextField && hasSuggestionStripView())
            mSuggestionStripView.onFieldStarted();

        switcher.updateKeyboardTheme(mDisplayContext);
        MainKeyboardView mainKeyboardView = switcher.getMainKeyboardView();
        currentSettingsValues = mSettings.getCurrent(); // settingsValues may have been reloaded
        // fork, stage 89: numbers only; nothing for a password field, incognito (settings of this field, just loaded) or a locked device
        helium314.keyboard.agent.BarCalmCounters.INSTANCE.onFieldStart(restarting,
                currentSettingsValues.mInputAttributes.mIsPasswordField || currentSettingsValues.mIncognitoModeEnabled
                        || helium314.keyboard.agent.LockState.INSTANCE.isLocked(this));

        if (editorInfo == null) {
            Log.e(TAG, "Null EditorInfo in onStartInputView()");
            if (DebugFlags.DEBUG_ENABLED) {
                throw new NullPointerException("Null EditorInfo in onStartInputView()");
            }
            return;
        }
        Log.i(TAG, (restarting ? "Res" : "S") +"tarting input. Cursor position = " + editorInfo.initialSelStart + "," + editorInfo.initialSelEnd);
        if (DebugFlags.DEBUG_ENABLED) {
            EditorInfoCompatUtils.INSTANCE.debugLog(editorInfo, TAG);
        }
        helium314.keyboard.agent.LastField.capture(this, editorInfo, currentSettingsValues, mDictionaryFacilitator); // stage 55: the field as the engine sees it, for the diagnose page (never throws)

        // In landscape mode, this method gets called without the input view being created.
        if (mainKeyboardView == null) {
            return;
        }

        // Update to a gesture consumer with the current editor and IME state.
        mGestureConsumer = GestureConsumer.newInstance(editorInfo,
                mInputLogic.getPrivateCommandPerformer(),
                mRichImm.getCurrentSubtypeLocale(),
                switcher.getKeyboard());

        // Forward this event to the accessibility utilities, if enabled.
        final AccessibilityUtils accessUtils = AccessibilityUtils.Companion.getInstance();
        if (accessUtils.isTouchExplorationEnabled()) {
            accessUtils.onStartInputViewInternal(mainKeyboardView, editorInfo, restarting);
        }

        StatsUtils.onStartInputView(editorInfo.inputType,
                Settings.getValues().mDisplayOrientation,
                !isDifferentTextField);

        // The EditorInfo might have a flag that affects fullscreen mode.
        // Note: This call should be done by InputMethodService?
        updateFullscreenMode();

        // ALERT: settings have not been reloaded and there is a chance they may be stale.
        // In the practice, if it is, we should have gotten onConfigurationChanged so it should
        // be fine, but this is horribly confusing and must be fixed AS SOON AS POSSIBLE.

        // In some cases the input connection has not been reset yet and we can't access it. In
        // this case we will need to call loadKeyboard() later, when it's accessible, so that we
        // can go into the correct mode, so we need to do some housekeeping here.
        final boolean needToCallLoadKeyboardLater;
        boolean keepStrip = false; // fork, stage 114: the same field, not readable for a moment: its words stay until it is
        final Suggest suggest = mInputLogic.mSuggest;
        if (!isImeSuppressedByHardwareKeyboard()) {
            // The app calling setText() has the effect of clearing the composing
            // span, so we should reset our state unconditionally, even if restarting is true.
            // We also tell the input logic about the combining rules for the current subtype, so
            // it can adjust its combiners if needed.
            final SuggestedWords shownWords = mInputLogic.mSuggestedWords; // fork, stage 114
            mInputLogic.startInput(mRichImm.getCombiningRulesExtraValueOfCurrentSubtype(), currentSettingsValues);
            mInputLogic.selectionReported(editorInfo.initialSelStart, editorInfo.initialSelEnd); // fork, stage 114

            resetDictionaryFacilitatorIfNecessary();

            // TODO[IL]: Can the following be moved to InputLogic#startInput?
            if (!mInputLogic.mConnection.resetCachesUponCursorMoveAndReturnSuccess(
                    editorInfo.initialSelStart, editorInfo.initialSelEnd,
                    false /* shouldFinishComposition */)) {
                // Sometimes, while rotating, for some reason the framework tells the app we are not
                // connected to it and that means we can't refresh the cache. In this case, schedule
                // a refresh later.
                // We try resetting the caches up to 5 times before giving up.
                // fork, stage 114: also in the same field started again, else the word at the cursor never comes back to the strip
                mHandler.postResetCaches(true /* tryResumeSuggestions */, 5 /* remainingTries */);
                keepStrip = restarting && !isDifferentTextField;
                if (keepStrip) mInputLogic.setSuggestedWords(shownWords);
                // mLastSelection{Start,End} are reset later in this method, no need to do it here
                needToCallLoadKeyboardLater = true;
            } else {
                // When rotating, and when input is starting again in a field from where the focus
                // didn't move (the keyboard having been closed with the back key),
                // initialSelStart and initialSelEnd sometimes are lying. Make a best effort to
                // work around this bug.
                mInputLogic.mConnection.tryFixIncorrectCursorPosition();
                if (mInputLogic.mConnection.isCursorTouchingWord(currentSettingsValues.mSpacingAndPunctuations, true)) {
                    mHandler.postResumeSuggestions(true /* shouldDelay */);
                }
                needToCallLoadKeyboardLater = false;
            }
            tellAgentEditorTheCursor(); // fork, stage 120
        } else {
            // If we have a hardware keyboard we don't need to call loadKeyboard later anyway.
            needToCallLoadKeyboardLater = false;
        }

        if (isDifferentTextField) {
            mainKeyboardView.closing();
            suggest.setAutoCorrectionThreshold(currentSettingsValues.mAutoCorrectionThreshold);
            switcher.reloadMainKeyboard();
            if (needToCallLoadKeyboardLater) {
                // If we need to call loadKeyboard again later, we need to save its state now. The
                // later call will be done in #retryResetCaches.
                switcher.saveKeyboardState();
            }
        } else if (restarting) {
            // TODO: Come up with a more comprehensive way to reset the keyboard layout when
            // a keyboard layout set doesn't get reloaded in this method.
            switcher.resetKeyboardStateToAlphabet();
            // In apps like Talk, we come here when the text is sent and the field gets emptied and
            // we need to re-evaluate the shift state, but not the whole layout which would be
            // disruptive.
            // Space state must be updated before calling updateShiftState
            switcher.updateShiftState(getCurrentAutoCapsState(), getCurrentRecapitalizeState());
        }
        // Set neutral suggestions and show the toolbar if the "Auto show toolbar" setting is enabled.
        if (!mHandler.hasPendingResumeSuggestions() && !keepStrip) {
            mHandler.cancelUpdateSuggestionStrip();
            setNeutralSuggestionStrip();
            // stage 70 (Z6): chips that setNeutralSuggestionStrip has just shown stay; a second call must not replace them
            if (hasSuggestionStripView() && currentSettingsValues.mAutoShowToolbar
                    && !mSuggestionStripView.isExternalSuggestionVisible() && !tryShowClipboardSuggestion()) {
                mSuggestionStripView.setToolbarVisibility(true);
            }
        }

        mainKeyboardView.setMainDictionaryAvailability(mDictionaryFacilitator.hasAtLeastOneInitializedMainDictionary());
        mainKeyboardView.setKeyPreviewPopupEnabled(currentSettingsValues.mKeyPreviewPopupOn);
        mainKeyboardView.setSlidingKeyInputPreviewEnabled(currentSettingsValues.mSlidingKeyInputPreviewEnabled);
        // stage 27: drawn symbols use the gesture detection and always show their trail, but never
        // the floating word preview (gesture typing is off then, see SettingsValues)
        mainKeyboardView.setGestureHandlingEnabledByUser(
                currentSettingsValues.mGestureInputEnabled || currentSettingsValues.mSymbolDrawing,
                currentSettingsValues.mGestureTrailEnabled || currentSettingsValues.mSymbolDrawing,
                currentSettingsValues.mGestureFloatingPreviewTextEnabled && !currentSettingsValues.mSymbolDrawing);

        if (TRACE) Debug.startMethodTracing("/data/trace/latinime");
    }

    @Override
    public void onWindowShown() {
        super.onWindowShown();
        if (isInputViewShown()) {
            if (mInputView != null && Settings.getValues().mIsFloatingKeyboard)
                FloatingKeyboardUtils.setFloating(mInputView);
            setNavigationBarColor();
            workaroundForHuaweiStatusBarIssue();
            // fork (stage 115c): in the Block look the plate opens its joints row by row; input does not wait for it
            final MainKeyboardView mainKeyboardView = mKeyboardSwitcher.getMainKeyboardView();
            if (mainKeyboardView != null && mainKeyboardView.getBlockPainter() != null) mainKeyboardView.getBlockPainter().rise();
        }
    }

    @Override
    public void onWindowHidden() {
        mAgentEditorController.finishEditor();
        super.onWindowHidden();
        Log.i(TAG, "onWindowHidden");
        final MainKeyboardView mainKeyboardView = mKeyboardSwitcher.getMainKeyboardView();
        if (mainKeyboardView != null) {
            mainKeyboardView.closing();
        }
        clearNavigationBarColor();
    }

    void onFinishInputInternal() {
        super.onFinishInput();
        Log.i(TAG, "onFinishInput");
        mInlineAutofillGeneration.close(); // fork, stage 79: an inline response arriving now belongs to nothing
        helium314.keyboard.agent.InlineAutofillCounters.shared.setGenerationOpen(false); // stage 79b
        helium314.keyboard.agent.SymbolDrawing.reset(); // stage 27: a waiting drawing never reaches a finished editor
        helium314.keyboard.agent.ClipVault.fieldFinished(mInputLogic.mFieldCorrections); // fork, stage 65: no active field, the last field's text does not stay in memory

        mDictionaryFacilitator.onFinishInput();
        final MainKeyboardView mainKeyboardView = mKeyboardSwitcher.getMainKeyboardView();
        if (mainKeyboardView != null) {
            mainKeyboardView.closing();
        }
    }

    void onFinishInputViewInternal(final boolean finishingInput) {
        super.onFinishInputView(finishingInput);
        Log.i(TAG, "onFinishInputView");
        mKeyboardActionListener.onCursorTrackEnd(-1); // fork, stage 87: nor a hidden keyboard
        helium314.keyboard.agent.SymbolDrawing.reset(); // stage 27: nor a hidden keyboard (back key, screen off)
        helium314.keyboard.agent.ClipVault.fieldFinished(mInputLogic.mFieldCorrections); // fork, stage 65
        cleanupInternalStateForFinishInput();
    }

    private void cleanupInternalStateForFinishInput() {
        // Remove pending messages related to update suggestions
        mHandler.cancelUpdateSuggestionStrip();
        // Should do the following in onFinishInputInternal but until JB MR2 it's not called :(
        mInputLogic.finishInput();
        mKeyboardActionListener.resetMetaState();
    }

    protected void deallocateMemory() {
        mKeyboardSwitcher.deallocateMemory();
    }

    @Override
    public void onUpdateSelection(final int oldSelStart, final int oldSelEnd,
                                  final int newSelStart, final int newSelEnd,
                                  final int composingSpanStart, final int composingSpanEnd) {
        mAgentEditorController.selectionChanged(newSelStart, newSelEnd, composingSpanStart, composingSpanEnd);
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                composingSpanStart, composingSpanEnd);
        if (DebugFlags.DEBUG_ENABLED) {
            Log.i(TAG, "onUpdateSelection: oss=" + oldSelStart + ", ose=" + oldSelEnd
                    + ", nss=" + newSelStart + ", nse=" + newSelEnd
                    + ", cs=" + composingSpanStart + ", ce=" + composingSpanEnd);
        }

        // This call happens whether our view is displayed or not, but if it's not then we should
        // not attempt recorrection. This is true even with a hardware keyboard connected: if the
        // view is not displayed we have no means of showing suggestions anyway, and if it is then
        // we want to show suggestions anyway.
        final SettingsValues settingsValues = mSettings.getCurrent();
        final boolean selectionHandled = isInputViewShown()
                && mInputLogic.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd,
                composingSpanStart, composingSpanEnd, settingsValues);
        // review N3: with the keyboard hidden InputLogic sees no move; any change of the field then ends the undo chip
        if (!isInputViewShown()) helium314.keyboard.agent.CorrectionUndoChip.clear();
        // stage 82: chips of a selection that is gone (InputLogic can return before it rebuilds the strip)
        if (isInputViewShown()) helium314.keyboard.agent.SelectionChips.afterSelectionUpdate(this);
        if (isInputViewShown()) helium314.keyboard.agent.KeyboardCommands.afterSelectionUpdate(this); // stage 120
        if (selectionHandled) {
            // we don't want to update a manually set shift state if selection changed towards one side
            // because this may end the manual shift, which is unwanted in case of shift + arrow keys for changing selection
            // todo: this is not fully implemented yet, and maybe should be behind a setting
            if (mKeyboardSwitcher.getKeyboard() != null && mKeyboardSwitcher.getKeyboard().mId.getElement().isAlphabetShiftedManually()
                && ((oldSelEnd == newSelEnd && oldSelStart != newSelStart) || (oldSelEnd != newSelEnd && oldSelStart == newSelStart)))
                return;
            mKeyboardSwitcher.updateShiftState(getCurrentAutoCapsState(), getCurrentRecapitalizeState());
        }
    }

    /**
     * This is called when the user has clicked on the extracted text view,
     * when running in fullscreen mode.  The default implementation hides
     * the suggestions view when this happens, but only if the extracted text
     * editor has a vertical scroll bar because its text doesn't fit.
     * Here we override the behavior due to the possibility that a re-correction could
     * cause the suggestions strip to disappear and re-appear.
     */
    @Override
    public void onExtractedTextClicked() {
        if (mSettings.getCurrent().needsToLookupSuggestions()) {
            return;
        }

        super.onExtractedTextClicked();
    }

    /**
     * This is called when the user has performed a cursor movement in the
     * extracted text view, when it is running in fullscreen mode.  The default
     * implementation hides the suggestions view when a vertical movement
     * happens, but only if the extracted text editor has a vertical scroll bar
     * because its text doesn't fit.
     * Here we override the behavior due to the possibility that a re-correction could
     * cause the suggestions strip to disappear and re-appear.
     */
    @Override
    public void onExtractedCursorMovement(final int dx, final int dy) {
        if (mSettings.getCurrent().needsToLookupSuggestions()) {
            return;
        }

        super.onExtractedCursorMovement(dx, dy);
    }

    @Override
    public void hideWindow() {
        mAgentEditorController.finishEditor();
        Log.i(TAG, "hideWindow");
        if (hasSuggestionStripView() && mSettings.getCurrent().mToolbarMode == ToolbarMode.EXPANDABLE)
            mSuggestionStripView.onKeyboardHidden(); // stage 85: the fixed bar starts with the tools again
        mKeyboardSwitcher.onHideWindow();

        if (TRACE) Debug.stopMethodTracing();
        if (isShowingOptionDialog()) {
            mOptionsDialog.dismiss();
            mOptionsDialog = null;
        }
        super.hideWindow();
    }

    @Override
    public void requestHideSelf(int flags) {
        super.requestHideSelf(flags);
        Log.i(TAG, "requestHideSelf: " + flags);
    }

    @Override
    public void onSwipeDownOnToolbar() {
        requestHideSelf(0);
    }

    @Override
    public void onDisplayCompletions(final CompletionInfo[] applicationSpecifiedCompletions) {
        if (DebugFlags.DEBUG_ENABLED) {
            Log.i(TAG, "Received completions:");
            if (applicationSpecifiedCompletions != null) {
                for (int i = 0; i < applicationSpecifiedCompletions.length; i++) {
                    Log.i(TAG, "  #" + i + ": " + applicationSpecifiedCompletions[i]);
                }
            }
        }
        if (!mSettings.getCurrent().mInputAttributes.mApplicationSpecifiedCompletionOn) {
            return;
        }
        // If we have an update request in flight, we need to cancel it so it does not override
        // these completions.
        mHandler.cancelUpdateSuggestionStrip();
        if (applicationSpecifiedCompletions == null) {
            setNeutralSuggestionStrip();
            return;
        }

        final ArrayList<SuggestedWords.SuggestedWordInfo> applicationSuggestedWords =
                SuggestedWords.getFromApplicationSpecifiedCompletions(
                        applicationSpecifiedCompletions);
        final SuggestedWords suggestedWords = new SuggestedWords(applicationSuggestedWords,
                null /* rawSuggestions */,
                null /* typedWord */,
                false /* typedWordValid */,
                false /* willAutoCorrect */,
                false /* isObsoleteSuggestions */,
                SuggestedWords.INPUT_STYLE_APPLICATION_SPECIFIED /* inputStyle */,
                SuggestedWords.NOT_A_SEQUENCE_NUMBER);
        // When in fullscreen mode, show completions generated by the application forcibly
        setSuggestedWords(suggestedWords);
    }

    @Override
    public void onComputeInsets(final InputMethodService.Insets outInsets) {
        super.onComputeInsets(outInsets);
        // This method may be called before {@link #setInputView(View)}.
        if (mInputView == null) {
            return;
        }
        final View visibleKeyboardView = mKeyboardSwitcher.getWrapperView();
        if (visibleKeyboardView == null) {
            return;
        }
        final int inputHeight = mInputView.getHeight();
        if (isImeSuppressedByHardwareKeyboard() && !visibleKeyboardView.isShown()) {
            // If there is a hardware keyboard and a visible software keyboard view has been hidden,
            // no visual element will be shown on the screen.
            // for some reason setting contentTopInsets and visibleTopInsets broke somewhere along the
            // way from OpenBoard to HeliBoard (GH-702, GH-1455), but not setting anything seems to work
            mInsetsUpdater.setInsets(outInsets);
            return;
        }
        final int stripHeight = mKeyboardSwitcher.isShowingStripContainer() ? mKeyboardSwitcher.getStripContainer().getHeight() : 0;
        int visibleTopY = inputHeight - visibleKeyboardView.getHeight() - stripHeight;
        if (Settings.getValues().mIsFloatingKeyboard)
            visibleTopY = getResources().getDisplayMetrics().heightPixels;

        if (hasSuggestionStripView()) {
            mSuggestionStripView.setMoreSuggestionsHeight(visibleTopY);
        }

        // Need to set expanded touchable region only if a keyboard view is being shown.
        if (visibleKeyboardView.isShown()) {
            int touchLeft = 0;
            int touchTop = mKeyboardSwitcher.isShowingPopupKeysPanel() ? 0 : visibleTopY;
            int touchRight = visibleKeyboardView.getWidth();
            int touchBottom = inputHeight + EXTENDED_TOUCHABLE_REGION_HEIGHT; // Extend touchable region below the keyboard.
            if (mSettings.getCurrent().mIsFloatingKeyboard) {
                var xy = FloatingKeyboardUtils.readPosition(this, Integer.MAX_VALUE, Integer.MAX_VALUE);
                touchLeft = xy.component1();
                touchTop = xy.component2();
                touchRight = touchLeft + mSettings.getCurrent().mFloatingWidth;
                touchBottom = touchTop + inputHeight;
            }
            outInsets.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
            outInsets.touchableRegion.set(touchLeft, touchTop, touchRight, touchBottom);
        }

        // Has to be subtracted after calculating touchableRegion
        visibleTopY -= getEmojiSearchActivityHeight();

        outInsets.contentTopInsets = visibleTopY;
        outInsets.visibleTopInsets = visibleTopY;
        mInsetsUpdater.setInsets(outInsets);
    }

    public void startShowingInputView(final boolean needsToLoadKeyboard) {
        mIsExecutingStartShowingInputView = true;
        // This {@link #showWindow(boolean)} will eventually call back
        // {@link #onEvaluateInputViewShown()}.
        showWindow(true /* showInput */);
        mIsExecutingStartShowingInputView = false;
        if (needsToLoadKeyboard) {
            loadKeyboard();
        }
    }

    public void stopShowingInputView() {
        showWindow(false /* showInput */);
    }

    @Override
    public boolean onShowInputRequested(final int flags, final boolean configChange) {
        if (isImeSuppressedByHardwareKeyboard()) {
            return true;
        }
        return super.onShowInputRequested(flags, configChange);
    }

    @Override
    public boolean onEvaluateInputViewShown() {
        if (mIsExecutingStartShowingInputView) {
            return true;
        }
        return super.onEvaluateInputViewShown();
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        if (isImeSuppressedByHardwareKeyboard() || mSettings.getCurrent().mIsFloatingKeyboard) {
            // If there is a hardware keyboard or we're floating, disable full screen mode.
            return false;
        }
        // Reread resource value here, because this method is called by the framework as needed.
        final boolean isFullscreenModeAllowed = Settings.readFullscreenModeAllowed(getResources());
        if (super.onEvaluateFullscreenMode() && isFullscreenModeAllowed) {
            // TODO: Remove this hack. Actually we should not really assume NO_EXTRACT_UI
            // implies NO_FULLSCREEN. However, the framework mistakenly does.  i.e. NO_EXTRACT_UI
            // without NO_FULLSCREEN doesn't work as expected. Because of this we need this
            // hack for now.  Let's get rid of this once the framework gets fixed.
            final EditorInfo ei = getCurrentInputEditorInfo();
            if (ei == null) return false;
            final boolean noExtractUi = (ei.imeOptions & EditorInfo.IME_FLAG_NO_EXTRACT_UI) != 0;
            final boolean noFullscreen = (ei.imeOptions & EditorInfo.IME_FLAG_NO_FULLSCREEN) != 0;
            if (noExtractUi || noFullscreen) return false;
            if (mKeyboardSwitcher.getVisibleKeyboardView() == null || mSuggestionStripView == null) return false;
            final int usedHeight = mKeyboardSwitcher.getVisibleKeyboardView().getHeight() + mSuggestionStripView.getHeight();
            final int availableHeight = getResources().getDisplayMetrics().heightPixels;
            return usedHeight > availableHeight * 0.6; // if we have less than 40% available, use fullscreen mode
        }
        return false;
    }

    @Override
    public void updateFullscreenMode() {
        super.updateFullscreenMode();
        KtxKt.updateSoftInputWindowLayoutParameters(this, mInputView);
    }

    @Override
    @RequiresApi(api = Build.VERSION_CODES.R)
    public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(@NonNull Bundle uiExtras) {
        Log.d(TAG,"onCreateInlineSuggestionsRequest called");
        if (Settings.getValues().mSuggestionStripHiddenPerUserSettings) {
            return null;
        }

        openInlineAutofillGeneration(); // fork, stage 79: only re-opens a closed generation (a second request must not drop chips in flight)
        // fork, stage 79: the chips may be as wide as the strip really is (0 while it is not laid out yet)
        final int stripWidth = hasSuggestionStripView() ? mSuggestionStripView.getWidth() : 0;
        helium314.keyboard.agent.InlineAutofillCounters.shared.onRequest(stripWidth); // stage 79b: a number
        return InlineAutofillUtils.createInlineSuggestionRequest(mDisplayContext, stripWidth);
    }

    @Override
    @RequiresApi(api = Build.VERSION_CODES.R)
    public boolean onInlineSuggestionsResponse(InlineSuggestionsResponse response) {
        Log.d(TAG,"onInlineSuggestionsResponse called");
        if (Settings.getValues().mSuggestionStripHiddenPerUserSettings) {
            return false;
        }

        final List<InlineSuggestion> inlineSuggestions = response.getInlineSuggestions();
        final helium314.keyboard.agent.InlineAutofillCounters counters = helium314.keyboard.agent.InlineAutofillCounters.shared;
        if (inlineSuggestions.isEmpty()) {
            counters.onEmpty();
            return false;
        }

        // fork, stage 79: nothing for a finished input or a strip that is not there; a newer response makes older ones stale
        final int token = mInlineAutofillGeneration.beginResponse();
        if (token == helium314.keyboard.agent.InlineAutofillGeneration.NONE || !hasSuggestionStripView()) {
            counters.onRefused();
            return false;
        }

        // fork, stage 79b: the container (with its close button) is shown only when the first chip has been placed, so
        // a response whose chips never arrive leaves no empty box. Until then the strip keeps what it shows. When the
        // chip comes, the container takes the strip like it always did on the response (autofill has priority over
        // words, tools and the clipboard pill); a newer response or a finished input before that makes this one stale.
        final View[] container = new View[1];
        final helium314.keyboard.agent.InlineAutofillResponse tracked = new helium314.keyboard.agent.InlineAutofillResponse(
                inlineSuggestions.size(), () -> mInlineAutofillGeneration.isCurrent(token), () -> {
                    // the callbacks are posted to the main executor, so the container exists by now
                    if (container[0] != null) showInlineAutofill(container[0]);
                });
        counters.onAccepted(tracked);
        container[0] = InlineAutofillUtils.createView(inlineSuggestions, mDisplayContext, tracked);
        return true;
    }

    private void openInlineAutofillGeneration() {
        mInlineAutofillGeneration.open();
        helium314.keyboard.agent.InlineAutofillCounters.shared.setGenerationOpen(mInlineAutofillGeneration.isOpen());
    }

    // the inline autofill view while it may be shown; the screenshot chip (stage 23g) leaves it in place
    private View mInlineAutofillView;
    private final helium314.keyboard.agent.InlineAutofillGeneration mInlineAutofillGeneration =
            new helium314.keyboard.agent.InlineAutofillGeneration(); // stage 79

    void showInlineAutofill(final View inlineSuggestionView) {
        // stage 79b: this now runs from the first chip's callback; the strip may be gone by then
        // (toolbar mode switched to hidden, emoji search)
        if (mSuggestionStripView == null) return;
        mInlineAutofillView = inlineSuggestionView;
        // Without this function the inline autofill suggestions will not be visible
        mHandler.cancelResumeSuggestions();

        mSuggestionStripView.setExternalSuggestionView(inlineSuggestionView, true);
    }

    /** Whether the strip still shows the inline autofill suggestions (in their wrapper with the close button). */
    boolean isShowingInlineAutofill() {
        final View view = mInlineAutofillView;
        if (view == null) return false;
        final ViewParent wrapper = view.getParent();
        if (wrapper != null && wrapper.getParent() != null) return true;
        mInlineAutofillView = null;
        return false;
    }

    public int getCurrentAutoCapsState() {
        return mInputLogic.getCurrentAutoCapsState(mSettings.getCurrent());
    }

    @Nullable
    public RecapitalizeMode getCurrentRecapitalizeState() {
        return mInputLogic.getCurrentRecapitalizeState();
    }

    /**
     * @param codePoints code points to get coordinates for.
     * @return x,y coordinates for this keyboard, as a flattened array.
     */
    public int[] getCoordinatesForCurrentKeyboard(final int[] codePoints) {
        final Keyboard keyboard = mKeyboardSwitcher.getKeyboard();
        if (null == keyboard) {
            return CoordinateUtils.newCoordinateArray(codePoints.length,
                    Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE);
        }
        return keyboard.getCoordinates(codePoints);
    }

    public void displaySettingsDialog() {
        launchSettings();
    }

    public boolean showInputPickerDialog() {
        if (isShowingOptionDialog()) return false;
        if (mRichImm.hasMultipleEnabledIMEsOrSubtypes(true)) {
            mOptionsDialog = InputMethodPickerKt.createInputMethodPickerDialog(this, mRichImm, mKeyboardSwitcher.getMainKeyboardView().getWindowToken());
            mOptionsDialog.show();
            return true;
        }
        return false;
    }

    private boolean isShowingOptionDialog() {
        return mOptionsDialog != null && mOptionsDialog.isShowing();
    }

    // called when language switch key is pressed (either the keyboard key, or long-press comma)
    public void switchToNextSubtype() {
        final boolean switchSubtype = mSettings.getCurrent().mLanguageSwitchKeyToOtherSubtypes;
        final boolean switchIme = mSettings.getCurrent().mLanguageSwitchKeyToOtherImes;

        // switch IME if wanted and possible
        if (switchIme && !switchSubtype && ImeCompat.INSTANCE.switchInputMethod(this))
            return;
        final boolean hasMoreThanOneSubtype = mRichImm.hasMultipleEnabledSubtypesInThisIme(true);
        // switch subtype if wanted, do nothing if no other subtype is available
        if (switchSubtype && !switchIme) {
            if (hasMoreThanOneSubtype)
                // switch to previous subtype if current one was used, otherwise cycle through list
                mSubtypeState.switchSubtype(mRichImm);
            return;
        }
        // language key set to switch both, or language key is not shown on keyboard -> switch both
        if (hasMoreThanOneSubtype && mSubtypeState.getCurrentSubtypeHasBeenUsed()) {
            mSubtypeState.switchSubtype(mRichImm);
            return;
        }
        if (ImeCompat.INSTANCE.shouldSwitchToOtherInputMethods(this)) {
            final InputMethodSubtype nextSubtype = mRichImm.getNextSubtypeInThisIme(false);
            if (nextSubtype != null) {
                switchToSubtype(nextSubtype);
                return;
            } else if (ImeCompat.INSTANCE.switchInputMethod(this)) {
                return;
            }
        }
        mSubtypeState.switchSubtype(mRichImm);
    }

    // Implementation of {@link SuggestionStripView.Listener}.
    @Override
    public void onCodeInput(final int codePoint, final int x, final int y, final boolean isKeyRepeat) {
        mKeyboardActionListener.onCodeInput(codePoint, x, y, isKeyRepeat);
    }

    // This method is public for testability of LatinIME, but also in the future it should
    // completely replace #onCodeInput.
    public void onEvent(@NonNull final Event event) {
        helium314.keyboard.agent.TypingPerf.keyPress(); // fork, stage 64: a key press starts (numbers only, never throws)
        helium314.keyboard.agent.KeyLatency.eventStarted(); // fork, stages 104/105: measurement, off unless its log tag is on
        if (mAgentEditorController.isBlockingInput()) return;
        // stage 42: while a typed command asks for a value (snippet fields), Enter moves on instead of sending
        if (event.getCodePoint() == Constants.CODE_ENTER && helium314.keyboard.agent.KeyboardCommands.onEnter(this)) return;
        if (KeyCode.VOICE_INPUT == event.getKeyCode()) {
            mRichImm.switchToShortcutIme(this);
        }
        final InputTransaction completeInputTransaction =
                mInputLogic.onCodeInput(mSettings.getCurrent(), event,
                        mKeyboardSwitcher.getKeyboardCapsMode(),
                        mKeyboardSwitcher.getCurrentKeyboardScript(), mHandler);
        updateStateAfterInputTransaction(completeInputTransaction);
        mKeyboardSwitcher.onEvent(event, getCurrentAutoCapsState(), getCurrentRecapitalizeState());
        helium314.keyboard.agent.SelectionChips.afterKey(this, event.getKeyCode()); // stage 82
        helium314.keyboard.agent.KeyLatency.eventEnded(event.getCodePoint(), event.getKeyCode()); // fork, stages 104/105
    }

    public void onTextInput(@Nullable String rawText) {
        if (mAgentEditorController.isBlockingInput()) return;
        if (rawText == null) return;
        helium314.keyboard.agent.UndoOffer.onTextChange(); // stage 88: emoji and other text change the text like a typed key
        // TODO: have the keyboard pass the correct key code when we need it.
        Event event = Event.createSoftwareTextEvent(rawText, KeyCode.MULTIPLE_CODE_POINTS, null);
        InputTransaction completeInputTransaction = mInputLogic.onTextInput(mSettings.getCurrent(),
            event, mKeyboardSwitcher.getKeyboardCapsMode(), mHandler);
        updateStateAfterInputTransaction(completeInputTransaction);
        mInputLogic.restartSuggestionsOnWordTouchedByCursor(mSettings.getCurrent(), mKeyboardSwitcher.getCurrentKeyboardScript());
        mKeyboardSwitcher.onEvent(event, getCurrentAutoCapsState(), getCurrentRecapitalizeState());
    }

    /**
     * Fork, review of stages 44/45 (B4): like {@link #onTextInput} for a vault secret, a code or a
     * "Meine Daten" value; the inserted text never becomes the composing word (no recorrection on it)
     * and is not learned, nor are the words right after it ({@link InputLogic#markPrivateText}).
     * Stage 119: returns false if nothing was inserted or the field shows something else.
     */
    public boolean onPrivateTextInput(@Nullable String rawText) {
        if (mAgentEditorController.isBlockingInput()) return false;
        if (rawText == null) return false;
        helium314.keyboard.agent.UndoOffer.onTextChange(); // stage 88
        Event event = Event.createSoftwareTextEvent(rawText, KeyCode.MULTIPLE_CODE_POINTS, null);
        InputTransaction completeInputTransaction = mInputLogic.onTextInput(mSettings.getCurrent(),
            event, mKeyboardSwitcher.getKeyboardCapsMode(), mHandler);
        mInputLogic.markEnteredTextPrivate(); // what was really committed (second review N5)
        final boolean taken = agentFieldTook(rawText);
        updateStateAfterInputTransaction(completeInputTransaction);
        // refuses the private text and shows the neutral strip
        mInputLogic.restartSuggestionsOnWordTouchedByCursor(mSettings.getCurrent(), mKeyboardSwitcher.getCurrentKeyboardScript());
        mKeyboardSwitcher.onEvent(event, getCurrentAutoCapsState(), getCurrentRecapitalizeState());
        return taken;
    }

    /** Fork (B4): the value a field suggestion chip just put before the cursor is private, see {@link #onPrivateTextInput}. */
    public void markAgentPrivateText(final String text) {
        mInputLogic.markPrivateText(text);
    }

    public void onStartBatchInput() {
        if (mAgentEditorController.isBlockingInput()) return;
        mInputLogic.onStartBatchInput(mSettings.getCurrent(), mKeyboardSwitcher, mHandler);
        mGestureConsumer.onGestureStarted(mRichImm.getCurrentSubtypeLocale(), mKeyboardSwitcher.getKeyboard());
    }

    public void onUpdateBatchInput(final InputPointers batchPointers) {
        if (mAgentEditorController.isBlockingInput()) return;
        mInputLogic.onUpdateBatchInput(batchPointers);
    }

    public void onEndBatchInput(final InputPointers batchPointers) {
        if (mAgentEditorController.isBlockingInput()) return;
        mInputLogic.onEndBatchInput(batchPointers);
        mGestureConsumer.onGestureCompleted(batchPointers);
    }

    public void onCancelBatchInput() {
        mInputLogic.onCancelBatchInput(mHandler);
        mGestureConsumer.onGestureCanceled();
    }

    /**
     * To be called after the InputLogic has gotten a chance to act on the suggested words by the
     * IME for the full gesture, possibly updating the TextView to reflect the first suggestion.
     * <p>
     * This method must be run on the UI Thread.
     * @param suggestedWords suggested words by the IME for the full gesture.
     */
    public void onTailBatchInputResultShown(final SuggestedWords suggestedWords) {
        mGestureConsumer.onImeSuggestionsProcessed(suggestedWords,
                mInputLogic.getComposingStart(), mInputLogic.getComposingLength(),
                mDictionaryFacilitator);
    }

    // This method must run on the UI Thread.
    private void showGesturePreviewAndSetSuggestions(@NonNull final SuggestedWords suggestedWords,
                                              final boolean dismissGestureFloatingPreviewText) {
        setSuggestions(suggestedWords);
        final MainKeyboardView mainKeyboardView = mKeyboardSwitcher.getMainKeyboardView();
        mainKeyboardView.showGestureFloatingPreviewText(suggestedWords,
                dismissGestureFloatingPreviewText /* dismissDelayed */);
    }

    /**
     * Fork, stage 89: the field is empty before the cursor: the expected cursor position is 0 and nothing is before it. Both are needed:
     * when the app does not answer the read of the text, the cache is empty and the position is unknown (-1), which is no empty field.
     * Only reads what the keyboard knows (no request to the app).
     */
    private boolean isAgentFieldEmpty() {
        return mInputLogic.mConnection.getExpectedSelectionStart() == 0
                && mInputLogic.mConnection.getCodePointBeforeCursor() == Constants.NOT_A_CODE;
    }

    /** Fork, stage 89: a character key, a wipe or a delete went to the field (see {@link SuggestionStripView#onTyped}). */
    public void onAgentTyped() {
        onAgentTyped(false);
    }

    public void onAgentTyped(final boolean isDelete) {
        if (hasSuggestionStripView()) mSuggestionStripView.onTyped(isDelete);
    }

    public boolean hasSuggestionStripView() {
        return null != mSuggestionStripView;
    }

    /**
     * Fork, stage 126: whether words that come late would take the strip out of the user's hands: the list of more words is open or,
     * for next-word predictions, a chip other than [chipBefore] has taken the place meanwhile.
     */
    public boolean isStripInUse(final boolean predictions, @Nullable final View chipBefore) {
        if (!hasSuggestionStripView()) return false;
        final View chip = getStripChip();
        return mSuggestionStripView.isShowingMoreSuggestionPanel() || predictions && chip != null && chip != chipBefore;
    }

    /** Fork, stage 126: the chip (or other view that is no word) in the strip; null: none. */
    @Nullable
    public View getStripChip() {
        return hasSuggestionStripView() ? mSuggestionStripView.getExternalSuggestion() : null;
    }

    private void setSuggestedWords(final SuggestedWords suggestedWords) {
        setSuggestedWords(suggestedWords, false);
    }

    private void setSuggestedWords(final SuggestedWords suggestedWords, final boolean chipsAlreadyChecked) {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.STRIP_WORDS); // fork, stage 84: numbers only
        final SettingsValues currentSettingsValues = mSettings.getCurrent();
        mInputLogic.setSuggestedWords(suggestedWords);
        // TODO: Modify this when we support suggestions with hard keyboard
        if (!hasSuggestionStripView()) {
            if (!chipsAlreadyChecked) tryShowCommandChips(); // only updates the command guard here
            return;
        }
        if (!onEvaluateInputViewShown()) {
            return;
        }
        if (!chipsAlreadyChecked) {
            // a typed command shows its chips instead of word suggestions (stage 24)
            if (tryShowCommandChips()) return;
            if (tryShowSymbolChips()) return; // stage 27: alternatives of a drawn symbol
            // stage 82: actions while text is selected; gesture typing over a selection and the app's own completions keep their words
            final int style = suggestedWords.mInputStyle;
            if (style != SuggestedWords.INPUT_STYLE_UPDATE_BATCH && style != SuggestedWords.INPUT_STYLE_TAIL_BATCH
                    && style != SuggestedWords.INPUT_STYLE_APPLICATION_SPECIFIED && tryShowSelectionChips()) return;
        }
        // between words a fresh screenshot comes before next-word suggestions (stage 23g); the
        // suggestions above stay with InputLogic, so autocorrection is unchanged
        if (tryShowScreenshotChip()) return;
        // Reversible: right after an automatic or retroactive correction (not composing), show compact one-tap undo chip
        if (tryShowCorrectionUndoChip()) return;
        // Reversible: one-tap email domain chips when typing <name>@...
        if (tryShowEmailDomainChips()) return;

        final boolean isEmptyApplicationSpecifiedCompletions =
                currentSettingsValues.mInputAttributes.mApplicationSpecifiedCompletionOn
                        && suggestedWords.isEmpty();
        final boolean noSuggestionsFromDictionaries = suggestedWords.isEmpty()
                || suggestedWords.isPunctuationSuggestions()
                || isEmptyApplicationSpecifiedCompletions;

        if (currentSettingsValues.mSuggestionsEnabled
                || currentSettingsValues.mInputAttributes.mApplicationSpecifiedCompletionOn
                // We should clear the contextual strip if there is no suggestion from dictionaries.
                || noSuggestionsFromDictionaries) {
            // fork, stage 89: an emptied field ends the writing session also when the dictionary offers words there (next-word predictions
            // at the start): the words stay (they are content), but a later neutral update shows the tools again
            if (mSuggestionStripView.isWritingSession() && isAgentFieldEmpty()) mSuggestionStripView.endSession();
            mSuggestionStripView.setSuggestions(suggestedWords,
                    mRichImm.getCurrentSubtype().isRtlSubtype());
            // Auto hide the toolbar if dictionary suggestions are available
            if (currentSettingsValues.mAutoHideToolbar && !noSuggestionsFromDictionaries) {
                mSuggestionStripView.setToolbarVisibility(false);
            }
        }
    }

    @Override
    public void setSuggestions(final SuggestedWords suggestedWords) {
        if (suggestedWords.isEmpty()) {
            // avoids showing clipboard suggestion when starting gesture typing
            // should be fine, as there will be another suggestion in a few ms
            // (but not a great style to avoid this visual glitch, maybe revert this commit and replace with sth better)
            if (suggestedWords.mInputStyle != SuggestedWords.INPUT_STYLE_UPDATE_BATCH)
                setNeutralSuggestionStrip();
        } else {
            setSuggestedWords(suggestedWords);
        }
        // Cache the auto-correction in accessibility code so we can speak it if the user
        // touches a key that will insert it.
        AccessibilityUtils.Companion.getInstance().setAutoCorrection(suggestedWords);
    }

    @Override
    public void showSuggestionStrip() {
        if (hasSuggestionStripView()) {
            mSuggestionStripView.setToolbarVisibility(false);
        }
    }

    /** Fork, stage 96: whether a long press on [word] in the left slot of the strip can put back its form before deleting. */
    public boolean canRestoreWordBeforeDelete(final String word) {
        return !mAgentEditorController.isBlockingInput() && mInputLogic.wordBeforeDelete(word) != null;
    }

    /** Fork, stage 96: the long press on the left word, see {@link InputLogic#restoreWordBeforeDelete}. */
    public boolean restoreWordBeforeDelete(final String word) {
        if (mAgentEditorController.isBlockingInput() || mInputLogic.wordBeforeDelete(word) == null) return false;
        helium314.keyboard.agent.UndoOffer.onTextChange(); // stage 88: the text changes
        return mInputLogic.restoreWordBeforeDelete(word);
    }

    // Called from {@link SuggestionStripView} through the {@link SuggestionStripView#Listener}
    // interface
    @Override
    public void pickSuggestionManually(final SuggestedWordInfo suggestionInfo) {
        if (mAgentEditorController.isBlockingInput()) return;
        // fork, stage 128: the picked word, shown left of the predictions, is resumed and not written again
        if (mInputLogic.resumeWordBesidePredictions(mSettings.getCurrent(), suggestionInfo, mKeyboardSwitcher.getCurrentKeyboardScript())) return;
        helium314.keyboard.agent.UndoOffer.onTextChange(); // stage 88: every chosen suggestion (strip, more suggestions, chips) changes the text
        helium314.keyboard.agent.SymbolDrawing.beforeSuggestionPick(mInputLogic.hasActiveComposition()); // stage 31: drawn symbol keeps its place
        final InputTransaction completeInputTransaction = mInputLogic.onPickSuggestionManually(
                mSettings.getCurrent(), suggestionInfo,
                mKeyboardSwitcher.getKeyboardCapsMode(),
                mKeyboardSwitcher.getCurrentKeyboardScript(),
                mHandler);
        updateStateAfterInputTransaction(completeInputTransaction);
    }

    /**
     *  Checks if a recent clipboard suggestion is available. If available, it is set in suggestion strip.
     *  returns whether a clipboard suggestion has been set.
     */
    public boolean tryShowClipboardSuggestion() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.CHIPS_CLIPBOARD); // fork, stage 84: numbers only
        if (!hasSuggestionStripView()) return false;
        View clipboardView = mClipboardHistoryManager.getClipboardSuggestionView(getCurrentInputEditorInfo(), mSuggestionStripView);
        if (clipboardView != null) {
            mSuggestionStripView.setExternalSuggestionView(clipboardView, false);
            return true;
        }
        return false;
    }

    /** Stage 54: "⬆ Build N verfügbar" while the last update check knows a newer build, never while locked. */
    private boolean tryShowUpdateChip() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.CHIPS_UPDATE); // fork, stage 84: numbers only
        if (!hasSuggestionStripView()) return false;
        final View view = helium314.keyboard.agent.updates.UpdateChip.createView(this, mSuggestionStripView);
        if (view == null) return false;
        mSuggestionStripView.setExternalSuggestionView(view, false);
        // like the clipboard chip above
        if (mSettings.getCurrent().mAutoHideToolbar)
            mSuggestionStripView.setToolbarVisibility(false);
        return true;
    }

    /** Stage 23g: shows the screenshot chip, only between words (see ClipboardHistoryManager). */
    private boolean tryShowScreenshotChip() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.CHIPS_SCREENSHOT); // fork, stage 84: numbers only
        if (!helium314.keyboard.agent.ScreenshotChip.INSTANCE.isEnabled(this)) return false;
        final View view = mClipboardHistoryManager.getScreenshotSuggestionView(getCurrentInputEditorInfo(), mSuggestionStripView);
        if (view == null) return false;
        mSuggestionStripView.setExternalSuggestionView(view, false);
        // like the clipboard chip in setNeutralSuggestionStrip
        if (mSettings.getCurrent().mAutoHideToolbar)
            mSuggestionStripView.setToolbarVisibility(false);
        return true;
    }

    // This will first try showing a clipboard suggestion. On success, the toolbar will be hidden
    // if the "Auto hide toolbar" is enabled. Otherwise, an empty suggestion strip (if prediction
    // is enabled) or punctuation suggestions (if it's disabled) will be set.
    // Then, the toolbar will be shown automatically if the relevant setting is enabled
    // and there is a selection of text or it's the start of a line.
    @Override
    public void setNeutralSuggestionStrip() {
        helium314.keyboard.agent.TypingPerf.work(helium314.keyboard.agent.TypingPerf.Work.STRIP_NEUTRAL); // fork, stage 84: numbers only
        final SettingsValues currentSettings = mSettings.getCurrent();
        if (tryShowCommandChips()) return;
        if (tryShowSymbolChips()) return;
        if (tryShowSelectionChips()) return; // stage 82
        if (tryShowCorrectionUndoChip()) return;
        if (tryShowEmailDomainChips()) return;
        // fork, stage 114 (owner): while the cursor is at a word the strip is not emptied, whoever asks for the neutral strip
        final SuggestedWords touchedWord = mInputLogic.touchedWordForStrip();
        if (touchedWord != null) {
            setSuggestedWords(touchedWord, true);
            return;
        }
        if (tryShowClipboardSuggestion()) {
            // clipboard suggestion has been set
            if (hasSuggestionStripView() && currentSettings.mAutoHideToolbar)
                mSuggestionStripView.setToolbarVisibility(false);
            return;
        }
        if (tryShowUpdateChip()) return; // stage 54: only on the neutral strip, never instead of word suggestions
        final SuggestedWords neutralSuggestions = currentSettings.mSuggestPunctuation
                ? currentSettings.mPunctuationSuggestions
                : SuggestedWords.getEmptyInstance();
        // fork, stage 89: in a writing session an emptied field (nothing before the cursor) ends it, and the strip is told before the update
        final boolean writingSession = hasSuggestionStripView() && mSuggestionStripView.isWritingSession();
        if (hasSuggestionStripView())
            mSuggestionStripView.setFieldEmpty(writingSession && isAgentFieldEmpty());
        setSuggestedWords(neutralSuggestions, true);
        if (hasSuggestionStripView() && currentSettings.mAutoShowToolbar) {
            final int codePointBeforeCursor = mInputLogic.mConnection.getCodePointBeforeCursor();
            if (mInputLogic.mConnection.hasSelection()
                    || (codePointBeforeCursor == Constants.NOT_A_CODE && (!writingSession || isAgentFieldEmpty()))
                    // fork, stage 89: not after Enter while the user writes (paragraphs); a new field and a selection show the tools as before
                    || (codePointBeforeCursor == Constants.CODE_ENTER && !writingSession)) {
                mSuggestionStripView.setToolbarVisibility(true);
            }
        }
    }

    @Override
    public void removeSuggestion(final String word) {
        mDictionaryFacilitator.removeWord(word);
    }

    @Override
    public void removeExternalSuggestions() {
        mInlineAutofillView = null; // closed by the user
        mInlineAutofillGeneration.invalidate(); // stage 79: chips still being inflated do not come back
        setNeutralSuggestionStrip();
        mHandler.postResumeSuggestions(false);
    }

    private void loadKeyboard() {
        // Since we are switching languages, the most urgent thing is to let the keyboard graphics
        // update. LoadKeyboard does that, but we need to wait for buffer flip for it to be on
        // the screen. Anything we do right now will delay this, so wait until the next frame
        // before we do the rest, like reopening dictionaries and updating suggestions. So we
        // post a message.
        mHandler.postReopenDictionaries();
        loadSettings();
        if (mKeyboardSwitcher.getMainKeyboardView() != null) {
            // Reload keyboard because the current language has been changed.
            mKeyboardSwitcher.reloadMainKeyboard();
        }
    }

    /**
     * After an input transaction has been executed, some state must be updated. This includes
     * the shift state of the keyboard and suggestions. This method looks at the finished
     * inputTransaction to find out what is necessary and updates the state accordingly.
     * @param inputTransaction The transaction that has been executed.
     */
    private void updateStateAfterInputTransaction(final InputTransaction inputTransaction) {
        switch (inputTransaction.getRequiredShiftUpdate()) {
            case InputTransaction.SHIFT_UPDATE_LATER -> mHandler.postUpdateShiftState();
            case InputTransaction.SHIFT_UPDATE_NOW -> mKeyboardSwitcher
                    .updateShiftState(getCurrentAutoCapsState(), getCurrentRecapitalizeState());
            default -> {
            } // SHIFT_NO_UPDATE
        }
        if (inputTransaction.requiresUpdateSuggestions()) {
            final int inputStyle;
            if (inputTransaction.getEvent().isSuggestionStripPress()) {
                // Suggestion strip press: no input.
                inputStyle = SuggestedWords.INPUT_STYLE_NONE;
            } else if (inputTransaction.getEvent().isGesture()) {
                inputStyle = SuggestedWords.INPUT_STYLE_TAIL_BATCH;
            } else {
                inputStyle = SuggestedWords.INPUT_STYLE_TYPING;
            }
            mHandler.postUpdateSuggestionStrip(inputStyle);
        }
        if (inputTransaction.didAffectContents()) {
            mSubtypeState.setCurrentSubtypeHasBeenUsed();
        }
    }

    public void hapticAndAudioFeedback(final int code, final int repeatCount,
                                       final HapticEvent hapticEvent) {
        final MainKeyboardView keyboardView = mKeyboardSwitcher.getMainKeyboardView();
        if (keyboardView != null && keyboardView.isInDraggingFinger()) {
            // No need to feedback while finger is dragging.
            return;
        }
        if (repeatCount > 0) {
            // No need to feedback when repeat delete/cursor keys will have no effect.
            switch (code) {
            case KeyCode.DELETE, KeyCode.ARROW_LEFT, KeyCode.ARROW_UP, KeyCode.WORD_LEFT, KeyCode.PAGE_UP:
                if (!mInputLogic.mConnection.canDeleteCharacters())
                    return;
                break;
            case KeyCode.ARROW_RIGHT, KeyCode.ARROW_DOWN, KeyCode.WORD_RIGHT, KeyCode.PAGE_DOWN:
                if (!mInputLogic.mConnection.hasTextAfterCursor())
                    return;
                break;
            }
            // TODO: Use event time that the last feedback has been generated instead of relying on
            // a repeat count to thin out feedback.
            if (repeatCount % PERIOD_FOR_AUDIO_AND_HAPTIC_FEEDBACK_IN_KEY_REPEAT == 0) {
                return;
            }
        }
        final AudioAndHapticFeedbackManager feedbackManager =
                AudioAndHapticFeedbackManager.getInstance();

        feedbackManager.performHapticFeedback(keyboardView, hapticEvent);
        feedbackManager.performAudioFeedback(code, hapticEvent);
    }

    // Hooks for hardware keyboard
    @Override
    public boolean onKeyDown(final int keyCode, final KeyEvent keyEvent) {
        if (mKeyboardActionListener.onKeyDown(keyCode, keyEvent))
            return true;
        return super.onKeyDown(keyCode, keyEvent);
    }

    @Override
    public boolean onKeyUp(final int keyCode, final KeyEvent keyEvent) {
        if (mKeyboardActionListener.onKeyUp(keyCode, keyEvent))
            return true;
        return super.onKeyUp(keyCode, keyEvent);
    }

    // onKeyDown and onKeyUp are the main events we are interested in. There are two more events
    // related to handling of hardware key events that we may want to implement in the future:
    // boolean onKeyLongPress(final int keyCode, final KeyEvent event);
    // boolean onKeyMultiple(final int keyCode, final int count, final KeyEvent event);

    // receive ringer mode change.
    private final BroadcastReceiver mRingerModeChangeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(final Context context, final Intent intent) {
            final String action = intent.getAction();
            if (AudioManager.RINGER_MODE_CHANGED_ACTION.equals(action)) {
                boolean dnd;
                try {
                    dnd = android.provider.Settings.Global.getInt(context.getContentResolver(), "zen_mode") != 0;
                } catch (android.provider.Settings.SettingNotFoundException e) {
                    dnd = false;
                    Log.w(TAG, "zen_mode setting not found, assuming disabled");
                }
                Log.i(TAG, "ringer mode changed, zen_mode on: "+dnd);
                AudioAndHapticFeedbackManager.getInstance().onRingerModeChanged(dnd);
            }
        }
    };

    public ClipboardHistoryManager getClipboardHistoryManager() {
        return mClipboardHistoryManager;
    }

    void launchSettings() {
        mInputLogic.commitTyped(mSettings.getCurrent(), LastComposedWord.NOT_A_SEPARATOR);
        requestHideSelf(0);
        final MainKeyboardView mainKeyboardView = mKeyboardSwitcher.getMainKeyboardView();
        if (mainKeyboardView != null) {
            mainKeyboardView.closing();
        }
        final Intent intent = new Intent();
        intent.setClass(LatinIME.this, SettingsActivity2.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(intent);
    }

    public void launchEmojiSearch() {
        Log.d(EmojiSearchActivityKt.TAG, "before activity launch");
        helium314.keyboard.keyboard.emoji.EmojiReturn.searching(); // fork, stage 132: the emoji page goes on where it was
        final EditorInfo field = getCurrentInputEditorInfo();
        mEmojiSearchApp = field == null ? null : field.packageName;
        // fork, stage 136: afterwards nobody knows any more what was written here and what is private
        mEmojiSearchText = helium314.keyboard.agent.EmojiMemory.toLearn(this, mSettings.getCurrent(),
                () -> mInputLogic.writtenBeforeEmoji(mInputLogic.wordAsTyped()));
        startActivity(new Intent().setClass(this, EmojiSearchActivity.class)
                          .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
    }

    // fork, stage 93a: the search sends its result at the tap, while the keyboard still serves the search field; it is kept
    // until the field of the app is back (onStartInputView) and inserted there, never into the search field
    private Intent mPendingEmojiSearchDone;
    private String mEmojiSearchApp; // fork, stage 118: the app the search was opened in
    private CharSequence mEmojiSearchText; // fork, stage 136: what may be learned from the message the search was opened for, or null
    private long mPendingEmojiSearchDoneAt;

    private void onEmojiSearchDone(Intent intent) {
        Log.d(EmojiSearchActivityKt.TAG, "after activity closing. isEmojiSearch: " + isEmojiSearch() + ". Intent: " + intent +
                (intent != null ? ". imeClosed: " + isImeClosed(intent) : "")); // stage 65: never the selected emoji
        // only a picked emoji waits (review M1: a closed keyboard is hidden at once as before, never at the next field)
        if (intent != null && EmojiSearchActivity.EMOJI_SEARCH_DONE_ACTION.equals(intent.getAction()) && isEmojiSearch()
                && intent.hasExtra(EmojiSearchActivity.EMOJI_KEY) && !isImeClosed(intent)) {
            mPendingEmojiSearchDone = intent;
            mPendingEmojiSearchDoneAt = android.os.SystemClock.uptimeMillis();
            return;
        }
        mPendingEmojiSearchDone = null;
        final CharSequence message = mEmojiSearchText;
        mEmojiSearchText = null;
        if (intent != null && EmojiSearchActivity.EMOJI_SEARCH_DONE_ACTION.equals(intent.getAction()) && ! isEmojiSearch()) {
            if (isImeClosed(intent)) {
                requestHideSelf(0);
            } else {
                mHandler.postDelayed(mKeyboardSwitcher::setEmojiKeyboard, 100);
                if (intent.hasExtra(EmojiSearchActivity.EMOJI_KEY) && isFieldOfEmojiSearch()) {
                     final String emoji = getSelectedEmoji(intent);
                     if (!mAgentEditorController.isBlockingInput())
                         helium314.keyboard.agent.EmojiMemory.picked(this, emoji, mSettings.getCurrent(), () -> message);
                     onTextInput(emoji);
                     helium314.keyboard.keyboard.emoji.RecentEmojis.addUnlessIncognito(emoji, mSettings.getCurrent());
                }
            }
        }
    }

    /** Fork, stage 118: a searched emoji goes into the app it was searched for, and into no password. */
    private boolean isFieldOfEmojiSearch() {
        final EditorInfo field = getCurrentInputEditorInfo();
        return field != null && (mEmojiSearchApp == null || mEmojiSearchApp.equals(field.packageName))
                && !mSettings.getCurrent().mInputAttributes.mIsPasswordField;
    }

    private static boolean isImeClosed(Intent intent) {
        return intent.getBooleanExtra(EmojiSearchActivity.IME_CLOSED_KEY, false);
    }

    private static String getSelectedEmoji(Intent intent) {
        return intent.getStringExtra(EmojiSearchActivity.EMOJI_KEY);
    }

    public boolean isEmojiSearch() {
        return getEmojiSearchActivityHeight() > 0;
    }

    private int getEmojiSearchActivityHeight() {
        return EmojiSearchActivity.Companion.decodePrivateImeOptions(getCurrentInputEditorInfo()).height();
    }

    public void dumpDictionaryForDebug(final String dictName) {
        if (!mDictionaryFacilitator.isActive()) {
            resetDictionaryFacilitatorIfNecessary();
        }
        mDictionaryFacilitator.dumpDictionaryForDebug(dictName);
    }

    public void debugDumpStateAndCrashWithException(final String context) {
        final SettingsValues settingsValues = mSettings.getCurrent();
        String s = settingsValues.toString() + "\nAttributes : " + settingsValues.mInputAttributes +
                "\nContext : " + context;
        throw new RuntimeException(s);
    }

    @Override
    protected void dump(final FileDescriptor fd, final PrintWriter fout, final String[] args) {
        super.dump(fd, fout, args);

        Printer p = new PrintWriterPrinter(fout);
        p.println("LatinIME state :");
        p.println("  VersionCode = " + BuildConfig.VERSION_CODE);
        p.println("  VersionName = " + BuildConfig.VERSION_NAME);
        Keyboard keyboard = mKeyboardSwitcher.getKeyboard();
        KeyboardMode keyboardMode = keyboard != null ? keyboard.mId.getMode() : null;
        p.println("  Keyboard mode = " + keyboardMode);
        SettingsValues settingsValues = mSettings.getCurrent();
        p.println(settingsValues.dump());
        p.println(mDictionaryFacilitator.dump(this));
        p.println(helium314.keyboard.agent.InlineAutofillCounters.shared.line()); // stage 79b: numbers only
        p.println(helium314.keyboard.agent.SymbolInk.perfLine()); // stage 100: drawn symbols, numbers only
    }

    // slightly modified from Simple Keyboard: https://github.com/rkkr/simple-keyboard/blob/master/app/src/main/java/rkr/simplekeyboard/inputmethod/latin/LatinIME.java
    @SuppressWarnings("deprecation")
    private void setNavigationBarColor() {
        final SettingsValues settingsValues = mSettings.getCurrent();
        if (!settingsValues.mCustomNavBarColor)
            return;
        final int color = settingsValues.mColors.get(ColorType.NAVIGATION_BAR);
        final Window window = getWindow().getWindow();
        if (window == null)
            return;
        mOriginalNavBarColor = window.getNavigationBarColor();
        window.setNavigationBarColor(color);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O)
            return;
        final View view = window.getDecorView();
        mOriginalNavBarFlags = view.getSystemUiVisibility();
        if (ColorUtilKt.isBrightColor(color)) {
            view.setSystemUiVisibility(mOriginalNavBarFlags | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        } else {
            view.setSystemUiVisibility(mOriginalNavBarFlags & ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }

    @SuppressWarnings("deprecation")
    private void clearNavigationBarColor() {
        final SettingsValues settingsValues = mSettings.getCurrent();
        if (!settingsValues.mCustomNavBarColor)
            return;
        final Window window = getWindow().getWindow();
        if (window == null) {
            return;
        }
        window.setNavigationBarColor(mOriginalNavBarColor);

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O)
            return;
        final View view = window.getDecorView();
        view.setSystemUiVisibility(mOriginalNavBarFlags);
    }

    // On HUAWEI devices with Android 12: a white bar may appear in landscape mode (issue #231)
    // We therefore need to make the color of the status bar transparent
    private void workaroundForHuaweiStatusBarIssue() {
        final Window window = getWindow().getWindow();
        if (window == null) {
            return;
        }
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.S && Build.MANUFACTURER.equals("HUAWEI")) {
            window.setStatusBarColor(Color.TRANSPARENT);
        }
    }

    @SuppressLint("SwitchIntDef")
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        switch (level) {
            case TRIM_MEMORY_RUNNING_LOW, TRIM_MEMORY_RUNNING_CRITICAL, TRIM_MEMORY_COMPLETE -> {
                KeyboardLayoutSet.Companion.onSystemLocaleChanged(); // clears caches, nothing else
                mKeyboardSwitcher.trimMemory();
                helium314.keyboard.agent.RgbLighting.onTrimMemory();
                helium314.keyboard.agent.ForeignWords.closeDictionaries(); // fork, review of stage 51 (N3)
            }
            // fork, second review of stage 51: Android 14+ hardly sends the levels above any more
            case TRIM_MEMORY_BACKGROUND -> helium314.keyboard.agent.ForeignWords.closeDictionaries();
            // deallocateMemory always called on hiding, and should not be called when showing
        }
    }

    public void setGestureDataGatheringMode(EditorInfo editorInfo, boolean restarting) {
        if (mInputLogic.isAgentHistorySuppressed()) {
            GestureDataGatheringKt.useBackgroundGathering = false;
            BackgroundGatheringCache.INSTANCE.clear();
            mDictionaryFacilitator = mOriginalDictionaryFacilitator;
            mInputLogic.setFacilitator(mDictionaryFacilitator);
            mKeyboardSwitcher.setBackgroundGatheringIndicator(false, false, false);
            return;
        }
        // only for gesture data gathering, remove when data gathering phase is done (end of 2026 latest)
        if (GestureDataGatheringSettings.INSTANCE.isInActiveGatheringMode(editorInfo)) {
            mDictionaryFacilitator = GestureDataGatheringKt.getGestureDataActiveFacilitator();
            GestureDataGatheringKt.useBackgroundGathering = false;
            mKeyboardSwitcher.setBackgroundGatheringIndicator(false, false, false);
        } else {
            mDictionaryFacilitator = mOriginalDictionaryFacilitator;

            // no active mode, check for background mode
            boolean useBackground = GestureDataGatheringKt.setUseBackgroundGathering(this, editorInfo);
            mKeyboardSwitcher.setBackgroundGatheringIndicator(useBackground, false, false);
            // restarting means we're still in the same field, so don't clear anything in discard-by-default mode
            if (!restarting || !GestureDataGatheringSettings.INSTANCE.isDiscardByDefault(this))
                BackgroundGatheringCache.saveOrClear(this);
        }
        GestureDataGatheringSettings.INSTANCE.showEndNotificationIfNecessary(this); // will do nothing for a long time
        mInputLogic.setFacilitator(mDictionaryFacilitator);
    }
}
