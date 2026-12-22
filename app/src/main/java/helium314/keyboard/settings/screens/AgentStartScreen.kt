// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import dev.agentkeyboard.core.RgbTarget
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import dev.agentkeyboard.core.RgbSettings
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.DesignTiles
import helium314.keyboard.agent.MyDesigns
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
 * Stage 38a: the start page of the settings (mockup Main.dc.html). Title with search, the look
 * card ("Ändern" opens the appearance area), four quick toggles on the real preferences, the seven
 * area tiles and the footer pills. Shown for every keyboard style; in the Block look (stage 115c) as stones, where
 * "Ändern" switches to the next Block look and the new colours grow in a circle from it.
 */
@Composable
fun AgentStartScreen(onNavigate: (String) -> Unit, onClickBack: () -> Unit) {
    var showSearch by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf(TextFieldValue()) }
    fun closeSearch() { showSearch = false; searchText = TextFieldValue() }
    BackHandler { if (showSearch) closeSearch() else onClickBack() }
    val context = LocalContext.current
    // stage 115c: the page in the Block look while the keyboard shows one; "Ändern" then changes the look in a circle
    val changed = (context.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    var looks by remember { mutableIntStateOf(0) }
    val block = remember(changed?.value, looks) { BlockSettingsLook.current(context) }
    val recolour = rememberRecolour()
    val startRecolour = rememberRecolourStarter(recolour, rememberBlockMotion())
    AgentSettingsTheme(block) {
        Column(Modifier.fillMaxSize().then(if (block == null) Modifier else Modifier.recolourHost(recolour))
            .background(block?.ground ?: AgentSettingsTokens.Background).windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag(START_TAG)) {
            if (showSearch) {
                if (block != null) BlockStartTitle(block, onSearch = { closeSearch() },
                    Modifier.padding(start = BlockSizes.MARGIN.u, end = BlockSizes.MARGIN.u, top = 28.u))
                else StartTitle(onSearch = { closeSearch() }, Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp))
                val field = block?.stone ?: AgentSettingsTokens.Card
                val line = block?.head ?: AgentSettingsTokens.Border
                ExpandableSearchField(
                    expanded = true, onDismiss = { closeSearch() }, search = searchText, onSearchChange = { searchText = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = field, unfocusedContainerColor = field,
                        focusedIndicatorColor = line, unfocusedIndicatorColor = line,
                    ),
                )
                if (searchText.text.isNotBlank()) {
                    val items = SettingsActivity.settingsContainer.filter(searchText.text)
                    LazyColumn(Modifier.fillMaxSize()) { items(items) { it.Preference() } }
                }
            } else StartContent(onNavigate, onSearch = { showSearch = true }, block) { centre, radius ->
                val look = block ?: return@StartContent
                val next = BlockStyle.Look.entries[(look.look.ordinal + 1) % BlockStyle.Look.entries.size]
                startRecolour(centre, radius) { DesignTiles.changeBlockLook(context, next); looks++ }
            }
        }
    }
}

@Composable
private fun StartTitle(onSearch: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.agent_settings_title), style = AgentSettingsType.PageTitle, color = AgentSettingsTokens.Text,
            modifier = Modifier.weight(1f).semantics { heading() })
        AgentRoundButton(LineIcon.SEARCH, stringResource(R.string.agent_settings_search), onSearch, Modifier.testTag(SEARCH_TAG))
    }
}

@Composable
private fun StartContent(onNavigate: (String) -> Unit, onSearch: () -> Unit, block: BlockSettingsLook?, onRecolour: (Offset, Float) -> Unit) {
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
    if (block != null) {
        BlockStartContent(block, onNavigate, onSearch, blockLookName(context, prefs, block), lightName(rgb), chips, onRecolour)
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = AgentSettingsTokens.PagePadding, end = AgentSettingsTokens.PagePadding, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        StartTitle(onSearch, Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))
        LookCard(lookName(context, prefs), lightName(rgb), rgb.enabled) { onNavigate(SettingsArea.LOOK.route) }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.agent_settings_quick), style = AgentSettingsType.Label, color = AgentSettingsTokens.Muted,
                modifier = Modifier.padding(horizontal = 4.dp))
            ChipToggles(chips)
        }

        AreaGrid(onNavigate)

        // stage 69: wraps to a second line with a large font instead of cutting the last pill off
        FooterPills(onNavigate, null)
    }
}

