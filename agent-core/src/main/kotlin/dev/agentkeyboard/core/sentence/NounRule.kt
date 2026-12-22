// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.sentence

import dev.agentkeyboard.core.sentence.GermanNouns.Companion.ACC
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.DAT
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.FEM
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.GEN
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.MASC
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.NEUT
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.NOM
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.PLURAL
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.bit
import dev.agentkeyboard.core.sentence.GermanNouns.Companion.inCases
import dev.agentkeyboard.core.sentence.GermanVerbs.Mood

/**
 * Stage 130 (owner, 2026-12-22: "Leiste wurde hier gerade nicht groß geschrieben. Ich verstehe aber den Konflikt bei 'ich leiste
 * viel' und schlage vor, dass die Abhängigkeit von Artikeln und Satzbau mit in die Korrektur einfließt"): whether a word typed in
 * lower case is a noun at its place. The article (with its preposition and adjectives) must agree with the noun, and no reading
 * as a verb, an adjective or a function word may be left. Pure: words are read, never kept.
 */
class NounRule(private val lexicon: SentenceLexicon, private val context: SentenceContext) {
    private val verbs get() = lexicon.verbs
    private val nouns get() = lexicon.nouns

    /** [joined] is the noun of two nouns written as one word, [hyphenated] the same with a hyphen between its parts. */
    class Compound(val joined: String, val hyphenated: String, val readings: Int, val head: String)

    // ------------------------------------------------------------------ the word itself

    private fun upper(word: String) = word.replaceFirstChar { it.uppercaseChar() }

    /** The readings of the word [lower] written as a noun: a common noun, a compound of two of them, or a nominalised infinitive. */
    fun readings(lower: String): Int {
        if (lower in NEVER_NOUNS || NUMBER.containsMatchIn(lower) || isAdjectiveAsNoun(lower)) return 0
        // "die neue", "der alte": the adjective without its noun
        if (INFLECTED.containsMatchIn(lower) && lower !in ADJECTIVE_NOUNS && isAdjective(lower)) return 0
        val written = upper(lower)
        val known = nouns.readings(written)
        if (known != 0 && (nouns.frequency(written) >= SentenceRepair.MIN_ARTICLE_NOUN_FREQUENCY || context.isCompoundPart(lower))) return known
        // a rare noun, but long and nothing else ("fahrradschloss")
        if (known != 0 && lower.length >= MIN_LONG && context.frequency(lower) < 0) return known
        // the noun list lacks a few common nouns ("Wette", "Taste"); those in -e are feminine
        if (known == 0 && lower.endsWith("e") && lower.length >= MIN_WITHOUT_ENTRY && context.isCompoundPart(lower)) return FEMININE
        // a known word that no noun is: "zeitweise", "notfalls"
        return if (known != 0 || context.frequency(lower) >= 0) 0 else compound(lower)?.readings ?: 0
    }

    /** "das Schreiben", "beim Essen": the infinitive [lower] as a neuter noun. */
    private fun infinitiveReadings(lower: String) =
        if (lower.endsWith("n") && verbs.knows(lower)) bit(NEUT, NOM) or bit(NEUT, DAT) or bit(NEUT, ACC) else 0

    /**
     * [word] as a compound of two common nouns ("vorschlägeleiste": Vorschläge + Leiste), also with a linking s, n or en
     * ("arbeitszimmer"); null for a word the lexicon knows itself, a verb ("gewährleiste") or an adjective ("himmelblau").
     */
    fun compound(word: String): Compound? {
        if (word.length !in MIN_FIRST + MIN_HEAD..40 || !word.all { it.isLetter() }) return null
        val lower = word.lowercase()
        if (nouns.readings(upper(lower)) != 0 || verbs.readings(lower).isNotEmpty() || verbs.knows(lower) || ADJECTIVE_END.containsMatchIn(lower)) return null
        var best: Compound? = null
        var bestScore = 0
        for (cut in MIN_FIRST..lower.length - MIN_HEAD) {
            val head = upper(lower.substring(cut))
            if (head.lowercase() in NEVER_NOUNS || head.length == MIN_HEAD && !context.isCompoundPart(head)) continue
            val headFrequency = partFrequency(head) ?: continue
            val first = firstPart(lower.substring(0, cut)) ?: continue
            if (isAdjective(head.lowercase())) continue // last: it asks the main dictionary
            val score = minOf(headFrequency, first.second)
            if (score <= bestScore) continue
            bestScore = score
            val start = upper(lower.substring(0, cut))
            best = Compound(start + head.lowercase(), "$start-$head", nouns.readings(head), head)
        }
        return best
    }

