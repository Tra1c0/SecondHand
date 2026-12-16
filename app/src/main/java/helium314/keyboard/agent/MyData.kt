// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import dev.agentkeyboard.core.suggest.SuggestKind
import helium314.keyboard.agent.security.CredentialError
import helium314.keyboard.agent.security.CredentialFailure
import helium314.keyboard.agent.security.SecretCipher
import helium314.keyboard.agent.security.androidSecretCipher
import helium314.keyboard.agent.security.credentialAccessAllowed
import helium314.keyboard.agent.security.credentialContext
import helium314.keyboard.agent.security.readBounded
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Stage 45 "Meine Daten": the owner's own name, e-mail addresses, phone numbers, addresses and
 * IBANs, optional and empty at first. Offered as strip chips in matching fields and after cue words
 * ([FieldSuggestionChips]); never secrets, never passwords. [toString] shows no value.
 */
class MyData(
    val name: String = "",
    val emails: List<String> = emptyList(),
    val phones: List<String> = emptyList(),
    val addresses: List<String> = emptyList(),
    val ibans: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = name.isEmpty() && emails.isEmpty() && phones.isEmpty() && addresses.isEmpty() && ibans.isEmpty()

    /** The entries for [kind], in the order typed; empty for kinds that only come from clips. */
    fun entries(kind: SuggestKind): List<String> = when (kind) {
        SuggestKind.NAME -> listOfNotNull(name.takeIf { it.isNotEmpty() })
        SuggestKind.EMAIL -> emails
        SuggestKind.PHONE -> phones
        SuggestKind.ADDRESS -> addresses
        SuggestKind.IBAN -> ibans
        SuggestKind.OTP, SuggestKind.LINK -> emptyList()
    }

    /** Trimmed, single-line, bounded, without empty or repeated entries. */
    fun cleaned(): MyData = MyData(clean(name), list(emails), list(phones), list(addresses), list(ibans))

    override fun toString() = "MyData(${if (isEmpty) "empty" else "set"})"
    override fun equals(other: Any?) = other is MyData && other.name == name && other.emails == emails && other.phones == phones &&
        other.addresses == addresses && other.ibans == ibans
    override fun hashCode() = listOf(name, emails, phones, addresses, ibans).hashCode()

    companion object {
        /** Entries per kind. */
        const val MAX_ENTRIES = 3
        /** Characters per entry. */
        const val MAX_LENGTH = 200

        private fun clean(value: String) = value.replace(Regex("[\\r\\n\\t]+"), " ").trim().take(MAX_LENGTH)
        private fun list(values: List<String>) = values.map(::clean).filter { it.isNotEmpty() }.distinct().take(MAX_ENTRIES)

        internal fun fromJson(json: String): MyData {
            val o = JSONObject(json)
            require(o.optInt("v") == 1)
            fun array(key: String) = o.optJSONArray(key)?.let { a -> (0 until minOf(a.length(), MAX_ENTRIES * 2)).map { a.optString(it) } }.orEmpty()
            return MyData(o.optString("name"), array("emails"), array("phones"), array("addresses"), array("ibans")).cleaned()
        }
    }

    internal fun toJson(): String = JSONObject().apply {
        put("v", 1)
        put("name", name)
        put("emails", JSONArray(emails))
        put("phones", JSONArray(phones))
        put("addresses", JSONArray(addresses))
        put("ibans", JSONArray(ibans))
    }.toString()
}

/**
 * Encrypted store of [MyData], the same mechanism as the AI keys ([helium314.keyboard.agent.security.EncryptedCredentialStore]):
 * AES-256-GCM with its own key in the Android Keystore, file `agent_my_data/data.sealed` in the
 * credential-protected (CE) `noBackupFilesDir`, so never in a backup and never before the first
 * unlock (Direct Boot, P134/P145). Every access first checks [unlocked]; locked means
 * [CredentialError.LOCKED] before any file or key is touched.
 */
class MyDataStore(
    context: Context,
    cipher: SecretCipher? = null,
    private val unlocked: () -> Boolean = { credentialAccessAllowed(context) },
) {
    private val storageContext = credentialContext(context.applicationContext)
    private val directory get() = File(storageContext.noBackupFilesDir, DIRECTORY)
    private val cipher = cipher ?: androidSecretCipher(KEY_ALIAS) { directory.listFiles().isNullOrEmpty() }
    private val file get() = AtomicFile(File(directory, FILE))

    private fun checkAccess() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) throw CredentialFailure(CredentialError.UNSUPPORTED)
        if (!runCatching(unlocked).getOrDefault(false)) throw CredentialFailure(CredentialError.LOCKED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && storageContext.isDeviceProtectedStorage)
            throw CredentialFailure(CredentialError.UNAVAILABLE)
    }

    /** The stored data, or empty data when nothing is stored. Throws [CredentialFailure] when locked or unreadable. */
    fun read(): MyData = synchronized(lock) {
        checkAccess()
        val target = file
        if (!target.baseFile.exists() && !File(target.baseFile.path + ".bak").exists()) return@synchronized MyData()
        try {
            val sealed = target.openRead().use { it.readBounded(MAX_FILE_BYTES) }
            val plain = cipher.open(sealed, AAD)
            try { MyData.fromJson(plain.toString(Charsets.UTF_8)) } finally { plain.fill(0) }
        } catch (_: Exception) { throw CredentialFailure(CredentialError.UNAVAILABLE) }
    }

    /** Saves [data] (cleaned); empty data removes the file. */
    fun save(data: MyData) = synchronized(lock) {
        checkAccess()
        val cleaned = data.cleaned()
        if (cleaned.isEmpty) return@synchronized delete()
        val bytes = cleaned.toJson().toByteArray(Charsets.UTF_8)
        try {
            val sealed = cipher.seal(bytes, AAD)
            check(sealed.size <= MAX_FILE_BYTES)
            check(directory.isDirectory || directory.mkdirs())
            val target = file
            val output = target.startWrite()
            try { output.write(sealed); target.finishWrite(output) }
            catch (failure: Exception) { target.failWrite(output); throw failure }
        } catch (_: Exception) {
            throw CredentialFailure(CredentialError.UNAVAILABLE)
        } finally {
            bytes.fill(0)
            MyDataCache.drop()
        }
    }

    fun delete() = synchronized(lock) {
        checkAccess()
        file.delete()
        MyDataCache.drop()
        if (file.baseFile.exists()) throw CredentialFailure(CredentialError.UNAVAILABLE)
    }

    companion object {
        const val DIRECTORY = "agent_my_data"
        const val FILE = "data.sealed"
        private const val KEY_ALIAS = "agent.mydata.v1"
        private val AAD = "AgentKeyboard/MyData/v1".toByteArray(Charsets.UTF_8)
        private const val MAX_FILE_BYTES = 16384
        private val lock = Any()
    }
}

