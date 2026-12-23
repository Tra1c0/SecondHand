// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionSupport
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodSubtype
import android.widget.Button
import android.widget.TextView
import dev.agentkeyboard.core.DenialReason
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.InputView
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodManager
import helium314.keyboard.latin.TypingRig
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestion
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowSpeechRecognizer
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Stage 135 (owner: "Zudem geht das Mikrofon nicht mehr"): the dictation from the key to the text in the field, with the real
 * keyboard service, the owner's layouts (German and Spanish have no region), a field that reports its cursor like an app, and
 * a recognizer that answers like the one of a phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class, ShadowProximityInfo::class, ShadowSpeechDownload::class])
class DictationFlowTest {
    private val ime = Robolectric.setupService(LatinIME::class.java)
    private val rig = TypingRig(ime)
    private val page: DictationView get() = KeyboardSwitcher.getInstance().mainKeyboardView!!.rootView.findViewById(R.id.agent_dictation_page)
    private val field get() = ShadowInputMethodService.text

    @Before fun setUp() {
        ShadowSpeechRecognizer.reset()
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        ShadowSpeechDownload.reset()
        shadowOf(ime.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        rig.setUp()
        rig.known = rig.known + setOf("hallo", "ich", "bin", "haus")
        layout("de")
    }

    @After fun tearDown() {
        ime.agentEditorController.close()
        ShadowSpeechRecognizer.reset()
        ShadowInputMethodManager2.voiceKeyboards = emptyMap()
        ShadowInputMethodService.reset()
        ime.prefs().edit().clear().commit()
    }

    private fun layout(tag: String) {
        val subtype = SubtypeSettings.getResourceSubtypesForLocale(tag.constructLocale()).first()
        SubtypeSettings.addEnabledSubtype(ime.prefs(), subtype)
        ime.switchToSubtype(subtype)
        field("")
        assertEquals(tag, Settings.getValues().mLocale.toLanguageTag())
    }

    private fun field(text: String, cursor: Int = text.length, inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT) {
        rig.startField(text, inputType = inputType)
        told = listOf(text.length, text.length, -1, -1)
        if (cursor != text.length) moveCursor(cursor)
    }

    private var told = listOf(0, 0, -1, -1)
    private fun state() = listOf(ShadowInputMethodService.selectionStart, ShadowInputMethodService.selectionEnd,
        ShadowInputMethodService.composingStart, ShadowInputMethodService.composingEnd)

    /** The app tells the keyboard the cursor and the composing word of the field, as a text field does after a change. */
    private fun report(now: List<Int> = state()) {
        if (now != told) {
            val old = told
            told = now
            ime.onUpdateSelection(old[0], old[1], now[0], now[1], now[2], now[3])
        }
        rig.idle()
    }

    private fun moveCursor(to: Int) {
        ShadowInputMethodService.selectionStart = to
        ShadowInputMethodService.selectionEnd = to
        report()
        report() // the keyboard may take up the word at the cursor
    }

    private fun type(text: String) = text.forEach { rig.tap(it.code); report() }
    private fun microphoneKey() { ime.mKeyboardActionListener.onCodeInput(KeyCode.AGENT_DICTATE, -1, -1, false); rig.idle() }
    /** The key, and the recognizer says that it listens. */
    private fun microphone() { microphoneKey(); recognizer().triggerOnReadyForSpeech(Bundle()); rig.idle(20) }
    private fun recognizer(): ShadowSpeechRecognizer = shadowOf(assertNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer(), "nobody listens"))
    private fun asked() = recognizer().lastRecognizerIntent?.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)
    private fun words(text: String) = Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) }
    private fun hear(text: String) { recognizer().triggerOnResults(words(text)); rig.idle() }
    private fun text(id: Int) = page.findViewById<TextView>(id).text.toString()
    /** A tap as a finger does it: only on what is shown and can be used, and not in the moment in which it appears. */
    private fun tap(id: Int) {
        rig.idle(400)
        val button = page.findViewById<View>(id)
        assertTrue(page.visibility == View.VISIBLE && button.visibility == View.VISIBLE && button.isEnabled, "to be tapped")
        button.performClick()
        rig.idle()
    }
    private fun insert() = tap(R.id.agent_dictation_insert)
    private fun status() = text(R.id.agent_dictation_status)
    private fun words() = text(R.id.agent_dictation_text)
    private fun offered(id: Int) = page.findViewById<View>(id).visibility == View.VISIBLE
    private val toast get() = page.rootView.findViewById<TextView>(R.id.fakeToast)
    /** What stands in the field after [heard] was put in between [before] and [after]. */
    private fun dictated(before: String, after: String, heard: String, inputType: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT): String {
        field(before + after, before.length, inputType)
        microphone()
        hear(heard)
        insert()
        return field
    }
    private fun assertListening() {
        assertEquals(ime.getString(R.string.agent_dictation_listening), status())
        assertFalse(recognizer().isDestroyed, "the microphone is on")
    }

    // --- the language ---

    @Test fun everyLayoutIsAskedForWithARegion() {
        for ((layout, asked) in listOf("de" to "de-DE", "en-US" to "en-US", "es" to "es-ES")) {
            layout(layout)
            microphone()
            assertListening()
            assertEquals(asked, asked(), layout)
            ime.agentEditorController.close()
        }
    }

    // --- in the middle of a word ---

    @Test fun theMicrophoneGoesOnWhileAWordIsBeingTyped() {
        type("hallo")
        assertEquals("hallo", rig.composing) // still underlined, no space yet
        microphone()
        assertListening()
        assertEquals("hallo", field)
        assertEquals("", rig.composing)
        report() // the app says that the word is no longer being composed
        assertListening()
        recognizer().triggerOnPartialResults(words("wie geht"))
        assertEquals("wie geht", words())
        hear("wie geht es dir")
        insert()
        assertEquals("hallo wie geht es dir", field)
    }

    @Test fun aWordTheUserTappedIntoIsNoObstacle() {
        field("mein haus steht", cursor = 9)
        assertEquals("haus", rig.composing) // the keyboard took the word up again, as it does for corrections
        microphone()
        assertListening()
        report()
        assertListening()
        hear("schönes")
        insert()
        assertEquals("mein haus schönes steht", field)
    }

    @Test fun reportsOfTheLastKeysThatComeLateEndNothing() {
        field("ich ")
        rig.tap('b'.code)
        val first = state()
        rig.tap('i'.code)
        val second = state()
        rig.tap('n'.code)
        val third = state()
        microphone() // the app has not answered any of the three keys yet
        assertListening()
        for (late in listOf(first, second, third, state())) { report(late); assertListening() }
        hear("zu hause")
        insert()
        assertEquals("ich bin zu hause", field)
    }

    @Test fun aCursorTheUserMovesStillEndsTheDictation() {
        field("ich bin zu hause")
        microphone()
        val listening = recognizer()
        rig.idle(3_000)
        moveCursor(3)
        assertEquals(ime.getString(R.string.agent_dictation_stale), words())
        assertTrue(listening.isDestroyed, "the microphone is off")
        listening.triggerOnResults(words("zu spät"))
        assertEquals("ich bin zu hause", field)
        assertFalse(offered(R.id.agent_dictation_insert))
    }

    /** A delete among late reports looks like a cursor the user moved: the field itself knows better. */
    @Test fun lateReportsOfADeletedLetterEndNothing() {
        field("ich ")
        rig.tap('b'.code)
        val first = state()
        rig.tap('i'.code)
        val second = state()
        rig.tap(KeyCode.DELETE)
        val third = state()
        microphone()
        for (late in listOf(first, second, third, state())) { report(late); assertListening() }
        recognizer().triggerOnPartialResults(words("in"))
        assertListening()
    }

    @Test fun theMiddleOfAWordIsNoPlaceForAText() {
        assertEquals("mein haus schönes steht", dictated("mein ha", "us steht", "schönes"))
        assertEquals("das haus steht", dictated("", "haus steht", "das"))
    }

    /** The cursor waits where the user has it: only a text that goes in takes it to the end of the word. */
    @Test fun theCursorStaysWhenNothingIsPutIn() {
        field("ein haustür", cursor = 8)
        microphone()
        report()
        assertEquals(8, ShadowInputMethodService.selectionStart)
        tap(R.id.agent_dictation_cancel)
        assertEquals(8, ShadowInputMethodService.selectionStart)
        type("s")
        assertEquals("ein hausstür", field)
        microphone()
        recognizer().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH)
        rig.idle()
        tap(R.id.agent_dictation_close)
        assertEquals(9, ShadowInputMethodService.selectionStart)
    }

    /** A swiped word waits for the space behind it; taken up again after a dictation it is still replaced and not followed by a pick. */
    @Test fun aSwipedWordTakenUpAgainGetsNoSecondSpace() {
        field("das ist ")
        rig.swipe("haus", "haut")
        report()
        assertEquals("das ist haus", field)
        microphone()
        tap(R.id.agent_dictation_cancel)
        assertEquals("haus", rig.composing)
        ime.pickSuggestionManually(suggestion("haut", 1_200_000))
        assertEquals("das ist haut", field)
        type("so")
        assertEquals("das ist haut so", field)
    }

    /** A page that cannot listen leaves the word as it was: still being typed, with its correction to come. */
    @Test fun theWordGoesOnWhenTheMicrophoneCannotBeUsed() {
        type("hal")
        shadowOf(ime.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        microphoneKey()
        assertEquals(ime.getString(R.string.agent_dictation_permission), words())
        assertEquals("hal", rig.composing)
        shadowOf(ime.application).grantPermissions(Manifest.permission.RECORD_AUDIO)
        tap(R.id.agent_dictation_close)
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(false)
        microphoneKey()
        assertEquals(ime.getString(R.string.agent_dictation_unavailable), words())
        assertEquals("hal", rig.composing)
    }

    @Test fun theWordIsTakenUpAgainWhenNothingWasPutIn() {
        type("hal")
        microphone()
        assertEquals("", rig.composing)
        recognizer().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH)
        rig.idle()
        assertEquals(ime.getString(R.string.agent_dictation_no_speech), words())
        tap(R.id.agent_dictation_help) // once more
        recognizer().triggerOnReadyForSpeech(Bundle())
        assertListening()
        tap(R.id.agent_dictation_cancel)
        assertEquals(View.GONE, page.visibility) // straight back to the keys
        assertTrue(recognizer().isDestroyed)
        assertEquals("hal", rig.composing)
        type("lo")
        assertEquals("hallo", rig.composing)
    }

    /** The field has just opened: the keyboard would take the word at the cursor up 100 ms later. */
    @Test fun aWordThatWasAboutToBeTakenUpIsNotForgotten() {
        ShadowInputMethodService.text = "hallo"
        ShadowInputMethodService.selectionStart = 5
        ShadowInputMethodService.selectionEnd = 5
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; initialSelStart = 5; initialSelEnd = 5 }
        ime.onStartInput(info, false)
        ime.onStartInputView(info, false)
        microphone()
        assertListening()
        assertEquals("", rig.composing)
        tap(R.id.agent_dictation_close)
        assertEquals("hallo", rig.composing)
    }

    /** An app that rebuilds its field does not answer for a moment, and the keyboard loses the cursor. */
    @Test fun aCursorTheKeyboardHasLostIsNoObstacle() {
        field("ich bin zu hause ", cursor = 3)
        ShadowInputMethodService.nullTextBeforeCursor = true
        ShadowInputMethodService.selectionStart = 17
        ShadowInputMethodService.selectionEnd = 17
        ime.onUpdateSelection(3, 3, 17, 17, -1, -1)
        microphone()
        ShadowInputMethodService.nullTextBeforeCursor = false
        rig.idle(2_000)
        recognizer().triggerOnPartialResults(words("wie"))
        assertListening()
        hear("und du")
        insert()
        assertEquals("ich bin zu hause und du", field)
    }

    @Test fun anAppThatTellsNoCursorIsAskedForItsText() {
        field("ich bin")
        ime.onUpdateSelection(7, 7, -1, -1, -1, -1)
        microphone()
        assertListening()
        hear("da")
        insert()
        assertEquals("ich bin da", field)
    }

    /** The word of a gesture is still being worked out when the key is tapped. */
    @Test fun theWordOfAGestureIsWaitedFor() {
        val gate = rig.gestures
        gate.start()
        gate.postTail(gate.generation())
        assertTrue(gate.hasPending())
        ime.mKeyboardActionListener.onCodeInput(KeyCode.AGENT_DICTATE, -1, -1, false)
        assertEquals(View.GONE, page.visibility)
        gate.cancel()
        rig.idle(150)
        recognizer().triggerOnReadyForSpeech(Bundle())
        assertListening()
    }

    // --- what helps ---

    /** The recognizer refuses the language and, asked for them, names the ones it has. */
    private fun refuse(code: Int) {
        recognizer().triggerOnError(code)
        rig.idle(20)
        recognizer().triggerSupportResult(RecognitionSupport.Builder().setInstalledOnDeviceLanguages(listOf("en-US"))
            .setPendingOnDeviceLanguages(emptyList()).setSupportedOnDeviceLanguages(listOf("de-DE", "es-ES")).build())
        rig.idle(20)
    }

    private fun started() = shadowOf(ime.application).nextStartedActivity
    private fun destination(intent: Intent?) = intent?.takeIf { it.component?.className == SettingsActivity::class.java.name }?.getStringExtra(AgentPreferences.OPEN_SETTINGS_DESTINATION)
    private fun waitFor(done: () -> Boolean) = repeat(500) { if (done()) return else { Thread.sleep(10); rig.idle(10) } }

    /** Owner: "Das Mic leitet mich auf diese Seite weiter". One tap on the page, and the settings load the pack in front of the user. */
    @Test fun theMissingPackIsOneTapAway() {
        type("hal")
        microphoneKey()
        refuse(13)
        assertEquals(ime.getString(R.string.agent_dictation_pack_missing, "German"), words())
        assertEquals("Asked: de-DE · code 13 · on the phone: en-US", text(R.id.agent_dictation_detail))
        assertTrue(recognizer().isDestroyed, "the microphone is off")
        assertEquals(null, started())
        tap(R.id.agent_dictation_help)
        assertEquals(View.GONE, page.visibility)
        assertEquals("area_ai/dictation_pack", destination(started()))
        assertEquals(emptyList(), ShadowSpeechDownload.asked, "the keyboard itself loads nothing")
        var shown = emptyMap<String, SpeechPack>()
        SpeechPacks.open(ime, SpeechLanguage.ofLayouts()) { shown = it } // what the row of the settings does
        rig.idle()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        assertEquals(SpeechPack.State.LOADING, shown["de-DE"]?.state)
        SpeechPacks.close()
        rig.idle(601_000)
    }

    /** It may send the sound away, so it is offered and never opened by itself. */
    @Test fun theVoiceKeyboardOfThePhoneIsOneTapAway() {
        val voice = InputMethodSubtype.InputMethodSubtypeBuilder().setSubtypeLocale("de").setSubtypeMode("voice").build()
        ShadowInputMethodManager2.voiceKeyboards = mapOf(InputMethodInfo("com.voice", "Voice", "Voice", null) to listOf(voice))
        RichInputMethodManager.getInstance().refreshSubtypeCaches()
        waitFor { RichInputMethodManager.getInstance().isShortcutImeReady }
        microphoneKey()
        refuse(13)
        assertTrue(offered(R.id.agent_dictation_note))
        rig.idle(1_000)
        assertEquals(emptyList(), ShadowInputMethodService.switchedTo.toList())
        tap(R.id.agent_dictation_also)
        waitFor { ShadowInputMethodService.switchedTo.isNotEmpty() }
        assertEquals(listOf("com.voice/Voice"), ShadowInputMethodService.switchedTo.toList())
        assertEquals(View.GONE, page.visibility)
        assertEquals(null, started())
        ShadowInputMethodManager2.voiceKeyboards = emptyMap()
        RichInputMethodManager.getInstance().refreshSubtypeCaches()
        waitFor { !RichInputMethodManager.getInstance().isShortcutImeReady }
    }

    @Test fun whatThePhoneHasToAllowIsOneTapAway() {
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(false)
        microphoneKey()
        assertEquals(ime.getString(R.string.agent_dictation_unavailable), words())
        tap(R.id.agent_dictation_help) // no voice keyboard is switched on
        assertEquals(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS, started()?.action)
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        shadowOf(ime.application).denyPermissions(Manifest.permission.RECORD_AUDIO)
        microphoneKey()
        tap(R.id.agent_dictation_help)
        assertEquals("area_ai/dictation_microphone", destination(started()))
    }

    // --- where nothing can be put in ---

    /** Nothing to tap on a page: the keyboard says it and stays. */
    @Test fun aFieldThatTakesNoSpokenTextGetsALineAndNoPage() {
        fun refused(message: Int) {
            microphoneKey()
            assertEquals(View.GONE, page.visibility)
            assertEquals(View.VISIBLE, toast.visibility)
            assertEquals(ime.getString(message), toast.text.toString())
            toast.visibility = View.GONE // it goes by itself, but only in a window
        }
        field("ich bin da")
        ShadowInputMethodService.selectionStart = 4
        ShadowInputMethodService.selectionEnd = 7
        report()
        report() // the word at the old cursor has ended
        refused(R.string.agent_dictation_no_cursor)
        assertEquals("ich bin da", field)
        field("", inputType = InputType.TYPE_CLASS_NUMBER)
        refused(R.string.agent_dictation_no_field)
        ime.prefs().edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true).commit()
        field("")
        refused(R.string.agent_dictation_protected)
        assertEquals(null, ShadowSpeechRecognizer.getLatestSpeechRecognizer(), "nobody has listened")
    }

    /** A field that takes nothing any more, for example because the phone is locked meanwhile: no text goes in, and none to the clipboard. */
    @Test fun aFieldThatIsClosedMeanwhileGetsNothing() {
        val clipboard = ime.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        for (step in listOf(R.id.agent_dictation_insert, R.id.agent_dictation_copy)) {
            field("ich ")
            microphone()
            hear("guten Morgen")
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", "vorher"))
            ime.prefs().edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true).commit()
            tap(step)
            assertEquals("ich ", field)
            assertEquals("vorher", clipboard.primaryClip!!.getItemAt(0).text.toString())
            assertEquals(ime.getString(DictationProblem.messageOf(DenialReason.STALE_CONTEXT)), words(), "and the text is gone from the page")
            ime.prefs().edit().putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false).commit()
            ime.agentEditorController.close()
        }
    }

    /** The volume keys belong to the phone: music can be turned down while speaking. */
    @Test fun theVolumeKeysLeaveThePageOpen() {
        microphone()
        for (key in listOf(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_MUTE)) {
            assertFalse(ime.onKeyDown(key, KeyEvent(KeyEvent.ACTION_DOWN, key)))
            rig.idle()
            assertListening()
            assertEquals(0, ShadowInputMethodService.hideRequests, "the keyboard stays, and the page with it")
        }
    }

    // --- what the page says ---

    /** What is said before the recognizer listens is lost, so the page does not ask for it yet. */
    @Test fun thePageSaysWhenTheMicrophoneIsOn() {
        microphoneKey()
        assertEquals(ime.getString(R.string.agent_dictation_starting), status())
        assertFalse(page.findViewById<Button>(R.id.agent_dictation_done).isEnabled)
        recognizer().triggerOnReadyForSpeech(Bundle())
        assertListening()
        assertTrue(page.findViewById<Button>(R.id.agent_dictation_done).isEnabled)
    }

    /** Words that were heard are not lost with the error that ends the recognition. */
    @Test fun anErrorAfterTheFirstWordsKeepsThem() {
        microphone()
        recognizer().triggerOnPartialResults(words("guten Morgen"))
        recognizer().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH)
        rig.idle()
        assertEquals("guten Morgen", words())
        insert()
        assertEquals("guten Morgen", field)
    }

    /** One attempt only, but what was spoken can still be copied. */
    @Test fun aTextTheFieldDoesNotTakeStaysReadable() {
        for (unclear in listOf(false, true)) {
            field("ich ")
            microphone()
            hear("guten Morgen")
            if (unclear) ShadowInputMethodService.inputFilter = { ShadowInputMethodService.nullTextBeforeCursor = true; it }
            else ShadowInputMethodService.nullTextBeforeCursor = true
            insert()
            ShadowInputMethodService.nullTextBeforeCursor = false
            ShadowInputMethodService.inputFilter = null
            val now = if (unclear) "ich guten Morgen" else "ich "
            assertEquals(now, field)
            assertEquals(ime.getString(if (unclear) R.string.agent_dictation_unclear else R.string.agent_dictation_not_taken), status())
            assertEquals("guten Morgen", words())
            assertFalse(offered(R.id.agent_dictation_insert))
            page.findViewById<Button>(R.id.agent_dictation_insert).performClick() // out of sight, and it would do nothing
            assertEquals(now, field)
            assertEquals(!unclear, offered(R.id.agent_dictation_also)) // the keyboard has to find the cursor again first
            tap(R.id.agent_dictation_copy)
            val clipboard = ime.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            assertEquals("guten Morgen", clipboard.primaryClip!!.getItemAt(0).text.toString())
            ime.agentEditorController.close()
        }
    }

    /** A field with a limit takes only the beginning: the rest is not lost. */
    @Test fun aTextTheFieldCutsStaysWhole() {
        field("ich ")
        microphone()
        hear("guten Morgen")
        ShadowInputMethodService.inputFilter = { it.take(5) }
        insert()
        ShadowInputMethodService.inputFilter = null
        assertEquals("ich guten", field)
        assertEquals(ime.getString(R.string.agent_insert_cut), status())
        assertEquals("guten Morgen", words())
        assertFalse(offered(R.id.agent_dictation_insert))
        tap(R.id.agent_dictation_copy)
        val clipboard = ime.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertEquals("guten Morgen", clipboard.primaryClip!!.getItemAt(0).text.toString())
    }

    /** Such an app sets its own text again right after it, and the field begins anew. */
    @Test fun aCutTextStaysReadableWhenTheAppSetsItsFieldAgain() {
        field("ich ")
        microphone()
        hear("guten Morgen")
        ShadowInputMethodService.inputFilter = { it.take(5) }
        insert()
        ShadowInputMethodService.inputFilter = null
        rig.startField(field, restarting = true)
        assertEquals("guten Morgen", words())
        tap(R.id.agent_dictation_copy)
        val clipboard = ime.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertEquals("guten Morgen", clipboard.primaryClip!!.getItemAt(0).text.toString())
        tap(R.id.agent_dictation_also) // once more, in the field as it is now
        recognizer().triggerOnReadyForSpeech(Bundle())
        assertListening()
        hear("tag")
        insert()
        assertEquals("ich guten tag", field)
        assertEquals(View.GONE, page.visibility)

        microphone()
        hear("und noch mehr")
        ShadowInputMethodService.inputFilter = { it.take(5) }
        insert()
        ShadowInputMethodService.inputFilter = null
        assertEquals("und noch mehr", words())
        rig.startField("geheim", restarting = true, inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertEquals(View.GONE, page.visibility)
        assertEquals("", words())
    }

    /** The text cannot be kept for sure, as the field may be another one; but the page does not vanish without a word. */
    @Test fun aFieldThatBeginsAnewSaysThatTheTextIsGone() {
        for (review in listOf(false, true)) {
            field("ich ")
            microphone()
            if (review) hear("bin da")
            rig.startField("ich", restarting = true)
            assertEquals(View.GONE, page.visibility)
            assertEquals(ime.getString(R.string.agent_dictation_stale), toast.text.toString())
            toast.visibility = View.GONE // a line that is still there is not replaced, and its time does not pass in a closed window
            toast.text = ""
        }
        rig.startField("ich", restarting = true)
        assertEquals("", toast.text.toString(), "nothing was spoken")
    }

    /** All fields of a web page are one view: going from one to the next looks like the same field that begins anew. */
    @Test fun aKeptTextStaysWithItsField() {
        fun cut() {
            field("ich ")
            microphone()
            hear("guten Morgen")
            ShadowInputMethodService.inputFilter = { it.take(5) }
            insert()
            ShadowInputMethodService.inputFilter = null
            assertEquals("guten Morgen", words())
        }
        cut()
        rig.idle(3_000) // read, and then the next field was tapped, or the message was sent
        rig.startField("", restarting = true)
        assertEquals(View.GONE, page.visibility)
        assertEquals("", words())
        cut()
        rig.startField("", restarting = true, inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        assertEquals(View.GONE, page.visibility)
        assertEquals("", words())
    }

    /** A field that is full takes nothing: the cursor went to the end of the word for the text only, and goes back. */
    @Test fun aRefusedTextLeavesTheCursorInTheWord() {
        field("ein haustür", cursor = 8)
        microphone()
        report()
        hear("schönes")
        ShadowInputMethodService.inputFilter = { "" }
        insert()
        ShadowInputMethodService.inputFilter = null
        assertEquals(ime.getString(R.string.agent_dictation_not_taken), status())
        assertEquals("ein haustür", field)
        assertEquals(8, ShadowInputMethodService.selectionStart)
        tap(R.id.agent_dictation_close)
        report()
        type("s")
        assertEquals("ein hausstür", field)
    }

    /** The space that was still to come before the text comes before the next word instead. */
    @Test fun aRefusedTextLeavesThePendingSpace() {
        dictated("das ", "", "haus")
        microphone()
        hear(", und dann")
        ShadowInputMethodService.nullTextBeforeCursor = true
        insert()
        ShadowInputMethodService.nullTextBeforeCursor = false
        assertEquals("das haus", field)
        tap(R.id.agent_dictation_close)
        type("x")
        assertEquals("das haus x", field)
    }

    /** The keys lie below the page, and the one below "insert" may send the message. */
    @Test fun theSecondHalfOfADoubleTapReachesNoKey() {
        ShadowChoreographer.setPaused(true) // else every frame that is drawn sets the clock forward
        val input = page.parent.parent as InputView
        (input.parent as ViewGroup).removeView(input) // the window of the keyboard stays closed here
        Robolectric.buildActivity(Activity::class.java).setup().get().setContentView(input)
        rig.idle()
        fun touch(x: Float, y: Float) {
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val now = SystemClock.uptimeMillis()
                MotionEvent.obtain(now, now, action, x, y, 0).also(input::dispatchTouchEvent).recycle()
                rig.idle(20)
            }
        }
        for (id in listOf(R.id.agent_dictation_insert, R.id.agent_dictation_help)) {
            field("ich ")
            microphone()
            if (id == R.id.agent_dictation_insert) hear("bin da") else refuse(13)
            rig.idle(400)
            val button = page.findViewById<View>(id)
            val place = Rect(0, 0, button.width, button.height).also { input.offsetDescendantRectToMyCoords(button, it) }
            touch(place.exactCenterX(), place.exactCenterY())
            assertEquals(View.GONE, page.visibility)
            val now = if (id == R.id.agent_dictation_insert) "ich bin da" else "ich "
            assertEquals(now, field)
            rig.idle(100)
            touch(place.exactCenterX(), place.exactCenterY())
            assertEquals(now, field, "the second half of a double tap")
            touch(place.exactCenterX() - place.height() * 2, place.exactCenterY() - place.height() * 2)
            assertTrue(field.length > now.length, "another key can be typed at once")
            field("ich ")
            touch(place.exactCenterX(), place.exactCenterY())
            assertTrue(field != "ich ", "there is a key")
        }

        // another finger rests on the step beside it all the time; and a busy keyboard gets to the second tap late
        field("ich ")
        microphone()
        hear("bin da")
        rig.idle(400)
        fun middle(view: View) = Rect(0, 0, view.width, view.height).also { input.offsetDescendantRectToMyCoords(view, it) }.let { it.exactCenterX() to it.exactCenterY() }
        val tip = middle(page.findViewById(R.id.agent_dictation_insert))
        val rest = middle(page.findViewById(R.id.agent_dictation_copy))
        val down = SystemClock.uptimeMillis()
        fun two(action: Int, vararg fingers: Pair<Float, Float>, at: Long = SystemClock.uptimeMillis()) {
            val ids = Array(fingers.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val places = Array(fingers.size) { i -> MotionEvent.PointerCoords().apply { x = fingers[i].first; y = fingers[i].second; pressure = 1f; size = 1f } }
            MotionEvent.obtain(down, at, action, fingers.size, ids, places, 0, 0, 1f, 1f, 0, 0, 0, 0).also(input::dispatchTouchEvent).recycle()
            rig.idle(20)
        }
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        two(MotionEvent.ACTION_DOWN, rest)
        two(MotionEvent.ACTION_POINTER_DOWN or second, rest, tip)
        two(MotionEvent.ACTION_POINTER_UP or second, rest, tip)
        assertEquals("ich bin da", field)
        val touched = SystemClock.uptimeMillis()
        rig.idle(500)
        two(MotionEvent.ACTION_POINTER_DOWN or second, rest, tip, at = touched)
        two(MotionEvent.ACTION_POINTER_UP or second, rest, tip)
        two(MotionEvent.ACTION_UP, rest)
        assertEquals("ich bin da", field)
        touch(tip.first, tip.second)
        assertTrue(field.length > "ich bin da".length, "the next tap is a key again")

        // another finger brushes the page while the step is held
        fun insertBrushed() {
            field("ich ")
            microphone()
            hear("bin da")
            rig.idle(400)
            val aside = middle(page.findViewById(R.id.agent_dictation_status))
            two(MotionEvent.ACTION_DOWN, tip)
            two(MotionEvent.ACTION_POINTER_DOWN or second, tip, aside)
            two(MotionEvent.ACTION_POINTER_UP or second, tip, aside)
            two(MotionEvent.ACTION_UP, tip)
            assertEquals(View.GONE, page.visibility)
        }
        insertBrushed()
        touch(tip.first, tip.second)
        assertEquals("ich bin da", field)

        // two thumbs that go on typing elsewhere at once are no double tap, however close their keys are
        rig.idle(500)
        insertBrushed()
        val keys = input.findViewById<View>(R.id.keyboard_view).let { Rect(0, 0, it.width, it.height).also { r -> input.offsetDescendantRectToMyCoords(it, r) } }
        val left = keys.left + keys.width() * 0.05f to keys.top + keys.height() * 0.35f
        val right = keys.left + keys.width() * 0.15f to left.second
        assertTrue(tip.second - left.second > 100, "far from the step")
        two(MotionEvent.ACTION_DOWN, left)
        two(MotionEvent.ACTION_POINTER_DOWN or second, left, right)
        two(MotionEvent.ACTION_POINTER_UP or second, left, right)
        two(MotionEvent.ACTION_UP, left)
        assertEquals("q", field.removePrefix("ich bin da").trim(), "the letter of the first thumb; the test device gives the keys one finger only")
        touch(right.first, right.second)
        assertEquals("qw", field.removePrefix("ich bin da").trim())
    }

    // --- the text in the field ---

    @Test fun theTextStandsApartFromTheWordsAroundIt() {
        assertEquals("guten Morgen", dictated("", "", "guten Morgen"))
        assertEquals("ich bin da", dictated("ich ", "", "bin da")) // a space is there already
        assertEquals("ich bin da", dictated("ich", "", "bin da"))
        assertEquals("Hallo, ich bin da", dictated("Hallo,", "", "ich bin da"))
        assertEquals("Zeile\nneue Zeile", dictated("Zeile\n", "", "neue Zeile"))
        assertEquals("(in Klammern", dictated("(", "", "in Klammern"))
        assertEquals("ich bin heute da", dictated("ich bin ", "da", "heute"))
        assertEquals("ich bin da.", dictated("ich bin ", ".", "da"))
        assertEquals("👍 alles klar", dictated("👍", "", "alles klar"))
        assertEquals("„Hallo“ sagt sie", dictated("„Hallo“", "", "sagt sie"))
        assertEquals("sie sagt „hallo", dictated("sie sagt „", "", "hallo"))
        assertEquals("\"Hallo.\" sagt sie", dictated("\"Hallo.\"", "", "sagt sie"))
        assertEquals("sie sagt \"hallo", dictated("sie sagt \"", "", "hallo"))
        for (before in listOf("Warte…", "Gut –", "50 %", "20°", "5 m²", "Cafe\u0301", "(so)", "5 €", "Hm...", "–", "Gut -", "-"))
            assertEquals("$before ich komme", dictated(before, "", "ich komme"))
        for (before in listOf("10–", "Karl-", "3/", "a@", "#", "es sind -")) assertEquals(before + "20", dictated(before, "", "20"))
        for (amount in listOf("-5 Grad", "\u22125 Grad", "$5", "€ 5", "£5", "½ Liter", "+49 170", "§ 5"))
            assertEquals("es sind $amount", dictated("es sind", "", amount))
        for (sign in listOf("² groß", "-Zimmer", "/m", "% davon", "…")) assertEquals("m$sign", dictated("m", "", sign))
        for (after in listOf("„Hallo“", "\"Hallo\"", "'Hallo'", "»Hallo«", "#urlaub", "@anna", "¿Qué?", "– leise", "(leise)", "👍"))
            assertEquals("ich sage $after", dictated("", after, "ich sage"))
        for (after in listOf("“ sagt sie", "\" sagt sie", "-Zimmer", "…", ", und", " %")) assertEquals("fünf$after", dictated("", after, "fünf"))
    }

    /** An apostrophe belongs to its word between two letters only; elsewhere it is a quote, and the text stays in it. */
    @Test fun aTextStaysInItsQuotes() {
        assertEquals("er sagt 'Hallo Welt'", dictated("er sagt 'Hallo", "'", "Welt"))
        assertEquals("er sagt 'Hallo Welt'", dictated("er sagt 'Hal", "lo'", "Welt"))
        assertEquals("print('Hallo Welt')", dictated("print('Hallo", "')", "Welt"))
        assertEquals("er sagt 'Guten Tag Welt'", dictated("er sagt '", "Welt'", "Guten Tag"))
        assertEquals("wie geht's dir heute", dictated("wie geh", "t's heute", "dir"))
        assertEquals("wie geht's dir heute", dictated("wie geht'", "s heute", "dir"))
        assertEquals("wie geht’s dir", dictated("wie geht", "’s", "dir"))
        assertEquals("er sagt:\"hallo", dictated("er sagt:\"", "", "hallo"))
        assertEquals("er nennt es \"Punkt 1:\" und geht", dictated("er nennt es \"Punkt 1:\"", "", "und geht"))
        assertEquals("Hans' Auto", dictated("Hans'", "", "Auto"))
    }

    /** French joins its short words with an apostrophe: what is spoken there is the word it leads to. */
    @Test fun anElisionIsNoQuote() {
        layout("fr")
        assertEquals("l'homme", dictated("l'", "", "homme"))
        assertEquals("d’accord", dictated("d’", "", "accord"))
        assertEquals("il dit 'bonjour' et sort", dictated("il dit 'bonjour'", "", "et sort"))
        assertEquals("il dit homme", dictated("il dit", "", "homme"))
    }

    /** The recognizer may hear a comma or a question mark: it belongs to the word before it, as when typing. */
    @Test fun aSpokenSignStandsAtTheWordBeforeIt() {
        assertEquals("haus, und dann", dictated("haus", "", ", und dann"))
        dictated("", "", "wie geht es")
        microphone()
        hear("? danke")
        insert()
        assertEquals("wie geht es? danke", field)
        dictated("", "", "es kostet")
        microphone()
        hear("$5")
        insert()
        assertEquals("es kostet $5", field)
    }

    /** The strip goes on as after a picked word: the last word stands beside the next ones, and a tap on it does not write it once more. */
    @Test fun aTapOnTheLastWordDoesNotWriteItTwice() {
        fun dictate() { dictated("ich ", "", "bin da"); rig.settle() }
        rig.predictions = listOf("gut", "schön")
        dictate()
        assertEquals(listOf("gut", "da", "schön"), rig.strip) // the best one in the middle, the last word at its left
        rig.pick("da")
        assertEquals("ich bin da", field)
        dictate()
        rig.pick("gut")
        assertEquals("ich bin da gut", field)
        rig.predictions = emptyList()
        dictate()
        assertEquals(emptyList(), rig.strip)
    }

    /** What is typed next is a word of its own, a sign belongs to the text. */
    @Test fun theNextTypedWordStandsApartToo() {
        dictated("hallo ", "", "wie geht es")
        type("dir")
        assertEquals("hallo wie geht es dir", field)
        assertEquals("dir", rig.composing)
        dictated("hallo ", "", "wie geht es")
        type(".")
        assertEquals("hallo wie geht es.", field)
        dictated("", "", "wie geht")
        microphone() // and so does what is spoken next
        hear("es dir")
        insert()
        assertEquals("wie geht es dir", field)
        ime.prefs().edit().putBoolean(Settings.PREF_AUTOSPACE_AFTER_SUGGESTION, false).commit()
        dictated("das ", "", "haus") // as after a picked word: without that space an ending can be typed
        type("es")
        assertEquals("das hauses", field)
    }

    /** The recognizer writes the first letter small; a field that begins its sentences with a capital gets one, as when typing. */
    @Test fun aSentenceBeginsWithACapitalWhereTypingDoesToo() {
        val sentences = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        assertEquals("Wir gehen", dictated("", "", "wir gehen", sentences))
        assertEquals("Fertig. Wir gehen", dictated("Fertig.", "", "wir gehen", sentences))
        assertEquals("Fertig! Wir gehen", dictated("Fertig! ", "", "wir gehen", sentences))
        assertEquals("ich bin zu Hause", dictated("ich bin ", "", "zu Hause", sentences))
        assertEquals("ich bin zu Hause", dictated("ich bin", "", "zu Hause", sentences))
        assertEquals("iPhone laden", dictated("", "", "iPhone laden", sentences))
        assertEquals("wir gehen", dictated("", "", "wir gehen"))
        val capitals = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        assertEquals("ABC DEF 12 GHI", dictated("ABC ", "", "def 12 ghi", capitals))
        val names = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        assertEquals("Anna Maria McDonald", dictated("", "", "anna maria McDonald", names))
        assertEquals("Anna Maria Lena", dictated("Anna", "", "maria lena", names))
        ime.prefs().edit().putBoolean(Settings.PREF_AUTO_CAP, false).commit()
        assertEquals("wir gehen", dictated("", "", "wir gehen", sentences))
    }
}
