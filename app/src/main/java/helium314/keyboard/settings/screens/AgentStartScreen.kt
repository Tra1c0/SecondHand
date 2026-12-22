// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import dev.agentkeyboard.core.RgbTarget
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import dev.agentkeyboard.core.RgbSettings
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.BlockLooks
import helium314.keyboard.agent.RgbLighting
import helium314.keyboard.agent.RgbOwnPatterns
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.ExpandableSearchField
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsDestination

/**
 * Stage 38a: the start page of the settings. Title with search, the look card, four quick toggles on the real
 * preferences, the seven area tiles and the footer pills. In the Block look (stage 115c) as stones; "Ändern" switches
 * to the next Block look and the new colours grow in a circle from it.
 */
@Composable
fun AgentStartScreen(onNavigate: (String) -> Unit, onClickBack: () -> Unit) {
    var showSearch by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf(TextFieldValue()) }
    fun closeSearch() { showSearch = false; searchText = TextFieldValue() }
    BackHandler { if (showSearch) closeSearch() else onClickBack() }
    val context = LocalContext.current
    val changed = (context.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    var looks by remember { mutableIntStateOf(0) }
    val block = remember(changed?.value, looks) { BlockSettingsLook.current(context) }
    val recolour = rememberRecolour()
    val startRecolour = rememberRecolourStarter(recolour, rememberBlockMotion())
    AgentSettingsTheme(block) {
        Column(Modifier.fillMaxSize().recolourHost(recolour).background(block.ground).windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag(START_TAG)) {
            if (showSearch) {
                BlockStartTitle(block, onSearch = { closeSearch() },
                    Modifier.padding(start = BlockSizes.MARGIN.u, end = BlockSizes.MARGIN.u, top = 28.u))
                ExpandableSearchField(
                    expanded = true, onDismiss = { closeSearch() }, search = searchText, onSearchChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = block.stone, unfocusedContainerColor = block.stone,
                        focusedIndicatorColor = block.head, unfocusedIndicatorColor = block.head,
                    ),
                )
                if (searchText.text.isNotBlank()) {
                    val items = SettingsActivity.settingsContainer.filter(searchText.text)
                    LazyColumn(Modifier.fillMaxSize()) { items(items) { it.Preference() } }
                }
            } else StartContent(onNavigate, onSearch = { showSearch = true }, block) { centre, radius ->
                val next = BlockStyle.Look.entries[(block.look.ordinal + 1) % BlockStyle.Look.entries.size]
                startRecolour(centre, radius) { BlockLooks.select(context, next); looks++ }
            }
        }
    }
}

@Composable
private fun StartContent(onNavigate: (String) -> Unit, onSearch: () -> Unit, block: BlockSettingsLook, onRecolour: (Offset, Float) -> Unit) {
    val context = LocalContext.current
    val prefs = context.prefs()
    // recompose when a preference changes elsewhere (SettingsActivity counts) or here
    val changed = (context.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    var written by remember { mutableIntStateOf(0) }
    if ((changed?.value ?: 0) + written < 0) Log.v("irrelevant", "read both counters to recompose on a change")
    fun toggle(key: String, value: Boolean) { prefs.edit { putBoolean(key, value) }; written++ }
    // read (and own patterns resolved, stage 34) only when one of the two settings changed, not on every recomposition
    val rgbText = prefs.getString(RgbLighting.PREF, null)
    val patternsText = prefs.getString(RgbOwnPatterns.PREF, null)
    val rgb = remember(rgbText, patternsText) { RgbLighting.read(prefs) }
    val chips = listOf(
        ChipItem(stringResource(R.string.agent_settings_quick_incognito),
            prefs.getBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, Defaults.PREF_ALWAYS_INCOGNITO_MODE),
            { toggle(Settings.PREF_ALWAYS_INCOGNITO_MODE, it); KeyboardSwitcher.getInstance().setThemeNeedsReload() }, QUICK_INCOGNITO),
        ChipItem(stringResource(R.string.agent_settings_quick_rgb), rgb.enabled,
            { RgbLighting.write(prefs, rgb.copy(enabled = it).normalized()); written++ }, QUICK_RGB),
        ChipItem(stringResource(R.string.agent_settings_quick_vibration),
            prefs.getBoolean(Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON),
            { toggle(Settings.PREF_VIBRATE_ON, it) }, QUICK_VIBRATION),
        ChipItem(stringResource(R.string.agent_settings_quick_symbols),
            prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, false),
            { toggle(AgentPreferences.SYMBOL_DRAWING, it) }, QUICK_SYMBOLS),
    )
    val name = block.look.theme.getStringResourceOrName("theme_name_", context)
    BlockStartContent(block, onNavigate, onSearch, name, lightName(rgb), chips, onRecolour)
}

