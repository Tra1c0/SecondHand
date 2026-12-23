// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.Normalizer
import java.util.Locale
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Stage 136: which emojis fit a whole message, in German, English and Spanish. Pure, offline and without learning on its own: the
 * numbers come from `emoji_model.bin`, which `tools/emoji_model/build.py` makes on a computer; here they are looked up and added.
 *
 * A message is a sum over its words. Every word has a short code ([rank] numbers); rare words count more than frequent ones. Words
 * and pairs of words of the example messages have a code of their own on top. The sum times a table "code -> emoji" gives a value
 * per emoji, to which its general frequency and the words' own keywords are added. The last number of a code says "nothing fits": then
 * there is no row, and neither when the best emoji is only a guess. The number before it says "this is grave" (death, illness, violence,
 * despair), a word or phrase of a list weighs in, see [carefulBits]: then only sober emojis are shown.
 *
 * `tools/emoji_model/model.py` does the same step by step; `EmojiModelTest` compares both on a list of messages. Change them together.
 */
class EmojiModel private constructor(bytes: ByteArray) {
    private val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    private val rank: Int
    private val keywordWeight: Float
    private val quiet: Float
    private val grave: Float
    /** Every emoji the model can offer, as the emoji page writes it. */
    val emojis: List<String>
    private val bias: FloatArray
    /** One row of [rank] numbers per emoji. */
    private val toEmoji: FloatArray
    private val masks: List<IntArray>
    private val careful = HashMap<String, Int>()
    private val learned: Codes
    private val languages = LinkedHashMap<String, Language>()

    init {
        val magic = ByteArray(4); data.get(magic)
        require(String(magic, Charsets.US_ASCII) == MAGIC) { "not an emoji model" }
        rank = data.short.toInt() and 0xFFFF
        val count = data.short.toInt() and 0xFFFF
        keywordWeight = data.float
        quiet = data.float
        grave = data.float
        val names = ByteArray(data.int); data.get(names)
        emojis = String(names, Charsets.UTF_8).split('\n')
        require(emojis.size == count && rank % 2 == 0) { "broken emoji model" }
        bias = floats(count)
        val scale = floats(rank)
        toEmoji = FloatArray(count * rank) { data.get() * scale[it % rank] }
        masks = List(data.get().toInt()) { IntArray(data.short.toInt()) { data.short.toInt() and 0xFFFF } }
        val listed = Table().all()
        val bits = skip(listed.size)
        listed.forEachIndexed { i, words -> careful[words] = data.get(bits + i).toInt() }
        val learnedScale = floats(rank)
        learned = Codes(Table(), learnedScale)
        val wordScale = floats(rank)
        repeat(data.get().toInt()) {
            val tag = String(byteArrayOf(data.get(), data.get()), Charsets.US_ASCII)
            languages[tag] = Language(tag, Table(), wordScale)
        }
        require(!data.hasRemaining()) { "broken emoji model" }
    }

    private fun floats(n: Int) = FloatArray(n) { data.float }

    /** Where the next [n] bytes begin; goes on behind them. */
    private fun skip(n: Int): Int = data.position().also { data.position(it + n) }

