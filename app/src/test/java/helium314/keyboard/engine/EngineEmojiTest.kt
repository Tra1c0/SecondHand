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
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Stage 115 (owner: "chain bietet keine Kette an, cat keine Katze. ghost zeigt den Geist nur bis gho"): German and English words show
 * their emoji on each of the owner's layouts, it stays while the word is typed on, and a tap replaces exactly the word.
 */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineEmojiTest {
    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val engine = EngineRig(latinIME)
    @Before fun setUp() = engine.setUp("de")
    @After fun tearDown() = ShadowInputMethodService.reset()

    private fun plain(emoji: String) = emoji.replace("\uFE0F", "")
    private fun shown() = engine.bar.shown().orEmpty().map(::plain)
    private fun emojis() = shown().filter { it.isNotEmpty() && it.codePointAt(0) > 0x2000 }
    private fun type(text: String) = text.forEach { engine.tap(it) }

    @Test fun `German and English words show their emoji on every layout`() {
        for (layout in listOf("de", "en-US", "es")) {
            engine.use(layout)
            for ((word, emoji) in listOf("chain" to "⛓", "ghost" to "👻", "dog" to "🐕", "fire" to "🔥", "cats" to "🐈",
                "Katze" to "🐈", "Geist" to "👻", "Hund" to "🐕", "Feuer" to "🔥", "Schlange" to "🐍")) {
                engine.field("")
                type(word)
                assertContains(emojis(), emoji, "$layout: ${engine.state()}")
            }
            engine.field("")
            type("cat")
            assertTrue(emojis().any { it in setOf("🐈", "🐱", "😺", "😼", "😸") }, "$layout: ${engine.state()}")
        }
    }

    @Test fun `the emoji stays while the word is typed on`() {
        for ((layout, word, emoji) in listOf(Triple("de", "ghost", "👻"), Triple("en-US", "ghost", "👻"), Triple("es", "ghost", "👻"),
            Triple("de", "Feuer", "🔥"), Triple("en-US", "Feuer", "🔥"), Triple("de", "Schmetterling", "🦋"), Triple("de", "butterfly", "🦋"))) {
            if (layout != "de") engine.use(layout) else engine.use("de")
            engine.field("")
            var seen = false
            for (n in 1..word.length) {
                type(word.substring(n - 1, n))
                if (seen) assertContains(emojis(), emoji, "$layout, ${word.take(n)}: ${engine.state()}")
                seen = seen || emoji in emojis()
            }
            assertTrue(seen, "$layout $word: ${engine.state()}")
        }
    }

    @Test fun `a German word is not read as an English one`() {
        for (word in listOf("Tag", "Rat", "Gift", "fast", "bald", "Art", "Listen")) {
            engine.field("Das ")
            type(word)
            assertTrue(emojis().none { it in setOf("🏷", "🐀", "🎁", "🧧", "💨", "🎭", "🙉", "👂") || it.startsWith("👨‍🦲") }, engine.state())
        }
    }

    @Test fun `a tap on the emoji replaces exactly the word`() {
        for ((before, word, after) in listOf(Triple("Das ist eine ", "chain", ""), Triple("", "ghost", ""), Triple("Hallo ", "Katze", " und mehr"))) {
            engine.field(before + after)
            engine.moveCursor(before.length)
            type(word)
            val info = engine.bar.words.let { w -> (0 until w.size()).map { w.getInfo(it) }.firstOrNull { it.isEmoji } }
            assertNotNull(info, engine.state())
            latinIME.pickSuggestionManually(info)
            engine.rig.settle()
            assertEquals(before + info.mWord + after, ShadowInputMethodService.text)
        }
    }

    @Test fun `a word is never corrected to an emoji`() {
        engine.use("es")
        engine.field("")
        type("Baseball ")
        assertEquals("Baseball ", ShadowInputMethodService.text)
        engine.use("en-US")
        engine.field("")
        type("Ophiuchus ")
        assertEquals("Ophiuchus ", ShadowInputMethodService.text)
    }
}
