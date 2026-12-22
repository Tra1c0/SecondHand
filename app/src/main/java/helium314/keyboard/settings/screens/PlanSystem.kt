// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.os.Build
import android.text.format.DateUtils
import android.widget.Toast
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import helium314.keyboard.agent.security.credentialAccessAllowed
import helium314.keyboard.agent.updates.GitHubUpdateClient
import helium314.keyboard.agent.updates.UpdateError
import helium314.keyboard.agent.updates.UpdateHttp
import helium314.keyboard.agent.updates.UpdateSettings
import helium314.keyboard.agent.updates.UpdateStatus
import helium314.keyboard.agent.updates.Updates
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.DebugSettings
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.preferences.BackupRestorePreference
import helium314.keyboard.settings.screens.gesturedata.END_DATE_EPOCH_MILLIS
import helium314.keyboard.settings.screens.gesturedata.TWO_WEEKS_IN_MILLIS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.prefs
import java.util.Locale

/* Stage 134: "System & Daten". */

/** Makes the client for "Jetzt prüfen"; it is built only on that tap (tests pass an offline one). */
@VisibleForTesting
internal var updateClient: (Context) -> GitHubUpdateClient = { GitHubUpdateClient(UpdateHttp.calls(it)) }

/** The update settings live in credential-protected storage, which cannot be read before the first unlock (P145). */
private fun PlanScope.updates(): UpdateSettings? = read { if (credentialAccessAllowed(context)) runCatching { UpdateSettings(context) }.getOrNull() else null }
private fun PlanScope.installed() = runCatching { Updates.installedVersion(context) }.getOrDefault(0L)
private val needsUpdates: PlanScope.() -> Int? = { if (updates() == null) R.string.plan_needs_unlock else null }

/** The stored result of the last check in words, null while the device is locked. */
private fun PlanScope.updateText(): UpdateCardText? = updates()?.let { settings ->
    runCatching {
        val installed = installed()
        updateCardText(context, settings.status, installed, settings.checkedAt, settings.daily, System.currentTimeMillis(), settings.newerBuild(installed))
    }.getOrNull()
}

