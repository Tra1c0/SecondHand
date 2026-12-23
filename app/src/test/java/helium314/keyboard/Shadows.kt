// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.Handler
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import com.android.inputmethod.latin.utils.BinaryDictionaryUtils
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.common.StringUtils
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowInputMethodManager
import java.util.*

@Implements(LocaleManagerCompat::class)
object ShadowLocaleManagerCompat {
    @Implementation
    @JvmStatic
    fun getSystemLocales(context: Context) = LocaleListCompat.create(Locale.ENGLISH)
}

// why doesn't the original ShadowInputMethodManager simply work?
@Implements(InputMethodManager::class)
class ShadowInputMethodManager2 : ShadowInputMethodManager() {
    @Implementation
    override fun getInputMethodList() = listOf(
        InputMethodInfo(BuildConfig.APPLICATION_ID, "LatinIME", "SecondHand", null),
    )
    @Implementation
    fun getShortcutInputMethodsAndSubtypes() = voiceKeyboards
    @Implementation
    override fun getCurrentInputMethodSubtype() = InputMethodSubtype.InputMethodSubtypeBuilder()
        .setSubtypeLocale("en")
        .build()

    companion object {
        /** The voice keyboards of the phone (stage 135), none by default. */
        var voiceKeyboards: Map<InputMethodInfo, List<InputMethodSubtype>> = emptyMap()
    }
}

@Implements(BinaryDictionaryUtils::class)
object ShadowBinaryDictionaryUtils {
    /**
     * Unit tests have no native dictionary library; reading a header (e.g. of the bundled emoji
     * dictionary) behaves like an unreadable file instead of an UnsatisfiedLinkError.
     */
    @Implementation
    @JvmStatic
    fun getHeaderWithOffsetAndLength(dictFile: java.io.File, offset: Long, length: Long): helium314.keyboard.latin.makedict.DictionaryHeader =
        throw helium314.keyboard.latin.makedict.UnsupportedFormatException("no native dictionary library in unit tests")

    @Implementation
    @JvmStatic
    fun calcNormalizedScore(beforeString: String, afterString: String, score: Int): Float {
        val before = StringUtils.toCodePointArray(beforeString)
        val after = StringUtils.toCodePointArray(afterString)
        val distance = editDistance(beforeString, afterString)
        val beforeLength = before.size
        val afterLength = after.size
        if (0 == beforeLength || 0 == afterLength) return 0.0f
        var spaceCount = 0
        for (j: Int in after) {
            if (j == KeyEvent.KEYCODE_SPACE) ++spaceCount
        }
        if (spaceCount == afterLength) return 0.0f
        if (score <= 0 || distance >= afterLength) {
            // normalizedScore must be 0.0f (the minimum value) if the score is less than or equal to 0,
            // or if the edit distance is larger than or equal to afterLength.
            return 0.0f
        }
        // add a weight based on edit distance.
        val weight = 1.0f - distance.toFloat() / afterLength.toFloat()
        return score.toFloat() / 1000000.0f * weight
    }

    private fun editDistance(x: String, y: String): Int {
        val dp = Array(x.length + 1) {
            IntArray(
                y.length + 1
            )
        }
        for (i in 0..x.length) {
            for (j in 0..y.length) {
                if (i == 0) {
                    dp[i][j] = j
                } else if (j == 0) {
                    dp[i][j] = i
                } else {
                    dp[i][j] = min(
                        dp[i - 1][j - 1]
                                + costOfSubstitution(x[i - 1], y[j - 1]),
                        dp[i - 1][j] + 1,
                        dp[i][j - 1] + 1
                    )
                }
            }
        }
        return dp[x.length][y.length]
    }

    private fun min(vararg numbers: Int): Int {
        var min = Int.MAX_VALUE
        for (n: Int in numbers) {
            if (n < min) min = n
        }
        return min
    }

    private fun costOfSubstitution(a: Char, b: Char): Int {
        return if (a == b) 0 else 1
    }
}

