// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.spelling

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Stage 113: the correctly spelled words of one language, from `spelling_<language>.bin` (made by `tools/build_spelling_lexicon.py`,
 * which describes the format in pack(): an automaton of 32-bit edges). It answers what the dictionaries of the keyboard cannot:
 * whether a word they do not have is a word. It never proposes one. Read-only and safe for several threads.
 */
class SpellingLexicon(file: ByteArray) {
    private val letters: CharArray
    private val edges: IntArray

    init {
        val data = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
        require(data.int == MAGIC) { "no spelling lexicon" }
        letters = CharArray(data.short.toInt())
        edges = IntArray(data.int)
        for (i in letters.indices) letters[i] = data.char
        data.asIntBuffer().get(edges)
    }

    /** The flags of [word] (lower case), 0 = not in the lexicon. */
    fun flags(word: CharSequence): Int {
        var node = ROOT
        var flags = 0
        for (letter in word) {
            val edge = if (node == 0) 0 else edge(node, letter)
            if (edge == 0) return 0
            flags = flagsOf(edge)
            node = nextOf(edge)
        }
        return flags
    }

    /** Calls [found] with the end and the flags of every word that begins at [start] in [text], shortest first, until it returns true. */
    internal inline fun prefixes(text: String, start: Int, found: (end: Int, flags: Int) -> Boolean): Boolean {
        var node = ROOT
        for (i in start until text.length) {
            val edge = if (node == 0) 0 else edge(node, text[i])
            if (edge == 0) return false
            val flags = flagsOf(edge)
            if (flags != 0 && found(i + 1, flags)) return true
            node = nextOf(edge)
        }
        return false
    }

    internal fun edge(node: Int, letter: Char): Int {
        val number = letters.binarySearch(letter)
        if (number < 0) return 0
        var i = node
        while (true) {
            val edge = edges[i++]
            if (edge and 0x3F == number) return edge
            if (edge and 0x40 != 0) return 0
        }
    }

    internal fun flagsOf(edge: Int) = edge ushr 7 and 0x3F
    internal fun nextOf(edge: Int) = edge ushr 13

    companion object {
        private const val MAGIC = 0x584C4853 // "SHLX"
        internal const val ROOT = 1

        /** Correct in lower case ("gehen"). */
        const val LOWER = 1
        /** Correct with a capital first letter ("Agent"). */
        const val CAPITAL = 2
        /** Correct, but not as one of the two ("GmbH"), or the usual case is not known (slang, names). */
        const val ANY = 4
        /** In common use. */
        const val COMMON = 8
        /** German: the first part of compounds with its linking letters ("arbeits"); alone no evidence of a word. */
        const val FIRST = 16
        /** German: a case form of a noun that real compounds end with ("rechte"). */
        const val LAST = 32
        /** English, the same bit as [FIRST]: much more common in English texts than in German ones ("like", not "region"). */
        const val OWN = FIRST
        /** English, the same bit as [LAST]: a word of two to five letters, not more likely a slip of a German one ("fun", not "ind", "wine"). */
        const val CLEAR = LAST
    }
}

/** What the spelling of a typed word says, see [Spelling.check]. */
enum class SpellingVerdict {
    /** No word of the language as far as the lexicon knows. */
    UNKNOWN,
    /** Correct as it was typed. */
    CORRECT,
    /** Not in the lexicon, but formed like a word of the language: "Arbeitgeberrechte". */
    FORMED,
    /** The letters are right, the word is written with a capital first letter ("agent"). */
    NEEDS_CAPITAL,
    /** The same for a word that is not in the lexicon ("arbeitgeberrechte"). */
    FORMED_NEEDS_CAPITAL,
    /** The letters are right, the usual case is not known ("netflix") or is another one ("gmbh"). */
    OTHER_CASE;

    /** A word whose letters are right and whose case is not known to be wrong. */
    val isWord: Boolean get() = this == CORRECT || this == FORMED || this == OTHER_CASE
}

/** Stage 113: the spelling of one typed word in one language, with the word formation of German. */
class Spelling(private val lexicon: SpellingLexicon, val language: String) {
    private val locale = Locale.forLanguageTag(language)