    /** Sorted words: every 16th in full, the others as the letters they share with the one before and the rest. */
    private inner class Table {
        val size = data.int
        private val bytes = data.int
        private val places = skip(4 * ((size + 15) / 16))
        private val text = skip(bytes)

        /** The row of [word], or -1. */
        fun find(word: String): Int {
            val key = word.toByteArray(Charsets.UTF_8)
            if (key.size > 255 || size == 0) return -1
            var low = 0
            var high = (size + 15) / 16 - 1
            while (low < high) {                                   // the last block that does not begin behind the word
                val mid = (low + high + 1) ushr 1
                if (compare(text + data.getInt(places + 4 * mid), key) <= 0) low = mid else high = mid - 1
            }
            var at = text + data.getInt(places + 4 * low)
            var same = 0                                           // so many bytes of the word before are those of the key
            for (row in 16 * low until min(size, 16 * low + 16)) {
                val shared = data.get(at).toInt() and 0xFF
                val own = data.get(at + 1).toInt() and 0xFF
                if (shared < same) return -1                       // the words are past the key
                if (shared == same) {
                    var i = 0
                    while (i < own && same < key.size && data.get(at + 2 + i) == key[same]) { i++; same++ }
                    if (i == own && same == key.size) return row
                }
                at += 2 + own
            }
            return -1
        }

        fun all(): List<String> {
            var at = text
            var last = ByteArray(0)
            return List(size) {
                val shared = data.get(at).toInt() and 0xFF
                val own = data.get(at + 1).toInt() and 0xFF
                last = ByteArray(shared + own) { i -> if (i < shared) last[i] else data.get(at + 2 + i - shared) }
                at += 2 + own
                String(last, Charsets.UTF_8)
            }
        }

        /** Compares the word written in full at [at] with [key], byte by byte. */
        private fun compare(at: Int, key: ByteArray): Int {
            val length = data.get(at + 1).toInt() and 0xFF
            for (i in 0 until min(length, key.size)) {
                val d = (data.get(at + 2 + i).toInt() and 0xFF) - (key[i].toInt() and 0xFF)
                if (d != 0) return d
            }
            return length - key.size
        }
    }

    /** Words with a code of [rank] numbers of four bits each. */
    private open inner class Codes(val words: Table, private val scale: FloatArray, zipf: Boolean = false) {
        protected val frequencies = if (zipf) skip(words.size) else -1
        private val codes = skip(words.size * rank / 2)

        fun addTo(sum: FloatArray, row: Int, weight: Float) {
            val at = codes + row * rank / 2
            for (i in 0 until rank / 2) {
                val b = data.get(at + i).toInt()
                sum[2 * i] += weight * scale[2 * i] * (b shl 28 shr 28)
                sum[2 * i + 1] += weight * scale[2 * i + 1] * (b shl 24 shr 28)
            }
        }
    }

    private inner class Language(val tag: String, words: Table, scale: FloatArray) : Codes(words, scale, zipf = true) {
        private val counts = skip(words.size)
        /** The number of keywords before every 16th word. */
        private val before = IntArray(words.size / 16 + 1)
        private val keywords: Int

        init {
            var sum = 0
            for (row in 0 until words.size) {
                if (row % 16 == 0) before[row / 16] = sum
                sum += data.get(counts + row)
            }
            keywords = skip(3 * sum)
        }

        /** How frequent the word is: the logarithm of its number in a billion words. */
        fun zipf(row: Int): Float = (data.get(frequencies + row).toInt() and 0xFF) / 16f

        fun addKeywords(sum: FloatArray, row: Int, weight: Float) {
            var at = before[row / 16]
            for (r in row / 16 * 16 until row) at += data.get(counts + r)
            repeat(data.get(counts + row).toInt()) {
                val place = keywords + 3 * at++
                sum[data.getShort(place).toInt() and 0xFFFF] += weight * (data.get(place + 2).toInt() and 0xFF) / 255f
            }
        }
    }

    /** A word of the message as the tables know it. [part]: how much of the typed word it stands for. */
    private class Found(val language: Language, val row: Int, val part: Float)

    /**
     * One word of a message; [weight] of 0 to 1 is what it says about the message: "Sparring" much, "heute" next to nothing.
     * [language]: that of the message ("gift" is a present in one, poison in the other).
     */
    class Word(val text: String, val weight: Float, val language: String = "")

    /** What the model makes of a message. [quiet]: it needs no emoji. [bits]: whether it is grave or about people, see [carefulBits]. */
    class Reading internal constructor(internal val values: FloatArray, val quiet: Boolean, internal val bits: Int, val words: List<Word>)

