// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.FlatStyle
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.BlockStrip
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.EnumMap
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * Stage 115c, part 4: the Block look of the settings (design "SecondHand: Block", pages Start and "Tippen & Korrektur").
 * The two pages show it while the keyboard shows a Block look; every other look keeps the kit of stage 38a. Lengths are
 * in units of the design's 390 wide frame, one unit is BlockStrip.DP_PER_UNIT dp as on the keyboard (text in sp).
 */

/** The colours of a Block look on the settings pages: the keyboard's palette and the colours of the tiles. */
class BlockSettingsLook private constructor(val look: BlockStyle.Look) {
    private val palette = BlockStyle.palette(look)
    /** The page. */
    val ground = Color(palette.ground)
    /** A stone: rows, chips, round buttons, the system tile. */
    val stone = Color(palette.key)
    /** The head of a section and the look preview. */
    val head = Color(palette.functionalKey)
    val ink = Color(palette.ink)
    val dim = Color(palette.dim)
    /** The light under the finger, of a chosen level or chip, of a switch that is on. */
    val lit = Color(palette.lit)
    val onLit = Color(palette.onLit)

    private fun oklch(lightness: Double, chroma: Double, hue: Double) =
        Color(BlockStyle.oklch(lightness, chroma * look.chromaScale, look.hue + hue))

    /** The hint of a chosen level. */
    val hintOnLit = oklch(0.367, 0.108, -2.0)
    /** Letters and function keys of the small keyboard on the look card. */
    val miniLetter = oklch(0.411, 0.126, -6.0)
    val miniFunction = oklch(0.339, 0.104, -7.0)
    private val typing = oklch(0.776, 0.123, 4.0) to oklch(0.220, 0.073, -6.0)
    private val keys = oklch(0.704, 0.159, 4.0) to oklch(0.197, 0.065, -5.0)
    private val gestures = oklch(0.540, 0.186, 5.0) to Color.White
    private val bar = oklch(0.471, 0.164, 5.0) to Color.White
    private val ai = oklch(0.389, 0.134, 2.0) to ink

    /** Background and text of an area's tile, and of the hero of its page. */
    fun tile(area: SettingsArea): Pair<Color, Color> = when (area) {
        SettingsArea.LOOK -> lit to onLit
        SettingsArea.TYPING -> typing
        SettingsArea.KEYS -> keys
        SettingsArea.GESTURES -> gestures
        SettingsArea.BAR -> bar
        SettingsArea.AI -> ai
        SettingsArea.SYSTEM -> stone to ink
    }

    companion object {
        private val looks = EnumMap<BlockStyle.Look, BlockSettingsLook>(BlockStyle.Look::class.java)

        fun of(look: BlockStyle.Look): BlockSettingsLook = synchronized(looks) { looks.getOrPut(look) { BlockSettingsLook(look) } }

        /** The Block look the keyboard shows now (by day or night), or null for any other look or key style ([BlockStyle.paletteOf]). */
        fun current(context: Context): BlockSettingsLook? = BlockStyle.look(KeyboardTheme.currentThemeName(context))
            ?.takeIf { context.prefs().getString(Settings.PREF_THEME_STYLE, Defaults.PREF_THEME_STYLE) == KeyboardTheme.STYLE_FLAT }?.let(::of)
    }
}

/** The Block look of the page, provided by [AgentSettingsTheme]; null on pages and looks without it. */
val LocalBlockLook = staticCompositionLocalOf<BlockSettingsLook?> { null }

/** A length of the design. */
internal val Float.u: Dp get() = (this * BlockStrip.DP_PER_UNIT).dp
internal val Int.u: Dp get() = toFloat().u
private val Float.us: TextUnit get() = (this * BlockStrip.DP_PER_UNIT).sp

/** Sizes of the design, in units. */
internal object BlockSizes {
    /** Joint between two stones. */
    const val JOINT = 2.2f
    /** Corner of a stone inside a plate. */
    const val INNER = 6f
    /** The outer corners of a plate, of a chosen level and of a pressed tile. */
    const val OUTER = 28f
    /** Chips, round buttons. */
    const val PILL = 24f
    /** Space to the left and right of the page. */
    const val MARGIN = 16f
    /** Space between the blocks of a page. */
    const val SPACE = 16f
    /** A stone keeps the press this long, so a quick tap is seen. */
    const val MIN_HOLD = 100L
}

private val families = HashMap<Int, FontFamily>()

/** Mona Sans at [weight] and [width] (per cent), the font of the Block look; the system's medium sans serif before Android 8. */
internal fun blockFamily(context: Context, weight: Int, width: Int): FontFamily {
    BlockStyle.loadTypefaces(context)
    synchronized(families) {
        return families.getOrPut(weight * 1000 + width) { FontFamily(Typeface(BlockStyle.face(weight, width))) }
    }
}

