// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Stage 64d (P11): the learning stores write on a background thread, batched; the end of a field and of the keyboard
 * write out. The background thread is a queue the test runs by hand ([LearningWrites.queueForTest]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class], qualifiers = "de")
class LearningWritesTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val queue = ArrayDeque<Runnable>()

    private fun settings(vararg flags: Pair<String, Boolean>): SettingsValues {
        val edit = latinIME.prefs().edit().clear()
        flags.forEach { (key, value) -> edit.putBoolean(key, value) }
        edit.commit()
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
        return Settings.getValues()
    }
    private val learn = AgentPreferences.AUTOCORRECT_LEARN_TYPOS to true
    private val reject = AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED to true

    /** What the store's file holds now (as the next start would read it), not what the store keeps in memory. */
    private fun stored(file: String): String =
        AgentStorageContexts.keyboard(latinIME).getSharedPreferences(file, Context.MODE_PRIVATE).all.values.joinToString()

    private fun runQueue() { while (queue.isNotEmpty()) queue.removeFirst().run() }

    @Before fun setUp() {
        TypoMemory.clear(latinIME)
        RejectedCorrections.clear(latinIME)
        FieldCorrectionMemory.clear(latinIME)
        LearningWrites.queueForTest(queue)
    }

    @After fun tearDown() {
        LearningWrites.runInlineForTest()
        TypoMemory.clear(latinIME)
        RejectedCorrections.clear(latinIME)
        FieldCorrectionMemory.clear(latinIME)
        queue.clear()
        settings()
    }

    @Test fun twoChangesAreOneWriteAndNoneOnTheCallingThread() {
        val s = settings(learn)
        TypoMemory.confirm(latinIME, "Hsus", "Haus", null, s)
        TypoMemory.confirm(latinIME, "Hsus", "Haus", "das", s)
        assertFalse(stored(TypoMemory.FILE).contains("hsus"), "nothing written on the calling thread")
        assertEquals(0, LearningWrites.writes.get())
        assertEquals(1, queue.size, "two changes ask for one write")
        // what the keyboard knows does not wait for the file
        assertEquals(listOf(TypoMemory.Entry("hsus", "haus", 2, "de")), TypoMemory.all(latinIME))
        runQueue()
        assertEquals(1, LearningWrites.writes.get())
        assertTrue(stored(TypoMemory.FILE).contains("hsus"))
        // the file holds both changes: read again as after a restart
        TypoMemory.resetForTest()
        assertEquals(listOf(TypoMemory.Entry("hsus", "haus", 2, "de")), TypoMemory.all(latinIME))
    }

    @Test fun eachStoreWritesItsOwnFileOnceForItsChanges() {
        val s = settings(learn, reject)
        RejectedCorrections.remember(latinIME, "henlo", "hello", s)
        RejectedCorrections.confirm(latinIME, "teh", "the", s)
        FieldCorrectionMemory.observed(latinIME, "Bahnhfo", "Bahnhof", 1L, 10, s)
        FieldCorrectionMemory.observed(latinIME, "Bahnhfo", "Bahnhof", 2L, 10, s) // learned now
        assertFalse(stored(RejectedCorrections.FILE).contains("henlo"))
        assertFalse(stored(FieldCorrectionMemory.FILE).contains("bahnhfo"))
        assertEquals(2, queue.size, "one write per store")
        runQueue()
        assertEquals(2, LearningWrites.writes.get())
        assertTrue(stored(RejectedCorrections.FILE).contains("henlo") && stored(RejectedCorrections.FILE).contains("teh"))
        assertTrue(stored(FieldCorrectionMemory.FILE).contains("bahnhfo"))
        RejectedCorrections.resetForTest()
        FieldCorrectionMemory.resetForTest()
        assertTrue(RejectedCorrections.contains(latinIME, "henlo", "hello"))
        assertEquals("Bahnhof", FieldCorrectionMemory.learnedFor(latinIME, "bahnhfo", "de"))
    }

    @Test fun aChangeSurvivesTheEndOfTheFieldWithoutWaitingForTheDelay() {
        val s = settings(learn)
        TypoMemory.confirm(latinIME, "Hsus", "Haus", null, s)
        val delayed = queue.removeFirst()
        assertTrue(queue.isEmpty())
        // the keyboard is hidden: the field ends (AgentEditorController.finishEditor), the write is handed over now
        latinIME.onFinishInputView(true)
        assertEquals(1, queue.size)
        assertFalse(stored(TypoMemory.FILE).contains("hsus"), "handed to the background thread, not written on the main thread")
        queue.removeFirst().run()
        assertTrue(stored(TypoMemory.FILE).contains("hsus"))
        // the delayed write finds nothing left to write
        delayed.run()
        assertEquals(1, LearningWrites.writes.get())
        // nothing waits: the next field end hands nothing over
        latinIME.onFinishInputView(true)
        assertTrue(queue.isEmpty())
    }

    @Test fun theEndOfTheKeyboardWritesOnTheCallingThread() {
        val s = settings(learn, reject)
        TypoMemory.confirm(latinIME, "Hsus", "Haus", null, s)
        RejectedCorrections.remember(latinIME, "henlo", "hello", s)
        LearningWrites.flush() // what AgentEditorController.destroy calls after the field ended
        assertTrue(stored(TypoMemory.FILE).contains("hsus"))
        assertTrue(stored(RejectedCorrections.FILE).contains("henlo"))
        assertEquals(2, LearningWrites.writes.get())
        runQueue()
        assertEquals(2, LearningWrites.writes.get(), "the waiting writes find nothing left")
    }

    @Test fun clearingVoidsAWaitingWriteAndDeletingOnThePageIsWrittenAtOnce() {
        val s = settings(learn)
        TypoMemory.confirm(latinIME, "Hsus", "Haus", null, s)
        TypoMemory.clear(latinIME)
        runQueue()
        assertEquals(0, LearningWrites.writes.get(), "the cleared store is not written back")
        assertFalse(stored(TypoMemory.FILE).contains("hsus"))
        TypoMemory.resetForTest()
        assertTrue(TypoMemory.all(latinIME).isEmpty())
        LearningWrites.queueForTest(queue)
        // the owner deletes a learned pair on the page: it must not come back after a restart, so no waiting
        FieldCorrectionMemory.observed(latinIME, "Bahnhfo", "Bahnhof", 1L, 10, s)
        FieldCorrectionMemory.observed(latinIME, "Bahnhfo", "Bahnhof", 2L, 10, s)
        runQueue()
        assertTrue(stored(FieldCorrectionMemory.FILE).contains("bahnhfo"))
        val entry = FieldCorrectionMemory.all(latinIME).single()
        FieldCorrectionMemory.delete(latinIME, entry)
        assertTrue(queue.isEmpty())
        assertFalse(stored(FieldCorrectionMemory.FILE).contains("bahnhfo"))
        // adopting a candidate on the page the same
        FieldCorrectionMemory.observed(latinIME, "Strasse", "Straße", 3L, 5, s)
        runQueue()
        FieldCorrectionMemory.adopt(latinIME, FieldCorrectionMemory.all(latinIME).single())
        assertTrue(queue.isEmpty())
        FieldCorrectionMemory.resetForTest()
        assertEquals("Straße", FieldCorrectionMemory.learnedFor(latinIME, "strasse", "de"))
        assertNull(FieldCorrectionMemory.learnedFor(latinIME, "bahnhfo", "de"))
    }

    @Test fun theMemoryIsReadInTheBackgroundWhenAFieldStarts() {
        latinIME.prefs().edit().putBoolean(AgentPreferences.MEMORY, true).commit()
        Memory.resetForTest()
        Memory.dropBackgroundWritesForTest() // the background thread never runs here
        latinIME.onStartInputView(EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false)
        assertFalse(Memory.loadedForTest(), "not read on the main thread at the field start")
        Memory.resetForTest() // the background thread runs at once
        latinIME.onStartInputView(EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false)
        assertTrue(Memory.loadedForTest(), "read on the background thread when the field started")
        // with the memory off nothing is read
        latinIME.prefs().edit().putBoolean(AgentPreferences.MEMORY, false).commit()
        Memory.resetForTest()
        latinIME.onStartInputView(EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false)
        assertFalse(Memory.loadedForTest())
        Memory.resetForTest()
    }
}
