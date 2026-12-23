// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import dev.agentkeyboard.core.RgbPattern
import dev.agentkeyboard.core.RgbSettings
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsNavHost
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AREA_TAG
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.CHIP_TAG
import helium314.keyboard.settings.screens.FOOTER_TAG
import helium314.keyboard.settings.screens.LOOK_NAME_TAG
import helium314.keyboard.settings.screens.MainSettingsScreen
import helium314.keyboard.settings.screens.PLAN_GROUP_TAG
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.QUICK_INCOGNITO
import helium314.keyboard.settings.screens.QUICK_RGB
import helium314.keyboard.settings.screens.QUICK_SYMBOLS
import helium314.keyboard.settings.screens.QUICK_VIBRATION
import helium314.keyboard.settings.screens.SEARCH_FIELD_TAG
import helium314.keyboard.settings.screens.SEARCH_RESULT_TAG
import helium314.keyboard.settings.screens.SEARCH_TAG
import helium314.keyboard.settings.screens.START_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.SettingsPlan
import helium314.keyboard.settings.screens.TILE_TAG
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Stage 38a: the start page, the routes of the seven areas and of the pages that moved (SettingsPlanTest checks that no setting got lost). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h1180dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsStartScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = RuntimeEnvironment.getApplication()
    private val routes = mutableListOf<String>()

    private fun start() {
        initPreview(app)
        compose.setContent { Theme(dark = true) { MainSettingsScreen(onNavigate = { routes += it }, onClickBack = {}) } }
        compose.waitForIdle()
    }

    // Fallstrick P32: the settings singleton outlives the test, so reload the defaults
    @After fun reset() {
        app.prefs().edit().remove(Settings.PREF_ALWAYS_INCOGNITO_MODE).remove(Settings.PREF_VIBRATE_ON)
            .remove(AgentPreferences.SYMBOL_DRAWING).remove(RgbLighting.PREF)
            .remove(Settings.PREF_THEME_COLORS).remove(Settings.PREF_THEME_COLORS_NIGHT).commit()
        Settings.getInstance().loadSettings(app)
    }

    @Test fun eachTileOpensItsAreaRouteInTheMockupGrid() {
        start()
        assertEquals(listOf("area_look", "area_typing", "area_keys", "area_gestures", "area_bar", "area_ai", "area_system"),
            SettingsArea.entries.map { it.route })
        val bounds = SettingsArea.entries.associateWith { compose.onNodeWithTag(TILE_TAG + it.route).fetchSemanticsNode().boundsInRoot }
        // 01 wide; 02/03 and 04/05 side by side; 06 and 07 wide
        val full = bounds.getValue(SettingsArea.LOOK).width
        listOf(SettingsArea.AI, SettingsArea.SYSTEM).forEach { assertEquals(full, bounds.getValue(it).width, 1f) }
        for ((left, right) in listOf(SettingsArea.TYPING to SettingsArea.KEYS, SettingsArea.GESTURES to SettingsArea.BAR)) {
            val l = bounds.getValue(left); val r = bounds.getValue(right)
            assertEquals(l.top, r.top, 1f)
            assertTrue(r.left > l.right, "$right right of $left")
            assertTrue(l.width < full / 2, "$left is a half tile")
        }
        // order from top to bottom
        val tops = listOf(SettingsArea.LOOK, SettingsArea.TYPING, SettingsArea.GESTURES, SettingsArea.AI, SettingsArea.SYSTEM).map { bounds.getValue(it).top }
        assertEquals(tops.sorted(), tops)
        // the exact texts of the mockup
        listOf("Aussehen", "Farbe, RGB-Licht, Größe, Schrift", "Tippen & Korrektur", "Autokorrektur, Vorschläge, Lernen",
            "Tasten & Sprachen", "Sprachen, Zahlenzeile, Popups", "Gesten & Gefühl", "Leertaste, Malen, Vibration, Ton",
            "Leiste & Befehle", "Leiste, @-Befehle, Zwischenablage", "KI & Automationen",
            "Anbieter, Skill-Tasten, Workflows, Diktat", "System & Daten", "Profile, Sicherung, Updates, Diagnose",
            "Einstellungen", "Schnell umschalten", "Dein Look", "Ändern")
            .forEach { assertTrue(compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty(), "missing text: $it") }

        SettingsArea.entries.forEach { compose.onNodeWithTag(TILE_TAG + it.route).performScrollTo().performClick() }
        assertEquals(SettingsArea.entries.map { it.route }, routes)
    }

    @Test fun quickTogglesSwitchTheRealPreferences() {
        start()
        val prefs = app.prefs()
        fun state(tag: String) = compose.onNodeWithTag(CHIP_TAG + tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState)
        listOf(QUICK_INCOGNITO, QUICK_RGB, QUICK_VIBRATION, QUICK_SYMBOLS).forEach {
            compose.onNodeWithTag(CHIP_TAG + it).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            assertEquals(ToggleableState.Off, state(it), it)
        }
        listOf(QUICK_INCOGNITO, QUICK_RGB, QUICK_VIBRATION, QUICK_SYMBOLS).forEach { compose.onNodeWithTag(CHIP_TAG + it).performClick() }
        compose.waitForIdle()
        assertTrue(prefs.getBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false))
        assertTrue(prefs.getBoolean(Settings.PREF_VIBRATE_ON, false))
        assertTrue(prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, false))
        assertTrue(RgbLighting.read(prefs).enabled)
        listOf(QUICK_INCOGNITO, QUICK_RGB, QUICK_VIBRATION, QUICK_SYMBOLS).forEach { assertEquals(ToggleableState.On, state(it), it) }

        // the RGB chip keeps every other light setting
        compose.onNodeWithTag(CHIP_TAG + QUICK_RGB).performClick()
        compose.onNodeWithTag(CHIP_TAG + QUICK_VIBRATION).performClick()
        compose.waitForIdle()
        assertFalse(RgbLighting.read(prefs).enabled)
        assertEquals(RgbSettings.DEFAULT, RgbLighting.read(prefs))
        assertFalse(prefs.getBoolean(Settings.PREF_VIBRATE_ON, true))
        assertEquals(ToggleableState.Off, state(QUICK_RGB))
    }

    @Test fun lookCardNamesLookAndLightPattern() {
        BlockLooks.select(app, BlockStyle.Look.TANNE)
        RgbLighting.write(app.prefs(), RgbSettings(enabled = true, pattern = RgbPattern.TOPO))
        start()
        compose.onNodeWithTag(LOOK_NAME_TAG).assert(hasText("Block · Tanne · Licht: Höhenlinien"))
    }

    /** Diagnose and Updates are pages; "Über" is a group of "System & Daten" since stage 134. */
    private val footer = listOf(SettingsDestination.AgentDiagnose, SettingsDestination.AgentUpdates, SettingsPlan.route(SettingsArea.SYSTEM, "about"))

    @Test fun footerShowsTheRealBuildNumberAndOpensItsPages() {
        start()
        compose.onNodeWithText("Updates · Build ${BuildConfig.VERSION_CODE}").performScrollTo().assertIsDisplayed()
        footer.forEach { compose.onNodeWithTag(FOOTER_TAG + it).performScrollTo().performClick() }
        assertEquals(footer, routes)
    }

    @Test fun theSearchStoneOpensTheSearch() {
        start()
        compose.onNodeWithTag(SEARCH_TAG).performClick()
        assertEquals(listOf(SettingsDestination.Search), routes)
    }

    @Test fun everyClickableIsAtLeast48dp() {
        start()
        val min = with(compose.density) { 48.dpToPxCompat() } - 1
        val clickables = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(clickables.size >= 4 + 7 + 3 + 2, "clickables: ${clickables.size}")
        clickables.forEach { assertTrue(it.size.height >= min && it.size.width >= min, "too small: ${it.size} ${it.config}") }
    }

    /** Stage 69 (E9): with a large font the footer wraps to a second line and no pill is cut off. */
    @Test fun footerWrapsWithALargeFont() {
        initPreview(app)
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, fontScale = 2f)
            ) { Theme(dark = true) { MainSettingsScreen(onNavigate = {}, onClickBack = {}) } }
        }
        compose.waitForIdle()
        val root = compose.onNodeWithTag(START_TAG).fetchSemanticsNode().boundsInRoot
        val pills = footer.map {
            compose.onNodeWithTag(FOOTER_TAG + it).performScrollTo().fetchSemanticsNode().boundsInRoot
        }
        pills.forEach { assertTrue(it.left >= root.left - 1 && it.right <= root.right + 1, "pill cut off: $it in $root") }
    }

    private fun Int.dpToPxCompat() = this * app.resources.displayMetrics.density

    private fun host(start: String? = null) {
        initPreview(app)
        compose.setContent { Theme(dark = true) { SettingsNavHost(onClickBack = {}, startDestination = start) } }
        compose.waitForIdle()
    }

    private fun shown(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun goBack() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }
    private fun isOpen(group: String) = compose.onNodeWithTag(PLAN_GROUP_TAG + group).fetchSemanticsNode().config.contains(SemanticsActions.Collapse)

    @Test fun theNavigationHostOpensAreasAndTheirPages() {
        host()
        compose.onNodeWithTag(START_TAG).assertExists()
        compose.onNodeWithTag(TILE_TAG + SettingsDestination.AreaSystem).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(AREA_TAG + SettingsDestination.AreaSystem).assertExists()
        compose.onNodeWithTag(PLAN_GROUP_TAG + "backup").performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(PLAN_ROW_TAG + SettingsDestination.AgentProfiles).performScrollTo().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(AREA_TAG + SettingsDestination.AreaSystem).assertDoesNotExist()
        goBack()
        // back from a page of tools the group is still open
        compose.onNodeWithTag(AREA_TAG + SettingsDestination.AreaSystem).assertExists()
        assertTrue(isOpen("backup"))
        goBack()
        compose.onNodeWithTag(START_TAG).assertExists()
    }

    /** Pages that no longer exist open the place their settings have now (links from the keyboard and from other versions). */
    @Test fun theRoutesOfTheOldPagesLeadToTheirPlace() {
        host()
        for ((route, place) in SettingsPlan.MOVED) {
            SettingsDestination.navigateTo(route)
            compose.waitUntil(2_000) { shown(AREA_TAG + place.first.route) }
            compose.waitForIdle()
            for (group in SettingsPlan.of(place.first).groups) assertEquals(group.id == place.second, isOpen(group.id), "$route: ${group.id}")
            goBack()
            compose.onNodeWithTag(START_TAG).assertExists()
        }
    }

    /** SettingsActivity starts the host at these routes: the clipboard's gear, "Schlüssel eintragen" of the panel and the others. */
    @Test fun aLinkCanBeTheFirstPage() {
        var route by androidx.compose.runtime.mutableStateOf(AgentPreferences.PROVIDER_DESTINATION)
        initPreview(app)
        compose.setContent { Theme(dark = true) { androidx.compose.runtime.key(route) { SettingsNavHost(onClickBack = {}, startDestination = route) } } }
        for (link in AgentPreferences.SETTINGS_DESTINATIONS + AgentPreferences.PROVIDER_DESTINATION) {
            route = link
            compose.waitForIdle()
            compose.onNodeWithTag(START_TAG).assertDoesNotExist()
            val area = SettingsArea.entries.firstOrNull { link.substringBefore("/") == it.route } ?: continue
            compose.onNodeWithTag(AREA_TAG + area.route).assertExists()
            if ("/" !in link) continue
            // a link names a group, or a row: then its group is open and the row in sight (where the device has it)
            val at = link.substringAfter("/")
            val group = SettingsPlan.of(area).groups.first { group -> group.id == at || group.rows.any { it.id == at } }
            assertTrue(isOpen(group.id), link)
            if (group.id != at && group.rows.first { it.id == at }.shown(app)) compose.onNodeWithTag(PLAN_ROW_TAG + at).assertIsDisplayed()
        }
    }

    @Test fun theSearchOpensTheSettingAndGoesAway() {
        host()
        compose.onNodeWithTag(SEARCH_TAG).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("Vibration bei") // the old name of the switch
        compose.waitForIdle()
        val route = SettingsPlan.route(SettingsArea.GESTURES, Settings.PREF_VIBRATE_ON)
        compose.onNodeWithTag(SEARCH_RESULT_TAG + route).assert(hasText("Gesten & Gefühl", substring = true)).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(PLAN_ROW_TAG + Settings.PREF_VIBRATE_ON).assertIsDisplayed()
        // Back leads to where the search was started, not to the search
        goBack()
        compose.onNodeWithTag(START_TAG).assertExists()
    }

    @Test fun aSearchWithoutAResultSaysSo() {
        host(SettingsDestination.Search)
        compose.onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("xyzzy")
        compose.waitForIdle()
        assertTrue(compose.onAllNodesWithText(app.getString(R.string.plan_search_none)).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun theNavigationHostAcceptsConsecutiveSameRouteNavigationsWithoutDelay() {
        host()
        repeat(2) {
            SettingsDestination.navigateTo(SettingsDestination.Appearance)
            compose.waitUntil(2_000) { shown(AREA_TAG + SettingsDestination.AreaLook) }
            compose.waitForIdle()
            compose.onNodeWithTag(START_TAG).assertDoesNotExist()
            goBack()
            compose.onNodeWithTag(START_TAG).assertExists()
        }
    }

    /** The start page; the area pages are drawn in their own tests (SettingsPageTest). */
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun renderStartPage() {
        start()
        val image = capture("settings-start")
        // the ground of the look a fresh install starts with (SettingsBlockLookTest checks the stones)
        assertClose(BlockSettingsLook.of(BlockLooks.DEFAULT).ground.toArgb(), image.getPixel(2, image.height - 2), 0)
    }

    private fun assertClose(expected: Int, actual: Int, tolerance: Int) {
        val d = listOf(16, 8, 0).maxOf { shift -> kotlin.math.abs((expected shr shift and 0xFF) - (actual shr shift and 0xFF)) }
        assertTrue(d <= tolerance, "expected ~#%08X, got #%08X".format(expected, actual))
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
