// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R
import helium314.keyboard.settings.SettingsDestination
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Stage 38a: colours and types of the first settings design (mockup docs/referenzen/einstellungen-mockup). The pages draw
 * the Block look since stage 134 (BlockSettingsKit.kt); what is left here are the seven areas, the theme and the cards of
 * the frame rate on the RGB page.
 */

/** Colours, radii and sizes of the mockup. */
object AgentSettingsTokens {
    val Background = Color(0xFF0B0B0F)
    val Card = Color(0xFF18181D)
    val Border = Color(0xFF2A2A31)
    val Text = Color(0xFFF2F2F5)
    val Muted = Color(0xFFA3A3AD)
    val Button = Color(0xFF1E1E24)
    val ChipBorder = Color(0xFF33333B)
    /** Text on gradients and on the light button. */
    val OnGradient = Color(0xFF0B0B0F)

    val ChoiceRadius = 22.dp
    /** Minimum touch size (Material and WCAG 2.2 AAA ask for 48 dp; stage 69 raised it from 44 dp). */
    val MinTouch = 48.dp
}

/** Text styles of the mockup; headings stand in for Space Grotesk, the rest for Inter. */
object AgentSettingsType {
    private val heading = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold)
    private val body = TextStyle(fontFamily = FontFamily.Default)
    val SpacedTitle = heading.copy(fontSize = 20.sp, letterSpacing = 1.5.sp)
    val ChoiceLabel = heading.copy(fontSize = 19.sp, letterSpacing = 3.sp)
    val Small = body.copy(fontSize = 12.5.sp)
}

/**
 * The seven areas of the settings with their texts. [route] is the navigation route of the area page; the start
 * page lays the tiles out as LOOK wide, two in a row, two in a row, AI wide, SYSTEM wide ([wide]).
 */
enum class SettingsArea(
    val route: String,
    @StringRes val title: Int,
    @StringRes val tileSubtitle: Int,
    @StringRes val subtitle: Int,
    val wide: Boolean,
) {
    LOOK(SettingsDestination.AreaLook, R.string.agent_area_look, R.string.agent_area_look_tile, R.string.agent_area_look_sub, true),
    TYPING(SettingsDestination.AreaTyping, R.string.agent_area_typing, R.string.agent_area_typing_tile, R.string.agent_area_typing_sub, false),
    KEYS(SettingsDestination.AreaKeys, R.string.agent_area_keys, R.string.agent_area_keys_tile, R.string.agent_area_keys_sub, false),
    GESTURES(SettingsDestination.AreaGestures, R.string.agent_area_gestures, R.string.agent_area_gestures_tile, R.string.agent_area_gestures_sub, false),
    BAR(SettingsDestination.AreaBar, R.string.agent_area_bar, R.string.agent_area_bar_tile, R.string.agent_area_bar_sub, false),
    AI(SettingsDestination.AreaAi, R.string.agent_area_ai, R.string.agent_area_ai_tile, R.string.agent_area_ai_sub, true),
    SYSTEM(SettingsDestination.AreaSystem, R.string.agent_area_system, R.string.agent_area_system_tile, R.string.agent_area_system_sub, true);

    companion object {
        fun ofRoute(route: String?): SettingsArea? = entries.firstOrNull { it.route == route }
    }
}

/**
 * A CSS `linear-gradient(<angle>deg, ...)`: 0° points up, 90° right, and the gradient line is as
 * long as CSS makes it, so the first and last colour sit exactly in the corners.
 */
fun cssGradient(angle: Float, from: Color, to: Color): Brush = cssGradient(angle, listOf(0f to from, 1f to to))

fun cssGradient(angle: Float, stops: List<Pair<Float, Color>>): Brush = CssGradient(angle, stops)

private class CssGradient(private val angle: Float, private val stops: List<Pair<Float, Color>>) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val rad = Math.toRadians(angle.toDouble())
        val dx = sin(rad).toFloat()
        val dy = -cos(rad).toFloat()
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val delta = Offset(dx * half, dy * half)
        return LinearGradientShader(center - delta, center + delta, stops.map { it.second }, stops.map { it.first })
    }
    override fun equals(other: Any?) = other is CssGradient && other.angle == angle && other.stops == stops
    override fun hashCode() = angle.hashCode() * 31 + stops.hashCode()
}

