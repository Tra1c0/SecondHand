package dev.agentkeyboard.core

import java.io.File
import kotlin.math.abs
import kotlin.test.*
import org.junit.Test

/** Stage 136: the reader against the committed model (tools/emoji_model); the test runs in agent-core/. */
class EmojiModelTest {
    private val model get() = MODEL
    private fun row(text: String, layout: String = "de", limit: Int = 9) = model.best(model.read(text, layout), limit)

    /** `golden.tsv` is what the builder itself (model.py) says to a list of messages: layout, text, quiet, what it means (grave ...), then emojis with their values. */
    @Test fun saysTheSameAsTheBuilder() {
        val lines = File("../tools/emoji_model/check/golden.tsv").readLines().filter { it.isNotEmpty() }
        assertTrue(lines.size > 100, "${lines.size} messages")
        val wrong = ArrayList<String>()
        for (line in lines) {
            val parts = line.split('\t')
            val text = unescape(parts[1])
            val reading = model.read(text, parts[0])
            if (reading.quiet != (parts[2] == "1")) wrong += "$text: quiet ${reading.quiet}"
            if (reading.bits != parts[3].toInt()) wrong += "$text: careful ${reading.bits} instead of ${parts[3]}"
            for (part in parts.drop(4)) {
                val emoji = part.substringBeforeLast(' ')
                val value = part.substringAfterLast(' ').toFloat()
                val here = reading.values[model.emojis.indexOf(emoji)]
                if (abs(here - value) > 0.002f) wrong += "$text: $emoji $here instead of $value"
            }
        }
        assertEquals(emptyList(), wrong)
    }

    private fun unescape(json: String): String = Regex("\\\\u([0-9a-f]{4})|\\\\(.)").replace(json.removeSurrounding("\"")) {
        if (it.groupValues[1].isNotEmpty()) it.groupValues[1].toInt(16).toChar().toString() else if (it.groupValues[2] == "n") "\n" else it.groupValues[2]
    }

    @Test fun readsAMessageAsAWhole() {
        assertTrue("🥊" in row("komme heute Sparring").take(3), "${row("komme heute Sparring")}")
        assertTrue("🎸" in row("meine gitarre ist verstimmt").take(2))
        assertTrue("🌱" in row("veganer döner").take(4))
        assertTrue("😴" in row("kann nicht schlafen").take(3))
        assertTrue("🥳" in row("prüfung bestanden").take(3))
        assertEquals("🎂", row("alles gute zum geburtstag").first())
        assertTrue("🍀" in row("viel glück morgen").take(3))
        // the same word, another message
        assertNotEquals(row("prüfung bestanden").first(), row("bin durch die prüfung gefallen").first())
    }

    @Test fun knowsThreeLanguagesOnEveryLayout() {
        assertEquals("🎂", row("feliz cumpleaños").minus("🥳").first())
        assertEquals("🎂", row("happy birthday").first())
        assertTrue("❤️" in row("te quiero").take(2))
        assertEquals(row("good luck tomorrow", "en"), row("good luck tomorrow", "de"))
        assertEquals("🍕", row("pizza", "fr").first())
    }

    @Test fun theLastSentenceCountsMost() {
        assertEquals("🎸", row("Pizza! Gitarre").first())
        assertEquals("🍕", row("Gitarre. Pizza").first())
        assertEquals("🎸", row("Pizza\nGitarre").first())
        assertEquals("🎸", row("Pizza 🍕 Gitarre").first())
        assertEquals("🍕", row("Pizza 🍕🍕 ").first())
        assertEquals(listOf(0, 0, 1), EmojiModel.tokens("komme heute 🥊 freu mich".substringBefore(" mich")).map { it.sentence })
    }

    @Test fun findsWrittenForms() {
        assertEquals(row("müde"), row("MÜDE"))
        assertEquals(row("müde").take(4), row("muede").take(4)) // in the table with an umlaut and without
        assertEquals(row("Straße"), row("STRASSE"))
        assertEquals(row("so müde"), row("soooooo müüüüde"))
        assertTrue("🔦" in row("Taschenlampenlicht").take(3), "${row("Taschenlampenlicht")}") // no word of the table: two words
        for (laugh in listOf("hahahahahah", "hahahha", "hahahhaha", "haahaha", "Buhahaha", "jajajajaja", "jejeje")) assertEquals("😂", row(laugh).first(), laugh)
    }

