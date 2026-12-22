// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.agentkeyboard.core.RgbArea
import dev.agentkeyboard.core.RgbColors
import dev.agentkeyboard.core.RgbEngine
import dev.agentkeyboard.core.RgbEngines
import dev.agentkeyboard.core.RgbTarget
import helium314.keyboard.agent.BlockLooks
import helium314.keyboard.agent.RgbTexture
import helium314.keyboard.compat.locale
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.utils.prefs

/** What the preview draws, read from the same Colors object the keyboard would use. */
data class PreviewLook(
    val background: Int, val strip: Int, val key: Int, val functional: Int, val space: Int, val accent: Int,
    val label: Int, val functionalLabel: Int, val hint: Int, val spaceLabel: Int, val actionIcon: Int, val suggestion: Int,
    val height: Float,
) {
    companion object {
        fun ofCurrent(context: Context): PreviewLook = of(KeyboardTheme.getColorsForCurrentTheme(context),
            context.prefs().getFloat(BlockLooks.HEIGHT_KEY, 1f).coerceIn(BlockLooks.HEIGHT_RANGE))

        fun of(colors: Colors, height: Float) = PreviewLook(
            background = colors.get(ColorType.MAIN_BACKGROUND),
            strip = colors.get(ColorType.STRIP_BACKGROUND),
            key = colors.get(ColorType.KEY_BACKGROUND),
            functional = colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND),
            space = colors.get(ColorType.SPACE_BAR_BACKGROUND),
            accent = colors.get(ColorType.ACTION_KEY_BACKGROUND),
            label = colors.get(ColorType.KEY_TEXT),
            functionalLabel = colors.get(ColorType.FUNCTIONAL_KEY_TEXT),
            hint = colors.get(ColorType.KEY_HINT_TEXT),
            spaceLabel = colors.get(ColorType.SPACE_BAR_TEXT),
            actionIcon = colors.get(ColorType.ACTION_KEY_ICON),
            suggestion = colors.get(ColorType.SUGGESTED_WORD),
            height = height,
        )
    }
}

private const val STRIP_DP = 40
private const val ROW_DP = 50
private const val PADDING_DP = 6

/** Height of the preview for a key height scale. */
fun previewHeight(heightScale: Float): Dp = (STRIP_DP + PADDING_DP * 2 + ROW_DP * 4 * heightScale).dp

/**
 * Live preview of the RGB pages: suggestion strip, four rows of a German layout with hints on the top row, shift and delete
 * as function keys, a space bar with the language and Enter in the accent colour, in the colours and height of [look].
 */
@Composable
fun KeyboardPreview(look: PreviewLook, modifier: Modifier = Modifier, light: PreviewLight? = null) {
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.agent_keyboard_preview)
    val configuration = LocalConfiguration.current
    val language = remember(configuration) { configuration.locale().let { it.getDisplayLanguage(it) } }
    Canvas(
        modifier.fillMaxWidth().height(previewHeight(look.height))
            .testTag("agent_keyboard_preview")
            .semantics { contentDescription = description }
    ) { drawKeyboard(look, measurer, language, light) }
}

/**
 * RGB light for the preview (stage 26, own looks and textures 29): the same engines, textures and
 * colour rules as the keyboard ([helium314.keyboard.agent.RgbKeyPainter]). [pendingTaps] are taps
 * in preview pixels; drawing hands each to the engines with the key under it and removes it.
 * [timeMs] is read only while drawing, so an animation clock in a Compose state only redraws the
 * preview and does not recompose the page around it.
 */
class PreviewLight(
    val engines: RgbEngines, val timeMs: () -> Long, val pendingTaps: MutableList<Offset> = mutableListOf(),
    // kept by the caller across changed engines: the grids come from the background and stay until the next one is ready
    internal val background: RgbTexture = RgbTexture(), internal val keys: RgbTexture = RgbTexture(),
) {
    val settings get() = engines.settings
    fun lit(area: RgbArea) = settings.enabled && area in settings.areas
    fun engine(target: RgbTarget): RgbEngine = engines.forTarget(target)
}

private class PreviewKey(val label: String, val width: Float, val kind: Kind, val hint: String? = null) {
    enum class Kind { LETTER, FUNCTIONAL, PILL, SPACE, ENTER }
}

private val ROWS = listOf(
    "qwertzuiopü".map { PreviewKey(it.toString(), 1f, PreviewKey.Kind.LETTER) }
        .mapIndexed { i, k -> if (i < 10) PreviewKey(k.label, 1f, k.kind, ((i + 1) % 10).toString()) else k },
    "asdfghjklöä".map { PreviewKey(it.toString(), 1f, PreviewKey.Kind.LETTER) },
    listOf(PreviewKey("⇧", 1.5f, PreviewKey.Kind.FUNCTIONAL)) + "yxcvbnm".map { PreviewKey(it.toString(), 1f, PreviewKey.Kind.LETTER) } +
        PreviewKey("⌫", 1.5f, PreviewKey.Kind.FUNCTIONAL),
    listOf(
        PreviewKey("?123", 1.5f, PreviewKey.Kind.PILL), PreviewKey(",", 1f, PreviewKey.Kind.LETTER),
        PreviewKey("", 5f, PreviewKey.Kind.SPACE), PreviewKey(".", 1f, PreviewKey.Kind.LETTER),
        PreviewKey("↵", 1.5f, PreviewKey.Kind.ENTER),
    ),
)

