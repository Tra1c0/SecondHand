// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.Manifest
import android.content.Context
import android.os.Build
import android.provider.UserDictionary
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.ForcedApps
import helium314.keyboard.agent.LearningData
import helium314.keyboard.agent.SpaceGestures
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.LocaleUtils.localizedDisplayName
import helium314.keyboard.latin.permissions.PermissionsUtil
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.getDictionaryLocales
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/* Stage 134: "Tippen & Korrektur". */

private fun PlanScope.corrects() = on(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)
private fun PlanScope.barShowsWords() = read { Settings.readToolbarMode(it).let { mode -> mode == ToolbarMode.SUGGESTION_STRIP || mode == ToolbarMode.EXPANDABLE } }
private fun PlanScope.suggests() = barShowsWords() && on(Settings.PREF_SHOW_SUGGESTIONS, Defaults.PREF_SHOW_SUGGESTIONS)

private val needsCorrection: PlanScope.() -> Int? = { if (corrects()) null else R.string.agent_typing_needs_autocorrect }
/** What is on and keeps collecting can always be switched off, also without autocorrection. */
private fun needsCorrectionUnlessOn(key: String): PlanScope.() -> Int? = { if (on(key, false)) null else needsCorrection() }
private val needsBarWords: PlanScope.() -> Int? = { if (barShowsWords()) null else R.string.plan_needs_bar_words }
private val needsSuggestions: PlanScope.() -> Int? = {
    when { !barShowsWords() -> R.string.plan_needs_bar_words; !suggests() -> R.string.plan_needs_suggestions; else -> null }
}
private val needsWordsOrCorrection: PlanScope.() -> Int? = { if (suggests() || corrects()) null else R.string.agent_typing_emoji_off }

