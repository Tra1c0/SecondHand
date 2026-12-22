// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.Manifest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import helium314.keyboard.agent.commands.EmojiMixCommand
import helium314.keyboard.latin.R
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.screens.BAR_MODE_TAG
import helium314.keyboard.settings.screens.BarModes
import helium314.keyboard.settings.screens.CHOICE_TAG
import helium314.keyboard.settings.screens.SettingsArea
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The area page "Leiste & Befehle" (stage 38f, in groups since stage 134) on the real preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsBarAreaTest : SettingsPageTest(SettingsArea.BAR) {
    @After fun commandsAsBefore() = KeyboardCommands.load(app)

    private fun mode(mode: ToolbarMode) = compose.onNodeWithTag(CHOICE_TAG + BAR_MODE_TAG + mode.name)
    private fun chooseMode(mode: ToolbarMode) = press(CHOICE_TAG + BAR_MODE_TAG + mode.name)
    private fun write(mode: ToolbarMode) { prefs.edit().putString(Settings.PREF_TOOLBAR_MODE, mode.name).commit(); compose.waitForIdle() }

    @Test fun modeMappingReadsAndWritesTheRealPreference() {
        // HeliBoard's default is EXPANDABLE = tools and words
        assertEquals(0, BarModes.current(prefs))
        listOf(ToolbarMode.EXPANDABLE, ToolbarMode.SUGGESTION_STRIP, ToolbarMode.TOOLBAR_KEYS, ToolbarMode.HIDDEN).forEachIndexed { i, mode ->
            BarModes.apply(prefs, i)
            assertEquals(mode, Settings.readToolbarMode(prefs))
            assertEquals(i, BarModes.current(prefs))
        }
        // every mode of HeliBoard has a segment, so none can be set and then not be chosen again
        assertEquals(ToolbarMode.entries.toSet(), BarModes.modes.toSet())
    }

    @Test fun segmentsWriteTheModeAndTheModeSelectsTheSegment() {
        page()
        assertSummary("bar", "Werkzeuge und Wörter")
        open("bar")
        val modes = BarModes.modes
        modes.forEach { mode(it).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)) }
        mode(ToolbarMode.EXPANDABLE).assertIsSelected()
        for ((mode, hint) in listOf(ToolbarMode.SUGGESTION_STRIP to "Drei Wörter, keine Werkzeuge", ToolbarMode.TOOLBAR_KEYS to "Werkzeuge, keine Wörter",
            ToolbarMode.HIDDEN to "Mehr Platz für den Text",
            ToolbarMode.EXPANDABLE to "Werkzeuge links, Wörter rechts")) {
            chooseMode(mode)
            assertEquals(mode.name, prefs.getString(Settings.PREF_TOOLBAR_MODE, null))
            modes.forEach { if (it == mode) mode(it).assertIsSelected() else mode(it).assertIsNotSelected() }
            row(Settings.PREF_TOOLBAR_MODE).assert(says(hint, substring = true))
        }
    }

    @Test fun theToolsAloneCanBeChosenAndLeft() {
        write(ToolbarMode.TOOLBAR_KEYS)
        page()
        assertSummary("bar", "Nur Werkzeuge")
        open("bar")
        mode(ToolbarMode.TOOLBAR_KEYS).assertIsSelected()
        assertShows("Werkzeuge, keine Wörter")
        chooseMode(ToolbarMode.HIDDEN)
        assertEquals(ToolbarMode.HIDDEN, Settings.readToolbarMode(prefs))
        assertSummary("bar", "Nichts")
        chooseMode(ToolbarMode.TOOLBAR_KEYS)
        assertEquals(ToolbarMode.TOOLBAR_KEYS, Settings.readToolbarMode(prefs))
        assertSummary("bar", "Nur Werkzeuge")
    }

    @Test fun theCommandsHaveASwitchASignAndAPageOfTheirOwn() {
        // values written elsewhere show here
        KeyboardCommands.setCommandEnabled(app, "mix", false)
        page()
        assertSummary("commands", "An, mit @")
        open("commands")
        assertEquals(true, state("commands_on"))
        assertEquals(23, KeyboardCommands.registry.size) // the twenty of the first mockup and the three areas of stage 52
        row(SettingsDestination.AgentCommands).assert(says("22 von 23"))
        choose("commands_prefix", "#")
        assertEquals('#', KeyboardCommands.prefix(app))
        row("commands_prefix").assert(says("#"))
        assertSummary("commands", "An, mit #")
        choose("commands_prefix", "@")
        assertEquals('@', KeyboardCommands.prefix(app))

        // the switch: off, sign and list have nothing to do; which commands are on stays
        click("commands_on")
        assertFalse(KeyboardCommands.isEnabled(app))
        assertEquals(false, state("commands_on"))
        assertSummary("commands", "Aus")
        assertNeeds("commands_prefix", "Nur mit Befehlen"); assertNeeds(SettingsDestination.AgentCommands, "Nur mit Befehlen")
        assertUsable(SettingsDestination.AgentSnippets)
        assertTrue(KeyboardCommands.isCommandEnabled(app, "math"))
        open("mine")
        assertNeeds(EmojiMixCommand.STRIP_PREFERENCE, "Nur mit Befehlen")
        open("commands")
        click("commands_on")
        assertTrue(KeyboardCommands.isEnabled(app))
        assertUsable("commands_prefix")
        // all twenty commands of the first mockup, in its order, then the three areas of stage 52 (unified command system)
        assertEquals(listOf("math", "contact", "url", "such", "zeichen", "emoji", "conv", "snip", "clip", "wf", "ki", "datum", "termin",
            "ort", "qr", "translate", "wecker", "timer", "lang", "mix", "guard", "mem", "group"), KeyboardCommands.registry.map { it.name })
    }

    @Test fun theContactPermissionIsAskedForInItsRow() {
        shadowOf(app).denyPermissions(Manifest.permission.READ_CONTACTS)
        page()
        open("commands")
        row("commands_contacts").assert(says("Kontakte")).assert(says("Erlauben"))
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        click("commands_contacts")
        row("commands_contacts").assert(says("Erlaubt"))
    }

    @Test fun switchesWriteTheirPreferences() {
        prefs.edit().putBoolean(AgentPreferences.FIXED_BAR, true).commit()
        page()
        assertSwitches("bar", mapOf(AgentPreferences.FIXED_BAR to true, Settings.PREF_AUTO_SHOW_TOOLBAR to Defaults.PREF_AUTO_SHOW_TOOLBAR,
            Settings.PREF_AUTO_HIDE_TOOLBAR to Defaults.PREF_AUTO_HIDE_TOOLBAR,
            Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE to Defaults.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE,
            Settings.PREF_VARIABLE_TOOLBAR_DIRECTION to Defaults.PREF_VARIABLE_TOOLBAR_DIRECTION), seldom = true)
        click(AgentPreferences.FIXED_BAR)
        assertSwitches("bar", mapOf(Settings.PREF_QUICK_PIN_TOOLBAR_KEYS to Defaults.PREF_QUICK_PIN_TOOLBAR_KEYS), seldom = true)
        chooseMode(ToolbarMode.HIDDEN)
        assertSwitches("bar", mapOf(Settings.PREF_TOOLBAR_HIDING_GLOBAL to Defaults.PREF_TOOLBAR_HIDING_GLOBAL), seldom = true)
        chooseMode(ToolbarMode.EXPANDABLE)
        assertSwitches("clipboard", mapOf(Settings.PREF_ENABLE_CLIPBOARD_HISTORY to Defaults.PREF_ENABLE_CLIPBOARD_HISTORY,
            Settings.PREF_SUGGEST_CLIPBOARD_CONTENT to Defaults.PREF_SUGGEST_CLIPBOARD_CONTENT, AgentPreferences.SMART_PASTE to true, // stage 40
            AgentPreferences.SELECTION_CHIPS to true, // stage 82
            AgentPreferences.CLIPBOARD_TOOLBAR to AgentPreferences.CLIPBOARD_TOOLBAR_DEFAULT), seldom = true)
        prefs.edit().putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, true).commit()
        compose.waitForIdle()
        assertSwitches("clipboard", mapOf(Settings.PREF_CLIPBOARD_USE_FILES to Defaults.PREF_CLIPBOARD_USE_FILES,
            Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST to Defaults.PREF_CLIPBOARD_HISTORY_PINNED_FIRST), seldom = true)
        assertSwitches("mine", mapOf(AgentPreferences.FIELD_SUGGESTIONS to true, EmojiMixCommand.STRIP_PREFERENCE to true))
    }

    /** The switch asks for the access to the pictures; as long as that is missing its row says so. */
    @Test fun screenshotsNeedTheAccessToThePictures() {
        shadowOf(app).denyPermissions(ScreenshotChip.permission())
        page()
        open("clipboard")
        assertEquals(false, state(AgentPreferences.SCREENSHOT_CHIP))
        assertFalse(hasRow("screenshot_access"))
        click(AgentPreferences.SCREENSHOT_CHIP)
        assertTrue(ScreenshotChip.isEnabled(app))
        row("screenshot_access").assert(says("Zugriff auf Fotos")).assert(says("Erlauben"))
        click(AgentPreferences.SCREENSHOT_CHIP)
        assertFalse(ScreenshotChip.isEnabled(app))
        assertFalse(hasRow("screenshot_access"))
        shadowOf(app).grantPermissions(ScreenshotChip.permission())
        click(AgentPreferences.SCREENSHOT_CHIP)
        assertTrue(ScreenshotChip.isEnabled(app))
        assertFalse(hasRow("screenshot_access"), "with the access there is nothing to ask for")
    }

    @Test fun dependentRowsAreLockedLikeOnTheOldPages() {
        write(ToolbarMode.HIDDEN)
        prefs.edit().putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, false).commit()
        page()
        open("bar", seldom = true)
        // the old toolbar page shows auto-show only for EXPANDABLE and swipe-to-hide not when hidden
        val both = "Nur, wenn die Leiste Werkzeuge und Wörter zeigt"
        listOf(AgentPreferences.FIXED_BAR, Settings.PREF_AUTO_SHOW_TOOLBAR, Settings.PREF_AUTO_HIDE_TOOLBAR, Settings.PREF_QUICK_PIN_TOOLBAR_KEYS).forEach { assertNeeds(it, both) }
        listOf(AgentPreferences.BAR_TOOLS, Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE, Settings.PREF_VARIABLE_TOOLBAR_DIRECTION).forEach { assertNeeds(it, "Nur mit Leiste") }
        assertUsable(Settings.PREF_TOOLBAR_HIDING_GLOBAL)
        chooseMode(ToolbarMode.SUGGESTION_STRIP)
        assertNeeds(Settings.PREF_AUTO_SHOW_TOOLBAR, both)
        assertNeeds(Settings.PREF_TOOLBAR_HIDING_GLOBAL, "Nur, wenn die Leiste nichts zeigt")
        assertUsable(Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE)
        chooseMode(ToolbarMode.EXPANDABLE)
        assertUsable(Settings.PREF_AUTO_SHOW_TOOLBAR)
        assertNeeds(Settings.PREF_QUICK_PIN_TOOLBAR_KEYS, "Nur ohne feste Leiste")
        // the options page shows retention and files only with the history
        open("clipboard", seldom = true)
        assertSummary("clipboard", "Kein Verlauf")
        listOf(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, Settings.PREF_CLIPBOARD_USE_FILES, Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT, Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST)
            .forEach { assertNeeds(it, "Nur mit Verlauf") }
        click(Settings.PREF_ENABLE_CLIPBOARD_HISTORY)
        listOf(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, Settings.PREF_CLIPBOARD_USE_FILES).forEach(::assertUsable)
        if (state(Settings.PREF_CLIPBOARD_USE_FILES) == true) click(Settings.PREF_CLIPBOARD_USE_FILES)
        assertNeeds(Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT, "Nur mit Bildern und Dateien")
        // stage 40: without the suggestion of what was copied, smart paste still works in the history, and says so
        if (state(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT) == true) click(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT)
        row(AgentPreferences.SMART_PASTE).assert(says(app.getString(R.string.plan_smart_paste_history)))
    }

    @Test fun theToolsAreOneListWithTheFixedBarAndTwoWithoutIt() {
        page()
        open("bar")
        fun tools() = row(AgentPreferences.BAR_TOOLS)
        tools().assert(says("Werkzeuge")).assert(says("Auswählen und sortieren"))
        assertFalse(hasRow(Settings.PREF_PINNED_TOOLBAR_KEYS))
        click(AgentPreferences.FIXED_BAR)
        // HeliBoard's own lists: the tools and the pinned ones
        tools().assert(says("Werkzeuge"))
        row(Settings.PREF_PINNED_TOOLBAR_KEYS).assert(says("Angeheftete Werkzeuge"))
        chooseMode(ToolbarMode.SUGGESTION_STRIP)
        tools().assert(says("Angeheftete Werkzeuge"))
        assertFalse(hasRow(Settings.PREF_PINNED_TOOLBAR_KEYS))
        chooseMode(ToolbarMode.EXPANDABLE)
        click(AgentPreferences.FIXED_BAR)
        click(AgentPreferences.BAR_TOOLS)
        // the list of the tools opens as it did on the old page
        assertTrue(shows(android.R.string.cancel))
    }

    /** A shorter time deletes clips, a smaller limit files: both are set in a dialog, and nothing happens before its OK. */
    @Test fun theRetentionAndTheFileSizeAskBeforeTheyDelete() {
        prefs.edit().putInt(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, 60).putBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, true).commit()
        page()
        assertSummary("clipboard", "Verlauf: 60 min")
        open("clipboard")
        row(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME).assert(says("60 min"))
        val dao = ClipboardDao.getInstance(app)!!
        dao.clear()
        dao.addClip(System.currentTimeMillis() - 40 * 60_000L, false, "forty minutes old")
        val sliders = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        fun press(id: Int) { compose.onAllNodesWithText(app.getString(id))[0].performClick(); compose.waitForIdle() }
        fun move(value: Float) { sliders[0].performSemanticsAction(SemanticsActions.SetProgress) { it(value) }; compose.waitForIdle() }

        assertTrue(sliders.fetchSemanticsNodes().isEmpty(), "no slider that a finger could brush")
        click(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME)
        move(30f)
        assertEquals(60, prefs.getInt(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, 0))
        assertEquals(1, dao.count())
        press(android.R.string.cancel)
        assertEquals(60, prefs.getInt(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, 0))
        assertEquals(1, dao.count())
        click(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME)
        move(30f)
        press(android.R.string.ok)
        assertEquals(30, prefs.getInt(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME, 0))
        assertEquals(0, dao.count())
        click(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME)
        press(R.string.button_default)
        assertFalse(prefs.contains(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME))
        row(Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME).assert(says("${Defaults.PREF_CLIPBOARD_HISTORY_RETENTION_TIME} min"))

        prefs.edit().putBoolean(Settings.PREF_CLIPBOARD_USE_FILES, true).commit()
        open("clipboard", seldom = true)
        assertTrue(sliders.fetchSemanticsNodes().isEmpty(), "no slider that a finger could brush")
        click(Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT)
        move(5f)
        assertFalse(prefs.contains(Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT))
        press(android.R.string.ok)
        assertEquals(5, prefs.getInt(Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT, 0))
    }

    @Test fun rowsOpenTheirPages() {
        page()
        open("commands")
        click(SettingsDestination.AgentCommands); click(SettingsDestination.AgentSnippets)
        open("mine")
        click(SettingsDestination.AgentMyData); click(SettingsDestination.AgentPrompts)
        assertEquals(listOf(SettingsDestination.AgentCommands, SettingsDestination.AgentSnippets, SettingsDestination.AgentMyData, SettingsDestination.AgentPrompts), routes)
    }

    @Test fun showsTheTextsOfTheConcept() {
        page()
        assertShows("Leiste & Befehle", "Die Leiste über den Tasten und was du dort mit @ aufrufst.", "Leiste", "Befehle", "Zwischenablage", "Eigenes", "Daten, Texte, Emojis")
        open("bar", seldom = true)
        assertShows("Zeigen", "Beides", "Nur Wörter", "Nichts", "Nach unten wischen blendet sie aus", "Richtung folgt der Sprache")
        open("commands")
        assertShows("Tippe das Zeichen und den Namen, zum Beispiel @termin", "Zeichen", "Welche Befehle")
        open("clipboard", seldom = true)
        assertShows("Auch Bilder und Dateien", "Screenshots anbieten", "Die Tastatur kopiert nur, senden tust du selbst", "Höchstgröße für Dateien", "Angeheftete zuerst",
            "Eigene Leiste", "Werkzeuge über dem Verlauf", "Werkzeuge im Verlauf")
    }
}