private fun DrawScope.drawKeyboard(look: PreviewLook, measurer: TextMeasurer, language: String, light: PreviewLight? = null) {
    // not laid out yet (or squeezed to nothing): positions would divide by zero
    if (size.width <= 0f || size.height <= 0f) return
    drawRect(Color(look.background))
    drawRect(Color(look.strip), size = Size(size.width, STRIP_DP.dp.toPx()))
    val stripHeight = STRIP_DP.dp.toPx()
    val keysHeight = (size.height - stripHeight).coerceAtLeast(1f)
    val engines = light?.engines
    val now = light?.timeMs?.invoke() ?: 0L
    engines?.aspect = keysHeight / size.width
    val settings = light?.settings
    val keyboardLayer = settings != null && settings.lights(RgbTarget.BACKGROUND)
    val backgroundLayer = settings != null && settings.lights(RgbTarget.KEYS)
    val labelLayer = settings != null && settings.lights(RgbTarget.LABELS)
    val solid = settings?.solidKeys == true
    val keysEngine = light?.engine(RgbTarget.KEYS)
    val backEngine = light?.engine(RgbTarget.BACKGROUND)
    val labelEngine = light?.engine(RgbTarget.LABELS)
    if (light != null && backEngine != null && keyboardLayer) {
        // the same smooth light and texture detail as the keyboard background
        light.background.update(backEngine, 0f, stripHeight, size.width, keysHeight, now, -1)
        drawIntoCanvas { light.background.drawRect(it.nativeCanvas, 0f, stripHeight, size.width, size.height, backEngine.overlayStrength(now)) }
    }
    if (light != null && keysEngine != null && backgroundLayer)
        light.keys.update(keysEngine, 0f, stripHeight, size.width, keysHeight, now, RgbEngine.FIELD_KEYS)
    // strip: three suggestions
    listOf("Hallo", "danke", "gern").forEachIndexed { i, word ->
        val center = size.width * (i * 2 + 1) / 6f
        val wordColor = if (light != null && light.lit(RgbArea.SUGGESTIONS))
            RgbColors.label(look.suggestion, light.engine(RgbTarget.SUGGESTIONS).light(center / size.width, 0f, -1, now), true,
                // the strip colour as seen: over the keyboard background (it may be translucent)
                dev.agentkeyboard.core.Seen.over(look.strip, dev.agentkeyboard.core.Seen.of(look.background)))
        else look.suggestion
        val layout = measurer.measure(word, TextStyle(color = Color(wordColor), fontSize = 15.sp))
        drawText(layout, topLeft = Offset(center - layout.size.width / 2f, (stripHeight - layout.size.height) / 2f))
    }
    val padding = PADDING_DP.dp.toPx()
    val rowHeight = (size.height - stripHeight - padding * 2) / ROWS.size
    val hGap = size.width * 0.018f
    val vGap = rowHeight * 0.11f
    val unit = (size.width - padding * 2) / 11f
    val keyRadius = 6.dp.toPx()
    ROWS.forEachIndexed { rowIndex, row ->
        val rowWidth = row.sumOf { it.width.toDouble() }.toFloat() * unit
        var x = (size.width - rowWidth) / 2
        val top = stripHeight + padding + rowIndex * rowHeight
        row.forEachIndexed { keyIndex, key ->
            val rect = Rect(x + hGap / 2, top + vGap / 2, x + key.width * unit - hGap / 2, top + rowHeight - vGap / 2)
            x += key.width * unit
            val keyId = rowIndex * 100 + keyIndex
            val cx = rect.center.x / size.width
            val cy = (rect.center.y - stripHeight) / keysHeight
            light?.pendingTaps?.removeAll { tap ->
                val hit = tap.x >= rect.left - hGap / 2 && tap.x < rect.right + hGap / 2 && tap.y >= rect.top - vGap / 2 && tap.y < rect.bottom + vGap / 2
                if (hit) engines?.tap(cx, cy, keyId, now)
                hit
            }
            val area = when (key.kind) {
                PreviewKey.Kind.SPACE -> RgbArea.SPACE
                PreviewKey.Kind.LETTER -> if (key.label == "," || key.label == ".") RgbArea.FUNCTIONAL else RgbArea.LETTERS
                else -> RgbArea.FUNCTIONAL
            }
            val inArea = light != null && light.lit(area)
            val fillLit = inArea && backgroundLayer
            val labelLit = inArea && labelLayer
            // as on the keyboard: labels stay readable whenever something behind them is lit
            val keyLit = fillLit || labelLit || keyboardLayer
            val keyLight = if (fillLit) keysEngine!!.light(cx, cy, keyId, now) else 0
            val labelLight = if (labelLit) labelEngine!!.light(cx, cy, keyId, now) else 0
            val pill = key.kind == PreviewKey.Kind.PILL || key.kind == PreviewKey.Kind.ENTER
            val radius = if (pill) rect.height / 2 else keyRadius
            val fill = when (key.kind) {
                PreviewKey.Kind.LETTER -> look.key
                PreviewKey.Kind.FUNCTIONAL, PreviewKey.Kind.PILL -> look.functional
                PreviewKey.Kind.SPACE -> look.space
                PreviewKey.Kind.ENTER -> look.accent
            }
            val litFill = if (fillLit) RgbColors.applyLight(fill, keyLight) else fill
            if (fillLit && !solid) {
                // smooth light across the keys (29b) and texture detail (29c), as on the keyboard
                drawRoundRect(Color(fill), rect.topLeft, rect.size, CornerRadius(radius, radius))
                val k = keysEngine!!
                val tileAlpha = if (light!!.keys.hasTile) RgbColors.alpha(keyLight) / 255f else 0f
                val highlight = k.keyHighlight(keyId, now)
                drawIntoCanvas {
                    light.keys.drawRoundRect(it.nativeCanvas, rect.left, rect.top, rect.right, rect.bottom, radius, k.keyFactor(keyId, now), tileAlpha)
                }
                if (highlight > 0f) drawRoundRect(Color.White.copy(alpha = highlight), rect.topLeft, rect.size, CornerRadius(radius, radius))
            } else {
                drawRoundRect(Color(litFill), rect.topLeft, rect.size, CornerRadius(radius, radius))
                if (fillLit && light!!.keys.hasTile)
                    drawIntoCanvas { light.keys.drawRoundRect(it.nativeCanvas, rect.left, rect.top, rect.right, rect.bottom, radius, 0f, RgbColors.alpha(keyLight) / 255f) }
            }
            val themeColor = when (key.kind) {
                PreviewKey.Kind.ENTER -> look.actionIcon
                PreviewKey.Kind.FUNCTIONAL, PreviewKey.Kind.PILL -> look.functionalLabel
                PreviewKey.Kind.SPACE -> look.spaceLabel
                PreviewKey.Kind.LETTER -> look.label
            }
            val keyboardBack = if (backEngine != null && keyboardLayer)
                RgbColors.applyLight(look.background or 0xFF000000.toInt(), backEngine.light(cx, cy, -1, now)) else look.background
            var behind = RgbColors.over(litFill, keyboardBack)
            if (fillLit && light!!.keys.hasTile) behind = RgbColors.over(withAlpha(light.keys.tileMean, RgbColors.alpha(keyLight) / 255f), behind)
            val color = if (keyLit) RgbColors.label(themeColor, labelLight, labelLit, dev.agentkeyboard.core.Seen.of(behind)) else themeColor
            val text = if (key.kind == PreviewKey.Kind.SPACE) language else key.label
            val fontSize = when (key.kind) {
                PreviewKey.Kind.SPACE, PreviewKey.Kind.PILL -> rowHeight * 0.26f
                else -> rowHeight * 0.42f
            }
            drawLabel(measurer, text, rect, color, fontSize)
            key.hint?.let { hint ->
                val hintColor = if (keyLit) RgbColors.label(look.hint, labelLight, labelLit, dev.agentkeyboard.core.Seen.of(behind)) else look.hint
                val layout = measurer.measure(hint, TextStyle(color = Color(hintColor), fontSize = (rowHeight * 0.2f).toSp(), fontWeight = FontWeight.Medium))
                drawText(layout, topLeft = Offset(rect.right - layout.size.width - rect.width * 0.12f, rect.top + rect.height * 0.04f))
            }
        }
    }
    // a tap between the keys or on the strip still starts ripples and the reactive light
    light?.pendingTaps?.let { taps ->
        taps.forEach { engines?.tap(it.x / size.width, (it.y - stripHeight) / keysHeight, -1, now) }
        taps.clear()
    }
}

private fun withAlpha(color: Int, factor: Float) = (((color ushr 24) * factor.coerceIn(0f, 1f)).toInt() shl 24) or (color and 0xFFFFFF)

private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, rect: Rect, color: Int, fontSize: Float) {
    if (text.isEmpty()) return
    val layout = measurer.measure(text, TextStyle(color = Color(color), fontSize = fontSize.toSp(), fontWeight = FontWeight.Medium), maxLines = 1)
    val left = rect.left + (rect.width - layout.size.width) / 2
    val top = rect.top + (rect.height - layout.size.height) / 2
    clipRect(rect.left, rect.top, rect.right, rect.bottom) { drawText(layout, topLeft = Offset(left, top)) }
}
