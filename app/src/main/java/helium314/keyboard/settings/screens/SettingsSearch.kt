// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import java.util.Locale

/*
 * Stage 134: the search over the plan of the settings. A result says where it is and opens the page there, so that a setting
 * looks and works the same however it was found. It also finds a setting by the name it had before, by the name of the page it
 * was on, and by further words in German and English (agent_search_strings.xml).
 */

/** One result: its name, where it is, and the route that opens it. */
class FoundSetting(val title: String, val place: String, val route: String)

class SettingsSearch(context: Context) {
    private class Entry(val found: FoundSetting, val also: List<String>) {
        val title = found.title.lower()
        val titleWords = title.words()
        val alsoWords = also.flatMap { it.lower().words() }
        val all = (listOf(title) + also.map { it.lower() } + found.place.lower()).joinToString(" ")
    }

    private val entries: List<Entry> = SettingsArea.entries.flatMap { entries(context, it) }

    /** What is offered before anything is typed: what is looked for most. */
    val suggestions: List<FoundSetting> = SETTINGS_SUGGESTED.mapNotNull { (area, id) ->
        entries.firstOrNull { it.found.route == SettingsPlan.route(area, id) }?.found
    }

    /** Results for [term]: names that begin with it, then names with a word that does, then other words, then any part of a word. */
    fun find(term: String): List<FoundSetting> {
        val query = term.trim().lower()
        if (query.isEmpty()) return suggestions
        val parts = query.words()
        return entries.mapNotNull { entry ->
            val rank = when {
                entry.title.startsWith(query) -> 0
                entry.titleWords.any { it.startsWith(query) } -> 1
                parts.isNotEmpty() && parts.all { part -> (entry.titleWords + entry.alsoWords).any { it.startsWith(part) } } -> 2
                parts.isNotEmpty() && parts.all { it in entry.all } -> 3
                else -> return@mapNotNull null
            }
            rank to entry.found
        }.sortedBy { it.first }.map { it.second }
    }

    private fun entries(context: Context, area: SettingsArea): List<Entry> {
        val plan = SettingsPlan.of(area)
        val name = context.getString(area.title)
        val result = mutableListOf(Entry(FoundSetting(name, context.getString(area.subtitle), SettingsPlan.route(area)), words(context, moved(area, null) + area.route)))
        plan.head?.let { head ->
            result += Entry(FoundSetting(context.getString(head.title), name, SettingsPlan.route(area, head.id)), registered(listOf(head.id) + head.covers) + head.old.map(context::getString))
        }
        for (group in plan.groups) {
            val rows = group.rows.filter { it.shown(context) }
            if (rows.isEmpty()) continue
            val title = context.getString(group.title)
            val moved = moved(area, group.id)
            // a group that is named like its first setting would stand twice in the list
            val twin = rows.firstOrNull { it.title == group.title }
            if (twin == null) result += Entry(FoundSetting(title, name, SettingsPlan.route(area, group.id)), words(context, moved))
            for (row in rows) {
                val words = registered(listOf(row.id) + row.covers) + row.old.map(context::getString) + listOfNotNull(row.about?.let(context::getString)) +
                    row.extra(context) + words(context, listOfNotNull(row.route, row.id).distinct()) + if (row == twin) words(context, moved) else emptyList()
                result += Entry(FoundSetting(context.getString(row.title), context.getString(R.string.plan_search_place, name, title), SettingsPlan.route(area, row.id)), words)
            }
        }
        return result
    }

    /** The pages whose settings are in [group] now. */
    private fun moved(area: SettingsArea, group: String?) = SettingsPlan.MOVED.filterValues { it == area to group }.keys.toList()

    /** Names and descriptions the registered settings had on HeliBoard's pages. */
    private fun registered(keys: List<String>) = keys.mapNotNull { SettingsActivity.settingsContainer[it] }.flatMap { listOfNotNull(it.title, it.description, it.keywords) }

    private fun words(context: Context, routes: List<String>) = routes.mapNotNull { KEYWORDS[it] }.map(context::getString)

    private companion object {
        fun String.lower() = lowercase(Locale.getDefault())
        val SEPARATORS = Regex("[^\\p{L}\\p{N}@?:]+")
        fun String.words() = split(SEPARATORS).filter { it.isNotEmpty() }
    }
}

