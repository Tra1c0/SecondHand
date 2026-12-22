// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.agentkeyboard.core.RgbArea
import dev.agentkeyboard.core.RgbColors
import dev.agentkeyboard.core.RgbEngine
import dev.agentkeyboard.core.RgbEngines
import dev.agentkeyboard.core.RgbTarget
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import helium314.keyboard.agent.RgbTexture
import helium314.keyboard.agent.DesignLook
import helium314.keyboard.compat.locale
import helium314.keyboard.agent.MyDesigns
import helium314.keyboard.agent.MyDesigns.Design
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.FileUtils
import helium314.keyboard.latin.utils.IntentUtils
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.dialogs.ColorPickerDialog
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.dialogs.InfoDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.roundToInt

/** Keeps the edited design across configuration changes (it holds no secrets, only look values). */
val designSaver = Saver<Design, String>(save = { Json.encodeToString(it) }, restore = { Json.decodeFromString(it) })

/**
 * Design editor (stage 23f2): every change shows at once in [DesignPreview] above the controls;
 * nothing is written before "Save and use". A picked image waits in a pending file until then.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AgentDesignEditor(initial: Design, isNew: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    var design by rememberSaveable(stateSaver = designSaver) { mutableStateOf(initial) }
    var pendingImage by rememberSaveable { mutableStateOf(false) }
    var imageVersion by remember { mutableIntStateOf(0) }
    var colorToPick by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var imageError by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pendingFile = remember { MyDesigns.pendingImageFile(context) }
    fun close() {
        pendingFile.delete()
        onClose()
    }
    fun requestClose() {
        if (design != initial || pendingImage) confirmDiscard = true else close()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode != Activity.RESULT_OK || uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    pendingFile.parentFile?.mkdirs()
                    FileUtils.copyContentUriToNewFile(uri, context, pendingFile)
                    MyDesigns.isImage(pendingFile)
                }.getOrDefault(false)
            }
            if (ok) {
                pendingImage = true
                design = design.copy(hasImage = true)
                imageVersion++
            } else {
                pendingFile.delete()
                imageError = true
            }
        }
    }
    val imageFile = if (pendingImage) pendingFile else MyDesigns.imageFile(context, design.id)
    val image = remember(design.hasImage, pendingImage, imageVersion) {
        if (design.hasImage) decodePreviewImage(imageFile) else null
    }
    val title = if (isNew) stringResource(R.string.agent_design_new) else stringResource(R.string.agent_design_edit)
    androidx.activity.compose.BackHandler(onBack = ::requestClose)
    AgentSettingsTheme {
        SearchSettingsScreen(::requestClose, title, emptyList()) {
        DesignPreview(design, image, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
                .testTag("agent_design_editor")
        ) {
            OutlinedTextField(
                value = design.name,
                onValueChange = { design = design.copy(name = it.take(40)) },
                label = { Text(stringResource(R.string.agent_design_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("agent_design_name"),
            )

            GroupTitle(R.string.agent_design_group_shape)
            Text(stringResource(R.string.agent_design_style), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MyDesigns.STYLES.forEach { style ->
                    FilterChip(
                        selected = design.style == style,
                        onClick = { design = design.copy(style = style) },
                        label = { Text(stringResource(styleLabel(style))) },
                        modifier = Modifier.testTag("agent_design_style_$style"),
                    )
                }
            }
            if (design.style != KeyboardTheme.STYLE_FLAT)
                SwitchRow(R.string.agent_design_borders, design.keyBorders, "agent_design_borders") {
                    design = design.copy(keyBorders = it)
                }
            if (design.style == KeyboardTheme.STYLE_FLAT || design.keyBorders) {
                SwitchRow(R.string.agent_design_corner_own, design.cornerRadius != null, "agent_design_corner_own") {
                    design = design.copy(cornerRadius = if (it) defaultCornerRadius(design.style) else null)
                }
                design.cornerRadius?.let { radius ->
                    SliderRow(stringResource(R.string.agent_design_corner, radius.roundToInt()), radius, MyDesigns.CORNER_RANGE,
                        steps = MyDesigns.CORNER_RANGE.endInclusive.toInt() - 1, default = defaultCornerRadius(design.style), tag = "agent_design_corner") {
                        design = design.copy(cornerRadius = it.roundToInt().toFloat())
                    }
                }
            }
            SliderRow(stringResource(R.string.agent_design_gap, (design.keyGap * 100).roundToInt()), design.keyGap,
                MyDesigns.GAP_RANGE, steps = 19, default = 1f, tag = "agent_design_gap") { design = design.copy(keyGap = round2(it)) }
            SliderRow(stringResource(R.string.agent_design_height, (design.keyHeight * 100).roundToInt()), design.keyHeight,
                MyDesigns.HEIGHT_RANGE, steps = 19, default = 1f, tag = "agent_design_height") { design = design.copy(keyHeight = round2(it)) }

            GroupTitle(R.string.agent_design_group_colors)
            val colors = remember(design) { MyDesigns.colors(context, design) }
            MyDesigns.COLOR_NAMES.forEach { name ->
                val shown = design.color(name) ?: colors.get(colorTypeOf(name))
                Row(
                    Modifier.fillMaxWidth().clickable { colorToPick = name }.padding(vertical = 8.dp)
                        .testTag("agent_design_color_$name"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.size(36.dp).background(Color(shown), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
                    Text(stringResource(colorLabel(name)), Modifier.padding(start = 16.dp))
                }
            }

            GroupTitle(R.string.agent_design_group_font)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf<String?>(null) + DesignLook.FONTS).forEach { font ->
                    FilterChip(
                        selected = design.font == font,
                        onClick = { design = design.copy(font = font) },
                        label = { Text(stringResource(fontLabel(font))) },
                        modifier = Modifier.testTag("agent_design_font_${font ?: "style"}"),
                    )
                }
            }

            GroupTitle(R.string.agent_design_group_image)
            Text(stringResource(R.string.agent_design_image_note), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    launcher.launch(IntentUtils.getResolvableTypeIntent(context, "image/*").setAction(Intent.ACTION_OPEN_DOCUMENT))
                }, modifier = Modifier.testTag("agent_design_image_pick")) { Text(stringResource(R.string.agent_design_image_pick)) }
                if (design.hasImage)
                    OutlinedButton(onClick = {
                        pendingFile.delete()
                        pendingImage = false
                        design = design.copy(hasImage = false)
                    }, modifier = Modifier.testTag("agent_design_image_remove")) { Text(stringResource(R.string.agent_design_image_remove)) }
            }

            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val saved = MyDesigns.save(context, design.copy(name = design.name.trim()), if (pendingImage) pendingFile else null)
                        // save already re-selects a design that is in use
                        if (MyDesigns.selectedId(context.prefs()) != saved.id) MyDesigns.select(context, saved)
                        close()
                    },
                    enabled = design.name.isNotBlank(),
                    modifier = Modifier.testTag("agent_design_save"),
                ) { Text(stringResource(R.string.agent_design_save)) }
                TextButton(onClick = ::requestClose) { Text(stringResource(R.string.agent_design_cancel)) }
            }
            if (!isNew)
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.padding(bottom = 24.dp).testTag("agent_design_delete")) {
                    Text(stringResource(R.string.agent_design_delete), color = MaterialTheme.colorScheme.error)
                }
        }
    }
    colorToPick?.let { name ->
        val colors = MyDesigns.colors(context, design)
        ColorPickerDialog(
            onDismissRequest = { colorToPick = null },
            initialColor = design.color(name) ?: colors.get(colorTypeOf(name)),
            title = stringResource(colorLabel(name)),
            showDefault = false,
            onDefault = {},
        ) { color -> design = design.copy(colors = design.colors + (name to color)) }
    }
    if (confirmDelete)
        ConfirmationDialog(
            onDismissRequest = { confirmDelete = false },
            onConfirmed = {
                MyDesigns.delete(context, design.id)
                close()
            },
            content = { Text(stringResource(R.string.agent_design_delete_confirm, initial.name)) },
            confirmButtonText = stringResource(R.string.delete),
        )
    if (confirmDiscard)
        ConfirmationDialog(
            onDismissRequest = { confirmDiscard = false },
            onConfirmed = ::close,
            content = { Text(stringResource(R.string.agent_design_discard)) },
        )
        if (imageError) InfoDialog(stringResource(R.string.agent_design_image_error)) { imageError = false }
    }
    // a pending image from an editor that was closed by the system does not belong to this one
    LaunchedEffect(Unit) { if (!pendingImage) pendingFile.delete() }
}

private fun round2(value: Float) = (value * 20).roundToInt() / 20f

@Composable
private fun GroupTitle(res: Int) {
    Text(
        stringResource(res),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun SwitchRow(res: Int, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(res), Modifier.weight(1f))
        Switch(checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, default: Float, tag: String, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        AgentSlider(value.coerceIn(range), onChange, valueRange = range, steps = steps, defaultValue = default, modifier = Modifier.testTag(tag))
    }
}

private fun styleLabel(style: String) = when (style) {
    KeyboardTheme.STYLE_MATERIAL -> R.string.agent_design_style_material
    KeyboardTheme.STYLE_FLAT -> R.string.agent_design_style_flat
    else -> R.string.agent_design_style_rounded
}

private fun fontLabel(font: String?) = when (font) {
    DesignLook.FONT_REGULAR -> R.string.agent_design_font_regular
    DesignLook.FONT_MEDIUM -> R.string.agent_design_font_medium
    DesignLook.FONT_BOLD -> R.string.agent_design_font_bold
    else -> R.string.agent_design_font_style
}

private fun colorLabel(name: String) = when (name) {
    KeyboardTheme.COLOR_BACKGROUND -> R.string.select_color_background
    KeyboardTheme.COLOR_KEYS -> R.string.select_color_key_background
    KeyboardTheme.COLOR_FUNCTIONAL_KEYS -> R.string.agent_design_color_functional
    KeyboardTheme.COLOR_TEXT -> R.string.select_color_key
    KeyboardTheme.COLOR_HINT_TEXT -> R.string.select_color_key_hint
    else -> R.string.agent_design_color_accent
}

private fun colorTypeOf(name: String) = when (name) {
    KeyboardTheme.COLOR_BACKGROUND -> ColorType.MAIN_BACKGROUND
    KeyboardTheme.COLOR_KEYS -> ColorType.KEY_BACKGROUND
    KeyboardTheme.COLOR_FUNCTIONAL_KEYS -> ColorType.FUNCTIONAL_KEY_BACKGROUND
    KeyboardTheme.COLOR_TEXT -> ColorType.KEY_TEXT
    KeyboardTheme.COLOR_HINT_TEXT -> ColorType.KEY_HINT_TEXT
    else -> ColorType.ACTION_KEY_BACKGROUND
}

/** Corner radius of the key shapes of each style in dp, as in their drawables. */
fun defaultCornerRadius(style: String): Float = when (style) {
    KeyboardTheme.STYLE_ROUNDED -> 10f
    KeyboardTheme.STYLE_FLAT -> 6f
    else -> 5f
}