    /** The first part of a compound: a common noun, also with its linking ending; with the frequency of that noun. */
    private fun firstPart(part: String): Pair<String, Int>? {
        for (ending in LINKS) {
            if (!part.endsWith(ending) || part.length - ending.length < MIN_FIRST) continue
            val noun = upper(part.dropLast(ending.length))
            partFrequency(noun)?.let { return noun to it }
        }
        return null
    }

    /** How common [noun] is, when that is common enough for a part of a compound; the noun list lacks a few ("Taste"), the spelling lexicon has them. */
    private fun partFrequency(noun: String): Int? {
        val f = if (nouns.readings(noun) != 0) nouns.frequency(noun) else -1
        return if (f >= MIN_PART_FREQUENCY) f else if (noun.length > MIN_FIRST && context.isCompoundPart(noun)) maxOf(f, 1) else null
    }

    /** An adjective (also a participle) in any of its forms: its stem is known with two endings only an adjective takes. */
    fun isAdjective(lower: String): Boolean {
        for (ending in ADJECTIVE_ENDINGS) {
            if (!lower.endsWith(ending) || lower.length - ending.length < 2) continue
            val stem = lower.dropLast(ending.length)
            if (context.frequency(stem + "es") >= 0 && context.frequency(stem + "em") >= 0) return true
        }
        return false
    }

    /** An adjective form as it stands between an article and its noun. */
    private fun isInflectedAdjective(lower: String) = lower.length > 3 && !lower.startsWith("all") &&
        ADJECTIVE_ENDINGS.any { it.isNotEmpty() && lower.endsWith(it) } && isAdjective(lower) && GermanWords.determiner(lower) == null

    /** "Berliner", "Hamburger": between an article and its noun; as a noun itself it would end the phrase. */
    private fun isPlaceAdjective(word: String) = word.length > 5 && word.first().isUpperCase() && word.endsWith("er") &&
        word.dropLast(2).let { it.length >= 4 && context.frequency(it) >= 0 && nouns.readings(it) == 0 }

    // ------------------------------------------------------------------ the place

    /** What stands before the word: the readings of its article, the cases its preposition allows, and what else is known. */
    private class Place(val article: Int, val cases: Int, val preposition: Boolean, val contraction: Boolean, val adjectives: Int,
                        /** The article alone could be a pronoun: the subject or the object of a verb ("mit der rede ich nicht"). */
                        val pronoun: Boolean, /** "sein" right before the word: perhaps the verb ("reduziert sein können", "falsch sein muss"). */ val bareSein: Boolean,
                        /** "am besten", "am liebsten": complete without a noun, a verb may follow ("am besten gehen wir"). */ val superlative: Boolean,
                        /** "erste", "nächsten", "letztes" right before the word */ val ordinal: Boolean,
                        val every: Boolean, /** "meine", "ihre": a verb may follow in the plural ("meine kosten 5 Euro") */ val possessive: Boolean,
                        /** Only the article, and it could be a pronoun ("der halt nie", "mit dem halt", but "auf dem weg"). */ val bare: Boolean,
                        /** index of the first word of the phrase in the list, counted backwards */ val length: Int)

    private val anyCase = (1 shl NOM) or (1 shl GEN) or (1 shl DAT) or (1 shl ACC)