/**
 * Dark scheme of the mockup for the new pages and for the upstream search results shown on them. With [block] (stage
 * 115c) the scheme takes the colours of that Block look, and the kit's sections, rows, back button, hero and choices
 * draw themselves in it ([LocalBlockLook]).
 */
@Composable
fun AgentSettingsTheme(block: BlockSettingsLook? = LocalBlockLook.current, content: @Composable () -> Unit) {
    val t = AgentSettingsTokens
    val scheme = if (block == null) darkColorScheme(
        primary = t.Text, onPrimary = t.OnGradient,
        background = t.Background, onBackground = t.Text,
        surface = t.Background, onSurface = t.Text, onSurfaceVariant = t.Muted,
        surfaceContainer = t.Card, surfaceContainerHigh = t.Card, surfaceContainerHighest = t.Button,
        surfaceVariant = t.Card, outline = t.ChipBorder, outlineVariant = t.Border,
    ) else darkColorScheme(
        primary = block.lit, onPrimary = block.onLit,
        background = block.ground, onBackground = block.ink,
        surface = block.ground, onSurface = block.ink, onSurfaceVariant = block.dim,
        surfaceContainer = block.stone, surfaceContainerHigh = block.stone, surfaceContainerHighest = block.stone,
        surfaceVariant = block.stone, outline = block.dim, outlineVariant = block.dim.copy(alpha = 0.35f),
        primaryContainer = block.lit, onPrimaryContainer = block.onLit, secondary = block.lit, onSecondary = block.onLit,
        secondaryContainer = block.raised, onSecondaryContainer = block.ink, tertiary = block.lit, onTertiary = block.onLit,
        tertiaryContainer = block.raised, onTertiaryContainer = block.ink, surfaceTint = block.stone,
    )
    MaterialTheme(colorScheme = scheme,
        typography = if (block == null) MaterialTheme.typography else blockTypography(MaterialTheme.typography), shapes = MaterialTheme.shapes) {
        CompositionLocalProvider(LocalContentColor provides (block?.ink ?: t.Text), LocalBlockLook provides block, content = content)
    }
}

/** Opacity of a row that cannot be used now (greyed out, with its reason as summary). */
const val DISABLED_ROW_ALPHA = 0.5f

/** Least opacity of the gradient of a choice that is not chosen; see [choiceDim]. */
const val CHOICE_DIM_ALPHA = 0.7f

/** Opacity of a whole choice that cannot be chosen, text included (WCAG 1.4.3 exempts inactive controls). */
const val CHOICE_DISABLED_ALPHA = 0.35f

/** Contrast the dark text of a choice keeps on its gradient: WCAG AA for the 12.5 sp hint (the label needs 3:1). */
const val CHOICE_MIN_CONTRAST = 4.5f

/** Aimed above [CHOICE_MIN_CONTRAST]: the drawn colours are rounded to 8 bits per channel. */
private const val CONTRAST_MARGIN = 0.1f

/** WCAG 2 contrast ratio of two opaque colours. */
fun contrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** The least contrast of [text] on the gradient [from] → [to] drawn at [alpha] over [base] (sampled, interpolated in sRGB like the shader). */
private fun leastContrast(from: Color, to: Color, alpha: Float, base: Color, text: Color): Float {
    var least = Float.MAX_VALUE
    for (i in 0..20) {
        val t = i / 20f
        val c = Color(from.red + (to.red - from.red) * t, from.green + (to.green - from.green) * t, from.blue + (to.blue - from.blue) * t)
        least = minOf(least, contrastRatio(text, c.copy(alpha = alpha).compositeOver(base)))
    }
    return least
}

/**
 * The text colour of a choice card on its gradient [from] → [to]: the dark
 * [OnGradient][AgentSettingsTokens.OnGradient] where it keeps [CHOICE_MIN_CONTRAST] (plus the
 * rounding margin) on the whole gradient at full opacity, otherwise the light
 * [Text][AgentSettingsTokens.Text]. The grey cards of the mockup (AUS, NICHTS, AUSGEBLENDET,
 * FLACHER LOOK) reach only 1.74:1 with dark text; they get light text (owner, 2026-11-14).
 */
