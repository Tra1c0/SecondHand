// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.view.View
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Stage 127: the four Block looks are the only designs. An update, a restored backup and a fresh install all end at one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BlockLooksTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val prefs: SharedPreferences get() = app.prefs()
    private val sizeKeys = FlatPreset(app, BlockLooks.DEFAULT.theme).sizeValues().keys
    private val gapKeys = (0..3).map { createPrefKeyForBooleanSettings(Settings.PREF_KEY_GAP_SCALE_PREFIX, it, 2) }

    /** App.onCreate writes emoji_max_sdk from a background coroutine at an unknown moment (not part of any design). */
    private fun values() = prefs.all.toMap() - Settings.PREF_EMOJI_MAX_SDK

    @Before @After fun clear() {
        prefs.edit().clear().commit()
        app.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun store(vararg values: Pair<String, Any>) {
        val edit = prefs.edit()
        values.forEach { (key, value) ->
            when (value) {
                is String -> edit.putString(key, value)
                is Boolean -> edit.putBoolean(key, value)
                is Float -> edit.putFloat(key, value)
                is Int -> edit.putInt(key, value)
                else -> error("unsupported")
            }
        }
        edit.commit()
    }

    /** An own design as the editor of stage 23 stored and chose it. */
    private fun ownDesign() = arrayOf<Pair<String, Any>>(
        "agent_designs" to """[{"id":"d2","name":"Mein Design 2"}]""", Settings.PREF_USER_COLORS_PREFIX + "agent-design-d2" to "[]",
        Settings.PREF_THEME_STYLE to KeyboardTheme.STYLE_ROUNDED, Settings.PREF_ICON_STYLE to KeyboardTheme.STYLE_ROUNDED,
        Settings.PREF_THEME_COLORS to "agent-design-d2", Settings.PREF_THEME_KEY_BORDERS to true,
        "agent_key_corner_radius" to 14f, "agent_key_font" to "medium", gapKeys[0] to 2.5f, BlockLooks.HEIGHT_KEY to 1.3f,
    )

    private fun assertLook(look: BlockStyle.Look) {
        FlatPreset(app, look.theme).lookValues().forEach { (key, value) -> assertEquals(value, prefs.all[key], key) }
        assertEquals(look, BlockLooks.current(prefs))
        val colors = KeyboardTheme.getColorsForCurrentTheme(app)
        assertTrue(BlockStyle.isActive(colors))
        assertEquals(BlockStyle.palette(look).ground, colors.get(ColorType.MAIN_BACKGROUND))
    }

    @Test fun withoutAnyPreferenceTheKeyboardIsBlock() {
        // before ensure ran, e.g. a process that reads the settings first: the defaults alone are a Block look
        val colors = KeyboardTheme.getColorsForCurrentTheme(app)
        assertTrue(BlockStyle.isActive(colors))
        assertEquals(BlockStyle.Look.WEIN, BlockLooks.current(prefs))
        assertEquals(KeyboardTheme.STYLE_FLAT, colors.themeStyle)
        assertEquals(BlockStyle.palette(BlockStyle.Look.WEIN), BlockStyle.paletteOf(colors))
    }

    @Test fun aFreshInstallStartsWithTheLookAndItsSizesOnly() {
        checkVersionUpgrade(app)
        assertLook(BlockStyle.Look.WEIN)
        FlatPreset(app, BlockLooks.DEFAULT.theme).sizeValues().forEach { (key, value) -> assertEquals(value, prefs.all[key], key) }
        // rows, strip, layouts and fonts keep the defaults of the fork
        val rest = FlatPreset(app, BlockLooks.DEFAULT.theme).let { it.values().keys - it.lookValues().keys - it.sizeValues().keys }
        rest.forEach { assertFalse(prefs.contains(it), it) }
    }

    @Test fun anUpdateReplacesAnOwnDesignAndKeepsStripRowsAndData() {
        store(*ownDesign(), Settings.PREF_VERSION_CODE to 62, Settings.PREF_SHOW_NUMBER_ROW to true, Settings.PREF_FONT_SCALE to 1.1f,
            Settings.PREF_TOOLBAR_KEYS to "UNDO:true", AgentPreferences.BAR_TOOLS to "UNDO", Settings.PREF_THEME_DAY_NIGHT to true)
        val before = values()
        checkVersionUpgrade(app)
        assertLook(BlockStyle.Look.WEIN)
        // another design was drawn for other sizes
        FlatPreset(app, BlockLooks.DEFAULT.theme).sizeValues().forEach { (key, value) -> assertEquals(value, prefs.all[key], key) }
        // (the upstream upgrade adds the keys it knows to the toolbar's list; the owner's own come first, unchanged)
        assertTrue(prefs.getString(Settings.PREF_TOOLBAR_KEYS, null)!!.startsWith("UNDO:true"))
        listOf(Settings.PREF_SHOW_NUMBER_ROW, Settings.PREF_FONT_SCALE, AgentPreferences.BAR_TOOLS)
            .forEach { assertEquals(before[it], prefs.all[it], it) }
        // the stored design is not deleted, only not read any more
        listOf("agent_designs", Settings.PREF_USER_COLORS_PREFIX + "agent-design-d2", "agent_key_corner_radius", "agent_key_font")
            .forEach { assertEquals(before[it], prefs.all[it], it) }
    }

    /** The owner's phone: Block was chosen before the update, sizes and strip were changed by hand since. */
    @Test fun aLookThatIsSetKeepsEverySizeRowAndTool() {
        FlatPreset(app, BlockStyle.Look.TANNE.theme).apply()
        store(Settings.PREF_VERSION_CODE to 62, BlockLooks.HEIGHT_KEY to 0.9f, Settings.PREF_SHOW_NUMBER_ROW to false,
            AgentPreferences.BAR_TOOLS to "UNDO", Settings.PREF_FONT_SCALE to 1.2f)
        val own = values()
        checkVersionUpgrade(app) // the update itself: the upstream upgrade may add keys of its own, but changes none of these
        (FlatPreset(app, BlockStyle.Look.TANNE.theme).values().keys - Settings.PREF_TOOLBAR_KEYS - Settings.PREF_PINNED_TOOLBAR_KEYS -
            Settings.PREF_CLIPBOARD_TOOLBAR_KEYS).forEach { assertEquals(own[it], prefs.all[it], it) }
        val before = values()
        checkVersionUpgrade(app)
        assertEquals(before, values())
        // a gap of the design before is dropped, nothing else
        store(gapKeys[1] to 2.5f)
        checkVersionUpgrade(app)
        assertEquals(before, values())
    }

    @Test fun aBlockLookOnlyByNightIsTheOneThatStays() {
        FlatPreset(app, BlockStyle.Look.BERNSTEIN.theme).apply()
        store(Settings.PREF_THEME_DAY_NIGHT to true, Settings.PREF_THEME_COLORS to KeyboardTheme.THEME_LIGHT, BlockLooks.HEIGHT_KEY to 0.9f)
        BlockLooks.ensure(app)
        assertLook(BlockStyle.Look.BERNSTEIN)
        assertEquals(0.9f, prefs.getFloat(BlockLooks.HEIGHT_KEY, 0f))
    }

    /** The night colours of a look that was left behind are not shown, so they do not bring it back. */
    @Test fun aBlockLookLeftBehindInTheNightColoursDoesNotCount() {
        FlatPreset(app, BlockStyle.Look.BERNSTEIN.theme).apply()
        store(Settings.PREF_THEME_COLORS to KeyboardTheme.THEME_LIGHT, BlockLooks.HEIGHT_KEY to 0.9f)
        assertFalse(prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, true))
        BlockLooks.ensure(app)
        assertLook(BlockStyle.Look.WEIN)
        assertEquals(FlatPreset(app, BlockStyle.Look.WEIN.theme).sizeValues()[BlockLooks.HEIGHT_KEY], prefs.getFloat(BlockLooks.HEIGHT_KEY, 0f))
    }

    /** A backup keeps its version code, so the look has to be checked without an upgrade too. */
    @Test fun aRestoredBackupOfTheSameBuildEndsAtBlock() {
        store(*ownDesign(), Settings.PREF_VERSION_CODE to BuildConfig.VERSION_CODE)
        checkVersionUpgrade(app)
        assertLook(BlockStyle.Look.WEIN)
    }

    @Test fun everyOldDesignEndsAtBlockAndTheSecondRunChangesNothing() {
        val themes = listOf(KeyboardTheme.THEME_LIGHT, KeyboardTheme.THEME_DARK, KeyboardTheme.THEME_FLAT_BLACK, KeyboardTheme.THEME_OCEAN, "MeinSet", "")
        for (theme in themes) for (style in KeyboardTheme.STYLES) {
            prefs.edit().clear().commit()
            store(Settings.PREF_THEME_COLORS to theme, Settings.PREF_THEME_STYLE to style)
            BlockLooks.ensure(app)
            assertLook(BlockStyle.Look.WEIN)
            // the first run is done: sizes changed by hand after it stay
            store(BlockLooks.HEIGHT_KEY to 0.8f)
            val once = values()
            BlockLooks.ensure(app)
            assertEquals(once, values(), "$theme/$style")
        }
    }

    @Test fun choosingALookWritesTheColoursAndNothingElse() {
        BlockLooks.ensure(app)
        val before = values()
        val colours = setOf(Settings.PREF_THEME_COLORS, Settings.PREF_THEME_COLORS_NIGHT)
        for (look in BlockStyle.Look.entries.reversed()) {
            BlockLooks.select(app, look)
            assertLook(look)
            assertEquals(before - colours, values() - colours)
        }
        assertTrue(sizeKeys.all { it in before })
    }

    /** The image of an older design stays on the phone; no Block look draws it. */
    @Test fun anOldBackgroundImageIsNotDrawn() {
        val file = Settings.getCustomBackgroundFile(app, false, false).apply { parentFile?.mkdirs() }
        try {
            file.outputStream().use { Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Settings.clearCachedBackgroundImages()
            BlockLooks.ensure(app)
            val view = View(app).apply { layout(0, 0, 8, 8) }
            KeyboardTheme.getColorsForCurrentTheme(app).setBackground(view, ColorType.MAIN_BACKGROUND)
            assertFalse(view.background is BitmapDrawable, "the image is the background: ${view.background}")
        } finally {
            file.delete()
            Settings.clearCachedBackgroundImages()
        }
    }
}