internal val typingPlan by lazy { AreaPlan(SettingsArea.TYPING, head = levelHead, groups = listOf(
    PlanGroup("correct", R.string.plan_type_correct, R.drawable.block_ic_check, listOf(
        switchRow(AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT, R.string.plan_sentence, true, R.string.plan_sentence_about,
            old = listOf(R.string.agent_typing_sentence_context), needs = needsCorrection),
        switchRow(AgentPreferences.AUTO_PUNCTUATION, R.string.plan_auto_punctuation, true, R.string.plan_auto_punctuation_about, needs = needsCorrection),
        switchRow(AgentPreferences.AUTOCORRECT_SWAPPED_LETTERS, R.string.plan_swapped, true, R.string.plan_swapped_about,
            old = listOf(R.string.agent_typing_swapped_letters), needs = needsCorrection),
        switchRow(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, R.string.plan_umlaut, true, R.string.plan_umlaut_about, needs = needsCorrection),
        settingRow(Settings.PREF_AUTOCORRECT_SHORTCUTS, R.string.plan_shortcuts, R.string.plan_shortcuts_about,
            default = Defaults.PREF_AUTOCORRECT_SHORTCUTS, needs = needsCorrection),
        // hints only, works without autocorrection
        switchRow(AgentPreferences.FORMAT_GUARD, R.string.plan_format_guard, true, R.string.plan_format_guard_about),
        PlanRow(FORCED_APPS, R.string.plan_forced_apps, R.string.plan_forced_apps_about, old = listOf(R.string.agent_forced_title)) { ForcedAppsRow(it) },
        switchRow(AgentPreferences.AUTOCORRECT_RETRO_REPAIR, R.string.plan_retro, true, R.string.plan_retro_about, seldom = true, needs = needsCorrection),
        switchRow(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, R.string.plan_keep_valid, false, R.string.plan_keep_valid_about, seldom = true,
            needs = needsCorrection),
        settingRow(Settings.PREF_AUTO_CORRECT_CONFIDENCE, R.string.plan_confidence, R.string.plan_confidence_about, seldom = true, needs = needsCorrection),
        switchRow(AgentPreferences.AUTOCORRECT_ENHANCED_RANKING, R.string.plan_ranking, false, R.string.plan_ranking_about, seldom = true,
            old = listOf(R.string.agent_typing_enhanced_ranking), needs = needsCorrection),
        switchRow(AgentPreferences.AUTOCORRECT_SLANG_LEARNING, R.string.plan_slang, true, R.string.plan_slang_about, seldom = true, needs = {
            when {
                !corrects() -> R.string.agent_typing_needs_autocorrect
                !on(AgentPreferences.MEMORY, false) -> R.string.agent_typing_needs_memory
                else -> null
            }
        }),
        settingRow(Settings.PREF_AUTOCORRECT_CAPITALIZED_SUGGESTION, R.string.plan_capitalized, R.string.plan_capitalized_about, seldom = true,
            default = Defaults.PREF_AUTOCORRECT_CAPITALIZED_SUGGESTION, needs = needsCorrection),
        settingRow(Settings.PREF_MORE_AUTO_CORRECTION, R.string.plan_more_correction, seldom = true,
            default = Defaults.PREF_MORE_AUTO_CORRECTION, needs = needsCorrection),
        settingRow(Settings.PREF_BLOCK_POTENTIALLY_OFFENSIVE, R.string.plan_offensive, seldom = true, default = Defaults.PREF_BLOCK_POTENTIALLY_OFFENSIVE),
    )),
    PlanGroup("undo", R.string.plan_type_undo, R.drawable.block_ic_undo, listOf(
        settingRow(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, R.string.plan_revert, R.string.plan_revert_about,
            default = Defaults.PREF_BACKSPACE_REVERTS_AUTOCORRECT, needs = needsCorrection),
        switchRow(AgentPreferences.REACTIVE_CORRECTION_UNDO_CHIP, R.string.plan_undo_chip, true, R.string.plan_undo_chip_about, needs = {
            when {
                !corrects() -> R.string.agent_typing_needs_autocorrect
                !on(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, Defaults.PREF_BACKSPACE_REVERTS_AUTOCORRECT) -> R.string.plan_needs_revert
                else -> null
            }
        }),
        switchRow(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, R.string.plan_remember, false, R.string.plan_remember_about,
            old = listOf(R.string.agent_autocorrect_remember), needs = needsCorrectionUnlessOn(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED)),
        switchRow(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, R.string.plan_learn_typos, false, R.string.plan_learn_typos_about,
            needs = needsCorrectionUnlessOn(AgentPreferences.AUTOCORRECT_LEARN_TYPOS)),
    )),
    PlanGroup("suggest", R.string.plan_type_suggest, R.drawable.block_ic_panel, listOf(
        settingRow(Settings.PREF_SHOW_SUGGESTIONS, R.string.plan_suggestions, default = Defaults.PREF_SHOW_SUGGESTIONS, needs = needsBarWords),
        settingRow(Settings.PREF_BIGRAM_PREDICTIONS, R.string.plan_next_word, default = Defaults.PREF_BIGRAM_PREDICTIONS),
        switchRow(AgentPreferences.REACTIVE_STRIP_HIGHLIGHT, R.string.plan_highlight, true, R.string.plan_highlight_about,
            old = listOf(R.string.agent_typing_reactive_highlight), needs = needsBarWords),
        emojiRow(Settings.PREF_SUGGEST_EMOJIS, R.string.plan_suggest_emojis, null, Defaults.PREF_SUGGEST_EMOJIS, seldom = false),
        switchRow(AgentPreferences.SMART_FIELD_DETECTION, R.string.plan_email_domains, true, R.string.plan_email_domains_about,
            old = listOf(R.string.agent_typing_smart_fields)),
        PlanRow(Settings.PREF_USE_CONTACTS, R.string.plan_names, R.string.plan_names_about, covers = listOf(Settings.PREF_USE_APPS),
            old = listOf(R.string.agent_typing_names)) { NamesRow(it) },
        settingRow(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, R.string.plan_personalized, R.string.plan_personalized_about,
            default = Defaults.PREF_KEY_USE_PERSONALIZED_DICTS),
        emojiRow(Settings.PREF_INLINE_EMOJI_SEARCH, R.string.plan_inline_emoji, R.string.plan_inline_emoji_about, Defaults.PREF_INLINE_EMOJI_SEARCH, seldom = true),
        switchRow(AgentPreferences.REACTIVE_EMOJI_RANKING, R.string.plan_emoji_ranking, false, R.string.plan_emoji_ranking_about, seldom = true,
            needs = needsWordsOrCorrection),
        settingRow(Settings.PREF_SUGGEST_PUNCTUATION, R.string.plan_suggest_punctuation, R.string.plan_suggest_punctuation_about, seldom = true,
            default = Defaults.PREF_SUGGEST_PUNCTUATION),
        settingRow(Settings.PREF_PUNCTUATION_SUGGESTIONS, R.string.plan_punctuation, seldom = true, needs = {
            if (on(Settings.PREF_SUGGEST_PUNCTUATION, Defaults.PREF_SUGGEST_PUNCTUATION)) null else R.string.plan_needs_punctuation
        }),
        settingRow(Settings.PREF_SPELLCHECK_SUGGEST, R.string.plan_spellcheck, seldom = true, default = Defaults.PREF_SPELLCHECK_SUGGEST,
            shown = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }),
        switchRow(AgentPreferences.SMART_BIGRAM_PREDICTIONS, R.string.plan_smart_bigrams, true, R.string.plan_smart_bigrams_about, seldom = true,
            old = listOf(R.string.agent_typing_smart_bigrams)),
        PlanRow(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, R.string.plan_always_show, seldom = true,
            covers = listOf(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT), needs = needsSuggestions) { AlwaysShowRow(it) },
        settingRow(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, R.string.plan_center_enter, seldom = true,
            default = Defaults.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, needs = needsSuggestions),
        switchRow(AgentPreferences.REACTIVE_DELETE_LIVE_WORD, R.string.plan_reactive_delete, false, seldom = true,
            old = listOf(R.string.agent_typing_reactive_delete), needs = needsBarWords),
    )),
    PlanGroup("space", R.string.plan_type_space, R.drawable.block_ic_text_t, listOf(
        settingRow(Settings.PREF_AUTO_CAP, R.string.plan_auto_cap, default = Defaults.PREF_AUTO_CAP),
        settingRow(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, R.string.plan_double_space, R.string.plan_double_space_about,
            default = Defaults.PREF_KEY_USE_DOUBLE_SPACE_PERIOD,
            needs = { if (read(SpaceGestures::doubleTapAssigned)) R.string.plan_double_space_gesture else null }),
        settingRow(Settings.PREF_AUTOSPACE_AFTER_SUGGESTION, R.string.plan_space_after_suggestion, default = Defaults.PREF_AUTOSPACE_AFTER_SUGGESTION),
        settingRow(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, R.string.plan_space_after_punctuation, default = Defaults.PREF_AUTOSPACE_AFTER_PUNCTUATION),
        settingRow(Settings.PREF_SHIFT_REMOVES_AUTOSPACE, R.string.plan_shift_no_space, seldom = true, default = Defaults.PREF_SHIFT_REMOVES_AUTOSPACE),
        settingRow(Settings.PREF_URL_DETECTION, R.string.plan_urls, R.string.plan_urls_about, seldom = true, default = Defaults.PREF_URL_DETECTION),
    )),
    PlanGroup("words", R.string.plan_type_words, R.drawable.block_ic_books, listOf(
        pageRow(SettingsDestination.PersonalDictionaries, R.string.plan_personal_dictionary, id = SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY) {
            wordCounts()?.personalWords?.let { pluralStringResource(R.plurals.plan_words, it, it) }
        },
        pageRow(SettingsDestination.AgentLearning, R.string.plan_learned, R.string.plan_learned_about),
        pageRow(SettingsDestination.AgentMemory, R.string.plan_memory) {
            stringResource(if (on(AgentPreferences.MEMORY, false)) R.string.plan_on else R.string.plan_off)
        },
        settingRow(Settings.PREF_ADD_TO_PERSONAL_DICTIONARY, R.string.plan_add_words, R.string.plan_add_words_about,
            default = Defaults.PREF_ADD_TO_PERSONAL_DICTIONARY, needs = {
                if (on(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, Defaults.PREF_KEY_USE_PERSONALIZED_DICTS)) null else R.string.plan_needs_personalized
            }),
        PlanRow(AgentPreferences.LEARNING_PAUSED, R.string.plan_pause_learning, R.string.plan_pause_learning_about,
            isOn = { read { LearningData.isPaused(context) } }) { row ->
            // pausing keeps what was learned; switching learning off is "Persönliche Vorschläge"
            BlockSwitchRow(look, null, stringResource(row.title), stringResource(row.about!!), row.isOn!!(), true) {
                runCatching { LearningData.setPaused(context, it) }
                changed()
            }
        },
        pageRow(SettingsDestination.Dictionaries, R.string.plan_dictionaries) { wordCounts()?.dictionaries?.size?.toString() },
    )) { stringResource(R.string.plan_type_words_sum) },
)) }

