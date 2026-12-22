// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/*
 * Stage 134: the order of the settings (docs/EINSTELLUNGEN-KONZEPT.md). Each of the seven areas is a list of groups, each
 * group a list of rows, and every setting has exactly one row. The page of an area (SettingsAreaPage) and the search
 * (SettingsSearch) are made from this plan; SettingsPlanTest checks it against the registered settings.
 */

/** What the rows of a page need: the preferences, read so that a change draws the row again, and the way to other pages. */
@Stable
class PlanScope(val context: Context, val look: BlockSettingsLook, private val version: MutableIntState, private val navigate: (String) -> Unit) {
    val prefs: SharedPreferences = context.prefs()

    /** The page is in the background: what may be shown only on an unlocked device is taken away until it comes back. */
    var away by mutableStateOf(false)
        internal set

    /** Counts what [read] observes, for effects that load something again. */
    val revision: Int get() = version.intValue

    /** Reads something that may change while the page is open. */
    fun <T> read(value: (SharedPreferences) -> T): T {
        version.intValue // observed: the listener of [rememberPrefVersion] and [changed] count it up
        return value(prefs)
    }

    fun on(key: String, default: Boolean) = read { it.getBoolean(key, default) }

    /** [reload]: the keyboard has to be laid out or drawn anew. */
    fun put(key: String, value: Boolean, reload: Boolean = false) {
        prefs.edit { putBoolean(key, value) }
        if (reload) KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    /** Something outside of the preferences changed (a file, the learned words). */
    fun changed() { version.intValue++ }

    fun open(route: String) = navigate(route)
}

/** Counts the changes of the preferences, whoever writes them. */
@Composable
internal fun rememberPrefVersion(): MutableIntState {
    val prefs = LocalContext.current.prefs()
    val version = remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version.intValue++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return version
}

/** The counter of [rememberPrefVersion] for the generic rows (SwitchPreference and the others), which read it to be drawn again. */
val LocalPrefVersion = staticCompositionLocalOf<IntState?> { null }

/**
 * One setting of the plan. [id] is its preference key, or a name of its own; unique over all pages. [covers] are further
 * registered settings that this row stands for, [route] the page it opens, [old] its earlier names: the search finds them
 * too. [shown] is false where the device cannot do it; [needs] says which other setting has to be on first (the row is then
 * dimmed and shows that text). [isOn] makes the row count in "3 von 5 an". [extra] are further words the search finds it by
 * (the names of the languages).
 */
class PlanRow(
    val id: String,
    @StringRes val title: Int,
    @StringRes val about: Int? = null,
    val seldom: Boolean = false,
    val covers: List<String> = emptyList(),
    val route: String? = null,
    val old: List<Int> = emptyList(),
    val shown: (Context) -> Boolean = { true },
    val needs: PlanScope.() -> Int? = { null },
    val isOn: (PlanScope.() -> Boolean)? = null,
    val extra: (Context) -> List<String> = { emptyList() },
    val content: @Composable PlanScope.(PlanRow) -> Unit,
)

/** A group of an area page; [summary] stands under its name and says what is set in it. */
class PlanGroup(
    val id: String,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val rows: List<PlanRow>,
    val summary: @Composable PlanScope.(PlanGroup) -> String = { countOn(it) },
)

/** What stands above the groups of an area (the level of the autocorrection, the four looks). */
class PlanHead(val id: String, @StringRes val title: Int, val covers: List<String> = emptyList(), val old: List<Int> = emptyList(),
               val content: @Composable PlanScope.() -> Unit)

/** The page of an area. [around] wraps its content (the AI page keeps screenshots away). */
class AreaPlan(val area: SettingsArea, val groups: List<PlanGroup>, val head: PlanHead? = null, val around: @Composable PlanScope.() -> Unit = {}) {
    /** The place [id] names: a group, or a row in its group; null for an unknown one (the page then opens at its top). */
    internal fun place(id: String?): Pair<PlanGroup, PlanRow?>? {
        if (id == null) return null
        groups.forEach { group ->
            if (group.id == id) return group to null
            group.rows.firstOrNull { it.id == id }?.let { return group to it }
        }
        return null
    }
}

/** Loads something away from the main thread, again after every change; null until then and when it cannot be read. */
@Composable
internal fun <T> PlanScope.loaded(vararg keys: Any?, load: () -> T): T? {
    var value by remember(*keys) { mutableStateOf<T?>(null) }
    LaunchedEffect(revision, *keys) { value = runCatching { withContext(Dispatchers.IO) { load() } }.getOrNull() }
    return value
}

object SettingsPlan {
    fun of(area: SettingsArea): AreaPlan = when (area) {
        SettingsArea.LOOK -> lookPlan
        SettingsArea.TYPING -> typingPlan
        SettingsArea.KEYS -> keysPlan
        SettingsArea.GESTURES -> gesturesPlan
        SettingsArea.BAR -> barPlan
        SettingsArea.AI -> aiPlan
        SettingsArea.SYSTEM -> systemPlan
    }

    /** The route that opens [area] at [id] (a group, a row), or at its top. */
    fun route(area: SettingsArea, id: String? = null) = if (id == null) area.route else area.route + "/" + Uri.encode(id)

