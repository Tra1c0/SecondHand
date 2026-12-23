// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import dev.agentkeyboard.core.EmojiHabits
import dev.agentkeyboard.core.EmojiModel
import helium314.keyboard.latin.common.isEmoji
import helium314.keyboard.latin.settings.SettingsValues

/**
 * Stage 136: which emojis the owner takes for which words ([EmojiHabits]), for the row "Passt zum Text". Learned from every emoji picked
 * on the emoji page, in its search, in the strip or in the emoji row, together with the message before the cursor. Kept are the one to three
 * words that say most about the message, each with its emojis and how often, and how often each emoji was taken at all; never the message.
 * Pieces with a digit or an "@" are no words (codes, passwords, addresses). On this device only, never logged.
 *
 * Learned where the keyboard learns words too ([mayLearn]): with "Persönliche Vorschläge" on, not while learning is paused, not in
 * incognito, password fields, fields that forbid it or excluded apps, not on a locked device. There the message is not even read. Neither
 * beside an inserted private value nor after generated text, and everywhere only from words the owner wrote with the keyboard since the
 * field was opened ([SessionWords], `InputLogic.writtenBeforeEmoji`): pasted text and what stood there before is left out.
 */
object EmojiMemory {
    const val FILE = "agent_emoji_memory"
    private const val KEY = "habits"
    private const val DAY_MILLIS = 86_400_000L
    private val NO_WORD = Regex("[^ \\t\\r\\n]*[0-9@][^ \\t\\r\\n\\p{So}]*")

    private val lock = Any()
    private var habits: EmojiHabits? = null
    /** Counts up with every "forget everything": what was picked before it is not learned after it. */
    @Volatile private var generation = 0
    private val writer = LearningWrites.writer(lock) { context -> habits?.let { prefs(context).edit().putString(KEY, it.encode()).apply() } }

    private fun prefs(context: Context) = AgentStorageContexts.keyboard(context).getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private fun today() = System.currentTimeMillis() / DAY_MILLIS
    private fun loaded(context: Context): EmojiHabits =
        habits ?: EmojiHabits.parse(runCatching { prefs(context).getString(KEY, null) }.getOrNull()).also { habits = it }

    private fun isUsed(settings: SettingsValues) = EmojiSuggestions.isOn(settings) && settings.mUsePersonalizedDicts

    private fun mayLearn(context: Context, settings: SettingsValues?): Boolean =
        settings != null && isUsed(settings) && !settings.mLearningPaused &&
            !Memory.isBlocked(context, settings) && !Memory.deviceLocked(context)

    /** [text] without the pieces that hold a digit or an "@": codes, passwords, addresses; an emoji behind them stays. */
    @JvmStatic
    fun withoutCodes(text: CharSequence): String = NO_WORD.replace(text, " ")

    /** What [before] reads where the choice of an emoji may be learned, else null, and [before] is not asked. */
    @JvmStatic
    fun toLearn(context: Context, settings: SettingsValues?, before: () -> CharSequence?): CharSequence? =
        if (mayLearn(context, settings)) before() else null

    /**
     * [emoji] was picked for the message that [before] reads, called before the emoji is written. An emoji that already stands there is
     * the same choice once more ("😂😂😂") and does not count again. [replaced]: the word whose place it takes, the last one of
     * [before]; it counts only if it is one, not a beginning ("geburtst").
     */
    @JvmStatic @JvmOverloads
    fun picked(context: Context, emoji: String?, settings: SettingsValues?, replaced: String = "", before: () -> CharSequence?) {
        if (emoji == null || !mayLearn(context, settings) || !isEmoji(emoji)) return
        val message = EmojiSuggestions.message(before() ?: return)
        if (replaced.isEmpty() && message.trimEnd().endsWith(emoji)) return
        val layout = ForeignWords.languageOf(settings)
        val asOf = generation
        val app = context.applicationContext ?: context
        EmojiSuggestions.withModel(app) { model ->
            val isWord = model.read(replaced, layout).words.all { model.codeOf(it.text, it.language) != null }
            val words = model.read(withoutCodes(if (isWord) message else message.removeSuffix(replaced)), layout).words
            synchronized(lock) {
                if (asOf != generation) return@synchronized
                loaded(app).learn(words, model.spelled(emoji), today())
                writer.changed(app)
            }
        }
    }

    /** What the owner took for such words; null when nothing personal is to be shown, as in excluded apps. */
    fun taste(context: Context, settings: SettingsValues, model: EmojiModel, reading: EmojiModel.Reading): EmojiHabits.Taste? {
        if (!isUsed(settings) || Memory.isBlocked(context, settings)) return null
        return synchronized(lock) { loaded(context).taste(reading.words, today(), model::codeOf) }
    }

    /** Off the main thread, once the model is read: the file and the codes of the words in it, so the first row does not wait for them. */
    fun prepare(context: Context, model: EmojiModel) = synchronized(lock) { loaded(context).prepare(model::codeOf) }

    /** The words with their emojis, the one used last first (page "Was ich mir gemerkt habe"). */
    fun all(context: Context): List<EmojiHabits.Entry> = synchronized(lock) { loaded(context).entries() }

    /** Nothing is kept, neither for a word nor how often an emoji was taken at all. */
    fun isEmpty(context: Context): Boolean = synchronized(lock) { loaded(context).isEmpty }

    /** Forgets [word]; throws when that is not saved. */
    fun delete(context: Context, word: String) {
        synchronized(lock) {
            loaded(context).forget(word)
            writer.changed(context, now = true)
        }
        LearningWrites.requireSaved(prefs(context))
    }

    /** Forgets everything; throws when that is not saved. */
    fun clear(context: Context) {
        synchronized(lock) {
            generation++
            habits = EmojiHabits()
            writer.drop()
            check(prefs(context).edit().clear().commit())
        }
    }

    /** Tests: the file is read again. */
    fun resetForTest() = synchronized(lock) { writer.drop(); habits = null }
}
