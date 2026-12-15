// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import java.util.Locale

/**
 * Reversible pure-logic typo recovery for common typing errors that the legacy AOSP decoder
 * or the 3..5-letter rule layers miss:
 * 1. Longer adjacent letter transpositions (6..12 letters, e.g. "vielleciht" -> "vielleicht").
 * 2. Missing doubled consonants/vowels (3..12 letters, e.g. "komt" -> "kommt", "kan" -> "kann", "imer" -> "immer").
 *
 * Only returns a correction when [typed] is unknown (frequency == 0) and a single high-frequency
 * main-dictionary word dominates unambiguously, preserving the typed word's capitalization pattern.
 */
object SmartTypoRecovery {
    const val MIN_DOUBLE_LENGTH = 3
    const val MIN_LONG_SWAP_LENGTH = 6
    const val MAX_LENGTH = 12
    /** Minimum main-dictionary frequency (0..255 scale) to consider a target common enough for automatic recovery. */
    const val MIN_TARGET_FREQUENCY = 110
    /** If two candidates exist, the winner must exceed the runner-up by at least this frequency margin. */
    const val MIN_DOMINANCE_MARGIN = 45

    fun recover(typed: String, locale: Locale, frequency: (String) -> Int): String? {
        if (typed.length < MIN_DOUBLE_LENGTH || typed.length > MAX_LENGTH) return null
        if (!typed.all { it.isLetter() }) return null
        // All-caps acronyms are never touched
        if (typed.length >= 2 && typed.all { it.isUpperCase() }) return null
        val lower = typed.lowercase(locale)
        if (frequency(lower) > 0) return null

        val candidates = LinkedHashSet<String>()
        // 1. Adjacent transpositions for longer words (6..12 chars; 3..5 is handled by SwappedLetters)
        if (lower.length >= MIN_LONG_SWAP_LENGTH) {
            for (i in 0 until lower.length - 1) {
                if (lower[i] == lower[i + 1]) continue
                val chars = lower.toCharArray()
                val tmp = chars[i]
                chars[i] = chars[i + 1]
                chars[i + 1] = tmp
                candidates.add(String(chars))
            }
        }
        // 2. Single omitted doubled letter (e.g. "komt" -> "kommt", "kan" -> "kann", "imer" -> "immer")
        for (i in 1 until lower.length) {
            val ch = lower[i]
            // Avoid tripling an already doubled letter
            if (lower[i - 1] == ch || (i + 1 < lower.length && lower[i + 1] == ch)) continue
            candidates.add(lower.substring(0, i) + ch + lower.substring(i))
        }

        var bestWord: String? = null
        var bestFreq = 0
        var secondFreq = 0
        for (cand in candidates) {
            val f = frequency(cand)
            if (f > bestFreq) {
                secondFreq = bestFreq
                bestFreq = f
                bestWord = cand
            } else if (f > secondFreq) {
                secondFreq = f
            }
        }
        val winner = bestWord ?: return null
        if (bestFreq < MIN_TARGET_FREQUENCY) return null
        if (secondFreq > 0 && bestFreq - secondFreq < MIN_DOMINANCE_MARGIN) return null
        return matchCase(typed, winner, locale)
    }

    private fun matchCase(typed: String, target: String, locale: Locale): String =
        if (typed[0].isUpperCase()) {
            target.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        } else target
}
