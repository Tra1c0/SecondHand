// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AgentAreaScreen
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.CHIP_TAG
import helium314.keyboard.settings.screens.CHOICE_TAG
import helium314.keyboard.settings.screens.HERO_TAG
import helium314.keyboard.settings.screens.LOOK_CHANGE_TAG
import helium314.keyboard.settings.screens.LOOK_NAME_TAG
import helium314.keyboard.settings.screens.MainSettingsScreen
import helium314.keyboard.settings.screens.PLAN_GROUP_TAG
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.QUICK_INCOGNITO
import helium314.keyboard.settings.screens.QUICK_RGB
import helium314.keyboard.settings.screens.QUICK_SYMBOLS
import helium314.keyboard.settings.screens.QUICK_VIBRATION
import helium314.keyboard.settings.screens.RECOLOUR_MS
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.TILE_TAG
import helium314.keyboard.settings.screens.TYPING_CUSTOM_TAG
import helium314.keyboard.settings.screens.TYPING_LEVEL_TAG
import helium314.keyboard.settings.screens.TypingAutocorrect
import helium314.keyboard.settings.screens.switchThumb
import helium314.keyboard.latin.suggestions.BlockStrip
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
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Stage 115c, part 4 and 134: the start page and "Tippen & Korrektur" in the Block look (design "SecondHand: Block"): stones
 * with joints, the light from the finger, the colour change of "Ändern", switches, levels and the groups that unfold. 390 dp at xhdpi: one unit is
 * BlockStrip.DP_PER_UNIT dp, 2 px each.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h1180dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsBlockLookTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app: Application = RuntimeEnvironment.getApplication()
    private val routes = mutableListOf<String>()
    private val wein = BlockSettingsLook.of(BlockStyle.Look.WEIN)
    private val tinte = BlockSettingsLook.of(BlockStyle.Look.TINTE)
    private fun px(units: Float) = units * BlockStrip.DP_PER_UNIT * 2f

    @Before fun block() {
        clear()
        FlatPreset(app, BlockStyle.Look.WEIN.theme).apply()
    }

    @After fun reset() {
        animations(true)
        clear()
    }

    private fun clear() {
        app.prefs().edit().clear().commit()
        app.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        Settings.getInstance().loadSettings(app)
    }

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(app.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun start() {
        initPreview(app)
        compose.setContent { Theme(dark = true) { MainSettingsScreen(onNavigate = { routes += it }, onClickBack = {}) } }
        compose.waitForIdle()
    }

    private fun typing() {
        initPreview(app)
        compose.setContent { Theme(dark = true) { AgentAreaScreen(SettingsArea.TYPING, { routes += it }, {}) } }
        compose.waitForIdle()
    }

    private fun bounds(tag: String): Rect = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    @Test fun theStartPageIsAPlateOfStones() {
        start()
        val image = capture("settings-block-start")
        assertColor(wein.ground, image.getPixel(2, image.height - 2), "page")
        val tiles = SettingsArea.entries.associateWith { bounds(TILE_TAG + it.route) }
        // joints of 2.2 units between the tiles, across and down
        val joint = px(2.2f)
        assertEquals(joint, tiles.getValue(SettingsArea.KEYS).left - tiles.getValue(SettingsArea.TYPING).right, 1.5f, "joint across")
        assertEquals(joint, tiles.getValue(SettingsArea.TYPING).top - tiles.getValue(SettingsArea.LOOK).bottom, 1.5f, "joint down")
        for (area in SettingsArea.entries) {
            val r = tiles.getValue(area)
            assertColor(wein.tile(area).first, image.getPixel(r.left.toInt() + 8, (r.top + r.bottom).toInt() / 2), "colour of $area")
        }
        // only the outer corners of the plate are round (28 units); inside 6 units
        fun corner(r: Rect, left: Boolean, top: Boolean) =
            image.getPixel((if (left) r.left + 5 else r.right - 6).toInt(), (if (top) r.top + 5 else r.bottom - 6).toInt())
        val look = tiles.getValue(SettingsArea.LOOK)
        val system = tiles.getValue(SettingsArea.SYSTEM)
        val typing = tiles.getValue(SettingsArea.TYPING)
        assertColor(wein.ground, corner(look, left = true, top = true), "outer corner")
        assertColor(wein.ground, corner(system, left = false, top = false), "outer corner")
        assertColor(wein.tile(SettingsArea.LOOK).first, corner(look, left = true, top = false), "inner corner")
        assertColor(wein.tile(SettingsArea.TYPING).first, corner(typing, left = true, top = true), "inner corner")
        // no area numbers, the glyphs are decoration, the texts stay
        listOf("01", "07", "Aa", "ñ").forEach { assertTrue(compose.onAllNodesWithText(it).fetchSemanticsNodes().isEmpty(), it) }
        listOf("Einstellungen", "Schnell umschalten", "Dein Look", "Ändern", "Tippen & Korrektur", "System & Daten")
            .forEach { assertTrue(compose.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty(), "missing text: $it") }
        assertEquals("Block · Wein · Licht: aus", compose.onNodeWithTag(LOOK_NAME_TAG).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)
            ?.joinToString { it.text })
        // the tiles still open their areas
        SettingsArea.entries.forEach { compose.onNodeWithTag(TILE_TAG + it.route).performScrollTo().performClick() }
        assertEquals(SettingsArea.entries.map { it.route }, routes)
    }

    @Test fun chipsAreJoinedAndLightUpFromTheFinger() {
        start()
        val incognito = bounds(CHIP_TAG + QUICK_INCOGNITO)
        val rgb = bounds(CHIP_TAG + QUICK_RGB)
        val vibration = bounds(CHIP_TAG + QUICK_VIBRATION)
        val symbols = bounds(CHIP_TAG + QUICK_SYMBOLS)
        assertEquals(px(2.2f), rgb.left - incognito.right, 1.5f)
        assertEquals(px(2.2f), vibration.left - rgb.right, 1.5f)
        assertEquals(incognito.top, vibration.top, 1f)
        assertTrue(symbols.top > incognito.bottom, "the fourth chip is a pill below")
        listOf(QUICK_INCOGNITO, QUICK_RGB, QUICK_VIBRATION, QUICK_SYMBOLS).forEach {
            compose.onNodeWithTag(CHIP_TAG + it).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(CHIP_TAG + QUICK_VIBRATION).performTouchInput { down(Offset(10f, height / 2f)) }
        // in a scrolling page the press shows after the tap timeout (100 ms), as on every Android button
        compose.mainClock.advanceTimeBy(180)
        var image = capture("settings-block-chip-pressed")
        assertColor(wein.lit, image.getPixel(vibration.left.toInt() + 12, vibration.center.y.toInt()), "light under the finger")
        assertColor(wein.stone, image.getPixel(vibration.right.toInt() - 14, vibration.center.y.toInt()), "not yet at the far end")
        compose.mainClock.advanceTimeBy(200)
        image = capture("settings-block-chip-held")
        assertColor(wein.lit, image.getPixel(vibration.right.toInt() - 14, vibration.center.y.toInt()), "the whole chip")
        compose.onNodeWithTag(CHIP_TAG + QUICK_VIBRATION).performTouchInput { up() }
        compose.mainClock.advanceTimeBy(600)
        assertTrue(app.prefs().getBoolean(Settings.PREF_VIBRATE_ON, false))
        image = capture("settings-block-chip-on")
        val on = bounds(CHIP_TAG + QUICK_VIBRATION)
        assertColor(wein.lit, image.getPixel(on.right.toInt() - 14, on.center.y.toInt()), "on: it stays lit")
        // off again: the light goes back to the finger
        compose.onNodeWithTag(CHIP_TAG + QUICK_VIBRATION).performTouchInput { down(Offset(10f, height / 2f)); up() }
        compose.mainClock.advanceTimeBy(800)
        image = capture("settings-block-chip-off")
        assertColor(wein.stone, image.getPixel(on.right.toInt() - 14, on.center.y.toInt()), "off")
    }

    @Test fun aendernGrowsTheNextLookInACircle() {
        start()
        compose.mainClock.autoAdvance = false
        val change = bounds(LOOK_CHANGE_TAG)
        clickAendern()
        assertEquals(BlockStyle.Look.TINTE, BlockLooks.current(app.prefs()))
        compose.mainClock.advanceTimeBy(RECOLOUR_MS / 5L)
        var image = capture("settings-block-recolour")
        // near "Ändern" the new look, far from it still the old one
        assertColor(tinte.lit, image.getPixel(change.center.x.toInt(), change.top.toInt() + 10), "inside the circle")
        assertColor(wein.ground, image.getPixel(2, image.height - 2), "outside the circle")
        assertColor(wein.tile(SettingsArea.SYSTEM).first, image.getPixel(image.width / 2,
            bounds(TILE_TAG + SettingsArea.SYSTEM.route).center.y.toInt()), "a stone outside the circle")
        compose.mainClock.advanceTimeBy(RECOLOUR_MS.toLong())
        image = capture("settings-block-recolour-done")
        assertColor(tinte.ground, image.getPixel(2, 2), "everywhere at the end")
        assertColor(tinte.ground, image.getPixel(2, image.height - 2), "everywhere at the end")
        // four changes bring the first look back
        repeat(3) {
            clickAendern()
            compose.mainClock.advanceTimeBy(RECOLOUR_MS + 100L)
        }
        assertEquals(BlockStyle.Look.WEIN, BlockLooks.current(app.prefs()))
        assertTrue(routes.isEmpty(), "Ändern stays on the page in the Block look")
    }

    /** Taps "Ändern" and draws the next frame, which takes the picture of the old page (Robolectric draws no frame itself, P15). */
    private fun clickAendern() {
        compose.onNodeWithTag(LOOK_CHANGE_TAG).performClick()
        compose.mainClock.advanceTimeByFrame()
        capture(null)
        compose.mainClock.advanceTimeByFrame()
    }

    @Test fun withoutAnimationsTheNewLookShowsAtOnce() {
        animations(false)
        start()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(LOOK_CHANGE_TAG).performClick()
        compose.mainClock.advanceTimeBy(16)
        val image = capture("settings-block-recolour-off")
        assertColor(tinte.ground, image.getPixel(2, 2), "at once")
    }

    @Test fun aendernChangesOnlyTheColours() {
        // the owner's own layout after the Block look was chosen
        val toolbar = "VOICE;true,CLIPBOARD;true"
        app.prefs().edit().putBoolean(Settings.PREF_SHOW_NUMBER_ROW, false).putString(Settings.PREF_TOOLBAR_KEYS, toolbar)
            .putFloat(BlockLooks.HEIGHT_KEY, 0.9f).commit()
        val before = app.prefs().all.toMap()
        animations(false)
        start()
        compose.onNodeWithTag(LOOK_CHANGE_TAG).performClick()
        compose.waitForIdle()
        val prefs = app.prefs()
        val colours = setOf(Settings.PREF_THEME_COLORS, Settings.PREF_THEME_COLORS_NIGHT)
        colours.forEach { assertEquals(BlockStyle.Look.TINTE.theme, prefs.getString(it, null), it) }
        // App.onCreate writes emoji_max_sdk from a background coroutine at an unknown moment
        val background = Settings.PREF_EMOJI_MAX_SDK
        assertEquals(before - colours - background, prefs.all - colours - background)
        assertEquals("Block · Tinte · Licht: aus", compose.onNodeWithTag(LOOK_NAME_TAG).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.Text)?.joinToString { it.text })
    }

    @Test fun aPressedTileRoundsItsCorners() {
        start()
        compose.mainClock.autoAdvance = false
        val tile = bounds(TILE_TAG + SettingsArea.TYPING.route)
        val colour = wein.tile(SettingsArea.TYPING).first
        fun corner(image: Bitmap) = image.getPixel(tile.left.toInt() + 5, tile.top.toInt() + 5)
        assertColor(colour, corner(capture("settings-block-tile")), "at rest")
        compose.onNodeWithTag(TILE_TAG + SettingsArea.TYPING.route).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(200)
        assertColor(wein.ground, corner(capture("settings-block-tile-pressed")), "pressed: round")
        compose.onNodeWithTag(TILE_TAG + SettingsArea.TYPING.route).performTouchInput { up() }
        compose.mainClock.advanceTimeBy(500)
        assertColor(colour, corner(capture("settings-block-tile-back")), "back")
        assertEquals(listOf(SettingsDestination.AreaTyping), routes)
    }

    @Test fun theTypingPageHasGroupsOfStonesWithSwitches() {
        typing()
        var image = capture("settings-block-typing")
        val hero = bounds(HERO_TAG)
        assertColor(wein.tile(SettingsArea.TYPING).first, image.getPixel(hero.left.toInt() + 40, hero.top.toInt() + 40), "hero")
        assertColor(wein.ground, image.getPixel(hero.left.toInt() + 3, hero.top.toInt() + 3), "round hero")
        // the default levels match none: the page says so below them
        compose.onNodeWithTag(TYPING_CUSTOM_TAG).assertExists()
        assertTrue(bounds(TYPING_CUSTOM_TAG).top >= bounds(CHOICE_TAG + TYPING_LEVEL_TAG + "bold").bottom, "the note is below the levels")
        // closed, the groups are one plate: joints of 2.2 units, round only at the outer corners
        val group = PLAN_GROUP_TAG + "correct"
        val next = PLAN_GROUP_TAG + "undo"
        val closed = bounds(group)
        assertEquals(px(2.2f), bounds(next).top - closed.bottom, 1.5f, "joint")
        assertColor(wein.stone, image.getPixel(closed.left.toInt() + 5, closed.center.y.toInt()), "closed group")
        assertColor(wein.ground, image.getPixel(closed.left.toInt() + 5, closed.top.toInt() + 5), "outer corner")
        assertColor(wein.stone, image.getPixel(bounds(next).left.toInt() + 5, bounds(next).top.toInt() + 5), "inner corner")

        compose.onNodeWithTag(group).performClick()
        compose.waitForIdle()
        image = capture("settings-block-typing-open")
        val head = bounds(group)
        assertColor(wein.head, image.getPixel(head.left.toInt() + 5, head.center.y.toInt()), "open group")
        val key = AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT
        val row = compose.onNodeWithTag(PLAN_ROW_TAG + key)
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        assertEquals(ToggleableState.On, row.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState))
        val bounds = row.fetchSemanticsNode().boundsInRoot
        // the switch at the end (52 units, 14 from the edge): on, the track is lit, the thumb dark at 25 to 49
        fun inSwitch(image: Bitmap, units: Float) = image.getPixel((bounds.right - px(14f + 52f - units)).toInt(), bounds.center.y.toInt())
        assertColor(wein.lit, inSwitch(image, 8f), "track on")
        assertColor(wein.onLit, inSwitch(image, 28f), "thumb on")
        assertColor(wein.stone, image.getPixel(bounds.left.toInt() + 4, bounds.center.y.toInt()), "row stone")
        row.performClick()
        compose.waitForIdle()
        assertEquals(false, app.prefs().getBoolean(key, true))
        val off = capture("settings-block-typing-off")
        // off: a ring around the stone colour, the small dim thumb at 7 to 23
        assertColor(wein.dim, inSwitch(off, 15f), "thumb off")
        assertColor(wein.stone, inSwitch(off, 40f), "track off")
    }

    @Test fun choosingALevelHandsTheLightOn() {
        typing()
        val gentle = CHOICE_TAG + TYPING_LEVEL_TAG + "gentle"
        val bold = CHOICE_TAG + TYPING_LEVEL_TAG + "bold"
        compose.onNodeWithTag(gentle).performScrollTo().performClick()
        compose.waitForIdle()
        assertEquals(TypingAutocorrect.Level.GENTLE, TypingAutocorrect.current(app.prefs()))
        compose.onNodeWithTag(TYPING_CUSTOM_TAG).assertDoesNotExist()
        val g = bounds(gentle)
        val b = bounds(bold)
        // near the lower edge, clear of the name in the middle
        fun Rect.at(image: Bitmap, across: Float) = image.getPixel((left + width * across).toInt(), bottom.toInt() - px(9f).toInt())
        var image = capture("settings-block-levels")
        assertColor(wein.lit, g.at(image, 0.5f), "the chosen level is lit")
        assertColor(wein.stone, b.at(image, 0.5f), "the other is a stone")
        assertEquals(true, compose.onNodeWithTag(gentle).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))

        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(bold).performTouchInput { down(Offset(40f, height / 2f)); up() }
        compose.mainClock.advanceTimeBy(160)
        image = capture("settings-block-levels-moving")
        assertEquals(TypingAutocorrect.Level.BOLD, TypingAutocorrect.current(app.prefs()))
        assertColor(wein.lit, image.getPixel(b.left.toInt() + 44, b.bottom.toInt() - px(12f).toInt()), "new light at the finger")
        // the old light runs out toward the new choice beside it: still lit at the edge between them, gone at the far one
        assertColor(wein.lit, image.getPixel(g.right.toInt() - 5, g.center.y.toInt()), "old light near the new choice")
        assertColor(wein.stone, image.getPixel(g.left.toInt() + 8, g.center.y.toInt()), "old light gone far from it")
        compose.mainClock.advanceTimeBy(600)
        image = capture("settings-block-levels-done")
        assertColor(wein.stone, image.getPixel(g.right.toInt() - 5, g.center.y.toInt()), "old level a stone again")
        assertColor(wein.lit, b.at(image, 0.8f), "new level lit")
    }

    @Test fun theThumbOfASwitchStretchesOnTheWay() {
        // off (7,7,16,16), halfway out 32 wide, on (25,3,24,24); back over a 32 wide shape too
        assertEquals(16f, switchThumb(0f, true).width)
        assertEquals(32f, switchThumb(0.45f, true).width, 0.01f)
        assertEquals(24f, switchThumb(1f, true).width)
        assertEquals(25f, switchThumb(1f, true).left)
        assertEquals(32f, switchThumb(0.55f, false).width, 0.01f)
        assertEquals(7f, switchThumb(0f, false).left)
        assertTrue(switchThumb(0.2f, true).width > 16f && switchThumb(0.2f, true).width < 32f)
    }

    private fun assertColor(expected: Color, actual: Int, what: String, tolerance: Int = 6) {
        val e = expected.toArgb()
        val d = listOf(16, 8, 0).maxOf { shift -> kotlin.math.abs((e shr shift and 0xFF) - (actual shr shift and 0xFF)) }
        assertTrue(d <= tolerance, "$what: expected ~#%08X, got #%08X".format(e, actual))
    }

    // captureToImage waits for a redraw that never comes in Robolectric (Fallstrick P15)
    private fun capture(name: String?): Bitmap {
        lateinit var bitmap: Bitmap
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
        }
        if (name == null) return bitmap
        val file = File("build/agent-previews/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }
}