    /** Reads [text]. [layout]: the language of the keyboard, which is believed first ("de"). */
    fun read(text: CharSequence, layout: String): Reading {
        val tokens = tokens(text).map { if (it.isWord) it.copy(text = written(it.text)) else it }
        val language = language(tokens, layout)
        val keys = FloatArray(emojis.size)
        val words = LinkedHashMap<String, Float>()
        val code = summed(tokens, language, keys, words)
        val values = FloatArray(emojis.size) { e ->
            var v = bias[e] + keywordWeight * keys[e]
            for (i in 0 until rank) v += toEmoji[e * rank + i] * code[i]
            v
        }
        val listed = carefulBits(tokens)
        var bits = listed.values.fold(0, Int::or)
        val said = listed.filterValues { it and LIGHT != 0 }.keys.maxOrNull() // its words count less in a sentence before the last, and so does it
        val judged = grave + code[rank - 2] + (if (bits and GRAVE != 0) LISTED else 0f) + if (said == null) 0f else SAYING * BEFORE.pow(tokens.last().sentence - said)
        bits = bits and (GRAVE or LIGHT).inv() or if (judged > 0f) GRAVE else 0
        masks.forEachIndexed { bit, mask -> if (bits shr bit and 1 == 1) for (e in mask) values[e] = Float.NEGATIVE_INFINITY }
        val best = values.max()
        val share = 1 / values.sumOf { exp((it - best).toDouble()) }
        val none = tokens.isEmpty() || quiet + code[rank - 1] > 0f && best < CLEAR ||
            bits and PEOPLE != 0 && best < OF_PEOPLE || share < GUESS
        return Reading(values, none, bits, words.map { Word(it.key, it.value, language?.tag.orEmpty()) })
    }

    /** The codes of the [tokens] added up; [keys] gets what their keywords say for each emoji, [words] how much each word says. */
    private fun summed(tokens: List<Token>, language: Language?, keys: FloatArray, words: MutableMap<String, Float>): FloatArray {
        val last = tokens.lastOrNull()?.sentence ?: 0
        val weights = FloatArray(tokens.size) { BEFORE.pow(last - tokens[it].sentence) }
        val code = FloatArray(rank)

        // the words by their meaning
        if (language != null) {
            val found = ArrayList<Pair<Found, Float>>()
            var squares = 0f
            tokens.forEachIndexed { i, token ->
                if (!token.isWord) return@forEachIndexed
                var says = 1f                                      // no table knows it: a name, a word among friends
                for (word in find(token.text, language)) {
                    val share = 10.0.pow(word.language.zipf(word.row) - 9.0)
                    val a = weights[i] * word.part * (RARE / (RARE + share)).toFloat()
                    found += word to a
                    squares += a * a
                    says = min(says, (SAYS_MUCH / (SAYS_MUCH + share)).toFloat())
                }
                words[token.text] = max(words[token.text] ?: 0f, weights[i] * says)
            }
            val size = sqrt(squares) + BASE
            for ((word, a) in found) {
                word.language.addTo(code, word.row, a / size)
                word.language.addKeywords(keys, word.row, a / size)
            }
        }

        // words and pairs the example messages know
        val features = LinkedHashMap<String, Float>()
        tokens.forEachIndexed { i, token -> features[token.text] = max(features[token.text] ?: 0f, weights[i]) }
        for (i in 1 until tokens.size) if (tokens[i].sentence == tokens[i - 1].sentence) {
            val pair = tokens[i - 1].text + " " + tokens[i].text
            features[pair] = max(features[pair] ?: 0f, weights[i - 1])
        }
        var known = 1f
        val rows = IntArray(features.size)
        features.entries.forEachIndexed { i, (feature, weight) ->
            rows[i] = learned.words.find(feature)
            if (rows[i] >= 0) known += weight
        }
        features.values.forEachIndexed { i, weight -> if (rows[i] >= 0) learned.addTo(code, rows[i], weight / sqrt(known)) }
        return code
    }

