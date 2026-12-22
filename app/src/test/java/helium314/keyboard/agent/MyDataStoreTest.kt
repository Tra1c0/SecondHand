// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import dev.agentkeyboard.core.suggest.SuggestKind
import helium314.keyboard.agent.security.AesGcmSecretCipher
import helium314.keyboard.agent.security.CredentialError
import helium314.keyboard.agent.security.CredentialFailure
import helium314.keyboard.agent.security.credentialContext
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import javax.crypto.KeyGenerator
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stage 45 "Meine Daten": encrypted like the AI keys, nothing before unlocking, cache only while unlocked. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MyDataStoreTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val aesKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private var locked = false
    private var cryptCalls = 0
    private val cipher = AesGcmSecretCipher { cryptCalls++; aesKey }
    private val store get() = MyDataStore(app, cipher) { !locked }
    private val directory get() = File(credentialContext(app).noBackupFilesDir, MyDataStore.DIRECTORY)
    private val data = MyData(name = "Erika Musterfrau", emails = listOf("erika@example.org", " erika@example.org "),
        phones = listOf("+49 30 1234567"), addresses = listOf("Hauptstraße 5\n10115 Berlin"), ibans = listOf("DE89 3704 0044 0532 0130 00"))
    private val defaultStore = MyDataCache.store

    private val defaultExecutor = MyDataCache.executor
    private val defaultToMain = MyDataCache.toMain

    @Before fun clear() {
        directory.listFiles()?.forEach { assertTrue(it.delete()) }
        app.prefs().edit().clear().commit()
        MyDataCache.runInlineForTest() // stage 64d: the read runs at once here; the background tests queue it themselves
        MyDataCache.store = { store }
    }

    @After fun tearDown() {
        MyDataCache.store = defaultStore
        MyDataCache.executor = defaultExecutor
        MyDataCache.toMain = defaultToMain
        MyDataCache.onLoaded = null
        MyDataCache.drop()
    }

    /** Stage 64d: the background thread and the main thread as queues the test runs by hand. */
    private val background = ArrayDeque<Runnable>()
    private val main = ArrayDeque<Runnable>()
    private fun queued() {
        MyDataCache.executor = java.util.concurrent.Executor { background.addLast(it) }
        MyDataCache.toMain = { main.addLast(it) }
    }
    private fun runBackground() { while (background.isNotEmpty()) background.removeFirst().run() }
    private fun runMain() { while (main.isNotEmpty()) main.removeFirst().run() }

    @Test fun startsEmptyAndRoundTripsEncryptedInCredentialProtectedNoBackupStorage() {
        assertTrue(store.read().isEmpty)
        assertTrue(directory.listFiles().isNullOrEmpty())
        store.save(data)
        val file = directory.listFiles()!!.single()
        assertEquals(MyDataStore.FILE, file.name)
        val raw = file.readBytes().toString(Charsets.ISO_8859_1)
        for (value in listOf("Erika", "example.org", "1234567", "Hauptstr", "DE89")) assertFalse(raw.contains(value), value)
        assertFalse(credentialContext(app).isDeviceProtectedStorage)
        assertFalse(directory.toPath().startsWith(app.filesDir.toPath()))
        assertFalse(app.prefs().all.values.any { it.toString().contains("Erika") })
        val read = store.read()
        assertEquals("Erika Musterfrau", read.name)
        // cleaned: one line, no repeats
        assertEquals(listOf("erika@example.org"), read.emails)
        assertEquals(listOf("Hauptstraße 5 10115 Berlin"), read.addresses)
        assertEquals(listOf("DE89 3704 0044 0532 0130 00"), read.entries(SuggestKind.IBAN))
        assertEquals(emptyList(), read.entries(SuggestKind.OTP))
        assertEquals(emptyList(), read.entries(SuggestKind.LINK))
        assertEquals("MyData(set)", read.toString())
    }

    @Test fun lockedMeansNoFileNoKeyAndNoCache() {
        store.save(data)
        assertEquals("Erika Musterfrau", MyDataCache.get(app, locked = false)!!.name)
        locked = true
        val callsBefore = cryptCalls
        for (operation in listOf<() -> Any?>({ store.read() }, { store.save(data) }, { store.delete() }))
            assertEquals(CredentialError.LOCKED, assertFailsWith<CredentialFailure> { operation() }.error)
        assertEquals(callsBefore, cryptCalls)
        // asked while locked: the cache is dropped, nothing is returned
        assertNull(MyDataCache.get(app, locked = true))
        // and it is not read again while the store refuses
        assertNull(MyDataCache.get(app, locked = false))
        locked = false
        // stage 64d (P6): the refusal is remembered in this field, the file is not tried again at every key
        val reads = MyDataCache.reads
        assertNull(MyDataCache.get(app, locked = false))
        assertEquals(reads, MyDataCache.reads)
        // the next field (or a lock, then unlocking) tries again
        MyDataCache.fieldStarted()
        assertEquals("Erika Musterfrau", MyDataCache.get(app, locked = false)!!.name)
        assertEquals(reads + 1, MyDataCache.reads)
    }

    @Test fun theFileIsReadAndDecryptedInTheBackgroundAndKeptOnTheMainThread() {
        store.save(data)
        queued()
        var loaded = 0
        MyDataCache.onLoaded = { loaded++ }
        val calls = cryptCalls
        // the first ask of a field starts the read and answers at once, without the data
        assertNull(MyDataCache.get(app, false))
        assertEquals(calls, cryptCalls, "nothing decrypted on the calling thread")
        assertEquals(1, background.size)
        // asked again while it runs: no second read
        assertNull(MyDataCache.get(app, false))
        assertEquals(1, background.size)
        assertEquals(1, MyDataCache.reads)
        runBackground()
        assertTrue(cryptCalls > calls, "decrypted on the background thread")
        assertNull(MyDataCache.get(app, false), "kept only on the main thread")
        assertEquals(0, loaded)
        runMain()
        assertEquals(1, loaded, "the keyboard is told once")
        assertEquals("Erika Musterfrau", MyDataCache.get(app, false)!!.name)
        assertEquals(1, MyDataCache.reads)
        assertTrue(background.isEmpty() && main.isEmpty())
    }

    @Test fun aFailedReadIsRememberedUntilTheNextFieldAndTheKeyboardIsNotTold() {
        store.save(data)
        locked = true // the store refuses (the user's storage is still locked), though the caller saw it unlocked
        queued()
        var loaded = 0
        MyDataCache.onLoaded = { loaded++ }
        assertNull(MyDataCache.get(app, false))
        runBackground(); runMain()
        assertEquals(0, loaded)
        locked = false
        for (i in 1..5) assertNull(MyDataCache.get(app, false), "key $i")
        assertTrue(background.isEmpty(), "not tried again at every key")
        assertEquals(1, MyDataCache.reads)
        MyDataCache.fieldStarted()
        assertNull(MyDataCache.get(app, false))
        runBackground(); runMain()
        assertEquals(1, loaded)
        assertEquals("Erika Musterfrau", MyDataCache.get(app, false)!!.name)
        // a tampered file fails the same way: remembered, not decrypted again until the next field
        MyDataCache.drop()
        val file = directory.listFiles()!!.single()
        file.writeBytes(file.readBytes().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() })
        assertNull(MyDataCache.get(app, false))
        runBackground(); runMain()
        val calls = cryptCalls
        assertNull(MyDataCache.get(app, false))
        assertTrue(background.isEmpty())
        assertEquals(calls, cryptCalls)
    }

    @Test fun anAnswerThatArrivesAfterTheKeyboardWasHiddenOrLockedIsThrownAway() {
        store.save(data)
        queued()
        var loaded = 0
        MyDataCache.onLoaded = { loaded++ }
        // hidden while the read runs (LatinIME.onFinishInputView drops the cache, review of stage 45, B7)
        assertNull(MyDataCache.get(app, false))
        runBackground()
        MyDataCache.drop()
        runMain()
        assertEquals(0, loaded)
        // nothing kept: the next ask reads again
        assertNull(MyDataCache.get(app, false))
        assertEquals(2, MyDataCache.reads)
        // locked while the read runs: the same
        runBackground()
        assertNull(MyDataCache.get(app, locked = true))
        runMain()
        assertEquals(0, loaded)
        assertNull(MyDataCache.get(app, locked = true))
        // saved while the read runs: the older answer is not kept either
        assertNull(MyDataCache.get(app, false))
        runBackground()
        locked = false
        MyDataCache.executor = java.util.concurrent.Executor { it.run() }
        store.save(MyData(name = "Max"))
        runMain()
        assertEquals(0, loaded)
        MyDataCache.toMain = { it.run() }
        assertEquals("Max", MyDataCache.get(app, false)!!.name)
        assertEquals(1, loaded)
    }

    @Test fun saveAndDeleteDropTheCache() {
        store.save(data)
        assertEquals("Erika Musterfrau", MyDataCache.get(app, false)!!.name)
        store.save(MyData(name = "Max"))
        assertEquals("Max", MyDataCache.get(app, false)!!.name)
        store.delete()
        assertTrue(MyDataCache.get(app, false)!!.isEmpty)
        assertTrue(directory.listFiles().isNullOrEmpty())
        // saving empty data removes the file
        store.save(data)
        store.save(MyData())
        assertTrue(directory.listFiles().isNullOrEmpty())
    }

    @Test fun tamperedFilesFailClosedWithoutDeletingThem() {
        store.save(data)
        val file = directory.listFiles()!!.single()
        val modified = file.readBytes().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
        file.writeBytes(modified)
        assertEquals(CredentialError.UNAVAILABLE, assertFailsWith<CredentialFailure> { store.read() }.error)
        assertContentEquals(modified, file.readBytes())
        assertNull(MyDataCache.get(app, false))
        file.writeBytes(ByteArray(20000))
        assertFailsWith<CredentialFailure> { store.read() }
    }

    @Test fun entriesAreBoundedAndNeverShownByToString() {
        val many = MyData(name = "x".repeat(500), emails = (1..10).map { "a$it@example.org" }).cleaned()
        assertEquals(MyData.MAX_LENGTH, many.name.length)
        assertEquals(MyData.MAX_ENTRIES, many.emails.size)
        assertFalse(many.toString().contains("example"))
        assertEquals("MyData(empty)", MyData().toString())
    }

    @Test fun aReadStillUnderWayWhenAnotherFieldStartsDoesNotCountForIt() {
        store.save(data)
        queued()
        locked = true // the read for the old field fails
        assertNull(MyDataCache.get(app, false))
        runBackground()
        MyDataCache.fieldStarted() // the next field starts before the answer arrives
        runMain()
        locked = false
        // the old failure does not count here: the new field reads
        assertNull(MyDataCache.get(app, false))
        assertEquals(2, MyDataCache.reads)
        runBackground(); runMain()
        assertEquals("Erika Musterfrau", MyDataCache.get(app, false)!!.name)
    }

    @Test fun emptyDataAreKeptButTheKeyboardIsNotTold() {
        queued()
        var loaded = 0
        MyDataCache.onLoaded = { loaded++ }
        assertNull(MyDataCache.get(app, false))
        runBackground(); runMain()
        assertEquals(0, loaded)
        assertTrue(MyDataCache.get(app, false)!!.isEmpty)
        assertTrue(background.isEmpty())
        assertEquals(1, MyDataCache.reads)
    }
}
