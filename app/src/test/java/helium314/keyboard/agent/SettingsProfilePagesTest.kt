// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.agentkeyboard.core.ProfileGroup
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardActionListener
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AgentCommandsScreen
import helium314.keyboard.settings.screens.AgentProfilesScreen
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Pages of tools that took over work of the area pages in stage 134: the saved profiles, and the switch of each command. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h3000dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsProfilePagesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = RuntimeEnvironment.getApplication()

    @Before fun startClean() = clean()

    @After fun leaveClean() = clean()

    private fun clean() {
        app.prefs().edit().clear().commit()
        app.getSharedPreferences(KeyboardProfileStore.STORAGE_NAME, 0).edit().clear().commit()
        app.getSharedPreferences(FlatPreset.BACKUP_NAME, 0).edit().clear().commit()
        Settings.getInstance().loadSettings(app)
    }

    private fun show(page: @Composable () -> Unit) {
        initPreview(app)
        compose.setContent { Theme(dark = true) { page() } }
        compose.waitForIdle()
    }

    private fun button(id: Int, n: Int = 0) = compose.onAllNodes(hasText(app.getString(id)) and hasClickAction())[n]
    private fun press(id: Int, n: Int = 0) { button(id, n).performScrollTo().performClick(); compose.waitForIdle() }
    private fun shows(id: Int) = compose.onAllNodesWithText(app.getString(id)).fetchSemanticsNodes().isNotEmpty()
    /** How many cards say that the settings are theirs. */
    private fun active() = compose.onAllNodesWithText(app.getString(R.string.agent_system_profile_active)).fetchSemanticsNodes().size
    private fun answer(id: Int) {
        compose.onNode(hasText(app.getString(id)) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        compose.waitForIdle()
    }

    @Test fun theBlockTemplateIsAppliedAndTakenBack() {
        BlockLooks.select(app, BlockStyle.Look.TANNE)
        app.prefs().edit().putFloat(Settings.PREF_FONT_SCALE, 1.2f).putBoolean(Settings.PREF_SHOW_NUMBER_ROW, false).commit()
        show { AgentProfilesScreen(onClickBack = {}) }
        button(R.string.agent_block_preset_restore).assertIsNotEnabled()
        assertEquals(0, active())
        press(R.string.agent_block_preset_apply)
        assertTrue(shows(R.string.agent_profile_apply_block_confirm))
        answer(android.R.string.cancel)
        assertEquals(1.2f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f), "nothing before the answer")
        press(R.string.agent_block_preset_apply)
        answer(android.R.string.ok)
        // the values of the template; the chosen colour stays
        assertTrue(FlatPreset(app, BlockStyle.Look.TANNE.theme).isApplied())
        assertEquals(1f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f))
        assertEquals(BlockStyle.Look.TANNE, BlockLooks.current(app.prefs()))
        assertEquals(1, active(), "the card says that the template is what is set")
        button(R.string.agent_block_preset_restore).assertIsEnabled()
        press(R.string.agent_block_preset_restore)
        assertEquals(0, active())
        assertEquals(1.2f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f))
        assertFalse(app.prefs().getBoolean(Settings.PREF_SHOW_NUMBER_ROW, true))
    }

    @Test fun aGroupIsSavedAppliedAndResetAfterAQuestion() {
        val store = KeyboardProfileStore(app)
        val n = store.availableGroups.indexOf(ProfileGroup.DESIGN)
        app.prefs().edit().putFloat(Settings.PREF_FONT_SCALE, 1.2f).commit()
        show { AgentProfilesScreen(onClickBack = {}) }
        button(R.string.agent_profile_apply, n).assertIsNotEnabled()
        press(R.string.agent_profile_save, n)
        assertTrue(store.hasSaved(ProfileGroup.DESIGN))
        assertEquals(1, store.availableGroups.count { store.hasSaved(it) }, "only this group")
        assertEquals(1, active())

        app.prefs().edit().putFloat(Settings.PREF_FONT_SCALE, 0.8f).commit()
        press(R.string.agent_profile_apply, n)
        assertTrue(shows(R.string.agent_profile_apply_confirm))
        assertEquals(0.8f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f), "nothing before the answer")
        answer(android.R.string.ok)
        assertEquals(1.2f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f))
        // saving again would replace what is saved, resetting changes the settings: both ask first
        app.prefs().edit().putFloat(Settings.PREF_FONT_SCALE, 0.9f).commit()
        press(R.string.agent_profile_save, n)
        assertTrue(shows(R.string.agent_profile_overwrite_confirm))
        answer(android.R.string.cancel)
        press(R.string.agent_profile_apply, n)
        answer(android.R.string.ok)
        assertEquals(1.2f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f), "the first profile is still there")
        press(R.string.agent_profile_reset, n)
        assertTrue(shows(R.string.agent_profile_reset_confirm))
        assertEquals(1.2f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 0f))
        answer(android.R.string.ok)
        assertEquals(1f, app.prefs().getFloat(Settings.PREF_FONT_SCALE, 1f))
        assertEquals(0, active(), "after the reset the saved profile is no longer what is set")
        assertTrue(store.hasSaved(ProfileGroup.DESIGN))
    }

    /** E.g. from a restored backup: [KeyboardProfileStore.capture] throws for it, the page stays and applying repairs it. */
    @Test fun aCurrentValueOutsideTheProfileBindingsDoesNotBreakThePage() {
        val store = KeyboardProfileStore(app)
        store.saveCurrent(ProfileGroup.GESTURES)
        app.prefs().edit().putString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, KeyboardActionListener.SwipeAction.HIDE_KEYBOARD.name).commit()
        show { AgentProfilesScreen(onClickBack = {}) }
        press(R.string.agent_profile_apply, store.availableGroups.indexOf(ProfileGroup.GESTURES))
        answer(android.R.string.ok)
        assertEquals(store.read(ProfileGroup.GESTURES)!!.values[Settings.PREF_SPACE_HORIZONTAL_SWIPE],
            dev.agentkeyboard.core.PreferenceValue.Choice(app.prefs().getString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, null)!!))
    }

    @Test fun everyCommandHasItsSwitch() {
        val commands = KeyboardCommands.BUILT_IN
        assertTrue(commands.size > 5, "commands: ${commands.size}")
        show { AgentCommandsScreen(onClickBack = {}) }
        // the switches stand in the order of the commands; those of the sections below follow
        val switches = compose.onAllNodes(isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        assertTrue(switches.fetchSemanticsNodes().size >= commands.size)
        for ((n, command) in commands.withIndex().filter { it.value.permission == null }) {
            val before = KeyboardCommands.isCommandEnabled(app, command.name)
            assertTrue(compose.onAllNodesWithText("${KeyboardCommands.prefix(app)}${command.name}").fetchSemanticsNodes().isNotEmpty(), command.name)
            switches[n].performScrollTo().performClick()
            compose.waitForIdle()
            assertEquals(!before, KeyboardCommands.isCommandEnabled(app, command.name), command.name)
            switches[n].performClick()
            compose.waitForIdle()
            assertEquals(before, KeyboardCommands.isCommandEnabled(app, command.name), command.name)
        }
    }
}
