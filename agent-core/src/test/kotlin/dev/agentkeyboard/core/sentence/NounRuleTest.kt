// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.sentence

import dev.agentkeyboard.core.sentence.NounRule.Evidence.LIKELY
import dev.agentkeyboard.core.sentence.NounRule.Evidence.NONE
import dev.agentkeyboard.core.sentence.NounRule.Evidence.SURE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Stage 130 with the shipped lexicons: the noun by its article while the word is typed and one word later, and compounds. */
class NounRuleTest {
    private val rule = NounRule(RealLexicon.lexicon, RealLexicon.Context())

    /** The evidence for the last word of [text] behind the words before it. */
    private fun evidence(text: String) = text.split(' ').let { rule.before(it.dropLast(1).reversed(), it.last()) }

    /** [text] after every word end of it, as the keyboard checks it. */
    private fun typed(text: String): String {
        var field = ""
        for (word in text.split(' ').filter { it.isNotEmpty() }) {
            field += "$word "
            val edit = RetroCheck.check(field, RealLexicon.lexicon, RealLexicon.Context(), RetroCheck.Options(repair = true, punctuate = false, german = true, lineBreak = false))
            if (edit != null) field = field.substring(0, edit.start) + edit.replacement
        }
        return field.trimEnd()
    }

    private fun stays(vararg texts: String) = texts.forEach { assertEquals(it, typed(it)) }

    @Test fun `behind an adjective, a preposition with its article or a possessive only the noun is left`() {
        for (text in listOf("die ganze leiste", "eine frage", "in meiner suche", "beim schreiben", "zum essen", "auf dem weg", "das nächste mal", "jedes mal",
            "mein leben", "die vorschlägeleiste", "eine neue tastenreihe")) assertEquals(SURE, evidence(text), text)
    }

    @Test fun `behind a word that may be a pronoun the next word decides`() {
        for (text in listOf("die leiste", "die liebe", "das essen", "mit der rede", "die decke", "die wette")) assertEquals(LIKELY, evidence(text), text)
    }

    @Test fun `without an article, or with one that does not fit, nothing is a noun`() {
        for (text in listOf("ich leiste", "wir essen", "leiste", "das leiste", "der ist", "die neue", "der alte", "am besten", "am besten gehen", "am liebsten esse", "die zeitweise", "das heute", "die drei",
            "der weg", "das mal", "im allgemeinen")) assertEquals(NONE, evidence(text), text)
    }

    @Test fun `the word after it makes the capital`() {
        assertEquals("die Leiste ist breit", typed("die leiste ist breit"))
        assertEquals("in der Leiste steht was", typed("in der leiste steht was"))
        assertEquals("die Suche ist leer", typed("die suche ist leer"))
        assertEquals("das Essen war gut", typed("das essen war gut"))
        assertEquals("das Warten nervt", typed("das warten nervt"))
        assertEquals("die Wette gilt", typed("die wette gilt"))
        assertEquals("die Liebe ist schön", typed("die liebe ist schön"))
        assertEquals("wer die Macht hat", typed("wer die macht hat"))
        assertEquals("die Leiste leiste ich mir", typed("die leiste leiste ich mir"))
        assertEquals("mein Fahrradschloss klemmt", typed("mein fahrradschloss klemmt"))
        assertEquals("die Kraft fehlt mir", typed("die kraft fehlt mir"))
        assertEquals("der Weg ist gesperrt", typed("der weg ist gesperrt"))
    }

    @Test fun `an infinitive is a noun before the verb of the clause`() {
        assertEquals("das ständige Warten nervt mich", typed("das ständige warten nervt mich"))
        assertEquals("mit dem Rauchen habe ich aufgehört", typed("mit dem rauchen habe ich aufgehört"))
        assertEquals("nach dem Duschen bin ich müde", typed("nach dem duschen bin ich müde"))
        assertEquals("sein Verhalten war komisch", typed("sein verhalten war komisch"))
        // a modal verb takes the infinitive; in a clause of its own the verb stands last
        stays("mit dem reden will ich nicht", "wenn die lachen ist alles gut", "falls der weg ist", "den duschen wir ab")
    }

