// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import helium314.keyboard.agent.KeyboardCommands
import helium314.keyboard.agent.PlaceCommand
import helium314.keyboard.latin.R
import helium314.keyboard.settings.SearchSettingsScreen

/**
 * Stage 24: one switch per command (the main switch and the sign are rows of the area page since stage 134). A command that needs a runtime permission
 * (24c contacts) asks for it here: a keyboard service cannot show the system's permission dialog.
 */
@Composable
fun AgentCommandsScreen(onClickBack: () -> Unit) {
    val context = LocalContext.current
    val prefix = remember { KeyboardCommands.prefix(context) }
    fun granted() = KeyboardCommands.registry.mapNotNull { it.permission }.toSet()
        .filter { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }.toSet()
    var allowed by remember { mutableStateOf(granted()) }
    var refused by remember { mutableStateOf(setOf<String>()) }
    var asked by remember { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        // the permission can change in the system settings while this page is in the background
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) allowed = granted() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        val permission = asked ?: return@rememberLauncherForActivityResult
        allowed = if (result) allowed + permission else allowed - permission
        refused = if (result) refused - permission else refused + permission
    }
    fun ask(permission: String) { asked = permission; request.launch(permission) }
    SearchSettingsScreen(onClickBack, stringResource(R.string.plan_commands_which), emptyList()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.agent_commands_description, prefix.toString()))
            if (KeyboardCommands.registry.isEmpty()) Text(stringResource(R.string.agent_commands_none))
            for (command in KeyboardCommands.registry) {
                var on by remember(command.name) { mutableStateOf(KeyboardCommands.isCommandEnabled(context, command.name)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("$prefix${command.name}", style = MaterialTheme.typography.titleMedium)
                        Text(command.description(context), style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(checked = on, onCheckedChange = {
                        on = it
                        KeyboardCommands.setCommandEnabled(context, command.name, it)
                        val permission = command.permission
                        if (it && permission != null && permission !in allowed) ask(permission)
                    })
                }
                val permission = command.permission
                if (on && permission != null && permission !in allowed) {
                    Text(stringResource(R.string.agent_commands_permission_missing, "$prefix${command.name}"))
                    Button(onClick = { ask(permission) }) { Text(stringResource(R.string.agent_commands_permission_allow)) }
                    if (permission in refused) Text(stringResource(R.string.agent_commands_permission_refused))
                }
            }
            AgentScreenReaderSection(prefix) // stage 24e
            AgentEmojiMixSection() // stage 25a
        }
    }
}

/** Own shortcuts (stage 24f) and saved places; a page of its own since stage 134. */
@Composable
fun AgentSnippetsScreen(onClickBack: () -> Unit) {
    val context = LocalContext.current
    SearchSettingsScreen(onClickBack, stringResource(R.string.plan_snippets), emptyList()) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AgentSnippetsSection(remember { KeyboardCommands.prefix(context) })
            if (KeyboardCommands.registry.any { it.name == PlaceCommand.name }) SavedPlacesSection()
        }
    }
}
