// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AREA_TAG
import helium314.keyboard.settings.screens.AgentAreaScreen
import helium314.keyboard.settings.screens.BACK_TAG
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.HERO_TAG
import helium314.keyboard.settings.screens.PLAN_GROUP_TAG
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.PLAN_SELDOM_TAG
import helium314.keyboard.settings.screens.SHEET_CHOICE_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.SettingsPlan
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Stage 134: what the tests of the seven area pages share: the page on the real preferences, its groups and its rows, and
 * three checks every page has to pass. Rows are found by their id in the plan ([SettingsPlan]).
 */
abstract class SettingsPageTest(private val area: SettingsArea) {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    protected val app: Application = RuntimeEnvironment.getApplication()
    protected val prefs get() = app.prefs()
    protected val routes = mutableListOf<String>()
    protected var back = 0

    @Before fun startClean() = clean()

    @After fun leaveClean() = clean()

    private fun clean() {
        prefs.edit().clear().commit()
        SubtypeSettings.reloadEnabledSubtypes(app)
        // Fallstrick P32: the settings singleton outlives the test, so reload the defaults
        Settings.getInstance().loadSettings(app)
    }

    /** Shows the page, at the group or the row [at]. */
    protected fun page(at: String? = null) {
        prepare()
        compose.setContent { Theme(dark = true) { AgentAreaScreen(area, onNavigate = { routes += it }, onClickBack = { back++ }, at = at) } }
        compose.waitForIdle()
    }

    private var prepared = false

    /** What the settings load once per process; a second time would load the enabled languages twice. */
    protected fun prepare() {
        if (!prepared) initPreview(app)
        prepared = true
    }

    protected fun node(tag: String) = compose.onNodeWithTag(tag)
    protected fun press(tag: String) { node(tag).performScrollTo().performClick(); compose.waitForIdle() }

    protected fun isOpen(tag: String) = node(tag).fetchSemanticsNode().config.contains(SemanticsActions.Collapse)

    /** Opens [group], with [seldom] also its part "Selten gebraucht". */
    protected fun open(group: String, seldom: Boolean = false) {
        if (!isOpen(PLAN_GROUP_TAG + group)) press(PLAN_GROUP_TAG + group)
        if (seldom && !isOpen(PLAN_SELDOM_TAG + group)) press(PLAN_SELDOM_TAG + group)
    }

