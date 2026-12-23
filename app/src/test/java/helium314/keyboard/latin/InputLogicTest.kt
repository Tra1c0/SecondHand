// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.Diagnose
import helium314.keyboard.agent.SpaceAction
import helium314.keyboard.agent.SpaceGesture
import helium314.keyboard.keyboard.internal.LayoutDirective
import helium314.keyboard.agent.RejectedCorrections
import helium314.keyboard.agent.TypoMemory
import dev.agentkeyboard.core.memory.ShortcutBook
import android.os.Handler
import android.os.Message
import android.text.InputType
import android.view.inputmethod.*
import androidx.core.content.edit
import androidx.core.view.isVisible
import helium314.keyboard.ShadowBinaryDictionaryUtils
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowInputMethodService.Companion.composingEnd
import helium314.keyboard.ShadowInputMethodService.Companion.composingStart
import helium314.keyboard.ShadowInputMethodService.Companion.selectedText
import helium314.keyboard.ShadowInputMethodService.Companion.selectionEnd
import helium314.keyboard.ShadowInputMethodService.Companion.selectionStart
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.ShadowFacilitator2.Companion.lastAddedWord
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.inputlogic.SpaceState
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ScriptUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getTimestampFormatter
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.mockito.Mockito
import helium314.keyboard.latin.utils.dpToPx
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLog
import java.util.*
import kotlin.math.min
import kotlin.streams.asSequence
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowLocaleManagerCompat::class,
    ShadowInputMethodManager2::class,
    ShadowInputMethodService::class,
    ShadowKeyboardSwitcher::class,
    ShadowHandler::class,
    ShadowFacilitator2::class,
    ShadowBinaryDictionaryUtils::class, // no native dictionary library (bundled emoji dictionary)
])
class InputLogicTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val settingsValues get() = Settings.getValues()
    private val inputLogic get() = latinIME.mInputLogic
    private val connection: RichInputConnection get() = inputLogic.mConnection
    private val composerReader = InputLogic::class.java.getDeclaredField("mWordComposer").apply { isAccessible = true }
    private val composer get() = composerReader.get(inputLogic) as WordComposer
    private val spaceStateReader = InputLogic::class.java.getDeclaredField("mSpaceState").apply { isAccessible = true }
    private val spaceState get() = spaceStateReader.get(inputLogic) as Int
    private val beforeComposingReader = RichInputConnection::class.java.getDeclaredField("mCommittedTextBeforeComposingText").apply { isAccessible = true }
    private val connectionTextBeforeComposingText get() = (beforeComposingReader.get(connection) as CharSequence).toString()
    private val composingReader = RichInputConnection::class.java.getDeclaredField("mComposingText").apply { isAccessible = true }
    private val connectionComposingText get() = (composingReader.get(connection) as CharSequence).toString()

    private val textBeforeCursor get() = ShadowInputMethodService.textBeforeCursor
    private val textAfterCursor get() = ShadowInputMethodService.textAfterCursor
    private val composingText get() = ShadowInputMethodService.composingText
    private val text get() = ShadowInputMethodService.text
    private val cursor get() = ShadowInputMethodService.cursor
    private var currentInputType get() = ShadowInputMethodService.currentInputType
        set(value) { ShadowInputMethodService.currentInputType = value }

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
    }

    @Test fun inputCode() {
        input('c')
        assertEquals("c", textBeforeCursor)
        assertEquals("c", getTextFromConnection())
        assertEquals("", textAfterCursor)
        assertEquals("c", composingText)
        latinIME.mHandler.onFinishInput()
        assertEquals("", composingText)
    }

    @Test fun delete() {
        setText("hello there ")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there", text)
        assertEquals("there", composingText)
    }

    @Test fun deleteMultiCodepointText() {
        setText("hello there \uD83E\uDF00")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there ", text)
    }

    @Test fun deleteCombinedText() {
        setText("hello there э́")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there ", text)

        setText("hello there H̵̛͕̞̦̰̜͍̰̥̟͆̏͂̌͑́ͅ")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there ", text)
    }

    @Test fun deleteInsideWord() {
        setText("hello you there")
        setCursorPosition(8) // after o in you
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello yu there", text)
        assertEquals("yu", composingText)
    }

    @Test fun insertLetterIntoWord() {
        setText("hello")
        setCursorPosition(3) // after first l
        input('i')
        assertEquals("helilo", getWordAtCursor())
        assertEquals("helilo", getTextFromConnection())
        assertEquals(4, getCursorPosition())
        assertEquals(4, cursor)
        assertEquals("", composingText)
    }

    @Test fun insertLetterIntoWordWithWeirdEditor() {
        currentInputType = 180225 // should not change much, but just to be sure
        setText("hello")
        setCursorPosition(3, weirdTextField = true) // after first l
        input('i')
        assertEquals("helilo", getWordAtCursor())
        assertEquals("helilo", getTextFromConnection())
        assertEquals(4, getCursorPosition())
        assertEquals(4, cursor)
    }

    @Test fun insertLetterIntoOneOfSeveralWords() {
        setText("hello my friend")
        setCursorPosition(7) // between m and y
        input('a')
        assertEquals("may", getWordAtCursor())
        assertEquals("hello may friend", getTextFromConnection())
        assertEquals(8, getCursorPosition())
        assertEquals(8, cursor)
    }

    @Test fun combineHangul() {
        val ko = SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first()
        latinIME.switchToSubtype(ko)
        chainInput("ㅂㄱㅑ")
        assertEquals("ㅂ갸", text)
    }

    @Test fun emojiHangul() {
        val ko = SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first()
        latinIME.switchToSubtype(ko)
        input(0x1F970)
        assertEquals("\uD83E\uDD70", text)
    }

    // todo: make it work, but it might not be that simple because adding is done in combiner
    //  https://github.com/HeliBorg/HeliBoard/issues/214
    @Test fun insertLetterIntoWordHangulFails() {
        if (BuildConfig.BUILD_TYPE == "runTests") return
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first())
        chainInput("ㅛㅎㄹㅎㅕㅛ")
        setCursorPosition(3)
        input('ㄲ') // fails, as expected from the hangul issue when processing the event in onCodeInput
        assertEquals("ㅛㅎㄹㄲ혀ㅛ", getWordAtCursor())
        assertEquals("ㅛㅎㄹㄲ혀ㅛ", getTextFromConnection())
        assertEquals("ㅛㅎㄹㄲ혀ㅛ", textBeforeCursor + textAfterCursor)
        assertEquals(4, getCursorPosition())
        assertEquals(4, cursor)
    }

    // see issue 1447
    @Test fun separatorAfterHangul() {
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first())
        chainInput("ㅛ.")
        assertEquals("ㅛ.", text)
    }

    @Test fun deleteHangulInDebugMode() { // issue 1551, later only happened on phone
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first())
        setText("ㅛㅛ ")
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
    }

    @Test fun separatorUnselectsWord() {
        setText("hello")
        assertEquals("hello", composingText)
        input('.')
        assertEquals("", composingText)
    }

    @Test fun autospace() {
        setText("hello")
        input('.')
        input('a')
        assertEquals("hello.a", textBeforeCursor)
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        setText("hello")
        input('.')
        input('a')
        assertEquals("hello. a", textBeforeCursor)
    }

    @Test fun autospaceButWithTextAfter() {
        setText("hello there")
        setCursorPosition(5) // after hello
        input('.')
        input('a')
        assertEquals("hello.a", textBeforeCursor)
        assertEquals("hello.a there", text)
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        setText("hello there")
        setCursorPosition(5) // after hello
        input('.')
        input('a')
        assertEquals("hello. a", textBeforeCursor)
        assertEquals("hello. a there", text)
    }

    @Test fun noAutospaceInUrlField() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("example.net")
        assertEquals("example. net", text)
        lastAddedWord = ""
        setText("")
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("example.net")
        assertEquals("", lastAddedWord)
        assertEquals("example.net", text)
        assertEquals("example.net", composingText)
    }

    @Test fun noAutospaceInUrlFieldWhenPickingSuggestion() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("exam")
        pickSuggestion("example")
        assertEquals("example", text)
        input('.')
        assertEquals("example.", text)
    }

    @Test fun noAutospaceForDetectedUrl() { // "light" version, should work without url detection
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("http://example.net")
        assertEquals("http://example.net", text)
        assertEquals("http", lastAddedWord)
        assertEquals("example.net", composingText)
    }

    @Test fun noAutospaceForDetectedEmail() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("mail@example.com")
        assertEquals("mail@example.com", text)
        assertEquals("mail@example", lastAddedWord) // todo: do we want this? not really nice, but don't want to be too aggressive with URL detection disabled
        assertEquals("com", composingText) // todo: maybe this should still see the whole address as a single word? or don't be too aggressive?
        setText("")
        lastAddedWord = ""
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("mail@example.com")
        assertEquals("", lastAddedWord)
        assertEquals("mail@example.com", composingText)
    }

    @Test fun urlDetectionThings() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("...h")
        assertEquals("...h", text)
        assertEquals("h", composingText)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("bla..")
        assertEquals("bla..", text)
        assertEquals("", composingText)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("bla.c")
        assertEquals("bla.c", text)
        assertEquals("bla.c", composingText)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        latinIME.prefs().edit { putBoolean(Settings.PREF_SHIFT_REMOVES_AUTOSPACE, true) }
        input("bla")
        input('.')
        functionalKeyPress(KeyCode.SHIFT) // should remove the phantom space (in addition to normal effect)
        input('c')
        assertEquals("bla.c", text)
        assertEquals("bla.c", composingText)
    }

    @Test fun stripSeparatorsBeforeAddingToHistoryWithURLDetection() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("example.com.")
        assertEquals("example.com.", composingText)
        input(' ')
        assertEquals("example.com", lastAddedWord)
    }

    @Test fun dontSelectConsecutiveSeparatorsWithURLDetection() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("bla..")
        assertEquals("", composingText)
        assertEquals("bla..", text)
    }

    @Test fun selectDoesSelect() {
        setText("this is some text")
        setCursorPosition(3, 8)
        assertEquals("s is ", text.substring(3, 8))
    }

    @Test fun noComposingForPasswordFields() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        input('a')
        input('b')
        assertEquals("", composingText)
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        input('.')
        input('c')
        assertEquals("", composingText)
    }

    @Test fun `don't select whole thing as composing word if URL detection disabled`() {
        setText("http://example.com")
        setCursorPosition(13) // between l and e
        assertEquals("example", composingText)
    }

    @Test fun `select whole thing except http(s) as composing word if URL detection enabled and selecting`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setText("http://example.com")
        setCursorPosition(13) // between l and e
        assertEquals("example.com", composingText)
        setText("http://bla.com http://example.com ")
        setCursorPosition(29) // between l and e
        assertEquals("example.com", composingText)
    }

    @Test fun `select whole thing except http(s) as composing word if URL detection enabled and typing`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("http://example.com")
        assertEquals("example.com", composingText)
    }

    @Test fun `don't add partial URL to history`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setText("http:/") // just so lastAddedWord isn't set to http
        chainInput("/bla.com")
        assertEquals("", lastAddedWord)
    }

    @Test fun urlProperlySelected() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        setText("http://example.com/here")
        setCursorPosition(18) // after .com
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE) // delete com
        // todo: do we really want no composing text?
        //  probably not... try not to break composing
        assertEquals("", composingText)
        chainInput("net")
        assertEquals("example.net", composingText)
    }

    @Test fun urlProperlySelectedWhenNotDeletingFullTld() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setText("http://example.com/here")
        setCursorPosition(18) // after .com
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE) // delete om
        // todo: this is a weird difference to deleting the full TLD (see urlProperlySelected)
        //  what do we want here? (probably consistency)
        assertEquals("example.c/here", composingText)
        chainInput("z")
        assertEquals("", composingText) // todo: this is a weird difference to deleting the full TLD
//        assertEquals("example.cz", composingText) // fails, but probably would be better than above
    }

    @Test fun dontCommitPartialUrlBeforeFirstPeriod() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        // type http://bla. -> bla not selected, but clearly url, also means http://bla is committed which we probably don't want
        chainInput("http://bla.")
        assertEquals("bla.", composingText)
    }

    @Test fun `intermediate commits in text field without protocol`() {
        chainInput("bla.")
        assertEquals("bla", lastAddedWord)
        chainInput("com/")
        assertEquals("com", lastAddedWord)
        chainInput("img.jpg")
        assertEquals("img", lastAddedWord)
        assertEquals("jpg", composingText)
    }

    @Test fun `intermediate commit in text field without protocol and with URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("bla.com/img.jpg")
        assertEquals("bla", lastAddedWord)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `only protocol commit in text field with protocol and URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("http://bla.com/img.jpg")
        assertEquals("http", lastAddedWord)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field with protocol`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("http://bla.com/img.jpg")
        assertEquals("http", lastAddedWord) // todo: somehow avoid?
        assertEquals("http://bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field with protocol and URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("http://bla.com/img.jpg")
        assertEquals("http", lastAddedWord) // todo: somehow avoid?
        assertEquals("http://bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field without protocol`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("bla.com/img.jpg")
        assertEquals("", lastAddedWord)
        assertEquals("bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field without protocol and with URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("bla.com/img.jpg")
        assertEquals("", lastAddedWord)
        assertEquals("bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `don't accidentally detect some other text fields as URI`() {
        // see comment in InputLogic.textBeforeCursorMayBeUrlOrSimilar
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE)
        chainInput("Hey,why")
        assertEquals("Hey, why", text)
    }

    @Test fun `URL detection does not trigger on non-words`() {
        // first make sure it works without URL detection
        chainInput("15:50-17")
        assertEquals("15:50-17", text)
        assertEquals("", composingText)
        // then with URL detection
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("15:50-17")
        assertEquals("15:50-17", text)
        assertEquals("", composingText)
    }

    @Test fun `autospace after selecting a suggestion`() {
        pickSuggestion("this")
        input('b')
        assertEquals("this b", text)
        assertEquals("b", composingText)
    }

    @Test fun `autospace works in URL field when input isn't URL`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        pickSuggestion("this")
        input('b')
        assertEquals("this b", text)
        assertEquals("b", composingText)
    }

    // https://github.com/HeliBorg/HeliBoard/issues/215
    // https://github.com/HeliBorg/HeliBoard/issues/229
    @Test fun `autospace works in URL field when input isn't URL, also for multiple suggestions`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        pickSuggestion("this")
        pickSuggestion("is")
        assertEquals("this is", text)
        pickSuggestion("not")
        assertEquals("this is not", text)
        input('c')
        assertEquals("this is not c", text)
        assertEquals("c", composingText)
    }

    @Test fun `emoji is added to dictionary`() {
        // check both text and codepoint input
        chainInput("hello ")
        input(0x1F36D)
        assertEquals(StringUtils.newSingleCodePointString(0x1F36D), lastAddedWord)
        reset()
        chainInput("hello ")
        input("🤗")
        assertEquals("\uD83E\uDD17", lastAddedWord)

        reset()
        chainInput("hello ")
        input("why 🤗 ") // not added because it's not only emoji (input can come from pasting)
        assertEquals("hello", lastAddedWord)
    }

    @Test fun `emoji uses phantom space`() {
        // check both text and codepoint input
        pickSuggestion("hi")
        input("🤗")
        assertEquals("\uD83E\uDD17", lastAddedWord)
        assertEquals("hi \uD83E\uDD17", text)
        reset()
        pickSuggestion("hi")
        input(0x1F36D)
        assertEquals(StringUtils.newSingleCodePointString(0x1F36D), lastAddedWord)
        assertEquals("hi ${StringUtils.newSingleCodePointString(0x1F36D)}", text)
    }

    // https://github.com/HeliBorg/HeliBoard/issues/230
    @Test fun `no autospace after opening quotes`() {
        chainInput("\"Hi\" \"h")
        assertEquals("\"Hi\" \"h", text)
        assertEquals("h", composingText)
        reset()
        chainInput("\"Hi\", \"h")
        assertEquals("\"Hi\", \"h", text)
        assertEquals("h", composingText)
    }

    @Test fun `autospace works in URL field when starting with quotes`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        input("\"")
        pickSuggestion("this")
        input("i")
        assertEquals("\"this i", text)
    }

    @Test fun `double space results in period and space, and delete removes the period`() {
        chainInput("hello")
        input(' ')
        input(' ')
        assertEquals("hello. ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello ", text)
    }

    @Test fun `no weird space inside multi-"`() {
        chainInput("\"\"\"")
        assertEquals("\"\"\"", text)

        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"\"\"")
        assertEquals("\"\"\"", text)
    }

    @Test fun `autospace still happens after "`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"hello\"you")
        assertEquals("\"hello\" you", text)
    }

    @Test fun `autospace still happens after " if next word is in quotes`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"hello\"\"you\"")
        assertEquals("\"hello\" \"you\"", text)
    }

    @Test fun `autospace propagates over "`() {
        input('"')
        pickSuggestion("hello")
        assertEquals(spaceState, SpaceState.PHANTOM) // picking a suggestion sets phantom space state
        chainInput("\"you")
        assertEquals("\"hello\" you", text)
    }

    @Test fun `autospace still happens after " if nex word is in " and after comma`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"hello\",\"you\"")
        assertEquals("\"hello\", \"you\"", text)
    }

    @Test fun `autospace in json editor`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("{\"label\":\"")
        assertEquals("{\"label\": \"", text)
        input('c')
        assertEquals("{\"label\": \"c", text)
    }

    @Test fun `text input and delete`() {
        input("hello")
        assertEquals("hello", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hell", text)

        reset()
        input("hello ")
        assertEquals("hello ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello", text)
    }

    @Test fun `emoji text input and delete`() {
        input("🕵🏼")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", text)

        reset()
        input("\uD83D\uDD75\uD83C\uDFFC")
        input(' ')
        assertEquals("🕵🏼 ", text)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", text)
    }

    // emoRegex update to unicode 16.0 was required, https://github.com/HeliBorg/HeliBoard/issues/1760
    @Test fun `emojis deleted one by one`() {
        chainInput("\uD83E\uDEC6\uD83E\uDEC6\uD83E\uDEC6")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("\uD83E\uDEC6\uD83E\uDEC6", text)
    }

    @Test fun `revert autocorrect on delete`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        assertEquals("hello ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo", text)
        assertTrue(latinIME.mInputLogic.mTypedWordFirst.rejects(0, "hullo", "hello"))

        reset()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        latinIME.prefs().edit { putBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, false) }
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello", text)
    }

    /** The chips of a row that [helium314.keyboard.agent.KeyboardCommands.rowFor] built, or none. */
    private fun chipsOf(view: android.view.View?): List<android.widget.TextView> {
        val group = view as? android.view.ViewGroup ?: return emptyList()
        val row = group.getChildAt(0) as android.view.ViewGroup
        return (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView }
    }

    // review N3: the undo chip takes back only the correction right before the cursor; a cursor move ends it
    @Test fun `correction undo chip ends with a cursor move and never deletes other text`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        val undo = helium314.keyboard.agent.CorrectionUndoChip
        undo.clear()
        fun chip() = chipsOf(undo.createChipView(latinIME, android.widget.FrameLayout(latinIME))).singleOrNull()
        // control: right after the correction the chip takes it back
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        assertEquals("hello ", text)
        chip()!!.performClick()
        handleMessages()
        assertEquals("hullo", text)

        setText("")
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        val shown = chip()!!
        setCursorPosition(2) // the user taps into "hello"
        assertNull(chip(), "no chip after the cursor moved")
        shown.performClick() // the chip still on screen
        handleMessages()
        assertEquals("hello ", text, "no Backspace at the new cursor")
        assertEquals(2, getCursorPosition())
        // an offer that outlived the move (a path that missed it) sends no Backspace either
        undo.offer("hullo", "hello", helium314.keyboard.agent.CorrectionUndoChip.Kind.AUTOCORRECT, latinIME.agentEditorGeneration)
        assertNull(chip(), "nothing to take back here")
        assertEquals("hello ", text)
        undo.clear()
    }

    // stage 115c: the chip of a correction lights up once as it appears, not again when the strip shows it again
    @Test fun `correction undo chip lights up once per correction`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        val undo = helium314.keyboard.agent.CorrectionUndoChip
        undo.clear()
        val saved = undo.flash
        var flashes = 0
        undo.flash = { flashes++ }
        try {
            fun chip() = chipsOf(undo.createChipView(latinIME, android.widget.FrameLayout(latinIME))).singleOrNull()
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            assertNotNull(chip())
            assertNotNull(chip()) // the strip shows the same offer again
            assertEquals(1, flashes)
            setText("")
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            assertNotNull(chip())
            assertEquals(2, flashes, "the next correction lights up again")
        } finally {
            undo.flash = saved
            undo.clear()
        }
    }

    // review of build 62: an offer that ends without a key keeps no words, whichever way it ends (the chip remembers what it lit up)
    @Test fun `an ended correction undo offer keeps no words`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        val undo = helium314.keyboard.agent.CorrectionUndoChip
        fun kept() = undo.javaClass.declaredFields.filter { it.type.simpleName == "Offer" }.onEach { it.isAccessible = true }
            .mapNotNull { field -> field.get(undo)?.let { field.name } }
        fun chip() = chipsOf(undo.createChipView(latinIME, android.widget.FrameLayout(latinIME))).singleOrNull()
        undo.clear()
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        assertNotNull(chip())
        assertTrue(kept().isNotEmpty())
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertNull(chip())
        assertEquals(emptyList(), kept())
    }

    // review N2: an email domain chip completes the domain typed after "@", through the connection's checks
    @Test fun `email domain chip completes the typed domain`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        fun chips() = chipsOf(helium314.keyboard.agent.EmailDomainChips.createChipsView(
            latinIME, android.widget.FrameLayout(latinIME), latinIME.mInputLogic.mConnection))
        fun gmail() = chips().first { it.text.toString() == "@gmail.com" }
        chainInput("max@")
        gmail().performClick()
        handleMessages()
        assertEquals("max@gmail.com", text)
        assertEquals(text.length, getCursorPosition())

        setText("")
        chainInput("max@")
        chips()
        chainInput("gm")
        gmail().performClick()
        handleMessages()
        assertEquals("max@gmail.com", text)
        assertEquals(text.length, getCursorPosition())

        // a chip built before the last keystroke leaves the text alone
        setText("")
        chainInput("max@")
        chips()
        input('g')
        val old = gmail()
        input('m')
        old.performClick()
        handleMessages()
        assertEquals("max@gm", text)
    }

    // fork, stage 75: a swapped-letters correction is made of the info that Suggest creates when the engine did not offer the word
    @Test fun `revert swapped letters autocorrect on delete`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("idr")
        val typedInfo = SuggestedWordInfo("idr", "", 0, 0, null, 0, 0)
        val info = SuggestedWordInfo("dir", "", SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_CORRECTION,
            helium314.keyboard.latin.dictionary.Dictionary.PhonyDictionary("agent_swapped_letters"),
            SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)
        latinIME.mInputLogic.setSuggestedWords(SuggestedWords(ArrayList(listOf(typedInfo, info)), null, typedInfo, false, true, false, 0, 0))
        input(' ')
        assertEquals("dir ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("idr", text)
        assertTrue(latinIME.mInputLogic.mTypedWordFirst.rejects(0, "idr", "dir"))
    }

    // fork, stage 20a
    @Test fun `undone correction is remembered only when switched on and not in incognito`() {
        RejectedCorrections.clear(latinIME)
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo", text)
        assertFalse(RejectedCorrections.contains(latinIME, "hullo", "hello")) // off by default

        reset()
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo", text)
        assertTrue(RejectedCorrections.contains(latinIME, "hullo", "hello"))

        RejectedCorrections.clear(latinIME)
        reset()
        latinIME.prefs().edit {
            putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true)
            putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true)
        }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo", text)
        assertFalse(RejectedCorrections.contains(latinIME, "hullo", "hello"))
        RejectedCorrections.clear(latinIME)
    }

    // fork, stage 20b
    @Test fun `picking another word confirms a typo pair only when learning typos is on`() {
        TypoMemory.clear(latinIME)
        chainInput("nciht")
        pickSuggestion("nicht")
        assertEquals("nicht", text)
        assertEquals(0, TypoMemory.all(latinIME).size)

        reset()
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        chainInput("das nciht")
        pickSuggestion("nicht")
        assertEquals("das nicht", text)
        assertEquals(listOf(TypoMemory.Entry("nciht", "nicht", 1, settingsValues.mLocale.language)), TypoMemory.all(latinIME))
        repeat(2) { chainInput(" das nciht"); pickSuggestion("nicht") }
        assertEquals("nicht", TypoMemory.meantWord(latinIME, "nciht", "das", true)) // learned with the previous word
        TypoMemory.clear(latinIME)
    }

    // fork, stage 48: the word as typed comes first after going back to an automatic correction
    @Test fun `typed word comes first after undoing a correction with backspace and a tap keeps it`() = withSimilarWords("hello", "hull", "hallo") {
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        assertEquals("hello ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo", text)
        // stage 96 (replaces 94): the old word (the typed form, the correction was undone) left, the engine's words in the centre and right
        assertEquals(listOf("hullo", "hello", "hull"), stripSlots())
        assertFalse(inputLogic.mSuggestedWords.mWillAutoCorrect)
        tapSlot(0)
        assertEquals("hullo", text)
        chainInput("x")
        assertEquals("hullo x", text)
    }

    @Test fun `typed word keeps its case after backspace, also in German`() {
        withSimilarWords("Halle", "Halt", locale = Locale.GERMAN) {
            chainInput("Hallo")
            getAutocorrectedWithSpaceAfter("Halle", "Hallo")
            assertEquals("Halle ", text)
            functionalKeyPress(KeyCode.DELETE)
            assertEquals("Hallo", text)
            // stage 96 (replaces 94): the old word left (the typed form, the correction was undone), the correction in the centre
            assertEquals(listOf("Hallo", "Halle", "Halt"), stripSlots())
        }
        reset()
        withSimilarWords("iphone", "phone") {
            chainInput("iPhone")
            getAutocorrectedWithSpaceAfter("iphone", "iPhone")
            assertEquals("iphone ", text)
            functionalKeyPress(KeyCode.DELETE)
            assertEquals("iPhone", text)
            assertEquals("iPhone", stripSlots()[0]) // stage 96: left, with its case
        }
    }

    @Test fun `typed word comes first when the cursor goes back into a corrected word, a tap undoes the correction`() {
        TypoMemory.clear(latinIME)
        latinIME.prefs().edit {
            putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true)
            putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true)
        }
        withSimilarWords("hello", "hull", "hallo") {
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            chainInput("world ")
            assertEquals("hello world ", text)
            setCursorPosition(2) // inside "hello"
            // stage 96 (replaces 94): the old word (the typed form of the correction) left, a similar word in the centre
            assertEquals(listOf("hullo", "hull"), stripSlots().take(2))
            tapSlot(0)
            assertEquals("hullo world ", text)
            assertTrue(RejectedCorrections.contains(latinIME, "hullo", "hello")) // remembered like backspace
            assertEquals(0, TypoMemory.all(latinIME).size) // "hello -> hullo" is not learned as a typo
        }
        RejectedCorrections.clear(latinIME)
    }

    // stage 48 review N1: the field emptied by backspace, the same word typed again without a correction
    @Test fun `a correction of text deleted since is not shown for a new word at the same place`() = withSimilarWords("hello", "hull") {
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        chainInput("there ")
        assertEquals("hello there ", text)
        while (text.isNotEmpty()) functionalKeyPress(KeyCode.DELETE)
        chainInput("hello")
        pickSuggestion("hello") // committed as typed at the old start
        chainInput("x ")
        setCursorPosition(2)
        assertFalse("hullo" in stripSlots())
    }

    @Test fun `a word the cursor goes back to without a correction shows no extra word`() = withSimilarWords("hello", "hull") {
        chainInput("hello world ")
        setCursorPosition(2)
        // stage 96 (owner, replaces 94): the resumed word left, a similar word in the centre
        assertEquals(listOf("hello", "hull", null), stripSlots())
        // a case-only correction ("ok" -> "OK") keeps the typed case at the first slot
        setText("")
        chainInput("ok")
        getAutocorrectedWithSpaceAfter("OK", "ok")
        chainInput("then ")
        assertEquals("OK then ", text)
        setCursorPosition(1)
        assertEquals("ok", stripSlots()[0])
        // another field: corrections of the old one are forgotten
        setText("OK then ")
        setCursorPosition(1)
        assertFalse("ok" in stripSlots())
    }

    // stage 128 (owner, screenshot: "beim schreiben|" and only "können" over the whole strip)
    @Test fun `a picked word stands left of the predictions and a tap on it resumes it`() = withSimilarWords("können", "schreibe", locale = Locale.GERMAN) {
        chainInput("beim schrei")
        pickSuggestion("schreiben")
        assertEquals("beim schreiben", text)
        assertFalse(composer.isComposingWord)
        updateStrip()
        assertTrue(inputLogic.mSuggestedWords.isPrediction)
        assertEquals("schreiben", stripSlots()[0])
        assertEquals("können", stripSlots()[1])
        // the word itself is not written a second time: its alternatives appear
        tapSlot(0)
        assertEquals("beim schreiben", text)
        assertTrue(composer.isComposingWord)
        assertEquals("schreiben", composer.typedWord)
        assertEquals("schreiben", stripSlots()[0])
        pickSuggestion("schreibe")
        assertEquals("beim schreibe", text)
    }

    @Test fun `a prediction beside the picked word is written behind a space`() = withSimilarWords("können", locale = Locale.GERMAN) {
        chainInput("beim schrei")
        pickSuggestion("schreiben")
        updateStrip()
        latinIME.pickSuggestionManually(inputLogic.mSuggestedWords.getInfo(0))
        handleMessages()
        assertEquals("beim schreiben können", text)
        // behind a space, at a separator and with a selection there is no word at the cursor
        input(' ')
        updateStrip()
        assertEquals(listOf(null, "können", null), stripSlots())
    }

    @Test fun `the picked word stands left as a whole, with its hyphen and its marks`() {
        // the part of an address is no word
        for ((word, left) in listOf("E-Mail" to "E-Mail", "scho\u0308n" to "scho\u0308n", "foo.com" to null)) {
            setText("")
            withSimilarWords("schreiben", locale = Locale.GERMAN) {
                chainInput("die ma")
                pickSuggestion(word)
                updateStrip()
                assertEquals("schreiben", stripSlots()[1])
                assertEquals(left, stripSlots()[0])
                if (left != null) {
                    tapSlot(0)
                    assertEquals("die $word", text)
                    // the marks end a word for upstream's resuming: such a word is not taken up again, never only its last letters
                    assertEquals(if (word == "E-Mail") word else "", composer.typedWord)
                }
            }
        }
    }

    // stage 96 (owner): while characters of a word are deleted it stands left as it is; a long press on it puts back the original
    @Test fun `deleting shows the word as it stands left and the long press restores it`() = withSimilarWords("Lösung", locale = Locale.GERMAN) {
        // this rig drops the delayed strip update of a key (handleMessages ignores MSG_UPDATE_SUGGESTION_STRIP), so the test asks
        // for it as the handler would (third CI run: "words []"); the real path is covered by StripCalmLogTest and the device test
        // (fourth run: the synchronous update waits for the suggestion thread, which this rig only runs inside handleMessages, so it
        // came back empty too; the resume of the word at the cursor goes through messages and works here, as in the stage 48 tests)
        fun updateStrip() { latinIME.mHandler.postResumeSuggestions(false); handleMessages() }
        chainInput("löschen")
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        updateStrip()
        assertEquals("lösch", text)
        val shown = inputLogic.mSuggestedWords
        assertEquals("lösch", stripSlots()[0], "words " + (0 until shown.size()).map { shown.getWord(it) } + " style " + shown.mInputStyle
            + " auto " + shown.mWillAutoCorrect + " composing " + composingText)
        assertFalse(latinIME.restoreWordBeforeDelete("lösche")) // only the word as it stands
        assertTrue(latinIME.canRestoreWordBeforeDelete("lösch"))
        assertTrue(latinIME.restoreWordBeforeDelete("lösch"))
        handleMessages()
        checkConnectionConsistency()
        assertEquals("löschen", text)
        assertEquals("löschen", composingText)
        assertFalse(latinIME.canRestoreWordBeforeDelete("löschen")) // put back once
        // the word stays in editing: deleting starts anew from "löschen", another key ends it
        functionalKeyPress(KeyCode.DELETE)
        updateStrip()
        assertEquals("lösche", stripSlots()[0])
        assertTrue(latinIME.canRestoreWordBeforeDelete("lösche"))
        chainInput("t")
        assertEquals("löschet", text)
        assertFalse(latinIME.canRestoreWordBeforeDelete("löschet"))
    }

    // stage 48 (b): where automatic capitals come from
    @Test fun `automatic capitals only at sentence starts, not after a picked word, an emoji, a URL or abbreviations`() {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        fun capsAfter(before: String): Boolean {
            setText(before)
            return inputLogic.getCurrentAutoCapsState(settingsValues) and android.text.TextUtils.CAP_MODE_SENTENCES != 0
        }
        assertTrue(capsAfter(""))
        assertTrue(capsAfter("Hallo. "))
        assertTrue(capsAfter("Hallo!\n")) // new paragraph
        assertFalse(capsAfter("hallo "))
        assertFalse(capsAfter("Hallo 😀 "))
        assertFalse(capsAfter("siehe www.example.com "))
        assertFalse(capsAfter("Das ist z.B. "))
        assertFalse(capsAfter("It costs approx. ")) // stage 48: capitalized before (English keyboard here)
        assertFalse(capsAfter("Das ist z. B. ")) // stage 48: capitalized before
        // after a picked suggestion with the automatic space
        setText("Ich sage ")
        chainInput("hallo")
        pickSuggestion("hallo")
        assertEquals(SpaceState.PHANTOM, spaceState)
        assertEquals(0, inputLogic.getCurrentAutoCapsState(settingsValues) and android.text.TextUtils.CAP_MODE_SENTENCES)
        // switched off: never
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CAP, false) }
        assertFalse(capsAfter("Hallo. "))
    }

    @Test fun `a field asking for capital words gets them at every word, as the app requests`() {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        setText("max ")
        assertTrue(inputLogic.getCurrentAutoCapsState(settingsValues) and android.text.TextUtils.CAP_MODE_WORDS != 0)
    }

    // fork, stage 49: corrections made later anywhere in the field
    private val fieldMemory = helium314.keyboard.agent.FieldCorrectionMemory

    /** Stage 49: the only real words (dictionary or own words) while set; LatinIME sets its own facilitator per field. */
    private var realWordsOnly: Set<String>? = null

    private fun installRealWords() {
        val words = realWordsOnly ?: return
        val real = inputLogic.mDictionaryFacilitator
        inputLogic.mDictionaryFacilitator = java.lang.reflect.Proxy.newProxyInstance(DictionaryFacilitator::class.java.classLoader,
            arrayOf(DictionaryFacilitator::class.java)) { _, method, args ->
            if (method.name == "isValidSpellingWord") (args!![0] as String) in words
            else method.invoke(real, *(args ?: emptyArray()))
        } as DictionaryFacilitator
    }

    /** The engine with [words] as the only real words, learning typos switched on (or not with [learn] false). */
    private fun withRealWords(vararg words: String, learn: Boolean = true, body: () -> Unit) {
        fieldMemory.clear(latinIME)
        TypoMemory.clear(latinIME)
        if (learn) latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        realWordsOnly = words.toSet()
        setText("")
        try { body() } finally {
            realWordsOnly = null
            fieldMemory.clear(latinIME)
            TypoMemory.clear(latinIME)
            RejectedCorrections.clear(latinIME)
        }
    }

    private fun fieldEntries() = fieldMemory.all(latinIME).map { Triple(it.typed, it.meant, it.learned) }

    /** Cursor behind the letter at [index], delete it, type [replacement]. */
    private fun replaceLetter(index: Int, replacement: Char) {
        setCursorPosition(index + 1)
        functionalKeyPress(KeyCode.DELETE)
        input(replacement)
    }

    @Test fun `stage 49 a typo fixed five words later becomes a candidate, the second time at another place it is learned`() =
        withRealWords("ein", "Haus", "und", "dann", "noch", "mehr", "Text") {
            chainInput("ein Hsus und dann noch mehr Text ")
            replaceLetter(5, 'a') // "Hsus" -> "Haus"
            assertEquals("ein Haus und dann noch mehr Text ", text)
            assertEquals(emptyList(), fieldEntries()) // the cursor is still in the word
            setCursorPosition(text.length)
            assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
            assertNull(TypoMemory.meantWord(latinIME, "Hsus", null, false), "a candidate does not correct")
            // back to "Hsus" (a revision) and the same fix at the same place again: still a candidate
            replaceLetter(5, 's'); setCursorPosition(text.length)
            replaceLetter(5, 'a'); setCursorPosition(text.length)
            assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
            // another field: learned
            setText("")
            chainInput("Hsus ")
            replaceLetter(1, 'a')
            setCursorPosition(text.length)
            assertEquals("Haus ", text)
            assertEquals(listOf(Triple("hsus", "Haus", true)), fieldEntries())
            assertEquals("Haus", TypoMemory.meantWord(latinIME, "hsus", null, false))
            assertNull(TypoMemory.meantWord(latinIME, "hsus", null, true), "never for a typed form that is a word")
        }

    @Test fun `stage 49 a typo fixed after backspacing over spaces counts`() = withRealWords("ein", "Haus", "und") {
        chainInput("ein Hsus und ")
        repeat(7) { functionalKeyPress(KeyCode.DELETE) } // " und " and "us"
        assertEquals("ein Hs", text)
        functionalKeyPress(KeyCode.DELETE)
        chainInput("aus ")
        assertEquals("ein Haus ", text)
        assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
    }

    @Test fun `stage 49 a typo fixed by picking a suggestion in the word counts, also for a picked word`() =
        withRealWords("ein", "Haus", "und", "dann") {
            chainInput("ein Hsus und dann")
            setCursorPosition(6)
            pickSuggestion("Haus")
            assertEquals("ein Haus und dann", text)
            assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
            // a word committed by a pick, fixed later in another field: learned
            setText("")
            chainInput("Hsus")
            pickSuggestion("Hsus")
            chainInput("und dann ")
            assertEquals("Hsus und dann ", text)
            replaceLetter(1, 'a')
            setCursorPosition(text.length)
            assertEquals(listOf(Triple("hsus", "Haus", true)), fieldEntries())
        }

    @Test fun `stage 49 revisions are never learned`() = withRealWords("das", "dass", "ein", "Haus", "und", "am", "Montag", "Freitag") {
        chainInput("das ist ")
        setCursorPosition(3)
        chainInput("s")
        setCursorPosition(text.length)
        assertEquals("dass ist ", text)
        // a real word to another one
        setText("am Montag ")
        setCursorPosition(9)
        repeat(6) { functionalKeyPress(KeyCode.DELETE) }
        chainInput("Freitag")
        setCursorPosition(text.length)
        assertEquals("am Freitag ", text)
        // select and type over
        setText("")
        chainInput("ein Hsus und ")
        setCursorPosition(4, 8)
        chainInput("Haus")
        setCursorPosition(text.length)
        assertEquals("ein Haus und ", text)
        assertEquals(emptyList(), fieldEntries())
    }

    @Test fun `stage 49 changing an automatic correction back later remembers it from the first time`() =
        withRealWords("hello", "world", "and", "more") {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT) // autocorrect needs the flag
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            chainInput("world and more ")
            assertEquals("hello world and more ", text)
            replaceLetter(1, 'u') // "hello" -> "hullo"
            setCursorPosition(text.length)
            assertEquals("hullo world and more ", text)
            assertTrue(RejectedCorrections.contains(latinIME, "hullo", "hello"))
            assertEquals(emptyList(), fieldEntries(), "hello -> hullo is no typo fix")
        }

    // fork, stage 107b (owner: "Korrektur → Leerzeichen → nächstes Wort angefangen → zurück → Wort geändert" counts as taken back)
    @Test fun `stage 107b a later change of an automatic correction to another word counts as taken back`() =
        withRealWords("hello", "hells", "world") {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT) // autocorrect needs the flag
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            chainInput("wo") // the next word half typed
            repeat(2) { functionalKeyPress(KeyCode.DELETE) } // deleted again
            assertEquals("hello ", text)
            replaceLetter(4, 's') // back into the corrected word: "hello" -> "hells"
            setCursorPosition(text.length)
            assertEquals("hells ", text)
            assertEquals(1.0, RejectedCorrections.weights(latinIME, "hullo", "hello")!!.rejected, 1e-6)
            assertTrue(RejectedCorrections.contains(latinIME, "hullo", "hello")) // kept once at most, taken back once: held back
            // the third word is a hint for the typed one, like a late typo fix (a candidate until seen at another place)
            assertEquals(listOf(Triple("hullo", "hells", false)), fieldEntries())
        }

    @Test fun `stage 107 a correction left standing is one confirmation and one rejection after several does not tip it`() =
        withRealWords("hello", "world", "and") {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            chainInput("world and ")
            assertEquals("hello world and ", text)
            assertEquals(1.0, RejectedCorrections.weights(latinIME, "hullo", "hello")!!.confirmed, 1e-6)
            assertFalse(RejectedCorrections.contains(latinIME, "hullo", "hello"))
            // two more kept, then one Backspace right after the correction: three confirmations outweigh one rejection
            repeat(2) { RejectedCorrections.confirm(latinIME, "hullo", "hello", settingsValues) }
            chainInput("hullo")
            getAutocorrectedWithSpaceAfter("hello", "hullo")
            functionalKeyPress(KeyCode.DELETE)
            assertEquals("hello world and hullo", text)
            val w = RejectedCorrections.weights(latinIME, "hullo", "hello")!!
            assertEquals(1.0, w.rejected, 1e-6)
            assertFalse(RejectedCorrections.contains(latinIME, "hullo", "hello"), "${w.confirmed} kept, 1 taken back")
            // the field watcher seeing the same undo again right after counts nothing more
            RejectedCorrections.remember(latinIME, "hullo", "hello", settingsValues)
            assertEquals(1.0, RejectedCorrections.weights(latinIME, "hullo", "hello")!!.rejected, 1e-6)
            // a second rejection later tips it
            val clock = RejectedCorrections.clock
            RejectedCorrections.clock = { System.currentTimeMillis() + 2 * RejectedCorrections.SAME_REJECTION_MILLIS }
            try {
                RejectedCorrections.remember(latinIME, "hullo", "hello", settingsValues)
                assertTrue(RejectedCorrections.contains(latinIME, "hullo", "hello"))
            } finally { RejectedCorrections.clock = clock }
        }

    @Test fun `stage 49 nothing is kept in password fields, incognito, while paused or with learning off`() {
        fun fixTypo() {
            chainInput("ein Hsus und ")
            replaceLetter(5, 'a')
            setCursorPosition(text.length)
            assertEquals("ein Haus und ", text)
        }
        withRealWords("ein", "Haus", "und", learn = false) { fixTypo(); assertEquals(emptyList(), fieldEntries()) }
        withRealWords("ein", "Haus", "und") {
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            fixTypo()
            assertEquals(emptyList(), fieldEntries())
        }
        currentInputType = InputType.TYPE_CLASS_TEXT
        withRealWords("ein", "Haus", "und") {
            latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
            setText("")
            fixTypo()
            assertEquals(emptyList(), fieldEntries())
        }
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
        withRealWords("ein", "Haus", "und") {
            latinIME.prefs().edit { putBoolean(AgentPreferences.LEARNING_PAUSED, true) }
            setText("")
            fixTypo()
            assertEquals(emptyList(), fieldEntries())
            // allowed again: the same fix becomes a candidate
            latinIME.prefs().edit { putBoolean(AgentPreferences.LEARNING_PAUSED, false) }
            setText("")
            fixTypo()
            assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
        }
    }

    /** The app itself replaces the field with [newText] and the cursor at [cursorAt], no keyboard input involved. */
    private fun appChangesText(newText: String, cursorAt: Int = newText.length) {
        val oldStart = selectionStart
        val oldEnd = selectionEnd
        ShadowInputMethodService.text = newText
        selectionStart = cursorAt
        selectionEnd = cursorAt
        composingStart = -1
        composingEnd = -1
        latinIME.onUpdateSelection(oldStart, oldEnd, cursorAt, cursorAt, -1, -1)
        handleMessages()
    }

    // stage 49 review M1
    @Test fun `stage 49 a reference is never taken inside a composing word`() = withRealWords("ein", "Bahnhof") {
        chainInput("ein Bahnhpf")
        setCursorPosition(9) // tapped into the composing word: no reference with the half-typed word
        setCursorPosition(11)
        repeat(2) { functionalKeyPress(KeyCode.DELETE) }
        chainInput("of ")
        assertEquals("ein Bahnhof ", text)
        assertEquals(emptyList(), fieldEntries())
    }

    @Test fun `stage 49 finishing a word later is a completion, not a typo`() = withRealWords("ein", "Bahnhof", "und", "Haus") {
        chainInput("ein Bahnho und ")
        setCursorPosition(10)
        input('f')
        setCursorPosition(text.length)
        assertEquals("ein Bahnhof und ", text)
        setText("")
        chainInput("ein Hau und ")
        setCursorPosition(7)
        input('s')
        setCursorPosition(text.length)
        assertEquals("ein Haus und ", text)
        assertEquals(emptyList(), fieldEntries())
    }

    @Test fun `stage 49 the keyboard's own automatic correction is no correction of the user`() = withRealWords("ein", "Haus") {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT) // autocorrect needs the flag
        appChangesText("ein Hsus") // a draft the app restored
        setCursorPosition(6) // reference with "Hsus", the word is resumed
        setCursorPosition(8)
        getAutocorrectedWithSpaceAfter("Haus", "Hsus")
        assertEquals("ein Haus ", text)
        assertEquals(emptyList(), fieldEntries())
    }

    // stage 49 review M2
    @Test fun `stage 49 a slow connection reads nothing and learns nothing`() = withRealWords("ein", "Haus", "und") {
        val slow = RichInputConnection::class.java.getDeclaredField("mLastSlowInputConnectionTime").apply { isAccessible = true }
        chainInput("ein Hsus und ")
        // slow until the end of this step: each fast call of the connection shortens the slow state by 5 min
        slow.setLong(connection, android.os.SystemClock.uptimeMillis() + java.util.concurrent.TimeUnit.DAYS.toMillis(1))
        assertTrue(connection.hasSlowInputConnection())
        replaceLetter(5, 'a')
        setCursorPosition(text.length)
        assertEquals("ein Haus und ", text)
        assertTrue(connection.hasSlowInputConnection())
        assertEquals(emptyList(), fieldEntries())
        // fast again: the next fix counts
        slow.setLong(connection, -java.util.concurrent.TimeUnit.MINUTES.toMillis(10))
        setCursorPosition(text.length)
        chainInput("Hsus ")
        replaceLetter(14, 'a')
        setCursorPosition(text.length)
        assertEquals("ein Haus und Haus ", text)
        assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
    }

    // stage 49 review N1
    @Test fun `stage 49 changes made by the app or by undo are not the user's corrections`() = withRealWords("Max", "und", "dann", "ein", "Haus") {
        chainInput("Mx und dann ")
        setCursorPosition(3)
        setCursorPosition(text.length) // reference "Mx und dann "
        appChangesText("Max und dann ") // the app's own autocorrect or autofill
        chainInput("mehr ")
        setCursorPosition(text.length)
        assertEquals("Max und dann mehr ", text)
        assertEquals(emptyList(), fieldEntries())
        // undo: the app restores or changes text, the reference is dropped
        setText("")
        chainInput("ein Hsus und ")
        replaceLetter(5, 'a')
        functionalKeyPress(KeyCode.UNDO)
        setCursorPosition(text.length)
        assertEquals(emptyList(), fieldEntries())
        // the same fix without undo counts
        setText("")
        chainInput("ein Hsus und ")
        replaceLetter(5, 'a')
        setCursorPosition(text.length)
        assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
    }

    // stage 49 review N3
    @Test fun `stage 49 a field emptied by the app starts a new message`() = withRealWords("ein", "Haus") {
        chainInput("ein Hsus ")
        replaceLetter(5, 'a')
        setCursorPosition(text.length)
        assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
        appChangesText("") // sent: the messenger empties the field, no new field starts
        chainInput("ein Hsus ")
        replaceLetter(5, 'a')
        setCursorPosition(text.length)
        assertEquals("ein Haus ", text)
        assertEquals(listOf(Triple("hsus", "Haus", true)), fieldEntries(), "the same position in the next message is another place")
    }

    /** Space bar swipe by [steps] characters, as the touch handling reports it. */
    private fun spaceSwipe(steps: Int) {
        latinIME.mKeyboardActionListener.onSpaceSwipe(if (steps < 0) SpaceGesture.SWIPE_LEFT else SpaceGesture.SWIPE_RIGHT, steps)
        handleMessages()
    }

    // stage 49 second review, finding 1: the keyboard's own cursor moves are checkpoints too
    @Test fun `stage 49 a typo fixed after swiping back with the space bar counts, the app's change does not`() =
        withRealWords("ein", "Haus", "und", "dann", "mehr") {
            chainInput("ein Hsus und dann ")
            spaceSwipe(-12)
            assertEquals(6, cursor)
            functionalKeyPress(KeyCode.DELETE)
            input('a')
            assertEquals("ein Haus und dann ", text)
            spaceSwipe(12)
            assertEquals(18, cursor)
            chainInput("mehr ")
            assertEquals("ein Haus und dann mehr ", text)
            assertEquals(listOf(Triple("hsus", "Haus", false)), fieldEntries())
            // the app changes the word while the cursor is there after a swipe: not the user's correction
            fieldMemory.clear(latinIME)
            setText("")
            chainInput("ein Hsus und dann ")
            spaceSwipe(-12)
            appChangesText("ein Haus und dann ", 6)
            spaceSwipe(12)
            chainInput("mehr ")
            assertEquals("ein Haus und dann mehr ", text)
            assertEquals(emptyList(), fieldEntries())
        }

    // stage 49 second review, finding 5: undo of a hardware keyboard lets the app change the text
    @Test fun `stage 49 hardware ctrl z drops the reference`() = withRealWords("ein", "Haus", "und") {
        chainInput("ein Hsus und ")
        setCursorPosition(6)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ein Hus und ", text)
        val z = android.view.KeyEvent(0L, 0L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_Z, 0,
            android.view.KeyEvent.META_CTRL_ON or android.view.KeyEvent.META_CTRL_LEFT_ON)
        latinIME.mKeyboardActionListener.onKeyDown(android.view.KeyEvent.KEYCODE_Z, z)
        handleMessages()
        appChangesText("ein Haus und ") // the app's undo history, not the user's typing
        setCursorPosition(text.length)
        assertEquals(emptyList(), fieldEntries())
    }

    private var suggestionThread = false

    /**
     * Runs the real suggestion pipeline (InputLogic, Suggest, the suggestion thread) with [similar]
     * as the dictionary's answer for every word, on a stand-in keyboard.
     */
    private fun withSimilarWords(vararg similar: String, locale: Locale = Locale.ENGLISH, body: () -> Unit) {
        val field = Suggest::class.java.getDeclaredField("mDictionaryFacilitator").apply { isAccessible = true }
        val real = field.get(inputLogic.mSuggest) as DictionaryFacilitator
        val stub = java.lang.reflect.Proxy.newProxyInstance(DictionaryFacilitator::class.java.classLoader,
            arrayOf(DictionaryFacilitator::class.java)) { _, method, args ->
            if (method.name == "getSuggestionResults")
                suggestionResults(similar.mapIndexed { i, word -> suggestion(word, 600000 - i * 1000, locale) })
            else method.invoke(real, *(args ?: emptyArray()))
        } as DictionaryFacilitator
        inputLogic.mSuggest = Suggest(stub)
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT) // autocorrect needs the flag
        testKeyboard = helium314.keyboard.keyboard.Keyboard(helium314.keyboard.keyboard.internal.KeyboardParams().apply {
            GRID_HEIGHT = 1; GRID_WIDTH = 1
            mId = helium314.keyboard.keyboard.KeyboardLayoutSet.getFakeKeyboardId(helium314.keyboard.keyboard.KeyboardElement.ALPHABET)
        })
        suggestionThread = true
        try { body() } finally {
            suggestionThread = false
            testKeyboard = null
            inputLogic.mSuggest = Suggest(real)
        }
    }

    /** The delayed update of the strip that [handleMessages] drops, with the suggestion thread answering while the main thread waits. */
    private fun updateStrip() {
        val suggestions = kotlin.concurrent.thread {
            val end = System.nanoTime() + 5_000_000_000
            while (messages.isEmpty() && System.nanoTime() < end) Thread.sleep(1)
            dispatch(messages.removeAt(0))
        }
        inputLogic.performUpdateSuggestionStripSync(settingsValues, SuggestedWords.INPUT_STYLE_NONE)
        suggestions.join()
        handleMessages()
    }

    /** The words in the three strip slots, start side first, as `SuggestionStripLayoutHelper` places them. */
    private fun stripSlots(words: SuggestedWords = inputLogic.mSuggestedWords): List<String?> {
        val helper = Class.forName("helium314.keyboard.latin.suggestions.SuggestionStripLayoutHelper") // package-private
        val omit = helper.getDeclaredMethod("shouldOmitTypedWord", Int::class.java, Boolean::class.java, Boolean::class.java)
            .apply { isAccessible = true }.invoke(null, words.mInputStyle, false, true) as Boolean
        val position = helper.getDeclaredMethod("getPositionInSuggestionStrip", Int::class.java, Boolean::class.java,
            Boolean::class.java, Int::class.java, Int::class.java).apply { isAccessible = true }
        val slots = arrayOfNulls<String>(3)
        for (i in 0 until words.size()) {
            val slot = position.invoke(null, i, words.mWillAutoCorrect, omit, 1, 0) as Int
            if (slot in 0..2 && slots[slot] == null) slots[slot] = words.getWord(i)
        }
        return slots.toList()
    }

    /** A tap on the strip slot, with the word's real info like `SuggestionStripView.onClick`. */
    private fun tapSlot(slot: Int) {
        val words = inputLogic.mSuggestedWords
        val word = stripSlots(words)[slot]!!
        latinIME.pickSuggestionManually(words.getInfo((0 until words.size()).first { words.getWord(it) == word && it > 0 }))
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `remove glide typing word on delete`() {
        glideTypingInput("hello")
        assertEquals("hello", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", text)

        // todo: now we want some way to disable delete-all on backspace, either per setting or something else
        //  need to avoid getting into the mWordComposer.isBatchMode() part of handleBackspaceEvent
    }

    @Test fun timestamp() {
        chainInput("hello")
        functionalKeyPress(KeyCode.TIMESTAMP)
        assertEquals(Calendar.getInstance().time.time.toDouble(),
            getTimestampFormatter(latinIME).parse(text.substring(5))!!.time.toDouble(), 1000.0)
    }

    @Test fun inlineEmojiSearchStart() {
        assertEquals(true, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, ' '.code, settingsValues))
        assertEquals(false, InputLogic.isStartOfInlineEmojiSearch(' '.code, ':'.code, ' '.code, settingsValues))
        assertEquals(true, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, '.'.code, settingsValues))
        assertEquals(true, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, "🌍".codePoints().asSequence().last(), settingsValues))
        assertEquals(false, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, 't'.code, settingsValues))
        assertEquals(false, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, '3'.code, settingsValues))
    }

    @Test fun inlineEmojiSearchString() {
        assertEquals("test", InputLogic.getInlineEmojiSearchString(":test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString("test"))
        assertEquals("test", InputLogic.getInlineEmojiSearchString(" :test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString("t:test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString("6:test"))
        assertEquals("test", InputLogic.getInlineEmojiSearchString("🌍:test"))
        assertEquals("test", InputLogic.getInlineEmojiSearchString(",:test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString(":test\nt"))
        assertEquals("/48", InputLogic.getInlineEmojiSearchString("2606:127.0.0.1::/48")) // do we want this?
    }

    @Test fun moveCursorHorizontally() {
        chainInput("hello")
        assertEquals(5, cursor)
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_LEFT, -2)
        assertEquals(3, cursor)
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_LEFT, -5)
        assertEquals(0, cursor)
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_LEFT, -1)
        assertEquals(0, cursor)
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_RIGHT, 3)
        assertEquals(3, cursor)
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_RIGHT, 3)
        assertEquals(5, cursor)
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_RIGHT, 1)
        assertEquals(5, cursor)
    }

    // ------- stage 87: cursor trackpad on the real listener (KeyboardActionListenerImpl.onCursorTrack) -------

    private var trackTime = 10_000L

    /**
     * One finger on the space or delete key, as PointerTracker feeds it: a new touch, then the distance from
     * the touch-down point in px at 8 ms intervals along a straight line at [dps] dp/s, then (when [lift]) the end.
     * [from] continues a drag: the line starts at that distance. Returns the last answer.
     */
    private val trackTokens = HashMap<Int, Long>()

    private fun trackDrag(code: Int, dxDp: Double, dyDp: Double, dps: Double = 60.0, from: Pair<Double, Double>? = null, lift: Boolean = true, pointer: Int = 0,
                          listener: helium314.keyboard.keyboard.KeyboardActionListener = latinIME.mKeyboardActionListener): Int {
        val density = latinIME.resources.displayMetrics.density
        if (from == null) trackTokens[pointer] = ++trackTime // a new touch of this finger (the token is its down time)
        val token = trackTokens[pointer] ?: 0L
        val x0 = from?.first ?: 0.0
        val y0 = from?.second ?: 0.0
        val length = Math.hypot(dxDp - x0, dyDp - y0)
        val n = Math.ceil(length / dps * 1000 / 8).toInt().coerceAtLeast(1)
        var answer = helium314.keyboard.keyboard.KeyboardActionListener.TRACK_OFF
        for (i in 1..n) {
            trackTime += 8
            val x = x0 + (dxDp - x0) * i / n
            val y = y0 + (dyDp - y0) * i / n
            answer = listener.onCursorTrack(pointer, code, Math.round(x * density).toInt(), Math.round(y * density).toInt(), trackTime, token)
            handleMessages()
            if (answer == helium314.keyboard.keyboard.KeyboardActionListener.TRACK_OFF) break
        }
        if (lift) { listener.onCursorTrackEnd(pointer); handleMessages() }
        return answer
    }

    private fun spaceTrack(dx: Double, dy: Double, dps: Double = 60.0) = trackDrag(Constants.CODE_SPACE, dx, dy, dps)

    private val TRACK_OFF = helium314.keyboard.keyboard.KeyboardActionListener.TRACK_OFF
    private val TRACK_PENDING = helium314.keyboard.keyboard.KeyboardActionListener.TRACK_PENDING
    private val TRACK_ACTIVE = helium314.keyboard.keyboard.KeyboardActionListener.TRACK_ACTIVE
    private val TRACK_REFUSED_DRAG = helium314.keyboard.keyboard.KeyboardActionListener.TRACK_REFUSED_DRAG

    @Test fun cursor87SpaceSwipeRightMovesThreeClusters() {
        setText("hello world foo")
        setCursorPosition(0)
        assertEquals(TRACK_ACTIVE, spaceTrack(42.0, 0.0)) // 3 steps of 13 dp, a little over
        assertEquals(3, cursor)
        assertEquals("hello world foo", text)
    }

    @Test fun cursor87SpaceSwipeLeftOverAnEmojiAndAccentMovesWholeClusters() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) } // an emoji next to a letter is a word edge: not what is tested here
        setText("a\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67e\u0301")
        assertEquals(TRACK_ACTIVE, spaceTrack(-30.0, 0.0)) // two clusters: the accent cluster (2 chars) and the family (8 chars)
        assertEquals(1, cursor)
    }

    @Test fun cursor87SpaceSwipeDownSendsDpadDownAndUpSendsDpadUp() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText("one\ntwo\nthree")
        setCursorPosition(4)
        spaceTrack(0.0, 30.0)
        assertEquals(listOf(android.view.KeyEvent.KEYCODE_DPAD_DOWN), ShadowInputMethodService.keyDownCodes)
        ShadowInputMethodService.keyDownCodes.clear()
        // 2 lines up asked for; this editor never answers (its cursor stays), so after one arrow the track knows the end and sends no more
        spaceTrack(0.0, -60.0)
        assertEquals(listOf(android.view.KeyEvent.KEYCODE_DPAD_UP), ShadowInputMethodService.keyDownCodes)
    }

    @Test fun cursor87OneDragMovesSidewaysThenDownWithoutLifting() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText("abc abc abc\nabc abc abc")
        setCursorPosition(11)
        val listener = latinIME.mKeyboardActionListener
        trackDrag(Constants.CODE_SPACE, -42.0, 0.0, lift = false) // 3 characters left
        assertEquals(8, cursor)
        trackDrag(Constants.CODE_SPACE, -42.0, 40.0, from = -42.0 to 0.0, lift = false)
        assertEquals(listOf(android.view.KeyEvent.KEYCODE_DPAD_DOWN), ShadowInputMethodService.keyDownCodes) // the 2-D switch, one line
        listener.onCursorTrackEnd(0)
    }

    @Test fun cursor87WordEdgeCostsALittleMoreTravelAndNeverSnaps() {
        setText("Hallo Welt")
        // 4 steps land at the start of "Welt" (an edge); the fifth then needs 35 % of a step more: 65 dp would give it, 67 dp not
        spaceTrack(-67.0, 0.0)
        assertEquals(6, cursor)
        setText("Hallo Welt")
        spaceTrack(-74.0, 0.0)
        assertEquals(5, cursor) // freely movable: it does move on, one step at a time
        // the same path with magnetism 0: the fifth step comes at 65 dp
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt")
        spaceTrack(-67.0, 0.0)
        assertEquals(5, cursor)
    }

    @Test fun cursor87LegacyModeGivesBackTheOldBehavior() {
        latinIME.prefs().edit { putBoolean(AgentPreferences.CURSOR_TRACKPAD, false) }
        setText("hello")
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        assertEquals(5, cursor) // nothing moved here: the old steps come from PointerTracker (onSpaceSwipe), tested in CursorGestureTrackerTest
        assertEquals(TRACK_OFF, trackDrag(KeyCode.DELETE, -42.0, 0.0))
        // and the old step path itself is as before
        latinIME.mKeyboardActionListener.onSpaceSwipe(SpaceGesture.SWIPE_LEFT, -2)
        assertEquals(3, cursor)
    }

    @Test fun cursor87ASwipeBoundToAnotherActionKeepsItsAction() {
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.SWITCH_LANGUAGE)
        setText("hello")
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        // a vertical swipe with an action of its own keeps it too (stage 87c: it only has to START vertically; a sideways start is the trackpad)
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.MOVE_CURSOR)
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.UNDO)
        assertEquals(TRACK_OFF, spaceTrack(0.0, -42.0))
        assertEquals(TRACK_ACTIVE, spaceTrack(-42.0, 0.0))
        // the delete slider does not depend on the space bar
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -20.0, 0.0))
    }

    @Test fun cursor87WithASelectionTheTrackpadCollapsesItAndMovesOn() { // stage 87c: before, a selection kept the old swipe (this expectation is the one that changed)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("hello world")
        setCursorPosition(2, 5)
        assertEquals(TRACK_ACTIVE, spaceTrack(-30.0, 0.0)) // left: to the start of the selection, then two clusters on
        assertEquals("hello world", text)
        assertEquals(0, cursor)
    }

    // ------- stage 87b: what the trackpad decided is counted (numbers, enum names and flags; never a text) -------

    private fun trackSnapshot() = helium314.keyboard.agent.CursorTrackCounters.shared.snapshot()
    private fun trackCard() = Diagnose.trackpad(latinIME, latinIME.prefs(), trackSnapshot())
    private fun trackRow(label: Int) = trackCard().rows.first { it.label == latinIME.getString(label) }.value

    @Test fun cursor87bAClaimedSpaceSwipeIsCountedWithItsStepsAndTheFieldFlags() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText("hello world foo")
        setCursorPosition(0)
        assertEquals(TRACK_ACTIVE, spaceTrack(42.0, 0.0))
        val space = trackSnapshot().space
        assertEquals(1, space.touches); assertEquals(1, space.active); assertEquals(3, space.steps)
        assertEquals(true, space.lastClassText); assertEquals(true, space.lastMultiLine)
        assertEquals(helium314.keyboard.agent.CursorTrackCounters.Decision.ACTIVE, space.lastDecision)
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).startsWith("trackpad, 3 steps"))
        assertFalse(trackRow(R.string.agent_trackdiag_row_space_last).contains("single-line"))
    }

    @Test fun cursor87bEveryReasonForNotStartingIsCountedAndRendered() {
        val diag = helium314.keyboard.agent.CursorTrackCounters.shared
        val reasons = helium314.keyboard.agent.CursorTrackCounters.OffReason.entries.associateBy { it.name }
        diag.reset()
        setText("hello")
        // the switch is off
        latinIME.prefs().edit { putBoolean(AgentPreferences.CURSOR_TRACKPAD, false) }
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        assertEquals(1, trackSnapshot().space.off[reasons.getValue("SWITCH").ordinal])
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("the switch is off"))
        assertEquals(TRACK_OFF, trackDrag(KeyCode.DELETE, -42.0, 0.0))
        assertEquals(1, trackSnapshot().delete.off[reasons.getValue("SWITCH").ordinal])
        latinIME.prefs().edit { putBoolean(AgentPreferences.CURSOR_TRACKPAD, true) }
        // a panel (or a cursor refresh) blocks the input
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", true)
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", false)
        assertEquals(1, trackSnapshot().space.off[reasons.getValue("BLOCKED").ordinal])
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("blocked"))
        // no direction of the space bar is the cursor
        for (g in listOf(SpaceGesture.SWIPE_LEFT, SpaceGesture.SWIPE_RIGHT, SpaceGesture.SWIPE_UP, SpaceGesture.SWIPE_DOWN)) setSpaceGesture(g, SpaceAction.NONE)
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        assertEquals(1, trackSnapshot().space.off[reasons.getValue("NO_CURSOR_DIRECTION").ordinal])
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("no direction is set to"))
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_decisions).startsWith("trackpad 0, action instead of the trackpad 0, off 3 (switch 1, input blocked 1, no cursor direction 1)"))
        assertEquals(3, trackSnapshot().space.touches)
    }

    @Test fun cursor87bAStartInAnActionDirectionIsADecisionNotAFailure() {
        val diag = helium314.keyboard.agent.CursorTrackCounters.shared
        diag.reset()
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.UNDO)
        setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.REDO)
        setText("hello")
        assertEquals(TRACK_OFF, spaceTrack(0.0, -42.0)) // the start is up: its own action runs, no trackpad
        val space = trackSnapshot().space
        assertEquals(1, space.actions); assertEquals(0, space.active)
        assertEquals(SpaceGesture.SWIPE_UP, space.lastActionGesture); assertEquals(SpaceAction.UNDO, space.lastActionAction)
        assertEquals(helium314.keyboard.agent.CursorTrackCounters.Decision.ACTION, space.lastDecision)
        val last = trackRow(R.string.agent_trackdiag_row_space_last)
        assertEquals("start ↑: action “Undo” (SWIPE_UP = UNDO), no trackpad – as configured", last)
        assertFalse(last.contains("not started")); assertFalse(last.contains("bindings"))
        assertEquals("↑ Undo (SWIPE_UP = UNDO)", trackRow(R.string.agent_trackdiag_row_space_action))
        // a start to the left is the trackpad of the same bar
        assertEquals(TRACK_ACTIVE, spaceTrack(-42.0, 0.0))
        assertEquals(1, trackSnapshot().space.active)
    }

    @Test fun cursor87bASelectionTheTrackpadCollapsesIsCountedAsAFlagOnly() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setText("hello world")
        setCursorPosition(2, 5)
        assertEquals(TRACK_ACTIVE, spaceTrack(-42.0, 0.0))
        val space = trackSnapshot().space
        assertEquals(1, space.collapsed); assertEquals(true, space.lastCollapsed)
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("a selection was collapsed"))
        assertEquals("once, last time yes", trackRow(R.string.agent_trackdiag_row_space_collapsed))
    }

    @Test fun cursor87bASecondFingerWhileAnotherRunsAnActionIsRefusedForThatReason() = withSpyRig { rig, _ ->
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.SWITCH_LANGUAGE)
        setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0); putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.NONE)
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y)
        rig.down(1, SPACE_X + 60f, SPACE_Y)
        rig.slide(1, SPACE_X + 60f, SPACE_Y - 20f, 600f) // B starts upwards: the language action
        rig.slide(0, SPACE_X - 60f, SPACE_Y, 600f) // A starts sideways, but B is running an action
        rig.up(1); rig.up(0)
        val space = trackSnapshot().space
        assertEquals(1, space.refusedBy[helium314.keyboard.agent.CursorTrackCounters.RefusedWhy.OTHER_ACTION.ordinal])
        assertEquals(1, space.actions)
        assertEquals(helium314.keyboard.agent.CursorTrackCounters.Decision.REFUSED, space.lastDecision)
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("running a space bar action"))
    }

    @Test fun cursor87bARefusedFingerAndAFingerLiftedTooEarlyAreCounted() {
        val diag = helium314.keyboard.agent.CursorTrackCounters.shared
        diag.reset()
        setText("Hallo Welt")
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false, pointer = 0))
        assertEquals(TRACK_REFUSED_DRAG, trackDrag(Constants.CODE_SPACE, -60.0, 0.0, lift = false, pointer = 1))
        assertEquals(1, trackSnapshot().space.refused)
        assertEquals(1, trackSnapshot().space.refusedBy[helium314.keyboard.agent.CursorTrackCounters.RefusedWhy.OTHER_OWNER.ordinal])
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("another finger was moving the cursor"))
        latinIME.mKeyboardActionListener.onCursorTrackEnd(1)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        setText("Hallo Welt") // the slide left a selection
        assertEquals(TRACK_PENDING, spaceTrack(6.0, 3.0)) // lifted before the claim distance
        assertEquals(1, trackSnapshot().space.neverClaimed)
        assertEquals(helium314.keyboard.agent.CursorTrackCounters.Decision.NEVER_CLAIMED, trackSnapshot().space.lastDecision)
        assertEquals(TRACK_PENDING, trackDrag(KeyCode.DELETE, 5.0, 40.0))
        assertEquals(1, trackSnapshot().delete.neverClaimed)
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("never took over"))
    }

    @Test fun cursor87bAVerticalSwipeInASingleLineFieldCountsSuppressedArrowsAndSendsNone() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setInputType(InputType.TYPE_CLASS_TEXT)
        setText("one\ntwo\nthree")
        setCursorPosition(4)
        assertEquals(TRACK_ACTIVE, spaceTrack(0.0, 80.0))
        val space = trackSnapshot().space
        assertEquals(0, space.verticalArrows)
        assertTrue(space.suppressedArrows >= 2, "suppressed ${space.suppressedArrows}")
        assertEquals(true, space.lastClassText); assertEquals(false, space.lastMultiLine)
        assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty())
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_last).contains("single-line"))
        assertTrue(trackRow(R.string.agent_trackdiag_row_space_steps).contains("vertical arrows suppressed (single-line field)"))
        // the same swipe in a multi-line field sends the arrow and suppresses none
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText("one\ntwo\nthree")
        setCursorPosition(4)
        spaceTrack(0.0, 30.0)
        assertEquals(1, trackSnapshot().space.verticalArrows); assertEquals(0, trackSnapshot().space.suppressedArrows)
    }

    @Test fun cursor87bADeleteSlideCountsItsLiftTheSelectedCharactersAndTheDeletion() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setText("Hallo Welt")
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false))
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        handleMessages()
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        val delete = trackSnapshot().delete
        assertEquals(1, delete.active); assertEquals(1, delete.lifts); assertEquals(1, delete.liftsDeleted); assertEquals(4, delete.lastSelectedChars)
        assertTrue(delete.steps > 0)
        assertTrue(trackRow(R.string.agent_trackdiag_row_delete_last).contains("4 characters selected at the lift, deleted"))
        // a slide the trackpad did not take is no lift of the counters
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        assertEquals(1, trackSnapshot().delete.lifts)
    }

    @Test fun cursor87bTheCardHoldsNoTextOfTheFieldAndNoPackageName() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        val marker = "GEHEIMMARKER4711"
        val pkg = "com.example.secretapp"
        ShadowInputMethodService.currentPackageName = pkg // a real package name for the field (review L-3: the old assertion compared with null)
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText("$marker and more text")
        setCursorPosition(0)
        assertEquals(pkg, Settings.getValues().mInputAttributes.mTargetApplicationPackageName, "the precondition: the field carries a package name")
        assertEquals(TRACK_ACTIVE, spaceTrack(42.0, 0.0))
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false))
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        assertEquals(1, trackSnapshot().delete.lifts)
        val rendered = Diagnose.text(latinIME, listOf(trackCard()))
        assertTrue(rendered.contains("Cursor trackpad"))
        assertFalse(rendered.contains(marker)); assertFalse(rendered.contains("more text"))
        assertFalse(rendered.contains(pkg)); assertFalse(rendered.contains("secretapp")); assertFalse(rendered.contains(latinIME.packageName))
    }

    @Test fun cursor87bAProtectedFieldRecordsNoSelectionLengthAndNoDetents() {
        for (protection in listOf("password", "incognito", "locked")) {
            helium314.keyboard.agent.LockState.resetForTest()
            helium314.keyboard.agent.CursorTrackCounters.shared.reset()
            latinIME.prefs().edit { clear() }
            if (protection == "password") setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            else if (protection == "incognito") { setInputType(InputType.TYPE_CLASS_TEXT); latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) } }
            else { setInputType(InputType.TYPE_CLASS_TEXT); helium314.keyboard.agent.LockState.normal.read = { true } } // the live lock question says: locked
            setText("geheim 1234 abc")
            // a first, unprotected-looking length must not survive: record one, then slide again
            assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false), protection)
            latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
            handleMessages()
            latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
            val delete = trackSnapshot().delete
            assertEquals(1, delete.lifts, protection)
            assertEquals(-1, delete.lastSelectedChars, protection); assertTrue(delete.lastLiftProtected, protection)
            assertEquals(0, delete.detents, protection); assertEquals(0, delete.steps, protection); assertEquals(0, delete.lastSteps, protection)
            assertEquals("1; last time not recorded (protected field)", trackRow(R.string.agent_trackdiag_row_delete_lifts), protection)
            assertEquals("trackpad – movement not recorded (protected field)", trackRow(R.string.agent_trackdiag_row_delete_last), protection)
            assertEquals("0 steps, 0 detents", trackRow(R.string.agent_trackdiag_row_delete_steps), protection)
            // the space bar in the same field: the decision is counted, no movement value
            setText("geheim 1234 abc"); setCursorPosition(0)
            assertEquals(TRACK_ACTIVE, spaceTrack(42.0, 0.0), protection)
            val space = trackSnapshot().space
            assertEquals(1, space.active, protection); assertEquals(0, space.steps, protection); assertEquals(0, space.lastSteps, protection)
            assertEquals("trackpad – movement not recorded (protected field)", trackRow(R.string.agent_trackdiag_row_space_last), protection)
        }
    }

    @Test fun cursor87bAFieldChangeLeavesNoClaimForTheNextFieldsSelection() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setText("Hallo Welt")
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false))
        latinIME.mKeyboardActionListener.onCursorTrackEnd(-1) // a new field starts
        setText("another field with a selection")
        setCursorPosition(0, 7)
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive() // the old finger lifts in the new field
        handleMessages()
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        assertEquals(0, trackSnapshot().delete.lifts, "the new field's selection is not a lift of this slide")
        assertEquals(-1, trackSnapshot().delete.lastSelectedChars)
    }

    @Test fun cursor87bARefusedSecondDeleteFingerThatLiftsFirstDoesNotLoseTheFirstLift() {
        helium314.keyboard.agent.CursorTrackCounters.shared.reset()
        setText("Hallo Welt")
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false, pointer = 0))
        assertEquals(TRACK_REFUSED_DRAG, trackDrag(KeyCode.DELETE, -60.0, 0.0, lift = false, pointer = 1))
        latinIME.mKeyboardActionListener.onCursorTrackEnd(1) // the refused finger lifts first
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive() // then the first one
        handleMessages()
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        assertEquals(1, trackSnapshot().delete.lifts)
        assertEquals(4, trackSnapshot().delete.lastSelectedChars)
    }

    @Test fun cursor87ATapOrASmallWiggleIsNoSwipe() {
        setText("hello")
        assertEquals(TRACK_PENDING, spaceTrack(6.0, 3.0)) // under 10 dp: still a tap for PointerTracker
        assertEquals(5, cursor)
        assertEquals(TRACK_PENDING, trackDrag(KeyCode.DELETE, 5.0, 40.0)) // the delete slider only counts sideways travel
    }

    @Test fun cursor87SpaceTrackpadFinishesComposingTextLikeTheOldSwipe() {
        chainInput("hello")
        spaceSwipe(-2)
        val legacy = Triple(cursor, text, composingText)
        setText("")
        chainInput("hello")
        spaceTrack(-30.0, 0.0) // 2 steps
        assertEquals(legacy, Triple(cursor, text, composingText))
    }

    @Test fun cursor87DeleteSlideSelectsToTheWordStartAndDeletesExactlyThatOnRelease() {
        setText("Hallo Welt")
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false))
        assertEquals(6, selectionStart); assertEquals(10, selectionEnd) // "Welt", stops at the word start
        assertEquals("Hallo Welt", text)
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive() // what PointerTracker does at the lift
        handleMessages()
        assertEquals("Hallo ", text)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87DeleteSlideBackToTheRightUnselectsButNeverPastTheStart() {
        setText("Hallo Welt")
        trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false)
        assertEquals(6, selectionStart)
        trackDrag(KeyCode.DELETE, -22.0, 0.0, from = -62.0 to 0.0, lift = false) // 40 dp back to the right
        assertEquals(7, selectionStart)
        assertEquals(10, selectionEnd)
        trackDrag(KeyCode.DELETE, 150.0, 0.0, from = -22.0 to 0.0, lift = false) // far beyond
        assertEquals(10, selectionStart) // empty selection at the start of the slide: nothing left to delete
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        handleMessages()
        assertEquals("Hallo Welt", text)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87DeleteSlideWithMagnetismOffIsPlainClusters() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt")
        trackDrag(KeyCode.DELETE, -67.0, 0.0, lift = false)
        assertEquals(5, selectionStart) // 65 dp: five clusters, through the word start
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87RtlFollowsTheVisualDirectionLikeTheOldSwipe() {
        val arabic = SubtypeSettings.getResourceSubtypesForLocale("ar".constructLocale()).first()
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("abcdef") // starting a field resets the subtype: switch after it
        latinIME.switchToSubtype(arabic)
        assertTrue(RichInputMethodManager.getInstance().currentSubtype.isRtlSubtype)
        // the old swipe: the finger to the right is towards the start of the text in a right-to-left language
        assertTrue(latinIME.mKeyboardActionListener.onSpaceSwipe(SpaceGesture.SWIPE_RIGHT, 2))
        assertEquals(4, cursor)
        setCursorPosition(6)
        spaceTrack(30.0, 0.0) // 2 steps to the right: the same
        assertEquals(4, cursor)
        spaceTrack(-30.0, 0.0) // to the left: towards the end
        assertEquals(6, cursor)
    }

    @Test fun cursor87BlockingInputMovesNothing() {
        setText("hello")
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", true)
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        assertEquals(5, cursor)
    }

    // ------- stage 87, review round: several fingers, single-line fields, window edges (see docs/VALIDATION.md, Etappe 87) -------

    /**
     * The real PointerTracker with the real listener and several fingers. Letters above y = 150, below it space (x < 200)
     * and delete. Only old API is used (no trackpad names), so the same block runs on the code before stage 87 (the fixture).
     */
    private inner class TouchRig(val listener: helium314.keyboard.keyboard.KeyboardActionListener = latinIME.mKeyboardActionListener) {
        val drawing = Mockito.mock(helium314.keyboard.keyboard.internal.DrawingProxy::class.java)
        val timer = FakeTimer()
        val detector = Mockito.mock(helium314.keyboard.keyboard.KeyDetector::class.java)
        // event times only grow across rigs: the tracker's typing-time recorder is static, and a rig that went back in time would count as fast typing
        var now = maxOf(rigClock + 5_000L, android.os.SystemClock.uptimeMillis() + 10_000L) // after every typing time earlier tests left in the static recorder
        private val fingers = java.util.TreeMap<Int, FloatArray>()

        /** Key repeat and long press timers that really fire, in the rig's virtual time (the event time): run by [wait] and by every event. */
        inner class FakeTimer : helium314.keyboard.keyboard.internal.TimerProxy.Adapter() {
            private inner class Entry(val at: Long, val tracker: helium314.keyboard.keyboard.PointerTracker, val longPress: Boolean, val code: Int, val count: Int)
            private val entries = ArrayList<Entry>()
            var longPressesFired = 0
            override fun startKeyRepeatTimerOf(tracker: helium314.keyboard.keyboard.PointerTracker, repeatCount: Int, delay: Int) {
                val key = tracker.key ?: return
                // the test's styled attributes carry no repeat timing (0): the usual 400 ms start and 50 ms interval
                val wait = if (delay != 0) delay else if (repeatCount == 1) 400 else 50
                entries += Entry(now + wait, tracker, false, key.code, repeatCount)
            }
            override fun startLongPressTimerOf(tracker: helium314.keyboard.keyboard.PointerTracker, delay: Int) { entries += Entry(now + delay, tracker, true, 0, 0) }
            override fun cancelLongPressTimersOf(tracker: helium314.keyboard.keyboard.PointerTracker) { entries.removeAll { it.tracker === tracker && it.longPress } }
            override fun cancelKeyTimersOf(tracker: helium314.keyboard.keyboard.PointerTracker) { entries.removeAll { it.tracker === tracker } }
            fun runDue() {
                while (true) {
                    val due = entries.filter { it.at <= now }.minByOrNull { it.at } ?: break
                    entries.remove(due)
                    if (due.longPress) {
                        entries.removeAll { it.longPress } // like TimerHandler: a firing long press cancels the long press timers of every tracker
                        longPressesFired++; due.tracker.onLongPressed()
                    } else due.tracker.onKeyRepeat(due.code, due.count)
                }
            }
            fun clear() = entries.clear()
        }
        private fun key(code: Int) = Mockito.mock(helium314.keyboard.keyboard.Key::class.java).also {
            Mockito.`when`(it.code).thenReturn(code)
            Mockito.`when`(it.isEnabled).thenReturn(true)
            Mockito.`when`(it.isLongPressEnabled).thenReturn(true)
            if (code == KeyCode.DELETE) Mockito.`when`(it.isRepeatable).thenReturn(true)
        }

        init {
            helium314.keyboard.keyboard.PointerTracker.setGestureHandlingEnabledByUser(false)
            for (flag in listOf("sInGesture", "sInKeySwipe")) // static leftovers of other tests
                org.robolectric.util.ReflectionHelpers.setStaticField(helium314.keyboard.keyboard.PointerTracker::class.java, flag, false)
            val attrs = latinIME.applicationContext.obtainStyledAttributes(helium314.keyboard.latin.R.styleable.MainKeyboardView)
            helium314.keyboard.keyboard.PointerTracker.init(attrs, timer, drawing)
            attrs.recycle()
            val letter = key('a'.code); val space = key(32); val delete = key(KeyCode.DELETE)
            val keyboard = helium314.keyboard.keyboard.Keyboard(helium314.keyboard.keyboard.internal.KeyboardParams().apply {
                GRID_WIDTH = 1; GRID_HEIGHT = 1; mMostCommonKeyWidth = 50; mMostCommonKeyHeight = 50
                mOccupiedHeight = 200; mOccupiedWidth = 360
                mId = helium314.keyboard.keyboard.KeyboardLayoutSet.getFakeKeyboardId(helium314.keyboard.keyboard.KeyboardElement.ALPHABET)
            })
            Mockito.`when`(detector.keyboard).thenReturn(keyboard)
            Mockito.`when`(detector.detectHitKey(Mockito.anyInt(), Mockito.anyInt())).thenAnswer {
                val x = it.getArgument<Int>(0); val y = it.getArgument<Int>(1)
                if (y < 150) letter else if (x < 200) space else delete
            }
            helium314.keyboard.keyboard.PointerTracker.setKeyDetector(detector)
            helium314.keyboard.keyboard.PointerTracker.setKeyboardActionListener(listener)
        }

        private fun packet(action: Int, id: Int): android.view.MotionEvent {
            val ids = fingers.keys.toList()
            val props = Array(ids.size) { android.view.MotionEvent.PointerProperties().apply { this.id = ids[it]; toolType = android.view.MotionEvent.TOOL_TYPE_FINGER } }
            val coords = Array(ids.size) { android.view.MotionEvent.PointerCoords().apply { x = fingers[ids[it]]!![0]; y = fingers[ids[it]]!![1]; pressure = 1f; size = 1f } }
            val code = if (action == android.view.MotionEvent.ACTION_MOVE) action else action or (ids.indexOf(id) shl android.view.MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            return android.view.MotionEvent.obtain(now, now, code, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
        }

        private fun send(action: Int, id: Int) {
            val event = packet(action, id)
            try { helium314.keyboard.keyboard.PointerTracker.getPointerTracker(id).processMotionEvent(event, detector) } finally { event.recycle() }
            handleMessages()
            now += 8
            // the tracker stamps a touch with the system clock (its down time is the listener's touch token): distinct for every touch
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(8))
            timer.runDue()
            handleMessages()
        }

        fun place(id: Int): FloatArray? = fingers[id]
        fun down(id: Int, x: Float, y: Float) { fingers[id] = floatArrayOf(x, y); send(if (fingers.size == 1) android.view.MotionEvent.ACTION_DOWN else android.view.MotionEvent.ACTION_POINTER_DOWN, id) }
        /** Moves one finger (a MOVE event carries all fingers, as Android sends it). */
        fun move(id: Int, x: Float, y: Float) { fingers[id] = floatArrayOf(x, y); send(android.view.MotionEvent.ACTION_MOVE, id) }
        /** A MOVE event in which nobody moved. */
        fun still() = send(android.view.MotionEvent.ACTION_MOVE, fingers.keys.first())
        fun up(id: Int) { send(if (fingers.size == 1) android.view.MotionEvent.ACTION_UP else android.view.MotionEvent.ACTION_POINTER_UP, id); fingers.remove(id) }
        /** One finger slides from (x0, y0) to (x1, y1) at about [dps] px/s in 8 ms events. */
        fun slide(id: Int, x1: Float, y1: Float, dps: Float = 60f) {
            val p = fingers[id]!!
            val n = Math.ceil(Math.hypot((x1 - p[0]).toDouble(), (y1 - p[1]).toDouble()) / dps * 1000 / 8).toInt().coerceAtLeast(1)
            val x0 = p[0]; val y0 = p[1]
            for (i in 1..n) move(id, x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n)
        }
        fun repeatDelete(id: Int, count: Int) {
            for (n in 1..count) { helium314.keyboard.keyboard.PointerTracker.getPointerTracker(id).onKeyRepeat(KeyCode.DELETE, n); still() }
        }
        /** Lets [ms] of virtual time pass with the fingers still: a MOVE event every 8 ms, as a real touch screen sends while a finger rests. */
        fun wait(ms: Int) { var passed = 0; while (passed < ms) { still(); passed += 8 } }
        /** Android cancels the touch (a system gesture, a window opening). */
        fun cancel() { send(android.view.MotionEvent.ACTION_CANCEL, fingers.keys.first()); fingers.clear() }
        fun close() {
            for (id in fingers.keys.toList()) up(id)
            timer.clear()
            rigClock = now
            helium314.keyboard.keyboard.PointerTracker.setKeyboardActionListener(helium314.keyboard.keyboard.KeyboardActionListener.EMPTY_LISTENER)
        }
    }

    private fun withRig(block: (TouchRig) -> Unit) { val rig = TouchRig(); try { block(rig) } finally { rig.close() } }

    // stage 87c: what the tracker told the real listener (a spy), for bindings of the vertical swipes
    private fun withSpyRig(block: (TouchRig, helium314.keyboard.keyboard.KeyboardActionListenerImpl) -> Unit) {
        val spy = Mockito.spy(latinIME.mKeyboardActionListener as helium314.keyboard.keyboard.KeyboardActionListenerImpl)
        val rig = TouchRig(spy)
        try { block(rig, spy) } finally { rig.close() }
    }

    private fun swipeCalls(spy: helium314.keyboard.keyboard.KeyboardActionListenerImpl): List<String> =
        Mockito.mockingDetails(spy).invocations.filter { it.method.name in setOf("onSpaceSwipe", "onSpaceSwipeDistance", "onCodeInput", "toggleLayout", "onEndSpaceSwipe") }
            .map { inv -> "${inv.method.name} ${inv.arguments.take(if (inv.method.name == "onSpaceSwipeDistance") 1 else 2).joinToString(" ")}" }
            .fold(ArrayList<Pair<String, Int>>()) { acc, c -> if (acc.isNotEmpty() && acc.last().first == c) acc[acc.size - 1] = c to acc.last().second + 1 else acc.add(c to 1); acc }
            .map { it.first } // consecutive equal reports as one entry: how many events the finger needed depends on the typing recorder left by earlier tests

    private val SPACE_X = 100f
    private val SPACE_Y = 200f
    private val DELETE_X = 300f

    // two-finger fixtures: behavior before stage 87 for the part that does not depend on how finger A moves the cursor

    @Test fun twoFingersASwipesOnSpaceBTapsDeleteExactlyOneCharacterGoes() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 100, SPACE_Y) // A moves the cursor to the left
        val moved = cursor
        assertTrue(moved < 20, "A moved the cursor ($moved)")
        val before = text
        rig.down(1, DELETE_X, SPACE_Y); rig.still(); rig.still(); rig.up(1)
        assertEquals(before.removeRange(moved - 1, moved), text, "B's tap deleted the one character before the cursor")
        assertEquals(moved - 1, cursor)
        assertEquals(selectionStart, selectionEnd, "nothing is selected")
        rig.slide(0, SPACE_X - 130, SPACE_Y, 30f); rig.up(0)
        assertEquals(text.length, before.length - 1, "A's lift deleted nothing and typed no space")
    }

    @Test fun twoFingersASwipesOnSpaceBTapsSpaceOneSpaceIsTyped() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 100, SPACE_Y)
        val moved = cursor
        val before = text
        rig.down(1, 150f, SPACE_Y); rig.still(); rig.up(1)
        assertEquals(before.substring(0, moved) + " " + before.substring(moved), text, "B's tap typed one space at the cursor")
        assertEquals(moved + 1, cursor, "the cursor did not jump")
        rig.up(0)
        assertEquals(before.length + 1, text.length, "A's lift typed no further space")
    }

    @Test fun twoFingersBHoldsDeleteWhileASwipesOnSpaceThreeRepeatsDeleteThreeAndTheCursorDoesNotRunAway() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 100, SPACE_Y)
        val moved = cursor
        val before = text
        rig.down(1, DELETE_X, SPACE_Y)
        rig.repeatDelete(1, 3) // three auto-repeats after the first delete of the press
        assertEquals(before.removeRange(moved - 3, moved), text, "three repeats: three characters (the press itself deletes nothing, the lift nothing more)")
        assertEquals(moved - 3, cursor, "A's cursor did not run")
        rig.up(1); rig.up(0)
        assertEquals(before.length - 3, text.length)
    }

    @Test fun twoFingersADeleteSlideBTapsALetterOldBehavior() = withRig { rig ->
        setText("Hallo Welt")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 62, SPACE_Y)
        val start = selectionStart; val end = selectionEnd
        assertTrue(end - start >= 4, "A selected ($start..$end)")
        val before = text
        rig.down(1, 100f, 100f); rig.still(); rig.up(1)
        // B's letter goes where the editor puts it (over the selection); the slide did not take it
        assertEquals((before.substring(0, start) + "a" + before.substring(end)).lowercase(), text.lowercase())
        rig.up(0)
    }

    @Test fun twoFingersARestsOnSpaceBTypesLettersAllLettersAreTypedAndNothingMoves() = withRig { rig ->
        setText("")
        rig.down(0, SPACE_X, SPACE_Y)
        for (n in 0 until 3) { rig.down(1, 100f, 100f); rig.still(); rig.up(1) }
        // B's first touch releases A's key (the keyboard's two-thumb typing): A's space comes first, then the letters
        assertEquals(" aaa", text.lowercase())
        assertEquals(4, cursor)
        rig.up(0)
        assertEquals(" aaa", text.lowercase(), "A's lift typed nothing more")
    }

    @Test fun twoFingersBRestsOnDeleteWhileASwipesNothingIsDeletedUntilBLifts() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(1, DELETE_X, SPACE_Y)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 30, SPACE_Y, 150f) // B's MOVE events come with every move of A; short of B's repeat (400 ms)
        assertEquals("Hallo Welt und mehr Text", text, "nothing deleted while B rests")
        assertEquals(selectionStart, selectionEnd)
        val moved = cursor
        rig.up(1)
        assertEquals("Hallo Welt und mehr Text".removeRange(moved - 1, moved), text, "B's tap deletes one character")
        rig.up(0)
    }

    @Test fun twoFingersSpaceTapWithWobbleUpToTheOldToleranceTypesASpaceAndTheDoublePeriodStillWorks() = withRig { rig ->
        setText("hello")
        // 8 / 8 px: under 10 on each axis (the old tolerance), 11.3 in length
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 8, SPACE_Y + 8); rig.up(0)
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X - 8, SPACE_Y - 8); rig.up(0)
        val wobbled = text
        setText("hello")
        rig.down(0, SPACE_X, SPACE_Y); rig.up(0)
        rig.down(0, SPACE_X, SPACE_Y); rig.up(0)
        assertEquals(text, wobbled, "wobbly taps give what plain taps give (two spaces after a word: period and space)")
        assertTrue(wobbled.endsWith(" "), wobbled)
    }

    @Test fun twoFingersOneFingerHoldingDeleteRepeatsThroughTheRealListener() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        rig.down(0, DELETE_X, SPACE_Y)
        rig.repeatDelete(0, 3)
        assertEquals("Hallo Welt und mehr ", text.take(20))
        assertEquals("Hallo Welt und mehr Text".length - 3, text.length)
        assertEquals(selectionStart, selectionEnd)
        rig.up(0)
        assertEquals("Hallo Welt und mehr Text".length - 3, text.length, "the lift of a repeated key deletes nothing more")
    }

    // second review: real timers (the rig fires key repeat and long press in virtual time); again only old API, so they run on the old code too

    private fun deletionsWhileHolding(rig: TouchRig, id: Int, ms: Int): Int {
        val before = text.length
        rig.down(id, DELETE_X, SPACE_Y)
        rig.wait(ms)
        rig.up(id)
        return before - text.length
    }

    @Test fun twoFingersTimersSoloDeleteHoldRepeatsAndASecondFingerHoldingNextToASwipeRepeatsTheSame() = withRig { rig ->
        setText("Hallo Welt und mehr Text, und noch viel mehr Text dahinter")
        val solo = deletionsWhileHolding(rig, 0, 700)
        assertTrue(solo >= 4, "a held delete key repeats: $solo")
        setText("Hallo Welt und mehr Text, und noch viel mehr Text dahinter")
        setCursorPosition(40)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y) // A swipes on space
        assertEquals(solo, deletionsWhileHolding(rig, 1, 700), "B holding delete without moving repeats as before")
        rig.up(0)
    }

    @Test fun twoFingersTimersSoloSpaceLongPressFiresAndAClaimedDragCancelsBothTimers() = withRig { rig ->
        // the long press of space would open the input method picker, which needs a window token (not in every test order): off
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.wait(700)
        assertEquals(1, rig.timer.longPressesFired, "a held space bar fires its long press")
        rig.up(0)
        val fired = rig.timer.longPressesFired
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40, SPACE_Y); rig.wait(700)
        assertEquals(fired, rig.timer.longPressesFired, "a space swipe cancels the long press")
        rig.up(0)
        val length = text.length
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 40, SPACE_Y); rig.wait(700)
        assertEquals(length, text.length, "a delete slide cancels the repeat: nothing is deleted before the lift")
        rig.up(0)
        assertTrue(text.length < length, "the lift deletes what the slide selected")
    }

    @Test fun twoFingersTimersASecondFingerDraggingVerticallyOnSpaceFiresNoLongPressAndTypesNoSpace() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y)
        val fired = rig.timer.longPressesFired
        val length = text.length
        rig.down(1, 150f, SPACE_Y); rig.slide(1, 150f, SPACE_Y - 40f); rig.wait(600)
        assertEquals(fired, rig.timer.longPressesFired, "no long press")
        rig.up(1)
        assertEquals(length, text.length, "no space typed")
        rig.up(0)
        assertEquals(length, text.length)
    }

    @Test fun twoFingersSlidingOffTheSpaceBarOntoLettersTypesNoLetter() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40, SPACE_Y); rig.slide(0, SPACE_X - 40, 100f)
        rig.up(0)
        assertEquals("Hallo Welt und mehr Text", text, "nothing typed")
    }

    @Test fun twoFingersACancelDuringASpaceSwipeKeepsTheCursorAndDeletesNothing() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y)
        val moved = cursor
        rig.cancel()
        assertEquals("Hallo Welt und mehr Text", text)
        assertEquals(moved, cursor)
    }

    @Test fun twoFingersACancelDuringADeleteSlideDeletesTheHighlightedTextAsTheOldCodeDid() = withRig { rig ->
        setText("Hallo Welt")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 62, SPACE_Y)
        assertTrue(selectionEnd > selectionStart)
        rig.cancel()
        assertTrue(text.length < "Hallo Welt".length, "the cancel is an up for the slide: the selection goes")
        assertEquals(selectionStart, selectionEnd)
    }

    // stage 87c: bindings of the vertical swipes. Only old API: the same tests run on the code before 87c (the fixture)

    private fun bindVertical(up: SpaceAction, down: SpaceAction) {
        setSpaceGesture(SpaceGesture.SWIPE_UP, up)
        setSpaceGesture(SpaceGesture.SWIPE_DOWN, down)
    }

    @Test fun bindings87cAnUpwardStartRunsTheActionOfUp() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 40f); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_UP -1|onCodeInput -131 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
    }

    @Test fun bindings87cADownwardStartRunsTheActionOfDown() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y + 40f); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_DOWN 1|onCodeInput -132 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
    }

    @Test fun bindings87cAContinuousActionOnUpGetsEveryStep() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.SWITCH_LANGUAGE, SpaceAction.NONE)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 90f); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_UP -1|onSpaceSwipe SWIPE_UP -2|onSpaceSwipe SWIPE_UP -3", swipeCalls(spy).take(3).joinToString("|")) // the first reports; later ones depend on how many languages earlier tests enabled
        assertEquals(10, cursor)
    }

    @Test fun bindings87cTouchpadModeAndNumpadOnUpRunAsBefore() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.TOUCHPAD_MODE, SpaceAction.TOGGLE_NUMPAD)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 120f); rig.up(0)
        val up = swipeCalls(spy).joinToString("|")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y + 40f); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_UP -1|onSpaceSwipe SWIPE_UP -2|onSpaceSwipe SWIPE_UP -3|onSpaceSwipe SWIPE_UP -4|onSpaceSwipe SWIPE_UP -5|onSpaceSwipe SWIPE_UP -6|onSpaceSwipe SWIPE_UP -7|onSpaceSwipe SWIPE_UP -8|onSpaceSwipe SWIPE_UP -1|onSpaceSwipe SWIPE_UP -2|onSpaceSwipe SWIPE_UP -3|onSpaceSwipe SWIPE_UP -4|onEndSpaceSwipe ", up)
        assertEquals("$up|onSpaceSwipe SWIPE_DOWN 1|toggleLayout NUMPAD 0|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
        assertEquals(10, cursor)
    }

    @Test fun bindings87cAVerticalStartThenSidewaysStaysTheOldSwipe() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 30f); rig.slide(0, SPACE_X + 80f, SPACE_Y - 30f); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_UP -1|onCodeInput -131 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
    }

    @Test fun bindings87cLeftOrRightBoundToAnotherActionIsTheOldSwipe() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.SWITCH_LANGUAGE)
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60f, SPACE_Y); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_LEFT -1|onSpaceSwipe SWIPE_LEFT -2|onSpaceSwipe SWIPE_LEFT -3", swipeCalls(spy).take(3).joinToString("|"))
        assertEquals(10, cursor)
    }

    @Test fun bindings87cATapWithWobbleAHoldAndTheDoubleSpacePeriodAreUnchanged() = withRig { rig ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setText("hello")
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 8, SPACE_Y + 8); rig.up(0) // wobble 8/8: no swipe
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X - 8, SPACE_Y - 8); rig.up(0)
        val wobbled = text
        setText("hello")
        rig.down(0, SPACE_X, SPACE_Y); rig.up(0); rig.down(0, SPACE_X, SPACE_Y); rig.up(0)
        assertEquals(text, wobbled, "the double space period works with these bindings")
        assertTrue(wobbled.endsWith(" "), wobbled)
        // a hold (select all) is no swipe either
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.wait(700); rig.up(0)
        assertEquals(10, selectionEnd - selectionStart, "hold selected everything")
    }

    @Test fun bindings87cRightBoundToAnActionRunsItsDetentSwipeWhileLeftIsTheCursor() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.REDO)
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.NONE); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X + 150f, SPACE_Y); rig.up(0)
        assertEquals("onSpaceSwipeDistance SWIPE_RIGHT|onCodeInput -132 -1|onSpaceSwipeDistance SWIPE_RIGHT|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
    }

    @Test fun bindings87cVerticalIsTheCursorHorizontalSwitchesTheLanguage() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.SWITCH_LANGUAGE); setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.SWITCH_LANGUAGE)
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.MOVE_CURSOR); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.MOVE_CURSOR)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60f, SPACE_Y); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_LEFT -1|onSpaceSwipe SWIPE_LEFT -2|onSpaceSwipe SWIPE_LEFT -3", swipeCalls(spy).take(3).joinToString("|"))
    }

    @Test fun bindings87cNoDirectionIsTheCursorEverythingIsTheOldSwipe() = withSpyRig { rig, spy ->
        for (g in listOf(SpaceGesture.SWIPE_LEFT, SpaceGesture.SWIPE_RIGHT, SpaceGesture.SWIPE_UP, SpaceGesture.SWIPE_DOWN)) setSpaceGesture(g, SpaceAction.NONE)
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.UNDO)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40f, SPACE_Y); rig.up(0)
        assertEquals("onSpaceSwipeDistance SWIPE_LEFT|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
        assertEquals(10, cursor)
    }

    // review of stage 87c (M-1): the old swipe decides between sideways and vertical at the first move that reaches 10 dp, by comparing the two travels.
    // A diagonal start must not wait longer than that: a finger resting there is no hold, and a lift there is a swipe, no space (old API only: fixtures)

    @Test fun bindings87cRestingInTheDiagonalZoneBeforeTheHoldTheVerticalSwipeHasBegunAndNoHoldFires() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 9f, SPACE_Y - 12f); rig.wait(700); rig.up(0) // 9 sideways, 12 up: the old swipe went up at 12
        assertEquals("onSpaceSwipe SWIPE_UP -1|onCodeInput -131 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
        assertEquals(selectionStart, selectionEnd, "the hold did not select everything")
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X - 9f, SPACE_Y + 12f); rig.wait(700); rig.up(0)
        assertEquals("onSpaceSwipe SWIPE_UP -1|onCodeInput -131 -1|onEndSpaceSwipe |onSpaceSwipe SWIPE_DOWN 1|onCodeInput -132 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
        assertEquals(selectionStart, selectionEnd, "the hold did not select everything")
    }

    @Test fun bindings87cLiftingRightAfterTheFirstMoveOfTheDiagonalZoneIsASwipeAndTypesNoSpace() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.REDO) // left stays the cursor
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.UNDO); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.REDO)
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 12f, SPACE_Y + 9f); rig.up(0) // 12 sideways, 9 down: sideways (the vertical travel is below 10)
        assertEquals("onSpaceSwipeDistance SWIPE_RIGHT|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 9f, SPACE_Y + 12f); rig.up(0) // 9 sideways, 12 down: vertical
        assertEquals("onSpaceSwipeDistance SWIPE_RIGHT|onEndSpaceSwipe |onSpaceSwipe SWIPE_DOWN 1|onCodeInput -132 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"))
        assertEquals(1, text.count { it == ' ' }, "no space was typed (the shadow editor types a Z for redo): $text")
    }

    // ---- new behavior of the trackpad with several fingers: one owner, the others stay as before

    @Test fun cursor87OnlyOneFingerOwnsTheTrackAndASecondFingerStaysATap() {
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -60.0, 0.0, lift = false, pointer = 0))
        val moved = cursor
        // B puts a finger on delete and wobbles far: refused, a tap for its whole touch (it never slides, never selects)
        trackDrag(KeyCode.DELETE, -2.0, 0.0, lift = false, pointer = 1)
        assertEquals(TRACK_REFUSED_DRAG, trackDrag(KeyCode.DELETE, -80.0, 0.0, from = -2.0 to 0.0, lift = false, pointer = 1))
        assertEquals(moved, cursor)
        assertEquals(selectionStart, selectionEnd)
        // and it does not free the track or reset A: A goes on from where it is
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -90.0, 0.0, from = -60.0 to 0.0, lift = false, pointer = 0))
        assertTrue(cursor < moved && cursor >= moved - 4, "A moved by its own 30 dp: $moved -> $cursor")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(1) // B lifts: A still owns the track
        assertEquals(TRACK_REFUSED_DRAG, trackDrag(KeyCode.DELETE, -80.0, 0.0, lift = true, pointer = 1)) // a second touch of B meanwhile: still refused
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -40.0, 0.0, lift = false, pointer = 1)) // A lifted: the track is free
        latinIME.mKeyboardActionListener.onCursorTrackEnd(1)
    }

    @Test fun cursor87APressOrRepeatOfAnotherFingerNeverResetsTheOwner() {
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        trackDrag(Constants.CODE_SPACE, -60.0, 0.0, lift = false)
        val moved = cursor
        val listener = latinIME.mKeyboardActionListener
        repeat(5) { listener.onPressKey(KeyCode.DELETE, it, 2, helium314.keyboard.event.HapticEvent.KEY_PRESS) } // B's press and its repeats
        // A's next sample is one more small move, not a replay of its whole 60 dp
        trackDrag(Constants.CODE_SPACE, -64.0, 0.0, from = -60.0 to 0.0, lift = false)
        assertTrue(cursor <= moved && cursor >= moved - 1, "no jump: $moved -> $cursor")
        listener.onCursorTrackEnd(0)
    }

    @Test fun cursor87ARestartInTheMiddleOfADragContinuesFromTheCurrentPositionNeverAsOneLump() {
        setText("Hallo Welt und mehr Text und so weiter")
        setCursorPosition(30)
        trackDrag(Constants.CODE_SPACE, -40.0, 0.0, lift = false)
        val moved = cursor
        // an overlay blocks input while the finger goes on 100 dp: nothing is fed meanwhile
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", true)
        trackDrag(Constants.CODE_SPACE, -140.0, 0.0, from = -40.0 to 0.0, lift = false)
        assertEquals(moved, cursor)
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", false)
        trackDrag(Constants.CODE_SPACE, -146.0, 0.0, from = -140.0 to 0.0, lift = false)
        assertTrue(cursor <= moved && cursor >= moved - 1, "restarted at the finger, no lump of 100 dp: $moved -> $cursor")
        trackDrag(Constants.CODE_SPACE, -180.0, 0.0, from = -146.0 to 0.0, lift = false) // and it goes on as usual
        assertTrue(cursor <= moved - 2 && cursor >= moved - 5, "$moved -> $cursor")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87AClaimedGestureNeverFallsBackToTheOldStepsInTheSameTouch() {
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -30.0, 0.0, lift = false))
        // the setting is switched off and a selection appears while the finger is down: still the trackpad's touch
        latinIME.prefs().edit { putBoolean(AgentPreferences.CURSOR_TRACKPAD, false) }
        setCursorPosition(3, 6)
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -60.0, 0.0, from = -30.0 to 0.0, lift = false))
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        // the next touch obeys the setting
        assertEquals(TRACK_OFF, trackDrag(Constants.CODE_SPACE, -30.0, 0.0))
    }

    @Test fun cursor87AFingerRestingForLongKeepsOnlyAFewSamplesAndStillClaimsNormally() {
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        val listener = latinIME.mKeyboardActionListener
        val token = ++trackTime
        trackTokens[0] = token
        for (i in 0 until 2000) {
            trackTime += 8
            assertEquals(TRACK_PENDING, listener.onCursorTrack(0, Constants.CODE_SPACE, i % 3, i % 2, trackTime, token))
        }
        val states = org.robolectric.util.ReflectionHelpers.getField<Array<*>>(listener, "trackStates")
        val pending = org.robolectric.util.ReflectionHelpers.getField<List<*>>(states[0], "pending")
        assertTrue(pending.size <= 64, "pending samples: ${pending.size}")
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -30.0, 0.0, from = 0.0 to 0.0, lift = false))
        assertTrue(cursor in 17..19, "cursor $cursor")
        listener.onCursorTrackEnd(0)
    }

    // ---- second review: a refused finger does nothing at all (real timers), three fingers, field change

    @Test fun cursor87ARefusedFingerDraggingOnDeleteDeletesNothingNotEvenThroughTheAutoRepeat() = withRig { rig ->
        setText("Hallo Welt und mehr Text, und noch viel mehr Text dahinter")
        setCursorPosition(40)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y) // A owns the track
        val moved = cursor
        val before = text
        rig.down(1, DELETE_X, SPACE_Y); rig.slide(1, DELETE_X - 80, SPACE_Y, 80f) // B slides for about a second: its repeat would start at 400 ms
        assertEquals(before, text, "nothing deleted while B drags")
        assertEquals(selectionStart, selectionEnd, "nothing selected")
        rig.wait(400)
        assertEquals(before, text)
        rig.up(1)
        assertEquals(before, text, "B's lift is no tap either")
        rig.up(0)
        assertEquals(before, text)
        assertTrue(moved < 40)
    }

    @Test fun cursor87ARefusedFingerThatDoesNotMoveStaysATapAndAHold() = withRig { rig ->
        setText("Hallo Welt und mehr Text, und noch viel mehr Text dahinter")
        setCursorPosition(40)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y)
        val before = text
        rig.down(1, DELETE_X, SPACE_Y); rig.wait(16); rig.up(1) // a tap
        assertEquals(before.length - 1, text.length, "a tap on delete deletes one character")
    }

    @Test fun cursor87ThreeFingersABusyBRefusedCTypes() = withRig { rig ->
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y)
        val moved = cursor
        val before = text
        rig.down(1, DELETE_X, SPACE_Y); rig.slide(1, DELETE_X - 60, SPACE_Y)
        rig.down(2, 100f, 100f); rig.still(); rig.up(2)
        assertEquals(before.length + 1, text.length, "one letter, nothing deleted")
        assertEquals(before, text.removeRange(moved, moved + 1), "the letter went to A's cursor")
    }

    @Test fun cursor87ADeleteSlideOwnsTheTrackAFingerOnSpaceIsRefusedAndTheSelectionStays() {
        setText("Hallo Welt")
        assertEquals(TRACK_ACTIVE, trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false, pointer = 0))
        val start = selectionStart; val end = selectionEnd
        assertTrue(end > start)
        assertEquals(TRACK_REFUSED_DRAG, trackDrag(Constants.CODE_SPACE, -60.0, 0.0, lift = false, pointer = 1))
        assertEquals(start, selectionStart); assertEquals(end, selectionEnd)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(1)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87AStepThatCannotBeAppliedRestartsTheDeleteTrackInsteadOfDriftingAway() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt")
        trackDrag(KeyCode.DELETE, -40.0, 0.0, lift = false)
        assertEquals(7, selectionStart)
        connection.setSelection(10, 10) // the field changes under the finger: nothing is selected any more
        trackDrag(KeyCode.DELETE, 40.0, 0.0, from = -40.0 to 0.0, lift = false) // right: the start would pass the end
        assertEquals(selectionStart, selectionEnd)
        val track = org.robolectric.util.ReflectionHelpers.getField<Array<*>>(latinIME.mKeyboardActionListener, "trackStates")[0]
        assertTrue(org.robolectric.util.ReflectionHelpers.getField<Double>(track, "originX") < -5.0, "the track restarted at the finger after the step that could not be applied")
        trackDrag(KeyCode.DELETE, -5.0, 0.0, from = 40.0 to 0.0, lift = false, dps = 60.0) // and left again (45 dp) from the real place
        assertEquals(10 - 3, selectionStart)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87ANewFieldEndsTheTouchNothingReachesIt() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        trackDrag(Constants.CODE_SPACE, -30.0, 0.0, lift = false)
        val moved = cursor
        assertTrue(moved < 20)
        setText("Ganz anderes Feld hier") // closing: a new field starts under the finger
        val cursorThere = cursor
        trackDrag(Constants.CODE_SPACE, -120.0, 0.0, from = -30.0 to 0.0, lift = false)
        assertEquals(cursorThere, cursor, "no step reaches the new field")
        assertEquals(cursorThere, selectionStart)
        // and the track is free for the next touch
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -30.0, 0.0))
        assertTrue(cursor < cursorThere)
    }

    @Test fun cursor87ARestAfterTheFastTypingGuardDoesNotOvershoot() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text und noch mehr davon hier")
        val listener = latinIME.mKeyboardActionListener
        val token = ++trackTime
        // the guard swallowed the first moves: the first sample that arrives is already 40 px away
        trackTime += 200
        var answer = listener.onCursorTrack(0, Constants.CODE_SPACE, -40, 0, trackTime, token)
        for (i in 1..5) { trackTime += 8; answer = listener.onCursorTrack(0, Constants.CODE_SPACE, -40 - i, 0, trackTime, token) }
        assertEquals(TRACK_ACTIVE, answer)
        assertEquals(text.length, cursor, "the 5 px since the first sample are no step: the 40 px before it were swallowed by the guard")
        listener.onCursorTrackEnd(0)
    }

    // ---- stage 87c: a swipe that starts sideways is the trackpad, also when up and down are bound to actions

    @Test fun cursor87cASidewaysStartIsTheTrackpadAndThenAllowsUpWithoutTheBoundAction() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        val start = cursor
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40f, SPACE_Y)
        assertTrue(cursor < start, "the trackpad moved the cursor: $cursor")
        rig.slide(0, SPACE_X - 40f, SPACE_Y - 70f, 40f) // now up: a line, not the action
        rig.up(0)
        assertTrue(arrows(DPAD_UP) >= 1, "up moved a line")
        val calls = swipeCalls(spy)
        assertTrue(calls.none { it.startsWith("onSpaceSwipe") || it.contains("-131") || it.contains("-132") }, "the bound actions did not run: $calls")
    }

    @Test fun cursor87cAVerticalStartStillRunsTheBoundActionAndTheCursorStays() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 40f); rig.up(0)
        assertTrue(arrows(DPAD_UP) == 0 && swipeCalls(spy).any { it.contains("-131") }, "undo ran: ${swipeCalls(spy)}")
    }

    @Test fun cursor87cTheDiagonalStartFollowsTheDocumentedRule() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        val start = cursor
        // 45 degrees: a tie is sideways, as in the old swipe: the trackpad (left is the cursor)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40f, SPACE_Y - 40f); rig.up(0)
        assertTrue(swipeCalls(spy).none { it.contains("-131") }, "no undo at 45 degrees: ${swipeCalls(spy)}")
        assertTrue(cursor != start || arrows(DPAD_UP) > 0, "the trackpad moved something")
        // vertical travel longer than the sideways one: the action
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 10f, SPACE_Y - 60f); rig.up(0)
        assertTrue(swipeCalls(spy).any { it.contains("-131") }, "undo at 80 degrees: ${swipeCalls(spy)}")
    }

    @Test fun cursor87cAVerticalStartThenSidewaysNeverBecomesTheTrackpad() = withSpyRig { rig, _ ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        val start = cursor
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 30f); rig.slide(0, SPACE_X - 90f, SPACE_Y - 30f); rig.up(0)
        assertTrue(cursor >= start, "the cursor did not run left ($start -> $cursor; undo may touch it)")
        assertEquals(0, arrows(DPAD_UP) + arrows(DPAD_DOWN), "no arrows: the old swipe ran")
    }

    @Test fun cursor87cOneVerticalBindingOnlyTheFreeDirectionIsTheTrackpad() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.NONE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y + 60f); rig.up(0) // down is free: a trackpad drag (a line, no space)
        assertTrue(swipeCalls(spy).none { it.startsWith("onSpaceSwipe") }, "no old swipe: ${swipeCalls(spy)}")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 40f); rig.up(0) // up has an action
        assertTrue(swipeCalls(spy).any { it.contains("-131") }, "undo ran: ${swipeCalls(spy)}")
    }

    @Test fun cursor87cLeftIsTheCursorRightIsAnActionTheLeftStartIsFreeAlsoToTheRight() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.REDO)
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.NONE); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60f, SPACE_Y)
        val left = cursor
        assertTrue(left < 20)
        rig.slide(0, SPACE_X - 20f, SPACE_Y) // now to the right: the cursor follows, no redo
        assertTrue(cursor > left, "free movement to the right: $left -> $cursor")
        rig.up(0)
        assertTrue(swipeCalls(spy).none { it.contains("-132") || it.startsWith("onSpaceSwipe") }, "no action ran: ${swipeCalls(spy)}")
    }

    @Test fun cursor87cVerticalIsTheCursorHorizontalIsTheLanguageAVerticalStartIsFreeInAMultiLineField() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.SWITCH_LANGUAGE); setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.SWITCH_LANGUAGE)
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.MOVE_CURSOR); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.MOVE_CURSOR)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 60f, 40f); rig.slide(0, SPACE_X - 40f, SPACE_Y - 60f, 40f); rig.up(0)
        assertTrue(arrows(DPAD_UP) >= 1, "a vertical start moved a line")
        assertTrue(swipeCalls(spy).none { it.startsWith("onSpaceSwipe") }, "no language swipe: ${swipeCalls(spy)}")
    }

    @Test fun cursor87cNothingBoundAndNoCursorDirectionTheTrackpadIsOff() {
        for (g in listOf(SpaceGesture.SWIPE_LEFT, SpaceGesture.SWIPE_RIGHT, SpaceGesture.SWIPE_UP, SpaceGesture.SWIPE_DOWN)) setSpaceGesture(g, SpaceAction.NONE)
        setText("hello")
        assertEquals(TRACK_OFF, spaceTrack(-42.0, 0.0))
        assertEquals(TRACK_OFF, spaceTrack(0.0, -42.0))
    }

    @Test fun cursor87cAVerticalStartWithNothingBoundDoesNothingInASingleLineFieldAndMovesInAMultiLineField() {
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.UNDO); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        setText("hello world")
        assertEquals(TRACK_OFF, spaceTrack(0.0, 40.0), "single line: the old swipe (nothing happens)")
        assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty())
        multiLine("a\nb\nc", 0)
        assertEquals(TRACK_ACTIVE, spaceTrack(0.0, 40.0), "multi-line: the trackpad")
    }

    // a selection: the trackpad collapses it like arrow keys do and goes on, nothing is typed or deleted

    @Test fun cursor87cALeftStartCollapsesTheSelectionToItsStartAndMovesOnFromThere() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(6, 10)
        assertEquals(TRACK_ACTIVE, spaceTrack(-30.0, 0.0)) // 2 steps
        assertEquals("Hallo Welt und mehr Text", text)
        assertEquals(selectionStart, selectionEnd)
        assertEquals(4, cursor, "start 6, two clusters left")
    }

    @Test fun cursor87cARightStartCollapsesTheSelectionToItsEndAndMovesOnFromThere() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(6, 10)
        assertEquals(TRACK_ACTIVE, spaceTrack(30.0, 0.0))
        assertEquals("Hallo Welt und mehr Text", text)
        assertEquals(12, cursor, "end 10, two clusters right (the old swipe gave start + 2 = 8)")
    }

    @Test fun cursor87cADownStartCollapsesToTheEndAndAnUpStartToTheStart() {
        multiLine("aaaa\nbbbb\ncccc", 0)
        setCursorPosition(6, 12)
        spaceTrack(0.0, 14.0) // a short vertical start: collapsed to the end, no arrow yet worth a line (13 dp)
        assertEquals("aaaa\nbbbb\ncccc", text)
        assertEquals(selectionStart, selectionEnd)
        assertTrue(ShadowInputMethodService.cursor >= 12, "collapsed to the end: ${ShadowInputMethodService.cursor}")
        setCursorPosition(6, 12)
        spaceTrack(0.0, -14.0)
        assertEquals(selectionStart, selectionEnd)
        assertTrue(ShadowInputMethodService.cursor <= 6, "collapsed to the start: ${ShadowInputMethodService.cursor}")
    }

    @Test fun cursor87cHoldSelectsAllThenASwipeCollapsesItAndTheDeleteSlideIsUnchanged() = withRig { rig ->
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.wait(700); rig.up(0) // the hold fires while the finger rests
        assertEquals(10, selectionEnd - selectionStart, "select all")
        latinIME.onUpdateSelection(10, 10, selectionStart, selectionEnd, -1, -1) // the editor tells the keyboard (the shadow editor does not)
        handleMessages()
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X + 40f, SPACE_Y); rig.up(0)
        assertEquals("Hallo Welt", text)
        assertEquals(selectionStart, selectionEnd)
        // the delete slide with a selection is the old one: it selects further back and the lift deletes
        setCursorPosition(10)
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 62f, SPACE_Y); rig.up(0)
        assertTrue(text.length < 10)
    }

    // review of stage 87c: M-1 (no waiting zone, new-only part), L-1 .. L-3, and the selection and single-line cases at the real tracker

    @Test fun cursor87cTheDiagonalStartIsDecidedAtTheFirstReportOf10DpAndAHoldNeverFiresAfterIt() = withSpyRig { rig, spy ->
        // left and right are the cursor, up and down are actions: a start at 12 sideways / 9 down is the trackpad, 9 / 12 is the action
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setText("Hallo Welt")
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 12f, SPACE_Y + 9f); rig.wait(700); rig.up(0) // the trackpad has the touch: no hold, no space
        assertEquals("Hallo Welt", text)
        assertEquals(selectionStart, selectionEnd, "no select all")
        rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X - 12f, SPACE_Y - 9f); rig.up(0) // lifting right there: a swipe, no space
        assertEquals("Hallo Welt", text, "no space was typed")
        assertTrue(swipeCalls(spy).none { it.contains("-131") || it.contains("-132") }, "no action: ${swipeCalls(spy)}")
    }

    @Test fun cursor87cASecondFingerWhoseStartWouldRunAnActionDoesNothingWhileAnotherFingerOwnsTheTrackpad() = withSpyRig { rig, spy ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.NONE) // B rests while A slides: its hold must not open a picker here
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0); putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        rig.down(0, SPACE_X, SPACE_Y)
        rig.down(1, SPACE_X + 60f, SPACE_Y)
        rig.move(1, SPACE_X + 63f, SPACE_Y) // B is a tap so far: nobody owns the trackpad yet, B is pending
        rig.slide(0, SPACE_X - 40f, SPACE_Y, 600f) // A's start is the cursor: A owns the trackpad (fast: B's hold timer does not run out)
        val before = text
        rig.slide(1, SPACE_X + 63f, SPACE_Y - 40f, 600f) // B starts upwards: that would be undo
        rig.up(1)
        assertTrue(swipeCalls(spy).none { it.startsWith("onSpaceSwipe ") || it.contains("-131") || it.contains("-132") }, "B ran no action: ${swipeCalls(spy)}")
        assertEquals(before, text, "B typed nothing (no space on its lift)")
        rig.up(0)
        assertEquals(before, text)
    }

    @Test fun cursor87cASwipeThatBeganAsTheOldActionStaysThatAfterAFieldRestart() {
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        val listener = latinIME.mKeyboardActionListener
        assertEquals(TRACK_OFF, trackDrag(Constants.CODE_SPACE, 0.0, -20.0, lift = false)) // started upwards: the old action, from the first report on
        listener.onCursorTrackEnd(-1) // a new field starts (LatinIME) while the finger is still down
        // the finger now looks sideways: it must not become the trackpad of the new field
        assertEquals(TRACK_OFF, trackDrag(Constants.CODE_SPACE, -40.0, -20.0, dps = 1e6, from = 0.0 to -20.0, lift = false)) // one jump: sideways when judged afresh
        listener.onCursorTrackEnd(0)
    }

    @Test fun cursor87cAtTheRealTrackerASwipeThatBeganAsTheOldActionDoesNotBecomeTheTrackpadAfterAFieldRestart() = withSpyRig { rig, _ ->
        bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 20f)
        val before = cursor
        latinIME.mKeyboardActionListener.onCursorTrackEnd(-1)
        rig.move(0, SPACE_X - 40f, SPACE_Y - 20f); rig.slide(0, SPACE_X - 120f, SPACE_Y - 20f, 40f)
        rig.up(0)
        assertEquals(before, cursor, "the trackpad did not take over")
        assertEquals(0, arrows(DPAD_UP) + arrows(DPAD_DOWN))
    }

    @Test fun cursor87cTheCollapseIsAnOwnCursorMoveOfTheKeyboardLikeEveryOtherStep() {
        val logic = Mockito.spy(latinIME.mInputLogic)
        val listener = helium314.keyboard.keyboard.KeyboardActionListenerImpl(latinIME, logic)
        multiLine("aaaa\nbbbb\ncccc", 0)
        setCursorPosition(6, 12)
        trackDrag(Constants.CODE_SPACE, 0.0, 14.0, listener = listener) // a short downward start: only the collapse happens
        val order = Mockito.inOrder(logic)
        order.verify(logic).setExpectCursorMove() // the editor's answer to the new cursor is expected, not a user move
        order.verify(logic).finishInput()
        order.verify(logic).checkpointFieldCorrectionsBeforeOwnCursorMove(Mockito.any(helium314.keyboard.latin.settings.SettingsValues::class.java))
        assertEquals(selectionStart, selectionEnd)
        listener.onCursorTrackEnd(-1)
    }

    @Test fun cursor87cAtTheRealTrackerASelectionCollapsesLeftToItsStartAndRightToItsEnd() = withRig { rig ->
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(6, 10)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 30f, SPACE_Y); rig.up(0)
        assertEquals("Hallo Welt und mehr Text", text)
        assertEquals(selectionStart, selectionEnd)
        assertEquals(4, cursor, "the start of the selection, two clusters left")
        setCursorPosition(6, 10)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X + 30f, SPACE_Y); rig.up(0)
        assertEquals("Hallo Welt und mehr Text", text)
        assertEquals(12, cursor, "the end of the selection, two clusters right")
    }

    @Test fun cursor87cAtTheRealTrackerAVerticalStartWithNothingBoundDoesNothingInASingleLineFieldAndMovesInAMultiLineField() = withRig { rig ->
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.UNDO); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setText("hello world")
        setCursorPosition(5)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y + 60f); rig.up(0)
        assertEquals("hello world", text, "no space typed")
        assertEquals(5, cursor, "single line: nothing happened")
        assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty(), "no arrow key")
        multiLine("aaaa\nbbbb\ncccc", 1)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y + 60f); rig.up(0)
        assertTrue(arrows(DPAD_DOWN) >= 1, "multi-line: the trackpad moved a line")
    }

    // review of stage 87c (second look): N-1, the px/dp rounding edge, and the other order of two fingers

    /**
     * Runs [block] at the display density of [qualifiers] ([density]), set AFTER the tracker class was loaded: the tracker keeps its step from the
     * class load (10 px at the test's density 1.0), as the keyboard process does when the owner changes the display size later (review N-2).
     * The listener must decide where the old swipe begins, that is at the tracker's step, whatever the density is now.
     */
    private fun atDensity(qualifiers: String, density: Float, block: () -> Unit) {
        org.robolectric.RuntimeEnvironment.setQualifiers(qualifiers)
        assertEquals(density.toDouble(), android.content.res.Resources.getSystem().displayMetrics.density.toDouble(), 1e-4, "the density now")
        assertEquals(density.toDouble(), latinIME.resources.displayMetrics.density.toDouble(), 1e-4, "the density of the keyboard's resources")
        assertEquals(10, org.robolectric.util.ReflectionHelpers.getStaticField<Int>(helium314.keyboard.keyboard.PointerTracker::class.java, "sPointerStep"), "the tracker's step stays")
        block()
    }

    /** Densities: the one of the class load, an edge (10 dp = 10.5 px), and the owner's likely ones (10 dp = 26.25 px, 30 px). */
    private val densities = listOf("+160dpi" to 1.0f, "+168dpi" to 1.05f, "+420dpi" to 2.625f, "+480dpi" to 3.0f)

    @Test fun cursor87cTheTrackersStepComesFromTheTrackerAndDoesNotFollowALaterDensityChange() {
        val tracker = helium314.keyboard.keyboard.PointerTracker::class.java
        val step = org.robolectric.util.ReflectionHelpers.getStaticField<Int>(tracker, "sPointerStep")
        for ((qualifiers, formula) in listOf("+160dpi" to 10, "+168dpi" to 10, "+420dpi" to 26, "+440dpi" to 27, "+480dpi" to 30)) {
            org.robolectric.RuntimeEnvironment.setQualifiers(qualifiers)
            // a formula over the current density (what the first fix did on every report) drifts away from the tracker's value; the getter does not
            assertEquals(formula, 10.dpToPx(android.content.res.Resources.getSystem()), "floor(10 * density) at $qualifiers")
            assertEquals(step, org.robolectric.util.ReflectionHelpers.callStaticMethod<Int>(tracker, "getPointerStep"), "the getter gives the tracker's value at $qualifiers")
        }
    }

    @Test fun bindings87cAfterADensityChangeRestingAtTheStepTheVerticalSwipeHasBegunAndNoHoldFires() {
        for ((qualifiers, density) in densities) withSpyRig { rig, spy ->
            atDensity(qualifiers, density) {
                bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
                setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
                setText("Hallo Welt")
                // 5 sideways and 10 px up: the old swipe goes up at 10 px (stepsY = -1, 5 < 10), at every density, the tracker's step is fixed
                rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 5f, SPACE_Y - 10f); rig.wait(700); rig.up(0)
                assertEquals("onSpaceSwipe SWIPE_UP -1|onCodeInput -131 -1|onEndSpaceSwipe ", swipeCalls(spy).joinToString("|"), qualifiers)
                assertEquals(selectionStart, selectionEnd, "the hold did not select everything at $qualifiers")
            }
        }
    }

    @Test fun cursor87cAfterADensityChangeASidewaysStartAtTheStepIsTheTrackpadAndALiftThereTypesNoSpace() {
        for ((qualifiers, density) in densities) withSpyRig { rig, spy ->
            atDensity(qualifiers, density) {
                bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
                setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
                latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
                setText("Hallo Welt")
                rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X + 10f, SPACE_Y + 5f); rig.wait(700); rig.up(0) // 10 px sideways: the old swipe is sideways here
                assertEquals("Hallo Welt", text, "no space typed, no hold at $qualifiers")
                assertEquals(selectionStart, selectionEnd)
                rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X - 10f, SPACE_Y - 5f); rig.up(0) // and a lift right after the first move
                assertEquals("Hallo Welt", text, "no space typed at $qualifiers")
                assertTrue(swipeCalls(spy).none { it.contains("-131") || it.contains("-132") }, "no action at $qualifiers: ${swipeCalls(spy)}")
            }
        }
    }

    @Test fun cursor87cAfterADensityChangeTheDirectionDoesNotFlipBetweenTwoReports() {
        for ((qualifiers, density) in densities) withSpyRig { rig, spy ->
            atDensity(qualifiers, density) {
                bindVertical(SpaceAction.UNDO, SpaceAction.REDO)
                latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false); putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
                multiLine("aaaa aaaa\nbbbb bbbb\ncccc cccc", 28)
                // 10/4 px: the old swipe is sideways (the vertical travel is below the step); 11/12 px a report later would be vertical by itself
                rig.down(0, SPACE_X, SPACE_Y); rig.move(0, SPACE_X - 10f, SPACE_Y - 4f); rig.move(0, SPACE_X - 11f, SPACE_Y - 12f); rig.up(0)
                assertTrue(swipeCalls(spy).none { it.contains("-131") || it.startsWith("onSpaceSwipe ") }, "no undo at $qualifiers: the start was sideways: ${swipeCalls(spy)}")
            }
        }
    }

    // two fingers, the other order: B has decided an old action by its start, then A starts the trackpad

    @Test fun cursor87cAFingerThatRunsAnOldActionKeepsAnotherFingerFromTakingTheTrackpad() = withSpyRig { rig, spy ->
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.SWITCH_LANGUAGE) // continuing: every step runs
        setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0); putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.NONE)
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y)
        rig.down(1, SPACE_X + 60f, SPACE_Y)
        rig.slide(1, SPACE_X + 60f, SPACE_Y - 20f, 600f) // B starts upwards: the language action, from its start direction
        assertTrue(swipeCalls(spy).any { it.startsWith("onSpaceSwipe SWIPE_UP") }, "B's action runs: ${swipeCalls(spy)}")
        rig.slide(0, SPACE_X - 60f, SPACE_Y, 600f) // A's start is the cursor, but B is running an old action
        assertEquals(20, cursor, "A did not take the trackpad")
        rig.slide(1, SPACE_X + 60f, SPACE_Y - 60f, 600f) // B goes on with its own swipe
        rig.up(1)
        assertEquals(20, cursor)
        rig.slide(0, SPACE_X - 90f, SPACE_Y, 600f) // A stays refused for the rest of this touch
        rig.up(0)
        assertEquals(20, cursor)
        // B has ended: nothing locks the next touch out
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60f, SPACE_Y); rig.up(0)
        assertTrue(cursor < 20, "the lock ended with B's lift: $cursor")
    }

    @Test fun cursor87cTheLockOfAFingerThatRunsAnOldActionEndsWithItsCancel() = withSpyRig { rig, _ ->
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.SWITCH_LANGUAGE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0); putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.NONE)
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X, SPACE_Y - 20f, 600f) // an old action
        rig.cancel() // Android cancels the touch
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60f, SPACE_Y); rig.up(0)
        assertTrue(cursor < 20, "the trackpad works again: $cursor")
    }

    @Test fun cursor87cASwallowedSwipeOfAnotherFingerDoesNotLockTheTrackpadOut() = withSpyRig { rig, _ ->
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.UNDO); setSpaceGesture(SpaceGesture.SWIPE_DOWN, SpaceAction.NONE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0); putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.NONE)
        setText("Hallo Welt und mehr Text") // a single-line field: a downward start with nothing bound does nothing
        setCursorPosition(20)
        rig.down(0, SPACE_X, SPACE_Y)
        rig.down(1, SPACE_X + 60f, SPACE_Y)
        rig.slide(1, SPACE_X + 60f, SPACE_Y + 30f, 600f) // B: swallowed, no action runs
        rig.slide(0, SPACE_X - 60f, SPACE_Y, 600f)
        assertTrue(cursor < 20, "A's trackpad works: $cursor")
        rig.up(1); rig.up(0)
    }

    // ---- third review

    /** The slow editor answers an arrow: its new cursor reaches the keyboard (onUpdateSelection). */
    private var editorEvents: MutableList<String>? = null

    private fun editorAnswers() {
        editorEvents?.add("answer")
        val old = connection.expectedSelectionStart
        latinIME.onUpdateSelection(old, old, ShadowInputMethodService.cursor, ShadowInputMethodService.cursor, -1, -1)
        handleMessages()
    }

    @Test fun cursor87AFlickOfSeveralLinesThenSidewaysMovesAllAskedLinesAndThenAppliesTheStepsOnTheFinalLine() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine((0..5).joinToString("\n") { "a".repeat(12) }, 65) // six lines of 12, the cursor at the start of the last (line k starts at 13 k)
        val events = ArrayList<String>()
        editorEvents = events
        ShadowInputMethodService.callListener = { name, _ -> if (name == "sendKeyEvent" || name == "setSelection") events += name }
        trackDrag(Constants.CODE_SPACE, 0.0, -200.0, dps = 1500.0, lift = false) // many lines asked for (one arrow on its way, at most 3 more queued)
        assertEquals(1, arrows(DPAD_UP))
        var x = 0.0
        repeat(10) { i -> // sideways to the right at once (the track is on the sideways axis before the editor answers the first arrow);
            // then the editor answers each arrow only after the finger moved again
            trackDrag(Constants.CODE_SPACE, x + 10.0, -200.0, dps = 600.0, from = x to -200.0, lift = false)
            x += 10.0
            if (i >= 3) editorAnswers()
        }
        trackDrag(Constants.CODE_SPACE, x + 10.0, -200.0, dps = 600.0, from = x to -200.0, lift = false)
        assertEquals(4, arrows(DPAD_UP), "the arrow on its way and the 3 queued ones were all sent")
        // the keyboard never moves the cursor itself (setSelection) between an arrow and the editor's answer to it
        var inFlight = false
        for (e in events) when (e) {
            "sendKeyEvent" -> inFlight = true
            "answer" -> inFlight = false
            "setSelection" -> assertFalse(inFlight, "a horizontal step was applied while an arrow was on its way: $events")
        }
        editorEvents = null
        // 4 lines up from line 5 is line 1 (starts at 13): the sideways steps came after the arrows and moved the cursor right from there
        val c = ShadowInputMethodService.cursor
        assertTrue(c > 13, "the sideways steps were applied on the final line: $c")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87AFieldStartFreesTheOwnerOfATouchThatEndedWithoutUpOrCancel() {
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -40.0, 0.0, lift = false, pointer = 0)) // no up or cancel ever comes
        setText("Ein neues Feld mit Text") // onStartInputView
        setCursorPosition(10)
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -40.0, 0.0, pointer = 1), "not refused: the owner is gone")
        // and the same when the keyboard hides
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -40.0, 0.0, lift = false, pointer = 0))
        latinIME.mHandler.onFinishInputView(false)
        handleMessages()
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -40.0, 0.0, pointer = 1))
    }

    @Test fun cursor87ANewTouchOfTheSameFingerWithoutAnEndStartsOverAndFreesItsOwnership() {
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        val listener = latinIME.mKeyboardActionListener
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -40.0, 0.0, lift = false)) // touch 1, no end
        val states = org.robolectric.util.ReflectionHelpers.getField<Array<*>>(listener, "trackStates")
        val first = org.robolectric.util.ReflectionHelpers.getField<Long>(states[0], "token")
        assertEquals(TRACK_PENDING, trackDrag(Constants.CODE_SPACE, 3.0, 0.0, lift = false)) // touch 2 of the same finger: a tap so far, the old drag is forgotten
        assertNotEquals(first, org.robolectric.util.ReflectionHelpers.getField<Long>(states[0], "token"))
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, -40.0, 0.0, pointer = 1), "touch 2 freed the ownership of touch 1")
        listener.onCursorTrackEnd(0)
    }

    @Test fun cursor87TheRigGivesEveryTouchItsOwnDownTime() = withRig { rig ->
        setText("Hallo")
        val tracker = helium314.keyboard.keyboard.PointerTracker.getPointerTracker(0)
        val times = ArrayList<Long>()
        repeat(3) {
            rig.down(0, SPACE_X, SPACE_Y)
            times += org.robolectric.util.ReflectionHelpers.getField<Long>(tracker, "mStartTime")
            rig.up(0)
        }
        assertEquals(3, times.toSet().size, "down times: $times")
    }

    @Test fun cursor87ADeleteSlideWithAnEditorThatAnswersNullForTheSelectedTextCanStillSlideBack() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        ShadowInputMethodService.nullSelectedText = true
        trackDrag(KeyCode.DELETE, -40.0, 0.0, lift = false)
        val start = selectionStart
        assertTrue(start < selectionEnd)
        // the track starts over (an overlay blocked input meanwhile): the selection is read again, its text is not there
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", true)
        trackDrag(KeyCode.DELETE, -41.0, 0.0, from = -40.0 to 0.0, lift = false)
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", false)
        trackDrag(KeyCode.DELETE, 0.0, 0.0, from = -41.0 to 0.0, lift = false) // back to the right
        assertTrue(selectionStart > start, "the selection shrank: $start -> $selectionStart")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87ALiftInANewFieldDeletesNothingAfterADeleteSlide() {
        setText("Hallo Welt")
        trackDrag(KeyCode.DELETE, -62.0, 0.0, lift = false)
        assertTrue(selectionEnd > selectionStart)
        setText("Anderes Feld") // the field changes under the finger; the new field selects text on focus
        setCursorPosition(0, 7)
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive() // what PointerTracker does at the lift
        handleMessages()
        assertEquals("Anderes Feld", text)
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87TheOldDeleteSlideAlsoDeletesNothingInANewField() {
        latinIME.prefs().edit { putBoolean(AgentPreferences.CURSOR_TRACKPAD, false) }
        setText("Hallo Welt")
        latinIME.mKeyboardActionListener.onMoveDeletePointer(-3)
        assertTrue(selectionEnd > selectionStart)
        setText("Anderes Feld")
        setCursorPosition(0, 7)
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        handleMessages()
        assertEquals("Anderes Feld", text)
        // and in the same field the lift deletes what the slide selected, as always
        setText("Hallo Welt")
        latinIME.mKeyboardActionListener.onMoveDeletePointer(-3)
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        handleMessages()
        assertEquals("Hallo W", text)
    }

    // ---- vertical moves stop at the first and last line, one arrow per answer

    private fun arrows(code: Int) = ShadowInputMethodService.keyDownCodes.count { it == code }
    private val DPAD_UP = android.view.KeyEvent.KEYCODE_DPAD_UP
    private val DPAD_DOWN = android.view.KeyEvent.KEYCODE_DPAD_DOWN

    private fun multiLine(text: String, at: Int) {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText(text)
        setCursorPosition(at)
        ShadowInputMethodService.keyDownCodes.clear()
        ShadowInputMethodService.dpadMovesCursor = true
    }

    @Test fun cursor87OneVisualLineSendsAtMostOneArrowUpAndThenStops() {
        multiLine("hello world", 5)
        trackDrag(Constants.CODE_SPACE, 0.0, -150.0, dps = 60.0)
        assertEquals(1, arrows(DPAD_UP), "the editor moved to the start; a second arrow would move the focus")
        assertEquals(0, ShadowInputMethodService.cursor)
    }

    @Test fun cursor87TheFirstLineOfThreeStopsAfterTheArrowThatMovedToTheStart() {
        multiLine("aaa\nbbb\nccc", 2)
        trackDrag(Constants.CODE_SPACE, 0.0, -150.0, dps = 60.0)
        assertEquals(1, arrows(DPAD_UP))
    }

    @Test fun cursor87TheMiddleLineMovesUp() {
        multiLine("aaa\nbbb\nccc", 5)
        trackDrag(Constants.CODE_SPACE, 0.0, -40.0, dps = 60.0)
        assertTrue(arrows(DPAD_UP) >= 1)
        assertTrue(ShadowInputMethodService.cursor <= 3, "moved to the first line: ${ShadowInputMethodService.cursor}")
    }

    @Test fun cursor87TheLastLineStopsAfterTheArrowThatMovedToTheEnd() {
        multiLine("aaa\nbbb\nccc", 9)
        trackDrag(Constants.CODE_SPACE, 0.0, 150.0, dps = 60.0)
        assertEquals(1, arrows(DPAD_DOWN))
        assertEquals(11, ShadowInputMethodService.cursor)
    }

    @Test fun cursor87AnEditorThatEatsTheArrowIsAskedOnceNotRepeatedly() {
        multiLine("aaa\nbbb\nccc", 5)
        ShadowInputMethodService.dpadIgnored = true // wrapped lines the keyboard cannot see, an end it cannot know: the arrow moves nothing
        trackDrag(Constants.CODE_SPACE, 0.0, 150.0, dps = 60.0)
        assertEquals(1, arrows(DPAD_DOWN), "an arrow that moved nothing is the edge: no more arrows that way")
        // the other way is still free
        ShadowInputMethodService.dpadIgnored = false
        trackDrag(Constants.CODE_SPACE, 0.0, -40.0, dps = 60.0)
        assertTrue(arrows(DPAD_UP) >= 1)
    }

    @Test fun cursor87AFastVerticalFlickSendsOneArrowPerAnswerNeverABurst() {
        multiLine("a\nb\nc\nd\ne\nf\ng\nh\ni\nj\nk", 10)
        trackDrag(Constants.CODE_SPACE, 0.0, 200.0, dps = 1500.0, lift = false) // about 130 ms, many lines asked for
        assertEquals(1, arrows(DPAD_DOWN), "one arrow, then waiting for the editor")
        val cursorNow = ShadowInputMethodService.cursor
        latinIME.onUpdateSelection(10, 10, cursorNow, cursorNow, -1, -1) // the editor answers
        handleMessages()
        trackDrag(Constants.CODE_SPACE, 0.0, 204.0, dps = 1500.0, from = 0.0 to 200.0, lift = false)
        assertEquals(2, arrows(DPAD_DOWN), "the next arrow goes out after the answer, one only")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    @Test fun cursor87AnEditorThatAnswersLateIsAskedForItsRealCursorBeforeHorizontalStepsAreApplied() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        multiLine("aaa bbb ccc\nddd eee fff", 7)
        trackDrag(Constants.CODE_SPACE, 0.0, 40.0, dps = 200.0, lift = false) // the arrow: the editor is on 19 and tells the keyboard nothing
        assertEquals(19, ShadowInputMethodService.cursor)
        assertEquals(7, connection.expectedSelectionStart)
        // the finger goes on sideways for 1.4 s; after 300 ms the keyboard reads the real position (no answer needed)
        trackDrag(Constants.CODE_SPACE, -100.0, 40.0, dps = 70.0, from = 0.0 to 40.0, lift = false)
        assertTrue(ShadowInputMethodService.cursor in 8..18, "steps went from the real position 19: ${ShadowInputMethodService.cursor}")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    // ---- vertical moves only in multi-line fields

    @Test fun cursor87SingleLineFieldMovesHorizontallyByTheHorizontalPartOnly() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        trackDrag(Constants.CODE_SPACE, -52.0, 0.0, dps = 28.3) // the reference: sideways only
        val reference = cursor
        assertTrue(reference < 20)
        for ((dy, name) in listOf(60.0 to "diagonal down", -60.0 to "diagonal up")) {
            setText("Hallo Welt und mehr Text")
            setCursorPosition(20)
            ShadowInputMethodService.keyDownCodes.clear()
            trackDrag(Constants.CODE_SPACE, -52.0, dy, dps = 28.3 * Math.hypot(52.0, 60.0) / 52.0)
            assertEquals(reference, cursor, "$name: only the horizontal component counts")
            assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty(), "$name sent keys: ${ShadowInputMethodService.keyDownCodes}")
        }
        setText("Hallo Welt und mehr Text")
        setCursorPosition(20)
        assertEquals(TRACK_ACTIVE, spaceTrack(0.0, 120.0)) // a vertical drag still is a swipe (no space typed) but moves nothing
        assertEquals(20, cursor)
        assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty())
    }

    @Test fun cursor87MultiLineFieldSendsArrowKeysAndAnUnknownFieldDoesNot() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        setText("one\ntwo\nthree")
        spaceTrack(0.0, -30.0)
        assertEquals(listOf(android.view.KeyEvent.KEYCODE_DPAD_UP), ShadowInputMethodService.keyDownCodes)
        for (type in listOf(0, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE, InputType.TYPE_CLASS_NUMBER or InputType.TYPE_TEXT_FLAG_MULTI_LINE)) {
            ShadowInputMethodService.keyDownCodes.clear()
            setInputType(type)
            setText("one\ntwo\nthree")
            spaceTrack(0.0, -60.0)
            assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty(), "type $type sent keys")
        }
    }

    // ---- a slow editor: the cursor after an arrow key

    @Test fun cursor87HorizontalMovesAfterAnArrowKeyWaitForTheEditorsNewCursor() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("aaa bbb ccc\nddd eee fff")
        setCursorPosition(7)
        ShadowInputMethodService.dpadMovesCursor = true
        trackDrag(Constants.CODE_SPACE, 0.0, 40.0, dps = 200.0, lift = false) // one line down: the editor moves to 19, but tells us later
        assertEquals(19, ShadowInputMethodService.cursor)
        assertEquals(7, connection.expectedSelectionStart, "the keyboard has not been told yet")
        // the finger goes on sideways at once: nothing is applied to the stale position 7
        trackDrag(Constants.CODE_SPACE, -40.0, 40.0, dps = 300.0, from = 0.0 to 40.0, lift = false)
        assertEquals(19, ShadowInputMethodService.cursor, "held while the editor has not answered")
        latinIME.onUpdateSelection(7, 7, 19, 19, -1, -1)
        handleMessages()
        trackDrag(Constants.CODE_SPACE, -90.0, 40.0, dps = 60.0, from = -40.0 to 40.0, lift = false)
        assertTrue(ShadowInputMethodService.cursor in 12..17, "moved from the new cursor 19: ${ShadowInputMethodService.cursor}")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    // ---- an editor that answers with less than asked

    @Test fun cursor87ALongSweepIsNotStoppedByAShortAnswerOfTheEditor() {
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("word ".repeat(60))
        selectionStart = 0; selectionEnd = 0 // the helper setCursorPosition checks 100 characters at most: tell the keyboard by hand
        latinIME.onUpdateSelection(300, 300, 0, 0, -1, -1)
        handleMessages()
        assertEquals(0, connection.expectedSelectionStart)
        // the keyboard reads the text before the cursor from its own cache, so the sweep goes to the right, where the
        // editor answers the window read (200) with 50 characters: that is no end of the text
        ShadowInputMethodService.shortAnswer = 200 to 50
        assertEquals(TRACK_ACTIVE, trackDrag(Constants.CODE_SPACE, 500.0, 0.0, dps = 600.0, lift = false))
        assertTrue(cursor > 60, "went on past the 50 characters of the answers: $cursor")
        latinIME.mKeyboardActionListener.onCursorTrackEnd(0)
    }

    // ------- stage 133: the swiped key is a rail (Block look), with the real tracker and listener over a rail that only records -------

    /** The keyboard of [TouchRig] with five rows of 50 px; the rig's finger at y = 200 lies in the middle of the key's row. */
    private inner class RecordingRail(val rig: TouchRig) : helium314.keyboard.keyboard.RailStage {
        var rail: dev.agentkeyboard.core.rail.SwipeRail? = null
        var began = 0; var ended = 0
        var spans = IntArray(0); var marked = 0
        var stones: List<helium314.keyboard.keyboard.FanStone> = emptyList()
        var chosen = -1
        private var code = 0
        override fun layout(code: Int): dev.agentkeyboard.core.rail.RailLayout? {
            this.code = code
            val delete = code == KeyCode.DELETE
            return dev.agentkeyboard.core.rail.RailLayout.of(FloatArray(5) { it * 50f }, 250f, 360f, if (delete) 3 else 4, 360f / 390f, delete)
        }
        override fun finger(pointer: Int) = rig.place(pointer)?.let { android.graphics.PointF(it[0], it[1] + if (code == KeyCode.DELETE) -25f else 25f) }
        override fun begin(rail: dev.agentkeyboard.core.rail.SwipeRail, x: Float, y: Float, mirrored: Boolean) { this.rail = rail; began++ }
        override fun moved(x: Float, y: Float) = Unit
        override fun words(spans: IntArray, marked: Int) { this.spans = spans; this.marked = marked }
        override fun stepped(characters: Int) = Unit
        override fun glide(steps: Float) = Unit
        override fun openFan(stones: List<helium314.keyboard.keyboard.FanStone>, x: Float) { this.stones = stones; chosen = -1 }
        override fun choose(index: Int) { chosen = index }
        override fun end() { if (rail != null || stones.isNotEmpty()) ended++; rail = null; stones = emptyList() }
    }

    private fun withRail(block: (TouchRig, RecordingRail) -> Unit) = withRig { rig ->
        val stage = RecordingRail(rig)
        val listener = rig.listener as helium314.keyboard.keyboard.KeyboardActionListenerImpl
        val before = listener.railStage
        listener.railStage = { stage }
        try { block(rig, stage) } finally { listener.onCursorTrackEnd(-1); listener.railStage = before }
    }

    /** The rail's own timer for [ms]: the test's handlers do not run posted code. */
    private fun railTime(ms: Int) {
        val control = org.robolectric.util.ReflectionHelpers.getField<Any>(latinIME.mKeyboardActionListener, "rail")
        val tick = org.robolectric.util.ReflectionHelpers.getField<Runnable>(control, "tick")
        for (i in 1..ms / 16) {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(16))
            tick.run()
            delayedMessages.removeAll { it.callback === tick } // it asks to be called again
            handleMessages()
        }
    }

    private fun bind(vararg gestures: Pair<SpaceGesture, SpaceAction>) =
        latinIME.prefs().edit { for ((g, a) in gestures) putString(g.key, a.name) }

    @Test fun rail133EverySwipeOnTheSpaceBarMovesTheCursorAndNoActionRuns() {
        bind(SpaceGesture.SWIPE_LEFT to SpaceAction.SELECT_ALL, SpaceGesture.SWIPE_UP to SpaceAction.SELECT_ALL)
        withRail { rig, stage ->
            setText("Hallo Welt und Reis")
            rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 45, SPACE_Y)
            assertEquals(1, stage.began)
            assertTrue(cursor in 15..17, "the cursor went to the left: $cursor")
            rig.up(0)
            assertEquals(1, stage.ended)
            assertEquals("Hallo Welt und Reis", text)
            assertEquals(selectionStart, selectionEnd, "nothing is selected")
        }
    }

    @Test fun rail133NothingOnAllFourDirectionsKeepsSwipingOff() {
        bind(SpaceGesture.SWIPE_LEFT to SpaceAction.NONE, SpaceGesture.SWIPE_RIGHT to SpaceAction.NONE,
            SpaceGesture.SWIPE_UP to SpaceAction.NONE, SpaceGesture.SWIPE_DOWN to SpaceAction.NONE)
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 60, SPACE_Y, 600f); rig.up(0)
            assertEquals(0, stage.began)
            assertEquals("Hallo Welt ", text, "as before this stage: without any swipe the touch is a tap")
        }
    }

    @Test fun rail133TheSwitchOfTheTrackpadAlsoTurnsTheRailOff() {
        latinIME.prefs().edit { putBoolean(AgentPreferences.CURSOR_TRACKPAD, false) }
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 40, SPACE_Y); rig.up(0)
            rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40, SPACE_Y); rig.up(0)
            assertEquals(0, stage.began)
        }
    }

    @Test fun rail133ASlideOnDeleteMarksLettersAndTheLiftDeletesThem() = withRail { rig, stage ->
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 45, SPACE_Y)
        assertEquals("elt", text.substring(selectionStart, selectionEnd))
        assertEquals(dev.agentkeyboard.core.rail.RailLevel.LETTER, stage.rail!!.level)
        rig.up(0)
        assertEquals("Hallo W", text)
        assertEquals(1, stage.ended)
    }

    @Test fun rail133PullingUpTakesWordsAndTheLiftDeletesThem() = withRail { rig, stage ->
        setText("Hallo Welt, und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 60) // straight up: the steps open, nothing is marked yet
        assertEquals(dev.agentkeyboard.core.rail.RailLevel.WORD, stage.rail!!.level)
        assertEquals(selectionStart, selectionEnd)
        rig.slide(0, DELETE_X - 28, SPACE_Y - 60)
        assertEquals("Reis", text.substring(selectionStart, selectionEnd))
        rig.slide(0, DELETE_X - 76, SPACE_Y - 60)
        assertEquals("Welt, und Reis", text.substring(selectionStart, selectionEnd))
        assertEquals(-3, stage.rail!!.count)
        rig.slide(0, DELETE_X - 46, SPACE_Y - 60) // back: the last word is free again
        assertEquals("und Reis", text.substring(selectionStart, selectionEnd))
        rig.up(0)
        assertEquals("Hallo Welt, ", text)
        assertEquals(12, cursor)
    }

    @Test fun rail133LettersStayMarkedOnTheWayUpAndTheWordEndsThem() = withRail { rig, _ ->
        latinIME.prefs().edit { putInt(AgentPreferences.CURSOR_MAGNETISM, 0) }
        setText("Hallo Welt")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 31, SPACE_Y)
        assertEquals("lt", text.substring(selectionStart, selectionEnd))
        rig.slide(0, DELETE_X - 31, SPACE_Y - 60)
        assertEquals("lt", text.substring(selectionStart, selectionEnd))
        rig.slide(0, DELETE_X - 59, SPACE_Y - 60)
        assertEquals("Welt", text.substring(selectionStart, selectionEnd))
        rig.slide(0, DELETE_X - 59, SPACE_Y) // down to the letters again: from the word's start on
        assertEquals("Welt", text.substring(selectionStart, selectionEnd))
        rig.slide(0, DELETE_X - 90, SPACE_Y)
        assertEquals("o Welt", text.substring(selectionStart, selectionEnd))
        rig.up(0)
        assertEquals("Hall", text)
    }

    @Test fun rail133TheSentenceAndEverythingBefore() = withRail { rig, stage ->
        setText("Erster Satz. Zweiter Satz. Und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 105)
        assertEquals(dev.agentkeyboard.core.rail.RailLevel.SENTENCE, stage.rail!!.level)
        rig.slide(0, DELETE_X - 42, SPACE_Y - 105)
        assertEquals("Und Reis", text.substring(selectionStart, selectionEnd))
        rig.slide(0, DELETE_X - 42, SPACE_Y - 155)
        assertEquals(dev.agentkeyboard.core.rail.RailLevel.ALL, stage.rail!!.level)
        assertEquals("Und Reis", text.substring(selectionStart, selectionEnd), "the step alone marks nothing")
        rig.slide(0, DELETE_X - 80, SPACE_Y - 155)
        assertEquals(0, selectionStart)
        rig.slide(0, DELETE_X - 40, SPACE_Y - 155) // to the right: nothing of it
        assertEquals(selectionStart, selectionEnd)
        rig.slide(0, DELETE_X - 80, SPACE_Y - 155)
        rig.up(0)
        assertEquals("", text)
    }

    @Test fun rail133PullingDownDeletesNothing() = withRail { rig, stage ->
        setText("Hallo Welt und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 60, SPACE_Y)
        val marked = selectionStart
        assertTrue(marked < 17)
        rig.slide(0, DELETE_X - 60, SPACE_Y + 50)
        assertEquals(dev.agentkeyboard.core.rail.RailLevel.CANCEL, stage.rail!!.level)
        assertEquals(19 to 19, selectionStart to selectionEnd, "the marking is gone while the finger is below")
        rig.slide(0, DELETE_X - 60, SPACE_Y) // up again: it comes back
        assertEquals(marked to 19, selectionStart to selectionEnd)
        rig.slide(0, DELETE_X - 60, SPACE_Y + 50)
        rig.up(0)
        assertEquals("Hallo Welt und Reis", text)
        assertEquals(19 to 19, selectionStart to selectionEnd)
        checkConnectionConsistency()
        functionalKeyPress(KeyCode.DELETE) // and the next tap deletes one character
        assertEquals("Hallo Welt und Rei", text)
    }

    @Test fun rail133CancellingGivesASelectionBackAsItWas() = withRail { rig, _ ->
        setText("Hallo Welt und Reis")
        setCursorPosition(6, 10)
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 60, SPACE_Y)
        assertTrue(selectionStart < 6)
        rig.slide(0, DELETE_X - 60, SPACE_Y + 50); rig.up(0)
        assertEquals("Hallo Welt und Reis", text)
        assertEquals(6 to 10, selectionStart to selectionEnd)
    }

    @Test fun rail133AHeldDeleteKeyThatRepeatsDoesNotOpenTheStepsByDrifting() = withRail { rig, stage ->
        val words = "Hallo Welt und Reis mit Linsen ".repeat(6)
        setText(words)
        rig.down(0, DELETE_X, SPACE_Y); rig.wait(600)
        assertTrue(text.length < words.length - 1, "it repeats: $text")
        rig.slide(0, DELETE_X + 3, SPACE_Y - 40)
        assertEquals(0, stage.began)
        rig.up(0)
    }

    @Test fun rail133APasswordFieldShowsNoWordsAndHasNoSteps() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        withRail { rig, stage ->
            setText("ein geheimes Wort")
            rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 40, SPACE_Y)
            assertEquals(1, stage.began)
            assertEquals(0, stage.spans.size)
            rig.up(0)
            rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 30, SPACE_Y - 100)
            assertEquals(0, stage.spans.size)
            assertFalse(stage.rail!!.hasSteps)
            assertEquals(dev.agentkeyboard.core.rail.RailLevel.LETTER, stage.rail!!.level)
            rig.up(0)
        }
    }

    @Test fun rail133TheWordsAreShownUnlessSwitchedOff() {
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 20, SPACE_Y)
            assertTrue(stage.spans.isNotEmpty())
            rig.up(0)
        }
        latinIME.prefs().edit { putBoolean(AgentPreferences.SWIPE_WORDS, false) }
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, SPACE_X - 20, SPACE_Y)
            assertEquals(0, stage.spans.size)
            rig.up(0)
        }
    }

    @Test fun rail133AFingerAtTheEndRunsOnToTheStartAndStopsThere() = withRail { rig, stage ->
        setText("Hallo Welt und Reis mit Linsen")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, 10f, SPACE_Y)
        assertEquals(-1, stage.rail!!.edge)
        val before = cursor
        railTime(500)
        assertTrue(cursor in 1 until before, "the cursor runs without a move of the finger: $before, $cursor")
        railTime(4000)
        assertEquals(0, cursor)
        rig.slide(0, SPACE_X, SPACE_Y)
        assertTrue(cursor in 4..9, "and back by the finger's way only: $cursor")
        rig.up(0)
        assertEquals("Hallo Welt und Reis mit Linsen", text)
    }

    @Test fun rail133DeleteRunsOnAtTheLeftEndByLettersAndByWords() = withRail { rig, _ ->
        setText("eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf dreizehn vierzehn fünfzehn")
        val end = text.length
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, 10f, SPACE_Y)
        val letters = selectionStart
        railTime(600)
        assertTrue(selectionStart < letters - 3, "letters: $letters, $selectionStart")
        assertEquals(end, selectionEnd)
        rig.slide(0, 10f, SPACE_Y - 60)
        val words = selectionStart
        railTime(1000)
        assertTrue(selectionStart < words, "words: $words, $selectionStart")
        assertTrue(selectionStart == 0 || text[selectionStart - 1] == ' ', "at the start of a word: ${text.substring(selectionStart)}")
        railTime(6000)
        assertEquals(0, selectionStart)
        rig.up(0)
        assertEquals("", text)
    }

    @Test fun rail133ANewFieldEndsTheRailAndTheLiftDeletesNothing() = withRail { rig, stage ->
        setText("Hallo Welt")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X - 40, SPACE_Y)
        assertEquals(1, stage.began)
        setText("Ein anderes Feld")
        assertEquals(1, stage.ended)
        railTime(100)
        rig.slide(0, 10f, SPACE_Y); rig.up(0)
        assertEquals("Ein anderes Feld", text)
    }

    // ---- the review of stage 133: an end that is no lift deletes nothing

    @Test fun rail133ATouchThatAndroidTakesAwayDeletesNothing() = withRail { rig, stage ->
        setText("Hallo Welt und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 155); rig.slide(0, DELETE_X - 40, SPACE_Y - 155)
        assertEquals(0 to 19, selectionStart to selectionEnd)
        rig.cancel()
        assertEquals("Hallo Welt und Reis", text)
        assertEquals(19 to 19, selectionStart to selectionEnd, "the marking is given back")
        assertEquals(1, stage.ended)
        checkConnectionConsistency()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("Hallo Welt und Rei", text)
    }

    @Test fun rail133AnotherFingersTapIsNoLift() = withRail { rig, _ ->
        setText("Hallo Welt und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 155); rig.slide(0, DELETE_X - 40, SPACE_Y - 155)
        assertEquals(0 to 19, selectionStart to selectionEnd)
        rig.down(1, SPACE_X, 60f); rig.up(1)
        assertEquals("Hallo Welt und Reisa", text, "the letter is typed at the cursor, nothing is lost")
        rig.up(0)
        assertEquals("Hallo Welt und Reisa", text)
    }

    @Test fun rail133AnotherFingersTapRunsNoActionOfTheFan() {
        bind(SpaceGesture.SWIPE_UP to SpaceAction.COMMAND_LIST)
        withRail { rig, stage ->
            for (tap in listOf(false, true)) {
                setText("Hallo ")
                rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200); rig.slide(0, SPACE_X, SPACE_Y - 50)
                assertTrue(stage.chosen >= 0)
                if (tap) { rig.down(1, SPACE_X, 60f); rig.up(1) }
                rig.up(0)
                assertEquals(if (tap) "Hallo a" else "Hallo @", text, "the action types the prefix of the commands, but only when its own finger lifts")
            }
        }
    }

    @Test fun rail133TheSameFieldStartingAgainEndsTheSwipeAndTheLiftDeletesNothing() = withRail { rig, stage ->
        setText("Hallo Welt und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 60); rig.slide(0, DELETE_X - 30, SPACE_Y - 60)
        assertEquals("Reis", text.substring(selectionStart, selectionEnd))
        latinIME.mKeyboardActionListener.onCursorTrackEnd(-1) // LatinIME at every field start and when the keyboard hides; the settings stay the same object
        assertEquals(1, stage.ended)
        rig.slide(0, DELETE_X - 30, SPACE_Y + 50) // "delete nothing" cannot be asked for any more
        rig.up(0)
        assertEquals("Hallo Welt und Reis", text)
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 60); rig.slide(0, DELETE_X - 30, SPACE_Y - 60); rig.up(0)
        assertEquals("Hallo Welt ", text.substring(0, 11)) // the next swipe deletes again
        assertTrue(text.length < 19)
    }

    @Test fun rail133ALateReportOfTheEditorDoesNotMakeTheLiftDeleteMore() = withRail { rig, _ ->
        setText("Hallo Welt und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 155); rig.slide(0, DELETE_X - 40, SPACE_Y - 155)
        assertEquals(0 to 19, selectionStart to selectionEnd)
        rig.slide(0, DELETE_X + 10, SPACE_Y - 155) // to the right: nothing is marked any more
        assertEquals(19 to 19, selectionStart to selectionEnd)
        org.robolectric.util.ReflectionHelpers.setField(connection, "mExpectedSelStart", 0) // the keyboard's idea falls back to the step before
        rig.up(0)
        assertEquals("Hallo Welt und Reis", text)
    }

    @Test fun rail133CancellingBeforeAnyStepLeavesTheWordBeingTypedAsItWas() = withRail { rig, _ ->
        setText("")
        chainInput("hallp")
        assertTrue(inputLogic.hasActiveComposition())
        val x = composer.inputPointers.xCoordinates.take(5)
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y + 55); rig.up(0)
        assertEquals("hallp", text)
        assertTrue(inputLogic.hasActiveComposition())
        assertFalse(composer.isResumed, "a resumed word is not corrected")
        assertEquals(x, composer.inputPointers.xCoordinates.take(5))
    }

    @Test fun rail133AtTheStartOfTheTextNothingRunsAnyMore() = withRail { rig, stage ->
        setText("Hallo Welt und Reis mit Linsen")
        rig.down(0, SPACE_X, SPACE_Y); rig.slide(0, 10f, SPACE_Y)
        assertTrue(stage.rail!!.running)
        railTime(4000)
        assertEquals(0, cursor)
        assertFalse(stage.rail!!.running, "the words would jump to and fro")
        assertTrue(stage.rail!!.pending == 0f)
        assertEquals(0, stage.rail!!.stage)
        rig.up(0)
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 60); rig.slide(0, 10f, SPACE_Y - 60)
        railTime(500)
        assertFalse(stage.rail!!.running)
        rig.up(0)
        assertEquals("Hallo Welt und Reis mit Linsen", text)
    }

    @Test fun rail133AStepSaysThatSomethingIsMarkedAlready() = withRail { rig, stage ->
        setText("Hallo Welt und Reis")
        rig.down(0, DELETE_X, SPACE_Y); rig.slide(0, DELETE_X, SPACE_Y - 60)
        assertFalse(stage.rail!!.marks)
        rig.slide(0, DELETE_X, SPACE_Y - 155); rig.slide(0, DELETE_X - 40, SPACE_Y - 155)
        assertTrue(stage.rail!!.marks)
        rig.slide(0, DELETE_X - 40, SPACE_Y - 60)
        assertEquals(dev.agentkeyboard.core.rail.RailLevel.WORD, stage.rail!!.level)
        assertEquals(0, stage.rail!!.count)
        assertTrue(stage.rail!!.marks, "everything is still marked, the lift deletes it")
        rig.slide(0, DELETE_X - 40, SPACE_Y + 50)
        assertFalse(stage.rail!!.marks)
        rig.up(0)
        assertEquals("Hallo Welt und Reis", text)
    }

    // ---- the fan of the space bar

    private fun fanBindings() = bind(SpaceGesture.SWIPE_LEFT to SpaceAction.MOVE_CURSOR, SpaceGesture.SWIPE_RIGHT to SpaceAction.MOVE_CURSOR,
        SpaceGesture.SWIPE_UP to SpaceAction.SELECT_ALL, SpaceGesture.SWIPE_DOWN to SpaceAction.NONE, SpaceGesture.HOLD to SpaceAction.HIDE_KEYBOARD)

    @Test fun rail133HoldingOpensTheFanAndTheLiftRunsTheChosenAction() {
        fanBindings()
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200)
            assertEquals(listOf(90f, 38f), stage.stones.map { it.angle }, "up and hold; moving the cursor has no stone")
            assertEquals(-1, stage.chosen)
            assertEquals(10 to 10, selectionStart to selectionEnd)
            rig.slide(0, SPACE_X, SPACE_Y - 50)
            assertEquals(0, stage.chosen)
            assertEquals(10 to 10, selectionStart to selectionEnd, "nothing runs before the lift")
            rig.up(0)
            assertEquals(0 to 10, selectionStart to selectionEnd)
            assertEquals("Hallo Welt", text, "no space")
            assertEquals(1, stage.ended)
        }
    }

    @Test fun rail133LiftingWithoutAChoiceOrACancelledTouchDoesNothing() {
        fanBindings()
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200)
            rig.up(0)
            assertEquals("Hallo Welt", text)
            assertEquals(10 to 10, selectionStart to selectionEnd)
            rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200); rig.slide(0, SPACE_X, SPACE_Y - 50)
            assertEquals(0, stage.chosen)
            rig.slide(0, SPACE_X, SPACE_Y - 5) // back to the middle
            assertEquals(-1, stage.chosen)
            rig.up(0)
            assertEquals(10 to 10, selectionStart to selectionEnd)
            rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200); rig.slide(0, SPACE_X, SPACE_Y - 50)
            rig.cancel()
            assertEquals(10 to 10, selectionStart to selectionEnd, "Android took the touch away: no action")
            assertEquals("Hallo Welt", text)
            assertEquals(3, stage.ended)
        }
    }

    @Test fun rail133WhileTheFanIsOpenAnotherFingerSwipesNothing() {
        fanBindings()
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200)
            rig.down(1, DELETE_X, SPACE_Y); rig.slide(1, DELETE_X - 60, SPACE_Y)
            assertEquals(0, stage.began)
            assertEquals(2, stage.stones.size)
            rig.up(1)
            assertEquals("Hallo Welt", text)
            rig.up(0)
        }
    }

    @Test fun rail133AnActionOfTheHoldAloneRunsAtOnceAsBefore() {
        bind(SpaceGesture.SWIPE_LEFT to SpaceAction.MOVE_CURSOR, SpaceGesture.SWIPE_RIGHT to SpaceAction.MOVE_CURSOR,
            SpaceGesture.SWIPE_UP to SpaceAction.NONE, SpaceGesture.SWIPE_DOWN to SpaceAction.NONE, SpaceGesture.HOLD to SpaceAction.SELECT_ALL)
        withRail { rig, stage ->
            setText("Hallo Welt")
            rig.down(0, SPACE_X, SPACE_Y); rig.wait(1200)
            assertTrue(stage.stones.isEmpty())
            assertEquals(0 to 10, selectionStart to selectionEnd)
            rig.up(0)
        }
    }

    // ------- helper functions ---------

    @Test fun generatedSelectionReplacementPreservesSurroundingTextAndSingleDelete() {
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED,
            inputLogic.applyGeneratedText("Hallo", ".com", 7, 12))
        assertEquals("prefix .com suffix", text)
        checkConnectionConsistency()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("prefix .co suffix", text)
    }

    @Test fun generatedInsertionAtCursorPreservesSurroundingTextAndSingleDelete() {
        setText("prefix  suffix")
        setCursorPosition(7)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED, inputLogic.insertGeneratedText("Hallo", 7))
        assertEquals("prefix Hallo suffix", text)
        checkConnectionConsistency()
        assertTrue(inputLogic.isAgentHistorySuppressed)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("prefix Hall suffix", text)
    }

    @Test fun typedCommandIsReplacedInOneCommitWithoutStoppingLearning() {
        chainInput("hi @ma")
        assertEquals("hi @ma", text)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED, inputLogic.replaceCommandText("@ma", "@math ", 6))
        assertEquals("hi @math ", text)
        assertEquals("", composingText)
        checkConnectionConsistency()
        assertFalse(inputLogic.isAgentHistorySuppressed) // the user typed everything around the command
        // an empty replacement deletes the command
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED, inputLogic.replaceCommandText("@math ", "", 9))
        assertEquals("hi ", text)
        checkConnectionConsistency()
    }

    @Test fun typedCommandIsKeptWhenTheFieldOrCursorDiffers() {
        chainInput("hi @ma")
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.replaceCommandText("@mo", "@math ", 6))
        assertEquals("hi @ma", text)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.replaceCommandText("@ma", "@math ", 5))
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.replaceCommandText("", "x", 6))
        assertEquals("hi @ma", text)
        checkConnectionConsistency()
        setText("hi @ma")
        setCursorPosition(3, 6) // a selection: never replaced
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.replaceCommandText("@ma", "@math ", 6))
        assertEquals("hi @ma", text)
    }

    @Test fun typedCommandNameIsNeitherLearnedNorGuardedAfterwards() {
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        lastAddedWord = ""
        chainInput("@math ")
        assertEquals("@math ", text)
        assertNotEquals("math", lastAddedWord)
        assertTrue(helium314.keyboard.agent.KeyboardCommands.guardsTextBefore("hi @math "))
        assertTrue(helium314.keyboard.agent.KeyboardCommands.guardsTextBefore("hi @ma"))
        assertFalse(helium314.keyboard.agent.KeyboardCommands.guardsTextBefore("hi @math 2*3")) // @math does not protect its argument
        assertFalse(helium314.keyboard.agent.KeyboardCommands.guardsTextBefore("mail@math"))
        assertFalse(helium314.keyboard.agent.KeyboardCommands.guardsTextBefore("hi @lewin"))
    }

    @Test fun typedCommandCalculatorChipOpensTheCalculator() {
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        val root = android.widget.FrameLayout(latinIME)
        val calculator = helium314.keyboard.agent.CalculatorView(latinIME).apply { id = R.id.agent_calculator }
        root.addView(calculator)
        latinIME.agentEditorController.attach(root)
        chainInput("x @math")
        val strip = android.widget.FrameLayout(latinIME)
        val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip)
        assertNotNull(chips)
        val row = (chips as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        val open = (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView }
            .single { it.text.toString() == latinIME.getString(R.string.agent_command_math_open) }
        open.performClick()
        // the field stays as it is while the calculator is open (an app may restart input otherwise)
        assertEquals("x @math", text)
        assertEquals(android.view.View.VISIBLE, calculator.visibility)
        listOf("2", "+", "3").forEach { label ->
            buttons(calculator).first { it.text.toString() == label }.performClick()
        }
        calculator.findViewById<android.widget.Button>(R.id.agent_calculator_insert).performClick()
        assertEquals("x 2 + 3 = 5", text) // the command is replaced in one commit
        assertEquals(android.view.View.GONE, calculator.visibility)
        checkConnectionConsistency()
    }

    @Test fun typedCommandContactChipShowsFieldsAndInsertsOne() {
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        org.robolectric.Shadows.shadowOf(latinIME.application).grantPermissions(android.Manifest.permission.READ_CONTACTS)
        val contact = helium314.keyboard.agent.ContactCommand
        contact.source = object : helium314.keyboard.agent.ContactCommand.Source {
            override fun find(context: android.content.Context, query: String, limit: Int) =
                listOf(helium314.keyboard.agent.ContactCommand.Contact(7, "Anna Muster"))
            override fun fields(context: android.content.Context, contactId: Long, limit: Int) =
                listOf(helium314.keyboard.agent.ContactCommand.Field(helium314.keyboard.agent.ContactCommand.Kind.PHONE, "0170 123", "Mobile"))
        }
        // the address book answers at once here; ContactCommandTest covers the background queries
        contact.worker = object : helium314.keyboard.agent.ContactCommand.Worker {
            override fun schedule(delayMs: Long, task: () -> Unit): () -> Unit { task(); return {} }
            override fun post(task: () -> Unit) = task()
        }
        try {
            chainInput("x @contact Ann")
            assertEquals("x @contact Ann", text) // the typed name is not corrected
            val strip = android.widget.FrameLayout(latinIME)
            val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup
            fun labels() = (chips.getChildAt(0) as android.view.ViewGroup).let { row ->
                (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView }
            }
            assertEquals(listOf("Anna Muster"), labels().map { it.text.toString() })
            labels().single().performClick()
            // the same strip now shows the fields; the field is unchanged
            assertEquals(listOf("←", "Anna Muster", "0170 123"), labels().map { it.text.toString() })
            assertEquals("x @contact Ann", text)
            labels().last().performClick()
            assertEquals("x 0170 123", text) // the command is replaced in one commit
            checkConnectionConsistency()
        } finally {
            contact.source = helium314.keyboard.agent.ContactCommand.PhoneContacts
            contact.reset()
            contact.worker = helium314.keyboard.agent.ContactCommand.BackgroundWorker
        }
    }

    @Test fun typedSnippetFieldTakesEnterThenInsertsAndPlacesTheCursor() {
        // stage 42 with the real host: the tap, the field typed as the argument, Enter, the cursor mark
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        val snip = helium314.keyboard.agent.commands.SnipCommand
        val zone = java.util.TimeZone.getTimeZone("Europe/Berlin")
        snip.source = helium314.keyboard.agent.commands.SnipCommand.Source {
            listOf(helium314.keyboard.agent.commands.Snippet("einladung", "Hallo {?Name}, {cursor}bis {datum+2t}"))
        }
        snip.clock = { dev.agentkeyboard.core.LocalMoment(dev.agentkeyboard.core.CivilDate(2026, 11, 12),
            dev.agentkeyboard.core.ClockTime(18, 45)).toEpochMillis(zone) }
        snip.zone = { zone }
        try {
            chainInput("x @snip ein")
            val strip = android.widget.FrameLayout(latinIME)
            fun labels() = (helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup)
                .let { chips -> (chips.getChildAt(0) as android.view.ViewGroup).let { row -> (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView } } }
            // without a field asked, Enter is left to the engine
            assertFalse(helium314.keyboard.agent.KeyboardCommands.onEnter(latinIME))
            labels().single().performClick()
            handleMessages()
            assertEquals("x @snip einladung Name: ", text)
            checkConnectionConsistency()
            chainInput("Lena")
            assertEquals("x @snip einladung Name: Lena", text) // not corrected
            assertEquals("Name (1/1): Lena", labels().first().text.toString())
            latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER))
            handleMessages()
            assertEquals("x Hallo Lena, bis 11/14/2026", text) // Enter neither typed nor sent; the date in the keyboard language (en)
            assertEquals("x Hallo Lena, ".length, selectionStart)
            assertEquals(selectionStart, selectionEnd)
            checkConnectionConsistency()
            assertFalse(helium314.keyboard.agent.KeyboardCommands.onEnter(latinIME))
        } finally {
            snip.source = helium314.keyboard.agent.commands.SnipCommand.Source { helium314.keyboard.agent.commands.SnippetStore(it).read() }
            snip.clock = { System.currentTimeMillis() }
            snip.zone = { java.util.TimeZone.getDefault() }
            snip.reset()
        }
    }

    @Test fun hardwareEnterDuringASnippetFieldMovesOnInsteadOfSending() {
        // review of stage 42 (P142): a hardware Enter went to the app and sent "@snip name Field: value"
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        val snip = helium314.keyboard.agent.commands.SnipCommand
        snip.source = helium314.keyboard.agent.commands.SnipCommand.Source {
            listOf(helium314.keyboard.agent.commands.Snippet("einladung", "Hallo {?Name}, bis {?Tag}!"))
        }
        val enter = android.view.KeyEvent.KEYCODE_ENTER
        fun down(repeat: Int = 0) = android.view.KeyEvent(0L, 0L, android.view.KeyEvent.ACTION_DOWN, enter, repeat)
        val up = android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, enter)
        try {
            chainInput("x @snip ein")
            val strip = android.widget.FrameLayout(latinIME)
            fun labels() = (helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup)
                .let { chips -> (chips.getChildAt(0) as android.view.ViewGroup).let { row -> (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView } } }
            labels().single().performClick()
            handleMessages()
            chainInput("Lena")
            assertTrue(latinIME.onKeyDown(enter, down()))
            handleMessages()
            assertEquals("x @snip einladung Tag: ", text) // the next field, nothing sent or typed
            // a held key moves on only once; its key up is taken too
            assertTrue(latinIME.onKeyDown(enter, down(repeat = 1)))
            handleMessages()
            assertEquals("x @snip einladung Tag: ", text)
            assertTrue(latinIME.onKeyUp(enter, up))
            checkConnectionConsistency()
            chainInput("Montag")
            assertTrue(latinIME.onKeyDown(enter, down()))
            handleMessages()
            assertTrue(latinIME.onKeyUp(enter, up))
            assertEquals("x Hallo Lena, bis Montag!", text)
            checkConnectionConsistency()
            // without a field asked the key is left alone: with the hardware keyboard setting off the app gets it
            assertFalse(latinIME.onKeyDown(enter, down()))
            assertFalse(latinIME.onKeyUp(enter, up))
            assertEquals("x Hallo Lena, bis Montag!", text)
        } finally {
            snip.source = helium314.keyboard.agent.commands.SnipCommand.Source { helium314.keyboard.agent.commands.SnippetStore(it).read() }
            snip.reset()
        }
    }

    @Test fun typedCommandCalculatorInsertsAtTheCursorWhenTheCommandIsGone() {
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        val root = android.widget.FrameLayout(latinIME)
        val calculator = helium314.keyboard.agent.CalculatorView(latinIME).apply { id = R.id.agent_calculator }
        root.addView(calculator)
        val controller = latinIME.agentEditorController
        controller.attach(root)
        setText("x ")
        setCursorPosition(2)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 2; initialSelEnd = 2 })
        controller.selectionChanged(2, 2, -1, -1)
        assertTrue(controller.openCalculator("4*2", "@math 4*2", 11)) // the command is no longer there
        calculator.findViewById<android.widget.Button>(R.id.agent_calculator_insert).performClick()
        assertEquals("x 4 × 2 = 8", text)
        assertEquals(android.view.View.GONE, calculator.visibility)
    }

    private fun buttons(group: android.view.View): List<android.widget.Button> = when (group) {
        is android.widget.Button -> listOf(group)
        is android.view.ViewGroup -> (0 until group.childCount).flatMap { buttons(group.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun typedCommandChipFromBeforeTheLastKeystrokeLeavesTheWordAlone() {
        chainInput("hi @ma")
        input('t') // the chips were built for "@ma" at 6
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.replaceCommandText("@ma", "@math ", 6))
        assertEquals("hi @mat", text)
        assertEquals("mat", composingText) // still composing, suggestions keep working
        assertTrue(composer.isComposingWord)
    }

    @Test fun typedCommandLanguageChipRemovesTheCommandThenSwitches() {
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        val language = helium314.keyboard.agent.commands.LanguageCommand
        language.subtypes = { listOf(german, spanish) }
        try {
            latinIME.switchToSubtype(german)
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            chainInput("hola @spnaish")
            assertEquals("hola @spnaish", text) // the typed word is not corrected
            val strip = android.widget.FrameLayout(latinIME)
            val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup
            val row = chips.getChildAt(0) as android.view.ViewGroup
            assertEquals(1, row.childCount)
            assertEquals(german, RichInputMethodManager.getInstance().currentSubtype.rawSubtype) // nothing before the tap
            row.getChildAt(0).performClick()
            assertEquals("hola ", text) // the command went in one commit, in the field it was typed in
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            checkConnectionConsistency()
            // the language in use now: a muted chip that keeps the text (real host, current subtype)
            chainInput("@spain")
            val again = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup
            val active = (again.getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.widget.TextView
            val expected = latinIME.getString(R.string.agent_command_lang_active, "Español")
            kotlin.test.assertTrue(active.text.startsWith(expected), active.text.toString())
            active.performClick()
            assertEquals("hola @spain", text)
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
        } finally {
            // exactly the default provider again (it catches a missing subtype list with runCatching)
            language.subtypes = language.defaultSubtypes
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        }
    }

    /** Stage 25a with the real host: two typed emojis, a chip, one request after the tap, then the sticker replaces them. */
    @Test fun typedEmojiPairOffersTheMixAndReplacesItOnlyAfterTwoTaps() {
        val mixer = helium314.keyboard.agent.commands.EmojiMixer
        val requests = java.util.Collections.synchronizedList(mutableListOf<String>())
        val inserted = mutableListOf<String>()
        val png = java.io.ByteArrayOutputStream().also {
            android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
                .apply { eraseColor(android.graphics.Color.RED) }.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        val http = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            requests += chain.request().url.toString()
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
                .body(with(okhttp3.ResponseBody.Companion) { png.toResponseBody(with(okhttp3.MediaType.Companion) { "image/png".toMediaType() }) }).build()
        }.build()
        // this test's shadow handler only collects messages: the worker's results are run here, on the test thread
        val posted = java.util.Collections.synchronizedList(mutableListOf<() -> Unit>())
        fun settle() {
            val done = java.util.concurrent.CountDownLatch(1)
            mixer.afterWork { done.countDown() }
            assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS))
            val pending = synchronized(posted) { posted.toList().also { posted.clear() } }
            pending.forEach { it() }
        }
        forgetFileProviderRoots()
        mixer.resetForTest()
        try {
            mixer.calls = { http }
            mixer.toMain = { posted += it }
            mixer.sink = helium314.keyboard.agent.commands.QrCommand.ContentSink { _, content -> inserted += content.contentUri.toString(); true }
            mixer.cache(latinIME).clear()
            ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/png")
            setText("")
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            mixer.table(latinIME)
            settle()
            assertNotNull(mixer.table(latinIME))
            chainInput("Na ")
            input(0x1F436)
            input(0x1F525)
            assertEquals("Na 🐶🔥", text)
            val strip = android.widget.FrameLayout(latinIME)
            fun chip() = ((helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup)
                .getChildAt(0) as android.view.ViewGroup).let { assertEquals(1, it.childCount); it.getChildAt(0) as android.widget.TextView }
            val offer = chip()
            assertEquals(latinIME.getString(R.string.agent_emoji_mix_offer, "🐶 + 🔥"), offer.text.toString())
            settle()
            assertEquals(emptyList(), requests.toList(), "typing loads nothing")
            offer.performClick()
            settle()
            assertEquals(listOf("https://www.gstatic.com/android/keyboard/emojikitchen/20211115/u1f436/u1f436_u1f525.png"), requests.toList())
            assertEquals("Na 🐶🔥", text, "loading changes nothing in the field")
            val sticker = chip()
            assertTrue(sticker.text.toString().endsWith(latinIME.getString(R.string.agent_emoji_mix_insert)))
            sticker.performClick()
            assertEquals(1, inserted.size)
            assertEquals("Na ", text) // the two emojis went in one commit, after the image
            checkConnectionConsistency()
            // a typed letter between the emojis: no chip, and still no request
            input(0x1F436)
            input('x')
            input(0x1F525)
            assertEquals(null, helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip))
            assertEquals(1, requests.size)
        } finally {
            mixer.cache(latinIME).clear()
            mixer.resetForTest()
        }
    }

    /** Stage 35: the real suggestion path (InputLogic -> Suggest) with the committed keyword table. */
    private fun typedEmojiSuggestionsFor(word: String): List<String> {
        setText("")
        chainInput(word)
        handleMessages()
        // as InputLogic.getSuggestedWords, but synchronously (its handler thread does not run here)
        val params = helium314.keyboard.keyboard.internal.KeyboardParams().apply {
            GRID_HEIGHT = 1; GRID_WIDTH = 1
            mId = helium314.keyboard.keyboard.KeyboardLayoutSet.getFakeKeyboardId(helium314.keyboard.keyboard.KeyboardElement.ALPHABET)
        }
        val words = inputLogic.mSuggest.getSuggestedWords(composer.copy(), NgramContext.EMPTY_PREV_WORDS_INFO,
            helium314.keyboard.keyboard.Keyboard(params), settingsValues.mSettingsValuesForSuggestion,
            settingsValues.mAutoCorrectEnabled, SuggestedWords.INPUT_STYLE_TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        latinIME.setSuggestions(words)
        handleMessages()
        return inputLogic.mSuggestedWords.mSuggestedWordInfoList.map { it.mWord }
    }

    private fun withEmojiKeywords(body: () -> Unit) {
        helium314.keyboard.agent.EmojiSuggestions.setTableForTest(
            latinIME.assets.open("emoji_keywords.bin").use { dev.agentkeyboard.core.EmojiKeywords.read(it) })
        try { body() } finally { helium314.keyboard.agent.EmojiSuggestions.setTableForTest(null) }
    }

    @Test fun typedEmojiSuggestionsAreTolerantAndNeverTypeThemselves() = withEmojiKeywords {
        // word form, umlaut spelled out, word start, typo, English while typing German, synonym
        for ((word, emoji) in listOf("Katzen" to "🐈", "Kaese" to "🧀", "Schmetterl" to "🦋", "Kafee" to "☕",
                "party" to "🎉", "zocken" to "🎮")) {
            val words = typedEmojiSuggestionsFor(word)
            assertTrue(emoji in words, "$word: $words")
            assertTrue(words.count { StringUtils.mightBeEmoji(it.codePointAt(0)) } <= 2, "$word: $words")
            assertFalse(inputLogic.mSuggestedWords.mWillAutoCorrect)
            assertEquals(word, text) // only offered, nothing typed
        }
        assertTrue(typedEmojiSuggestionsFor("und").none { StringUtils.mightBeEmoji(it.codePointAt(0)) })
    }

    @Test fun typedEmojiSuggestionsStayOffInPasswordFieldsIncognitoLockedAndWhenSwitchedOff() = withEmojiKeywords {
        assertTrue("🐈" in typedEmojiSuggestionsFor("Katzen"))
        latinIME.prefs().edit { putBoolean(Settings.PREF_SUGGEST_EMOJIS, false) }
        assertFalse("🐈" in typedEmojiSuggestionsFor("Katzen"))
        latinIME.prefs().edit { putBoolean(Settings.PREF_SUGGEST_EMOJIS, true) }
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        assertFalse("🐈" in typedEmojiSuggestionsFor("Katzen"))
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
        assertTrue("🐈" in typedEmojiSuggestionsFor("Katzen"))
        val keyguard = org.robolectric.Shadows.shadowOf(latinIME.getSystemService(android.app.KeyguardManager::class.java))
        keyguard.setIsDeviceLocked(true)
        helium314.keyboard.agent.EmojiSuggestions.forgetLockStateForTest()
        try { assertFalse("🐈" in typedEmojiSuggestionsFor("Katzen")) } finally { keyguard.setIsDeviceLocked(false) }
        helium314.keyboard.agent.EmojiSuggestions.forgetLockStateForTest()
        assertTrue("🐈" in typedEmojiSuggestionsFor("Katzen"))
        // the app asks for no personalized learning (an incognito tab)
        latinIME.mSettings.loadSettings(latinIME, settingsValues.mLocale, InputAttributes(
            android.view.inputmethod.EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT
                imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING },
            false, latinIME.packageName))
        assertTrue(settingsValues.mIncognitoModeEnabled)
        assertFalse(helium314.keyboard.agent.EmojiSuggestions.isOn(settingsValues))
        for (type in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) {
            latinIME.mSettings.loadSettings(latinIME, settingsValues.mLocale, InputAttributes(
                android.view.inputmethod.EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or type }, false, latinIME.packageName))
            assertTrue(settingsValues.mInputAttributes.mIsPasswordField)
            assertFalse(helium314.keyboard.agent.EmojiSuggestions.isOn(settingsValues))
        }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertFalse("🐈" in typedEmojiSuggestionsFor("Katzen"))
    }

    // stage 136: the emoji takes the place of the typed word, which is what it was taken for
    @Test fun anEmojiPickedInTheStripIsRememberedForTheWordItReplaces() = withEmojiKeywords {
        val memory = helium314.keyboard.agent.EmojiMemory
        helium314.keyboard.agent.EmojiSuggestions.setModelForTest(
            dev.agentkeyboard.core.EmojiModel.read(latinIME.assets.open("emoji_model.bin").use { it.readBytes() }))
        memory.clear(latinIME)
        fun pick() = latinIME.pickSuggestionManually(SuggestedWordInfo("🥋", "", 0, SuggestedWordInfo.KIND_CORRECTION,
            helium314.keyboard.agent.EmojiSuggestions.DICTIONARY, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
        try {
            chainInput("heute sparring")
            pick()
            assertEquals("heute 🥋", text)
            assertEquals(emptyList(), memory.all(latinIME)) // "Persönliche Vorschläge" is off
            latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
            setText("")
            chainInput("heute sparring")
            pick()
            assertEquals("heute 🥋", text)
            assertEquals(listOf("sparring" to listOf("🥋")), memory.all(latinIME).map { it.word to it.emojis })
            // the whole word also with the cursor in it, nothing for a beginning of one
            memory.clear(latinIME)
            setText("")
            latinIME.mInputLogic.onFreshEditorSession()
            chainInput("heute sparring")
            setCursorPosition(10)
            pick()
            assertEquals("heute 🥋", text.trim())
            assertEquals(listOf("sparring"), memory.all(latinIME).map { it.word })
            memory.clear(latinIME)
            setText("")
            chainInput("heute geburtst")
            pick()
            assertEquals(listOf("heute"), memory.all(latinIME).map { it.word })
        } finally { memory.clear(latinIME) }
    }

    // stage 136: what an emoji is taken for is learned from typed text only
    @Test fun emojisLearnNothingFromPrivateAndGeneratedText() = withEmojiKeywords {
        val memory = helium314.keyboard.agent.EmojiMemory
        helium314.keyboard.agent.EmojiSuggestions.setModelForTest(
            dev.agentkeyboard.core.EmojiModel.read(latinIME.assets.open("emoji_model.bin").use { it.readBytes() }))
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        memory.clear(latinIME)
        try {
            chainInput("heute sparring ")
            latinIME.onPrivateTextInput("Tiger!Entenhausen")
            latinIME.onAgentEmojiPicked("🥋")
            assertTrue(memory.isEmpty(latinIME))
            setText("")
            latinIME.mInputLogic.onFreshEditorSession()
            chainInput("heute sparring ")
            latinIME.onAgentEmojiPicked("🥋")
            assertEquals(listOf("sparring"), memory.all(latinIME).map { it.word })
            memory.clear(latinIME)
            setText("heute sparring")
            setCursorPosition(6, 14)
            assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED, inputLogic.applyGeneratedText("sparring", "Training", 6, 14))
            latinIME.onAgentEmojiPicked("🥋")
            assertTrue(memory.isEmpty(latinIME))
        } finally { memory.clear(latinIME) }
    }

    // stage 136, second review: what stood there, was pasted or belongs to an earlier field is not the owner's writing
    @Test fun emojisLearnOnlyWordsWrittenInThisField() = withEmojiKeywords {
        val memory = helium314.keyboard.agent.EmojiMemory
        helium314.keyboard.agent.EmojiSuggestions.setModelForTest(
            dev.agentkeyboard.core.EmojiModel.read(latinIME.assets.open("emoji_model.bin").use { it.readBytes() }))
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        fun learned(): List<String> {
            latinIME.onAgentEmojiPicked("🥋")
            return memory.all(latinIME).map { it.word }.also { memory.clear(latinIME) }
        }
        fun field(text: String) { setText(text); latinIME.mInputLogic.onFreshEditorSession() }
        memory.clear(latinIME)
        try {
            field("das passwort ist tiger entenhausen")
            assertEquals(emptyList(), learned())
            chainInput(" sparring ")
            assertEquals(listOf("sparring"), learned())
            // the cursor takes a word up again: it stays the one of somebody else, with a letter more or less too
            field("tiger entenhausen")
            setCursorPosition(9)
            assertEquals(emptyList(), learned())
            setCursorPosition(17)
            functionalKeyPress(KeyCode.DELETE)
            assertEquals("tiger entenhause", text)
            assertEquals(emptyList(), learned())
            chainInput("s ")
            assertEquals(emptyList(), learned())
            // ... and one's own stays one's own, whether the cursor moves in it or the word was finished by closing the keyboard
            field("")
            chainInput("heute sparring")
            setCursorPosition(9)
            assertEquals(listOf("sparring"), learned())
            setCursorPosition(14)
            assertEquals(listOf("sparring"), learned())
            field("")
            chainInput("heute sparring")
            latinIME.mInputLogic.finishInput()
            setCursorPosition(9)
            setCursorPosition(14)
            assertEquals(listOf("sparring"), learned())
            // pasted
            field("")
            latinIME.onTextInput("familie kowalczyk lindenstrasse")
            assertEquals(emptyList(), learned())
            functionalKeyPress(KeyCode.DELETE)
            assertEquals(emptyList(), learned())
            chainInput(" training ")
            assertEquals(listOf("training"), learned())
            // typed by hand, but a password and an address
            field("")
            chainInput("wlan kaktus!77")
            assertFalse("kaktus" in learned())
            field("")
            chainInput("anna.87@web.de")
            assertEquals(emptyList(), learned())
            // written in incognito or while learning is paused: that stays so in this field
            for (key in listOf(Settings.PREF_ALWAYS_INCOGNITO_MODE, helium314.keyboard.agent.AgentPreferences.LEARNING_PAUSED)) {
                field("")
                latinIME.prefs().edit { putBoolean(key, true) }
                chainInput("krankschreibung ")
                latinIME.prefs().edit { putBoolean(key, false) }
                assertEquals(emptyList(), learned(), key)
                chainInput("sparring ")
                assertEquals(listOf("sparring"), learned(), key)
            }
            // ... also when it is switched off in the middle of the word; written once more in the open it counts
            field("")
            latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
            chainInput("krankschreib")
            latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
            chainInput("ung ")
            assertEquals(emptyList(), learned())
            chainInput("krankschreibung ")
            assertEquals(listOf("krankschreibung"), learned())
            // a private value, then another field and back: nobody knows any more that it was one
            field("")
            chainInput("mein sparring ")
            latinIME.onPrivateTextInput("Entenhausen")
            latinIME.mInputLogic.onFreshEditorSession()
            assertEquals(emptyList(), learned())
        } finally { memory.clear(latinIME) }
    }

    // stage 136, fourth review: ways a word of the field becomes the word being written without the cursor touching it
    @Test fun emojisLearnNoWordThatWasOnlyTakenUp() = withEmojiKeywords {
        val memory = helium314.keyboard.agent.EmojiMemory
        helium314.keyboard.agent.EmojiSuggestions.setModelForTest(
            dev.agentkeyboard.core.EmojiModel.read(latinIME.assets.open("emoji_model.bin").use { it.readBytes() }))
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        fun words() = memory.all(latinIME).map { it.word }.also { memory.clear(latinIME) }
        fun learned(): List<String> { latinIME.onAgentEmojiPicked("🥋"); return words() }
        fun field(text: String) { setText(text); latinIME.mInputLogic.onFreshEditorSession() }
        fun pickEmojiInStrip() = latinIME.pickSuggestionManually(SuggestedWordInfo("🌵", "", 0, SuggestedWordInfo.KIND_CORRECTION,
            helium314.keyboard.agent.EmojiSuggestions.DICTIONARY, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
        memory.clear(latinIME)
        try {
            // the strip shows the word at the cursor although nobody writes it, and it is tapped
            field("")
            chainInput("hallo ")
            latinIME.mInputLogic.mConnection.commitText("Muster Entenhausen", 1)
            val shown = latinIME.mInputLogic.touchedWordForStrip()!!
            latinIME.mInputLogic.setSuggestedWords(shown)
            latinIME.pickSuggestionManually(shown.getInfo(0))
            assertEquals("hallo Muster Entenhausen", text.trim())
            assertFalse("entenhausen" in learned())
            // a word of the field was deleted letter by letter; the next one is the owner's
            field("entenhausen")
            setCursorPosition(11)
            repeat(11) { functionalKeyPress(KeyCode.DELETE) }
            assertEquals("", text)
            pickSuggestion("Sparring")
            assertEquals(listOf("sparring"), learned())
            // the owner's word ends without a key: the dictation page opens
            field("")
            chainInput("heute sparring")
            assertTrue(latinIME.mInputLogic.endWordAsShown())
            setCursorPosition(9)
            setCursorPosition(14)
            assertEquals(listOf("sparring"), learned())
            // a picked word is shortened, a typo is mended in the middle of the word: both stay the owner's
            field("")
            chainInput("spar")
            pickSuggestion("Sparrings")
            functionalKeyPress(KeyCode.DELETE)
            assertEquals("Sparring", text)
            chainInput(" ")
            assertEquals(listOf("sparring"), learned())
            field("")
            chainInput("sparing ")
            setCursorPosition(4)
            chainInput("r")
            assertEquals("sparring ", text)
            setCursorPosition(9)
            assertEquals(listOf("sparring"), learned())
            // ... but not a letter in the middle of a word that stood in the field
            field("hallo sparing ")
            setCursorPosition(10)
            chainInput("r")
            assertEquals("hallo sparring ", text)
            setCursorPosition(15)
            assertEquals(emptyList(), learned())
            // the app starts its field anew in the middle of a word
            field("")
            chainInput("spar")
            latinIME.mInputLogic.mConnection.finishComposingText() // as the app does
            latinIME.mInputLogic.startInput("", Settings.getValues())
            setCursorPosition(3)
            setCursorPosition(4)
            chainInput("ring ")
            assertEquals("sparring ", text)
            assertEquals(listOf("sparring"), learned())
            // the word an emoji of the strip replaces is part of a password
            field("")
            chainInput("77!kaktus")
            pickEmojiInStrip()
            assertEquals(emptyList(), words())
            field("")
            chainInput("mein kaktus")
            pickEmojiInStrip()
            assertEquals(listOf("kaktus"), words())
        } finally { memory.clear(latinIME) }
    }

    // stage 136, second review: the emoji is taken for the word that will stand there, not for its typo
    @Test fun anEmojiIsRememberedForTheCorrectedWord() = withEmojiKeywords {
        val memory = helium314.keyboard.agent.EmojiMemory
        helium314.keyboard.agent.EmojiSuggestions.setModelForTest(
            dev.agentkeyboard.core.EmojiModel.read(latinIME.assets.open("emoji_model.bin").use { it.readBytes() }))
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        memory.clear(latinIME)
        try {
            chainInput("heute sparrng")
            val typed = SuggestedWordInfo("sparrng", "", 0, 0, null, 0, 0)
            inputLogic.setSuggestedWords(SuggestedWords(arrayListOf(typed, SuggestedWordInfo("sparring", "", 0, 0, null, 0, 0)), null, typed, false, true, false, 0, 0))
            assertEquals("heute sparring", latinIME.agentTextBeforeEmoji.toString())
            latinIME.onAgentEmojiPicked("🥋")
            latinIME.onTextInput("🥋")
            assertEquals("heute sparring🥋", text)
            assertEquals(listOf("sparring"), memory.all(latinIME).map { it.word })
        } finally { memory.clear(latinIME) }
    }

    /**
     * Stage 25a with the real host and the real image sink: the typed emojis go only after the field
     * took the image. A refusing app or blocked input keeps them; a rich-text editor that puts the
     * image at the cursor keeps them with a fitting message (P83).
     */
    @Test fun typedEmojiPairStaysWhenTheFieldDoesNotTakeTheImage() {
        val mixer = helium314.keyboard.agent.commands.EmojiMixer
        val png = java.io.ByteArrayOutputStream().also {
            android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
                .apply { eraseColor(android.graphics.Color.RED) }.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        val http = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
                .body(with(okhttp3.ResponseBody.Companion) { png.toResponseBody(with(okhttp3.MediaType.Companion) { "image/png".toMediaType() }) }).build()
        }.build()
        val posted = java.util.Collections.synchronizedList(mutableListOf<() -> Unit>())
        fun settle() {
            val done = java.util.concurrent.CountDownLatch(1)
            mixer.afterWork { done.countDown() }
            assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS))
            val pending = synchronized(posted) { posted.toList().also { posted.clear() } }
            pending.forEach { it() }
        }
        fun toast() = org.robolectric.shadows.ShadowToast.getTextOfLatestToast()
        forgetFileProviderRoots()
        mixer.resetForTest() // the real sink: the field's own answer
        try {
            mixer.calls = { http }
            mixer.toMain = { posted += it }
            mixer.cache(latinIME).clear()
            ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/png")
            setText("")
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            mixer.table(latinIME)
            settle()
            chainInput("Na ")
            input(0x1F436)
            input(0x1F525)
            val strip = android.widget.FrameLayout(latinIME)
            fun chip() = ((helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup)
                .getChildAt(0) as android.view.ViewGroup).getChildAt(0) as android.widget.TextView
            chip().performClick()
            settle()
            val commits = mutableListOf<String>()
            // the app refuses the image: the emojis stay, and the toast says why
            ShadowInputMethodService.contentCommit = { commits += it.contentUri.toString(); false }
            val sticker = chip()
            assertTrue(sticker.text.toString().endsWith(latinIME.getString(R.string.agent_emoji_mix_insert)))
            sticker.performClick()
            assertEquals(1, commits.size)
            assertEquals("Na 🐶🔥", text)
            assertEquals(latinIME.getString(R.string.agent_image_not_inserted), toast())
            // a rich-text editor puts the image at the cursor as an object character: it went in, the emojis stay
            ShadowInputMethodService.contentCommit = {
                commits += it.contentUri.toString()
                ShadowInputMethodService.text = textBeforeCursor + "￼" + textAfterCursor
                ShadowInputMethodService.selectionStart++
                ShadowInputMethodService.selectionEnd++
                true
            }
            chip().performClick()
            assertEquals(2, commits.size)
            assertEquals("Na 🐶🔥￼", text)
            assertEquals(latinIME.getString(R.string.agent_image_inserted_text_kept), toast())
            // review build 12: any other change before the cursor (typing on) is not "the app placed it"
            setText("Na 🐶🔥")
            ShadowInputMethodService.contentCommit = {
                commits += it.contentUri.toString()
                ShadowInputMethodService.text = textBeforeCursor + "x" + textAfterCursor
                ShadowInputMethodService.selectionStart++
                ShadowInputMethodService.selectionEnd++
                true
            }
            chip().performClick()
            assertEquals(3, commits.size)
            assertEquals("Na 🐶🔥x", text)
            assertTrue(toast() != latinIME.getString(R.string.agent_image_inserted_text_kept))
            // input blocked (an unclear edit waits for the editor): nothing is committed, the emojis stay
            setText("Na 🐶🔥")
            val again = chip()
            latinIME.agentEditorController.onUnclearEdit()
            assertTrue(latinIME.agentEditorController.isBlockingInput)
            again.performClick()
            assertEquals(3, commits.size) // nothing new committed
            assertEquals("Na 🐶🔥", text)
            assertEquals(latinIME.getString(R.string.agent_image_not_inserted), toast())
        } finally {
            mixer.cache(latinIME).clear()
            mixer.resetForTest()
        }
    }

    /** `@qr` and Emoji-Mix share the real image sink: true only when the field took the image. */
    @Test fun typedCommandImageSinkReportsTheFieldsAnswer() {
        val sink = helium314.keyboard.agent.commands.QrCommand.SYSTEM_SINK
        val content = androidx.core.view.inputmethod.InputContentInfoCompat(android.net.Uri.parse("content://test.provider/qr.png"),
            android.content.ClipDescription("QR", arrayOf("image/png")), null)
        val commits = mutableListOf<Boolean>()
        var accepts = true
        ShadowInputMethodService.contentCommit = { commits += accepts; accepts }
        ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/gif")
        setText("@qr hi")
        assertFalse(sink.insert(latinIME, content), "the field does not declare PNG")
        assertEquals(emptyList(), commits)
        ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/png")
        assertTrue(sink.insert(latinIME, content))
        accepts = false
        assertFalse(sink.insert(latinIME, content), "the app refused it")
        assertEquals(listOf(true, false), commits)
        assertFalse(sink.insert(android.content.ContextWrapper(latinIME), content), "not the keyboard")
        accepts = true
        latinIME.agentEditorController.onUnclearEdit()
        assertFalse(sink.insert(latinIME, content), "input is blocked")
        assertEquals(2, commits.size)
    }

    @Test fun typedCommandLanguageChoiceSurvivesTheAppRestartingTheField() {
        // the owner's round trip: de -> es -> en -> de, each by a chip in an otherwise empty field
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        val english = SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first()
        // only the language's own popup keys, so "ä" comes from German alone; subtypes saved per app
        latinIME.prefs().edit { putString(Settings.PREF_MORE_POPUP_KEYS, "normal"); putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, true) }
        for (subtype in listOf(german, spanish, english)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        // the app asks for German (hint locale), like an app in a German system
        fun field(id: Int) = EditorInfo().apply {
            inputType = currentInputType; packageName = "com.example"; fieldId = id
            hintLocales = android.os.LocaleList(Locale.GERMANY)
        }
        ShadowInputMethodService.currentPackageName = "com.example"
        ShadowInputMethodService.currentFieldId = 7
        try {
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            latinIME.switchToSubtype(english)
            latinIME.switchToSubtype(german)
            assertEquals("ä", popupsOfA().firstOrNull())
            // one field of one app throughout; it is empty again after each chip
            setText("")
            latinIME.mHandler.onStartInput(field(7), false)
            handleMessages()
            assertEquals(german, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            for ((word, wanted) in listOf("@spanisch" to spanish, "@englisch" to english, "@deutsch" to german)) {
                chainInput(word)
                val strip = android.widget.FrameLayout(latinIME)
                val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup
                (chips.getChildAt(0) as android.view.ViewGroup).getChildAt(0).performClick()
                assertEquals("", text)
                assertEquals(wanted, RichInputMethodManager.getInstance().currentSubtype.rawSubtype, word)
                // the emptied field restarts: before the fix the German hint switched straight back
                latinIME.mHandler.onStartInput(field(7), true)
                latinIME.mHandler.onStartInputView(field(7), true)
                handleMessages()
                assertEquals(wanted, RichInputMethodManager.getInstance().currentSubtype.rawSubtype, "$word after the restart")
                assertEquals(helium314.keyboard.latin.RichInputMethodSubtype.get(wanted).locale, Settings.getValues().mLocale)
                assertEquals(wanted == german, "ä" in popupsOfA(), word)
                // the owner missed the umlauts after en -> de: all German letters must be back
                // (Spanish has its own "ü", so only the German side is checked for every letter)
                if (wanted == german) for ((letter, umlaut) in listOf('a' to "ä", 'o' to "ö", 'u' to "ü", 's' to "ß"))
                    assertTrue(umlaut in popupsOf(letter), "$word: $umlaut on $letter")
            }
            // the same as the built-in switch: identical subtype, settings locale and popup keys
            val viaCommand = popupsOfA()
            latinIME.switchToSubtype(english)
            latinIME.switchToSubtype(german)
            assertEquals(viaCommand, popupsOfA())
            // the same field restarting keeps a command's choice
            latinIME.switchToSubtypeByCommand(spanish)
            latinIME.mHandler.onStartInput(field(7), true)
            handleMessages()
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            // another field is a new context again: its hint locale counts as before
            latinIME.mHandler.onStartInput(field(8), false)
            handleMessages()
            assertEquals(german, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
        } finally {
            helium314.keyboard.agent.commands.SubtypeChoice.clear()
            for (subtype in listOf(spanish, german)) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        }
    }

    @Test fun typedCommandGermanChoiceKeepsUmlautsWithAnEnglishHintAndNoPerAppLanguage() {
        // the likely setup on the owner's phone: "language per app" off (default), the app hints English
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val english = SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first()
        latinIME.prefs().edit { putString(Settings.PREF_MORE_POPUP_KEYS, "normal"); putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
        for (subtype in listOf(german, english)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        fun field() = EditorInfo().apply {
            inputType = currentInputType; packageName = "com.example"; fieldId = 9
            hintLocales = android.os.LocaleList(Locale.US)
        }
        ShadowInputMethodService.currentPackageName = "com.example"
        ShadowInputMethodService.currentFieldId = 9
        try {
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            latinIME.switchToSubtype(english)
            setText("")
            latinIME.mHandler.onStartInput(field(), false)
            handleMessages()
            assertEquals(english, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            chainInput("@deutsch")
            val strip = android.widget.FrameLayout(latinIME)
            val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup
            (chips.getChildAt(0) as android.view.ViewGroup).getChildAt(0).performClick()
            assertEquals(german, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            latinIME.mHandler.onStartInput(field(), true)
            latinIME.mHandler.onStartInputView(field(), true)
            handleMessages()
            assertEquals(german, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            for ((letter, umlaut) in listOf('a' to "ä", 'o' to "ö", 'u' to "ü", 's' to "ß"))
                assertTrue(umlaut in popupsOf(letter), "$umlaut on $letter")
        } finally {
            helium314.keyboard.agent.commands.SubtypeChoice.clear()
            SubtypeSettings.removeEnabledSubtype(latinIME, german)
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        }
    }

    // ---- fork, stage 52: the unified command system with the real host ----

    /** German, Spanish and English enabled, two apps known, nothing set; [block] runs in the app "com.other". */
    private fun withUnifiedCommands(block: (german: InputMethodSubtype, spanish: InputMethodSubtype, english: InputMethodSubtype) -> Unit) {
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        val english = SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first()
        val language = helium314.keyboard.agent.commands.LanguageCommand
        val apps = helium314.keyboard.agent.commands.InstalledApps
        val system = helium314.keyboard.agent.commands.CommandSystem
        val schedule = system.schedule
        for (subtype in listOf(german, spanish, english)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        language.subtypes = { listOf(german, spanish, english) }
        apps.source = helium314.keyboard.agent.commands.InstalledApps.Source {
            listOf(dev.agentkeyboard.core.CommandGrammar.AppName("com.example", "Example"),
                dev.agentkeyboard.core.CommandGrammar.AppName("com.duolingo", "Duolingo"))
        }
        system.schedule = { _, _ -> } // the undo ends by the clock here; the test handler would run it at once
        helium314.keyboard.agent.commands.CommandAppSettings.clearForTest(latinIME)
        ShadowInputMethodService.currentPackageName = "com.other"
        ShadowInputMethodService.currentFieldId = 4
        try {
            latinIME.switchToSubtype(english)
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            block(german, spanish, english)
        } finally {
            system.dropUndo()
            system.schedule = schedule
            helium314.keyboard.agent.commands.CommandAppSettings.clearForTest(latinIME)
            helium314.keyboard.agent.commands.SubtypeChoice.clear()
            apps.source = helium314.keyboard.agent.commands.InstalledApps.SYSTEM
            language.subtypes = language.defaultSubtypes
            for (subtype in listOf(german, spanish)) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        }
    }

    /** The chips the real strip shows now. */
    private fun stripChips(): List<android.widget.TextView> {
        val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, android.widget.FrameLayout(latinIME))
            as? android.view.ViewGroup ?: return emptyList()
        val row = chips.getChildAt(0) as android.view.ViewGroup
        return (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView }
    }

    private fun colourOver(text: CharSequence, part: String): Int? {
        val spanned = text as android.text.Spanned
        val start = text.toString().indexOf(part)
        assertTrue(start >= 0, "$part in $text")
        return spanned.getSpans(start, start + part.length, android.text.style.ForegroundColorSpan::class.java)
            .firstOrNull { spanned.getSpanStart(it) <= start && spanned.getSpanEnd(it) >= start + part.length }?.foregroundColor
    }

    @Test fun unifiedCommandPreviewIsColouredAndATapRunsItOnceWithUndo() = withUnifiedCommands { _, spanish, _ ->
        val settings = helium314.keyboard.agent.commands.CommandAppSettings
        val typed = "@lang example spanish; @guard duolingo off"
        chainInput("hi $typed")
        assertEquals("hi $typed", text) // nothing corrected
        val preview = stripChips().single()
        val dark = helium314.keyboard.agent.commands.CommandColors.isDark(helium314.keyboard.agent.KeyboardCommands.chipBackground())
        fun colour(role: dev.agentkeyboard.core.CommandGrammar.Role) = helium314.keyboard.agent.commands.CommandColors.of(role, dark)
        assertEquals(colour(dev.agentkeyboard.core.CommandGrammar.Role.AREA), colourOver(preview.text, latinIME.getString(R.string.agent_unified_area_lang)))
        assertEquals(colour(dev.agentkeyboard.core.CommandGrammar.Role.TARGET), colourOver(preview.text, "Example"))
        assertEquals(colour(dev.agentkeyboard.core.CommandGrammar.Role.VALUE), colourOver(preview.text, "Español (ES)"))
        assertEquals(colour(dev.agentkeyboard.core.CommandGrammar.Role.SEPARATOR), colourOver(preview.text, ";"))
        assertEquals(colour(dev.agentkeyboard.core.CommandGrammar.Role.ACTION), colourOver(preview.text, latinIME.getString(R.string.agent_unified_off)))
        assertTrue(settings.languages(latinIME).isEmpty()) // nothing before the tap
        preview.performClick()
        handleMessages()
        assertEquals("hi ", text) // the whole chain went in one commit
        checkConnectionConsistency()
        assertEquals(spanish, settings.language(latinIME, "com.example")?.let { settings.resolve(it)?.rawSubtype })
        assertEquals(false, settings.guard(latinIME, "com.duolingo"))
        preview.performClick() // a second tap does nothing
        assertEquals("hi ", text)
        // "Undo" where the command was; it changes the settings back, the text stays
        val undo = stripChips().single()
        assertEquals(latinIME.getString(R.string.agent_unified_undo), undo.text.toString())
        undo.performClick()
        handleMessages()
        assertTrue(settings.languages(latinIME).isEmpty())
        assertTrue(settings.guards(latinIME).isEmpty())
        assertEquals("hi ", text)
        assertTrue(stripChips().none { it.text.toString() == latinIME.getString(R.string.agent_unified_undo) })
    }

    /** Review M1 of stage 59: Enter inside a typed `@ki` question and the field's editor action. */
    private fun enterInQuestion(inputType: Int, imeOptions: Int, label: CharSequence? = null, typed: String = "@ki Frage",
                                content: String = ""): Pair<List<Int>, String> {
        currentInputType = inputType
        ShadowInputMethodService.currentActionLabel = label
        ShadowInputMethodService.currentActionId = if (label != null) 77 else 0
        ShadowInputMethodService.editorActions.clear()
        composingStart = -1; composingEnd = -1 // nothing composing from the earlier field
        helium314.keyboard.agent.KeyboardCommands.load(latinIME, null) // no state of an earlier test
        startField("com.example", imeOptions, content = content)
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        if (content.isEmpty()) chainInput(typed)
        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER))
        handleMessages()
        return ShadowInputMethodService.editorActions.toList() to text
    }

    @Test fun enterInsideAKiQuestionNeverPerformsTheFieldsEditorAction() {
        val single = InputType.TYPE_CLASS_TEXT
        val multi = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        val noEnterAction = EditorInfo.IME_FLAG_NO_ENTER_ACTION
        val toast = { org.robolectric.shadows.ShadowToast.getTextOfLatestToast() }
        val hint = latinIME.getString(R.string.agent_command_enter_blocked)
        val none = emptyList<Int>()
        // action SEND, single line: the key is taken, nothing is inserted, one toast says why
        org.robolectric.shadows.ShadowToast.reset()
        assertEquals(none to "@ki Frage", enterInQuestion(single, EditorInfo.IME_ACTION_SEND))
        assertEquals(hint, toast())
        // the toast comes once per command: a second Enter inside the same question stays quiet
        org.robolectric.shadows.ShadowToast.reset()
        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER)); handleMessages()
        assertNull(toast())
        assertEquals("@ki Frage", text)
        assertEquals(none, ShadowInputMethodService.editorActions)
        // action SEND, multi-line (and no NO_ENTER_ACTION flag): no action, the line break goes in through the engine
        assertEquals(none to "@ki Frage\n", enterInQuestion(multi, EditorInfo.IME_ACTION_SEND))
        checkConnectionConsistency()
        assertEquals(none to "@ki Frage\n",
            enterInQuestion(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE, EditorInfo.IME_ACTION_DONE))
        // NO_ENTER_ACTION: the engine's own line break, as before, single-line or multi-line
        assertEquals(none to "@ki Frage\n", enterInQuestion(single, EditorInfo.IME_ACTION_SEND or noEnterAction))
        assertEquals(none to "@ki Frage\n", enterInQuestion(multi, EditorInfo.IME_ACTION_SEND or noEnterAction))
        // action NONE: line break
        assertEquals(none to "@ki Frage\n", enterInQuestion(single, EditorInfo.IME_ACTION_NONE))
        // a custom action label: held, single line (nothing inserted) and multi-line (line break)
        assertEquals(none to "@ki Frage", enterInQuestion(single, 0, label = "Los"))
        assertEquals(none to "@ki Frage\n", enterInQuestion(multi, 0, label = "Los"))
        // UNSPECIFIED (the default imeOptions of most fields): held like any action
        assertEquals(none to "@ki Frage", enterInQuestion(single, EditorInfo.IME_ACTION_UNSPECIFIED))
        assertEquals(none to "@ki Frage\n", enterInQuestion(multi, EditorInfo.IME_ACTION_UNSPECIFIED))
        // @translate is held the same way
        assertEquals(none to "@translate \"hallo\" spanisch",
            enterInQuestion(single, EditorInfo.IME_ACTION_SEND, typed = "@translate \"hallo\" spanisch"))
    }

    @Test fun enterKeepsTodaysBehaviourWithoutAQuestion() {
        val single = InputType.TYPE_CLASS_TEXT
        val send = listOf(EditorInfo.IME_ACTION_SEND)
        // a bare @ki has no question yet: the app's action
        assertEquals(send to "@ki", enterInQuestion(single, EditorInfo.IME_ACTION_SEND, typed = "@ki"))
        // normal text after a question that two empty lines ended: Enter is the app's again
        assertEquals(send to "@ki Frage\n\n\nweiter", enterInQuestion(single, EditorInfo.IME_ACTION_SEND, content = "@ki Frage\n\n\nweiter"))
        // one empty line between paragraphs does not end it
        assertEquals(emptyList<Int>() to "@ki Frage\n\nzweiter", enterInQuestion(single, EditorInfo.IME_ACTION_SEND, content = "@ki Frage\n\nzweiter"))
        // an e-mail address with @ki inside is no command
        assertEquals(send to "mail@ki Frage", enterInQuestion(single, EditorInfo.IME_ACTION_SEND, content = "mail@ki Frage"))
    }

    @Test fun unifiedCommandEnterRunsOnlyOneHarmlessReading() = withUnifiedCommands { _, spanish, _ ->
        val settings = helium314.keyboard.agent.commands.CommandAppSettings
        fun enter() {
            latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER))
            handleMessages()
        }
        chainInput("@lang example spanish")
        enter()
        assertEquals("", text) // run; Enter neither typed nor sent
        checkConnectionConsistency()
        assertEquals(spanish, settings.language(latinIME, "com.example")?.let { settings.resolve(it)?.rawSubtype })
        // deleting needs the tap: Enter is taken, the command stays, nothing changes
        chainInput("@lang example del")
        enter()
        assertEquals("@lang example del", text)
        assertNotNull(settings.language(latinIME, "com.example"))
        // a hardware Enter too
        val down = android.view.KeyEvent(0L, 0L, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_ENTER, 0)
        assertTrue(latinIME.onKeyDown(android.view.KeyEvent.KEYCODE_ENTER, down))
        assertEquals("@lang example del", text)
        assertNotNull(settings.language(latinIME, "com.example"))
        // in a password field there is no command: Enter is the engine's
        setText("")
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        latinIME.mHandler.onStartInput(EditorInfo().apply { inputType = currentInputType; packageName = "com.other" }, true)
        handleMessages()
        setText("@lang example del")
        assertFalse(helium314.keyboard.agent.KeyboardCommands.onEnter(latinIME))
        assertTrue(stripChips().isEmpty())
    }

    @Test fun unifiedCommandLanguagePerAppAppliesWithTheSwitchOff() = withUnifiedCommands { _, spanish, english ->
        // "Sprache pro App" off, as on the owner's phone
        latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
        fun field(pkg: String, id: Int) = EditorInfo().apply { inputType = currentInputType; packageName = pkg; fieldId = id }
        setText("")
        latinIME.mHandler.onStartInput(field("com.other", 4), false)
        handleMessages()
        chainInput("@lang example spanish")
        stripChips().single().performClick()
        handleMessages()
        assertEquals("", text)
        assertEquals(english, RichInputMethodManager.getInstance().currentSubtype.rawSubtype) // another app: no switch here
        // a field of that app starts: its language
        ShadowInputMethodService.currentPackageName = "com.example"
        latinIME.mHandler.onStartInput(field("com.example", 3), false)
        handleMessages()
        assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
        // an app without one gets the language from before, as HeliBoard does for its own per-app language
        ShadowInputMethodService.currentPackageName = "com.other"
        latinIME.mHandler.onStartInput(field("com.other", 4), false)
        handleMessages()
        assertEquals(english, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
        assertFalse(latinIME.prefs().getBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, true))
    }

    @Test fun unifiedCommandTextAfterAnAreaWordKeepsEnterAndTheSnippetFields() = withUnifiedCommands { _, _, _ ->
        // review of stage 52 (findings 1-3) with the real host and engine
        val commands = helium314.keyboard.agent.KeyboardCommands
        val snip = helium314.keyboard.agent.commands.SnipCommand
        snip.source = helium314.keyboard.agent.commands.SnipCommand.Source {
            listOf(helium314.keyboard.agent.commands.Snippet("adr", "{?Name} in {?Ort}"))
        }
        try {
            // normal text after an area word: Enter is the engine's, the words are not kept from the correction
            chainInput("Hallo @gruppe wer kommt heute")
            assertFalse(commands.guardsTextBefore(text)) // what the strip update gives the guard (suppressesCorrection)
            assertFalse(commands.onEnter(latinIME))
            setText("")
            chainInput("@mem")
            assertFalse(commands.onEnter(latinIME))
            // an unknown app before a language: Enter is taken, nothing is sent or run
            setText("")
            chainInput("@lang foo spanish")
            assertTrue(commands.guardsTextBefore(text))
            latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER))
            handleMessages()
            assertEquals("@lang foo spanish", text)
            assertTrue(helium314.keyboard.agent.commands.CommandAppSettings.languages(latinIME).isEmpty())
            // an area word earlier on the line does not take the snippet: its fields work with Enter (stage 42)
            setText("")
            chainInput("@gruppe hey, hier meine Adresse: @snip adr")
            stripChips().single().performClick()
            handleMessages()
            assertEquals("@gruppe hey, hier meine Adresse: @snip adr Name: ", text)
            chainInput("Anna")
            latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER))
            handleMessages()
            assertEquals("@gruppe hey, hier meine Adresse: @snip adr Ort: ", text)
            chainInput("Rom")
            latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(Constants.CODE_ENTER))
            handleMessages()
            assertEquals("@gruppe hey, hier meine Adresse: Anna in Rom", text)
            checkConnectionConsistency()
        } finally {
            snip.source = helium314.keyboard.agent.commands.SnipCommand.Source { helium314.keyboard.agent.commands.SnippetStore(it).read() }
            snip.reset()
        }
    }

    @Test fun unifiedCommandLanguageKeySwitchInTheAppSurvivesARestartOfTheField() = withUnifiedCommands { german, spanish, _ ->
        // review of stage 52 (finding 4, P219): "Sprache pro App" off, the app has a command language
        latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
        helium314.keyboard.agent.commands.CommandAppSettings.setLanguage(latinIME, "com.example",
            with(helium314.keyboard.latin.settings.SettingsSubtype) { spanish.toSettingsSubtype() }.toPref())
        fun field(id: Int) = EditorInfo().apply { inputType = currentInputType; packageName = "com.example"; fieldId = id }
        fun current() = RichInputMethodManager.getInstance().currentSubtype.rawSubtype
        ShadowInputMethodService.currentPackageName = "com.example"
        ShadowInputMethodService.currentFieldId = 3
        setText("")
        latinIME.mHandler.onStartInput(field(3), false)
        handleMessages()
        assertEquals(spanish, current())
        // the language key in the field (the way of HeliBoard's own switch), then the app restarts the field after sending
        latinIME.switchToNextSubtype()
        handleMessages()
        val chosen = current()
        assertNotEquals(spanish, chosen)
        latinIME.mHandler.onStartInput(field(3), true)
        handleMessages()
        assertEquals(chosen, current()) // kept, not the app's language again
        latinIME.mHandler.onStartInput(field(3), false)
        handleMessages()
        assertEquals(chosen, current()) // the same field started again
        // another field of the app starts in its language again
        latinIME.mHandler.onStartInput(field(5), false)
        handleMessages()
        assertEquals(spanish, current())
        // a switch to the app's own language keeps nothing: a restart stays there
        latinIME.switchToSubtype(german)
        latinIME.switchToSubtype(spanish)
        latinIME.mHandler.onStartInput(field(5), true)
        handleMessages()
        assertEquals(spanish, current())
        // second review (P219): the automatic switch of the field start (here the field's hint) is no
        // choice of the user; when the same field restarts without the hint, the app's language applies
        val hinted = field(6).apply { hintLocales = android.os.LocaleList(Locale.GERMANY) }
        ShadowInputMethodService.currentFieldId = 6
        latinIME.mHandler.onStartInput(hinted, false)
        handleMessages()
        assertEquals(german, current())
        latinIME.mHandler.onStartInput(field(6), true)
        handleMessages()
        assertEquals(spanish, current())
    }

    // ---- fork, stage 51: the autocorrection follows the language, words of other languages ----

    private val germanSubtype get() = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
    private val spanishSubtype get() = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
    private val englishSubtype get() = SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first()

    /** The facilitator Suggest asks (LatinIME's, the real one). */
    private val facilitatorInUse get() = inputLogic.mSuggest.let { s ->
        Suggest::class.java.getDeclaredField("mDictionaryFacilitator").apply { isAccessible = true }.get(s) as DictionaryFacilitator }

    /** The languages of the facilitator's dictionary groups in their order (the first is the main one). */
    private fun groupLanguages(): List<String> {
        val field = DictionaryFacilitatorImpl::class.java.getDeclaredField("dictionaryGroups").apply { isAccessible = true }
        return (field.get(facilitatorInUse) as List<*>).map { group ->
            (group!!.javaClass.getDeclaredMethod("getLocale").apply { isAccessible = true }.invoke(group) as Locale).language }
    }

    /** The posted dictionary reset runs and the main dictionaries (word lists) are loaded. */
    private fun settleDictionaries() {
        handleMessages()
        facilitatorInUse.waitForLoadingMainDictionaries(5, java.util.concurrent.TimeUnit.SECONDS)
        handleMessages()
    }

    /** Types [word], lets the strip update as on the device (P176), then the space. */
    private fun typeWord(word: String) {
        chainInput(word)
        updateSuggestions()
        input(' ')
    }

    /** The first chip of the typed language command [command] (e.g. "@sp"), tapped. */
    private fun switchByCommand(command: String) {
        chainInput(command)
        val strip = android.widget.FrameLayout(latinIME)
        val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup
        (chips.getChildAt(0) as android.view.ViewGroup).getChildAt(0).performClick()
        settleDictionaries()
    }

    /** A new, empty field: also a new place for the memory and the words of other languages (P187). */
    private fun newField() {
        setText("")
        helium314.keyboard.agent.Memory.onFieldChanged(latinIME)
        helium314.keyboard.agent.ForeignWords.onFieldChanged(latinIME)
    }

    /** [subtype] with [secondary] as its second language (multilingual typing), enabled instead of the plain one. */
    private fun withSecondary(subtype: InputMethodSubtype, secondary: String): InputMethodSubtype {
        SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        val from = with(helium314.keyboard.latin.settings.SettingsSubtype) { subtype.toSettingsSubtype() }
        val to = from.with(Constants.Subtype.ExtraValue.SECONDARY_LOCALES, secondary)
        helium314.keyboard.latin.utils.SubtypeUtilsAdditional.changeAdditionalSubtype(from, to, latinIME)
        return SubtypeSettings.getEnabledSubtypes(true).first { with(helium314.keyboard.latin.settings.SettingsSubtype) { it.toSettingsSubtype() } == to }
    }

    private fun foreignWords(withCandidates: Boolean = false) =
        helium314.keyboard.agent.ForeignWords.all(latinIME, withCandidates).map { Triple(it.language, it.word, it.from) }

    /**
     * Stage 51: the real facilitator with [lists] as main dictionaries (ShadowWordListDictionaries),
     * [subtypes] enabled (the first in use), a field with autocorrection and no automatic capitals,
     * "Personalisierte Vorschläge" on; checks of other languages run at once. Everything is restored after [body].
     */
    private fun withLanguages(lists: Map<String, Map<String, Int>>, vararg subtypes: InputMethodSubtype, body: () -> Unit) {
        val foreign = helium314.keyboard.agent.ForeignWords
        val worker = foreign.worker
        WordLists.reset()
        WordLists.lists = lists
        for (subtype in subtypes) if (subtype !in SubtypeSettings.getEnabledSubtypes(false)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CAP, false); putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        foreign.worker = java.util.concurrent.Executor { it.run() }
        TypoMemory.clear(latinIME)
        fieldMemory.clear(latinIME)
        foreign.clear(latinIME)
        try {
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            latinIME.switchToSubtype(subtypes.first())
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
            settleDictionaries()
            newField()
            body()
        } finally {
            foreign.clear(latinIME)
            foreign.worker = worker
            TypoMemory.clear(latinIME)
            fieldMemory.clear(latinIME)
            WordLists.reset()
            helium314.keyboard.agent.commands.SubtypeChoice.clear()
            for (subtype in subtypes) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        }
    }

    private val wordsDeEs get() = mapOf(
        "de" to WordLists.of("danke", "hold", "Haus", "sehr", "gut"),
        "es" to WordLists.of("hola", "gracias", "mucho", "casa"),
        "en" to WordLists.of("hold", "house", "thanks"),
    )

    // (a) the owner: "Die Autokorrektur muss sich beim Umstellen der Sprache auch umstellen."
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 the autocorrection follows the language commands, de and es`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            assertEquals(listOf("de"), groupLanguages())
            typeWord("dankw")
            assertEquals("danke ", text)
            switchByCommand("@sp")
            assertEquals(spanishSubtype, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            assertEquals(listOf("es"), groupLanguages())
            assertEquals("es", settingsValues.mLocale.language)
            typeWord("graciax")
            typeWord("dankw")
            assertEquals("danke gracias dankw ", text) // Spanish corrections only
            switchByCommand("@deutsch")
            assertEquals(listOf("de"), groupLanguages())
            typeWord("graciax")
            typeWord("dankw")
            assertEquals("danke gracias dankw graciax danke ", text)
        }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 switching between German with Spanish and Spanish with German makes Spanish the main language`() {
        val lists = mapOf("de" to WordLists.of("danke:200", "sehr:200", "gut:200", "Mut:100"), "es" to WordLists.of("muy:250", "gracias:200"))
        val germanSpanish = withSecondary(germanSubtype, "es")
        val spanishGerman = withSecondary(spanishSubtype, "de")
        withLanguages(lists, germanSpanish, spanishGerman) {
            assertEquals(listOf("de", "es"), groupLanguages())
            for (word in listOf("danke", "sehr", "gut")) {
                typeWord(word)
                // what every committed word does on the device (the test's shadow of addToUserHistory skips it)
                facilitatorInUse.adjustConfidences(word, false)
            }
            typeWord("mui")
            assertEquals("danke sehr gut Mut ", text) // German is the language in use
            switchByCommand("@sp")
            typeWord("mui")
            // before stage 51 "Mut": the same two languages counted as the same settings, German stayed
            // the main language and kept its confidence
            assertEquals("danke sehr gut Mut muy ", text)
            assertEquals(listOf("es", "de"), groupLanguages())
            assertEquals("es", facilitatorInUse.mainLocale.language)
            assertEquals("es", facilitatorInUse.currentLocale.language)
            switchByCommand("@deutsch")
            assertEquals(listOf("de", "es"), groupLanguages())
            assertEquals("de", facilitatorInUse.currentLocale.language)
        }
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 a subtype's own language comes first, also with German as second language`() {
        val spanishGerman = withSecondary(spanishSubtype, "de")
        val englishGerman = withSecondary(englishSubtype, "de")
        withLanguages(wordsDeEs, spanishGerman, englishGerman) {
            // before stage 51 a hash set ordered the languages: German came first and was preferred
            assertEquals(listOf("es", "de"), groupLanguages())
            assertEquals("es", facilitatorInUse.currentLocale.language)
            switchByCommand("@eng")
            assertEquals(listOf("en", "de"), groupLanguages())
            assertEquals("en", facilitatorInUse.mainLocale.language)
            assertEquals("en", facilitatorInUse.currentLocale.language)
        }
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 learned typo pairs and field corrections stay in their language`() = withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        reloadSettings()
        fun pickedThreeTimes(typed: String, meant: String) = repeat(3) {
            chainInput(typed); updateSuggestions(); pickSuggestion(meant); input(' ')
        }
        fun typedInNewField(word: String): String { newField(); typeWord(word); return text }
        // stage 20b, German
        pickedThreeTimes("dnake", "danke")
        assertEquals("danke ", typedInNewField("dnake"))
        switchByCommand("@sp")
        assertEquals("dnake ", typedInNewField("dnake")) // before stage 51: the German word in Spanish text
        // stage 20b, Spanish
        pickedThreeTimes("graicas", "gracias")
        assertEquals("gracias ", typedInNewField("graicas"))
        switchByCommand("@deutsch")
        assertEquals("graicas ", typedInNewField("graicas"))
        // stage 49, learned in a German field twice
        repeat(2) { helium314.keyboard.agent.FieldCorrectionMemory.observed(latinIME, "hsus", "Haus", it + 1L, 4, settingsValues) }
        assertEquals(listOf("de"), fieldMemory.all(latinIME).map { it.language })
        assertEquals("Haus ", typedInNewField("hsus"))
        switchByCommand("@sp")
        assertEquals("hsus ", typedInNewField("hsus"))
        // a pair stored before stage 51 has no language: only where a dictionary of the language knows its word
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME).getSharedPreferences(TypoMemory.FILE, android.content.Context.MODE_PRIVATE)
            .edit { putString("pairs", """[{"typed":"mcuho","meant":[{"word":"mucho","form":"mucho","total":3,"contexts":{}}]}]""") }
        TypoMemory.resetForTest()
        assertEquals("mucho ", typedInNewField("mcuho"))
        switchByCommand("@deutsch")
        assertEquals("mcuho ", typedInNewField("mcuho"))
    }

    // (b) the owner: "dass anderssprachige Wörter, wenn vorher bereits geschrieben, erkannt werden und die Tastatur sich dies merkt"
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 a Spanish word kept once against the German correction stays and is offered later`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype, englishSubtype) {
            typeWord("hola")
            assertEquals("hold ", text) // the German autocorrection
            functionalKeyPress(KeyCode.DELETE) // undone
            assertEquals("hola", text)
            input(' ')
            assertEquals("hola ", text)
            newField()
            typeWord("hola")
            assertEquals("hola ", text) // before stage 51: "hold " again
            assertEquals(listOf(Triple("de", "hola", "es")), foreignWords())
            chainInput("ho")
            updateSuggestions()
            assertTrue("hola" in suggestedWordList(), suggestedWordList().toString())
            assertFalse(inputLogic.mSuggestedWords.mWillAutoCorrect && inputLogic.mSuggestedWords.getWord(1) == "hola", "never the automatic correction")
            // only for German: English still corrects it
            input(' ')
            switchByCommand("@eng")
            newField()
            typeWord("hola")
            assertEquals("hold ", text)
        }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 a word of another language committed as typed counts at the second place, not at the same one`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            typeWord("gracias") // no German word close to it: committed as typed
            assertEquals("gracias ", text)
            assertEquals(emptyList(), foreignWords())
            assertEquals(listOf(Triple("de", "gracias", "es")), foreignWords(withCandidates = true))
            // deleted and typed again at the same place: still once
            repeat("gracias ".length) { functionalKeyPress(KeyCode.DELETE) }
            assertEquals("", text)
            typeWord("gracias")
            assertEquals(emptyList(), foreignWords())
            // a German word is no word of another language
            typeWord("danke")
            assertEquals(listOf(Triple("de", "gracias", "es")), foreignWords(withCandidates = true))
            newField()
            typeWord("gracias")
            chainInput("grac")
            updateSuggestions()
            assertTrue("gracias" in suggestedWordList(), suggestedWordList().toString()) // before stage 51: not offered
            assertEquals(listOf(Triple("de", "gracias", "es")), foreignWords())
            assertFalse(inputLogic.mSuggestedWords.mWillAutoCorrect, "offered, never the automatic correction")
        }

    // stage 48 stays as it is: a change of case is never a matter of the words of other languages
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 a word of this language in another case is no word of another language`() =
        withLanguages(mapOf("de" to WordLists.of("Hand", "danke"), "en" to WordLists.of("hand")), germanSubtype, englishSubtype) {
            typeWord("hand")
            assertEquals("Hand ", text) // the German noun, as before
            functionalKeyPress(KeyCode.DELETE)
            input(' ')
            assertEquals("hand ", text)
            newField()
            typeWord("hand")
            newField()
            typeWord("hand")
            assertEquals("Hand ", text)
            assertEquals(emptyList(), foreignWords(withCandidates = true))
        }

    // ---- fork, stage 60: the language of the sentence so far ----

    private val wordsDeEn get() = mapOf(
        "de" to WordLists.of("Hand", "Name", "Bank", "Job", "für", "dich", "gib", "mir", "deine", "mein", "neuer", "das", "ist", "in", "Team"),
        "en" to WordLists.of("hand", "name", "bank", "job", "fur", "what", "is", "your", "went", "to", "the", "cat", "has", "soft",
            "my", "new", "in", "team", "i"),
    )

    /** [word] typed and committed with a space; the strip is computed with the previous words of the sentence. */
    private fun typeSentenceWord(word: String) {
        chainInput(word)
        updateSuggestions(real = true)
        input(' ')
    }

    /** German with English as second language: [sentence] typed word by word, the text that came out. */
    private fun germanEnglishSentence(sentence: String, lists: Map<String, Map<String, Int>> = wordsDeEn): String {
        var result = ""
        withLanguages(lists, withSecondary(germanSubtype, "en")) {
            assertEquals(listOf("de", "en"), groupLanguages())
            sentence.split(' ').forEach { typeSentenceWord(it) }
            result = text
        }
        return result
    }

    // owner report 2026-11-16: "Englisch wird ins Deutsche übersetzt, auch wenn der Satz komplett in Englisch ist."
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 English words stay in an English sentence`() {
        assertEquals("what is your name ", germanEnglishSentence("what is your name")) // before: "Name"
        assertEquals("i went to the bank ", germanEnglishSentence("i went to the bank")) // before: "Bank"
        assertEquals("my new job ", germanEnglishSentence("my new job")) // before: "Job"
        assertEquals("the cat has soft hand ", germanEnglishSentence("the cat has soft hand")) // before: "Hand"
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 German sentences and the first word keep the old rule`() {
        assertEquals("gib mir deine Hand ", germanEnglishSentence("gib mir deine hand"))
        assertEquals("mein neuer Job ", germanEnglishSentence("mein neuer job"))
        assertEquals("das ist mein Name ", germanEnglishSentence("das ist mein name"))
        assertEquals("Hand ", germanEnglishSentence("hand")) // empty field
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 neutral words, mixed sentences and a new sentence use the old rule`() {
        assertEquals("in Team ", germanEnglishSentence("in team")) // "in" is known to both: the old rule
        assertEquals("in Bank ", germanEnglishSentence("in bank")) // neutral word before
        assertEquals("what ist mein Name ", germanEnglishSentence("what ist mein name")) // English-only and German-only words
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 works with Spanish as second language`() {
        val lists = mapOf("de" to WordLists.of("danke", "Mesa", "Haus", "sehr", "gut"),
            "es" to WordLists.of("mesa", "gracias", "mucho", "casa"))
        fun sentence(sentence: String): String {
            var result = ""
            withLanguages(lists, withSecondary(germanSubtype, "es")) {
                assertEquals(listOf("de", "es"), groupLanguages())
                sentence.split(' ').forEach { typeSentenceWord(it) }
                result = text
            }
            return result
        }
        assertEquals("gracias mesa ", sentence("gracias mesa")) // before: "Mesa"
        assertEquals("mucho gracias mesa ", sentence("mucho gracias mesa"))
        assertEquals("danke Mesa ", sentence("danke mesa")) // German word before: the old rule
        assertEquals("Mesa ", sentence("mesa")) // no evidence
    }

    /** [sentence] typed word by word with [subtype] in use and [lists] as main dictionaries; the text that came out. */
    private fun sentenceIn(subtype: InputMethodSubtype, lists: Map<String, Map<String, Int>>, sentence: String): String {
        var result = ""
        withLanguages(lists, subtype) {
            sentence.split(' ').forEach { typeSentenceWord(it) }
            result = text
        }
        return result
    }

    // second round: with three languages only a language that knows the typed word is evidence
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 with three languages only a language that knows the typed word counts`() {
        val lists = mapOf("de" to WordLists.of("Hand", "Mesa", "gib", "mir"),
            "en" to WordLists.of("hand", "what", "is", "your", "cat"),
            "es" to WordLists.of("mesa", "gracias", "por", "tu"))
        val three = withSecondary(germanSubtype, "en" + Constants.Separators.KV + "es")
        assertEquals("what is your hand ", sentenceIn(three, lists, "what is your hand"))
        assertEquals("gracias por tu Hand ", sentenceIn(three, lists, "gracias por tu hand")) // Spanish is no evidence for an English word
        assertEquals("gracias por tu mesa ", sentenceIn(three, lists, "gracias por tu mesa")) // Spanish typed word, Spanish sentence
        assertEquals("what is your Mesa ", sentenceIn(three, lists, "what is your mesa")) // English is no evidence for a Spanish word
    }

    // second round: a subtype with a region still has the same locale in the groups and in the dictionaries
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 subtypes with a region`() {
        val swissGerman = withSecondary(SubtypeSettings.getResourceSubtypesForLocale("de-CH".constructLocale()).first(), "en-GB")
        assertEquals("what is your name ", sentenceIn(swissGerman, wordsDeEn, "what is your name"))
        assertEquals("gib mir deine Hand ", sentenceIn(swissGerman, wordsDeEn, "gib mir deine hand")) // German sentence: no block
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 an English keyboard with a region`() { // own test: a facilitator keeps the dictionaries of a locale it already loaded
        val britishEnglish = withSecondary(SubtypeSettings.getResourceSubtypesForLocale("en-GB".constructLocale()).first(), "de-CH")
        val lists = mapOf("de" to WordLists.of("das", "ist", "gut", "mein"), "en" to WordLists.of("Gut", "is", "my"))
        assertEquals("das ist gut ", sentenceIn(britishEnglish, lists, "das ist gut"))
        assertEquals("my is Gut ", sentenceIn(britishEnglish, lists, "my is gut"))
    }

    // second round: the other cases of the gate
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 a typo in an English sentence is still corrected and a loan word does not end German corrections`() {
        // a word no dictionary knows: the correction applies as always
        assertEquals("what is your ", germanEnglishSentence("what is yoir"))
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 a loan word does not end German corrections`() {
        // a German sentence with an English loan word: German words in the last three keep the old rule
        val lists = mapOf("de" to WordLists.of("Hand", "das", "ist", "Name"), "en" to WordLists.of("hand", "cool", "name"))
        assertEquals("das ist cool Hand ", germanEnglishSentence("das ist cool hand", lists))
        assertEquals("das ist cool Name ", germanEnglishSentence("das ist cool name", lists))
        assertEquals("cool hand ", germanEnglishSentence("cool hand", lists)) // only the loan word before: English evidence
    }

    // second round: the real facilitator helper
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 mainLocalesKnowing asks the main dictionaries`() {
        fun languages(f: DictionaryFacilitatorImpl, word: String) = f.mainLocalesKnowing(word).map { it.language }
        withLanguages(wordsDeEn, withSecondary(germanSubtype, "en")) {
            val f = facilitatorInUse as DictionaryFacilitatorImpl
            assertEquals(listOf("en"), languages(f, "name")) // as typed
            assertEquals(listOf("de", "en"), languages(f, "Name")) // German as typed, English in lower case
            assertEquals(listOf("en"), languages(f, "NAME")) // lower case only
            assertEquals(listOf("de"), languages(f, "gib"))
            assertEquals(emptyList(), languages(f, "xyz"))
            assertEquals(emptyList(), languages(f, ""))
            // a blacklisted word is unknown in that group
            val groups = DictionaryFacilitatorImpl::class.java.getDeclaredField("dictionaryGroups").apply { isAccessible = true }.get(f) as List<*>
            val english = groups.single { g -> (g!!.javaClass.getDeclaredMethod("getLocale").apply { isAccessible = true }.invoke(g) as Locale).language == "en" }!!
            english.javaClass.getDeclaredMethod("addToBlacklist", String::class.java).apply { isAccessible = true }.invoke(english, "name")
            assertEquals(emptyList(), languages(f, "name"))
            assertEquals(listOf("de"), languages(f, "Name")) // English reads the lower case "name" of it, which is blacklisted too
        }
        // a language without a loaded word list has an empty main dictionary: unknown, no exception
        // (Spanish: the facilitator keeps the English dictionary it loaded above)
        withLanguages(mapOf("de" to WordLists.of("Hand", "gib")), withSecondary(germanSubtype, "es")) {
            val f = facilitatorInUse as DictionaryFacilitatorImpl
            assertEquals(listOf("de"), languages(f, "Hand"))
            assertEquals(emptyList(), languages(f, "mesa"))
        }
        // a facilitator without any dictionary
        assertEquals(emptyList(), DictionaryFacilitatorImpl().mainLocalesKnowing("name"))
    }

    // stage 60 works in both directions: English keyboard with German as second language
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 60 an English keyboard keeps German words in a German sentence`() {
        val lists = mapOf("de" to WordLists.of("das", "ist", "gut", "mein"), "en" to WordLists.of("Gut", "is", "my"))
        fun sentence(sentence: String): String {
            var result = ""
            withLanguages(lists, withSecondary(englishSubtype, "de")) {
                assertEquals(listOf("en", "de"), groupLanguages())
                sentence.split(' ').forEach { typeSentenceWord(it) }
                result = text
            }
            return result
        }
        assertEquals("das ist gut ", sentence("das ist gut")) // before: "Gut"
        assertEquals("Gut ", sentence("gut")) // no evidence
        assertEquals("my is Gut ", sentence("my is gut")) // English words: the old rule
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 blocked fields and the switches learn no words of other languages`() = withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
        fun keptTwice() {
            newField(); typeWord("hola"); functionalKeyPress(KeyCode.DELETE); input(' ')
            newField(); typeWord("gracias"); newField(); typeWord("gracias")
        }
        fun nothing(case: String) = assertEquals(emptyList(), foreignWords(withCandidates = true), case)
        // "Personalisierte Vorschläge" off
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
        reloadSettings(); keptTwice(); nothing("personalized suggestions off")
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        // learning paused
        latinIME.prefs().edit { putBoolean(AgentPreferences.LEARNING_PAUSED, true) }
        reloadSettings(); keptTwice(); nothing("paused")
        latinIME.prefs().edit { putBoolean(AgentPreferences.LEARNING_PAUSED, false) }
        // incognito
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        reloadSettings(); keptTwice(); nothing("incognito")
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
        // the keyboard's own no-learning fields ("Meine Daten", P180)
        ShadowInputMethodService.currentPrivateImeOptions = AgentPreferences.NO_LEARNING_FIELD
        reloadSettings(); keptTwice(); nothing("no-learning field")
        ShadowInputMethodService.currentPrivateImeOptions = null
        // a password field
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        keptTwice(); nothing("password")
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        // the device locked
        val locked = helium314.keyboard.agent.Memory.deviceLocked
        helium314.keyboard.agent.Memory.deviceLocked = { true }
        try { reloadSettings(); keptTwice(); nothing("locked") } finally { helium314.keyboard.agent.Memory.deviceLocked = locked }
        // and with everything allowed it learns
        reloadSettings(); keptTwice()
        assertEquals(listOf(Triple("de", "gracias", "es"), Triple("de", "hola", "es")), foreignWords().sortedBy { it.second })
    }

    // ---- review of stage 51 ----

    /** [words] (language, word, language it comes from) remembered as words of other languages, as if kept before. */
    private fun remembered(vararg words: Triple<String, String, String>) {
        val json = words.joinToString(",") { (language, word, from) -> """{"lang":"$language","word":"$word","from":"$from","seen":1}""" }
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
            .getSharedPreferences(helium314.keyboard.agent.ForeignWords.FILE, android.content.Context.MODE_PRIVATE)
            .edit(commit = true) { putString("data", """{"candidates":[],"remembered":[$json]}""") }
        helium314.keyboard.agent.ForeignWords.resetForTest()
    }

    // review M1: the paths of 49 (changed back later in the field) and 48 (typed form tapped in the strip)
    // did not ask whether the keyboard language knows the word in another case
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review a word this language knows in another case is never kept, also after an undo in the field or a tap`() =
        withLanguages(mapOf("de" to WordLists.of("Hand", "danke", "gut"), "en" to WordLists.of("hand")), germanSubtype, englishSubtype) {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
            reloadSettings()
            try {
                // stage 49: "hand" corrected to another word (not only its case), changed back later in the field
                chainInput("hand")
                getAutocorrectedWithSpaceAfter("hant", "hand")
                typeWord("danke")
                assertEquals("hant danke ", text)
                replaceLetter(3, 'd')
                setCursorPosition(text.length)
                assertEquals("hand danke ", text)
                assertTrue(RejectedCorrections.contains(latinIME, "hand", "hant"))
                typeWord("gut") // an undone correction counts at the next commit
                assertEquals("hand danke gut ", text)
                assertEquals(emptyList(), foreignWords(withCandidates = true)) // before: ("de", "hand", "en")
                // stage 48: the typed form tapped in the strip when the cursor is back in the corrected word
                RejectedCorrections.clear(latinIME)
                newField()
                chainInput("hand")
                getAutocorrectedWithSpaceAfter("hant", "hand")
                typeWord("danke")
                setCursorPosition(2)
                pickSuggestion("hand")
                assertTrue(text.startsWith("hand danke"), text)
                assertTrue(RejectedCorrections.contains(latinIME, "hand", "hant"))
                setCursorPosition(text.length)
                typeWord("gut")
                assertEquals(emptyList(), foreignWords(withCandidates = true))
            } finally {
                RejectedCorrections.clear(latinIME)
            }
        }

    // review M2: a remembered word the owner replaces by another one is forgotten in that language
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review a remembered word replaced by another one is forgotten in that language`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
            reloadSettings()
            // changed later in the field (49)
            remembered(Triple("de", "hola", "es"), Triple("en", "hola", "es"))
            typeWord("hola")
            typeWord("danke")
            assertEquals("hola danke ", text) // remembered: not corrected
            replaceLetter(3, 'd')
            setCursorPosition(text.length)
            assertEquals("hold danke ", text)
            assertEquals(listOf(Triple("en", "hola", "es")), foreignWords()) // before: also ("de", "hola", "es")
            // another word picked in the strip instead of the typed one (20b)
            remembered(Triple("de", "hola", "es"))
            newField()
            chainInput("hola")
            updateSuggestions()
            assertFalse(inputLogic.mSuggestedWords.mWillAutoCorrect)
            pickSuggestion("hold")
            assertEquals(emptyList(), foreignWords())
            input(' ')
            newField()
            typeWord("hola")
            assertEquals("hold ", text) // corrected again
        }

    // review N8: the commit that consumes an undone correction counts its own word as well
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review the word after an undone correction counts too`() = withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
        // backspace: the space after the restored word commits it again, the next word is a commit of its own
        typeWord("hola")
        assertEquals("hold ", text)
        functionalKeyPress(KeyCode.DELETE)
        input(' ')
        typeWord("gracias")
        assertEquals("hola gracias ", text)
        assertEquals(listOf(Triple("de", "hola", "es")), foreignWords())
        assertEquals(listOf(Triple("de", "gracias", "es"), Triple("de", "hola", "es")), foreignWords(withCandidates = true).sortedBy { it.second })
        // changed back later in the field (49): the undone correction counts at the commit of the next word
        foreignWordsCleared()
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
        reloadSettings()
        try {
            newField()
            typeWord("hola")
            typeWord("danke")
            assertEquals("hold danke ", text)
            replaceLetter(3, 'a')
            setCursorPosition(text.length)
            assertEquals("hola danke ", text)
            typeWord("gracias")
            assertEquals(listOf(Triple("de", "hola", "es")), foreignWords())
            // before: "gracias" was not counted at all
            assertEquals(listOf(Triple("de", "gracias", "es"), Triple("de", "hola", "es")), foreignWords(withCandidates = true).sortedBy { it.second })
        } finally {
            RejectedCorrections.clear(latinIME)
        }
    }

    private fun foreignWordsCleared() {
        helium314.keyboard.agent.ForeignWords.clear(latinIME)
        assertEquals(emptyList(), foreignWords(withCandidates = true))
    }

    // review N2: HeliBoard's multilingual typing covers the second languages of the subtype in use
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review words of a second language of the subtype in use are not remembered`() {
        val germanSpanish = withSecondary(germanSubtype, "es")
        withLanguages(wordsDeEs, germanSpanish, englishSubtype) {
            assertEquals(listOf("de", "es"), groupLanguages())
            repeat(2) { newField(); typeWord("gracias") }
            assertEquals("gracias ", text)
            assertEquals(emptyList(), foreignWords(withCandidates = true)) // before: ("de", "gracias", "es")
            // another enabled language still counts
            repeat(2) { newField(); typeWord("thanks") }
            assertEquals(listOf(Triple("de", "thanks", "en")), foreignWords())
        }
    }

    // review N2: a remembered word in use is refreshed in memory and written with the next field change
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review a remembered word in use is written with the next field change, not at every commit`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            val foreign = helium314.keyboard.agent.ForeignWords
            val clock = foreign.clock
            try {
                foreign.clock = { 5L }
                remembered(Triple("de", "hola", "es"))
                val prefs = helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
                    .getSharedPreferences(foreign.FILE, android.content.Context.MODE_PRIVATE)
                val stored = prefs.getString("data", null)
                typeWord("hola")
                typeWord("hola")
                assertEquals("hola hola ", text)
                assertEquals(stored, prefs.getString("data", null)) // before: written at both commits
                assertEquals(listOf(5L), foreign.all(latinIME).map { it.seen })
                foreign.onFieldChanged(latinIME)
                val written = prefs.getString("data", null)!!
                assertTrue(written.contains("\"seen\":5"), written)
            } finally {
                foreign.clock = clock
            }
        }

    // review N1: like HeliBoard's learning, nothing the other dictionary marks as possibly offensive while those are blocked
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review a possibly offensive word is not remembered while those are blocked`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            WordLists.offensive = setOf("gracias")
            repeat(2) { newField(); typeWord("gracias") }
            assertEquals(emptyList(), foreignWords(withCandidates = true))
            latinIME.prefs().edit { putBoolean(Settings.PREF_BLOCK_POTENTIALLY_OFFENSIVE, false) }
            reloadSettings()
            repeat(2) { newField(); typeWord("gracias") }
            assertEquals(listOf(Triple("de", "gracias", "es")), foreignWords())
        }

    // review N3: the dictionaries of the enabled languages stay open across a switch of the keyboard language
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review the dictionaries stay open when the keyboard language changes, low memory closes them`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            val here = Thread.currentThread() // the checks run here in these tests, the facilitator loads elsewhere
            fun openedForChecks() = WordLists.opened.filter { it.second === here }.map { it.first.language }
            typeWord("gracias") // checked in German: the German dictionary (known there in any case?) and the Spanish one
            val first = openedForChecks()
            assertEquals("de", first.firstOrNull(), first.toString())
            assertTrue("es" in first && first.distinct() == first, first.toString())
            switchByCommand("@sp")
            newField()
            typeWord("danke") // in Spanish: both are open already
            assertEquals("danke ", text)
            assertEquals(first, openedForChecks()) // before: opened again
            assertEquals(listOf(Triple("es", "danke", "de"), Triple("de", "gracias", "es")),
                foreignWords(withCandidates = true).sortedBy { it.second })
            helium314.keyboard.agent.ForeignWords.closeDictionaries() // low memory (LatinIME.onTrimMemory) or the end of the keyboard
            newField()
            typeWord("danke")
            val again = openedForChecks().drop(first.size)
            assertEquals("es", again.firstOrNull(), again.toString())
            assertTrue("de" in again, again.toString())
            assertEquals(listOf(Triple("es", "danke", "de")), foreignWords())
        }

    // second review of stage 51 (a-c): closed in the background, after long idle time and when a dictionary
    // changes; a dictionary that cannot be loaded is not tried at every check
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 second review the dictionaries close in the background, when idle and on a dictionary change`() =
        withLanguages(mapOf("de" to WordLists.of("danke", "gut"), "es" to WordLists.of("hola")), germanSubtype, spanishSubtype, englishSubtype) {
            val foreign = helium314.keyboard.agent.ForeignWords
            val here = Thread.currentThread()
            fun opened(language: String) = WordLists.opened.count { it.second === here && it.first.language == language }
            typeWord("xyzzy") // known nowhere: every dictionary is asked, English has none
            assertEquals(1, opened("de"))
            assertEquals(1, opened("en"))
            newField()
            typeWord("qwxyz")
            assertEquals(1, opened("de")) // kept open
            assertEquals(1, opened("en")) // (c) before: tried again at every check
            // (a) the keyboard in the background (Android 14+ hardly sends the low-memory levels)
            latinIME.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
            newField()
            typeWord("xyzzy")
            assertEquals(2, opened("de"))
            assertEquals(2, opened("en"))
            // (a) unused for long: closed at the next field change
            val clock = foreign.clock
            try {
                val later = System.currentTimeMillis() + foreign.IDLE_MILLIS
                foreign.clock = { later }
                newField()
                typeWord("qwxyz")
                assertEquals(3, opened("de"))
            } finally {
                foreign.clock = clock
            }
            // (b) a dictionary added or removed: HeliBoard reloads its own, the foreign check reopens too
            latinIME.resetSuggestMainDict()
            newField()
            typeWord("xyzzy")
            assertEquals(4, opened("de"))
            assertEquals(4, opened("en"))
        }

    // second review of stage 51 (d): a check still waiting does not bring back a word forgotten meanwhile
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 second review a forgotten word is not added again by a waiting check`() =
        withLanguages(wordsDeEs, germanSubtype, spanishSubtype) {
            val foreign = helium314.keyboard.agent.ForeignWords
            val queued = ArrayList<Runnable>()
            foreign.worker = java.util.concurrent.Executor { queued += it }
            typeWord("gracias")
            newField()
            typeWord("gracias") // the second place: its check would remember it
            assertEquals(2, queued.size)
            queued.removeAt(0).run()
            assertEquals(listOf(Triple("de", "gracias", "es")), foreignWords(withCandidates = true))
            foreign.forget(latinIME, "de", "gracias") // e.g. replaced by the owner, or deleted on the page
            queued.removeAt(0).run()
            assertEquals(emptyList(), foreignWords(withCandidates = true)) // before: remembered
            foreign.worker = java.util.concurrent.Executor { it.run() }
            // later checks count again
            newField(); typeWord("gracias")
            newField(); typeWord("gracias")
            assertEquals(listOf(Triple("de", "gracias", "es")), foreignWords())
        }

    // second review of stage 51 (e): after a language switch in the field, a replaced word is not forgotten for the new language
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 second review a word replaced after a language switch in the field stays remembered`() =
        withLanguages(wordsDeEs, germanSubtype, englishSubtype) {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
            setInputType(InputType.TYPE_CLASS_TEXT) // no autocorrection
            newField()
            remembered(Triple("de", "hola", "es"), Triple("en", "hola", "es"))
            chainInput("hola danke ")
            switchByCommand("@eng")
            assertEquals("en", settingsValues.mLocale.language)
            replaceLetter(3, 'd')
            setCursorPosition(text.length)
            assertEquals("hold danke ", text)
            assertEquals(setOf(Triple("de", "hola", "es"), Triple("en", "hola", "es")), foreignWords().toSet()) // before: ("en", "hola") gone
        }

    // review N6: a word is kept as the other dictionary writes it ("haus" in Spanish text is German "Haus")
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review a word is kept as the other dictionary writes it`() = withLanguages(wordsDeEs, spanishSubtype, germanSubtype) {
        repeat(2) { newField(); typeWord("haus") }
        assertEquals("haus ", text)
        assertEquals(listOf(Triple("es", "Haus", "de")), foreignWords()) // before: nothing
        newField()
        chainInput("ha")
        updateSuggestions()
        assertTrue("Haus" in suggestedWordList(), suggestedWordList().toString())
    }

    // review N7: a field correction belongs to the language the field was typed in; after a switch in the field none is learned
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 51 review a field correction after a language switch in the field is not learned`() =
        withLanguages(mapOf("de" to WordLists.of("hold", "danke"), "en" to WordLists.of("hold", "thanks")), germanSubtype, englishSubtype) {
            latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
            setInputType(InputType.TYPE_CLASS_TEXT) // no autocorrection: the typo stays
            newField()
            chainInput("hpld danke ")
            switchByCommand("@eng")
            assertEquals("en", settingsValues.mLocale.language)
            assertEquals("hpld danke ", text)
            replaceLetter(1, 'o')
            setCursorPosition(text.length)
            assertEquals("hold danke ", text)
            assertEquals(emptyList(), fieldMemory.all(latinIME).map { it.language to it.typed }) // before: ("en", "hpld")
            // without a switch in the field it is learned, for the language in use
            newField()
            chainInput("hpld thanks ")
            replaceLetter(1, 'o')
            setCursorPosition(text.length)
            assertEquals("hold thanks ", text)
            assertEquals(listOf("en" to "hpld"), fieldMemory.all(latinIME).map { it.language to it.typed })
        }

    /** The popup keys of the "a" key on the alphabet keyboard the switcher loaded last. */
    private fun popupsOfA(): List<String> = popupsOf('a')

    /** The popup keys of [letter] on the alphabet keyboard the switcher loaded last. */
    private fun popupsOf(letter: Char): List<String> {
        val field = KeyboardSwitcher::class.java.getDeclaredField("mKeyboardLayoutSet").apply { isAccessible = true }
        val set = field.get(KeyboardSwitcher.getInstance()) as helium314.keyboard.keyboard.KeyboardLayoutSet
        val keyboard = set.getKeyboard(helium314.keyboard.keyboard.KeyboardElement.ALPHABET)
        return keyboard.sortedKeys.first { it.code == letter.code }.popupKeys.orEmpty().mapNotNull { it.mLabel }
    }

    @Test fun typedCommandIsKeptWhenTheEditorCursorMovedUnseen() {
        setText("x @ma")
        setCursorPosition(5)
        // the app put text in front without the keyboard knowing yet: the relative text still matches
        ShadowInputMethodService.text = "yyy x @ma"
        ShadowInputMethodService.selectionStart = 9
        ShadowInputMethodService.selectionEnd = 9
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.replaceCommandText("@ma", "@math ", 5))
        assertEquals("yyy x @ma", text)
    }

    @Test fun generatedInsertionIsRefusedWhileAWordIsBeingComposed() {
        chainInput("hel")
        assertEquals("hel", composingText)
        val suppressedBefore = inputLogic.isAgentHistorySuppressed
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.REJECTED, inputLogic.insertGeneratedText("Hallo", 3))
        assertEquals("hel", text)
        assertEquals(suppressedBefore, inputLogic.isAgentHistorySuppressed)
        checkConnectionConsistency()
    }

    @Test fun generatedInsertionAfterPickedSuggestionGetsTheSameAutomaticSpaceAsTyping() {
        pickSuggestion("this")
        assertEquals("this", text)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED, inputLogic.insertGeneratedText("works", 4))
        assertEquals("this works", text) // one commit, not "thisworks"
        checkConnectionConsistency()
    }

    @Test fun generatedInsertionFollowsTheTypedTextRuleForTheAutomaticSpace() {
        // Whatever typing a letter does after a picked suggestion in a field, insertion does the same.
        for (type in listOf(InputType.TYPE_CLASS_TEXT, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)) {
            reset()
            setInputType(type)
            chainInput("exam")
            pickSuggestion("example")
            input('c')
            val typed = text
            reset()
            setInputType(type)
            chainInput("exam")
            pickSuggestion("example")
            assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED, inputLogic.insertGeneratedText("c", 7))
            assertEquals(typed, text)
        }
    }

    @Test fun generatedTextSuppressesLearningUntilFreshFrameworkSession() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED,
            inputLogic.applyGeneratedText("Hallo", "GENERATED", 7, 12))
        assertTrue(inputLogic.isAgentHistorySuppressed)
        chainInput(" hello ")
        assertEquals("", lastAddedWord)
        val info = EditorInfo().apply { inputType = currentInputType }
        latinIME.onStartInput(info, true)
        assertTrue(inputLogic.isAgentHistorySuppressed)
        latinIME.onStartInput(info, false)
        assertFalse(inputLogic.isAgentHistorySuppressed)
    }

    @Test fun generatedUncertainEditorBlocksAllPublicInputRoutesUntilFreshCoordinates() {
        setText("hello")
        setCursorPosition(0, 5)
        assertEquals(dev.agentkeyboard.core.ApplyOutcome.SUBMITTED,
            inputLogic.applyGeneratedText("hello", "hello", 0, 5))
        org.robolectric.util.ReflectionHelpers.setField(latinIME.agentEditorController, "needsCursorRefresh", true)
        latinIME.onTextInput("paste")
        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource('x'.code))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.DELETE, -1, -1, false)
        latinIME.mKeyboardActionListener.onMoveDeletePointer(2)
        latinIME.mKeyboardActionListener.onUpWithDeletePointerActive()
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_LEFT, -1)
        latinIME.onStartBatchInput()
        latinIME.onUpdateBatchInput(helium314.keyboard.latin.common.InputPointers(1))
        latinIME.onEndBatchInput(helium314.keyboard.latin.common.InputPointers(1))
        assertEquals("hello", text)
        assertEquals(5, cursor)
        assertFalse(inputLogic.hasActiveComposition())
        latinIME.agentEditorController.cursorPositionUpdated(5, 5)
        assertFalse(latinIME.agentEditorController.isAwaitingCursorRefresh)
        input('!')
        assertEquals("hello!", text)
    }

    @Test fun generatedWheelPreparesLocalPreviewAndOnlyExplicitApplyWrites() {
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        val controller = latinIME.agentEditorController
        controller.startEditor(EditorInfo().apply {
            inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12
        })
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        val wheel = helium314.keyboard.agent.AgentWheelView(latinIME).apply { id = R.id.agent_wheel }
        root.addView(panel); root.addView(wheel)
        controller.attach(root)
        assertTrue(controller.openWheel())
        assertEquals("prefix Hallo suffix", text)
        assertTrue(controller.isBlockingInput)
        wheel.findViewById<android.widget.Button>(R.id.agent_wheel_uppercase).performClick()
        assertEquals("prefix Hallo suffix", text)
        assertEquals("HALLO", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("prefix HALLO suffix", text)
        assertFalse(controller.isBlockingInput)
        assertEquals(android.view.View.GONE, panel.visibility)
    }

    private fun setSpaceGesture(gesture: SpaceGesture, action: SpaceAction) =
        latinIME.prefs().edit { putString(gesture.key, action.name) }

    /** A real tap on the space key as PointerTracker sends it: press, code (no coordinates off the letters), release. */
    private fun spaceTap() {
        val listener = latinIME.mKeyboardActionListener
        listener.onPressKey(Constants.CODE_SPACE, 0, 1, helium314.keyboard.event.HapticEvent.KEY_PRESS)
        listener.onCodeInput(Constants.CODE_SPACE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        listener.onReleaseKey(Constants.CODE_SPACE, false)
        handleMessages()
    }

    private fun attachWheel(): helium314.keyboard.agent.AgentWheelView {
        val root = android.widget.FrameLayout(latinIME)
        val wheel = helium314.keyboard.agent.AgentWheelView(latinIME).apply { id = R.id.agent_wheel }
        root.addView(wheel)
        latinIME.agentEditorController.attach(root)
        return wheel
    }

    @Test fun generatedSpaceDoubleTapKeepsTheDoubleSpacePeriodByDefault() {
        chainInput("hello")
        spaceTap(); spaceTap()
        assertEquals("hello. ", text)
        assertTrue(settingsValues.mUseDoubleSpacePeriod)
    }

    @Test fun generatedSpaceDoubleTapRunsItsActionInsteadOfThePeriod() {
        setSpaceGesture(SpaceGesture.DOUBLE_TAP, SpaceAction.COMMAND_LIST)
        assertFalse(settingsValues.mUseDoubleSpacePeriod)
        chainInput("hello")
        spaceTap()
        assertEquals("hello ", text)
        spaceTap()
        assertEquals("hello @", text)
        // the action's own key codes do not count as taps: the next tap is a plain space again
        spaceTap()
        assertEquals("hello @ ", text)
    }

    @Test fun generatedSpaceDoubleTapNeedsTheSameCursorWithinTheTimeout() {
        setSpaceGesture(SpaceGesture.DOUBLE_TAP, SpaceAction.COMMAND_LIST)
        chainInput("hello")
        spaceTap()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(settingsValues.mDoubleSpacePeriodTimeout + 100))
        spaceTap()
        assertEquals("hello  ", text) // two spaces: no period, no action

        setText("hello")
        spaceTap()
        setCursorPosition(2)
        spaceTap()
        assertFalse(text.contains('@'))

        // a space code without a key press (strip, popup key, an action) is no tap and resets
        setText("hello")
        spaceTap()
        latinIME.mKeyboardActionListener.onCodeInput(Constants.CODE_SPACE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        handleMessages()
        spaceTap()
        assertFalse(text.contains('@'))
        latinIME.mKeyboardActionListener.onCodeInput(Constants.CODE_SPACE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        handleMessages()
        assertFalse(text.contains('@'))
    }

    @Test fun generatedSpaceGestureActionsUseTheExistingKeyCodes() {
        val spy = Mockito.spy(latinIME.mKeyboardActionListener as helium314.keyboard.keyboard.KeyboardActionListenerImpl)
        Mockito.doNothing().`when`(spy).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
        Mockito.doNothing().`when`(spy).toggleLayout(Mockito.any(LayoutDirective.Utility::class.java) ?: LayoutDirective.Utility.NUMPAD, Mockito.anyInt(), Mockito.any())
        val codes = mapOf(
            SpaceAction.SWITCH_LANGUAGE to KeyCode.LANGUAGE_SWITCH,
            SpaceAction.SWITCH_INPUT_METHOD to KeyCode.SYSTEM_INPUT_METHOD_PICKER,
            SpaceAction.DICTATION to KeyCode.AGENT_DICTATE,
            SpaceAction.CLIPBOARD to KeyCode.CLIPBOARD,
            SpaceAction.EMOJI to KeyCode.EMOJI,
            SpaceAction.UNDO to KeyCode.UNDO,
            SpaceAction.REDO to KeyCode.REDO,
            SpaceAction.SELECT_ALL to KeyCode.CLIPBOARD_SELECT_ALL,
        )
        val layouts = mapOf(
            SpaceAction.TOGGLE_NUMPAD to LayoutDirective.Utility.NUMPAD,
            SpaceAction.TOGGLE_SYMBOLS to LayoutDirective.Utility.SYMBOLS,
            SpaceAction.TOGGLE_DPAD to LayoutDirective.Utility.DPAD,
        )
        val request = helium314.keyboard.keyboard.KeyboardActionListener.CustomAction.SPACE_HOLD
        for (gesture in listOf(SpaceGesture.SWIPE_LEFT, SpaceGesture.SWIPE_DOWN, SpaceGesture.HOLD)) {
            fun run(): Boolean = if (gesture == SpaceGesture.HOLD) spy.onCustomRequest(request) else spy.onSpaceSwipe(gesture, -1)
            codes.forEach { (action, code) ->
                // a swipe switches languages by distance; the input method picker on hold stays with PointerTracker
                if (gesture.isSwipe && action == SpaceAction.SWITCH_LANGUAGE) return@forEach
                setSpaceGesture(gesture, action)
                Mockito.clearInvocations(spy)
                val consumed = run()
                if (gesture == SpaceGesture.HOLD && action == SpaceAction.SWITCH_INPUT_METHOD) {
                    assertFalse(consumed)
                    Mockito.verify(spy, Mockito.never()).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
                } else {
                    assertTrue(consumed, "$gesture $action")
                    Mockito.verify(spy).onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
                }
            }
            layouts.forEach { (action, layout) ->
                setSpaceGesture(gesture, action)
                Mockito.clearInvocations(spy)
                assertTrue(run())
                Mockito.verify(spy).toggleLayout(Mockito.eq(layout) ?: layout, Mockito.anyInt(), Mockito.any())
            }
            setSpaceGesture(gesture, SpaceAction.NONE)
            Mockito.clearInvocations(spy)
            assertFalse(run())
            Mockito.verify(spy, Mockito.never()).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
        }
    }

    /** Key width for the detent tests; detents at 0.8, 1.6 and 2.65 of [detentUnit] from the touch-down point. */
    private val detentKeyWidth = 50
    private val detentUnit get() = helium314.keyboard.agent.SpaceDetents.unitPx(detentKeyWidth, latinIME.resources.displayMetrics.density)

    /** A sideways one-shot swipe as PointerTracker reports it: the distance (in key widths, signed) of each move. */
    private fun sideSwipe(listener: helium314.keyboard.keyboard.KeyboardActionListener, gesture: SpaceGesture, vararg keyWidths: Float, lift: Boolean = true) {
        keyWidths.forEach { listener.onSpaceSwipeDistance(gesture, (it * detentUnit).toInt(), detentKeyWidth); handleMessages() }
        if (lift) { listener.onEndSpaceSwipe(); handleMessages() }
    }

    // Until build 12 undo and redo by a space swipe played three ticks right after the action (falling
    // for undo, rising for redo). Stage 33 replaced that by detents on the swipe path: this test now
    // checks that the feedback comes at the detents, one light tick per detent and the stretch at the
    // last, still only with key vibration, and that the undo key and hold play no chain any more.
    @Test fun generatedSpaceUndoAndRedoPlayTheirDetentsOnlyWithKeyVibration() {
        val played = mutableListOf<helium314.keyboard.agent.HapticChain.Plan>()
        val device = object : helium314.keyboard.agent.HapticChain.Device {
            override val sdk = 30
            override val hasVibrator = true
            override val hasAmplitudeControl = true
            override fun supportsPrimitive(primitive: Int) = true
            override fun play(plan: helium314.keyboard.agent.HapticChain.Plan) { played += plan }
        }
        helium314.keyboard.agent.HapticChain.deviceForTest = device
        try {
            val listener = latinIME.mKeyboardActionListener
            val detent = helium314.keyboard.agent.HapticChain.plan(helium314.keyboard.agent.HapticChain.Feel.DETENT, device)
            val stretch = helium314.keyboard.agent.HapticChain.plan(helium314.keyboard.agent.HapticChain.Feel.STRETCH, device)
            assertNotEquals(detent, stretch)
            latinIME.prefs().edit { putBoolean(Settings.PREF_VIBRATE_ON, true) }
            assertTrue(Settings.getValues().mVibrateOn)
            setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.UNDO)
            sideSwipe(listener, SpaceGesture.SWIPE_LEFT, -0.3f, -0.7f, lift = false)
            assertTrue(played.isEmpty()) // before the first detent: nothing
            sideSwipe(listener, SpaceGesture.SWIPE_LEFT, -0.85f, lift = false)
            assertEquals(listOf(detent), played)
            sideSwipe(listener, SpaceGesture.SWIPE_LEFT, -1.65f, -2.7f, -3.5f)
            assertEquals(listOf(detent, detent, stretch), played) // nothing after the last detent
            played.clear()
            setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.REDO)
            sideSwipe(listener, SpaceGesture.SWIPE_RIGHT, 0.85f, 1.65f, 2.7f)
            assertEquals(listOf(detent, detent, stretch), played)
            played.clear()
            // review: an action that does nothing (commands off) gets no "done" impulse at the last detent
            latinIME.prefs().edit { putBoolean(AgentPreferences.COMMANDS, false) }
            setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.COMMAND_LIST)
            sideSwipe(listener, SpaceGesture.SWIPE_RIGHT, 0.85f, 1.65f, 2.7f)
            assertEquals(listOf(detent, detent), played)
            latinIME.prefs().edit { putBoolean(AgentPreferences.COMMANDS, true) }
            played.clear()
            // the undo key (toolbar) keeps its normal key feedback only; so does hold with undo now
            listener.onCodeInput(KeyCode.UNDO, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false); handleMessages()
            setSpaceGesture(SpaceGesture.HOLD, SpaceAction.UNDO)
            assertTrue(listener.onCustomRequest(helium314.keyboard.keyboard.KeyboardActionListener.CustomAction.SPACE_HOLD)); handleMessages()
            assertTrue(played.isEmpty())
            // key vibration off in the keyboard settings: no detents felt
            latinIME.prefs().edit { putBoolean(Settings.PREF_VIBRATE_ON, false) }
            sideSwipe(listener, SpaceGesture.SWIPE_LEFT, -0.85f, -1.65f, -2.7f)
            assertTrue(played.isEmpty())
        } finally {
            helium314.keyboard.agent.HapticChain.deviceForTest = null
        }
    }

    @Test fun generatedSpaceUndoAndRedoRunOnlyAtTheLastDetent() {
        val spy = Mockito.spy(latinIME.mKeyboardActionListener as helium314.keyboard.keyboard.KeyboardActionListenerImpl)
        Mockito.doNothing().`when`(spy).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
        fun sent(code: Int) = Mockito.mockingDetails(spy).invocations.count { it.method.name == "onCodeInput" && it.arguments[0] == code }
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.UNDO)
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.REDO)
        // forward over the first two detents and just short of the last one: nothing yet
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -0.2f, -0.85f, -1.65f, -2.6f, lift = false)
        assertEquals(0, sent(KeyCode.UNDO))
        // the last detent: one undo step, and only one, however far the finger goes on or back
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -2.7f, -4f, -0.5f, -3f)
        assertEquals(1, sent(KeyCode.UNDO))
        // lifted before the last detent: nothing
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -0.85f, -1.65f, -2.6f)
        assertEquals(1, sent(KeyCode.UNDO))
        // moving back towards the start and forward again still needs the last detent
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -1.65f, -0.1f, 0.5f, -1.65f, lift = false)
        assertEquals(1, sent(KeyCode.UNDO))
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -2.7f)
        assertEquals(2, sent(KeyCode.UNDO))
        // direction: a right swipe redoes; a right swipe moving left of its start does nothing
        sideSwipe(spy, SpaceGesture.SWIPE_RIGHT, -1f, -3f)
        assertEquals(0, sent(KeyCode.REDO))
        sideSwipe(spy, SpaceGesture.SWIPE_RIGHT, 0.85f, 1.65f, 2.7f)
        assertEquals(1, sent(KeyCode.REDO))
        assertEquals(2, sent(KeyCode.UNDO))
        // nothing assigned: no action at any distance
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.NONE)
        Mockito.clearInvocations(spy)
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -0.85f, -1.65f, -2.7f)
        Mockito.verify(spy, Mockito.never()).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
    }

    @Test fun generatedSpaceSideSwipeRunsEveryOneShotActionAtTheLastDetent() {
        val spy = Mockito.spy(latinIME.mKeyboardActionListener as helium314.keyboard.keyboard.KeyboardActionListenerImpl)
        Mockito.doNothing().`when`(spy).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
        Mockito.doNothing().`when`(spy).toggleLayout(Mockito.any(LayoutDirective.Utility::class.java) ?: LayoutDirective.Utility.NUMPAD, Mockito.anyInt(), Mockito.any())
        val codes = mapOf(
            SpaceAction.SWITCH_INPUT_METHOD to KeyCode.SYSTEM_INPUT_METHOD_PICKER,
            SpaceAction.DICTATION to KeyCode.AGENT_DICTATE,
            SpaceAction.CLIPBOARD to KeyCode.CLIPBOARD,
            SpaceAction.EMOJI to KeyCode.EMOJI,
            SpaceAction.UNDO to KeyCode.UNDO,
            SpaceAction.REDO to KeyCode.REDO,
            SpaceAction.SELECT_ALL to KeyCode.CLIPBOARD_SELECT_ALL,
        )
        val layouts = mapOf(
            SpaceAction.TOGGLE_NUMPAD to LayoutDirective.Utility.NUMPAD,
            SpaceAction.TOGGLE_SYMBOLS to LayoutDirective.Utility.SYMBOLS,
            SpaceAction.TOGGLE_DPAD to LayoutDirective.Utility.DPAD,
        )
        for (gesture in listOf(SpaceGesture.SWIPE_LEFT, SpaceGesture.SWIPE_RIGHT)) {
            val sign = if (gesture == SpaceGesture.SWIPE_LEFT) -1f else 1f
            codes.forEach { (action, code) ->
                setSpaceGesture(gesture, action)
                Mockito.clearInvocations(spy)
                sideSwipe(spy, gesture, sign * 0.85f, sign * 1.65f, sign * 2.6f, lift = false)
                Mockito.verify(spy, Mockito.never()).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
                sideSwipe(spy, gesture, sign * 2.7f)
                Mockito.verify(spy).onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
            }
            layouts.forEach { (action, layout) ->
                setSpaceGesture(gesture, action)
                Mockito.clearInvocations(spy)
                sideSwipe(spy, gesture, sign * 2.6f, lift = false)
                Mockito.verify(spy, Mockito.never()).toggleLayout(Mockito.eq(layout) ?: layout, Mockito.anyInt(), Mockito.any())
                sideSwipe(spy, gesture, sign * 2.7f)
                Mockito.verify(spy).toggleLayout(Mockito.eq(layout) ?: layout, Mockito.anyInt(), Mockito.any())
            }
        }
    }

    @Test fun generatedSpaceSideSwipeOpensTheWheelAtTheLastDetentAndStopsThere() {
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.ACTION_WHEEL)
        setSpaceGesture(SpaceGesture.SWIPE_LEFT, SpaceAction.UNDO)
        chainInput("hello")
        val wheel = attachWheel()
        val spy = Mockito.spy(latinIME.mKeyboardActionListener as helium314.keyboard.keyboard.KeyboardActionListenerImpl)
        Mockito.doNothing().`when`(spy).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
        sideSwipe(spy, SpaceGesture.SWIPE_RIGHT, 1.65f, lift = false)
        assertEquals(android.view.View.GONE, wheel.visibility)
        sideSwipe(spy, SpaceGesture.SWIPE_RIGHT, 2.7f, lift = false)
        assertEquals(android.view.View.VISIBLE, wheel.visibility)
        // the open wheel blocks input: a further swipe does not undo
        sideSwipe(spy, SpaceGesture.SWIPE_RIGHT, 0f, 3f)
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -0.85f, -1.65f, -2.7f)
        Mockito.verify(spy, Mockito.never()).onCodeInput(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())
        latinIME.agentEditorController.close()
        sideSwipe(spy, SpaceGesture.SWIPE_LEFT, -0.85f, -1.65f, -2.7f)
        Mockito.verify(spy).onCodeInput(KeyCode.UNDO, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
    }

    @Test fun generatedSpaceCommandListTypesThePrefixOnlyWhereCommandsWork() {
        setSpaceGesture(SpaceGesture.SWIPE_UP, SpaceAction.COMMAND_LIST)
        val listener = latinIME.mKeyboardActionListener
        assertTrue(listener.onSpaceSwipe(SpaceGesture.SWIPE_UP, -1)); handleMessages()
        assertEquals("@", text)
        setText("hi")
        assertTrue(listener.onSpaceSwipe(SpaceGesture.SWIPE_UP, -1)); handleMessages()
        assertEquals("hi @", text)
        setText("(")
        assertTrue(listener.onSpaceSwipe(SpaceGesture.SWIPE_UP, -1)); handleMessages()
        assertEquals("(@", text)

        latinIME.prefs().edit { putBoolean(AgentPreferences.COMMANDS, false) }
        setText("hi")
        assertFalse(listener.onSpaceSwipe(SpaceGesture.SWIPE_UP, -1)); handleMessages()
        assertEquals("hi", text)
        latinIME.prefs().edit { putBoolean(AgentPreferences.COMMANDS, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertFalse(listener.onSpaceSwipe(SpaceGesture.SWIPE_UP, -1)); handleMessages()
        assertEquals("hi", text)
    }

    @Test fun generatedSpaceHoldFollowsItsOwnSetting() {
        val request = helium314.keyboard.keyboard.KeyboardActionListener.CustomAction.SPACE_HOLD
        val listener = latinIME.mKeyboardActionListener
        val wheel = attachWheel()
        assertTrue(settingsValues.mSpaceForLangChange) // default: HeliBoard's picker
        // an own value wins over the older opt-in and picker settings
        latinIME.prefs().edit { putBoolean(AgentPreferences.SPACE_LONG_PRESS, true) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.NONE)
        assertFalse(listener.onCustomRequest(request))
        assertFalse(settingsValues.mSpaceForLangChange)
        assertEquals(android.view.View.GONE, wheel.visibility)
        latinIME.prefs().edit { putBoolean(Settings.PREF_SPACE_TO_CHANGE_LANG, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SWITCH_INPUT_METHOD)
        assertFalse(listener.onCustomRequest(request)) // PointerTracker shows the picker
        assertTrue(settingsValues.mSpaceForLangChange)
        latinIME.prefs().edit { putBoolean(AgentPreferences.SPACE_LONG_PRESS, false) }
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.ACTION_WHEEL)
        assertFalse(settingsValues.mSpaceForLangChange)
        assertTrue(listener.onCustomRequest(request))
        assertEquals(android.view.View.VISIBLE, wheel.visibility)
        latinIME.agentEditorController.close()
    }

    @Test fun generatedSpaceSwipeOpensTheWheelOnceAndBlocksFurtherSteps() {
        setSpaceGesture(SpaceGesture.SWIPE_RIGHT, SpaceAction.ACTION_WHEEL)
        chainInput("hello")
        val wheel = attachWheel()
        val listener = latinIME.mKeyboardActionListener
        assertTrue(listener.onSpaceSwipe(SpaceGesture.SWIPE_RIGHT, 1))
        assertEquals(android.view.View.VISIBLE, wheel.visibility)
        val position = cursor
        assertTrue(listener.onSpaceSwipe(SpaceGesture.SWIPE_LEFT, -2)) // consumed while the wheel blocks input
        assertEquals(position, cursor)
        latinIME.agentEditorController.close()
        listener.onEndSpaceSwipe()
        assertTrue(listener.onSpaceSwipe(SpaceGesture.SWIPE_LEFT, -2)) // left still moves the cursor
        assertEquals(position - 2, cursor)
    }

    @Test fun generatedSpaceLongPressRequiresOptInAndAnAvailableSurface() {
        val request = helium314.keyboard.keyboard.KeyboardActionListener.CustomAction.SPACE_HOLD
        val listener = latinIME.mKeyboardActionListener
        assertFalse(listener.onCustomRequest(request))
        latinIME.prefs().edit().putBoolean(helium314.keyboard.agent.AgentPreferences.SPACE_LONG_PRESS, true).commit()
        assertFalse(listener.onCustomRequest(request))
        val root = android.widget.FrameLayout(latinIME)
        val wheel = helium314.keyboard.agent.AgentWheelView(latinIME).apply { id = R.id.agent_wheel }
        root.addView(wheel)
        latinIME.agentEditorController.attach(root)
        assertTrue(listener.onCustomRequest(request))
        assertEquals(android.view.View.VISIBLE, wheel.visibility)
        latinIME.agentEditorController.close()
    }

    @Test fun generatedPreviewCopyRechecksIncognitoEvenBeforeTheUiInvalidationArrives() {
        generatedProtectedPreviewCannotBeExported(true)
    }

    @Test fun generatedStaleCancelErasesBothPreviewsWithoutChangingTheClipboard() {
        generatedProtectedPreviewCannotBeExported(false)
    }

    private fun generatedProtectedPreviewCannotBeExported(copy: Boolean) {
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        val controller = latinIME.agentEditorController
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        root.addView(panel); controller.attach(root); controller.open()
        panel.findViewById<android.widget.Button>(R.id.agent_uppercase).performClick()
        assertTrue(panel.findViewById<android.widget.Button>(R.id.agent_copy).isEnabled)
        val clipboard = latinIME.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("test", "keep this"))
        latinIME.prefs().edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true).commit()
        // Deliberately bypass the stale enabled/visible state of the view.
        if (copy) panel.onCopy?.invoke() else panel.onCancelCloud?.invoke()
        assertEquals("keep this", clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertEquals("", panel.findViewById<android.widget.TextView>(R.id.agent_source).text.toString())
        assertEquals("", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_copy).isEnabled)
        assertEquals("prefix Hallo suffix", text)
    }

    @Test fun generatedCurrentPreviewCopyIsExplicitSensitiveAndNeverWritesTheEditor() {
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        val controller = latinIME.agentEditorController
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        root.addView(panel); controller.attach(root); controller.open()
        panel.findViewById<android.widget.Button>(R.id.agent_uppercase).performClick()
        panel.findViewById<android.widget.Button>(R.id.agent_copy).performClick()
        val clipboard = latinIME.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertEquals("HALLO", clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertTrue(clipboard.primaryClip!!.description.extras!!.getBoolean("android.content.extra.IS_SENSITIVE"))
        assertEquals("prefix Hallo suffix", text)
    }

    @Test fun generatedOrdinaryTypingDoesNotInitializeCloudTransport() {
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        input('h'); input('i'); input(' ')
        assertEquals("hi ", text)
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
    }

    @Test fun generatedLocalWorkflowNeedsApprovalThenSeparateApplyAndNeverInitializesAProvider() {
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Local proof", listOf(
            dev.agentkeyboard.core.WorkflowStep.Local("upper", dev.agentkeyboard.core.WorkflowInput.Selection, dev.agentkeyboard.core.LocalTextAction.UPPERCASE),
            dev.agentkeyboard.core.WorkflowStep.Local("clean", dev.agentkeyboard.core.WorkflowInput.StepResult("upper"), dev.agentkeyboard.core.LocalTextAction.CLEAN_SPACES)))
        val (panel, journal) = generatedWorkflowSurface(workflow) { error("local workflow must not construct a provider") }
        assertEquals("prefix Hallo suffix", text)
        assertTrue(panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).isEnabled)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals("HALLO", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        assertEquals("prefix Hallo suffix", text)
        assertTrue(journal.modelStates.isEmpty())
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        panel.onCancelCloud?.invoke() // A queued cancel can arrive just after a fast local completion.
        panel.onApply?.invoke()
        assertEquals("prefix Hallo suffix", text)
        assertEquals(latinIME.getString(R.string.agent_panel_empty), panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        panel.onWorkflow?.invoke(workflow)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("prefix HALLO suffix", text)
    }

    @Test fun generatedNonAdjacentWorkflowInputIsDescribedAndExecutedExactly() {
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Earlier result", listOf(
            dev.agentkeyboard.core.WorkflowStep.Local("upper", dev.agentkeyboard.core.WorkflowInput.Selection, dev.agentkeyboard.core.LocalTextAction.UPPERCASE),
            dev.agentkeyboard.core.WorkflowStep.Local("lower", dev.agentkeyboard.core.WorkflowInput.StepResult("upper"), dev.agentkeyboard.core.LocalTextAction.LOWERCASE),
            dev.agentkeyboard.core.WorkflowStep.Local("again", dev.agentkeyboard.core.WorkflowInput.StepResult("upper"), dev.agentkeyboard.core.LocalTextAction.CLEAN_SPACES)))
        val (panel, _) = generatedWorkflowSurface(workflow) { error("must stay offline") }
        val expected = latinIME.getString(R.string.agent_workflow_step_description, 3,
            latinIME.getString(R.string.agent_action_spaces), latinIME.getString(R.string.agent_workflow_input_step, 1))
        assertTrue(panel.findViewById<android.widget.TextView>(R.id.agent_cloud_confirmation).text.contains(expected))
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals("HALLO", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        assertEquals("prefix Hallo suffix", text)
    }

    @Test fun generatedCloudWorkflowFreezesTheApprovedDefinitionAndConsumesSendExactlyOnce() {
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Cloud proof", listOf(
            dev.agentkeyboard.core.WorkflowStep.Local("upper", dev.agentkeyboard.core.WorkflowInput.Selection, dev.agentkeyboard.core.LocalTextAction.UPPERCASE),
            dev.agentkeyboard.core.WorkflowStep.Ai("translate", dev.agentkeyboard.core.WorkflowInput.StepResult("upper"),
                dev.agentkeyboard.core.AiTextAction.TRANSLATE, dev.agentkeyboard.core.WorkflowProvider.OPENAI,
                "approved-model", dev.agentkeyboard.core.TranslationLanguage.GERMAN)))
        val response = kotlinx.coroutines.CompletableDeferred<String>()
        var calls = 0
        val provider = object : dev.agentkeyboard.core.ModelProvider {
            override val id = "test"; override val capabilities = dev.agentkeyboard.core.ProviderCapabilities()
            override suspend fun generate(request: dev.agentkeyboard.core.ModelRequest, onTextDelta: (String) -> Unit): dev.agentkeyboard.core.ModelResponse {
                calls++
                assertEquals("HALLO", request.input)
                assertEquals("approved-model", request.model)
                assertTrue(request.instruction.contains("German"))
                return dev.agentkeyboard.core.ModelResponse(response.await())
            }
        }
        val (panel, journal) = generatedWorkflowSurface(workflow) { provider }
        assertEquals(0, calls)
        assertTrue(panel.findViewById<android.widget.TextView>(R.id.agent_cloud_confirmation).text.contains("approved-model"))
        val changed = dev.agentkeyboard.core.WorkflowDefinition(workflow.id, 1, "Changed", listOf(
            dev.agentkeyboard.core.WorkflowStep.Ai("first", dev.agentkeyboard.core.WorkflowInput.Selection,
                dev.agentkeyboard.core.AiTextAction.CORRECT, dev.agentkeyboard.core.WorkflowProvider.OPENAI, "changed-model")))
        val store = helium314.keyboard.agent.WorkflowStore(latinIME) { true }
        store.replaceAll(listOf(changed), store.snapshot().generation)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        panel.onSendCloud?.invoke() // Bypass the hidden button to test consumed approval.
        assertEquals(1, calls)
        assertEquals("prefix Hallo suffix", text)
        response.complete("ERGEBNIS")
        awaitAgentUi { panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString() == "ERGEBNIS" }
        assertEquals(helium314.keyboard.agent.ActionRunState.SUCCEEDED, journal.modelStates.values.single())
        assertEquals("prefix Hallo suffix", text)
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("prefix ERGEBNIS suffix", text)
    }

    @Test fun generatedFalseConditionSkipsTheModelAndReportsThatFactInThePreview() {
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Conditional proof", listOf(
            dev.agentkeyboard.core.WorkflowStep.Ai("first", dev.agentkeyboard.core.WorkflowInput.Selection,
                dev.agentkeyboard.core.AiTextAction.ANALYZE, dev.agentkeyboard.core.WorkflowProvider.OPENAI, "model",
                condition = dev.agentkeyboard.core.TextCondition(dev.agentkeyboard.core.TextPredicate.CONTAINS_LITERAL, "absent"))))
        val (panel, journal) = generatedWorkflowSurface(workflow) { error("skipped model must not initialize") }
        assertTrue(panel.findViewById<android.widget.TextView>(R.id.agent_cloud_confirmation).text.contains("absent"))
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals("Hallo", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        assertTrue(panel.findViewById<android.widget.TextView>(R.id.agent_status).text.startsWith(latinIME.getString(R.string.agent_workflow_finished, 0, 1)))
        assertTrue(journal.modelStates.isEmpty())
        assertEquals("prefix Hallo suffix", text)
    }

    @Test fun generatedStaleWorkflowApprovalCannotStartAProviderEvenThroughADirectCallback() {
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Stale proof", listOf(
            dev.agentkeyboard.core.WorkflowStep.Ai("first", dev.agentkeyboard.core.WorkflowInput.Selection,
                dev.agentkeyboard.core.AiTextAction.CORRECT, dev.agentkeyboard.core.WorkflowProvider.OPENAI, "model")))
        var constructed = 0
        val (panel, journal) = generatedWorkflowSurface(workflow) { constructed++; error("must not construct") }
        latinIME.agentEditorController.invalidate()
        panel.onSendCloud?.invoke()
        assertEquals(0, constructed)
        assertTrue(journal.modelStates.isEmpty())
        assertEquals("", panel.findViewById<android.widget.TextView>(R.id.agent_source).text.toString())
        assertEquals("prefix Hallo suffix", text)
    }

    private fun generatedWorkflowSurface(workflow: dev.agentkeyboard.core.WorkflowDefinition,
                                         provider: () -> dev.agentkeyboard.core.ModelProvider): Pair<helium314.keyboard.agent.AgentPanelView, helium314.keyboard.agent.TestRunJournal> {
        setText("prefix Hallo suffix"); setCursorPosition(7, 12)
        val store = helium314.keyboard.agent.WorkflowStore(latinIME) { true }
        store.replaceAll(listOf(workflow), store.snapshot().generation)
        latinIME.agentEditorController.destroy()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val controller = helium314.keyboard.agent.AgentEditorController(latinIME, inputLogic, { journal }, provider)
        org.robolectric.util.ReflectionHelpers.setField(latinIME, "mAgentEditorController", controller)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        root.addView(panel); controller.attach(root); controller.open()
        panel.findViewById<android.widget.Button>(R.id.agent_workflows).performClick()
        awaitAgentUi { panel.findViewWithTag<android.widget.Button>(workflow.id) != null }
        panel.findViewWithTag<android.widget.Button>(workflow.id).performClick()
        return panel to journal
    }

    // stage 120: a missing key showed only after "Send"; with two providers the first step was paid for nothing
    @Test fun generatedCloudActionsWithoutAKeySayItBeforeSendIsOffered() {
        val ai = dev.agentkeyboard.core.AiTextAction.CORRECT
        val first = dev.agentkeyboard.core.WorkflowStep.Ai("first", dev.agentkeyboard.core.WorkflowInput.Selection, ai,
            dev.agentkeyboard.core.WorkflowProvider.OPENAI, "model-1")
        val second = dev.agentkeyboard.core.WorkflowStep.Ai("second", dev.agentkeyboard.core.WorkflowInput.StepResult("first"), ai,
            dev.agentkeyboard.core.WorkflowProvider.GEMINI, "model-2")
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Two providers", listOf(first, second))
        val (panel, journal) = generatedWorkflowSurface(workflow) { error("nothing may be sent") }
        val send = panel.findViewById<android.view.View>(R.id.agent_cloud_send)
        assertEquals(android.view.View.VISIBLE, send.visibility)
        latinIME.agentEditorController.credentialCheck = { it == dev.agentkeyboard.core.WorkflowProvider.OPENAI }
        panel.onWorkflow?.invoke(workflow)
        assertEquals(latinIME.getString(R.string.agent_cloud_credentials), panelText(panel, R.id.agent_status))
        assertNotEquals(android.view.View.VISIBLE, send.visibility)
        panel.onSendCloud?.invoke()
        assertTrue(journal.states.isEmpty())
        latinIME.agentEditorController.credentialCheck = { false }
        panel.onPrepareCloud?.invoke(ai)
        assertEquals(latinIME.getString(R.string.agent_cloud_credentials), panelText(panel, R.id.agent_status))
        assertNotEquals(android.view.View.VISIBLE, send.visibility)
    }

    @Test fun generatedWorkflowSaysThatNothingWasLeftForTheNextStep() {
        val workflow = dev.agentkeyboard.core.WorkflowDefinition(java.util.UUID.randomUUID().toString(), 1, "Only spaces", listOf(
            dev.agentkeyboard.core.WorkflowStep.Local("clean", dev.agentkeyboard.core.WorkflowInput.Selection, dev.agentkeyboard.core.LocalTextAction.CLEAN_SPACES),
            dev.agentkeyboard.core.WorkflowStep.Ai("correct", dev.agentkeyboard.core.WorkflowInput.StepResult("clean"),
                dev.agentkeyboard.core.AiTextAction.CORRECT, dev.agentkeyboard.core.WorkflowProvider.OPENAI, "model-1")))
        val (panel, _) = generatedWorkflowSurface(workflow) { error("nothing may be sent") }
        setText("prefix       suffix"); setCursorPosition(7, 12)
        latinIME.agentEditorController.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        latinIME.agentEditorController.open()
        panel.onWorkflow?.invoke(workflow)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        awaitAgentUi { panelText(panel, R.id.agent_status) == latinIME.getString(R.string.agent_workflow_nothing_left) }
    }

    @Test fun generatedCloudCorrectionNeedsSendAndThenSeparateEditorApply() {
        generatedCloudActionFlow(dev.agentkeyboard.core.AiTextAction.CORRECT)
    }

    @Test fun generatedCloudTranslationUsesTheLanguageApprovedBeforeSend() {
        helium314.keyboard.agent.ModelSettings(latinIME).setTranslationLanguage(dev.agentkeyboard.core.TranslationLanguage.GERMAN)
        generatedCloudActionFlow(dev.agentkeyboard.core.AiTextAction.TRANSLATE)
    }

    @Test fun generatedCloudRephrasingUsesTheToneApprovedBeforeSend() {
        helium314.keyboard.agent.ModelSettings(latinIME).setWritingTone(dev.agentkeyboard.core.WritingTone.PROFESSIONAL)
        generatedCloudActionFlow(dev.agentkeyboard.core.AiTextAction.REPHRASE)
    }

    @Test fun generatedCloudSummaryUsesTheGuardedSendAndApplyFlow() {
        generatedCloudActionFlow(dev.agentkeyboard.core.AiTextAction.SUMMARIZE)
    }

    @Test fun generatedCloudReplyIsOnlyADraftUntilExplicitEditorApply() {
        helium314.keyboard.agent.ModelSettings(latinIME).setWritingTone(dev.agentkeyboard.core.WritingTone.PROFESSIONAL)
        generatedCloudActionFlow(dev.agentkeyboard.core.AiTextAction.REPLY)
    }

    @Test fun generatedContextAnalysisCannotReplaceTheSourceSelection() {
        generatedCloudActionFlow(dev.agentkeyboard.core.AiTextAction.ANALYZE)
    }

    @Test fun generatedNativeSkillKeyPreparesLocalResultWithoutWriting() {
        val panel = prepareSkillEditor()
        helium314.keyboard.agent.SkillBindingStore(latinIME) { true }
            .set(dev.agentkeyboard.core.SkillBinding(1, "Case", dev.agentkeyboard.core.BuiltinAction.UPPERCASE))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.SKILL_1, -1, -1, false)
        awaitAgentUi { panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled }
        assertEquals("prefix Hallo suffix", text)
        assertEquals("HALLO", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("prefix HALLO suffix", text)
    }

    @Test fun generatedNativeAiSkillKeyRequiresItsOwnSendApproval() {
        val panel = prepareSkillEditor()
        helium314.keyboard.agent.SkillBindingStore(latinIME) { true }
            .set(dev.agentkeyboard.core.SkillBinding(2, "Translate", dev.agentkeyboard.core.BuiltinAction.TRANSLATE))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.SKILL_2, -1, -1, false)
        awaitAgentUi { panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility == android.view.View.VISIBLE }
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled)
        assertEquals("prefix Hallo suffix", text)
        latinIME.agentEditorController.close()
    }

    @Test fun generatedNativeWorkflowSkillPreparesApprovalAndStillNeedsSeparateApply() {
        val panel = prepareSkillEditor()
        val workflow = nativeSkillWorkflow(false)
        saveNativeSkillWorkflow(workflow)
        helium314.keyboard.agent.SkillBindingStore(latinIME) { true }
            .set(dev.agentkeyboard.core.SkillBinding(1, "Workflow", dev.agentkeyboard.core.BuiltinAction.WORKFLOW, workflow.id))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.SKILL_1, -1, -1, false)
        awaitAgentUi { panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility == android.view.View.VISIBLE }
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled)
        assertEquals("prefix Hallo suffix", text)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals("HALLO", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        assertEquals("prefix Hallo suffix", text)
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("prefix HALLO suffix", text)
    }

    @Test fun generatedNativeCloudWorkflowSkillShowsActualModelInsteadOfTrustingItsLabel() {
        val panel = prepareSkillEditor()
        val workflow = nativeSkillWorkflow(true)
        saveNativeSkillWorkflow(workflow)
        helium314.keyboard.agent.SkillBindingStore(latinIME) { true }
            .set(dev.agentkeyboard.core.SkillBinding(2, "LOCAL ONLY", dev.agentkeyboard.core.BuiltinAction.WORKFLOW, workflow.id))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.SKILL_2, -1, -1, false)
        awaitAgentUi { panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility == android.view.View.VISIBLE }
        val confirmation = panel.findViewById<android.widget.TextView>(R.id.agent_cloud_confirmation).text.toString()
        assertTrue(confirmation.contains("skill-model"))
        assertTrue(confirmation.contains("openai"))
        assertFalse(confirmation.contains("LOCAL ONLY"))
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        assertEquals("prefix Hallo suffix", text)
    }

    @Test fun generatedMissingWorkflowSkillNeverUsesAnotherSavedWorkflowAsAFallback() {
        val panel = prepareSkillEditor()
        saveNativeSkillWorkflow(nativeSkillWorkflow(false))
        helium314.keyboard.agent.SkillBindingStore(latinIME) { true }
            .set(dev.agentkeyboard.core.SkillBinding(3, "Missing", dev.agentkeyboard.core.BuiltinAction.WORKFLOW, java.util.UUID.randomUUID().toString()))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.SKILL_3, -1, -1, false)
        awaitAgentUi { panel.findViewById<android.widget.TextView>(R.id.agent_status).text.toString() == latinIME.getString(R.string.agent_skill_workflow_missing) }
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
        panel.onSendCloud?.invoke()
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        assertEquals("prefix Hallo suffix", text)
    }

    @Test fun generatedWorkflowSkillMetadataCannotPublishAfterItsSelectionExpires() {
        val panel = prepareSkillEditor()
        val workflow = nativeSkillWorkflow(true)
        saveNativeSkillWorkflow(workflow)
        helium314.keyboard.agent.SkillBindingStore(latinIME) { true }
            .set(dev.agentkeyboard.core.SkillBinding(1, "Workflow", dev.agentkeyboard.core.BuiltinAction.WORKFLOW, workflow.id))
        latinIME.mKeyboardActionListener.onCodeInput(KeyCode.SKILL_1, -1, -1, false)
        latinIME.agentEditorController.invalidate()
        awaitAgentUi { panel.findViewById<android.widget.TextView>(R.id.agent_status).text.toString() == latinIME.getString(R.string.agent_panel_stale) }
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
        assertEquals("", panel.findViewById<android.widget.TextView>(R.id.agent_source).text.toString())
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
    }

    @Test fun typedWorkflowCommandPreparesTheSavedWorkflowLikeASkillKeyAndNeedsItsApproval() {
        val panel = prepareSkillEditor()
        val workflow = nativeSkillWorkflow(true)
        saveNativeSkillWorkflow(workflow)
        assertTrue(latinIME.agentEditorController.openWorkflow(workflow.id))
        awaitAgentUi { panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility == android.view.View.VISIBLE }
        assertEquals(latinIME.getString(R.string.agent_workflow_run_cloud), panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).text.toString())
        assertTrue(panel.findViewById<android.widget.TextView>(R.id.agent_cloud_confirmation).text.contains("skill-model"))
        // nothing ran and nothing changed in the field before the approval
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        assertEquals("prefix Hallo suffix", text)

        latinIME.agentEditorController.close()
        assertTrue(latinIME.agentEditorController.openWorkflow(java.util.UUID.randomUUID().toString()))
        awaitAgentUi { panel.findViewById<android.widget.TextView>(R.id.agent_status).text.toString() == latinIME.getString(R.string.agent_skill_workflow_missing) }
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
    }

    @Test fun typedWorkflowCommandWithoutSelectionShowsThePanelMessageAndPreparesNothing() {
        val panel = prepareSkillEditor()
        val workflow = nativeSkillWorkflow(false)
        saveNativeSkillWorkflow(workflow)
        setCursorPosition(19)
        latinIME.agentEditorController.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 19; initialSelEnd = 19 })
        assertTrue(latinIME.agentEditorController.openWorkflow(workflow.id))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        // nothing selected: the panel says the workflow waits for a selection
        assertEquals(latinIME.getString(R.string.agent_command_wf_pending), panelText(panel, R.id.agent_status))
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
        assertEquals(android.view.View.VISIBLE, panel.visibility)
        assertEquals("prefix Hallo suffix", text)
    }

    /** Reports the editor's current selection and composition to [controller], as the app does after each change. */
    private fun reportEditorState(controller: helium314.keyboard.agent.AgentEditorController) =
        controller.selectionChanged(selectionStart, selectionEnd, composingStart, composingEnd)

    /** Taps the chip labelled [label] in a fresh chip row for the text before the cursor. */
    private fun tapCommandChip(label: String) {
        val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, android.widget.FrameLayout(latinIME))
        assertNotNull(chips)
        val row = (chips as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView }
            .single { it.text.toString() == label }
            .performClick()
    }

    @Test fun typedWorkflowCommandIsPreparedWhenThePanelOpensAgainWithSelectedText() {
        val panel = prepareSkillEditor()
        val controller = latinIME.agentEditorController
        val workflow = nativeSkillWorkflow(true)
        saveNativeSkillWorkflow(workflow)
        setText("")
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        chainInput("x @wf Saved")
        controller.selectionChanged(text.length, text.length, composingStart, composingEnd)
        tapCommandChip(latinIME.getString(R.string.agent_command_wf_label, "Saved workflow"))
        // the chip changes nothing in the field; the panel asks for the text
        assertEquals("x @wf Saved", text)
        assertEquals(android.view.View.VISIBLE, panel.visibility)
        assertEquals(latinIME.getString(R.string.agent_command_wf_pending), panelText(panel, R.id.agent_status))
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)

        // the user closes the panel, selects text and opens the text actions again (pen key)
        panel.onClose?.invoke()
        setCursorPosition(0, 1)
        reportEditorState(controller) // the editor reports the ended composition, as an app does
        controller.open()
        awaitAgentUi { panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility == android.view.View.VISIBLE }
        assertEquals("x", panelText(panel, R.id.agent_source))
        assertTrue(panelText(panel, R.id.agent_cloud_confirmation).contains("skill-model"))
        // nothing ran and nothing changed before the approval
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
        assertEquals("x @wf Saved", text)

        // offered once: the next panel is the plain one
        controller.close()
        controller.open()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
        assertEquals("x", panelText(panel, R.id.agent_source))
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
    }

    @Test fun typedWorkflowChoiceIsDroppedWhenTheEditorChanges() {
        val panel = prepareSkillEditor()
        val controller = latinIME.agentEditorController
        val workflow = nativeSkillWorkflow(true)
        saveNativeSkillWorkflow(workflow)
        setText("")
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        chainInput("x @wf Saved")
        controller.selectionChanged(text.length, text.length, composingStart, composingEnd)
        tapCommandChip(latinIME.getString(R.string.agent_command_wf_label, "Saved workflow"))
        assertEquals(latinIME.getString(R.string.agent_command_wf_pending), panelText(panel, R.id.agent_status))
        panel.onClose?.invoke()
        // another field: the choice is gone
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        // setText starts the field through the handler only; the system's call that LatinIME.onStartInput answers with
        // controller.startEditor (the place that drops the choice) is made here. Without it the choice survived, and the
        // test passed only as long as the asynchronous preparation of the workflow had not finished yet (a race
        // with an IO thread: it failed with a visible send button when that thread was faster).
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        reportEditorState(controller)
        controller.open()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals("Hallo", panelText(panel, R.id.agent_source))
        // nothing was prepared and no preparation is under way: not the "loading" state of a chosen workflow either
        assertNotEquals(latinIME.getString(R.string.agent_workflow_loading), panelText(panel, R.id.agent_status))
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
        assertFalse(helium314.keyboard.agent.providers.CloudHttpClient.isInitialized)
    }

    @Test fun typedWorkflowChoiceIsDroppedInIncognito() {
        val panel = prepareSkillEditor()
        val controller = latinIME.agentEditorController
        val workflow = nativeSkillWorkflow(true)
        saveNativeSkillWorkflow(workflow)
        setCursorPosition(19)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 19; initialSelEnd = 19 })
        assertTrue(controller.openWorkflow(workflow.id))
        assertEquals(latinIME.getString(R.string.agent_command_wf_pending), panelText(panel, R.id.agent_status))
        panel.onClose?.invoke()
        latinIME.prefs().edit().putBoolean(helium314.keyboard.latin.settings.Settings.PREF_ALWAYS_INCOGNITO_MODE, true).commit()
        try {
            setCursorPosition(7, 12)
            reportEditorState(controller)
            controller.open() // denied in incognito: the choice is dropped
            assertNotEquals(latinIME.getString(R.string.agent_command_wf_pending), panelText(panel, R.id.agent_status))
        } finally {
            latinIME.prefs().edit().putBoolean(helium314.keyboard.latin.settings.Settings.PREF_ALWAYS_INCOGNITO_MODE, false).commit()
        }
        controller.close()
        controller.open()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals("Hallo", panelText(panel, R.id.agent_source))
        assertEquals(android.view.View.GONE, panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).visibility)
    }

    private fun nativeSkillWorkflow(cloud: Boolean) = dev.agentkeyboard.core.WorkflowDefinition(
        java.util.UUID.randomUUID().toString(), 1, "Saved workflow", if (cloud) listOf(
            dev.agentkeyboard.core.WorkflowStep.Ai("first", dev.agentkeyboard.core.WorkflowInput.Selection,
                dev.agentkeyboard.core.AiTextAction.CORRECT, dev.agentkeyboard.core.WorkflowProvider.OPENAI, "skill-model"))
        else listOf(dev.agentkeyboard.core.WorkflowStep.Local("first", dev.agentkeyboard.core.WorkflowInput.Selection,
            dev.agentkeyboard.core.LocalTextAction.UPPERCASE)))

    private fun saveNativeSkillWorkflow(workflow: dev.agentkeyboard.core.WorkflowDefinition) {
        val store = helium314.keyboard.agent.WorkflowStore(latinIME) { true }
        store.replaceAll(listOf(workflow), store.snapshot().generation)
    }

    private fun prepareSkillEditor(): helium314.keyboard.agent.AgentPanelView {
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        latinIME.agentEditorController.destroy()
        val controller = helium314.keyboard.agent.AgentEditorController(latinIME, inputLogic,
            { helium314.keyboard.agent.TestRunJournal() })
        org.robolectric.util.ReflectionHelpers.setField(latinIME, "mAgentEditorController", controller)
        controller.credentialCheck = { true } // stage 120: without a key nothing is offered for sending
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        root.addView(panel)
        controller.attach(root)
        return panel
    }

    private fun awaitAgentUi(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 2_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            // Legacy fixture captures Handler messages globally. Dispatch actual
            // Runnable callbacks as Handler.dispatchMessage does, rather than
            // passing coroutine continuations to LatinIME's integer-message handler.
            for (queue in listOf(messages, delayedMessages)) {
                val callbacks = synchronized(queue) {
                    queue.filter { it.callback != null }.also { queue.removeAll(it.toSet()) }
                }
                callbacks.forEach { it.callback?.run() }
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            if (!condition()) Thread.sleep(5)
        }
        assertTrue(condition(), "Agent UI did not finish within the test deadline")
    }

    private fun generatedCloudActionFlow(action: dev.agentkeyboard.core.AiTextAction) {
        setText("prefix Hallo suffix")
        setCursorPosition(7, 12)
        val response = kotlinx.coroutines.CompletableDeferred<String>()
        var calls = 0
        val provider = object : dev.agentkeyboard.core.ModelProvider {
            override val id = "offline-test"
            override val capabilities = dev.agentkeyboard.core.ProviderCapabilities()
            override suspend fun generate(request: dev.agentkeyboard.core.ModelRequest, onTextDelta: (String) -> Unit): dev.agentkeyboard.core.ModelResponse {
                calls++
                assertEquals("Hallo", request.input)
                if (action == dev.agentkeyboard.core.AiTextAction.TRANSLATE) {
                    assertTrue(request.instruction.contains("German"))
                    assertFalse(request.instruction.contains("French"))
                }
                if (action == dev.agentkeyboard.core.AiTextAction.REPHRASE || action == dev.agentkeyboard.core.AiTextAction.REPLY) {
                    assertTrue(request.instruction.contains("professional"))
                    assertFalse(request.instruction.contains("friendly"))
                }
                return dev.agentkeyboard.core.ModelResponse(response.await())
            }
        }
        latinIME.agentEditorController.destroy()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val controller = helium314.keyboard.agent.AgentEditorController(latinIME, inputLogic, { journal }) { provider }
        org.robolectric.util.ReflectionHelpers.setField(latinIME, "mAgentEditorController", controller)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 7; initialSelEnd = 12 })
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        root.addView(panel)
        controller.attach(root)
        controller.open()
        panel.findViewById<android.widget.Button>(when (action) {
            dev.agentkeyboard.core.AiTextAction.CORRECT -> R.id.agent_cloud_correct
            dev.agentkeyboard.core.AiTextAction.TRANSLATE -> R.id.agent_cloud_translate
            dev.agentkeyboard.core.AiTextAction.REPHRASE -> R.id.agent_cloud_rephrase
            dev.agentkeyboard.core.AiTextAction.SUMMARIZE -> R.id.agent_cloud_summarize
            dev.agentkeyboard.core.AiTextAction.REPLY -> R.id.agent_cloud_reply
            dev.agentkeyboard.core.AiTextAction.ANALYZE -> R.id.agent_cloud_analyze
            dev.agentkeyboard.core.AiTextAction.ASK -> error("a question has no panel button, only the typed command")
            dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED -> error("a styled translation has no panel button, only the typed command")
        }).performClick()
        if (action == dev.agentkeyboard.core.AiTextAction.TRANSLATE) {
            // Configuration changes after the displayed approval cannot silently
            // change the task that the user is about to send.
            helium314.keyboard.agent.ModelSettings(latinIME).setTranslationLanguage(dev.agentkeyboard.core.TranslationLanguage.FRENCH)
        }
        if (action == dev.agentkeyboard.core.AiTextAction.REPHRASE || action == dev.agentkeyboard.core.AiTextAction.REPLY) {
            helium314.keyboard.agent.ModelSettings(latinIME).setWritingTone(dev.agentkeyboard.core.WritingTone.FRIENDLY)
        }
        assertEquals(0, calls)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals(1, calls)
        assertEquals("prefix Hallo suffix", text)
        response.complete("HALLO")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(helium314.keyboard.agent.ActionRunState.SUCCEEDED, journal.modelStates.values.single())
        assertEquals("prefix Hallo suffix", text)
        assertEquals("HALLO", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        if (action == dev.agentkeyboard.core.AiTextAction.ANALYZE) {
            assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled)
            assertTrue(panel.findViewById<android.widget.Button>(R.id.agent_copy).isEnabled)
            panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
            panel.onApply?.invoke() // Controller must also reject bypassing the disabled view.
            assertEquals("prefix Hallo suffix", text)
            controller.destroy()
            return
        }
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("prefix HALLO suffix", text)
        controller.destroy()
    }

    /** A test provider that records every request and answers with [response]. */
    private class QuestionProvider(val response: kotlinx.coroutines.CompletableDeferred<String> = kotlinx.coroutines.CompletableDeferred()) :
        dev.agentkeyboard.core.ModelProvider {
        val requests = mutableListOf<dev.agentkeyboard.core.ModelRequest>()
        override val id = "offline-test"
        override val capabilities = dev.agentkeyboard.core.ProviderCapabilities()
        override suspend fun generate(request: dev.agentkeyboard.core.ModelRequest, onTextDelta: (String) -> Unit): dev.agentkeyboard.core.ModelResponse {
            requests += request
            return dev.agentkeyboard.core.ModelResponse(response.await())
        }
    }

    /** A controller with the test provider and journal, attached to a panel; the field is started empty. */
    private fun questionSurface(provider: QuestionProvider, journal: helium314.keyboard.agent.TestRunJournal):
            Pair<helium314.keyboard.agent.AgentEditorController, helium314.keyboard.agent.AgentPanelView> {
        latinIME.agentEditorController.destroy()
        val controller = helium314.keyboard.agent.AgentEditorController(latinIME, inputLogic, { journal }) { provider }
        org.robolectric.util.ReflectionHelpers.setField(latinIME, "mAgentEditorController", controller)
        val root = android.widget.FrameLayout(latinIME)
        val panel = helium314.keyboard.agent.AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        root.addView(panel)
        controller.attach(root)
        setText("")
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 0; initialSelEnd = 0 })
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        return controller to panel
    }

    /**
     * Types [typed], reports the cursor like the editor would and opens the panel's send preview of
     * [request] for the typed command: the details view a failed request in the strip opens.
     */
    private fun openQuestionPanel(controller: helium314.keyboard.agent.AgentEditorController, typed: String, request: String,
                                  action: dev.agentkeyboard.core.AiTextAction = dev.agentkeyboard.core.AiTextAction.ASK) {
        chainInput(typed)
        controller.selectionChanged(text.length, text.length, composingStart, composingEnd)
        assertTrue(controller.openQuestion(request, text.substring(text.indexOf('@')), text.length, action))
    }

    private fun panelText(panel: android.view.View, id: Int) = panel.findViewById<android.widget.TextView>(id).text.toString()

    @Test fun typedQuestionPanelIsSentOnlyAfterSendAndTheAnswerReplacesTheCommandOnlyAfterInsert() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        openQuestionPanel(controller, "x @ki wie hoch ist der Mount Everest", "wie hoch ist der Mount Everest")
        // the field is unchanged and the panel shows exactly the text that would be sent
        assertEquals("x @ki wie hoch ist der Mount Everest", text)
        assertEquals(android.view.View.VISIBLE, panel.visibility)
        assertEquals("wie hoch ist der Mount Everest", panelText(panel, R.id.agent_source))
        val confirmation = panelText(panel, R.id.agent_cloud_confirmation)
        assertTrue(confirmation.contains(helium314.keyboard.agent.ModelSettings.DEFAULT_MODEL))
        assertTrue(confirmation.contains("OpenAI"))
        assertTrue(confirmation.contains("30")) // characters of the question
        assertEquals(android.view.View.VISIBLE, panel.findViewById<android.view.View>(R.id.agent_cloud_send).visibility)
        // the selection actions stay off: there is no selection
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_cloud_correct).isEnabled)
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_uppercase).isEnabled)
        panel.onPrepareCloud?.invoke(dev.agentkeyboard.core.AiTextAction.CORRECT) // bypassing the disabled view changes nothing
        assertEquals(android.view.View.VISIBLE, panel.findViewById<android.view.View>(R.id.agent_cloud_send).visibility)
        assertTrue(provider.requests.isEmpty())
        assertTrue(journal.states.isEmpty())

        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        panel.onSendCloud?.invoke() // the approval is consumed: a second send starts nothing
        assertEquals(1, provider.requests.size)
        val request = provider.requests.single()
        assertEquals("wie hoch ist der Mount Everest", request.input) // exactly the shown question, nothing else of the field
        assertEquals(dev.agentkeyboard.core.AiTextAction.ASK.instruction(), request.instruction)
        assertEquals(helium314.keyboard.agent.ModelSettings.DEFAULT_MODEL, request.model)
        assertEquals("x @ki wie hoch ist der Mount Everest", text)

        provider.response.complete("8849 m")
        awaitAgentUi { panelText(panel, R.id.agent_result) == "8849 m" }
        assertEquals(helium314.keyboard.agent.ActionRunState.SUCCEEDED, journal.modelStates.values.single())
        assertEquals(helium314.keyboard.agent.RunSubject.TextAction(dev.agentkeyboard.core.AiTextAction.ASK), journal.subjects.values.single())
        assertEquals("x @ki wie hoch ist der Mount Everest", text) // nothing is replaced automatically
        val insert = panel.findViewById<android.widget.Button>(R.id.agent_apply)
        assertTrue(insert.isEnabled)
        assertEquals(latinIME.getString(R.string.agent_command_ki_insert), insert.text.toString())
        assertTrue(panel.findViewById<android.widget.Button>(R.id.agent_copy).isEnabled)

        insert.performClick()
        assertEquals("x 8849 m", text) // exactly the command is replaced, in one commit
        assertEquals(android.view.View.GONE, panel.visibility)
        assertTrue(inputLogic.isAgentHistorySuppressed) // generated text is not learned from
        checkConnectionConsistency()
        panel.onApply?.invoke() // a second tap has nothing left to insert
        assertEquals("x 8849 m", text)
        controller.destroy()
    }

    @Test fun typedQuestionPanelWithoutAKeyShowsTheWayToTheSettingsAndSendsNothing() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        controller.credentialCheck = { false }
        openQuestionPanel(controller, "x @ki hallo", "hallo")
        assertEquals(latinIME.getString(R.string.agent_command_ki_credentials), panelText(panel, R.id.agent_status))
        assertEquals(android.view.View.GONE, panel.findViewById<android.view.View>(R.id.agent_cloud_send).visibility)
        assertTrue(panel.findViewById<android.view.View>(R.id.agent_cloud_settings).isEnabled) // the way to the AI settings
        panel.onSendCloud?.invoke() // even a direct send has no approval to use
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(provider.requests.isEmpty())
        assertTrue(journal.states.isEmpty())
        assertEquals("x @ki hallo", text)
        controller.destroy()
    }

    @Test fun cancelledQuestionPanelShowsNoAnswerAndChangesNothing() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        openQuestionPanel(controller, "x @ki hallo", "hallo")
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_cancel).performClick() // before sending
        assertTrue(provider.requests.isEmpty())
        assertEquals("hallo", panelText(panel, R.id.agent_source))
        assertEquals(latinIME.getString(R.string.agent_cloud_cancelled), panelText(panel, R.id.agent_status))
        panel.onSendCloud?.invoke() // the cancelled approval is gone
        assertTrue(provider.requests.isEmpty())

        openQuestionPanel(controller, "", "hallo") // again: a fresh preview
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals(1, provider.requests.size)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_cancel).performClick() // while waiting
        provider.response.complete("zu spät")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(helium314.keyboard.agent.ActionRunState.CANCELLED, journal.modelStates.values.single())
        assertEquals(latinIME.getString(R.string.agent_panel_empty), panelText(panel, R.id.agent_result)) // no answer shown
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled)
        panel.onApply?.invoke()
        assertEquals("x @ki hallo", text)
        controller.destroy()
    }

    @Test fun answerIsInsertedAtTheCursorWhenTheCommandIsGone() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        setText("x ")
        setCursorPosition(2)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 2; initialSelEnd = 2 })
        controller.selectionChanged(2, 2, -1, -1)
        assertTrue(controller.openQuestion("frage", "@ki frage", 11)) // the command is no longer there
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals("frage", provider.requests.single().input)
        provider.response.complete("Antwort")
        awaitAgentUi { panelText(panel, R.id.agent_result) == "Antwort" }
        assertEquals("x ", text)
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("x Antwort", text)
        assertEquals(android.view.View.GONE, panel.visibility)
        controller.destroy()
    }

    @Test fun questionIsNotPreparedInProtectedFields() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        controller.startEditor(EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; initialSelStart = 0; initialSelEnd = 0 })
        // even a direct call cannot prepare a request from a password field
        assertTrue(controller.openQuestion("hallo", "@ki hallo", 0))
        assertEquals(latinIME.getString(R.string.agent_panel_protected), panelText(panel, R.id.agent_status))
        assertEquals(android.view.View.GONE, panel.findViewById<android.view.View>(R.id.agent_cloud_send).visibility)
        panel.onSendCloud?.invoke()
        assertTrue(provider.requests.isEmpty())
        controller.destroy()
    }

    /** Types [typed], reports the cursor like the editor would and taps the chip labelled [label]. */
    private fun tapCommandChip(controller: helium314.keyboard.agent.AgentEditorController, typed: String, label: String) {
        chainInput(typed)
        controller.selectionChanged(text.length, text.length, composingStart, composingEnd)
        val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, android.widget.FrameLayout(latinIME))
        assertNotNull(chips)
        val row = (chips as android.view.ViewGroup).getChildAt(0) as android.view.ViewGroup
        (0 until row.childCount).map { row.getChildAt(it) as android.widget.TextView }
            .single { it.text.toString() == label }
            .performClick()
    }

    private val translationRequest =
        "Translation style:\nnatürliches slang spanisch\n\nText to translate:\nwann treffen wir uns morgen du geile sau"

    @Test fun typedTranslationPanelIsSentOnlyAfterSendAndReplacesTheCommandOnlyAfterInsert() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        val typed = "x @translate \"wann treffen wir uns morgen du geile sau\" natürliches slang spanisch"
        openQuestionPanel(controller, typed, translationRequest, dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED)
        // the field is unchanged and the panel shows exactly the request: style and text, labelled
        assertEquals(typed, text)
        assertEquals(android.view.View.VISIBLE, panel.visibility)
        assertEquals(translationRequest, panelText(panel, R.id.agent_source))
        assertEquals(Int.MAX_VALUE, panel.findViewById<android.widget.TextView>(R.id.agent_source).maxLines) // never cut off
        val confirmation = panelText(panel, R.id.agent_cloud_confirmation)
        assertEquals(latinIME.getString(R.string.agent_command_translate_confirm, helium314.keyboard.agent.ModelSettings.DEFAULT_MODEL,
            translationRequest.length, "OpenAI"), confirmation)
        assertEquals(latinIME.getString(R.string.agent_command_translate_send, "OpenAI"), panelText(panel, R.id.agent_cloud_send))
        // the selection actions stay off, and bypassing them changes nothing
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_cloud_translate).isEnabled)
        panel.onPrepareCloud?.invoke(dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED)
        panel.onPrepareCloud?.invoke(dev.agentkeyboard.core.AiTextAction.CORRECT)
        assertEquals(confirmation, panelText(panel, R.id.agent_cloud_confirmation))
        assertTrue(provider.requests.isEmpty())
        assertTrue(journal.states.isEmpty())

        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        panel.onSendCloud?.invoke() // the approval is consumed: a second send starts nothing
        assertEquals(1, provider.requests.size)
        val request = provider.requests.single()
        assertEquals(translationRequest, request.input) // exactly the shown request, nothing else of the field
        assertEquals(dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED.instruction(), request.instruction)
        assertEquals(helium314.keyboard.agent.ModelSettings.DEFAULT_MODEL, request.model)
        assertEquals(typed, text)

        provider.response.complete("¿cuándo nos vemos mañana, cabrón?")
        awaitAgentUi { panelText(panel, R.id.agent_result) == "¿cuándo nos vemos mañana, cabrón?" }
        assertEquals(helium314.keyboard.agent.ActionRunState.SUCCEEDED, journal.modelStates.values.single())
        assertEquals(helium314.keyboard.agent.RunSubject.TextAction(dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED),
            journal.subjects.values.single())
        assertEquals(latinIME.getString(R.string.agent_command_translate_ready), panelText(panel, R.id.agent_status))
        assertEquals(typed, text) // nothing is replaced automatically
        val insert = panel.findViewById<android.widget.Button>(R.id.agent_apply)
        assertTrue(insert.isEnabled)
        assertTrue(panel.findViewById<android.widget.Button>(R.id.agent_copy).isEnabled)

        insert.performClick()
        assertEquals("x ¿cuándo nos vemos mañana, cabrón?", text) // exactly the command is replaced, in one commit
        assertEquals(android.view.View.GONE, panel.visibility)
        assertTrue(inputLogic.isAgentHistorySuppressed) // generated text is not learned from
        checkConnectionConsistency()
        panel.onApply?.invoke() // a second tap has nothing left to insert
        assertEquals("x ¿cuándo nos vemos mañana, cabrón?", text)
        controller.destroy()
    }

    @Test fun typedTranslationPanelWithoutAKeyShowsTheWayToTheSettingsAndSendsNothing() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        controller.credentialCheck = { false }
        openQuestionPanel(controller, "x @translate \"hallo\"", "Translation style:\nnatural English\n\nText to translate:\nhallo",
            dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED)
        assertEquals(latinIME.getString(R.string.agent_command_translate_credentials), panelText(panel, R.id.agent_status))
        assertEquals(android.view.View.GONE, panel.findViewById<android.view.View>(R.id.agent_cloud_send).visibility)
        assertTrue(panel.findViewById<android.view.View>(R.id.agent_cloud_settings).isEnabled) // the way to the AI settings
        panel.onSendCloud?.invoke() // even a direct send has no approval to use
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(provider.requests.isEmpty())
        assertTrue(journal.states.isEmpty())
        assertEquals("x @translate \"hallo\"", text)
        controller.destroy()
    }

    @Test fun typedTranslationWithoutQuotesOffersOnlyAHintAndOpensNothing() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        tapCommandChip(controller, "x @translate hallo spanisch", latinIME.getString(R.string.agent_command_translate_hint))
        assertNotEquals(android.view.View.VISIBLE, panel.visibility)
        panel.onSendCloud?.invoke()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertTrue(provider.requests.isEmpty())
        assertEquals("x @translate hallo spanisch", text)
        controller.destroy()
    }

    @Test fun typedTranslationPanelCancelledShowsNothingAndChangesNothing() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        val request = "Translation style:\nspanisch\n\nText to translate:\nhallo"
        openQuestionPanel(controller, "x @translate \"hallo\" spanisch", request, dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_cancel).performClick() // before sending
        assertTrue(provider.requests.isEmpty())
        assertEquals(request, panelText(panel, R.id.agent_source))
        assertEquals(latinIME.getString(R.string.agent_cloud_cancelled), panelText(panel, R.id.agent_status))
        panel.onSendCloud?.invoke() // the cancelled approval is gone
        assertTrue(provider.requests.isEmpty())

        openQuestionPanel(controller, "", request, dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED) // again: a fresh preview
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals(request, provider.requests.single().input)
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_cancel).performClick() // while waiting
        provider.response.complete("hola")
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertEquals(helium314.keyboard.agent.ActionRunState.CANCELLED, journal.modelStates.values.single())
        assertEquals(latinIME.getString(R.string.agent_panel_empty), panelText(panel, R.id.agent_result)) // no translation shown
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled)
        panel.onApply?.invoke()
        assertEquals("x @translate \"hallo\" spanisch", text)
        controller.destroy()
    }

    @Test fun typedTranslationIsInsertedAtTheCursorWhenTheCommandIsGone() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        setText("x ")
        setCursorPosition(2)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 2; initialSelEnd = 2 })
        controller.selectionChanged(2, 2, -1, -1)
        val request = "Translation style:\nspanisch\n\nText to translate:\nhallo"
        // the command is no longer there
        assertTrue(controller.openQuestion(request, "@translate \"hallo\" spanisch", 29, dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED))
        panel.findViewById<android.widget.Button>(R.id.agent_cloud_send).performClick()
        assertEquals(request, provider.requests.single().input)
        provider.response.complete("hola")
        awaitAgentUi { panelText(panel, R.id.agent_result) == "hola" }
        assertEquals("x ", text)
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("x hola", text)
        assertEquals(android.view.View.GONE, panel.visibility)
        controller.destroy()
    }

    @Test fun typedTranslationIsTheOnlyOtherActionATypedRequestCanOpen() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        for (action in dev.agentkeyboard.core.AiTextAction.entries.filter {
                it != dev.agentkeyboard.core.AiTextAction.ASK && it != dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED })
            assertFalse(controller.openQuestion("hallo", "@ki hallo", 9, action), action.name)
        assertNotEquals(android.view.View.VISIBLE, panel.visibility)
        panel.onSendCloud?.invoke()
        assertTrue(provider.requests.isEmpty())
        controller.destroy()
    }

    // Variante A: `@ki` and `@translate` in two taps from the strip, without the panel

    /** Types [typed] and reports the cursor like the editor would. */
    private fun typeCommand(controller: helium314.keyboard.agent.AgentEditorController, typed: String) {
        chainInput(typed)
        controller.selectionChanged(text.length, text.length, composingStart, composingEnd)
    }

    /** The chips the strip shows now for the text before the cursor (a normal strip update). */
    private fun commandStrip(): android.view.ViewGroup {
        val chips = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, android.widget.FrameLayout(latinIME))
        assertNotNull(chips)
        return chips as android.view.ViewGroup
    }

    private fun chipViews(strip: android.view.ViewGroup): List<android.view.View> =
        (strip.getChildAt(0) as android.view.ViewGroup).let { row -> (0 until row.childCount).map { row.getChildAt(it) } }

    private fun chipLabel(chip: android.view.View): String = when (chip) {
        is android.widget.TextView -> chip.text.toString()
        is android.view.ViewGroup -> (0 until chip.childCount).map { chip.getChildAt(it) }
            .filterIsInstance<android.widget.TextView>().single().text.toString()
        else -> ""
    }

    private fun chipLabels(strip: android.view.ViewGroup) = chipViews(strip).map(::chipLabel)

    private fun tapStripChip(strip: android.view.ViewGroup, label: String) {
        assertTrue(chipViews(strip).single { chipLabel(it) == label }.performClick())
    }

    private val askingLabel get() = latinIME.getString(R.string.agent_command_ai_asking)
    private val cancelLabel get() = latinIME.getString(R.string.agent_command_ai_cancel)

    @Test fun typedQuestionIsSentWithOneTapAndOnlyTheAnswerChipReplacesTheCommand() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki wie hoch ist der Mount Everest")
        val strip = commandStrip()
        val send = latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "wie hoch ist der Mount Everest")
        assertEquals(listOf(send), chipLabels(strip)) // names the provider it sends to
        assertTrue(provider.requests.isEmpty()) // nothing is sent before the tap
        assertTrue(journal.states.isEmpty())

        tapStripChip(strip, send)
        assertEquals(1, provider.requests.size)
        val request = provider.requests.single()
        assertEquals("wie hoch ist der Mount Everest", request.input) // exactly the typed question, nothing else of the field
        assertEquals(dev.agentkeyboard.core.AiTextAction.ASK.instruction(), request.instruction)
        assertEquals(helium314.keyboard.agent.ModelSettings.DEFAULT_MODEL, request.model)
        assertNotEquals(android.view.View.VISIBLE, panel.visibility) // no panel in between
        assertEquals("x @ki wie hoch ist der Mount Everest", text)

        // waiting: moving dots before the text, and a way to cancel
        assertEquals(listOf(askingLabel, cancelLabel), chipLabels(strip))
        val loading = chipViews(strip).first() as android.view.ViewGroup
        assertTrue(loading.getChildAt(0) is helium314.keyboard.agent.LoadingDotsView)
        assertFalse(loading.isClickable)
        // a normal strip update while waiting shows the same chips and sends nothing new
        val rebuilt = commandStrip()
        assertEquals(listOf(askingLabel, cancelLabel), chipLabels(rebuilt))
        assertEquals(1, provider.requests.size)

        provider.response.complete("8849 m")
        awaitAgentUi { chipLabels(rebuilt).firstOrNull() == "8849 m" }
        assertEquals(listOf("8849 m", "↻", "✕"), chipLabels(rebuilt))
        assertEquals(helium314.keyboard.agent.ActionRunState.SUCCEEDED, journal.modelStates.values.single())
        assertEquals(helium314.keyboard.agent.RunSubject.TextAction(dev.agentkeyboard.core.AiTextAction.ASK), journal.subjects.values.single())
        assertEquals("x @ki wie hoch ist der Mount Everest", text) // nothing is replaced automatically
        assertEquals(listOf("8849 m", "↻", "✕"), chipLabels(commandStrip())) // and the answer survives strip updates

        tapStripChip(rebuilt, "8849 m")
        assertEquals("x 8849 m", text) // exactly the command is replaced, in one commit
        assertTrue(inputLogic.isAgentHistorySuppressed) // generated text is not learned from
        checkConnectionConsistency()
        assertFalse(controller.insertCommandAnswer("@ki wie hoch ist der Mount Everest", 36)) // nothing left to insert
        assertEquals("x 8849 m", text)
        assertEquals(1, provider.requests.size)
        controller.destroy()
    }

    @Test fun typedTranslationIsSentWithOneTapAndOnlyTheAnswerChipReplacesTheCommand() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        val typed = "x @translate \"wann treffen wir uns morgen du geile sau\" natürliches slang spanisch"
        typeCommand(controller, typed)
        val strip = commandStrip()
        val send = latinIME.getString(R.string.agent_command_translate_chip, "OpenAI", "natürliches slang spanisch")
        assertEquals(listOf(send), chipLabels(strip))
        assertTrue(provider.requests.isEmpty())
        tapStripChip(strip, send)
        assertEquals(translationRequest, provider.requests.single().input) // the same request as the panel sends
        assertEquals(dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED.instruction(), provider.requests.single().instruction)
        assertEquals(listOf(latinIME.getString(R.string.agent_command_ai_translating), cancelLabel), chipLabels(strip))
        provider.response.complete("¿cuándo nos vemos mañana, cabrón?")
        awaitAgentUi { chipLabels(strip).firstOrNull() == "¿cuándo nos vemos mañana, cabrón?" }
        assertEquals(helium314.keyboard.agent.RunSubject.TextAction(dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED),
            journal.subjects.values.single())
        assertEquals(typed, text)
        tapStripChip(strip, "¿cuándo nos vemos mañana, cabrón?")
        assertEquals("x ¿cuándo nos vemos mañana, cabrón?", text)
        assertTrue(inputLogic.isAgentHistorySuppressed)
        checkConnectionConsistency()
        controller.destroy()
    }

    @Test fun typedQuestionCancelChipStopsTheRunAndNoAnswerShows() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki hallo")
        val strip = commandStrip()
        val send = latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo")
        tapStripChip(strip, send)
        tapStripChip(strip, cancelLabel)
        assertEquals(listOf(send), chipLabels(strip)) // the send chip again
        awaitAgentUi { journal.modelStates.values.singleOrNull() == helium314.keyboard.agent.ActionRunState.CANCELLED }
        provider.response.complete("zu spät")
        awaitAgentUi { true }
        assertEquals(listOf(send), chipLabels(strip))
        assertEquals(listOf(send), chipLabels(commandStrip()))
        assertEquals("x @ki hallo", text)
        assertEquals(1, provider.requests.size)
        controller.destroy()
    }

    @Test fun typedQuestionIsCancelledByTypingAndNoStaleAnswerShows() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki hallo")
        tapStripChip(commandStrip(), latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo"))
        typeCommand(controller, " du") // the editor reports the new cursor
        awaitAgentUi { journal.modelStates.values.singleOrNull() == helium314.keyboard.agent.ActionRunState.CANCELLED }
        provider.response.complete("Antwort")
        awaitAgentUi { true }
        assertEquals(listOf(latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo du")), chipLabels(commandStrip()))
        // deleting back to the sent text does not bring the old answer back
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        controller.selectionChanged(text.length, text.length, composingStart, composingEnd)
        assertEquals("x @ki hallo", text)
        assertEquals(listOf(latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo")), chipLabels(commandStrip()))
        assertEquals(1, provider.requests.size)
        assertEquals("x @ki hallo", text)
        controller.destroy()
    }

    @Test fun typedQuestionIsCancelledWhenTheStripIsBuiltForChangedText() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki hallo")
        tapStripChip(commandStrip(), latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo"))
        chainInput(" du") // no cursor report yet: the strip for the new text ends the request
        val strip = commandStrip()
        assertEquals(listOf(latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo du")), chipLabels(strip))
        awaitAgentUi { journal.modelStates.values.singleOrNull() == helium314.keyboard.agent.ActionRunState.CANCELLED }
        provider.response.complete("Antwort")
        awaitAgentUi { true }
        assertFalse("Antwort" in chipLabels(strip))
        assertEquals("x @ki hallo du", text)
        controller.destroy()
    }

    @Test fun typedQuestionIsCancelledWhenTheFieldTurnsProtected() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki hallo")
        tapStripChip(commandStrip(), latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo"))
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        val strip = helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, android.widget.FrameLayout(latinIME))
        awaitAgentUi { journal.modelStates.values.singleOrNull() == helium314.keyboard.agent.ActionRunState.CANCELLED }
        provider.response.complete("Antwort")
        awaitAgentUi { true }
        assertTrue(strip == null || "Antwort" !in chipLabels(strip as android.view.ViewGroup))
        assertEquals("x @ki hallo", text)
        controller.destroy()
    }

    @Test fun typedQuestionRetryNeedsANewTapAndDiscardDropsTheAnswer() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki hallo")
        val strip = commandStrip()
        val send = latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo")
        tapStripChip(strip, send)
        provider.response.complete("Antwort")
        awaitAgentUi { chipLabels(strip).firstOrNull() == "Antwort" }
        awaitAgentUi { true }
        assertEquals(1, provider.requests.size) // an answer never sends again by itself
        tapStripChip(strip, "↻")
        assertEquals(2, provider.requests.size)
        assertEquals(provider.requests[0].input, provider.requests[1].input)
        awaitAgentUi { chipLabels(strip).firstOrNull() == "Antwort" }
        assertEquals(2, journal.modelStates.size) // two taps, two journaled runs
        tapStripChip(strip, "✕")
        assertEquals(listOf(send), chipLabels(strip))
        assertEquals("x @ki hallo", text)
        assertEquals(2, provider.requests.size)
        controller.destroy()
    }

    @Test fun typedQuestionWithoutAKeySendsNothingAndItsChipOpensTheAiSettings() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        controller.credentialCheck = { false }
        typeCommand(controller, "x @ki hallo")
        val strip = commandStrip()
        tapStripChip(strip, latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo"))
        val noKey = latinIME.getString(R.string.agent_command_ai_no_key)
        assertEquals(listOf(noKey), chipLabels(strip))
        awaitAgentUi { true }
        assertTrue(provider.requests.isEmpty())
        assertTrue(journal.states.isEmpty())
        tapStripChip(strip, noKey)
        val started = org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication()).nextStartedActivity
        assertNotNull(started)
        assertTrue(started.getBooleanExtra(helium314.keyboard.agent.AgentPreferences.OPEN_AI_SETTINGS, false))
        assertNotEquals(android.view.View.VISIBLE, panel.visibility)
        assertTrue(provider.requests.isEmpty())
        assertEquals("x @ki hallo", text)
        controller.destroy()
    }

    @Test fun typedQuestionFailureIsOneChipThatOpensThePanelWithTheReason() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, panel) = questionSurface(provider, journal)
        typeCommand(controller, "x @ki hallo")
        val strip = commandStrip()
        tapStripChip(strip, latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "hallo"))
        provider.response.completeExceptionally(helium314.keyboard.agent.providers.CloudFailure(
            helium314.keyboard.agent.providers.CloudError.REFUSED))
        val refused = latinIME.getString(R.string.agent_command_ai_refused)
        awaitAgentUi { chipLabels(strip) == listOf(refused) }
        assertEquals(1, provider.requests.size) // no retry by itself
        tapStripChip(strip, refused)
        // the panel is the details view: the same request, ready for a new explicit Send, and why it failed
        assertEquals(android.view.View.VISIBLE, panel.visibility)
        assertEquals("hallo", panelText(panel, R.id.agent_source))
        assertEquals(android.view.View.VISIBLE, panel.findViewById<android.view.View>(R.id.agent_cloud_send).visibility)
        assertEquals(latinIME.getString(R.string.agent_cloud_refused), panelText(panel, R.id.agent_status))
        assertEquals(1, provider.requests.size)
        assertEquals("x @ki hallo", text)
        controller.destroy()
    }

    @Test fun typedQuestionAnswerIsInsertedAtTheCursorOnlyWhenTheCommandIsGone() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        setText("x ")
        setCursorPosition(2)
        controller.startEditor(EditorInfo().apply { inputType = currentInputType; initialSelStart = 2; initialSelEnd = 2 })
        controller.selectionChanged(2, 2, -1, -1)
        var changes = 0
        // the command is no longer before the cursor
        val sent = controller.sendCommandRequest("frage", "@ki frage", 2, dev.agentkeyboard.core.AiTextAction.ASK) { changes++ }
        assertNotNull(sent)
        assertEquals("frage", provider.requests.single().input)
        provider.response.complete("Antwort")
        awaitAgentUi { changes == 1 }
        assertEquals("x ", text)
        assertTrue(controller.insertCommandAnswer("@ki frage", 2))
        assertEquals("x Antwort", text)
        controller.destroy()
    }

    @Test fun typedRequestFromTheStripTakesOnlyQuestionsAndTranslations() {
        val provider = QuestionProvider()
        val journal = helium314.keyboard.agent.TestRunJournal()
        val (controller, _) = questionSurface(provider, journal)
        for (action in dev.agentkeyboard.core.AiTextAction.entries.filter {
                it != dev.agentkeyboard.core.AiTextAction.ASK && it != dev.agentkeyboard.core.AiTextAction.TRANSLATE_STYLED })
            kotlin.test.assertNull(controller.sendCommandRequest("hallo", "@ki hallo", 9, action) {}, action.name)
        awaitAgentUi { true }
        assertTrue(provider.requests.isEmpty())
        controller.destroy()
    }

    // stage 23g: a fresh screenshot is offered between words, before next-word suggestions

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipShowsBetweenWordsAndSuggestionsWhileAWordIsTyped() {
        val strip = screenshotStrip()
        assertTrue(screenshotShown(strip)) // empty field: the chip right away
        typeAndUpdate("Hal")
        assertTrue(composer.isComposingWord)
        assertFalse(screenshotShown(strip)) // a word is typed: its suggestions
        typeAndUpdate(' ')
        assertTrue(screenshotShown(strip)) // after the space
        typeAndUpdate("du")
        assertFalse(screenshotShown(strip)) // the first letter brings the suggestions back
        typeAndUpdate('.')
        assertTrue(screenshotShown(strip)) // after punctuation
        typeAndUpdate("Ja")
        assertFalse(screenshotShown(strip))
        typeAndUpdate('\n')
        assertTrue(screenshotShown(strip)) // after a new line
        typeAndUpdate('x')
        assertFalse(screenshotShown(strip))
        typeAndUpdate(' ')
        assertTrue(screenshotShown(strip)) // and again, until it is used, closed or too old
        assertEquals("Hal du.Ja\nx ", text) // the chip never inserts anything by itself
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipOnlyChangesTheStripNotTheSuggestionsForAutocorrection() {
        val strip = screenshotStrip()
        val words = SuggestedWords(arrayListOf(SuggestedWordInfo("hallo", "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0)),
            null, null, false, false, false, SuggestedWords.INPUT_STYLE_PREDICTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        latinIME.setSuggestions(words)
        handleMessages()
        assertTrue(screenshotShown(strip))
        assertTrue(inputLogic.mSuggestedWords === words) // InputLogic still gets them
        // the chip goes on closing, and the normal strip comes back at once
        closeScreenshotChip(strip)
        assertFalse(screenshotShown(strip))
        latinIME.setSuggestions(words)
        handleMessages()
        assertFalse(screenshotShown(strip))
        assertTrue(stripWords(strip).contains("hallo"))
        typeAndUpdate("ok ")
        assertFalse(screenshotShown(strip)) // a closed screenshot does not come back
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipGivesWayToTypedCommandChips() {
        helium314.keyboard.agent.KeyboardCommands.load(latinIME)
        val strip = screenshotStrip()
        assertTrue(screenshotShown(strip))
        typeAndUpdate("x @math 12*3 ")
        assertFalse(composer.isComposingWord)
        assertFalse(screenshotShown(strip))
        assertNotNull(strip.findViewById<android.view.View>(R.id.agent_command_chips))
    }

    /** Stage 54: the update chip takes only the neutral strip of the real keyboard, never word suggestions, never locked. */
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun updateChipShowsOnlyOnTheNeutralStripWhileANewerBuildIsKnown() {
        helium314.keyboard.keyboard.internal.KeyboardIconsSet.instance.loadIcons(latinIME)
        val themed = android.view.ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        val root = android.widget.FrameLayout(themed)
        val container = android.view.LayoutInflater.from(themed).inflate(R.layout.strip_container, root, false) as android.view.ViewGroup
        root.addView(container)
        root.addView(MainKeyboardView(themed, null).apply { id = R.id.keyboard_view })
        latinIME.updateSuggestionStripView(root)
        val strip = container.findViewById<android.view.View>(R.id.suggestion_strip_view)
        fun chip() = strip.findViewWithTag<android.view.View>(helium314.keyboard.agent.updates.UpdateChip.TAG)
        val chips = helium314.keyboard.agent.updates.UpdateChip
        val defaults = chips.locked to chips.installed
        var locked = false
        chips.locked = { locked }
        chips.installed = { 20L }
        val asset = { name: String -> dev.agentkeyboard.core.ReleaseAsset(name, 100, dev.agentkeyboard.core.UpdateReleases.downloadUrl("build-22", name)) }
        try {
            setText("")
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            kotlin.test.assertNull(chip(), "nothing known")
            helium314.keyboard.agent.updates.UpdateSettings(latinIME).remember(dev.agentkeyboard.core.AvailableBuild(22,
                asset(dev.agentkeyboard.core.UpdateReleases.apkName(22)), asset(dev.agentkeyboard.core.UpdateReleases.checksumName(22))), 20)
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            assertNotNull(chip())
            assertTrue(stripWords(strip).contains(latinIME.getString(R.string.agent_update_chip, 22L)))
            // word suggestions take the strip; the chip never hides them
            val words = SuggestedWords(arrayListOf(SuggestedWordInfo("hallo", "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0)),
                null, null, false, false, false, SuggestedWords.INPUT_STYLE_PREDICTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
            latinIME.setSuggestions(words)
            handleMessages()
            kotlin.test.assertNull(chip())
            assertTrue(stripWords(strip).contains("hallo"))
            // typed command chips come first
            helium314.keyboard.agent.KeyboardCommands.load(latinIME)
            typeAndUpdate("@math 12*3")
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            kotlin.test.assertNull(chip())
            assertNotNull(strip.findViewById<android.view.View>(R.id.agent_command_chips))
            setText("")
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            assertNotNull(chip())
            // locked: no chip
            locked = true
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            kotlin.test.assertNull(chip())
            // stage 56: the strip itself never checks, and the check on open skips Robolectric's unvalidated network
            assertEquals(0L, helium314.keyboard.agent.updates.UpdateSettings(latinIME).checkedAt, "the keyboard never checks")
        } finally {
            chips.locked = defaults.first
            chips.installed = defaults.second
        }
    }

    /**
     * Stage 56: a newer build found by the check when the keyboard opens shows the chip on the neutral
     * strip of the same field without any further action; never instead of words, never locked.
     */
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun updateChipAppearsAtOnceWhenTheCheckOnOpenFindsANewerBuild() {
        helium314.keyboard.keyboard.internal.KeyboardIconsSet.instance.loadIcons(latinIME)
        val themed = android.view.ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        val root = android.widget.FrameLayout(themed)
        val container = android.view.LayoutInflater.from(themed).inflate(R.layout.strip_container, root, false) as android.view.ViewGroup
        root.addView(container)
        root.addView(MainKeyboardView(themed, null).apply { id = R.id.keyboard_view })
        latinIME.updateSuggestionStripView(root)
        val strip = container.findViewById<android.view.View>(R.id.suggestion_strip_view)
        fun chip() = strip.findViewWithTag<android.view.View>(helium314.keyboard.agent.updates.UpdateChip.TAG)
        val chips = helium314.keyboard.agent.updates.UpdateChip
        val onOpen = helium314.keyboard.agent.updates.UpdateOnOpen
        val defaults = listOf(chips.locked, chips.installed, onOpen.clock, onOpen.online, onOpen.dataSaver, onOpen.client, onOpen.executor)
        var locked = false
        var now = 1_800_000_000_000L
        var newest = 22L
        val tasks = mutableListOf<Runnable>()
        val http = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val json = kotlinx.serialization.json.buildJsonArray {
                add(kotlinx.serialization.json.buildJsonObject {
                    put("tag_name", kotlinx.serialization.json.JsonPrimitive("build-$newest"))
                    put("assets", kotlinx.serialization.json.buildJsonArray {
                        for (name in listOf(dev.agentkeyboard.core.UpdateReleases.apkName(newest), dev.agentkeyboard.core.UpdateReleases.checksumName(newest)))
                            add(kotlinx.serialization.json.buildJsonObject {
                                put("name", kotlinx.serialization.json.JsonPrimitive(name))
                                put("size", kotlinx.serialization.json.JsonPrimitive(1000))
                                put("browser_download_url", kotlinx.serialization.json.JsonPrimitive(dev.agentkeyboard.core.UpdateReleases.downloadUrl("build-$newest", name)))
                            })
                    })
                })
            }.toString()
            okhttp3.Response.Builder().request(request).protocol(okhttp3.Protocol.HTTP_1_1).code(200).message("OK")
                .body(okhttp3.ResponseBody.Companion.run { json.toByteArray().toResponseBody() }).build()
        }.build()
        chips.locked = { locked }
        chips.installed = { 20L }
        onOpen.clock = { now }
        onOpen.online = { true }
        onOpen.dataSaver = { false }
        onOpen.client = { helium314.keyboard.agent.updates.GitHubUpdateClient(http) }
        onOpen.executor = java.util.concurrent.Executor { tasks += it }
        fun runCheck() {
            while (tasks.isNotEmpty()) tasks.removeAt(0).run()
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() // the refresh posted to the main thread
        }
        try {
            setText("") // the keyboard opens in a field: the check starts in the background
            handleMessages()
            kotlin.test.assertNull(chip(), "nothing known yet")
            assertEquals(1, tasks.size)
            runCheck()
            assertNotNull(chip(), "shown without any further action")
            assertTrue(stripWords(strip).contains(latinIME.getString(R.string.agent_update_chip, 22L)))

            // word suggestions: a build found now waits for the next neutral strip
            newest = 23
            now += 20 * 60_000L
            val words = SuggestedWords(arrayListOf(SuggestedWordInfo("hallo", "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0)),
                null, null, false, false, false, SuggestedWords.INPUT_STYLE_PREDICTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
            latinIME.setSuggestions(words)
            handleMessages()
            kotlin.test.assertNull(onOpen.onStartInputView(latinIME, latinIME.currentInputEditorInfo, settingsValues))
            runCheck()
            assertEquals(23L, helium314.keyboard.agent.updates.UpdateSettings(latinIME).knownBuild)
            kotlin.test.assertNull(chip())
            assertTrue(stripWords(strip).contains("hallo"))
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            assertTrue(stripWords(strip).contains(latinIME.getString(R.string.agent_update_chip, 23L)))

            // locked by the time the check answers: no chip
            helium314.keyboard.agent.updates.UpdateSettings(latinIME).remember(null, 20)
            newest = 24
            now += 20 * 60_000L
            setText("")
            handleMessages()
            kotlin.test.assertNull(chip())
            assertEquals(1, tasks.size)
            locked = true
            runCheck()
            assertEquals(24L, helium314.keyboard.agent.updates.UpdateSettings(latinIME).knownBuild)
            kotlin.test.assertNull(chip())
        } finally {
            @Suppress("UNCHECKED_CAST") run {
                chips.locked = defaults[0] as (android.content.Context) -> Boolean
                chips.installed = defaults[1] as (android.content.Context) -> Long
                onOpen.clock = defaults[2] as () -> Long
                onOpen.online = defaults[3] as (android.content.Context) -> Boolean
                onOpen.dataSaver = defaults[4] as (android.content.Context) -> Boolean
                onOpen.client = defaults[5] as (android.content.Context) -> helium314.keyboard.agent.updates.GitHubUpdateClient
                onOpen.executor = defaults[6] as java.util.concurrent.Executor
            }
        }
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipForANewScreenshotAppearsAtOnceBetweenWordsAndAtTheNextBoundaryWhileTyping() {
        var shot: helium314.keyboard.agent.ScreenshotChip.Shot? = null
        val strip = screenshotStrip { shot }
        assertFalse(screenshotShown(strip))
        val looper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        var changes = 0
        val manager = helium314.keyboard.agent.ScreenshotChip.onChange
        helium314.keyboard.agent.ScreenshotChip.onChange = { changes++; manager?.invoke() }
        val debounce = helium314.keyboard.agent.ScreenshotChip.DEBOUNCE_MILLIS

        // the media store reports one screenshot several times: one refresh, without a new tap into the field
        shot = screenshot(id = 11)
        repeat(3) { helium314.keyboard.agent.ScreenshotChip.mediaChanged() }
        looper.idleFor(java.time.Duration.ofMillis(debounce / 2))
        assertEquals(0, changes)
        looper.idleFor(java.time.Duration.ofMillis(debounce))
        handleMessages()
        assertEquals(1, changes)
        assertTrue(screenshotShown(strip))

        // while a word is typed the next screenshot waits for the word boundary
        typeAndUpdate("Hal")
        shot = screenshot(id = 12)
        helium314.keyboard.agent.ScreenshotChip.mediaChanged()
        looper.idleFor(java.time.Duration.ofMillis(2 * debounce))
        handleMessages()
        assertEquals(2, changes)
        assertFalse(screenshotShown(strip))
        typeAndUpdate(' ')
        assertTrue(screenshotShown(strip))

        // when it gets too old, the normal strip comes back by itself
        // (the age is checked against the wall clock, which the paused looper does not move)
        shot = screenshot(id = 13, age = helium314.keyboard.agent.ScreenshotChip.RECENT_MILLIS - 1_500)
        helium314.keyboard.agent.ScreenshotChip.mediaChanged()
        looper.idleFor(java.time.Duration.ofMillis(2 * debounce))
        handleMessages()
        assertTrue(screenshotShown(strip))
        Thread.sleep(1_700)
        looper.idleFor(java.time.Duration.ofMillis(2_000))
        // gone through the normal update: resuming suggestions brings next-word predictions back
        assertTrue(messages.any { it.what == 4 }) // MSG_RESUME_SUGGESTIONS
        handleMessages()
        assertFalse(screenshotShown(strip))
        typeAndUpdate("ok ")
        assertFalse(screenshotShown(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipOnlyBetweenWordsAlsoWithoutComposition() {
        // a field without suggestions does not compose: the character before the cursor decides
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, false) }
        val strip = screenshotStrip()
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        setText("")
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        assertTrue(screenshotShown(strip)) // empty before the cursor
        typeAndUpdate("Hal")
        assertFalse(composer.isComposingWord)
        assertFalse(screenshotShown(strip)) // in a word, although nothing is composed
        typeAndUpdate(' ')
        assertTrue(screenshotShown(strip))
        typeAndUpdate("du")
        assertFalse(screenshotShown(strip))
        typeAndUpdate(',')
        assertTrue(screenshotShown(strip)) // after a word separator
        // the cursor put right after a word (no composition there either)
        setText("Hallo")
        assertFalse(composer.isComposingWord)
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        assertFalse(screenshotShown(strip))
        assertEquals("Hallo", text)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipKeepsTheAppsCompletionsAndInlineAutofill() {
        val strip = screenshotStrip()
        assertTrue(screenshotShown(strip))
        // completions of the app (fullscreen editor with auto complete)
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE
        setText("")
        latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale,
            InputAttributes(latinIME.currentInputEditorInfo, true, latinIME.packageName))
        assertTrue(latinIME.mSettings.current.mInputAttributes.mApplicationSpecifiedCompletionOn)
        latinIME.onDisplayCompletions(arrayOf(android.view.inputmethod.CompletionInfo(1, 0, "Hallo")))
        handleMessages()
        assertFalse(screenshotShown(strip))
        assertTrue(stripWords(strip).contains("Hallo"))
        latinIME.onDisplayCompletions(null) // none any more: the chip
        handleMessages()
        assertTrue(screenshotShown(strip))

        // inline autofill stays when a new screenshot is reported
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        setText("")
        assertTrue(screenshotShown(strip))
        val autofill = android.widget.TextView(latinIME).apply { text = "Autofill" }
        latinIME.showInlineAutofill(autofill)
        assertFalse(screenshotShown(strip))
        assertTrue(latinIME.isShowingInlineAutofill)
        var shot: helium314.keyboard.agent.ScreenshotChip.Shot? = screenshot(id = 21)
        helium314.keyboard.agent.ScreenshotChip.findOnly { _, _ -> shot }
        helium314.keyboard.agent.ScreenshotChip.mediaChanged()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
            .idleFor(java.time.Duration.ofMillis(2 * helium314.keyboard.agent.ScreenshotChip.DEBOUNCE_MILLIS))
        handleMessages()
        assertFalse(screenshotShown(strip))
        assertTrue(latinIME.isShowingInlineAutofill)
        assertNotNull(autofill.parent?.parent)
        latinIME.removeExternalSuggestions() // closed: now the chip
        handleMessages()
        assertFalse(latinIME.isShowingInlineAutofill)
        assertTrue(screenshotShown(strip))
        shot = null
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun screenshotChipHidesTheToolbarLikeTheClipboardChipAndIsMadeAnewForANewTheme() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_HIDE_TOOLBAR, true) }
        val strip = screenshotStrip()
        typeAndUpdate("Hal")
        strip.setToolbarVisibility(true) // opened while typing
        typeAndUpdate(' ')
        assertTrue(screenshotShown(strip)) // the toolbar went, as for the clipboard chip
        val chip = screenshotChipText(strip)!!.parent
        typeAndUpdate("du ")
        kotlin.test.assertSame(chip, screenshotChipText(strip)!!.parent) // the same chip while nothing changed
        // a new theme or design: new colours, a new chip
        latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale,
            InputAttributes(latinIME.currentInputEditorInfo, false, latinIME.packageName))
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        assertTrue(screenshotShown(strip))
        kotlin.test.assertNotSame(chip, screenshotChipText(strip)!!.parent)
    }

    // stage 27: drawn symbols through the real KeyboardActionListenerImpl, SymbolInk and SymbolDrawing

    private val arrowStrokes = arrayOf(floatArrayOf(0f, 150f, 300f, 150f), floatArrayOf(216f, 78f, 300f, 150f, 216f, 222f))
    private val wStroke = arrayOf(floatArrayOf(0f, 0f, 75f, 300f, 150f, 120f, 225f, 300f, 300f, 0f))

    private fun enableSymbolDrawing() {
        // stage 36 review M2: the preview is matched on a worker; here inline, its result still posted
        helium314.keyboard.agent.SymbolDrawing.previewExecutor = java.util.concurrent.Executor { it.run() }
        latinIME.prefs().edit { putBoolean(AgentPreferences.SYMBOL_DRAWING, true) }
        latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale,
            InputAttributes(latinIME.currentInputEditorInfo, false, latinIME.packageName))
        assertTrue(settingsValues.mSymbolDrawing)
    }

    /** Strokes as PointerTracker reports gestures (the first finger only), without waiting for the pause. */
    private fun drawStrokes(vararg strokes: FloatArray) {
        val listener = latinIME.mKeyboardActionListener
        for (stroke in strokes) {
            listener.onStartBatchInput()
            val pointers = helium314.keyboard.latin.common.InputPointers(64)
            for (i in 0 until stroke.size / 2) pointers.addPointer(stroke[2 * i].toInt(), stroke[2 * i + 1].toInt(), 0, 10 * i)
            pointers.addPointer(999, 999, 1, 0) // a second finger is ignored
            listener.onUpdateBatchInput(pointers)
            listener.onEndBatchInput(pointers)
        }
    }

    private fun drawSymbol(vararg strokes: FloatArray) {
        drawStrokes(*strokes)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(helium314.keyboard.agent.SymbolInk.MAX_PAUSE_MILLIS + 100))
        handleMessages()
    }

    private fun symbolChips(): android.view.ViewGroup? =
        helium314.keyboard.agent.SymbolDrawing.createChipsView(latinIME, android.widget.FrameLayout(latinIME)) as android.view.ViewGroup?

    @Test fun symbolDrawnArrowIsTypedAndEndsTheWordWithoutAGestureWord() {
        enableSymbolDrawing()
        chainInput("Preis")
        assertTrue(composer.isComposingWord)
        drawSymbol(*arrowStrokes)
        assertEquals("Preis→", text)
        assertFalse(composer.isComposingWord)
        assertFalse(composer.isBatchMode)
        assertFalse(helium314.keyboard.agent.SymbolInk.isWaiting)
        checkConnectionConsistency()
    }

    @Test fun symbolDrawAlternativeChipReplacesTheSymbolInOneStep() {
        enableSymbolDrawing()
        setText("a ")
        drawSymbol(*arrowStrokes)
        assertEquals("a →", text)
        val chips = symbolChips()!!
        val labels = chipLabels(chips)
        assertTrue(labels.size in 1..3, "$labels")
        assertFalse("→" in labels)
        tapStripChip(chips, labels.first())
        handleMessages()
        assertEquals("a " + labels.first(), text)
        checkConnectionConsistency()
        // the replaced symbol is offered back
        assertTrue("→" in chipLabels(symbolChips()!!))
    }

    @Test fun symbolDrawChipsEndWithTheNextInputAndRefuseAChangedCursor() {
        enableSymbolDrawing()
        drawSymbol(*arrowStrokes)
        val chips = symbolChips()!!
        val label = chipLabels(chips).first()
        chainInput("x")
        kotlin.test.assertNull(symbolChips())
        tapStripChip(chips, label) // an old chip: the cursor moved, nothing is replaced
        handleMessages()
        assertEquals("→x", text)
    }

    @Test fun symbolDrawNotRecognizedTypesNothingAndOffersOwnSymbols() {
        enableSymbolDrawing()
        setText("Hallo ")
        drawSymbol(*wStroke)
        assertEquals("Hallo ", text)
        assertEquals(listOf(latinIME.getString(R.string.agent_symbols_not_recognized)), chipLabels(symbolChips()!!))
        chainInput("a")
        kotlin.test.assertNull(symbolChips())
    }

    @Test fun symbolDrawNotRecognizedChipOpensTheOwnSymbolsPage() {
        enableSymbolDrawing()
        val shadowApp = org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
        while (shadowApp.nextStartedActivity != null) { /* drop older starts */ }
        drawSymbol(*wStroke)
        tapStripChip(symbolChips()!!, latinIME.getString(R.string.agent_symbols_not_recognized))
        val started = shadowApp.nextStartedActivity
        kotlin.test.assertNotNull(started)
        assertEquals(helium314.keyboard.agent.SymbolDrawing.DESTINATION,
            started.getStringExtra(AgentPreferences.OPEN_SETTINGS_DESTINATION))
        kotlin.test.assertNull(symbolChips())
    }

    @Test fun symbolDrawNotRecognizedChipOpensNothingWhileLocked() {
        enableSymbolDrawing()
        val keyguard = latinIME.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(true)
        try {
            latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale,
                InputAttributes(latinIME.currentInputEditorInfo, false, latinIME.packageName))
            assertTrue(settingsValues.mIsLocked)
            val shadowApp = org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
            while (shadowApp.nextStartedActivity != null) { /* drop older starts */ }
            setText("a ")
            drawSymbol(*arrowStrokes)
            assertEquals("a →", text) // drawing works like typing while locked
            drawSymbol(*wStroke)
            tapStripChip(symbolChips()!!, latinIME.getString(R.string.agent_symbols_not_recognized))
            kotlin.test.assertNull(shadowApp.nextStartedActivity)
            kotlin.test.assertNull(symbolChips())
        } finally {
            org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
            // Settings is a process-wide singleton: no locked values may reach the next test
            latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale,
                InputAttributes(latinIME.currentInputEditorInfo, false, latinIME.packageName))
            assertFalse(settingsValues.mIsLocked)
        }
    }

    @Test fun symbolDrawTapInThePauseThatIsNoDotMatchesTheDrawingOnce() {
        // review N2: the dot check (rule 4) and the written symbol share one match on the main thread
        enableSymbolDrawing()
        // stage 36: the count starts before drawing; the two strokes come quickly, so no preview is
        // matched yet (review M2), and the dot check and the written symbol share one match
        val before = helium314.keyboard.agent.SymbolDrawing.currentRecognizer()
        val start = before?.recognitions ?: 0
        // shifted: the same arrow as in other tests of this class would already be in the recognizer's memo
        drawStrokes(*arrowStrokes.map { s -> FloatArray(s.size) { s[it] + 3 + (it % 2) * 2 } }.toTypedArray())
        // a tap above the middle of the arrow's line, where ÷ has a dot, as PointerTracker reports it
        helium314.keyboard.agent.SymbolInk.onInkDown(0, 150, 40)
        assertTrue(helium314.keyboard.agent.SymbolInk.onInkUp(0, 150, 40)) // a letter: the arrow is written now
        assertEquals("→", text)
        val after = helium314.keyboard.agent.SymbolDrawing.currentRecognizer()!!
        // stage 100: the check "finished?" after the first stroke matches the dash alone (one match); the arrow itself is
        // still matched exactly once, shared by the check after the second stroke, the dot check and the written symbol
        assertEquals(2, after.recognitions - (if (after === before) start else 0))
    }

    @Test fun symbolDrawWaitingSymbolIsTypedBeforeTheNextKey() {
        enableSymbolDrawing()
        drawStrokes(floatArrayOf(0f, 100f, 300f, 100f))
        assertTrue(helium314.keyboard.agent.SymbolInk.isWaiting)
        assertEquals("", text)
        spaceTap()
        assertEquals("– ", text)
        assertFalse(helium314.keyboard.agent.SymbolInk.isWaiting)
    }

    @Test fun symbolDrawOwnSymbolIsRecognizedWithTheBuiltInOnes() {
        enableSymbolDrawing()
        val cloud = dev.agentkeyboard.core.InkCloud.of(listOf(dev.agentkeyboard.core.InkStroke(wStroke[0])))!!
        helium314.keyboard.agent.SymbolDrawing.saveOwnSymbols(latinIME,
            listOf(dev.agentkeyboard.core.OwnInkSymbols.Symbol("👋", listOf(cloud, cloud, cloud))))
        drawSymbol(*wStroke)
        assertEquals("👋", text)
        drawSymbol(*arrowStrokes)
        assertEquals("👋→", text)
        helium314.keyboard.agent.SymbolDrawing.saveOwnSymbols(latinIME, emptyList())
    }

    @Test fun symbolDrawWaitingDrawingIsDroppedByANewEditor() {
        enableSymbolDrawing()
        drawStrokes(*arrowStrokes)
        assertTrue(helium314.keyboard.agent.SymbolInk.isWaiting)
        setText("neu") // a new editor start drops the waiting drawing
        latinIME.onStartInputView(latinIME.currentInputEditorInfo, true)
        handleMessages()
        assertFalse(helium314.keyboard.agent.SymbolInk.isWaiting)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(helium314.keyboard.agent.SymbolInk.MAX_PAUSE_MILLIS + 100))
        handleMessages()
        assertEquals("neu", text)
    }

    @Test fun symbolDrawWaitingDrawingIsDroppedWhenTheKeyboardHides() {
        // review build 12: back key or screen off within the pause must not write into the field
        enableSymbolDrawing()
        setText("alt")
        drawStrokes(*arrowStrokes)
        assertTrue(helium314.keyboard.agent.SymbolInk.isWaiting)
        latinIME.onFinishInputView(false)
        assertFalse(helium314.keyboard.agent.SymbolInk.isWaiting)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(helium314.keyboard.agent.SymbolInk.MAX_PAUSE_MILLIS + 100))
        handleMessages()
        assertEquals("alt", text)
        // and the end of the input itself
        drawStrokes(*arrowStrokes)
        assertTrue(helium314.keyboard.agent.SymbolInk.isWaiting)
        latinIME.onFinishInput()
        assertFalse(helium314.keyboard.agent.SymbolInk.isWaiting)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(helium314.keyboard.agent.SymbolInk.MAX_PAUSE_MILLIS + 100))
        handleMessages()
        assertEquals("alt", text)
    }

    private fun afterThePause() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(helium314.keyboard.agent.SymbolInk.MAX_PAUSE_MILLIS + 100))
        handleMessages()
    }

    @Test fun symbolDrawPredictionPickedInThePauseComesAfterTheSymbol() {
        // stage 31 (review build 12): a new word from the strip in the pause landed before the symbol
        enableSymbolDrawing()
        setText("Hallo ")
        drawStrokes(*arrowStrokes)
        assertTrue(helium314.keyboard.agent.SymbolInk.isWaiting)
        pickSuggestion("ich")
        assertFalse(helium314.keyboard.agent.SymbolInk.isWaiting) // written right before the word
        assertTrue(text.startsWith("Hallo →"), text)
        assertTrue(text.indexOf("→") < text.indexOf("ich"), text)
        afterThePause()
        assertEquals(1, text.count { it == '→' }, text)
        assertTrue(text.indexOf("→") < text.indexOf("ich"), text)
        checkConnectionConsistency()
    }

    @Test fun symbolDrawCorrectionOfTheTypedWordPickedInThePauseKeepsTheSymbolAfterIt() {
        // the word typed before the drawing is corrected; the symbol stays where it was drawn, after it
        enableSymbolDrawing()
        chainInput("Preis")
        drawStrokes(*arrowStrokes)
        pickSuggestion("Preise")
        assertTrue(helium314.keyboard.agent.SymbolInk.isWaiting)
        afterThePause()
        assertFalse("Preis→" in text, text)
        assertEquals("Preise", text.substringBefore("→").trim(), text)
        assertTrue(text.trimEnd().endsWith("→"), text)
        assertEquals(1, text.count { it == '→' }, text)
        checkConnectionConsistency()
    }

    // stage 36: the preview chip while a drawing waits, and learning from a picked alternative

    private val symbolInk = helium314.keyboard.agent.SymbolInk
    private val symbolDrawing = helium314.keyboard.agent.SymbolDrawing
    private fun personalSymbols() = symbolDrawing.personalSymbols(latinIME)

    private fun reloadSettings() = latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale,
        InputAttributes(latinIME.currentInputEditorInfo, false, latinIME.packageName))

    /** Learning, and since follow-up review F7 also personalized suggestions (its off switch deletes the templates). */
    private fun learnSymbols(on: Boolean) {
        latinIME.prefs().edit {
            putBoolean(AgentPreferences.SYMBOL_LEARNING, on)
            putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, on)
        }
        reloadSettings()
    }

    /** Follow-up review F5: the inline preview executor of these tests never outlives a test. */
    @kotlin.test.AfterTest fun restoreSymbolPreviewWorker() {
        symbolDrawing.previewExecutor = symbolDrawing.workerExecutor
    }

    @Test fun symbolDrawPreviewChipForFewerStrokesWritesTheWholeDrawingAndLearnsNothing() {
        // follow-up review F1: the chip of stroke 1 tapped after stroke 2 wrote the old guess for both
        enableSymbolDrawing()
        learnSymbols(true)
        try {
            setText("")
            drawStrokes(arrowStrokes[0])
            afterPreview()
            val old = symbolChips()!!
            assertEquals(symbolDrawing.PREVIEW_MARK + "–", chipLabels(old).first())
            drawStrokes(arrowStrokes[1]) // the head, tapped before its own preview came
            tapStripChip(old, symbolDrawing.PREVIEW_MARK + "–")
            handleMessages()
            assertEquals("→", text) // the best match of both strokes, not the old guess
            assertTrue(personalSymbols().isEmpty()) // and no arrow kept as a dash
            // the same with a stroke drawn through PointerTracker's hooks
            setText("")
            drawStrokes(arrowStrokes[0])
            afterPreview()
            val again = symbolChips()!!
            symbolInk.onInkDown(0, 216, 78)
            symbolInk.onInkMove(0, 300, 150)
            assertFalse(symbolInk.onInkUp(0, 216, 222))
            tapStripChip(again, chipLabels(again).last()) // an alternative of the dash
            handleMessages()
            assertEquals("→", text)
            assertTrue(personalSymbols().isEmpty())
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    @Test fun symbolDrawLearnsNothingWithoutPersonalizedSuggestions() {
        // follow-up review F7: the switch that deletes the templates also stops new ones
        enableSymbolDrawing()
        learnSymbols(true)
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
        reloadSettings()
        try {
            setText("")
            drawSymbol(*arrowStrokes)
            tapStripChip(symbolChips()!!, chipLabels(symbolChips()!!).first())
            handleMessages()
            assertTrue(personalSymbols().isEmpty())
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    /** Waits until the preview worker did everything handed to it so far, then runs the main looper. */
    private fun afterWorker() {
        val done = java.util.concurrent.CountDownLatch(1)
        symbolDrawing.workerExecutor.execute { done.countDown() }
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS))
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        handleMessages()
    }

    @Test fun symbolDrawPreviewOnTheWorkerIsShownAndALateOneIsDropped() {
        // follow-up review F5: the real worker thread; a result that arrives after the drawing was
        // dropped or written shows nothing
        enableSymbolDrawing()
        symbolDrawing.previewExecutor = symbolDrawing.workerExecutor
        drawStrokes(*arrowStrokes)
        afterPreview() // the drawing went to the worker
        afterWorker()
        assertEquals(symbolDrawing.PREVIEW_MARK + "→", chipLabels(symbolChips()!!).first())
        symbolDrawing.reset()
        drawStrokes(*arrowStrokes)
        afterPreview()
        symbolDrawing.reset() // dropped while the worker matches it
        afterWorker()
        kotlin.test.assertNull(symbolChips())
        drawStrokes(*arrowStrokes)
        afterPreview()
        symbolInk.flush() // written while the worker matches it: its alternatives stay, no late preview
        afterWorker()
        assertEquals("→", text)
        val chips = chipLabels(symbolChips()!!)
        assertTrue(chips.isNotEmpty() && chips.none { it.startsWith(symbolDrawing.PREVIEW_MARK) }, "$chips")
    }

    /** The preview comes a moment after the last stroke (review M2). */
    private fun afterPreview() {
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
            .idleFor(java.time.Duration.ofMillis(helium314.keyboard.agent.SymbolInk.PREVIEW_DELAY_MILLIS + 10))
        handleMessages()
    }

    @Test fun symbolDrawPreviewChipShowsTheGuessAndWritesItAtOnce() {
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(arrowStrokes[0]) // the shaft so far
        kotlin.test.assertNull(symbolChips()) // not while the hand may still be drawing
        afterPreview()
        assertEquals(symbolDrawing.PREVIEW_MARK + "–", chipLabels(symbolChips()!!).first())
        drawStrokes(arrowStrokes[1])
        afterPreview()
        val labels = chipLabels(symbolChips()!!)
        assertEquals(symbolDrawing.PREVIEW_MARK + "→", labels.first())
        assertTrue(labels.size in 1..3, "$labels")
        assertEquals("a ", text) // nothing written while the drawing waits
        tapStripChip(symbolChips()!!, symbolDrawing.PREVIEW_MARK + "→")
        handleMessages()
        assertEquals("a →", text)
        assertFalse(symbolInk.isWaiting)
        afterThePause()
        assertEquals("a →", text) // written once
        assertFalse(chipLabels(symbolChips()!!).any { it.startsWith(symbolDrawing.PREVIEW_MARK) }) // now the alternatives
        checkConnectionConsistency()
    }

    // stage 43: possible dots; PointerTracker types a possible dot that is a letter (SymbolInkTest), here "x"

    private fun <T> withTapper(block: () -> T): T {
        val old = symbolInk.tapper
        symbolInk.tapper = helium314.keyboard.agent.SymbolInk.Tapper { _, _, _ ->
            val listener = latinIME.mKeyboardActionListener
            listener.onPressKey('x'.code, 0, 1, helium314.keyboard.event.HapticEvent.NO_HAPTICS)
            listener.onCodeInput('x'.code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
            listener.onReleaseKey('x'.code, false)
        }
        try { return block() } finally { symbolInk.tapper = old }
    }

    @Test fun symbolDrawPossibleDotThatIsALetterIsTypedAfterTheSymbol() = withTapper {
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(floatArrayOf(0f, 100f, 300f, 100f))
        symbolInk.onInkDown(0, 150, 40) // above the middle, where ÷ has a dot: it waits
        assertFalse(symbolInk.onInkUp(0, 150, 40))
        assertEquals("a ", text)
        afterPreview()
        // the preview shows what is written: the dash, the tap would be its letter
        assertEquals(symbolDrawing.PREVIEW_MARK + "–", chipLabels(symbolChips()!!).first())
        afterThePause()
        assertEquals("a –x", text)
        checkConnectionConsistency()
    }

    @Test fun symbolDrawPossibleDotAndThenAKeyFarAwayComeInOrder() = withTapper {
        // review N4: the next key writes the dash, then the possible dot's letter, then itself
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(floatArrayOf(0f, 100f, 300f, 100f))
        symbolInk.onInkDown(0, 150, 40); assertFalse(symbolInk.onInkUp(0, 150, 40))
        assertEquals("a ", text)
        val listener = latinIME.mKeyboardActionListener
        listener.onPressKey('b'.code, 0, 1, helium314.keyboard.event.HapticEvent.KEY_PRESS)
        listener.onCodeInput('b'.code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        listener.onReleaseKey('b'.code, false)
        handleMessages()
        assertEquals("a –xb", text)
        assertFalse(symbolInk.isWaiting)
        checkConnectionConsistency()
        afterThePause()
        assertEquals("a –xb", text) // written once
    }

    /** Stage 43 review M1: a first stroke as PointerTracker starts it right after typing a letter. */
    private fun drawAfterTyping(stroke: FloatArray) {
        val listener = latinIME.mKeyboardActionListener
        listener.onStartBatchInput()
        symbolInk.onStartAfterTyping(0, stroke[0].toInt(), stroke[1].toInt(), 100)
        val pointers = helium314.keyboard.latin.common.InputPointers(64)
        for (i in 0 until stroke.size / 2) pointers.addPointer(stroke[2 * i].toInt(), stroke[2 * i + 1].toInt(), 0, 10 * i)
        listener.onUpdateBatchInput(pointers)
        listener.onEndBatchInput(pointers)
    }

    @Test fun symbolDrawSlidTapRightAfterTypingIsItsLetter() = withTapper {
        enableSymbolDrawing()
        chainInput("Ha")
        drawAfterTyping(floatArrayOf(100f, 100f, 120f, 100f, 180f, 100f)) // 0.8 keys: a sliding tap
        afterPreview()
        kotlin.test.assertNull(symbolChips()) // no preview chip for it
        afterThePause()
        assertEquals("Hax", text)
        assertTrue(composer.isComposingWord) // typed like a letter, the word goes on
        kotlin.test.assertNull(symbolChips())
        checkConnectionConsistency()
    }

    @Test fun symbolDrawNotRecognizedRightAfterTypingIsItsLetter() = withTapper {
        enableSymbolDrawing()
        chainInput("Ha")
        drawAfterTyping(wStroke[0]) // not recognized: the letter instead of "Nicht erkannt"
        afterThePause()
        assertEquals("Hax", text)
        kotlin.test.assertNull(symbolChips())
        // an arrow right after typing is a symbol
        drawAfterTyping(arrowStrokes[0])
        drawStrokes(arrowStrokes[1])
        afterThePause()
        assertEquals("Hax→", text)
        checkConnectionConsistency()
    }

    @Test fun symbolDrawTwoTappedDotsMakeADivisionSign() = withTapper {
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(floatArrayOf(0f, 100f, 300f, 100f))
        symbolInk.onInkDown(0, 150, 40); assertFalse(symbolInk.onInkUp(0, 150, 40))
        assertTrue(symbolInk.isWaiting) // stage 100: a dash with one dot may still get its second one
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        handleMessages()
        assertTrue(symbolInk.isWaiting)
        symbolInk.onInkDown(0, 152, 160); assertFalse(symbolInk.onInkUp(0, 152, 160))
        // stage 100: ÷ cannot go on, so it is written right after the second dot (the check's answer is posted, no
        // time passes), not after the pause (before: the preview chip "✎ ÷" showed and the pause wrote it)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        handleMessages()
        assertEquals("a ÷", text)
        assertFalse(symbolInk.isWaiting)
        afterThePause()
        assertEquals("a ÷", text) // written once
    }

    // stage 100: "≤" drawn as "<" and a bar: nothing can follow it
    private val lessOrEqualStrokes = arrayOf(floatArrayOf(255f, 18f, 45f, 108f, 255f, 198f), floatArrayOf(45f, 276f, 255f, 276f))

    private fun idleMain() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

    @Test fun symbolDrawFinishedSymbolIsWrittenRightAfterItsLastStrokeAndOnlyOnce() {
        // stage 100: no pause for a symbol that cannot go on; its first stroke alone still waits
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(lessOrEqualStrokes[0])
        idleMain(); handleMessages()
        assertTrue(symbolInk.isWaiting)
        assertEquals("a ", text)
        drawStrokes(lessOrEqualStrokes[1])
        idleMain(); handleMessages() // no time passes: only the posted answer of the check
        assertEquals("a ≤", text)
        assertFalse(symbolInk.isWaiting)
        afterThePause()
        assertEquals("a ≤", text) // written once
        checkConnectionConsistency()
    }

    @Test fun symbolDrawArrowWaitsForAPossibleSecondHeadThenComesOnce() {
        // stage 100: "→" can become "↔", so it waits for the pause, and nothing is written before
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(*arrowStrokes)
        idleMain(); handleMessages()
        assertTrue(symbolInk.isWaiting)
        assertEquals("a ", text)
        afterThePause()
        assertEquals("a →", text)
    }

    @Test fun symbolDrawAStrokeJustTooLateLengthensThePauseAndChangesNothingWritten() {
        // stage 100: the head of an arrow that comes just after the dash was written: the dash stays, the gap counts
        enableSymbolDrawing()
        symbolInk.resetPace()
        try {
            setText("a ")
            val late = helium314.keyboard.agent.SymbolPerf.lateCounts().first
            drawStrokes(arrowStrokes[0])
            afterThePause()
            assertEquals("a –", text)
            assertEquals(0, symbolInk.pauseGaps)
            drawStrokes(arrowStrokes[1]) // 1.6 s after the dash: within two pauses, near it, and both make "→"
            idleMain() // the check runs on the worker (here inline) and answers on the main thread
            assertEquals(late + 1, helium314.keyboard.agent.SymbolPerf.lateCounts().first)
            assertEquals(1, symbolInk.pauseGaps)
            afterThePause()
            assertTrue(text.startsWith("a –") && "→" !in text, text)
        } finally {
            symbolInk.resetPace()
        }
    }

    @Test fun symbolDrawALetterTypedBetweenEndsTheWatchForALateStroke() {
        // stage 100, code review finding 1: dash written, a letter typed, then a stroke near the dash: no late stroke, the
        // pause keeps its gaps (the gap would hold typing time)
        enableSymbolDrawing()
        symbolInk.resetPace()
        try {
            setText("a ")
            val late = helium314.keyboard.agent.SymbolPerf.lateCounts().first
            drawStrokes(arrowStrokes[0])
            afterThePause()
            latinIME.mKeyboardActionListener.onCodeInput('x'.code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
            handleMessages()
            drawStrokes(arrowStrokes[1])
            idleMain()
            assertEquals(late, helium314.keyboard.agent.SymbolPerf.lateCounts().first)
            assertEquals(0, symbolInk.pauseGaps)
            symbolInk.cancel()
        } finally {
            symbolInk.resetPace()
        }
    }

    @Test fun symbolDrawAFinishedSymbolRightAfterTypingIsWrittenAtOnceNotTypedAsAKey() = withTapper {
        // stage 100, code review finding 7: a first stroke right after typing (stage 43) that is a finished symbol
        enableSymbolDrawing()
        setText("a ")
        val listener = latinIME.mKeyboardActionListener
        // "∞" in one stroke, 2.8 key widths wide: no sliding tap, and nothing can follow it
        val infinity = FloatArray(2 * 37) { k -> val t = 2 * Math.PI * (k / 2) / 36
            (if (k % 2 == 0) 150 + 138 * Math.sin(t) else 150 + 66 * Math.sin(2 * t)).toFloat() }
        listener.onStartBatchInput()
        symbolInk.onStartAfterTyping(0, 150, 150, 100)
        val pointers = helium314.keyboard.latin.common.InputPointers(64)
        for (i in 0 until infinity.size / 2) pointers.addPointer(infinity[2 * i].toInt(), infinity[2 * i + 1].toInt(), 0, 10 * i)
        listener.onEndBatchInput(pointers)
        idleMain(); handleMessages() // no time passes
        assertEquals("a ∞", text)
        assertFalse(symbolInk.isWaiting)
    }

    @Test fun symbolDrawAnAnswerForAnOlderDrawingWritesNothing() {
        // stage 100: the check of "≤" comes back only after a further stroke began: that stroke's drawing is not written
        enableSymbolDrawing()
        val tasks = ArrayList<Runnable>()
        symbolDrawing.previewExecutor = java.util.concurrent.Executor { tasks += it }
        setText("a ")
        drawStrokes(*lessOrEqualStrokes)
        symbolInk.onInkDown(0, 150, 150) // a further stroke begins near the drawing
        tasks.forEach { it.run() }
        idleMain(); handleMessages()
        assertTrue(symbolInk.isWaiting)
        assertEquals("a ", text)
        symbolInk.cancel()
        tasks.clear()
        // the same with the answer posted before the stroke began, but handled after it
        symbolDrawing.previewExecutor = java.util.concurrent.Executor { it.run() }
        drawStrokes(*lessOrEqualStrokes) // the answer is posted, not yet handled
        symbolInk.onInkDown(0, 150, 150)
        idleMain(); handleMessages()
        assertTrue(symbolInk.isWaiting)
        assertEquals("a ", text)
        symbolInk.cancel()
    }

    @Test fun symbolDrawPreviewChipWithAPossibleDotWritesTheSymbolThenTheLetter() = withTapper {
        enableSymbolDrawing()
        setText("a ")
        drawStrokes(floatArrayOf(0f, 100f, 300f, 100f))
        symbolInk.onInkDown(0, 20, 40); assertFalse(symbolInk.onInkUp(0, 20, 40))
        afterPreview()
        tapStripChip(symbolChips()!!, symbolDrawing.PREVIEW_MARK + "–")
        handleMessages()
        assertEquals("a –x", text)
        assertFalse(symbolInk.isWaiting)
        afterThePause()
        assertEquals("a –x", text) // written once
    }

    @Test fun symbolDrawPreviewChipDoesNothingWhileAStrokeIsDrawnAndGoesWithTheDrawing() {
        enableSymbolDrawing()
        drawStrokes(*arrowStrokes)
        afterPreview()
        val chips = symbolChips()!!
        symbolInk.onInkDown(0, 20, 20) // a further stroke is on the keys
        tapStripChip(chips, symbolDrawing.PREVIEW_MARK + "→")
        handleMessages()
        assertEquals("", text)
        assertTrue(symbolInk.isWaiting)
        symbolInk.cancel() // a cancelled touch drops the drawing (a second finger writes it since review M1)
        assertFalse(symbolInk.isWaiting)
        kotlin.test.assertNull(symbolChips())
        afterThePause()
        assertEquals("", text)
    }

    /** An arrow that is no built-in template itself (a learned copy of it must not tie with one). */
    private val ownArrow = arrayOf(floatArrayOf(0f, 150f, 300f, 150f), floatArrayOf(230f, 95f, 300f, 150f, 225f, 210f))

    @Test fun symbolDrawPreviewAlternativeIsWrittenAndLearnedOnlyWithTheSwitch() {
        enableSymbolDrawing()
        try {
            drawStrokes(*ownArrow)
            afterPreview()
            val labels = chipLabels(symbolChips()!!)
            assertTrue(labels.size >= 2, "$labels")
            val alternative = labels[1]
            tapStripChip(symbolChips()!!, alternative)
            handleMessages()
            assertEquals(alternative, text)
            assertTrue(personalSymbols().isEmpty()) // learning is off by default (opt-in)
            learnSymbols(true)
            setText("")
            drawStrokes(*ownArrow)
            afterPreview()
            tapStripChip(symbolChips()!!, alternative)
            handleMessages()
            assertEquals(alternative, text)
            assertEquals(listOf(alternative), personalSymbols().map { it.text })
            assertEquals(1, personalSymbols().single().samples.size)
            // the same drawing is now that symbol
            setText("")
            drawSymbol(*ownArrow)
            assertEquals(alternative, text)
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    @Test fun symbolDrawAlternativeAfterWritingIsLearnedAndMovesWithASecondPick() {
        enableSymbolDrawing()
        learnSymbols(true)
        try {
            setText("")
            drawSymbol(*arrowStrokes)
            assertEquals("→", text)
            val labels = chipLabels(symbolChips()!!)
            assertTrue(labels.size >= 2, "$labels")
            tapStripChip(symbolChips()!!, labels[0])
            handleMessages()
            assertEquals(labels[0], text)
            assertEquals(listOf(labels[0]), personalSymbols().map { it.text })
            // a second pick moves the drawing, it is not kept twice
            tapStripChip(symbolChips()!!, labels[1])
            handleMessages()
            assertEquals(labels[1], text)
            assertEquals(listOf(labels[1]), personalSymbols().map { it.text })
            assertEquals(1, personalSymbols().single().samples.size)
            // back to what was recognized: nothing is kept
            tapStripChip(symbolChips()!!, "→")
            handleMessages()
            assertEquals("→", text)
            assertTrue(personalSymbols().isEmpty())
            checkConnectionConsistency()
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    @Test fun symbolDrawLearnsNothingInIncognitoWhilePausedOrLocked() {
        enableSymbolDrawing()
        learnSymbols(true)
        val keyguard = latinIME.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        try {
            for (case in listOf("incognito", "paused", "locked")) {
                when (case) {
                    "incognito" -> latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
                    "paused" -> latinIME.prefs().edit { putBoolean(AgentPreferences.LEARNING_PAUSED, true) }
                    else -> org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(true)
                }
                reloadSettings()
                setText("")
                drawSymbol(*arrowStrokes)
                tapStripChip(symbolChips()!!, chipLabels(symbolChips()!!)[0])
                handleMessages()
                assertTrue(personalSymbols().isEmpty(), case)
                latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false); putBoolean(AgentPreferences.LEARNING_PAUSED, false) }
                org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
            }
        } finally {
            org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
            reloadSettings() // Settings is a process-wide singleton
            assertFalse(settingsValues.mIsLocked)
        }
    }

    @Test fun symbolDrawPreviewChipKeepsTheDrawingWhileInputIsBlocked() {
        // review N3: a tap while input is blocked must not drop the drawing silently
        enableSymbolDrawing()
        drawStrokes(*arrowStrokes)
        afterPreview()
        val chips = symbolChips()!!
        latinIME.agentEditorController.onUnclearEdit()
        try {
            assertTrue(latinIME.agentEditorController.isBlockingInput)
            tapStripChip(chips, symbolDrawing.PREVIEW_MARK + "→")
            handleMessages()
            assertTrue(symbolInk.isWaiting) // still there
            assertEquals("", text)
        } finally {
            latinIME.agentEditorController.startEditor(latinIME.currentInputEditorInfo)
        }
        assertFalse(latinIME.agentEditorController.isBlockingInput)
        tapStripChip(symbolChips()!!, symbolDrawing.PREVIEW_MARK + "→")
        handleMessages()
        assertEquals("→", text)
    }

    @Test fun symbolDrawLearnsNoDrawingWithADotForASymbolWithoutDots() {
        // review M3: a stray dot with a dash must not become a personal "–" with a dot (P113)
        enableSymbolDrawing()
        learnSymbols(true)
        try {
            setText("")
            drawSymbol(floatArrayOf(0f, 100f, 300f, 100f), floatArrayOf(150f, 10f)) // a dash and a dot above
            val written = text
            val labels = chipLabels(symbolChips()!!)
            val withoutDots = labels.first { it != "÷" }
            tapStripChip(symbolChips()!!, withoutDots)
            handleMessages()
            assertEquals(withoutDots, text, "written $written, chips $labels")
            assertTrue(personalSymbols().isEmpty())
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    @Test fun symbolDrawUndoingALearnedDrawingRestoresTheOneItPushedOut() {
        // review N4: picking the recognized symbol again restores the templates exactly as before
        enableSymbolDrawing()
        learnSymbols(true)
        try {
            setText("")
            drawSymbol(*ownArrow)
            val target = chipLabels(symbolChips()!!).first()
            val w = dev.agentkeyboard.core.InkCloud.of(listOf(dev.agentkeyboard.core.InkStroke(wStroke[0])))!!
            var full = emptyList<dev.agentkeyboard.core.OwnInkSymbols.Symbol>()
            repeat(dev.agentkeyboard.core.PersonalInkSymbols.PER_SYMBOL) { full = dev.agentkeyboard.core.PersonalInkSymbols.add(full, target, w) }
            symbolDrawing.savePersonalSymbols(latinIME, full)
            setText("")
            drawSymbol(*ownArrow)
            assertEquals("→", text)
            assertTrue(target in chipLabels(symbolChips()!!))
            tapStripChip(symbolChips()!!, target)
            handleMessages()
            val learned = personalSymbols().single()
            assertEquals(dev.agentkeyboard.core.PersonalInkSymbols.PER_SYMBOL, learned.samples.size) // the oldest W went
            tapStripChip(symbolChips()!!, "→")
            handleMessages()
            val restored = personalSymbols().single()
            assertEquals(dev.agentkeyboard.core.PersonalInkSymbols.PER_SYMBOL, restored.samples.size)
            assertTrue(restored.samples.all { dev.agentkeyboard.core.InkRecognizer.greedyCloudMatch(it, w) < 0.05f }) // all three W again
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    @Test fun symbolDrawPersonalTemplateIsRecognizedByTheKeyboard() {
        enableSymbolDrawing()
        try {
            drawSymbol(*wStroke)
            assertEquals("", text) // a "W" is no built-in symbol
            val cloud = dev.agentkeyboard.core.InkCloud.of(listOf(dev.agentkeyboard.core.InkStroke(wStroke[0])))!!
            symbolDrawing.savePersonalSymbols(latinIME, dev.agentkeyboard.core.PersonalInkSymbols.add(emptyList(), "★", cloud))
            drawSymbol(*wStroke)
            assertEquals("★", text)
        } finally {
            symbolDrawing.savePersonalSymbols(latinIME, emptyList())
        }
    }

    // stage 30: why the language changed, for the diagnose page (SubtypeSwitchLog through LatinIME's hooks)

    private val switchLog = helium314.keyboard.agent.SubtypeSwitchLog

    private fun lastSwitch() = switchLog.entries().first().let { it.reason to it.languageTag }

    @Test fun subtypeSwitchLogTellsTheKeyboardAndTheSystemApart() {
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val english = SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first()
        for (subtype in listOf(german, english)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        try {
            latinIME.switchToSubtype(german)
            switchLog.clear()
            latinIME.switchToSubtype(english) // language key, language list, space bar slide
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.KEYBOARD to "en-US", lastSwitch())
            latinIME.switchToSubtype(english) // no change, no entry
            assertEquals(1, switchLog.entries().size)
            latinIME.onCurrentInputMethodSubtypeChanged(german) // called by Android itself
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.SYSTEM to "de", lastSwitch())
            latinIME.switchToNextSubtype()
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.KEYBOARD, lastSwitch().first)
            assertEquals(3, switchLog.entries().size)
            // only the reason, the language and the time: nothing about the app or the field
            assertTrue(switchLog.entries().all { it.languageTag in setOf("de", "en-US") })
        } finally {
            SubtypeSettings.removeEnabledSubtype(latinIME, german)
            switchLog.clear()
        }
    }

    @Test fun subtypeSwitchLogTellsACommandAndAChoiceKeptOnRestart() {
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        for (subtype in listOf(german, spanish)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        fun field() = EditorInfo().apply {
            inputType = currentInputType; packageName = "com.example"; fieldId = 7
            hintLocales = android.os.LocaleList(Locale.GERMANY)
        }
        ShadowInputMethodService.currentPackageName = "com.example"
        ShadowInputMethodService.currentFieldId = 7
        try {
            latinIME.switchToSubtype(german)
            switchLog.clear()
            latinIME.switchToSubtypeByCommand(spanish)
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.COMMAND to "es", lastSwitch())
            // the app restarts the field twice; its German hint does not switch back (P66), one entry
            repeat(2) {
                latinIME.mHandler.onStartInput(field(), true)
                handleMessages()
            }
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.KEPT_BY_CHOICE to "es", lastSwitch())
            assertEquals(listOf(helium314.keyboard.agent.SubtypeSwitchLog.Reason.KEPT_BY_CHOICE, helium314.keyboard.agent.SubtypeSwitchLog.Reason.COMMAND),
                switchLog.entries().map { it.reason })
        } finally {
            helium314.keyboard.agent.commands.SubtypeChoice.clear()
            for (subtype in listOf(spanish, german)) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            switchLog.clear()
        }
    }

    @Test fun subtypeSwitchLogNotesAKeptChoiceOnlyWhenTheFieldWouldHaveSwitched() {
        // review N3: "kept" only when the app's hint (or the language per app) would really have switched
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        for (subtype in listOf(german, spanish)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        fun field(pkg: String, id: Int, hint: Locale?) = EditorInfo().apply {
            inputType = currentInputType; packageName = pkg; fieldId = id
            if (hint != null) hintLocales = android.os.LocaleList(hint)
        }
        ShadowInputMethodService.currentPackageName = "com.example"
        ShadowInputMethodService.currentFieldId = 7
        try {
            latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
            latinIME.switchToSubtype(german)
            switchLog.clear()
            latinIME.switchToSubtypeByCommand(spanish)
            // restarts without a hint, and with a Spanish one: nothing would switch, nothing was kept
            latinIME.mHandler.onStartInput(field("com.example", 7, null), true)
            handleMessages()
            latinIME.mHandler.onStartInput(field("com.example", 7, "es".constructLocale()), true)
            handleMessages()
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            assertEquals(listOf(helium314.keyboard.agent.SubtypeSwitchLog.Reason.COMMAND), switchLog.entries().map { it.reason })
            // a German hint would have switched back: now the choice was really kept
            latinIME.mHandler.onStartInput(field("com.example", 7, Locale.GERMANY), true)
            handleMessages()
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.KEPT_BY_CHOICE to "es", lastSwitch())
            // asking changed nothing: after the language key, a field without hints keeps that language
            latinIME.switchToSubtype(german)
            latinIME.mHandler.onStartInput(field("com.other", 8, null), false)
            handleMessages()
            assertEquals(german, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
        } finally {
            helium314.keyboard.agent.commands.SubtypeChoice.clear()
            latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
            for (subtype in listOf(spanish, german)) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            switchLog.clear()
        }
    }

    @Test fun subtypeSwitchLogTellsTheAppHintItsEndAndTheLanguagePerApp() {
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val english = SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        for (subtype in listOf(german, english, spanish)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        fun field(pkg: String, id: Int, hint: Locale?) = EditorInfo().apply {
            inputType = currentInputType; packageName = pkg; fieldId = id
            if (hint != null) hintLocales = android.os.LocaleList(hint)
        }
        try {
            latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
            latinIME.switchToSubtype(english)
            switchLog.clear()
            latinIME.mHandler.onStartInput(field("com.example", 1, Locale.GERMANY), false)
            handleMessages()
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.APP_HINT to "de", lastSwitch())
            latinIME.mHandler.onStartInput(field("com.example", 2, null), false)
            handleMessages()
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.HINT_ENDED to "en-US", lastSwitch())
            // language per app: Spanish was last used in com.spanish, English elsewhere
            latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, true) }
            ShadowInputMethodService.currentPackageName = "com.spanish"
            latinIME.switchToSubtype(spanish)
            ShadowInputMethodService.currentPackageName = "com.other"
            latinIME.switchToSubtype(english)
            latinIME.mHandler.onStartInput(field("com.spanish", 3, null), false)
            handleMessages()
            assertEquals(spanish, RichInputMethodManager.getInstance().currentSubtype.rawSubtype)
            assertEquals(helium314.keyboard.agent.SubtypeSwitchLog.Reason.PER_APP to "es", lastSwitch())
        } finally {
            latinIME.prefs().edit { putBoolean(Settings.PREF_SAVE_SUBTYPE_PER_APP, false) }
            for (subtype in listOf(spanish, german)) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            switchLog.clear()
        }
    }

    // stage 61: a single-line field that forbids suggestions and sets no CAP flag, in an app on the list of forced apps
    private fun typeTypoInField(packageName: String): String {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        startField(packageName, EditorInfo.IME_ACTION_SEND)
        chainInput("hullo")
        val typed = SuggestedWordInfo("hullo", "", 0, 0, null, 0, 0)
        latinIME.mInputLogic.setSuggestedWords(SuggestedWords(arrayListOf(typed, SuggestedWordInfo("hello", "", 0, 0, null, 0, 0)),
            null, typed, false, true, false, 0, 0))
        input(' ')
        return text
    }

    private val sentenceCaps = android.text.TextUtils.CAP_MODE_SENTENCES

    @Test fun `a forced app gets a capital at the start and its typo corrected in a field that forbids suggestions`() {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        startField("com.instagram.android", EditorInfo.IME_ACTION_SEND)
        assertTrue(settingsValues.mCorrectionForced)
        assertTrue(settingsValues.needsToLookupSuggestions())
        // the first letter is capitalised, and again after a sentence; not in the middle of one
        assertTrue(inputLogic.getCurrentAutoCapsState(settingsValues) and sentenceCaps != 0)
        startField("com.instagram.android", EditorInfo.IME_ACTION_SEND, content = "Hallo. ")
        assertTrue(inputLogic.getCurrentAutoCapsState(settingsValues) and sentenceCaps != 0)
        startField("com.instagram.android", EditorInfo.IME_ACTION_SEND, content = "hallo ")
        assertEquals(0, inputLogic.getCurrentAutoCapsState(settingsValues) and sentenceCaps)
        // the typo is corrected at the space
        assertEquals("hello ", typeTypoInField("com.instagram.android"))
        // the same field in another app: no capital, no correction (the app's wish, as before)
        reset()
        assertEquals("hullo ", typeTypoInField("com.example.chat"))
        assertFalse(settingsValues.mCorrectionForced)
        assertEquals(0, inputLogic.getCurrentAutoCapsState(settingsValues) and sentenceCaps)
    }

    @Test fun `forcing never reaches a password field of a forced app`() {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        startField("com.instagram.android", EditorInfo.IME_ACTION_SEND)
        assertFalse(settingsValues.mCorrectionForced)
        assertFalse(settingsValues.mSuggestionsEnabled)
        assertFalse(settingsValues.mAutoCorrectEnabled)
        assertEquals(0, inputLogic.getCurrentAutoCapsState(settingsValues) and sentenceCaps)
    }

    // stage 61, second round (M2): editors that refuse the composing text the keyboard sets in a field with NO_SUGGESTIONS
    private fun typeRaw(typed: String) {
        for (c in typed) { latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(c.code)); handleMessages() }
    }

    private fun typeInForcedField(mode: ShadowInputMethodService.Companion.EditorMode, packageName: String = "com.instagram.android"): String {
        ShadowInputMethodService.editorMode = mode
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        startField(packageName, EditorInfo.IME_ACTION_SEND)
        typeRaw("hal"); typeRaw(" "); typeRaw("welt")
        println("M2 $mode in $packageName: field=\"$text\" connectionBefore=\"$connectionTextBeforeComposingText\" composing=\"$connectionComposingText\"")
        return text
    }

    @Test fun `M2 a normal editor in a forced field`() {
        assertEquals("hal welt", typeInForcedField(ShadowInputMethodService.Companion.EditorMode.NORMAL))
        assertTrue(settingsValues.mCorrectionForced)
    }

    @Test fun `M2 an editor that changes the composing text keeps every letter`() {
        val typed = typeInForcedField(ShadowInputMethodService.Companion.EditorMode.UPPERCASE)
        assertEquals("HAL WELT", typed)
    }

    @Test fun `M2 an editor that ignores composing text loses no more than before`() {
        // before the fix: "al " (the first letter and the last word were lost); the editor takes only committed text
        val typed = typeInForcedField(ShadowInputMethodService.Companion.EditorMode.IGNORE_COMPOSING)
        assertEquals("al ", typed)
    }

    @Test fun `M2 the same editors with always show suggestions in an app that is not forced`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, true) }
        assertEquals("hal welt", typeInForcedField(ShadowInputMethodService.Companion.EditorMode.NORMAL, "com.example.chat"))
        assertFalse(settingsValues.mCorrectionForced)
        assertTrue(settingsValues.mSuggestionsEnabled)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, true) }
        assertEquals("HAL WELT", typeInForcedField(ShadowInputMethodService.Companion.EditorMode.UPPERCASE, "com.example.chat"))
    }

    // stage 55: the card "Letztes Feld" gets the values the engine used when the keyboard started in the field
    @Test fun lastFieldHoldsWhatTheEngineUsedInTheField() {
        val lastField = helium314.keyboard.agent.LastField
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, false) }
        val german = SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first()
        val spanish = SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first()
        for (subtype in listOf(german, spanish)) SubtypeSettings.addEnabledSubtype(latinIME.prefs(), subtype)
        try {
            latinIME.switchToSubtype(german)
            ShadowInputMethodService.currentPackageName = "com.example.chat"
            currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setText("")
            val forbidden = lastField.current(latinIME) as dev.agentkeyboard.core.FieldReport.Snapshot.Field
            assertEquals("com.example.chat", forbidden.packageName)
            assertEquals(settingsValues.mInputAttributes.mInputType, forbidden.inputType)
            assertFalse(forbidden.appSuggestions)
            assertEquals(settingsValues.mSuggestionsEnabled, forbidden.suggestionsShown)
            assertEquals(settingsValues.needsToLookupSuggestions(), forbidden.lookups)
            assertEquals(settingsValues.mAutoCorrectEnabled, forbidden.autoCorrectEnabled)
            assertEquals(dev.agentkeyboard.core.FieldReport.Finding.APP_NO_SUGGESTIONS,
                dev.agentkeyboard.core.FieldReport.verdict(forbidden).finding)
            // a message field, then a language switch in it: the card takes the settings the engine reloaded
            currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setText("")
            val message = lastField.current(latinIME) as dev.agentkeyboard.core.FieldReport.Snapshot.Field
            assertEquals("de", message.languageTag)
            assertTrue(message.suggestionsShown && message.autoCorrectEnabled && message.autoCap)
            latinIME.switchToSubtype(spanish)
            handleMessages()
            val switched = lastField.current(latinIME) as dev.agentkeyboard.core.FieldReport.Snapshot.Field
            assertEquals(settingsValues.mLocale.toLanguageTag(), switched.languageTag)
            assertEquals("es", switched.languageTag)
            assertEquals(message.atMillis, switched.atMillis)
            // a password field leaves nothing but its kind
            currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText("")
            assertEquals(dev.agentkeyboard.core.FieldReport.Snapshot.Password, lastField.current(latinIME))
        } finally {
            ShadowInputMethodService.currentPackageName = null
            latinIME.switchToSubtype(german)
            for (subtype in listOf(spanish, german)) SubtypeSettings.removeEnabledSubtype(latinIME, subtype)
            lastField.clear()
            switchLog.clear()
        }
    }

    private lateinit var screenshotImage: java.io.File

    /**
     * Types and then delivers what the delayed strip update would (skipped by [handleMessages], and
     * the suggestion thread does not run here): the typed word while composing, else the neutral strip.
     */
    private fun typeAndUpdate(typed: String) {
        chainInput(typed)
        if (composer.isComposingWord) latinIME.setSuggestions(SuggestedWords(arrayListOf(SuggestedWordInfo(composer.typedWord, "",
            SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_TYPED, null, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)),
            null, null, true, false, false, SuggestedWords.INPUT_STYLE_TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER))
        else latinIME.setNeutralSuggestionStrip()
        handleMessages()
    }

    private fun typeAndUpdate(typed: Char) = typeAndUpdate(typed.toString())

    private fun screenshot(id: Long = 5, age: Long = 1_000) = helium314.keyboard.agent.ScreenshotChip.Shot(
        id, android.net.Uri.fromFile(screenshotImage), "image/png", System.currentTimeMillis() - age)

    /** A strip like the keyboard's, an image field, the screenshot switch with permission and [shot] as the newest one. */
    private fun screenshotStrip(shot: (() -> helium314.keyboard.agent.ScreenshotChip.Shot?)? = null): helium314.keyboard.latin.suggestions.SuggestionStripView {
        screenshotImage = java.io.File(latinIME.cacheDir, "Screenshot_test.png")
        val bitmap = android.graphics.Bitmap.createBitmap(60, 120, android.graphics.Bitmap.Config.ARGB_8888)
            .apply { eraseColor(android.graphics.Color.BLUE) }
        screenshotImage.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        ShadowInputMethodService.acceptedMimeTypes = arrayOf("image/*")
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        ShadowInputMethodService.currentImeOptions = EditorInfo.IME_ACTION_NONE // enter types a new line
        latinIME.prefs().edit { putBoolean(AgentPreferences.SCREENSHOT_CHIP, true) }
        org.robolectric.Shadows.shadowOf(latinIME.application).grantPermissions(helium314.keyboard.agent.ScreenshotChip.permission())
        val fixed = screenshot()
        helium314.keyboard.agent.ScreenshotChip.findOnly { _, _ -> if (shot == null) fixed else shot() }
        helium314.keyboard.keyboard.internal.KeyboardIconsSet.instance.loadIcons(latinIME)
        val themed = android.view.ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        val root = android.widget.FrameLayout(themed)
        val container = android.view.LayoutInflater.from(themed).inflate(R.layout.strip_container, root, false) as android.view.ViewGroup
        root.addView(container)
        root.addView(MainKeyboardView(themed, null).apply { id = R.id.keyboard_view })
        latinIME.updateSuggestionStripView(root)
        setText("")
        return container.findViewById(R.id.suggestion_strip_view)
    }

    private fun screenshotChipText(strip: android.view.View): android.widget.TextView? =
        strip.findViewById<android.widget.TextView>(R.id.clipboard_suggestion_text)
            ?.takeIf { it.text.toString() == latinIME.getString(R.string.agent_screenshot_chip) }

    /** The chip is in the strip and nothing between them is hidden. */
    private fun screenshotShown(strip: android.view.View): Boolean {
        var view: android.view.View = screenshotChipText(strip) ?: return false
        while (view !== strip) {
            if (view.visibility != android.view.View.VISIBLE) return false
            view = view.parent as? android.view.View ?: return false
        }
        return true
    }

    private fun stripWords(strip: android.view.View): List<String> {
        val words = mutableListOf<String>()
        fun collect(view: android.view.View) {
            if (view is android.widget.TextView) words += view.text.toString()
            if (view is android.view.ViewGroup) (0 until view.childCount).forEach { collect(view.getChildAt(it)) }
        }
        collect(strip.findViewById(R.id.suggestions_strip))
        return words
    }

    private fun closeScreenshotChip(strip: android.view.View) {
        val chip = screenshotChipText(strip)!!.parent as android.view.View
        assertTrue(chip.findViewById<android.view.View>(R.id.clipboard_suggestion_close).performClick())
        handleMessages()
    }

    // ---- stage 82: actions for selected text in the strip ------------------------------------------------------

    /** A strip like the keyboard's in a text field holding [content]. */
    private fun selectionStrip(content: String = "hello world"): helium314.keyboard.latin.suggestions.SuggestionStripView {
        helium314.keyboard.keyboard.internal.KeyboardIconsSet.instance.loadIcons(latinIME)
        val themed = android.view.ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        val root = android.widget.FrameLayout(themed)
        val container = android.view.LayoutInflater.from(themed).inflate(R.layout.strip_container, root, false) as android.view.ViewGroup
        root.addView(container)
        root.addView(MainKeyboardView(themed, null).apply { id = R.id.keyboard_view })
        latinIME.updateSuggestionStripView(root)
        helium314.keyboard.agent.SelectionChips.clipHasText = { false }
        latinIME.agentEditorController.startEditor(EditorInfo().apply { inputType = currentInputType }) // the real entry point also starts the session
        setText(content)
        return container.findViewById(R.id.suggestion_strip_view)
    }

    /** The chips of the selection row by their descriptions (the labels are the first words of them). */
    private fun selectionChips(strip: android.view.View): List<android.view.View> {
        val scroll = strip.findViewById<android.view.ViewGroup>(R.id.agent_selection_chips) ?: return emptyList()
        val row = scroll.getChildAt(0) as android.view.ViewGroup // the scroll view holds the row of chips
        return (0 until row.childCount).map { row.getChildAt(it) }
    }
    private fun selectionLabels(strip: android.view.View) = selectionChips(strip).map { (it as android.widget.TextView).text.toString() }
    private fun selectionChip(strip: android.view.View, label: String) =
        selectionChips(strip).first { (it as android.widget.TextView).text.toString() == label }

    /** What Android does after "select all": the editor has selected, then reports it (the shadow editor does not call back). */
    private fun reportSelection(oldStart: Int, oldEnd: Int) {
        latinIME.onUpdateSelection(oldStart, oldEnd, selectionStart, selectionEnd, composingStart, composingEnd)
        handleMessages()
    }

    /** The suggestion update that follows a cursor move; handleMessages drops it (it has a delay), so the test sends its result. */
    private fun suggestionsCameBack() {
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
    }

    private fun selectAllBySpaceHold() {
        val oldStart = selectionStart
        val oldEnd = selectionEnd
        setSpaceGesture(SpaceGesture.HOLD, SpaceAction.SELECT_ALL)
        assertTrue(latinIME.mKeyboardActionListener.onCustomRequest(helium314.keyboard.keyboard.KeyboardActionListener.CustomAction.SPACE_HOLD))
        handleMessages()
        reportSelection(oldStart, oldEnd)
    }

    private val clipboard get() = latinIME.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun selectAllOnTheSpaceBarShowsCopyCutAndDeleteInTheStrip() {
        val strip = selectionStrip()
        assertEquals(emptyList(), selectionLabels(strip))
        selectAllBySpaceHold()
        assertEquals("hello world", selectedText)
        // the keyboard asks the editor for select all and nothing else (no start-selecting-text)
        assertEquals(listOf(android.R.id.selectAll), ShadowInputMethodService.contextMenuActions)
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip)) // no text on the clipboard: no Paste
        assertEquals(listOf("Copy the selected text", "Cut the selected text", "Delete the selected text"),
            selectionChips(strip).map { it.contentDescription.toString() })
        assertTrue(selectionChips(strip).all { it.isClickable })
        // nothing happened to the text or the clipboard by itself
        assertEquals("hello world", text)
        assertEquals(null, clipboard.primaryClip)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun pasteChipComesOnlyWithAClipboardText() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        assertFalse("Paste" in selectionLabels(strip))
        helium314.keyboard.agent.SelectionChips.clipHasText = helium314.keyboard.agent.SelectionChips::systemClipHasText // the real check
        clipboard.setPrimaryClip(android.content.ClipData(android.content.ClipDescription("image", arrayOf("image/png")),
            android.content.ClipData.Item(android.net.Uri.parse("content://example/1"))))
        latinIME.setNeutralSuggestionStrip()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", "from clipboard"))
        latinIME.setNeutralSuggestionStrip()
        assertEquals(listOf("Copy", "Cut", "Paste", "Delete"), selectionLabels(strip))
        assertEquals("Paste the clipboard text in place of the selection", selectionChip(strip, "Paste").contentDescription.toString())
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun copyChipCopiesOnItsTapKeepsTheSelectionAndOffersPaste() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        helium314.keyboard.agent.SelectionChips.clipHasText = { clipboard.primaryClip != null }
        assertEquals(null, clipboard.primaryClip)
        assertTrue(selectionChip(strip, "Copy").performClick())
        handleMessages()
        assertEquals("hello world", clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertEquals("hello world", text) // copy changes no text
        assertEquals(0, selectionStart)
        assertEquals(11, selectionEnd)
        // the selection stays, so do the chips; the clipboard has text now
        assertEquals(listOf("Copy", "Cut", "Paste", "Delete"), selectionLabels(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun cutChipRemovesTheTextOnlyOnItsTapAndTheChipsGo() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        assertEquals("hello world", text)
        assertTrue(selectionChip(strip, "Cut").performClick())
        handleMessages()
        assertEquals("", text)
        assertEquals("hello world", clipboard.primaryClip!!.getItemAt(0).text.toString())
        assertEquals(emptyList(), selectionLabels(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun pasteChipReplacesTheSelectionAndDeleteChipDeletesIt() {
        val strip = selectionStrip()
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", "new"))
        helium314.keyboard.agent.SelectionChips.clipHasText = { true }
        selectAllBySpaceHold()
        assertTrue(selectionChip(strip, "Paste").performClick())
        handleMessages()
        assertEquals("new", text)
        assertEquals(emptyList(), selectionLabels(strip))

        setText("one two")
        selectAllBySpaceHold()
        assertTrue(selectionChip(strip, "Delete").performClick())
        handleMessages()
        assertEquals("", text)
        assertEquals(emptyList(), selectionLabels(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun typingCollapsingAndANewFieldTakeTheChipsAway() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        assertTrue(selectionChips(strip).isNotEmpty())
        input('x') // replaces the selection
        assertEquals("x", text)
        assertEquals(emptyList(), selectionLabels(strip))

        setText("hello world")
        selectAllBySpaceHold()
        assertTrue(selectionChips(strip).isNotEmpty())
        setCursorPosition(3) // the user taps into the text: no suggestion update needed, the chips go at once
        assertEquals(emptyList(), selectionLabels(strip))

        selectAllBySpaceHold()
        assertTrue(selectionChips(strip).isNotEmpty())
        setText("other field") // new field, nothing selected
        assertEquals(emptyList(), selectionLabels(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun noChipsInAnEmptyFieldAndSelectAllOnAFullSelectionCollapses() {
        val strip = selectionStrip("")
        selectAllBySpaceHold()
        assertEquals("", selectedText)
        assertEquals(emptyList(), selectionLabels(strip))
        setText("abc")
        selectAllBySpaceHold()
        assertEquals(3, selectionChips(strip).size)
        // select all again with everything selected puts the cursor at the end: the keyboard collapses it itself
        assertTrue(latinIME.mKeyboardActionListener.onCustomRequest(helium314.keyboard.keyboard.KeyboardActionListener.CustomAction.SPACE_HOLD))
        handleMessages()
        assertEquals(3, selectionStart)
        assertEquals(3, selectionEnd)
        reportSelection(0, 3) // the editor reports the collapse (the keyboard's expected selection is only set by that)
        assertEquals(emptyList(), selectionLabels(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun noChipsInPasswordIncognitoOrNoLearningFields() {
        for (type in listOf(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)) {
            currentInputType = type
            val strip = selectionStrip("secret")
            selectAllBySpaceHold()
            assertEquals("secret", selectedText)
            assertEquals(emptyList(), selectionLabels(strip), "type $type")
        }
        currentInputType = InputType.TYPE_CLASS_TEXT
        val strip = selectionStrip("plain")
        ShadowInputMethodService.currentImeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        setText("plain")
        selectAllBySpaceHold()
        assertEquals(emptyList(), selectionLabels(strip), "no-learning flag")
        ShadowInputMethodService.currentImeOptions = 0
        setText("plain")
        selectAllBySpaceHold()
        assertEquals(3, selectionChips(strip).size)
    }

    /** Decision of stage 82: every non-empty selection gets the chips, the keyboard's own and one made by hand. */
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun aSelectionMadeByHandOrWithSelectWordGetsTheChipsToo() {
        val strip = selectionStrip()
        setCursorPosition(2, 5) // like dragging the handles
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        setCursorPosition(3)
        assertEquals(emptyList(), selectionLabels(strip))
        // the keyboard's select word goes through the editor like select all: the editor reports the selection
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.CLIPBOARD_SELECT_WORD, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        handleMessages()
        assertEquals("hello", selectedText)
        reportSelection(3, 3)
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.CLIPBOARD_SELECT_WORD, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)) // a second press collapses it
        handleMessages()
        assertEquals(5, selectionStart)
        reportSelection(0, 5)
        assertEquals(emptyList(), selectionLabels(strip))
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun theChipsStandInFrontOfWordSuggestionsAndAReusedRowActsOnTheNewSelection() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        val words = SuggestedWords(arrayListOf(SuggestedWordInfo("hallo", "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0)),
            null, null, false, false, false, SuggestedWords.INPUT_STYLE_PREDICTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        latinIME.setSuggestions(words)
        handleMessages()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip)) // words wait while text is selected
        assertFalse("hallo" in stripWords(strip))

        // a handle moves the selection: the row stays (nothing visible changed) and is bound to the new selection
        val row = selectionChip(strip, "Cut")
        setCursorPosition(1, 4)
        assertTrue(row === selectionChip(strip, "Cut"))
        assertTrue(row.performClick())
        handleMessages()
        assertEquals("ho world", text) // only the new selection (1..4) was cut, nothing of the old one
        assertEquals("ell", clipboard.primaryClip!!.getItemAt(0).text.toString())

        setCursorPosition(4)
        latinIME.setSuggestions(words)
        handleMessages()
        assertEquals(emptyList(), selectionLabels(strip))
        assertTrue("hallo" in stripWords(strip)) // after the selection the words are back
    }

    // ---- stage 82, after the review: live lock, toolbar, stuck chips, field binding, reuse, switch, gestures ----

    private val keyguard get() = latinIME.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
    private fun toolbarOf(strip: android.view.View) = strip.findViewById<android.view.View>(R.id.toolbar_container)

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun aDeviceLockedAfterTheFieldStartedTakesTheChipsAndTheirTaps() {
        var now = 1_000L
        helium314.keyboard.agent.LockState.clock = { now }
        org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
        val strip = selectionStrip()
        selectAllBySpaceHold()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        assertFalse(Settings.getValues().mIsLocked)
        val shown = selectionChip(strip, "Copy")
        org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(true) // the field-start flag stays false
        assertFalse(Settings.getValues().mIsLocked)
        assertTrue(shown.performClick()) // a tap on a chip already shown: nothing is copied
        handleMessages()
        assertEquals(null, clipboard.primaryClip)
        now += helium314.keyboard.agent.LockState.UNLOCKED_MILLIS + 1 // the short "unlocked" answer has run out
        latinIME.setNeutralSuggestionStrip()
        assertEquals(emptyList(), selectionLabels(strip))
        org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
    }

    private fun selectionStripWithPrefs(vararg prefs: Pair<String, Any>, content: String = "hello world"): helium314.keyboard.latin.suggestions.SuggestionStripView {
        latinIME.prefs().edit { prefs.forEach { (key, value) -> if (value is Boolean) putBoolean(key, value) else putString(key, value as String) } }
        return selectionStrip(content) // setText loads the settings
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun theChipsNeverCloseAToolbarTheUserHasOpen() {
        // stage 85: this is the old expandable bar (the fixed bar shows chips instead of the tools, see the next test)
        // stage 127: with an upstream style, as before; in the Block look (now the default) chips always take the place of the tools
        val strip = selectionStripWithPrefs(Settings.PREF_THEME_STYLE to helium314.keyboard.keyboard.KeyboardTheme.STYLE_MATERIAL,
            Settings.PREF_THEME_COLORS to helium314.keyboard.keyboard.KeyboardTheme.THEME_LIGHT,
            Settings.PREF_TOOLBAR_MODE to helium314.keyboard.latin.utils.ToolbarMode.EXPANDABLE.name,
            AgentPreferences.FIXED_BAR to false, Settings.PREF_AUTO_SHOW_TOOLBAR to false)
        strip.setToolbarVisibility(true) // opened by hand
        selectAllBySpaceHold()
        assertTrue(selectionChips(strip).isNotEmpty())
        assertTrue(toolbarOf(strip).isVisible) // still open (the chips wait behind it, as every suggestion does)
        setCursorPosition(3)
        assertTrue(toolbarOf(strip).isVisible) // and still open after the selection
        strip.setToolbarVisibility(false)
        selectAllBySpaceHold()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        assertFalse(toolbarOf(strip).isVisible) // closed: the chips are what the strip shows
        assertTrue(strip.findViewById<android.view.View>(R.id.suggestions_strip).isVisible)
        // many rebuilds (a handle being dragged) change nothing about the toolbar
        repeat(5) { setCursorPosition(1, 3 + it) }
        assertFalse(toolbarOf(strip).isVisible)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun theChipsReplaceTheToolsOfTheFixedBarAndTheLeftKeyBringsTheToolsBack() {
        val strip = selectionStripWithPrefs(Settings.PREF_TOOLBAR_MODE to helium314.keyboard.latin.utils.ToolbarMode.EXPANDABLE.name,
            Settings.PREF_AUTO_SHOW_TOOLBAR to false, content = "hello  world ")
        assertTrue(Settings.getValues().mFixedBar)
        val left = strip.findViewById<android.widget.ImageButton>(R.id.suggestions_strip_toolbar_key)
        assertTrue(toolbarOf(strip).isVisible) // nothing typed, nothing selected: the tools
        selectAllBySpaceHold()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        assertFalse(toolbarOf(strip).isVisible) // the chips replace the tools, as every suggestion does
        assertTrue(strip.findViewById<android.view.View>(R.id.suggestions_strip).isVisible)
        // the left key shows the tools; since the review of 85/86 they stay for as long as this selection lasts (the next test),
        // so a moved handle no longer brings the chips back
        assertTrue(left.performClick())
        assertTrue(toolbarOf(strip).isVisible)
        assertFalse(strip.findViewById<android.view.View>(R.id.suggestions_strip).isVisible)
        setCursorPosition(1, 4)
        assertTrue(toolbarOf(strip).isVisible)
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip)) // the chips are current behind the tools
        // the chips come back by the left key; many rebuilds (a handle being dragged) keep them; no selection: the tools again
        assertTrue(left.performClick())
        assertFalse(toolbarOf(strip).isVisible)
        repeat(5) { setCursorPosition(1, 3 + it) }
        assertFalse(toolbarOf(strip).isVisible)
        setCursorPosition(6) // between the words (stage 114: with the cursor at a word that word is shown instead)
        assertEquals(emptyList(), selectionLabels(strip))
        assertTrue(toolbarOf(strip).isVisible)
    }

    // ---- stage 85/86 review: the tools stay for a selection, a new field closes the grid ----

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun theToolsChosenForASelectionStayWhileItLastsAndTheLeftKeyTogglesBetweenToolsAndChips() {
        val strip = selectionStripWithPrefs(Settings.PREF_TOOLBAR_MODE to helium314.keyboard.latin.utils.ToolbarMode.EXPANDABLE.name,
            Settings.PREF_AUTO_SHOW_TOOLBAR to false, content = "hello  world")
        val left = strip.findViewById<android.widget.ImageButton>(R.id.suggestions_strip_toolbar_key)
        selectAllBySpaceHold()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip)) // the chips replace the tools
        assertFalse(toolbarOf(strip).isVisible)
        assertEquals(latinIME.getString(R.string.agent_bar_show_tools), left.contentDescription)

        assertTrue(left.performClick()) // "Werkzeuge zeigen": the tools, for this selection
        assertTrue(toolbarOf(strip).isVisible)
        assertEquals(latinIME.getString(R.string.agent_bar_show_actions), left.contentDescription)
        // the range changes three times (handles, the app's echo): the chips are rebuilt behind the tools, which stay
        setCursorPosition(1, 4); assertTrue(toolbarOf(strip).isVisible)
        setCursorPosition(1, 5); assertTrue(toolbarOf(strip).isVisible)
        setCursorPosition(2, 6); assertTrue(toolbarOf(strip).isVisible)
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip)) // the chips are current behind them

        assertTrue(left.performClick()) // one tap back to the chips
        assertFalse(toolbarOf(strip).isVisible)
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))
        assertTrue(left.performClick()) // and again to the tools: the toggle
        assertTrue(toolbarOf(strip).isVisible)

        // the selection ends: the tools (the neutral strip); the next selection starts with the chips again
        setCursorPosition(6) // between the words (stage 114: at a word that word is shown)
        assertTrue(toolbarOf(strip).isVisible)
        assertEquals(emptyList(), selectionLabels(strip))
        selectAllBySpaceHold()
        assertFalse(toolbarOf(strip).isVisible)
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip))

        // typing ends the choice too: words replace the tools (the strip is given words directly: the harness keeps the selection)
        left.performClick()
        assertTrue(toolbarOf(strip).isVisible)
        // stage 89: the tools the user asked for stay against words until the next typed key (the key is the hook of the listener, called here)
        val words = SuggestedWords(arrayListOf(SuggestedWordInfo("hallo", "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0)),
            null, null, false, false, false, SuggestedWords.INPUT_STYLE_PREDICTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        strip.setSuggestions(words, false)
        assertTrue(toolbarOf(strip).isVisible)
        strip.onTyped()
        strip.setSuggestions(words, false)
        assertFalse(toolbarOf(strip).isVisible)
    }

    private fun stripWithGrid(): Pair<helium314.keyboard.latin.suggestions.SuggestionStripView, helium314.keyboard.agent.ToolGridView> {
        helium314.keyboard.keyboard.internal.KeyboardIconsSet.instance.loadIcons(latinIME)
        val themed = android.view.ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        val root = android.widget.FrameLayout(themed)
        val container = android.view.LayoutInflater.from(themed).inflate(R.layout.strip_container, root, false) as android.view.ViewGroup
        container.id = R.id.strip_container
        root.addView(container)
        root.addView(android.widget.FrameLayout(themed).apply {
            id = R.id.keyboard_view_wrapper
            addView(MainKeyboardView(themed, null).apply { id = R.id.keyboard_view })
        })
        val grid = helium314.keyboard.agent.ToolGridView(themed, null).apply { id = R.id.agent_tool_grid }
        root.addView(grid)
        latinIME.updateSuggestionStripView(root)
        setText("")
        return container.findViewById<helium314.keyboard.latin.suggestions.SuggestionStripView>(R.id.suggestion_strip_view) to grid
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun aNewFieldClosesTheToolGridAndTheEditModeAndSavesNothingPending() {
        val (strip, grid) = stripWithGrid()
        val left = strip.findViewById<android.widget.ImageButton>(R.id.suggestions_strip_toolbar_key)
        left.performClick()
        assertTrue(grid.isOpen)
        grid.findViewById<android.view.View>(R.id.agent_tool_grid_edit).performClick()
        assertNotNull(grid.editListener)
        val before = latinIME.prefs().getString(AgentPreferences.BAR_TOOLS, null)
        // the next field starts without the keyboard having been hidden (no hideWindow in between)
        startField("another.app", content = "x ") // the cursor at no word (stage 114: there the word is shown)
        assertFalse(grid.isOpen)
        assertEquals(null, grid.editListener)
        assertEquals(latinIME.getString(R.string.agent_bar_all_tools), left.contentDescription)
        assertEquals(before, latinIME.prefs().getString(AgentPreferences.BAR_TOOLS, null))
        // a restart in the same field (rotation, a reload) leaves an open grid alone
        left.performClick()
        assertTrue(grid.isOpen)
        latinIME.mHandler.onStartInputView(latinIME.currentInputEditorInfo, true)
        handleMessages()
        assertTrue(grid.isOpen)
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun withAutoShowToolbarTheToolbarShowsForASelectionAsBeforeAndThereAreNoChips() {
        val strip = selectionStripWithPrefs(Settings.PREF_TOOLBAR_MODE to helium314.keyboard.latin.utils.ToolbarMode.EXPANDABLE.name,
            Settings.PREF_AUTO_SHOW_TOOLBAR to true)
        assertTrue(Settings.getValues().mAutoShowToolbar)
        strip.setToolbarVisibility(false)
        selectAllBySpaceHold()
        assertEquals(emptyList(), selectionLabels(strip))
        assertTrue(toolbarOf(strip).isVisible) // the old behaviour: the toolbar appears for a selection
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun aChipIsBoundToTheFieldItWasShownIn() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        val old = selectionChip(strip, "Copy")
        // a changed row is a new view; the old one keeps what it was bound to (a row that stays the same is reused and rebound)
        helium314.keyboard.agent.SelectionChips.clipHasText = { true }
        helium314.keyboard.agent.SelectionChips.clipChanged(latinIME)
        assertEquals(listOf("Copy", "Cut", "Paste", "Delete"), selectionLabels(strip))
        assertTrue(old !== selectionChip(strip, "Copy"))
        // another field with the same text: select all selects the same range (the harness's setText starts no editor session)
        latinIME.agentEditorController.startEditor(EditorInfo().apply { inputType = currentInputType })
        setText("hello world")
        selectAllBySpaceHold()
        assertEquals(listOf("Copy", "Cut", "Paste", "Delete"), selectionLabels(strip))
        assertTrue(old.performClick())
        handleMessages()
        assertEquals(null, clipboard.primaryClip) // refused: it belongs to the first field
        assertTrue(selectionChip(strip, "Copy").performClick()) // the chip of this field works
        handleMessages()
        assertEquals("hello world", clipboard.primaryClip!!.getItemAt(0).text.toString())
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun aHandleBeingDraggedReusesTheRowAndAsksTheClipboardOnce() {
        val strip = selectionStrip()
        var asked = 0
        helium314.keyboard.agent.SelectionChips.clipHasText = { asked++; true }
        setCursorPosition(2, 5)
        assertEquals(listOf("Copy", "Cut", "Paste", "Delete"), selectionLabels(strip))
        val rows = helium314.keyboard.agent.KeyboardCommands.rowsBuilt
        val first = strip.findViewById<android.view.View>(R.id.agent_selection_chips)
        repeat(6) { setCursorPosition(2, 6 + it) }
        assertEquals(rows, helium314.keyboard.agent.KeyboardCommands.rowsBuilt) // no new row
        assertTrue(first === strip.findViewById<android.view.View>(R.id.agent_selection_chips))
        assertEquals(1, asked)
        assertEquals(1, helium314.keyboard.agent.SelectionChips.clipChecks)
        // a changed clipboard is asked again
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", "x")) // the clip listener of the history manager tells the chips
        assertEquals(2, asked)
        // a tap still works on the reused row
        assertTrue(selectionChip(strip, "Copy").performClick())
        handleMessages()
        assertEquals("llo world", clipboard.primaryClip!!.getItemAt(0).text.toString())
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun theSwitchTurnsTheChipsOff() {
        val strip = selectionStripWithPrefs(helium314.keyboard.agent.AgentPreferences.SELECTION_CHIPS to false)
        selectAllBySpaceHold()
        assertEquals(emptyList(), selectionLabels(strip))
        latinIME.prefs().edit { putBoolean(helium314.keyboard.agent.AgentPreferences.SELECTION_CHIPS, true) }
        latinIME.setNeutralSuggestionStrip()
        assertEquals(listOf("Copy", "Cut", "Delete"), selectionLabels(strip)) // read live, default on
    }

    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test fun gestureTypingOverASelectionStillShowsItsWordsAndTheChipsComeBack() {
        val strip = selectionStrip()
        selectAllBySpaceHold()
        assertTrue(selectionChips(strip).isNotEmpty())
        for (style in listOf(SuggestedWords.INPUT_STYLE_UPDATE_BATCH, SuggestedWords.INPUT_STYLE_TAIL_BATCH)) {
            val words = SuggestedWords(arrayListOf(SuggestedWordInfo("hal", "", 100, SuggestedWordInfo.KIND_TYPED, null, 0, 0),
                SuggestedWordInfo("hallo", "", 90, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0)),
                null, null, false, false, false, style, SuggestedWords.NOT_A_SEQUENCE_NUMBER) // the first is the typed word, not shown
            latinIME.setSuggestions(words)
            handleMessages()
            assertEquals(emptyList(), selectionLabels(strip), "style $style")
            assertTrue("hallo" in stripWords(strip), "style $style")
            latinIME.setNeutralSuggestionStrip() // the selection is still there afterwards
            assertTrue(selectionChips(strip).isNotEmpty())
        }
    }

    @Test fun theChipTextsExistInGermanToo() {
        val german = latinIME.createConfigurationContext(android.content.res.Configuration().apply { setLocale(Locale.GERMAN) })
        assertEquals(listOf("Kopieren", "Ausschneiden", "Einfügen", "Löschen"), listOf(R.string.agent_selection_copy,
            R.string.agent_selection_cut, R.string.agent_selection_paste, R.string.agent_selection_delete).map { german.getString(it) })
        listOf(R.string.agent_selection_copy_description, R.string.agent_selection_cut_description,
            R.string.agent_selection_paste_description, R.string.agent_selection_delete_description).forEach {
            assertNotEquals(latinIME.getString(it), german.getString(it))
        }
    }

    /** Stage 41: the format guard's chip changes the field only on a tap, exactly once, with the real host. */
    @Test fun formatGuardChipChangesTheFieldOnlyOnATapAndOnce() {
        val strip = android.widget.FrameLayout(latinIME)
        fun chips() = (helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup?)
            ?.let { (it.getChildAt(0) as android.view.ViewGroup) }
        fun tap(row: android.view.ViewGroup) { assertTrue(row.getChildAt(0).performClick()); handleMessages() }

        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        setText("max@gmial.com")
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        val row = chips()!!
        assertEquals(1, row.childCount)
        assertEquals("gmail.com?", (row.getChildAt(0) as android.widget.TextView).text.toString())
        assertEquals("max@gmial.com", getTextFromConnection(), "showing the chip changes nothing")
        tap(row)
        assertEquals("max@gmail.com", getTextFromConnection())
        tap(row) // the old chip again: refused, the field stays
        assertEquals("max@gmail.com", getTextFromConnection())
        kotlin.test.assertNull(chips(), "a correct address gets no chip")

        // phone: the international format
        currentInputType = InputType.TYPE_CLASS_PHONE
        setText("+4930 1234567")
        tap(chips()!!)
        assertEquals("+49 30 1234567", getTextFromConnection())

        // IBAN in a plain text field: blocks of four, then only the green note
        currentInputType = InputType.TYPE_CLASS_TEXT
        setText("DE89370400440532013000")
        tap(chips()!!)
        assertEquals("DE89 3704 0044 0532 0130 00", getTextFromConnection())
        tap(chips()!!) // the note changes nothing
        assertEquals("DE89 3704 0044 0532 0130 00", getTextFromConnection())

        // switched off: nothing
        latinIME.prefs().edit { putBoolean(AgentPreferences.FORMAT_GUARD, false) }
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        setText("max@gmial.com")
        kotlin.test.assertNull(chips())
    }

    @Test fun aPrivateTextIsNeverComposedShownOrLearned() {
        // review of stages 44/45 (B4): a vault secret inserted at the cursor, then space and the next words
        fun noSecretInStrip() = assertFalse(inputLogic.mSuggestedWords.mSuggestedWordInfoList.any { it.mWord.contains("Geheim") },
            inputLogic.mSuggestedWords.toString())
        chainInput("hallo ")
        assertEquals("hallo", lastAddedWord) // learning is on in this test
        setText("")
        lastAddedWord = ""
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        assertEquals("Geheim42x", text)
        assertEquals("", composingText)
        noSecretInStrip()
        chainInput(" ")
        assertEquals("", lastAddedWord)
        chainInput("und ")
        assertEquals("", lastAddedWord) // also not the word right after it (its n-gram context)
        assertEquals("Geheim42x und ", text)
        // a backspace into it does not make it the composing word either
        setText("")
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("Geheim42", text)
        assertEquals("", composingText)
        noSecretInStrip()
        chainInput(" ")
        assertEquals("", lastAddedWord)
        // an ordinary insertion is still composed again (the upstream behaviour is unchanged)
        setText("")
        latinIME.onTextInput("Rechnung")
        handleMessages()
        assertEquals("Rechnung", composingText)
    }

    // second review of stages 44/45
    private fun noPrivateInStrip(vararg parts: String) = assertFalse(
        inputLogic.mSuggestedWords.mSuggestedWordInfoList.any { info -> parts.any { info.mWord.contains(it) } },
        inputLogic.mSuggestedWords.toString())

    @Test fun aWordTouchingAPrivateTextIsNotLearnedWhenTheCursorLeaves() {
        // H1: the word at the cursor after a backspace or an attached letter is decided private when it is taken
        setText("")
        lastAddedWord = ""
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("Geheim42", text)
        setCursorPosition(0)
        assertEquals("", lastAddedWord)
        assertEquals("", composingText)
        noPrivateInStrip("Geheim")
        setText("")
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        input('a')
        assertEquals("Geheim42xa", text)
        assertEquals("", composingText)
        setCursorPosition(0)
        assertEquals("", lastAddedWord)
        assertEquals("", composingText)
        noPrivateInStrip("Geheim")
    }

    @Test fun aBackspaceAfterAPickThatEndedACorrectedWordDoesNotComposeIt() {
        // M1: the private text was the separator of the autocorrected word; reverting that commit composed it
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        val info = SuggestedWordInfo("hello", "", 0, 0, null, 0, 0)
        val typedInfo = SuggestedWordInfo("hullo", "", 0, 0, null, 0, 0)
        latinIME.mInputLogic.setSuggestedWords(SuggestedWords(ArrayList(listOf(typedInfo, info)), null, typedInfo, false, true, false, 0, 0))
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        assertEquals("helloGeheim42x", text) // the pick ended the corrected word
        assertEquals(helium314.keyboard.latin.LastComposedWord.NOT_A_COMPOSED_WORD, inputLogic.mLastComposedWord) // keeps no copy
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("helloGeheim42", text)
        assertEquals("", composingText)
        noPrivateInStrip("Geheim")
    }

    @Test fun severalPrivateTextsAreKeptAndFollowEditsBeforeThem() {
        // N1: a name and then an address; N2: typing before a private text moves its mark
        setText("")
        lastAddedWord = ""
        latinIME.onPrivateTextInput("Max Muster")
        handleMessages()
        chainInput(" wohnt in ")
        latinIME.onPrivateTextInput("Hauptstr 5")
        handleMessages()
        chainInput(" ")
        assertEquals("Max Muster wohnt in Hauptstr 5 ", text)
        assertEquals("", lastAddedWord) // "wohnt" and "in" have the name as n-gram context
        setCursorPosition(2)
        assertEquals("", composingText)
        noPrivateInStrip("Max", "Muster")
        setCursorPosition(text.indexOf("Hauptstr") + 3)
        assertEquals("", composingText)
        noPrivateInStrip("Hauptstr")
        setCursorPosition(0)
        chainInput("Hallo ")
        assertEquals("Hallo Max Muster wohnt in Hauptstr 5 ", text)
        setCursorPosition(text.indexOf("Muster") + 2)
        assertEquals("", composingText)
        noPrivateInStrip("Muster")
        setCursorPosition(text.indexOf("Hauptstr") + 2)
        assertEquals("", composingText)
        noPrivateInStrip("Hauptstr")
        // an ordinary word between them is still composed when touched
        setCursorPosition(text.indexOf("wohnt") + 2)
        assertEquals("wohnt", composingText)
    }

    @Test fun learningResumesOnceThePrivateTextIsNoLongerContext() {
        // N3: the words whose n-gram context holds it are not learned, the next ones are
        setText("")
        lastAddedWord = ""
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        chainInput(" eins zwei drei ")
        assertEquals("", lastAddedWord)
        chainInput("vier ")
        assertEquals("vier", lastAddedWord)
    }

    @Test fun aLongPrivateTextIsMarkedAsCommitted() {
        // N5: a key with line breaks, longer than the hashed head, is marked by what was committed (the
        // test connection reads at most 100 characters; PrivateRangesTest checks a 3000-character key)
        val pem = "-----BEGIN KEY-----\nMIIEvQIBADANBgkqhkiG9w0BAQEFAASCMIIEvQ\n-----END KEY-----"
        setText("")
        lastAddedWord = ""
        latinIME.onPrivateTextInput(pem)
        handleMessages()
        assertEquals(pem, text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", composingText)
        noPrivateInStrip("KEY", "MIIE")
        chainInput(" ")
        assertEquals("", lastAddedWord)
    }

    // third review of stages 44/45/49

    @Test fun aPickedSuggestionBeforeAPrivateTextKeepsItsMarkOnIt() {
        // finding 1: an unreported shift (the pick), then a key: the mark must stay on the value
        setText("")
        latinIME.onPrivateTextInput("Max Peter Mustermann")
        handleMessages()
        setCursorPosition(0)
        chainInput(" ")
        setCursorPosition(0)
        chainInput("Hal")
        pickSuggestion("Hallöchenfreunde")
        handleMessages()
        input('a')
        assertTrue(text.startsWith("Hallöchenfreunde"), text)
        assertTrue(text.endsWith(" Max Peter Mustermann"), text)
        setCursorPosition(text.indexOf("Mustermann") + 8)
        assertEquals("", composingText)
        noPrivateInStrip("Muster")
        setCursorPosition(text.indexOf("Peter") + 2)
        assertEquals("", composingText)
        // the picked word itself is no private text
        setCursorPosition(4)
        assertEquals("Hallöchenfreunde", composingText)
    }

    @Test fun aFixInAPrivateTextIsNoFieldCorrection() = withRealWords("Max", "Muster", "wohnt", "hier") {
        // finding 2: "Mustr" -> "Muster" in an inserted value is never a candidate (a fragment of it)
        latinIME.onPrivateTextInput("Max Mustr")
        handleMessages()
        chainInput(" wohnt hier ")
        setCursorPosition(text.indexOf("Mustr") + 4)
        input('e')
        setCursorPosition(text.length)
        assertEquals("Max Muster wohnt hier ", text)
        assertEquals(emptyList(), fieldEntries())
        // the same fix in ordinary text is one (the test is not blind)
        setText("")
        latinIME.onTextInput("Max Mustr")
        handleMessages()
        chainInput(" wohnt hier ")
        setCursorPosition(text.indexOf("Mustr") + 4)
        input('e')
        setCursorPosition(text.length)
        assertEquals("Max Muster wohnt hier ", text)
        assertEquals(listOf(Triple("mustr", "Muster", false)), fieldEntries())
    }

    @Test fun aWordTakenAwayFromAPrivateTextIsLearnedNextToOne() {
        // finding 4: the word at the cursor was decided when it was taken (onCodeInput, see
        // aWordTouchingAPrivateTextIsNotLearnedWhenTheCursorLeaves); the new cursor next to a private
        // text does not block it. Set directly: the test connection lets the backspace compose the word
        // again at once, so onCodeInput takes no word here.
        setText("")
        latinIME.onPrivateTextInput("Geheim42x")
        handleMessages()
        chainInput(" und dann hallo")
        lastAddedWord = ""
        InputLogic::class.java.getDeclaredField("mWordBeingCorrectedByCursor").apply { isAccessible = true }.set(inputLogic, "hallo")
        setCursorPosition(9) // right after the private text
        assertEquals("hallo", lastAddedWord)
    }

    @Test fun fieldSuggestionChipInsertsOnlyOnATapAndOnce() {
        // stage 45 with the real host: the empty field takes the entry at the cursor, cue words get it after them
        val defaultData = helium314.keyboard.agent.FieldSuggestionChips.myData
        helium314.keyboard.agent.FieldSuggestionChips.myData = { _, _ ->
            helium314.keyboard.agent.MyData(emails = listOf("max@example.com"), phones = listOf("+49 151 12345678"))
        }
        try {
            val strip = android.widget.FrameLayout(latinIME)
            fun chips() = (helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, strip) as android.view.ViewGroup?)
                ?.let { (it.getChildAt(0) as android.view.ViewGroup) }
            fun tap(row: android.view.ViewGroup) { assertTrue(row.getChildAt(0).performClick()); handleMessages() }

            currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText("")
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            val row = chips()!!
            assertEquals("✉️ max@example.com", (row.getChildAt(0) as android.widget.TextView).text.toString())
            assertEquals("", getTextFromConnection(), "showing the chip changes nothing")
            tap(row)
            assertEquals("max@example.com", getTextFromConnection())
            tap(row) // the same chip again: nothing
            assertEquals("max@example.com", getTextFromConnection())

            currentInputType = InputType.TYPE_CLASS_TEXT
            setText("meine Nummer ist ")
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            val cue = chips()!!
            assertEquals("📞 +49 151 12345678", (cue.getChildAt(0) as android.widget.TextView).text.toString())
            assertEquals("meine Nummer ist ", getTextFromConnection())
            tap(cue)
            assertEquals("meine Nummer ist +49 151 12345678", getTextFromConnection())
            tap(cue)
            assertEquals("meine Nummer ist +49 151 12345678", getTextFromConnection())

            // a password field: no chip
            currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText("")
            kotlin.test.assertNull(chips())
        } finally {
            helium314.keyboard.agent.FieldSuggestionChips.myData = defaultData
        }
    }

    // ---- stage 46: the memory, with the real engine and host ----

    private fun memoryChips(): android.view.ViewGroup? =
        (helium314.keyboard.agent.KeyboardCommands.createChipsView(latinIME, android.widget.FrameLayout(latinIME)) as android.view.ViewGroup?)
            ?.let { it.getChildAt(0) as android.view.ViewGroup }
    private fun chipTexts(row: android.view.ViewGroup?) =
        (0 until (row?.childCount ?: 0)).map { (row!!.getChildAt(it) as android.widget.TextView).text.toString() }
    private fun tapChip(row: android.view.ViewGroup, label: String) {
        assertTrue((0 until row.childCount).map { row.getChildAt(it) }.first { (it as android.widget.TextView).text.toString() == label }.performClick())
        handleMessages()
    }
    private val memoryPhrase = "ich melde mich sobald ich mehr weiss"
    /** Each sentence in a new empty field from [start] (the test connection reads 100 characters at most). */
    private fun typeSentences(count: Int, sentence: String = memoryPhrase, start: () -> Unit = { setText("") }) = repeat(count) {
        start()
        chainInput("$sentence. ")
    }
    private fun startMemory(on: Boolean = true) {
        helium314.keyboard.agent.Memory.resetForTest()
        helium314.keyboard.agent.MemoryChips.forget()
        // no capital at the sentence start, so the typed text is exactly what the test types
        latinIME.prefs().edit {
            putBoolean(AgentPreferences.MEMORY, on); putBoolean(Settings.PREF_AUTO_CAP, false)
            putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) // the memory learns only with it (second review)
        }
        reloadSettings()
    }
    /** As the delayed strip update would: the real Suggest for the word being typed, synchronously. */
    /** [real]: with the previous words of the sentence from the editor, as the input logic asks for them while composing. */
    private fun updateSuggestions(real: Boolean = false) {
        handleMessages()
        val params = helium314.keyboard.keyboard.internal.KeyboardParams().apply {
            GRID_HEIGHT = 1; GRID_WIDTH = 1
            mId = helium314.keyboard.keyboard.KeyboardLayoutSet.getFakeKeyboardId(helium314.keyboard.keyboard.KeyboardElement.ALPHABET)
        }
        val words = inputLogic.mSuggest.getSuggestedWords(composer.copy(),
            if (real) inputLogic.getNgramContextFromNthPreviousWordForSuggestion(settingsValues.mSpacingAndPunctuations, 2) else NgramContext.EMPTY_PREV_WORDS_INFO,
            helium314.keyboard.keyboard.Keyboard(params), settingsValues.mSettingsValuesForSuggestion,
            settingsValues.mAutoCorrectEnabled, SuggestedWords.INPUT_STYLE_TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        latinIME.setSuggestions(words)
        handleMessages()
    }
    private fun suggestedWordList() = (0 until inputLogic.mSuggestedWords.size()).map { inputLogic.mSuggestedWords.getWord(it) }
    /** A new field of the app [packageName], like [setText] with a package and [imeOptions]. */
    private fun startField(packageName: String?, imeOptions: Int = 0, privateImeOptions: String? = null, content: String = "") {
        ShadowInputMethodService.text = content
        selectionStart = content.length
        selectionEnd = content.length
        ShadowInputMethodService.currentPackageName = packageName
        ShadowInputMethodService.currentImeOptions = imeOptions
        ShadowInputMethodService.currentPrivateImeOptions = privateImeOptions
        val ei = EditorInfo()
        ei.inputType = currentInputType
        ei.packageName = packageName
        ei.imeOptions = imeOptions
        ei.privateImeOptions = privateImeOptions
        latinIME.mHandler.onStartInput(ei, false)
        latinIME.mHandler.onStartInputView(ei, false)
        handleMessages()
    }

    @Test fun memoryChipAppendsTheRestOnlyOnATapAndNeverReplaces() {
        startMemory()
        setText("")
        typeSentences(20)
        val learned = helium314.keyboard.agent.Memory.phrases(latinIME)
        assertTrue(learned.any { it.key == memoryPhrase }, "the whole phrase was learned: ${learned.size} phrases")
        // stored as readable text in the device-protected storage
        helium314.keyboard.agent.Memory.flush(latinIME)
        assertTrue(helium314.keyboard.agent.Memory.stored(latinIME)!!.contains(memoryPhrase))

        setText("Danke. Ich melde mich ")
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        val row = memoryChips()!!
        assertEquals("… sobald ich mehr weiss", chipTexts(row).first())
        assertEquals("Danke. Ich melde mich ", getTextFromConnection(), "showing the chip changes nothing")
        tapChip(row, "… sobald ich mehr weiss")
        assertEquals("Danke. Ich melde mich sobald ich mehr weiss", getTextFromConnection(), "appended after the cursor")
        tapChip(row, "… sobald ich mehr weiss") // the same chip again: nothing
        assertEquals("Danke. Ich melde mich sobald ich mehr weiss", getTextFromConnection())

        // mid-word nothing (the word suggestions and the single-word autocorrection stay)
        setText("Ich melde mi")
        assertFalse(chipTexts(memoryChips()).any { it.startsWith("…") })
        // the text changed after the chip was built: the tap does nothing
        setText("Ich melde mich ")
        val old = memoryChips()!!
        chainInput("x")
        tapChip(old, "… sobald ich mehr weiss")
        assertEquals("Ich melde mich x", getTextFromConnection())

        // switched off: no chip
        latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY, false) }
        setText("Ich melde mich ")
        assertFalse(chipTexts(memoryChips()).any { it.startsWith("…") })
    }

    @Test fun memoryNextWordForTheEngineAfterTwoWords() {
        startMemory()
        setText("")
        typeSentences(6, "wir sehen uns morgen")
        val ngram = NgramContext(NgramContext.WordInfo("uns"), NgramContext.WordInfo("sehen"))
        assertEquals("morgen", helium314.keyboard.agent.Memory.nextWord(latinIME, settingsValues, ngram))
        // one word is not enough context
        assertEquals(null, helium314.keyboard.agent.Memory.nextWord(latinIME, settingsValues, NgramContext(NgramContext.WordInfo("uns"))))
        // and nothing in a password field
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertEquals(null, helium314.keyboard.agent.Memory.nextWord(latinIME, settingsValues, ngram))
    }

    @Test fun memoryLearnsNothingInBlockedFields() {
        val keyguard = latinIME.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        try {
            for (case in listOf("off", "password", "incognito", "no learning", "paused", "excluded", "locked", "not personalized")) {
                startMemory(on = case != "off")
                currentInputType = InputType.TYPE_CLASS_TEXT
                when (case) {
                    "password" -> currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    "incognito" -> latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
                    "paused" -> latinIME.prefs().edit { putBoolean(AgentPreferences.LEARNING_PAUSED, true) }
                    "excluded" -> assertTrue(helium314.keyboard.agent.Memory.setExcluded(latinIME, "com.example.chat", true))
                    "locked" -> org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(true)
                    "not personalized" -> latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
                }
                typeSentences(8, "krass wir sehen uns morgen") {
                    startField(if (case == "excluded") "com.example.chat" else null,
                        if (case == "no learning") EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING else 0)
                    reloadSettings()
                }
                helium314.keyboard.agent.Memory.flush(latinIME)
                helium314.keyboard.agent.Memory.resetForTest() // read the storage again: nothing written either
                assertTrue(helium314.keyboard.agent.Memory.phrases(latinIME, 2).isEmpty(), case)
                assertTrue(helium314.keyboard.agent.Memory.ownWords(latinIME).isEmpty(), case)
                latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false); putBoolean(AgentPreferences.LEARNING_PAUSED, false) }
                helium314.keyboard.agent.Memory.setExcluded(latinIME, "com.example.chat", false)
                org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
                ShadowInputMethodService.currentPackageName = null
                ShadowInputMethodService.currentImeOptions = 0
            }
            // the same typing in a normal field of that app learns
            startMemory()
            currentInputType = InputType.TYPE_CLASS_TEXT
            typeSentences(3, "wir sehen uns morgen") { startField("com.example.chat"); reloadSettings() }
            assertTrue(helium314.keyboard.agent.Memory.phrases(latinIME, 2).isNotEmpty())
        } finally {
            org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
            ShadowInputMethodService.currentPackageName = null
            ShadowInputMethodService.currentImeOptions = 0
            reloadSettings()
            assertFalse(settingsValues.mIsLocked)
        }
    }

    @Test fun slangBecomesOwnAfterThreeUndoneCorrectionsAndIsOfferedWhileTyped() = withSimilarWords("kraft", "kress") {
        startMemory()
        RejectedCorrections.clear(latinIME)
        // three times corrected and undone with backspace in one field, typing on after each undo (the path of
        // "Rückgängig gemachte Korrekturen merken"; that switch is off here: the memory counts on its own);
        // that the engine then keeps it: SuggestTest
        setText("")
        repeat(3) { round ->
            chainInput("krass")
            getAutocorrectedWithSpaceAfter("kraft", "krass")
            assertTrue(text.endsWith("kraft "), text)
            functionalKeyPress(KeyCode.DELETE)
            assertTrue(text.endsWith("krass"), text)
            // review M3: the same undo reported a second time at the same place (as the field checkpoint of
            // stage 49 does) counts nothing
            val at = text.length - "krass".length
            RejectedCorrections.remember(latinIME, "krass", "kraft", settingsValues, at)
            assertTrue(helium314.keyboard.agent.Memory.candidates(latinIME).none { it.first == "krass" && it.second > round },
                "counted only when the next word comes")
            chainInput(" gut ")
            RejectedCorrections.remember(latinIME, "krass", "kraft", settingsValues, at)
            if (round < 2) {
                assertTrue(helium314.keyboard.agent.Memory.ownWords(latinIME).isEmpty(), "round $round")
                assertEquals(listOf("krass" to round + 1), helium314.keyboard.agent.Memory.candidates(latinIME), "once per undo")
            }
        }
        assertEquals(listOf("krass"), helium314.keyboard.agent.Memory.ownWords(latinIME))
        assertFalse(RejectedCorrections.contains(latinIME, "krass", "kraft"), "the pair memory has its own switch")
        // its start offers it, as a completion, never as the automatic correction
        setText("")
        chainInput("kra")
        updateSuggestions()
        assertTrue("krass" in suggestedWordList(), suggestedWordList().toString())
        val own = (0 until inputLogic.mSuggestedWords.size()).map { inputLogic.mSuggestedWords.getInfo(it) }.first { it.mWord == "krass" }
        assertTrue(own.isKindOf(SuggestedWordInfo.KIND_COMPLETION), "a completion; that it never becomes the correction: SuggestTest")
        // removed on the page: not offered any more
        assertTrue(helium314.keyboard.agent.Memory.removeOwnWord(latinIME, "krass"))
        setText("")
        chainInput("kra")
        updateSuggestions()
        assertFalse("krass" in suggestedWordList())
    }

    @Test fun anUndoneCorrectionTheOwnerThenChangesDoesNotCount() = withSimilarWords("kraft", "kress") {
        startMemory()
        setText("")
        repeat(3) {
            chainInput("krass")
            getAutocorrectedWithSpaceAfter("kraft", "krass")
            functionalKeyPress(KeyCode.DELETE)
            assertTrue(text.endsWith("krass"), text)
            // the owner corrects the word right after the undo: it did not stay as typed
            repeat(5) { functionalKeyPress(KeyCode.DELETE) }
            chainInput("kress ")
        }
        assertTrue(helium314.keyboard.agent.Memory.candidates(latinIME).none { it.first == "krass" })
        assertTrue(helium314.keyboard.agent.Memory.ownWords(latinIME).isEmpty())
    }

    @Test fun anUndoCountsOnlyAtItsPlaceWithAKnownCursorAndWithPersonalizedSuggestions() {
        startMemory()
        val memory = helium314.keyboard.agent.Memory
        fun undoThenType(at: Int) {
            setText("das krass")
            RejectedCorrections.remember(latinIME, "krass", "kraft", settingsValues, at)
            chainInput(" gut ")
        }
        // second review: another place (the same word somewhere else) and no known place count nothing
        undoThenType(5)
        undoThenType(-1)
        RejectedCorrections.remember(latinIME, "krass", "kraft", settingsValues) // a path without a place
        chainInput("und ")
        assertTrue(memory.candidates(latinIME).none { it.first == "krass" }, memory.candidates(latinIME).toString())
        // exactly where the typed word was put back
        undoThenType(4)
        assertEquals(listOf("krass" to 1), memory.candidates(latinIME))
        // without "Personalisierte Vorschläge" nothing is counted (its switch-off clears the memory)
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
        reloadSettings()
        assertFalse(memory.mayLearn(latinIME, settingsValues, EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }))
        undoThenType(4)
        assertEquals(listOf("krass" to 1), memory.candidates(latinIME))
    }

    @Test fun theFieldEndingWritesWhatWasLearnedAtOnce() {
        startMemory()
        helium314.keyboard.agent.Memory.dropBackgroundWritesForTest()
        setText("")
        typeSentences(3, "wir sehen uns morgen")
        latinIME.onFinishInputView(true)
        assertTrue(helium314.keyboard.agent.Memory.stored(latinIME).orEmpty().contains("wir sehen uns"),
            "written on the calling thread when the field ends (second review)")
    }

    @Test fun slangCommittedAsTypedThreeTimesBecomesOwn() = withSimilarWords("kraft", "kress") {
        startMemory()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        setText("")
        fun typeWord(word: String) { chainInput(word); updateSuggestions(); chainInput(" ") }
        repeat(2) { typeWord("krass") }
        assertTrue(helium314.keyboard.agent.Memory.ownWords(latinIME).isEmpty())
        typeWord("krass")
        assertEquals(listOf("krass"), helium314.keyboard.agent.Memory.ownWords(latinIME))
        // a word a main dictionary knows never becomes own
        setText("")
        repeat(4) { typeWord("kraft") }
        assertEquals(listOf("krass"), helium314.keyboard.agent.Memory.ownWords(latinIME))
    }

    /**
     * Types [short] after [prefix], lets the strip see it (the suggestion thread reports whether a main
     * dictionary knows it; [known] simulates that report), deletes it with the space and types [expansion]
     * in its place.
     */
    private fun expandByHand(prefix: String, short: String, expansion: String, known: Boolean? = null) {
        chainInput(prefix + short)
        if (known == null) updateSuggestions() else helium314.keyboard.agent.Memory.onTyped(short, known)
        chainInput(" ")
        repeat(short.length + 1) { functionalKeyPress(KeyCode.DELETE) } // the space and the letters
        assertTrue(text.endsWith(prefix), text)
        chainInput("$expansion gut. ")
    }

    @Test fun abbreviationExpandedTwiceIsRememberedOnATapAndOnlyATapReplacesIt() {
        startMemory()
        setText("")
        repeat(2) { expandByHand("das ist ", "vlt", "vielleicht") }
        assertEquals(ShortcutBook.State.READY, helium314.keyboard.agent.Memory.offers(latinIME).single().state)
        setText("Das ")
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        val row = memoryChips()!!
        val offer = chipTexts(row).single { it.contains("vlt") }
        assertTrue(offer.contains("vielleicht"), offer)
        assertEquals("Das ", getTextFromConnection(), "the offer changes no text")
        tapChip(row, offer)
        assertEquals("Das ", getTextFromConnection())
        assertEquals(ShortcutBook.State.CREATED, helium314.keyboard.agent.Memory.offers(latinIME).single().state)
        // offered once: not again in the strip
        setText("Noch ")
        assertFalse(chipTexts(memoryChips()).any { it.contains("vlt") })

        // review M1: never applied by itself, also with the shortcut setting of the autocorrection on (default)
        assertTrue(latinIME.prefs().getBoolean(Settings.PREF_AUTOCORRECT_SHORTCUTS, helium314.keyboard.latin.settings.Defaults.PREF_AUTOCORRECT_SHORTCUTS))
        setText("")
        chainInput("das ist vlt ")
        assertEquals("das ist vlt ", text, "the space keeps the abbreviation")
        // after it, the expansion is a chip; the tap replaces exactly that one word
        val expand = memoryChips()!!
        assertEquals("vlt → vielleicht", chipTexts(expand).first())
        assertEquals("das ist vlt ", getTextFromConnection())
        tapChip(expand, "vlt → vielleicht")
        assertEquals("das ist vielleicht ", getTextFromConnection())
        tapChip(expand, "vlt → vielleicht")
        assertEquals("das ist vielleicht ", getTextFromConnection(), "once")
        // at the sentence start with a capital
        setText("Vlt ")
        tapChip(memoryChips()!!, "Vlt → Vielleicht")
        assertEquals("Vielleicht ", getTextFromConnection())
        // only a whole word, and only while the text is unchanged
        setText("xvlt ")
        assertFalse(chipTexts(memoryChips()).any { it.contains("→") })
        setText("das ist vlt ")
        val stale = memoryChips()!!
        chainInput("x")
        tapChip(stale, "vlt → vielleicht")
        assertEquals("das ist vlt x", getTextFromConnection())
        // discarded on the page: no chip any more
        helium314.keyboard.agent.Memory.removeOffer(latinIME, helium314.keyboard.agent.Memory.offers(latinIME).single())
        setText("das ist vlt ")
        assertFalse(chipTexts(memoryChips()).any { it.contains("→") })
    }

    @Test fun continuedWordsAndDictionaryWordsAreNoAbbreviations() {
        startMemory()
        setText("")
        // review M2: "Haus" continued to "Hausaufgaben" in place is no abbreviation (a new field each time:
        // the test connection reads 100 characters at most)
        // (second review: rejected because "haus" is a word of a main dictionary)
        repeat(2) { setText(""); expandByHand("ich mache ", "haus", "hausaufgaben", known = true) }
        // a short form a main dictionary knows is no abbreviation either ("das" -> "dein alter Schatz")
        repeat(2) { setText(""); expandByHand("bis ", "das", "dein alter Schatz", known = true) }
        assertTrue(helium314.keyboard.agent.Memory.offers(latinIME).isEmpty(), helium314.keyboard.agent.Memory.offers(latinIME).toString())
        // the same expansion of a form no main dictionary knows is offered
        repeat(2) { setText(""); expandByHand("bis ", "das", "dein alter Schatz", known = false) }
        assertEquals(listOf("das"), helium314.keyboard.agent.Memory.offers(latinIME).map { it.short })
    }

    @Test fun aRememberedExpansionKeepsItsOwnCaseOrFollowsTheTypedShortForm() {
        startMemory()
        val memory = helium314.keyboard.agent.Memory
        // second review: a short form that is no word may start its expansion; a noun after a lower-case short form
        // (each in a new field as the keyboard sees one: the test's setText starts no field for the memory)
        fun newField() { setText(""); memory.onFieldChanged(latinIME) }
        repeat(2) { newField(); expandByHand("ruf mich am ", "tel", "Telefon", known = false) }
        // recorded only at sentence starts, after a capitalised short form
        repeat(2) { newField(); expandByHand("Danke. ", "Mfg", "Mit freundlichen Gruessen", known = false) }
        assertEquals(setOf("tel", "mfg"), memory.offers(latinIME).map { it.short }.toSet())
        memory.offers(latinIME).forEach { memory.acceptOffer(latinIME, it) }
        try {
            // a dictionary knows "telefon" and "mit" in lower case
            realWordsOnly = setOf("telefon", "mit")
            setText("mein tel ")
            assertEquals("tel → Telefon", chipTexts(memoryChips()).first { it.contains("→") }, "its own capital stays")
            setText("Tel ")
            assertEquals("Tel → Telefon", chipTexts(memoryChips()).first { it.contains("→") })
            setText("ich sage mfg ")
            tapChip(memoryChips()!!, "mfg → mit freundlichen Gruessen")
            assertEquals("ich sage mit freundlichen Gruessen ", getTextFromConnection(), "lower case mid-sentence")
            setText("Mfg ")
            assertEquals("Mfg → Mit freundlichen Gruessen", chipTexts(memoryChips()).first { it.contains("→") })
            // no dictionary knows the lower-case first word: the stored capital stays
            realWordsOnly = emptySet()
            setText("ich sage mfg ")
            assertEquals("mfg → Mit freundlichen Gruessen", chipTexts(memoryChips()).first { it.contains("→") })
        } finally {
            realWordsOnly = null
        }
    }

    @Test fun anIgnoredAbbreviationOfferIsNotShownAgain() {
        startMemory()
        setText("")
        repeat(2) { expandByHand("das ist ", "vlt", "vielleicht") }
        setText("Das ")
        assertTrue(chipTexts(memoryChips()).any { it.contains("vlt") })
        assertTrue(chipTexts(memoryChips()).any { it.contains("vlt") }, "stays while the cursor stays")
        setText("Noch mehr ")
        assertFalse(chipTexts(memoryChips()).any { it.contains("vlt") })
        assertEquals(ShortcutBook.State.SHOWN, helium314.keyboard.agent.Memory.offers(latinIME).single().state)
    }

    @Test fun memoryLearnsNothingNextToPrivateTextOrInTheKeyboardsOwnFields() {
        startMemory()
        currentInputType = InputType.TYPE_CLASS_TEXT
        // review N2: a vault secret or code inserted as private text: the words right after it are not learned
        typeSentences(8, "wir sehen uns morgen") {
            startField(null)
            reloadSettings()
            latinIME.onPrivateTextInput("Xq7-geheim ")
            handleMessages()
        }
        assertTrue(helium314.keyboard.agent.Memory.phrases(latinIME, 2).isEmpty())
        // the keyboard's own fields ("Meine Daten") say so with privateImeOptions only (P180)
        typeSentences(8, "wir sehen uns morgen") {
            startField(null, privateImeOptions = AgentPreferences.NO_LEARNING_FIELD)
            reloadSettings()
        }
        assertTrue(helium314.keyboard.agent.Memory.phrases(latinIME, 2).isEmpty())
        // even with the settings of another field (P165): the field's own EditorInfo decides
        assertTrue(helium314.keyboard.agent.Memory.isBlocked(latinIME, settingsValues,
            EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; privateImeOptions = AgentPreferences.NO_LEARNING_FIELD }))
        // the same typing in a normal field learns
        typeSentences(3, "wir sehen uns morgen") { startField(null); reloadSettings() }
        assertTrue(helium314.keyboard.agent.Memory.phrases(latinIME, 2).isNotEmpty())
    }

    @Test fun theRestOfAPhraseIsTheOwnersTextNotPrivate() {
        startMemory()
        setText("")
        typeSentences(20)
        setText("Danke. Ich melde mich ")
        latinIME.setNeutralSuggestionStrip()
        handleMessages()
        tapChip(memoryChips()!!, "… sobald ich mehr weiss")
        assertEquals("Danke. Ich melde mich sobald ich mehr weiss", getTextFromConnection())
        // review M4: inserted like a paste, not as private text, so the next typed word is learned as usual
        lastAddedWord = ""
        chainInput(" bescheid ")
        assertEquals("bescheid", lastAddedWord)
    }
    @Test fun fittingSnippetIsAChipThatInsertsAtTheCursor() {
        startMemory(on = false) // snippets work without the memory: they learn nothing
        val defaultSource = helium314.keyboard.agent.commands.SnipCommand.source
        helium314.keyboard.agent.commands.SnipCommand.source = helium314.keyboard.agent.commands.SnipCommand.Source { listOf(
            helium314.keyboard.agent.commands.Snippet("Adresse", "Musterstraße 12, 10115 Berlin"),
            helium314.keyboard.agent.commands.Snippet("Rechnung", "Anbei die Rechnung für den letzten Monat."),
            helium314.keyboard.agent.commands.Snippet("Termin", "Ich bestätige den Termin am {?Datum}."),
        ) }
        try {
            setText("Schick mir deine Adresse ")
            latinIME.setNeutralSuggestionStrip()
            handleMessages()
            val row = memoryChips()!!
            val label = chipTexts(row).single { it.startsWith("📋") }
            assertTrue(label.startsWith("📋 Adresse: Musterstraße"), label)
            assertEquals("Schick mir deine Adresse ", getTextFromConnection())
            tapChip(row, label)
            assertEquals("Schick mir deine Adresse Musterstraße 12, 10115 Berlin", getTextFromConnection())
            tapChip(row, label)
            assertEquals("Schick mir deine Adresse Musterstraße 12, 10115 Berlin", getTextFromConnection(), "once")
            // a snippet with fields goes through @snip: the command is appended, the typed text stays
            setText("ich bestätige den Termin ")
            val fields = memoryChips()!!
            tapChip(fields, chipTexts(fields).single { it.startsWith("📋") })
            assertEquals("ich bestätige den Termin @snip Termin", getTextFromConnection())
            // nothing fits: no chip; switched off: no chip
            setText("wie geht es dir heute ")
            assertFalse(chipTexts(memoryChips()).any { it.startsWith("📋") })
            latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY_SNIPPETS, false) }
            setText("Schick mir deine Adresse ")
            assertFalse(chipTexts(memoryChips()).any { it.startsWith("📋") })
            // a password field: no chip
            latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY_SNIPPETS, true) }
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            setText("Schick mir deine Adresse ")
            assertFalse(chipTexts(memoryChips()).any { it.startsWith("📋") })
        } finally {
            helium314.keyboard.agent.commands.SnipCommand.source = defaultSource
            helium314.keyboard.agent.MemoryChips.forget()
        }
    }

    // should be called before every test, so the same state is guaranteed
    @BeforeTest
    fun reset() {
        // stage 64d: the learning stores write at once here, no write waits on a background thread across a test
        helium314.keyboard.agent.LearningWrites.runInlineForTest()
        // reset input connection & facilitator
        currentScript = ScriptUtils.SCRIPT_LATIN
        ShadowInputMethodService.reset()
        helium314.keyboard.agent.ScreenshotChip.resetForTest()
        helium314.keyboard.agent.SelectionChips.resetForTest()
        helium314.keyboard.agent.LockState.resetForTest()
        helium314.keyboard.agent.EmojiSuggestions.setTableForTest(null) // no emojis unless a test loads the table
        lastAddedWord = ""

        // reset settings
        latinIME.prefs().edit { clear() }

        setText("") // (re)sets selection and composing word
    }

    private fun chainInput(text: String) = text.forEach { input(it.code) }

    private fun input(char: Char) = input(char.code)

    private fun input(codePoint: Int) {
        require(codePoint > 0) { "not a codePoint: $codePoint" }
        val oldBefore = textBeforeCursor
        val oldAfter = textAfterCursor
        val insert = StringUtils.newSingleCodePointString(codePoint)
        val phantomSpaceToInsert = if (spaceState == SpaceState.PHANTOM) " " else ""
        val oldIsAtEnd = !composer.isCursorFrontOrMiddleOfComposingWord

        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(codePoint))
        handleMessages()

        if (!latinIME.prefs().getString(Settings.PREF_SELECTED_SUBTYPE, "")!!.contains("CombiningRules") // check fails if combiner merges symbols
            && !(codePoint == Constants.CODE_SPACE && oldBefore.lastOrNull() == ' ') // check fails when 2 spaces are converted into a period
            && !latinIME.mInputLogic.mSuggestedWords.mWillAutoCorrect // autocorrect obviously creates inconsistencies
            ) {
            if (phantomSpaceToInsert.isEmpty())
                assertEquals(oldBefore + insert, textBeforeCursor)
            else // in some cases autospace might be suppressed
                assert(oldBefore + phantomSpaceToInsert + insert == textBeforeCursor || oldBefore + insert == textBeforeCursor)
        }
        assertEquals(oldAfter, textAfterCursor)
        assertEquals(textBeforeCursor + textAfterCursor, getTextFromConnection())
        if (composer.isComposingWord) // if we're not composing any more cursor is always at the end
            assertEquals(oldIsAtEnd, !composer.isCursorFrontOrMiddleOfComposingWord)
        checkConnectionConsistency()
    }

    private fun functionalKeyPress(keyCode: Int) {
        require(keyCode < 0) { "not a functional key code: $keyCode" }
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, keyCode, 0, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        handleMessages()
        checkConnectionConsistency()
    }

    // almost the same as codePoint input, but calls different latinIME function
    private fun input(insert: String) {
        val oldBefore = textBeforeCursor
        val oldAfter = textAfterCursor
        val phantomSpaceToInsert = if (spaceState == SpaceState.PHANTOM) " " else ""

        latinIME.onTextInput(insert)
        handleMessages()

        if (phantomSpaceToInsert.isEmpty())
            assertEquals(oldBefore + insert, textBeforeCursor)
        else // in some cases autospace might be suppressed
            assert(oldBefore + phantomSpaceToInsert + insert == textBeforeCursor || oldBefore + insert == textBeforeCursor)
        assert(oldBefore + insert == textBeforeCursor || "$oldBefore $insert" == textBeforeCursor)
        assertEquals(oldAfter, textAfterCursor)
        assertEquals(textBeforeCursor + textAfterCursor, getTextFromConnection())
        checkConnectionConsistency()
    }

    private fun getWordAtCursor() = connection.getWordRangeAtCursor(settingsValues.mSpacingAndPunctuations, currentScript)?.mWord

    private fun setCursorPosition(start: Int, end: Int = start, weirdTextField: Boolean = false) {
        val ei = EditorInfo()
        ei.inputType = currentInputType
        ei.initialSelStart = start
        ei.initialSelEnd = end
        // imeOptions should not matter

        // adjust text in inputConnection first, otherwise fixLyingCursorPosition will move cursor
        // to the end of the text
        val fullText = textBeforeCursor + selectedText + textAfterCursor
        assertEquals(fullText, getTextFromConnection())

        // need to update ic before, otherwise when reloading text cache from ic, ric will load wrong text before cursor
        val oldStart = selectionStart
        val oldEnd = selectionEnd
        selectionStart = start
        selectionEnd = end
        assertEquals(fullText, textBeforeCursor + selectedText + textAfterCursor)

        latinIME.onUpdateSelection(oldStart, oldEnd, start, end, composingStart, composingEnd)
        handleMessages()

        if (weirdTextField) {
            latinIME.mHandler.onStartInput(ei, true) // essentially does nothing
            latinIME.mHandler.onStartInputView(ei, true) // does the thing
            handleMessages()
        }

        assertEquals(fullText, getTextFromConnection())
        assertEquals(start, selectionStart)
        assertEquals(end, selectionEnd)
        checkConnectionConsistency()
    }

    // assumes we have nothing selected
    private fun getCursorPosition(): Int {
        assertEquals(cursor, connection.expectedSelectionStart)
        assertEquals(cursor, connection.expectedSelectionEnd)
        return cursor
    }

    // just sets the text and starts input so connection it set up correctly
    private fun setText(newText: String) {
        ShadowInputMethodService.text = newText
        selectionStart = newText.length
        selectionEnd = selectionStart
        composingStart = -1
        composingStart = -1

        // we need to start input to notify that something changed
        // restarting is false, so this is seen as a new text field
        val ei = EditorInfo()
        ei.inputType = currentInputType
        latinIME.mHandler.onStartInput(ei, false)
        latinIME.mHandler.onStartInputView(ei, false)
        handleMessages() // this is important so the composing span is set correctly
        installRealWords() // stage 49 tests only
        checkConnectionConsistency()
    }

    // like selecting a suggestion from strip
    private fun pickSuggestion(suggestion: String) {
        val info = SuggestedWordInfo(suggestion, "", 0, 0, null, 0, 0)
        latinIME.pickSuggestionManually(info)
        checkConnectionConsistency()
    }

    // only works when autocorrect is on, separator after word is required
    private fun getAutocorrectedWithSpaceAfter(suggestion: String, typedWord: String?) {
        val info = SuggestedWordInfo(suggestion, "", 0, 0, null, 0, 0)
        val typedInfo = SuggestedWordInfo(typedWord, "", 0, 0, null, 0, 0)
        val sw = SuggestedWords(ArrayList(listOf(typedInfo, info)), null, typedInfo, false, true, false, 0, 0)
        latinIME.mInputLogic.setSuggestedWords(sw) // this prepares for autocorrect
        input(' ')
        checkConnectionConsistency()
    }

    private fun glideTypingInput(word: String) {
        val info = SuggestedWordInfo(word, "", 0, 0, null, 0, 0)
        val sw = SuggestedWords(ArrayList(listOf(info)), null, info, true, false, false, 0, 0)
        latinIME.mInputLogic.onUpdateTailBatchInputCompleted(settingsValues, sw, KeyboardSwitcher.getInstance())
    }

    /**
     * FileProvider caches its roots per authority for the whole JVM, but Robolectric gives each test
     * its own data directory: forget the roots of an earlier test (as in EmojiMixCommandTest).
     */
    private fun forgetFileProviderRoots() {
        androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
            .let { field -> (field.get(null) as MutableMap<*, *>).let { synchronized(it) { it.clear() } } }
    }

    private fun checkConnectionConsistency() {
        // RichInputConnection only has composing text up to cursor, but InputConnection has full composing text
        val expectedConnectionComposingText = if (composingStart == -1 || composingEnd == -1) ""
        else text.substring(composingStart, min(composingEnd, selectionEnd))
        assert(composingText.startsWith(expectedConnectionComposingText))
        // RichInputConnection only returns text up to cursor
        val textBeforeComposingText = if (composingStart == -1) textBeforeCursor else text.substring(0, composingStart)

        println("consistency: $selectionStart, ${connection.expectedSelectionStart}, $selectionEnd, ${connection.expectedSelectionEnd}, $textBeforeComposingText, " +
                "$connectionTextBeforeComposingText, $composingText, $connectionComposingText, $textBeforeCursor, ${connection.getTextBeforeCursor(textBeforeCursor.length, 0)}" +
                ", $textAfterCursor, ${connection.getTextAfterCursor(textAfterCursor.length, 0)}")
        assertEquals(selectionStart, connection.expectedSelectionStart)
        assertEquals(selectionEnd, connection.expectedSelectionEnd)
        assertEquals(textBeforeComposingText, connectionTextBeforeComposingText)
        assertEquals(expectedConnectionComposingText, connectionComposingText)
        assertEquals(textBeforeCursor, connection.getTextBeforeCursor(textBeforeCursor.length, 0).toString())
        assertEquals(textAfterCursor, connection.getTextAfterCursor(textAfterCursor.length, 0).toString())
    }

    private fun getTextFromConnection() =
        connection.getTextBeforeCursor(100, 0).toString() + (connection.getSelectedText(0) ?: "") + connection.getTextAfterCursor(100, 0)

    private fun setInputType(inputType: Int) {
        // set text to actually apply input type
        currentInputType = inputType
        setText(text)
    }

    // always need to handle messages for proper simulation
    private fun handleMessages() {
        while (messages.isNotEmpty()) {
            dispatch(messages.first())
            messages.removeAt(0)
        }
        while (delayedMessages.isNotEmpty()) {
            val msg = delayedMessages.first()
            if (msg.what != 2) // MSG_UPDATE_SUGGESTION_STRIP, we want to ignore it because it's irrelevant and has a 500 ms timeout
                latinIME.mHandler.handleMessage(delayedMessages.first())
            delayedMessages.removeAt(0)
            // delayed messages may post further messages, handle before next delayed message
            while (messages.isNotEmpty()) {
                dispatch(messages.first())
                messages.removeAt(0)
            }
        }
        assertEquals(0, messages.size)
        assertEquals(0, delayedMessages.size)
    }

    // ------------------------------------------------------------------ stages 104/105: corrections of the sentence afterwards

    /** The German words of the sentences below, as the main dictionary of the real facilitator (no "hause" in lower case). */
    private val retroWords = mapOf("de" to WordLists.of(
        "mir:125", "gehen:141", "geht:150", "es:190", "gut:170", "ich:139", "haben:167", "habe:146", "hat:175", "das:195", "nicht:180",
        "gewusst:110", "er:180", "ein:194", "einen:181", "Gefallen:120", "getan:120", "bin:160", "Zeit:157", "gestern:140",
        "wieder:150", "zu:190", "Hause:117", "ihr:150", "seit:170", "seid:85", "schon:170", "da:170", "machen:150", "macht:150",
        "kein:149", "keinen:144", "Sinn:117", "mehr:170", "war:170", "mit:190", "der:200", "Polen:129", "Polizei:122", "glaube:130",
        "dass:179", "kommt:150", "weiß:150", "kommst:120", "du:180", "morgen:150", "komme:140", "sie:190", "Digga:0", "was:190",
        "ab:150", "vorbei:120", "wir:180", "dann:180", "die:200", "anderen:150", "Ende:140", "gehen:141",
    ))
    /**
     * The real facilitator with [retroWords], German, autocorrection in a text field. The lexicon is read before (on the
     * device the first word end reads it on the suggestion thread); the check runs inside each key, as on the device.
     */
    private fun withRetro(body: () -> Unit) {
        assertNotNull(helium314.keyboard.agent.RetroCorrections.lexicon(latinIME), "the bundled lexicon can be read")
        RejectedCorrections.clear(latinIME)
        try {
            withLanguages(retroWords, germanSubtype) { body() }
        } finally {
            RejectedCorrections.clear(latinIME)
        }
    }

    /**
     * Like [retroType], but the editor reports every selection change late, as a busy app does: the report of a key
     * (from the cursor it reported before to the cursor after the key, with its composing span) reaches the keyboard only
     * after the next key (emulator runs 45794233933 and 45799645646: "eein", "nnicht" after a correction that shortened the text).
     */
    private fun retroTypeWithLateReports(keys: String) {
        var reported = cursor
        var pending: IntArray? = null
        for (c in keys) {
            latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(c.code))
            handleMessages()
            pending?.let { latinIME.onUpdateSelection(it[0], it[0], it[1], it[1], it[2], it[3]); handleMessages() }
            pending = intArrayOf(reported, cursor, ShadowInputMethodService.composingStart, ShadowInputMethodService.composingEnd)
            reported = cursor
        }
        pending?.let { latinIME.onUpdateSelection(it[0], it[0], it[1], it[1], it[2], it[3]); handleMessages() }
    }

    /** Key by key through LatinIME.onEvent, as a finger types; "⌫" is Backspace. */
    private fun retroType(keys: String) {
        for (c in keys) {
            if (c == '⌫') functionalKeyPress(KeyCode.DELETE)
            else { latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(c.code)); handleMessages() }
        }
    }

    private fun retroTyped(keys: String): String { setText(""); retroType(keys); return text }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 the owner's examples typed key by key`() = withRetro {
        assertEquals("Mir geht es gut ", retroTyped("Mir gehen es gut "))
        assertEquals("Ich habe das nicht gewusst ", retroTyped("Ich haben das nicht gewusst "))
        // "einen" stays open: "ein Gefallen" is a grammatical neuter accusative (docs/NACHKORREKTUR-KONZEPT.md)
        assertEquals("Er hat mir ein Gefallen getan ", retroTyped("Er habe mir ein Gefallen getan "))
        // "seit" stays open: "Zeit" is a possible noun there
        assertEquals("Ich bin Zeit gestern wieder zu Hause.", retroTyped("Ich bin Zeit gestern wieder zu hause."))
        assertEquals("Ihr seid schon da ", retroTyped("Ihr seit schon da "))
        // "keinen" stays open ("Das macht kein Mensch" is right); the verb once the sentence is over
        assertEquals("Das macht kein Sinn.", retroTyped("Das machen kein Sinn."))
        assertEquals("Ich war mit der Polizei ", retroTyped("Ich war mit der Polen Zeit "))
        // the same rules on other words, no list of the examples
        assertEquals("Wir gehen dann ", retroTyped("Wir geht dann "))
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 correct sentences, slang and other languages stay`() = withRetro {
        for (sentence in listOf("Sie haben das ", "Mir geht es gut ", "Dann machen es die anderen ", "Digga was geht ab ",
                "I have no idea what das ist ", "Ich habe das nicht gewusst ")) assertEquals(sentence, retroTyped(sentence))
    }

    /**
     * Stage 126 (second review): a word of another language left standing twice may still be a mistyped article, but one the owner
     * kept against a correction is taught and stays, also after the rejection of that one pair has faded.
     */
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 126 a foreign word kept against a correction is no mistyped article`() {
        assertNotNull(helium314.keyboard.agent.RetroCorrections.lexicon(latinIME), "the bundled lexicon can be read")
        RejectedCorrections.clear(latinIME)
        val foreign = helium314.keyboard.agent.ForeignWords
        val lists = mapOf("de" to WordLists.of("wo:180", "ist:195", "das:195", "der:200", "Handy:140", "neu:150", "und:200", "da:170"),
            "en" to WordLists.of("dad:150", "house"))
        try {
            withLanguages(lists, germanSubtype, englishSubtype) {
                // left standing twice: remembered, but no proof
                for (i in 1..2) { newField(); typeWord("dad"); typeWord("ist") }
                assertEquals(listOf(Triple("de", "dad", "en")), foreignWords())
                assertFalse(foreign.isKept(latinIME, settingsValues, "de", "dad"))
                newField()
                retroType("wo ist dad Handy ")
                assertEquals("wo ist das Handy ", text)
                // the owner takes it back: taught from now on, and the stored form keeps it
                functionalKeyPress(KeyCode.DELETE)
                assertEquals("wo ist dad Handy ", text)
                typeWord("da")
                assertTrue(foreign.isKept(latinIME, settingsValues, "de", "dad"))
                foreign.resetForTest()
                assertTrue(foreign.isKept(latinIME, settingsValues, "de", "dad"))
                RejectedCorrections.clear(latinIME) // as after two months
                newField()
                retroType("wo ist dad Handy ")
                assertEquals("wo ist dad Handy ", text)
            }
        } finally {
            RejectedCorrections.clear(latinIME)
        }
    }

    /** Stage 126 (third review): only a word taken back is taught, not a mark behind it nor the same slip typed into the emptied field. */
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 126 what does not teach a foreign word`() {
        assertNotNull(helium314.keyboard.agent.RetroCorrections.lexicon(latinIME), "the bundled lexicon can be read")
        RejectedCorrections.clear(latinIME)
        val foreign = helium314.keyboard.agent.ForeignWords
        val lists = mapOf("de" to WordLists.of("wo:180", "ist:195", "das:195", "der:200", "Handy:140", "ich:190", "glaube:150", "dir:180", "auch:190", "da:170"),
            "en" to WordLists.of("dad:150", "house"))
        try {
            withLanguages(lists, germanSubtype, englishSubtype) {
                currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
                retroType("Ich glaube dir auch dad\n")
                assertEquals("Ich glaube dir auch dad.\n", text)
                retroType("⌫")
                assertEquals("Ich glaube dir auch dad\n", text)
                retroType("da ist ")
                assertFalse(foreign.isKept(latinIME, settingsValues, "de", "dad"), "only the mark was taken back")

                startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
                retroType("Wo ist dad Handy ")
                assertEquals("Wo ist das Handy ", text)
                retroType("da")
                retroType("⌫".repeat(text.length))
                assertEquals("", text)
                retroType("Wo ist dad Handy ")
                assertEquals("Wo ist das Handy ", text)
                retroType("da ist ")
                assertFalse(foreign.isKept(latinIME, settingsValues, "de", "dad"), "the same slip in a new text")

                // the app empties the field itself (a sent message) without starting it again
                ShadowInputMethodService.text = ""
                val old = cursor
                ShadowInputMethodService.selectionStart = 0; ShadowInputMethodService.selectionEnd = 0
                ShadowInputMethodService.composingStart = -1; ShadowInputMethodService.composingEnd = -1
                latinIME.onUpdateSelection(old, old, 0, 0, -1, -1); handleMessages()
                retroType("Wo ist dad Handy ")
                assertEquals("Wo ist das Handy ", text)

                // but changed back by hand inside the text it is taught
                retroType("da") // the first Backspace right after the correction would take it back
                retroType("⌫".repeat("s Handy da".length))
                retroType("d Handy ")
                assertEquals("Wo ist dad Handy ", text)
                retroType("da ist ")
                assertTrue(foreign.isKept(latinIME, settingsValues, "de", "dad"))
            }
        } finally {
            RejectedCorrections.clear(latinIME)
        }
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 Backspace right after takes the correction back and it does not come again`() = withRetro {
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        retroType("⌫")
        assertEquals("Ich haben das ", text)
        assertEquals(text.length, cursor)
        assertTrue((RejectedCorrections.weights(latinIME, "haben", "habe")?.rejected ?: 0.0) > 0.99, "one rejection (faded by the test's seconds)")
        retroType("nicht ")
        assertEquals("Ich haben das nicht ", text)
        // the second Backspace deletes as usual
        retroType("⌫")
        assertEquals("Ich haben das nicht", text)
    }

    // review of 104/105 (N1): a cursor moved away and back ends the chance to take the correction back
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 after a cursor move Backspace deletes as usual`() = withRetro {
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        setCursorPosition(3)
        setCursorPosition(text.length)
        retroType("⌫")
        assertEquals("Ich habe das", text)
    }

    // review N3: the undo chip of a sentence edit takes it back right after, ends with a cursor move or a space bar
    // swipe, and never sends its Backspace elsewhere
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `sentence edit undo chip takes it back only right after`() = withRetro {
        val undo = helium314.keyboard.agent.CorrectionUndoChip
        fun chip() = chipsOf(undo.createChipView(latinIME, android.widget.FrameLayout(latinIME))).singleOrNull()
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        chip()!!.performClick()
        handleMessages()
        assertEquals("Ich haben das ", text)

        RejectedCorrections.clear(latinIME)
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        val shown = chip()!!
        setCursorPosition(3)
        assertNull(chip(), "no chip after the cursor moved")
        shown.performClick()
        handleMessages()
        assertEquals("Ich habe das ", text)
        assertEquals(3, cursor)

        RejectedCorrections.clear(latinIME)
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        val beforeSwipe = chip()!!
        spaceSwipe(-2)
        spaceSwipe(2)
        assertEquals(text.length, cursor)
        assertNull(chip(), "no chip after a space bar swipe")
        beforeSwipe.performClick()
        handleMessages()
        assertEquals("Ich habe das ", text)

        // stage 126 (review): Shift and the symbol key leave the chip on the bar, so it and Backspace must still work
        for (key in listOf(KeyCode.SHIFT, KeyCode.SYMBOL_ALPHA)) {
            RejectedCorrections.clear(latinIME)
            assertEquals("Ich habe das ", retroTyped("Ich haben das "))
            functionalKeyPress(key)
            chip()!!.performClick()
            handleMessages()
            assertEquals("Ich haben das ", text, "after key $key")
            functionalKeyPress(key)
        }
        undo.clear()
    }

    // re-review of 104/105: the keyboard's own cursor move (space bar swipe) ends it as well
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 after a space bar swipe Backspace deletes as usual`() = withRetro {
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        spaceSwipe(-2)
        spaceSwipe(2)
        assertEquals(text.length, cursor)
        retroType("⌫")
        assertEquals("Ich habe das", text)
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 the keyboard's Undo right after takes the correction back instead of the app`() = withRetro {
        assertEquals("Ihr seid schon ", retroTyped("Ihr seit schon "))
        ShadowInputMethodService.keyDownCodes.clear()
        functionalKeyPress(KeyCode.UNDO)
        assertEquals("Ihr seit schon ", text)
        assertTrue(ShadowInputMethodService.keyDownCodes.isEmpty(), "no Ctrl+Z to the app")
        // taken back once, the pair stays as typed in this field
        retroType("da ")
        assertEquals("Ihr seit schon da ", text)
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 typing on is never touched, the next word end checks again`() = withRetro {
        setText("")
        // "Ich haben" alone is not yet evidence; the word typed after it is never changed while it is typed
        retroType("Ich haben d")
        assertEquals("Ich haben d", text)
        retroType("as ")
        assertEquals("Ich habe das ", text)
        assertEquals(text.length, cursor)
    }

    // emulator runs 45794233933/45799645646: "er habe mir ein" became "er hat mir eein", "ich haben das nicht" "… nnicht"
    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 a shortening correction with late editor reports doubles no letter`() = withRetro {
        setText("")
        retroTypeWithLateReports("Er habe mir ein Gefallen getan ")
        assertEquals("Er hat mir ein Gefallen getan ", text)
        setText("")
        retroTypeWithLateReports("Ich haben das nicht gewusst ")
        assertEquals("Ich habe das nicht gewusst ", text)
        assertEquals(text.length, cursor)
        // and the correction can still be taken back right after it
        setText("")
        retroTypeWithLateReports("Ich haben das ")
        retroType("⌫")
        assertEquals("Ich haben das ", text)
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 nothing is replaced when the editor shows another text than the keyboard knows`() = withRetro {
        setText("")
        retroType("Ich haben ")
        // the app changes the text behind the keyboard's back (same length, no report yet)
        ShadowInputMethodService.text = "Ich habxn "
        retroType("das ")
        assertEquals("Ich habxn das ", text, "the check saw \"Ich haben das\" in its cache, the editor refused the old text")
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 with the cursor in the middle only the text before it changes`() = withRetro {
        setText("Ende")
        setCursorPosition(0)
        retroType("Ich haben das ")
        assertEquals("Ich habe das Ende", text)
        assertEquals("Ich habe das ".length, cursor)
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 a word changed back by hand is not corrected again`() = withRetro {
        assertEquals("Ich habe das ", retroTyped("Ich haben das "))
        // the owner puts "haben" back himself (cursor after "habe", type "n", back to the end)
        setCursorPosition(8)
        retroType("n")
        setCursorPosition(text.length)
        retroType("nicht ")
        assertEquals("Ich haben das nicht ", text)
        assertTrue((RejectedCorrections.weights(latinIME, "haben", "habe")?.rejected ?: 0.0) > 0.99, "one rejection (faded by the test's seconds)")
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 104 never in password, no-learning or locked fields, nor switched off`() = withRetro {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertEquals("Ich haben das ", retroTyped("Ich haben das "))
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        startField(null, imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        retroType("Ich haben das ")
        assertEquals("Ich haben das ", text)
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_RETRO_REPAIR, false) }
        reloadSettings()
        startField(null)
        retroType("Ich haben das ")
        assertEquals("Ich haben das ", text)
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_RETRO_REPAIR, true) }
        reloadSettings()
        val keyguard = latinIME.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
        org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(true)
        helium314.keyboard.agent.LockState.resetForTest()
        try {
            startField(null)
            retroType("Ich haben das ")
            assertEquals("Ich haben das ", text)
        } finally {
            org.robolectric.Shadows.shadowOf(keyguard).setIsDeviceLocked(false)
            helium314.keyboard.agent.LockState.resetForTest()
        }
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 105 the mark at the end of a line, the comma, and both with stage 104 in one undo`() = withRetro {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        retroType("Ich komme morgen vorbei\n")
        assertEquals("Ich komme morgen vorbei.\n", text)
        startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        retroType("Kommst du morgen\n")
        assertEquals("Kommst du morgen?\n", text)
        startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        retroType("Ich glaube das er kommt\n")
        assertEquals("Ich glaube, dass er kommt.\n", text)
        retroType("⌫")
        assertEquals("Ich glaube das er kommt\n", text, "one Backspace takes all three changes back")
        retroType("Ich weiß dass er kommt.")
        assertEquals("Ich glaube das er kommt\nIch weiß, dass er kommt.", text)
    }

    @Test @org.robolectric.annotation.Config(shadows = [ShadowWordListDictionaries::class])
    fun `stage 105 no mark when sending from a one-line field and none twice`() = withRetro {
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        startField(null, imeOptions = EditorInfo.IME_ACTION_SEND)
        retroType("Ich komme morgen vorbei\n")
        assertEquals("Ich komme morgen vorbei", text)
        // the shadow editor keeps the composing span of a field after its action: a new field starts without one
        ShadowInputMethodService.composingStart = -1
        ShadowInputMethodService.composingEnd = -1
        currentInputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        retroType("Ich komme morgen vorbei.\n")
        assertEquals("Ich komme morgen vorbei.\n", text)
        startField(null, imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        retroType("- Milch kaufen\n")
        assertEquals("- Milch kaufen\n", text)
    }

    /** Messages of the suggestion thread run there only in [withSimilarWords] (stage 48), as before otherwise. */
    private fun dispatch(message: Message) {
        val target = message.target
        if (suggestionThread && target != null && target !== latinIME.mHandler) target.dispatchMessage(message)
        else latinIME.mHandler.handleMessage(message)
    }

}

private var currentScript = ScriptUtils.SCRIPT_LATIN
private var rigClock = 50_000L // stage 87: the virtual time of the last touch rig
private var testKeyboard: helium314.keyboard.keyboard.Keyboard? = null
private val messages = java.util.Collections.synchronizedList(mutableListOf<Message>()) // for latinIME / ShadowInputMethodService
private val delayedMessages = java.util.Collections.synchronizedList(mutableListOf<Message>()) // for latinIME / ShadowInputMethodService

// Shadows are handled by Robolectric. @Implementation overrides built-in functionality.
// This is used for avoiding crashes (LocaleManagerCompat, InputMethodManager, KeyboardSwitcher)
// and for simulating system stuff (InputMethodService for controlling the InputConnection, which
// more or less is the contents of the text field), and for setting the current script in
// KeyboardSwitcher without having to care about InputMethodSubtypes

@Implements(Handler::class)
class ShadowHandler {
    @Implementation
    fun sendMessage(message: Message): Boolean {
        messages.add(message)
        return true
    }
    @Implementation
    fun sendMessageDelayed(message: Message, delay: Long): Boolean {
        delayedMessages.add(message)
        return true
    }
}

@Implements(KeyboardSwitcher::class)
class ShadowKeyboardSwitcher {
    @Implementation
    // basically only needed for null check
    fun getMainKeyboardView(): MainKeyboardView = Mockito.mock(MainKeyboardView::class.java)
    @Implementation
    // only affects view
    fun setKeyboard(keyboardId: Int, toggleState: KeyboardSwitcher.KeyboardSwitchState) = Unit
    @Implementation
    // only affects view
    fun setOneHandedModeEnabled(enabled: Boolean, force: Boolean) = Unit
    @Implementation
    fun getCurrentKeyboardScript() = currentScript
    @org.robolectric.annotation.RealObject
    private lateinit var real: KeyboardSwitcher
    @Implementation
    // the stand-in keyboard of stage 48 tests, otherwise as the real method
    fun getKeyboard(): helium314.keyboard.keyboard.Keyboard? = testKeyboard
        ?: (KeyboardSwitcher::class.java.getDeclaredField("mKeyboardView").apply { isAccessible = true }.get(real) as MainKeyboardView?)?.keyboard
}

@Implements(DictionaryFacilitatorImpl::class)
class ShadowFacilitator2 {
    @Implementation
    fun addToUserHistory(suggestion: String, wasAutoCapitalized: Boolean,
                         ngramContext: NgramContext, timeStampInSeconds: Long,
                         blockPotentiallyOffensive: Boolean) {
        lastAddedWord = suggestion
    }
    companion object {
        var lastAddedWord = ""
    }
}
