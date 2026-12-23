// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.agentkeyboard.core.BuiltinAction
import dev.agentkeyboard.core.SkillBinding
import dev.agentkeyboard.core.TranslationLanguage
import dev.agentkeyboard.core.WorkflowProvider
import dev.agentkeyboard.core.WritingTone
import helium314.keyboard.agent.DictationProblem
import helium314.keyboard.agent.ModelSettings
import helium314.keyboard.agent.OnDeviceSpeechEngine
import helium314.keyboard.agent.SkillBindingStore
import helium314.keyboard.agent.SpeechLanguage
import helium314.keyboard.agent.SpeechPack
import helium314.keyboard.agent.SpeechPacks
import helium314.keyboard.agent.WorkflowStore
import helium314.keyboard.agent.providers.CloudProviders
import helium314.keyboard.agent.security.EncryptedCredentialStore
import helium314.keyboard.agent.security.credentialAccessAllowed
import helium314.keyboard.agent.skillToolbarKey
import helium314.keyboard.agent.titleResource
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.isKeyPinned
import helium314.keyboard.latin.utils.pinKey
import helium314.keyboard.latin.utils.unpinKey
import helium314.keyboard.settings.SettingsDestination
import java.util.Locale

/*
 * Stage 134: "KI & Automationen". Like the pages it opens: no screenshots while it is shown, and nothing of the
 * credential-protected storage is read while the device is locked (Direct Boot). The key itself is never read here, only
 * whether one is stored.
 */

/** Replaces the check of the on-device recognizer in tests. */
@VisibleForTesting
internal var dictationAvailable: ((Context) -> Boolean) = { OnDeviceSpeechEngine(it).available }

private fun PlanScope.unlocked() = !away && read { credentialAccessAllowed(context) }
private val needsUnlock: PlanScope.() -> Int? = { if (unlocked()) null else R.string.plan_needs_unlock }

private fun PlanScope.models(): ModelSettings? = if (unlocked()) runCatching { ModelSettings(context) }.getOrNull() else null
private fun PlanScope.provider(): WorkflowProvider? = read { models()?.runCatching { provider }?.getOrNull() }

internal val aiPlan by lazy { AreaPlan(SettingsArea.AI, around = { NoScreenshots(context) }, groups = listOf(
    PlanGroup("provider", R.string.plan_provider, R.drawable.block_ic_key, listOf(
        PlanRow("ai_provider", R.string.plan_provider_which, R.string.plan_provider_about, old = listOf(R.string.agent_ai_area_provider), needs = needsUnlock) { ProviderRow(it) },
        pageRow(SettingsDestination.AgentAi, R.string.plan_key, needs = needsUnlock, value = { keyState() }),
        pageRow(SettingsDestination.AgentAi, R.string.plan_model, id = "ai_model", needs = needsUnlock) {
            read { models()?.runCatching { model(provider) }?.getOrNull() }?.ifEmpty { stringResource(R.string.plan_model_none) }
        },
    )) { provider()?.let(CloudProviders::displayName) ?: stringResource(R.string.plan_needs_unlock) },
    PlanGroup("skills", R.string.plan_skills, R.drawable.block_ic_lightning, listOf(
        skillRow(1, R.string.plan_skill_1), skillRow(2, R.string.plan_skill_2), skillRow(3, R.string.plan_skill_3),
        PlanRow("skills_in_bar", R.string.plan_skills_bar, old = listOf(R.string.agent_bar_skills)) { SkillsInBarRow(it) },
        PlanRow("ai_language", R.string.plan_translate_to, R.string.plan_translate_to_about, old = listOf(R.string.agent_ai_area_language), needs = needsUnlock) { row ->
            BlockChoiceRow(look, stringResource(row.title), null, TranslationLanguage.entries.map { languageName(it) to it },
                read { models()?.runCatching { translationLanguage }?.getOrNull() }) { target -> models()?.runCatching { setTranslationLanguage(target) }; changed() }
        },
        PlanRow("ai_tone", R.string.plan_tone, R.string.plan_tone_about, old = listOf(R.string.agent_ai_area_tone), needs = needsUnlock) { row ->
            BlockChoiceRow(look, stringResource(row.title), null, WritingTone.entries.map { stringResource(it.titleResource()) to it },
                read { models()?.runCatching { writingTone }?.getOrNull() }) { target -> models()?.runCatching { setWritingTone(target) }; changed() }
        },
        pageRow(SettingsDestination.AgentSkills, R.string.plan_skill_file, R.string.plan_skill_file_about, seldom = true, needs = needsUnlock),
    )) {
        val all = bindings()
        if (all?.isFailure == true) stringResource(R.string.plan_unreadable)
        else all?.getOrNull()?.let { list -> stringResource(R.string.plan_skills_sum, list.count { it.action != BuiltinAction.NONE }) }.orEmpty()
    },
    PlanGroup("workflows", R.string.plan_workflows, R.drawable.block_ic_flow, listOf(
        pageRow(SettingsDestination.AgentWorkflows, R.string.plan_workflows_mine, R.string.plan_workflows_about, needs = needsUnlock) {
            workflows()?.let { if (it.isFailure) stringResource(R.string.plan_unreadable) else it.getOrThrow().toString() }
        },
        pageRow(SettingsDestination.AgentWorkflows, R.string.plan_workflow_new, id = "workflow_new", needs = needsUnlock, icon = R.drawable.block_ic_plus),
        pageRow(SettingsDestination.AgentWorkflows, R.string.plan_workflow_file, R.string.plan_workflow_file_about, seldom = true, id = "workflow_file", needs = needsUnlock),
    )) {
        when (val count = workflows()?.getOrDefault(-1)) {
            null -> ""
            -1 -> stringResource(R.string.plan_unreadable)
            0 -> stringResource(R.string.plan_workflows_none)
            else -> stringResource(R.string.plan_workflows_sum, count)
        }
    },
    PlanGroup("dictation", R.string.plan_dictation, R.drawable.block_ic_microphone, listOf(
        pageRow(SettingsDestination.AgentDictation, R.string.plan_dictation_device, R.string.plan_dictation_device_about) {
            stringResource(if (recognizer()) R.string.plan_dictation_there else R.string.plan_dictation_missing)
        },
        PlanRow("dictation_microphone", R.string.plan_microphone, R.string.plan_microphone_about) { PermissionRow(it.title, Manifest.permission.RECORD_AUDIO) },
        PlanRow("dictation_pack", R.string.plan_speech_packs, shown = { loadsSpeechPacks(it) }, extra = ::speechLanguages) { SpeechPackRows(it) },
    )) {
        stringResource(when {
            !recognizer() -> R.string.plan_dictation_missing
            !granted(Manifest.permission.RECORD_AUDIO) -> R.string.plan_microphone_missing
            else -> R.string.plan_dictation_device
        })
    },
    PlanGroup("runs", R.string.plan_runs, R.drawable.block_ic_list, listOf(
        pageRow(SettingsDestination.AgentRuns, R.string.plan_runs_last, R.string.plan_runs_about, needs = needsUnlock),
    )) { stringResource(R.string.plan_runs_sum) },
)) }