/** The footer pills (Diagnose, Updates, Über); wrap to a second line with a large font (stage 69). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FooterPills(onNavigate: (String) -> Unit, block: BlockSettingsLook?) {
    FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            stringResource(R.string.agent_settings_footer_diagnose) to SettingsDestination.AgentDiagnose,
            stringResource(R.string.agent_settings_footer_updates, BuildConfig.VERSION_CODE) to SettingsDestination.AgentUpdates,
            stringResource(R.string.agent_settings_footer_about) to SettingsDestination.About,
        ).forEach { (text, route) ->
            val tag = Modifier.testTag(FOOTER_TAG + route)
            if (block != null) BlockFooterPill(block, text, { onNavigate(route) }, tag) else FooterPill(text, { onNavigate(route) }, tag)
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

/** The tiles as in the mockup: 01 wide, 02/03, 04/05, 06 wide, 07 wide (rows from [SettingsArea.wide]). */
@Composable
private fun AreaGrid(onNavigate: (String) -> Unit) {
    val rows = areaRows()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { area -> AreaTile(area, { onNavigate(area.route) }, Modifier.weight(1f).fillMaxSize()) }
            }
        }
    }
}

internal const val LOOK_RGB_ACCENT_TAG = "agent_start_look_rgb_accent"

/** Card with a small keyboard in the light's colours, the current look and "Ändern". */
@Composable
private fun LookCard(
    design: String,
    light: String,
    rgbEnabled: Boolean = false,
    onChange: () -> Unit,
) {
    val t = AgentSettingsTokens
    val context = LocalContext.current
    val prefs = context.prefs()
    val themeKey = remember(design, light, prefs.getString(Settings.PREF_THEME_COLORS, null),
        prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, null),
        prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT),
        prefs.getString(Settings.PREF_THEME_STYLE, null),
        prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, Defaults.PREF_THEME_KEY_BORDERS)) {
        listOf(
            design,
            light,
            prefs.getString(Settings.PREF_THEME_COLORS, ""),
            prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, ""),
            prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT),
            prefs.getString(Settings.PREF_THEME_STYLE, ""),
            prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, Defaults.PREF_THEME_KEY_BORDERS),
        )
    }
    val colors = remember(themeKey) { helium314.keyboard.keyboard.KeyboardTheme.getColorsForCurrentTheme(context) }
    val bgColor = androidx.compose.ui.graphics.Color(colors.get(helium314.keyboard.latin.common.ColorType.MAIN_BACKGROUND))
    val keyColor = androidx.compose.ui.graphics.Color(colors.get(helium314.keyboard.latin.common.ColorType.KEY_BACKGROUND))
    val functionalColor = androidx.compose.ui.graphics.Color(colors.get(helium314.keyboard.latin.common.ColorType.FUNCTIONAL_KEY_BACKGROUND))
    val spaceColor = androidx.compose.ui.graphics.Color(colors.get(helium314.keyboard.latin.common.ColorType.SPACE_BAR_BACKGROUND))
    val accentColor = androidx.compose.ui.graphics.Color(colors.get(helium314.keyboard.latin.common.ColorType.ACTION_KEY_BACKGROUND))
    val labelColor = androidx.compose.ui.graphics.Color(colors.get(helium314.keyboard.latin.common.ColorType.KEY_TEXT))
    val hasBorders = colors.hasKeyBorders || colors.themeStyle == helium314.keyboard.keyboard.KeyboardTheme.STYLE_FLAT
    val shownKeyColor = if (hasBorders) keyColor else labelColor.copy(alpha = 0.14f)
    val shownFuncColor = if (hasBorders) functionalColor else labelColor.copy(alpha = 0.22f)
    val keyRadius = if (colors.themeStyle == helium314.keyboard.keyboard.KeyboardTheme.STYLE_FLAT) 9.dp else 7.dp
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(t.CardRadius)).background(t.Card)
            .border(1.dp, t.Border, RoundedCornerShape(t.CardRadius)).padding(14.dp).testTag(LOOK_TAG),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(bgColor),
        ) {
            if (rgbEnabled) {
                Box(
                    Modifier.fillMaxWidth().height(3.dp).background(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                            listOf(
                                androidx.compose.ui.graphics.Color(0xFFFF4D6D),
                                androidx.compose.ui.graphics.Color(0xFFFFB703),
                                androidx.compose.ui.graphics.Color(0xFF06D6A0),
                                androidx.compose.ui.graphics.Color(0xFF3A86FF),
                                androidx.compose.ui.graphics.Color(0xFF9B5DE5),
                            )
                        )
                    ).testTag(LOOK_RGB_ACCENT_TAG)
                )
            }
            Column(
                Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(10) { Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownKeyColor)) }
                }
                Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(9) { Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownKeyColor)) }
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.weight(1.3f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownFuncColor))
                    repeat(7) { Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownKeyColor)) }
                    Box(Modifier.weight(1.3f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownFuncColor))
                }
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.weight(1.4f).fillMaxSize().clip(RoundedCornerShape(50)).background(shownFuncColor))
                    Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownFuncColor))
                    Box(Modifier.weight(4.6f).fillMaxSize().clip(RoundedCornerShape(50)).background(spaceColor))
                    Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(keyRadius)).background(shownFuncColor))
                    Box(Modifier.weight(1.6f).fillMaxSize().clip(RoundedCornerShape(50)).background(accentColor))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.agent_settings_your_look), style = AgentSettingsType.Label, color = t.Muted)
                Text(stringResource(R.string.agent_settings_look_value, design, light), style = AgentSettingsType.LookName, color = t.Text,
                    modifier = Modifier.testTag(LOOK_NAME_TAG))
            }
            Box(
                Modifier.heightIn(min = t.MinTouch).widthIn(min = t.MinTouch).clip(RoundedCornerShape(22.dp)).background(t.Text)
                    .clickable(role = Role.Button, onClick = onChange).padding(horizontal = 16.dp, vertical = 12.dp).testTag(LOOK_CHANGE_TAG),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.agent_settings_change), style = AgentSettingsType.Button, color = t.OnGradient) }
        }
    }
}