    fun check(typed: String): SpellingVerdict {
        if (typed.length < 2 || typed.any { !it.isLetter() && it != '\'' && it != '-' }) return SpellingVerdict.UNKNOWN
        if ('-' in typed) {
            val parts = typed.split('-')
            return if (parts.all { (it.length == 1 && it[0].isUpperCase()) || check(it).isWord }) SpellingVerdict.FORMED else SpellingVerdict.UNKNOWN
        }
        val lower = typed.lowercase(locale)
        if (lower.length != typed.length) return SpellingVerdict.UNKNOWN
        val flags = lexicon.flags(lower) and (SpellingLexicon.LOWER or SpellingLexicon.CAPITAL or SpellingLexicon.ANY)
        val capital = typed[0] != lower[0]
        // capitals inside the word: right for "GmbH", "DAS"; "ICh" is a slip of the shift key
        if (typed.regionMatches(1, lower, 1, lower.length - 1).not()) {
            val shouted = capital && typed.all { !it.isLetter() || it.isUpperCase() }
            return if (flags and SpellingLexicon.ANY != 0 || (shouted && flags != 0)) SpellingVerdict.CORRECT else SpellingVerdict.UNKNOWN
        }
        val german = language == "de"
        return when {
            flags and SpellingLexicon.LOWER != 0 -> SpellingVerdict.CORRECT
            flags != 0 && capital -> SpellingVerdict.CORRECT
            german && isParticleVerb(lower) -> SpellingVerdict.CORRECT
            flags and SpellingLexicon.CAPITAL != 0 -> SpellingVerdict.NEEDS_CAPITAL
            flags != 0 -> SpellingVerdict.OTHER_CASE
            german && (isCompound(lower, 0) || isFeminine(lower)) -> if (capital) SpellingVerdict.FORMED else SpellingVerdict.FORMED_NEEDS_CAPITAL
            else -> SpellingVerdict.UNKNOWN
        }
    }

    /** Whether [typed] is a word in common use in this language, in any case. */
    fun isCommon(typed: String): Boolean = lexicon.flags(typed.lowercase(locale)) and SpellingLexicon.COMMON != 0

    /**
     * For English: whether [typed] is a word in common use that a sentence of another language borrows ("das ist weird"). Of the words
     * of up to five letters only those that are not more likely a slip ("fun", not "ind" or "wine").
     */
    internal fun isBorrowed(typed: String): Boolean {
        val flags = lexicon.flags(typed.lowercase(locale))
        return language == "en" && flags and SpellingLexicon.COMMON != 0 && check(typed).isWord && (typed.length > 5 || flags and SpellingLexicon.CLEAR != 0)
    }

    /** For English: [isBorrowed] and much more common in English texts than in German ones ("like"; not "region", a German noun without its capital). */
    internal fun isOnlyBorrowed(typed: String): Boolean = isBorrowed(typed) && lexicon.flags(typed.lowercase(locale)) and SpellingLexicon.OWN != 0

    /** Whether [word] is a word of the language as the spelling dictionaries know it (no names, no slang): evidence of the language. */
    internal fun isListed(word: String): Boolean =
        lexicon.flags(word.lowercase(locale)) and (SpellingLexicon.LOWER or SpellingLexicon.CAPITAL) != 0

    /** [isListed], or a verb form made of listed parts ("nachgebautem"). */
    internal fun isWordForm(word: String): Boolean = isListed(word) || language == "de" && isParticleVerb(word.lowercase(locale))

    /** Whether [word] is only written with a capital, a noun or a name. */
    internal fun isCapitalWord(word: String): Boolean = lexicon.flags(word.lowercase(locale)).let {
        it and SpellingLexicon.LOWER == 0 && it and (SpellingLexicon.CAPITAL or SpellingLexicon.ANY) != 0
    }

    internal fun isNoun(word: String): Boolean = lexicon.flags(word.lowercase(locale)).let {
        it and SpellingLexicon.LAST != 0 || (it and SpellingLexicon.CAPITAL != 0 && it and SpellingLexicon.LOWER == 0)
    }

    /** Whether real compounds end with [word]: it is a noun, not only a name. */
    internal fun endsCompounds(word: String): Boolean = lexicon.flags(word.lowercase(locale)) and SpellingLexicon.LAST != 0

