// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.BlockStrip
import helium314.keyboard.latin.suggestions.FixedBar
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.BarTools
import helium314.keyboard.latin.utils.ToolbarKey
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
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Stage 115c: the strip of the Block look on the real strip view at the size of the reference (1200 px, 3.25 px per dp):
 * the stones of the slots and words, the left key's shapes, the lit circle, a pressed slot beyond its cell, the change between
 * tools and words and the light of a tapped word and of a correction, frame by frame on the shadow clock. Pictures go to
 * build/reports/block-style/. Nothing here has been seen on a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class BlockStripTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val context get() = ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
    private val prefs get() = latinIME.prefs()
    private val palette = BlockStyle.palette(BlockStyle.Look.WEIN)

    private class Harness(val root: FrameLayout, val strip: SuggestionStripView, val grid: ToolGridView)

    @Before fun block() {
        // frames only as the clock is advanced: an animator would otherwise run to its end in the first idle
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME))
        animations(false)
        prefs.edit().clear().commit()
        latinIME.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        FlatPreset(latinIME, BlockStyle.Look.WEIN.theme).apply()
        prefs.edit { putString(AgentPreferences.BAR_TOOLS, BarTools.format(listOf(ToolbarKey.SETTINGS, ToolbarKey.CLIPBOARD, ToolbarKey.UNDO, ToolbarKey.DICTATE))) }
        reload()
    }

    @After fun restoreDefaults() {
        animations(true)
        prefs.edit().clear().commit()
        reload()
    }

    private fun reload() {
        KeyboardIconsSet.needsReload = true
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
        KeyboardIconsSet.instance.loadIcons(context)
    }

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(latinIME.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun build(): Harness {
        val root = FrameLayout(context).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        val container = LayoutInflater.from(context).inflate(R.layout.strip_container, root, false) as ViewGroup
        container.id = R.id.strip_container
        container.findViewById<View>(R.id.emoji_tab_strip).visibility = View.GONE
        container.findViewById<View>(R.id.clipboard_strip_scroll_view).visibility = View.GONE
        val keys = FrameLayout(context).apply { id = R.id.keyboard_view_wrapper }
        keys.addView(MainKeyboardView(context, null).apply { id = R.id.keyboard_view })
        val grid = ToolGridView(context, null).apply { id = R.id.agent_tool_grid }
        root.addView(container); root.addView(keys); root.addView(grid)
        val strip = container.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
        strip.setListener(object : SuggestionStripView.Listener {
            override fun pickSuggestionManually(word: SuggestedWordInfo?) = Unit
            override fun onCodeInput(primaryCode: Int, x: Int, y: Int, isKeyRepeat: Boolean) = Unit
            override fun removeSuggestion(word: String?) = Unit
            override fun removeExternalSuggestions() = Unit
            override fun onSwipeDownOnToolbar() = Unit
        }, root)
        return Harness(root, strip, grid).also { layout(it) }
    }

    private fun layout(h: Harness) {
        h.root.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(STRIP + KEYBOARD, View.MeasureSpec.EXACTLY))
        h.root.layout(0, 0, WIDTH, STRIP + KEYBOARD)
    }

    private fun draw(h: Harness, name: String? = null): Bitmap {
        layout(h)
        // not in a window: the words do not get the pre-draw pass that scrolls their centred single line into view
        wordViews(h).forEach { it.viewTreeObserver.dispatchOnPreDraw() }
        val picture = Bitmap.createBitmap(WIDTH, STRIP, Bitmap.Config.ARGB_8888)
        Canvas(picture).apply { drawColor(palette.ground); h.strip.draw(this) }
        if (name != null) File("build/reports/block-style").apply { mkdirs() }.resolve(name).outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return picture
    }

    private fun near(a: Int, b: Int, tolerance: Int = 6) =
        abs(Color.red(a) - Color.red(b)) <= tolerance && abs(Color.green(a) - Color.green(b)) <= tolerance && abs(Color.blue(a) - Color.blue(b)) <= tolerance

    private fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

    private fun View.leftIn(root: View): Int = generateSequence(this) { it.parent as? View }.takeWhile { it !== root }.sumOf { it.left }
    private fun View.topIn(root: View): Int = generateSequence(this) { it.parent as? View }.takeWhile { it !== root }.sumOf { it.top }

    private fun leftKey(h: Harness) = h.strip.findViewById<ImageButton>(R.id.suggestions_strip_toolbar_key)
    private fun slots(h: Harness) = FixedBar.slots(h.strip.findViewById(R.id.toolbar))
    private fun endCircle(h: Harness): ImageButton? = h.strip.findViewById(R.id.agent_bar_end_circle)
    private fun wordViews(h: Harness) = h.strip.findViewById<ViewGroup>(R.id.suggestions_strip).let { s -> (0 until s.childCount).map { s.getChildAt(it) }.filterIsInstance<TextView>() }

    private fun words(vararg word: String) = SuggestedWords(ArrayList(word.map { SuggestedWordInfo(it, "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0) }),
        null, null, false, false, false, SuggestedWords.INPUT_STYLE_PREDICTION, SuggestedWords.NOT_A_SEQUENCE_NUMBER)

    /** The list while a word is typed: the typed word, the best word (which the next space puts in if [correct]) and one more. */
    private fun correction(typed: String, best: String, other: String, correct: Boolean = true): SuggestedWords {
        val own = SuggestedWordInfo(typed, "", SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_TYPED, null, 0, 0)
        val list = arrayListOf(own) + listOf(best, typed, other).map { SuggestedWordInfo(it, "", 100, SuggestedWordInfo.KIND_CORRECTION, null, 0, 0) }
        return SuggestedWords(ArrayList(list), null, own, false, correct, false, SuggestedWords.INPUT_STYLE_TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
    }

    private fun dp(value: Float) = value * 3.25f
    private fun unit(value: Float) = BlockStrip.px(latinIME, value)

    /** A point of [view] in the strip's picture, [dx] and [dy] from its centre. */
    private fun at(picture: Bitmap, h: Harness, view: View, dx: Float, dy: Float = 0f) =
        picture.getPixel((view.leftIn(h.strip) + view.width / 2f + dx).toInt(), (view.topIn(h.strip) + view.height / 2f + dy).toInt())

    /** Lets [ms] pass on the main looper frame by frame: animators get their frames, the drawables read the clock. */
    private fun advance(ms: Long) {
        var left = ms
        while (left > 0) {
            val step = minOf(left, FRAME)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step))
            left -= step
        }
    }

    @Test fun theToolsAreIconsBetweenALeftStoneAndALitCircle() {
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        val picture = draw(h, "strip-tools.png")
        val left = leftKey(h)
        assertTrue(left.background is BlockStrip.Stone)
        assertTrue(left.drawable is BlockStrip.MorphIcon)
        assertEquals(BlockStrip.Shape.GRID, (left.drawable as BlockStrip.MorphIcon).shape)
        // the left stone: 36 units round; inside it but beside the icon (22 units) the stone colour
        assertEquals(hex(palette.key), hex(at(picture, h, left, unit(14.5f))))
        assertEquals(hex(palette.ground), hex(at(picture, h, left, unit(19f))), "the stone is round, outside it the ground")
        // a tool in the middle has no stone at rest
        val settings = slots(h).first { it.tag == ToolbarKey.SETTINGS }
        assertEquals(hex(palette.ground), hex(at(picture, h, settings, unit(14.5f))))
        // the lit circle at the end with its icon in the colour on light
        val mic = slots(h).last()
        assertEquals(ToolbarKey.DICTATE, mic.tag)
        assertTrue(FixedBar.isCircle(mic))
        assertEquals(hex(palette.lit), hex(at(picture, h, mic, unit(14.5f))))
        var onLit = 0
        val cx = mic.leftIn(h.strip) + mic.width / 2; val cy = mic.topIn(h.strip) + mic.height / 2
        for (x in cx - 20..cx + 20) for (y in cy - 20..cy + 20) if (near(picture.getPixel(x, y), palette.onLit, 20)) onLit++
        assertTrue(onLit > 30, "the microphone is drawn in the colour on light ($onLit pixels)")
    }

    @Test fun aPressedSlotGetsAWideStoneBeyondItsCell() {
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        val clipboard = slots(h).first { it.tag == ToolbarKey.CLIPBOARD }
        clipboard.isPressed = true
        val picture = draw(h, "strip-pressed.png")
        // 46 units wide: 4.5 units beyond each side of the 34 dp cell; the parents do not clip it
        val beyond = clipboard.width / 2f + unit(2.5f)
        assertEquals(hex(palette.pressed), hex(at(picture, h, clipboard, -beyond)))
        assertEquals(hex(palette.pressed), hex(at(picture, h, clipboard, beyond)))
        assertEquals(hex(palette.ground), hex(at(picture, h, clipboard, unit(24f))), "and not further")
        // the circle turns white under the finger
        val mic = slots(h).last()
        mic.isPressed = true
        assertEquals(hex(Color.WHITE), hex(at(draw(h), h, mic, mic.width / 2f + unit(2f))))
    }

    @Test fun theMiddleWordIsStrongWithoutAStoneWhileNothingIsCorrected() {
        val h = build()
        h.strip.setSuggestions(words("hallo", "Hallöchen", "halle"), false)
        val picture = draw(h, "strip-words.png")
        val shown = wordViews(h).filter { !it.text.isNullOrEmpty() }
        assertEquals(3, shown.size)
        // stage 129: no stone under any word, the middle one only strong
        for (word in shown) assertEquals(hex(palette.ground), hex(at(picture, h, word, -word.width / 2f + unit(8f))), word.text.toString())
        assertEquals(BlockStyle.strongTypeface(), shown[1].typeface)
        assertEquals(BlockStyle.textTypeface(), shown[0].typeface)
        // under the finger it has one
        shown[1].isPressed = true
        assertEquals(hex(palette.pressed), hex(at(draw(h), h, shown[1], -shown[1].width / 2f + unit(8f))))
    }

    @Test fun theStoneOfACorrectionGrowsOutOfTheMiddleAndGoesAgain() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(correction("vieleicht", "vielleicht", "viel", correct = false), false)
        advance(600)
        layout(h)
        val middle = wordViews(h)[1]
        val stone = middle.background as BlockStrip.Stone
        assertFalse(stone.open)
        h.strip.setSuggestions(correction("vieleicht", "vielleicht", "viel"), false)
        assertTrue(middle === wordViews(h)[1] && middle.background === stone, "the same stone, so that it can move")
        assertTrue(stone.open)
        assertEquals(0, Color.alpha(stone.color), "it starts from nothing")
        advance(60)
        val alpha = Color.alpha(stone.color)
        assertTrue(alpha in 1..254, "on its way ($alpha)")
        advance(400)
        assertEquals(hex(palette.key), hex(at(draw(h), h, middle, -middle.width / 2f + unit(3f))))
        h.strip.setSuggestions(correction("vielleicht", "vielleicht", "viel", correct = false), false)
        assertFalse(stone.open)
        advance(400)
        assertEquals(hex(palette.ground), hex(at(draw(h), h, middle, -middle.width / 2f + unit(3f))))
    }

    @Test fun theStoneFollowsTheSettingOfTheHighlight() {
        prefs.edit().putBoolean(AgentPreferences.REACTIVE_STRIP_HIGHLIGHT, false).commit()
        reload()
        val h = build()
        h.strip.setSuggestions(correction("vieleicht", "vielleicht", "viel"), false)
        assertFalse((wordViews(h)[1].background as BlockStrip.Stone).open)
    }

    @Test fun aComingCorrectionStandsOnAStoneInTheMiddle() {
        val h = build()
        h.strip.setSuggestions(correction("hsllo", "Hallöchen", "halle"), false)
        val picture = draw(h, "strip-correction.png")
        val shown = wordViews(h).filter { !it.text.isNullOrEmpty() }
        assertEquals(3, shown.size)
        val middle = shown[1]
        assertTrue(middle.background is BlockStrip.Stone)
        // the stone of the middle word reaches nearly to the sides of its slot and is 34 units high
        assertEquals(hex(palette.key), hex(at(picture, h, middle, -middle.width / 2f + unit(3f))))
        assertEquals(hex(palette.ground), hex(at(picture, h, middle, -middle.width / 2f + unit(0.2f))))
        assertEquals(hex(palette.key), hex(at(picture, h, middle, unit(30f), unit(16f))))
        assertEquals(hex(palette.ground), hex(at(picture, h, middle, unit(30f), unit(18.5f))))
        var ink = 0
        for (x in 0 until middle.width) if (near(at(picture, h, middle, x - middle.width / 2f, 0f), palette.ink, 30)) ink++
        assertTrue(ink > 10, "the middle word is written on its stone ($ink pixels)")
        // the words beside it have none
        assertEquals(hex(palette.ground), hex(at(picture, h, shown[0], -shown[0].width / 2f + unit(8f))))
        assertEquals(BlockStyle.strongTypeface(), middle.typeface)
        assertEquals(BlockStyle.textTypeface(), shown[0].typeface)
        // the left key shows the chevron
        assertEquals(BlockStrip.Shape.BACK, (leftKey(h).drawable as BlockStrip.MorphIcon).shape)
        // a pressed word gets the pressed stone
        shown[0].isPressed = true
        assertEquals(hex(palette.pressed), hex(at(draw(h), h, shown[0], -shown[0].width / 2f + unit(8f))))
    }

    @Test fun theLeftKeyIsLitAndCrossedWhileTheGridIsOpenAndTheFlatLookIsUntouched() {
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        val left = leftKey(h)
        assertTrue(left.performClick())
        assertTrue(h.grid.isOpen)
        assertEquals(BlockStrip.Shape.CLOSE, (left.drawable as BlockStrip.MorphIcon).shape)
        val picture = draw(h, "strip-open.png")
        assertEquals(hex(palette.lit), hex(at(picture, h, left, unit(14.5f))))
        // nearly square: the corner of 11 units is lit, where a circle would show the ground
        assertEquals(hex(palette.lit), hex(at(picture, h, left, unit(13f), unit(13f))))
        assertTrue(left.performClick())
        assertEquals(BlockStrip.Shape.GRID, (left.drawable as BlockStrip.MorphIcon).shape)

        // the Flat look keeps its strip: no stones, the grey circle
        prefs.edit().clear().commit()
        FlatPreset(latinIME, KeyboardTheme.THEME_FLAT_BLACK).apply()
        reload()
        val flat = build()
        flat.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        assertFalse(leftKey(flat).background is BlockStrip.Stone)
        assertFalse(leftKey(flat).drawable is BlockStrip.MorphIcon)
        assertTrue(slots(flat).none { it.background is BlockStrip.Stone })
    }

    @Test fun theFourSquaresMoveIntoTheCrossOnTheSpring() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        advance(400) // the tools in place
        val icon = leftKey(h).drawable as BlockStrip.MorphIcon
        val left = leftKey(h)
        fun inkAt(picture: Bitmap, dx: Float, dy: Float) = near(at(picture, h, left, dx, dy), palette.ink, 40)
        // the grid: ink in the middle of a square, none on the diagonal between them
        val square = unit(22f) / 24f * 4.8f
        var picture = draw(h, "morph-0.png")
        assertTrue(inkAt(picture, -square, -square))
        assertFalse(inkAt(picture, 0f, 0f))
        assertTrue(left.performClick())
        assertTrue(icon.moving)
        advance(BlockStrip.MORPH + 20)
        assertFalse(icon.moving)
        picture = draw(h, "morph-cross.png")
        // the cross on its lit stone: dark ink on the diagonal near the centre
        assertTrue(near(at(picture, h, left, unit(1.5f), unit(1.5f)), palette.onLit, 40), "the cross meets in the middle")
        assertFalse(near(at(picture, h, left, 0f, -square), palette.onLit, 40), "between the arms there is no ink")
    }

    @Test fun theToolsShrinkAwayAndTheWordsComeUpOneAfterTheOther() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        advance(400)
        layout(h)
        val settings = slots(h).first { it.tag == ToolbarKey.SETTINGS }
        val before = draw(h)
        /** The pixels of the settings slot, and how many of them are its icon. */
        fun settingsArea(picture: Bitmap): IntArray {
            val x0 = settings.leftIn(h.strip); val y0 = settings.topIn(h.strip)
            return IntArray(settings.width * settings.height) { picture.getPixel(x0 + it % settings.width, y0 + it / settings.width) }
        }
        val settingsBefore = settingsArea(before)
        assertTrue(settingsBefore.count { near(it, palette.ink, 30) } > 100, "the gear is there to be pictured")
        h.strip.setSuggestions(words("hallo", "Hallöchen", "halle"), false)
        val shown = wordViews(h).filter { !it.text.isNullOrEmpty() }
        // at once: the words are below and see-through, the tools still stand as pictures above
        assertTrue(shown.all { it.translationY > 0f && it.transitionAlpha < 0.05f })
        var picture = draw(h, "switch-0.png")
        fun differing(area: IntArray) = area.indices.count { !near(area[it], settingsBefore[it], 6) }
        assertEquals(0, differing(settingsArea(picture)), "the picture of the tool stands where the tool was")
        // this bar has no circle beside the words (stage 99 is off here): the microphone goes with the tools
        val mic = slots(h).last()
        assertTrue(endCircle(h)?.visibility != View.VISIBLE)
        assertEquals(hex(palette.lit), hex(picture.getPixel(mic.leftIn(h.strip) + mic.width / 2 + unit(14.5f).toInt(), mic.topIn(h.strip) + mic.height / 2)))
        advance(80)
        // the first word is on its way up, the last one has hardly started
        assertTrue(shown[0].translationY < unit(BlockStrip.WORD_RISE) && shown[0].transitionAlpha > 0.3f)
        assertTrue(shown[2].transitionAlpha < shown[0].transitionAlpha)
        advance(400)
        assertTrue(shown.all { it.translationY == 0f && it.transitionAlpha == 1f })
        picture = draw(h, "switch-end.png")
        assertTrue(differing(settingsArea(picture)) > 100, "the picture of the tool is gone")

        // back to the tools: they spring in from small (while the user writes, the bar holds the words a moment first)
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        var waited = 0L
        while (h.strip.findViewById<View>(R.id.toolbar_container).visibility != View.VISIBLE && waited < 2000) { advance(FRAME); waited += FRAME }
        val tools = slots(h).dropLast(1)
        assertTrue(tools.all { it.scaleX < 0.7f && it.transitionAlpha < 0.2f }, tools.joinToString { "${it.scaleX}/${it.transitionAlpha}" })
        advance(300)
        assertTrue(tools.all { it.scaleX == 1f && it.transitionAlpha == 1f })
    }

    /** The words of the strip as they are drawn: the strip's own pre-draw step starts their movement (this view is in no window). */
    private fun shown(h: Harness): List<TextView> {
        layout(h)
        h.strip.findViewById<View>(R.id.suggestions_strip).viewTreeObserver.dispatchOnPreDraw()
        return wordViews(h).filter { !it.text.isNullOrEmpty() }
    }
    private fun centre(view: View) = view.left + view.width / 2f

    /** Stage 131: "schreiben", picked in the middle, glides to the left; the next words come up beside it one after the other. */
    @Test fun aWordThatStaysGlidesToItsNewPlace() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(correction("schrei", "schreiben", "schreibe", correct = false), false)
        advance(500)
        val old = shown(h).first { it.text.toString() == "schreiben" }.let(::centre)
        h.strip.setSuggestions(CurrentWordShown.besidePredictions(words("können", "kann"), "schreiben"), false)
        val words = shown(h)
        val picked = words.first { it.text.toString() == "schreiben" }
        assertTrue(old - centre(picked) > unit(60f), "it was in the middle and is on the left now")
        assertEquals(old, centre(picked) + picked.translationX, 1f, "the first frame draws it where it was")
        assertEquals(1f, picked.transitionAlpha)
        val next = words.filter { it !== picked }
        assertTrue(next.all { it.translationY > 0f && it.transitionAlpha < 0.05f })
        draw(h, "flow-0.png")
        advance(64)
        draw(h, "flow-64.png")
        assertTrue(picked.translationX > 0f && picked.translationX < old - centre(picked))
        assertTrue(next.all { it.transitionAlpha == 0f }, "the next words wait until it is past")
        // the strip is set twice for one tap: the same words go on where they are
        h.strip.setSuggestions(CurrentWordShown.besidePredictions(words("können", "kann"), "schreiben"), false)
        shown(h)
        assertTrue(picked.translationX > 0f && next.all { it.transitionAlpha == 0f })
        advance(64)
        draw(h, "flow-128.png")
        assertTrue(next[0].transitionAlpha > next[1].transitionAlpha, "one after the other")
        advance(336)
        draw(h, "flow-end.png")
        assertTrue(words.all { it.translationX == 0f && it.translationY == 0f && it.transitionAlpha == 1f })
    }

    /** While a word is typed: the typed word stands still, only what is new comes up a short way, readable from the first frame. */
    @Test fun theTypedWordStandsStillWhileItGrows() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(correction("Hau", "Haus", "Haut", correct = false), false)
        advance(500)
        shown(h)
        h.strip.setSuggestions(correction("Haus", "Hause", "Hauses", correct = false), false)
        val words = shown(h)
        val typed = words.first { it.text.toString() == "Haus" }
        assertEquals(0f, typed.translationX); assertEquals(0f, typed.translationY); assertEquals(1f, typed.transitionAlpha)
        val fresh = words.first { it.text.toString() == "Hauses" }
        assertTrue(fresh.translationY > 0f && fresh.translationY <= unit(4f) && fresh.transitionAlpha > 0.3f, "${fresh.translationY} ${fresh.transitionAlpha}")
        // the next key before the end: everything is at rest at once
        h.strip.setSuggestions(correction("Hausb", "Hausboot", "Hausbau", correct = false), false)
        assertTrue(words.all { it.translationX == 0f && it.translationY == 0f && it.transitionAlpha == 1f })
        shown(h)
        advance(300)
        assertTrue(wordViews(h).all { it.translationY == 0f && it.transitionAlpha == 1f })
    }

    /**
     * Review of stage 131: Android looks for the touched view where it is drawn. A tap on the way acts at the final places, as if nothing
     * moved: the word that is passing by is not put in instead.
     */
    @Test fun aTapWhileWordsMoveHitsTheWordAtItsFinalPlace() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(correction("schrei", "schreiben", "schreibe", correct = false), false)
        advance(500)
        shown(h)
        h.strip.setSuggestions(CurrentWordShown.besidePredictions(words("können", "kann"), "schreiben"), false)
        shown(h)
        advance(48)
        val words = wordViews(h).filter { !it.text.isNullOrEmpty() }
        val (moving, still) = words.first { it.text.toString() == "schreiben" } to words.first { it.text.toString() == "können" }
        assertTrue(moving.translationX > still.left - moving.left - moving.width / 2f, "it still covers the place of its neighbour")
        press(h, still.leftIn(h.strip) + still.width / 2f, still.topIn(h.strip) + still.height / 2f)
        assertTrue(still.isPressed && !moving.isPressed)
        assertTrue(words.all { it.translationX == 0f && it.translationY == 0f && it.transitionAlpha == 1f })

        // the same for the tools while they spring back in: the edge of a slot already belongs to it
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        var waited = 0L
        while (h.strip.findViewById<View>(R.id.toolbar_container).visibility != View.VISIBLE && waited < 2000) { advance(FRAME); waited += FRAME }
        val tool = slots(h).first()
        assertTrue(tool.scaleX < 0.8f)
        press(h, tool.leftIn(h.strip) + unit(1f), tool.topIn(h.strip) + tool.height / 2f)
        assertTrue(slots(h).all { it.scaleX == 1f && it.transitionAlpha == 1f })
    }

    private fun press(h: Harness, x: Float, y: Float) {
        val now = android.os.SystemClock.uptimeMillis()
        val event = android.view.MotionEvent.obtain(now, now, android.view.MotionEvent.ACTION_DOWN, x, y, 0)
        h.strip.dispatchTouchEvent(event) // in this test's window the keys lie over the strip
        event.recycle()
    }

    /** The first letter after next-word suggestions: what is typed stands there at once, only the suggestions around it come up. */
    @Test fun theFirstLetterOfAWordStandsAtOnce() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(words("und", "ist", "war"), false)
        advance(500)
        shown(h)
        h.strip.setSuggestions(correction("H", "Haus", "Hof", correct = false), false)
        val words = shown(h)
        val typed = words.first { it.text.toString() == "H" }
        assertEquals(0f, typed.translationY); assertEquals(1f, typed.transitionAlpha)
        assertTrue(words.first { it.text.toString() == "Hof" }.translationY > 0f)
    }

    /** Two changes before one drawing: the movement starts from the words that were seen, not from the ones in between. */
    @Test fun wordsThatWereNeverDrawnAreNoStart() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(correction("schrei", "schreiben", "schreibe", correct = false), false)
        advance(500)
        val old = shown(h).first { it.text.toString() == "schreiben" }.let(::centre)
        h.strip.setSuggestions(words("eins", "zwei", "drei"), false)
        h.strip.setSuggestions(CurrentWordShown.besidePredictions(words("können", "kann"), "schreiben"), false)
        val picked = shown(h).first { it.text.toString() == "schreiben" }
        assertEquals(old, centre(picked) + picked.translationX, 1f)
    }

    @Test fun withoutSystemAnimationsNoWordMoves() {
        val h = build()
        h.strip.setSuggestions(correction("schrei", "schreiben", "schreibe", correct = false), false)
        shown(h)
        h.strip.setSuggestions(CurrentWordShown.besidePredictions(words("können", "kann"), "schreiben"), false)
        assertTrue(shown(h).all { it.translationX == 0f && it.translationY == 0f && it.transitionAlpha == 1f })
    }

    /** The tools come up row by row from the top; with animations off they stand at once. */
    @Test fun theToolGridComesUpRowByRow() {
        fun rows(h: Harness) = h.grid.descendants().filterIsInstance<LinearLayout>().first { it.childCount > 2 && it.getChildAt(1) is LinearLayout }.let { c -> (0 until c.childCount).map(c::getChildAt) }
        animations(true)
        val h = build()
        h.grid.open(STRIP, listOf(ToolbarKey.SETTINGS, ToolbarKey.CLIPBOARD, ToolbarKey.UNDO, ToolbarKey.REDO, ToolbarKey.DICTATE, ToolbarKey.SELECT_ALL).map { ToolGridView.Tool(it) })
        advance(32)
        val rows = rows(h)
        assertTrue(rows.size >= 3)
        assertTrue(rows.first().alpha > rows.last().alpha && rows.last().translationY > 0f)
        advance(600)
        assertTrue(rows.all { it.alpha == 1f && it.translationY == 0f })
        animations(false)
        h.grid.close()
        h.grid.open(STRIP, listOf(ToolbarKey.SETTINGS, ToolbarKey.CLIPBOARD, ToolbarKey.UNDO, ToolbarKey.REDO).map { ToolGridView.Tool(it) })
        assertTrue(rows(h).all { it.alpha == 1f && it.translationY == 0f })
    }

    private fun View.descendants(): List<View> = listOf(this) + ((this as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { g.getChildAt(it).descendants() } } ?: emptyList())

    /** Review of build 62: the strip is updated after nearly every key; the stones and the left key's icon stay the same objects. */
    @Test fun anotherUpdateOfTheStripKeepsStonesAndIcon() {
        val h = build()
        h.strip.setSuggestions(words("Haus", "Hause", "Hauses"), false)
        layout(h)
        val stones = wordViews(h).map { it.background }
        assertEquals(3, stones.size)
        assertTrue(stones.all { it is BlockStrip.Stone })
        val key = leftKey(h)
        val icon = key.drawable
        assertTrue(icon is BlockStrip.MorphIcon)
        var others = 0
        val watched = object : android.graphics.drawable.Drawable.Callback {
            override fun invalidateDrawable(who: android.graphics.drawable.Drawable) = Unit
            override fun scheduleDrawable(who: android.graphics.drawable.Drawable, what: Runnable, time: Long) = Unit
            override fun unscheduleDrawable(who: android.graphics.drawable.Drawable, what: Runnable) { others++ }
        }
        icon.callback = watched // ImageView lets go of its drawable through this callback when another one takes its place
        h.strip.setSuggestions(words("Hausb", "Hausbau", "Hausboot"), false)
        layout(h)
        wordViews(h).forEachIndexed { i, word -> assertTrue(stones[i] === word.background, "stone $i") }
        assertTrue(key.drawable === icon)
        assertTrue(icon.callback === watched, "the icon was taken off and put back")
        assertEquals(0, others)
    }

    /** Review of build 62: with another key style the keys are not stones, so the strip is not in the Block look either. */
    @Test fun blockColoursInAnotherKeyStyleAreNotTheBlockLook() {
        prefs.edit { putString(Settings.PREF_THEME_STYLE, helium314.keyboard.keyboard.KeyboardTheme.STYLE_ROUNDED) }
        reload()
        assertEquals(null, BlockStrip.palette())
        assertFalse(BlockStyle.isActive(Settings.getValues().mColors))
        prefs.edit { putString(Settings.PREF_THEME_STYLE, helium314.keyboard.keyboard.KeyboardTheme.STYLE_FLAT) }
        reload()
        assertEquals(palette, BlockStrip.palette())
    }

    @Test fun hidingTheKeyboardHalfWayLeavesEverythingAtRest() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        advance(400)
        layout(h)
        h.strip.setSuggestions(words("hallo", "Hallöchen", "halle"), false)
        advance(48)
        h.strip.onKeyboardHidden()
        assertTrue(wordViews(h).all { it.translationY == 0f && it.transitionAlpha == 1f })
        assertTrue(slots(h).all { it.scaleX == 1f && it.transitionAlpha == 1f })
        advance(400)
        assertTrue(slots(h).all { it.scaleX == 1f && it.transitionAlpha == 1f }, "nothing starts again")
    }

    @Test fun aLongWordIsMeasuredInTheFaceItIsWrittenIn() {
        val h = build()
        // the word strip gets its width at its first layout (it is hidden while the tools show)
        h.strip.setSuggestions(words("ab", "cd", "ef"), false)
        layout(h)
        val side = wordViews(h).first { it.text.toString() == "cd" }
        val room = side.width - side.paddingLeft - side.paddingRight
        // a word a little too wide for the slot in the system face: the strip squeezes it instead of shortening it
        val system = android.text.TextPaint(side.paint).apply { typeface = android.graphics.Typeface.DEFAULT; textScaleX = 1f }
        val block = android.text.TextPaint(side.paint).apply { typeface = BlockStyle.textTypeface(); textScaleX = 1f }
        val word = generateSequence("Wo") { it + "rt" }.first { system.measureText(it) > room * 1.08f }
        assertTrue(system.measureText(word) < room / 0.75f, "squeezed, not shortened")
        assertTrue(block.measureText(word) > system.measureText(word) * 1.02f, "the Block face is wider: else this test says nothing")
        h.strip.setSuggestions(words("ab", word, "cd"), false)
        layout(h)
        val shown = wordViews(h).first { it.text.toString() == word }
        assertEquals(BlockStyle.textTypeface(), shown.typeface)
        val drawn = shown.paint.measureText(word) // the paint carries the text scale x the strip chose
        assertTrue(drawn <= room + 1, "the word fits its slot: $drawn of $room (scale ${shown.textScaleX})")
        // the middle word is written and measured strong
        h.strip.setSuggestions(words(word + "rtrt", "ab", "cd"), false)
        layout(h)
        val middle = wordViews(h).first { it.typeface == BlockStyle.strongTypeface() }
        val middleRoom = middle.width - middle.paddingLeft - middle.paddingRight
        assertTrue(middle.paint.measureText(middle.text, 0, middle.text.length) <= middleRoom + 1)
    }

    @Test fun nothingMovesWithAnimationsOff() {
        val h = build()
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        layout(h)
        h.strip.setSuggestions(words("hallo", "Hallöchen", "halle"), false)
        assertTrue(wordViews(h).all { it.translationY == 0f && it.transitionAlpha == 1f })
        h.strip.setSuggestions(SuggestedWords.getEmptyInstance(), false)
        assertTrue(slots(h).all { it.scaleX == 1f && it.transitionAlpha == 1f })
        assertFalse((leftKey(h).drawable as BlockStrip.MorphIcon).moving)
        // no light on a tapped word, none on a correction
        h.strip.setSuggestions(words("hallo", "Hallöchen", "halle"), false)
        draw(h)
        val word = wordViews(h).filter { !it.text.isNullOrEmpty() }[0]
        assertTrue(word.performClick())
        val picture = draw(h)
        var lit = 0
        for (x in 0 until WIDTH) for (y in 0 until STRIP) if (near(picture.getPixel(x, y), palette.lit, 4)) lit++
        assertEquals(0, lit, "nothing lit on the words")
        val row = KeyboardCommands.rowFor(h.strip, listOf(KeyboardCommands.Chip("↩ hallp", kind = KeyboardCommands.Chip.Kind.MUTED) {}))
        val chip = chipOf(row)
        val rest = chip.currentTextColor
        BlockStrip.flashCorrection(row, palette, KeyboardCommands.chipFill(muted = true))
        assertEquals(1f, chip.scaleX)
        assertEquals(rest, chip.currentTextColor)
    }

    private fun chipOf(row: View): TextView =
        generateSequence(listOf(row)) { level -> level.flatMap { v -> if (v is ViewGroup) (0 until v.childCount).map(v::getChildAt) else emptyList() }.takeIf { it.isNotEmpty() } }
            .flatten().filterIsInstance<TextView>().first()

    @Test fun aTappedWordLightsUpWhereItWas() {
        animations(true)
        val h = build()
        h.strip.setSuggestions(words("hallo", "Hallöchen", "halle"), false)
        advance(400)
        val word = wordViews(h).filter { !it.text.isNullOrEmpty() }[0]
        assertEquals(hex(palette.ground), hex(draw(h).getPixel(word.leftIn(h.strip) + 20, word.topIn(h.strip) + word.height / 2)))
        val x = word.leftIn(h.strip) + unit(6f)
        val y = word.topIn(h.strip) + word.height / 2f
        assertTrue(word.performClick())
        // the next words take the slot at once; the light stays over it
        h.strip.setSuggestions(words("du", "ich", "wir"), false)
        assertEquals(hex(palette.lit), hex(draw(h, "tap-0.png").getPixel(x.toInt(), y.toInt())))
        advance(BlockStrip.TAP_FLASH + 40)
        assertEquals(hex(palette.ground), hex(draw(h, "tap-end.png").getPixel(x.toInt(), y.toInt())))
    }

    @Test fun theChipOfACorrectionLightsUpOnceAsItAppears() {
        animations(true)
        val h = build()
        val strip = h.strip
        val row = KeyboardCommands.rowFor(strip, listOf(KeyboardCommands.Chip("↩ hallp", kind = KeyboardCommands.Chip.Kind.MUTED) {}))
        val chip = chipOf(row)
        val rest = chip.currentTextColor
        val restFill = KeyboardCommands.chipFill(muted = true)
        fun fill() = (chip.background as android.graphics.drawable.GradientDrawable).color!!.defaultColor
        assertEquals(hex(palette.ink), hex(rest), "a chip of the Block look is written in its ink")
        BlockStrip.flashCorrection(row, palette, restFill)
        assertEquals(BlockStrip.CORRECTION_SCALE, chip.scaleX)
        assertEquals(hex(palette.onLit), hex(chip.currentTextColor))
        assertEquals(hex(palette.lit), hex(fill()))
        advance(200)
        // the same row shown again for the next correction half way: the first flash ends at rest, the next starts from there
        BlockStrip.flashCorrection(row, palette, restFill)
        advance(BlockStrip.CORRECTION_FLASH + 40)
        assertEquals(1f, chip.scaleX)
        assertEquals(rest, chip.currentTextColor)
        assertEquals(restFill, fill())
    }

    private companion object {
        const val WIDTH = 1200
        const val STRIP = 130
        const val KEYBOARD = 793
        const val FRAME = 16L
    }
}