internal val systemPlan by lazy { AreaPlan(SettingsArea.SYSTEM, listOf(
    PlanGroup("updates", R.string.agent_updates_title, R.drawable.block_ic_download, listOf(
        PlanRow("updates_check", R.string.agent_updates_check_now, needs = needsUpdates) { CheckRow(it) },
        pageRow(SettingsDestination.AgentUpdates, R.string.plan_updates_new, R.string.plan_updates_new_about, needs = needsUpdates) {
            updateText()?.available?.let { stringResource(R.string.plan_build, it) }
        },
    )) { updateText()?.headline ?: stringResource(R.string.plan_needs_unlock) },
    PlanGroup("backup", R.string.plan_backup, R.drawable.block_ic_floppy, listOf(
        PlanRow(SettingsWithoutKey.BACKUP_RESTORE, R.string.plan_backup_save, R.string.plan_backup_save_about, extra = { listOf(it.getString(R.string.plan_backup_load)) },
            old = listOf(R.string.agent_system_backup)) { BackupRows(it) },
        pageRow(SettingsDestination.AgentProfiles, R.string.plan_profiles, R.string.plan_profiles_about),
        pageRow(SettingsDestination.AgentProfiles, R.string.plan_profile_file, R.string.plan_profile_file_about, seldom = true, id = "profile_file", old = listOf(R.string.agent_system_export)),
    )) { stringResource(R.string.plan_backup_sum) },
    PlanGroup("private", R.string.plan_private, R.drawable.block_ic_detective, listOf(
        settingRow(Settings.PREF_ALWAYS_INCOGNITO_MODE, R.string.plan_incognito, R.string.plan_incognito_about, default = Defaults.PREF_ALWAYS_INCOGNITO_MODE),
    )) { stringResource(if (on(Settings.PREF_ALWAYS_INCOGNITO_MODE, Defaults.PREF_ALWAYS_INCOGNITO_MODE)) R.string.plan_incognito_on else R.string.plan_incognito_off) },
    PlanGroup("diagnose", R.string.agent_diagnose_title, R.drawable.block_ic_pulse, listOf(
        pageRow(SettingsDestination.AgentDiagnose, R.string.agent_diagnose_title, R.string.plan_diagnose_about),
        settingRow(SettingsWithoutKey.SAVE_LOG, R.string.plan_log, R.string.plan_log_about),
    )) { stringResource(R.string.plan_diagnose_sum) },
    PlanGroup("tinker", R.string.plan_tinker, R.drawable.block_ic_wrench, listOf(
        settingRow(SettingsWithoutKey.LOAD_GESTURE_LIB, R.string.plan_gesture_lib, R.string.plan_gesture_lib_about, shown = { BuildConfig.BUILD_TYPE != "nouserlib" }),
        settingRow(Settings.PREF_SHOW_SETUP_WIZARD_ICON, R.string.plan_app_icon, default = Defaults.PREF_SHOW_SETUP_WIZARD_ICON, shown = { Build.VERSION.SDK_INT < Build.VERSION_CODES.Q }),
        pageRow(SettingsDestination.Debug, R.string.plan_debug, id = SettingsWithoutKey.DEBUG_SETTINGS, shown = {
            BuildConfig.DEBUG || it.prefs().getBoolean(DebugSettings.PREF_SHOW_DEBUG_SETTINGS, Defaults.PREF_SHOW_DEBUG_SETTINGS)
        }),
        // goes away two weeks after the phase, as on HeliBoard's start page
        pageRow(SettingsDestination.DataGathering, R.string.plan_gesture_data, R.string.plan_gesture_data_about, shown = {
            JniUtils.sHaveGestureLib && System.currentTimeMillis() < END_DATE_EPOCH_MILLIS + TWO_WEEKS_IN_MILLIS
        }),
    )) { stringResource(R.string.plan_tinker_sum) },
    PlanGroup("about", R.string.plan_about, R.drawable.block_ic_info, listOf(
        PlanRow(SettingsWithoutKey.VERSION, R.string.english_ime_name, covers = listOf(SettingsWithoutKey.APP)) { VersionRow(it) },
        settingRow(SettingsWithoutKey.HIDDEN_FEATURES, R.string.plan_hidden, R.string.plan_hidden_about),
        settingRow(SettingsWithoutKey.FORK_REPO, R.string.about_fork_link, R.string.about_fork_link_description),
        settingRow(SettingsWithoutKey.GITHUB, R.string.about_based_on, R.string.about_based_on_description),
        settingRow(SettingsWithoutKey.LICENSE, R.string.license, R.string.gnu_gpl),
    )) { stringResource(R.string.plan_about_sum) },
)) }

// ---- Updates ----

/** Asks the network, only on a tap; what the last check found stands below its name. */
@Composable
private fun PlanScope.CheckRow(row: PlanRow) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    BlockLinkRow(look, null, stringResource(if (busy) R.string.agent_updates_checking else row.title), updateText()?.detail, null, !busy, caret = R.drawable.block_ic_redo) {
        busy = true
        scope.launch {
            try { withContext(Dispatchers.IO) { Updates.check(context, { updateClient(context) }, installed()) } }
            finally { busy = false; changed() }
        }
    }
}

/** What the rows of the updates say, from the stored result of the last check and the installed build. */
class UpdateCardText(val headline: String, val detail: String, val available: Long?)

/**
 * Headline: "Build N verfügbar" only for a build newer than the installed one, "Build N ist aktuell"
 * only when the last check ran on this build; a result from before an update says "Build N installiert".
 * [known]: the build an earlier check found; it stays installable after a failed check, as on the Updates page (stage 121).
 */
