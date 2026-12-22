// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.KeyguardManager
import android.content.Intent
import android.os.UserManager
import android.text.format.DateUtils
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import dev.agentkeyboard.core.AvailableBuild
import dev.agentkeyboard.core.ReleaseAsset
import dev.agentkeyboard.core.UpdateReleases
import helium314.keyboard.agent.updates.GitHubUpdateClient
import helium314.keyboard.agent.updates.UpdateError
import helium314.keyboard.agent.updates.UpdateSettings
import helium314.keyboard.agent.updates.UpdateStatus
import helium314.keyboard.agent.updates.Updates
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.screens.PLAN_GROUP_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.updateCardText
import helium314.keyboard.settings.screens.updateClient
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowAlertDialog
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The area page "System & Daten" (stage 38h, in groups since stage 134) on the real settings, offline. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsSystemAreaTest : SettingsPageTest(SettingsArea.SYSTEM) {
    private val requests = CopyOnWriteArrayList<Request>()
    private val installed by lazy { Updates.installedVersion(app) }
    private val realClient = updateClient
    private var clientsMade = 0

    @Before fun offline() {
        UpdateSettings(app).apply { daily = false; status = UpdateStatus.Unknown; checkedAt = 0 }
        updateClient = { clientsMade++; fakeClient(releasesJson(installed + 1)) }
    }

    @After fun reset() {
        updateClient = realClient
        UpdateSettings(app).apply { daily = false; status = UpdateStatus.Unknown; checkedAt = 0 }
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(true)
    }

    private fun releasesJson(vararg numbers: Long) = buildJsonArray {
        for (n in numbers) add(buildJsonObject {
            put("tag_name", "build-$n"); put("draft", false); put("prerelease", false)
            put("assets", buildJsonArray {
                for ((name, size) in listOf(UpdateReleases.apkName(n) to 1000L, UpdateReleases.checksumName(n) to 100L))
                    add(buildJsonObject {
                        put("id", n * 10); put("name", name); put("size", size)
                        put("browser_download_url", UpdateReleases.downloadUrl("build-$n", name))
                    })
            })
        })
    }.toString()

    /** Offline fake of the releases API; every request is recorded. */
    private fun fakeClient(releases: String): GitHubUpdateClient = GitHubUpdateClient(OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        requests += request
        val ok = request.url.toString() == GitHubUpdateClient.RELEASES_URL
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(if (ok) 200 else 404).message("x")
            .body((if (ok) releases else "").toByteArray().toResponseBody()).build()
    }.build())

    private val check = "updates_check"
    private fun waitForSummary(group: String, text: String) = compose.waitUntil(5_000) {
        compose.waitForIdle()
        compose.onAllNodes(androidx.compose.ui.test.hasTestTag(PLAN_GROUP_TAG + group) and hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun showsTheTextsOfTheConcept() {
        page()
        assertShows("System & Daten", "Sichern, wiederherstellen, aktuell halten, nachsehen.", "Updates", "Noch nicht geprüft", "Sicherung und Profile", "Alles oder einzeln",
            "Privat", "Inkognito aus", "Diagnose", "Wenn etwas hakt", "Für Bastler", "Bibliothek, Debug", "Über", "Version, Lizenz, Dank")
        open("updates")
        assertShows("Jetzt prüfen", "Installiert: Build $installed · automatische Prüfung aus", "Was ist neu", "Neuerungen, installieren, automatisch prüfen")
        open("backup", seldom = true)
        assertShows("Sichern", "Einstellungen, gelernte Wörter und Layouts als Datei", "Wiederherstellen", "Ersetzt, was jetzt eingestellt ist", "Profile",
            "Tasten, Aussehen, Gesten einzeln", "Profil als Datei", "Zum Weitergeben")
        open("private")
        assertShows("Inkognito", "Lernt nichts und merkt sich nichts")
        open("diagnose")
        assertShows("Zeigt, was eingestellt ist und was hakt", "Protokoll speichern", "Für Fehlermeldungen")
        open("tinker")
        assertShows("Gesten-Bibliothek laden", "Damit Wischen Wörter schreibt", "App-Symbol anzeigen", "Debug")
        open("about")
        assertShows(app.getString(R.string.english_ime_name) /* "SecondHand" */, "Version ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE}",
            "Versteckte Funktionen", "Was man sonst leicht übersieht", "Open-Source-Lizenz", app.getString(R.string.gnu_gpl), "Basiert auf HeliBoard")
    }

    @Test fun updateCardTextFollowsTheStoredResult() {
        val now = 10_000_000_000L
        val twoHours = now - 2 * DateUtils.HOUR_IN_MILLIS
        val relative = DateUtils.getRelativeTimeSpanString(twoHours, now, DateUtils.MINUTE_IN_MILLIS).toString()
            .replaceFirstChar { it.lowercase() }
        updateCardText(app, UpdateStatus.Unknown, 16, 0, false, now).let {
            assertEquals("Noch nicht geprüft", it.headline)
            assertEquals("Installiert: Build 16 · automatische Prüfung aus", it.detail)
            assertEquals(null, it.available)
        }
        updateCardText(app, UpdateStatus.Current(16), 16, twoHours, true, now).let {
            assertEquals("Build 16 ist aktuell", it.headline)
            assertEquals("Zuletzt geprüft $relative · täglich automatisch", it.detail)
        }
        updateCardText(app, UpdateStatus.Available(17), 16, twoHours, false, now).let {
            assertEquals("Build 17 verfügbar", it.headline)
            assertEquals(17L, it.available)
        }
        // a result from before an update of this app claims nothing about the new build
        assertEquals("Build 17 installiert", updateCardText(app, UpdateStatus.Current(16), 17, twoHours, true, now).headline)
        assertEquals(null, updateCardText(app, UpdateStatus.Available(17), 17, twoHours, true, now).available)
        updateCardText(app, UpdateStatus.Failed(UpdateError.NETWORK), 16, twoHours, true, now).let {
            assertEquals("Prüfung fehlgeschlagen", it.headline)
            assertEquals("Keine Verbindung zu GitHub · Zuletzt geprüft $relative · täglich automatisch", it.detail)
        }
        // download and install failures (stored by the Updates page) are not failed checks
        for (error in listOf(UpdateError.CHECKSUM, UpdateError.WRONG_SIGNATURE, UpdateError.WRONG_PACKAGE, UpdateError.INSTALL))
            assertEquals("Installation fehlgeschlagen", updateCardText(app, UpdateStatus.Failed(error), 16, twoHours, true, now).headline, error.name)
        assertEquals("Prüfung fehlgeschlagen", updateCardText(app, UpdateStatus.Failed(UpdateError.RATE_LIMIT), 16, twoHours, true, now).headline)
        // under a minute "gerade eben", not "vor 0 Minuten"
        assertEquals("Zuletzt geprüft gerade eben · täglich automatisch",
            updateCardText(app, UpdateStatus.Current(16), 16, now - 30_000, true, now).detail)
        assertEquals("Zuletzt geprüft vor 1 Minute · täglich automatisch",
            updateCardText(app, UpdateStatus.Current(16), 16, now - DateUtils.MINUTE_IN_MILLIS, true, now).detail)
        // from a week on DateUtils gives a date: "am <Datum>", not lowercased
        val old = now - 10 * DateUtils.DAY_IN_MILLIS
        val date = DateUtils.getRelativeTimeSpanString(old, now, DateUtils.MINUTE_IN_MILLIS).toString()
        assertFalse(date.startsWith("vor", ignoreCase = true), date)
        assertEquals("Zuletzt geprüft am $date · täglich automatisch", updateCardText(app, UpdateStatus.Current(16), 16, old, true, now).detail)
    }

    @Test fun theUpdatesShowTheStoredStateAndUseTheNetworkOnlyOnTap() {
        UpdateSettings(app).apply { status = UpdateStatus.Current(installed); checkedAt = System.currentTimeMillis() - 2 * DateUtils.HOUR_IN_MILLIS; daily = true }
        page()
        assertSummary("updates", "Build $installed ist aktuell")
        open("updates")
        row(check).assert(says("Zuletzt geprüft vor 2 Stunden", substring = true)).assert(says(" · täglich automatisch", substring = true))
        assertFalse(shows("Build ${installed + 1}"))
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        // opening the page and the group made no client and sent nothing
        assertEquals(0, clientsMade)
        assertTrue(requests.isEmpty())

        val before = UpdateSettings(app).checkedAt
        click(check)
        waitForSummary("updates", "Build ${installed + 1} verfügbar")
        assertEquals(1, clientsMade)
        assertEquals(GitHubUpdateClient.RELEASES_URL, requests.single().url.toString())
        assertEquals(null, requests.single().header("Authorization"))
        assertEquals(UpdateStatus.Available(installed + 1), UpdateSettings(app).status)
        assertTrue(UpdateSettings(app).checkedAt > before)
        // download and install stay on the Updates page
        row(SettingsDestination.AgentUpdates).assert(says("Build ${installed + 1}"))
        click(SettingsDestination.AgentUpdates)
        assertEquals(listOf(SettingsDestination.AgentUpdates), routes)
    }

    // stage 121 (h F7): the known build stays installable after a failed check, as on the Updates page
    @Test fun aFailedCheckKeepsTheKnownBuild() {
        val asset = ReleaseAsset("x.apk", 1, "https://example.com/x.apk")
        UpdateSettings(app).remember(AvailableBuild(installed + 1, asset, asset), installed)
        UpdateSettings(app).status = UpdateStatus.Failed(UpdateError.NETWORK)
        assertEquals(installed + 1, UpdateSettings(app).newerBuild(installed))
        page()
        assertSummary("updates", "Prüfung fehlgeschlagen")
        open("updates")
        row(SettingsDestination.AgentUpdates).assert(says("Build ${installed + 1}"))
    }

    @Test fun whileLockedOnlyTheUpdatesWait() {
        UpdateSettings(app).status = UpdateStatus.Current(installed)
        shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        page()
        assertOnlyTheUpdatesWait()
        open("diagnose")
        click(SettingsDestination.AgentDiagnose)
        assertEquals(listOf(SettingsDestination.AgentDiagnose), routes)
        assertEquals(0, clientsMade)
    }

    /**
     * Before the first unlock (Direct Boot) the keyguard may already be gone; the user is still locked (P145).
     * Only the updates (credential-protected) wait; profiles and the gesture library are device-protected.
     */
    @Test fun beforeTheFirstUnlockOnlyTheUpdatesWait() {
        UpdateSettings(app).status = UpdateStatus.Current(installed)
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        assertFalse(app.getSystemService(KeyguardManager::class.java).isKeyguardLocked)
        page()
        assertOnlyTheUpdatesWait()
        // after unlocking, the next resume shows them
        shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(true)
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertSummary("updates", "Build $installed ist aktuell")
        open("updates")
        assertUsable(check)
    }

    private fun assertOnlyTheUpdatesWait() {
        val needs = "Erst das Gerät entsperren"
        assertSummary("updates", needs)
        open("updates")
        assertNeeds(check, needs); assertNeeds(SettingsDestination.AgentUpdates, needs)
        open("backup", seldom = true)
        listOf(SettingsWithoutKey.BACKUP_RESTORE, "restore", SettingsDestination.AgentProfiles, "profile_file").forEach(::assertUsable)
        open("private")
        assertUsable(Settings.PREF_ALWAYS_INCOGNITO_MODE)
        open("tinker")
        assertUsable(SettingsWithoutKey.LOAD_GESTURE_LIB)
    }

    @Test fun switchesWriteTheirPreferences() {
        page()
        assertSwitches("private", mapOf(Settings.PREF_ALWAYS_INCOGNITO_MODE to Defaults.PREF_ALWAYS_INCOGNITO_MODE))
        click(Settings.PREF_ALWAYS_INCOGNITO_MODE)
        assertSummary("private", "Inkognito an")
        assertSwitches("tinker", mapOf(Settings.PREF_SHOW_SETUP_WIZARD_ICON to Defaults.PREF_SHOW_SETUP_WIZARD_ICON))
    }

    @Test fun savingOpensTheFilePickerAndRestoringAsksFirst() {
        page()
        open("backup")
        click(SettingsWithoutKey.BACKUP_RESTORE)
        val save = assertNotNull(shadowOf(compose.activity).nextStartedActivityForResult)
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, save.intent.action)
        // restoring replaces what is set: a question, and no picker before the answer
        click("restore")
        assertEquals(null, shadowOf(compose.activity).nextStartedActivityForResult)
        assertTrue(shows(R.string.backup_restore_message))
        compose.onNodeWithText(app.getString(android.R.string.cancel)).performClick()
        compose.waitForIdle()
        assertFalse(shows(R.string.backup_restore_message))
        assertEquals(null, shadowOf(compose.activity).nextStartedActivityForResult)
        click("restore")
        compose.onNode(hasText(app.getString(R.string.button_restore)) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
        val load = assertNotNull(shadowOf(compose.activity).nextStartedActivityForResult)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, load.intent.action)
    }

    @Test fun rowsOpenTheExistingDialogs() {
        page()
        // gesture library: the dialog of LoadGestureLibPreference
        open("tinker")
        click(SettingsWithoutKey.LOAD_GESTURE_LIB)
        assertTrue(shows(R.string.load_gesture_library_button_load))
        compose.onNodeWithText(app.getString(android.R.string.cancel)).performClick()
        compose.waitForIdle()
        // hidden features: the AlertDialog of the about page
        open("about")
        click(SettingsWithoutKey.HIDDEN_FEATURES)
        val dialog = assertNotNull(ShadowAlertDialog.getLatestAlertDialog())
        assertTrue(dialog.isShowing)
        assertEquals(app.getString(R.string.hidden_features_title), shadowOf(dialog).title.toString())
        dialog.dismiss()
    }

    @Test fun rowsOpenTheirPages() {
        page()
        open("backup", seldom = true)
        click(SettingsDestination.AgentProfiles); click("profile_file")
        open("tinker")
        click(SettingsWithoutKey.DEBUG_SETTINGS) // visible in debug builds or once unlocked
        assertEquals(listOf(SettingsDestination.AgentProfiles, SettingsDestination.AgentProfiles, SettingsDestination.Debug), routes)
    }
}