/** A text style of the design: [size] in units, [lineHeight] and [spacing] in em. */
@Composable
internal fun blockText(size: Float, weight: Int, width: Int = 100, lineHeight: Float = 1.2f, spacing: Float = 0f): TextStyle {
    val context = LocalContext.current
    return remember(size, weight, width, lineHeight, spacing) {
        TextStyle(fontFamily = blockFamily(context, weight, width), fontSize = size.us, lineHeight = lineHeight.em, letterSpacing = spacing.em)
    }
}

/** Corner radii of a stone in units, as CSS gives them: top start, top end, bottom end, bottom start. */
@Immutable
internal data class Corners(val topStart: Float, val topEnd: Float, val bottomEnd: Float, val bottomStart: Float) {
    constructor(all: Float) : this(all, all, all, all)

    /** [f] of the way to [radius] on every corner; [f] may overshoot with the spring. */
    fun toward(radius: Float, f: Float) = Corners(
        topStart + (radius - topStart) * f, topEnd + (radius - topEnd) * f,
        bottomEnd + (radius - bottomEnd) * f, bottomStart + (radius - bottomStart) * f,
    )

    fun shape() = RoundedCornerShape(
        topStart.coerceAtLeast(0f).u, topEnd.coerceAtLeast(0f).u, bottomEnd.coerceAtLeast(0f).u, bottomStart.coerceAtLeast(0f).u,
    )

    companion object {
        /** A stone of a plate of [rows] × [columns]: round only where it is a corner of the plate. */
        fun inPlate(row: Int, column: Int, rows: Int, columns: Int): Corners {
            fun r(round: Boolean) = if (round) BlockSizes.OUTER else BlockSizes.INNER
            val top = row == 0
            val bottom = row == rows - 1
            val start = column == 0
            val end = column == columns - 1
            return Corners(r(top && start), r(top && end), r(bottom && end), r(bottom && start))
        }
    }
}

/** Curves of the design (BlockMotion on the keyboard). */
internal object BlockCurves {
    val EASE = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
    val LIGHT = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
    val SPRING = Easing { BlockMotion.spring(it) }
    /** CSS ease-in-out: the stretch of a switch. */
    val IN_OUT = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
    /** CSS ease. */
    val CSS = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    /** The colour change of "Ändern". */
    val RECOLOUR = CubicBezierEasing(0.3f, 0.1f, 0.2f, 1f)
}

/** False when the owner turned animations off: every state then shows at once. */
@Composable
internal fun rememberBlockMotion(): Boolean {
    val context = LocalContext.current
    return remember { FlatStyle.animationsEnabled(context) }
}

/**
 * The state of a stone under the finger: where it was pressed, how far the light reaches (0 to the farthest corner),
 * how round its corners are and how far its text has turned to the colour on the light.
 */
@Stable
internal class StoneLight(lit: Boolean, round: Boolean) {
    var origin by mutableStateOf(Offset.Unspecified)
    var size by mutableStateOf(Size.Zero)
    /** True from the press until at least [BlockSizes.MIN_HOLD] ms later, at the earliest when the finger lifts. */
    var pressed by mutableStateOf(false)
    val reach = Animatable(if (lit) 1f else 0f)
    val round = Animatable(if (round) 1f else 0f)
    val ink = Animatable(if (lit) 1f else 0f)
}

@Composable
internal fun rememberStoneLight(lit: Boolean = false, round: Boolean = false) = remember { StoneLight(lit, round) }

/** Follows the presses of [source]: the origin of the light, and [StoneLight.pressed] with its least hold. */
@Composable
private fun TrackPress(source: InteractionSource, light: StoneLight) {
    LaunchedEffect(source, light) {
        var since = -1L
        var release: Job? = null
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    release?.cancel()
                    light.origin = interaction.pressPosition
                    light.pressed = true
                    since = -1L
                    launch { since = withFrameMillis { it } }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    release?.cancel()
                    release = launch {
                        var now = withFrameMillis { it }
                        if (since < 0) since = now
                        while (now - since < BlockSizes.MIN_HOLD) now = withFrameMillis { it }
                        light.pressed = false
                    }
                }
            }
        }
    }
}

