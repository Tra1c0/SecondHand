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
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Draws the real keyboard view in the Block look at the size of the Flat reference (1200 px wide)
 * and checks the stones on the pixels: joints, half stones, plate corners, light and colours.
 * The pictures are written to build/reports/block-style/.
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

        val (pressedKeyboard, pressed) = render(KeyboardElement.ALPHABET, EditorInfo(), "keyboard-pressed.png") { kb ->
            kb.sortedKeys.single { it.label == "e" }.onPressed()
            kb.sortedKeys.single { it.code == KeyCode.DELETE }.onPressed()
        }
        val e = pressedKeyboard.sortedKeys.single { it.label == "e" }
        assertEquals(hex(palette.pressed), hex(pressed.getPixel(e.x + 10, e.y + e.height - 10)))
        val delete = pressedKeyboard.sortedKeys.single { it.code == KeyCode.DELETE }
        // a pressed function key is lit and rounds off: its corner shows the ground
        assertEquals(hex(palette.lit), hex(pressed.getPixel(delete.x + delete.width / 2, delete.y + delete.height - 8)))
        assertEquals(hex(palette.ground), hex(pressed.getPixel(delete.x + 6, delete.y + delete.height - 6)))
    }

    private fun colourCount(picture: Bitmap, left: Int, top: Int, width: Int, height: Int, colour: Int): Int {
        var count = 0
        for (y in top until top + height) for (x in left until left + width)
            if (picture.getPixel(x, y) == colour) count++
        return count
    }

    private fun render(element: KeyboardElement, editorInfo: EditorInfo, fileName: String, mode: KeyboardMode = KeyboardMode.TEXT,
                       before: (Keyboard) -> Unit = {}): Pair<Keyboard, Bitmap> {
        val context = ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
        KeyboardIconsSet.instance.loadIcons(context)
        val layoutParams = KeyboardLayoutSet.Params()
        layoutParams.mode = mode
        layoutParams.editorInfo = editorInfo
        layoutParams.subtype = RichInputMethodSubtype.get(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, "qwertz", true))
        layoutParams.keyboardWidth = WIDTH
        layoutParams.keyboardHeight = HEIGHT
        layoutParams.settingsValues = Settings.getValues()
        val builder = KeyboardBuilder(context, KeyboardParams(UniqueKeysCache.NO_CACHE))
        builder.load(KeyboardId(element, layoutParams))
        val keyboard = builder.build()
        before(keyboard)

        val view = MainKeyboardView(context, null)
        view.setKeyboard(keyboard)
        view.startDisplayLanguageOnSpacebar(false, LanguageOnSpacebarUtils.FORMAT_TYPE_LANGUAGE_ONLY, false)
        view.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(HEIGHT, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, WIDTH, HEIGHT)
        val picture = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        canvas.drawColor(Settings.getValues().mColors.get(helium314.keyboard.latin.common.ColorType.MAIN_BACKGROUND))
        view.draw(canvas)
        save(picture, fileName)
        return keyboard to picture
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
