// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import java.util.Locale

/**
 * Pure-logic apostrophe normalization and extended German/English contractions:
 * 1. Accent-to-apostrophe normalization between letters: "gibt´s" -> "gibt's", "hat´s" -> "hat's",
 *    "sein´s" -> "sein's", "wie`s" -> "wie's", "don´t" -> "don't".
 * 2. Extended German contractions without apostrophe ("wies" -> "wie's", "wos" -> "wo's", "wers" -> "wer's",
 *    "mirs" -> "mir's", "dirs" -> "dir's", "machn" -> "mach'n", "habn" -> "hab'n").
 * 3. English contractions ("dont" -> "don't", "cant" -> "can't", "im" -> "I'm", "youre" -> "you're", ...),
 *    applied only when the keyboard is English or the sentence leans English.
 */
object ApostropheShortForms {
    private val ACCENT_APOSTROPHES = setOf('´', '`', 'ʻ', 'ʼ', '′')

    /**
     * Replaces an acute/grave accent typed between two letters with a straight apostrophe `'`.
     * Returns null if no accent needs replacing.
     */
    @JvmStatic
    fun normalizeAccentApostrophe(typed: String): String? {
        if (typed.length < 3) return null
        var changed = false
        val sb = StringBuilder(typed.length)
        for (i in typed.indices) {
            val ch = typed[i]
            if (ch in ACCENT_APOSTROPHES && i > 0 && i < typed.lastIndex
                && typed[i - 1].isLetter() && typed[i + 1].isLetter()
            ) {
                sb.append('\'')
                changed = true
            } else {
                sb.append(ch)
            }
        }
        return if (changed) sb.toString() else null
    }

    private val GERMAN_EXTRA_SHORT_FORMS = mapOf(
        "wies" to "wie's",
        "wos" to "wo's",
        "wers" to "wer's",
        "mirs" to "mir's",
        "dirs" to "dir's",
        "ihms" to "ihm's",
        "ihrs" to "ihr's",
        "machn" to "mach'n",
        "habn" to "hab'n",
        "kanns" to "kann's",
        "wills" to "will's",
        "solls" to "soll's",
        "darfs" to "darf's",
        "mags" to "mag's",
        "hats" to "hat's",
        "gibts" to "gibt's",
        "gehts" to "geht's",
        "wirds" to "wird's",
        "ists" to "ist's",
        "wars" to "war's",
        "wärs" to "wär's",
        "kommts" to "kommt's",
        "läufts" to "läuft's",
        "klappts" to "klappt's",
        "stimmts" to "stimmt's",
        "brauchts" to "braucht's",
        "reichts" to "reicht's",
        "lohnts" to "lohnt's",
        "passts" to "passt's",
        "scheints" to "scheint's",
        "schaffts" to "schafft's",
        "bringts" to "bringt's",
        "heißts" to "heißt's",
        "schmeckts" to "schmeckt's",
        "funktionierts" to "funktioniert's",
    )

    /** Extended German colloquial contractions (lowercase -> lowercase with apostrophe). */
    @JvmStatic
    fun germanExtra(typed: String): String? {
        if (typed.length < 3 || !typed.all { it.isLetter() }) return null
        val lower = typed.lowercase(Locale.GERMAN)
        if (typed.drop(1) != lower.drop(1)) return null
        val target = GERMAN_EXTRA_SHORT_FORMS[lower] ?: return null
        return matchFirstCase(typed, target, Locale.GERMAN)
    }

    /** Common English contractions without apostrophe. */
    private val ENGLISH_CONTRACTIONS = mapOf(
        "dont" to "don't",
        "cant" to "can't",
        "wont" to "won't",
        "didnt" to "didn't",
        "doesnt" to "doesn't",
        "isnt" to "isn't",
        "arent" to "aren't",
        "wasnt" to "wasn't",
        "werent" to "weren't",
        "havent" to "haven't",
        "hasnt" to "hasn't",
        "hadnt" to "hadn't",
        "wouldnt" to "wouldn't",
        "couldnt" to "couldn't",
        "shouldnt" to "shouldn't",
        "youre" to "you're",
        "youve" to "you've",
        "youll" to "you'll",
        "youd" to "you'd",
        "theyre" to "they're",
        "theyve" to "they've",
        "theyll" to "they'll",
        "theyd" to "they'd",
        "weve" to "we've",
        "thats" to "that's",
        "whats" to "what's",
        "heres" to "here's",
        "theres" to "there's",
        "whos" to "who's",
        "wheres" to "where's",
        "lets" to "let's",
        "ive" to "I've",
        "im" to "I'm",
        "hes" to "he's",
        "shes" to "she's",
    )

    /**
     * English contraction target for [typed], or null.
     * Note: "im" is excluded unless [allowAmbiguousWithGerman] is true (e.g. English keyboard or strong English sentence),
     * so German "im Haus" is never touched.
     */
    @JvmStatic
    fun englishContraction(typed: String, allowAmbiguousWithGerman: Boolean): String? {
        if (typed.length < 2 || !typed.all { it.isLetter() }) return null
        val lower = typed.lowercase(Locale.ENGLISH)
        if (typed.drop(1) != lower.drop(1)) return null
        if (!allowAmbiguousWithGerman && (lower == "im" || lower == "lets")) return null
        val target = ENGLISH_CONTRACTIONS[lower] ?: return null
        return if (target.startsWith("I'")) target else matchFirstCase(typed, target, Locale.ENGLISH)
    }

    private fun matchFirstCase(typed: String, target: String, locale: Locale): String =
        if (typed[0].isUpperCase()) {
            target.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        } else target
}
