// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.spelling

import dev.agentkeyboard.core.ApostropheShortForms
import dev.agentkeyboard.core.InformalWords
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
    /** The typed word is in no lexicon, but formed like a noun and without its capital ("tastenreihe"). */
    val isFormedNoun: Boolean get() = !foreignSentence && !borrowed && verdict == SpellingVerdict.FORMED_NEEDS_CAPITAL

    private val english = if (spelling.language == "en") spelling else others.firstOrNull { it.language == "en" }
    private val isOtherThanEnglish = foreignSentence && spelling.language == "en"
    private val inEnglish = spelling.language == "en" || english != null && leansTo(english)

    /**
     * Stage 122: the English contraction that was typed without its apostrophe ("dont": "don't"), on the English layout, in an English sentence on
     * another one, and as a first word, which may be either language. null in a sentence of the keyboard language: there "isnt" is "ist", and
     * for a word of the other language on the English layout ("ich bin im", stage 123).
     */
    val contraction: String? = if (english == null || isOtherThanEnglish || !inEnglish && (previous.isNotEmpty() || verdict.isWord)) null
        else ApostropheShortForms.englishContraction(typed, allowAmbiguousWithGerman = inEnglish)

    /** Whether [contraction] may replace the typed word on its own: the sentence is English, which has no such word ("cant", "lets" and "wont" are). */
    val isContractionSure: Boolean = contraction != null && inEnglish && !verdict.isWord && !english!!.check(typed).isWord

    /** Whether [candidate] must not replace the typed word on its own; as a suggestion it is always fine. */
    fun protectsFrom(candidate: String): Boolean {
        if (candidate == typed || candidate == contraction) return false
        if (contraction != null) return true
        val onlyCase = candidate.equals(typed, ignoreCase = true)
        // "revision" on the Spanish layout is "revisión" without its accent, "fur" is "für", "Betina" is "Bettina": not the word of the other language
        if (verdict == SpellingVerdict.UNKNOWN && !onlyCase && !isShortened && candidate.length >= typed.length && simplified(candidate) == simplified(typed)) return false
        if (foreignSentence) return true
        if (' ' in candidate) return isCorrect || isNoSlipOf(candidate.substringBefore(' ')) // what [joined] has left: a missing space
        return when (verdict) {
            SpellingVerdict.CORRECT -> !(onlyCase && candidate[0].isUpperCase() && beforeNoun)
            // the word formation accepts a few slips ("Neispiel" = "Nei" + "spiel"): a common word one letter away is meant
            SpellingVerdict.FORMED -> !isCommonNeighbour(candidate) || isOtherForm(candidate)
            // "warbein" is "war ein" rather than a "Warbein"
            SpellingVerdict.FORMED_NEEDS_CAPITAL -> if (onlyCase) typed.length < MIN_SURE && !beforeNoun || mayBeAdjective else !isCommonNeighbour(candidate) || isOtherForm(candidate)
            SpellingVerdict.NEEDS_CAPITAL, SpellingVerdict.OTHER_CASE -> !onlyCase && (isSure || borrowed)
            // "konnt" is "konnte" without its end, not "könnt"
            SpellingVerdict.UNKNOWN -> (borrowed || isNoSlipOf(candidate) || isShortened && !candidate.startsWith(typed, ignoreCase = true)) && !onlyCase
        }
    }

    /**
     * Stage 124: [protectsFrom] for a slip the owner corrected by hand several times: a word of the dictionary, a compound or a verb form
     * stays ("nachgebautem"), one that is only a name, of this or another language ("Hsus", "Kaun"), does not outweigh what the owner did.
     */
    fun protectsFromLearned(candidate: String): Boolean = (foreignSentence || others.any { it.isBorrowed(typed) } || verdict == SpellingVerdict.FORMED
        || verdict == SpellingVerdict.FORMED_NEEDS_CAPITAL && mayBeAdjective || spelling.isWordForm(typed)) && protectsFrom(candidate)

    /** "nichtmal", "istmal": two common words that are no nouns, not a noun made of them. */
    private val isTwoWords by lazy { typed[0].isLowerCase() && (2..typed.length - 2).any { isPlain(typed.substring(0, it)) && isPlain(typed.substring(it)) } }

    /** Stage 123 (review): "zuckerarme", "hitzefest", "firmenweite": the last part is a noun and an adjective that nouns stand before. */
    private val mayBeAdjective: Boolean get() = spelling.language == "de" && ADJECTIVE_HEAD.containsMatchIn(typed)

    /** Stage 123 (review): another case or number of the same word ("Videospieler", "Videospiele"; "Spannungsfelds"): both are right. */
    private fun isOtherForm(candidate: String): Boolean = spelling.language == "de" && typed.lowercase().commonPrefixWith(candidate.lowercase()).let { stem ->
        stem.length >= MIN_SURE_COMMON && listOf(typed, candidate).all { ENDING.matches(it.lowercase().substring(stem.length)) }
    }

    /** The typed noun with the capital it lacks ("der agent" -> "Agent"), when that is certain enough to be corrected, or null. */
    val capitalized: String? by lazy {
        withCapital(typed).takeIf {
            !foreignSentence && (verdict == SpellingVerdict.NEEDS_CAPITAL && (isSure || isShortNoun && onlyNounHere)
                || verdict == SpellingVerdict.FORMED_NEEDS_CAPITAL && beforeNoun && !isTwoWords && !mayBeAdjective)
                // "die strasse" is the "Straße"
                && !("ss" in typed && mended?.let(::isWithoutSharpS) == true)
        }
    }

    /** The noun with its capital to offer in the strip, also when only the owner can decide ("das leben": "Leben"), or null. */
    val capitalizedOffer: String? = when {
        foreignSentence -> null
        verdict == SpellingVerdict.NEEDS_CAPITAL && (isSure || isShortNoun) -> withCapital(typed)
        verdict == SpellingVerdict.FORMED_NEEDS_CAPITAL && (typed.length >= MIN_SURE || beforeNoun) && !isTwoWords -> withCapital(typed)
        verdict == SpellingVerdict.CORRECT && typed[0].isLowerCase() && beforeNoun && spelling.isNoun(typed) -> withCapital(typed)
        else -> null
    }

    /** "konnt", "wüsst", "wurd": a verb form without its last "e", as many speak and chat; not "wundr", which nobody can say. */
    private val isShortened: Boolean by lazy {
        spelling.language == "de" && typed.length >= MIN_MENDED && !UNSPEAKABLE.containsMatchIn(typed) && spelling.check(typed.lowercase() + "e") == SpellingVerdict.CORRECT
    }

    /**
     * Stage 123 (review): an unlisted word that is no slip all the same: its last "e" is left out ("konnt", "wüsst"), its short "es" stands
     * without the apostrophe ("machts", asked again once the owner has undone "macht's"), or it is stretched ("sooo").
     */
    val isDeliberate: Boolean by lazy {
        val lower = typed.lowercase()
        isShortened || spelling.language == "de" && (
            lower.endsWith("ts") && spelling.check(lower.dropLast(1)) == SpellingVerdict.CORRECT && previous.firstOrNull()?.lowercase() != "du") ||
            InformalWords.isExpressive(lower)
    }

    /** A capital inside a sentence is a name or a noun: "Kiener" is no slip of "keiner", "Nurda" not "nur da". */
    private fun isNoSlipOf(word: String) = typed[0].isUpperCase() && previous.isNotEmpty() && spelling.check(word) == SpellingVerdict.CORRECT && !spelling.isNoun(word)

    /**
     * The common word an unknown one of [MIN_SWAPPED] letters or more becomes by swapping two neighbouring letters, with its capital
     * ("desing": "Design"), or null when no or more than one swap makes one. Shorter ones: [SwappedLetters.candidate], by frequency,
     * which also comes first for five letters.
     */
    val unswapped: String? by lazy {
        if (typed.length < MIN_SWAPPED || verdict != SpellingVerdict.UNKNOWN || others.any { it.check(typed).isWord } || isDeliberate) null
        else SwappedLetters.swaps(typed.lowercase()).mapNotNull { word ->
            if (!spelling.isCommon(word) || isNoSlipOf(word)) null else when (spelling.check(word)) {
                // an English word that German texts use too ("title") is no evidence of a slip in a German one
                SpellingVerdict.CORRECT -> word.takeIf { others.none { it.isOnlyBorrowed(word) } }
                SpellingVerdict.NEEDS_CAPITAL -> withCapital(word)
                else -> null
            }
        }.singleOrNull()
    }

    /**
     * Stage 122: the common word an unknown one of [MIN_MENDED] letters or more becomes by one of the usual slips that leave its other letters
     * alone, with the capital of its noun: one letter doubled ("verdamt": "verdammt"), one of two equal ones left out ("übrigenns": "übrigens"),
     * in German the dots of its umlauts or its ß ("uberwacht", "ueberwacht", "draussen"). null when none or more than one word fits. A capital
     * was typed: only a word that is no name, or "Petersson" would become "Peterson".
     */
    val mended: String? by lazy {
        if (typed.length < MIN_MENDED || foreignSentence || borrowed || !(verdict in NOT_LISTED || isNameInSmallLetters) || isDeliberate || !typed.all { it.isLetter() }
                || typed.drop(1).any { it.isUpperCase() }) null
        else typed.lowercase().let { redoublings(it) + if (spelling.language == "de") umlauts(it) else emptySet() }
            .filter { spelling.isCommon(it) && !isNoSlipOf(it) }.let { words -> words.singleOrNull() ?: words.singleOrNull(::isWithoutSharpS) }
            // "strasse" could be a compound of "Rasse"
            ?.takeIf { isWithoutSharpS(it) || (verdict == SpellingVerdict.UNKNOWN || isNameInSmallLetters) && others.none { other -> other.check(typed).isWord } }?.let { word ->
                when (spelling.check(word)) {
                    SpellingVerdict.CORRECT -> word
                    SpellingVerdict.NEEDS_CAPITAL -> word.takeIf { typed[0].isLowerCase() || spelling.endsCompounds(it) }?.let { withCapital(it) }
                    else -> null
                }
            }
    }

    /**
     * Whether the typed word is [word] with "ss" for "ß" ("weiss", "draussen"), the Swiss spelling. The main dictionary has some of them, so there it
     * is no evidence of a word; a capital may be a name ("Weiss"), and a word of another language in lower case stays ("gross").
     */
    fun isWithoutSharpS(word: String): Boolean =
        typed[0].isLowerCase() && word.lowercase().replace("ß", "ss") == typed && others.none { it.check(typed) == SpellingVerdict.CORRECT }

    /** "lucke": a name with a capital, else rather "Lücke". */
    private val isNameInSmallLetters get() = verdict == SpellingVerdict.OTHER_CASE && typed[0].isLowerCase()

    /** Whether the engine's own [correction] is as likely as [mended] and [unswapped]: a missing space or another common word one letter away. */
    fun isAsClose(correction: String): Boolean = ' ' in correction || isCommonNeighbour(correction)

    /**
     * Stage 130: [suggestion], a word of the lexicon one letter away, is meant rather than a compound of two nouns that no lexicon has
     * ("tagente": "Tangente", not "Tag" + "Ente"); another form of the same word is not.
     */
    fun isRatherThanCompound(suggestion: String): Boolean = ' ' !in suggestion && spelling.isListed(suggestion) && isOneEditAway(typed, suggestion)
        && !suggestion.startsWith(typed, ignoreCase = true) && !typed.startsWith(suggestion, ignoreCase = true)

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
            // nor a noun and an adjective: "Insel keltisch"
            if (parts.size == 2 && spelling.isNoun(parts[0]) && ADJECTIVE.containsMatchIn(parts[1])) return null
        }
        return candidate.takeIf { verdict == SpellingVerdict.UNKNOWN && parts.size == 2 && isCut(parts[0], parts[1]) && !isNoSlipOf(parts[0]) }
    }

    /** The typed letters are [first] and [second], with nothing or one letter (instead of the space) between them. */
    private fun isCut(first: String, second: String) = typed.length - first.length - second.length in 0..1
        && typed.startsWith(first, ignoreCase = true) && typed.endsWith(second, ignoreCase = true)

    /** Two common words that are no nouns, typed in lower case: "schonbeine" is "schon eine", not a "Schonbeine". */
    private fun isMissingSpace(first: String, second: String) = typed[0].isLowerCase() && isCut(first, second)
        && isPlain(first) && isPlain(second) && !(verdict == SpellingVerdict.NEEDS_CAPITAL && isSure)

    /** A common word that is not only a noun. */
    private fun isPlain(word: String) = spelling.isCommon(word) && spelling.check(word.lowercase()) == SpellingVerdict.CORRECT

    /** Stage 122: "auto", "chat", "bus": the main dictionary has them only in lower case, and in three or four letters they may be a slip elsewhere. */
    private val isShortNoun: Boolean get() = typed.length >= 3 && spelling.isCommon(typed)
    /** A noun must follow, and the word before is no English one as well ("in", "die"). */
    private val onlyNounHere: Boolean get() = beforeNoun && previous.first().lowercase() !in ALSO_ENGLISH
    /** A word in common use, or one so long that no other word can be meant; a short one is too often a slip ("bor", "alk"). */
    private val isSure: Boolean get() = typed.length >= MIN_SURE_COMMON && spelling.isCommon(typed)
        || typed.length >= MIN_SURE && !typed.endsWith("en") // "debuggen" may be the verb

    private fun isCommonNeighbour(candidate: String) = ' ' !in candidate && spelling.isCommon(candidate) && isOneEditAway(typed, candidate)

    private fun leansTo(other: Spelling): Boolean {
        var here = 0
        var there = 0
        var rather = 0 // "the", "but" and "you" are in the German lexicon too, but ten times as common in English texts ("her" as well)
        for (word in previous.take(MAX_PREVIOUS)) {
            val known = spelling.isListed(word)
            val knownThere = other.isListed(word) && other.isCommon(word)
            if (known && !knownThere) here++ else if (knownThere && !known) there++ else if (known && other.isOnlyBorrowed(word)) rather++
        }
        return there > here || here == 0 && rather > 0
    }

    private fun isBeforeNoun(word: String): Boolean = word.lowercase().let { it in BEFORE_NOUN || spelling.isDeclined(it) }

    companion object {
        private const val MIN_BORROWED_NAME = 4
        private const val MIN_SURE_COMMON = 5
        private const val MIN_SURE = 8
        private const val MAX_PREVIOUS = 3
        private const val MIN_SWAPPED = 5
        private const val MIN_CUT_LEAD = 170
        private const val MIN_MENDED = 4
        private val NOT_LISTED = setOf(SpellingVerdict.UNKNOWN, SpellingVerdict.FORMED, SpellingVerdict.FORMED_NEEDS_CAPITAL)
        private const val MAX_UMLAUTS = 3
        private val ENDING = Regex("(?:e[nrsm]?|ern|[nrs])?")
        private val UNSPEAKABLE = Regex("[^aeiouäöühlr][lr]$")
        private val ADJECTIVE = Regex("(?:isch|lich|ig|haft|sam)(?:e[nrsm]?)?$")
        /** The adjectives of `adjective_heads` in `tools/build_spelling_lexicon.py` that are forms of a noun as well, and "-haft". */
        private val ADJECTIVE_HEAD = Regex("(?:arm|breit|dicht|eng|fern|fest|feucht|frei|grün|grau|haft|kalt|krank|los|matt|mal|orange|reich|reif|rot|scheu|schnell|" +
            "still|süchtig|tief|tot|treu|verantwortlich|verdächtig|warm|weich|weis|weiß|weit|wert)(?:e[nrsm]?)?$")
        private val WITHOUT_DOTS = listOf("ae" to "ä", "oe" to "ö", "ue" to "ü", "a" to "ä", "o" to "ö", "u" to "ü", "ss" to "ß")
        /** Articles, prepositions, forms of "haben" and quantities that no finite verb follows; the declined words are found by their forms. */
        private val BEFORE_NOUN = ("der die das den dem des ein kein mein dein sein ihr unser euer im am zum zur vom beim ins ans aufs in an auf aus bei " +
            "mit nach von vor für ohne gegen um durch über unter hinter neben zwischen seit trotz wegen pro hab habe hast hat haben habt hatte hatten " +
            "viel mehr wenig genug etwas").split(' ').toHashSet()

        private val ALSO_ENGLISH = setOf("in", "an", "am", "die", "hat", "pro", "her")

        /** The words that [word] becomes with one of its single letters doubled or one of two equal neighbours left out. */
        internal fun redoublings(word: String): Set<String> {
            val result = LinkedHashSet<String>()
            for (i in word.indices) {
                val before = i > 0 && word[i - 1] == word[i]
                val after = i < word.lastIndex && word[i + 1] == word[i]
                if (!before && !after) result += word.substring(0, i) + word[i] + word.substring(i)
                else if (after) result += word.removeRange(i, i + 1)
            }
            return result
        }

        /** The German words that [word] becomes when the dots of one or more umlauts or a ß are put where they may be missing. */
        internal fun umlauts(word: String): Set<String> {
            val result = LinkedHashSet<String>()
            fun write(i: Int, text: String, changed: Int) {
                if (i == word.length) { if (changed > 0) result += text; return }
                write(i + 1, text + word[i], changed)
                if (changed < MAX_UMLAUTS) for ((plain, dotted) in WITHOUT_DOTS)
                    if (word.startsWith(plain, i)) write(i + plain.length, text + dotted, changed + 1)
            }
            write(0, "", 0)
            return result
        }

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