fun updateCardText(context: Context, status: UpdateStatus, installed: Long, checkedAt: Long, daily: Boolean, now: Long,
                   known: Long? = null): UpdateCardText {
    val res = context.resources
    val available = (status as? UpdateStatus.Available)?.build?.takeIf { it > installed }
    val headline = when {
        available != null -> res.getString(R.string.agent_system_updates_available, available)
        status is UpdateStatus.Current && status.installed == installed -> res.getString(R.string.agent_system_updates_current, installed)
        status is UpdateStatus.Failed && status.error in installErrors -> res.getString(R.string.agent_system_updates_install_failed)
        status is UpdateStatus.Failed -> res.getString(R.string.agent_system_updates_failed)
        status is UpdateStatus.Unknown -> res.getString(R.string.agent_system_updates_never)
        else -> res.getString(R.string.agent_system_updates_installed, installed)
    }
    val parts = mutableListOf<String>()
    if (status is UpdateStatus.Failed) parts += res.getString(updateErrorText(status.error)).removeSuffix(".")
    parts += if (checkedAt > 0) res.getString(R.string.agent_system_updates_checked, checkedWhen(context, checkedAt, now))
    else res.getString(R.string.agent_updates_installed, installed)
    parts += res.getString(if (daily) R.string.agent_system_updates_daily_on else R.string.agent_system_updates_daily_off)
    return UpdateCardText(headline, parts.joinToString(" · "), available ?: known?.takeIf { it > installed && status is UpdateStatus.Failed })
}

/** Errors of download and install (AgentUpdatesScreen stores them too), not of the check. */
private val installErrors = setOf(UpdateError.STORAGE, UpdateError.CHECKSUM, UpdateError.WRONG_PACKAGE,
    UpdateError.WRONG_SIGNATURE, UpdateError.NOT_NEWER, UpdateError.INSTALL)

/**
 * "gerade eben" under a minute, "vor 2 Stunden" up to a week (DateUtils capitalises it in German,
 * mid-sentence it is lowercased, P137), after that DateUtils gives a date: "am 3. Nov.".
 */
private fun checkedWhen(context: Context, checkedAt: Long, now: Long): String {
    val res = context.resources
    val age = now - checkedAt
    if (age < DateUtils.MINUTE_IN_MILLIS) return res.getString(R.string.agent_system_updates_just_now)
    val span = DateUtils.getRelativeTimeSpanString(checkedAt, now, DateUtils.MINUTE_IN_MILLIS).toString()
    return if (age < DateUtils.WEEK_IN_MILLIS) span.replaceFirstChar { it.lowercase(Locale.getDefault()) }
        else res.getString(R.string.agent_system_updates_on_date, span)
}


// ---- Backup ----

/** Saving asks where to; restoring overwrites what is there and asks before. */
@Composable
private fun PlanScope.BackupRows(row: PlanRow) {
    val place = LocalRowPlace.current
    val setting = remember { Setting(context, SettingsWithoutKey.BACKUP_RESTORE, R.string.backup_restore_title) { } }
    BackupRestorePreference(setting, actions = { save, restore ->
        Column(verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
            BlockLinkRow(look, null, stringResource(row.title), null, null, true, onClick = save)
            CompositionLocalProvider(LocalRowPlace provides place?.part(PLAN_ROW_TAG + "restore")) {
                BlockLinkRow(look, null, stringResource(R.string.plan_backup_load), stringResource(R.string.plan_backup_load_about), null, true, onClick = restore)
            }
        }
    })
}

// ---- About ----

/** Version and build; five taps show the debug settings, as on HeliBoard's page. */
@Composable
private fun PlanScope.VersionRow(row: PlanRow) {
    var taps by rememberSaveable { mutableIntStateOf(0) }
    BlockRow(look, stringResource(row.title), stringResource(R.string.agent_system_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
        action = { source, usable -> Modifier.clickable(source, null, usable) {
            if (BuildConfig.DEBUG || on(DebugSettings.PREF_SHOW_DEBUG_SETTINGS, Defaults.PREF_SHOW_DEBUG_SETTINGS)) return@clickable
            taps++
            if (taps < 5) return@clickable
            put(DebugSettings.PREF_SHOW_DEBUG_SETTINGS, true)
            Toast.makeText(context, R.string.prefs_debug_settings_enabled, Toast.LENGTH_LONG).show()
        } })
}
