// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ImageButton
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockStyle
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
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.LanguageOnSpacebarUtils
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Draws the real keyboard view in the Block look at the size of the Flat reference (1200 px wide)
 * and checks the stones on the pixels: joints, half stones, plate corners, light and colours,
 * and the movements frame by frame on the shadow clock. The pictures are written to
 * build/reports/block-style/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class BlockStyleRenderTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val prefs get() = latinIME.prefs()
    private val palette = BlockStyle.palette(BlockStyle.Look.WEIN)
    private val unit = WIDTH / BlockStyle.UNIT_WIDTH

    @Before fun applyPreset() {
        animations(false) // states at once, unless a test turns the movements on
        prefs.edit().clear().commit()
        latinIME.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        FlatPreset(latinIME, BlockStyle.Look.WEIN.theme).apply()
        KeyboardIconsSet.needsReload = true
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
    }

    /** The settings singleton outlives a test; later tests must not inherit the Block look. */
    @After fun restoreDefaults() {
        latinIME.prefs().edit().clear().commit()
        KeyboardIconsSet.needsReload = true
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))
    }

    private fun hex(color: Int) = String.format("#%06X", color and 0xFFFFFF)

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(latinIME.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun advance(ms: Long) = ShadowSystemClock.advanceBy(Duration.ofMillis(ms))

    @Test fun keysAreStonesWithNarrowJoints() {
        assertTrue(BlockStyle.isActive(Settings.getValues().mColors))
        val (keyboard, picture) = render(KeyboardElement.ALPHABET, EditorInfo(), "keyboard-lowercase.png")
        fun key(label: String) = keyboard.sortedKeys.single { it.label == label }
        fun key(code: Int) = keyboard.sortedKeys.single { it.code == code }
        fun at(x: Float, y: Float) = hex(picture.getPixel(x.toInt(), y.toInt()))

        val q = key("q")
        val w = key("w")
        val qy = (q.y + q.height - 12f)
        assertEquals(hex(palette.key), at(q.x + 12f, qy))
        // the old gap between q and w is stone now, except for the joint in its middle
        val joint = (q.x + q.width + w.x) / 2f
        assertEquals(hex(palette.ground), at(joint, qy))
        assertEquals(hex(palette.key), at(joint - BlockStyle.GAP * unit / 2 - 2, qy))
        assertEquals(hex(palette.key), at(joint + BlockStyle.GAP * unit / 2 + 2, qy))
        assertEquals(hex(palette.ground), at(2f, qy)) // the side margin of the plate

        // number row and function keys are the darker stone, Enter is lit
        val one = key("1")
        assertEquals(hex(palette.functionalKey), at(one.x + one.width / 2f, one.y + one.height - 6f))
        val shift = key(KeyCode.SHIFT)
        assertEquals(hex(palette.functionalKey), at(shift.x + 12f, shift.y + shift.height - 12f))
        val emoji = key(KeyCode.EMOJI)
        assertEquals(hex(palette.key), at(emoji.x + 12f, emoji.y + emoji.height - 12f))
        val enter = key(Constants.CODE_ENTER)
        assertEquals(hex(palette.lit), at(enter.x + enter.width / 2f, enter.y + 8f))
        assertTrue(colourCount(picture, enter.x, enter.y, enter.width, enter.height, palette.onLit) > 100, "dark enter icon")

        // a has a half stone at the plate edge, one joint away from its own stone
        val a = key("a")
        val ay = a.y + a.height / 2f
        val mainLeft = a.x - BlockStyle.HALF_STONE_OUTSET * unit + BlockStyle.GAP * unit / 2
        assertEquals(hex(palette.functionalKey), at((BlockStyle.SIDE_MARGIN + BlockStyle.GAP) * unit + 4, ay))
        assertEquals(hex(palette.ground), at(mainLeft - BlockStyle.GAP * unit / 2, ay))
        assertEquals(hex(palette.key), at(mainLeft + 3, a.y + a.height - 10f))

        // only the corners of the plate are round: 8 px in from the corner is ground on 1, stone on 2
        val two = key("2")
        val stoneTop = one.y - BlockStyle.ROW_OVERHANG * unit + BlockStyle.GAP * unit / 2
        val stoneLeft = (BlockStyle.SIDE_MARGIN + BlockStyle.GAP / 2) * unit
        assertEquals(hex(palette.ground), at(stoneLeft + 8, stoneTop + 8))
        val twoLeft = (one.x + one.width + two.x) / 2f + BlockStyle.GAP * unit / 2
        assertEquals(hex(palette.functionalKey), at(twoLeft + 8, stoneTop + 8))

        // white labels and hints in the dim colour
        assertTrue(colourCount(picture, q.x, q.y + 35, q.width, q.height - 35, palette.ink) > 150, "label on q")
    }

    @Test fun manualShiftIsLitAndPressedKeysChange() {
        val (keyboard, picture) = render(KeyboardElement.ALPHABET_MANUAL_SHIFTED, EditorInfo(), "keyboard-shifted.png")
        val shift = keyboard.sortedKeys.single { it.code == KeyCode.SHIFT }
        assertEquals(hex(palette.lit), hex(picture.getPixel(shift.x + shift.width / 2, shift.y + 6)))
        assertTrue(colourCount(picture, shift.x, shift.y, shift.width, shift.height, palette.onLit) > 100, "dark shift icon")

        val (pressedKeyboard, pressed) = render(KeyboardElement.ALPHABET, EditorInfo(), "keyboard-pressed.png") { kb, view ->
            view.onKeyPressed(kb.sortedKeys.single { it.label == "e" }, false)
            view.onKeyPressed(kb.sortedKeys.single { it.code == KeyCode.DELETE }, false)
        }
        val e = pressedKeyboard.sortedKeys.single { it.label == "e" }
        assertEquals(hex(palette.pressed), hex(pressed.getPixel(e.x + 10, e.y + e.height - 10)))
        val delete = pressedKeyboard.sortedKeys.single { it.code == KeyCode.DELETE }
        // a pressed function key is lit and rounds off: its corner shows the ground
        assertEquals(hex(palette.lit), hex(pressed.getPixel(delete.x + delete.width / 2, delete.y + delete.height - 8)))
        assertEquals(hex(palette.ground), hex(pressed.getPixel(delete.x + 6, delete.y + delete.height - 6)))
    }

    @Test fun releasedFunctionKeyGetsItsLightIconBack() {
        // the icons are shared drawables: the dark colour of the lit stone must not stay on them
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        val delete = keyboard.sortedKeys.single { it.code == KeyCode.DELETE }
        val shift = keyboard.sortedKeys.single { it.code == KeyCode.SHIFT }
        view.onKeyPressed(delete, false)
        view.onKeyPressed(shift, false)
        val lit = draw(view, "keyboard-delete-pressed.png")
        assertTrue(colourCount(lit, delete.x, delete.y, delete.width, delete.height, palette.onLit) > 100, "dark icon while pressed")
        view.onKeyReleased(delete, false)
        view.onKeyReleased(shift, false)
        val released = draw(view, "keyboard-delete-released.png")
        assertEquals(hex(palette.functionalKey), hex(released.getPixel(delete.x + delete.width / 2, delete.y + delete.height - 8)))
        assertTrue(colourCount(released, delete.x, delete.y, delete.width, delete.height, palette.ink) > 100, "light delete icon again")
        assertTrue(colourCount(released, shift.x, shift.y, shift.width, shift.height, palette.ink) > 100, "light shift icon again")
        assertEquals(0, colourCount(released, delete.x, delete.y, delete.width, delete.height, palette.onLit))
    }

    @Test fun pressedLetterRisesAsLitCap() {
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        view.setKeyPreviewPopupEnabled(true)
        val e = keyboard.sortedKeys.single { it.label == "e" }
        val three = keyboard.sortedKeys.single { it.label == "3" }
        view.onKeyPressed(e, true)
        val picture = draw(view, "keyboard-cap.png", caps = true)
        val cx = e.x + e.width / 2
        // the cap stands 46 units above the stone over the row above, ringed by the ground
        assertEquals(hex(palette.lit), hex(picture.getPixel((cx - 15 * unit).toInt(), (e.y - 10 * unit).toInt())))
        assertEquals(hex(palette.lit), hex(picture.getPixel(cx, e.y + e.height - 6)))
        assertTrue(three.y + three.height > e.y - 46 * unit, "cap reaches into the number row")
        // the letter is on the cap, dark and larger, not on the key
        assertTrue(colourCount(picture, cx - (21 * unit).toInt(), (e.y - 46 * unit).toInt(), (42 * unit).toInt(), e.height,
            palette.onLit) > 150, "dark letter on the cap")
        assertEquals(0, colourCount(picture, e.x, e.y, e.width, e.height, palette.ink), "no light letter on the key")
        // without the key preview setting the letter stays on its pressed stone
        view.onKeyReleased(e, false)
        view.setKeyPreviewPopupEnabled(false)
        view.onKeyPressed(e, true)
        val plain = draw(view, "keyboard-no-cap.png", caps = true)
        assertEquals(hex(palette.pressed), hex(plain.getPixel(e.x + 10, e.y + e.height - 10)))
        assertTrue(colourCount(plain, e.x, e.y, e.width, e.height, palette.ink) > 100, "letter on the key")
        assertEquals(0, colourCount(plain, e.x, (e.y - 46 * unit).toInt(), e.width, (40 * unit).toInt(), palette.lit))
    }

    /** Stage 126 (review): the sizes followed the width alone, so on a phone lying on its side a cap rose over more than two rows. */
    @Test fun aCapOfAWideFlatKeyboardStaysInTheRowAbove() {
        val (keyboard, view) = build(KeyboardElement.ALPHABET, width = 2400, height = 560)
        view.setKeyPreviewPopupEnabled(true)
        val c = keyboard.sortedKeys.single { it.label == "c" }
        view.onKeyPressed(c, true)
        val picture = draw(view, "keyboard-cap-landscape.png", caps = true)
        val x = c.x + c.width / 2
        val top = (0 until c.y).firstOrNull { picture.getPixel(x, it) == palette.lit } ?: c.y
        val row = keyboard.mMostCommonKeyHeight
        assertTrue(top < c.y - row / 2, "the cap rises: $top, key at ${c.y}")
        assertTrue(top > c.y - row * 3 / 2, "the cap ends in the row above: $top, key at ${c.y}, row $row")
    }

    @Test fun lightRunsOutFromTheFingerAndBack() {
        animations(true)
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        val painter = view.blockPainter!!
        val delete = keyboard.sortedKeys.single { it.code == KeyCode.DELETE }
        fun litPixels() = colourCount(draw(view), delete.x, delete.y, delete.width, delete.height, palette.lit)
        painter.touchAt(0, delete.x + 8f, delete.y + delete.height / 2f)
        view.onKeyPressed(delete, false)
        val start = litPixels()
        advance(60)
        val picture = draw(view, "keyboard-light.png")
        val half = colourCount(picture, delete.x, delete.y, delete.width, delete.height, palette.lit)
        // it starts at the finger: the left half is lit before the right half
        val leftLit = colourCount(picture, delete.x, delete.y, delete.width / 2, delete.height, palette.lit)
        val rightLit = colourCount(picture, delete.x + delete.width / 2, delete.y, delete.width / 2, delete.height, palette.lit)
        assertTrue(leftLit > rightLit, "light from the finger: $leftLit > $rightLit")
        advance(200)
        val full = litPixels()
        assertTrue(start < half && half < full, "light grows: $start < $half < $full")
        assertTrue(painter.needsNextFrame(), "delete swings while held")
        view.onKeyReleased(delete, true)
        advance(100)
        val going = litPixels()
        assertTrue(going in 1 until full, "light goes back: $going")
        advance(400)
        assertEquals(0, litPixels())
        assertFalse(painter.needsNextFrame(), "nothing moves at rest")
    }

    @Test fun capFallsBackWithoutLosingTheLetter() {
        animations(true)
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        view.setKeyPreviewPopupEnabled(true)
        val e = keyboard.sortedKeys.single { it.label == "e" }
        view.onKeyPressed(e, true)
        advance(100)
        draw(view, caps = true)
        view.onKeyReleased(e, true)
        // in every frame of the fall the cap carries the letter, or the key shows it again
        val painter = view.blockPainter!!
        var onCap = 0
        for (frame in 0..12) {
            val picture = draw(view, caps = true)
            if (painter.hidesHint(e)) onCap++
            else assertTrue(colourCount(picture, e.x, e.y, e.width, e.height, palette.ink) > 100, "letter on the key in frame $frame")
            advance(16)
        }
        assertTrue(onCap in 3..11, "the cap falls for a while: $onCap frames")
        val rest = draw(view, "keyboard-cap-released.png", caps = true)
        assertEquals(hex(palette.key), hex(rest.getPixel(e.x + 10, e.y + e.height - 10)))
        assertTrue(colourCount(rest, e.x, e.y, e.width, e.height, palette.ink) > 100, "letter back on its key")
        assertFalse(view.blockPainter!!.needsNextFrame())
    }

    @Test fun shiftWaveStartsAtTheShiftKey() {
        animations(true)
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        val shifted = load(KeyboardElement.ALPHABET_MANUAL_SHIFTED)
        view.setKeyboard(shifted)
        val near = shifted.sortedKeys.single { it.label == "Y" }
        val far = shifted.sortedKeys.single { it.label == "P" }
        // Y next to the shift key is in place while P, far away, is still coming
        advance(260)
        val picture = draw(view, "keyboard-wave.png")
        fun ink(k: helium314.keyboard.keyboard.Key) = colourCount(picture, k.x, k.y, k.width, k.height, palette.ink)
        assertTrue(ink(near) > 100 && ink(far) * 4 < ink(near), "the wave reaches Y before P: ${ink(near)} > ${ink(far)}")
        advance(1000)
        val rest = draw(view)
        assertTrue(colourCount(rest, far.x, far.y, far.width, far.height, palette.ink) > 100, "P in the end")
        assertFalse(view.blockPainter!!.needsNextFrame())
        assertTrue(keyboard !== shifted)
    }

    @Test fun symbolPageMovesTheStonesAndEnds() {
        animations(true)
        val (_, view) = build(KeyboardElement.ALPHABET)
        val symbols = load(KeyboardElement.SYMBOLS)
        view.setKeyboard(symbols)
        val first = draw(view, "keyboard-morph-start.png")
        advance(1000)
        val last = draw(view, "keyboard-morph-end.png")
        assertFalse(first.sameAs(last), "the page change moves")
        assertFalse(view.blockPainter!!.needsNextFrame())
        // at rest the symbol page looks as if it had been drawn without movement
        animations(false)
        val (_, still) = build(KeyboardElement.SYMBOLS)
        assertTrue(draw(still).sameAs(last), "same end state")
    }

    @Test fun aHeldLetterKeepsItsCapWhenTheKeyboardChanges() {
        // a second finger shifts the keyboard (or the text field asks for capitals) while e is held
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        view.setKeyPreviewPopupEnabled(true)
        val e = keyboard.sortedKeys.single { it.label == "e" }
        view.onKeyPressed(e, true)
        draw(view, caps = true)
        val shifted = load(KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED)
        view.setKeyboard(shifted)
        val bigE = shifted.sortedKeys.single { it.label == "E" }
        val held = draw(view, "keyboard-cap-shifted.png", caps = true)
        val cx = e.x + e.width / 2
        assertEquals(hex(palette.lit), hex(held.getPixel((cx - 15 * unit).toInt(), (e.y - 10 * unit).toInt())))
        assertEquals(0, colourCount(held, bigE.x, bigE.y, bigE.width, bigE.height, palette.ink), "E only on the cap")
        // the release names the key of the old keyboard
        view.onKeyReleased(e, true)
        val rest = draw(view, caps = true)
        assertTrue(hex(palette.lit) != hex(rest.getPixel((cx - 15 * unit).toInt(), (e.y - 10 * unit).toInt())), "cap gone")
        assertTrue(colourCount(rest, bigE.x, bigE.y, bigE.width, bigE.height, palette.ink) > 100, "E back on its key")
        assertFalse(view.blockPainter!!.needsNextFrame())
    }

    /** Stage 126 (review): the overlay of a replaced input view stays in its window; its caps would have stayed too. (That it no longer holds the old view is not tested here.) */
    @Test fun aReplacedKeyboardLeavesNoCapBehind() {
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        val window = android.widget.FrameLayout(latinIME)
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        activity.setContentView(window)
        window.addView(view)
        view.setKeyPreviewPopupEnabled(true)
        view.onKeyPressed(keyboard.sortedKeys.single { it.label == "e" }, true)
        window.removeView(view)
        val picture = draw(view, caps = true)
        assertEquals(0, colourCount(picture, 0, 0, WIDTH, keyboard.sortedKeys.single { it.label == "e" }.y, palette.lit))
    }

    @Test fun theKeyboardOpensRowByRowFromTheBottom() {
        animations(true)
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        val rest = draw(view)
        view.blockPainter!!.rise()
        val closed = draw(view, "keyboard-rise-closed.png")
        fun key(label: String) = keyboard.sortedKeys.single { it.label == label }
        fun at(picture: Bitmap, x: Float, y: Float) = hex(picture.getPixel(x.toInt(), y.toInt()))
        // closed: one plate in the key colour, the joints shut, the labels there all the time
        val q = key("q")
        val w = key("w")
        val qy = q.y + q.height - 12f
        val qw = (q.x + q.width + w.x) / 2f
        assertEquals(hex(palette.key), at(closed, qw, qy), "joint between q and w shut")
        val one = key("1")
        val two = key("2")
        val y12 = one.y + one.height / 2f
        val j12 = (one.x + one.width + two.x) / 2f
        assertEquals(hex(palette.key), at(closed, j12, y12), "joint between 1 and 2 shut")
        assertEquals(hex(palette.key), at(closed, one.x + one.width / 2f, one.y + one.height - 6f), "number row in the key colour")
        val shift = keyboard.sortedKeys.single { it.code == KeyCode.SHIFT }
        assertEquals(hex(palette.key), at(closed, shift.x + 12f, shift.y + shift.height - 12f), "function key in the key colour")
        assertTrue(colourCount(closed, q.x, q.y + 35, q.width, q.height - 35, palette.ink) > 150, "label on q")
        // Enter is still a key-coloured stone: its arrow light, not the dark ink of a lit stone
        val enter = keyboard.sortedKeys.single { it.code == Constants.CODE_ENTER }
        assertEquals(hex(palette.key), at(closed, enter.x + enter.width / 2f, enter.y + 8f), "Enter in the key colour")
        assertTrue(colourCount(closed, enter.x, enter.y, enter.width, enter.height, palette.ink) > 100, "light arrow on the closed Enter")
        assertTrue(colourCount(closed, enter.x, enter.y, enter.width, enter.height, palette.onLit) < 20, "no dark arrow on the closed Enter")
        // the bottom row opens first: after 300 ms its joints are open, the number row (346 ms later) is still shut
        val bottom = keyboard.sortedKeys.filter { !it.isSpacer && it.y == keyboard.sortedKeys.maxOf { k -> k.y } }.sortedBy { it.x }
        val b0 = bottom[0]
        val b1 = bottom[1]
        val jb = (b0.x + b0.width + b1.x) / 2f
        val yb = b0.y + b0.height / 2f
        assertEquals(hex(palette.ground), at(rest, jb, yb), "a joint in the bottom row at rest")
        advance(300)
        val mid = draw(view, "keyboard-rise-mid.png")
        assertEquals(hex(palette.ground), at(mid, jb, yb), "the bottom row is open")
        assertEquals(hex(palette.key), at(mid, j12, y12), "the number row is still shut")
        // in the end it looks as if it had never moved
        advance(1000)
        assertTrue(draw(view).sameAs(rest), "the keyboard at rest")
        assertFalse(view.blockPainter!!.needsNextFrame())
    }

    // Only the result: with animations off, a rise that skipped its guard would look the same in this frame as no rise at all.
    // BlockOpenAndListenWiringTest covers that the window really starts it.
    @Test fun withoutAnimationsTheKeyboardIsOpenAtOnce() {
        val (_, view) = build(KeyboardElement.ALPHABET)
        val rest = draw(view)
        view.blockPainter!!.rise()
        assertFalse(view.blockPainter!!.needsNextFrame())
        assertTrue(draw(view).sameAs(rest))
    }

    @Test fun animationsOffShowsEveryStateAtOnce() {
        val (keyboard, view) = build(KeyboardElement.ALPHABET)
        val delete = keyboard.sortedKeys.single { it.code == KeyCode.DELETE }
        view.onKeyPressed(delete, false)
        assertFalse(view.blockPainter!!.needsNextFrame())
        val picture = draw(view)
        assertEquals(hex(palette.lit), hex(picture.getPixel(delete.x + delete.width / 2, delete.y + delete.height - 8)))
        view.onKeyReleased(delete, true)
        assertEquals(hex(palette.functionalKey), hex(draw(view).getPixel(delete.x + delete.width / 2, delete.y + delete.height - 8)))
    }

    private fun colourCount(picture: Bitmap, left: Int, top: Int, width: Int, height: Int, colour: Int): Int {
        var count = 0
        for (y in top until top + height) for (x in left until left + width)
            if (picture.getPixel(x, y) == colour) count++
        return count
    }

    private fun render(element: KeyboardElement, editorInfo: EditorInfo, fileName: String, mode: KeyboardMode = KeyboardMode.TEXT,
                       before: (Keyboard, MainKeyboardView) -> Unit = { _, _ -> }): Pair<Keyboard, Bitmap> {
        val (keyboard, view) = build(element, editorInfo, mode)
        before(keyboard, view)
        return keyboard to draw(view, fileName)
    }

    private fun load(element: KeyboardElement, editorInfo: EditorInfo = EditorInfo(), mode: KeyboardMode = KeyboardMode.TEXT,
                     width: Int = WIDTH, height: Int = HEIGHT): Keyboard {
        val context = ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        KeyboardIconsSet.instance.loadIcons(context)
        val layoutParams = KeyboardLayoutSet.Params()
        layoutParams.mode = mode
        layoutParams.editorInfo = editorInfo
        layoutParams.subtype = RichInputMethodSubtype.get(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz", true))
        layoutParams.keyboardWidth = width
        layoutParams.keyboardHeight = height
        layoutParams.settingsValues = Settings.getValues()
        val builder = KeyboardBuilder(context, KeyboardParams(UniqueKeysCache.NO_CACHE))
        builder.load(KeyboardId(element, layoutParams))
        return builder.build()
    }

    private fun build(element: KeyboardElement, editorInfo: EditorInfo = EditorInfo(), mode: KeyboardMode = KeyboardMode.TEXT,
                      width: Int = WIDTH, height: Int = HEIGHT):
            Pair<Keyboard, MainKeyboardView> {
        val keyboard = load(element, editorInfo, mode, width, height)
        val view = MainKeyboardView(ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat), null)
        view.setKeyboard(keyboard)
        view.startDisplayLanguageOnSpacebar(false, LanguageOnSpacebarUtils.FORMAT_TYPE_LANGUAGE_ONLY, false)
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
        return keyboard to view
    }

    /** One frame of [view]; with [caps] also the overlay with the caps, which lies at the view's origin here. */
    private fun draw(view: MainKeyboardView, fileName: String? = null, caps: Boolean = false): Bitmap {
        val picture = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        canvas.drawColor(Settings.getValues().mColors.get(helium314.keyboard.latin.common.ColorType.MAIN_BACKGROUND))
        view.invalidateAllKeys()
        view.draw(canvas)
        if (caps) view.blockPainter!!.drawCaps(canvas)
        if (fileName != null) save(picture, fileName)
        return picture
    }

    private fun save(picture: Bitmap, fileName: String) {
        File("build/reports/block-style").apply { mkdirs() }.resolve(fileName).outputStream().use {
            picture.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private companion object {
        const val WIDTH = 1200
        const val HEIGHT = 793
    }
}
