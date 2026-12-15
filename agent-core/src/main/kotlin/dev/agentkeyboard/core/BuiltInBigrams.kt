// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import java.util.Locale

/**
 * Compact, 100% offline DE + EN bigrams and merged-word split recovery (Block 5).
 * Because `main_de.dict` contains no bigrams, this provides instant next-word predictions,
 * context disambiguation, and common merged-word splitting ("ichbin" -> "ich bin") out of the box.
 */
object BuiltInBigrams {
    private val DE_NEXT: Map<String, List<String>> = mapOf(
        "ich" to listOf("bin", "habe", "kann", "werde", "muss", "will"),
        "du" to listOf("bist", "hast", "kannst", "musst", "willst"),
        "wir" to listOf("sind", "haben", "können", "werden", "müssen"),
        "ihr" to listOf("seid", "habt", "könnt", "müsst"),
        "es" to listOf("ist", "gibt", "wird", "war", "geht"),
        "das" to listOf("ist", "war", "wird", "kann", "stimmt"),
        "wie" to listOf("geht's", "ist", "wäre", "lange", "viel"),
        "guten" to listOf("Morgen", "Tag", "Abend", "Appetit"),
        "gute" to listOf("Nacht", "Besserung", "Idee", "Fahrt"),
        "vielen" to listOf("Dank", "Grüßen"),
        "keine" to listOf("Ahnung", "Sorge", "Zeit", "Lust"),
        "kein" to listOf("Problem", "Ding", "Stress", "Thema"),
        "alles" to listOf("klar", "gut", "Gute", "richtig"),
        "bis" to listOf("bald", "gleich", "morgen", "später", "dann"),
        "auf" to listOf("jeden", "der", "dem", "die", "einmal"),
        "jeden" to listOf("Fall", "Tag"),
        "gar" to listOf("nicht", "kein", "keine", "keinen"),
        "tut" to listOf("mir", "leid"),
        "mir" to listOf("leid", "gut", "auch", "nicht"),
        "bin" to listOf("gleich", "unterwegs", "da", "fertig", "müde"),
        "schönen" to listOf("Tag", "Abend", "Urlaub", "Gruß"),
        "schönes" to listOf("Wochenende", "Wetter"),
        "viel" to listOf("Spaß", "Glück", "Erfolg", "Zeit"),
        "herzlichen" to listOf("Glückwunsch", "Dank"),
        "mit" to listOf("freundlichen", "dir", "mir", "dem", "der"),
        "freundlichen" to listOf("Grüßen"),
        "liebe" to listOf("Grüße", "dich"),
        "viele" to listOf("Grüße", "Dinge"),
        "seit" to listOf("gestern", "wann", "heute", "dem"),
        "einen" to listOf("Gefallen", "Moment", "schönen", "Tag"),
        "keinen" to listOf("Sinn", "Bock", "Plan", "Stress"),
        "hast" to listOf("du", "Recht", "Zeit"),
        "kannst" to listOf("du", "mir"),
        "können" to listOf("wir", "Sie"),
        "würde" to listOf("ich", "gerne", "sagen"),
        "nicht" to listOf("mehr", "so", "ganz", "nur", "mal"),
        "auch" to listOf("nicht", "noch", "schon", "mal"),
        "noch" to listOf("nicht", "mal", "ein", "immer"),
        "schon" to listOf("wieder", "gut", "fertig", "da"),
        "oder" to listOf("so", "nicht", "was", "doch"),
        "aber" to listOf("ich", "das", "nicht", "es"),
        "wenn" to listOf("du", "ich", "wir", "es"),
        "weil" to listOf("ich", "es", "das", "wir"),
        "dass" to listOf("ich", "du", "es", "wir", "das"),
    )

    private val EN_NEXT: Map<String, List<String>> = mapOf(
        "i" to listOf("am", "have", "will", "can", "think", "don't"),
        "i'm" to listOf("not", "going", "sorry", "here", "good"),
        "you" to listOf("are", "can", "have", "know", "want"),
        "we" to listOf("are", "can", "have", "will", "should"),
        "they" to listOf("are", "have", "will", "can"),
        "it" to listOf("is", "was", "will", "would"),
        "that" to listOf("is", "was", "would", "sounds"),
        "good" to listOf("morning", "night", "luck", "idea", "job"),
        "thank" to listOf("you", "god"),
        "thanks" to listOf("for", "a", "so"),
        "no" to listOf("problem", "worries", "way", "idea"),
        "see" to listOf("you", "ya"),
        "on" to listOf("my", "the", "it"),
        "my" to listOf("way", "bad", "phone"),
        "happy" to listOf("birthday", "new", "to"),
        "let" to listOf("me", "us", "you"),
        "let's" to listOf("go", "see", "do", "meet"),
        "sounds" to listOf("good", "great", "like"),
        "how" to listOf("are", "is", "about", "much"),
        "what" to listOf("is", "are", "about", "do"),
        "right" to listOf("now", "here", "away"),
        "at" to listOf("least", "the", "all"),
        "of" to listOf("course", "the"),
        "for" to listOf("sure", "the", "me"),
    )