/** The footer pills (Diagnose, Updates, Über); wrap to a second line with a large font (stage 69). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FooterPills(onNavigate: (String) -> Unit, block: BlockSettingsLook) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            stringResource(R.string.agent_settings_footer_diagnose) to SettingsDestination.AgentDiagnose,
            stringResource(R.string.agent_settings_footer_updates, BuildConfig.VERSION_CODE) to SettingsDestination.AgentUpdates,
            stringResource(R.string.agent_settings_footer_about) to SettingsDestination.About,
        ).forEach { (text, route) ->
            BlockFooterPill(block, text, { onNavigate(route) }, Modifier.testTag(FOOTER_TAG + route))
        }
    }
}

/** The start page in the Block look: title and search stone, the look card, the quick toggles, the plate of tiles, the footer. */
@Composable
private fun BlockStartContent(
    block: BlockSettingsLook, onNavigate: (String) -> Unit, onSearch: () -> Unit, design: String, light: String, chips: List<ChipItem>,
    onRecolour: (Offset, Float) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = BlockSizes.MARGIN.u, end = BlockSizes.MARGIN.u, top = 28.u, bottom = 17.u),
    ) {
        BlockStartTitle(block, onSearch)
        Spacer(Modifier.height(18.u))
        BlockLookCard(block, design, light, onRecolour)
        Spacer(Modifier.height(16.u))
        Text(stringResource(R.string.agent_settings_quick), style = blockText(14f, 500), color = block.dim,
            modifier = Modifier.padding(start = 4.u))
        Spacer(Modifier.height(9.u))
        BlockChips(block, chips)
        Spacer(Modifier.height(18.u))
        BlockAreaPlate(block, areaRows(), onNavigate)
        Spacer(Modifier.height(18.u))
        FooterPills(onNavigate, block)
    }
}

/** The rows of tiles as in the mockup: 01 wide, 02/03, 04/05, 06 wide, 07 wide (from [SettingsArea.wide]). */
private fun areaRows(): List<List<SettingsArea>> = buildList {
    var pending: SettingsArea? = null
    SettingsArea.entries.forEach { area ->
        when {
            area.wide -> { pending?.let { add(listOf(it)) }; pending = null; add(listOf(area)) }
            pending == null -> pending = area
            else -> { add(listOf(pending!!, area)); pending = null }
        }
    }
    pending?.let { add(listOf(it)) }
}

/** The pattern of the keys' light, or "aus". */
@Composable
private fun lightName(rgb: RgbSettings): String {
    return if (rgb.enabled) lookLabel(rgb.lookFor(RgbTarget.KEYS)) else stringResource(R.string.agent_settings_light_off)
}

const val START_TAG = "agent_settings_start"
const val SEARCH_TAG = "agent_settings_search"
const val LOOK_TAG = "agent_settings_look"
const val LOOK_NAME_TAG = "agent_settings_look_name"
const val LOOK_CHANGE_TAG = "agent_settings_look_change"
const val FOOTER_TAG = "agent_settings_footer_"
const val QUICK_INCOGNITO = "incognito"
const val QUICK_RGB = "rgb"
const val QUICK_VIBRATION = "vibration"
const val QUICK_SYMBOLS = "symbols"
