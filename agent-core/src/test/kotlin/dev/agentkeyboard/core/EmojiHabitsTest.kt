package dev.agentkeyboard.core

import dev.agentkeyboard.core.EmojiModel.Word
import kotlin.test.*
import org.junit.Test

/** Stage 136: what is kept of the owner's choices and what it does to a message. */
class EmojiHabitsTest {
    private fun words(vararg w: Pair<String, Float>) = w.map { Word(it.first, it.second) }
    private val sparring = words("komme" to .5f, "heute" to .1f, "sparring" to 1f)
    /** Two words alike (0.8), one at a right angle to them. */
    private val codes = mapOf("sparring" to floatArrayOf(2f, 0f), "kickboxen" to floatArrayOf(.8f, .6f), "pizza" to floatArrayOf(0f, 3f))
    private fun EmojiHabits.of(message: List<Word>, day: Long = 0) = taste(message, day) { word, _ -> codes[word] }.forWords

    @Test fun keepsOnlyTheWordsThatTell() {
        val habits = EmojiHabits()
        habits.learn(sparring, "🥋", 0)
        assertEquals(listOf("sparring"), habits.entries().map { it.word })
        habits.learn(words("a" to 1f, "eins" to 1f, "zwei" to 1f, "drei" to 1f, "vier" to 1f, "x".repeat(33) to 1f), "🥋", 0)
        assertEquals(listOf("drei", "zwei", "eins", "sparring"), habits.entries().map { it.word })
    }

    @Test fun moreTimesCountMore() {
        val habits = EmojiHabits()
        assertTrue(habits.isEmpty && habits.of(sparring).isEmpty())
        habits.learn(sparring, "🥋", 0)
        val once = habits.of(sparring)["🥋"]!!
        assertEquals(3.46f, once, .01f)
        repeat(2) { habits.learn(sparring, "🥋", 0) }
        assertEquals(5.62f, habits.of(sparring)["🥋"]!!, .01f)
        repeat(100) { habits.learn(sparring, "🥋", 0) }
        assertEquals(7f, habits.of(sparring)["🥋"])
        assertFalse(habits.isEmpty)
    }

    @Test fun aWordWithManyEmojisSaysLittle() {
        val one = EmojiHabits().apply { learn(sparring, "🥋", 0) }
        val many = EmojiHabits().apply { for (e in listOf("🥋", "😂", "😴", "🔥", "🍕")) learn(sparring, e, 0) }
        assertTrue(many.of(sparring)["🥋"]!! < one.of(sparring)["🥋"]!! / 2)
    }

    @Test fun wordsAlikeShareABit() {
        val habits = EmojiHabits().apply { learn(sparring, "🥋", 0) }
        val alike = habits.of(words("kickboxen" to 1f))["🥋"]!!
        assertTrue(alike > 1f && alike < habits.of(sparring)["🥋"]!!, "$alike")
        assertTrue(habits.of(words("pizza" to 1f)).isEmpty())
        assertTrue(habits.of(words("unbekannt" to 1f)).isEmpty())
        // a word with its own emoji does not ask the others any more
        habits.learn(words("kickboxen" to 1f), "🥊", 0)
        assertEquals(setOf("🥊"), habits.of(words("kickboxen" to 1f)).keys)
    }

    @Test fun manyWordsABitAlikeAreNoReason() {
        val habits = EmojiHabits()
        val alike = (0 until 200).associate { "wort" + ('a' + it / 26) + ('a' + it % 26) to floatArrayOf(.8f, .6f) } + ("kickboxen" to floatArrayOf(1f, 0f))
        for (word in alike.keys.take(200)) habits.learn(words(word to 1f), "🥋", 0)
        val one = EmojiHabits().apply { learn(words("wortaa" to 1f), "🥋", 0) }
        fun EmojiHabits.says() = taste(words("kickboxen" to 1f), 0) { word, _ -> alike[word] }.forWords["🥋"]!!
        assertEquals(one.says(), habits.says())
    }

    @Test fun aWordKeepsTheLanguageItWasTakenIn() {
        val asked = ArrayList<String>()
        fun EmojiHabits.ask(text: String) = taste(listOf(Word(text, 1f, "de")), 0) { word, language -> asked += "$language:$word"; floatArrayOf(1f) }
        val habits = EmojiHabits().apply { learn(listOf(Word("gift", 1f, "en")), "🎁", 0) }
        habits.ask("giftig")
        habits.ask("giftig")
        assertEquals(listOf("de:giftig", "en:gift", "de:giftig"), asked) // the stored one is looked up once
        val again = EmojiHabits.parse(habits.encode())
        asked.clear()
        again.ask("giftig")
        assertEquals(listOf("de:giftig", "en:gift"), asked)
        // now taken in German
        habits.learn(listOf(Word("gift", 1f, "de")), "☠️", 0)
        asked.clear()
        habits.ask("giftig")
        assertEquals(listOf("de:giftig", "de:gift"), asked)
    }

