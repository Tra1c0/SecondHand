// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.content.Intent
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import androidx.viewpager2.widget.ViewPager2
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Stage 118: the recent emojis and the categories of the emoji view. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EmojiViewTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val switcher = KeyboardSwitcher.getInstance()
    private lateinit var view: EmojiPalettesView
    private val field = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "app.one"; fieldId = 1 }

    @Before fun setUp() {
        ShadowInputMethodService.reset()
        RecentEmojis.clear()
        view = switcher.onCreateInputView(latinIME, true).findViewById(R.id.emoji_palettes_view)
        begin(field)
        switcher.reloadMainKeyboard()
    }
    @After fun tearDown() = ShadowInputMethodService.reset()

    private fun begin(info: EditorInfo) {
        ShadowInputMethodService.currentInputType = info.inputType
        ShadowInputMethodService.currentPrivateImeOptions = info.privateImeOptions
        ShadowInputMethodService.currentPackageName = info.packageName
        ShadowInputMethodService.currentFieldId = info.fieldId
        latinIME.onStartInput(info, false)
        latinIME.onStartInputView(info, false)
    }
    private fun open() = view.startEmojiPalettes(switcher.mainKeyboardView!!.keyVisualAttribute, field, latinIME.mKeyboardActionListener)
    private fun <T> member(of: Any, name: String): T {
        var c: Class<*>? = of.javaClass
        while (c != null) { c.declaredFields.firstOrNull { it.name == name }?.let { it.isAccessible = true; @Suppress("UNCHECKED_CAST") return it.get(of) as T }; c = c.superclass }
        error("no $name")
    }
    private val category: EmojiCategory get() = member(view, "mEmojiCategory")
    private fun recents() = category.getKeyboard(EmojiCategory.Category.RECENTS, 0).sortedKeys
        .map { it.outputText ?: String(Character.toChars(it.code)) }
    private fun incognito(on: Boolean) {
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, on) }
        load(field)
    }
    private fun load(info: EditorInfo) =
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(info, false, latinIME.packageName))
    private fun emoji(emoji: String) = SuggestedWordInfo(emoji, "", 1, SuggestedWordInfo.KIND_SHORTCUT, Dictionary.DICTIONARY_USER_TYPED,
        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)
    private fun pick(emoji: String) = latinIME.pickSuggestionManually(emoji(emoji))

    /** The search window sends [emoji] while its own field is served, then [next] gets the keyboard. */
    private fun search(emoji: String, next: EditorInfo) {
        latinIME.launchEmojiSearch()
        begin(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = latinIME.packageName
            privateImeOptions = "helium314.keyboard.keyboard.emoji.search.300," })
        assertTrue(latinIME.isEmojiSearch)
        latinIME.sendBroadcast(Intent(EmojiSearchActivity.EMOJI_SEARCH_DONE_ACTION).setPackage(latinIME.packageName).putExtra(EmojiSearchActivity.EMOJI_KEY, emoji))
        ShadowLooper.idleMainLooper()
        begin(next)
        load(next)
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS)
    }

    @Test fun `a full list still shows the newest emoji first`() {
        val many = (0x1F400..0x1F43F).map { String(Character.toChars(it)) }
        RecentEmojis.set(many.take(39))
        open()
        view.stopEmojiPalettes()
        RecentEmojis.add("🦊")
        open()
        assertEquals("🦊", recents().first())
        assertEquals(many[0], recents()[1])
    }

    // stage 136: the search has a field of its own; what may be learned is taken from the message before it opens
    @Test fun `an emoji from the search is remembered for the words written before it`() {
        val memory = helium314.keyboard.agent.EmojiMemory
        val suggestions = helium314.keyboard.agent.EmojiSuggestions
        suggestions.setTableForTest(null)
        suggestions.setModelForTest(dev.agentkeyboard.core.EmojiModel.read(latinIME.assets.open("emoji_model.bin").use { it.readBytes() }))
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        fun open(text: String) {
            ShadowInputMethodService.reset()
            ShadowInputMethodService.text = text
            ShadowInputMethodService.selectionStart = text.length
            ShadowInputMethodService.selectionEnd = text.length
            val app = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "app.one"; fieldId = 1; initialSelStart = text.length; initialSelEnd = text.length }
            begin(app)
            load(app)
        }
        fun write(text: String) = text.forEach { latinIME.mKeyboardActionListener.onCodeInput(it.code, -1, -1, false) }
        memory.clear(latinIME)
        try {
            open("tiger entenhausen ")
            write("sparring ")
            search("🦊", field)
            assertEquals(listOf("sparring" to listOf("🦊")), memory.all(latinIME).map { it.word to it.emojis })
            memory.clear(latinIME)
            // an unfinished word counts as it stands there; a second emoji after the search has nothing to learn from
            open("")
            write("training")
            search("🦊", field)
            assertEquals(listOf("training"), memory.all(latinIME).map { it.word })
            memory.clear(latinIME)
            latinIME.onAgentEmojiPicked("🥋")
            open("tiger entenhausen ")
            search("🦊", field)
            assertEquals(emptyList(), memory.all(latinIME))
        } finally {
            memory.clear(latinIME)
            suggestions.setTableForTest(null)
        }
    }

    @Test fun `the first emoji from outside brings the heading`() {
        open()
        view.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, 1200, 900)
        view.stopEmojiPalettes()
        RecentEmojis.add("🦊")
        open()
        val pager: ViewPager2 = member(view, "mPager")
        val heading: androidx.recyclerview.widget.RecyclerView.Adapter<*> = member(pager.adapter!!, "mRecentsHeading")
        assertEquals(1, heading.itemCount)
    }

    @Test fun `a tab begins at the start of its category`() {
        open()
        category.currentCategory = EmojiCategory.Category.PEOPLE
        category.currentCategoryPageId = 3
        val tabs = View(latinIME).apply { tag = EmojiCategory.Category.SMILEYS }
        view.onClick(tabs)
        assertEquals(EmojiCategory.Category.SMILEYS, category.currentCategory)
        assertEquals(0, category.currentCategoryPageId)
        // the marked tab goes back to the start too
        category.currentCategoryPageId = 2
        view.onClick(tabs)
        assertEquals(0, category.currentCategoryPageId)
    }

    @Test fun `incognito remembers no emoji from the search or the strip`() {
        incognito(true)
        search("🦊", field)
        assertEquals("🦊", ShadowInputMethodService.text)
        pick("🐱")
        assertEquals(emptyList(), RecentEmojis.get())
        incognito(false)
        pick("🐱")
        assertEquals(listOf("🐱"), RecentEmojis.get())
        search("🦊", field)
        assertEquals(listOf("🦊", "🐱"), RecentEmojis.get())
    }

    @Test fun `a searched emoji never goes into another app or a password`() {
        search("🦊", EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "app.two"; fieldId = 9 })
        assertEquals("", ShadowInputMethodService.text)
        search("🦊", EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; packageName = "app.one"; fieldId = 2 })
        assertEquals("", ShadowInputMethodService.text)
    }
}