    /** [previous]: the words before the word, the nearest first (lower case as typed is fine). */
    private fun place(previous: List<String>): Place? {
        var i = 0
        while (i < previous.size && i < MAX_ADJECTIVES && (previous[i].first().isLowerCase() && isInflectedAdjective(previous[i]) || isPlaceAdjective(previous[i]))) i++
        val word = previous.getOrNull(i) ?: return null
        GermanWords.contraction(word).let { if (it != 0) return Place(it, anyCase, preposition = true, contraction = true, adjectives = i, pronoun = false, bareSein = false,
            superlative = i == 1 && word.equals("am", ignoreCase = true) && previous[0].endsWith("sten"), ordinal = i > 0 && ORDINAL.matches(previous[0]), every = false, possessive = false, bare = false, length = i + 1) }
        val det = GermanWords.determiner(word) ?: return null
        if (det.family == "welch") return null
        val before = previous.getOrNull(i + 1)
        val cases = before?.let { GermanWords.prepositionCases(it) } ?: 0
        return Place(det.readings, if (cases != 0) cases else anyCase, cases != 0, contraction = false, adjectives = i,
            pronoun = isPronounToo(word.lowercase(), det.family, cases != 0), bareSein = i == 0 && word.equals("sein", ignoreCase = true),
            superlative = false, ordinal = i > 0 && ORDINAL.matches(previous[0]), every = det.family == "jed" || det.family == "dies", possessive = det.family !in GermanWords.ownFamilies && det.family != "kein" && det.family != "ein",
            bare = i == 0 && isPronounToo(word.lowercase(), det.family, cases != 0) && (cases == 0 || before!!.lowercase() in PERSON_PREPOSITIONS), length = i + 1)
    }

    /** "die", "jeder", "keiner", "ihr" stand alone as well: the subject or the object of a verb that follows ("jeder macht das", "ihr helfen"). */
    private fun isPronounToo(word: String, family: String, preposition: Boolean) = family in GermanWords.ownFamilies || word == "ihr" || word == "keiner" ||
        !preposition && word.endsWith("er") && word != "unser" && word != "euer"

    enum class Evidence { NONE, LIKELY, SURE }

    /**
     * While the word is typed, before anything after it is known: SURE when what stands before it leaves only the noun
     * ("die ganze leiste", "in der leiste", "beim schreiben"), LIKELY when the noun fits but the next word could still make it a
     * verb ("die leiste": "die leiste ich mir").
     */
    fun before(previous: List<String>, lower: String): Evidence {
        if (lower.isEmpty() || !lower.first().isLowerCase() || context.isProtected(lower)) return Evidence.NONE
        val place = place(previous) ?: return Evidence.NONE
        if (fitting(place, lower) == 0 || isAdjective(lower)) return Evidence.NONE
        val finite = finite(lower)
        val infinitive = lower.endsWith("n") && verbs.knows(lower)
        if (place.superlative && (infinitive || finite.isNotEmpty())) return Evidence.NONE
        val sure = when {
            finite.isEmpty() && !infinitive -> if (mayBeParticle(lower, place)) return Evidence.NONE else !mayBeAdjective(lower)
            place.contraction -> !infinitive || place.adjectives == 0 && !lower.endsWith("igen") && !lower.endsWith("ichen")
            // "eine frage", "in meiner suche", "mein leben": no pronoun, so nothing a verb could follow; but "mit der rede ich nicht"
            !place.pronoun -> !place.bareSein && (!infinitive || place.adjectives == 0 && !(place.possessive && previous[0].endsWith("e")))
            // only the form of "ich", which nobody uses behind an adjective
            else -> !infinitive && finite.all { it.slot == 1 } && place.adjectives > 0
        }
        return if (sure) Evidence.SURE else Evidence.LIKELY
    }

    /** The noun readings of [lower] that the article and the preposition of [place] allow. */
    private fun fitting(place: Place, lower: String): Int {
        val own = readings(lower)
        val fits = inCases(place.article and own, place.cases)
        if (fits != 0) return fits
        // a nominalised verb the noun list may lack; without a preposition in front only with an entry of its own ("am nächsten stehen")
        return if (place.contraction && place.adjectives == 0) place.article and infinitiveReadings(lower) else 0
    }

    /** "der weg", "das mal": a common particle as well; it is the noun behind a preposition with its article or behind an adjective. */
    private fun mayBeParticle(lower: String, place: Place) = when (lower) {
        in PARTICLES -> place.adjectives == 0 && !place.contraction && (!place.preposition || place.bare) || place.superlative && !place.ordinal
        // "das nächste mal", "zum ersten mal", but "das ganze mal erklären"
        "mal" -> !place.every && !place.ordinal
        else -> false
    }

    /**
     * Perhaps an adjective the dictionary has not in all its forms ("im zeitigen Frühjahr", "die stumme Göttin"): it has its ending and is
     * known in lower case; only the next word can tell.
     */
    private fun mayBeAdjective(lower: String) = isAdjective(lower) || context.frequency(lower) >= 0 && INFLECTED.containsMatchIn(lower)