@Implements(DictionaryFacilitatorImpl::class)
class ShadowDictionaryFacilitatorImpl {
    @Implementation
    fun hasAtLeastOneInitializedMainDictionary() = true
}

// could also extend LatinIME, it's not final anyway
@Implements(InputMethodService::class)
class ShadowInputMethodService {
    companion object {
        var batchEdit = 0
        var text = ""
        var selectionStart = 0
        var selectionEnd = 0
        var composingStart = -1
        var composingEnd = -1
        var currentInputType = InputType.TYPE_CLASS_TEXT
        /** Content types the field declares (e.g. images for the screenshot chip), none by default. */
        var acceptedMimeTypes: Array<String>? = null
        var currentImeOptions = 0
        /** The field's custom action label and id (none by default), and the editor actions the keyboard performed. */
        var currentActionLabel: CharSequence? = null
        var currentActionId = 0
        val editorActions = mutableListOf<Int>()
        /** The field's private options (e.g. the keyboard's own no-learning fields), none by default. */
        var currentPrivateImeOptions: String? = null
        /** The field's app and id, for tests that tell fields apart (none by default). */
        var currentPackageName: String? = null
        var currentFieldId = 0
        /** How the field answers an image (commitContent); unset, a commit fails the test. */
        var contentCommit: ((InputContentInfo) -> Boolean)? = null
        /** How the editor treats text (stage 61 tests): normally, upper-casing everything it is given, or ignoring composing text. */
        enum class EditorMode { NORMAL, UPPERCASE, IGNORE_COMPOSING }
        var editorMode = EditorMode.NORMAL
        /** Stage 119: an input filter of the field: what it keeps of a committed text (the commit still answers true, as TextView does). */
        var inputFilter: ((String) -> String)? = null
        /** The ids of the context menu actions the keyboard asked for (stage 82). */
        val contextMenuActions = mutableListOf<Int>()
        /** Android key codes of the key-down events the keyboard sent to the field (stage 87: DPAD moves of the trackpad). */
        val keyDownCodes = mutableListOf<Int>()
        /** Stage 87: DPAD up/down move the cursor by line in the field (the keyboard learns it only when a test delivers onUpdateSelection). */
        var dpadMovesCursor = false
        /** Stage 87: an editor that eats DPAD up/down without moving anything (the end of the field in some editors). */
        var dpadIgnored = false
        /** Stage 87: an editor that answers a read of [first] characters with at most [second] (the others are answered fully). */
        var shortAnswer: Pair<Int, Int>? = null
        /** Stage 87: an editor that answers null for getSelectedText whatever is selected (some editors do). */
        var nullSelectedText = false
        /** Stage 64c: the editor answers null to getTextBeforeCursor (a transient failure of the app). */
        var nullTextBeforeCursor = false
        /** Stage 84: sees every call of the keyboard into the editor (name, and the text of a write), none by default. */
        var callListener: ((String, String?) -> Unit)? = null
        /** Stage 126: false while the system has hidden the keyboard. */
        var inputViewShown = true
        /** The ids of the keyboards the service handed over to (stage 135: the voice keyboard). */
        val switchedTo = java.util.Collections.synchronizedList(mutableListOf<String>())
        /** How often the service asked the system to hide it. */
        var hideRequests = 0

        // convenience for access
        val textBeforeCursor get() = text.substring(0, selectionStart)
        val textAfterCursor get() = text.substring(selectionEnd)
        val selectedText get() = text.substring(selectionStart, selectionEnd)
        val cursor get() = if (selectionStart == selectionEnd) selectionStart else -1

        // composingText should return everything, but RichInputConnection.mComposingText only returns up to cursor
        val composingText get() = if (composingStart == -1 || composingEnd == -1) ""
        else text.substring(composingStart, composingEnd)

        fun reset() {
            batchEdit = 0
            text = ""
            selectionStart = 0
            selectionEnd = 0
            composingStart = -1
            composingEnd = -1
            currentInputType = InputType.TYPE_CLASS_TEXT
            acceptedMimeTypes = null
            currentImeOptions = 0
            currentActionLabel = null
            currentActionId = 0
            editorActions.clear()
            currentPrivateImeOptions = null
            currentPackageName = null
            currentFieldId = 0
            contentCommit = null
            editorMode = EditorMode.NORMAL
            inputFilter = null
            contextMenuActions.clear()
            keyDownCodes.clear()
            dpadMovesCursor = false
            dpadIgnored = false
            shortAnswer = null
            nullSelectedText = false
            nullTextBeforeCursor = false
            callListener = null
            inputViewShown = true
            switchedTo.clear()
            hideRequests = 0
        }
    }