    protected fun row(id: String) = node(PLAN_ROW_TAG + id)
    protected fun hasRow(id: String) = compose.onAllNodesWithTag(PLAN_ROW_TAG + id).fetchSemanticsNodes().isNotEmpty()
    protected fun click(id: String) = press(PLAN_ROW_TAG + id)
    /** Opens the sheet of the row [id] and taps [choice]. */
    protected fun choose(id: String, choice: String) { click(id); press(SHEET_CHOICE_TAG + choice) }
    protected fun state(id: String) = when (row(id).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)) {
        ToggleableState.On -> true
        ToggleableState.Off -> false
        else -> null
    }

    /** Moves the slider in the row [id], as TalkBack does. */
    protected fun slide(id: String, value: Float) {
        compose.onNode(slider(id)).performSemanticsAction(SemanticsActions.SetProgress) { it(value) }
        compose.waitForIdle()
    }

    protected fun shows(text: String, substring: Boolean = false) =
        compose.onAllNodesWithText(text, substring = substring, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    protected fun shows(id: Int) = shows(app.getString(id))
    protected fun assertShows(vararg texts: String) = texts.forEach { assertTrue(shows(it), "missing text: $it") }

    /** The text under the name of a group. */
    protected fun assertSummary(group: String, text: String) { node(PLAN_GROUP_TAG + group).assert(hasText(text)) }

    /** The row says [text]: a row to tap is one node with all its texts, in a row with a slider or segments each stands alone. */
    protected fun says(text: String, substring: Boolean = false) = hasText(text, substring) or hasAnyDescendant(hasText(text, substring))

    /** What can be used in the row [id]: the slider in it, else the row. */
    private fun control(id: String) =
        compose.onAllNodes(slider(id)).let { if (it.fetchSemanticsNodes().isEmpty()) row(id) else it[0] }
    private fun slider(id: String) = SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress) and hasAnyAncestor(hasTestTag(PLAN_ROW_TAG + id))

    /** The row [id] cannot be used and says [reason] instead of its explanation. */
    protected fun assertNeeds(id: String, reason: String) { control(id).assertIsNotEnabled(); row(id).assert(says(reason)) }
    protected fun assertUsable(id: String) { control(id).assertIsEnabled() }

    /**
     * Every row of [switches] in [group] is a switch for TalkBack, starts at its default and writes the preference of its
     * name, both ways.
     */
    protected fun assertSwitches(group: String, switches: Map<String, Boolean>, seldom: Boolean = false) {
        open(group, seldom)
        for ((key, default) in switches) {
            row(key).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)).assertIsEnabled()
            assertEquals(default, state(key), key)
            for (value in listOf(!default, default)) {
                click(key)
                closeHint()
                assertEquals(value, prefs.getBoolean(key, !value), key)
                assertEquals(value, state(key), key)
            }
        }
    }

    /** The emoji rows open a hint where to get the dictionary when there is none. */
    private fun closeHint() {
        val ok = compose.onAllNodesWithText(app.getString(android.R.string.ok))
        if (ok.fetchSemanticsNodes().isNotEmpty()) { ok[0].performClick(); compose.waitForIdle() }
    }

    protected fun openEverything(each: (String) -> Unit) {
        for (group in SettingsPlan.of(area).groups) {
            open(group.id, seldom = group.rows.any { it.seldom && it.shown(app) })
            each(group.id)
        }
    }

    // ---- What every page has to pass ----

    @Test fun thePageHasItsHeroItsGroupsAndTheWayBack() {
        page()
        node(AREA_TAG + area.route).assertExists()
        node(HERO_TAG).assert(hasText(app.getString(area.title))).assert(hasText(app.getString(area.subtitle)))
        val tops = SettingsPlan.of(area).groups.map { group ->
            val head = node(PLAN_GROUP_TAG + group.id).assert(hasText(app.getString(group.title)))
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).fetchSemanticsNode()
            assertTrue(head.config.contains(SemanticsActions.Expand), "${group.id} starts closed")
            head.boundsInRoot.top
        }
        assertEquals(tops.sorted(), tops)
        assertTrue(tops.size in 4..6, "${tops.size} groups")
        node(BACK_TAG).performClick()
        compose.waitForIdle()
        assertEquals(1, back)
    }

    @Test fun everythingToTapIsAtLeast48dp() {
        page()
        val min = 48 * app.resources.displayMetrics.density - 1
        var seen = 0
        openEverything { group ->
            val clickables = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick), useUnmergedTree = true).fetchSemanticsNodes()
            clickables.forEach { assertTrue(it.size.height >= min && it.size.width >= min, "$group, too small: ${it.size} ${it.config}") }
            seen += clickables.size
        }
        assertTrue(seen > 20, "clickables: $seen")
    }

    /** Pictures of the page with each group open, and the colours of the look that is set. */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun drawsThePage() {
        page()
        val look = BlockSettingsLook.current(app)
        val image = capture("settings-${area.route}")
        assertClose(look.ground.toArgb(), image.getPixel(2, 2), 0)
        val hero = node(HERO_TAG).fetchSemanticsNode().boundsInRoot
        assertClose(look.tile(area).first.toArgb(), image.getPixel(hero.left.toInt() + 40, hero.top.toInt() + 40), 3)
        openEverything { group ->
            val open = capture("settings-${area.route}-$group")
            // the open group lies on the plate of the hero's colour family, its rows are stones on it
            val head = node(PLAN_GROUP_TAG + group).fetchSemanticsNode().boundsInRoot
            assertClose(look.head.toArgb(), open.getPixel(head.left.toInt() + 60, head.bottom.toInt() - 4), 3)
        }
    }

    protected fun assertClose(expected: Int, actual: Int, tolerance: Int) {
        val d = listOf(16, 8, 0).maxOf { shift -> abs((expected shr shift and 0xFF) - (actual shr shift and 0xFF)) }
        assertTrue(d <= tolerance, "expected ~#%08X, got #%08X".format(expected, actual))
    }

    // captureToImage waits for a redraw that never comes in Robolectric (Fallstrick P15)
    protected fun capture(name: String): Bitmap {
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