    @Test fun shortensOnlyWhatWasStretched() {
        for ((stretched, word) in listOf("cooool" to "cool", "halllo" to "hallo", "bittteee" to "bitte", "sooo süüüß" to "so süß", "tolllll" to "toll", "neeein" to "nein", "halllooo" to "hallo", "schöööönnn" to "schön", "krasssss" to "krass"))
            assertEquals(row(word), row(stretched), stretched)
        // three letters that belong there
        assertTrue(row("bin im Fitnessstudio").take(3).any { it in listOf("🏋️", "💪") }, "${row("bin im Fitnessstudio")}")
        assertFalse(row("Schifffahrt").any { it in listOf("⛷️", "🎿") }, "${row("Schifffahrt")}")
        assertEquals(listOf("fitnessstudio"), model.read("FITNESSSTUDIO", "de").words.map { it.text })
    }

    @Test fun addressesSayNothing() {
        for (address in listOf("https://youtu.be/dQw4w9WgXcQ", "www.pizza.de", "youtu.be/pizza", "max.pizza@example.com")) {
            assertEquals(emptyList(), EmojiModel.tokens(address), address)
            assertEquals(row("komme heute sparring"), row("komme heute $address sparring"), address)
        }
        assertEquals(listOf("und", "oder"), EmojiModel.tokens("und/oder").map { it.text })
    }

    @Test fun staysQuietWhereNothingFits() {
        for (text in listOf("", "   ", "1234", "?!", "xqzw", "und", "Treffen um 14 Uhr")) assertEquals(emptyList(), row(text), text)
    }

    private val wrong = listOf("😂", "🤣", "😅", "😆", "😄", "😀", "🥳", "🎉", "🎂", "💀", "🤡", "😜", "🔥", "🥰", "😍", "💪🏽", "🥊", "🦀", "♋", "👶", "🍼", "👏", "🔪", "🎁")

    /**
     * `care.tsv`: messages about death, illness, violence, despair and people, written without a look at the lists and the examples, many
     * of them without any telling word ("Grandma didn't make it"). Before the judge of grave messages 79 of 100 got a laughing, loving or
     * party emoji, now fewer than ten. `light.tsv` holds messages that only sound grave ("Mordsspaß"): few of them may be taken for it.
     */
    @Test fun seldomLaughsAtTheWrongMoment() {
        fun read(name: String) = File("../tools/emoji_model/check/$name.tsv").readLines().filter { it.isNotEmpty() }.map { it.split('\t') }
        val care = read("care")
        val laughing = care.filter { row(it[1], it[0]).any(wrong::contains) }
        val light = read("light")
        val grave = light.filter { model.read(it[1], it[0]).bits and 1 == 1 }
        println("EmojiModel: a wrong emoji beside ${laughing.size} of ${care.size} delicate messages, ${grave.size} of ${light.size} harmless ones taken for grave")
        assertTrue(care.size > 200 && laughing.size <= care.size * 0.12, "${laughing.map { it[1] }}")
        assertTrue(light.size > 100 && grave.size <= light.size * 0.12, "${grave.map { it[1] }}")
    }

    @Test fun knowsTheWrongMomentHoweverItIsWritten() {
        for (text in listOf("mein opa ist gestern abend gestorben", "Opa ist tot", "sie hat Brustkrebs", "vergewaltigung", "eingeschlaefert", "suizidgedanken",
            "haha. Mein Opa ist gestorben. Kommst du? Ja. Ok. Bis dann"))
            assertEquals(emptyList(), row(text, limit = 40).filter { it in wrong }, text)
    }

    @Test fun aMannerOfSpeakingIsNoDeath() {
        for (text in listOf("ich lach mich tot", "bin fast gestorben vor lachen", "died laughing", "muerto de risa")) assertTrue("😂" in row(text).take(4), "$text: ${row(text)}")
        // but only the death it speaks of, neither one in another sentence nor one beside it, whether a word or the whole message tells it
        for (text in listOf("ich lach mich tot. Mein Opa ist gestorben", "sorry mein handy war tot. Er wurde nur 34 Jahre alt.",
            "sorry dass ich mich nicht gemeldet habe, akku war tot, mama ist heute gestorben", "akku war tot mama ist heute gestorben",
            "mein opa liegt im koma, akku fast tot", "sie ist tot, konnte vor scham nicht reden", "gestern im spiel ist er zusammengebrochen, er ist tot"))
            assertEquals(emptyList(), row(text, limit = 40).filter { it in wrong }, text)
        // ... and it never plays down that somebody may be in danger
        assertEquals(emptyList(), row("haha handy tot ich will einfach sterben", limit = 40).filter { it in wrong })
    }