    private val DE_MERGED: Map<String, String> = mapOf(
        "ichbin" to "ich bin",
        "ichhab" to "ich hab",
        "ichhabe" to "ich habe",
        "ichkann" to "ich kann",
        "ichmuss" to "ich muss",
        "ichwill" to "ich will",
        "nichtmal" to "nicht mal",
        "aufjedenfall" to "auf jeden Fall",
        "aufjeden" to "auf jeden",
        "keinproblem" to "kein Problem",
        "keineahnung" to "keine Ahnung",
        "keinesorge" to "keine Sorge",
        "allesklar" to "alles klar",
        "allesgut" to "alles gut",
        "allesgute" to "alles Gute",
        "garkein" to "gar kein",
        "garkeine" to "gar keine",
        "garkeinen" to "gar keinen",
        "garnicht" to "gar nicht",
        "bisgleich" to "bis gleich",
        "bisbald" to "bis bald",
        "bismorgen" to "bis morgen",
        "bisspäter" to "bis später",
        "gutenmorgen" to "guten Morgen",
        "gutenabend" to "guten Abend",
        "gutenacht" to "gute Nacht",
        "vielendank" to "vielen Dank",
        "kommgleich" to "komm gleich",
        "bingleich" to "bin gleich",
        "binunterwegs" to "bin unterwegs",
        "tutmirleid" to "tut mir leid",
        "vielspaß" to "viel Spaß",
        "vielglück" to "viel Glück",
        "schönentag" to "schönen Tag",
        "wasgeht" to "was geht",
        "wiegehts" to "wie geht's",
    )

    private val EN_MERGED: Map<String, String> = mapOf(
        "thankyou" to "thank you",
        "noproblem" to "no problem",
        "noworries" to "no worries",
        "seeyou" to "see you",
        "goodmorning" to "good morning",
        "goodnight" to "good night",
        "goodluck" to "good luck",
        "onmyway" to "on my way",
        "rightnow" to "right now",
        "aswell" to "as well",
        "alot" to "a lot",
        "atleast" to "at least",
        "infront" to "in front",
        "ofcourse" to "of course",
        "forsure" to "for sure",
        "eachother" to "each other",
        "nevermind" to "never mind",
        "dontknow" to "don't know",
        "dontworry" to "don't worry",
    )

    /** Built-in next-word predictions after [prevWord] for [language] ("de" or "en"). */
    @JvmStatic
    fun nextWords(prevWord: String?, language: String, limit: Int = 3): List<String> {
        if (prevWord.isNullOrBlank() || limit <= 0) return emptyList()
        val lang = language.lowercase(Locale.ROOT)
        val key = prevWord.trim().lowercase(if (lang == "de") Locale.GERMAN else Locale.ENGLISH)
        val map = when (lang) {
            "de" -> DE_NEXT
            "en" -> EN_NEXT
            else -> return emptyList()
        }
        return map[key]?.take(limit) ?: emptyList()
    }

    /** Returns the split multi-word phrase for a common merged typo ("ichbin" -> "ich bin"), or null. */
    @JvmStatic
    fun splitMerged(typed: String, language: String): String? {
        if (typed.length < 4 || typed.length > 20 || !typed.all { it.isLetter() }) return null
        val lang = language.lowercase(Locale.ROOT)
        val locale = if (lang == "de") Locale.GERMAN else Locale.ENGLISH
        val lower = typed.lowercase(locale)
        if (typed.drop(1) != lower.drop(1)) return null
        val hit = when (lang) {
            "de" -> DE_MERGED[lower] ?: EN_MERGED[lower]
            "en" -> EN_MERGED[lower]
            else -> null
        } ?: return null
        return if (typed[0].isUpperCase()) {
            hit.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        } else hit
    }
}
