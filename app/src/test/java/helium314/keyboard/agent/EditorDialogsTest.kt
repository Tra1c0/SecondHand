// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.os.UserManager
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import helium314.keyboard.agent.commands.SnippetStore
import helium314.keyboard.agent.security.credentialContext
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsActivity2
import helium314.keyboard.settings.screens.AgentSnippetsSection
import helium314.keyboard.settings.screens.AgentWorkflowsScreen
import helium314.keyboard.settings.screens.WorkflowBuilderDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Stage 125: what is being written in the settings is not lost by a turn of the phone, a touch beside the window or the back key. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en")
@LooperMode(LooperMode.Mode.PAUSED)
class EditorDialogsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app: Application get() = RuntimeEnvironment.getApplication()

    private fun unlocked() {
        shadowOf(app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).setKeyguardLocked(false)
        shadowOf(app.getSystemService(Context.USER_SERVICE) as UserManager).setUserUnlocked(true)
    }

    /** A touch beside the open window, and the back key. */
    private fun leaveByAccident() {
        val dialog = ShadowDialog.getLatestDialog() as ComponentDialog
        compose.runOnUiThread {
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val touch = MotionEvent.obtain(now, now, action, -200f, -200f, 0)
                dialog.onTouchEvent(touch)
                touch.recycle()
            }
            dialog.onBackPressedDispatcher.onBackPressed()
        }
        compose.waitForIdle()
    }

    @Test fun aSnippetBeingWrittenStaysOpen() {
        unlocked()
        for (snippet in SnippetStore(app).read()) SnippetStore(app).delete(snippet.name)
        compose.setContent { MaterialTheme { AgentSnippetsSection('@') } }
        compose.onNodeWithText("Add snippet").performClick()
        compose.onNode(hasSetTextAction() and hasText("Name", substring = true)).performTextInput("gruss")
        leaveByAccident()
        compose.onNodeWithText("gruss").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("gruss").fetchSemanticsNodes().size)
    }

    @Test fun aWorkflowBeingWrittenStaysOpen() {
        unlocked()
        val file = File(credentialContext(app).noBackupFilesDir, "agent_workflows.json")
        file.delete(); File(file.path + ".bak").delete()
        compose.setContent { MaterialTheme { AgentWorkflowsScreen {} } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("No saved workflows.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Create workflow").performClick()
        compose.onNodeWithText("Workflow name").performTextInput("Half written")
        leaveByAccident()
        compose.onNodeWithText("Half written").assertExists()
    }

    @Test fun thePromptForAWorkflowStaysOpen() {
        unlocked()
        var closed = false
        compose.setContent { MaterialTheme { WorkflowBuilderDialog("gpt-test", onDismiss = { closed = true }, onPrepared = {}) } }
        compose.onNodeWithTag("agent_builder_prompt").performTextInput("Translate, then shorten")
        leaveByAccident()
        assertFalse(closed)
        compose.onNodeWithText("Translate, then shorten").assertExists()
    }

    /** The settings are not built anew when the phone is turned: every page keeps what is typed, also private text that is never saved. */
    @Test fun turningThePhoneKeepsTheSettingsActivity() {
        val needed = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or ActivityInfo.CONFIG_SMALLEST_SCREEN_SIZE or
            ActivityInfo.CONFIG_SCREEN_LAYOUT or ActivityInfo.CONFIG_KEYBOARD or ActivityInfo.CONFIG_KEYBOARD_HIDDEN or ActivityInfo.CONFIG_NAVIGATION
        for (activity in listOf(SettingsActivity::class.java, SettingsActivity2::class.java))
            assertEquals(needed, app.packageManager.getActivityInfo(ComponentName(app, activity), 0).configChanges and needed, activity.simpleName)
    }
}