/** Runs the light, the corners and the text of [light] toward [lit] and [round]. */
@Composable
private fun DriveLight(light: StoneLight, lit: Boolean, round: Boolean, motion: Boolean) {
    LaunchedEffect(lit, motion) {
        val to = if (lit) 1f else 0f
        if (!motion) {
            light.reach.snapTo(to)
            light.ink.snapTo(to)
            return@LaunchedEffect
        }
        launch { light.reach.animateTo(to, tween(if (lit) BlockMotion.LIGHT_IN.toInt() else BlockMotion.LIGHT_OUT.toInt(),
            easing = if (lit) BlockCurves.EASE else BlockCurves.LIGHT)) }
        launch { light.ink.animateTo(to, if (lit) tween(BlockMotion.INK_IN.toInt())
            else tween(BlockMotion.INK_OUT.toInt(), delayMillis = BlockMotion.INK_OUT_DELAY.toInt())) }
    }
    LaunchedEffect(round, motion) {
        val to = if (round) 1f else 0f
        if (!motion) light.round.snapTo(to)
        else light.round.animateTo(to, if (round) tween(BlockMotion.ROUND_IN.toInt(), easing = BlockCurves.EASE)
            else tween(BlockMotion.ROUND_OUT.toInt(), easing = BlockCurves.SPRING))
    }
}

/** Distance from [point] to the corner of [size] farthest from it. */
internal fun farthest(point: Offset, size: Size): Float =
    max(hypot(max(point.x, size.width - point.x), max(point.y, size.height - point.y)), 0f)

/**
 * One stone of the Block look. Pressed, its light grows from the finger to the farthest corner ([shine]) and its corners
 * round to [roundTo]; [lit] keeps both after the finger lifts (a chosen level, a chip that is on). The light goes back to
 * where it started. [action] makes the stone clickable, toggleable or selectable with the given interaction source and
 * no other indication; [content] gets the colour of the text, [ink] turning into [onLight] on the light.
 */
@Composable
internal fun BlockStone(
    look: BlockSettingsLook,
    corners: Corners,
    modifier: Modifier = Modifier,
    color: Color = look.stone,
    ink: Color = look.ink,
    onLight: Color = look.onLit,
    light: StoneLight = rememberStoneLight(),
    lit: Boolean = false,
    shine: Boolean = true,
    roundTo: Float? = null,
    action: (MutableInteractionSource) -> Modifier = { Modifier },
    content: @Composable BoxScope.(Color) -> Unit,
) {
    val motion = rememberBlockMotion()
    val source = remember { MutableInteractionSource() }
    TrackPress(source, light)
    DriveLight(light, shine && (lit || light.pressed), roundTo != null && (lit || light.pressed), motion)
    // the light reaches 2 units beyond the farthest corner, so its soft edge never shows
    val beyond = 2.u
    Box(
        modifier
            .onSizeChanged { light.size = it.toSize() }
            .graphicsLayer {
                shape = if (roundTo == null) corners.shape() else corners.toward(roundTo, light.round.value).shape()
                clip = true
            }
            .drawBehind {
                drawRect(color)
                val reach = light.reach.value
                if (reach > 0f) {
                    val origin = if (light.origin.isSpecified) light.origin else center
                    drawCircle(look.lit, reach * (farthest(origin, size) + beyond.toPx()), origin)
                }
            }
            .then(action(source)),
    ) { content(lerp(ink, onLight, light.ink.value)) }
}

/** An icon of the design (Phosphor, res/drawable/block_ic_*), not read by TalkBack. */
@Composable
internal fun BlockIcon(@DrawableRes icon: Int, color: Color, size: Float, modifier: Modifier = Modifier) {
    Icon(painterResource(icon), contentDescription = null, tint = color, modifier = modifier.size(size.u))
}

/** The thumb of a [BlockSwitch] in units: off, on, and the stretched shapes halfway (45 %) there and back. */
private val THUMB_OFF = Rect(7f, 7f, 23f, 23f)
private val THUMB_ON = Rect(25f, 3f, 49f, 27f)
private val THUMB_TO_ON = Rect(9f, 4f, 41f, 26f)
private val THUMB_TO_OFF = Rect(9f, 5f, 41f, 25f)
private const val STRETCH_AT = 0.45f

private fun lerp(a: Rect, b: Rect, f: Float) =
    Rect(a.left + (b.left - a.left) * f, a.top + (b.top - a.top) * f, a.right + (b.right - a.right) * f, a.bottom + (b.bottom - a.bottom) * f)

/** Where the thumb is at [position] (0 off, 1 on) while it moves toward [on]. */
internal fun switchThumb(position: Float, on: Boolean): Rect {
    val p = position.coerceIn(0f, 1f)
    return if (on) {
        if (p < STRETCH_AT) lerp(THUMB_OFF, THUMB_TO_ON, p / STRETCH_AT) else lerp(THUMB_TO_ON, THUMB_ON, (p - STRETCH_AT) / (1 - STRETCH_AT))
    } else {
        val s = 1 - p
        if (s < STRETCH_AT) lerp(THUMB_ON, THUMB_TO_OFF, s / STRETCH_AT) else lerp(THUMB_TO_OFF, THUMB_OFF, (s - STRETCH_AT) / (1 - STRETCH_AT))
    }
}

