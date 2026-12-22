// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.rail

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class TextUnitsTest {
    /** What the steps to the left mark, one after another. */
    private fun steps(text: String, level: RailLevel): List<String> {
        val out = ArrayList<String>()
        var p = text.length
        while (p > 0) {
            val q = TextUnits.start(text.substring(0, p), level)
            check(q < p) { "no way on at $p in '$text'" }
            out += text.substring(q, p)
            p = q
        }
        return out
    }
    private fun words(text: String) = steps(text, RailLevel.WORD)
    private fun sentences(text: String) = steps(text, RailLevel.SENTENCE)

    @Test fun aWordGoesWithTheBlanksAndTheMarksBehindIt() {
        assertEquals(listOf("Welt! ", "Hallo, "), words("Hallo, Welt! "))
        assertEquals(listOf("Zeile", "erste\n"), words("erste\nZeile"))
        assertEquals(listOf("tag", "Guten "), words("Guten tag"))
        assertEquals(listOf("geht's?", "Wie "), words("Wie geht's?"))
        assertEquals(listOf("Straße 5 ".trim().takeLast(1), "Straße "), words("Straße 5"))
    }

    @Test fun aHyphenSplitsAWordAsInOtherEditors() = assertEquals(listOf("Leiste", "Vorschläge-"), words("Vorschläge-Leiste"))

    @Test fun anEmojiIsAUnitOfItsOwnAndNeverCut() {
        assertEquals(listOf("👻", "Und "), words("Und 👻"))
        assertEquals(listOf("❤️", "Ja "), words("Ja ❤️"))
        assertEquals(listOf("👨‍👩‍👧👍🏽 ", "Hi "), words("Hi 👨‍👩‍👧👍🏽 "))
        assertEquals(listOf("é", "a "), words("a é")) // e with a combining accent
        assertEquals(listOf("5€".takeLast(1), "5"), words("5€"))
    }

    @Test fun onlyMarksOrBlanksGoAtOnce() {
        assertEquals(listOf("   "), words("   "))
        assertEquals(listOf("..."), words("..."))
        assertEquals(0, TextUnits.start("", RailLevel.WORD))
    }

    @Test fun aSentenceGoesWithItsMarkAndTheBlankBehindIt() {
        assertEquals(listOf("Und noch einer? ", "Zweiter! ", "Erster Satz. "), sentences("Erster Satz. Zweiter! Und noch einer? "))
        assertEquals(listOf("offen und", "Fertig. "), sentences("Fertig. offen und"))
        assertEquals(listOf("zwei", "eins\n"), sentences("eins\nzwei"))
        assertEquals(listOf("Dann ging er.", "Er rief: „Komm!“ "), sentences("Er rief: „Komm!“ Dann ging er."))
        assertEquals(listOf("Na gut.", "Hm… "), sentences("Hm… Na gut."))
    }

    @Test fun abbreviationsInitialsDatesAndNumbersEndNoSentence() {
        assertEquals(1, sentences("Das ist z. B. am 19. Dezember so.").size)
        assertEquals(1, sentences("Wir treffen Dr. Meier um 3.30 Uhr.").size)
        assertEquals(1, sentences("Er wurde 2. und sie 1. im Rennen").size)
        assertEquals(listOf("Du bist 20.", "Ich bin 19. "), sentences("Ich bin 19. Du bist 20."))
    }

    @Test fun oneStepBackUndoesExactlyTheLastStep() {
        val text = "Erster Satz. Zweiter ist da! Und „drei“? Nr. 4 mit 👻 und mehr"
        for (level in listOf(RailLevel.WORD, RailLevel.SENTENCE)) {
            var p = text.length
            val starts = arrayListOf(p)
            while (p > 0) { p = TextUnits.start(text.substring(0, p), level); starts += p }
            for (i in starts.size - 1 downTo 1)
                assertEquals(starts[i - 1], starts[i] + TextUnits.back(text.substring(starts[i]), level), "$level from ${starts[i]}")
        }
        assertEquals(4, TextUnits.back("Welt", RailLevel.WORD))
        assertEquals(2, TextUnits.back("lt", RailLevel.WORD), "a part of a word: all of it")
        assertEquals(7, TextUnits.back("lo Welt", RailLevel.ALL))
        assertEquals(3, TextUnits.back("lo Welt", RailLevel.WORD))
    }

    @Test fun theBarsAreTheWordsAroundTheCursorInSteps() {
        assertContentEquals(intArrayOf(-10, -5, -4, 0), RailWords.spans("Hallo Welt", ""))
        assertContentEquals(intArrayOf(-3, 2, 3, 7), RailWords.spans("Hal", "lo Welt"))
        assertContentEquals(intArrayOf(-3, -1), RailWords.spans("Hi ", ""))
        assertContentEquals(intArrayOf(-1, 0, 1, 3), RailWords.spans("👨‍👩‍👧", " du")) // an emoji is one step
        assertContentEquals(intArrayOf(), RailWords.spans(" ", "\n"))
    }
}
