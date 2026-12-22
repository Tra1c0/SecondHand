// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.view.inputmethod.InputMethodSubtype
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.LocaleKeyboardInfos
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsNavHost
import helium314.keyboard.settings.screens.AREA_TAG
import helium314.keyboard.settings.screens.PLAN_GROUP_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.TILE_TAG
import helium314.keyboard.settings.screens.subtypeRoute
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The area page "Tasten & Sprachen" (stage 38d, in groups since stage 134) on the real preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsKeysScreenTest : SettingsPageTest(SettingsArea.KEYS) {
    private val german by lazy { SubtypeSettings.getResourceSubtypesForLocale("de".constructLocale()).first() }
    private val english by lazy { SubtypeSettings.getResourceSubtypesForLocale("en-US".constructLocale()).first() }
    private val spanish by lazy { SubtypeSettings.getResourceSubtypesForLocale("es".constructLocale()).first() }

    private fun enable(vararg enabled: InputMethodSubtype, selected: InputMethodSubtype? = null) {
        prepare()
        enabled.forEach { SubtypeSettings.addEnabledSubtype(prefs, it) }
        selected?.let { SubtypeSettings.setSelectedSubtype(prefs, it) }
    }

    private fun language(index: Int) = "languages_enabled_$index"

    @Test fun showsTheTextsOfTheConcept() {
        enable(german)
        page()
        assertShows("Tasten & Sprachen", "Welche Tasten es gibt und in welchen Sprachen du schreibst.", "Sprachen", "Reihen und Zusatztasten",
            "Halten und Popups", "300\u00A0ms" /* non-breaking space of the upstream unit */, "Symbole und Ziffern", "Währungen, Ziffernblock", "Externe Tastatur", "Aus")
        assertSummary("languages", "Deutsch")
        open("languages", seldom = true)
        assertShows("Sprache hinzufügen", "Layouts und Wörterbücher", "Sprache pro App merken", "Jede App behält ihre Sprache", "Sprachwechseltaste", "Sie wechselt")
        open("rows", seldom = true)
        assertShows("Zahlenzeile", "Auch bei den Symbolen", "Emoji-Taste", "Steuerkreuz-Taste", "Pfeile zum Bewegen des Cursors", "Hinweise auf der Zahlenzeile")
        // stage 81: the built-in symbol page always shows the digits, so the switch only matters for own layouts
        assertShows("Gilt nur für eigene Symbol-Layouts; die eingebaute Seite zeigt die Ziffern immer")
        // only for languages with digits of their own
        assertFalse(shows("Ziffern der Sprache"))
        open("hold", seldom = true)
        assertShows("Langdruck-Dauer", "Bis das Popup kommt", "Tasten-Hinweise", "Kleine Zeichen in der Ecke", "Popup beim Tippen", "Reihenfolge der Popups", "Mehr Akzente",
            "Quelle der Hinweise", "Hinweise auf Funktionstasten", "Doppelte Popups weglassen", "Was schon auf der Tastatur ist", ".de und .com am Punkt", "Emoji-Namen beim Halten")
        open("symbols", seldom = true)
        assertShows("Währungen", "Leerzeichen bringt dich zurück zu den Buchstaben", "?123 halten öffnet den Ziffernblock", "Belegungen ändern",
            "Zurück auch im Ziffernblock", "Zurück nach einem Emoji", "Zurück nach dem Einfügen", "Zeitstempel-Format")
        open("hardware", seldom = true)
        assertShows("Unterstützen", "Nur die Leiste zeigen", "Alt öffnet die Emojis")
    }

    @Test fun languagesWithDigitsOfTheirOwnHaveTheRowForThem() {
        enable(SubtypeSettings.getResourceSubtypesForLocale("ar".constructLocale()).first())
        page()
        open("rows", seldom = true)
        assertShows("Ziffern der Sprache", "Zum Beispiel arabische")
    }

    @Test fun oneRowPerEnabledLanguageWithLayoutDictionariesAndTheActiveOne() {
        enable(german, english, spanish, selected = english)
        page()
        open("languages")
        val enabled = SubtypeSettings.getEnabledSubtypes(true)
        assertEquals(3, enabled.size)
        val de = enabled.indexOf(german); val en = enabled.indexOf(english); val es = enabled.indexOf(spanish)
        // the language in its own language; layout and the bundled dictionaries below
        row(language(de)).assert(says("Deutsch")).assert(says("QWERTZ · Hauptwörterbuch · Emoji-Wörterbuch"))
        row(language(en)).assert(says("English (US)")).assert(says("QWERTY · Hauptwörterbuch · Emoji-Wörterbuch"))
        row(language(es)).assert(says("Español", substring = true)).assert(says("Hauptwörterbuch", substring = true))
        for (i in enabled.indices) {
            val config = row(language(i)).fetchSemanticsNode().config
            // a button that opens the language, not a radio button
            assertEquals(Role.Button, config.getOrNull(SemanticsProperties.Role))
            assertEquals(null, config.getOrNull(SemanticsProperties.Selected))
            assertEquals(i == en, config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == "aktiv" }, enabled[i].locale().toLanguageTag())
        }
        // P128: naming a language in its own language must not switch the app's resources
        assertShows("Sprache hinzufügen", "Reihen und Zusatztasten")
        assertEquals("de", app.resources.configuration.locales[0].language)
        // a tap opens the page of that language
        enabled.indices.forEach { click(language(it)) }
        assertEquals(enabled.map { subtypeRoute(it) }, routes)
        assertTrue(routes.all { it.startsWith(SettingsDestination.Subtype) })
    }

    @Test fun switchesWriteTheRealPreferences() {
        enable(german)
        prefs.edit().putBoolean(Settings.PREF_SHOW_EMOJI_DESCRIPTIONS, false).commit() // its default depends on the dictionary
        page()
        assertSwitches("languages", mapOf(Settings.PREF_SAVE_SUBTYPE_PER_APP to Defaults.PREF_SAVE_SUBTYPE_PER_APP,
            Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY to Defaults.PREF_SHOW_LANGUAGE_SWITCH_KEY))
        assertSwitches("rows", mapOf(Settings.PREF_SHOW_NUMBER_ROW to Defaults.PREF_SHOW_NUMBER_ROW,
            Settings.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS to Defaults.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS,
            Settings.PREF_SHOW_EMOJI_KEY to Defaults.PREF_SHOW_EMOJI_KEY, Settings.PREF_SHOW_DPAD_KEY to Defaults.PREF_SHOW_DPAD_KEY))
        assertSwitches("hold", mapOf(Settings.PREF_SHOW_HINTS to Defaults.PREF_SHOW_HINTS, Settings.PREF_POPUP_ON to Defaults.PREF_POPUP_ON,
            Settings.PREF_SHOW_POPUP_HINTS to Defaults.PREF_SHOW_POPUP_HINTS, Settings.PREF_REMOVE_REDUNDANT_POPUPS to Defaults.PREF_REMOVE_REDUNDANT_POPUPS,
            Settings.PREF_SHOW_TLD_POPUP_KEYS to Defaults.PREF_SHOW_TLD_POPUP_KEYS, Settings.PREF_SHOW_EMOJI_DESCRIPTIONS to false), seldom = true)
        assertSwitches("symbols", mapOf(Settings.PREF_ABC_AFTER_SYMBOL_SPACE to Defaults.PREF_ABC_AFTER_SYMBOL_SPACE,
            Settings.PREFS_LONG_PRESS_SYMBOLS_FOR_NUMPAD to Defaults.PREFS_LONG_PRESS_SYMBOLS_FOR_NUMPAD,
            Settings.PREF_ABC_AFTER_NUMPAD_SPACE to Defaults.PREF_ABC_AFTER_NUMPAD_SPACE, Settings.PREF_ABC_AFTER_EMOJI to Defaults.PREF_ABC_AFTER_EMOJI,
            Settings.PREF_ABC_AFTER_CLIP to Defaults.PREF_ABC_AFTER_CLIP), seldom = true)
        assertSwitches("hardware", mapOf(Settings.PREF_ENABLE_HARDWARE_KEYBOARD to Defaults.PREF_ENABLE_HARDWARE_KEYBOARD,
            Settings.PREF_SHOW_ONLY_TOOLBAR_WITH_HARDWARE_KEYBOARD to Defaults.PREF_SHOW_ONLY_TOOLBAR_WITH_HARDWARE_KEYBOARD,
            Settings.PREF_ENABLE_EMOJI_ALT_PHYSICAL_KEY to Defaults.PREF_ENABLE_EMOJI_ALT_PHYSICAL_KEY), seldom = true)
        click(Settings.PREF_ENABLE_HARDWARE_KEYBOARD)
        assertSummary("hardware", "An")
    }

    /** Stage 69: dependent rows stay in place, dimmed with the reason (they used to disappear). */
    @Test fun dependentRowsStayAndSayWhatTheyNeed() {
        enable(german)
        page()
        open("rows", seldom = true)
        assertUsable(Settings.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS)
        assertNeeds(Settings.PREF_SHOW_NUMBER_ROW_HINTS, "Nur mit der Zahlenzeile")
        click(Settings.PREF_SHOW_NUMBER_ROW)
        assertNeeds(Settings.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS, "Nicht nötig, solange die Zahlenzeile an ist")
        assertUsable(Settings.PREF_SHOW_NUMBER_ROW_HINTS)
        // key hints off locks the hint source and the hints of the number row
        open("hold", seldom = true)
        assertUsable(Settings.PREF_POPUP_KEYS_HINT_ORDER)
        click(Settings.PREF_SHOW_HINTS)
        assertNeeds(Settings.PREF_POPUP_KEYS_HINT_ORDER, "Nur mit „Tasten-Hinweise“")
        open("rows", seldom = true)
        assertNeeds(Settings.PREF_SHOW_NUMBER_ROW_HINTS, "Nur mit „Tasten-Hinweise“")
        click(Settings.PREF_SHOW_NUMBER_ROW)
        assertNeeds(Settings.PREF_SHOW_NUMBER_ROW_HINTS, "Nur mit der Zahlenzeile und „Tasten-Hinweise“")
        prefs.edit().putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.HIDDEN.name).commit()
        open("hardware")
        assertNeeds(Settings.PREF_SHOW_ONLY_TOOLBAR_WITH_HARDWARE_KEYBOARD, "Nur, wenn die Leiste etwas zeigt (Leiste & Befehle)")
    }

    @Test fun choicesOpenASheetAndWriteTheirValues() {
        enable(german)
        page()
        open("languages", seldom = true)
        row(Settings.PREF_LANGUAGE_SWITCH_KEY).assert(says("Sprache"))
        choose(Settings.PREF_LANGUAGE_SWITCH_KEY, "Beides")
        assertEquals("both", prefs.getString(Settings.PREF_LANGUAGE_SWITCH_KEY, null))
        row(Settings.PREF_LANGUAGE_SWITCH_KEY).assert(says("Beides"))
        choose(Settings.PREF_LANGUAGE_SWITCH_KEY, "Tastatur")
        assertEquals("input_method", prefs.getString(Settings.PREF_LANGUAGE_SWITCH_KEY, null))
        choose(Settings.PREF_LANGUAGE_SWITCH_KEY, "Sprache")
        assertEquals("internal", prefs.getString(Settings.PREF_LANGUAGE_SWITCH_KEY, null))

        open("hold")
        for ((name, value) in listOf("Alle" to LocaleKeyboardInfos.POPUP_KEYS_ALL, "Viele" to LocaleKeyboardInfos.POPUP_KEYS_MORE,
            "Keine" to LocaleKeyboardInfos.POPUP_KEYS_NORMAL, "Die häufigsten" to LocaleKeyboardInfos.POPUP_KEYS_MAIN)) {
            choose(Settings.PREF_MORE_POPUP_KEYS, name)
            assertEquals(value, prefs.getString(Settings.PREF_MORE_POPUP_KEYS, null))
            row(Settings.PREF_MORE_POPUP_KEYS).assert(says(name))
        }
    }

    @Test fun theLongPressIsASliderInItsRow() {
        page()
        open("hold")
        slide(Settings.PREF_KEY_LONGPRESS_TIMEOUT, 420f)
        assertEquals(420, prefs.getInt(Settings.PREF_KEY_LONGPRESS_TIMEOUT, 0))
        row(Settings.PREF_KEY_LONGPRESS_TIMEOUT).assert(says("420\u00A0ms"))
        assertSummary("hold", "420\u00A0ms")
        slide(Settings.PREF_KEY_LONGPRESS_TIMEOUT, Defaults.PREF_KEY_LONGPRESS_TIMEOUT.toFloat())
        assertFalse(prefs.contains(Settings.PREF_KEY_LONGPRESS_TIMEOUT))
    }

    @Test fun rowsOpenTheDialogsOfTheOldPagesAndWriteTheirValues() {
        enable(german)
        page()
        // currencies: the text dialog of Erweitert
        open("symbols", seldom = true)
        row(Settings.PREF_CUSTOM_CURRENCY_KEY).assert(says("Standard"))
        click(Settings.PREF_CUSTOM_CURRENCY_KEY)
        compose.onNode(hasSetTextAction()).performTextReplacement("€ $ £")
        compose.onNodeWithText(app.getString(android.R.string.ok)).performClick()
        compose.waitForIdle()
        assertEquals("€ $ £", prefs.getString(Settings.PREF_CUSTOM_CURRENCY_KEY, null))
        row(Settings.PREF_CUSTOM_CURRENCY_KEY).assert(says("€ $ £"))

        // timestamp format
        click(Settings.PREF_TIMESTAMP_FORMAT)
        compose.onNode(hasSetTextAction()).performTextReplacement("HH:mm")
        compose.onNodeWithText(app.getString(android.R.string.ok)).performClick()
        compose.waitForIdle()
        assertEquals("HH:mm", prefs.getString(Settings.PREF_TIMESTAMP_FORMAT, null))
        row(Settings.PREF_TIMESTAMP_FORMAT).assert(says("HH:mm"))

        // popup order and hint source: the reorder dialog with the popup sources
        open("hold", seldom = true)
        for (key in listOf(Settings.PREF_POPUP_KEYS_ORDER, Settings.PREF_POPUP_KEYS_HINT_ORDER)) {
            click(key)
            assertTrue(shows(R.string.popup_keys_symbols), key)
            compose.onNodeWithText(app.getString(android.R.string.cancel)).performClick()
            compose.waitForIdle()
            assertFalse(shows(R.string.popup_keys_symbols), key)
        }

        // stage 118: "Standard" builds the keyboard anew as a new order does; the old popups stayed until the next rebuild
        prefs.edit().putString(Settings.PREF_POPUP_KEYS_ORDER, Defaults.PREF_POPUP_KEYS_ORDER.split(";").reversed().joinToString(";")).commit()
        val reload = KeyboardSwitcher::class.java.getDeclaredField("mThemeNeedsReload").apply { isAccessible = true }
        reload.setBoolean(KeyboardSwitcher.getInstance(), false)
        click(Settings.PREF_POPUP_KEYS_ORDER)
        compose.onNodeWithText(app.getString(R.string.button_default)).performClick()
        compose.waitForIdle()
        assertFalse(prefs.contains(Settings.PREF_POPUP_KEYS_ORDER))
        assertTrue(reload.getBoolean(KeyboardSwitcher.getInstance()))
    }

    @Test fun rowsOpenTheLanguagesAndTheLayouts() {
        page()
        open("languages")
        click("languages_add")
        open("symbols", seldom = true)
        click(SettingsDestination.Layouts)
        assertEquals(listOf(SettingsDestination.Languages, SettingsDestination.Layouts), routes)
    }

    @Test fun theNavigationHostOpensTheLanguageAndComesBackToTheOpenGroup() {
        enable(german)
        compose.setContent { Theme(dark = true) { SettingsNavHost(onClickBack = {}) } }
        compose.waitForIdle()
        press(TILE_TAG + SettingsDestination.AreaKeys)
        node(AREA_TAG + SettingsDestination.AreaKeys).assertExists()
        open("languages")
        val index = SubtypeSettings.getEnabledSubtypes(true).indexOf(german)
        click(language(index))
        // the subtype page of upstream (its popup order section), not this area page
        node(AREA_TAG + SettingsDestination.AreaKeys).assertDoesNotExist()
        assertTrue(shows(R.string.popup_order_and_hint_source))
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        node(AREA_TAG + SettingsDestination.AreaKeys).assertExists()
        assertTrue(isOpen(PLAN_GROUP_TAG + "languages"), "the group is still open")
        row(language(index)).performScrollTo()
    }
}
