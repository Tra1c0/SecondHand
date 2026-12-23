// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.Button
import android.widget.TextView
import dev.agentkeyboard.core.DenialReason
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.getCodeForToolbarKey
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DictationUiTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    @Test fun theTextActionsOfferDictationOnlyWithoutASelection() {
        val view = AgentPanelView(app)
        var dictate = 0
        view.onDictate = { dictate++ }
        val dictateButton = view.findViewById<Button>(R.id.agent_dictate)
        assertFalse(dictateButton.isEnabled) // hidden panel
        view.showSource("Hallo")
        view.showResult("HALLO")
        assertFalse(dictateButton.isEnabled) // with a selection dictation could only fail and would drop the result
        view.showExpired()
        view.showStatus(R.string.agent_panel_select_text, true) // no selection: text actions off, dictation offered
        assertTrue(dictateButton.isEnabled)
        assertFalse(view.findViewById<Button>(R.id.agent_uppercase).isEnabled)
        dictateButton.performClick()
        assertEquals(1, dictate)
        view.clear()
        assertFalse(dictateButton.isEnabled)
    }

    private class Page(val view: DictationView) {
        var done = 0; var closed = 0; var inserted = 0; var copied = 0
        val helped = mutableListOf<DictationProblem.Help>()
        init { view.onDone = { done++ }; view.onClose = { closed++ }; view.onInsert = { inserted++ }; view.onCopy = { copied++ }; view.onHelp = { helped += it } }
        fun text(id: Int) = view.findViewById<TextView>(id).text.toString()
        fun button(id: Int): Button = view.findViewById(id)
        /** What the row below the text offers, from its start to its end. */
        val steps: List<Int> get() = STEPS.filter { button(it).visibility == View.VISIBLE }
        /** The lit stone. */
        val next: List<Int> get() = steps.filter { (button(it).background as helium314.keyboard.keyboard.BlockPanel.Stone).fill == LIT }
        /** What has just appeared can be tapped now. */
        fun settle() = org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(400))
    }

    @Test fun thePageSeparatesListeningReviewAndInsertion() {
        val page = Page(DictationView(app))
        assertEquals(View.GONE, page.view.visibility)

        page.view.showStarting()
        assertEquals(View.VISIBLE, page.view.visibility)
        assertEquals(app.getString(R.string.agent_dictation_starting), page.text(R.id.agent_dictation_status))
        assertEquals(listOf(R.id.agent_dictation_cancel, R.id.agent_dictation_done), page.steps)
        assertFalse(page.button(R.id.agent_dictation_done).isEnabled) // nothing is heard yet
        assertTrue(page.view.keepScreenOn)

        page.view.showListening("Hallo We")
        assertEquals("Hallo We", page.text(R.id.agent_dictation_text))
        assertEquals(app.getString(R.string.agent_dictation_listening), page.text(R.id.agent_dictation_status))
        assertEquals(listOf(R.id.agent_dictation_cancel, R.id.agent_dictation_done), page.steps) // nothing can be inserted while the microphone is on
        assertEquals(listOf(R.id.agent_dictation_done), page.next)
        assertTrue(page.view.keepScreenOn)
        page.button(R.id.agent_dictation_cancel).performClick()
        page.view.findViewById<View>(R.id.agent_dictation_close).performClick()
        assertEquals(0, page.closed) // the second half of a double tap on "once more" or on the microphone
        page.settle()
        page.button(R.id.agent_dictation_done).performClick(); page.button(R.id.agent_dictation_cancel).performClick()
        assertEquals(1, page.done); assertEquals(1, page.closed); assertEquals(0, page.inserted)
        page.view.findViewById<View>(R.id.agent_dictation_close).performClick()
        assertEquals(2, page.closed)

        page.view.showProcessing()
        assertEquals("Hallo We", page.text(R.id.agent_dictation_text)) // what was heard so far stays
        assertFalse(page.button(R.id.agent_dictation_done).isEnabled)
        assertTrue(page.button(R.id.agent_dictation_cancel).isEnabled)

        page.view.showReview("Hallo Welt")
        assertEquals("Hallo Welt", page.text(R.id.agent_dictation_text))
        assertEquals(listOf(R.id.agent_dictation_also, R.id.agent_dictation_copy, R.id.agent_dictation_insert), page.steps)
        assertEquals(listOf(R.id.agent_dictation_insert), page.next)
        assertFalse(page.view.keepScreenOn)
        assertEquals(0, page.inserted)
        page.button(R.id.agent_dictation_insert).performClick()
        assertEquals(0, page.inserted) // the second half of a double tap on "done", which stood there
        page.view.findViewById<View>(R.id.agent_dictation_close).performClick()
        assertEquals(3, page.closed) // the way back stays where it is
        page.settle()
        page.button(R.id.agent_dictation_insert).performClick()
        page.button(R.id.agent_dictation_copy).performClick()
        page.button(R.id.agent_dictation_also).performClick()
        assertEquals(1, page.inserted); assertEquals(1, page.copied); assertEquals(listOf(DictationProblem.Help.AGAIN), page.helped)

        page.view.showKept("Hallo Welt", R.string.agent_dictation_unclear, again = false)
        assertEquals("Hallo Welt", page.text(R.id.agent_dictation_text))
        assertEquals(app.getString(R.string.agent_dictation_unclear), page.text(R.id.agent_dictation_status))
        assertEquals(listOf(R.id.agent_dictation_copy), page.steps)
        page.view.showKept("Hallo Welt", R.string.agent_dictation_not_taken, again = true)
        assertEquals(listOf(R.id.agent_dictation_also, R.id.agent_dictation_copy), page.steps)

        page.view.hide()
        assertEquals(View.GONE, page.view.visibility)
        assertEquals("", page.text(R.id.agent_dictation_text)) // nothing of it is kept
    }

    /** Owner: "Das Mic leitet mich auf diese Seite weiter": a page that said what is wrong and offered nothing. */
    @Test fun aProblemComesWithTheStepThatHelps() {
        val page = Page(DictationView(app))
        fun problem(error: DictationError, report: SpeechReport? = null, voice: Boolean = true): List<DictationProblem.Help> {
            page.view.showProblem(DictationProblem.of(app, error, report, voice))
            page.helped.clear()
            page.settle()
            assertEquals(app.getString(R.string.agent_dictation_off), page.text(R.id.agent_dictation_status))
            assertFalse(page.view.keepScreenOn)
            assertEquals(1, page.next.size, "$error")
            assertEquals(page.steps.last(), page.next.single(), "$error")
            page.steps.reversed().forEach { page.button(it).performClick() }
            return page.helped.toList()
        }
        val german = SpeechReport("de-DE", 13, SpeechLanguages(listOf("en-US"), emptyList(), listOf("de-DE", "es-ES")), loadable = true)
        assertEquals(listOf(DictationProblem.Help.LOAD, DictationProblem.Help.VOICE), problem(DictationError.LANGUAGE_MISSING, german))
        assertEquals(app.getString(R.string.agent_dictation_pack_missing, DictationProblem.languageName(app, "de-DE")), page.text(R.id.agent_dictation_text))
        assertEquals("Asked: de-DE · code 13 · on the phone: en-US", page.text(R.id.agent_dictation_detail)) // a picture of the page shows the cause
        assertEquals(listOf(DictationProblem.Help.LOAD), problem(DictationError.LANGUAGE_MISSING, german, voice = false))
        val onItsWay = SpeechReport("de-DE", 13, SpeechLanguages(emptyList(), listOf("de-DE"), listOf("de-DE")), loadable = true)
        assertEquals(listOf(DictationProblem.Help.AGAIN, DictationProblem.Help.VOICE), problem(DictationError.LANGUAGE_MISSING, onItsWay))
        assertEquals(app.getString(R.string.agent_dictation_pack_loading, DictationProblem.languageName(app, "de-DE")), page.text(R.id.agent_dictation_text))
        val strange = SpeechReport("de-DE", 12, SpeechLanguages(listOf("en-US"), emptyList(), emptyList()), loadable = true)
        assertEquals(null, strange.pack)
        assertEquals(listOf(DictationProblem.Help.VOICE), problem(DictationError.LANGUAGE, strange))
        assertEquals(listOf(DictationProblem.Help.KEYBOARDS), problem(DictationError.LANGUAGE, strange, voice = false))
        assertEquals(listOf(DictationProblem.Help.VOICE), problem(DictationError.UNAVAILABLE))
        assertEquals(listOf(DictationProblem.Help.KEYBOARDS), problem(DictationError.UNAVAILABLE, voice = false))
        assertEquals(listOf(DictationProblem.Help.ALLOW), problem(DictationError.PERMISSION))
        assertEquals(View.GONE, page.view.findViewById<View>(R.id.agent_dictation_detail).visibility)
        assertEquals(listOf(DictationProblem.Help.AGAIN), problem(DictationError.NO_SPEECH))
        assertEquals(View.GONE, page.view.findViewById<View>(R.id.agent_dictation_detail).visibility)
        assertEquals(listOf(DictationProblem.Help.AGAIN), problem(DictationError.NO_SPEECH, SpeechReport("de-DE", 7, tried = "de-AT")))
        assertEquals("Asked: de-DE, de-AT · code 7", page.text(R.id.agent_dictation_detail)) // a blocked microphone sounds like silence
        problem(DictationError.UNAVAILABLE, SpeechReport("de-DE", 13)) // of an older start
        assertEquals(View.GONE, page.view.findViewById<View>(R.id.agent_dictation_detail).visibility)
        assertEquals(listOf(DictationProblem.Help.AGAIN, DictationProblem.Help.VOICE), problem(DictationError.BUSY, SpeechReport("de-DE", 8)))
        assertEquals("Asked: de-DE · code 8", page.text(R.id.agent_dictation_detail))
        assertEquals(listOf(DictationProblem.Help.AGAIN), problem(DictationError.BUSY, SpeechReport("de-DE", 8), voice = false))
        // Android 16 says 10 for a service that is missing or switched off too: "again" is never the only way then
        val nobody = SpeechReport("de-DE", 10)
        assertEquals(listOf(DictationProblem.Help.AGAIN, DictationProblem.Help.VOICE), problem(DictationError.BUSY, nobody))
        assertEquals(listOf(DictationProblem.Help.AGAIN, DictationProblem.Help.KEYBOARDS), problem(DictationError.BUSY, nobody, voice = false))
        assertEquals("Asked: de-DE · code 10", page.text(R.id.agent_dictation_detail))
        assertEquals(listOf(DictationProblem.Help.AGAIN, DictationProblem.Help.VOICE), problem(DictationError.FAILED, SpeechReport("de-DE", 0)))
        assertEquals("Asked: de-DE · no answer", page.text(R.id.agent_dictation_detail))
        // the microphone may be off for all apps; another keyboard hears nothing either then
        val deaf = SpeechReport("de-DE", 9)
        assertEquals(listOf(DictationProblem.Help.AGAIN), problem(DictationError.FAILED, deaf))
        assertEquals(app.getString(R.string.agent_dictation_deaf), page.text(R.id.agent_dictation_text))
        assertEquals("Asked: de-DE · code 9", page.text(R.id.agent_dictation_detail))
        // a voice keyboard may send the sound away: wherever it is offered, the page says so
        val voices = setOf(DictationProblem.Help.VOICE, DictationProblem.Help.KEYBOARDS)
        for (error in DictationError.entries) for (report in listOf(german, nobody, deaf)) for (voice in listOf(true, false)) DictationProblem.of(app, error, report, voice).let {
            page.view.showProblem(it)
            val note = page.view.findViewById<TextView>(R.id.agent_dictation_note)
            assertEquals(it.help in voices || it.also in voices, note.visibility == View.VISIBLE, "$error")
            assertEquals(if (note.visibility == View.VISIBLE) app.getString(R.string.agent_dictation_voice_note) else "", note.text.toString(), "$error")
        }
        page.view.showReview("Hallo") // the small print goes with the problem
        assertEquals(listOf(View.GONE, View.GONE), listOf(R.id.agent_dictation_note, R.id.agent_dictation_detail).map { page.view.findViewById<View>(it).visibility })
        // where no other try can help, only the way back is left
        for (reason in DenialReason.entries) page.view.showProblem(DictationProblem.of(app, reason)).also {
            assertEquals(if (reason in listOf(DenialReason.COMPOSITION, DenialReason.STALE_CONTEXT, DenialReason.TOO_LARGE, DenialReason.NO_CURSOR,
                    DenialReason.NO_SELECTION, DenialReason.INVALID_TEXT)) 1 else 0, page.steps.size, "$reason")
        }
    }

    @Test fun onlyTheOnDeviceRecognizerExistsAndItReportsItsOwnAbsence() {
        // SDK 28 has no on-device recognizer API: unavailable, and a start fails instead of falling back.
        val engine = OnDeviceSpeechEngine(app)
        assertFalse(engine.available)
        val errors = mutableListOf<DictationError>()
        engine.start("de-DE", object : SpeechEngine.Listener {
            override fun onPartial(text: String) = error("no recognition")
            override fun onFinal(text: String) = error("no recognition")
            override fun onError(error: DictationError) { errors.add(error) }
        })
        assertEquals(listOf(DictationError.UNAVAILABLE), errors)
        engine.stop(); engine.cancel() // harmless without a recognizer
        assertEquals(DictationError.PERMISSION, OnDeviceSpeechEngine.map(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(DictationError.NO_SPEECH, OnDeviceSpeechEngine.map(SpeechRecognizer.ERROR_NO_MATCH))
        assertEquals(DictationError.NO_SPEECH, OnDeviceSpeechEngine.map(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(DictationError.BUSY, OnDeviceSpeechEngine.map(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertEquals(DictationError.BUSY, OnDeviceSpeechEngine.map(10)) // ERROR_TOO_MANY_REQUESTS
        assertEquals(DictationError.LANGUAGE, OnDeviceSpeechEngine.map(12))
        assertEquals(DictationError.LANGUAGE, OnDeviceSpeechEngine.map(13))
        assertEquals(DictationError.FAILED, OnDeviceSpeechEngine.map(SpeechRecognizer.ERROR_NETWORK)) // never "retry online"
    }

    /** Stage 119: after "Fertig" a recognizer that never answers left the panel at "processing" for ever. */
    @Test @Config(sdk = [36]) fun aRecognizerThatNeverAnswersEndsWithWhatWasHeard() {
        org.robolectric.shadows.ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        fun run(partial: String?): List<String> {
            val events = mutableListOf<String>()
            val engine = OnDeviceSpeechEngine(app)
            engine.start("de-DE", object : SpeechEngine.Listener {
                override fun onPartial(text: String) { events += "partial:$text" }
                override fun onFinal(text: String) { events += "final:$text" }
                override fun onError(error: DictationError) { events += "error:$error" }
            })
            val looper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
            looper.idle()
            if (partial != null) org.robolectric.Shadows.shadowOf(org.robolectric.shadows.ShadowSpeechRecognizer.getLatestSpeechRecognizer())
                .triggerOnPartialResults(android.os.Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(partial)) })
            engine.stop()
            looper.idleFor(java.time.Duration.ofSeconds(14))
            events += "waiting"
            looper.idleFor(java.time.Duration.ofSeconds(2))
            engine.cancel()
            return events
        }
        assertEquals(listOf("partial:Guten Morgen", "waiting", "final:Guten Morgen"), run("Guten Morgen"))
        assertEquals(listOf("waiting", "error:FAILED"), run(null))
    }

    @Test fun dictationKeyHasItsOwnCodeAndIsOffByDefault() {
        assertEquals(KeyCode.AGENT_DICTATE, getCodeForToolbarKey(ToolbarKey.DICTATE))
        assertEquals(-12004, KeyCode.AGENT_DICTATE)
        assertNotEquals(KeyCode.VOICE_INPUT, KeyCode.AGENT_DICTATE) // the system voice keyboard key is something else
        assertTrue(helium314.keyboard.latin.utils.defaultToolbarPref.contains("DICTATE:false"))
    }

    private companion object {
        val STEPS = listOf(R.id.agent_dictation_also, R.id.agent_dictation_cancel, R.id.agent_dictation_copy, R.id.agent_dictation_insert,
            R.id.agent_dictation_done, R.id.agent_dictation_help)
        val LIT = helium314.keyboard.keyboard.BlockStyle.palette(BlockLooks.DEFAULT).lit
    }
}