    /** "die alte", "der zuständige", "die verwandten": a noun that is an adjective, declined like one; both spellings can be meant. */
    private fun isAdjectiveAsNoun(lower: String) = lower == "achten" || INFLECTED.find(lower)?.let {
        nouns.readings(upper(lower.substring(0, it.range.first)) + "en") and DECLINED_LIKE_ADJECTIVE == DECLINED_LIKE_ADJECTIVE } == true

    private fun finite(lower: String) = verbs.readings(lower).filter { it.mood != Mood.SUBJUNCTIVE_1 }

    /**
     * R7: the lower case word at [w] of [t] is a noun, now that the word after it is known. [end] is the end of its clause,
     * [start] its beginning; [closed]: the sentence has ended.
     */
    fun isNoun(t: List<Tok>, w: Int, start: Int, end: Int, closed: Boolean): Boolean {
        val tok = t[w]
        if (!tok.isWord || tok.capitalized) return false
        val next = t.getOrNull(w + 1)
        if (next == null && !closed) return false
        // "die liebe Frau", "die test-seite": something that belongs to the word follows
        if (next != null && (next.capitalized || next.kind == Tok.Kind.OTHER || next.text == "-" || next.kind == Tok.Kind.NUMBER)) return false
        val lower = tok.lower
        val previous = (w - 1 downTo maxOf(start, w - MAX_ADJECTIVES - 2)).map { t[it].text }
        val place = place(previous) ?: return false
        if (context.isProtected(tok.text) || isImperative(t, w, start, end)) return false
        val finite = finite(lower)
        val infinitive = lower.endsWith("n") && verbs.knows(lower)
        val nextFinite = if (next != null && next.isWord) finite(next.lower) else emptyList()
        val readings = fitting(place, lower)
        val clauseStart = w - place.length == start
        // the preposition before the article opens the clause
        val prepositionStart = place.preposition && w - place.length - 1 == start
        val main = t[start].lower !in GermanWords.subordinators
        if (readings == 0) {
            if (!infinitive || next == null || nextFinite.isEmpty() || next.lower in GermanWords.prefieldAdverbs) return false
            val asNoun = place.article and infinitiveReadings(lower)
            // "nach dem duschen bin ich": the preposition and its article, then the verb of the clause
            if (place.preposition) return prepositionStart && inCases(asNoun, place.cases) and bit(NEUT, DAT) != 0 && place.adjectives == 0 && nextFinite.none { it.lemma in MODAL_VERBS }
            // "das warten nervt", "das ständige warten nervt": the noun list has no such noun, and the verb of the clause follows
            return clauseStart && asNoun and bit(NEUT, NOM) != 0 && (place.adjectives == 0 || previous[0].endsWith("e")) &&
                nextFinite.any { it.slot == 3 } && nextFinite.none { it.slot == 1 || it.lemma in INFINITIVE_VERBS } && nouns.readings(upper(next.lower)) == 0
        }
        val predicate = nextFinite.any { it.slot == 3 } && nextFinite.none { it.lemma in MODAL_VERBS }
        // "sein verhalten war komisch", but "falsch sein muss"
        if (place.bareSein && infinitive && !(clauseStart && main && predicate && finite.none { it.lemma in INFINITIVE_VERBS })) return false
        if (place.superlative && (infinitive || finite.isNotEmpty())) return false
        val adjective = if (finite.isEmpty() && !infinitive) mayBeAdjective(lower) else isAdjective(lower)
        // "heute" is also a form of "heuen", "ist" also a noun ("das Ist")
        val nextIsVerb = nextFinite.isNotEmpty() && next != null && next.lower !in GermanWords.prefieldAdverbs &&
            (nouns.readings(upper(next.lower)) == 0 || nextFinite.any { it.lemma in COMMON_VERBS })
        if (finite.isEmpty() && !infinitive && !adjective) return when {
            // "der weg ist gesperrt", "die kraft fehlt": the verb of a main clause right behind it leaves only the noun
            mayBeParticle(lower, place) -> lower in PARTICLES_BEFORE_VERB && clauseStart && main && predicate
            // "den brauch ich": a short form no list has
            place.pronoun && next != null && next.isWord && GermanWords.pronoun(next.text, false)?.nominativeOnly == true -> false
            else -> true
        }
        // "wenn die lachen ist alles gut": in a clause of its own the verb stands last, and "ist" does not go with a plural
        if (infinitive && !main && nextIsVerb && nextFinite.none { it.slot == 4 || it.slot == 6 }) return false
        // a clause without its comma may begin with the article: "leute die fragen sind mir lieber", "ich weiß nicht was die kosten"
        val secondClause = place.pronoun && place.adjectives == 0 && !place.preposition && finite.any { it.slot == 3 || it.slot == 6 }
        val before = t.getOrNull(w - 2)?.takeIf { w - 2 >= start }
        if (secondClause && before != null && (before.capitalized && w - 2 > start || before.lower in RELATIVE_HEADS || before.lower in GermanWords.questionWords && before.lower != "wer" ||
                w - 2 == start && before.capitalized && nouns.readings(before.text) != 0 && GermanWords.pronoun(before.text, true) == null)) return false
        // "die liebe": also an adjective; only a verb or the end right behind it leaves the noun
        if (adjective && !nextIsVerb && !(next == null || next.text in ".!?")) return false
        if (place.contraction) return !adjective || nextIsVerb
        if (place.pronoun && next != null && next.isWord && (GermanWords.pronoun(next.text, false) != null || next.lower in GermanWords.objectPronouns ||
                GermanWords.determiner(next.text) != null)) {
            // "die leiste ich", "das essen wir", "die arbeiten mir": only behind a preposition is it no verb, and only without a subject after it
            return place.preposition && GermanWords.pronoun(next.text, false)?.nominativeOnly != true && !infinitive && finite.all { it.slot == 1 }
        }
        // the verb of the clause, if it has another one
        val others = (start until end).filter { it != w && t[it].isWord && !t[it].capitalized && it !in (w - place.length) until w }
        val otherVerbs = others.flatMap { i -> finite(t[i].lower) }
        val governs = { r: GermanVerbs.Reading -> r.lemma in INFINITIVE_VERBS }
        // "was die macht ist egal", "wer die leiste": a question word in front makes the article its subject or object
        val asked = start < w && t[start].lower in GermanWords.questionWords && start + place.length == w - 1 + 0
        if (nextIsVerb && !(asked && finite.any { it.slot == 3 || it.slot == 6 })) {
            // two finite verbs side by side: the first one is the noun, unless it is the infinitive of the second ("das essen will ich")
            // ("mit dem rauchen habe ich aufgehört": behind a preposition only a modal verb takes it)
            if (!infinitive || nextFinite.none(governs) || prepositionStart && nextFinite.none { it.lemma in MODAL_VERBS }) return true
            return clauseStart && nextFinite.any { it.slot == 3 } && nextFinite.none { it.slot == 1 } && readings and singularNominative != 0
        }
        if (infinitive && (otherVerbs.any(governs) || others.any { t[it].lower == "zu" })) return false
        // a second clause without a comma: "ich glaube die fragen heute nach"
        if (secondClause) {
            if ((start until w - 1).any { i -> t[i].isWord && finite(t[i].lower).any { it.lemma in OPINION_VERBS } }) return false
            if (!main && next != null && next.isWord && next.lower in GermanWords.prefieldAdverbs) return false
        }
        // no verb yet and a clause that ends with it: "weil wir das essen (müssen)"
        val subordinate = start < t.size && t[start].lower in GermanWords.subordinators || others.any { t[it].lower in GermanWords.subordinators }
        if (otherVerbs.isEmpty() && subordinate) return false
        if (otherVerbs.isEmpty()) {
            // the word could be the only verb of the clause: is there a subject for one of its forms?
            for (r in finite) when (r.slot) {
                1 -> if (others.any { t[it].lower == "ich" }) return false
                2 -> if (others.any { t[it].lower == "du" }) return false
                3, 6 -> if (!place.preposition) return false
                4 -> if (others.any { t[it].lower == "wir" }) return false
                5 -> if (others.any { t[it].lower == "ihr" }) return false
            }
            // a bare "die leiste auch" may still go on with "ich"; an adjective or a preposition in front rules that out
            return place.preposition || place.adjectives > 0 || next == null || next.kind == Tok.Kind.PUNCT ||
                GermanWords.prepositionCases(next.text) != 0
        }
        return true
    }

