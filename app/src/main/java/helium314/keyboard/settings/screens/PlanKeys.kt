// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.SharedPreferences
import android.view.inputmethod.InputMethodSubtype
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.LocaleKeyboardInfos
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.LocaleUtils
import helium314.keyboard.latin.common.LocaleUtils.localizedDisplayName
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import helium314.keyboard.latin.utils.LayoutType
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.getTimestamp
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.mainLayoutNameOrQwerty
import helium314.keyboard.latin.utils.runInLocale
import helium314.keyboard.settings.SettingsDestination
import java.util.Locale

/* Stage 134: "Tasten & Sprachen". */

private fun PlanScope.hints() = on(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS)
private fun PlanScope.numberRow() = on(Settings.PREF_SHOW_NUMBER_ROW, Defaults.PREF_SHOW_NUMBER_ROW)
private val needsHints: PlanScope.() -> Int? = { if (hints()) null else R.string.plan_needs_hints }

internal val keysPlan by lazy { AreaPlan(SettingsArea.KEYS, listOf(
    PlanGroup("languages", R.string.plan_keys_languages, R.drawable.block_ic_globe, listOf(
        PlanRow("languages_enabled", R.string.plan_languages, old = listOf(R.string.agent_keys_languages_card), extra = ::languageNames) { LanguageRows(it) },
        pageRow(SettingsDestination.Languages, R.string.plan_language_add, R.string.agent_keys_add_language_sub, id = "languages_add", icon = R.drawable.block_ic_plus),
        settingRow(Settings.PREF_SAVE_SUBTYPE_PER_APP, R.string.plan_language_per_app, R.string.agent_keys_per_app_sub, default = Defaults.PREF_SAVE_SUBTYPE_PER_APP),
        settingRow(Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY, R.string.plan_language_key, default = Defaults.PREF_SHOW_LANGUAGE_SWITCH_KEY),
        PlanRow(Settings.PREF_LANGUAGE_SWITCH_KEY, R.string.plan_language_key_does, R.string.plan_language_key_does_about, seldom = true) { row ->
            val choices = listOf(R.string.plan_language_key_language to "internal", R.string.plan_language_key_keyboard to "input_method", R.string.plan_language_key_both to "both")
                .map { stringResource(it.first) to it.second }
            val current = read { it.getString(row.id, Defaults.PREF_LANGUAGE_SWITCH_KEY) }
            BlockChoiceRow(look, stringResource(row.title), null, choices, current) {
                prefs.edit { putString(row.id, it) }
                KeyboardSwitcher.getInstance().setThemeNeedsReload()
            }
        },
    )) { read { languageCards(context, it) }.joinToString(", ") { it.label } },
    PlanGroup("rows", R.string.plan_keys_rows, R.drawable.block_ic_rows, listOf(
        settingRow(Settings.PREF_SHOW_NUMBER_ROW, R.string.plan_number_row, default = Defaults.PREF_SHOW_NUMBER_ROW),
        settingRow(Settings.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS, R.string.plan_number_row_symbols, R.string.agent_keys_number_row_in_symbols_sub,
            default = Defaults.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS, needs = { if (numberRow()) R.string.plan_number_row_already else null }),
        settingRow(Settings.PREF_SHOW_EMOJI_KEY, R.string.plan_emoji_key, default = Defaults.PREF_SHOW_EMOJI_KEY),
        settingRow(Settings.PREF_SHOW_DPAD_KEY, R.string.plan_dpad_key, R.string.plan_dpad_key_about, default = Defaults.PREF_SHOW_DPAD_KEY, old = listOf(R.string.agent_keys_dpad)),
        settingRow(Settings.PREF_SHOW_NUMBER_ROW_HINTS, R.string.plan_number_row_hints, seldom = true, default = Defaults.PREF_SHOW_NUMBER_ROW_HINTS, needs = {
            when {
                !hints() && !numberRow() -> R.string.plan_needs_hints_and_number_row
                !hints() -> R.string.plan_needs_hints
                !numberRow() -> R.string.plan_needs_number_row
                else -> null
            }
        }),
        settingRow(Settings.PREF_LOCALIZED_NUMBER_ROW, R.string.plan_local_digits, R.string.plan_local_digits_about, seldom = true,
            default = Defaults.PREF_LOCALIZED_NUMBER_ROW,
            shown = { SubtypeSettings.getEnabledSubtypes(true).any { it.locale().language in localesWithLocalizedNumberRow } }),
    )),
    PlanGroup("hold", R.string.plan_keys_hold, R.drawable.block_ic_hand_tap, listOf(
        settingRow(Settings.PREF_KEY_LONGPRESS_TIMEOUT, R.string.plan_long_press, R.string.agent_keys_long_press_sub, old = listOf(R.string.agent_keys_long_press)),
        settingRow(Settings.PREF_SHOW_HINTS, R.string.plan_hints, R.string.agent_keys_hints_sub, default = Defaults.PREF_SHOW_HINTS),
        settingRow(Settings.PREF_POPUP_ON, R.string.plan_popup, R.string.agent_keys_popup_on_sub, default = Defaults.PREF_POPUP_ON),
        settingRow(Settings.PREF_POPUP_KEYS_ORDER, R.string.plan_popup_order),
        PlanRow(Settings.PREF_MORE_POPUP_KEYS, R.string.plan_accents, R.string.plan_accents_about) { row ->
            val choices = listOf(R.string.plan_accents_none to LocaleKeyboardInfos.POPUP_KEYS_NORMAL, R.string.plan_accents_main to LocaleKeyboardInfos.POPUP_KEYS_MAIN,
                R.string.plan_accents_more to LocaleKeyboardInfos.POPUP_KEYS_MORE, R.string.plan_accents_all to LocaleKeyboardInfos.POPUP_KEYS_ALL)
                .map { stringResource(it.first) to it.second }
            BlockChoiceRow(look, stringResource(row.title), null, choices, read { it.getString(row.id, Defaults.PREF_MORE_POPUP_KEYS) }) {
                prefs.edit { putString(row.id, it) }
                KeyboardLayoutSet.onSystemLocaleChanged()
            }
        },
        settingRow(Settings.PREF_POPUP_KEYS_HINT_ORDER, R.string.plan_hint_source, seldom = true, needs = needsHints),
        settingRow(Settings.PREF_SHOW_POPUP_HINTS, R.string.plan_function_hints, R.string.plan_function_hints_about, seldom = true, default = Defaults.PREF_SHOW_POPUP_HINTS),
        settingRow(Settings.PREF_REMOVE_REDUNDANT_POPUPS, R.string.plan_double_popups, R.string.agent_keys_redundant_sub, seldom = true,
            default = Defaults.PREF_REMOVE_REDUNDANT_POPUPS, old = listOf(R.string.agent_keys_redundant)),
        settingRow(Settings.PREF_SHOW_TLD_POPUP_KEYS, R.string.plan_tlds, R.string.plan_tlds_about, seldom = true, default = Defaults.PREF_SHOW_TLD_POPUP_KEYS),
        settingRow(Settings.PREF_SHOW_EMOJI_DESCRIPTIONS, R.string.plan_emoji_names, seldom = true,
            isOn = { on(Settings.PREF_SHOW_EMOJI_DESCRIPTIONS, Defaults.PREF_SHOW_EMOJI_DESCRIPTIONS && read { DictionaryInfoUtils.getLocalesWithEmojiDicts(context).isNotEmpty() }) }),
    )) {
        stringResource(R.string.abbreviation_unit_milliseconds, read { it.getInt(Settings.PREF_KEY_LONGPRESS_TIMEOUT, Defaults.PREF_KEY_LONGPRESS_TIMEOUT) }.toString())
    },
    PlanGroup("symbols", R.string.plan_keys_symbols, R.drawable.block_ic_hash, listOf(
        settingRow(Settings.PREF_CUSTOM_CURRENCY_KEY, R.string.plan_currencies, R.string.agent_keys_currencies_sub, old = listOf(R.string.agent_keys_currencies)) {
            read { it.getString(Settings.PREF_CUSTOM_CURRENCY_KEY, Defaults.PREF_CUSTOM_CURRENCY_KEY) }.orEmpty().ifBlank { stringResource(R.string.button_default) }
        },
        settingRow(Settings.PREF_ABC_AFTER_SYMBOL_SPACE, R.string.plan_abc_symbols, R.string.plan_abc_symbols_about, default = Defaults.PREF_ABC_AFTER_SYMBOL_SPACE,
            old = listOf(R.string.agent_keys_return, R.string.after_symbol_and_space)),
        settingRow(Settings.PREFS_LONG_PRESS_SYMBOLS_FOR_NUMPAD, R.string.plan_numpad_hold, default = Defaults.PREFS_LONG_PRESS_SYMBOLS_FOR_NUMPAD),
        pageRow(SettingsDestination.Layouts, R.string.plan_layouts, R.string.plan_layouts_about, seldom = true, old = listOf(R.string.agent_keys_secondary),
            covers = LayoutType.entries.filter { it != LayoutType.MAIN }.map { Settings.PREF_LAYOUT_PREFIX + it }),
        settingRow(Settings.PREF_ABC_AFTER_NUMPAD_SPACE, R.string.plan_abc_numpad, R.string.plan_abc_numpad_about, seldom = true,
            default = Defaults.PREF_ABC_AFTER_NUMPAD_SPACE, old = listOf(R.string.agent_keys_return)),
        settingRow(Settings.PREF_ABC_AFTER_EMOJI, R.string.plan_abc_emoji, seldom = true, default = Defaults.PREF_ABC_AFTER_EMOJI, old = listOf(R.string.agent_keys_return)),
        settingRow(Settings.PREF_ABC_AFTER_CLIP, R.string.plan_abc_clip, R.string.plan_abc_clip_about, seldom = true, default = Defaults.PREF_ABC_AFTER_CLIP,
            old = listOf(R.string.agent_keys_return)),
        // the row itself shows the format; the value is the time in it
        settingRow(Settings.PREF_TIMESTAMP_FORMAT, R.string.plan_timestamp, seldom = true, old = listOf(R.string.agent_keys_timestamp)) {
            read { runCatching { getTimestamp(context) }.getOrNull() }
        },
    )) { stringResource(R.string.plan_keys_symbols_sum) },
    PlanGroup("hardware", R.string.plan_keys_hardware, R.drawable.block_ic_keyboard, listOf(
        settingRow(Settings.PREF_ENABLE_HARDWARE_KEYBOARD, R.string.plan_hardware, default = Defaults.PREF_ENABLE_HARDWARE_KEYBOARD, old = listOf(R.string.agent_system_hardware)),
        settingRow(Settings.PREF_SHOW_ONLY_TOOLBAR_WITH_HARDWARE_KEYBOARD, R.string.plan_hardware_bar, R.string.plan_hardware_bar_about,
            default = Defaults.PREF_SHOW_ONLY_TOOLBAR_WITH_HARDWARE_KEYBOARD,
            needs = { if (read { Settings.readToolbarMode(it) } == ToolbarMode.HIDDEN) R.string.plan_needs_bar else null }),
        settingRow(Settings.PREF_ENABLE_EMOJI_ALT_PHYSICAL_KEY, R.string.plan_hardware_emoji, seldom = true, default = Defaults.PREF_ENABLE_EMOJI_ALT_PHYSICAL_KEY),
    )) { stringResource(if (on(Settings.PREF_ENABLE_HARDWARE_KEYBOARD, Defaults.PREF_ENABLE_HARDWARE_KEYBOARD)) R.string.plan_on else R.string.plan_off) },
)) }