/** Decodes [file] small enough for the preview (about 1000 px wide). */
internal fun decodePreviewImage(file: File): ImageBitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 1000) sample *= 2
    return runCatching {
        BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
    }.getOrNull()
}

/** What the preview draws, read from the same Colors object the keyboard would use. */
data class PreviewLook(
    val background: Int, val strip: Int, val key: Int, val functional: Int, val space: Int, val accent: Int,
    val label: Int, val functionalLabel: Int, val hint: Int, val spaceLabel: Int, val actionIcon: Int, val suggestion: Int,
    val keyBackgrounds: Boolean, val style: String, val cornerRadius: Float?, val gap: Float, val height: Float,
    val weight: FontWeight,
) {
    companion object {
        fun ofCurrent(context: Context): PreviewLook {
            val prefs = context.prefs()
            val colors = KeyboardTheme.getColorsForCurrentTheme(context)
            return fromColors(
                colors = colors,
                style = colors.themeStyle,
                keyBorders = colors.hasKeyBorders,
                cornerRadius = prefs.getFloat(DesignLook.PREF_CORNER_RADIUS, -1f).takeIf { it >= 0f && it.isFinite() },
                gap = prefs.getFloat(MyDesigns.GAP_KEY, 1f).coerceIn(MyDesigns.GAP_RANGE),
                height = prefs.getFloat(MyDesigns.HEIGHT_KEY, 1f).coerceIn(MyDesigns.HEIGHT_RANGE),
                font = prefs.getString(DesignLook.PREF_FONT, null),
            )
        }

        fun of(context: Context, design: Design): PreviewLook = fromColors(
            colors = MyDesigns.colors(context, design),
            style = design.style,
            keyBorders = design.keyBorders,
            cornerRadius = design.cornerRadius,
            gap = design.keyGap,
            height = design.keyHeight,
            font = design.font,
        )

        private fun fromColors(
            colors: helium314.keyboard.latin.common.Colors,
            style: String,
            keyBorders: Boolean,
            cornerRadius: Float?,
            gap: Float,
            height: Float,
            font: String?,
        ) = PreviewLook(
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
            keyBackgrounds = style == KeyboardTheme.STYLE_FLAT || keyBorders,
            style = style,
            cornerRadius = cornerRadius,
            gap = gap,
            height = height,
            weight = when (font) {
                DesignLook.FONT_REGULAR -> FontWeight.Normal
                DesignLook.FONT_MEDIUM -> FontWeight.Medium
                DesignLook.FONT_BOLD -> FontWeight.Bold
                else -> if (style == KeyboardTheme.STYLE_FLAT) FontWeight.Medium else FontWeight.Normal
            },
        )
    }
}

