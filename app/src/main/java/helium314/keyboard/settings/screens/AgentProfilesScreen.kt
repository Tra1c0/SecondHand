// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.agentkeyboard.core.ProfileGroup
import helium314.keyboard.agent.BlockLooks
import helium314.keyboard.agent.FlatPreset
import helium314.keyboard.agent.KeyboardProfileStore
import helium314.keyboard.agent.AgentDocumentIO
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AgentProfilesScreen(onClickBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { KeyboardProfileStore(context) }
    var revision by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<Question?>(null) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var exportContent by rememberSaveable { mutableStateOf<String?>(null) }
    var importGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val encoded = exportContent
        exportContent = null
        if (uri != null && encoded != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { AgentDocumentIO.writeJson(context, uri, encoded) }
                    error = false; notice = R.string.agent_file_exported
                } catch (_: Exception) { error = true }
                finally { busy = false }
            }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val group = importGroup?.let { runCatching { ProfileGroup.valueOf(it) }.getOrNull() }
        importGroup = null
        if (uri != null && group != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        store.importSaved(AgentDocumentIO.readJson(context, uri), group)
                    }
                    revision++; error = false; notice = R.string.agent_profile_imported
                } catch (_: Exception) { error = true }
                finally { busy = false }
            }
        }
    }

    fun runChange(change: () -> Unit) {
        runCatching(change).onSuccess { revision++; error = false }.onFailure { error = true }
    }

    AgentSettingsTheme {
        SearchSettingsScreen(onClickBack, stringResource(R.string.agent_profiles_title), emptyList()) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text(stringResource(R.string.agent_profiles_intro), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                key(revision) {
                    val blockPreset = remember { FlatPreset(context, BlockLooks.current(context.prefs()).theme) }
                    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.agent_block_preset_title), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.agent_block_preset_description), style = MaterialTheme.typography.bodyMedium)
                            if (blockPreset.isApplied()) ActiveText()
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(enabled = !busy, onClick = { pending = Question(R.string.agent_block_preset_title, R.string.agent_profile_apply_block_confirm) { blockPreset.apply() } }) {
                                    Text(stringResource(R.string.agent_block_preset_apply))
                                }
                                TextButton(enabled = !busy && blockPreset.canRestore, onClick = { runChange { blockPreset.restore() } }) {
                                    Text(stringResource(R.string.agent_block_preset_restore))
                                }
                            }
                        }
                    }
                    store.availableGroups.forEach { group ->
                        Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(stringResource(group.titleResource()), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(group.descriptionResource()), style = MaterialTheme.typography.bodyMedium)
                                if (store.hasSaved(group) && store.matchesCurrent(group)) ActiveText()
                                if (group == ProfileGroup.GESTURES) {
                                    // all space bar gestures, including the opt-in wheel on hold
                                    TextButton(onClick = { SettingsDestination.navigateTo(SettingsPlan.route(SettingsArea.GESTURES, "space")) }) {
                                        Text(stringResource(R.string.plan_gestures_space))
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(enabled = !busy, onClick = {
                                        if (store.hasSaved(group)) pending = Question(group.titleResource(), R.string.agent_profile_overwrite_confirm) { store.saveCurrent(group) }
                                        else runChange { store.saveCurrent(group) }
                                    }) { Text(stringResource(R.string.agent_profile_save)) }
                                    TextButton(enabled = !busy && store.hasSaved(group), onClick = {
                                        pending = Question(group.titleResource(), R.string.agent_profile_apply_confirm) { store.restoreSaved(group) }
                                    }) { Text(stringResource(R.string.agent_profile_apply)) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(enabled = !busy && store.hasSaved(group), onClick = {
                                        busy = true
                                        scope.launch {
                                            try {
                                                exportContent = withContext(Dispatchers.IO) { requireNotNull(store.exportSaved(group)) }
                                                saveFile.launch("SecondHand-${group.name.lowercase(java.util.Locale.ROOT)}-profile.json")
                                            } catch (_: Exception) { error = true }
                                            finally { busy = false }
                                        }
                                    }) { Text(stringResource(R.string.agent_file_export)) }
                                    TextButton(enabled = !busy, onClick = {
                                        importGroup = group.name
                                        openFile.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
                                    }) { Text(stringResource(R.string.agent_file_import)) }
                                }
                                TextButton(enabled = !busy, onClick = { pending = Question(group.titleResource(), R.string.agent_profile_reset_confirm) { store.reset(group) } }) {
                                    Text(stringResource(R.string.agent_profile_reset))
                                }
                            }
                        }
                    }
                }
                if (notice != 0) Text(stringResource(notice))
            }
        }
        pending?.let { question ->
            AlertDialog(
                onDismissRequest = { pending = null },
                title = { Text(stringResource(question.title)) },
                text = { Text(stringResource(question.text)) },
                confirmButton = {
                    TextButton(onClick = {
                        pending = null
                        runChange(question.change)
                    }) { Text(stringResource(android.R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(android.R.string.cancel)) } },
            )
        }
        if (error) {
            AlertDialog(
                onDismissRequest = { error = false },
                text = { Text(stringResource(R.string.agent_profile_error)) },
                confirmButton = { TextButton(onClick = { error = false }) { Text(stringResource(android.R.string.ok)) } },
            )
        }
    }
}

/** What a button would replace, asked before it does. */
private class Question(val title: Int, val text: Int, val change: () -> Unit)

/** Stage 134: says that the settings are those of this profile (the page "System & Daten" showed it by a frame before). */
@Composable
private fun ActiveText() = Text(stringResource(R.string.agent_system_profile_active), color = MaterialTheme.colorScheme.primary,
    style = MaterialTheme.typography.bodyMedium)

private fun ProfileGroup.titleResource() = when (this) {
    ProfileGroup.DESIGN -> R.string.agent_profile_design
    ProfileGroup.LAYOUT -> R.string.agent_profile_layout
    ProfileGroup.GESTURES -> R.string.agent_profile_gestures
}

private fun ProfileGroup.descriptionResource() = when (this) {
    ProfileGroup.DESIGN -> R.string.agent_profile_design_description
    ProfileGroup.LAYOUT -> R.string.agent_profile_layout_description
    ProfileGroup.GESTURES -> R.string.agent_profile_gestures_description
}