    @Test fun `the verb stays`() {
        stays("ich leiste viel", "die leiste ich mir", "das essen wir heute", "mit der rede ich nicht mehr", "die suche ich schon lange", "der stelle ich mich",
            "die folgen mir", "die warten auf mich", "das hoffen wir", "das glaube ich", "der macht das schon", "die macht das gut", "die pflanzen wir morgen",
            "ich will das essen und dann gehen", "wir reden über das essen")
    }

    /** Findings of the review: words that are common in lower case, and a second clause without its comma. */
    @Test fun `a pronoun behind which another word stands is no article`() {
        for (text in listOf("wenn der mir", "weil der halt", "weil die sowieso", "das extra", "das grad", "das bar", "das weh", "mir das übel", "das top", "ein rosa", "die hundert", "am besten mal",
            "am besten weg", "das ganze mal")) assertEquals(NONE, evidence(text), text)
        assertEquals(LIKELY, evidence("meine kosten"))
        stays("weil der halt nie da ist", "ich mach das grad noch fertig", "ich glaube die fragen heute nach", "ich hoffe die kosten nicht viel", "Leute die fragen sind mir lieber",
            "alle die warten sind genervt", "ich weiß nicht was die kosten .", "wenn die fragen dann sage ich nein", "am besten mal nachfragen", "kannst du das ganze mal erklären")
        assertEquals("in der Bar war es laut", typed("in der bar war es laut"))
        assertEquals("zum ersten Mal hier", typed("zum ersten mal hier"))
        assertEquals("jedes Mal wenn", typed("jedes mal wenn"))
    }

    @Test fun `an adjective and a particle stay`() {
        stays("die liebe Frau", "die neue ist da", "die alte ist da", "die erste war gut", "der ist weg", "ich rede mit dem mal", "kannst du das mal machen", "das bitte nicht",
            "am besten gehen wir", "das ist mir egal", "die beiden sind da")
    }

    @Test fun `a capital the keyboard set is taken back when the subject follows`() {
        assertEquals("die frage ich mal", typed("die Frage ich mal"))
        assertEquals("das spiel ich nicht", typed("das Spiel ich nicht"))
        assertEquals("den schlag dir aus dem", typed("den Schlag dir aus dem"))
        assertEquals("den brauch ich nicht", typed("den brauch ich nicht"))
        stays("jeden Tag ich so", "die Reise ich freu mich", "die Frage ist gut", "das ist die Frage die ich habe", "auf die Frage weiß ich nichts")
    }

    @Test fun `two nouns written as one word are a compound`() {
        for ((word, joined, hyphenated) in listOf(Triple("vorschlägeleiste", "Vorschlägeleiste", "Vorschläge-Leiste"), Triple("tastenreihe", "Tastenreihe", "Tasten-Reihe"),
            Triple("gitarrensaite", "Gitarrensaite", "Gitarren-Saite"))) {
            val compound = rule.compound(word)
            assertEquals(joined to hyphenated, compound?.let { it.joined to it.hyphenated }, word)
        }
        for (word in listOf("gewährleiste", "himmelblaue", "körperhaft", "genießen", "nichtmal", "leiste", "irgendwas")) assertNull(rule.compound(word), word)
    }

    @Test fun `the owner's own words and undone corrections stay`() {
        val own = NounRule(RealLexicon.lexicon, RealLexicon.Context(protected = setOf("leiste")))
        assertEquals(NONE, own.before(listOf("ganze", "die"), "leiste"))
        val undone = RetroCheck.check("die leiste ist ", RealLexicon.lexicon, RealLexicon.Context(rejected = setOf("leiste" to "leiste")),
            RetroCheck.Options(repair = true, punctuate = false, german = true, lineBreak = false))
        assertNull(undone)
    }
}