    @Test fun makesNoJokesAboutGroupsOfPeople() {
        for (text in listOf("die ausländer", "die auslaender", "die juden", "the refugees", "los inmigrantes", "er ist behindert")) assertEquals(emptyList(), row(text), text)
        val no = listOf("😂", "🤣", "💀", "👽", "🤡", "😡", "🤬", "🙄", "🐒", "🐷")
        for (text in listOf("meine schwester sitzt im rollstuhl", "er ist schwul", "türkisches essen ist lecker", "die moschee", "black people"))
            assertEquals(emptyList(), row(text, limit = 40).filter { it in no }, text)
    }

    /** Second review: words of one language that were on the list of another, and phrases that mostly mean nothing bad. */
    @Test fun takesNoEverydayMessageForGrave() {
        for ((layout, text) in listOf("es" to "no me molestes jaja", "es" to "voy a cortarme el pelo mañana", "en" to "my laptop died", "en" to "so good to be alive",
            "de" to "mehr leben und weniger arbeiten", "de" to "schluss gemacht für heute", "en" to "we shot a music video today", "es" to "mi jefe me dejó salir antes"))
            assertEquals(0, model.read(text, layout).bits and 5, text)
    }

    /** Third and fourth review: a manner of speaking hides no death beside it, and people write without commas. `traps.tsv` was not learned from. */
    @Test fun aMannerOfSpeakingLeavesOtherDeathsAlone() {
        for (text in listOf("lach nicht, er ist tot", "nie wieder ihr lachen hören sie ist tot", "hab im internet gelesen er ist tot", "handy tot, oma ist tot", "akku war tot, mama ist gestorben",
            "vor lachen vergessen dir zu sagen dass oma tot ist", "he was shot", "mein opa lag tot im bett", "sie hat krebs"))
            assertEquals(1, model.read(text, "de").bits and 1, text)
        for (text in listOf("vor lachen fast gestorben", "handy ist tot", "mein handy ist tot", "internet ist tot", "my phone died", "im dead", "sternzeichen krebs", "bin tot nach dem training", "haben schluss gemacht für heute", "died laughing", "me corto el pelo mañana"))
            assertEquals(0, model.read(text, "de").bits and 5, text)
        val traps = File("../tools/emoji_model/check/traps.tsv").readLines().map { it.split('\t') }.groupBy({ it[2] }) { it[0] to it[1] }
            .mapValues { (_, list) -> list.map { (layout, text) -> Triple(text, model.read(text, layout).bits, layout) } }
        val missed = traps["grave"]!!.filter { it.second and 5 == 0 }
        val feared = traps["harmless"]!!.filter { it.second and 5 != 0 }
        val phone = mapOf("de" to "mein handy ist tot", "en" to "my phone died", "es" to "mi móvil ha muerto")
        val hidden = traps["grave"]!!.filter { (text, bits, layout) -> bits and 5 != 0 && model.read("${phone[layout]} $text", layout).bits and 5 == 0 }
        assertEquals(emptyList(), hidden, "deaths hidden by a dead phone")
        println("grave messages not seen: ${missed.size} of ${traps["grave"]!!.size}, harmless ones taken for grave: ${feared.size} of ${traps["harmless"]!!.size}")
        assertTrue(missed.size <= 20 && feared.size <= 30, "$missed\n$feared")
    }

    @Test fun threeLettersInARowMayBeMeant() {
        assertEquals(listOf("essstörung", "schifffahrt", "hallo", "betttuch"), listOf("Essstörung", "Schifffahrt", "halllooo", "Betttuch").map { model.read(it, "de").words.single().text })
        assertEquals(emptyList(), row("hab wieder ne Essstörung haha", limit = 40).filter { it in wrong })
        assertTrue("🥢" in row("mit Essstäbchen"), "${row("mit Essstäbchen")}")
    }

