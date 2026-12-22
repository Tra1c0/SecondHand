// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.rail

import dev.agentkeyboard.core.charart.TextColumns
import dev.agentkeyboard.core.sentence.GermanWords

/** Stage 133: where the word or the sentence before a place begins, for the steps of the delete rail. Pure; keeps nothing. */
object TextUnits {
    /** The start of the unit of [level] that ends at the end of [text], with the blanks behind it. 0 when [text] ends before the unit. */
    fun start(text: CharSequence, level: RailLevel): Int = when (level) {
        RailLevel.WORD -> Words(text).start(text.length)
        RailLevel.SENTENCE -> sentence(text, text.length)
        RailLevel.ALL -> 0
        else -> text.length
    }

    /**
     * The way back: [marked] is what lies between the start of the marking and its end. The start of the next unit in it, so that a
     * step to the right undoes exactly the last step to the left; its length when only one unit (or a part of one) is marked.
     */
    fun back(marked: CharSequence, level: RailLevel): Int {
        if (level != RailLevel.WORD && level != RailLevel.SENTENCE) return marked.length
        val words = if (level == RailLevel.WORD) Words(marked) else null
        var p = marked.length
        while (true) {
            val q = words?.start(p) ?: sentence(marked, p)
            if (q <= 0 || q >= p) return p
            p = q
        }
    }

    private fun isBlank(cp: Int) = Character.isWhitespace(cp) || cp == 0xA0 || cp == 0x202F

    /** Words by whole characters as they are seen (grapheme clusters), so that no emoji and no accent is cut in two. */
    private class Words(text: CharSequence) {
        private val clusters = TextColumns.graphemes(text.toString())
        private val starts = IntArray(clusters.size + 1).also { for (i in clusters.indices) it[i + 1] = it[i] + clusters[i].length }
        private val kinds = IntArray(clusters.size) { kind(clusters[it].codePointAt(0)) }

        private fun kind(cp: Int): Int = when {
            isBlank(cp) -> BLANK
            Character.isLetterOrDigit(cp) || cp == '_'.code || Character.getType(cp) == Character.NON_SPACING_MARK.toInt() -> LETTER
            isPunctuation(cp) -> MARK
            else -> SIGN
        }

        /** Punctuation goes with the word before it ("Hallo,"); an emoji or another sign is a unit of its own. */
        private fun isPunctuation(cp: Int) = cp < 0x80 || when (Character.getType(cp).toByte()) {
            Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
            Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION -> true
            else -> false
        }

        fun start(end: Int): Int {
            var i = java.util.Arrays.binarySearch(starts, end).let { if (it >= 0) it else -it - 2 }
            while (i > 0 && (kinds[i - 1] == BLANK || kinds[i - 1] == MARK)) i--
            if (i == 0) return 0
            val kind = kinds[i - 1]
            while (i > 0) {
                // an apostrophe between letters belongs to the word
                val inside = kind == LETTER && i > 1 && kinds[i - 2] == LETTER && (clusters[i - 1] == "'" || clusters[i - 1] == "’")
                if (kinds[i - 1] != kind && !inside) break
                i--
            }
            return starts[i]
        }

        private companion object { const val BLANK = 0; const val LETTER = 1; const val MARK = 2; const val SIGN = 3 }
    }

    private fun isMark(c: Char) = c == '.' || c == '!' || c == '?' || c == '…'
    private const val CLOSING = "\"'”“’‘»«)]"

    private fun sentence(text: CharSequence, end: Int): Int {
        var p = end
        while (p > 0 && (isBlank(text[p - 1].code) || isMark(text[p - 1]) || text[p - 1] in CLOSING)) p-- // the end of the sentence itself
        while (p > 0 && !endsBefore(text, p)) p--
        while (p < end && isBlank(text[p].code)) p++ // the blank belongs to the sentence before
        return if (p >= end) 0 else p
    }

    /** Whether a sentence ends right before [p]: a line break, or a mark (with its closing quote) and a blank behind it. */
    private fun endsBefore(text: CharSequence, p: Int): Boolean {
        if (text[p - 1] == '\n') return true
        if (p < text.length && !isBlank(text[p].code)) return false
        var m = p - 1
        while (m > 0 && text[m] in CLOSING) m--
        if (!isMark(text[m])) return false
        return text[m] != '.' || !isPointInside(text, m)
    }

    /** The point at [i] ends no sentence: an abbreviation, an initial ("z. B.") or an ordinal number before a small letter or a month. */
    private fun isPointInside(text: CharSequence, i: Int): Boolean {
        if (i == 0 || text[i - 1] == '.') return false
        var from = i
        while (from > 0 && Character.isLetterOrDigit(text[from - 1])) from--
        if (from == i) return false
        val before = text.subSequence(from, i).toString()
        if (before.all { it.isDigit() }) {
            var next = i + 1
            while (next < text.length && isBlank(text[next].code)) next++
            var to = next
            while (to < text.length && text[to].isLetter()) to++
            if (next == to) return false
            return text[next].isLowerCase() || before.length <= 2 && text.subSequence(next, to).toString().lowercase() in MONTHS
        }
        return before.length == 1 && before[0].isLetter() || before.lowercase() in GermanWords.abbreviations
    }

    private val MONTHS = setOf("januar", "jänner", "februar", "märz", "april", "mai", "juni", "juli", "august", "september", "oktober",
        "november", "dezember", "jan", "feb", "apr", "jun", "jul", "aug", "sep", "sept", "okt", "nov", "dez", "jahrhundert", "jahrhunderts")
}

/** Stage 133: the words around the cursor as lengths only, for the bars on the rail. */
object RailWords {
    /**
     * Start and end of every word in [before] + [after], counted in characters as the cursor steps (grapheme clusters) from the
     * cursor: "Hallo Welt|" gives -10,-5,-4,0. No text is kept.
     */
    fun spans(before: CharSequence, after: CharSequence): IntArray {
        val back = TextColumns.graphemes(before.toString())
        val all = back + TextColumns.graphemes(after.toString())
        val out = ArrayList<Int>()
        var from = -1
        for (i in 0..all.size) {
            val blank = i == all.size || isBlankCluster(all[i])
            if (!blank && from < 0) from = i
            if (blank && from >= 0) { out += from - back.size; out += i - back.size; from = -1 }
        }
        return out.toIntArray()
    }

    private fun isBlankCluster(c: String) = c.codePointAt(0).let { Character.isWhitespace(it) || it == 0xA0 || it == 0x202F }
}