    /**
     * R7b: "die Frage ich mal", "das Spiel ich nicht": the capital word at [w] is the verb, its article the object, when the subject of
     * its form follows and the clause from [start] until [end] has no other verb. The keyboard may have set the capital itself.
     */
    fun isVerb(t: List<Tok>, w: Int, start: Int, end: Int, closed: Boolean): Boolean {
        val tok = t[w]
        if (w == start || !tok.capitalized || tok.text.drop(1).any { it.isUpperCase() } || context.isProtected(tok.text)) return false
        val subject = t.getOrNull(w + 1)?.takeIf { it.isWord }?.let { GermanWords.pronoun(it.text, false) }?.takeIf { it.nominativeOnly } ?: return isImperative(t, w, start, end)
        if (t.getOrNull(w + 2) == null && !closed) return false // "das ist die Frage ich weiß": the next word may be another verb
        val det = GermanWords.determiner(t[w - 1].text) ?: return false
        if (det.family != "d" || w - 1 != start && !(w - 2 == start && GermanWords.prepositionCases(t[start].text) != 0)) return false
        val forms = verbs.readings(tok.lower) + if (1 in subject.slots) verbs.readings(tok.lower + "e") else emptyList()
        return forms.any { it.slot in subject.slots } && (w + 2 until end).none { t[it].isWord && !t[it].capitalized && (finite(t[it].lower).isNotEmpty() || t[it].lower in SHORT_FORMS) }
    }