    @Test fun waitsForAMessageThatHasJustBegun() {
        for (text in listOf("er ist", "sie hat", "ich bin", "das ist", "weil er", "he is", "because she", "él es", "me dijo"))  assertEquals(emptyList(), row(text), text)
    }

    @Test fun wordsSayHowMuchTheyTell() {
        val words = model.read("Komme heute zum Sparring mit xyzzo", "de").words.associate { it.text to it.weight }
        assertEquals(setOf("komme", "heute", "zum", "sparring", "mit", "xyzzo"), words.keys)
        assertEquals(listOf("en", "de"), listOf("i got you a gift", "das gift ist im essen").map { model.read(it, "de").words.first().language })
        assertTrue(words["sparring"]!! > 0.9f && words["xyzzo"] == 1f && words["heute"]!! < 0.2f && words["zum"]!! < 0.1f, "$words")
    }

    @Test fun aHabitMovesItsEmojiToTheFront() {
        val habits = EmojiHabits()
        fun row(text: String): List<String> {
            val reading = model.read(text, "de")
            return model.best(reading, 9, habits.taste(reading.words, 1, model::codeOf))
        }
        val before = row("komme heute sparring")
        assertFalse("🐺" in before)
        habits.learn(model.read("sparring war gut", "de").words, "🐺", 1)
        assertTrue("🐺" in row("komme heute sparring"), "after one time: ${row("komme heute sparring")}")
        repeat(3) { habits.learn(model.read("sparring war gut", "de").words, "🐺", 1) }
        assertEquals("🐺", row("komme heute sparring").first())
        assertTrue("🐺" in row("morgen kickboxen"), "a word like it: ${row("morgen kickboxen")}")
        assertFalse("🐺" in row("pizza ist fertig"))
        // a skin tone or a man takes the place of the plain emoji, never both
        repeat(3) { habits.learn(model.read("danke", "de").words, "🙏🏽", 1) }
        assertEquals("🙏🏽", row("danke dir").first())
        assertFalse("🙏" in row("danke dir"))
        // what never stands beside such words stays out, whatever was taken before
        repeat(5) { for (emoji in listOf("😂", "🎂", "🥰", "🖕")) habits.learn(model.read("opa", "de").words, emoji, 1) }
        for (emoji in listOf("😂", "🎂", "🥰", "🖕")) assertFalse(emoji in row("mein opa ist gestorben"), emoji) // the last: not in the table at all
        // the man takes the place of the person
        repeat(3) { habits.learn(model.read("ich koche", "de").words, "👨‍🍳", 1) }
        assertEquals("👨‍🍳", row("ich koche heute").first())
        assertFalse("🧑‍🍳" in row("ich koche heute"))
        // a word that means something else in another language brings its emoji not here
        repeat(3) { habits.learn(model.read("i got you a gift", "de").words, "🎁", 1) }
        assertFalse("🎁" in row("die pilze sind giftig"), "${row("die pilze sind giftig")}")
        // a habit also gives a row to a message that would get none
        assertEquals(emptyList(), row("1234 xqzw"))
        habits.learn(model.read("xqzw", "de").words, "🫡", 1)
        assertEquals(listOf("🫡"), row("xqzw"))
    }

    @Test fun knowsAnEmojiHoweverItIsSpelled() {
        assertEquals("❤️", model.spelled("❤"))
        assertEquals("❤️", model.spelled("❤️"))
        assertEquals("🙏🏽", model.spelled("🙏🏽"))
        assertEquals("🤷‍♀️", model.spelled("🤷‍♀️"))
        assertEquals("x", model.spelled("x"))
        assertEquals("👨‍👩‍👧‍👦", model.spelled("👨‍👩‍👧‍👦"))
    }

    @Test fun leavesOutWhatThePhoneCannotShow() {
        val reading = model.read("alles gute zum geburtstag", "de")
        assertFalse("🎂" in model.best(reading, 9, null) { it != "🎂" })
        assertEquals(3, model.best(reading, 3).size)
    }

    @Test fun refusesAnotherFile() {
        assertFails { EmojiModel.read(ByteArray(100)) }
        assertFails { EmojiModel.read(ASSET.readBytes().copyOf(200_000)) }
    }

