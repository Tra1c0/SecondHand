// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import dev.agentkeyboard.core.CommandSyntax
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.KeyboardCommands
import helium314.keyboard.agent.ScreenshotChip
import helium314.keyboard.agent.commands.EmojiMixCommand
import helium314.keyboard.agent.shelf.Shelf
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.settings.SettingsDestination

/* Stage 134: "Leiste & Befehle". */

/**
 * What the bar shows, on HeliBoard's toolbar mode: both = EXPANDABLE, only words = SUGGESTION_STRIP, only tools = TOOLBAR_KEYS,
 * nothing = HIDDEN.
 */
object BarModes {
    val modes = listOf(ToolbarMode.EXPANDABLE, ToolbarMode.SUGGESTION_STRIP, ToolbarMode.TOOLBAR_KEYS, ToolbarMode.HIDDEN)

    /** Index of the segment for the stored mode. */
    fun current(prefs: SharedPreferences): Int = modes.indexOf(Settings.readToolbarMode(prefs))

    /** Writes the mode of segment [index] as the old list preference did (with a theme reload). */
    fun apply(prefs: SharedPreferences, index: Int) {
        prefs.edit { putString(Settings.PREF_TOOLBAR_MODE, modes[index].name) }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }
}

private fun PlanScope.mode() = read { Settings.readToolbarMode(it) }
/** The mode with tools and words shows the fixed bar, whose tools are one list (stage 85). */
private fun PlanScope.fixedBar() = mode() == ToolbarMode.EXPANDABLE && on(AgentPreferences.FIXED_BAR, true)
private fun PlanScope.barsShown() = mode() != ToolbarMode.HIDDEN || !on(Settings.PREF_TOOLBAR_HIDING_GLOBAL, Defaults.PREF_TOOLBAR_HIDING_GLOBAL)
private fun PlanScope.history() = on(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Defaults.PREF_ENABLE_CLIPBOARD_HISTORY)
private fun PlanScope.commandsOn() = read { KeyboardCommands.isEnabled(context) }

private val needsBar: PlanScope.() -> Int? = { if (mode() == ToolbarMode.HIDDEN) R.string.plan_needs_bar_shown else null }
private val needsBoth: PlanScope.() -> Int? = { if (mode() == ToolbarMode.EXPANDABLE) null else R.string.plan_needs_bar_both }
private val needsHistory: PlanScope.() -> Int? = { if (history()) null else R.string.plan_needs_history }
private val needsCommands: PlanScope.() -> Int? = { if (commandsOn()) null else R.string.plan_needs_commands }

