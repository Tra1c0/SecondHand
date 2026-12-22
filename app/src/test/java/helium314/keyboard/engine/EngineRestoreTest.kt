// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.agent.AgentStorageContexts
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.personalization.PersonalizationHelper
import helium314.keyboard.latin.personalization.UserHistoryDictionary
import helium314.keyboard.latin.utils.ExecutorUtils
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ThreadPoolExecutor
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

/** Stage 121 (h F12): learned words of a language that is not in use, before and after a restored backup. */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class])
class EngineRestoreTest {
    init { RealEngine.load() }
    private val storage = AgentStorageContexts.keyboard(Robolectric.setupService(LatinIME::class.java))
    private val spanish = Locale.forLanguageTag("es")
    private fun history() = PersonalizationHelper.getUserHistoryDictionary(storage, spanish)
    private fun words() = checkNotNull(history().also { settle() }.readAllWordProperties(10_000)).filter { !it.mIsBeginningOfSentence }.map { it.mWord }.sorted()
    /** The dictionaries work on several threads, so a read may overtake a write: waits until all of them are free at the same time. */
    private fun settle() {
        val pool = ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD) as ThreadPoolExecutor
        val free = CountDownLatch(pool.corePoolSize)
        repeat(pool.corePoolSize) { pool.execute { free.countDown(); free.await() } }
        free.await()
    }
    private fun learn(word: String) {
        history()
        settle()
        UserHistoryDictionary.addToDictionary(history(), NgramContext(NgramContext.WordInfo("ayer")), word, true, (System.currentTimeMillis() / 1000).toInt())
        settle()
        history().onFinishInput() // writes the file
        settle()
        assertTrue(word in words())
    }

    @Test fun `asking for a word before the history is loaded does not crash`() {
        val pool = ExecutorUtils.getBackgroundExecutor(ExecutorUtils.KEYBOARD) as ThreadPoolExecutor
        settle()
        PersonalizationHelper.closeAllUserHistoryDictionaries()
        // all threads are busy: the dictionary is there, its file is not read yet
        val wait = CountDownLatch(1)
        repeat(pool.corePoolSize) { pool.execute { wait.await() } }
        try {
            assertEquals(Dictionary.NOT_A_PROBABILITY, history().getFrequency("hola"))
        } finally {
            wait.countDown()
        }
    }

    @Test fun `an inactive language reads the restored words`() {
        learn("restaurado")
        val file = checkNotNull(storage.filesDir.listFiles()).single { it.name.startsWith("UserHistoryDictionary.es") && it.name.endsWith(".dict") }
        val backup = File(storage.cacheDir, "backup").also { it.deleteRecursively(); file.copyRecursively(it) }
        learn("despues")
        // what restoring a backup does with the files
        PersonalizationHelper.closeAllUserHistoryDictionaries()
        file.deleteRecursively()
        backup.copyRecursively(file)
        assertEquals(false, "despues" in words(), words().toString())
        assertTrue("restaurado" in words(), words().toString())
        // and the end of the next field does not bring the old words back into the file
        history().onFinishInput()
        settle()
        PersonalizationHelper.closeAllUserHistoryDictionaries()
        assertEquals(false, "despues" in words(), words().toString())
    }
}
