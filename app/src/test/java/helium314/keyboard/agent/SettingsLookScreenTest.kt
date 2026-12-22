// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Intent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import dev.agentkeyboard.core.RgbPattern
import dev.agentkeyboard.core.RgbSettings
import dev.agentkeyboard.core.RgbTapReaction
import dev.agentkeyboard.core.RgbTarget
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.screens.AGENT_RGB_SETTING
import helium314.keyboard.settings.screens.AppearanceScreen
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.LOOK_TILE_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.createAppearanceSettings
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The area page "Aussehen" (stage 38b, in groups since stage 134) on the real preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsLookScreenTest : SettingsPageTest(SettingsArea.LOOK) {
    @Before @After fun noFonts() = listOf(Settings.getCustomFontFile(app), Settings.getCustomEmojiFontFile(app)).forEach { it.delete() }

    private fun tile(look: BlockStyle.Look) = compose.onNodeWithTag(LOOK_TILE_TAG + look.theme)
    private fun text(res: Int) = app.getString(res)

    @Test fun showsTheTextsOfTheConcept() {
        page()
        assertShows("Aussehen", "Wie deine Tastatur aussieht und leuchtet.", "Farbe", "Block · Wein", "Block · Tinte", "Block · Tanne", "Block · Bernstein",
            "RGB-Licht", "Größe und Ränder", "Schrift und Symbole", "Emojis")
        // stage 127: what belonged to the other designs is gone
        listOf("Designs", "+ Neues Design", "Bearbeiten", "Tastenabstand", "Hintergrundbild", "Tag/Nacht automatisch").forEach { assertFalse(shows(it), "still there: $it") }
        open("rgb")
        assertShows("Die Tasten leuchten in Farben", "Muster", "Tempo", "Beim Tippen", "Bilder pro Sekunde", "Muster und Farben genau einstellen", "Was leuchtet, eigene Muster, Verlauf, Import")
        open("size", seldom = true)
        assertShows("Tastaturhöhe", "Hoch, quer und aufgeklappt getrennt", "Rand an den Seiten", "Geteilte Tastatur", "Breite der Lücke")
        open("font", seldom = true)
        assertShows("Schriftgröße", "Text auf der Leertaste", "Leer steht dort die Sprache")
        open("emoji", seldom = true)
        assertShows("Größe", "Eigene Emoji-Schrift", "Emoji-Taste wächst mit", "Emoji-Version", "Welche Emojis angeboten werden")
    }

    @Test fun rowsShowTheRealDefaultValues() {
        page()
        assertSummary("rgb", "Aus"); assertSummary("size", "Höhe 100 %"); assertSummary("font", "100 %")
        open("size", seldom = true)
        listOf(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, Settings.PREF_BOTTOM_ROW_SCALE_PREFIX, Settings.PREF_SPLIT_SPACER_SCALE_PREFIX).forEach { row(it).assert(says("100 %")) }
        row(Settings.PREF_ENABLE_SPLIT_KEYBOARD).assert(says("Aus"))
        // the switch shows the real default (Android 9: navigation bar colour is off by default)
        assertEquals(false, state(Settings.PREF_NAVBAR_COLOR))
        open("font")
        row(Settings.PREF_FONT_SCALE).assert(says("100%"))
        row(SettingsWithoutKey.CUSTOM_FONT).assert(says("Keine"))
    }

    @Test fun rowsFollowChangedPreferencesAndFiles() {
        prefs.edit()
            .putFloat(BlockLooks.HEIGHT_KEY, 0.9f)
            .putFloat(createPrefKeyForBooleanSettings(Settings.PREF_SIDE_PADDING_SCALE_PREFIX, 0, 3), 1.2f)
            .putBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE, true)
            .putFloat(Settings.PREF_FONT_SCALE, 1.2f)
            .putInt(Settings.PREF_EMOJI_MAX_SDK, 30).putString(Settings.PREF_EMOJI_SKIN_TONE, "🏽")
            .putBoolean(Settings.PREF_NAVBAR_COLOR, true)
            .commit()
        Settings.getCustomFontFile(app).apply { parentFile?.mkdirs() }.writeText("font")
        page()
        assertSummary("size", "Höhe 90 %"); assertSummary("font", "120 %"); assertSummary("emoji", "Hautton: 🏽")
        open("size")
        row(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX).assert(says("90 %"))
        row(Settings.PREF_SIDE_PADDING_SCALE_PREFIX).assert(says("120 %"))
        row(Settings.PREF_ENABLE_SPLIT_KEYBOARD).assert(says("Nur quer"))
        assertEquals(true, state(Settings.PREF_NAVBAR_COLOR))
        open("font")
        row(SettingsWithoutKey.CUSTOM_FONT).assert(says("Eigene"))
    }

    /** What the dialog of a size writes is what the keyboard reads and what the row then shows. */
    @Test fun sizesSetInTheirDialogShowInTheRow() {
        prefs.edit().putBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD, true).commit()
        page()
        open("size", seldom = true)
        val sizes = mapOf<String, () -> Float>(
            Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX to { Settings.readHeightScale(prefs, false, false) },
            Settings.PREF_BOTTOM_ROW_SCALE_PREFIX to { Settings.readBottomRowScale(prefs, false, false) },
            Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX to { Settings.readBottomPaddingScale(prefs, false, false) },
            Settings.PREF_SIDE_PADDING_SCALE_PREFIX to { Settings.readSidePaddingScale(prefs, false, false, false) },
            Settings.PREF_SPLIT_SPACER_SCALE_PREFIX to { Settings.readSplitSpacerScale(prefs, false, false) },
        )
        for ((key, read) in sizes) {
            click(key)
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))[0].performSemanticsAction(SemanticsActions.SetProgress) { it(1.3f) }
            compose.waitForIdle()
            compose.onAllNodesWithText(app.getString(android.R.string.ok))[0].performClick()
            compose.waitForIdle()
            assertEquals(1.3f, read(), 0.011f, key)
            row(key).assert(says("${(100 * read()).roundToInt()} %"))
        }
    }

    @Test fun fileOnlyChangesShowAfterResumeAndDelete() {
        page()
        open("font")
        row(SettingsWithoutKey.CUSTOM_FONT).assert(says("Keine"))
        // the file picker pauses the activity; its result writes only a file
        Settings.getCustomFontFile(app).apply { parentFile?.mkdirs() }.writeText("font")
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        row(SettingsWithoutKey.CUSTOM_FONT).assert(says("Eigene"))
        // "Löschen" of the own font changes no preference either
        click(SettingsWithoutKey.CUSTOM_FONT)
        assertTrue(shows(R.string.load))
        compose.onNodeWithText(text(R.string.delete)).performClick()
        compose.waitForIdle()
        assertFalse(Settings.getCustomFontFile(app).exists())
        row(SettingsWithoutKey.CUSTOM_FONT).assert(says("Keine"))
    }

    @Test fun anOwnFontIsChosenWithTheFilePicker() {
        page()
        open("font")
        // no font yet: the file picker opens at once
        click(SettingsWithoutKey.CUSTOM_FONT)
        val started = shadowOf(compose.activity).nextStartedActivityForResult
        assertNotNull(started)
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, started.intent.action)
    }

    @Test fun emojiRowsWaitForWhatTheyNeed() {
        prefs.edit().putInt(Settings.PREF_EMOJI_MAX_SDK, 23).commit()
        page()
        open("emoji", seldom = true)
        assertNeeds(Settings.PREF_EMOJI_SKIN_TONE, "Erst mit einer neueren Emoji-Version")
        assertNeeds(Settings.PREF_EMOJI_KEY_FIT, "Nur mit geänderter Größe")
        prefs.edit().putFloat(Settings.PREF_EMOJI_FONT_SCALE, 1.2f).putInt(Settings.PREF_EMOJI_MAX_SDK, 30).commit()
        compose.waitForIdle()
        assertUsable(Settings.PREF_EMOJI_SKIN_TONE)
        assertSwitches("emoji", mapOf(Settings.PREF_EMOJI_KEY_FIT to Defaults.PREF_EMOJI_KEY_FIT), seldom = true)
        slide(Settings.PREF_EMOJI_FONT_SCALE, 1f)
        assertFalse(prefs.contains(Settings.PREF_EMOJI_FONT_SCALE))
        assertNeeds(Settings.PREF_EMOJI_KEY_FIT, "Nur mit geänderter Größe")
    }

    /** The version of the emojis goes by the Android version that brought them; "Standard" asks the device again. */
    @Test fun theEmojiVersionKeepsItsDialogWithTheDefaultOfTheDevice() {
        prefs.edit().putInt(Settings.PREF_EMOJI_MAX_SDK, 34).commit()
        page()
        open("emoji", seldom = true)
        row(Settings.PREF_EMOJI_MAX_SDK).assert(says("Android 14"))
        click(Settings.PREF_EMOJI_MAX_SDK)
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress) and hasAnyAncestor(isDialog())).performSemanticsAction(SemanticsActions.SetProgress) { it(30f) }
        compose.waitForIdle()
        compose.onNodeWithText(text(android.R.string.ok)).performClick()
        compose.waitForIdle()
        assertEquals(30, prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0))
        row(Settings.PREF_EMOJI_MAX_SDK).assert(says("Android 11"))
        click(Settings.PREF_EMOJI_MAX_SDK)
        compose.onNodeWithText(text(R.string.button_default)).performClick()
        compose.waitForIdle()
        // "Standard" removes the key; SupportedEmojis.load then determines the level of the device again
        // and stores it: at least the Android version of the device (here API 28)
        assertTrue(prefs.contains(Settings.PREF_EMOJI_MAX_SDK))
        assertTrue(prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0) >= android.os.Build.VERSION.SDK_INT)
        assertFalse(shows(R.string.button_default), "the dialog is closed")
    }

    @Test fun theLightChangesOnlyWhatIsChosen() {
        RgbLighting.write(prefs, RgbSettings(pattern = RgbPattern.TOPO, fps = 60))
        page()
        open("rgb")
        val needs = "Nur mit RGB-Licht"
        listOf("rgb_pattern", "rgb_period", "rgb_colors", "rgb_tap", "rgb_fps").forEach { assertNeeds(it, needs) }
        row("rgb_on").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        click("rgb_on")
        assertEquals(RgbSettings(enabled = true, pattern = RgbPattern.TOPO, fps = 60), RgbLighting.read(prefs))
        assertEquals(true, state("rgb_on"))
        assertSummary("rgb", "Höhenlinien")
        row("rgb_pattern").assertIsEnabled().assert(says("Höhenlinien"))
        row("rgb_fps").assert(says("60, flüssiger"))
        choose("rgb_fps", "30, spart Akku")
        assertEquals(RgbSettings(enabled = true, pattern = RgbPattern.TOPO, fps = 30), RgbLighting.read(prefs))
        choose("rgb_pattern", text(R.string.agent_rgb_pattern_circle))
        assertEquals(RgbSettings(enabled = true, pattern = RgbPattern.CIRCLE, fps = 30), RgbLighting.read(prefs))
        choose("rgb_tap", "Ring breitet sich aus")
        assertEquals(RgbTapReaction.RIPPLE, RgbLighting.read(prefs).tapReaction)
        slide("rgb_period", 6f)
        assertEquals(6000, RgbLighting.read(prefs).lookFor(RgbTarget.KEYS).periodMs)
        val rainbow = RgbLighting.read(prefs).lookFor(RgbTarget.KEYS).rainbow
        choose("rgb_colors", text(if (rainbow) R.string.agent_rgb_palette_own else R.string.agent_rgb_palette_rainbow))
        assertEquals(!rainbow, RgbLighting.read(prefs).lookFor(RgbTarget.KEYS).rainbow)
        // and off again: nothing but "enabled" changes
        val on = RgbLighting.read(prefs)
        click("rgb_on")
        assertEquals(on.copy(enabled = false), RgbLighting.read(prefs))
        assertSummary("rgb", "Aus")
    }

    /** With a pattern of its own per part these rows cannot say which part they mean; the RGB page can. */
    @Test fun withALookPerPartTheRowsLeaveItToTheRgbPage() {
        RgbLighting.write(prefs, RgbSettings(enabled = true, separate = true))
        page()
        open("rgb")
        listOf("rgb_pattern", "rgb_period", "rgb_colors").forEach { assertNeeds(it, "Jeder Teil hat gerade sein eigenes Muster") }
        listOf("rgb_tap", "rgb_fps").forEach(::assertUsable)
        click(AGENT_RGB_SETTING)
        assertEquals(listOf(SettingsDestination.AgentRgb), routes)
    }

    /** Stage 127: the four Block looks are the only designs, and choosing one changes nothing but the colours. */
    @Test fun aLookChangesOnlyTheColours() {
        FlatPreset(app, BlockStyle.Look.WEIN.theme).apply()
        prefs.edit().putBoolean(Settings.PREF_SHOW_NUMBER_ROW, false).putFloat(BlockLooks.HEIGHT_KEY, 0.9f).commit()
        val before = prefs.all.toMap()
        page()
        assertEquals(BlockStyle.Look.entries.size, compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).fetchSemanticsNodes().size)
        val colours = setOf(Settings.PREF_THEME_COLORS, Settings.PREF_THEME_COLORS_NIGHT)
        for (look in BlockStyle.Look.entries.reversed()) {
            tile(look).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).performClick()
            compose.waitForIdle()
            BlockStyle.Look.entries.forEach { if (it == look) tile(it).assertIsSelected() else tile(it).assertIsNotSelected() }
            colours.forEach { assertEquals(look.theme, prefs.getString(it, null), it) }
        }
        // App.onCreate writes emoji_max_sdk from a background coroutine at an unknown moment
        val background = Settings.PREF_EMOJI_MAX_SDK
        assertEquals(before - colours - background, prefs.all - colours - background)
    }

    /** What the Block looks replace has no row on the old page either, and so none in the search, which uses the same list. */
    @Test fun theOldPageAndTheSearchDoNotOfferTheOtherDesigns() {
        val keys = createAppearanceSettings(app).map { it.key }
        listOf(Settings.PREF_THEME_STYLE, Settings.PREF_ICON_STYLE, Settings.PREF_THEME_COLORS, Settings.PREF_THEME_COLORS_NIGHT,
            Settings.PREF_THEME_DAY_NIGHT, Settings.PREF_THEME_KEY_BORDERS, Settings.PREF_KEY_GAP_SCALE_PREFIX).forEach { assertFalse(it in keys, it) }
        listOf(Settings.PREF_NAVBAR_COLOR, Settings.PREF_FONT_SCALE, Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX,
            Settings.PREF_BOTTOM_ROW_SCALE_PREFIX, Settings.PREF_SPACE_BAR_TEXT).forEach { assertTrue(it in keys, it) }
        initPreview(app)
        compose.setContent { Theme(dark = true) { AppearanceScreen(onClickBack = {}) } }
        compose.waitForIdle()
        listOf(R.string.theme_style, R.string.icon_style, R.string.theme_colors, R.string.key_borders, R.string.day_night_mode,
            R.string.prefs_key_gap_scale, R.string.customize_background_image).forEach { assertFalse(shows(it), text(it)) }
        assertTrue(shows(R.string.theme_navbar))
    }

    @Test fun sizesPerOrientationOpenTheExistingDialog() {
        page()
        open("size")
        // keyboard height: HeliBoard's scale dialog with the dimensions
        click(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX)
        assertTrue(shows(R.string.landscape), "scale dialog")
        assertTrue(shows(R.string.button_default))
        compose.onNodeWithText(text(android.R.string.cancel)).performClick()
        compose.waitForIdle()
        click(Settings.PREF_SIDE_PADDING_SCALE_PREFIX)
        assertTrue(shows(R.string.split), "side padding dialog has the split dimension")
    }

    @Test fun theTextOfTheSpaceBarIsTypedIntoADialog() {
        page()
        open("font")
        click(Settings.PREF_SPACE_BAR_TEXT)
        compose.onNode(hasSetTextAction()).performTextReplacement("SecondHand")
        compose.onNodeWithText(text(android.R.string.ok)).performClick()
        compose.waitForIdle()
        assertEquals("SecondHand", prefs.getString(Settings.PREF_SPACE_BAR_TEXT, null))
        row(Settings.PREF_SPACE_BAR_TEXT).assert(says("SecondHand"))
    }

    @Test fun oneChoiceForBothSplitSwitches() {
        fun stored() = prefs.getBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD, false) to prefs.getBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE, false)
        page()
        open("size", seldom = true)
        assertNeeds(Settings.PREF_SPLIT_SPACER_SCALE_PREFIX, "Nur bei geteilter Tastatur")
        for ((name, value) in listOf("Nur quer" to (false to true), "Nur hochkant" to (true to false), "Immer" to (true to true))) {
            choose(Settings.PREF_ENABLE_SPLIT_KEYBOARD, name)
            assertEquals(value, stored(), name)
            row(Settings.PREF_ENABLE_SPLIT_KEYBOARD).assert(says(name))
            // with a split mode on, the gap can be set, as on the old page
            assertUsable(Settings.PREF_SPLIT_SPACER_SCALE_PREFIX)
        }
        choose(Settings.PREF_ENABLE_SPLIT_KEYBOARD, "Aus")
        assertEquals(false to false, stored())
        assertNeeds(Settings.PREF_SPLIT_SPACER_SCALE_PREFIX, "Nur bei geteilter Tastatur")
    }

    @Test fun theHintSizeNeedsTheHints() {
        prefs.edit().putBoolean(Settings.PREF_SHOW_HINTS, false).commit()
        page()
        open("font")
        assertNeeds(Settings.PREF_HINT_FONT_SCALE, "Nur, wenn die Tasten Hinweise zeigen")
        slide(Settings.PREF_FONT_SCALE, 1.2f)
        assertEquals(1.2f, prefs.getFloat(Settings.PREF_FONT_SCALE, 0f), 0.01f)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun eachLookShowsItsOwnColours() {
        FlatPreset(app, BlockStyle.Look.TINTE.theme).apply()
        page()
        val image = capture("settings-area_look-tinte")
        assertClose(BlockSettingsLook.of(BlockStyle.Look.TINTE).ground.toArgb(), image.getPixel(2, 2), 0) // the page follows the look that is set
        for (look in BlockStyle.Look.entries) {
            val at = tile(look).fetchSemanticsNode().boundsInRoot
            val colours = BlockSettingsLook.of(look)
            val expected = if (look == BlockStyle.Look.TINTE) colours.lit else colours.head
            assertClose(expected.toArgb(), image.getPixel(at.left.toInt() + 10, at.center.y.toInt()), 3)
        }
    }
}
