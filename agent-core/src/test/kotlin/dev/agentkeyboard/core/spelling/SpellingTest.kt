// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.spelling

import dev.agentkeyboard.core.spelling.SpellingVerdict.CORRECT
import dev.agentkeyboard.core.spelling.SpellingVerdict.FORMED
import dev.agentkeyboard.core.spelling.SpellingVerdict.FORMED_NEEDS_CAPITAL
import dev.agentkeyboard.core.spelling.SpellingVerdict.NEEDS_CAPITAL
import dev.agentkeyboard.core.spelling.SpellingVerdict.OTHER_CASE
import dev.agentkeyboard.core.spelling.SpellingVerdict.UNKNOWN
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Stage 113, with the shipped files `spelling_<language>.bin`. */
class SpellingTest {
    private val de by lazy { SpelledWordTest.spelling("de") }
    private val en by lazy { SpelledWordTest.spelling("en") }
    private val es by lazy { SpelledWordTest.spelling("es") }

    private fun Spelling.assertAll(verdict: SpellingVerdict, words: String) = words.split(' ').forEach {
        assertEquals(verdict, check(it), it)
    }

    @Test fun `words and their inflections`() {
        de.assertAll(CORRECT, "gehen gingst schöneres Agent Agenten Häusern der Gute Leipzig Birte weiß übersieht Akkulaufzeit Spieleabend")
        en.assertAll(CORRECT, "testing trade weird costs London don't")
        es.assertAll(CORRECT, "también dámelo hablábamos niños Madrid")
    }

    @Test fun `nouns typed in lower case need a capital`() {
        de.assertAll(NEEDS_CAPITAL, "agent design bildschirm leipzig")
        assertEquals(FORMED_NEEDS_CAPITAL, de.check("arbeitgeberrechte"))
        assertEquals(CORRECT, de.check("reise"), "also a verb: ich reise")
    }

    @Test fun `compounds no list has`() = de.assertAll(FORMED,
        "Arbeitgeberrechte Vorschlagsleiste Kampfsporttraining Mietvertragsklausel Handyakku Controllerakku E-Mail-Adresse Philharmonikerin")

    @Test fun `separable verbs and colloquial verbs`() {
        de.assertAll(CORRECT, "angehangen reingehauen dranzuhängen weggenossen")
        de.assertAll(CORRECT, "gestreamt gezockt geskippt gequatscht posten farmen rocken")
    }

    @Test fun `chat words, abbreviations and first names`() {
        de.assertAll(CORRECT, "btw usw bzw ey nix hä Siglinde Uwe Klara Maik")
        de.assertAll(UNKNOWN, "udn dei ncih nru wri hundertausende Adrese")
    }

    @Test fun `misspellings are unknown`() {
        de.assertAll(UNKNOWN, "ser desing Arbeitgeberrecgte Vorschlasleiste nciht gehne weiss garnicht vorallem ICh Bildschrim aufallen Umstande Mutze")
        en.assertAll(UNKNOWN, "teh recieve wierd faiked")
        es.assertAll(UNKNOWN, "tambien resolucion quiás")
    }

    @Test fun `capitals and other cases`() {
        de.assertAll(CORRECT, "GmbH DAS HEUTE")
        de.assertAll(OTHER_CASE, "netflix")
        en.assertAll(OTHER_CASE, "spotify")
        en.assertAll(CORRECT, "behaviour behavior metre meter") // stage 123: British spelling is listed too
        de.assertAll(UNKNOWN, "x 123 a1b")
    }

    @Test fun `common words`() {
        assertTrue(de.isCommon("Bildschirm") && en.isCommon("trade") && !de.isCommon("Bildschirmes"))
    }

    @Test fun `another file is refused`() { assertFailsWith<IllegalArgumentException> { SpellingLexicon(ByteArray(64)) } }
}
