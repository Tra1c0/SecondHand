// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.sentence

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Stage 104 with the shipped lexicon and the shipped German main dictionary. [after] is what the field shows once the
 * check ran on [typed] (the text before the cursor after the last word ended); the owner's seven examples are cases of
 * general rules, the counter cases show where the rules must keep still.
 */
class SentenceRepairTest {
    private fun after(typed: String, context: SentenceContext = RealLexicon.Context(), lineBreak: Boolean = typed.endsWith("\n")): String {
        val edit = RetroCheck.check(typed, RealLexicon.lexicon, context, RetroCheck.Options(repair = true, punctuate = false,
            german = true, lineBreak = lineBreak)) ?: return typed
        assertEquals(typed.substring(edit.start), edit.old, "the edit describes the text as it stands")
        return typed.substring(0, edit.start) + edit.replacement
    }

    private fun stays(vararg typed: String) = typed.forEach { assertEquals(it, after(it), "must stay: $it") }

    // ------------------------------------------------------------ the owner's examples

    @Test fun `example 1 mir gehen es gut`() = assertEquals("Mir geht es gut ", after("Mir gehen es gut "))

    @Test fun `example 2 ich haben das nicht gewusst`() {
        assertEquals("Ich habe das ", after("Ich haben das "))
        assertEquals("Ich habe das nicht gewusst ", after("Ich haben das nicht gewusst "))
    }

    @Test fun `example 3 er habe mir ein Gefallen getan - the verb, the article stays open`() {
        // "Gefallen" is masculine (a favour) and neuter (pleasure) in the German Wiktionary: "ein Gefallen" is a grammatical
        // accusative of the neuter noun, so the article is not guessed (docs/NACHKORREKTUR-KONZEPT.md, section 3)
        assertEquals("Er hat mir ein Gefallen getan ", after("Er habe mir ein Gefallen getan "))
    }

    @Test fun `example 4 zu hause - the capital, seit stays open`() {
        // "Zeit gestern" is grammatical as far as the lexicon can tell; only word pair frequencies could decide it
        assertEquals("Ich bin Zeit gestern wieder zu Hause.", after("Ich bin Zeit gestern wieder zu hause."))
        assertEquals("Ich bin Zeit gestern wieder zu Hause und ", after("Ich bin Zeit gestern wieder zu hause und "))
    }

    @Test fun `example 5 ihr seit schon da`() = assertEquals("Ihr seid schon da ", after("Ihr seit schon da "))

    @Test fun `example 6 das machen kein Sinn - the verb once the phrase is over, keinen stays open`() {
        // "Das macht kein Mensch" has the same structure and is right: the article is a collocation, not grammar
        assertEquals("Das macht kein Sinn.", after("Das machen kein Sinn."))
        assertEquals("Das macht kein Sinn mehr ", after("Das machen kein Sinn mehr "))
        // right after "Sinn" an "und …" could still make the subject plural
        stays("Das machen kein Sinn ")
    }

    @Test fun `example 7 mit der Polen Zeit`() {
        assertEquals("Ich war mit der Polizei ", after("Ich war mit der Polen Zeit "))
        assertEquals("mit der Polizei ", after("mit der Polen Zeit "))
    }

    // ------------------------------------------------------------ the same rules on other sentences (no special cases)

    @Test fun `subject and verb in other sentences`() {
        assertEquals("Du hast recht ", after("Du habt recht "))
        assertEquals("Wir gehen jetzt ", after("Wir geht jetzt "))
        assertEquals("Heute habe ich keine Zeit ", after("Heute haben ich keine Zeit "))
        assertEquals("Er gibt mir das ", after("Er geben mir das "))
        assertEquals("Ich hatte keine Ahnung ", after("Ich hatten keine Ahnung "))
        assertEquals("Hast du Zeit ", after("Haben du Zeit "))
        assertEquals("Er vergibt mir nie ", after("Er vergeben mir nie "))
    }

