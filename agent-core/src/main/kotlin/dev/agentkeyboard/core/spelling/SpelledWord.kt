// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.spelling

import dev.agentkeyboard.core.SwappedLetters
import java.text.Normalizer

/**
 * Stage 113 (owner: "Kein richtig geschriebenes Wort … wird automatisch ersetzt"): what the spelling of the typed word allows the
 * autocorrection and the strip to do. The dictionaries of the keyboard know the common words with their frequency; a typed word
 * they lack looks like a mistake to them, also when it is an inflection, a compound, a name or an English word. This class knows it.
 *
 * [spelling]: the keyboard language; [others]: the other languages the owner has enabled; [previous]: the words before the typed one
 * in the sentence, nearest first.
 */
class SpelledWord(private val typed: String, private val spelling: Spelling, private val others: List<Spelling>, private val previous: List<String>) {
    /** The sentence is written in another enabled language, and the typed word is one of it. */
    private val foreignSentence = others.any { it.check(typed).isWord && leansTo(it) }
    /** An English word in common use ("das ist weird"), or a name of another enabled language ("Maik" on the English layout). */
    private val borrowed = others.any { it.isBorrowed(typed) || (typed[0].isUpperCase() && typed.length >= MIN_BORROWED_NAME && it.isCapitalWord(typed)) }
    private val verdict = spelling.check(typed).let {
        // "das ist like" is the English word, not the German noun "Like" without its capital, nor "sending" the "Sen" + "Ding"
        if (others.any { other -> other.isOnlyBorrowed(typed) }) SpellingVerdict.CORRECT else it
    }
    private val beforeNoun by lazy { spelling.language == "de" && previous.firstOrNull()?.let { isBeforeNoun(it) } == true }

    /** The typed word is spelled correctly in the keyboard language or, by the sentence or as a borrowed word, in another one. */
    val isCorrect: Boolean = foreignSentence || borrowed || verdict.isWord
    /** [isCorrect], and not only by the word formation, which also accepts a few slips. */
    val isCertain: Boolean = isCorrect && (foreignSentence || borrowed || verdict != SpellingVerdict.FORMED)

    /** The language the sentence is written in when that is another enabled one and the typed word belongs to it, or null. */
    val sentenceLanguage: String? = if (foreignSentence) others.first { it.check(typed).isWord && leansTo(it) }.language else null
    /** The other enabled languages the typed word belongs to, when it is no common word of the keyboard language ("Geist" on the English layout). */
    val otherLanguages: List<String> by lazy { if (spelling.isCommon(typed)) emptyList() else others.filter { it.isListed(typed) }.map { it.language } }
    /** The typed word is a word of the keyboard language, not only a name or a word its lexicon knows without its case. */
    val isListed: Boolean get() = verdict != SpellingVerdict.UNKNOWN && verdict != SpellingVerdict.OTHER_CASE

    /** Whether [candidate] must not replace the typed word on its own; as a suggestion it is always fine. */
    fun protectsFrom(candidate: String): Boolean {
        if (candidate == typed) return false
        val onlyCase = candidate.equals(typed, ignoreCase = true)
        // "revision" on the Spanish layout is "revisión" without its accent, "fur" is "für", "Betina" is "Bettina": not the word of the other language
        if (verdict == SpellingVerdict.UNKNOWN && !onlyCase && candidate.length >= typed.length && simplified(candidate) == simplified(typed)) return false
        if (foreignSentence) return true
        if (' ' in candidate) return isCorrect // what [joined] has left: a missing space
        return when (verdict) {
            SpellingVerdict.CORRECT -> !(onlyCase && candidate[0].isUpperCase() && beforeNoun)
            // the word formation accepts a few slips ("Neispiel" = "Nei" + "spiel"): a common word one letter away is meant
            SpellingVerdict.FORMED -> !isCommonNeighbour(candidate)
            // "warbein" is "war ein" rather than a "Warbein"
            SpellingVerdict.FORMED_NEEDS_CAPITAL -> if (onlyCase) typed.length < MIN_SURE && !beforeNoun else !isCommonNeighbour(candidate)
            SpellingVerdict.NEEDS_CAPITAL, SpellingVerdict.OTHER_CASE -> !onlyCase && (isSure || borrowed)
            SpellingVerdict.UNKNOWN -> borrowed && !onlyCase
        }
    }

