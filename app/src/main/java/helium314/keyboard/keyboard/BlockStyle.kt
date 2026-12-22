// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.os.Build
import android.widget.ImageView
import androidx.core.graphics.drawable.DrawableCompat
import helium314.keyboard.latin.common.AllColors
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.DefaultColors
import java.util.EnumMap
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The "Block" look (design session 2026-12-22, preview "SecondHand: Block"): the keys are stones
 * of one plate, separated by narrow joints; only the four outer corners of the plate are round.
 * Colours come from one hue per look in OKLCH, so that every look keeps the same lightness steps.
 *
 * The geometry of the preview is given for a 390 dp wide keyboard; [UNIT_WIDTH] turns its numbers
 * into fractions of the keyboard width. Upstream classes only call into this object and
 * [BlockKeyPainter], which keeps their own changes to single lines.
 */
object BlockStyle {
    /** Theme name of the look a fresh install starts with (stage 127); a constant because [helium314.keyboard.latin.settings.Defaults] needs one. */
    const val DEFAULT_THEME = "block_wein"

    /** One look: theme name, hue in degrees and a factor for the chroma of every colour. */
    enum class Look(val theme: String, val hue: Double, val chromaScale: Double) {
        WEIN(DEFAULT_THEME, 5.0, 1.0),
        TINTE("block_tinte", 262.0, 0.92),
        TANNE("block_tanne", 158.0, 0.62),
        BERNSTEIN("block_bernstein", 62.0, 0.66),
    }

    /**
     * Colours of a look. [ground] is the plate's background, [key] a letter stone, [functionalKey]
     * the stones of the number row, shift, delete, symbols and punctuation, [pressed] a stone under
     * the finger, [ink] and [dim] label and hint, [lit] the light of Enter and of a pressed or
     * active function stone, [onLit] text on [lit].
     */
    data class Palette(
        val ground: Int, val key: Int, val functionalKey: Int, val pressed: Int,
        val ink: Int, val dim: Int, val lit: Int, val onLit: Int,
    )

    /** Width of the keyboard in the preview; all lengths below are in its units. */
    const val UNIT_WIDTH = 390f
    /** Rows lower than this make the unit smaller (stage 126), so that a cap rises about one row on a phone lying on its side too. */
    const val UNIT_ROW = 40f

    /** The pixels of one unit on a keyboard [width] wide with rows of [rowHeight]. */
    fun unit(width: Int, rowHeight: Int): Float =
        if (rowHeight > 0) minOf(width / UNIT_WIDTH, rowHeight / UNIT_ROW) else width / UNIT_WIDTH
    /** A closed stone while the keyboard opens: this much larger on every side, so the joints are shut, and this round inside. */
    const val RISE_OUTSET = 1.6f
    const val RISE_RADIUS = 1f
    /** Joint between two stones. */
    const val GAP = 2.2f
    /** A wider gap inside a row (more than half a key, of the keyboard's width) is the one of a split keyboard. */
    const val SPLIT_GAP = 26f
    /** Corner of a stone inside the plate. */
    const val INNER_RADIUS = 6f
    /** The four outer corners of the plate. */
    const val OUTER_RADIUS = 22f
    /** Enter and an active shift are pills. */
    const val PILL_RADIUS = 24f
    /** A pressed function stone gets round corners. */
    const val PRESSED_RADIUS = 22f
    /** Space the plate keeps from the left and right edge of the keyboard (6 of 1200 px). */
    const val SIDE_MARGIN = 1.95f
    /** Rows of the plate reach this far above the first and below the last row of keys (11 of 1200 px). */
    const val ROW_OVERHANG = 3.575f
    /** An outer key of a short row whose cell reaches more than this beyond its key gets a half stone. */
    const val HALF_STONE_MIN = 12f
    /** The whole stone of such a key starts this far outside its key (8.5 of 1200 px). */
    const val HALF_STONE_OUTSET = 2.7625f

    fun look(theme: String?): Look? = Look.entries.firstOrNull { it.theme == theme }

    private val palettes = EnumMap<Look, Palette>(Look::class.java)

    fun palette(look: Look): Palette = synchronized(palettes) {
        palettes.getOrPut(look) {
            val h = look.hue
            val s = look.chromaScale
            Palette(
                ground = oklch(0.172, 0.047 * s, h - 8),
                key = oklch(0.306, 0.092 * s, h - 8),
                functionalKey = oklch(0.248, 0.074 * s, h - 8),
                pressed = oklch(0.367, 0.115 * s, h - 7),
                ink = oklch(0.954, 0.023 * s, h + 6),
                dim = oklch(0.792, 0.070 * s, h),
                lit = oklch(0.879, 0.066 * s, h + 5),
                onLit = oklch(0.239, 0.077 * s, h - 3),
            )
        }
    }