    @Test fun `articles after a preposition`() {
        assertEquals("Ich komme mit dem Hund mit ", after("Ich komme mit der Hund mit "))
        assertEquals("Das ist für den Mann.", after("Das ist für dem Mann."))
        assertEquals("Ich war bei meinem Bruder und ", after("Ich war bei mein Bruder und "))
        // right after the noun a second capital word could make it a name or an adjective ("von der Zürcher Prognos AG")
        stays("Ich komme mit der Hund ", "Heimfrid Wolff von der Zürcher Prognos AG ")
    }

    @Test fun `a compound typed as two words`() = assertEquals("Die Haustür ist offen ", after("Die Haus Tür ist offen "))

    @Test fun `dass becomes das right before its verb`() {
        assertEquals("Danke, das reicht.", after("Danke, dass reicht."))
        assertEquals("Danke, das reicht mir ", after("Danke, dass reicht mir "))
        assertEquals("Ich glaube, das ist gut ", after("Ich glaube, dass ist gut "))
        assertEquals("Das stimmt so ", after("Dass stimmt so "))
        assertEquals("Ja, das geht schon ", after("Ja, dass geht schon "))
        assertEquals("Danke, das reicht ", after("Danke, dass reicht "))
        assertEquals("Schau, das gehört mir.", after("Schau, dass gehört mir."))
        assertEquals("Ja, das macht nichts.", after("Ja, dass macht nichts."))
        stays("Ja, dass gehört ", "Ich glaube, dass macht korrumpiert.", "Es ging so schnell, dass kaum Zeit blieb.", "Ich weiß, dass verkauft wird.", "Ich weiß, dass geraucht wurde.", "Ich hoffe, dass bald Schluss ist.",
            "Schön, dass acht Leute kommen.", "Ich weiß, dass weit mehr geht.", "Er sagt, dass gestern Nacht etwas war.", "Ich denke, dass laut Plan alles passt.",
            "Gut, dass mehr geht.", "Ich glaube, dass statt dir Tom kommt.", "Ich weiß, dass hier Platz ist.", "Es ist gut, dass erst morgen Schule ist.")
    }

    // stage 123, the words of the review: a past form that is an adjective too, and adverbs that only look like a verb form
    @Test fun `dass stays before an adjective or an adverb`() = stays(
        "Ich glaube, dass fast alle da sind.", "Ich glaube, dass fast ", "Ich weiß, dass doppelt so viele kommen.", "Ich weiß, dass doppelt ",
        "Ich glaube, dass bestimmte Leute ", "Ich denke, dass erhöhte Preise ", "Er sagt, dass gebrauchte Autos ", "Er sagt, dass wiederholt Fehler ",
        "Ich weiß, dass verkaufte Karten ", "Ich glaube, dass weiß besser aussieht.", "Es heißt, dass veraltete Geräte ", "Gut, dass renommierte Forscher ",
    )

    @Test fun `a mistyped article is found by its noun`() {
        assertEquals("Der Bildschirm ", after("Ser Bildschirm "))
        assertEquals("Wo ist der Bildschirm ", after("Wo ist ser Bildschirm "))
        assertEquals("Ich sehe das Haus ", after("Ich sehe dsa Haus "))
        stays("Das ist unsere wine Liste ", "Eine alte wine Liste ") // stage 123 (review): the noun has its article or its adjective
        stays("Was heißt ser ", "Was heißt ser auf Deutsch", "the Computer ", "her Name ", "my Handy ", "Ser Pedro ", "Ich mag Mia Wasser ")
    }

    // stage 126: left standing twice, "ser" was kept as a word of another language, and from then on never became "der" again
    @Test fun `a mistyped article is found although it was kept as a foreign word`() {
        assertEquals("Wo ist der Bildschirm ", after("Wo ist ser Bildschirm ", RealLexicon.Context(foreign = setOf("ser"))))
        assertEquals("Wo ist ser Bildschirm ", after("Wo ist ser Bildschirm ", RealLexicon.Context(protected = setOf("ser"))))
        assertEquals("Wo ist ser Bildschirm ", after("Wo ist ser Bildschirm ", RealLexicon.Context(foreign = setOf("ser"), rejected = setOf("ser" to "der"))))
    }

