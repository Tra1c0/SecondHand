// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.os.Looper
import helium314.keyboard.ShadowBinaryDictionaryUtils
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.agent.ClipVault
import helium314.keyboard.agent.LockState
import helium314.keyboard.engine.StripReader
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Stage 126 (emulator run 51045303562: "nciht" stayed, the bar showed the words of "ncih"): the main thread waits a moment for the
 * suggestions of a word. When the engine took longer, its answer was thrown away: the bar kept the words of the letters before
 * until the next key, and the space corrected nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowProximityInfo::class,
    ShadowBinaryDictionaryUtils::class, ShadowLocaleManagerCompat::class])
class SlowSuggestionsTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val rig = TypingRig(latinIME)
    private val bar = StripReader(latinIME)
    private val answer = CountDownLatch(1)

    @Before fun setUp() { rig.setUp(); bar.layOut() }
    @After fun tearDown() {
        answer.countDown()
        ShadowInputMethodService.reset(); LockState.resetForTest(); ClipVault.clear()
    }

    private val words get() = latinIME.mInputLogic.mSuggestedWords.let { all -> (0 until all.size()).map { all.getWord(it) } }

    /** Types [text]; the engine has no answer for [word] before [answer] is opened, so the main thread has given up waiting when this returns. */
    private fun typeWithLateAnswer(text: String, word: String = text) {
        rig.beforeAnswer = { if (it == word) answer.await(30, TimeUnit.SECONDS) }
        rig.type(text)
        assertFalse("hello" in words, "the answer is not there yet: $words")
    }

    /** The answer arrives; only what is due now runs on the main thread, no later update of the bar. */
    private fun answerArrives() {
        answer.countDown()
        rig.suggestionThreadDone()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun `a late answer reaches the bar without another key`() {
        typeWithLateAnswer("helo")
        answerArrives()
        assertTrue(bar.shown().orEmpty().contains("hello"), "the bar shows ${bar.describe()}")
        assertTrue(bar.shown().orEmpty().contains("helo"), "the typed word as well: ${bar.describe()}")
        rig.tap(' '.code)
        assertEquals("hello ", rig.text)
    }

    @Test fun `the space takes a late answer`() {
        typeWithLateAnswer("helo")
        answer.countDown() // not handled on the main thread yet when the space comes
        rig.tap(' '.code)
        assertEquals("hello ", rig.text)
    }

    @Test fun `a fast space after a slow word is corrected too`() {
        val late = latinIME.mInputLogic.javaClass.getDeclaredField("mLateSuggestions").apply { isAccessible = true }
        rig.type("hel")
        // the engine answers once the main thread has given up the first time, inside the space
        rig.beforeAnswer = { if (it == "helo") { val end = System.nanoTime() + 30_000_000_000L; while (late.get(latinIME.mInputLogic) == null && System.nanoTime() < end) Thread.sleep(2) } }
        rig.tapFast('o'.code)
        rig.tap(' '.code)
        assertEquals("hello ", rig.text)
    }

    @Test fun `a late answer for an older state of the word is dropped`() {
        typeWithLateAnswer("helo")
        rig.tapFast('w'.code) // the update for "helow" is still waiting
        answerArrives()
        assertFalse("hello" in words, "$words, the bar shows ${bar.describe()}")
        assertFalse(bar.shown().orEmpty().contains("hello"), "the bar shows ${bar.describe()}")
        rig.idle()
        assertTrue(bar.shown().orEmpty().contains("helow"), "the bar shows ${bar.describe()}")
        rig.tap(' '.code)
        assertEquals("helow ", rig.text)
    }

    @Test fun `a late answer after the cursor moved is dropped`() {
        typeWithLateAnswer("helo")
        latinIME.mInputLogic.mConnection.setSelection(2, 2)
        answerArrives()
        assertFalse("hello" in words, "$words, the bar shows ${bar.describe()}")
        assertEquals("helo", rig.text)
        assertEquals(2, ShadowInputMethodService.selectionStart)
    }

    @Test fun `a late answer does not reach another field`() {
        typeWithLateAnswer("helo")
        rig.startField("")
        answerArrives()
        assertFalse("hello" in words, "$words, the bar shows ${bar.describe()}")
        assertFalse(bar.shown().orEmpty().contains("hello"), "the bar shows ${bar.describe()}")
        rig.type("day ")
        assertEquals("day ", rig.text)
    }

    @Test fun `a late answer does not touch a finished word`() {
        typeWithLateAnswer("helo")
        rig.tapFast(' '.code) // even the space gives up: the word stays as typed
        assertEquals("helo ", rig.text)
        answerArrives()
        assertFalse(bar.shown().orEmpty().contains("hello"), "the bar shows ${bar.describe()}")
        rig.settle()
        assertEquals("helo ", rig.text)
        rig.type("day ")
        assertEquals("helo day ", rig.text)
    }

    @Test fun `late words for the next word reach the bar`() {
        rig.predictions = listOf("tomorrow", "today")
        typeWithLateAnswer("the day ", "")
        assertFalse(bar.shown().orEmpty().contains("tomorrow"), "the bar shows ${bar.describe()}")
        answerArrives()
        assertTrue(bar.shown().orEmpty().contains("tomorrow"), "the bar shows ${bar.describe()}")
        assertEquals("the day ", rig.text)
    }

    @Test fun `late words for the next word do not replace a chip`() {
        rig.predictions = listOf("tomorrow", "today")
        typeWithLateAnswer("the day ", "")
        bar.strip.setExternalSuggestionView(android.widget.TextView(latinIME).apply { text = "chip" }, false)
        answerArrives()
        assertTrue(bar.strip.isExternalSuggestionVisible, "the bar shows ${bar.describe()}")
    }

    @Test fun `late words for the next word replace a chip that was there before`() {
        rig.predictions = listOf("tomorrow", "today")
        rig.type("the day")
        rig.beforeAnswer = { if (it == "") answer.await(30, TimeUnit.SECONDS) }
        rig.tapFast(' '.code)
        bar.strip.setExternalSuggestionView(android.widget.TextView(latinIME).apply { text = "chip" }, false)
        rig.idle() // asks for the next word and gives up
        answerArrives()
        assertTrue(bar.shown().orEmpty().contains("tomorrow"), "the bar shows ${bar.describe()}")
    }

    @Test fun `a late answer does not correct a word the user went back to`() {
        typeWithLateAnswer("helo")
        moveCursor(2)
        moveCursor(4)
        answer.countDown()
        rig.tap(' '.code)
        assertEquals("helo ", rig.text)
    }

    private fun moveCursor(position: Int) {
        val before = ShadowInputMethodService.selectionStart
        ShadowInputMethodService.selectionStart = position
        ShadowInputMethodService.selectionEnd = position
        latinIME.onUpdateSelection(before, before, position, position, ShadowInputMethodService.composingStart, ShadowInputMethodService.composingEnd)
        rig.idle()
    }

    @Test fun `without autocorrect a commit does not wait again`() {
        rig.setUp(settings = { latinIME.prefs().edit().putBoolean(Settings.PREF_AUTO_CORRECTION, false).commit() })
        bar.layOut()
        typeWithLateAnswer("helo")
        val start = System.nanoTime()
        latinIME.mInputLogic.javaClass.getDeclaredMethod("waitForLateSuggestions", SettingsValues::class.java, Boolean::class.java)
            .apply { isAccessible = true }.invoke(latinIME.mInputLogic, Settings.getValues(), true)
        val waited = (System.nanoTime() - start) / 1_000_000
        assertTrue(waited < Constants.GET_SUGGESTED_WORDS_TIMEOUT, "$waited ms")
        rig.tap(' '.code)
        assertEquals("helo ", rig.text)
    }
}
