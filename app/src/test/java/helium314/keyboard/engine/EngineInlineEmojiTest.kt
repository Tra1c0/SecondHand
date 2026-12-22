// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Stage 117 (owner: "Prüfe auch die Emoji-Suche direkt im Textfeld"): ":herz" searches, a smiley does not. */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineInlineEmojiTest {
    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val engine = EngineRig(latinIME)
    @Before fun setUp() = engine.setUp("de")
    @After fun tearDown() = ShadowInputMethodService.reset()

    private val text get() = ShadowInputMethodService.text
    private fun type(text: String) = text.forEach { engine.tap(it) }
    private fun searching() = KeyboardSwitcher.getInstance().keyboard?.mId?.internalAction?.code == KeyCode.INLINE_EMOJI_SEARCH_DONE
    private fun shown() = engine.bar.shown().orEmpty().map { it.replace("\uFE0F", "") }
    private fun emojiInfo(): SuggestedWordInfo? = engine.bar.words.let { w -> (0 until w.size()).map { w.getInfo(it) }.firstOrNull { it.isEmoji } }

    @Test fun `a smiley is no search and the sentence behind it is corrected`() {
        for (smiley in listOf(":)", ":D", ":-)", ":P", ":(", ":'(", ":o", ":xD", ":DD")) {
            engine.field("Hallo ")
            type(smiley)
            assertFalse(searching(), "$smiley: ${engine.state()}")
            type(" hab dcih ")
            assertEquals("Hallo $smiley hab dich ", text)
            assertFalse(searching(), "$smiley: ${engine.state()}")
        }
    }

    /** Stage 123 (review): reading the three indexes takes a moment; the key of the second letter must not wait for it. */
    @Test fun `a colon reads the index of every language`() {
        val index = helium314.keyboard.keyboard.emoji.EmojiSearchIndex
        engine.field("Hallo ")
        // as after a start of the keyboard, whatever the other tests have read
        (index.javaClass.getDeclaredField("cache").apply { isAccessible = true }.get(index) as MutableMap<*, *>).clear()
        val search = helium314.keyboard.agent.InlineEmojiSearch
        (search.javaClass.getDeclaredField("preloading").apply { isAccessible = true }.get(search) as java.util.concurrent.atomic.AtomicBoolean).set(false)
        type(":")
        val end = System.currentTimeMillis() + 10_000
        while (!index.LANGUAGES.all { index.isLoaded(it) } && System.currentTimeMillis() < end) Thread.sleep(20)
        assertEquals(index.LANGUAGES, index.LANGUAGES.filter { index.isLoaded(it) })
    }

    @Test fun `a word behind a colon finds its emoji on every layout`() {
        for (layout in listOf("de", "en-US", "es")) {
            engine.use(layout)
            for ((word, emoji) in listOf("herz" to "❤", "heart" to "❤", "ghost" to "👻", "Geist" to "👻", "katze" to "🐈", "chain" to "⛓")) {
                engine.field("Hallo ")
                type(":$word")
                assertTrue(searching(), "$layout $word")
                assertContains(shown(), emoji, "$layout: ${engine.state()}")
            }
        }
    }

    @Test fun `a tap replaces the search and nothing else`() {
        engine.field("Hallo :) ")
        type("ich hab :herz")
        val heart = assertNotNull(emojiInfo(), engine.state())
        latinIME.pickSuggestionManually(heart)
        engine.rig.settle()
        assertEquals("Hallo :) ich hab ${heart.mWord}", text)
        assertFalse(searching())
    }

    @Test fun `two words search together, a sentence ends the search`() {
        engine.field("Hallo ")
        type(":herz rot")
        assertTrue(searching(), engine.state())
        engine.field("Hallo ")
        type(":herz hab dcih ")
        assertEquals("Hallo :herz hab dich ", text)
        assertFalse(searching())
    }

    @Test fun `an ended search stays ended`() {
        engine.field("Hallo ")
        type(":her")
        assertTrue(searching())
        engine.tapCode(KeyCode.INLINE_EMOJI_SEARCH_DONE)
        assertFalse(searching())
        type("z")
        engine.tapCode(KeyCode.DELETE)
        assertFalse(searching(), engine.state())
        type(" :her") // the next one is a new one
        assertTrue(searching(), engine.state())
    }

    @Test fun `the symbol page stays while a smiley is typed`() {
        engine.field("Hallo ")
        engine.tapCode(KeyCode.SYMBOL)
        val page = KeyboardSwitcher.getInstance().keyboard!!.mId.element
        assertEquals(KeyboardElement.SYMBOLS, page)
        type(":-")
        assertEquals(page, KeyboardSwitcher.getInstance().keyboard!!.mId.element)
    }

    @Test fun `caps lock survives the begin and the end of a search`() {
        engine.field("HALLO ")
        engine.tapCode(KeyCode.CAPS_LOCK)
        assertTrue(KeyboardSwitcher.getInstance().keyboard!!.mId.element == KeyboardElement.ALPHABET_SHIFT_LOCKED)
        type(":HER")
        assertTrue(searching(), engine.state())
        assertTrue(KeyboardSwitcher.getInstance().keyboard!!.mId.element == KeyboardElement.ALPHABET_SHIFT_LOCKED)
        type(")")
        assertFalse(searching())
        assertTrue(KeyboardSwitcher.getInstance().keyboard!!.mId.element == KeyboardElement.ALPHABET_SHIFT_LOCKED)
    }

    @Test fun `Enter behind a smiley sends`() {
        engine.rig.startField("Hallo ", imeOptions = EditorInfo.IME_ACTION_SEND)
        type(":)")
        assertEquals(null, KeyboardSwitcher.getInstance().keyboard!!.mId.internalAction)
    }
}
