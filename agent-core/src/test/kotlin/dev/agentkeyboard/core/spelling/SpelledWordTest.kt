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
        assertEquals("bleib", word("belib").unswapped)
        assertNull(word("tilte").unswapped)
        for (typed in listOf("Arbeitgeberrechte", "design", "agent", "xyzabc", "weird")) assertEquals(null, word(typed).unswapped)
    }

    @Test fun `the usual slips make a common word`() {
        for ((slip, meant) in listOf("verdamt" to "verdammt", "Kafee" to "Kaffee", "kafee" to "Kaffee", "unötige" to "unnötige", "übrigenns" to "übrigens",
                "Gästee" to "Gäste", "verrraten" to "verraten", "dannke" to "danke", "uberwacht" to "überwacht", "ueberprueft" to "überprüft",
                "uberwaltigt" to "überwältigt", "Hollaender" to "Holländer", "draussen" to "draußen", "heisst" to "heißt", "weiss" to "weiß", "strasse" to "Straße"))
            assertEquals(meant, word(slip).mended, slip)
        // correct words, words of the other languages, names the lexicon lacks, too short ones, commands
        for (typed in listOf("Heer", "Käfer", "Masse", "Frauen", "neue", "schon", "wood", "Petersson", "Marcell", "Weiss", "Strauss", "gross", "muss", "Masse", "wil", "horenn2")) assertNull(word(typed).mended, typed)
        assertTrue(word("lagee").isAsClose("lager"))
        assertTrue(word("dassein").isAsClose("dass ein"))
        assertFalse(word("Kafee").isAsClose("Käfer"))
    }

    @Test fun `a short noun gets its capital where only a noun can stand`() {
        for ((typed, before) in listOf("auto" to "das ist mein", "chat" to "der", "bus" to "mit dem", "test" to "ich habe einen", "ball" to "den"))
            assertEquals(typed.replaceFirstChar { it.uppercase() }, word(typed, before).capitalized, typed)
        // elsewhere, and after a word that is English too, it is only offered
        for ((typed, before) in listOf("auto" to "", "chat" to "in", "test" to "das ist")) {
            assertNull(word(typed, before).capitalized, typed)
            assertEquals(typed.replaceFirstChar { it.uppercase() }, word(typed, before).capitalizedOffer, typed)
        }
        for ((typed, before) in listOf("chat" to "yeah we have a", "war" to "das", "bar" to "ich habe", "auto" to "I need an")) assertNull(word(typed, before).capitalized, typed)
        assertNull(word("chat", "yeah we have a").capitalizedOffer)
    }

    // stage 123, the words of the review: right words that the rules of stages 113 and 122 changed
    @Test fun `an adjective or a verb is no noun without its capital`() {
        for (typed in listOf("schichtweise", "kontaktlose", "deutschlandweite", "antriebslos", "berührungslos", "bedarfsweise", "proteinreiche", "fünfzehnmal", "halblinks",
                "dunkelorange", "übersteuern", "einpendeln", "freilaufende", "festangestellte")) for (before in listOf("", "eine"))
            assertNull(word(typed, before).capitalized, "$before $typed")
        for (typed in listOf("zuckerarme", "hitzefeste", "firmenweite", "chassidischen", "denkmalpflegerischen", "humoralen")) assertNull(word(typed, "das ist eine").capitalized, typed)
        assertEquals("Verkehrszentrale", word("verkehrszentrale").capitalized)
        assertEquals("Pflegebereich", word("pflegebereich").capitalized)
    }

    @Test fun `short forms and names are no slips`() {
        for (typed in listOf("kenn", "spinn", "konnt", "durft", "wüsst", "wurd", "beschreib", "unterscheid", "behalt", "omma", "datt", "jepp", "sooooo", "xxxl", "machts", "siehts", "kommts")) {
            val word = word(typed, "ich")
            assertNull(word.mended, typed)
            assertNull(word.unswapped, typed)
        }
        for (typed in listOf("Marnie", "Leena", "Rogan", "Kiener", "Lucke")) {
            val word = word(typed, "ich und")
            assertNull(word.mended, typed)
            assertNull(word.unswapped, typed)
        }
        assertEquals("machst", word("machts", "du").unswapped)
        assertEquals("Lücke", word("lucke", "eine").mended)
    }

    @Test fun `nobody leaves the e of wundre out`() {
        for (typed in listOf("wundr", "samml", "handl")) assertFalse(word(typed, "ich").isDeliberate, typed)
        for (typed in listOf("fahr", "wüsst", "konnt")) assertTrue(word(typed, "ich").isDeliberate || word(typed, "ich").isCorrect, typed)
    }

    @Test fun `a noun and an adjective are one word`() {
        assertNull(word("Inselkeltisch").joined("Insel keltisch"))
    }

    @Test fun `a name is not cut`() {
        for ((name, cut) in listOf("Nurda" to "Nur da", "Brachman" to "Brach man", "Davorin" to "Davor in")) {
            assertNull(word(name, "ich und").joined(cut), name)
            assertTrue(word(name, "ich und").protectsFrom(cut), name)
        }
        assertEquals("Nur da", word("Nurda").joined("Nur da")) // the first word of a sentence has its capital anyway
    }

    @Test fun `another ending of a compound is no slip`() {
        for ((typed, other) in listOf("Videospieler" to "Videospiele", "Spannungsfelds" to "Spannungsfeld", "Fördermittels" to "Fördermittel"))
            assertTrue(word(typed, "der").protectsFrom(other), typed)
        assertFalse(word("Neispiel").protectsFrom("Beispiel"))
    }

    @Test fun `a German word on the English layout is no contraction`() {
        fun contraction(before: String) = SpelledWord("im", spelling("en"), listOf(spelling("de"), spelling("es")), before.split(' ').reversed()).contraction
        assertNull(contraction("ich bin"))
        assertEquals("I'm", contraction("and now"))
    }

    @Test fun `British spelling is right on the English layout`() {
        for (typed in listOf("cancelled", "travelled", "metre", "fibre", "memorise", "categorise", "colonise", "yeet", "ddos"))
            assertTrue(SpelledWord(typed, spelling("en"), listOf(spelling("de"), spelling("es")), emptyList()).isCorrect, typed)
    }

    @Test fun `an English contraction without its apostrophe`() {
        val english = { typed: String, before: String -> SpelledWord(typed, spelling("en"), listOf(spelling("de"), spelling("es")),
            before.split(' ').filter { it.isNotEmpty() }.reversed()) }
        // in an English sentence or on the English layout it is corrected when English has no such word, else offered
        for ((typed, meant) in listOf("dont" to "don't", "didnt" to "didn't", "isnt" to "isn't", "youre" to "you're", "Thats" to "That's")) {
            for (word in listOf(word(typed, "yeah but they"), english(typed, ""))) {
                assertEquals(meant, word.contraction, typed)
                assertTrue(word.isContractionSure, typed)
                assertTrue(word.protectsFrom("dient"), typed)
            }
        }
        for ((typed, meant) in listOf("cant" to "can't", "ive" to "I've", "wont" to "won't", "lets" to "let's", "im" to "I'm")) {
            assertEquals(meant, word(typed, "yeah but they").contraction, typed)
            assertFalse(word(typed, "yeah but they").isContractionSure, typed)
        }
        for (before in listOf("but I", "why", "you and the")) assertEquals("wouldn't", word("wouldnt", before).contraction, before)
        // as the first word it may be either language: not replaced, but offered
        assertEquals("didn't", word("didnt").contraction)
        assertFalse(word("didnt").isContractionSure)
        assertTrue(word("didnt").protectsFrom("dient"))
        // in a German sentence it is a slip of a German word, and "im" is one
        assertNull(word("isnt", "kommst du her").contraction)
        for (typed in listOf("isnt", "didnt", "dont")) {
            assertNull(word(typed, "ich glaube das").contraction)
            assertFalse(word(typed, "ich glaube das").protectsFrom("ist"))
        }
        assertNull(word("im").contraction)
        assertNull(word("were", "yeah but they").contraction)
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

    @Test fun `a slip the owner corrected by hand outweighs a name but not a word`() {
        for ((typed, meant) in listOf("herausforderndem" to "herausfordernden", "Arbeitgeberrechten" to "Arbeitgeberrechte", "weird" to "wird", "Haut" to "Haus",
            // stage 125 (review): words that are right by the formation of verbs and adjectives only
            "nachgebautem" to "nachgebauten", "mitgegründetem" to "mitgegründeten", "ausgekoppeltem" to "ausgekoppelten", "firmenweiten" to "firmenweite"))
            assertTrue(word(typed).protectsFromLearned(meant), typed)
        for ((typed, meant) in listOf("ser" to "der", "fur" to "für", "Beispeil" to "Beispiel", "Neispiel" to "Beispiel", "hsus" to "Haus",
            // stage 125 (review): only names of another enabled language, with the capital of a noun or of the start of a sentence
            "Hsus" to "Haus", "Kaun" to "Kaum", "Nuer" to "Neuer", "Uach" to "Auch", "Inem" to "Einem"))
            assertFalse(word(typed).protectsFromLearned(meant), typed)
        for (typed in listOf("Hsus", "hsus")) assertFalse(SpelledWord(typed, spelling("en"), emptyList(), emptyList()).protectsFromLearned("Haus"), typed)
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
