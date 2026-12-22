// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.settings.screens.AgentSettingsTheme
import helium314.keyboard.settings.screens.BlockChoiceRow
import helium314.keyboard.settings.screens.BlockLinkRow
import helium314.keyboard.settings.screens.BlockSegments
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.BlockSliderRow
import helium314.keyboard.settings.screens.BlockSwitchRow
import helium314.keyboard.settings.screens.CHOICE_TAG
import helium314.keyboard.settings.screens.LocalRowPlace
import helium314.keyboard.settings.screens.RowPlace
import helium314.keyboard.settings.screens.SHEET_CHOICE_TAG
import helium314.keyboard.settings.screens.SHEET_TAG
import helium314.keyboard.settings.screens.Segment
import helium314.keyboard.settings.screens.SettingsArea
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Stage 38a and 134: the rows of the settings on their own: what TalkBack says of them, and that their texts can be read. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h1400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsKitTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = RuntimeEnvironment.getApplication()

    private var on by mutableStateOf(true)
    private var segment by mutableStateOf(1)
    private var choice by mutableStateOf<String?>("b")
    private var value by mutableStateOf(40f)
    private var written: Float? = -1f
    private var opened = 0

    private fun show(look: BlockSettingsLook = BlockSettingsLook.of(BlockLooks.DEFAULT)) {
        compose.setContent {
            AgentSettingsTheme(look) {
                Column(Modifier.fillMaxSize().background(look.ground).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    BlockSwitchRow(look, null, "Vibration", "Auch für Rastpunkte", on, true, Modifier.testTag("switch")) { on = it }
                    BlockLinkRow(look, null, "Sprache hinzufügen", null, "Deutsch", true, Modifier.testTag("link")) { opened++ }
                    BlockChoiceRow(look, "Muster", null, listOf("Welle" to "a", "Atmen" to "b", "Höhenlinien" to "c"), choice, Modifier.testTag("choice"),
                        onDefault = { choice = null }) { choice = it }
                    BlockSliderRow(look, "Höhe", null, value, 100f, 0f..100f, { "${it.roundToInt()} %" }, Modifier.testTag("slider"), integer = true) {
                        written = it
                        value = it ?: 100f
                    }
                    BlockSegments(look, "Was die Leiste zeigt", listOf(Segment("Beides", "both"), Segment("Nur Wörter", "words"), Segment("Nichts", "none")), segment) { segment = it }
                    CompositionLocalProvider(LocalRowPlace provides RowPlace("locked", "Eine Erklärung", "Nur mit Autokorrektur")) {
                        BlockSwitchRow(look, null, "Vertauschte Buchstaben", "Eine Erklärung", true, true) { on = it }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun toggle(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)
    private fun role(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Test fun aSwitchRowIsOneSwitchForTalkBack() {
        show()
        compose.onNodeWithTag("switch").assert(role(Role.Switch)).assert(hasText("Vibration")).assert(hasText("Auch für Rastpunkte"))
        assertEquals(ToggleableState.On, toggle("switch"))
        compose.onNodeWithTag("switch").performClick()
        compose.waitForIdle()
        assertEquals(false, on)
        assertEquals(ToggleableState.Off, toggle("switch"))
    }

    @Test fun aLinkRowIsOneButtonThatSaysWhatItOpens() {
        show()
        compose.onNodeWithTag("link").assert(role(Role.Button)).assert(hasText("Deutsch")).performClick()
        assertEquals(1, opened)
        assertEquals("Sprache hinzufügen öffnen", compose.onNodeWithTag("link").fetchSemanticsNode().config[SemanticsActions.OnClick].label)
    }

    @Test fun segmentsAreRadioButtonsInAGroupWithAName() {
        show()
        compose.onNodeWithTag(CHOICE_TAG + "words").assertIsSelected().assert(role(Role.RadioButton))
        compose.onNodeWithTag(CHOICE_TAG + "both").assertIsNotSelected()
        compose.onNode(hasContentDescription("Was die Leiste zeigt")).assertExists()
        compose.onNodeWithTag(CHOICE_TAG + "none").performClick()
        compose.waitForIdle()
        assertEquals(2, segment)
        compose.onNodeWithTag(CHOICE_TAG + "none").assertIsSelected()
        compose.onNodeWithTag(CHOICE_TAG + "words").assertIsNotSelected()
    }

    @Test fun aChoiceOpensASheetOfRadioButtons() {
        show()
        fun sheet() = compose.onAllNodesWithTag(SHEET_TAG).fetchSemanticsNodes().isNotEmpty()
        compose.onNodeWithTag("choice").assert(hasText("Atmen")).performClick()
        compose.waitForIdle()
        assertTrue(sheet())
        compose.onNodeWithTag(SHEET_CHOICE_TAG + "Atmen").assertIsSelected().assert(role(Role.RadioButton))
        compose.onNodeWithTag(SHEET_CHOICE_TAG + "Welle").assertIsNotSelected().performClick()
        compose.waitForIdle()
        assertEquals("a", choice)
        assertTrue(!sheet(), "a choice closes the sheet")
        compose.onNodeWithTag("choice").assert(hasText("Welle")).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(SHEET_CHOICE_TAG + "default").performClick()
        compose.waitForIdle()
        assertEquals(null, choice)
        // Back leaves everything as it was
        compose.onNodeWithTag("choice").performClick()
        compose.waitForIdle()
        compose.runOnUiThread { org.robolectric.shadows.ShadowDialog.getLatestDialog().let { (it as androidx.activity.ComponentDialog).onBackPressedDispatcher.onBackPressed() } }
        compose.waitForIdle()
        assertTrue(!sheet())
        assertEquals(null, choice)
    }

    @Test fun aSliderSaysItsNameAndValueAndForgetsTheDefault() {
        show()
        val slider = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        slider.assert(hasContentDescription("Höhe")).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "40 %"))
        assertEquals(ProgressBarRangeInfo(40f, 0f..100f, 0).current, slider.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current)
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(60f) }
        compose.waitForIdle()
        assertEquals(60f, written!!, 0.5f)
        // on the default nothing is stored: the setting follows its default again
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(100f) }
        compose.waitForIdle()
        assertEquals(null, written)
        // while the finger moves only the text changes; the setting changes when it lifts
        written = -1f
        slider.performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(-width / 4f, 0f)) }
        compose.waitForIdle()
        assertEquals(-1f, written)
        slider.performTouchInput { up() }
        compose.waitForIdle()
        assertTrue(written!! in 10f..40f, "written: $written")
    }

    @Test fun aRowThatCannotBeUsedSaysWhy() {
        show()
        compose.onNodeWithTag("locked").assertIsNotEnabled().assert(hasText("Nur mit Autokorrektur")).assert(!hasText("Eine Erklärung")).performClick()
        assertEquals(true, on)
        assertEquals(ToggleableState.On, toggle("locked"), "it still says what is set")
    }

    @Test fun everyRowIsAtLeast48dp() {
        show()
        val min = 48 * app.resources.displayMetrics.density - 1
        val clickables = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(clickables.size >= 7)
        clickables.forEach { assertTrue(it.size.height >= min && it.size.width >= min, "too small: ${it.size} ${it.config}") }
    }

    /** Every text on every colour it stands on, in all four looks: at least 4.5 : 1 (WCAG AA). */
    @Test fun theTextsOfAllFourLooksCanBeRead() {
        for (style in BlockStyle.Look.entries) {
            val look = BlockSettingsLook.of(style)
            val pairs = mutableListOf(
                Triple("name on a row", look.ink, look.stone), Triple("explanation on a row", look.dim, look.stone), Triple("value on a row", look.lit, look.stone),
                Triple("name of an open group", look.ink, look.head), Triple("summary of an open group", look.dim, look.head),
                Triple("name on a pressed row", look.ink, look.raised), Triple("segment in a row", look.ink, look.raised),
                Triple("chosen", look.onLit, look.lit), Triple("explanation of a lit row", look.hintOnLit, look.lit),
                Triple("text on the page", look.ink, look.ground), Triple("dim text on the page", look.dim, look.ground),
            )
            SettingsArea.entries.forEach { pairs += Triple("tile and hero of $it", look.tile(it).second, look.tile(it).first) }
            for ((what, text, ground) in pairs) {
                val c = contrast(text, ground)
                println("contrast $style %s: %.2f".format(what, c))
                assertTrue(c >= 4.5, "$style, $what: $c")
            }
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun renderTheRows() {
        val look = BlockSettingsLook.of(BlockStyle.Look.TANNE)
        show(look)
        val image = capture("settings-kit")
        val row = compose.onNodeWithTag("switch").fetchSemanticsNode().boundsInRoot
        assertClose(look.stone.toArgb(), image.getPixel(row.left.toInt() + 8, row.center.y.toInt()))
        val chosen = compose.onNodeWithTag(CHOICE_TAG + "words").fetchSemanticsNode().boundsInRoot
        assertClose(look.lit.toArgb(), image.getPixel(chosen.left.toInt() + 8, chosen.center.y.toInt()))
    }

    /** WCAG 2 contrast ratio, written out here independently of the app's `contrastRatio`. */
    private fun contrast(a: Color, b: Color): Double {
        fun luminance(c: Int): Double {
            fun ch(shift: Int) = ((c shr shift and 0xFF) / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
        }
        val la = luminance(a.toArgb())
        val lb = luminance(b.toArgb())
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    private fun assertClose(expected: Int, actual: Int) {
        val d = listOf(16, 8, 0).maxOf { shift -> kotlin.math.abs((expected shr shift and 0xFF) - (actual shr shift and 0xFF)) }
        assertTrue(d <= 3, "expected ~#%08X, got #%08X".format(expected, actual))
    }

    // captureToImage waits for a redraw that never comes in Robolectric (Fallstrick P15)
    private fun capture(name: String): Bitmap {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
        }
        val file = File("build/agent-previews/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }
}