/**
 * Name of the current look: an own design by its name, the flat template, otherwise the key
 * style ("Abgerundet" as in the mockup).
 */
internal fun lookName(context: Context, prefs: SharedPreferences): String {
    MyDesigns.selectedId(prefs)?.let { id -> MyDesigns.get(prefs, id)?.name?.takeIf { it.isNotBlank() }?.let { return it } }
    val tile = DesignTiles.selectedId(prefs)
    if (tile == DesignTiles.FLAT) return context.getString(R.string.agent_design_flat)
    if (tile != null && tile.startsWith(DesignTiles.BLOCK_PREFIX))
        return tile.removePrefix(DesignTiles.BLOCK_PREFIX).getStringResourceOrName("theme_name_", context)
    val style = prefs.getString(Settings.PREF_THEME_STYLE, Defaults.PREF_THEME_STYLE) ?: Defaults.PREF_THEME_STYLE
    return style.getStringResourceOrName("style_name_", context)
}

/** The name on the look card of the Block start page: the design's name, or the Block look the keyboard shows now. */
private fun blockLookName(context: Context, prefs: SharedPreferences, block: BlockSettingsLook): String {
    MyDesigns.selectedId(prefs)?.let { id -> MyDesigns.get(prefs, id)?.name?.takeIf { it.isNotBlank() }?.let { return it } }
    return block.look.theme.getStringResourceOrName("theme_name_", context)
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