    /** "den schlag dir aus dem Kopf", "die schau dir mal an": the object, then the stem of a verb and "dir". */
    private fun isImperative(t: List<Tok>, w: Int, start: Int, end: Int): Boolean {
        val lower = t[w].lower
        return w - 1 == start && t.getOrNull(w + 1)?.lower == "dir" && t[start].lower.let { it == "den" || it == "die" || it == "das" } && verbs.knows(lower + "en") &&
            (w + 2 until end).none { t[it].isWord && !t[it].capitalized && (finite(t[it].lower).isNotEmpty() || t[it].lower == "zu") }
    }

    private val singularNominative = bit(0, NOM) or bit(1, NOM) or bit(NEUT, NOM)

    companion object {
        private const val MIN_FIRST = 3
        private const val MIN_HEAD = 3
        private const val MAX_ADJECTIVES = 2
        private const val MIN_WITHOUT_ENTRY = 5
        private const val MIN_LONG = 10
        private val FEMININE = bit(FEM, NOM) or bit(FEM, GEN) or bit(FEM, DAT) or bit(FEM, ACC)
        /** Words the noun list has as nouns ("das Heute", "das Soll", "das Mehr"), but nobody means them so. */
        private val NEVER_NOUNS = setOf("heute", "gestern", "jetzt", "hier", "leider", "notfalls", "selbst", "super", "fix", "laut", "dunkel", "soll", "mehr", "sein", "ich", "du", "er", "sie", "es", "man", "des",
            "ja", "nein", "nichts", "etwas", "paar", "bisschen", "sog", "aber", "oder", "wenn", "und", "für", "wider", "gegen", "von", "bei", "aus", "auf",
            "zu", "um", "vor", "mir", "dir", "uns", "sowieso", "nix", "prima", "top", "extra", "arg", "rosa", "lila", "orange", "daheim", "hundert", "tausend", "trotz", "samt", "plus",
            "minus", "ultra", "mini", "links", "rechts", "eben", "gern", "okay", "ok", "net", "non", "van", "out", "back", "ach", "wat", "niemand", "allerlei", "anfangs", "falls",
            "mittels", "namens", "eigens", "mangels", "alias", "morgens", "abends", "mittags", "nachts", "vormittags", "nachmittags", "werktags", "wochentags", "feiertags", "sonntags", "montags",
            "dienstags", "mittwochs", "donnerstags", "freitags", "samstags", "großteils", "fürs", "zwecks", "rings", "eingangs", "alters", "willens", "betreffs", "angesichts", "sommers", "winters",
            "vorweg", "fehl", "untern", "präsent", "bedacht", "qualitativ", "signifikant", "souverän", "simultan", "simpel", "brillant", "final", "explosiv", "additiv", "iterativ", "dual",
            "injektiv", "flott", "nasal", "grotesk", "lateral", "komplementär", "demonstrativ", "instrumental", "visionär", "gläsern", "reaktionär", "stereotyp", "scheu", "urbar", "schuldhaft",
            "bayrisch", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "elf", "zwölf")
        private val NUMBER = Regex("(zehn|zig|ßig|ziger|ßiger|hundert|tausend)$")
        private val ORDINAL = Regex("(?i)(erst|zweit|dritt|viert|fünft|zehnt|x-t|nächst|letzt|vorletzt|vorig|vergangen|einzig|ander|besagt)e[nmrs]?")
        private val INFLECTED = Regex("e[nmrs]?$")
        /** The readings only an adjective as a noun has in -en: genitive, dative and accusative masculine, genitive and dative feminine. */
        private val DECLINED_LIKE_ADJECTIVE = bit(MASC, GEN) or bit(MASC, DAT) or bit(MASC, ACC) or bit(FEM, GEN) or bit(FEM, DAT)
        /** Nouns that are common particles in lower case as well. */
        private val PARTICLES = setOf("weg", "ehe", "morgen", "wohl", "teils", "kraft", "dank", "statt", "klasse", "halt", "leid", "bar", "grad", "heim", "übel", "weh", "hoch", "rum",
            "grün", "rot", "blau", "schwarz", "weiß", "gelb", "recht", "unrecht", "ernst", "platt", "solo", "inkognito", "fort", "voraus", "abseits", "jenseits", "diesseits", "gehorsam",
            "bescheid", "heil", "feind", "pleite", "spitze")
        /** Prepositions that often stand before a person: "der" and "dem" behind them can be one. */
        private val PERSON_PREPOSITIONS = setOf("mit", "von", "bei", "zu", "für", "gegen", "ohne", "nach")
        /** "ich brauch", "ich freu mich": forms the verb list lacks. */
        private val SHORT_FORMS = setOf("hab", "brauch", "freu", "geh", "komm", "mach", "find", "glaub", "denk", "seh", "schreib", "frag", "sag", "wart", "lass", "kauf", "bleib",
            "steh", "schau", "hol", "hör", "hass", "wünsch", "würd", "hätt", "wär", "könnt", "möcht", "schick", "nehm", "krieg", "versteh")
        /** What a relative clause without a comma goes on from ("alle die warten"). */
        private val RELATIVE_HEADS = setOf("alle", "alles", "jemand", "niemand", "leute", "denen")
        /** Verbs a clause follows without "dass" ("ich glaube die kommen nicht"). */
        private val OPINION_VERBS = GermanWords.reportingVerbs + setOf("hoffen", "wissen", "finden", "wetten", "schwören", "fürchten")
        /** Those of them that only a noun is between its article and the verb. */
        private val PARTICLES_BEFORE_VERB = setOf("weg", "ehe", "kraft", "klasse")
        /** Nouns in -e that are a form of an adjective as well ("die liebe Frau", "die Liebe ist"). */
        private val ADJECTIVE_NOUNS = setOf("liebe", "breite", "weite", "tiefe", "stille", "treue", "leere", "ferne", "kühle", "frische", "dichte", "reife",
            "schwere", "wüste", "helle", "ebene", "gerade", "runde", "spitze")
        /** Both parts of a compound are common nouns (frequency of the form in the main dictionary). */
        const val MIN_PART_FREQUENCY = 90
        /** "körperhaft", "ehelichen", "interventionellen", "einschließendes": the end of an adjective, not a noun of its own. */
        private val ADJECTIVE_END = Regex("(haft|los|bar|sam|lich|isch|ell|frei|voll|reich|arm|fest|weit|wert|leer)(e[nmrs]?)?$|ende[mrs]$")
        private val LINKS = arrayOf("", "s", "es", "n", "en")
        private val ADJECTIVE_ENDINGS = arrayOf("", "e", "en", "er", "es", "em")
        private val COMMON_VERBS = setOf("sein", "haben", "werden", "können", "müssen", "sollen", "wollen", "dürfen", "machen", "gehen", "kommen")
        /** "mit dem reden will ich nicht": there the infinitive is a verb. */
        private val MODAL_VERBS = setOf("können", "müssen", "sollen", "wollen", "dürfen", "mögen", "möchten", "werden", "lassen", "gehen", "kommen", "tun", "brauchen")
        /** Verbs that take an infinitive: before or behind it a word in -en can be one ("das essen will ich", "wir gehen essen"). */
        private val INFINITIVE_VERBS = setOf("können", "müssen", "sollen", "wollen", "dürfen", "mögen", "werden", "lassen", "gehen", "kommen",
            "fahren", "bleiben", "helfen", "lernen", "lehren", "sehen", "hören", "schicken", "brauchen", "tun", "möchten", "fühlen", "haben")
    }
}