    /**
     * What the words of each sentence mean by the lists of `words.txt`: single words ("beileid", all that begin like "suizid*" or end like
     * "*krebs"), two to four side by side, and pairs with up to [APART] words between them ("ist … gestorben").
     */
    private fun carefulBits(tokens: List<Token>): Map<Int, Int> {
        val words = tokens.filter { it.isWord }
        val bits = HashMap<Int, Int>()
        words.forEachIndexed { i, (word, sentence) ->
            fun look(key: String) { careful[key]?.let { bits[sentence] = (bits[sentence] ?: 0) or it } }
            look(word)
            for (n in 3..word.length) look(word.substring(0, n) + "*")
            for (n in 3..word.length - 3) look("*" + word.substring(n))
            var phrase = word
            for (n in i + 1..min(i + APART + 1, words.lastIndex)) {
                val next = words[n]
                if (next.sentence != sentence) break
                phrase += " " + next.text
                if (n - i <= 3) look(phrase)
                look(word + " … " + next.text)
            }
        }
        return bits
    }

    /**
     * The emojis for a message, best first, at most [limit]; none when it needs none. [taste]: what the owner took for such words; where
     * the message says nothing to the model, only that is shown. An emoji taken with a skin tone or as a man or woman stands in place
     * of the plain one.
     */
    fun best(reading: Reading, limit: Int, taste: EmojiHabits.Taste? = null, isSupported: (String) -> Boolean = { true }): List<String> {
        val forWords = taste?.forWords.orEmpty()
        if (reading.quiet && forWords.values.none { it >= ENOUGH }) return emptyList()
        val values = LinkedHashMap<String, Float>(2 * emojis.size)
        if (!reading.quiet) emojis.forEachIndexed { i, emoji -> values[emoji] = reading.values[i] }
        val floor = reading.values.max() - FAR_BEHIND
        for (emoji in forWords.keys + taste?.overall?.keys.orEmpty()) {
            val known = plainRows[plain(emoji)]?.let { reading.values[it] }
            val word = forWords[emoji] ?: 0f
            if (known == Float.NEGATIVE_INFINITY || known == null && reading.bits != 0) continue // never beside such words
            if (reading.quiet && word <= 0f) continue
            val value = if (word > 0f) max(known ?: floor, floor) + word else known ?: continue
            values[emoji] = value + (taste?.overall?.get(emoji) ?: 0f)
        }
        val shown = HashSet<String>()
        return values.entries.filter { it.value > Float.NEGATIVE_INFINITY }.sortedByDescending { it.value }
            .asSequence().map { it.key }.filter(isSupported).filter { shown.add(plain(it)) }.take(limit).toList()
    }

    /** The row of every emoji by its plain form. */
    private val plainRows: Map<String, Int> by lazy { emojis.indices.reversed().associateBy { plain(emojis[it]) } }

    /** [emoji] without skin tone and without "man" or "woman": "👨🏽‍🍳" is "🧑‍🍳", but a family stays one. */
    internal fun plain(emoji: String): String {
        val plain = VARIANT.replace(emoji, "")
        return if (plain.startsWith(MAN) || plain.startsWith(WOMAN)) (PERSON + plain.substring(2)).takeIf { it in people } ?: plain else plain
    }

    private val people: Set<String> by lazy { emojis.mapTo(HashSet()) { VARIANT.replace(it, "") } }

    /** [emoji] as it stands in the table, which may differ in a variation selector ("❤" is "❤️"). */
    fun spelled(emoji: String): String = plainRows[plain(emoji)]?.let { emojis[it] }?.takeIf { it.replace(SELECTOR, "") == emoji.replace(SELECTOR, "") } ?: emoji

    /** The code of a single [Word] of a message in [language], for comparing words with each other; null when no table knows it. */
    fun codeOf(word: String, language: String): FloatArray? {
        val language = languages[language] ?: languages.values.firstOrNull() ?: return null
        val found = find(word, language)
        if (found.isEmpty()) return null
        return FloatArray(rank).also { sum -> found.forEach { it.language.addTo(sum, it.row, it.part) }; sum[rank - 1] = 0f; sum[rank - 2] = 0f }
    }

