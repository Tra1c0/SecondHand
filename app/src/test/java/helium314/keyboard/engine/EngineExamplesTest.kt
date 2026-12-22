// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.LatinIME
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Stage 113: what the owner reported (screenshots of 2026-12-21), typed key by key with the real engine on the German layout. */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineExamplesTest {
    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val engine = EngineRig(latinIME)
    @Before fun setUp() = engine.setUp("de")
    @After fun tearDown() = ShadowInputMethodService.reset()

    /** The text of the field after [typed] was typed behind [before]. */
    private fun typed(before: String, typed: String): String {
        engine.field(before)
        for (c in typed) engine.tap(c)
        return ShadowInputMethodService.text
    }

    @Test fun `correct words stay when the space is typed`() {
        for ((before, word) in listOf("Ich habe mich " to "angehangen", "Das ist ein " to "Testing", "Es geht um " to "Arbeitgeberrechte",
            "Das ist " to "weird", "Ich bin " to "grade", "Das hat " to "Birte", "Meine " to "Vorschlagsleiste", "Ich " to "reise"))
            assertEquals("$before$word ", typed(before, "$word "))
    }

    @Test fun `a noun after its article gets the capital`() {
        assertEquals("Der Agent ", typed("Der ", "agent "))
        assertEquals("Das ist das Design ", typed("Das ist das ", "design "))
        assertEquals("Das Design ", typed("Das ", "desing "))
        assertEquals("Auf der Reise ", typed("Auf der ", "reise "))
    }

    @Test fun `slips are corrected`() {
        assertEquals("Der Bildschirm ", typed("", "Ser Bildschirm "))
        assertEquals("Ich habe nicht ", typed("Ich habe ", "nciht "))
        assertEquals("Danke, das reicht ", typed("Danke, ", "dass reicht "))
    }

    @Test fun `a compound is not cut in the bar`() {
        for (word in listOf("Arbeitgeberrechte", "Mietvertragsklausel", "Controllerakku", "Kichererbsenmehl", "Klimaaktivistin")) {
            typed("Es geht um ", word)
            assertTrue(engine.bar.words.let { words -> (0 until words.size()).none { ' ' in words.getWord(it) } }, engine.state())
        }
    }

    // stage 121 (h F3): the switch "Schlaue Vorhersagen & Worttrennung" is on and promises exactly this
    @Test fun `two very common words without a space get it`() {
        // off: the word stays as it is (asked first: once "ich bin" was written, the typing history knows the two words)
        val switch = helium314.keyboard.agent.AgentPreferences.SMART_BIGRAM_PREDICTIONS
        engine.preference(switch, false)
        assertEquals("Ja, ichbin ", typed("Ja, ", "ichbin "))
        engine.preference(switch, true)
        assertEquals("Ja, ich bin ", typed("Ja, ", "ichbin "))
        assertEquals("Das ist gar nicht ", typed("Das ist ", "garnicht "))
        assertEquals("Ja, gute Nacht ", typed("Ja, ", "gutenacht "))
    }

    // English on the German layout, as the owner writes: "didnt" became "dient", "isnt" "ist"; on the English one "dont" "font"
    @Test fun `an English contraction gets its apostrophe`() {
        for (layout in listOf("de", "en-US")) {
            engine.setUp(layout)
            assertEquals("yeah they didn't ", typed("yeah they ", "didnt "))
            assertEquals("I think it isn't ", typed("I think it ", "isnt "))
            assertEquals("but they don't ", typed("but they ", "dont "))
        }
        engine.setUp("de")
        assertEquals("ich glaube das ist ", typed("ich glaube das ", "isnt "))
        assertEquals("ich bin im ", typed("ich bin ", "im "))
        assertEquals("didnt ", typed("", "didnt "))
    }

    // the main dictionary has some 4000 nouns only in lower case
    @Test fun `a short noun gets its capital after a word that needs one`() {
        for ((before, noun) in listOf("Das ist mein " to "auto", "Der " to "chat", "Ich habe einen " to "test"))
            assertEquals(before + noun.replaceFirstChar { it.uppercase() } + " ", typed(before, "$noun "))
        assertEquals("we have a chat ", typed("we have a ", "chat "))
    }

    @Test fun `the usual slips inside a word are corrected`() {
        engine.setUp("de")
        fun typed(word: String): String { engine.field(" "); "$word ".forEach(engine::tap); return ShadowInputMethodService.text.trim() }
        for ((slip, meant) in listOf("Kafee" to "Kaffee", "verdamt" to "verdammt", "unötige" to "unnötige", "Kofer" to "Koffer", "drinen" to "drinnen",
                "übrigenns" to "übrigens", "dannke" to "danke", "Gästee" to "Gäste",
                "uberwacht" to "überwacht", "uebliche" to "übliche", "draussen" to "draußen", "heisst" to "heißt", "strasse" to "Straße", "spass" to "Spaß", "mogren" to "morgen", "erwsicht" to "erwischt",
                "krrieg" to "Krieg", "blickk" to "Blick", "leckker" to "lecker"))
            assertEquals(meant, typed(slip))
        // stretched words, words of the slang list and correct words with such a neighbour (names the lexicon lacks: SpelledWordTest)
        for (word in listOf("neee", "jaaa", "Kaffee", "Käfer", "Heer", "Beet", "Rase", "Masse", "Weiss", "gross", "muss", "dass", "scheisse", "begrünt")) assertEquals(word, typed(word))
    }
}
