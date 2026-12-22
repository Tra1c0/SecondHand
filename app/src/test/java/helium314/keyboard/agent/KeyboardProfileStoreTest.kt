// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.content.Context
import dev.agentkeyboard.core.*
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardActionListener.SwipeAction
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.prefs
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.*
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class KeyboardProfileStoreTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val prefs get() = app.prefs()
    private val store get() = KeyboardProfileStore(app)

    @Before fun clear() {
        prefs.edit().clear().commit()
        app.getSharedPreferences(KeyboardProfileStore.STORAGE_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun designRoundTripDoesNotChangeLearningOrOtherAreas() {
        prefs.edit().putString(Settings.PREF_THEME_COLORS, BlockStyle.Look.TANNE.theme).putFloat(Settings.PREF_FONT_SCALE, 1.25f)
            .putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false).commit()
        store.saveCurrent(ProfileGroup.DESIGN)
        prefs.edit().putString(Settings.PREF_THEME_COLORS, BlockStyle.Look.TINTE.theme)
            .putBoolean(Settings.PREF_SHOW_NUMBER_ROW, true).commit()
        store.restoreSaved(ProfileGroup.DESIGN)
        // by day and by night the same look
        assertEquals(BlockStyle.Look.TANNE.theme, prefs.getString(Settings.PREF_THEME_COLORS, null))
        assertEquals(BlockStyle.Look.TANNE.theme, prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, null))
        assertEquals(1.25f, prefs.getFloat(Settings.PREF_FONT_SCALE, 0f))
        assertTrue(prefs.getBoolean(Settings.PREF_SHOW_NUMBER_ROW, false))
        assertFalse(prefs.getBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true))
    }

    @Test fun resetKeepsSavedProfileAndOtherPreferences() {
        prefs.edit().putString(Settings.PREF_THEME_COLORS, BlockStyle.Look.TANNE.theme).putFloat(BlockLooks.HEIGHT_KEY, 1.3f).commit()
        store.saveCurrent(ProfileGroup.DESIGN)
        store.reset(ProfileGroup.DESIGN)
        assertEquals(BlockLooks.DEFAULT, BlockLooks.current(prefs))
        // the height the look is drawn for, not HeliBoard's default
        assertEquals(FlatPreset(app, BlockLooks.DEFAULT.theme).sizeValues()[BlockLooks.HEIGHT_KEY], prefs.getFloat(BlockLooks.HEIGHT_KEY, 0f))
        assertTrue(store.hasSaved(ProfileGroup.DESIGN))
        store.restoreSaved(ProfileGroup.DESIGN)
        assertEquals(BlockStyle.Look.TANNE, BlockLooks.current(prefs))
        assertEquals(1.3f, prefs.getFloat(BlockLooks.HEIGHT_KEY, 0f))
    }

    @Test fun keyArrangementRestoresWithoutChangingDesignOrLanguages() {
        val languageSetting = SettingsSubtype(Locale.ENGLISH, "").toPref()
        prefs.edit().putBoolean(Settings.PREF_SHOW_NUMBER_ROW, true)
            .putBoolean(Settings.PREF_SHOW_EMOJI_KEY, true).putString(Settings.PREF_ENABLED_SUBTYPES, languageSetting).commit()
        store.saveCurrent(ProfileGroup.LAYOUT)
        prefs.edit().putBoolean(Settings.PREF_SHOW_NUMBER_ROW, false)
            .putString(Settings.PREF_THEME_COLORS, BlockStyle.Look.TINTE.theme).commit()
        store.restoreSaved(ProfileGroup.LAYOUT)
        assertTrue(prefs.getBoolean(Settings.PREF_SHOW_NUMBER_ROW, false))
        assertTrue(prefs.getBoolean(Settings.PREF_SHOW_EMOJI_KEY, false))
        assertEquals(languageSetting, prefs.getString(Settings.PREF_ENABLED_SUBTYPES, null))
        assertEquals(BlockStyle.Look.TINTE, BlockLooks.current(prefs))
    }

    @Test fun rejectedImportCannotChangeCurrentOrSavedPreferences() {
        store.saveCurrent(ProfileGroup.DESIGN)
        val original = store.exportSaved(ProfileGroup.DESIGN)!!
        val before = prefs.all.toMap()
        for (bad in listOf(
            original.replace("\"formatVersion\":2", "\"formatVersion\":99"),
            original.replace("\"font_scale\":1.0", "\"font_scale\":9999"),
            original.replace("\"values\":{", "\"values\":{\"use_personalized_dicts\":true,"),
            original.replace("\"font_scale\":1.0", "\"font_scale\":\"1.0\""),
            original.replace("\"${BlockLooks.DEFAULT.theme}\"", "\"pastel\""),
            "[broken", " ".repeat(16_385),
        )) {
            assertFails { store.importSaved(bad) }
            assertEquals(original, store.exportSaved(ProfileGroup.DESIGN))
            assertEquals(before, prefs.all)
        }
    }

    @Test fun gesturesRestoreIndependentlyAndRejectUnsupportedActions() {
        prefs.edit().putString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, SwipeAction.SWITCH_LANGUAGE.name)
            .putString(Settings.PREF_SPACE_VERTICAL_SWIPE, SwipeAction.HIDE_KEYBOARD.name).commit()
        store.saveCurrent(ProfileGroup.GESTURES)
        val saved = store.exportSaved(ProfileGroup.GESTURES)!!
        store.reset(ProfileGroup.GESTURES)
        assertEquals(SwipeAction.MOVE_CURSOR.name, prefs.getString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, null))
        store.restoreSaved(ProfileGroup.GESTURES)
        assertEquals(SwipeAction.SWITCH_LANGUAGE.name, prefs.getString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, null))
        assertEquals(SwipeAction.HIDE_KEYBOARD.name, prefs.getString(Settings.PREF_SPACE_VERTICAL_SWIPE, null))
        assertFails { store.importSaved(saved.replace(SwipeAction.SWITCH_LANGUAGE.name, "EXECUTE_ARBITRARY_CODE")) }
        assertEquals(saved, store.exportSaved(ProfileGroup.GESTURES))
    }

    @Test fun exportsContainOnlyVersionedAllowlistedConfiguration() {
        prefs.edit().putString("api_key", "never-export-this").putString("typing_history", "private").commit()
        store.saveCurrent(ProfileGroup.DESIGN)
        val encoded = store.exportSaved(ProfileGroup.DESIGN)!!
        assertFalse(encoded.contains("never-export-this"))
        assertFalse(encoded.contains("typing_history"))
        store.importSaved(encoded)
        assertEquals(ProfileGroup.DESIGN, store.read(ProfileGroup.DESIGN)!!.group)
    }

    @Test fun versionOneGesturesMigrateWithoutOptingIntoWheel() {
        val legacy = """{"formatVersion":1,"group":"GESTURES","values":{"horizontal_space_swipe":"MOVE_CURSOR","vertical_space_swipe":"NONE","delete_swipe":true}}"""
        store.importSaved(legacy)
        val migrated = store.read(ProfileGroup.GESTURES)!!
        assertEquals(2, migrated.formatVersion)
        assertEquals(PreferenceValue.Flag(false), migrated.values[AgentPreferences.SPACE_LONG_PRESS])
        prefs.edit().putBoolean(AgentPreferences.SPACE_LONG_PRESS, true).commit()
        store.restoreSaved(ProfileGroup.GESTURES)
        assertFalse(prefs.getBoolean(AgentPreferences.SPACE_LONG_PRESS, true))
        store.saveCurrent(ProfileGroup.GESTURES)
        val current = store.exportSaved(ProfileGroup.GESTURES)!!
        assertFails { store.importSaved(current.replace("\"formatVersion\":2", "\"formatVersion\":1")) }
    }

    @Test fun importingIntoTheWrongAreaCannotChangeAnySavedOrActiveProfile() {
        store.saveCurrent(ProfileGroup.DESIGN)
        store.saveCurrent(ProfileGroup.LAYOUT)
        val design = store.exportSaved(ProfileGroup.DESIGN)
        val layout = store.exportSaved(ProfileGroup.LAYOUT)!!
        val before = prefs.all.toMap()
        assertFails { store.importSaved(layout, ProfileGroup.DESIGN) }
        assertEquals(design, store.exportSaved(ProfileGroup.DESIGN))
        assertEquals(layout, store.exportSaved(ProfileGroup.LAYOUT))
        assertEquals(before, prefs.all)
    }

    @Test fun matchesCurrentIsFalseInsteadOfThrowingForAValueOutsideTheBindings() {
        store.saveCurrent(ProfileGroup.GESTURES)
        assertTrue(store.matchesCurrent(ProfileGroup.GESTURES))
        // e.g. from a restored backup of a newer or older version: capture() fails its validation
        prefs.edit().putString(Settings.PREF_SPACE_HORIZONTAL_SWIPE, SwipeAction.HIDE_KEYBOARD.name).commit()
        assertFails { store.capture(ProfileGroup.GESTURES) }
        assertFalse(store.matchesCurrent(ProfileGroup.GESTURES))
        // a group without a saved profile never matches
        assertFalse(store.matchesCurrent(ProfileGroup.LAYOUT))
    }

    /** Stage 127: a profile from before holds a design that no longer exists; it brings its size and light, not its look. */
    @Test fun aProfileWithAnotherDesignKeepsTheLookThatIsSet() {
        BlockLooks.select(app, BlockStyle.Look.TINTE)
        val gap = createPrefKeyForBooleanSettings(Settings.PREF_KEY_GAP_SCALE_PREFIX, 0, 2)
        val rgb = RgbSettings(enabled = true).encode()
        val own = """{"formatVersion":2,"group":"DESIGN","values":{"theme_style":"Rounded","icon_style":"Rounded","theme_auto_day_night":true,
            "theme_colors":"agent-design-d1","theme_colors_night":"MeinNacht","theme_key_borders":true,"agent_key_corner_radius":14.0,"agent_key_font":"medium",
            "${BlockLooks.HEIGHT_KEY}":0.35,"$gap":1.6,"font_scale":1.15,"${RgbLighting.PREF}":"$rgb"}}""".replace("\n", "")
        // the keys of the text are the ones the store knew
        listOf(Settings.PREF_THEME_STYLE, Settings.PREF_ICON_STYLE, Settings.PREF_THEME_DAY_NIGHT, Settings.PREF_THEME_COLORS,
            Settings.PREF_THEME_COLORS_NIGHT, Settings.PREF_THEME_KEY_BORDERS).forEach { assertTrue("\"$it\"" in own, it) }
        store.importSaved(own)
        assertFalse(store.matchesCurrent(ProfileGroup.DESIGN))
        store.restoreSaved(ProfileGroup.DESIGN)
        assertEquals(BlockStyle.Look.TINTE.theme, prefs.getString(Settings.PREF_THEME_COLORS, null))
        assertEquals(BlockStyle.Look.TINTE.theme, prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, null))
        assertEquals(0.35f, prefs.getFloat(BlockLooks.HEIGHT_KEY, 0f))
        assertEquals(1.15f, prefs.getFloat(Settings.PREF_FONT_SCALE, 0f))
        assertTrue(RgbLighting.read(prefs).enabled)
        listOf(Settings.PREF_THEME_STYLE, Settings.PREF_ICON_STYLE, Settings.PREF_THEME_DAY_NIGHT, gap, "agent_key_corner_radius", "agent_key_font")
            .forEach { assertFalse(prefs.contains(it), it) }
        assertTrue(store.matchesCurrent(ProfileGroup.DESIGN))

        // a profile that was saved with a Block look brings it back
        store.importSaved(own.replace("agent-design-d1", BlockStyle.Look.BERNSTEIN.theme))
        store.restoreSaved(ProfileGroup.DESIGN)
        assertEquals(BlockStyle.Look.BERNSTEIN, BlockLooks.current(prefs))
    }

    @Test fun theOldestProfilesStillImport() {
        // stage 10: style, borders and font size only; a missing light stays as it is, a missing height is the look's own
        store.importSaved("""{"formatVersion":2,"group":"DESIGN","values":{"theme_style":"Material","theme_key_borders":false,"font_scale":1.2}}""")
        store.restoreSaved(ProfileGroup.DESIGN)
        assertEquals(1.2f, prefs.getFloat(Settings.PREF_FONT_SCALE, 0f))
        assertEquals(FlatPreset(app, BlockLooks.DEFAULT.theme).sizeValues()[BlockLooks.HEIGHT_KEY], prefs.getFloat(BlockLooks.HEIGHT_KEY, 0f))
        assertFalse(RgbLighting.read(prefs).enabled)
        assertTrue(store.matchesCurrent(ProfileGroup.DESIGN))

        val encodedRgb = RgbSettings(enabled = true).encode()
        store.importSaved("""{"formatVersion":2,"group":"DESIGN","values":{"theme_style":"Rounded","theme_key_borders":true,"font_scale":0.9,"${RgbLighting.PREF}":"$encodedRgb"}}""")
        store.restoreSaved(ProfileGroup.DESIGN)
        assertTrue(RgbLighting.read(prefs).enabled)

        // unknown key alongside legacy keys is still rejected
        val invalidLegacy = """{"formatVersion":2,"group":"DESIGN","values":{"theme_style":"Material","theme_key_borders":false,"font_scale":1.2,"extra":true}}"""
        assertFails { store.importSaved(invalidLegacy) }
    }
}