    /** The word as the tables write it: "sooo" is "so", "halllooo" is "hallo", "Schifffahrt" stays, "muede" is "müde". */
    private fun written(word: String): String {
        fun value(w: String): Float = languages.values.maxOf { l -> l.words.find(w).let { if (it < 0) -1f else l.zipf(it) } }
        var w = word
        if (REPEATED.containsMatchIn(word)) {
            val shorter = shortened(word)
            w = shorter.maxBy(::value).takeIf { value(it) >= 0 }
                ?: shorter.firstOrNull { languages["de"]?.let { german -> split(it, german).isNotEmpty() } == true } ?: shorter.last() // "Essstörung"
        }
        val umlauts = w.replace("ae", "ä").replace("oe", "ö").replace("ue", "ü")
        return if (umlauts != w && value(w) < 0 && (languages["de"]?.words?.find(umlauts) ?: -1) >= 0) umlauts else w
    }

    /** The language most of the words belong to; the layout's has a head start. */
    private fun language(tokens: List<Token>, layout: String): Language? {
        val words = tokens.filter { it.isWord }.map { it.text }
        if (words.isEmpty()) return null
        var best: Language? = null
        var most = 0f
        for (language in listOfNotNull(languages[layout]) + languages.values) {
            var sum = if (language.tag == layout) OWN_LANGUAGE else 0f
            for (word in words) sum += language.words.find(word).let { if (it < 0) UNKNOWN else language.zipf(it) }
            if (best == null || sum > most + 1e-4f) { best = language; most = sum }
        }
        return best
    }

    private fun find(word: String, language: Language): List<Found> {
        val row = language.words.find(word)
        if (row >= 0) return listOf(Found(language, row, 1f))
        for (other in languages.values) {
            if (other === language) continue
            val there = other.words.find(word)
            if (there >= 0 && other.zipf(there) > KNOWN) return listOf(Found(other, there, 1f))
        }
        return if (language.tag == "de") split(word, language) else emptyList()
    }

    /** The two words of a German compound that divide it most evenly. */
    private fun split(word: String, german: Language): List<Found> {
        fun known(part: String): Int =
            if (part.length < 3) -1 else german.words.find(part).let { if (it >= 0 && german.zipf(it) >= KNOWN) it else -1 }
        var best = 0
        var parts = emptyList<Found>()
        for (i in 3 until word.length - 2) {
            val even = min(i, word.length - i)
            if (even <= best) continue
            val second = known(word.substring(i))
            if (second < 0) continue
            for (cut in 0..2) {                                    // Zeitung-s-artikel, Tasche-n-lampe ("en", "es")
                if (cut == 1 && word[i - 1] != 's') continue
                if (cut == 2 && word.substring(i - 2, i) != "en" && word.substring(i - 2, i) != "es") continue
                val first = known(word.substring(0, i - cut))
                if (first < 0) continue
                best = even
                parts = listOf(Found(german, first, PART), Found(german, second, PART))
                break
            }
        }
        return parts
    }

    data class Token(val text: String, val sentence: Int) {
        val isWord: Boolean get() = text[0] !in "?!."
    }

