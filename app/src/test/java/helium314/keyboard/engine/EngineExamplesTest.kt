// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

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
}
