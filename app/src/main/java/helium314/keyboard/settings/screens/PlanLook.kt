// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.edit
import dev.agentkeyboard.core.RgbLook
import dev.agentkeyboard.core.RgbPattern
import dev.agentkeyboard.core.RgbSettings
import dev.agentkeyboard.core.RgbTapReaction
import dev.agentkeyboard.core.RgbTarget
import helium314.keyboard.agent.BlockLooks
import helium314.keyboard.agent.RgbLighting
import helium314.keyboard.agent.RgbOwnPatterns
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.FoldableUtils
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.preferences.CustomFontPreference
import java.io.File
import kotlin.math.roundToInt

/* Stage 134: "Aussehen". */

private fun PlanScope.rgb(): RgbSettings = read { RgbLighting.read(it) }
/** The rows change the light of the whole keyboard; with a look of its own per part only the RGB page can say which one is meant. */
private fun PlanScope.changeLook(edit: (RgbLook) -> RgbLook) = rgb().let { change(it.withLook(RgbTarget.KEYS, edit(it.lookFor(RgbTarget.KEYS)))) }
private fun PlanScope.change(settings: RgbSettings) = RgbLighting.write(prefs, settings.normalized())
private fun PlanScope.keysLook(): RgbLook = rgb().lookFor(RgbTarget.KEYS)

private val needsRgb: PlanScope.() -> Int? = { if (rgb().enabled) null else R.string.plan_needs_rgb }
private val needsOneLook: PlanScope.() -> Int? = { needsRgb() ?: if (rgb().separate) R.string.plan_needs_one_look else null }

private fun PlanScope.isSplit() = splitKeys().any { on(it, Defaults.PREF_ENABLE_SPLIT_KEYBOARD) }
private fun splitKeys() = listOf(Settings.PREF_ENABLE_SPLIT_KEYBOARD, Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE) +
    if (FoldableUtils.isFoldable) listOf(Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED, Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE) else emptyList()

/** One of HeliBoard's sizes with a value per orientation: the row shows the one of the phone held upright, read as the keyboard reads it. */
private fun scaleRow(prefix: String, title: Int, about: Int? = null, seldom: Boolean = false, needs: PlanScope.() -> Int? = { null }, upright: (SharedPreferences) -> Float) =
    settingRow(prefix, title, about, seldom, needs = needs) { stringResource(R.string.plan_percent, (100 * read(upright)).roundToInt()) }

