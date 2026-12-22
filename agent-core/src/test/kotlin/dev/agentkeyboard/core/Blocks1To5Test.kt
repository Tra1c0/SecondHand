// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import dev.agentkeyboard.core.suggest.SmartFieldDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Blocks1To5Test {
    // --- Block 1: ApostropheShortForms ---
    @Test fun normalizesAccentApostrophes() {
        assertEquals("gibt's", ApostropheShortForms.normalizeAccentApostrophe("gibt´s"))
        assertEquals("hat's", ApostropheShortForms.normalizeAccentApostrophe("hat´s"))
        assertEquals("sein's", ApostropheShortForms.normalizeAccentApostrophe("sein´s"))
        assertEquals("wie's", ApostropheShortForms.normalizeAccentApostrophe("wie`s"))
        assertEquals("don't", ApostropheShortForms.normalizeAccentApostrophe("don´t"))
        assertNull(ApostropheShortForms.normalizeAccentApostrophe("gibt's"))
    }

    @Test fun expandsGermanAndEnglishContractions() {
        assertEquals("wie's", ApostropheShortForms.germanExtra("wies"))
        assertEquals("Wo's", ApostropheShortForms.germanExtra("Wos"))
        assertEquals("mach'n", ApostropheShortForms.germanExtra("machn"))
        assertEquals("don't", ApostropheShortForms.englishContraction("dont", allowAmbiguousWithGerman = false))
        assertEquals("Can't", ApostropheShortForms.englishContraction("Cant", allowAmbiguousWithGerman = false))
        assertNull(ApostropheShortForms.englishContraction("im", allowAmbiguousWithGerman = false))
        assertEquals("I'm", ApostropheShortForms.englishContraction("im", allowAmbiguousWithGerman = true))
    }

    // --- Block 2: SlangMatcher & InformalWords ---
    @Test fun recognizesProductiveDenglishAndLearnedSlangTypos() {
        assertTrue(SlangMatcher.isProductiveDenglish("geghostet"))
        assertTrue(SlangMatcher.isProductiveDenglish("gecrasht"))
        assertTrue(SlangMatcher.isProductiveDenglish("geupdated"))
        assertTrue(SlangMatcher.isProductiveDenglish("geliked"))
        assertTrue(InformalWords.protects(emptySet(), "geghostet", listOf("de")))
        assertFalse(SlangMatcher.isProductiveDenglish("gehen"))

        val learned = listOf("cringe", "digga", "lowkey")
        assertEquals("cringe", SlangMatcher.nearestLearnedSlang("cring", learned))
        assertEquals("digga", SlangMatcher.nearestLearnedSlang("diggaa", learned))
        assertEquals("Lowkey", SlangMatcher.nearestLearnedSlang("Lowky", learned))
        assertEquals(listOf("lowkey"), SlangMatcher.completions("lowk", learned))
    }

    // --- Block 3: EmojiPhraseRanker ---
    @Test fun ranksPhraseAndFrequentEmojisFirst() {
        val phrase = EmojiPhraseRanker.phraseEmojis("alles", "gute")
        assertTrue(phrase.contains("🎂"))
        assertTrue(phrase.contains("🎉"))

        val ranked = EmojiPhraseRanker.rank(
            phraseMatches = listOf("🎂", "🎉"),
            keywordMatches = listOf("😀", "😂", "🤣"),
            usageCounts = mapOf("🎉" to 5, "🤣" to 8),
            limit = 4,
        )
        assertEquals(listOf("🎉", "🎂", "🤣", "😀"), ranked)
    }

    // --- Block 4: SmartFieldDetector ---
    @Test fun detectsPasswordEmailAndDomainCompletions() {
        assertTrue(SmartFieldDetector.looksLikePasswordField("Passwort eingeben", null, null))
        assertTrue(SmartFieldDetector.looksLikePasswordField(null, null, "user_password"))
        assertTrue(SmartFieldDetector.looksLikePasswordField("CVV", null, null))
        assertFalse(SmartFieldDetector.looksLikePasswordField("E-Mail Adresse", null, null))
        assertTrue(SmartFieldDetector.looksLikeEmailField("E-Mail Adresse", null, null))

        val allDomains = SmartFieldDetector.emailDomainCompletions("max@", limit = 4)
        assertEquals(4, allDomains.size)
        assertEquals("@gmail.com" to "gmail.com", allDomains.first())

        val filtered = SmartFieldDetector.emailDomainCompletions("max@gm", limit = 4)
        assertEquals(listOf("@gmail.com" to "ail.com", "@gmx.de" to "x.de"), filtered)

        // Never triggers on @commands (nothing before '@')
        assertTrue(SmartFieldDetector.emailDomainCompletions("@math", limit = 4).isEmpty())
    }

    // stage 121: "Pin" is also a post of Pinterest or a needle on a map; such a field lost suggestions and text actions
    @Test fun aPinThatIsNoSecretNumberIsNoPasswordField() {
        for (hint in listOf("Tell everyone what your Pin is about", "Describe your Pin", "Beschreibe deinen Pin", "Pin title", "Name this pin",
            "Add a comment to this Pin", "Pin auf der Karte benennen", "Setze einen Pin auf die Karte", "Search pins or a pin on the map"))
            assertFalse(hint, SmartFieldDetector.looksLikePasswordField(hint, null, null))
        assertFalse(SmartFieldDetector.looksLikePasswordField(null, null, "pin_title_edit_text"))
        for (hint in listOf("PIN", "Pin", "PIN eingeben", "Enter your pin", "Bitte gib die PIN deiner Karte ein", "Pin (4 Ziffern)", "Pin wiederholen",
            "Pin deiner Karte", "Please enter your 4 digit pin", "Bitte gib hier deine neue Pin ein", "Your card pin", "Pin der Karte bestätigen")) // stage 123: the review
            assertTrue(hint, SmartFieldDetector.looksLikePasswordField(hint, null, null))
        assertTrue(SmartFieldDetector.looksLikePasswordField(null, null, "pin_code_input"))
        assertTrue(SmartFieldDetector.looksLikePasswordField(null, null, "etPin"))
    }

    // --- Block 5: BuiltInBigrams ---
    @Test fun providesBuiltInBigramsAndMergedSplits() {
        assertTrue(BuiltInBigrams.nextWords("guten", "de", 3).contains("Morgen"))
        assertTrue(BuiltInBigrams.nextWords("thank", "en", 3).contains("you"))
        assertEquals("ich bin", BuiltInBigrams.splitMerged("ichbin", "de"))
        assertEquals("Nicht mal", BuiltInBigrams.splitMerged("Nichtmal", "de"))
        assertEquals("auf jeden Fall", BuiltInBigrams.splitMerged("aufjedenfall", "de"))
        assertEquals("thank you", BuiltInBigrams.splitMerged("thankyou", "en"))
    }
}
