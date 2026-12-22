// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import helium314.keyboard.latin.utils.prefs
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.UserDictionary
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.agent.AgentStorageContexts
import helium314.keyboard.agent.ForeignWords
import helium314.keyboard.agent.FieldCorrectionMemory
import helium314.keyboard.agent.RejectedCorrections
import helium314.keyboard.agent.TypoMemory
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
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

    // stage 130 (owner: "Leiste wurde hier gerade nicht groß geschrieben. Ich verstehe aber den Konflikt bei 'ich leiste viel'")
    @Test fun `the article and the sentence decide between the noun and the verb`() {
        for (sentence in listOf("Die ganze Leiste ", "Auf meiner Leiste ", "Beim Schreiben ", "Das nächste Mal ", "Die Leiste ist breit ", "In der Leiste steht was ", "Das Essen war gut "))
            assertEquals(sentence, typed("", sentence[0] + sentence.drop(1).lowercase()))
        for (sentence in listOf("Ich leiste viel ", "Das essen wir heute ", "Mit der rede ich nicht ", "Die liebe Frau ", "Kannst du das mal machen "))
            assertEquals(sentence, typed("", sentence))
    }

    /** Findings of the review: words that are common in lower case, and a capital that is taken back by the sentence once. */
    @Test fun `a pronoun is no article`() {
        for (sentence in listOf("Weil der halt nie da ist ", "Das extra Stück ", "Ich mach das grad noch fertig ", "Den brauch ich nicht mehr ", "Den plan ich morgen ", "Ich glaube die fragen heute nach "))
            assertEquals(sentence, typed("", sentence))
    }

    @Test fun `a capital the owner took back stays away in this field`() {
        assertEquals("Die ganze Leiste ", typed("", "Die ganze leiste "))
        engine.tapCode(KeyCode.DELETE)
        assertEquals("Die ganze leiste", ShadowInputMethodService.text.trimEnd(), engine.state())
        val space = if (ShadowInputMethodService.text.endsWith(" ")) "" else " "
        (space + "ist breit und die ganze leiste ist ").forEach(engine::tap)
        assertEquals("Die ganze leiste ist breit und die ganze leiste ist ", ShadowInputMethodService.text, engine.state())
        // the next field starts anew
        assertEquals("Die ganze Leiste ", typed("", "Die ganze leiste "))
    }

    @Test fun `a word picked as it was typed keeps its case`() {
        typed("", "Die ganze leiste")
        val words = engine.bar.words
        latinIME.pickSuggestionManually((0 until words.size()).map { words.getInfo(it) }.first { it.mWord == "leiste" })
        engine.rig.settle()
        "ist breit ".forEach(engine::tap)
        assertEquals("Die ganze leiste ist breit ", ShadowInputMethodService.text, engine.state())
    }

    @Test fun `a compound no lexicon has is offered as one word and with a hyphen`() {
        typed("Das ist ", "vorschlägeleiste")
        assertEquals(listOf("vorschlägeleiste", "Vorschlägeleiste", "Vorschläge-Leiste"), engine.bar.shown(), engine.state())
        assertEquals("Die Vorschlägeleiste ", typed("Die ", "vorschlägeleiste "))
        assertEquals("Eine neue Tastenreihe ", typed("Eine neue ", "tastenreihe "))
        // a word of the lexicon one letter away comes first
        typed("Das ist die ", "tagente")
        assertEquals("Tangente", engine.bar.shown()!![1], engine.state())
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

    // stage 123, the words of the review: right words that the rules of stages 113 and 122 replaced
    @Test fun `correct words of the review stay`() {
        for ((before, words) in listOf("Ich " to "kenn spinn konnt durft wüsst unterscheid behalt", "Das ist " to "kontaktlos halblinks dunkelorange berührungslos Lenni Marnie Rogan",
                "Mit " to "euern Lucke Kiener", "Das ist eine " to "zuckerarme hitzefeste firmenweite freilaufende", "Er will " to "übersteuern einpendeln", "Der " to "Videospieler"))
            for (word in words.split(' ')) assertEquals("$before$word ", typed(before, "$word "))
        engine.setUp("en-US")
        for (word in listOf("cancelled", "travelled", "metre", "fibre", "memorise", "categorise", "yeet", "ddos")) assertEquals("they $word ", typed("they ", "$word "))
        assertEquals("ich bin im ", typed("ich bin ", "im "))
        assertEquals("and now I'm ", typed("and now ", "im "))
    }

    @Test fun `dass stays before an adverb or an adjective`() {
        for (rest in listOf("fast alle ", "doppelt so viele ", "bestimmte Leute ", "gebrauchte Autos ")) assertEquals("Ich glaube, dass $rest", typed("Ich glaube, dass ", rest))
    }

    // stage 123: these rules asked neither for the words of another language the owner kept nor for the contacts
    @Test fun `a word the owner kept stays`() {
        assertEquals("Die Straße ", typed("Die ", "strasse "))
        assertEquals("Das ist nicht mal ", typed("Das ist ", "nichtmal "))
        val words = listOf("strasse", "nichtmal").joinToString(",") { """{"lang":"de","word":"$it","from":"en","seen":1}""" }
        AgentStorageContexts.keyboard(latinIME).getSharedPreferences(ForeignWords.FILE, android.content.Context.MODE_PRIVATE).edit()
            .putString("data", """{"candidates":[],"remembered":[$words]}""").commit()
        ForeignWords.resetForTest()
        try {
            assertEquals("Die strasse ", typed("Die ", "strasse "))
            assertEquals("Das ist nichtmal ", typed("Das ist ", "nichtmal "))
        } finally {
            ForeignWords.clear(latinIME)
        }
    }

    // stage 126 (second review): the check of the finished sentence never asked the personal dictionary
    @Test fun `a word of the personal dictionary is no mistyped article`() {
        assertEquals("Wo ist das Handy ", typed("Wo ist ", "dad Handy "))
        engine.preference(Settings.PREF_ADD_TO_PERSONAL_DICTIONARY, false)
        RejectedCorrections.clear(latinIME)
        Robolectric.buildContentProvider(PersonalDictionary::class.java).create(UserDictionary.AUTHORITY)
        latinIME.contentResolver.notifyChange(UserDictionary.Words.CONTENT_URI, null)
        val until = System.currentTimeMillis() + 20_000
        while (engine.answer("dad").none { it.mWord == "dad" && it.mSourceDict.mDictType == Dictionary.TYPE_USER } && System.currentTimeMillis() < until) engine.rig.settle()
        assertTrue(engine.answer("dad").any { it.mWord == "dad" && it.mSourceDict.mDictType == Dictionary.TYPE_USER }, "the personal dictionary is read")
        assertEquals("Wo ist dad Handy ", typed("Wo ist ", "dad Handy "))
        // a personal dictionary that fills itself keeps slips as well: no proof
        engine.preference(Settings.PREF_ADD_TO_PERSONAL_DICTIONARY, true)
        assertEquals("Wo ist das Handy ", typed("Wo ist ", "dad Handy "))
    }

    /** Android's personal dictionary with one word. */
    class PersonalDictionary : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, projection: Array<String>?, selection: String?, arguments: Array<String>?, order: String?): Cursor =
            MatrixCursor(projection).apply { addRow(projection!!.map { when (it) { UserDictionary.Words.WORD -> "dad"; UserDictionary.Words.FREQUENCY -> 250; else -> null } }) }
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, selection: String?, arguments: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, arguments: Array<String>?) = 0
    }

    // stage 124: what "Meine Tippfehler lernen" learned went past the spelling lexicon, and a changed ending of a word only the lexicon
    // knows was learned as a slip
    @Test fun `a changed ending of a right word is not learned as a slip`() {
        TypoMemory.clear(latinIME)
        FieldCorrectionMemory.clear(latinIME)
        for (place in listOf("Mit ", "Wir reden heute mit ")) {
            engine.field(place)
            "herausforderndem ".forEach(engine::tap)
            repeat(2) { engine.tapCode(KeyCode.DELETE) }
            "n Leuten ".forEach(engine::tap)
            assertEquals("${place}herausfordernden Leuten ", ShadowInputMethodService.text)
        }
        assertEquals(emptyList(), FieldCorrectionMemory.all(latinIME).map { it.typed to it.meant })
    }

    @Test fun `a learned pair does not replace a right word`() {
        TypoMemory.clear(latinIME)
        FieldCorrectionMemory.clear(latinIME)
        val settings = Settings.getValues()
        repeat(3) {
            TypoMemory.confirm(latinIME, "herausforderndem", "herausfordernden", null, settings)
            for ((slip, meant) in listOf("hsus" to "Haus", "ser" to "der", "fur" to "für", "Beispeil" to "Beispiel"))
                TypoMemory.confirm(latinIME, slip, meant, null, settings)
        }
        assertEquals("Mit herausforderndem ", typed("Mit ", "herausforderndem "))
        assertEquals("Das ist mein Haus ", typed("Das ist mein ", "hsus "))
        assertEquals("Das ist der ", typed("Das ist ", "ser "))
        assertEquals("Das ist für ", typed("Das ist ", "fur "))
        assertEquals("Das ist ein Beispiel ", typed("Das ist ein ", "Beispeil "))
        TypoMemory.clear(latinIME)
    }

    // stage 125 (review): the capital of a noun or of the start of a sentence made a learned slip a name of the other languages, and "Hes" was
    // compared with "he's" instead of "He's"
    @Test fun `a learned slip is corrected with a capital too`() {
        TypoMemory.clear(latinIME)
        FieldCorrectionMemory.clear(latinIME)
        repeat(3) { TypoMemory.confirm(latinIME, "Hsus", "Haus", null, Settings.getValues()) }
        assertEquals("Das ist mein Haus ", typed("Das ist mein ", "Hsus "))
        engine.setUp("en-US")
        repeat(3) { TypoMemory.confirm(latinIME, "hes", "he's", null, Settings.getValues()) }
        assertEquals("I think he's ", typed("I think ", "hes "))
        assertEquals("He's ", typed("", "Hes "))
        TypoMemory.clear(latinIME)
    }
}
