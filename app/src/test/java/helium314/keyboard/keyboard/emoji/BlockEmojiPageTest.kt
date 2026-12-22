// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.core.content.edit
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.EmojiMixPalette
import helium314.keyboard.agent.EmojiSuggestions
import helium314.keyboard.agent.FlatPreset
import helium314.keyboard.agent.ShownLatinIME
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Stage 132: the emoji page of the Block look in a window, with the strip above it and a field with text. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "de-w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowProximityInfo::class])
class BlockEmojiPageTest {
    private val ime = Robolectric.setupService(ShownLatinIME::class.java)
    private val switcher = KeyboardSwitcher.getInstance()
    private lateinit var root: View
    private val recent = "😂 ❤️ 🔥 👍 🥺 😭 ✨ 🎸 🤘 🙏 😅 🌱 🎉 💀 👀 🥰 🤔 😎 🙄 🌈 🖤 ⚡ 🎶".split(" ")

    @Before fun block() {
        ShadowInputMethodService.reset()
        ime.prefs().edit().clear().commit()
        ime.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        ime.prefs().edit { putBoolean(Settings.PREF_SHOW_NUMBER_ROW, true) }
        RecentEmojis.set(recent)
        EmojiReturn.forget()
        EmojiSuggestions.setTableForTest(ime.assets.open("emoji_keywords.bin").use { dev.agentkeyboard.core.EmojiKeywords.read(it) })
        look(BlockStyle.Look.WEIN)
    }

    @After fun restoreDefaults() {
        ShadowInputMethodService.reset()
        EmojiSuggestions.setTableForTest(null)
        RecentEmojis.clear()
        ime.prefs().edit().clear().commit()
        load()
    }

    private fun load(info: EditorInfo = EditorInfo()) =
        Settings.getInstance().loadSettings(ime, Locale.GERMANY, InputAttributes(info, false, ime.packageName))

    private fun look(look: BlockStyle.Look) {
        FlatPreset(ime, look.theme).apply()
        load()
    }

    private fun field(text: String, type: Int = InputType.TYPE_CLASS_TEXT) {
        ShadowInputMethodService.reset()
        ShadowInputMethodService.text = text
        ShadowInputMethodService.selectionStart = text.length
        ShadowInputMethodService.selectionEnd = text.length
        ShadowInputMethodService.currentInputType = type
        val info = EditorInfo().apply { inputType = type; packageName = "app.one"; fieldId = 1; initialSelStart = text.length; initialSelEnd = text.length }
        ime.onStartInput(info, false)
        ime.onStartInputView(info, false)
        load(info)
    }

    private fun show() {
        root = switcher.onCreateInputView(ime, true)
        fun noInsets(view: View) { // the activity of the test has a status bar, the window of the keyboard has none
            view.fitsSystemWindows = false
            if (view is ViewGroup) for (i in 0 until view.childCount) noInsets(view.getChildAt(i))
        }
        noInsets(root)
        switcher.reloadMainKeyboard()
        Robolectric.buildActivity(Activity::class.java).setup().get().setContentView(root)
        idle(500)
    }

