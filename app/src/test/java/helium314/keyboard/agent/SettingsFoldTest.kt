// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AREA_TAG
import helium314.keyboard.settings.screens.AgentAreaScreen
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.HERO_TAG
import helium314.keyboard.settings.screens.PLAN_GROUP_TAG
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.PLAN_SELDOM_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.SettingsPlan
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Stage 134: the groups unfold on the page. One is open at a time, the seldom used part goes closed again, a group near the
 * lower edge comes up, and a link or a result of the search opens the page at its setting. On the screen of a phone, so
 * that the page has to scroll.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h780dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsFoldTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = RuntimeEnvironment.getApplication()

    @Before fun startClean() = clean()

    @After fun leaveClean() {
        android.provider.Settings.Global.putFloat(app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        clean()
    }

    private fun clean() {
        app.prefs().edit().clear().commit()
        Settings.getInstance().loadSettings(app)
    }

    private fun page(area: SettingsArea, at: String? = null) {
        initPreview(app)
        compose.setContent { Theme(dark = true) { AgentAreaScreen(area, onNavigate = {}, onClickBack = {}, at = at) } }
        compose.waitForIdle()
    }

    private fun group(id: String) = compose.onNodeWithTag(PLAN_GROUP_TAG + id)
    private fun isOpen(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().config.contains(SemanticsActions.Collapse)
    private fun hasRow(id: String) = compose.onAllNodesWithTag(PLAN_ROW_TAG + id).fetchSemanticsNodes().isNotEmpty()
    private fun press(tag: String) { compose.onNodeWithTag(tag).performScrollTo().performClick(); compose.waitForIdle() }
    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().let { Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }

    private fun openGroups(area: SettingsArea) = SettingsPlan.of(area).groups.map { it.id }.filter { isOpen(PLAN_GROUP_TAG + it) }

    @Test fun oneGroupIsOpenAtATime() {
        page(SettingsArea.KEYS)
        assertEquals(emptyList(), openGroups(SettingsArea.KEYS))
        press(PLAN_GROUP_TAG + "languages")
        assertEquals(listOf("languages"), openGroups(SettingsArea.KEYS))
        assertTrue(hasRow(Settings.PREF_SAVE_SUBTYPE_PER_APP))
        press(PLAN_GROUP_TAG + "rows")
        assertEquals(listOf("rows"), openGroups(SettingsArea.KEYS))
        // the rows of the closed group are gone, also for TalkBack
        assertFalse(hasRow(Settings.PREF_SAVE_SUBTYPE_PER_APP))
        assertTrue(hasRow(Settings.PREF_SHOW_NUMBER_ROW))
        press(PLAN_GROUP_TAG + "rows")
        assertEquals(emptyList(), openGroups(SettingsArea.KEYS))
        assertFalse(hasRow(Settings.PREF_SHOW_NUMBER_ROW))
    }

    @Test fun theSeldomUsedPartHasItsOwnButtonAndStartsClosed() {
        page(SettingsArea.KEYS)
        press(PLAN_GROUP_TAG + "hold")
        assertTrue(hasRow(Settings.PREF_SHOW_HINTS))
        assertFalse(hasRow(Settings.PREF_SHOW_POPUP_HINTS))
        assertFalse(isOpen(PLAN_SELDOM_TAG + "hold"))
        press(PLAN_SELDOM_TAG + "hold")
        assertTrue(isOpen(PLAN_SELDOM_TAG + "hold"))
        assertTrue(hasRow(Settings.PREF_SHOW_POPUP_HINTS))
        // the next group, and this one again, start with the often used settings
        press(PLAN_GROUP_TAG + "symbols")
        assertFalse(isOpen(PLAN_SELDOM_TAG + "symbols"))
        press(PLAN_GROUP_TAG + "hold")
        assertFalse(isOpen(PLAN_SELDOM_TAG + "hold"))
        assertFalse(hasRow(Settings.PREF_SHOW_POPUP_HINTS))
    }

    @Test fun talkBackOpensAndClosesAGroup() {
        page(SettingsArea.KEYS)
        group("rows").performScrollTo().performSemanticsAction(SemanticsActions.Expand)
        compose.waitForIdle()
        assertTrue(isOpen(PLAN_GROUP_TAG + "rows"))
        group("rows").performSemanticsAction(SemanticsActions.Collapse)
        compose.waitForIdle()
        assertFalse(isOpen(PLAN_GROUP_TAG + "rows"))
    }

    /** A group above that closes takes its rows away: the head that was tapped stays in view, near the top. */
    @Test fun theOpenedGroupComesNearTheTop() {
        page(SettingsArea.KEYS)
        press(PLAN_GROUP_TAG + "languages")
        for (next in listOf("rows", "hold", "symbols", "languages", "hold", "rows")) {
            press(PLAN_GROUP_TAG + next)
            group(next).assertIsDisplayed()
            val top = bounds(PLAN_GROUP_TAG + next).top
            val page = bounds(AREA_TAG + SettingsArea.KEYS.route)
            // or the page ends: then everything of the group and what follows is in view
            val end = bounds(PLAN_GROUP_TAG + SettingsPlan.of(SettingsArea.KEYS).groups.last().id).bottom
            assertTrue(top in page.top..page.height / 3 || end <= page.bottom, "$next stands at $top of ${page.height}, the last group ends at $end")
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aLinkOpensThePageAtItsSettingAndLightsItUp() {
        // the last group and in it the seldom used part: the farthest way down
        val row = Settings.PREF_ENABLE_EMOJI_ALT_PHYSICAL_KEY
        compose.mainClock.autoAdvance = false
        initPreview(app)
        compose.setContent { Theme(dark = true) { AgentAreaScreen(SettingsArea.KEYS, onNavigate = {}, onClickBack = {}, at = row) } }
        compose.mainClock.advanceTimeBy(500)
        assertEquals(listOf("hardware"), openGroups(SettingsArea.KEYS))
        assertTrue(isOpen(PLAN_SELDOM_TAG + "hardware"))
        compose.onNodeWithTag(PLAN_ROW_TAG + row).assertIsDisplayed()
        val look = BlockSettingsLook.current(app)
        fun colour() = compose.onNodeWithTag(PLAN_ROW_TAG + row).fetchSemanticsNode().boundsInRoot.let { draw().getPixel(it.left.toInt() + 8, it.center.y.toInt()) }
        val lit = colour()
        compose.mainClock.advanceTimeBy(3000)
        val rest = colour()
        assertTrue(lit != rest, "the row was not lit")
        assertClose(look.lit.toArgb(), lit)
        assertClose(look.stone.toArgb(), rest)
    }

    @Test fun anUnknownPlaceOpensThePageAtItsTop() {
        page(SettingsArea.SYSTEM, "a setting of a newer version")
        assertEquals(emptyList(), openGroups(SettingsArea.SYSTEM))
        compose.onNodeWithTag(HERO_TAG).assertIsDisplayed()
    }

    @Test fun everySettingCanBeOpenedFromTheSearch() {
        initPreview(app)
        // without animations: this is about the places, not about the way there
        android.provider.Settings.Global.putFloat(app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var place by mutableStateOf<Pair<SettingsArea, String>?>(null)
        compose.setContent { Theme(dark = true) { place?.let { (area, id) ->
            androidx.compose.runtime.key(area, id) { AgentAreaScreen(area, onNavigate = {}, onClickBack = {}, at = id) }
        } } }
        for (area in SettingsArea.entries) for (group in SettingsPlan.of(area).groups) for (row in group.rows.filter { it.shown(app) }) {
            place = area to row.id
            compose.waitForIdle()
            assertEquals(listOf(group.id), openGroups(area), "$area/${row.id}")
            // the enabled languages are several rows under one id
            val tag = if (row.id == "languages_enabled") row.id + "_0" else row.id
            assertTrue(compose.onAllNodesWithTag(PLAN_ROW_TAG + tag).fetchSemanticsNodes().isNotEmpty(), "$area/${row.id} has no row")
            compose.onNodeWithTag(PLAN_ROW_TAG + tag).assertIsDisplayed()
        }
    }

    /** On its way a group shows a part of its rows; closed it takes no room and nothing of it is left. */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aGroupGrowsAndTheNextOnesGiveWay() {
        page(SettingsArea.KEYS)
        val closed = bounds(PLAN_GROUP_TAG + "rows").top
        compose.mainClock.autoAdvance = false
        group("languages").performClick()
        val tops = List(30) { compose.mainClock.advanceTimeByFrame(); bounds(PLAN_GROUP_TAG + "rows").top - bounds(PLAN_GROUP_TAG + "languages").top }
        assertTrue(tops.zipWithNext().all { (a, b) -> b >= a - 4f }, "the next group moves down only: $tops")
        assertTrue(tops.toSet().size > 8, "in many steps: $tops")
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        press(PLAN_GROUP_TAG + "languages")
        compose.onNodeWithTag(HERO_TAG).performScrollTo()
        compose.waitForIdle()
        assertEquals(closed, bounds(PLAN_GROUP_TAG + "rows").top, 1f)
    }

    @Test fun withoutAnimationsAGroupIsOpenAtOnce() {
        android.provider.Settings.Global.putFloat(app.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        page(SettingsArea.KEYS)
        compose.mainClock.autoAdvance = false
        group("languages").performClick()
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        val soon = bounds(PLAN_GROUP_TAG + "rows").top - bounds(PLAN_GROUP_TAG + "languages").top
        compose.mainClock.advanceTimeBy(1000)
        assertEquals(bounds(PLAN_GROUP_TAG + "rows").top - bounds(PLAN_GROUP_TAG + "languages").top, soon)
        assertTrue(hasRow(Settings.PREF_SAVE_SUBTYPE_PER_APP))
    }

    private fun assertClose(expected: Int, actual: Int) {
        val d = listOf(16, 8, 0).maxOf { shift -> abs((expected shr shift and 0xFF) - (actual shr shift and 0xFF)) }
        assertTrue(d <= 6, "expected ~#%08X, got #%08X".format(expected, actual))
    }

    private fun draw(): Bitmap {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
        }
        return bitmap
    }
}