private const val FORCED_APPS = "forced_apps"

/** The three levels of the autocorrection ([TypingAutocorrect]) with the sentence that explains the chosen one. */
private val levelHead = PlanHead(Settings.PREF_AUTO_CORRECTION, R.string.agent_typing_autocorrect) {
    val level = read(TypingAutocorrect::current)
    val levels = TypingAutocorrect.Level.entries
    val names = listOf(R.string.agent_typing_level_off to "off", R.string.agent_typing_level_gentle to "gentle", R.string.agent_typing_level_bold to "bold")
    Column {
        HeadLabel(look, stringResource(R.string.agent_typing_autocorrect))
        BlockSegments(look, stringResource(R.string.agent_typing_autocorrect), names.map { (name, tag) -> Segment(stringResource(name), TYPING_LEVEL_TAG + tag) },
            level?.ordinal ?: -1) { TypingAutocorrect.apply(prefs, levels[it]) }
        Text(
            stringResource(when (level) {
                TypingAutocorrect.Level.OFF -> R.string.agent_typing_level_off_hint
                TypingAutocorrect.Level.GENTLE -> R.string.agent_typing_level_gentle_hint
                TypingAutocorrect.Level.BOLD -> R.string.agent_typing_level_bold_hint
                null -> R.string.agent_typing_level_custom
            }),
            style = blockText(14f, 460, 94, lineHeight = 1.3f), color = look.dim,
            modifier = Modifier.padding(start = 6.u, end = 6.u, top = 9.u).testTag(if (level == null) TYPING_CUSTOM_TAG else TYPING_HINT_TAG),
        )
    }
}

