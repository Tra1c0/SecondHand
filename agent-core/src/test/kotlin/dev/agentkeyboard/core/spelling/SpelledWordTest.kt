// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.spelling

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stage 113: the owner's examples and the classes they stand for, on the German layout with English and Spanish enabled. */
class SpelledWordTest {
    private fun word(typed: String, before: String = "") = SpelledWord(typed, spelling("de"), listOf(spelling("en"), spelling("es")),
        before.split(' ').filter { it.isNotEmpty() }.reversed())

    private fun assertStays(typed: String, candidate: String, before: String = "") =
        assertTrue(word(typed, before).protectsFrom(candidate), "$before $typed -> $candidate")

    private fun assertMayBecome(typed: String, candidate: String, before: String = "") =
        assertFalse(word(typed, before).protectsFrom(candidate), "$before $typed -> $candidate")

    @Test fun `correct words are not replaced`() {
        assertStays("angehangen", "angegangen", "habe ich")
        assertStays("Testing", "Festung")
        assertStays("Arbeitgeberrechte", "Arbeitgeber rechte")
        assertStays("Birte", "Bitte")
        assertStays("weird", "wird", "das ist")
        assertStays("trade", "grade", "das ist")
        assertStays("like", "Like", "das ist")
        assertStays("fun", "fünf", "das ist")
        assertStays("regular", "regulär", "das ist")
        assertStays("sending", "Sendung", "das ist")
        assertStays("grade", "Grade", "ich bin")
        assertStays("zuhause", "Zuhause", "ich bin")
        assertStays("angst", "Angst")
        assertStays("reise", "Reise", "ich")
        assertStays("reise", "Reise", "heute")
        assertStays("agent", "Agent", "this is the")
        assertStays("agent", "Agentur", "der")
    }

    @Test fun `mistakes are corrected`() {
        assertMayBecome("ser", "der")
        assertMayBecome("Neispiel", "Beispiel")
        assertMayBecome("starkeren", "stärkeren")
        assertMayBecome("reise", "Reise", "die")
        assertMayBecome("reise", "Reise", "eine schöne")
        assertMayBecome("tub", "tun", "und")
        assertMayBecome("netflix", "Netflix")
        assertMayBecome("region", "Region", "das ist")
        assertMayBecome("ind", "und", "du")
        assertMayBecome("alk", "all")
        assertMayBecome("Betina", "Bettina")
        assertMayBecome("fur", "für", "das ist")
        assertMayBecome("fur", "für", "the cat")
        assertMayBecome("wine", "eine", "das ist")
        assertStays("wine", "eine", "this is the")
    }

    @Test fun `a noun gets its capital`() {
        assertEquals("Agent", word("agent", "der").capitalized)
        assertEquals("Bildschirm", word("bildschirm").capitalized)
        assertEquals("Arbeitgeberrechte", word("arbeitgeberrechte", "die").capitalized)
        assertNull(word("arbeitgeberrechte").capitalized)
        assertNull(word("agent", "this is the").capitalized)
        assertNull(word("reise", "die").capitalized)
        assertNull(word("nichtmal", "und").capitalizedOffer)
        assertEquals("Leben", word("leben", "das").capitalizedOffer)
        assertNull(word("leben", "wir").capitalizedOffer)
    }

    @Test fun `compounds are not cut`() {
        for (cut in listOf("Arbeitgeber rechte", "Arbeitgeber Rechte", "Arbeitgeber reichte")) assertNull(word("Arbeitgeberrechte").joined(cut), cut)
        assertEquals("Arbeitgeberrechte", word("Arbeitgeberrecgte").joined("Arbeitgeber rechte"))
        assertNull(word("Quarkakku").joined("Quark Akku"))
        assertNull(word("übersieht").joined("über sieht"))
        assertNull(word("Anemotropometer").joined("Anekdote Ölkäfer"))
        assertNull(word("Zwölfprophetenbuch").joined("Zwölf Propheten Buch"))
        assertEquals("ich bin", word("ichbin").joined("ich bin"))
        assertEquals("ich bin", word("ichnbin").joined("ich bin"))
        assertEquals("und das", word("unddas").joined("und das"))
        for (typed in listOf("nichtmal" to "nicht mal", "schonbeine" to "schon eine", "istmal" to "ist mal", "warbein" to "war ein")) {
            assertEquals(typed.second, word(typed.first).joined(typed.second))
            assertMayBecome(typed.first, typed.second)
        }
        assertNull(word("sending", "das ist").capitalizedOffer)
    }

    @Test fun `a noun of the dictionary gets its capital`() {
        assertEquals("Design", word("desing").cased("design"))
        assertEquals("Abend", word("abnd").cased("abend"))
        for (suggestion in listOf("grade", "zuhause", "like", "leben", "nett", "das")) assertEquals(suggestion, word("xyz").cased(suggestion))
        assertEquals("abend", word("Abend").cased("abend"))
    }

    @Test fun `one swap makes a common word`() {
        assertEquals("Design", word("desing").unswapped)
        assertEquals("schreiben", word("shcreiben").unswapped)
        for (typed in listOf("Arbeitgeberrechte", "design", "agent", "xyzabc", "weird")) assertEquals(null, word(typed).unswapped)
    }

    @Test fun `a swap is likelier than a missing space between rare words`() {
        val frequency = mapOf("de" to 166, "sing" to 80, "design" to 86, "so" to 172, "ein" to 194, "sein" to 172)
        assertTrue(word("desing").prefers("design", "de sing") { frequency.getValue(it) })
        assertFalse(word("soein").prefers("sein", "so ein") { frequency.getValue(it) })
    }

    @Test fun `names and accents of the other layouts`() {
        fun on(language: String, typed: String) = SpelledWord(typed, spelling(language), listOf("de", "en", "es").filter { it != language }.map { spelling(it) }, emptyList())
        assertTrue(on("en", "Siglinde").protectsFrom("Sieglinde"))
        assertTrue(on("en", "Susann").protectsFrom("Susan"))
        assertTrue(on("en", "Timo").protectsFrom("Time"))
        assertFalse(on("es", "revision").protectsFrom("revisión"))
        assertFalse(on("en", "teh").protectsFrom("the"))
    }

    @Test fun `one edit`() {
        for ((a, b) in listOf("Neispiel" to "Beispiel", "nciht" to "nicht", "komt" to "kommt", "habben" to "haben")) assertTrue(SpelledWord.isOneEditAway(a, b), a)
        for ((a, b) in listOf("Haus" to "haus", "nciht" to "nichts", "abc" to "xyc")) assertFalse(SpelledWord.isOneEditAway(a, b), a)
    }

    companion object {
        private val loaded = HashMap<String, Spelling>()
        fun spelling(language: String): Spelling = loaded.getOrPut(language) {
            val name = "app/src/main/assets/agent/spelling_$language.bin"
            val file = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, name) }.first { it.isFile }
            Spelling(SpellingLexicon(file.readBytes()), language)
        }
    }
}