internal val lookPlan by lazy { AreaPlan(SettingsArea.LOOK, head = looksHead, groups = listOf(
    PlanGroup("rgb", R.string.plan_rgb, R.drawable.block_ic_sun, listOf(
        PlanRow("rgb_on", R.string.plan_rgb, R.string.plan_rgb_about, old = listOf(R.string.agent_look_rgb_switch), isOn = { rgb().enabled }) { row ->
            BlockSwitchRow(look, null, stringResource(row.title), null, rgb().enabled, true) { change(rgb().copy(enabled = it)) }
        },
        PlanRow("rgb_pattern", R.string.plan_rgb_pattern, needs = needsOneLook) { RgbPatternRow(it) },
        PlanRow("rgb_period", R.string.plan_rgb_tempo, R.string.plan_rgb_tempo_about, needs = needsOneLook) { row ->
            BlockSliderRow(look, stringResource(row.title), null, keysLook().periodMs / 1000f, RgbLook().periodMs / 1000f, 0.5f..30f,
                { stringResource(R.string.plan_seconds, decimal((it * 2).roundToInt() / 2f)) }, steps = 58) { value ->
                changeLook { it.copy(periodMs = if (value == null) RgbLook().periodMs else (value * 2).roundToInt() * 500) }
            }
        },
        PlanRow("rgb_colors", R.string.plan_rgb_colors, needs = { needsOneLook() ?: if (keysLook().usesOwn) R.string.plan_needs_built_in else null }) { row ->
            BlockChoiceRow(look, stringResource(row.title), null, listOf(stringResource(R.string.agent_rgb_palette_rainbow) to true, stringResource(R.string.agent_rgb_palette_own) to false),
                keysLook().rainbow) { rainbow -> changeLook { it.copy(rainbow = rainbow) } }
        },
        PlanRow("rgb_tap", R.string.plan_rgb_tap, needs = needsRgb) { row ->
            val names = listOf(RgbTapReaction.NONE to R.string.agent_rgb_tap_none, RgbTapReaction.FLASH to R.string.plan_rgb_tap_flash,
                RgbTapReaction.RIPPLE to R.string.plan_rgb_tap_ripple, RgbTapReaction.SPEED_UP to R.string.plan_rgb_tap_speed)
            BlockChoiceRow(look, stringResource(row.title), null, names.map { (reaction, name) -> stringResource(name) to reaction }, rgb().tapReaction) { change(rgb().copy(tapReaction = it)) }
        },
        PlanRow("rgb_fps", R.string.plan_rgb_fps, needs = needsRgb) { row ->
            BlockChoiceRow(look, stringResource(row.title), null, listOf(stringResource(R.string.plan_rgb_fps_30) to 30, stringResource(R.string.plan_rgb_fps_60) to 60), rgb().fps) { change(rgb().copy(fps = it)) }
        },
        pageRow(SettingsDestination.AgentRgb, R.string.plan_rgb_page, R.string.plan_rgb_page_about, id = AGENT_RGB_SETTING),
    )) { if (rgb().enabled) lookLabel(keysLook()) else stringResource(R.string.plan_off) },
    PlanGroup("size", R.string.plan_size, R.drawable.block_ic_resize, listOf(
        scaleRow(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, R.string.plan_height, R.string.plan_height_about) { Settings.readHeightScale(it, false, false) },
        scaleRow(Settings.PREF_BOTTOM_ROW_SCALE_PREFIX, R.string.plan_bottom_row) { Settings.readBottomRowScale(it, false, false) },
        scaleRow(Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX, R.string.plan_bottom_padding) { Settings.readBottomPaddingScale(it, false, false) },
        scaleRow(Settings.PREF_SIDE_PADDING_SCALE_PREFIX, R.string.plan_side_padding) { Settings.readSidePaddingScale(it, false, false, false) },
        PlanRow(Settings.PREF_ENABLE_SPLIT_KEYBOARD, R.string.plan_split) { SplitRow(it) },
        settingRow(Settings.PREF_NAVBAR_COLOR, R.string.plan_navbar, default = Defaults.PREF_NAVBAR_COLOR),
        scaleRow(Settings.PREF_SPLIT_SPACER_SCALE_PREFIX, R.string.plan_split_gap, seldom = true,
            needs = { if (isSplit()) null else R.string.plan_needs_split }) { Settings.readSplitSpacerScale(it, false, false) },
    )) {
        stringResource(R.string.plan_size_sum, (100 * read { it.getFloat(BlockLooks.HEIGHT_KEY, Defaults.PREF_KEYBOARD_HEIGHT_SCALE[0]) }).roundToInt())
    },
    PlanGroup("font", R.string.plan_font, R.drawable.block_ic_text_t, listOf(
        settingRow(Settings.PREF_FONT_SCALE, R.string.plan_font_size),
        settingRow(Settings.PREF_HINT_FONT_SCALE, R.string.plan_hint_size, needs = {
            if (on(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS)) null else R.string.plan_needs_hints_keys
        }),
        fontRow(SettingsWithoutKey.CUSTOM_FONT, R.string.plan_own_font, R.string.custom_font, Settings::getCustomFontFile),
        settingRow(Settings.PREF_SPACE_BAR_TEXT, R.string.plan_space_text, R.string.plan_space_text_about),
        settingRow(Settings.PREF_CUSTOM_ICON_NAMES, R.string.plan_icons, seldom = true),
    )) { stringResource(R.string.plan_percent, (100 * read { it.getFloat(Settings.PREF_FONT_SCALE, Defaults.PREF_FONT_SCALE) }).roundToInt()) },
    PlanGroup("emoji", R.string.plan_emojis, R.drawable.block_ic_smiley, listOf(
        settingRow(Settings.PREF_EMOJI_SKIN_TONE, R.string.plan_skin_tone,
            needs = { if (read { it.getInt(Settings.PREF_EMOJI_MAX_SDK, 0) } >= 24) null else R.string.plan_needs_emoji_version }),
        settingRow(Settings.PREF_EMOJI_FONT_SCALE, R.string.plan_emoji_size),
        fontRow(SettingsWithoutKey.CUSTOM_EMOJI_FONT, R.string.plan_emoji_font, R.string.custom_emoji_font, Settings::getCustomEmojiFontFile, seldom = true),
        settingRow(Settings.PREF_EMOJI_KEY_FIT, R.string.plan_emoji_fit, seldom = true, default = Defaults.PREF_EMOJI_KEY_FIT, needs = {
            if (read { it.getFloat(Settings.PREF_EMOJI_FONT_SCALE, Defaults.PREF_EMOJI_FONT_SCALE) } != 1f) null else R.string.plan_needs_emoji_size
        }),
        settingRow(Settings.PREF_EMOJI_MAX_SDK, R.string.plan_emoji_version, R.string.plan_emoji_version_about, seldom = true, old = listOf(R.string.agent_system_emoji)),
    )) {
        val tone = read { it.getString(Settings.PREF_EMOJI_SKIN_TONE, Defaults.PREF_EMOJI_SKIN_TONE) }.orEmpty()
        stringResource(R.string.plan_skin_tone_sum, tone.ifEmpty { stringResource(R.string.prefs_emoji_skin_tone_neutral) })
    },
)) }