    companion object {
        private const val MAGIC = "EMM1"
        private const val RARE = 1e-3
        private const val BASE = 0.3f
        private const val BEFORE = 0.4f
        private const val KNOWN = 2.5f
        private const val OWN_LANGUAGE = 1f
        private const val UNKNOWN = 0.5f
        private const val PART = 0.7f
        private const val CLEAR = 1f
        /** Below this value beside a word for a group of people there is no row: a guess ("😢") would be an insult. */
        private const val OF_PEOPLE = -1.5f
        private const val GUESS = 0.045
        // What a word of the list means; CRISIS, somebody may be in danger, is 4 and only has its mask.
        private const val GRAVE = 1    // death, violence, an illness
        private const val PEOPLE = 2   // a group of people
        private const val LIGHT = 8    // a saying with a grave word ("handy ist tot")
        /** So much a grave word of the list, or a saying, says to the judge. */
        private const val LISTED = 1f
        private const val SAYING = -2.5f
        private const val APART = 3
        /** A word with this share of all words says half as much as a very rare one, see [Word]. */
        private const val SAYS_MUCH = 1e-4
        /** An emoji the owner takes for a word of the message is looked at as if it were at most this far behind the best one. */
        private const val FAR_BEHIND = 5f
        /** So much the habits must say to show a row the message alone would not get. */
        private const val ENOUGH = 2f
        private const val SELECTOR = "\uFE0F"
        private val VARIANT = Regex("[\\x{1F3FB}-\\x{1F3FF}]|\\x{200D}[\\x{2640}\\x{2642}]|\\x{FE0F}")
        private const val MAN = "👨\u200D"
        private const val WOMAN = "👩\u200D"
        private const val PERSON = "🧑"
        private val REPEATED = Regex("(.)\\1{2,}")
        /** "Hahahha", "buhahaha", "jajajaja" and "jejeje"; three times "ja" may be a German yes. */
        private val LAUGHTER = Regex("[bm]?[ou]?[ae]?(?:h+[aei]+){2,}h*|(?:j+a+){4,}j*|(?:j+e+){3,}j*|(?:j+i+){3,}j*")
        private val PIECE = Regex("[^ \\t\\r\\n]+")
        /** A piece of text with this is a web or mail address and says nothing. */
        private val ADDRESS = Regex("://|www\\.|[^@]@[^@]+\\.|\\.[a-z]{2,}/")

        fun read(bytes: ByteArray): EmojiModel = EmojiModel(bytes)

        /** The words of [text] in small letters without apostrophes, and the signs "?", "!", "!!" and "..", each with its place. */
        fun tokens(text: CharSequence): List<Token> {
            val c = PIECE.replace(Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(Locale.ROOT)) {
                if (ADDRESS.containsMatchIn(it.value)) " " else it.value
            }
            val tokens = ArrayList<Token>()
            var sentence = 0
            var over = false
            var i = 0
            fun letter(at: Int) = at < c.length && Character.isLetter(c.codePointAt(at))
            while (i < c.length) {
                val char = c[i]
                var end = i
                when {
                    letter(i) -> {
                        val word = StringBuilder()
                        while (letter(end) || end < c.length && isApostrophe(c[end]) && letter(end + 1)) {
                            if (isApostrophe(c[end])) { end++; continue }
                            val point = c.codePointAt(end)
                            word.appendCodePoint(point)
                            end += Character.charCount(point)
                        }
                        if (over) { sentence++; over = false }
                        tokens += Token(wordForm(word.toString()), sentence)
                    }
                    char == '?' || char == '!' -> {
                        while (end < c.length && (c[end] == '?' || c[end] == '!')) end++
                        tokens += Token(if (c.indexOf('?', i) in i until end) "?" else if (end - i > 1) "!!" else "!", sentence)
                        over = true
                    }
                    char == '.' || char == '…' -> {
                        while (end < c.length && (c[end] == '.' || c[end] == '…')) end++
                        if (end - i > 1 || char == '…') { tokens += Token("..", sentence); over = true }
                        else if (end == c.length || c[end].isWhitespace()) over = true   // not in "z.b."
                    }
                    else -> {
                        val point = c.codePointAt(i)
                        if (char == '\n' || point in 0x2190..0x2BFF || point >= 0x1F000) over = true // what comes after an emoji is new
                        end = i + Character.charCount(point)
                    }
                }
                i = end
            }
            return tokens
        }

        private fun isApostrophe(c: Char) = c == '\'' || c == '’'

        /** "halllooo" as it may be meant: every run of three letters as it stands, with two of them or with one, the shortest last. */
        private fun shortened(word: String): List<String> {
            val runs = REPEATED.findAll(word).count()
            val each = if (runs < 4) runs else 1                  // more of them: all alike
            return List(3.0.pow(each).toInt()) { n ->
                var run = 0
                REPEATED.replace(word) {
                    val lengths = n / 3.0.pow(each - 1 - (if (runs < 4) run++ else 0)).toInt()
                    it.groupValues[1].repeat(3 - lengths % 3)
                }
            }
        }

        /** "Hahahah" is "haha", "ß" is written "ss", "sooooo" is "sooo" for now, see [written]. */
        private fun wordForm(word: String): String {
            val w = REPEATED.replace(word.replace("ß", "ss"), "$1$1$1")
            return if (LAUGHTER.matches(w)) "haha" else w
        }
    }
}