    /** Pages that no longer exist, by their route: the group their settings are in now (null: all over the page). The route opens it, and the search finds the group by the words of the page. */
    val MOVED: Map<String, Pair<SettingsArea, String?>> = mapOf(
        SettingsDestination.TextCorrection to (SettingsArea.TYPING to "correct"),
        SettingsDestination.Preferences to (SettingsArea.KEYS to "rows"),
        SettingsDestination.Toolbar to (SettingsArea.BAR to "bar"),
        SettingsDestination.AgentScreenshots to (SettingsArea.BAR to "clipboard"),
        SettingsDestination.GestureTyping to (SettingsArea.GESTURES to "letters"),
        SettingsDestination.AgentSpace to (SettingsArea.GESTURES to "space"),
        SettingsDestination.Appearance to (SettingsArea.LOOK to null),
        SettingsDestination.Advanced to (SettingsArea.SYSTEM to "tinker"),
        SettingsDestination.About to (SettingsArea.SYSTEM to "about"),
    )
}

@Composable
private fun PlanScope.countOn(group: PlanGroup): String {
    val switches = group.rows.filter { it.isOn != null && it.shown(context) }
    return stringResource(R.string.plan_count_on, switches.count { it.isOn!!() }, switches.size)
}

// ---- Rows ----

/** A switch on a preference of the fork. [reload]: the keyboard has to be laid out anew. */
internal fun switchRow(
    key: String, @StringRes title: Int, default: Boolean, @StringRes about: Int? = null, seldom: Boolean = false, old: List<Int> = emptyList(),
    reload: Boolean = false, shown: (Context) -> Boolean = { true }, needs: PlanScope.() -> Int? = { null }, onChange: PlanScope.(Boolean) -> Unit = {},
) = PlanRow(key, title, about, seldom, old = old, shown = shown, needs = needs, isOn = { on(key, default) }) { row ->
    BlockSwitchRow(look, null, stringResource(row.title), row.about?.let { stringResource(it) }, on(key, default), true) {
        put(key, it, reload)
        onChange(it)
    }
}

/**
 * A registered setting (SettingsContainer) under its new name: its own row, dialog and side effects. [default] is given for
 * a switch, so that the row counts in the summary of its group ([isOn] where the default is not a constant); [value] is what
 * a row that opens a dialog shows at its end.
 */
internal fun settingRow(
    key: String, @StringRes title: Int, @StringRes about: Int? = null, seldom: Boolean = false, default: Boolean? = null, covers: List<String> = emptyList(),
    old: List<Int> = emptyList(), shown: (Context) -> Boolean = { true }, needs: PlanScope.() -> Int? = { null },
    isOn: (PlanScope.() -> Boolean)? = default?.let { { on(key, it) } }, value: @Composable PlanScope.() -> String? = { null },
) = PlanRow(key, title, about, seldom, covers, old = old, shown = shown, needs = needs, isOn = isOn) { row ->
    val shownValue = value()
    CompositionLocalProvider(LocalRowPlace provides LocalRowPlace.current?.with(shownValue)) { Registered(key, row.title, row.about) }
}

/** The row of a registered setting under the name it has here. */
@Composable
internal fun Registered(key: String, @StringRes title: Int, @StringRes about: Int? = null) {
    SettingsActivity.settingsContainer[key]?.named(stringResource(title), about?.let { stringResource(it) })?.Preference()
}

/** A slider on a preference of the fork; on [default] the key is removed, so that the setting follows its default. */
internal fun sliderRow(
    key: String, @StringRes title: Int, default: Int, range: IntRange, step: Int, @StringRes about: Int? = null, seldom: Boolean = false,
    old: List<Int> = emptyList(), reload: Boolean = false, needs: PlanScope.() -> Int? = { null }, text: @Composable (Int) -> String,
) = PlanRow(key, title, about, seldom, old = old, needs = needs) { row ->
    BlockSliderRow(look, stringResource(row.title), row.about?.let { stringResource(it) }, read { it.getInt(key, default) }.toFloat(), default.toFloat(),
        range.first.toFloat()..range.last.toFloat(), { text(it.roundToInt()) }, integer = true, steps = (range.last - range.first) / step - 1) { value ->
        prefs.edit { if (value == null) remove(key) else putInt(key, value.roundToInt()) }
        if (reload) KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }
}

/** A row that opens a page of its own, with [value] at its end; [icon] stands there instead of the caret. */
internal fun pageRow(
    route: String, @StringRes title: Int, @StringRes about: Int? = null, seldom: Boolean = false, id: String = route, covers: List<String> = emptyList(),
    old: List<Int> = emptyList(), shown: (Context) -> Boolean = { true }, needs: PlanScope.() -> Int? = { null },
    @DrawableRes icon: Int = R.drawable.block_ic_forward, value: @Composable PlanScope.() -> String? = { null },
) = PlanRow(id, title, about, seldom, covers, route, old, shown, needs) { row ->
    BlockLinkRow(look, null, stringResource(row.title), row.about?.let { stringResource(it) }, value(), true, caret = icon) { open(route) }
}
