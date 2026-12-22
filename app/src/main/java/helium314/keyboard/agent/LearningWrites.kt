// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stage 64d (P11): the learning stores [TypoMemory], [RejectedCorrections] and [FieldCorrectionMemory] build their file
 * and hand it to the preferences on one background thread, no longer on the main thread at every learned pair. A change
 * asks for a write after [DELAY_MILLIS]; every change made until that write runs goes into it (two changes, one write).
 * The end of a field ([writeSoon], from `AgentEditorController.finishEditor`) hands what waits to the background thread
 * at once; the end of the keyboard ([flush], from `AgentEditorController.destroy`) writes it on the calling thread.
 * What the owner deletes on a settings page is written at once ([Writer.changed] with `now`), and "clear" still commits
 * at once; a write that waits then finds nothing left to write.
 *
 * The file is built under the store's own lock on the background thread (review of 64d): the main thread or the
 * suggestion thread waits only if it uses the store while a write runs, at most once per write instead of at every change.
 *
 * Only the timing changes: what is written, where and when it is read stays as before. If the process is killed while
 * the keyboard is open, the changes of the last [DELAY_MILLIS] at most are lost (before stage 64d: the few milliseconds
 * `apply()` needed); the learned pairs are confirmations, losing one costs one more confirmation.
 */
object LearningWrites {
    const val DELAY_MILLIS = 5_000L

    private val scheduler by lazy {
        Executors.newSingleThreadScheduledExecutor { Thread(it, "agent-learning-save").apply { isDaemon = true } }
    }
    /** Runs a write after [DELAY_MILLIS]; replaced in tests. */
    @JvmStatic var later: (Runnable) -> Unit = { scheduler.schedule(it, DELAY_MILLIS, TimeUnit.MILLISECONDS) }
    /** Runs a write at once on the background thread; replaced in tests. */
    @JvmStatic var soon: (Runnable) -> Unit = { scheduler.execute(it) }

    private val writers = CopyOnWriteArrayList<Writer>()
    /** How many writes the stores made (tests; a count, never content). */
    @JvmField val writes = AtomicInteger()

    /**
     * The writes of one store. [lock] is the store's own lock: every change and every write happen under it, so a write
     * sees a whole change and "clear" can void a waiting write.
     */
    class Writer internal constructor(private val lock: Any, private val write: (Context) -> Unit) {
        private var pending = false
        private var context: Context? = null

        /** Under the store's lock, after a change: a write is asked for (if none waits), or made here when [now]. */
        fun changed(context: Context, now: Boolean = false) {
            synchronized(lock) {
                this.context = context.applicationContext ?: context
                if (!pending) {
                    pending = true
                    if (!now) later(Runnable { writeNow() })
                }
                if (now) writeNow()
            }
        }

        /** Writes what waits, on the calling thread; nothing when nothing waits. Never throws. */
        fun writeNow() {
            synchronized(lock) {
                if (!pending) return
                pending = false
                val target = context ?: return
                writes.incrementAndGet()
                try { write(target) } catch (_: Exception) { } // like apply() before: a failed write is not retried
            }
        }

        /** Under the store's lock: everything was written another way ("clear" commits at once), nothing waits. */
        fun drop() { synchronized(lock) { pending = false } }

        internal val waiting: Boolean get() = synchronized(lock) { pending }
    }

    /**
     * Stage 125 (review): waits until everything changed in [prefs] is in its file, and throws when it is not. An `apply()` before it that
     * failed is made up for here: the file is older than the memory then, and an empty commit writes it again.
     */
    internal fun requireSaved(prefs: SharedPreferences) = check(prefs.edit().commit()) { "NOT_SAVED" }

    /** A writer for the store guarded by [lock]; [write] writes its current state (under [lock]). */
    internal fun writer(lock: Any, write: (Context) -> Unit): Writer = Writer(lock, write).also { writers += it }

    /** The end of a field: what waits goes to the background thread now, not after [DELAY_MILLIS]. Never throws. */
    @JvmStatic fun writeSoon() {
        for (w in writers) if (w.waiting) runCatching { soon(Runnable { w.writeNow() }) }
    }

    /** The end of the keyboard: what waits is written on the calling thread. Never throws. */
    @JvmStatic fun flush() {
        for (w in writers) w.writeNow()
    }

    /** Tests: writes wait in [queue] until the test runs them; the counter starts at zero. */
    internal fun queueForTest(queue: ArrayDeque<Runnable>) {
        flush()
        later = { queue.addLast(it) }
        soon = { queue.addLast(it) }
        writes.set(0)
    }

    /** Tests: writes run at once on the calling thread, as before stage 64d. */
    internal fun runInlineForTest() {
        flush()
        later = { it.run() }
        soon = { it.run() }
    }
}