    /** "nichtmal", "istmal": two common words that are no nouns, not a noun made of them. */
    private val isTwoWords by lazy { typed[0].isLowerCase() && (2..typed.length - 2).any { isPlain(typed.substring(0, it)) && isPlain(typed.substring(it)) } }

    /** The typed noun with the capital it lacks ("der agent" -> "Agent"), when that is certain enough to be corrected, or null. */
    val capitalized: String? =
        if (!foreignSentence && (verdict == SpellingVerdict.NEEDS_CAPITAL && isSure || verdict == SpellingVerdict.FORMED_NEEDS_CAPITAL && beforeNoun && !isTwoWords))
            withCapital(typed) else null

    /** The noun with its capital to offer in the strip, also when only the owner can decide ("das leben": "Leben"), or null. */
    val capitalizedOffer: String? = when {
        foreignSentence -> null
        verdict == SpellingVerdict.NEEDS_CAPITAL && isSure -> withCapital(typed)
        verdict == SpellingVerdict.FORMED_NEEDS_CAPITAL && (typed.length >= MIN_SURE || beforeNoun) && !isTwoWords -> withCapital(typed)
        verdict == SpellingVerdict.CORRECT && typed[0].isLowerCase() && beforeNoun && spelling.isNoun(typed) -> withCapital(typed)
        else -> null
    }

    /**
     * The common word an unknown one of [MIN_SWAPPED] letters or more becomes by swapping two neighbouring letters, with its capital
     * ("desing": "Design"), or null when no or more than one swap makes one. Shorter ones: [SwappedLetters.candidate], by frequency.
     */
    val unswapped: String? by lazy {
        if (typed.length < MIN_SWAPPED || verdict != SpellingVerdict.UNKNOWN || others.any { it.check(typed).isWord }) null
        else SwappedLetters.swaps(typed.lowercase()).mapNotNull { word ->
            if (!spelling.isCommon(word)) null else when (spelling.check(word)) {
                SpellingVerdict.CORRECT -> word
                SpellingVerdict.NEEDS_CAPITAL -> withCapital(word)
                else -> null
            }
        }.singleOrNull()
    }

    /**
     * [suggestion] with the capital its noun has ("design": "Design"): the main dictionary has some 4000 nouns only in lower case. Not
     * for the typed letters themselves ([capitalizedOffer] decides those) and not for an English word that is far more common.
     */
    fun cased(suggestion: String): String =
        if (suggestion[0].isLowerCase() && !foreignSentence && !suggestion.equals(typed, ignoreCase = true)
                && spelling.check(suggestion) == SpellingVerdict.NEEDS_CAPITAL && others.none { it.isOnlyBorrowed(suggestion) })
            withCapital(suggestion) else suggestion

    /**
     * Whether the typed word is rather a slip of [whole] than the two words of [cut] without their space ("desing": "design", not "de
     * sing"; but "soein" is "so ein", not "sein"). [frequency]: of the main dictionary, 0 to 255, 28 more is ten times as common.
     */
    fun prefers(whole: String, cut: String, frequency: (String) -> Int): Boolean =
        ' ' in cut && isCommonNeighbour(whole) && cut.split(' ').sumOf { frequency(it) } - frequency(whole) < MIN_CUT_LEAD

    /**
     * What becomes of a suggestion of several words that the engine cut out of the typed one ("Arbeitgeber rechte"): German writes a
     * compound as one word, so the parts are joined when that makes a word; a correct typed word is not cut at all, and an unknown
     * one only where a space is missing ("ichbin") or its neighbour key was hit instead ("ichnbin"). null: leave the suggestion out.
     */
    fun joined(candidate: String): String? {
        val parts = candidate.split(' ').filter { it.isNotEmpty() }
        if (parts.size < 2) return candidate
        if (isCorrect || parts.size == 2 && isMissingSpace(parts[0], parts[1])) return candidate.takeIf { !isCorrect }
        if (spelling.language == "de") {
            val whole = parts.first() + parts.drop(1).joinToString("") { it.lowercase() }
            when (spelling.check(whole)) {
                SpellingVerdict.CORRECT, SpellingVerdict.FORMED -> return whole.takeIf { it != typed }
                SpellingVerdict.NEEDS_CAPITAL, SpellingVerdict.FORMED_NEEDS_CAPITAL -> return withCapital(whole).takeIf { it != typed }
                else -> {}
            }
            // two nouns never stand side by side as one typed word: "Handy Akku"
            if (parts.all { it.length >= 3 && (spelling.isNoun(it) || spelling.isCapitalWord(it)) }) return null
        }
        return candidate.takeIf { verdict == SpellingVerdict.UNKNOWN && parts.size == 2 && isCut(parts[0], parts[1]) }
    }