/** A switch that needs an emoji dictionary: off by default without one, and a hint where to get it when it is switched on. */
private fun emojiRow(key: String, title: Int, about: Int?, default: Boolean, seldom: Boolean) = settingRow(key, title, about, seldom, needs = needsWordsOrCorrection,
    isOn = { on(key, default && read { DictionaryInfoUtils.getLocalesWithEmojiDicts(context).isNotEmpty() }) })

@Composable
private fun PlanScope.ForcedAppsRow(row: PlanRow) {
    var open by rememberSaveable { mutableStateOf(false) }
    val count = read { ForcedApps.read(it).size }
    BlockLinkRow(look, null, stringResource(row.title), stringResource(row.about!!),
        if (count == 0) stringResource(R.string.agent_forced_none) else stringResource(R.string.agent_forced_value, count), true) { open = true }
    if (open) AgentForcedAppsDialog(onDismiss = { open = false }, onChanged = ::changed)
}

/** Contacts and app names in one choice; contacts ask for their permission first. */
@Composable
private fun PlanScope.NamesRow(row: PlanRow) {
    val activity = context.getActivity()
    fun put(contacts: Boolean, apps: Boolean) = prefs.edit { putBoolean(Settings.PREF_USE_CONTACTS, contacts); putBoolean(Settings.PREF_USE_APPS, apps) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) prefs.edit { putBoolean(Settings.PREF_USE_CONTACTS, true) }
    }
    val choices = listOf(R.string.plan_names_both to (true to true), R.string.plan_names_contacts to (true to false),
        R.string.plan_names_apps to (false to true), R.string.plan_names_none to (false to false)).map { stringResource(it.first) to it.second }
    val current = on(Settings.PREF_USE_CONTACTS, Defaults.PREF_USE_CONTACTS) to on(Settings.PREF_USE_APPS, Defaults.PREF_USE_APPS)
    BlockChoiceRow(look, stringResource(row.title), stringResource(row.about!!), choices, current) { (contacts, apps) ->
        val granted = activity == null || PermissionsUtil.checkAllPermissionsGranted(activity, Manifest.permission.READ_CONTACTS)
        put(contacts && granted, apps)
        if (contacts && !granted) launcher.launch(Manifest.permission.READ_CONTACTS)
    }
}

@Composable
private fun PlanScope.AlwaysShowRow(row: PlanRow) {
    val always = on(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, Defaults.PREF_ALWAYS_SHOW_SUGGESTIONS)
    val notWeb = on(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT, Defaults.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT)
    val choices = listOf(R.string.plan_always_show_app, R.string.plan_always_show_all, R.string.plan_always_show_not_web).mapIndexed { i, name -> stringResource(name) to i }
    BlockChoiceRow(look, stringResource(row.title), null, choices, if (!always) 0 else if (notWeb) 2 else 1) { choice ->
        prefs.edit {
            putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, choice > 0)
            if (choice > 0) putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT, choice == 2)
        }
    }
}

/** The numbers behind the dictionaries, which need disk and a content provider: read off the main thread, null until then. */
@Composable
private fun PlanScope.wordCounts(): WordCounts? {
    val counts by produceState<WordCounts?>(null) { value = withContext(Dispatchers.IO) { WordCounts.read(context) } }
    return counts
}

/** Values of the rows that need disk or a content provider. */
class WordCounts(val dictionaries: List<String>, val personalWords: Int?) {
    companion object {
        fun read(context: Context): WordCounts {
            val languages = SubtypeSettings.getEnabledSubtypes(true).map { it.locale().language }.toSet()
            val dictionaries = runCatching {
                getDictionaryLocales(context).filter { it.language in languages }
                    .map { it.localizedDisplayName(context.resources) }.distinct().sorted()
            }.getOrDefault(emptyList())
            // all words of the personal dictionary, every language; null when the provider is not there
            val personal = runCatching {
                context.contentResolver.query(UserDictionary.Words.CONTENT_URI, arrayOf(UserDictionary.Words._ID), null, null, null)
                    ?.use { it.count }
            }.getOrNull()
            return WordCounts(dictionaries, personal)
        }
    }
}

const val TYPING_LEVEL_TAG = "typing_level_"
const val TYPING_CUSTOM_TAG = "typing_level_custom"
const val TYPING_HINT_TAG = "typing_level_hint"
