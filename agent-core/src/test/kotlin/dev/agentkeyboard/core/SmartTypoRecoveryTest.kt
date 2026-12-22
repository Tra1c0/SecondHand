// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class SmartTypoRecoveryTest {
    private val dict = mapOf(
        "vielleicht" to 190,
        "eigentlich" to 185,
        "kommt" to 180,
        "kann" to 210,
        "immer" to 200,
        "betten" to 150,
        "bitten" to 155,
    )

    private fun freq(word: String): Int = dict[word] ?: 0

    @Test fun recoversLongerAdjacentTransposition() {
        assertEquals("vielleicht", SmartTypoRecovery.recover("vielleciht", Locale.GERMAN, ::freq))
        assertEquals("Vielleicht", SmartTypoRecovery.recover("Vielleciht", Locale.GERMAN, ::freq))
        assertEquals("eigentlich", SmartTypoRecovery.recover("eigentlcih", Locale.GERMAN, ::freq))
    }

    @Test fun recoversOmittedDoubledLetter() {
        assertEquals("kommt", SmartTypoRecovery.recover("komt", Locale.GERMAN, ::freq))
        assertEquals("kann", SmartTypoRecovery.recover("kan", Locale.GERMAN, ::freq))
        assertEquals("immer", SmartTypoRecovery.recover("imer", Locale.GERMAN, ::freq))
        assertEquals("Kommt", SmartTypoRecovery.recover("Komt", Locale.GERMAN, ::freq))
    }

    @Test fun skipsKnownWordsAndAcronyms() {
        assertNull(SmartTypoRecovery.recover("kommt", Locale.GERMAN, ::freq))
        assertNull(SmartTypoRecovery.recover("KOMT", Locale.GERMAN, ::freq))
        assertNull(SmartTypoRecovery.recover("VIELLECIHT", Locale.GERMAN, ::freq))
    }

    @Test fun skipsAmbiguousCandidates() {
        val ambiguous = mapOf("bette" to 160, "beete" to 150)
        assertNull(SmartTypoRecovery.recover("bete", Locale.GERMAN) { ambiguous[it] ?: 0 })
    }
}
