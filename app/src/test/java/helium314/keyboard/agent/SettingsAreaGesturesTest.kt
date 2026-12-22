// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.os.Vibrator
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.screens.AGENT_SYMBOLS_ENTRY
import helium314.keyboard.settings.screens.CHOICE_TAG
import helium314.keyboard.settings.screens.FAN_PLACE_TAG
import helium314.keyboard.settings.screens.FAN_TAG
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.SHEET_CHOICE_TAG
import helium314.keyboard.settings.screens.SHEET_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.swipeChoice
import helium314.keyboard.settings.screens.writeSwipeChoice
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The area page "Gesten & Gefühl" (stage 38e, in groups since stage 134) on the real preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsAreaGesturesTest : SettingsPageTest(SettingsArea.GESTURES) {
    private val hadLib = JniUtils.sHaveGestureLib

    @Before fun noSymbols() { SymbolDrawing.saveOwnSymbols(app, emptyList()) }

    @After fun resetLibAndZones() {
        JniUtils.sHaveGestureLib = hadLib
        TouchModel.enabled = false
        TouchModel.dynamic = false
        TouchModel.clear(app)
    }

    private fun place(g: SpaceGesture) = compose.onNodeWithTag(FAN_PLACE_TAG + g.name)
    private fun swipe(tag: String) = compose.onNodeWithTag(CHOICE_TAG + tag)

    /** Stage 133: a look without the rail (Block is the default): a swipe has a direction as before. */
    private fun withoutRail() = prefs.edit().putString(Settings.PREF_THEME_STYLE, KeyboardTheme.STYLE_MATERIAL).commit()

    @Test fun showsTheTextsOfTheConcept() {
        page()
        assertShows("Gesten & Gefühl", "Wischen, Malen und was du dabei spürst und hörst.", "Leertaste und Löschtaste", "Über die Buchstaben wischen",
            "Vibration und Ton", "Trefferzonen", "Fest")
        open("space", seldom = true)
        assertShows("Schiene beim Wischen", "Die Taste fährt aus, der Finger führt den Cursor", "Fächer beim Halten", "Doppeltipp",
            "Ein einzelner Tipp schreibt immer ein Leerzeichen", "Löschen durch Wischen", "Halt an Wortgrenzen", "Wörter auf der Schiene",
            "Als Balken rund um den Cursor, ohne Text", "Tempo des Touchpads", "Am Rand des Touchpads weiterlaufen", "Weg bis zum Sprachwechsel")
        open("letters", seldom = true)
        assertShows("Was Wischen tut", "Eigene Symbole", "Dreimal malen, Text wählen", "Kalibrieren", "Jedes Symbol zweimal malen",
            "Aus Korrekturen lernen", "Merkt sich, wie du malst", "Wie lange die Spur bleibt")
        open("feel")
        assertShows("Ton", "Lautstärke")
        open("zones", seldom = true)
        assertShows("Anpassen", "Lernt, wo dein Daumen landet", "Kalibrieren", "Einen kurzen Text abtippen", "An Szenen anpassen",
            "Zurücksetzen", "Noch nichts gelernt")
        click(AgentPreferences.ADAPT_TOUCH)
        assertShows("Im Liegen, unterwegs, je nach Tageszeit")
    }

    /** Stage 133: in the Block look the actions stand in the fan of a hold and swiping is the rail. */
    @Test fun inTheBlockLookTheActionsStandInTheFan() {
        for (g in SpaceGesture.entries) SpaceGestures.write(prefs, g, SpaceAction.NONE)
        SpaceGestures.write(prefs, SpaceGesture.HOLD, SpaceAction.CLIPBOARD)
        page()
        assertSummary("space", "Schiene ohne Fächer")
        open("space")
        assertTrue(shows("Wischen tut nichts", substring = true))
        val names = mapOf(SpaceGesture.SWIPE_LEFT to "Links", SpaceGesture.SWIPE_DOWN to "Links oben", SpaceGesture.SWIPE_UP to "Oben",
            SpaceGesture.HOLD to "Rechts oben", SpaceGesture.SWIPE_RIGHT to "Rechts")
        for ((g, name) in names) {
            place(g).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            if (g != SpaceGesture.HOLD) place(g).assert(hasText("$name frei"))
        }
        place(SpaceGesture.HOLD).assert(hasContentDescription("Rechts oben: Zwischenablage"))
        // the places stand as in the fan: from left to right, the top one highest
        val at = names.keys.map { place(it).fetchSemanticsNode().boundsInRoot }
        assertEquals(at.map { it.center.x }.sorted(), at.map { it.center.x })
        assertEquals(at.minOf { it.top }, at[2].top)
        val field = node(FAN_TAG).fetchSemanticsNode().boundsInRoot
        at.forEach { assertTrue(it.left >= field.left - 1 && it.right <= field.right + 1 && it.top >= field.top - 1 && it.bottom <= field.bottom + 1, "$it in $field") }
        for (i in 1 until at.size) assertFalse(at[i - 1].overlaps(at[i]), "places $i")

        // a tap on a place opens its list, the page reads the settings again
        press(FAN_PLACE_TAG + SpaceGesture.SWIPE_UP.name)
        assertEquals(1, compose.onAllNodesWithText("Oben").fetchSemanticsNodes().size, "the title of the sheet")
        press(SHEET_CHOICE_TAG + "Alles auswählen")
        assertEquals(SpaceAction.SELECT_ALL, SpaceGestures.read(prefs)[SpaceGesture.SWIPE_UP])
        place(SpaceGesture.SWIPE_UP).assert(hasContentDescription("Oben: Alles auswählen"))
        assertSummary("space", "Schiene und Fächer")
        assertTrue(shows("Halten öffnet den Fächer", substring = true))
    }

    @Test fun theWordsOfTheRailAreASwitchAndNeedTheRail() {
        page()
        open("space", seldom = true)
        assertEquals(true, state(AgentPreferences.SWIPE_WORDS))
        click(AgentPreferences.SWIPE_WORDS)
        assertFalse(prefs.getBoolean(AgentPreferences.SWIPE_WORDS, true))
        assertEquals(false, state(AgentPreferences.SWIPE_WORDS))
        // without the trackpad there is no rail either: the same five places are the ways of a swipe
        assertEquals(true, state(AgentPreferences.CURSOR_TRACKPAD))
        click(AgentPreferences.CURSOR_TRACKPAD)
        assertFalse(CursorTrackVerdict.trackpadOn(prefs))
        assertNeeds(AgentPreferences.SWIPE_WORDS, "Nur mit „Schiene beim Wischen“")
        assertNeeds(AgentPreferences.CURSOR_MAGNETISM, "Nur mit „Schiene beim Wischen“")
        assertSummary("space", "Ohne Schiene")
        assertTrue(shows(R.string.plan_space_ways))
        assertFalse(shows("Fächer beim Halten"))
        // and the delete key has no steps to pull up to
        assertFalse(shows(R.string.plan_delete_swipe_about))
    }

    @Test fun withoutTheRailThePlacesAreTheWaysOfASwipe() {
        withoutRail()
        SpaceGestures.write(prefs, SpaceGesture.SWIPE_LEFT, SpaceAction.UNDO)
        SpaceGestures.write(prefs, SpaceGesture.SWIPE_UP, SpaceAction.COMMAND_LIST)
        SpaceGestures.write(prefs, SpaceGesture.SWIPE_DOWN, SpaceAction.HIDE_KEYBOARD)
        SpaceGestures.write(prefs, SpaceGesture.HOLD, SpaceAction.ACTION_WHEEL)
        page()
        open("space")
        // the switch says that this look has the trackpad without the rail
        row(AgentPreferences.CURSOR_TRACKPAD).assert(says(app.getString(R.string.agent_gestures_trackpad_summary)))
        fun said(g: SpaceGesture, text: String) = place(g).assert(hasContentDescription(text))
        said(SpaceGesture.SWIPE_LEFT, "← Wischen: Rückgängig")
        said(SpaceGesture.SWIPE_UP, "↑ Wischen: Befehlsliste (tippt das Präfix)")
        said(SpaceGesture.SWIPE_DOWN, "↓ Wischen: Tastatur ausblenden")
        said(SpaceGesture.HOLD, "Halten: Aktionsrad")
        // without an own value: what the older settings do (HeliBoard's horizontal swipe moves the cursor)
        assertEquals(SpaceAction.MOVE_CURSOR, SpaceGestures.resolve(prefs, SpaceGesture.SWIPE_RIGHT))
        said(SpaceGesture.SWIPE_RIGHT, "→ Wischen: Cursor bewegen")
        place(SpaceGesture.SWIPE_RIGHT).assert(hasText("Cursor bewegen"))

        // the list: title, choices, the current one selected
        press(FAN_PLACE_TAG + SpaceGesture.SWIPE_LEFT.name)
        node(SHEET_TAG).assertExists()
        node(SHEET_CHOICE_TAG + "Rückgängig").assertIsSelected()
        node(SHEET_CHOICE_TAG + "Wiederholen").assertIsNotSelected()
        press(SHEET_CHOICE_TAG + "Wiederholen")
        assertEquals(SpaceAction.REDO, SpaceGestures.stored(prefs, SpaceGesture.SWIPE_LEFT))
        node(SHEET_TAG).assertDoesNotExist()
        said(SpaceGesture.SWIPE_LEFT, "← Wischen: Wiederholen")

        // "Standard" removes the own value, the gesture follows the older settings again
        press(FAN_PLACE_TAG + SpaceGesture.HOLD.name)
        press(SHEET_CHOICE_TAG + "default")
        assertNull(SpaceGestures.stored(prefs, SpaceGesture.HOLD))
        said(SpaceGesture.HOLD, "Halten: Tastatur auswählen")
        assertEquals(SpaceAction.SWITCH_INPUT_METHOD, SpaceGestures.resolve(prefs, SpaceGesture.HOLD))
    }

    @Test fun theDoubleTapIsARowOfItsOwn() {
        page()
        open("space")
        // without an action HeliBoard's double space types a period
        row(SpaceGesture.DOUBLE_TAP.key).assert(says("Punkt und Leerzeichen"))
        click(SpaceGesture.DOUBLE_TAP.key)
        compose.onAllNodesWithTag(SHEET_CHOICE_TAG + "Cursor bewegen").fetchSemanticsNodes().let { assertEquals(0, it.size, "no cursor movement on a tap") }
        press(SHEET_CHOICE_TAG + "Emoji")
        assertEquals(SpaceAction.EMOJI, SpaceGestures.stored(prefs, SpaceGesture.DOUBLE_TAP))
        row(SpaceGesture.DOUBLE_TAP.key).assert(says("Emoji"))
        choose(SpaceGesture.DOUBLE_TAP.key, "Punkt und Leerzeichen")
        assertEquals(SpaceAction.NONE, SpaceGestures.resolve(prefs, SpaceGesture.DOUBLE_TAP))
        // with the period off the double tap does nothing
        prefs.edit().putBoolean(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, false).commit()
        compose.waitForIdle()
        row(SpaceGesture.DOUBLE_TAP.key).assert(says("Nichts"))
    }

    @Test fun theSwipeChoiceIsMappedToTheTwoSwitches() {
        JniUtils.sHaveGestureLib = false
        page()
        // gesture typing is on by default, but without the library swiping does nothing
        assertSummary("letters", "Nichts")
        open("letters")
        swipe("swipe_none").assertIsSelected()
        swipe("swipe_gesture").assertIsNotEnabled().performClick()
        compose.waitForIdle()
        assertTrue(shows(app.getString(R.string.plan_letters_no_library), substring = true))
        swipe("swipe_none").assertIsSelected()
        assertFalse(prefs.contains(AgentPreferences.SYMBOL_DRAWING))
        assertEquals(0, swipeChoice(prefs))
        writeSwipeChoice(prefs, 2)
        assertFalse(prefs.contains(AgentPreferences.SYMBOL_DRAWING), "without the library gesture typing cannot be chosen")

        swipe("swipe_draw").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).performClick()
        compose.waitForIdle()
        assertTrue(prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, false))
        swipe("swipe_draw").assertIsSelected(); swipe("swipe_none").assertIsNotSelected()
        assertSummary("letters", "Symbole malen")

        swipe("swipe_none").performClick()
        compose.waitForIdle()
        assertFalse(prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, true))
        assertFalse(prefs.getBoolean(Settings.PREF_GESTURE_INPUT, true))
        swipe("swipe_none").assertIsSelected()
        // the settings of the gesture typing are not there without its library
        listOf(Settings.PREF_GESTURE_PREVIEW_TRAIL, Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, Settings.PREF_GESTURE_FAST_TYPING_COOLDOWN)
            .forEach { assertFalse(hasRow(it), it) }
    }

    @Test fun gestureTypingNeedsTheLibraryAndHasItsRowsHere() {
        JniUtils.sHaveGestureLib = true
        prefs.edit().putBoolean(AgentPreferences.SYMBOL_DRAWING, true).putBoolean(Settings.PREF_GESTURE_INPUT, false).commit()
        page()
        open("letters", seldom = true)
        swipe("swipe_draw").assertIsSelected()
        // while drawing, the switches of the gesture typing say what they need
        val needs = "Nur, wenn Wischen schreibt"
        listOf(Settings.PREF_GESTURE_PREVIEW_TRAIL, Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, Settings.PREF_GESTURE_FLOATING_PREVIEW_DYNAMIC, Settings.PREF_GESTURE_SPACE_AWARE,
            Settings.PREF_AUTOSPACE_BEFORE_GESTURE_TYPING, Settings.PREF_AUTOSPACE_AFTER_GESTURE_TYPING, Settings.PREF_GESTURE_FAST_TYPING_COOLDOWN).forEach { assertNeeds(it, needs) }
        assertUsable(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION)
        swipe("swipe_gesture").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertFalse(prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, true))
        assertTrue(prefs.getBoolean(Settings.PREF_GESTURE_INPUT, false))
        swipe("swipe_gesture").assertIsSelected()
        assertSwitches("letters", mapOf(Settings.PREF_GESTURE_PREVIEW_TRAIL to Defaults.PREF_GESTURE_PREVIEW_TRAIL,
            Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT to Defaults.PREF_GESTURE_FLOATING_PREVIEW_TEXT,
            Settings.PREF_GESTURE_SPACE_AWARE to Defaults.PREF_GESTURE_SPACE_AWARE,
            Settings.PREF_AUTOSPACE_BEFORE_GESTURE_TYPING to Defaults.PREF_AUTOSPACE_BEFORE_GESTURE_TYPING,
            Settings.PREF_AUTOSPACE_AFTER_GESTURE_TYPING to Defaults.PREF_AUTOSPACE_AFTER_GESTURE_TYPING), seldom = true)
        // the row that depends on another row of its own group
        prefs.edit().putBoolean(Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, false).putBoolean(Settings.PREF_GESTURE_PREVIEW_TRAIL, false).commit()
        compose.waitForIdle()
        assertNeeds(Settings.PREF_GESTURE_FLOATING_PREVIEW_DYNAMIC, "Nur mit „Wort am Finger zeigen“")
        assertNeeds(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION, "Nur mit „Spur zeigen“ oder „Wort am Finger zeigen“")
        // drawn symbols keep the stored gesture typing value (they win over it, stage 31)
        swipe("swipe_draw").performClick()
        compose.waitForIdle()
        assertTrue(prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, false))
        assertTrue(prefs.getBoolean(Settings.PREF_GESTURE_INPUT, false))
    }

    @Test fun switchesWriteTheRealPreferences() {
        shadowOf(app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).setHasVibrator(true)
        page()
        assertSwitches("space", mapOf(Settings.PREF_DELETE_SWIPE to true, AgentPreferences.SWIPE_WORDS to true), seldom = true)
        assertSwitches("letters", mapOf(AgentPreferences.SYMBOL_LEARNING to false))
        open("feel", seldom = true)
        // vibration strength and "do not disturb" only while it is on, as on the options page
        assertNeeds(Settings.PREF_VIBRATION_DURATION_SETTINGS, "Nur mit Vibration")
        assertNeeds(Settings.PREF_VIBRATE_IN_DND_MODE, "Nur mit Vibration")
        assertNeeds(Settings.PREF_KEYPRESS_SOUND_VOLUME, "Nur mit Ton")
        assertSummary("feel", "Aus")
        assertSwitches("feel", mapOf(Settings.PREF_VIBRATE_ON to false, Settings.PREF_SOUND_ON to false))
        click(Settings.PREF_VIBRATE_ON)
        assertSummary("feel", "Vibration")
        row(Settings.PREF_VIBRATION_DURATION_SETTINGS).assertIsEnabled().assert(says("Systemstandard"))
        assertSwitches("feel", mapOf(Settings.PREF_VIBRATE_IN_DND_MODE to false), seldom = true)
        click(Settings.PREF_SOUND_ON)
        row(Settings.PREF_KEYPRESS_SOUND_VOLUME).assertIsEnabled().assert(says("Systemstandard"))
        assertSummary("feel", "Vibration und Ton")
    }

    @Test fun withoutAVibratorThereAreNoVibrationRows() {
        shadowOf(app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).setHasVibrator(false)
        page()
        open("feel")
        listOf(Settings.PREF_VIBRATE_ON, Settings.PREF_VIBRATION_DURATION_SETTINGS, Settings.PREF_VIBRATE_IN_DND_MODE).forEach { assertFalse(hasRow(it), it) }
        assertTrue(hasRow(Settings.PREF_SOUND_ON))
    }

    @Test fun theHitZonesFollowTheirSwitchesAtOnce() {
        page()
        open("zones", seldom = true)
        assertNeeds(AgentPreferences.ADAPT_TOUCH_DYNAMIC, "Nur, wenn sich die Zonen anpassen")
        assertEquals(false, state(AgentPreferences.ADAPT_TOUCH))
        click(AgentPreferences.ADAPT_TOUCH)
        assertTrue(prefs.getBoolean(AgentPreferences.ADAPT_TOUCH, false))
        assertTrue(TouchModel.enabled, "the hit zones follow the switch at once")
        assertFalse(TouchModel.dynamic, "the scenes stay off without their own switch")
        assertSummary("zones", "Passen sich an")
        // stage 50: with "An Szenen anpassen" on, the main switch here turns the scenes off and on too
        assertEquals(false, state(AgentPreferences.ADAPT_TOUCH_DYNAMIC))
        click(AgentPreferences.ADAPT_TOUCH_DYNAMIC)
        assertTrue(prefs.getBoolean(AgentPreferences.ADAPT_TOUCH_DYNAMIC, false))
        assertTrue(TouchModel.dynamic)
        click(AgentPreferences.ADAPT_TOUCH)
        assertFalse(TouchModel.enabled)
        assertFalse(TouchModel.dynamic, "off here means off for the scenes as well")
        assertTrue(prefs.getBoolean(AgentPreferences.ADAPT_TOUCH_DYNAMIC, false), "their own switch keeps its value")
        click(AgentPreferences.ADAPT_TOUCH)
        assertTrue(TouchModel.enabled && TouchModel.dynamic)
    }

    @Test fun slidersShowRealValuesAndTheDefaultRemovesTheKey() {
        withoutRail()
        prefs.edit().putBoolean(Settings.PREF_SOUND_ON, true).putBoolean(AgentPreferences.SYMBOL_DRAWING, true)
            .putInt(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION, 500).putInt(Settings.PREF_TOUCHPAD_SENSITIVITY, 70).commit()
        SpaceGestures.write(prefs, SpaceGesture.SWIPE_UP, SpaceAction.TOUCHPAD_MODE)
        page()
        open("space", seldom = true)
        row(Settings.PREF_TOUCHPAD_SENSITIVITY).assert(says("70"))
        slide(Settings.PREF_TOUCHPAD_SENSITIVITY, 30f)
        assertEquals(30, prefs.getInt(Settings.PREF_TOUCHPAD_SENSITIVITY, 0))
        slide(Settings.PREF_TOUCHPAD_SENSITIVITY, 50f)
        assertFalse(prefs.contains(Settings.PREF_TOUCHPAD_SENSITIVITY))
        row(Settings.PREF_TOUCHPAD_SENSITIVITY).assert(says("50"))
        slide(AgentPreferences.CURSOR_MAGNETISM, 80f)
        assertEquals(80, prefs.getInt(AgentPreferences.CURSOR_MAGNETISM, 0))
        open("letters", seldom = true)
        fun ms(value: Int) = app.getString(R.string.abbreviation_unit_milliseconds, value.toString())
        row(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION).assert(says(ms(600))) // the stored value + 100 ms, as upstream shows it
        slide(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION, Defaults.PREF_GESTURE_TRAIL_FADEOUT_DURATION.toFloat())
        assertFalse(prefs.contains(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION))
        row(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION).assert(says(ms(900)))
    }

    @Test fun touchpadAndLanguageRowsWaitForTheirGesture() {
        page()
        open("space", seldom = true)
        // the rail takes over swiping, so both have nothing to do in the Block look
        assertNeeds(Settings.PREF_TOUCHPAD_EDGE_SCROLL, "Nur ohne Schiene und mit „Touchpad-Modus“ auf einer Richtung")
        assertNeeds(Settings.PREF_TOUCHPAD_SENSITIVITY, "Nur ohne Schiene und mit „Touchpad-Modus“ auf einer Richtung")
        assertNeeds(Settings.PREF_LANGUAGE_SWIPE_DISTANCE, "Nur ohne Schiene und mit „Sprache wechseln“ auf einer Richtung")
        withoutRail()
        compose.waitForIdle()
        press(FAN_PLACE_TAG + SpaceGesture.SWIPE_UP.name)
        press(SHEET_CHOICE_TAG + "Touchpad-Modus")
        press(FAN_PLACE_TAG + SpaceGesture.SWIPE_LEFT.name)
        press(SHEET_CHOICE_TAG + "Sprache wechseln")
        assertUsable(Settings.PREF_TOUCHPAD_EDGE_SCROLL); assertUsable(Settings.PREF_LANGUAGE_SWIPE_DISTANCE)
        click(Settings.PREF_TOUCHPAD_EDGE_SCROLL)
        assertFalse(prefs.getBoolean(Settings.PREF_TOUCHPAD_EDGE_SCROLL, true))
        row(Settings.PREF_LANGUAGE_SWIPE_DISTANCE).assert(says("5"))
        slide(Settings.PREF_LANGUAGE_SWIPE_DISTANCE, 8f)
        assertEquals(8, prefs.getInt(Settings.PREF_LANGUAGE_SWIPE_DISTANCE, 0))
    }

    @Test fun rowsOpenTheSymbolPageAndTheHitZoneCalibration() {
        page()
        open("letters")
        row(AGENT_SYMBOLS_ENTRY).assert(says("0"))
        click(AGENT_SYMBOLS_ENTRY)
        click("symbol_calibration")
        assertEquals(listOf(SettingsDestination.AgentSymbols, SettingsDestination.AgentSymbols), routes)
        open("zones", seldom = true)
        click("touch_calibration")
        compose.onNodeWithText(TouchCalibration.TEXT).assertExists()
        compose.onNodeWithText("Abbrechen").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(TouchCalibration.TEXT).assertDoesNotExist()
        // nothing learned: nothing to reset
        row("touch_reset").assertIsNotEnabled().assert(says("Noch nichts gelernt"))
    }

    @Test fun resettingTheZonesAsksFirst() {
        TouchModel.replace(app, mapOf('e'.code to Triple(0.2f, 0.1f, TouchModel.MIN_SAMPLES)))
        page()
        open("zones", seldom = true)
        row("touch_reset").assertIsEnabled().assert(says(app.getString(R.string.agent_touch_learned, 1)))
        click("touch_reset")
        compose.onNodeWithText(app.getString(R.string.agent_touch_reset_confirm)).assertExists()
        compose.onNodeWithText(app.getString(android.R.string.cancel)).performClick()
        compose.waitForIdle()
        assertTrue(TouchModel.all().isNotEmpty())
        click("touch_reset")
        compose.onNodeWithText(app.getString(R.string.agent_touch_reset)).performClick()
        compose.waitUntil(5_000) { TouchModel.all().isEmpty() }
        compose.waitForIdle()
        node(PLAN_ROW_TAG + "touch_reset").assertIsNotEnabled()
    }
}