/** One row per enabled language: a tap opens its layouts and dictionaries; the one the keyboard uses now says so. */
@Composable
private fun PlanScope.LanguageRows(row: PlanRow) {
    val place = LocalRowPlace.current
    val (enabled, selected) = read { SubtypeSettings.getEnabledSubtypes(true) to it.getString(Settings.PREF_SELECTED_SUBTYPE, null) }
    val cards = remember(enabled, selected) { languageCards(context, prefs) }
    Column(verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        cards.forEachIndexed { i, card ->
            CompositionLocalProvider(LocalRowPlace provides place?.part(PLAN_ROW_TAG + row.id + "_" + i)) {
                BlockLinkRow(look, null, card.label, card.hint, if (card.active) stringResource(R.string.agent_keys_hint_active) else null, true) { open(subtypeRoute(card.subtype)) }
            }
        }
    }
}

/** The names of the enabled languages, in their own language and in that of the settings. */
private fun languageNames(context: Context): List<String> = SubtypeSettings.getEnabledSubtypes(true).flatMap { subtype ->
    val locale = subtype.locale()
    listOf(runInLocale(context, locale) { locale.localizedDisplayName(it.resources) }, locale.localizedDisplayName(context.resources))
}.distinct()

/** One enabled language: [label] is its name in its own language, [hint] the layout and the dictionaries it has. */
class LanguageCardInfo(val subtype: InputMethodSubtype, val label: String, val hint: String, val active: Boolean)