    @Test fun fades() {
        val habits = EmojiHabits().apply { repeat(4) { learn(sparring, "🥋", 100) } }
        val now = habits.of(sparring, 100)["🥋"]!!
        val later = habits.of(sparring, 100 + 2L * EmojiHabits.HALF_LIFE_DAYS)["🥋"]!!
        assertEquals(EmojiHabits().apply { learn(sparring, "🥋", 0) }.of(sparring)["🥋"]!!, later, .01f) // four times, a quarter left
        assertTrue(later < now)
        assertEquals(now, habits.of(sparring, 50)["🥋"]!!) // a clock set back makes nothing stronger
        // the newer choice wins over an old one
        habits.learn(sparring, "🥊", 100 + 3L * EmojiHabits.HALF_LIFE_DAYS)
        val taste = habits.of(sparring, 100 + 3L * EmojiHabits.HALF_LIFE_DAYS)
        assertTrue(taste["🥊"]!! > taste["🥋"]!!)
    }

    @Test fun oftenTakenEmojisGetALittleEverywhere() {
        val habits = EmojiHabits().apply { repeat(500) { learn(emptyList(), "🫡", 0) } }
        val taste = habits.taste(sparring, 0) { word, _ -> codes[word] }
        assertEquals(1f, taste.overall["🫡"])
        assertTrue(taste.forWords.isEmpty())
        assertEquals(emptyList(), habits.entries())
    }

    @Test fun isBounded() {
        val habits = EmojiHabits()
        fun word(i: Int): String = "w" + i.toString().map { 'a' + (it - '0') }.joinToString("")
        repeat(EmojiHabits.MAX_WORDS + 50) { habits.learn(words(word(it) to 1f), "🥋", 0) }
        assertEquals(EmojiHabits.MAX_WORDS, habits.entries().size)
        assertEquals(word(EmojiHabits.MAX_WORDS + 49), habits.entries().first().word)
        assertEquals(word(50), habits.entries().last().word)
        (0..20).forEach { habits.learn(sparring, String(Character.toChars(0x1F600 + it)), 0) }
        assertEquals(EmojiHabits.EMOJIS_PER_WORD, habits.entries().first().emojis.size)
        // the newest always finds a place, also when all others were taken more often
        repeat(3) { for (emoji in habits.entries().first().emojis) habits.learn(sparring, emoji, 0) }
        repeat(9) { habits.learn(sparring, "🐺", 0) }
        assertEquals("🐺", habits.entries().first().emojis.first())
        assertEquals(EmojiHabits.EMOJIS_PER_WORD, habits.entries().first().emojis.size)
        assertTrue(habits.encode().length < 200_000)
    }

    @Test fun survivesWritingAndReading() {
        val habits = EmojiHabits().apply { learn(sparring, "🥋", 7); learn(sparring, "🙏🏽", 7); learn(sparring, "#️⃣", 7); learn(words("pizza" to 1f), "🍕", 8); learn(emptyList(), "🫡", 9) }
        val again = EmojiHabits.parse(habits.encode())
        assertEquals(habits.encode(), again.encode())
        habits.of(sparring, 20).forEach { (emoji, bonus) -> assertEquals(bonus, again.of(sparring, 20)[emoji]!!, .01f, emoji) }
        assertEquals(listOf("pizza", "sparring"), again.entries().map { it.word })
        habits.taste(sparring, 9) { _, _ -> null }.overall.forEach { (emoji, bonus) -> assertEquals(bonus, again.taste(sparring, 9) { _, _ -> null }.overall[emoji]!!, .01f, emoji) }
        for (broken in listOf(null, "", "x", "EH2\nsparring\t1\t🥋:100")) assertTrue(EmojiHabits.parse(broken).isEmpty, "$broken")
        assertEquals(listOf("gut"), EmojiHabits.parse("EH1\nschlecht\nschlecht\tx\t🥋:100\nschlecht\t1\t🥋\ngut\t1\t🥋:100 :5 🥊:x\n").entries().map { it.word })
    }

    @Test fun forgetsAWord() {
        val habits = EmojiHabits().apply { learn(sparring, "🥋", 0); learn(words("pizza" to 1f), "🍕", 0) }
        habits.forget("sparring")
        assertEquals(listOf("pizza"), habits.entries().map { it.word })
        assertTrue(habits.of(sparring).isEmpty())
    }

    @Test fun takesNoTextForAnEmoji() {
        val habits = EmojiHabits().apply { learn(sparring, "a b", 0); learn(sparring, "", 0); learn(sparring, ":-)", 0) }
        assertTrue(habits.isEmpty)
    }
}