internal val barPlan by lazy { AreaPlan(SettingsArea.BAR, listOf(
    PlanGroup("bar", R.string.plan_bar, R.drawable.block_ic_panel, listOf(
        PlanRow(Settings.PREF_TOOLBAR_MODE, R.string.plan_bar_shows, old = listOf(R.string.agent_bar_mode)) { ModeRow(it) },
        PlanRow(AgentPreferences.BAR_TOOLS, R.string.plan_tools, R.string.plan_tools_about, covers = listOf(Settings.PREF_TOOLBAR_KEYS, Settings.PREF_PINNED_TOOLBAR_KEYS),
            old = listOf(R.string.agent_bar_keys), needs = needsBar) { ToolsRow(it) },
        settingRow(AgentPreferences.FIXED_BAR, R.string.plan_fixed_bar, R.string.plan_fixed_bar_about, default = true, needs = needsBoth),
        settingRow(Settings.PREF_AUTO_SHOW_TOOLBAR, R.string.plan_auto_show, R.string.agent_bar_auto_show_sub, default = Defaults.PREF_AUTO_SHOW_TOOLBAR, needs = needsBoth),
        settingRow(Settings.PREF_AUTO_HIDE_TOOLBAR, R.string.plan_auto_hide, R.string.plan_auto_hide_about, default = Defaults.PREF_AUTO_HIDE_TOOLBAR, needs = needsBoth),
        settingRow(Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE, R.string.plan_swipe_down, R.string.agent_bar_swipe_sub, default = Defaults.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE,
            old = listOf(R.string.agent_bar_swipe), needs = needsBar),
        settingRow(Settings.PREF_QUICK_PIN_TOOLBAR_KEYS, R.string.plan_quick_pin, R.string.plan_quick_pin_about, seldom = true,
            default = Defaults.PREF_QUICK_PIN_TOOLBAR_KEYS, needs = { needsBoth() ?: if (fixedBar()) R.string.plan_needs_no_fixed_bar else null }),
        settingRow(Settings.PREF_TOOLBAR_HIDING_GLOBAL, R.string.plan_hide_all_bars, seldom = true, default = Defaults.PREF_TOOLBAR_HIDING_GLOBAL,
            needs = { if (mode() == ToolbarMode.HIDDEN) null else R.string.plan_needs_bar_hidden }),
        settingRow(Settings.PREF_VARIABLE_TOOLBAR_DIRECTION, R.string.plan_bar_direction, R.string.plan_bar_direction_about, seldom = true,
            default = Defaults.PREF_VARIABLE_TOOLBAR_DIRECTION, needs = needsBar),
        settingRow(Settings.PREF_TOOLBAR_CUSTOM_KEY_CODES, R.string.plan_key_codes, R.string.plan_key_codes_about, seldom = true,
            needs = { if (barsShown()) null else R.string.plan_needs_bar_shown }),
    )) { stringResource(modeNames[read(BarModes::current)]) },
    PlanGroup("commands", R.string.plan_commands, R.drawable.block_ic_at, listOf(
        PlanRow("commands_on", R.string.plan_commands_on, R.string.plan_commands_on_about, old = listOf(R.string.agent_commands_switch), isOn = { commandsOn() }) { row ->
            BlockSwitchRow(look, null, stringResource(row.title), null, commandsOn(), true) { KeyboardCommands.setEnabled(context, it); changed() }
        },
        PlanRow("commands_prefix", R.string.plan_commands_sign, old = listOf(R.string.agent_commands_prefix), needs = needsCommands) { row ->
            BlockChoiceRow(look, stringResource(row.title), null, CommandSyntax.ALLOWED_PREFIXES.map { it.toString() to it }, read { KeyboardCommands.prefix(context) }) {
                KeyboardCommands.setPrefix(context, it)
                changed()
            }
        },
        pageRow(SettingsDestination.AgentCommands, R.string.plan_commands_which, needs = needsCommands) {
            val all = KeyboardCommands.registry
            stringResource(R.string.plan_of, read { all.count { KeyboardCommands.isCommandEnabled(context, it.name) } }, all.size)
        },
        pageRow(SettingsDestination.AgentSnippets, R.string.plan_snippets, R.string.plan_snippets_about),
        PlanRow("commands_contacts", R.string.plan_contacts, R.string.plan_contacts_about) { PermissionRow(it.title, android.Manifest.permission.READ_CONTACTS) },
    )) {
        if (commandsOn()) stringResource(R.string.plan_commands_with, read { KeyboardCommands.prefix(context) }.toString()) else stringResource(R.string.plan_off)
    },
    PlanGroup("clipboard", R.string.plan_clipboard, R.drawable.block_ic_clipboard, listOf(
        settingRow(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, R.string.plan_history, R.string.plan_history_about, default = Defaults.PREF_ENABLE_CLIPBOARD_HISTORY),
        settingRow(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, R.string.plan_retention, old = listOf(R.string.agent_bar_retention), needs = needsHistory),
        settingRow(Settings.PREF_CLIPBOARD_USE_FILES, R.string.plan_clip_files, default = Defaults.PREF_CLIPBOARD_USE_FILES, needs = needsHistory),
        PlanRow(AgentPreferences.SCREENSHOT_CHIP, R.string.plan_screenshots, R.string.plan_screenshots_about, isOn = { on(AgentPreferences.SCREENSHOT_CHIP, false) }) { ScreenshotRow(it) },
        settingRow(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT, R.string.plan_suggest_clip, R.string.plan_suggest_clip_about, default = Defaults.PREF_SUGGEST_CLIPBOARD_CONTENT),
        PlanRow(AgentPreferences.SMART_PASTE, R.string.plan_smart_paste, R.string.plan_smart_paste_about, old = listOf(R.string.agent_smart_paste_setting),
            isOn = { on(AgentPreferences.SMART_PASTE, true) }) { row ->
            // it rides along with the suggestion of what was copied (stage 40); without that it stays in the history
            val pill = on(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT, Defaults.PREF_SUGGEST_CLIPBOARD_CONTENT)
            BlockSwitchRow(look, null, stringResource(row.title), if (pill) null else stringResource(R.string.plan_smart_paste_history), row.isOn!!(), true) { put(row.id, it) }
        },
        switchRow(AgentPreferences.SELECTION_CHIPS, R.string.plan_selection, true, R.string.plan_selection_about),
        settingRow(Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT, R.string.plan_clip_size, seldom = true, needs = {
            needsHistory() ?: if (on(Settings.PREF_CLIPBOARD_USE_FILES, Defaults.PREF_CLIPBOARD_USE_FILES)) null else R.string.plan_needs_clip_files
        }),
        settingRow(Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST, R.string.plan_clip_pinned, seldom = true, default = Defaults.PREF_CLIPBOARD_HISTORY_PINNED_FIRST, needs = needsHistory),
        settingRow(AgentPreferences.CLIPBOARD_TOOLBAR, R.string.plan_clip_tools, R.string.plan_clip_tools_about, seldom = true, default = AgentPreferences.CLIPBOARD_TOOLBAR_DEFAULT,
            needs = { if (barsShown()) null else R.string.plan_needs_bar_shown }),
        settingRow(Settings.PREF_CLIPBOARD_TOOLBAR_KEYS, R.string.plan_clip_tools_which, seldom = true, needs = {
            if (!barsShown()) R.string.plan_needs_bar_shown else if (read(AgentPreferences::clipboardToolbarShown)) null else R.string.plan_needs_clip_tools
        }),
    )) {
        val minutes = read { it.getInt(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, Defaults.PREF_CLIPBOARD_HISTORY_RETENTION_TIME) }
        when {
            !history() -> stringResource(R.string.plan_history_none)
            minutes > 120 -> stringResource(R.string.plan_history_endless)
            else -> stringResource(R.string.plan_history_for, stringResource(R.string.abbreviation_unit_minutes, minutes.toString()))
        }
    },
    PlanGroup("mine", R.string.plan_mine, R.drawable.block_ic_identification, listOf(
        pageRow(SettingsDestination.AgentMyData, R.string.plan_my_data, R.string.plan_my_data_about),
        switchRow(AgentPreferences.FIELD_SUGGESTIONS, R.string.plan_fields, true, R.string.plan_fields_about, old = listOf(R.string.agent_my_data_switch)),
        pageRow(SettingsDestination.AgentPrompts, R.string.agent_prompts_title, R.string.plan_prompts_about, old = listOf(R.string.plan_prompts_old)),
        // the mix is one of the commands
        switchRow(EmojiMixCommand.STRIP_PREFERENCE, R.string.plan_mix, true, R.string.agent_bar_mix_sub, old = listOf(R.string.agent_emoji_mix_strip), needs = needsCommands),
    )) { stringResource(R.string.plan_mine_sum) },
)) }