    /** Stage 130: [word] is in common use and real compounds end with it ("leiste", "taste"). */
    fun isCompoundPart(word: String): Boolean = lexicon.flags(word.lowercase(locale)).let { it and SpellingLexicon.LAST != 0 && it and SpellingLexicon.COMMON != 0 }

    /** "gute", "keine", "diese": every ending of the declension is a word too, so a noun may follow (not "heute", "habe"). */
    internal fun isDeclined(word: String): Boolean {
        val lower = word.lowercase(locale)
        val stem = DECLINED.find(lower)?.let { lower.substring(0, it.range.first) } ?: return false
        return stem.length >= 2 && DECLENSION.all { lexicon.flags(stem + it) and SpellingLexicon.LOWER != 0 }
    }

    /**
     * [text] from [start] is one or more first parts of real compounds and a last one: "arbeitgeber" + "rechte", "miet" +
     * "vertrags" + "klausel". Short parts only make up a word of two, or they would make one of nearly every misspelling.
     */
    private fun isCompound(text: String, start: Int): Boolean = lexicon.prefixes(text, start) { end, flags ->
        val rest = text.length - end
        flags and SpellingLexicon.FIRST != 0 && end - start >= MIN_FIRST && rest >= MIN_LAST &&
            (lexicon.flags(text.substring(end)) and SpellingLexicon.LAST != 0 && (start == 0 || rest >= MIN_LAST_OF_SEVERAL) ||
                (rest >= MIN_FIRST_OF_SEVERAL + MIN_LAST_OF_SEVERAL && end - start >= MIN_FIRST_OF_SEVERAL && isCompound(text, end)))
    }

    /** "Philharmonikerin", "Traumatologin": a known noun for a person with "in" or "innen". */
    private fun isFeminine(text: String): Boolean {
        val stem = FEMININE.find(text)?.groupValues?.get(1) ?: return false
        return isCapitalWord(stem) || isCapitalWord(stem + "e")
    }

    /** "angehangen", "reingehauen": a separable particle and a participle ("gehangen"), or with "zu" and an infinitive ("dranzuhängen"). */
    private fun isParticleVerb(text: String): Boolean = PARTICLES.any { particle ->
        if (!text.startsWith(particle)) return@any false
        val rest = text.substring(particle.length)
        when {
            rest.length >= 6 && rest.startsWith("ge") -> PARTICIPLE_END.containsMatchIn(rest)
                && lexicon.flags(rest) and SpellingLexicon.LOWER != 0
            rest.length >= 6 && rest.startsWith("zu") && (rest.endsWith("en") || rest.endsWith("ern") || rest.endsWith("eln")) ->
                lexicon.flags(rest.substring(2)) and SpellingLexicon.LOWER != 0
            else -> false
        }
    }

    companion object {
        private const val MIN_FIRST = 3
        private const val MIN_LAST = 4
        private const val MIN_FIRST_OF_SEVERAL = 4
        private const val MIN_LAST_OF_SEVERAL = 5
        private val DECLENSION = listOf("e", "en", "er", "es", "em")
        private val DECLINED = Regex("e[nrsm]?$")
        private val FEMININE = Regex("^(.{3,}(?:er|or|eur|ist|ent|ant|at|og))in(?:nen)?$")
        private val PARTICIPLE_END = Regex("(t|en)(e[nmrs]?)?$")
        private val PARTICLES = listOf("ab", "an", "auf", "aus", "bei", "da", "dabei", "dagegen", "daneben", "dar", "davon", "dazu", "dazwischen",
            "dran", "drauf", "drüber", "durch", "ein", "entgegen", "fest", "fort", "gegenüber", "heim", "her", "heran", "herauf", "heraus",
            "herbei", "herein", "herum", "herunter", "hervor", "hin", "hinauf", "hinaus", "hinein", "hinter", "hinterher", "hinunter", "hinzu",
            "hoch", "klar", "los", "mit", "nach", "nieder", "ran", "raus", "rein", "rauf", "rüber", "rum", "runter", "statt", "teil", "über",
            "um", "unter", "voran", "voraus", "vorbei", "vor", "weg", "weiter", "wieder", "zu", "zurück", "zusammen")
    }
}
