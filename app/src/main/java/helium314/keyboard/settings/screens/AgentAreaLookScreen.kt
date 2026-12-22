// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.os.ConfigurationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.agentkeyboard.core.RgbSettings
import dev.agentkeyboard.core.RgbTarget
import helium314.keyboard.agent.BlockLooks
import helium314.keyboard.agent.RgbLighting
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.settings.preferences.CustomFontPreference
import helium314.keyboard.settings.preferences.KeyboardScalePreference
import helium314.keyboard.settings.preferences.SwitchPreference
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Stage 38b: the area page "Aussehen", 1:1 after docs/referenzen/einstellungen-mockup/Aussehen.dc.html.
 * Every row shows the real value and opens the existing upstream dialog or preference rows; the
 * switch of the navigation bar and the RGB switch write the real preferences. What has no row of its own (custom
 * icons, space bar text, bottom row height) stays on the old appearance page behind "Alle Aussehen-Einstellungen".
 * Stage 127: the design card offers the four Block looks, the only designs; key gap, background image and day/night
 * are gone with the others.
 */

@Composable
fun AgentAreaLookScreen(onNavigate: (String) -> Unit, onClickBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.prefs()
    // recompose when a preference changes elsewhere (SettingsActivity counts) or here (P121)
    val changed = (context.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    var written by remember { mutableIntStateOf(0) }
    if ((changed?.value ?: 0) + written < 0) Log.v("irrelevant", "read both counters to recompose on a change")
    // own font and emoji font are files: loading one changes no preference (P146).
    // The file picker pauses the activity, so re-read on resume; a write from an open group dialog
    // also counts here when no SettingsActivity counts it (tests).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, prefs) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) written++ }
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> written++ }
        lifecycle.addObserver(observer)
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            lifecycle.removeObserver(observer)
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
    val area = SettingsArea.LOOK
    val settings = remember { createAppearanceSettings(context).associateBy { it.key } }
    fun bump() { written++ }
    AgentSettingsTheme {
        Column(
            Modifier.fillMaxSize().background(AgentSettingsTokens.Background).windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(start = AgentSettingsTokens.PagePadding, end = AgentSettingsTokens.PagePadding, top = 16.dp, bottom = 32.dp)
                .testTag(AREA_TAG + area.route),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BackHeader(onClickBack)
            AreaHero(area)
            // the sections read the preferences themselves: the version makes them recompose after a change
            val version = written + (changed?.value ?: 0)
            LooksCard(prefs, version, ::bump)
            RgbCard(prefs, version, onOpen = { onNavigate(SettingsDestination.AgentRgb) }, onChanged = ::bump)
            SizeSection(prefs, settings, version, ::bump)
            FontSection(context, prefs, settings, version, ::bump)
            MoreSection(prefs, version, onNavigate, ::bump)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Looks

/** The four Block looks; a tap changes only the colours ([BlockLooks.select]). */
@Composable
private fun LooksCard(prefs: SharedPreferences, version: Int, onPicked: () -> Unit) {
    val context = LocalContext.current
    val chosen = remember(version) { BlockLooks.current(prefs) }
    FeatureCard(stringResource(R.string.agent_look_designs), hint = stringResource(R.string.agent_look_designs_hint), gap = 14.dp) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BlockStyle.Look.entries.chunked(COLUMNS).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { look ->
                        LookTile(look, look == chosen, Modifier.weight(1f)) {
                            if (look != chosen) { BlockLooks.select(context, look); onPicked() }
                        }
                    }
                }
            }
        }
    }
}