    @Implementation
    fun switchInputMethod(id: String, subtype: InputMethodSubtype?) { switchedTo.add(id) }

    @Implementation
    fun requestHideSelf(flags: Int) { hideRequests++ }

    @Implementation
    fun getCurrentInputEditorInfo() = EditorInfo().apply {
        inputType = currentInputType
        imeOptions = currentImeOptions
        actionLabel = currentActionLabel
        actionId = currentActionId
        privateImeOptions = currentPrivateImeOptions
        packageName = currentPackageName
        fieldId = currentFieldId
        acceptedMimeTypes?.let { androidx.core.view.inputmethod.EditorInfoCompat.setContentMimeTypes(this, it) }
        // anything else?
    }
    @Implementation
    fun getCurrentInputConnection() = ic
    @Implementation
    fun isInputViewShown() = inputViewShown // true by default, otherwise selection updates will do nothing

    // essentially this is the text field we're editing in
    private val ic = object : InputConnection {
        // pretty clear (though this may be slow depending on the editor)
        // bad return value here is likely the cause for that weird bug improved/fixed by fixIncorrectLength
        // the n characters right before the cursor, as Android returns them (not the first n of the field)
        override fun getTextBeforeCursor(p0: Int, p1: Int): CharSequence? {
            callListener?.invoke("getTextBeforeCursor", null)
            if (nullTextBeforeCursor) return null
            return textBeforeCursor.takeLast(shortAnswer?.takeIf { it.first == p0 }?.second ?: p0)
        }
        // pretty clear (though this may be slow depending on the editor)
        override fun getTextAfterCursor(p0: Int, p1: Int): CharSequence { callListener?.invoke("getTextAfterCursor", null); return textAfterCursor.take(shortAnswer?.takeIf { it.first == p0 }?.second ?: p0) }
        // pretty clear
        override fun getSelectedText(p0: Int): CharSequence? {
            callListener?.invoke("getSelectedText", null)
            return if (selectionStart == selectionEnd || nullSelectedText) null else text.substring(selectionStart, selectionEnd)
        }
        // inserts text at cursor (right?), and sets it as composing text
        // this REPLACES currently composing text (even if at a different position)
        // moves the cursor: positive means relative to composing text start, negative means relative to start
        override fun setComposingText(newText: CharSequence, cursor: Int): Boolean {
            callListener?.invoke("setComposingText", newText.toString())
            return when (editorMode) {
                EditorMode.NORMAL -> doSetComposingText(newText, cursor)
                EditorMode.UPPERCASE -> doSetComposingText(newText.toString().uppercase(), cursor)
                EditorMode.IGNORE_COMPOSING -> true // takes nothing, answers as if it did
            }
        }
        private fun doSetComposingText(newText: CharSequence, cursor: Int): Boolean {
            // first remove the composing text if any
            if (composingStart != -1 && composingEnd != -1)
                text = text.substring(0, composingStart) + text.substring(composingEnd)
            else // no composing span active, we should remove selected text
                if (selectionStart != selectionEnd) {
                    text = textBeforeCursor + textAfterCursor
                    selectionEnd = selectionStart
                }
            // then set the new text at old composing start
            // if no composing start, set it at cursor position
            val insertStart = if (composingStart == -1) selectionStart else composingStart
            text = text.substring(0, insertStart) + newText + text.substring(insertStart)
            composingStart = insertStart
            composingEnd = insertStart + newText.length
            // the cursor -1 is not clear in documentation, but
            // "So a value of 1 will always advance you to the position after the full text being inserted"
            // means that 1 must be composingEnd
            selectionStart = if (cursor > 0) composingEnd + cursor - 1
            else -cursor
            selectionEnd = selectionStart
            // todo: this should call InputMethodManager#updateSelection(View, int, int, int, int)
            //  but only after batch edit has ended
            //  this is not used in RichInputMethodManager, but probably ends up in LatinIME.onUpdateSelection
            //  -> DO IT (though it will likely only trigger that belatedSelectionUpdate thing, it might be relevant)
            return true
        }
        override fun setComposingRegion(p0: Int, p1: Int): Boolean {
            callListener?.invoke("setComposingRegion", null)
            println("setComposingRegion, $p0, $p1")
            composingStart = p0
            composingEnd = p1
            return true // never checked
        }
        // sets composing text empty, but doesn't change actual text
        override fun finishComposingText(): Boolean {
            callListener?.invoke("finishComposingText", null)
            composingStart = -1
            composingEnd = -1
            return true // always true
        }
        // as per documentation: "This behaves like calling setComposingText(text, newCursorPosition) then finishComposingText()"
        override fun commitText(p0: CharSequence, p1: Int): Boolean {
            callListener?.invoke("commitText", p0.toString())
            val filtered = inputFilter?.invoke(p0.toString()) ?: p0
            doSetComposingText(if (editorMode == EditorMode.UPPERCASE) filtered.toString().uppercase() else filtered, p1)
            composingStart = -1
            composingEnd = -1
            return true // whether we added the text
        }
        // just tells the text field that we add many updated, and that the editor should not
        // send status updates until batch edit ended (not actually used for this simulation)
        override fun beginBatchEdit(): Boolean {
            callListener?.invoke("beginBatchEdit", null)
            ++batchEdit
            return true // always true
        }
        // end a batch edit, but maybe there are multiple batch edits happening
        override fun endBatchEdit(): Boolean {
            callListener?.invoke("endBatchEdit", null)
            if (batchEdit > 0)
                return --batchEdit == 0
            return false // returns true if there is still a batch edit ongoing
        }
        // should notify about cursor info containing composing text, selection, ...
        // todo: maybe that could be interesting, implement it?
        override fun requestCursorUpdates(p0: Int): Boolean {
            // we call this, but don't have onUpdateCursorAnchorInfo overridden in latinIME, so it does nothing
            // also currently we don't care about the return value
            return false
        }
        override fun setSelection(p0: Int, p1: Int): Boolean {
            callListener?.invoke("setSelection", null)
            selectionStart = p0
            selectionEnd = p1
            // todo: call InputMethodService.onUpdateSelection(int, int, int, int, int, int), but only after batch edit is done!
            return true
        }
        // delete beforeLength before cursor position, and afterLength after cursor position
        // chars, not codepoints or glyphs
        // todo: may delete only one half of a surrogate pair, but this should be avoided by RichInputConnection (maybe throw error)
        override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
            callListener?.invoke("deleteSurroundingText", null)
            // delete only before or after selection
            text = textBeforeCursor.substring(0, textBeforeCursor.length - beforeLength) +
                text.substring(selectionStart, selectionEnd) +
                textAfterCursor.substring(afterLength)

            // if parts of the composing span are deleted, shorten the span (set end to shorter)
            if (selectionStart <= composingStart) {
                composingStart -= beforeLength // is this correct?
                composingEnd -= beforeLength
            } else if (selectionStart <= composingEnd) {
                composingEnd -= beforeLength // is this correct?
            }
            if (selectionEnd <= composingStart) {
                composingStart -= afterLength
                composingEnd -= afterLength
            } else if (selectionEnd <= composingEnd) {
                composingEnd -= afterLength
            }
            // update selection
            selectionStart -= beforeLength
            selectionEnd -= beforeLength
            return true
        }
        override fun sendKeyEvent(p0: KeyEvent): Boolean {
            callListener?.invoke("sendKeyEvent", null)
            if (p0.action != KeyEvent.ACTION_DOWN) return true // only change the text on key down, like RichInputConnection does
            keyDownCodes += p0.keyCode
            if (dpadMovesCursor && (p0.keyCode == KeyEvent.KEYCODE_DPAD_DOWN || p0.keyCode == KeyEvent.KEYCODE_DPAD_UP)) {
                if (dpadIgnored) return true
                val lineStart = text.lastIndexOf('\n', selectionStart - 1) + 1
                val column = selectionStart - lineStart
                val target = if (p0.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    val next = text.indexOf('\n', selectionStart)
                    if (next < 0) text.length else minOf(next + 1 + column, text.indexOf('\n', next + 1).let { if (it < 0) text.length else it })
                } else if (lineStart == 0) 0 else {
                    val previousStart = text.lastIndexOf('\n', lineStart - 2) + 1
                    minOf(previousStart + column, lineStart - 1)
                }
                selectionStart = target; selectionEnd = target
                return true
            }
            if (p0.keyCode == KeyEvent.KEYCODE_DEL) {
                if (selectionEnd == 0) return true // nothing to delete
                if (selectedText.isEmpty()) {
                    text = text.substring(0, selectionStart - 1) + text.substring(selectionEnd)
                    selectionStart -= 1
                } else {
                    text = text.substring(0, selectionStart) + text.substring(selectionEnd)
                }
                selectionEnd = selectionStart
                return true
            }
            val textToAdd = when (p0.keyCode) {
                KeyEvent.KEYCODE_ENTER -> "\n"
                KeyEvent.KEYCODE_DEL -> null
                KeyEvent.KEYCODE_UNKNOWN -> p0.characters
                else -> StringUtils.newSingleCodePointString(p0.unicodeChar)
            }
            if (textToAdd != null && textToAdd.singleOrNull()?.code != 0) {
                text = text.substring(0, selectionStart) + textToAdd + text.substring(selectionEnd)
                selectionStart += textToAdd.length
                selectionEnd = selectionStart
                composingStart = -1
                composingEnd = -1
            }
            return true
        }
        // implementation is only to work with getTextBeforeCursorAndDetectLaggyConnection
        override fun getExtractedText(p0: ExtractedTextRequest?, p1: Int): ExtractedText {
            callListener?.invoke("getExtractedText", null)
            return ExtractedText().also {
                it.startOffset = 0
                it.selectionStart = selectionStart
                it.selectionEnd = selectionEnd
            }
        }
        // only effect is flashing, so whatever...
        override fun commitCorrection(p0: CorrectionInfo?): Boolean { callListener?.invoke("commitCorrection", null); return true }
        // implement only when necessary
        override fun getCursorCapsMode(p0: Int): Int = TODO("Not yet implemented")
        override fun deleteSurroundingTextInCodePoints(p0: Int, p1: Int): Boolean = TODO("Not yet implemented")
        override fun commitCompletion(p0: CompletionInfo?): Boolean = TODO("Not yet implemented")
        override fun performEditorAction(p0: Int): Boolean { ShadowInputMethodService.editorActions.add(p0); return true }
        // stage 82: like a TextView, "select all" selects only; the editor's own callback (onUpdateSelection) is the test's to send
        override fun performContextMenuAction(p0: Int): Boolean {
            contextMenuActions.add(p0)
            if (p0 != android.R.id.selectAll) return false
            selectionStart = 0
            selectionEnd = text.length
            return true
        }
        override fun clearMetaKeyStates(p0: Int): Boolean = TODO("Not yet implemented")
        override fun reportFullscreenMode(p0: Boolean): Boolean = TODO("Not yet implemented")
        override fun performPrivateCommand(p0: String?, p1: Bundle?): Boolean = TODO("Not yet implemented")
        override fun getHandler(): Handler = TODO("Not yet implemented")
        override fun closeConnection() = TODO("Not yet implemented")
        override fun commitContent(p0: InputContentInfo, p1: Int, p2: Bundle?): Boolean =
            contentCommit?.invoke(p0) ?: TODO("Not yet implemented")
    }
}
