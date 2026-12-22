// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.View
import android.view.inputmethod.EditorInfo
import dev.agentkeyboard.core.rail.RailLevel
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardMode
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.UniqueKeysCache
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.LanguageOnSpacebarUtils
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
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
import kotlin.test.assertTrue

/**
 * Stage 133: the rail of a swipe on the real keyboard view in the Block look, driven by [SwipeRailControl] over a small text, and
 * checked on the pixels. The pictures are written to build/reports/block-rail/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class BlockRailTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val prefs get() = latinIME.prefs()
    private val palette = BlockStyle.palette(BlockStyle.Look.WEIN)
    private val unit = WIDTH / BlockStyle.UNIT_WIDTH

    @Before fun applyPreset() {
        animations(false)
        prefs.edit().clear().commit()
        latinIME.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        FlatPreset(latinIME, BlockStyle.Look.WEIN.theme).apply()
        KeyboardIconsSet.needsReload = true
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
    }

    /** The settings singleton outlives a test; later tests must not inherit the Block look. */
    @After fun restoreDefaults() {
        animations(true)
        prefs.edit().clear().commit()
        KeyboardIconsSet.needsReload = true
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
    }

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(latinIME.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    /** [ms] go by with a frame every 16 ms, as on a phone: some movements begin with the frame that shows them first. */
    private fun play(view: MainKeyboardView, ms: Long) {
        for (i in 1..ms / 16) { advance(16); draw(view) }
        if (ms % 16 > 0) advance(ms % 16)
    }

    /** A text field and one finger on [view]: what the key listener does with a swipe, without its letters. */
    private inner class Finger(val view: MainKeyboardView, private var text: String = "Die Kokosmilch kommt am Ende dazu. Danach kochen wir Linsen mit Reis") : SwipeRailControl.Host {
        val control = SwipeRailControl(this)
        var from = text.length
        var to = text.length
        var letters = 0
        val felt = ArrayList<SwipeRailControl.Feel>()
        private var downX = 0f
        private var downY = 0f
        private var code = 0
        val keyboard: Keyboard get() = view.keyboard!!
        fun key(code: Int): Key = keyboard.sortedKeys.first { it.code == code }

        override val stage get() = view.blockPainter!!.rail
        override val selectionStart get() = from
        override val selectionEnd get() = to
        override fun textBefore(n: Int) = text.substring(0, from).takeLast(n)
        override fun marked() = text.substring(from, to)
        override fun select(start: Int, end: Int) { from = start; to = end }
        override val live get() = true
        override fun letters(n: Int): Boolean { letters += n; return true }
        override fun lines(n: Int) = true
        override fun settle() = false
        override fun feel(what: SwipeRailControl.Feel) { felt += what }

        fun down(code: Int, animated: Boolean = false) {
            this.code = code
            val k = key(code)
            downX = k.x + k.width / 2f; downY = k.y + k.height / 2f
            view.blockPainter!!.touchAt(0, downX, downY)
            view.onKeyPressed(k, animated)
        }
        fun words() = control.words(text.substring(0, from), text.substring(from, to), text.substring(to), true)
        /** To ([x], [y]) units of the design from the top left corner, in steps of 16 ms. */
        fun to(x: Float, y: Float, steps: Int = 1) {
            val (sx, sy) = stage!!.finger(0)!!.let { it.x to it.y }
            for (i in 1..steps) {
                val px = sx + (x * unit - sx) * i / steps
                val py = sy + (y * unit - sy) * i / steps
                view.blockPainter!!.touchAt(0, px, py)
                if (control.fanPointer == 0) control.fanMoved()
                else {
                    if (!control.isOpen) { words(); control.begin(0, code, (px - downX).toInt(), (py - downY).toInt(), true, true, false) }
                    control.move(px - downX, py - downY)
                }
                play(view, 16)
            }
        }
        fun hold(gestures: SpaceGestureSettings) = control.openFan(0, gestures)
        fun up(animated: Boolean = false) {
            view.blockPainter!!.touchEnded(0)
            control.end(0)
            view.onKeyReleased(key(code), animated)
        }
    }

    private fun hex(color: Int) = String.format("#%06X", color and 0xFFFFFF)
    private fun Bitmap.at(x: Float, y: Float) = hex(getPixel((x * unit).toInt().coerceIn(0, width - 1), (y * unit).toInt().coerceIn(0, height - 1)))
    private fun Bitmap.count(colour: Int, from: Float = 0f, to: Float = height / unit, left: Float = 0f, right: Float = width / unit): Int {
        var n = 0
        for (y in (from * unit).toInt().coerceAtLeast(0) until (to * unit).toInt().coerceAtMost(height))
            for (x in (left * unit).toInt().coerceAtLeast(0) until (right * unit).toInt().coerceAtMost(width)) if (getPixel(x, y) == colour) n++
        return n
    }
    /** Middle of the row of the key with [code], in units of the design. */
    private fun Finger.row(code: Int) = key(code).let { (it.y + it.height / 2f) / unit }
    private val lit = hex(palette.lit)

    @Test fun aSwipeOnDeleteMakesItsRowTheRailAndEverythingFallsBack() {
        animations(true)
        val f = Finger(build())
        val y = f.row(KeyCode.DELETE)
        val rest = draw(f.view)
        f.down(KeyCode.DELETE)
        f.to(330f, y, 3); draw(f.view, "a1-open.png")
        assertTrue(f.control.isOpen)
        play(f.view, 60); draw(f.view, "a2-open.png")
        f.to(200f, y, 20); play(f.view, 400)
        val rail = draw(f.view, "a3-rail.png")
        val l = f.view.blockPainter!!.rail!!.layout(KeyCode.DELETE)!!
        assertEquals(lit, rail.at(200f, y), "the stone lies under the finger")
        assertEquals(hex(palette.pressed), rail.at(300f, l.railTop / unit + 8), "the rail is as wide as the keyboard")
        assertEquals(hex(palette.pressed), rail.at(20f, l.railBottom / unit - 25))
        assertTrue(l.railBottom - l.railTop > f.key(KeyCode.DELETE).height * 1.4f, "and higher than its row")
        assertTrue(rail.count(palette.ink, 0f, l.openTop(3) / unit) > 5000, "the rows above are lower and readable")
        assertTrue(rail.count(palette.ink, l.railBottom / unit) > 500, "so is the row below")
        assertFalse(f.view.blockPainter!!.needsNextFrame(), "a finger that rests costs no frames")
        f.up(animated = true); play(f.view, 60); draw(f.view, "a4-close.png")
        play(f.view, 900)
        assertTrue(rest.sameAs(draw(f.view)), "the keyboard is as before")
        assertFalse(f.view.blockPainter!!.needsNextFrame())
    }

    @Test fun theStoneIsUnderTheFingerInEveryFrameWhileTheRailOpensAndGrows() {
        animations(true)
        val f = Finger(build())
        val y = f.row(Constants.CODE_SPACE)
        f.down(Constants.CODE_SPACE)
        for (i in 1..40) {
            val x = 214f + 2.5f * i
            val up = y - 2f * i
            f.to(x, up)
            if (i > 1) assertEquals(lit, draw(f.view).at(x, up - 6), "frame $i")
        }
    }

    @Test fun theStepsComeOutAboveTheRailAndTheLightFollowsTheFinger() {
        animations(true)
        val f = Finger(build())
        val y = f.row(KeyCode.DELETE)
        val l = f.view.blockPainter!!.rail!!.layout(KeyCode.DELETE)!!
        fun step(level: RailLevel) = (l.stepTop(level) + l.stepHeight / 2) / unit
        f.down(KeyCode.DELETE)
        f.to(200f, y, 10); play(f.view, 400)
        val edges = draw(f.view)
        f.to(200f, l.railTop / unit + 4, 10); play(f.view, 100)
        val peek = draw(f.view, "b1-peek.png")
        val edge = BlockMotion.mix(palette.pressed, palette.lit, 0.22f)
        fun height(p: Bitmap) = (0 until p.height).first { p.getPixel(p.width / 2, it) == edge }
        assertTrue(height(peek) < height(edges) - 5 * unit, "the edges look out before the steps open: ${height(edges)}, ${height(peek)}")
        assertFalse(f.control.isOpen && draw(f.view).at(60f, step(RailLevel.WORD)) == lit)
        f.to(200f, step(RailLevel.WORD), 6); draw(f.view, "b2-steps.png")
        play(f.view, 100); draw(f.view, "b3-steps.png")
        play(f.view, 600)
        val word = draw(f.view, "b4-word.png")
        assertEquals(lit, word.at(350f, step(RailLevel.WORD)))
        assertEquals(hex(palette.key), word.at(350f, step(RailLevel.SENTENCE)))
        assertEquals(hex(palette.key), word.at(350f, step(RailLevel.ALL)))
        assertEquals(f.from, f.to, "nothing is marked yet")
        f.to(200f, step(RailLevel.WORD), 1)
        f.to(140f, step(RailLevel.WORD), 10); play(f.view, 400)
        val words = draw(f.view, "b5-words.png")
        assertEquals("mit Reis", f.marked())
        assertEquals(0, words.count(palette.onLit, step(RailLevel.WORD) - 12, step(RailLevel.WORD) + 12, 0f, 195f), "the label is on the side without the finger")
        assertTrue(words.count(palette.onLit, step(RailLevel.WORD) - 12, step(RailLevel.WORD) + 12, 195f) > 800)
        f.to(140f, step(RailLevel.SENTENCE), 10); play(f.view, 400)
        val sentence = draw(f.view, "b6-sentence.png")
        assertEquals(lit, sentence.at(40f, step(RailLevel.SENTENCE)))
        assertEquals(hex(palette.key), sentence.at(40f, step(RailLevel.WORD)))
        assertEquals("mit Reis", f.marked())
        f.to(90f, step(RailLevel.SENTENCE), 10)
        assertEquals("Danach kochen wir Linsen mit Reis", f.marked())
    }

    @Test fun pullingDownShowsThatNothingIsDeletedAndTheBottomRowComesBack() {
        animations(true)
        val f = Finger(build())
        val y = f.row(KeyCode.DELETE)
        val l = f.view.blockPainter!!.rail!!.layout(KeyCode.DELETE)!!
        val below = (l.railBottom + l.keyboardBottom) / 2 / unit
        val rest = draw(f.view)
        f.down(KeyCode.DELETE)
        f.to(200f, y, 10); play(f.view, 700)
        val rail = draw(f.view)
        f.to(200f, below, 10); play(f.view, 100); draw(f.view, "c1-cancel.png")
        play(f.view, 500)
        val cancel = draw(f.view, "c2-cancel.png")
        assertTrue(f.control.cancelled)
        assertEquals(lit, cancel.at(350f, below))
        assertTrue(cancel.count(palette.onLit, below - 12, below + 12) > 800, "it says so")
        f.to(200f, y, 10); play(f.view, 700)
        assertFalse(f.control.cancelled)
        assertSame(rail, draw(f.view, "c5-back.png"), "back on the rail")
        f.to(200f, below, 10); play(f.view, 500)
        f.up(animated = true); play(f.view, 60); draw(f.view, "c3-close.png")
        play(f.view, 100); draw(f.view, "c4-close.png")
        play(f.view, 900)
        assertTrue(rest.sameAs(draw(f.view)))
    }

    @Test fun whatIsMarkedLiesAheadOfTheStone() {
        val f = Finger(build())
        val y = f.row(KeyCode.DELETE)
        f.down(KeyCode.DELETE)
        f.to(200f, y, 4)
        val before = draw(f.view)
        f.from = f.to - 6
        f.words()
        val marked = draw(f.view, "d1-marked.png")
        assertEquals(before.at(200f + 36, y + 18), hex(palette.pressed))
        assertTrue(marked.at(200f + 36, y + 18) != hex(palette.pressed), "six letters to the right of the stone are marked")
        assertEquals(hex(palette.pressed), marked.at(200f + 6 * 13 + 34, y + 18), "and no more")
        assertEquals(hex(palette.pressed), marked.at(160f, y + 18))
    }

    @Test fun theSpaceBarHasArrowsAtItsEndsAndGrowsUpwardsWithTheFinger() {
        animations(true)
        val f = Finger(build())
        f.from = 40; f.to = 40
        val y = f.row(Constants.CODE_SPACE)
        val rest = draw(f.view)
        f.down(Constants.CODE_SPACE)
        f.to(150f, y, 6); draw(f.view, "e1-open.png")
        play(f.view, 500); draw(f.view, "e2-space.png")
        f.to(20f, y, 10); play(f.view, 700)
        val edge = draw(f.view, "e3-edge.png")
        assertTrue(f.letters < -3, "the timer runs the cursor on while the finger rests: ${f.letters}")
        assertTrue(edge.count(-0x1, y - 30, y, 70f, 130f) > 100, "lit arrows beside the finger")
        val letters = f.letters
        f.to(200f, y - 80, 10); play(f.view, 500)
        assertEquals(letters, f.letters, 3, "away from the end it stops")
        val grown = draw(f.view, "e4-grown.png")
        assertEquals(lit, grown.at(200f, y - 80))
        assertEquals(hex(palette.pressed), grown.at(300f, y - 100), "the rail is there where the finger is")
        f.up(animated = true); play(f.view, 900)
        assertTrue(rest.sameAs(draw(f.view)))
    }

    /** The same picture, except for the last bit of the finger's place in the soft edges. */
    private fun assertSame(a: Bitmap, b: Bitmap, what: String) {
        var most = 0; var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            if (p != q) { n++; for (s in listOf(0, 8, 16)) most = maxOf(most, kotlin.math.abs((p shr s and 0xFF) - (q shr s and 0xFF))) }
        }
        assertTrue(most <= 2, "$what: $n pixels differ by up to $most")
    }

    private fun assertEquals(expected: Int, actual: Int, by: Int, what: String) = assertTrue(kotlin.math.abs(expected - actual) <= by, "$what: $expected, $actual")

    @Test fun holdingTheSpaceBarOpensTheStonesOfItsActions() {
        animations(true)
        val f = Finger(build())
        val y = f.row(Constants.CODE_SPACE)
        val rest = draw(f.view)
        val gestures = SpaceGestureSettings(mapOf(SpaceGesture.SWIPE_LEFT to SpaceAction.UNDO, SpaceGesture.SWIPE_RIGHT to SpaceAction.REDO,
            SpaceGesture.SWIPE_UP to SpaceAction.CLIPBOARD, SpaceGesture.SWIPE_DOWN to SpaceAction.DICTATION, SpaceGesture.HOLD to SpaceAction.SELECT_ALL))
        f.down(Constants.CODE_SPACE)
        assertTrue(f.hold(gestures))
        play(f.view, 80); draw(f.view, "f1-fan.png")
        play(f.view, 400)
        val open = draw(f.view, "f2-fan.png")
        assertEquals(0, open.count(palette.lit), "nothing is chosen, nothing else is lit")
        f.to(150f, y - 60, 10); play(f.view, 300)
        val chosen = draw(f.view, "f3-fan.png")
        assertTrue(chosen.count(palette.lit) > 10_000, "the stone the finger points to")
        f.up(animated = true)
        assertEquals(SpaceGesture.SWIPE_DOWN to SpaceAction.DICTATION, f.control.takeLifted())
        assertEquals(null, f.control.takeLifted(), "once")
        play(f.view, 900)
        assertTrue(rest.sameAs(draw(f.view)))
    }

    @Test fun withoutAnimationsEveryStateShowsAtOnceAndLooksTheSame() {
        fun states(): List<Bitmap> {
            val f = Finger(build())
            val y = f.row(KeyCode.DELETE)
            val out = ArrayList<Bitmap>()
            f.down(KeyCode.DELETE)
            for ((x, up) in listOf(200f to 0f, 200f to -70f, 140f to -70f, 140f to -110f, 200f to 65f, 200f to 0f)) {
                f.to(x, y + up, 12); play(f.view, if (motion) 900 else 16)
                out += draw(f.view)
            }
            f.up(); play(f.view, if (motion) 900 else 16)
            return out + draw(f.view)
        }
        motion = true; animations(true)
        val moved = states()
        motion = false; animations(false)
        states().forEachIndexed { i, p -> assertTrue(p.sameAs(moved[i]), "state $i") }
    }
    private var motion = false

    @Test fun theShiftedKeyboardKeepsTheRailAnotherKeyboardEndsIt() {
        val f = Finger(build())
        val y = f.row(Constants.CODE_SPACE)
        f.down(Constants.CODE_SPACE)
        f.to(150f, y, 6)
        f.view.setKeyboard(load(WIDTH, HEIGHT, KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED)) // the cursor comes to the start of a sentence
        assertTrue(f.view.blockPainter!!.rail!!.active)
        assertEquals(lit, draw(f.view, "g1-shifted.png").at(150f, y))
        f.view.setKeyboard(load(WIDTH, HEIGHT, KeyboardElement.SYMBOLS))
        assertFalse(f.view.blockPainter!!.rail!!.active)
        f.to(120f, y, 2) // the finger is still down: nothing to draw, nothing breaks
        val symbols = draw(f.view)
        f.up()
        assertTrue(symbols.sameAs(draw(f.view)))
    }

    @Test fun lowAndWideKeyboardsKeepTheStoneInsideTheRail() {
        for ((w, h) in listOf(2400 to 560, 1200 to 520, 840 to 793)) for (code in listOf(KeyCode.DELETE, Constants.CODE_SPACE)) {
            val f = Finger(build(w, h))
            val k = f.key(code)
            val l = f.view.blockPainter!!.rail!!.layout(code)!!
            f.down(code)
            val own = w / BlockStyle.UNIT_WIDTH
            f.to(w / 2f / unit, (k.y + k.height / 2f) / unit, 8)
            draw(f.view, "h-$w-$h-$code.png")
            assertTrue(l.railBottom <= h && l.railTop >= 0)
            val p = draw(f.view)
            assertEquals(lit, hex(p.getPixel(w / 2, k.y + k.height / 2)), "$w x $h, $code")
            assertEquals(hex(palette.pressed), hex(p.getPixel(w / 2, (l.railTop + BlockStyle.GAP * own / 2 + 3).toInt())), "the rail goes on above the stone")
            f.up()
        }
    }

    @Test fun theFanStaysOnTheKeyboardAtTheSidesAndOnALowKeyboard() {
        val all = SpaceGestureSettings(mapOf(SpaceGesture.SWIPE_LEFT to SpaceAction.TOGGLE_SYMBOLS, SpaceGesture.SWIPE_RIGHT to SpaceAction.SWITCH_INPUT_METHOD,
            SpaceGesture.SWIPE_UP to SpaceAction.COMMAND_LIST, SpaceGesture.SWIPE_DOWN to SpaceAction.HIDE_KEYBOARD, SpaceGesture.HOLD to SpaceAction.SWITCH_LANGUAGE))
        for ((w, h) in listOf(1200 to 793, 2400 to 560)) {
            val f = Finger(build(w, h))
            f.down(Constants.CODE_SPACE)
            assertTrue(f.hold(all))
            val p = draw(f.view, "i-$w-$h.png")
            // every stone is whole: the ring of the ground colour around the topmost ends below the edge of the keyboard
            assertTrue((0 until w).none { p.getPixel(it, 0) == palette.pressed || p.getPixel(it, h - 1) == palette.pressed }, "$w x $h")
            f.up()
        }
    }

    private fun build(width: Int = WIDTH, height: Int = HEIGHT, element: KeyboardElement = KeyboardElement.ALPHABET): MainKeyboardView {
        val view = MainKeyboardView(ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat), null)
        view.setKeyboard(load(width, height, element))
        view.startDisplayLanguageOnSpacebar(false, LanguageOnSpacebarUtils.FORMAT_TYPE_LANGUAGE_ONLY, false)
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        return view
    }

    private fun load(width: Int, height: Int, element: KeyboardElement): Keyboard {
        val context = ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        KeyboardIconsSet.instance.loadIcons(context)
        val params = KeyboardLayoutSet.Params()
        params.mode = KeyboardMode.TEXT
        params.editorInfo = EditorInfo()
        params.subtype = RichInputMethodSubtype.get(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz", true))
        params.keyboardWidth = width
        params.keyboardHeight = height
        params.settingsValues = Settings.getValues()
        val builder = KeyboardBuilder(context, KeyboardParams(UniqueKeysCache.NO_CACHE))
        builder.load(KeyboardId(element, params))
        return builder.build()
    }

    private fun draw(view: MainKeyboardView, fileName: String? = null): Bitmap {
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        canvas.drawColor(Settings.getValues().mColors.get(ColorType.MAIN_BACKGROUND))
        view.invalidateAllKeys()
        view.draw(canvas)
        if (fileName != null) File("build/reports/block-rail").apply { mkdirs() }.resolve(fileName).outputStream().use {
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        return picture
    }

    private companion object {
        const val WIDTH = 1200
        const val HEIGHT = 793
    }
}