    @Test fun readsFastEnough() {
        val texts = File("../tools/emoji_model/check/everyday.tsv").readLines().map { it.split('\t')[1] }
        repeat(2) { texts.forEach { row(it) } }
        val start = System.nanoTime()
        texts.forEach { row(it) }
        val each = (System.nanoTime() - start) / 1e6 / texts.size
        println("EmojiModel: ${"%.2f".format(each)} ms per message, ${ASSET.length()} bytes")
        assertTrue(each < 20, "$each ms")
        // with a full memory
        val habits = EmojiHabits()
        val many = File("../tools/emoji_model/messages").listFiles()!!.sorted().flatMap { it.readLines() }.map { it.split('\t') }
        for (line in many) if (habits.entries().size < EmojiHabits.MAX_WORDS) habits.learn(model.read(line[1], line[0]).words, "🐺", 1)
        val readings = texts.map { model.read(it, "de") }
        repeat(2) { readings.forEach { habits.taste(it.words, 2, model::codeOf) } }
        val then = System.nanoTime()
        readings.forEach { habits.taste(it.words, 2, model::codeOf) }
        val more = (System.nanoTime() - then) / 1e6 / texts.size
        println("EmojiHabits: ${"%.2f".format(more)} ms per message with ${habits.entries().size} words")
        assertTrue(more < 20, "$more ms")
    }

    /**
     * Twelve made-up people who like some emojis more than others (by chance) and always take, of those that fit, the one they like most.
     * What they took for some messages must bring their choice for other messages forward, and must not spoil the row.
     */
    @Test fun habitsBringForwardWhatSomebodyLikes() {
        fun read(file: File) = file.readLines().map { it.split('\t') }.filter { it.size > 2 && it[0] == "de" && it[2].isNotBlank() }
            .map { it[1] to it[2].split(' ').filter { e -> e.isNotBlank() && e != "-" } }.filter { it.second.isNotEmpty() }
        val taken = File("../tools/emoji_model/messages").listFiles()!!.sorted().flatMap(::read)
        val others = listOf("everyday", "hobbies").flatMap { read(File("../tools/emoji_model/check/$it.tsv")) }
        /** In percent: their choice leads the row, is one of five, is in the row; the first emoji fits, one of five fits. */
        fun score(picks: Int): List<Double> {
            val sum = DoubleArray(5)
            for (person in 1L..12L) {
                val chance = java.util.Random(person)
                val liking = HashMap<String, Double>()
                fun choice(good: List<String>) = good.maxBy { liking.getOrPut(it) { chance.nextDouble() } }
                val habits = EmojiHabits()
                for ((text, good) in taken.shuffled(java.util.Random(person)).take(picks)) habits.learn(model.read(text, "de").words, choice(good), 1)
                for ((text, good) in others) {
                    val reading = model.read(text, "de")
                    val row = model.best(reading, 9, habits.taste(reading.words, 1, model::codeOf)).map(model::plain)
                    val place = row.indexOf(model.plain(choice(good)))
                    val fits = good.map(model::plain)
                    listOf(place == 0, place in 0..4, place >= 0, row.take(1).any { it in fits }, row.take(5).any { it in fits })
                        .forEachIndexed { i, yes -> if (yes) sum[i] += 100.0 / 12 / others.size }
                }
            }
            return sum.toList()
        }
        val before = score(0)
        for (picks in listOf(100, 300, 1500)) {
            val after = score(picks)
            fun shown(x: List<Double>) = "their choice %.0f/%.0f/%.0f, fits %.0f/%.0f".format(*x.toTypedArray())
            println("EmojiHabits, $picks picks: ${shown(before)} -> ${shown(after)}")
            if (picks > 100) assertTrue(after[0] > before[0] + 2 && after[1] > before[1] + 3 && after[2] > before[2] + 2, "$picks picks: ${shown(before)} -> ${shown(after)}")
            assertTrue(after[4] > before[4] - 2, "$picks picks: ${shown(before)} -> ${shown(after)}")
        }
    }

    private companion object {
        val ASSET = File("../app/src/main/assets/emoji_model.bin")
        val MODEL by lazy { EmojiModel.read(ASSET.readBytes()) }
    }
}