private const val STRIP_DP = 40
private const val ROW_DP = 50
private const val PADDING_DP = 6

/** Height of the preview for a key height scale. */
fun previewHeight(heightScale: Float): Dp = (STRIP_DP + PADDING_DP * 2 + ROW_DP * 4 * heightScale).dp

/**
 * Live preview of a design: suggestion strip, four rows of a German layout with hints on the top
 * row, shift and delete as function keys, a space bar with the language and Enter in the accent
 * colour. Colours come from [PreviewLook.of]; shapes, gaps, height and font from the design.
 */
@Composable
fun DesignPreview(design: Design, image: ImageBitmap?, modifier: Modifier = Modifier, light: PreviewLight? = null) {
    val context = LocalContext.current
    val look = remember(design) { PreviewLook.of(context, design) }
    DesignPreview(look, image, modifier, light)
}

@Composable
fun DesignPreview(look: PreviewLook, image: ImageBitmap?, modifier: Modifier = Modifier, light: PreviewLight? = null) {
    val measurer = rememberTextMeasurer()
    val description = stringResource(R.string.agent_design_preview)
    val configuration = LocalConfiguration.current
    val language = remember(configuration) { configuration.locale().let { it.getDisplayLanguage(it) } }
    Canvas(
        modifier.fillMaxWidth().height(previewHeight(look.height))
            .testTag("agent_design_preview")
            .semantics { contentDescription = description }
    ) { drawKeyboard(look, image, measurer, language, light) }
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

private fun DrawScope.drawKeyboard(look: PreviewLook, image: ImageBitmap?, measurer: TextMeasurer, language: String,
                                   light: PreviewLight? = null) {
    // not laid out yet (or squeezed to nothing): positions would divide by zero
    if (size.width <= 0f || size.height <= 0f) return
    drawRect(Color(look.background))
    if (image != null) drawCover(image)
    else drawRect(Color(look.strip), size = Size(size.width, STRIP_DP.dp.toPx()))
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
    // gaps as in HeliBoard: a share of the key width and row height, scaled by the gap setting
    val hGap = size.width * 0.018f * look.gap
    val vGap = rowHeight * 0.11f * look.gap
    val unit = (size.width - padding * 2) / 11f
    val ownRadius = look.cornerRadius?.dp?.toPx()
    val styleRadius = defaultCornerRadius(look.style).dp.toPx()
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
            val pill = (look.style == KeyboardTheme.STYLE_FLAT && (key.kind == PreviewKey.Kind.PILL || key.kind == PreviewKey.Kind.ENTER)) ||
                (look.style == KeyboardTheme.STYLE_ROUNDED && (key.kind == PreviewKey.Kind.FUNCTIONAL || key.kind == PreviewKey.Kind.PILL || key.kind == PreviewKey.Kind.ENTER))
            val radius = if (pill) rect.height / 2 else ownRadius ?: styleRadius
            val fill = when (key.kind) {
                PreviewKey.Kind.LETTER -> look.key
                PreviewKey.Kind.FUNCTIONAL, PreviewKey.Kind.PILL -> look.functional
                PreviewKey.Kind.SPACE -> look.space
                PreviewKey.Kind.ENTER -> look.accent
            }
            val shown = look.keyBackgrounds || key.kind == PreviewKey.Kind.ENTER
            val themeFill = if (shown) fill else android.graphics.Color.TRANSPARENT
            val litFill = if (fillLit) RgbColors.applyLight(themeFill, keyLight) else themeFill
            // without key backgrounds only Enter keeps its accent shape, as in the keyboard (unless lit)
            val shapeRadius = if (!look.keyBackgrounds) rect.height / 2 else radius
            if (fillLit && !solid) {
                // smooth light across the keys (29b) and texture detail (29c), as on the keyboard
                if (shown) drawRoundRect(Color(themeFill), rect.topLeft, rect.size, CornerRadius(shapeRadius, shapeRadius))
                val k = keysEngine!!
                val tileAlpha = if (light!!.keys.hasTile) RgbColors.alpha(keyLight) / 255f else 0f
                val highlight = k.keyHighlight(keyId, now)
                drawIntoCanvas {
                    light.keys.drawRoundRect(it.nativeCanvas, rect.left, rect.top, rect.right, rect.bottom, shapeRadius, k.keyFactor(keyId, now), tileAlpha)
                }
                if (highlight > 0f) drawRoundRect(Color.White.copy(alpha = highlight), rect.topLeft, rect.size, CornerRadius(shapeRadius, shapeRadius))
            } else if (shown || fillLit) {
                drawRoundRect(Color(litFill), rect.topLeft, rect.size, CornerRadius(shapeRadius, shapeRadius))
                if (fillLit && light!!.keys.hasTile)
                    drawIntoCanvas { light.keys.drawRoundRect(it.nativeCanvas, rect.left, rect.top, rect.right, rect.bottom, shapeRadius, 0f, RgbColors.alpha(keyLight) / 255f) }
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
            drawLabel(measurer, text, rect, color, fontSize, look.weight)
            key.hint?.let { hint ->
                val hintColor = if (keyLit) RgbColors.label(look.hint, labelLight, labelLit, dev.agentkeyboard.core.Seen.of(behind)) else look.hint
                val layout = measurer.measure(hint, TextStyle(color = Color(hintColor), fontSize = (rowHeight * 0.2f).toSp(), fontWeight = look.weight))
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

private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, rect: Rect, color: Int, fontSize: Float, weight: FontWeight) {
    if (text.isEmpty()) return
    val layout = measurer.measure(text, TextStyle(color = Color(color), fontSize = fontSize.toSp(), fontWeight = weight), maxLines = 1)
    val left = rect.left + (rect.width - layout.size.width) / 2
    val top = rect.top + (rect.height - layout.size.height) / 2
    clipRect(rect.left, rect.top, rect.right, rect.bottom) { drawText(layout, topLeft = Offset(left, top)) }
}

/** Draws [image] aspect-preserving center-cropped over the whole preview. */
private fun DrawScope.drawCover(image: ImageBitmap) {
    val vw = size.width
    val vh = size.height
    if (vw <= 0f || vh <= 0f || image.width <= 0 || image.height <= 0) return
    val targetAspect = vw / vh
    val imageAspect = image.width.toFloat() / image.height
    val srcOffset: androidx.compose.ui.unit.IntOffset
    val srcSize: IntSize
    if (imageAspect > targetAspect) {
        val w = (image.height * targetAspect).roundToInt().coerceIn(1, image.width)
        srcOffset = androidx.compose.ui.unit.IntOffset((image.width - w) / 2, 0)
        srcSize = IntSize(w, image.height)
    } else {
        val h = (image.width / targetAspect).roundToInt().coerceIn(1, image.height)
        srcOffset = androidx.compose.ui.unit.IntOffset(0, (image.height - h) / 2)
        srcSize = IntSize(image.width, h)
    }
    drawImage(
        image = image,
        srcOffset = srcOffset,
        srcSize = srcSize,
        dstSize = IntSize(vw.roundToInt().coerceAtLeast(1), vh.roundToInt().coerceAtLeast(1)),
    )
}
