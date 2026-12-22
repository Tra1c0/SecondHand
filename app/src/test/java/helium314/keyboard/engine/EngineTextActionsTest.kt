// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import dev.agentkeyboard.core.AiTextAction
import dev.agentkeyboard.core.AnchorResult
import dev.agentkeyboard.core.ApplyOutcome
import dev.agentkeyboard.core.CaptureResult
import dev.agentkeyboard.core.DenialReason
import dev.agentkeyboard.core.ModelProvider
import dev.agentkeyboard.core.ModelRequest
import dev.agentkeyboard.core.ModelResponse
import dev.agentkeyboard.core.ProviderCapabilities
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.agent.AgentEditorController
import helium314.keyboard.agent.AgentPanelView
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.KeyboardCommands
import helium314.keyboard.agent.TestRunJournal
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.inputlogic.InputLogic
import kotlinx.coroutines.awaitCancellation
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Stage 120: the text actions in the real service, with the field states Android really reports. */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineTextActionsTest {
    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val engine = EngineRig(latinIME)
    @Before fun setUp() = engine.setUp("de")
    @After fun tearDown() = ShadowInputMethodService.reset()

    private fun type(text: String) = text.forEach { engine.tap(it) }
    private val text get() = ShadowInputMethodService.text
    private val editor get() = latinIME.agentEditorController.editor

    private fun start(info: EditorInfo) {
        latinIME.onStartInput(info, false)
        latinIME.onStartInputView(info, false)
        engine.rig.settle()
    }
    private fun chatField() = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        initialSelStart = 0; initialSelEnd = 0
    }

    /** Android shows the keyboard again with the cursor of the first focus; the app reports nothing, the cursor did not move. */
    @Test fun `text is inserted after the keyboard was closed with back and opened again`() {
        engine.field("")
        val info = chatField()
        start(info)
        type("Hallo ")
        latinIME.onFinishInputView(false)
        latinIME.onWindowHidden()
        engine.rig.settle()
        latinIME.onStartInputView(info, false)
        engine.rig.settle()
        val anchor = assertIs<AnchorResult.Captured>(editor.captureAnchor()).anchor
        assertEquals(6, anchor.position)
        assertEquals(ApplyOutcome.SUBMITTED, editor.insert(anchor, "Welt"))
        assertEquals("Hallo Welt", text)
    }

    @Test fun `a field the keyboard takes for a password is closed for every text action`() {
        engine.field("geheim")
        fun denial(change: EditorInfo.() -> Unit): Pair<DenialReason?, DenialReason?> {
            start(chatField().apply { initialSelStart = 0; initialSelEnd = 6 }.apply(change))
            ShadowInputMethodService.selectionStart = 0
            ShadowInputMethodService.selectionEnd = 6
            latinIME.onUpdateSelection(6, 6, 0, 6, -1, -1)
            return (editor.capture() as? CaptureResult.Denied)?.reason to editor.protection()
        }
        assertEquals(null to null, denial { hintText = "Nachricht" })
        assertEquals(DenialReason.PASSWORD to DenialReason.PASSWORD, denial { hintText = "Passwort" })
        assertEquals(DenialReason.PASSWORD to DenialReason.PASSWORD, denial { label = "PIN eingeben" })
        assertEquals(DenialReason.NO_LEARNING to DenialReason.NO_LEARNING, denial { privateImeOptions = AgentPreferences.NO_LEARNING_FIELD })
        assertEquals(null to null, denial { hintText = "Nachricht" }) // and it opens again with the next field
    }

    private class SilentProvider : ModelProvider {
        val requests = mutableListOf<ModelRequest>()
        override val id = "offline-test"
        override val capabilities = ProviderCapabilities()
        override suspend fun generate(request: ModelRequest, onTextDelta: (String) -> Unit): ModelResponse { requests += request; awaitCancellation() }
    }

    @Test fun `no chip of a cancelled question stays after the cursor moved inside the word`() {
        val logic = LatinIME::class.java.getDeclaredField("mInputLogic").apply { isAccessible = true }.get(latinIME) as InputLogic
        latinIME.agentEditorController.destroy()
        val provider = SilentProvider()
        val controller = AgentEditorController(latinIME, logic, { TestRunJournal() }) { provider }
        ReflectionHelpers.setField(latinIME, "mAgentEditorController", controller)
        controller.attach(FrameLayout(latinIME).apply { addView(AgentPanelView(latinIME).apply { id = R.id.agent_panel }) })
        KeyboardCommands.load(latinIME)
        val asking = latinIME.getString(R.string.agent_command_ai_asking)
        val cancel = latinIME.getString(R.string.agent_command_ai_cancel)

        engine.field("")
        type("@ki wie geht")
        val send = latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "wie geht")
        tapChip(send)
        assertEquals("wie geht", provider.requests.single().input)
        assertNotNull(findChip(engine.bar.strip, asking), engine.state())
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_LEFT, -1)
        reportCursor(12)
        assertEquals(null, findChip(engine.bar.strip, asking), "the request ended with the move")
        assertEquals(null, findChip(engine.bar.strip, cancel))

        // the send chip names the question before the cursor, also after a move inside the word: one tap sends it
        engine.field("")
        type("@ki was ist")
        latinIME.mKeyboardActionListener.onSpaceSwipe(helium314.keyboard.agent.SpaceGesture.SWIPE_LEFT, -1)
        reportCursor(11)
        tapChip(latinIME.getString(R.string.agent_command_ki_chip, "OpenAI", "was is"))
        assertEquals("was is", provider.requests.last().input)
        assertNotNull(findChip(engine.bar.strip, asking), "one tap is enough: " + engine.state())
    }

    /** The app answers a cursor move of the keyboard. */
    private fun reportCursor(old: Int) {
        engine.rig.idle(20)
        val now = ShadowInputMethodService.selectionStart
        assertEquals(old - 1, now)
        latinIME.onUpdateSelection(old, old, now, now, ShadowInputMethodService.composingStart, ShadowInputMethodService.composingEnd)
        engine.rig.settle()
    }
    private fun findChip(view: android.view.View, label: String): android.view.View? = when {
        view.visibility != android.view.View.VISIBLE -> null
        view is android.widget.TextView && view.text.toString() == label -> view
        view is android.view.ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findChip(view.getChildAt(it), label) }
        else -> null
    }
    private fun tapChip(label: String) {
        var view: android.view.View? = assertNotNull(findChip(engine.bar.strip, label), "$label is missing: ${engine.state()}")
        while (view != null && !view.hasOnClickListeners()) view = view.parent as? android.view.View
        assertNotNull(view).performClick()
        engine.rig.settle()
    }

    /** A field with a limit cuts the result: the panel says so and keeps the whole result for copying. */
    @Test fun `a result the field cut stays in the panel`() {
        val controller = latinIME.agentEditorController
        val panel = AgentPanelView(latinIME).apply { id = R.id.agent_panel }
        controller.attach(FrameLayout(latinIME).apply { addView(panel) })
        engine.field("strasse")
        ShadowInputMethodService.selectionStart = 0
        ShadowInputMethodService.selectionEnd = 7
        latinIME.onUpdateSelection(7, 7, 0, 7, -1, -1)
        controller.open()
        panel.findViewById<android.widget.Button>(R.id.agent_uppercase).performClick()
        assertEquals("STRASSE", panel.findViewById<android.widget.TextView>(R.id.agent_result).text.toString())
        ShadowInputMethodService.inputFilter = { it.take(3) }
        panel.findViewById<android.widget.Button>(R.id.agent_apply).performClick()
        assertEquals("STR", text)
        assertEquals(android.view.View.VISIBLE, panel.visibility)
        assertEquals(latinIME.getString(R.string.agent_insert_cut), panel.findViewById<android.widget.TextView>(R.id.agent_status).text.toString())
        assertFalse(panel.findViewById<android.widget.Button>(R.id.agent_apply).isEnabled)
        val copy = panel.findViewById<android.widget.Button>(R.id.agent_copy)
        assertTrue(copy.isEnabled)
        copy.performClick()
        val clipboard = latinIME.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        assertEquals("STRASSE", clipboard.primaryClip!!.getItemAt(0).text.toString())
    }
}