private val modeNames = listOf(R.string.plan_bar_sum_both, R.string.plan_bar_words, R.string.plan_bar_only_tools, R.string.plan_bar_nothing)

/** Tools and words, only words, only tools, or nothing. */
@Composable
private fun PlanScope.ModeRow(row: PlanRow) {
    val current = read(BarModes::current)
    val names = listOf(R.string.plan_bar_both, R.string.plan_bar_words, R.string.plan_bar_only_tools, R.string.plan_bar_nothing)
    val hint = listOf(R.string.plan_bar_both_about, R.string.plan_bar_words_about, R.string.plan_bar_only_tools_about, R.string.plan_bar_nothing_about)[current]
    BlockSegmentRow(look, stringResource(row.title), stringResource(hint),
        names.mapIndexed { i, name -> Segment(stringResource(name), BAR_MODE_TAG + BarModes.modes[i].name) }, current) { BarModes.apply(prefs, it) }
}

/** The tools of the bar: with the fixed bar one list, without it HeliBoard's lists of the mode (the tools, the pinned ones). */
@Composable
private fun PlanScope.ToolsRow(row: PlanRow) {
    val place = LocalRowPlace.current
    val tools = row.title
    val lists = when (mode()) {
        ToolbarMode.EXPANDABLE -> if (fixedBar()) listOf(row.id to tools)
            else listOf(Settings.PREF_TOOLBAR_KEYS to tools, Settings.PREF_PINNED_TOOLBAR_KEYS to R.string.plan_tools_pinned)
        ToolbarMode.TOOLBAR_KEYS -> listOf(Settings.PREF_TOOLBAR_KEYS to tools)
        ToolbarMode.SUGGESTION_STRIP -> listOf(Settings.PREF_PINNED_TOOLBAR_KEYS to R.string.plan_tools_pinned)
        ToolbarMode.HIDDEN -> listOf(row.id to tools)
    }
    Column(verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        lists.forEachIndexed { i, (key, title) ->
            CompositionLocalProvider(LocalRowPlace provides if (i == 0) place else place?.part(PLAN_ROW_TAG + key)) {
                Registered(key, title, if (key == row.id) row.about else null)
            }
        }
    }
}

/** New screenshots as a chip; it needs access to the pictures, whose row stands below as long as it is missing. */
@Composable
private fun PlanScope.ScreenshotRow(row: PlanRow) {
    val place = LocalRowPlace.current
    val permission = ScreenshotChip.permission()
    val ask = rememberPermissionRequest(permission)
    val on = row.isOn!!()
    Column(verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        BlockSwitchRow(look, null, stringResource(row.title), null, on, true) {
            put(row.id, it)
            if (!it) {
                ScreenshotChip.cleanUp(context, System.currentTimeMillis(), all = true)
                Shelf.keepPinnedOnly(context) // stage 102: pinned screenshots stay
            } else if (!granted(permission)) ask()
        }
        if (on && !granted(permission)) CompositionLocalProvider(LocalRowPlace provides place?.part(PLAN_ROW_TAG + SCREENSHOT_ACCESS)) {
            PermissionRow(R.string.plan_screenshot_access, permission, stringResource(
                if (read { ScreenshotChip.hasOnlySelectedPhotos(context) }) R.string.agent_screenshot_selected_only else R.string.plan_screenshot_access_about))
        }
    }
}

private const val SCREENSHOT_ACCESS = "screenshot_access"
const val BAR_MODE_TAG = "bar_mode_"