    private fun open() { switcher.setEmojiKeyboard(); idle(700) }
    private fun abc() { switcher.resetKeyboardStateToAlphabet(); idle(300) }
    private fun idle(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private val page get() = root.findViewById<EmojiPalettesView>(R.id.emoji_palettes_view)
    private val strip get() = root.findViewById<EmojiTabStrip>(R.id.emoji_tab_strip)
    private val list get() = root.findViewById<RecyclerView>(R.id.emoji_keyboard_list)
    private val overview get() = strip.getChildAt(strip.childCount - 1)
    private fun tab(category: EmojiCategory.Category) = strip.findViewWithTag<View>(category)
    private val marked get() = EmojiCategory.Category.entries.single { tab(it)?.isSelected == true }
    private val headings get() = (0 until list.childCount).mapNotNull { (list.getChildAt(it) as? TextView)?.text?.toString() }
    private fun section(index: Int) = (0 until list.childCount).mapNotNull { list.getChildAt(it) as? EmojiPageKeyboardView }[index]
    private fun emojis(view: EmojiPageKeyboardView) = view.keyboard!!.sortedKeys.map { it.outputText ?: String(Character.toChars(it.code)) }
    private fun string(id: Int) = ime.getString(id)

    private fun touch(view: View, action: Int, x: Float, y: Float) =
        MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), action, x, y, 0).also { view.dispatchTouchEvent(it); it.recycle() }

    private fun tap(view: EmojiPageKeyboardView, index: Int) {
        val key = view.keyboard!!.sortedKeys[index]
        val x = key.x + key.width / 2f
        val y = key.y + key.height / 2f
        touch(view, MotionEvent.ACTION_DOWN, x, y)
        touch(view, MotionEvent.ACTION_UP, x, y)
        idle(60)
    }

    private fun picture(name: String): Bitmap {
        val picture = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(picture))
        File("build/reports/block-style").apply { mkdirs() }.resolve(name).outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return picture
    }

    @Test fun `pictures of the page`() {
        field("Wir feiern heute mit Kuchen und Musik, alles gute zum Geburtstag ")
        show(); open()
        picture("emoji-page.png")
        overview.performClick()
        idle(700)
        picture("emoji-overview.png")
        EmojiMixPalette.toggleCurrent()
        idle(300)
        tap(section(1), 0)
        picture("emoji-mixer.png")
        EmojiMixPalette.toggleCurrent()
        overview.performClick()
        idle(700)
        val start = strip.markerNow
        tab(EmojiCategory.Category.FOOD).performClick()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(Duration.ofMillis(40)) // no looper: it runs the animation to its end
        val goal = tab(EmojiCategory.Category.FOOD).let { (it.left + it.right) / 2f }
        assertTrue(strip.markerNow > start + 1 && strip.markerNow < goal - 1, "$start ${strip.markerNow} $goal") // the lit stone slides
        picture("emoji-slide.png")
        idle(500)
        val key = section(0).keyboard!!.sortedKeys[12]
        section(0).callListenerOnPressKey(key)
        idle(200)
        picture("emoji-press.png")
        abc()
        look(BlockStyle.Look.entries.last())
        show(); open()
        picture("emoji-other-look.png")
    }

    @Test fun `the first row fits the text`() {
        field("alles gute zum Geburtstag ")
        show(); open()
        assertEquals(string(R.string.emoji_heading_matches), headings.first())
        assertEquals("🎂", emojis(section(0)).first())
        assertEquals(emojis(section(0)).distinct(), emojis(section(0)))
        assertEquals(string(R.string.emoji_recents_heading), headings[1])
        assertEquals(EmojiCategory.Category.RECENTS, marked)
    }

    @Test fun `no row without a fitting emoji, in a password and in incognito`() {
        field("ich habe das gemacht ")
        show(); open()
        assertEquals(string(R.string.emoji_recents_heading), headings.first())
        abc()
        field("Geburtstag ", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        show(); open()
        assertEquals(string(R.string.emoji_recents_heading), headings.first())
        abc()
        ime.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        field("Geburtstag ")
        show(); open()
        assertEquals(string(R.string.emoji_recents_heading), headings.first())
    }

    @Test fun `where the row is off, the text is not read`() {
        fun reads(): Boolean { var read = false; EmojiSuggestions.forText(Locale.GERMAN, Settings.getValues(), ime, 9) { read = true; "Pizza" }; return read }
        assertTrue(reads())
        field("", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertFalse(reads())
        field("")
        assertTrue(reads())
        ime.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        load()
        assertFalse(reads())
        ime.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false); putBoolean(Settings.PREF_SUGGEST_EMOJIS, false) }
        load()
        assertFalse(reads())
        ime.prefs().edit { putBoolean(Settings.PREF_SUGGEST_EMOJIS, true) }
        load()
        shadowOf(ime.getSystemService(Context.KEYGUARD_SERVICE) as android.app.KeyguardManager).setIsDeviceLocked(true)
        EmojiSuggestions.forgetLockStateForTest()
        assertFalse(reads())
    }

    @Test fun `the newest word comes first and every word gets a place`() {
        fun of(text: String) = EmojiSuggestions.forText(Locale.GERMAN, Settings.getValues(), ime, 9) { text }!!
        val both = of("Der Hund mag Pizza")
        assertEquals("🍕", both.first())
        assertTrue("🐶" in both || "🐕" in both, "$both")
        assertEquals(emptyList(), of("das kann ich habe")) // no word starts ("Kanne") and no typos ("Hase")
        assertEquals(emptyList(), of("Pizza " + "ich ".repeat(6))) // too long ago
        assertEquals(emptyList(), of("  "))
        assertTrue(of("Pizza Hund Katze Auto Herz Sonne").size <= 9)
    }

    @Test fun `the page opens at the top, with two rows of the last emojis`() {
        ime.prefs().edit { putInt(Settings.PREF_LAST_SHOWN_EMOJI_CATEGORY_ID, EmojiCategory.Category.FLAGS.ordinal) }
        show(); open()
        assertEquals(0, (list.layoutManager as LinearLayoutManager).findFirstCompletelyVisibleItemPosition())
        assertEquals(EmojiCategory.Category.RECENTS, marked)
        assertEquals(recent.take(18), emojis(section(0)))
        assertEquals(string(R.string.emoji_heading_smileys), headings[1])
    }

    @Test fun `without recent and fitting emojis it opens at the smileys`() {
        RecentEmojis.clear()
        show(); open()
        assertEquals(listOf(string(R.string.emoji_heading_smileys)), headings)
        assertEquals(EmojiCategory.Category.SMILEYS, marked)
    }

    @Test fun `who is back at once or comes from the search goes on where he was`() {
        show(); open()
        tab(EmojiCategory.Category.NATURE).performClick()
        idle(300)
        assertEquals(string(R.string.emoji_heading_nature), headings.first())
        abc()
        idle(5_000)
        open()
        assertEquals(string(R.string.emoji_heading_nature), headings.first())
        assertEquals(EmojiCategory.Category.NATURE, marked)
        abc()
        idle(15_000)
        open()
        assertEquals(string(R.string.emoji_recents_heading), headings.first())
        tab(EmojiCategory.Category.FOOD).performClick()
        idle(300)
        ime.launchEmojiSearch()
        abc()
        idle(40_000)
        open()
        assertEquals(string(R.string.emoji_heading_food), headings.first())
    }

    @Test fun `a new first row is in sight for who is back at once`() {
        field("")
        show(); open()
        assertEquals(string(R.string.emoji_recents_heading), headings.first())
        abc()
        "Geburtstag ".forEach { ime.mKeyboardActionListener.onCodeInput(it.code, -1, -1, false) }
        idle(500)
        assertEquals("Geburtstag ", ShadowInputMethodService.text)
        open()
        assertEquals(string(R.string.emoji_heading_matches), headings.first())
        assertEquals(0, (list.layoutManager as LinearLayoutManager).findFirstCompletelyVisibleItemPosition())
    }

    @Test fun `an emoji that fits and was used lately keeps its skin tones in the first row`() {
        field("danke ")
        show(); open()
        val key = section(0).keyboard!!.sortedKeys.single { it.outputText == "🙏" || it.code == "🙏".codePointAt(0) }
        assertTrue(key.popupKeys!!.size > 1, "${key.popupKeys?.toList()}")
        assertTrue(section(1).keyboard!!.sortedKeys.all { it.popupKeys!!.size == 1 }) // the bin
    }

    @Test fun `waiting emojis survive a cleared cache and a new view, a removed one stays away`() {
        field("")
        show(); open()
        tap(section(0), 3)
        switcher.trimMemory()
        assertEquals(recent[3], RecentEmojis.get().first())
        idle(300)
        tap(section(0), 5)
        val second = ShadowInputMethodService.text.removePrefix(recent[3])
        tab(EmojiCategory.Category.FLAGS).performClick()
        idle(300)
        show(); open() // as after turning the phone
        assertEquals(second, RecentEmojis.get().first())
        assertEquals(EmojiCategory.Category.FLAGS, marked)
        tab(EmojiCategory.Category.RECENTS).performClick()
        idle(300)
        tap(section(0), 0)
        page.onRemoveRecentsKey(section(0).keyboard!!.sortedKeys[0])
        idle(300)
        abc()
        assertFalse(second in RecentEmojis.get())
    }

    @Test fun `resting on the clock before leafing deletes nothing, lifting the finger does`() {
        show(); open()
        val clock = tab(EmojiCategory.Category.RECENTS)
        val x = (clock.left + clock.right) / 2f
        val y = strip.height / 2f
        touch(strip, MotionEvent.ACTION_DOWN, x, y)
        idle(1_000)
        touch(strip, MotionEvent.ACTION_MOVE, x + 3 * clock.width, y)
        touch(strip, MotionEvent.ACTION_UP, x + 3 * clock.width, y)
        idle(100)
        assertEquals(recent, RecentEmojis.get())
        assertEquals(EmojiCategory.Category.NATURE, marked)
        touch(strip, MotionEvent.ACTION_DOWN, x, y)
        idle(1_000)
        assertEquals(recent, RecentEmojis.get())
        touch(strip, MotionEvent.ACTION_UP, x, y)
        idle(100)
        assertEquals(emptyList(), RecentEmojis.get())
    }

    @Test fun `the page is closed with the window`() {
        show(); open()
        tab(EmojiCategory.Category.FOOD).performClick()
        idle(300)
        switcher.onHideWindow()
        idle(12_000)
        open()
        assertEquals(EmojiCategory.Category.RECENTS, marked)
    }

    @Test fun `the overview shows more rows, leaves the field in sight and stays on`() {
        show(); open()
        val flat = page.height
        overview.performClick()
        idle(700)
        assertTrue(page.height > flat * 1.4f, "${page.height} $flat")
        assertTrue(page.height + strip.height <= root.height * 0.62f + 1)
        assertEquals(recent, emojis(section(0))) // all of them
        assertEquals(string(R.string.emoji_overview_less), overview.contentDescription)
        abc()
        assertEquals(flat, root.findViewById<View>(R.id.keyboard_view_wrapper).height)
        idle(20_000)
        open()
        assertTrue(page.height > flat)
        overview.performClick()
        idle(700)
        assertEquals(flat, page.height)
        assertEquals(18, emojis(section(0)).size)
    }

    @Test @Config(qualifiers = "de-w821dp-h369dp-land-520dpi") fun `no overview on a phone lying on its side`() {
        ime.prefs().edit { putBoolean(AgentPreferences.EMOJI_OVERVIEW, true) }
        show(); open()
        assertEquals(View.GONE, overview.visibility)
        assertEquals(0, EmojiOverview.extraHeight(ime))
    }

    @Test fun `a finger along the strip leafs through the categories`() {
        show(); open()
        fun middle(category: EmojiCategory.Category) = tab(category).let { (it.left + it.right) / 2f }
        val y = strip.height / 2f
        touch(strip, MotionEvent.ACTION_DOWN, middle(EmojiCategory.Category.SMILEYS), y)
        val seen = mutableListOf<EmojiCategory.Category>()
        for (category in listOf(EmojiCategory.Category.PEOPLE, EmojiCategory.Category.NATURE, EmojiCategory.Category.FOOD)) {
            touch(strip, MotionEvent.ACTION_MOVE, middle(category), y)
            idle(20)
            seen += marked
        }
        touch(strip, MotionEvent.ACTION_UP, middle(EmojiCategory.Category.FOOD), y)
        idle(400)
        assertEquals(listOf(EmojiCategory.Category.PEOPLE, EmojiCategory.Category.NATURE, EmojiCategory.Category.FOOD), seen)
        assertEquals(string(R.string.emoji_heading_food), headings.first())
        assertEquals(middle(EmojiCategory.Category.FOOD), strip.markerNow, 0.5f)
    }

    @Test fun `the strip follows the scrolling`() {
        show(); open()
        val x = list.width / 2f
        touch(list, MotionEvent.ACTION_DOWN, x, list.height - 10f)
        for (i in 1..20) touch(list, MotionEvent.ACTION_MOVE, x, list.height - 10f - i * list.height / 21f)
        touch(list, MotionEvent.ACTION_CANCEL, x, 10f)
        idle(400)
        assertEquals(EmojiCategory.Category.SMILEYS, marked)
    }

    @Test fun `nothing moves under the finger while the last emojis are in sight`() {
        field("")
        show(); open()
        tap(section(1), 4)
        val typed = ShadowInputMethodService.text
        assertNotEquals("", typed)
        assertEquals(recent.take(18), emojis(section(0)))
        tap(section(0), 3)
        assertEquals(typed + recent[3], ShadowInputMethodService.text)
        assertEquals(View.VISIBLE, page.visibility)
        abc()
        idle(20_000)
        open()
        assertEquals(listOf(recent[3], typed) + (recent - recent[3]).take(16), emojis(section(0)))
    }

    @Test fun `a removed recent emoji lets the next one in`() {
        show(); open()
        page.onRemoveRecentsKey(section(0).keyboard!!.sortedKeys[1])
        idle(300)
        assertFalse(recent[1] in emojis(section(0)))
        assertEquals((recent - recent[1]).take(18), emojis(section(0)))
    }

    @Test fun `the overview keeps an emoji that waits for its place`() {
        field("")
        show(); open()
        tap(section(1), 4)
        overview.performClick()
        idle(700)
        assertEquals(ShadowInputMethodService.text, emojis(section(0)).first())
    }

    @Test fun `the mixer gives the pages back their height in the overview`() {
        show(); open()
        EmojiMixPalette.toggleCurrent()
        idle(300)
        overview.performClick()
        idle(700)
        EmojiMixPalette.toggleCurrent()
        idle(300)
        val withMixerBefore = list.height
        overview.performClick(); idle(700)
        overview.performClick(); idle(700)
        assertEquals(withMixerBefore, list.height)
    }
}
