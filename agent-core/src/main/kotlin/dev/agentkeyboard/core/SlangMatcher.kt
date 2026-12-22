// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import java.util.Locale
import kotlin.math.abs

/**
 * Pure-logic slang & Denglish helper (Block 2):
 * 1. Productive Denglish participle/verb recognition ("geghostet", "gecrasht", "geupdated", "geliked", ...).
 * 2. Prefix completions for learned/known slang words ("lowk" -> "lowkey").
 * 3. Unambiguous edit-distance-1 typo recovery toward user-learned slang words ("cring" -> "cringe", "diggaa" -> "digga").
 */
object SlangMatcher {
    private val DENGLISH_STEMS = setOf(
        "ghost", "crash", "updat", "lik", "chill", "fix", "push", "check", "post", "stream",
        "dropp", "drop", "hyp", "flex", "cring", "snip", "clutch", "boost", "mut", "bann",
        "kick", "loot", "spawn", "trigger", "pinn", "tagg", "logg", "render", "cach", "klon",
        "clon", "fork", "merg", "rebas", "deploy", "scroll", "swip", "zoom", "past", "beam",
        "flash", "hack", "leak", "mobb", "own", "prank", "roast", "scamm", "spamm", "spoiler",
        "stalk", "troll", "vib", "wip", "sav", "shar", "chat", "chatt", "matc", "match",
        "block", "unblock", "follow", "unfollow", "add", "edit", "test", "ping", "bugg", "lagg",
        "nerf", "buff", "grind", "farm", "camp", "rush", "tilt", "carry", "feed", "throw",
        "record", "upload", "download", "install", "reset", "boot", "reboot", "sync", "link",
    )

    /** Productive Germanized English participle ("ge" + stem + "t"/"et"/"ed"/"te"/"ten"). */
    @JvmStatic
    fun isProductiveDenglish(typed: String): Boolean {
        if (typed.length < 6 || typed.length > 24 || !typed.all { it.isLetter() }) return false
        val lower = typed.lowercase(Locale.GERMAN)
        if (!lower.startsWith("ge")) return false
        val rest = lower.substring(2)
        for (suffix in listOf("et", "ed", "te", "ten", "t")) {
            if (rest.endsWith(suffix) && rest.length > suffix.length + 2) {
                val stem = rest.dropLast(suffix.length)
                if (stem in DENGLISH_STEMS) return true
            }
        }
        return false
    }

    /** Returns up to [limit] slang completions starting with [prefix] (case-insensitive, min 3 chars). */
    @JvmStatic
    fun completions(prefix: String, slangWords: Collection<String>, limit: Int = 2): List<String> {
        if (prefix.length < 3 || slangWords.isEmpty()) return emptyList()
        val lower = prefix.lowercase(Locale.ROOT)
        return slangWords.asSequence()
            .filter { it.length > lower.length && it.lowercase(Locale.ROOT).startsWith(lower) }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sortedBy { it.length }
            .take(limit)
            .toList()
    }

    /**
     * Finds a single unambiguous edit-distance-1 match for [typed] among [learnedSlang]
     * (e.g. "cring" -> "cringe", "diggaa" -> "digga", "lowky" -> "lowkey").
     */
    @JvmStatic
    fun nearestLearnedSlang(typed: String, learnedSlang: Collection<String>): String? {
        if (typed.length < 4 || !typed.all { it.isLetter() } || learnedSlang.isEmpty()) return null
        val lower = typed.lowercase(Locale.ROOT)
        var match: String? = null
        for (word in learnedSlang) {
            val wLower = word.lowercase(Locale.ROOT)
            if (wLower == lower) return null // exact match already
            if (abs(wLower.length - lower.length) > 1) continue
            if (isEditDistanceOne(lower, wLower)) {
                if (match != null && !match.equals(word, ignoreCase = true)) return null // ambiguous
                match = word
            }
        }
        val winner = match ?: return null
        return if (typed[0].isUpperCase() && winner[0].isLowerCase()) {
            winner.replaceFirstChar { it.titlecase(Locale.ROOT) }
        } else winner
    }

    private fun isEditDistanceOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (la == lb) {
            var diff1 = -1
            var diff2 = -1
            for (i in 0 until la) {
                if (a[i] != b[i]) {
                    if (diff1 == -1) diff1 = i
                    else if (diff2 == -1) diff2 = i
                    else return false
                }
            }
            if (diff1 == -1) return false
            if (diff2 == -1) return true // single substitution
            // adjacent transposition
            return diff2 == diff1 + 1 && a[diff1] == b[diff2] && a[diff2] == b[diff1]
        }
        val shorter = if (la < lb) a else b
        val longer = if (la < lb) b else a
        var i = 0
        var j = 0
        var skipped = false
        while (i < shorter.length && j < longer.length) {
            if (shorter[i] == longer[j]) {
                i++
                j++
            } else if (!skipped) {
                skipped = true
                j++
            } else {
                return false
            }
        }
        return true
    }
}
