// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import android.content.ClipDescription
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import dev.agentkeyboard.core.ApplyOutcome
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stage 119: a tap on a chip of the bar does what its text says, in the field as it is at that moment. */
@RunWith(RealEngineRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class, ShadowLocaleManagerCompat::class], qualifiers = "w400dp-h890dp-xxhdpi")
class EngineChipsTest {
    init { RealEngine.load() }
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val engine = EngineRig(latinIME)
    @Before fun setUp() = engine.setUp("de")
    @After fun tearDown() = ShadowInputMethodService.reset()

    private fun type(text: String) = text.forEach { engine.tap(it) }
    private val logic get() = LatinIME::class.java.getDeclaredField("mInputLogic").apply { isAccessible = true }.get(latinIME)
        as helium314.keyboard.latin.inputlogic.InputLogic
    private val text get() = ShadowInputMethodService.text

    /** The visible view showing [label] (its text or, for a picture, its description). */
    private fun chip(label: String): View? = find(engine.bar.strip, label)
    private fun find(view: View, label: String): View? = when {
        view.visibility != View.VISIBLE -> null
        view is TextView && view.text.toString() == label -> view
        view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it), label) }
        else -> null
    }
    private fun tapChip(label: String) {
        var view: View? = assertNotNull(chip(label), "$label is missing: ${engine.state()}")
        while (view != null && !view.hasOnClickListeners()) view = view.parent as? View
        assertNotNull(view).performClick()
        engine.rig.settle()
    }

    @Test fun `an email domain completes the address and never replaces its name`() {
        for ((typed, whole) in listOf("max@" to "max@gmail.com", "max.muster@gm" to "max.muster@gmail.com", "Schreib an max@" to "Schreib an max@gmail.com")) {
            engine.field("")
            type(typed)
            val chip = assertNotNull(chip("@gmail.com"), engine.state())
            tapChip("@gmail.com")
            assertEquals(whole, text)
            chip.performClick() // a second, late tap on the same chip
            engine.rig.settle()
            assertEquals(whole, text)
        }
    }

    @Test fun `the undo chip takes the correction back only where backspace would`() {
        fun corrected(typed: String, right: String): View { // another word each time: one taken back is never corrected again
            engine.field("Das ist ")
            type("$typed ")
            assertEquals("Das ist $right ", text)
            return assertNotNull(chip("↩ $typed"), engine.state())
        }
        corrected("dcih", "dich")
        tapChip("↩ dcih")
        assertTrue(text.startsWith("Das ist dcih"), text)

        corrected("nciht", "nicht")
        engine.moveCursor(4) // after "Das "
        assertNull(chip("↩ nciht"), engine.state())
        assertEquals("Das ist nicht ", text)

        val old = corrected("acuh", "auch")
        latinIME.onTextInput("🦊")
        engine.rig.settle()
        assertNull(chip("↩ acuh"), engine.state())
        (old.parent as View).let { if (!old.performClick()) it.performClick() } // a tap that was already on its way
        engine.rig.settle()
        assertEquals("Das ist auch 🦊", text)
    }

    @Test fun `a command works in a field that writes everything in capitals`() {
        engine.field("")
        ShadowInputMethodService.editorMode = ShadowInputMethodService.Companion.EditorMode.UPPERCASE
        type("Preis @mail")
        ShadowInputMethodService.text = ShadowInputMethodService.text.uppercase()
        val at = text.length
        assertEquals("PREIS @MAIL", text)
        assertEquals(ApplyOutcome.SUBMITTED, latinIME.replaceCommandText("@mail", "Hallo Welt", at))
        assertEquals("PREIS HALLO WELT", text)
        type(" gut") // and typing goes on
        assertEquals("PREIS HALLO WELT GUT", text.uppercase())
    }

    @Test fun `a field that drops or cuts an inserted text is no success`() {
        engine.field("Hallo ")
        ShadowInputMethodService.inputFilter = { "" }
        assertEquals(ApplyOutcome.REJECTED, logic.insertGeneratedText("lange Antwort", 6))
        assertEquals("Hallo ", text)
        assertFalse(latinIME.onPrivateTextInput("geheim"))
        ShadowInputMethodService.inputFilter = { it.take(5) }
        engine.field("Hallo ")
        assertEquals(ApplyOutcome.SUBMITTED, logic.insertGeneratedText("lange Antwort", 6))
        assertEquals("Hallo lange", text)
        assertEquals(latinIME.getString(helium314.keyboard.latin.R.string.agent_insert_cut), ShadowToast.getTextOfLatestToast())
        // stage 123 (review): a field that groups the digits has taken the number; the vault said "still in the vault" and kept the clip
        ShadowInputMethodService.inputFilter = { it.chunked(4).joinToString(" ") }
        assertTrue(latinIME.onPrivateTextInput("4111111111111111"))
        engine.field("Hallo lange")
        ShadowInputMethodService.inputFilter = null
        type(" ja")
        assertEquals("Hallo lange ja", text)
        assertTrue(latinIME.onPrivateTextInput(" geheim"))
    }

    @Test fun `something copied while the keyboard is open shows its pill at once`() {
        engine.preference(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT, true)
        engine.field("")
        assertNull(chip("Bis morgen"))
        copy("Bis morgen")
        assertNotNull(chip("Bis morgen"), engine.state())
        copy("Bis übermorgen")
        assertNull(chip("Bis morgen"), engine.state())
        tapChip("Bis übermorgen")
        assertEquals("Bis übermorgen", text)
        // while a word stands at the cursor the bar keeps it
        engine.field("")
        type("Haus")
        copy("Später")
        assertNull(chip("Später"), engine.state())
        assertEquals("Haus", engine.bar.shown()?.first())
    }

    private fun copy(text: String) {
        val clipboard = latinIME.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", text))
        // Robolectric stamps the clip with the uptime and reports it inside the call; Android stamps the time of day and reports it later
        ClipDescription::class.java.getMethod("setTimestamp", Long::class.javaPrimitiveType).invoke(clipboard.primaryClip!!.description, System.currentTimeMillis())
        latinIME.clipboardHistoryManager.onPrimaryClipChanged()
        engine.rig.settle()
    }
}