/** The page of the search: the field takes the place of the page's name, the results are stones. */
@Composable
fun SettingsSearchScreen(onOpen: (String) -> Unit, onClickBack: () -> Unit) {
    val context = LocalContext.current
    val look = remember { BlockSettingsLook.current(context) }
    val search = remember { SettingsSearch(context) }
    var text by rememberSaveable { mutableStateOf("") }
    val found = remember(text) { search.find(text) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClickBack)
    AgentSettingsTheme(look) {
        Column(Modifier.fillMaxSize().background(look.ground).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = BlockSizes.MARGIN.u).testTag(SEARCH_PAGE_TAG)) {
            Row(Modifier.fillMaxWidth().padding(top = 14.u, bottom = 14.u), verticalAlignment = Alignment.CenterVertically) {
                BlockRoundButton(look, R.drawable.block_ic_back, stringResource(R.string.agent_settings_back), onClickBack, Modifier.testTag(BACK_TAG))
                Spacer(Modifier.width(8.u))
                val hint = stringResource(R.string.plan_search_hint)
                BasicTextField(
                    text, { text = it }, Modifier.weight(1f).focusRequester(focus).testTag(SEARCH_FIELD_TAG).semantics { contentDescription = hint },
                    textStyle = blockText(16f, 500).copy(color = look.ink), singleLine = true, cursorBrush = SolidColor(look.lit),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                ) { field ->
                    Box(Modifier.fillMaxWidth().heightIn(min = maxOf(48.u, AgentSettingsTokens.MinTouch)).clip(RoundedCornerShape(BlockSizes.PILL.u)).background(look.stone)
                        .padding(horizontal = 18.u), contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) Text(hint, style = blockText(16f, 500), color = look.dim)
                        field()
                    }
                }
            }
            if (found.isEmpty()) Text(stringResource(R.string.plan_search_none), style = blockText(15f, 500, lineHeight = 1.45f), color = look.dim,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(26.u)).background(look.head).padding(horizontal = 18.u, vertical = 20.u))
            else LazyColumn(Modifier.weight(1f).clip(RoundedCornerShape(topStart = BlockSizes.PILL.u, topEnd = BlockSizes.PILL.u)),
                contentPadding = PaddingValues(bottom = 24.u), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
                itemsIndexed(found) { i, item ->
                    Box(if (i == found.lastIndex) Modifier.clip(RoundedCornerShape(bottomStart = BlockSizes.PILL.u, bottomEnd = BlockSizes.PILL.u)) else Modifier) {
                        BlockLinkRow(look, null, item.title, item.place, null, true, Modifier.testTag(SEARCH_RESULT_TAG + item.route)) { onOpen(item.route) }
                    }
                }
            }
        }
    }
}

/** Offered by the empty search. */
private val SETTINGS_SUGGESTED = listOf(
    SettingsArea.TYPING to Settings.PREF_AUTO_CORRECTION, SettingsArea.GESTURES to AgentPreferences.CURSOR_TRACKPAD, SettingsArea.KEYS to Settings.PREF_SHOW_NUMBER_ROW,
    SettingsArea.LOOK to Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, SettingsArea.GESTURES to Settings.PREF_VIBRATE_ON, SettingsArea.SYSTEM to SettingsWithoutKey.BACKUP_RESTORE,
)

/** Extra search words per route or setting (German and English), see agent_search_strings.xml; also of pages that no longer exist ([SettingsPlan.MOVED]). */
private val KEYWORDS = mapOf(
    SettingsDestination.AreaLook to R.string.agent_search_kw_area_look,
    SettingsDestination.AreaTyping to R.string.agent_search_kw_area_typing,
    SettingsDestination.AreaKeys to R.string.agent_search_kw_area_keys,
    SettingsDestination.AreaGestures to R.string.agent_search_kw_area_gestures,
    SettingsDestination.AreaBar to R.string.agent_search_kw_area_bar,
    SettingsDestination.AreaAi to R.string.agent_search_kw_area_ai,
    SettingsDestination.AreaSystem to R.string.agent_search_kw_area_system,
    SettingsDestination.AgentRgb to R.string.agent_search_kw_agent_rgb,
    SettingsDestination.Appearance to R.string.agent_search_kw_appearance,
    SettingsDestination.TextCorrection to R.string.agent_search_kw_text_correction,
    SettingsDestination.AgentLearning to R.string.agent_search_kw_agent_learning,
    SettingsDestination.AgentMemory to R.string.agent_search_kw_agent_memory,
    SettingsDestination.Dictionaries to R.string.agent_search_kw_dictionaries,
    SettingsDestination.Languages to R.string.agent_search_kw_languages,
    SettingsDestination.Preferences to R.string.agent_search_kw_preferences,
    SettingsDestination.Layouts to R.string.agent_search_kw_layouts,
    SettingsDestination.GestureTyping to R.string.agent_search_kw_gesture_typing,
    SettingsDestination.Toolbar to R.string.agent_search_kw_toolbar,
    SettingsDestination.AgentCommands to R.string.agent_search_kw_agent_commands,
    SettingsDestination.AgentScreenshots to R.string.agent_search_kw_agent_screenshots,
    SettingsDestination.AgentMyData to R.string.agent_search_kw_agent_my_data,
    SettingsDestination.AgentPrompts to R.string.agent_search_kw_agent_prompts,
    SettingsDestination.AgentAi to R.string.agent_search_kw_agent_ai,
    SettingsDestination.AgentSkills to R.string.agent_search_kw_agent_skills,
    SettingsDestination.AgentWorkflows to R.string.agent_search_kw_agent_workflows,
    SettingsDestination.AgentDictation to R.string.agent_search_kw_agent_dictation,
    SettingsDestination.AgentProfiles to R.string.agent_search_kw_agent_profiles,
    SettingsDestination.AgentUpdates to R.string.agent_search_kw_agent_updates,
    SettingsDestination.AgentDiagnose to R.string.agent_search_kw_agent_diagnose,
    SettingsDestination.Advanced to R.string.agent_search_kw_advanced,
    SettingsDestination.DataGathering to R.string.agent_search_kw_data_gathering,
    SettingsDestination.About to R.string.agent_search_kw_about,
    SettingsWithoutKey.BACKUP_RESTORE to R.string.agent_search_kw_backup,
    "ai_provider" to R.string.agent_search_kw_agent_ai,
)

const val SEARCH_PAGE_TAG = "settings_search_page"
const val SEARCH_FIELD_TAG = "settings_search_field"
const val SEARCH_RESULT_TAG = "settings_search_result_"