    /** Colours of the look in the shape the keyboard reads them; every colour type is filled. A background image is not shown. */
    @JvmStatic
    fun colors(look: Look, themeStyle: String, hasBorders: Boolean): Colors {
        val p = palette(look)
        val base = DefaultColors(
            themeStyle, hasBorders,
            accent = p.lit, background = p.ground, keyBackground = p.key, functionalKey = p.functionalKey,
            spaceBar = p.key, keyText = p.ink, keyHintText = p.dim, suggestionText = p.ink, spaceBarText = p.dim,
        )
        val map = EnumMap<ColorType, Int>(ColorType::class.java)
        ColorType.entries.forEach { map[it] = base.get(it) }
        map[ColorType.MAIN_BACKGROUND] = p.ground
        map[ColorType.STRIP_BACKGROUND] = p.ground
        map[ColorType.NAVIGATION_BAR] = p.ground
        map[ColorType.KEY_BACKGROUND] = p.key
        map[ColorType.SPACE_BAR_BACKGROUND] = p.key
        map[ColorType.FUNCTIONAL_KEY_BACKGROUND] = p.functionalKey
        map[ColorType.ACTION_KEY_BACKGROUND] = p.lit
        map[ColorType.ACTION_KEY_ICON] = p.onLit
        map[ColorType.KEY_TEXT] = p.ink
        map[ColorType.KEY_ICON] = p.ink
        map[ColorType.FUNCTIONAL_KEY_TEXT] = p.ink
        map[ColorType.KEY_HINT_TEXT] = p.dim
        map[ColorType.SPACE_BAR_TEXT] = p.dim
        map[ColorType.SHIFT_KEY_ICON] = p.ink
        map[ColorType.KEY_PREVIEW_BACKGROUND] = p.lit
        map[ColorType.KEY_PREVIEW_TEXT] = p.onLit
        // the popup is a row of pressed-colour stones on the ground, see BlockKeyPainter
        map[ColorType.POPUP_KEYS_BACKGROUND] = p.ground
        map[ColorType.POPUP_KEY_TEXT] = p.ink
        map[ColorType.POPUP_KEY_ICON] = p.ink
        map[ColorType.ACTION_KEY_POPUP_KEYS_BACKGROUND] = p.lit
        map[ColorType.GESTURE_TRAIL] = p.lit
        map[ColorType.GESTURE_PREVIEW] = p.functionalKey
        map[ColorType.TOOL_BAR_KEY] = p.ink
        map[ColorType.TOOL_BAR_EXPAND_KEY] = p.ink
        map[ColorType.SUGGESTED_WORD] = p.ink
        map[ColorType.SUGGESTION_TYPED_WORD] = p.ink
        map[ColorType.SUGGESTION_VALID_WORD] = p.ink
        map[ColorType.SUGGESTION_AUTO_CORRECT] = p.ink
        return BlockColors(look, p, AllColors(map, themeStyle, hasBorders, null))
    }