/** An own font from a file. Loading and deleting change no preference, so the row is told ([PlanScope.changed]). */
private fun fontRow(key: String, title: Int, dialogTitle: Int, file: (Context) -> File, seldom: Boolean = false) = PlanRow(key, title, seldom = seldom) { row ->
    val font = remember { file(context) }
    CustomFontPreference(remember { Setting(context, key, title) { } }, font, dialogTitle, onChanged = ::changed, row = { onClick ->
        BlockLinkRow(look, null, stringResource(row.title), null, stringResource(if (read { font.exists() }) R.string.plan_font_own else R.string.plan_font_none), true, onClick = onClick)
    })
}

// ---- The four looks ----

/** The four Block looks as small keyboards in their own colours; a tap changes only the colours ([BlockLooks.select]). */
private val looksHead = PlanHead(Settings.PREF_THEME_COLORS, R.string.plan_colour, old = listOf(R.string.agent_look_designs)) {
    val chosen = read(BlockLooks::current)
    Column {
        HeadLabel(look, stringResource(R.string.plan_colour))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
            val rows = BlockStyle.Look.entries.chunked(2)
            rows.forEachIndexed { r, looks ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
                    looks.forEachIndexed { c, tile ->
                        LookTile(tile, tile == chosen, Corners.inPlate(r, c, rows.size, 2), Modifier.weight(1f)) { if (tile != chosen) BlockLooks.select(context, tile) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LookTile(tile: BlockStyle.Look, chosen: Boolean, corners: Corners, modifier: Modifier, onClick: () -> Unit) {
    val colors = BlockSettingsLook.of(tile)
    BlockStone(
        colors, corners, modifier.testTag(LOOK_TILE_TAG + tile.theme), color = colors.head, lit = chosen, roundTo = 26f,
        action = { Modifier.selectable(chosen, it, null, true, Role.RadioButton, onClick) },
    ) { ink ->
        Column(Modifier.fillMaxWidth().padding(start = 12.u, end = 12.u, top = 11.u, bottom = 9.u), verticalArrangement = Arrangement.spacedBy(2.u)) {
            val key = if (chosen) colors.miniLetter else colors.raised
            MiniKeys(List(6) { 1f to key })
            MiniKeys(List(6) { 1f to key })
            MiniKeys(listOf(1f to key, 4f to key, 1.4f to if (chosen) colors.onLit else colors.lit))
            Text(androidx.compose.ui.platform.LocalContext.current.let { tile.theme.getStringResourceOrName("theme_name_", it) }, style = blockText(14f, 650, 98),
                color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.u))
        }
    }
}

/** A row of a small keyboard: the width of each key and its colour. The last key of the last row is the round Enter. */
@Composable
private fun MiniKeys(keys: List<Pair<Float, Color>>) {
    Row(Modifier.fillMaxWidth().height(15.u), horizontalArrangement = Arrangement.spacedBy(2.u)) {
        keys.forEach { (width, color) -> Box(Modifier.weight(width).height(15.u).background(color, RoundedCornerShape(if (width == 1.4f) 7.5f.u else 2.5f.u))) }
    }
}

// ---- Light ----

/** The built-in patterns and the own ones of the RGB page. */
@Composable
private fun PlanScope.RgbPatternRow(row: PlanRow) {
    val own = read { runCatching { RgbOwnPatterns.migrate(context); RgbOwnPatterns.library(prefs).patterns }.getOrDefault(emptyList()) }
    val current = keysLook()
    val choices = RgbPattern.entries.map { patternLabel(it) to it.name } + own.map { it.name to OWN + it.id }
    BlockChoiceRow(look, stringResource(row.title), null, choices, if (current.usesOwn) OWN + current.own!!.id else current.pattern.name) { chosen ->
        val pattern = own.firstOrNull { OWN + it.id == chosen }
        changeLook { if (pattern != null) it.copy(own = pattern) else it.copy(pattern = RgbPattern.valueOf(chosen), own = null) }
    }
}

private const val OWN = "own:"

// ---- Split keyboard ----

/** Upright and across have a switch each; a foldable has two more, there HeliBoard's dialog with all of them stays. */
@Composable
private fun PlanScope.SplitRow(row: PlanRow) {
    if (FoldableUtils.isFoldable) return Registered(row.id, row.title)
    val (upright, across) = splitKeys()
    val choices = listOf(R.string.plan_split_off to (false to false), R.string.plan_split_across to (false to true), R.string.plan_split_upright to (true to false), R.string.plan_split_always to (true to true))
        .map { stringResource(it.first) to it.second }
    val now = on(upright, Defaults.PREF_ENABLE_SPLIT_KEYBOARD) to on(across, Defaults.PREF_ENABLE_SPLIT_KEYBOARD)
    BlockChoiceRow(look, stringResource(row.title), null, choices, now) { (a, b) -> prefs.edit { putBoolean(upright, a); putBoolean(across, b) } }
}

const val LOOK_TILE_TAG = "agent_look_tile_"