/** Tile of the mockup: inset with a 2 dp border (area colour when chosen), 58 dp swatch, name. */
@Composable
private fun LookTile(look: BlockStyle.Look, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val t = AgentSettingsTokens
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(t.Inset).border(2.dp, if (chosen) SettingsArea.LOOK.to else TILE_BORDER, shape)
            .selectable(selected = chosen, role = Role.RadioButton, onClick = onClick)
            .padding(8.dp).testTag(LOOK_TILE_TAG + look.theme),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LookSwatch(BlockSettingsLook.of(look))
        Text(look.theme.getStringResourceOrName("theme_name_", LocalContext.current),
            style = AgentSettingsType.Small.copy(fontWeight = FontWeight.SemiBold), color = t.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Three rows of stones in the colours of [look]: letters, and a bottom row with the lit Enter. */
@Composable
private fun LookSwatch(look: BlockSettingsLook) {
    Canvas(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(14.dp))) {
        val pad = 5.dp.toPx()
        val joint = 2.dp.toPx()
        val width = size.width - pad * 2
        val height = (size.height - pad * 2 - joint * 2) / 3
        if (width <= 0f || height <= 0f) return@Canvas
        drawRect(look.ground)
        listOf(List(6) { 1f }, List(6) { 1f }, listOf(1f, 4f, 1f)).forEachIndexed { r, keys ->
            val unit = (width - joint * (keys.size - 1)) / keys.sum()
            var x = pad
            keys.forEachIndexed { i, weight ->
                val enter = r == 2 && i == keys.lastIndex
                val radius = if (enter) height / 2 else 3.dp.toPx()
                drawRoundRect(if (enter) look.lit else look.miniLetter, Offset(x, pad + r * (height + joint)), Size(weight * unit, height), CornerRadius(radius))
                x += weight * unit + joint
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// RGB light

@Composable
private fun RgbCard(prefs: SharedPreferences, version: Int, onOpen: () -> Unit, onChanged: () -> Unit) {
    val t = AgentSettingsTokens
    val area = SettingsArea.LOOK
    val rgb = remember(version) { RgbLighting.read(prefs) }
    val title = stringResource(R.string.agent_look_rgb)
    val shape = RoundedCornerShape(t.CardRadius)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(t.Card).border(1.dp, t.Border, shape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.agent_settings_open, title), onClick = onOpen)
            .testTag(AREA_ROW_TAG + SettingsDestination.AgentRgb),
    ) {
        RgbBanner(Modifier.fillMaxWidth().height(96.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = AgentSettingsType.SectionTitle, color = t.Text)
                Text(rgbSummary(rgb), style = AgentSettingsType.Label, color = t.Muted, modifier = Modifier.testTag(LOOK_RGB_SUMMARY_TAG))
            }
            GradientSwitch(rgb.enabled, { on ->
                // only "enabled" changes, written normalised as on the start page (P121)
                RgbLighting.write(prefs, rgb.copy(enabled = on).normalized())
                onChanged()
            }, area.from, area.to, Modifier.testTag(LOOK_RGB_SWITCH_TAG), stringResource(R.string.agent_look_rgb_switch))
        }
    }
}

/** "Höhenlinien · 30 Hz · Tasten & Hintergrund": pattern of the keys, frame rate, what is lit when on. */
@Composable
private fun rgbSummary(rgb: RgbSettings): String {
    val lit = RgbTarget.entries.filter { rgb.copy(enabled = true).lights(it) }.map { targetLabel(it) }
    val targets = when (lit.size) {
        0 -> stringResource(R.string.agent_look_rgb_nothing)
        1 -> lit[0]
        else -> stringResource(R.string.agent_look_and, lit.dropLast(1).joinToString(", "), lit.last())
    }
    return stringResource(R.string.agent_look_rgb_summary, lookLabel(rgb.lookFor(RgbTarget.KEYS)), rgb.fps, targets)
}

/** The banner of the mockup: thin white stripes at 115° over the light gradient at 110°. */
@Composable
private fun RgbBanner(modifier: Modifier) {
    Canvas(modifier) {
        drawRect(RGB_GRADIENT)
        val period = 14.dp.toPx()
        val line = 2.dp.toPx() / period
        val rad = Math.toRadians(115.0)
        val dir = Offset(sin(rad).toFloat(), -cos(rad).toFloat())
        drawRect(Brush.linearGradient(
            0f to STRIPE, line to STRIPE, line to Color.Transparent, 1f to Color.Transparent,
            start = Offset.Zero, end = dir * period, tileMode = TileMode.Repeated,
        ))
    }
}

// ---------------------------------------------------------------------------------------------
// Rows

@Composable
private fun SizeSection(prefs: SharedPreferences, settings: Map<String, Setting>, version: Int, onChanged: () -> Unit) {
    // read the version: Compose ignores unused parameters when it decides to skip (P124)
    check(version >= 0)
    SectionCard(stringResource(R.string.agent_look_size)) {
        val dims = listOf(stringResource(R.string.landscape), stringResource(R.string.folded))
        val height = stringResource(R.string.agent_look_height)
        KeyboardScalePreference(height, Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, dims, Defaults.PREF_KEYBOARD_HEIGHT_SCALE,
            BlockLooks.HEIGHT_RANGE, { "${(100 * it).toInt()}%" },
            row = { open -> SettingRow(height, stringResource(R.string.agent_look_height_sub), DOTS[0], open,
                Modifier.testTag(LOOK_ROW_TAG + ROW_HEIGHT), percent(prefs.getFloat(BlockLooks.HEIGHT_KEY, 1f))) },
        ) {
            KeyboardSwitcher.getInstance().setThemeNeedsReload()
        }
        GroupRow(ROW_PADDING, stringResource(R.string.agent_look_padding), stringResource(R.string.agent_look_padding_sub), DOTS[2],
            if (customized(prefs, Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX, Settings.PREF_SIDE_PADDING_SCALE_PREFIX))
                stringResource(R.string.agent_look_value_custom) else stringResource(R.string.agent_look_value_default), version, onChanged) {
            settings.show(Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX, Settings.PREF_SIDE_PADDING_SCALE_PREFIX)
        }
        // the same switches as the upstream dialog of "Geteilte Tastatur", plus the spacer when one is on
        val split = splitPrefs()
        val on = split.filter { prefs.getBoolean(it.first, Defaults.PREF_ENABLE_SPLIT_KEYBOARD) }
        GroupRow(ROW_SPLIT, stringResource(R.string.agent_look_split), stringResource(R.string.agent_look_split_sub), DOTS[3],
            if (on.isEmpty()) stringResource(R.string.agent_look_value_off) else on.joinToString(", ") { it.second }, version, onChanged) { v ->
            check(v >= 0) // read: the spacer condition below is evaluated again (P124)
            split.forEach { SwitchPreference(name = it.second, key = it.first, default = Defaults.PREF_ENABLE_SPLIT_KEYBOARD) { onChanged() } }
            if (split.any { prefs.getBoolean(it.first, Defaults.PREF_ENABLE_SPLIT_KEYBOARD) })
                settings.show(Settings.PREF_SPLIT_SPACER_SCALE_PREFIX)
        }
    }
}

@Composable
private fun FontSection(context: Context, prefs: SharedPreferences, settings: Map<String, Setting>, version: Int, onChanged: () -> Unit) {
    // read the version: Compose ignores unused parameters when it decides to skip (P124)
    check(version >= 0)
    SectionCard(stringResource(R.string.agent_look_font)) {
        GroupRow(ROW_FONT_SIZE, stringResource(R.string.agent_look_font_size), stringResource(R.string.agent_look_font_size_sub), DOTS[0],
            percent(prefs.getFloat(Settings.PREF_FONT_SCALE, Defaults.PREF_FONT_SCALE)), version, onChanged) { v ->
            check(v >= 0) // read: the hint condition below is evaluated again (P124)
            settings.show(Settings.PREF_FONT_SCALE)
            if (prefs.getBoolean(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS)) settings.show(Settings.PREF_HINT_FONT_SCALE)
        }
        val fontFile = Settings.getCustomFontFile(context)
        val font = stringResource(R.string.agent_look_custom_font)
        settings[SettingsWithoutKey.CUSTOM_FONT]?.let { setting ->
            // the upstream flow: picker at once, or "load / delete" when a font is there
            CustomFontPreference(setting, fontFile, R.string.custom_font, row = { open ->
                SettingRow(font, stringResource(R.string.agent_look_custom_font_sub), DOTS[1], open, Modifier.testTag(LOOK_ROW_TAG + ROW_CUSTOM_FONT),
                    stringResource(if (fontFile.exists()) R.string.agent_look_value_own_font else R.string.agent_look_value_none_font))
            }, onChanged = onChanged)
        }
        val emojiCustom = Settings.getCustomEmojiFontFile(context).exists()
            || prefs.getFloat(Settings.PREF_EMOJI_FONT_SCALE, Defaults.PREF_EMOJI_FONT_SCALE) != Defaults.PREF_EMOJI_FONT_SCALE
            || prefs.getString(Settings.PREF_EMOJI_SKIN_TONE, Defaults.PREF_EMOJI_SKIN_TONE) != Defaults.PREF_EMOJI_SKIN_TONE
            || prefs.getBoolean(Settings.PREF_EMOJI_KEY_FIT, Defaults.PREF_EMOJI_KEY_FIT) != Defaults.PREF_EMOJI_KEY_FIT
        GroupRow(ROW_EMOJI, stringResource(R.string.agent_look_emoji), stringResource(R.string.agent_look_emoji_sub), DOTS[3],
            stringResource(if (emojiCustom) R.string.agent_look_value_custom else R.string.agent_look_value_default), version, onChanged) { v ->
            // the same conditions as on the old appearance page, read again while the dialog is open (P124)
            check(v >= 0)
            settings.show(SettingsWithoutKey.CUSTOM_EMOJI_FONT, Settings.PREF_EMOJI_FONT_SCALE)
            if (prefs.getFloat(Settings.PREF_EMOJI_FONT_SCALE, Defaults.PREF_EMOJI_FONT_SCALE) != 1f) settings.show(Settings.PREF_EMOJI_KEY_FIT)
            if (prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0) >= 24) settings.show(Settings.PREF_EMOJI_SKIN_TONE)
        }
    }
}

@Composable
private fun MoreSection(prefs: SharedPreferences, version: Int, onNavigate: (String) -> Unit, onChanged: () -> Unit) {
    // read the version: Compose ignores unused parameters when it decides to skip (P124)
    check(version >= 0)
    val area = SettingsArea.LOOK
    SectionCard(stringResource(R.string.agent_look_more)) {
        SettingSwitchRow(stringResource(R.string.agent_look_navbar), stringResource(R.string.agent_look_navbar_sub), DOTS[0],
            prefs.getBoolean(Settings.PREF_NAVBAR_COLOR, Defaults.PREF_NAVBAR_COLOR), { on ->
                prefs.edit { putBoolean(Settings.PREF_NAVBAR_COLOR, on) }
                onChanged()
            }, area.from, area.to, Modifier.testTag(LOOK_ROW_TAG + ROW_NAVBAR))
        SettingRow(stringResource(R.string.agent_look_all), stringResource(R.string.agent_look_all_sub), DOTS[1],
            { onNavigate(SettingsDestination.Appearance) }, Modifier.testTag(AREA_ROW_TAG + SettingsDestination.Appearance))
    }
}

/**
 * A row that opens a dialog with the upstream preference rows of [content] (each opens its own dialog).
 * [content] gets [version] so its conditions are read again while the dialog is open (P124: a
 * lambda with only stable captures would be skipped); closing calls [onClosed], since a dialog row
 * may have replaced or deleted a file without changing a preference (P146).
 */
@Composable
private fun GroupRow(tag: String, title: String, summary: String, dot: Color, value: String, version: Int,
                     onClosed: () -> Unit, content: @Composable (version: Int) -> Unit) {
    var show by rememberSaveable { mutableStateOf(false) }
    SettingRow(title, summary, dot, { show = true }, Modifier.testTag(LOOK_ROW_TAG + tag), value)
    if (show)
        ThreeButtonAlertDialog(
            onDismissRequest = { show = false; onClosed() },
            onConfirmed = {},
            confirmButtonText = null,
            cancelButtonText = stringResource(R.string.dialog_close),
            title = { Text(title) },
            content = { Column(Modifier.testTag(LOOK_DIALOG_TAG + tag)) { content(version) } },
        )
}

@Composable
private fun Map<String, Setting>.show(vararg keys: String) = keys.forEach { this[it]?.Preference() }

@Composable
private fun splitPrefs(): List<Pair<String, String>> = listOfNotNull(
    Settings.PREF_ENABLE_SPLIT_KEYBOARD to stringResource(R.string.button_default),
    Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE to stringResource(R.string.landscape),
    if (!FoldableUtils.isFoldable) null else Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED to stringResource(R.string.folded),
    if (!FoldableUtils.isFoldable) null else
        Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE to stringResource(R.string.folded) + " / " + stringResource(R.string.landscape),
)

/** True if a value of one of these scale settings differs from its default (the dialog removes defaults). */
private fun customized(prefs: SharedPreferences, vararg prefixes: String) =
    prefs.all.keys.any { key -> prefixes.any { key.startsWith(it + "_") } }

@Composable
private fun percent(value: Float) = stringResource(R.string.agent_look_value_percent, (100 * value).roundToInt())

// Configuration.locales is API 24+, minSdk is 21
private fun locale(context: Context): Locale = ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()

private const val COLUMNS = 2
private val TILE_BORDER = Color(0xFF26262D)
private val STRIPE = Color.White.copy(alpha = 0.18f)
/** Dots of the rows, as in the mockup: from pink to amber. */
private val DOTS = listOf(Color(0xFFFF6B8A), Color(0xFFFF8A6B), Color(0xFFFFA35C), Color(0xFFFFB547))
private val RGB_GRADIENT = cssGradient(110f, listOf(
    0f to Color(0xFF00C2A8), 0.4f to Color(0xFF3D7BFF), 0.65f to Color(0xFF8B5CF6), 0.85f to Color(0xFFFF4D8D), 1f to Color(0xFFFFB547),
))

const val LOOK_TILE_TAG = "agent_look_tile_"
const val LOOK_RGB_SWITCH_TAG = "agent_look_rgb_switch"
const val LOOK_RGB_SUMMARY_TAG = "agent_look_rgb_summary"
const val LOOK_ROW_TAG = "agent_look_row_"
const val LOOK_DIALOG_TAG = "agent_look_dialog_"
const val ROW_HEIGHT = "height"
const val ROW_PADDING = "padding"
const val ROW_SPLIT = "split"
const val ROW_FONT_SIZE = "font_size"
const val ROW_CUSTOM_FONT = "custom_font"
const val ROW_EMOJI = "emoji"
const val ROW_NAVBAR = "navbar"
