// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.UserDictionary
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.screens.BlockSettingsLook
import helium314.keyboard.settings.screens.CHOICE_TAG
import helium314.keyboard.settings.screens.FORCED_APPS_DIALOG_TAG
import helium314.keyboard.settings.screens.FORCED_APPS_REMOVE_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.TYPING_CUSTOM_TAG
import helium314.keyboard.settings.screens.TYPING_HINT_TAG
import helium314.keyboard.settings.screens.TYPING_LEVEL_TAG
import helium314.keyboard.settings.screens.TypingAutocorrect
import helium314.keyboard.settings.screens.TypingAutocorrect.Level
import helium314.keyboard.settings.screens.WordCounts
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The area page "Tippen & Korrektur" (stage 38c, in groups since stage 134) on the real preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "de-w390dp-h2400dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SettingsTypingAreaTest : SettingsPageTest(SettingsArea.TYPING) {
    private fun level(name: String) = compose.onNodeWithTag(CHOICE_TAG + TYPING_LEVEL_TAG + name)

    // stage 61: "Korrektur in Apps erzwingen", since stage 134 "In Apps erzwingen"
    @Test fun theForcedAppsRowListsTheAppsAndRemovesThem() {
        page()
        open("correct")
        row("forced_apps").assert(says("In Apps erzwingen")).assert(says("1 aktiv"))
        click("forced_apps")
        compose.onNodeWithTag(FORCED_APPS_DIALOG_TAG).assertExists()
        // Instagram is the default; the package manager does not know it here, so the package name stands
        assertTrue(shows("com.instagram.android", substring = true))
        // F6: not installed here, and the remove button names the app for TalkBack
        compose.waitUntil(5_000) { shows("nicht gefunden", substring = true) }
        compose.onNodeWithTag(FORCED_APPS_REMOVE_TAG + "com.instagram.android").assert(hasContentDescription("com.instagram.android entfernen"))
        compose.onNodeWithTag(FORCED_APPS_REMOVE_TAG + "com.instagram.android").performClick()
        compose.waitForIdle()
        assertEquals(emptySet(), ForcedApps.read(prefs))
        assertTrue(prefs.contains(AgentPreferences.FORCED_CORRECTION_APPS), "an emptied list is stored, the default does not come back")
        assertTrue(shows("Keine App in der Liste", substring = true))
        compose.onNodeWithText("Fertig").performClick()
        compose.waitForIdle()
        row("forced_apps").assert(says("keine"))
    }

    @Test fun mappingReadsAndWritesTheRealPreferences() {
        val p = prefs
        // HeliBoard's defaults (autocorrect on, known words may change, confidence 0.24) are no level
        assertNull(TypingAutocorrect.current(p))
        TypingAutocorrect.apply(p, Level.OFF)
        assertFalse(p.getBoolean(Settings.PREF_AUTO_CORRECTION, true))
        assertEquals(Level.OFF, TypingAutocorrect.current(p))

        TypingAutocorrect.apply(p, Level.GENTLE)
        assertTrue(p.getBoolean(Settings.PREF_AUTO_CORRECTION, false))
        assertTrue(p.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, false))
        assertTrue(p.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, false))
        // 0.24 is already "Mäßig": kept, not rewritten
        assertFalse(p.contains(Settings.PREF_AUTO_CORRECT_CONFIDENCE))
        assertEquals(Level.GENTLE, TypingAutocorrect.current(p))

        TypingAutocorrect.apply(p, Level.BOLD)
        assertTrue(p.getBoolean(Settings.PREF_AUTO_CORRECTION, false))
        assertFalse(p.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, true))
        assertEquals(0.9f, p.getFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0f))
        // the umlaut rule is not part of BOLD
        assertTrue(p.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, false))
        assertEquals(Level.BOLD, TypingAutocorrect.current(p))

        // GENTLE from a strong confidence sets the default again; OFF keeps the rest for later
        TypingAutocorrect.apply(p, Level.GENTLE)
        assertEquals(Defaults.PREF_AUTO_CORRECT_CONFIDENCE, p.getFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0f))
        TypingAutocorrect.apply(p, Level.OFF)
        assertTrue(p.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, false))
        assertEquals(Level.OFF, TypingAutocorrect.current(p))

        // band edges: 0.40 is still "Mäßig", 0.80 is not yet "Sehr stark"
        p.edit().putBoolean(Settings.PREF_AUTO_CORRECTION, true).putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.40f).commit()
        assertEquals(Level.GENTLE, TypingAutocorrect.current(p))
        p.edit().putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.41f).commit()
        assertNull(TypingAutocorrect.current(p))
        p.edit().putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, false).putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.80f).commit()
        assertNull(TypingAutocorrect.current(p))
        p.edit().putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.81f).commit()
        assertEquals(Level.BOLD, TypingAutocorrect.current(p))
        // a fine-tuned value inside the band stays when the level is picked again
        TypingAutocorrect.apply(p, Level.BOLD)
        assertEquals(0.81f, p.getFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0f))
        // GENTLE needs the umlaut rule
        TypingAutocorrect.apply(p, Level.GENTLE)
        p.edit().putBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, false).commit()
        assertNull(TypingAutocorrect.current(p))
    }

    @Test fun choosingALevelWritesThePreferencesAndThePreferencesChooseTheLevel() {
        page()
        open("correct", seldom = true)
        val levels = listOf("off", "gentle", "bold")
        levels.forEach { level(it).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).assertIsNotSelected() }
        node(TYPING_CUSTOM_TAG).assert(hasText("Eigene Einstellung", substring = true))

        press(CHOICE_TAG + TYPING_LEVEL_TAG + "gentle")
        assertEquals(Level.GENTLE, TypingAutocorrect.current(prefs))
        level("gentle").assertIsSelected(); level("off").assertIsNotSelected(); level("bold").assertIsNotSelected()
        node(TYPING_CUSTOM_TAG).assertDoesNotExist()
        node(TYPING_HINT_TAG).assert(hasText("Nur Wörter, die es nicht gibt · Umlaute bleiben"))
        // the rows show what the level wrote
        assertEquals(true, state(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS))
        assertEquals(true, state(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS))

        press(CHOICE_TAG + TYPING_LEVEL_TAG + "bold")
        assertEquals(Level.BOLD, TypingAutocorrect.current(prefs))
        assertEquals(0.9f, prefs.getFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0f))
        level("bold").assertIsSelected(); level("gentle").assertIsNotSelected()
        node(TYPING_HINT_TAG).assert(hasText("Korrigiert auch knappe Fälle"))
        assertEquals(false, state(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS))

        press(CHOICE_TAG + TYPING_LEVEL_TAG + "off")
        assertFalse(prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, true))
        level("off").assertIsSelected(); level("bold").assertIsNotSelected()
        node(TYPING_HINT_TAG).assert(hasText("Nur Vorschläge, nie automatisch"))

        // a switch of the group turns a level into "Eigene Einstellung"
        press(CHOICE_TAG + TYPING_LEVEL_TAG + "gentle")
        click(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS)
        assertFalse(prefs.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, true))
        levels.forEach { level(it).assertIsNotSelected() }
        node(TYPING_CUSTOM_TAG).assertExists()
    }

    @Test fun preferencesWrittenElsewhereChooseTheLevel() {
        prefs.edit().putBoolean(Settings.PREF_AUTO_CORRECTION, true).putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, false)
            .putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.95f).commit()
        page()
        level("bold").assertIsSelected()
        level("gentle").assertIsNotSelected(); level("off").assertIsNotSelected()
        node(TYPING_CUSTOM_TAG).assertDoesNotExist()
        // and while the page is open
        prefs.edit().putBoolean(Settings.PREF_AUTO_CORRECTION, false).commit()
        compose.waitForIdle()
        level("off").assertIsSelected()
    }

    @Test fun theConfidenceIsASliderInItsRow() {
        page()
        open("correct", seldom = true)
        slide(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.6f)
        assertEquals(0.6f, prefs.getFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0f), 0.001f)
        slide(Settings.PREF_AUTO_CORRECT_CONFIDENCE, Defaults.PREF_AUTO_CORRECT_CONFIDENCE)
        assertFalse(prefs.contains(Settings.PREF_AUTO_CORRECT_CONFIDENCE), "on the default the setting follows it again")
    }

    // stage 121 (h F2, F3): a switch that cannot do anything without another one is locked and names it
    @Test fun switchesThatNeedAnotherOneSayWhichOne() {
        prefs.edit().putBoolean(AgentPreferences.MEMORY, false).putBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, false).commit()
        page()
        open("correct", seldom = true)
        assertNeeds(AgentPreferences.AUTOCORRECT_SLANG_LEARNING, app.getString(helium314.keyboard.latin.R.string.agent_typing_needs_memory))
        open("undo")
        assertNeeds(AgentPreferences.REACTIVE_CORRECTION_UNDO_CHIP, "Nur mit „Rücktaste nimmt zurück“")
        click(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT)
        assertUsable(AgentPreferences.REACTIVE_CORRECTION_UNDO_CHIP)
        open("words")
        click(AgentPreferences.LEARNING_PAUSED) // off again below
        click(AgentPreferences.LEARNING_PAUSED)
        prefs.edit().putBoolean(AgentPreferences.MEMORY, true).putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false).commit()
        compose.waitForIdle()
        assertNeeds(Settings.PREF_ADD_TO_PERSONAL_DICTIONARY, "Nur mit „Persönliche Vorschläge“")
        row(SettingsDestination.AgentMemory).assert(says("An"))
        open("correct", seldom = true)
        assertUsable(AgentPreferences.AUTOCORRECT_SLANG_LEARNING)
    }

    @Test fun switchesWriteTheirPreferences() {
        // the default of the emoji switches depends on the dictionary; slang needs the memory
        prefs.edit().putBoolean(Settings.PREF_SUGGEST_EMOJIS, false).putBoolean(Settings.PREF_INLINE_EMOJI_SEARCH, false)
            .putBoolean(AgentPreferences.MEMORY, true).commit()
        page()
        assertSwitches("correct", mapOf(
            AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT to true, AgentPreferences.AUTO_PUNCTUATION to true,
            AgentPreferences.AUTOCORRECT_SWAPPED_LETTERS to true, AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS to true,
            Settings.PREF_AUTOCORRECT_SHORTCUTS to Defaults.PREF_AUTOCORRECT_SHORTCUTS, AgentPreferences.FORMAT_GUARD to true,
            AgentPreferences.AUTOCORRECT_RETRO_REPAIR to true, AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS to false,
            AgentPreferences.AUTOCORRECT_ENHANCED_RANKING to false, AgentPreferences.AUTOCORRECT_SLANG_LEARNING to true,
            Settings.PREF_AUTOCORRECT_CAPITALIZED_SUGGESTION to Defaults.PREF_AUTOCORRECT_CAPITALIZED_SUGGESTION,
            Settings.PREF_MORE_AUTO_CORRECTION to Defaults.PREF_MORE_AUTO_CORRECTION,
            Settings.PREF_BLOCK_POTENTIALLY_OFFENSIVE to Defaults.PREF_BLOCK_POTENTIALLY_OFFENSIVE,
        ), seldom = true)
        assertSwitches("undo", mapOf(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT to Defaults.PREF_BACKSPACE_REVERTS_AUTOCORRECT,
            AgentPreferences.REACTIVE_CORRECTION_UNDO_CHIP to true, AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED to false,
            AgentPreferences.AUTOCORRECT_LEARN_TYPOS to false))
        assertSwitches("suggest", mapOf(
            Settings.PREF_SHOW_SUGGESTIONS to Defaults.PREF_SHOW_SUGGESTIONS, Settings.PREF_BIGRAM_PREDICTIONS to Defaults.PREF_BIGRAM_PREDICTIONS,
            AgentPreferences.REACTIVE_STRIP_HIGHLIGHT to true, Settings.PREF_SUGGEST_EMOJIS to false, AgentPreferences.SMART_FIELD_DETECTION to true,
            Settings.PREF_INLINE_EMOJI_SEARCH to false, AgentPreferences.REACTIVE_EMOJI_RANKING to false,
            Settings.PREF_SUGGEST_PUNCTUATION to Defaults.PREF_SUGGEST_PUNCTUATION, AgentPreferences.SMART_BIGRAM_PREDICTIONS to true,
            Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER to Defaults.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER,
            AgentPreferences.REACTIVE_DELETE_LIVE_WORD to false,
        ), seldom = true)
        assertSwitches("space", mapOf(Settings.PREF_AUTO_CAP to Defaults.PREF_AUTO_CAP,
            Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD to Defaults.PREF_KEY_USE_DOUBLE_SPACE_PERIOD,
            Settings.PREF_AUTOSPACE_AFTER_SUGGESTION to Defaults.PREF_AUTOSPACE_AFTER_SUGGESTION,
            Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION to Defaults.PREF_AUTOSPACE_AFTER_PUNCTUATION,
            Settings.PREF_SHIFT_REMOVES_AUTOSPACE to Defaults.PREF_SHIFT_REMOVES_AUTOSPACE,
            Settings.PREF_URL_DETECTION to Defaults.PREF_URL_DETECTION), seldom = true)
        prefs.edit().putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true).commit()
        compose.waitForIdle()
        assertSwitches("words", mapOf(Settings.PREF_ADD_TO_PERSONAL_DICTIONARY to Defaults.PREF_ADD_TO_PERSONAL_DICTIONARY))
    }

    /** Pausing goes through LearningData and keeps what was learned; switching learning off is a setting of its own. */
    @Test fun pausingTheLearningIsNotSwitchingItOff() {
        page()
        open("words")
        assertFalse(LearningData.isPaused(app))
        click(AgentPreferences.LEARNING_PAUSED)
        assertTrue(LearningData.isPaused(app))
        assertEquals(true, state(AgentPreferences.LEARNING_PAUSED))
        assertFalse(prefs.contains(Settings.PREF_KEY_USE_PERSONALIZED_DICTS))
        click(AgentPreferences.LEARNING_PAUSED)
        assertFalse(LearningData.isPaused(app))
    }

    @Test fun dependentSwitchesAreLockedLikeOnTheOldPage() {
        prefs.edit().putBoolean(Settings.PREF_AUTO_CORRECTION, false).putString(Settings.PREF_TOOLBAR_MODE, "TOOLBAR_KEYS")
            .putBoolean(Settings.PREF_SHOW_SUGGESTIONS, true).putString(SpaceGesture.DOUBLE_TAP.key, SpaceAction.EMOJI.name).commit()
        assertTrue(SpaceGestures.doubleTapAssigned(prefs))
        page()
        open("correct", seldom = true)
        val correction = app.getString(helium314.keyboard.latin.R.string.agent_typing_needs_autocorrect)
        listOf(AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT, AgentPreferences.AUTO_PUNCTUATION, AgentPreferences.AUTOCORRECT_SWAPPED_LETTERS,
            AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, Settings.PREF_AUTOCORRECT_SHORTCUTS, AgentPreferences.AUTOCORRECT_RETRO_REPAIR,
            AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, AgentPreferences.AUTOCORRECT_ENHANCED_RANKING, AgentPreferences.AUTOCORRECT_SLANG_LEARNING)
            .forEach { assertNeeds(it, correction) }
        listOf(AgentPreferences.FORMAT_GUARD, "forced_apps", Settings.PREF_BLOCK_POTENTIALLY_OFFENSIVE).forEach(::assertUsable)
        open("undo")
        listOf(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, AgentPreferences.AUTOCORRECT_LEARN_TYPOS).forEach { assertNeeds(it, correction) }
        // one that is on keeps learning from picked words, so it can be switched off without the autocorrection
        listOf(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, AgentPreferences.AUTOCORRECT_LEARN_TYPOS).forEach {
            prefs.edit().putBoolean(it, true).commit(); compose.waitForIdle()
            assertUsable(it)
            click(it)
            assertEquals(false, prefs.getBoolean(it, true))
            assertNeeds(it, correction)
        }
        open("suggest", seldom = true)
        // no suggestion strip: no word suggestions, and with autocorrect off no emoji suggestions either
        assertNeeds(Settings.PREF_SHOW_SUGGESTIONS, "Nur, wenn die Leiste Wörter zeigt (Leiste & Befehle)")
        assertNeeds(Settings.PREF_SUGGEST_EMOJIS, app.getString(helium314.keyboard.latin.R.string.agent_typing_emoji_off))
        assertNeeds(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, "Nur, wenn die Leiste Wörter zeigt (Leiste & Befehle)")
        listOf(Settings.PREF_BIGRAM_PREDICTIONS, Settings.PREF_SUGGEST_PUNCTUATION).forEach(::assertUsable)
        open("space")
        // a space gesture owns the double tap
        assertNeeds(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, "Der Doppeltipp ist mit einer Geste belegt (Gesten & Gefühl)")
        listOf(Settings.PREF_AUTO_CAP, Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION).forEach(::assertUsable)
        // choosing a level switches the autocorrection on and with it its rows
        press(CHOICE_TAG + TYPING_LEVEL_TAG + "gentle")
        open("undo")
        assertUsable(AgentPreferences.AUTOCORRECT_LEARN_TYPOS)
        open("suggest")
        assertUsable(Settings.PREF_SUGGEST_EMOJIS)
    }

    @Test fun rowsOpenTheirPagesWithRealValues() {
        Robolectric.buildContentProvider(FakeUserDictionary::class.java).create(UserDictionary.AUTHORITY)
        page()
        open("words")
        compose.waitUntil(5_000) { shows("12 Wörter") }
        val counts = WordCounts.read(app)
        assertEquals(12, counts.personalWords)
        row(SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY).assert(says("12 Wörter"))
        row(SettingsDestination.Dictionaries).assert(says(counts.dictionaries.size.toString()))
        row(SettingsDestination.AgentMemory).assert(says("Aus"))
        listOf(SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY, SettingsDestination.AgentLearning, SettingsDestination.AgentMemory, SettingsDestination.Dictionaries)
            .forEach(::click)
        assertEquals(listOf(SettingsDestination.PersonalDictionaries, SettingsDestination.AgentLearning, SettingsDestination.AgentMemory,
            SettingsDestination.Dictionaries), routes)
    }

    @Test fun namesComeFromContactsAndAppsInOneChoice() {
        fun stored() = prefs.getBoolean(Settings.PREF_USE_CONTACTS, false) to prefs.getBoolean(Settings.PREF_USE_APPS, false)
        page()
        open("suggest")
        choose(Settings.PREF_USE_CONTACTS, "Nur Apps")
        assertEquals(false to true, stored())
        row(Settings.PREF_USE_CONTACTS).assert(says("Nur Apps"))
        // without the permission the contacts are not switched on, the apps are
        shadowOf(app).denyPermissions(Manifest.permission.READ_CONTACTS)
        choose(Settings.PREF_USE_CONTACTS, "Kontakte und Apps")
        assertEquals(false to true, stored())
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        choose(Settings.PREF_USE_CONTACTS, "Nur Kontakte")
        assertEquals(true to false, stored())
        choose(Settings.PREF_USE_CONTACTS, "Kontakte und Apps")
        assertEquals(true to true, stored())
        choose(Settings.PREF_USE_CONTACTS, "Keine")
        assertEquals(false to false, stored())
        row(Settings.PREF_USE_CONTACTS).assert(says("Keine"))
    }

    @Test fun alwaysShowIsOneChoiceForTwoSwitches() {
        fun always() = prefs.getBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, false)
        fun notWeb() = prefs.getBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT, false)
        page()
        open("suggest", seldom = true)
        choose(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, "Immer")
        assertTrue(always() && !notWeb())
        choose(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, "Immer, außer im Web")
        assertTrue(always() && notWeb())
        row(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS).assert(says("Immer, außer im Web"))
        choose(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, "Wie die App will")
        assertFalse(always())
        assertTrue(notWeb(), "the second switch keeps its value for later")
    }

    @Test fun showsTheTextsOfTheConcept() {
        page()
        assertShows("Tippen & Korrektur", "Was die Tastatur verbessert, vorschlägt und lernt.", "Autokorrektur", "Aus", "Behutsam", "Mutig",
            "Was korrigiert wird", "Zurücknehmen", "Vorschläge", "Leerzeichen und Satzanfang", "Wörter und Gedächtnis", "Wörterbücher, Gelerntes")
        open("correct", seldom = true)
        assertShows("Satz mitlesen", "Entscheidet nach dem ganzen Satz, auch ein Wort später", "Satzzeichen ergänzen", "Vertauschte Buchstaben",
            "Umlaut-Wörter behalten", "mochte bleibt mochte", "Abkürzungen erweitern", "Formatwächter", "In Apps erzwingen", "Selten gebraucht · 8",
            "Nachkorrektur im Satz", "Vertrauen", "Korrektur mit Folgewörtern", "Slang und Denglisch lernen", "Richtige Wörter nie ändern",
            "Großgeschriebene Vorschläge einsetzen", "Auch in Feldern, die es nicht verlangen", "Anstößige Wörter sperren")
        open("undo")
        assertShows("Rücktaste nimmt zurück", "Rückgängig-Chip", "Zurückgenommenes merken", "Meine Tippfehler lernen")
        assertSummary("undo", "2 von 4 an")
        click(AgentPreferences.AUTOCORRECT_LEARN_TYPOS)
        assertSummary("undo", "3 von 4 an")
        open("suggest")
        assertShows("Wortvorschläge", "Nächstes Wort", "Korrektur hervorheben", "Emojis", "E-Mail-Domains", "Namen", "Persönliche Vorschläge")
        open("space")
        assertShows("Satzanfang groß", "Doppeltipp macht einen Punkt", "Leerzeichen nach Vorschlag", "Leerzeichen nach Punkt")
        open("words")
        assertShows("Persönliches Wörterbuch", "Gelernte Wörter", "Was ich mir gemerkt habe", "Neue Wörter aufnehmen", "Lernen pausieren", "Wörterbücher")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theChosenLevelIsLit() {
        prefs.edit().putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, true).commit() // "Behutsam"
        page()
        val image = capture("settings-area_typing-gentle")
        val look = BlockSettingsLook.current(app)
        val gentle = level("gentle").fetchSemanticsNode().boundsInRoot
        assertClose(look.lit.toArgb(), image.getPixel(gentle.left.toInt() + 8, gentle.center.y.toInt()), 3)
        val bold = level("bold").fetchSemanticsNode().boundsInRoot
        assertClose(look.stone.toArgb(), image.getPixel(bold.left.toInt() + 8, bold.center.y.toInt()), 3)
    }
}

/** Twelve words in the personal dictionary. */
class FakeUserDictionary : ContentProvider() {
    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor =
        MatrixCursor(arrayOf(UserDictionary.Words._ID)).apply { repeat(12) { addRow(arrayOf<Any>(it)) } }
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