/**
 * What the keyboard read from [MyDataStore], kept in memory only while the device stays unlocked:
 * [get] drops it as soon as it is asked while locked, and every save or delete drops it. Read only
 * when a field or a cue asks for own data, never at start.
 *
 * Stage 64d (P6): the file is read and decrypted on a background thread ([executor]), never on the main thread. The
 * first [get] of a field starts the read and returns null; the answer arrives on the main thread ([toMain]) and is
 * kept only if nothing dropped the cache in between (keyboard hidden, locked, saved, deleted) and no other field started,
 * and then [onLoaded] tells the keyboard (not for empty data), which builds the strip again if a strip of the field
 * asked for the data in vain (`AgentEditorController.myDataLoaded`). A failed read is remembered until the next
 * field ([fieldStarted]) or [drop] (keyboard hidden, locked): it is not tried again at every key.
 */
object MyDataCache {
    @Volatile private var cached: MyData? = null
    @Volatile private var failed = false
    @Volatile private var loading = false
    /** [drop] may come from a save on another thread: it and [arrived] change the state under this lock. */
    private val lock = Any()
    /** Raised by [drop]: an answer of a read started before is thrown away. */
    private val generation = java.util.concurrent.atomic.AtomicInteger()
    /** Replaced in tests. */
    @JvmStatic var store: (Context) -> MyDataStore = { MyDataStore(it) }
    /** Where the file is read and decrypted; replaced in tests. */
    @JvmStatic var executor: java.util.concurrent.Executor =
        java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "agent-mydata-read").apply { isDaemon = true } }
    /** Hands the answer to the main thread; replaced in tests. */
    @JvmStatic var toMain: (Runnable) -> Unit = { android.os.Handler(android.os.Looper.getMainLooper()).post(it) }
    /** On the main thread when a read brought data (not after a failure). Set by the keyboard; nothing in it may throw. */
    @JvmStatic var onLoaded: (() -> Unit)? = null
    /** How often a read was started (tests). */
    @Volatile var reads = 0
        private set

    /**
     * The owner's data, or null while locked, unreadable or still being read. Called on the main thread; never reads
     * the file here.
     */
    fun get(context: Context, locked: Boolean): MyData? {
        if (locked) { drop(); return null }
        cached?.let { return it }
        val started = synchronized(lock) {
            if (failed || loading) return null
            loading = true
            reads++
            generation.get()
        }
        val app = context.applicationContext ?: context
        try {
            executor.execute {
                val read = try { store(app).read() } catch (e: Exception) { null }
                toMain(Runnable { arrived(started, read) })
            }
        } catch (_: Exception) {
            synchronized(lock) { if (generation.get() == started) loading = false } // no thread: asked again next time
            return null
        }
        return cached // set already when the seams run at once (tests)
    }

    /** On the main thread: the answer of the read started at [started]. */
    private fun arrived(started: Int, read: MyData?) {
        val data = synchronized(lock) {
            if (generation.get() != started) return // hidden, locked, saved or deleted in between: not kept
            loading = false
            if (read == null) { failed = true; return }
            cached = read
            read
        }
        // nothing to show for empty data (review of 64d): kept, so it is not read again, but the strip stays as it is
        if (!data.isEmpty) runCatching { onLoaded?.invoke() }
    }

    /**
     * A new field starts: a failed read may be tried again there, and the answer of a read still under way for the old
     * field is thrown away (review of 64d: its failure would otherwise count for the new field). What was read stays.
     */
    fun fieldStarted() = synchronized(lock) {
        if (loading) { generation.incrementAndGet(); loading = false }
        failed = false
    }

    /** Forgets what was read, a failure and a read under way (its answer is thrown away). */
    fun drop() = synchronized(lock) {
        generation.incrementAndGet()
        cached = null
        failed = false
        loading = false
    }

    /** Tests: reads run at once on the calling thread; the counter starts at zero ([onLoaded] stays the keyboard's). */
    internal fun runInlineForTest() {
        drop()
        executor = java.util.concurrent.Executor { it.run() }
        toMain = { it.run() }
        reads = 0
    }
}