fun choiceText(from: Color, to: Color): Color =
    if (leastContrast(from, to, 1f, from, AgentSettingsTokens.OnGradient) >= CHOICE_MIN_CONTRAST + CONTRAST_MARGIN) AgentSettingsTokens.OnGradient
    else AgentSettingsTokens.Text

/**
 * Opacity of the gradient of a choice card over [base] (the card behind it). Chosen or not
 * [enabled]: 1 (an inactive card fades as a whole, [choiceSurface]). Otherwise the first opacity
 * from [CHOICE_DIM_ALPHA] up in steps of 0.01 at which [text] keeps [CHOICE_MIN_CONTRAST] (plus a
 * margin for rounding) on every point of the gradient. If no opacity reaches it, the one that comes
 * closest on the dark card: 1 for dark text (a gradient too dark for it is not dimmed further),
 * [CHOICE_DIM_ALPHA] for light text ([choiceText] of a grey card), which gains contrast the more
 * the dark card shows through. The text itself is never dimmed.
 */
fun choiceDim(selected: Boolean, from: Color, to: Color, base: Color, enabled: Boolean = true, text: Color = choiceText(from, to)): Float {
    if (selected || !enabled) return 1f
    for (percent in (CHOICE_DIM_ALPHA * 100).roundToInt()..100) {
        val alpha = percent / 100f
        if (leastContrast(from, to, alpha, base, text) >= CHOICE_MIN_CONTRAST + CONTRAST_MARGIN) return alpha
    }
    return if (text.luminance() > 0.5f) CHOICE_DIM_ALPHA else 1f
}

/**
 * The surface of a choice card (the frame rate of the RGB page): the 120° gradient in [ChoiceRadius][AgentSettingsTokens.ChoiceRadius], chosen
 * at full opacity with a 3 dp outline in [outline] 2 dp outside (CSS outline-offset, drawn before
 * the clip), otherwise the gradient alone at [choiceDim] over [base] while the text above stays
 * opaque (no alpha layer); the text on it is [choiceText] of the same gradient. A card that is not
 * [enabled] fades as a whole to [CHOICE_DISABLED_ALPHA].
 * [glow]: slot of the glowing pill (42 × 22 dp, 14 dp from the top, 18 + 40 dp × slot from the
 * end), dimmed like the gradient; null for none.
 */
fun Modifier.choiceSurface(
    selected: Boolean,
    from: Color,
    to: Color,
    outline: Color,
    base: Color = AgentSettingsTokens.Card,
    enabled: Boolean = true,
    glow: Int? = null,
): Modifier {
    val dim = choiceDim(selected, from, to, base, enabled)
    return drawWithContent {
        drawContent()
        if (selected) {
            val w = 3.dp.toPx(); val off = 2.dp.toPx() + w / 2
            drawRoundRect(outline, topLeft = Offset(-off, -off), size = Size(size.width + 2 * off, size.height + 2 * off),
                cornerRadius = CornerRadius(AgentSettingsTokens.ChoiceRadius.toPx() + off), style = Stroke(w))
        }
    }
        .then(if (enabled) Modifier else Modifier.alpha(CHOICE_DISABLED_ALPHA))
        .clip(RoundedCornerShape(AgentSettingsTokens.ChoiceRadius))
        .background(cssGradient(120f, from, to), alpha = dim)
        .then(if (glow == null) Modifier else Modifier.drawBehind {
            val w = 42.dp.toPx()
            val end = (18.dp + 40.dp * glow).toPx()
            val x = if (layoutDirection == LayoutDirection.Rtl) end else size.width - end - w
            drawRoundRect(Color.White.copy(alpha = 0.75f * dim), topLeft = Offset(x, 14.dp.toPx()), size = Size(w, 22.dp.toPx()),
                cornerRadius = CornerRadius(11.dp.toPx()))
        })
}

/** One of the quick toggles of the start page ([BlockChips]). */
class ChipItem(val label: String, val checked: Boolean, val onToggle: (Boolean) -> Unit, val tag: String = label)

const val BACK_TAG = "agent_settings_back"
const val HERO_TAG = "agent_area_hero"
const val TILE_TAG = "agent_area_tile_"
const val CHIP_TAG = "agent_chip_"
const val CHOICE_TAG = "agent_choice_"