    /** The typed letters are [first] and [second], with nothing or one letter (instead of the space) between them. */
    private fun isCut(first: String, second: String) = typed.length - first.length - second.length in 0..1
        && typed.startsWith(first, ignoreCase = true) && typed.endsWith(second, ignoreCase = true)

    /** Two common words that are no nouns, typed in lower case: "schonbeine" is "schon eine", not a "Schonbeine". */
    private fun isMissingSpace(first: String, second: String) = typed[0].isLowerCase() && isCut(first, second)
        && isPlain(first) && isPlain(second) && !(verdict == SpellingVerdict.NEEDS_CAPITAL && isSure)

    /** A common word that is not only a noun. */
    private fun isPlain(word: String) = spelling.isCommon(word) && spelling.check(word.lowercase()) == SpellingVerdict.CORRECT

    /** A word in common use, or one so long that no other word can be meant; a short one is too often a slip ("bor", "alk"). */
    private val isSure: Boolean get() = typed.length >= MIN_SURE_COMMON && spelling.isCommon(typed)
        || typed.length >= MIN_SURE && !typed.endsWith("en") // "debuggen" may be the verb

    private fun isCommonNeighbour(candidate: String) = ' ' !in candidate && spelling.isCommon(candidate) && isOneEditAway(typed, candidate)

    private fun leansTo(other: Spelling): Boolean {
        var here = 0
        var there = 0
        for (word in previous.take(MAX_PREVIOUS)) {
            val known = spelling.isListed(word)
            val knownThere = other.isListed(word) && other.isCommon(word)
            if (known && !knownThere) here++ else if (knownThere && !known) there++
        }
        return there > here
    }

    private fun isBeforeNoun(word: String): Boolean = word.lowercase().let { it in BEFORE_NOUN || spelling.isDeclined(it) }

    companion object {
        private const val MIN_BORROWED_NAME = 4
        private const val MIN_SURE_COMMON = 5
        private const val MIN_SURE = 8
        private const val MAX_PREVIOUS = 3
        private const val MIN_SWAPPED = SwappedLetters.MAX_LETTERS + 1
        private const val MIN_CUT_LEAD = 170
        /** Articles, prepositions, forms of "haben" and quantities that no finite verb follows; the declined words are found by their forms. */
        private val BEFORE_NOUN = ("der die das den dem des ein kein mein dein sein ihr unser euer im am zum zur vom beim ins ans aufs in an auf aus bei " +
            "mit nach von vor für ohne gegen um durch über unter hinter neben zwischen seit trotz wegen pro hab habe hast hat haben habt hatte hatten " +
            "viel mehr wenig genug etwas").split(' ').toHashSet()

        /** Without accents and doubled letters. */
        private fun simplified(word: String) = Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
            .filter { it.category != CharCategory.NON_SPACING_MARK }.replace(DOUBLED, "$1")
        private val DOUBLED = Regex("(.)\\1+")

        internal fun withCapital(word: String) = word.replaceFirstChar { it.uppercaseChar() }

        /** One letter too many, missing or replaced, or two neighbouring letters swapped (case ignored). */
        fun isOneEditAway(a: String, b: String): Boolean {
            val x = a.lowercase()
            val y = b.lowercase()
            if (x == y || x.length - y.length !in -1..1) return false
            var start = 0
            while (start < minOf(x.length, y.length) && x[start] == y[start]) start++
            var end = 0
            while (end < minOf(x.length, y.length) - start && x[x.length - 1 - end] == y[y.length - 1 - end]) end++
            val restX = x.length - start - end
            val restY = y.length - start - end
            return restX <= 1 && restY <= 1 || (restX == 2 && restY == 2 && x[start] == y[start + 1] && x[start + 1] == y[start])
        }
    }
}