/** Duration of the stretch of a switch, ms. */
internal const val SWITCH_STRETCH = 260

/**
 * The switch of the Block look, 52 × 30 units: off a ring with a small dim thumb, on the light with a dark thumb and a
 * check. The thumb stretches on the way. It only shows the state; the row around it is the switch.
 */
@Composable
internal fun BlockSwitch(checked: Boolean, look: BlockSettingsLook, modifier: Modifier = Modifier) {
    val motion = rememberBlockMotion()
    val start = if (checked) 1f else 0f
    val move = remember { Animatable(start) }
    val fill = remember { Animatable(start) }
    val tick = remember { Animatable(start) }
    LaunchedEffect(checked, motion) {
        val to = if (checked) 1f else 0f
        if (!motion) {
            move.snapTo(to); fill.snapTo(to); tick.snapTo(to)
            return@LaunchedEffect
        }
        launch { move.animateTo(to, tween(SWITCH_STRETCH, easing = BlockCurves.IN_OUT)) }
        launch { fill.animateTo(to, tween(200, easing = BlockCurves.CSS)) }
        launch { tick.animateTo(to, if (checked) tween(180, delayMillis = 100) else tween(160)) }
    }
    val check = rememberVectorPainter(ImageVector.vectorResource(R.drawable.block_ic_check))
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.size(52.u, 30.u)) {
        val k = size.width / 52f
        val f = fill.value
        drawRoundRect(look.lit.copy(alpha = f), cornerRadius = CornerRadius(15f * k))
        if (f < 1f) drawRoundRect(look.dim.copy(alpha = 1f - f), topLeft = Offset(k, k), size = Size(size.width - 2 * k, size.height - 2 * k),
            cornerRadius = CornerRadius(14f * k), style = Stroke(2f * k))
        val t = switchThumb(move.value, checked)
        val left = if (rtl) 52f - t.right else t.left
        drawRoundRect(lerp(look.dim, look.onLit, f), Offset(left * k, t.top * k), Size(t.width * k, t.height * k),
            CornerRadius(min(12f, min(t.width, t.height) / 2f) * k))
        drawCheck(check, look.lit, Offset((left + t.width / 2f) * k, t.center.y * k), 14f * k, tick.value)
    }
}

/** The check of a switch or radio, [reveal] of it shown from the start side. */
private fun DrawScope.drawCheck(check: androidx.compose.ui.graphics.painter.Painter, color: Color, center: Offset, side: Float, reveal: Float) {
    if (reveal <= 0f) return
    val topLeft = Offset(center.x - side / 2f, center.y - side / 2f)
    val rtl = layoutDirection == LayoutDirection.Rtl
    val shown = side * reveal.coerceAtMost(1f)
    clipRect(if (rtl) topLeft.x + side - shown else topLeft.x, topLeft.y, if (rtl) topLeft.x + side else topLeft.x + shown, topLeft.y + side) {
        translate(topLeft.x, topLeft.y) { with(check) { draw(Size(side, side), colorFilter = ColorFilter.tint(color)) } }
    }
}

/** The radio of a level, 28 units: a dim ring, chosen a dark circle with a light check. */
@Composable
internal fun BlockRadio(selected: Boolean, look: BlockSettingsLook, modifier: Modifier = Modifier) {
    val motion = rememberBlockMotion()
    val fill = remember { Animatable(if (selected) 1f else 0f) }
    val tick = remember { Animatable(if (selected) 1f else 0f) }
    LaunchedEffect(selected, motion) {
        val to = if (selected) 1f else 0f
        if (!motion) {
            fill.snapTo(to); tick.snapTo(to)
            return@LaunchedEffect
        }
        launch { fill.animateTo(to, tween(200, easing = BlockCurves.CSS)) }
        launch { tick.animateTo(to, if (selected) tween(180, delayMillis = 100) else tween(160)) }
    }
    val check = rememberVectorPainter(ImageVector.vectorResource(R.drawable.block_ic_check))
    Canvas(modifier.size(28.u)) {
        val k = size.width / 28f
        val f = fill.value
        drawCircle(look.onLit.copy(alpha = f))
        if (f < 1f) drawCircle(look.dim.copy(alpha = 1f - f), radius = 13f * k, style = Stroke(2f * k))
        drawCheck(check, look.lit, center, 16f * k, tick.value)
    }
}

/** The colour of a row's icon: lit while its rule is on (CSS: color .2s). */
@Composable
internal fun ruleIconColor(on: Boolean, look: BlockSettingsLook): Color {
    val motion = rememberBlockMotion()
    return animateColorAsState(if (on) look.lit else look.dim, if (motion) tween(200, easing = BlockCurves.CSS) else tween(0), label = "rule icon").value
}