    // stage 126 (second review): "mit das Auto" is no German either, and a word the owner kept against a correction is taught
    @Test fun `a mistyped article fits the preposition and spares a word that was taught`() {
        assertEquals("Wir fahren mit dad Auto ", after("Wir fahren mit dad Auto ", RealLexicon.Context(foreign = setOf("dad"))))
        assertEquals("Wir fahren mit dad Auto ", after("Wir fahren mit dad Auto "))
        assertEquals("Er sitzt auf der Bank ", after("Er sitzt auf ser Bank "))
        assertEquals("Er sitzt vor der Bank ", after("Er sitzt vor ser Bank "))
        for (kept in listOf("Ich trinke Kaffee sin Zucker ", "Wo ist dad Handy ", "Heute kommt jefe Party ")) {
            val word = kept.split(" ").first { it in setOf("sin", "dad", "jefe") }
            assertEquals(kept, after(kept, RealLexicon.Context(protected = setOf(word))))
        }
    }

    @Test fun `das becomes dass before a clause`() {
        assertEquals("Ich glaube dass er kommt.", after("Ich glaube das er kommt."))
        assertEquals("Ich weiß, dass du recht hast.", after("Ich weiß, das du recht hast."))
    }

    // ------------------------------------------------------------ what must stay

    @Test fun `correct sentences stay`() = stays(
        "Sie haben das ", "Wir haben das nicht gewusst ", "Mir geht es gut ", "Ich habe das nicht gewusst ",
        "Das macht keinen Sinn mehr ", "Ihr seid schon da ", "Ich bin seit gestern wieder zu Hause.", "Er hat mir einen Gefallen getan ",
        "Das macht kein Mensch freiwillig ", "Das Buch, das er liest, ist gut.", "Ich komme mit den Polen ",
        "Es gibt viele Orte ", "Es kommen viele Leute ", "Kinder spielen gern ", "Das gefällt ihr bestimmt ",
        "Jetzt hat ihr Freund Schluss gemacht ", "Um ein Uhr komme ich ", "Wir treffen uns um ein Uhr ",
        "Ich war im letzten Jahr dort ", "Man nehme zwei Eier ",
    )

    @Test fun `a subject that may still come stays undecided`() = stays(
        "Dann machen es die anderen ", "Dann machen es ", "Das machen ", "Das machen wir ", "Die sehen richtig gut aus ",
        "Dann kommen mein Bruder und meine Schwester ", "Morgen kommen die Jungs weil ich Geburtstag habe ",
        "Gestern haben meine Eltern gesagt ich soll kommen ", "Gestern waren Max und ich im Kino ", "Heute gehen Lisa und ich ",
        "Ich haben ",
    )

    @Test fun `clauses without commas are not misread`() = stays(
        "Lass das ich mach das schon ", "Ich habe das ich weiß nicht mehr wo ", "Ich glaube das er kommt ",
    )

    @Test fun `ellipses, imperatives and wishes stay`() = stays(
        "Wir seit gestern hier ", "Ich auch ", "Gehe du voran ", "Kameraden singt!", "Er bis morgen weg ",
    )

    @Test fun `names, slang, other languages stay`() {
        stays("Max haben wir gestern gesehen ", "Digga was geht ab ", "wallah ich schwöre ", "I have no idea what das ist ",
            "Yo tengo que ir ahora ", "Reiser fuhr nach Hause ")
        // a protected word (own word, slang, personal dictionary) is never changed
        assertEquals("Ich haben das ", after("Ich haben das ", RealLexicon.Context(protected = setOf("haben"))))
    }

    @Test fun `a change the owner took back is not made again`() {
        assertEquals("Ich haben das ", after("Ich haben das ", RealLexicon.Context(rejected = setOf("haben" to "habe"))))
        assertEquals("Ihr seit schon da ", after("Ihr seit schon da ", RealLexicon.Context(rejected = setOf("seit" to "seid"))))
    }

    @Test fun `only the last sentence is judged`() {
        assertEquals("Ich haben das. Mir geht es gut ", after("Ich haben das. Mir gehen es gut "))
    }

    @Test fun `links, code and numbers are not judged`() = stays(
        "Ich haben das auf www.example.com ", "Ich haben das = gut ", "Ich haben das @max ",
    )
}