/** Keeps the page out of screenshots and out of the overview of the apps while it is shown. */
@Composable
private fun NoScreenshots(context: Context) {
    val window = context.activity()?.window
    DisposableEffect(window) {
        SecureWindow.acquire(window)
        onDispose { SecureWindow.release(window) }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
private fun PlanScope.ProviderRow(row: PlanRow) {
    val all = CloudProviders.SUPPORTED
    BlockSegmentRow(look, stringResource(row.title), null, all.map { Segment(CloudProviders.displayName(it), PROVIDER_TAG + it.id, unlocked()) }, all.indexOf(provider())) { i ->
        models()?.runCatching { setProvider(all[i]) }
        changed()
    }
}

/** Whether a key of the chosen provider is stored. */
@Composable
private fun PlanScope.keyState(): String? {
    val provider = provider() ?: return null
    return key(provider) {
        val stored = loaded(provider) { runCatching { EncryptedCredentialStore(context).contains(CloudProviders.slot(provider)) } }
        when {
            stored == null -> null
            stored.isFailure -> stringResource(R.string.plan_key_unavailable)
            else -> stringResource(if (stored.getOrThrow()) R.string.plan_key_stored else R.string.plan_key_missing)
        }
    }
}

@Composable
/** Null until read and while the phone is locked. */
private fun PlanScope.bindings(): Result<List<SkillBinding>>? = unlocked().let { open -> loaded(open) { if (open) runCatching { SkillBindingStore(context).read() } else null } }

@Composable
private fun PlanScope.workflows(): Result<Int>? = unlocked().let { open -> loaded(open) { if (open) runCatching { WorkflowStore(context).read().size } else null } }

/** One of the three skill keys: what it does stands at its end, the page to change it behind. */
private fun skillRow(slot: Int, title: Int) = pageRow(SettingsDestination.AgentSkills, title, id = "skill_$slot", needs = needsUnlock) {
    val all = bindings()
    if (all?.isFailure == true) stringResource(R.string.plan_unreadable)
    else all?.getOrNull()?.firstOrNull { it.slot == slot }?.let { if (it.label.isNotBlank()) it.label else stringResource(it.action.titleResource()) }
}

/** Which of the three skill keys stand in the bar. A full bar takes no further one and says so. */
@Composable
private fun PlanScope.SkillsInBarRow(row: PlanRow) {
    var open by rememberSaveable { mutableStateOf(false) }
    val keys = (1..3).map { skillToolbarKey(it) }
    val pinned = read { prefs -> keys.map { isKeyPinned(prefs, it) } }
    val title = stringResource(row.title)
    // the pinned ones stand beside the words: a bar without words shows none of them (they can be chosen all the same)
    val seen = read { Settings.readToolbarMode(it) }.let { it == ToolbarMode.EXPANDABLE || it == ToolbarMode.SUGGESTION_STRIP }
    BlockLinkRow(look, null, title, if (seen) null else stringResource(R.string.plan_needs_bar_words), stringResource(R.string.agent_bar_skills_value, pinned.count { it }), true, caret = R.drawable.block_ic_caret_down) { open = true }
    if (open) BlockSheet(look, title, { open = false }) {
        keys.forEachIndexed { i, key ->
            BlockSwitchRow(look, null, stringResource(R.string.agent_skill_slot, i + 1), null, pinned[i], true, Modifier.testTag(SKILL_PIN_TAG + (i + 1))) { on ->
                if (!on) unpinKey(prefs, key)
                else if (!pinKey(prefs, key)) Toast.makeText(context, R.string.agent_bar_pin_full, Toast.LENGTH_LONG).show()
                KeyboardSwitcher.getInstance().setThemeNeedsReload()
            }
        }
    }
}

private fun PlanScope.recognizer() = read { runCatching { dictationAvailable(context) }.getOrDefault(false) }

/** From Android 13 on an app can load the packs of the recognizer. */
private fun loadsSpeechPacks(context: Context) =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runCatching { dictationAvailable(context) }.getOrDefault(false)

/** The names of the languages whose packs are shown, for the search. */
private fun speechLanguages(context: Context): List<String> = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) emptyList()
    else SpeechLanguage.ofLayouts().map { DictationProblem.languageName(context, it) }

/** Stage 135: the speech pack of each language that has a layout. A missing one is loaded with a tap. */
@Composable
private fun PlanScope.SpeechPackRows(row: PlanRow) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val place = LocalRowPlace.current
    val tags = remember { SpeechLanguage.ofLayouts() }
    // the region is said only where it tells two packs apart
    val names = remember {
        tags.map { DictationProblem.languageName(context, it) }.let { short -> tags.mapIndexed { i, tag -> DictationProblem.languageName(context, tag, exact = short.count { it == short[i] } > 1) } }
    }
    var packs by remember { mutableStateOf(emptyMap<String, SpeechPack>()) }
    LifecycleResumeEffect(tags) {
        SpeechPacks.open(context, tags) { packs = it }
        onPauseOrDispose { SpeechPacks.close() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        tags.forEachIndexed { i, tag ->
            CompositionLocalProvider(LocalRowPlace provides if (i == 0) place else place?.part(PLAN_ROW_TAG + row.id + "_" + tag)) {
                SpeechPackRow(tag, names[i], packs[tag] ?: SpeechPack(SpeechPack.State.ASKING))
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun PlanScope.SpeechPackRow(tag: String, name: String, pack: SpeechPack) {
    val (about, value) = when (pack.state) {
        SpeechPack.State.ASKING -> null to null
        SpeechPack.State.READY -> R.string.plan_speech_pack_ready to stringResource(R.string.plan_dictation_there)
        SpeechPack.State.MISSING -> R.string.plan_speech_pack_missing to stringResource(R.string.plan_speech_pack_load)
        SpeechPack.State.LOADING -> R.string.plan_speech_pack_loading to pack.percent?.let { stringResource(R.string.plan_percent, it) }
        SpeechPack.State.PLANNED -> R.string.plan_speech_pack_planned to stringResource(R.string.plan_speech_pack_waits)
        SpeechPack.State.UNSUPPORTED -> R.string.plan_speech_pack_unsupported to stringResource(R.string.plan_dictation_missing)
        SpeechPack.State.UNKNOWN -> R.string.plan_speech_pack_unknown to stringResource(R.string.plan_speech_pack_load)
        SpeechPack.State.FAILED -> (if (pack.code == 0) R.string.plan_speech_pack_silent else R.string.plan_speech_pack_failed) to
            stringResource(R.string.agent_dictation_again)
    }
    val loads = pack.state in LOADABLE
    val load = stringResource(R.string.agent_dictation_load)
    BlockRow(look, stringResource(R.string.plan_speech_pack, name), about?.let { stringResource(it, pack.code) },
        action = { source, usable ->
            if (loads) Modifier.clickable(source, null, usable, onClickLabel = load, role = Role.Button) { SpeechPacks.load(context, tag) }
            else Modifier.semantics(mergeDescendants = true) {} // read aloud as one row all the same
        },
    ) { ink ->
        if (value != null) RowValue(value, look, ink)
        if (loads) { // a row that does something shows it at its end
            Spacer(Modifier.width(6.u))
            BlockIcon(if (pack.state == SpeechPack.State.FAILED) R.drawable.block_ic_redo else R.drawable.block_ic_download, look.dim, 16f)
        }
    }
}

private val LOADABLE = setOf(SpeechPack.State.MISSING, SpeechPack.State.PLANNED, SpeechPack.State.UNKNOWN, SpeechPack.State.FAILED)

private fun languageName(language: TranslationLanguage): String = Locale.forLanguageTag(language.code).getDisplayLanguage(Locale.getDefault())

const val PROVIDER_TAG = "agent_ai_provider_"
const val SKILL_PIN_TAG = "bar_skill_pin_"
