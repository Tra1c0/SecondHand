// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Stage 136: which emojis the owner takes for which words. Pure: the app reads and writes it ([encode], [parse]) and decides when it may
 * learn. Kept are single words, never a message: the up to [WORDS_PER_PICK] words that say most about it, each with the emojis taken
 * and how often. What is not used fades ([HALF_LIFE_DAYS]); the words not used for longest make room for new ones.
 *
 * A habit counts for its own word and, less, for words the model treats alike ("Sparring" for "Kickboxen"). An emoji taken for a word
 * that also got many others counts less than the only one it ever got.
 */
class EmojiHabits {
    /** What one word got: emoji -> how often, as of [day]. [language]: that of the message it was last taken in. */
    private class Habit(var day: Long, var language: String = "", val emojis: LinkedHashMap<String, Float> = LinkedHashMap()) {
        fun fadeTo(today: Long) {
            if (today <= day) return
            val factor = fading(today - day)
            emojis.entries.forEach { it.setValue(it.value * factor) }
            day = today
        }

        fun add(emoji: String, today: Long, most: Int) {
            fadeTo(today)
            emojis[emoji] = (emojis.remove(emoji) ?: 0f) + 1f
            while (emojis.size > most) emojis.remove(emojis.keys.filter { it != emoji }.minBy { emojis.getValue(it) }) // the new one stays
        }
    }

    /** The most that one of the words says for an emoji counts: many words a bit alike are no reason. */
    private fun Habit.addTo(said: HashMap<String, Float>, today: Long, share: Float) {
        val now = share * fading(today - day) / emojis.values.sum()
        for ((emoji, n) in emojis) said[emoji] = max(said[emoji] ?: 0f, now * n * n)
    }

    /** A word and its emojis, most taken first, for the page that shows them. */
    class Entry(val word: String, val emojis: List<String>)

    /** What the habits say about a message: [forWords] per emoji because of its words, [overall] because the emoji is taken often. */
    class Taste(val forWords: Map<String, Float>, val overall: Map<String, Float>) {
        val isEmpty: Boolean get() = forWords.isEmpty() && overall.isEmpty()
    }

    /** The word used last stands last. */
    private val words = LinkedHashMap<String, Habit>()
    private val all = Habit(0)
    /** The codes of [words] at length one, looked up when first needed; null: the model does not know the word. */
    private val codes = HashMap<String, FloatArray?>()

    val isEmpty: Boolean get() = words.isEmpty() && all.emojis.isEmpty()

    /** [emoji] was taken for a message with these [message] words. */
    fun learn(message: List<EmojiModel.Word>, emoji: String, today: Long) {
        if (emoji.isEmpty() || emoji.any { it.isWhitespace() || it == ':' }) return
        all.add(emoji, today, MAX_OVERALL)
        for ((word, _) in telling(message).filter { it.second >= MIN_TELLING }.take(WORDS_PER_PICK)) {
            val habit = words.remove(word.text) ?: Habit(today)
            habit.add(emoji, today, EMOJIS_PER_WORD)
            if (habit.language != word.language) { habit.language = word.language; codes.remove(word.text) }
            words[word.text] = habit
        }
        while (words.size > MAX_WORDS) words.keys.first().let { words.remove(it); codes.remove(it) }
    }

    private fun codeOfStored(word: String, habit: Habit, codeOf: (String, String) -> FloatArray?): FloatArray? =
        if (word in codes) codes[word] else codeOf(word, habit.language)?.let(::atLengthOne).also { codes[word] = it }

    /** Looks up the codes of all words now. */
    fun prepare(codeOf: (String, String) -> FloatArray?) = words.forEach { (word, habit) -> codeOfStored(word, habit, codeOf) }

    /** The words of a message with what they say about it, 1 for the one that says most. */
    private fun telling(message: List<EmojiModel.Word>): List<Pair<EmojiModel.Word, Float>> {
        val most = message.maxOfOrNull { it.weight } ?: return emptyList()
        return message.filter { it.text.length in 2..MAX_LETTERS }.map { it to (it.weight / most).pow(2) }.sortedByDescending { it.second }
    }