    /** The colours of a Block look; [KeyboardView] draws stones instead of key drawables when it sees them. */
    class BlockColors(val look: Look, val palette: Palette, private val all: Colors) : Colors by all {
        // toolbar keys that are switches need a visible off state, as in the Flat colours
        private val toolbarKeyTint = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_activated), intArrayOf()),
            intArrayOf(palette.ink, palette.dim)
        )

        override fun setColor(view: ImageView, color: ColorType) {
            val drawable = view.drawable
            if (color != ColorType.TOOL_BAR_KEY || drawable == null) return all.setColor(view, color)
            DrawableCompat.setTintMode(drawable, PorterDuff.Mode.MULTIPLY)
            DrawableCompat.setTintList(drawable, toolbarKeyTint)
            // a drawable only becomes stateful with the tint list and would keep its old, empty state
            drawable.state = view.drawableState
        }
    }

    @JvmStatic
    fun isActive(colors: Colors): Boolean = paletteOf(colors) != null

    /** Null also for the colours of a Block look in another key style: its keys are not stones then, so nothing else may be. */
    @JvmStatic
    fun paletteOf(colors: Colors): Palette? = (colors as? BlockColors)?.takeIf(FlatStyle::isActive)?.palette

    /*
     * Typefaces: Mona Sans (SIL OFL 1.1, file unchanged in assets/fonts with its licence) is a
     * variable font with a width axis; the preview sets letters a little wide. Variation settings
     * need Android 8; before that the system's medium sans serif stands in.
     */
    private const val FONT_ASSET = "fonts/MonaSans-Variable.ttf"

    /** Letters and digits on the keys: weight 500, width 108. */
    @Volatile private var label: Typeface? = null
    /** Hints, the space bar and text of the strip: weight 500, width 100. */
    @Volatile private var text: Typeface? = null
    /** Labels of more than one character such as "?123": weight 650, width 100. */
    @Volatile private var strong: Typeface? = null
    /** The letter on the cap of a pressed key: weight 500 to 600 in five steps, width 108. */
    @Volatile private var cap: Array<Typeface>? = null
    private val medium: Typeface by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    /** The font's assets, kept for the weights and widths of the panels ([face]). */
    @Volatile private var assets: android.content.res.AssetManager? = null
    private val faces = HashMap<Int, Typeface>()

    /** Loads the typefaces once; safe to call again. Failing to read the font keeps the system font. */
    @JvmStatic
    fun loadTypefaces(context: Context) {
        if (label != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val assets = context.applicationContext.assets
            fun build(variation: String) = Typeface.Builder(assets, FONT_ASSET).setFontVariationSettings(variation).build()
            this.assets = assets
            text = build("'wght' 500, 'wdth' 100")
            strong = build("'wght' 650, 'wdth' 100")
            cap = Array(CAP_STEPS) { build("'wght' ${500 + 100 * it / (CAP_STEPS - 1)}, 'wdth' 108") }
            label = build("'wght' 500, 'wdth' 108")
        }
    }

    @JvmStatic
    fun labelTypeface(): Typeface = label ?: medium

    @JvmStatic
    fun textTypeface(): Typeface = text ?: medium

    @JvmStatic
    fun strongTypeface(): Typeface = strong ?: medium

    /**
     * Mona Sans at [weight] and [width] (per cent), as the panels set their text (stage 115c): built once per pair. Before
     * Android 8 or without the font the system's medium sans serif stands in.
     */
    @JvmStatic
    fun face(weight: Int, width: Int): Typeface {
        val assets = assets ?: return medium
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return medium
        val key = weight * 1000 + width
        synchronized(faces) {
            faces[key]?.let { return it }
            val built = runCatching {
                Typeface.Builder(assets, FONT_ASSET).setFontVariationSettings("'wght' $weight, 'wdth' $width").build()
            }.getOrNull() ?: medium
            faces[key] = built
            return built
        }
    }

    private const val CAP_STEPS = 5

    /** The cap's letter on its way up: from the key's weight 500 ([rise] 0) to 600 ([rise] 1). */
    @JvmStatic
    fun capTypeface(rise: Float): Typeface =
        cap?.get((rise.coerceIn(0f, 1f) * (CAP_STEPS - 1) + 0.5f).toInt()) ?: medium

    /** Typeface of a key label: single characters wide, longer labels strong. */
    @JvmStatic
    fun typefaceFor(label: String?): Typeface =
        if (label != null && label.codePointCount(0, label.length) > 1) strongTypeface() else labelTypeface()

    /**
     * sRGB colour of an OKLCH value (lightness 0..1, chroma, hue in degrees). Colours outside sRGB
     * lose chroma until they fit, as CSS Color 4 maps them, so the hue and lightness stay.
     */
    fun oklch(lightness: Double, chroma: Double, hueDegrees: Double): Int {
        var c = chroma
        var rgb = toLinearSrgb(lightness, c, hueDegrees)
        if (!inGamut(rgb)) {
            var low = 0.0
            var high = chroma
            repeat(24) {
                c = (low + high) / 2
                rgb = toLinearSrgb(lightness, c, hueDegrees)
                if (inGamut(rgb)) low = c else high = c
            }
            rgb = toLinearSrgb(lightness, low, hueDegrees)
        }
        val (r, g, b) = rgb.map { channel(it) }
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun toLinearSrgb(l: Double, c: Double, hueDegrees: Double): DoubleArray {
        val h = Math.toRadians(hueDegrees)
        val a = c * cos(h)
        val b = c * sin(h)
        val l1 = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m1 = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s1 = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return doubleArrayOf(
            4.0767416621 * l1 - 3.3077115913 * m1 + 0.2309699292 * s1,
            -1.2684380046 * l1 + 2.6097574011 * m1 - 0.3413193965 * s1,
            -0.0041960863 * l1 - 0.7034186147 * m1 + 1.7076147010 * s1,
        )
    }

    private fun inGamut(rgb: DoubleArray) = rgb.all { it >= -1e-6 && it <= 1 + 1e-6 }

    private fun channel(linear: Double): Int {
        val v = linear.coerceIn(0.0, 1.0)
        val encoded = if (v <= 0.0031308) 12.92 * v else 1.055 * v.pow(1 / 2.4) - 0.055
        return (encoded * 255).roundToInt().coerceIn(0, 255)
    }

    /** Inverse of the OKLab lightness, for tests: the L of an sRGB colour. */
    internal fun oklabLightness(color: Int): Double {
        fun lin(c: Int): Double { val v = c / 255.0; return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4) }
        val r = lin(color shr 16 and 0xFF); val g = lin(color shr 8 and 0xFF); val b = lin(color and 0xFF)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s
    }
}
