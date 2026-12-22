// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import android.os.Looper
import android.os.SystemClock
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Stage 114 (owner: "Steht der Cursor am oder im Wort, soll das ursprünglich getippte Wort dort stehen"): whatever the app does, the word
 * at the cursor stands left in the bar, read from the views right away and after 0.3, 1 and 3 seconds. The only exception: the tools
 * after 4 seconds without a key (stage 99).
 */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineStripTest {
    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val engine = EngineRig(latinIME)
    @Before fun setUp() = engine.setUp("de")
    @After fun tearDown() = ShadowInputMethodService.reset()

    private fun left(): String? = engine.bar.shown()?.firstOrNull()

    private var lastKey = 0L
    private fun type(text: String) = text.forEach { lastKey = SystemClock.uptimeMillis(); engine.tap(it) }

    /** [word] stands left now and stays there, up to 3 seconds after the last key when [threeSeconds] (after 4 the tools come). */
    private fun assertStays(word: String, what: String, threeSeconds: Boolean = false) {
        assertEquals(word, left(), "$what, at once: ${engine.state()}")
        val start = if (threeSeconds) lastKey else SystemClock.uptimeMillis()
        for (after in if (threeSeconds) listOf(300, 1000, 3000) else listOf(300, 1000)) {
            (start + after - SystemClock.uptimeMillis()).let { if (it > 0) shadowOf(Looper.getMainLooper()).idleFor(it, TimeUnit.MILLISECONDS) }
            assertEquals(word, left(), "$what, after $after ms: ${engine.state()}")
        }
    }

    @Test fun `every typed word stands left after every key`() {
        for (word in listOf("Testing", "agent", "Arbeitgeberrechte", "ghost", "chain", "cat", "weird", "Donaudampfschifffahrtsgesellschaft", "xqzvk")) {
            engine.field("Der ")
            for (n in 1..word.length) {
                type(word.substring(n - 1, n))
                assertEquals(word.take(n), left(), engine.state())
            }
            assertStays(word, "typed", threeSeconds = true)
        }
    }

    @Test fun `the word stays when the app ends the composition or starts the field again`() {
        for (word in listOf("Testing", "agent")) {
            engine.field("Der ")
            type(word)
            engine.appFinishesComposing()
            assertStays(word, "composition ended by the app")
            engine.restartSameField()
            assertStays(word, "same field started again")
        }
    }

    @Test fun `the word comes back when the app could not be read for a moment`() {
        engine.field("Vorschläge. Testing") // no key: the tools of a pause in writing stay away
        unreadable(500) { engine.rig.startField(ShadowInputMethodService.text, restarting = true, inputType = ShadowInputMethodService.currentInputType) }
        assertStays("Testing", "same field started again, text not readable at first")
        assertEquals("Testing", ShadowInputMethodService.composingText, "composed again")
        unreadable(500) { latinIME.onUpdateSelection(19, 19, 19, 19, -1, -1) }
        assertStays("Testing", "cursor reported, text not readable at first")
    }

    /** The app does not answer for [millis] while [body] happens; the word must not leave the bar meanwhile. */
    private fun unreadable(millis: Int, body: () -> Unit) {
        ShadowInputMethodService.nullTextBeforeCursor = true
        body()
        repeat(millis / 50) {
            shadowOf(Looper.getMainLooper()).idleFor(50, TimeUnit.MILLISECONDS)
            assertEquals("Testing", left(), "not readable for ${it * 50} ms: ${engine.state()}")
        }
        ShadowInputMethodService.nullTextBeforeCursor = false
        shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS)
    }

    @Test fun `the word at the cursor stands left after moving and deleting`() {
        for (live in listOf(false, true)) {
            engine.preference(AgentPreferences.REACTIVE_DELETE_LIVE_WORD, live)
            engine.field("Der agent weiter")
            engine.moveCursor(9)
            assertStays("agent", "cursor at the end of a word")
            engine.moveCursor(6)
            assertStays("agent", "cursor in a word")
            engine.field("Das Testing ")
            engine.tapCode(KeyCode.DELETE)
            assertStays("Testing", "space deleted")
            engine.tapCode(KeyCode.DELETE)
            assertStays("Testin", "letter deleted")
            type("g")
            assertStays("Testing", "letter typed again")
        }
    }

    @Test fun `tapping into a word brings it back after the tools of a pause`() {
        engine.field("Der agent ")
        type("weiter")
        engine.rig.idle(4500)
        assertNull(engine.bar.shown(), "tools after a pause: ${engine.state()}")
        engine.moveCursor(7)
        assertStays("agent", "tapped into a word")
    }

    @Test fun `without a word at the cursor none is kept`() {
        engine.field("Das ")
        type("Testing ")
        assertTrue(left() != "Testing", engine.state())
        engine.rig.idle(1000)
        assertTrue(left() != "Testing", engine.state())
    }

    @Test fun `tapping the word at the cursor does not write it twice`() {
        engine.field("Das ")
        type("Testing")
        ShadowInputMethodService.nullTextBeforeCursor = true
        engine.appFinishesComposing()
        ShadowInputMethodService.nullTextBeforeCursor = false
        val word = engine.bar.words.let { words -> (0 until words.size()).map { words.getInfo(it) }.firstOrNull { it.mWord == "Testing" } }
        latinIME.pickSuggestionManually(word ?: SuggestedWordInfo("Testing", "", 0, SuggestedWordInfo.KIND_TYPED, null, 0, 0))
        engine.rig.settle()
        assertEquals("Das Testing", ShadowInputMethodService.text.trimEnd())
    }

    /** Whatever the bar shows for the word at the cursor: a tap on it leaves the text as it is (a space behind it is fine). */
    @Test fun `tapping the word at the cursor leaves words with a hyphen, a digit or other letters as they are`() {
        val wrong = mutableListOf<String>()
        for ((text, cursor) in listOf("Eine 5-Zimmer" to 13, "ein 3-fach" to 10, "im A4-Format" to 12, "-Milch" to 6, "Haus Müller-Lüdenscheid" to 23,
                "Haus Müller-Lüdenscheid" to 15, "Das ist Привет" to 14, "Das ist Привет" to 11, "die E-Mail" to 10, "geht's" to 6)) {
            engine.field(text)
            engine.moveCursor(cursor)
            val word = left() ?: continue
            latinIME.pickSuggestionManually((0 until engine.bar.words.size()).map { engine.bar.words.getInfo(it) }.first { it.mWord == word })
            engine.rig.settle()
            if (ShadowInputMethodService.text.trimEnd() != text) wrong += "$text at $cursor, '$word' tapped: ${ShadowInputMethodService.text}"
        }
        assertEquals(emptyList(), wrong)
    }

    @Test fun `tapping the word at the cursor after a letter typed in a word with a hyphen`() {
        engine.field("Haus Müller-Lüdnscheid")
        engine.moveCursor(15)
        type("e")
        val word = left()
        assertEquals("Haus Müller-Lüdenscheid", ShadowInputMethodService.text)
        latinIME.pickSuggestionManually((0 until engine.bar.words.size()).map { engine.bar.words.getInfo(it) }.first { it.mWord == word })
        engine.rig.settle()
        assertEquals("Haus Müller-Lüdenscheid", ShadowInputMethodService.text.trimEnd(), "'$word' tapped")
    }

    /** The app ends the composition by itself, and the next key comes before anything else has run. */
    private fun appEndsComposition() {
        ShadowInputMethodService.composingStart = -1
        ShadowInputMethodService.composingEnd = -1
        val at = ShadowInputMethodService.selectionStart
        latinIME.onUpdateSelection(at, at, at, at, -1, -1)
    }

    @Test fun `a key right after the app ended the composition does not write the word twice`() {
        engine.field("Das ")
        type("Testing")
        appEndsComposition()
        type("s")
        assertEquals("Das Testings", ShadowInputMethodService.text)
        appEndsComposition()
        engine.tapCode(KeyCode.DELETE)
        assertEquals("Das Testing", ShadowInputMethodService.text)
        appEndsComposition()
        type(" ")
        assertEquals("Das Testing ", ShadowInputMethodService.text)
        engine.field("Der ")
        type("agent")
        appEndsComposition()
        type(" ")
        assertEquals("Der Agent ", ShadowInputMethodService.text)
    }

    @Test fun `nothing is shown for a selection`() {
        engine.field("Das Testing")
        ShadowInputMethodService.selectionStart = 4
        latinIME.onUpdateSelection(11, 11, 4, 11, -1, -1)
        engine.rig.settle()
        engine.rig.idle(300)
        assertNull(engine.bar.shown()?.firstOrNull { it == "Testing" }, engine.state())
    }
}