    /** What to add to the values of emojis for a message. [codeOf]: the code of a word in a language of the model. */
    fun taste(message: List<EmojiModel.Word>, today: Long, codeOf: (word: String, language: String) -> FloatArray?): Taste {
        val overall = all.emojis.mapValues { OVERALL * ln(1 + it.value * fading(today - all.day)) }.mapValues { min(it.value, MAX_OVERALL_BONUS) }
        if (words.isEmpty() || message.isEmpty()) return Taste(emptyMap(), overall)
        val times = HashMap<String, Float>()
        val stored by lazy(LazyThreadSafetyMode.NONE) { words.mapNotNull { (word, habit) -> codeOfStored(word, habit, codeOf)?.let { it to habit } } }
        for ((word, weight) in telling(message)) {
            if (weight < MIN_HEARD) continue
            val own = words[word.text]
            val said = HashMap<String, Float>()
            if (own != null) own.addTo(said, today, 1f)            // a word with habits of its own asks no others
            else codeOf(word.text, word.language)?.let(::atLengthOne)?.let { code ->
                for ((itsCode, habit) in stored) {
                    val alike = (dot(code, itsCode) - ALIKE_FROM) / (1 - ALIKE_FROM) * ALIKE
                    if (alike > 0f) habit.addTo(said, today, alike)
                }
            }
            // "morgen" tells little, even where nothing else in the message tells more
            for ((emoji, n) in said) times[emoji] = (times[emoji] ?: 0f) + weight * word.weight * n
        }
        return Taste(times.mapValues { min(MAX_BONUS, FOR_WORDS * ln(1 + STEEP * it.value)) }, overall)
    }

    /** The words with their emojis, the one used last first. */
    fun entries(): List<Entry> = words.entries.reversed().map { (word, habit) -> Entry(word, habit.emojis.entries.sortedByDescending { it.value }.map { it.key }) }

    fun forget(word: String) { words.remove(word); codes.remove(word) }

    /** One line per word: the word, the day, the emojis with their numbers, the language. The first line holds the overall numbers. */
    fun encode(): String = buildString {
        append(HEADER)
        fun line(word: String, habit: Habit) {
            append('\n').append(word).append('\t').append(habit.day).append('\t')
            append(habit.emojis.entries.joinToString(" ") { it.key + ":" + Math.round(it.value * 100) }).append('\t').append(habit.language)
        }
        line("", all)
        words.forEach { (word, habit) -> line(word, habit) }
    }

    companion object {
        private const val HEADER = "EH1"
        const val MAX_WORDS = 1000
        const val EMOJIS_PER_WORD = 8
        const val MAX_OVERALL = 200
        const val WORDS_PER_PICK = 3
        const val HALF_LIFE_DAYS = 120
        private const val MAX_LETTERS = 32
        /** So much a word must say about the message, compared with the word that says most, to be kept ... */
        private const val MIN_TELLING = 0.45f
        /** ... or to be asked. */
        private const val MIN_HEARD = 0.1f
        /** Words whose codes point this much the same way are alike; so do fewer than two in a thousand pairs of any two words. */
        private const val ALIKE_FROM = 0.7f
        private const val ALIKE = 0.5f
        /** An emoji taken once for a word gets 3.5 (it moves into the row), three times 5.6 (it leads the row). */
        private const val FOR_WORDS = 2.3f
        private const val STEEP = 3.5f
        private const val MAX_BONUS = 7f
        private const val OVERALL = 0.25f
        private const val MAX_OVERALL_BONUS = 1f

        private fun fading(days: Long): Float = if (days <= 0) 1f else 0.5.pow(days.toDouble() / HALF_LIFE_DAYS).toFloat()

        private fun atLengthOne(code: FloatArray): FloatArray? {
            val length = sqrt(code.fold(0f) { sum, x -> sum + x * x })
            return if (length > 0f) FloatArray(code.size) { code[it] / length } else null
        }

        private fun dot(a: FloatArray, b: FloatArray): Float { var sum = 0f; for (i in a.indices) sum += a[i] * b[i]; return sum }

        /** Reads what [encode] wrote; a line that cannot be read is left out, a text of another kind is empty. */
        fun parse(text: String?): EmojiHabits {
            val habits = EmojiHabits()
            val lines = text?.split('\n') ?: return habits
            if (lines.first() != HEADER) return habits
            for (line in lines.drop(1)) {
                val parts = line.split('\t')
                val day = parts.getOrNull(1)?.toLongOrNull() ?: continue
                val habit = Habit(day, parts.getOrNull(3).orEmpty())
                for (part in parts.getOrNull(2)?.split(' ').orEmpty()) {
                    val emoji = part.substringBeforeLast(':', "")
                    val times = part.substringAfterLast(':').toIntOrNull() ?: continue
                    if (emoji.isNotEmpty() && times > 0) habit.emojis[emoji] = times / 100f
                }
                if (habit.emojis.isEmpty()) continue
                if (parts[0].isEmpty()) { habits.all.day = day; habits.all.emojis.putAll(habit.emojis) } else habits.words[parts[0]] = habit
            }
            return habits
        }
    }
}
