// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Stage 135: the German and Spanish layouts have no region, and the recognizer refused "de" with "language not available". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SpeechLanguageTest {
    private fun locales(vararg tags: String) = tags.map(Locale::forLanguageTag)
    private fun tag(keyboard: String, vararg phone: String) = SpeechLanguage.tag(Locale.forLanguageTag(keyboard), locales(*phone))
    private fun best(wanted: String, offered: List<String>, vararg phone: String) = SpeechLanguage.best(wanted, offered, locales(*phone))

    @Test fun aKeyboardLanguageGetsARegion() {
        assertEquals("de-DE", tag("de", "de-DE")) // the owner's German layout on a German phone
        assertEquals("de-AT", tag("de", "en-US", "de-AT")) // the region of the phone's own German, wherever it stands in the list
        assertEquals("es-ES", tag("es", "de-DE")) // no Spanish among the phone's languages: the usual region
        assertEquals("en-US", tag("en", "de-DE"))
        assertEquals("fr-FR", tag("fr", "de-DE", "fr")) // a phone language without a region says nothing
        assertEquals("pt-BR", tag("pt"))
    }

    @Test fun aLayoutWithARegionStaysAsItIs() {
        assertEquals("en-US", tag("en-US", "en-GB", "de-DE"))
        assertEquals("de-CH", tag("de-CH", "de-DE"))
    }

    @Test fun extensionsAndVariantsOfALayoutAreNoLanguage() {
        assertEquals("de-DE", tag("de-u-co-phonebk", "de-DE"))
        assertEquals("sr-Latn-RS", tag("sr-Latn", "de-DE")) // a script is one
    }

    @Test fun theUsualRegionIsTheOneRecognizersHave() {
        for ((tag, usual) in mapOf("de-AT" to "de-DE", "de-DE" to "de-DE", "es-419" to "es-ES", "en-GB" to "en-US", "sr-Latn-ME" to "sr-Latn-RS",
                "zh-TW" to "zh-TW", "zh-Hant-HK" to "zh-Hant-TW", "zh-SG" to "zh-CN"))
            assertEquals(usual, SpeechLanguage.usual(tag))
    }

    @Test fun anInstalledVariantOfTheLanguageIsUsed() {
        assertEquals("de-DE", best("de-DE", listOf("en-US", "de-AT", "de-DE")))
        assertEquals("de-DE", best("de-DE", listOf("en-US", "de_DE")).let { it?.replace('_', '-') }) // some services list underscores
        assertEquals("de-AT", best("de-DE", listOf("en-US", "de-AT")))
        assertEquals("es-US", best("es-ES", listOf("en-US", "es-US")))
        assertEquals("de", best("de-DE", listOf("en-US", "de")))
        // several variants: the phone's region first, then the usual one
        assertEquals("en-GB", best("en-AU", listOf("en-IN", "en-US", "en-GB"), "de-DE", "en-GB"))
        assertEquals("en-US", best("en-AU", listOf("en-IN", "en-US", "en-GB"), "de-DE"))
    }

    @Test fun anotherLanguageOrScriptIsNeverTaken() {
        assertNull(best("de-DE", listOf("en-US", "nl-NL")))
        assertNull(best("de-DE", emptyList()))
        assertNull(best("zh-CN", listOf("zh-TW")))
        assertNull(best("de-DE", listOf("", "und", "???")))
    }
}
