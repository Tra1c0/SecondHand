// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import helium314.keyboard.latin.NgramContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AutocorrectAndStripFixesTest {

    @Test fun ngramContextHashCodeDiffersForDistinctNonEmptyContexts() {
        val ctxA = NgramContext(NgramContext.WordInfo("ich"))
        val ctxB = NgramContext(NgramContext.WordInfo("wir"))
        val ctxA2 = NgramContext(NgramContext.WordInfo("ich"))
        assertNotEquals(0, ctxA.hashCode())
        assertEquals(ctxA.hashCode(), ctxA2.hashCode())
        assertNotEquals(ctxA.hashCode(), ctxB.hashCode())
    }

    @Test fun oovGermanPrefixTypoAllowedWhenEnhancedRankingEnabled() {
        // Legacy default behavior stays unchanged
        assertTrue(CorrectionGuards.blocks("berstehen", "verstehen", Locale.GERMAN))
        // With allowOovPrefixFix=true and typedIsKnownWord=false, OOV prefix typo is allowed
        assertFalse(CorrectionGuards.blocks("berstehen", "verstehen", Locale.GERMAN, typedIsKnownWord = false, allowOovPrefixFix = true))
        // Known words with a prefix shift remain protected even when allowOovPrefixFix=true
        assertTrue(CorrectionGuards.blocks("bestehen", "verstehen", Locale.GERMAN, typedIsKnownWord = true, allowOovPrefixFix = true))
        // Acronyms remain protected
        assertTrue(CorrectionGuards.blocks("ETF", "etwas", Locale.GERMAN, typedIsKnownWord = false, allowOovPrefixFix = true))
    }

    @Test fun correctionUndoChipLifecycle() {
        CorrectionUndoChip.clear()
        assertFalse(CorrectionUndoChip.hasOffer())
        CorrectionUndoChip.offer("teh", "the", CorrectionUndoChip.Kind.AUTOCORRECT, 1L)
        assertTrue(CorrectionUndoChip.hasOffer())
        CorrectionUndoChip.clear()
        assertFalse(CorrectionUndoChip.hasOffer())
    }

    @Test fun ruleCorrectionsOnUndoneCancelsImmediateKeptIncrement() {
        RuleCorrections.resetForTest()
        RuleCorrections.offered("gibts", "gibt's")
        RuleCorrections.onCommitted("gibts", "gibt's")
        assertEquals(1, RuleCorrections.kept.get())
        RuleCorrections.onUndone("gibts", "gibt's")
        assertEquals(0, RuleCorrections.kept.get())
    }
}