fun languageCards(context: Context, prefs: SharedPreferences): List<LanguageCardInfo> {
    val selected = SubtypeSettings.getSelectedSubtype(prefs).toSettingsSubtype()
    val res = context.resources
    return SubtypeSettings.getEnabledSubtypes(true).map { subtype ->
        val locale = subtype.locale()
        val parts = mutableListOf(SubtypeLocaleUtils.getLayoutDisplayNameInSystemLocale(subtype.mainLayoutNameOrQwerty(), locale))
        if (locale.language != SubtypeLocaleUtils.NO_LANGUAGE) {
            if (hasMainDictionary(context, locale)) parts += res.getString(R.string.agent_keys_hint_main_dict)
            if (hasEmojiDictionary(context, locale)) parts += res.getString(R.string.agent_keys_hint_emoji_dict)
            if (parts.size == 1) parts += res.getString(R.string.agent_keys_hint_no_dict)
        }
        // P128: the name in its own language through a configuration context, never displayName(locale)
        val label = runInLocale(context, locale) { locale.localizedDisplayName(it.resources) }.replaceFirstChar { it.titlecase(locale) }
        LanguageCardInfo(subtype, label, parts.joinToString(" · "), subtype.toSettingsSubtype() == selected)
    }
}

private fun hasMainDictionary(context: Context, locale: Locale): Boolean {
    val (userDicts, hasInternal) = getUserAndInternalDictionaries(context, locale)
    return hasInternal || userDicts.any { it.name.startsWith(Dictionary.TYPE_MAIN) }
}

/** Read only: an emoji dictionary in the cache folder or bundled for this language (nothing is extracted here). */
private fun hasEmojiDictionary(context: Context, locale: Locale): Boolean {
    if (DictionaryInfoUtils.getCachedDictsForLocale(locale, context).any { it.name.substringBefore("_").substringBefore(".") == Dictionary.TYPE_EMOJI })
        return true
    val bundled = DictionaryInfoUtils.getAssetsDictionaryList(context)?.filter { it.substringBefore("_") == Dictionary.TYPE_EMOJI }
    if (bundled.isNullOrEmpty()) return false
    return LocaleUtils.getBestMatch(locale, bundled) { DictionaryInfoUtils.extractLocaleFromAssetsDictionaryFile(it) } != null
}

/** The page of one language (layouts, dictionaries, secondary languages). */
fun subtypeRoute(subtype: InputMethodSubtype) = SettingsDestination.Subtype + subtype.toSettingsSubtype().toPref()

private val localesWithLocalizedNumberRow = listOf("ar", "bn", "ckb", "fa", "gu", "hi", "kn", "mr", "ne", "th", "ur")
