// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import helium314.keyboard.keyboard.FlatStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.utils.LayoutType
import helium314.keyboard.latin.utils.BarTools
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.prefs

/**
 * The Block look as a whole: style, colours, icons, rows, strip and sizes for portrait (the measures of the Flat look of
 * stage 19, which the Block looks share). The values it replaces are kept in a separate file so that the previous strip,
 * rows and sizes can be restored once.
 * It only writes appearance and layout preferences; learning, history and credentials are untouched.
 */
class FlatPreset(
    private val context: Context,
    /** The colours the preset sets: the theme name of a Block look. */
    private val theme: String,
) {
    private val keyboardPrefs: SharedPreferences = context.prefs()
    private val backup: SharedPreferences = context.getSharedPreferences(BACKUP_NAME, Context.MODE_PRIVATE)

    /**
     * What makes it a Block look: style, icons, the same colours by day and night, and the key gap, which the emoji and
     * clipboard pages read (the joints of the keys are fixed). None of it has a setting of its own any more, so [restore]
     * leaves it alone (stage 127).
     */
    fun lookValues(): Map<String, Any> = linkedMapOf(
        Settings.PREF_THEME_STYLE to KeyboardTheme.STYLE_FLAT,
        Settings.PREF_ICON_STYLE to KeyboardTheme.STYLE_FLAT,
        Settings.PREF_THEME_COLORS to theme,
        Settings.PREF_THEME_COLORS_NIGHT to theme,
        Settings.PREF_THEME_DAY_NIGHT to false,
        Settings.PREF_THEME_KEY_BORDERS to true,
    ) + (0..3).associate { createPrefKeyForBooleanSettings(Settings.PREF_KEY_GAP_SCALE_PREFIX, it, 2) to 1f }

    /** The sizes the look is drawn for, in portrait. */
    fun sizeValues(): Map<String, Any> = linkedMapOf(
        portraitKey(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, 2) to heightScale(),
        portraitKey(Settings.PREF_BOTTOM_ROW_SCALE_PREFIX, 2) to FlatStyle.BOTTOM_ROW_SCALE,
        portraitKey(Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX, 2) to 1f,
        portraitKey(Settings.PREF_SIDE_PADDING_SCALE_PREFIX, 3) to FlatStyle.SIDE_PADDING_SCALE,
    )

    /** Every preference value of the preset. */
    fun values(): Map<String, Any> = lookValues() + linkedMapOf(
        Settings.PREF_NAVBAR_COLOR to true,
        Settings.PREF_SHOW_NUMBER_ROW to true,
        Settings.PREF_SHOW_EMOJI_KEY to true,
        Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY to false,
        Settings.PREF_SHOW_HINTS to true,
        // strip: tools while nothing is suggested, words while typing, dictation at the right end
        Settings.PREF_TOOLBAR_MODE to ToolbarMode.EXPANDABLE.name,
        Settings.PREF_AUTO_SHOW_TOOLBAR to true,
        Settings.PREF_AUTO_HIDE_TOOLBAR to true,
        Settings.PREF_TOOLBAR_KEYS to toolbarPref(TOOLBAR_KEYS),
        Settings.PREF_PINNED_TOOLBAR_KEYS to toolbarPref(PINNED_KEYS),
        // stage 85: the fixed bar of the mode above holds the same four tools (the backup restores the bar the user had, or none)
        AgentPreferences.BAR_TOOLS to BarTools.format(BarTools.migrate(TOOLBAR_KEYS, PINNED_KEYS)),
        // clipboard header: back and title are fixed, these keys follow as round buttons
        Settings.PREF_CLIPBOARD_TOOLBAR_KEYS to toolbarPref(CLIPBOARD_KEYS, withCloseHistory = true),
        Settings.PREF_LAYOUT_PREFIX + LayoutType.FUNCTIONAL.name to FUNCTIONAL_LAYOUT,
        Settings.PREF_FONT_SCALE to 1f,
        Settings.PREF_HINT_FONT_SCALE to 1f,
    ) + sizeValues()

    val canRestore: Boolean get() = backup.getBoolean(BACKUP_PRESENT, false)

    /** True while every value of the preset is set as [apply] writes it (stage 38h highlights the card). */
    fun isApplied(): Boolean {
        val current = keyboardPrefs.all
        return values().all { (key, value) ->
            val now = current[key]
            if (value is Float) now is Float && kotlin.math.abs(now - value) < 1e-4f else now == value
        }
    }

    fun apply() {
        val values = values()
        saveBackup(values.keys)
        write(values)
    }

    /**
     * Writes [values], some or all of the preset's, without a backup. [wait]: until they are on the disk; not at the start of the
     * app, where the settings of an update may still be on their way there and the main thread would wait for those too.
     */
    internal fun write(values: Map<String, Any>, wait: Boolean = true) {
        val edit = keyboardPrefs.edit()
        values.forEach { (key, value) -> edit.put(key, value) }
        if (wait) check(edit.commit()) else edit.apply()
        reload()
    }

    /**
     * Puts back the strip, rows and sizes [apply] replaced, including "was not set", and forgets the backup. The look itself
     * stays: the backup may hold a design that no longer exists.
     */
    fun restore() {
        check(canRestore)
        val edit = keyboardPrefs.edit()
        // only keys that were backed up; a key added by a newer preset and never applied is left alone
        val known = backup.getStringSet(BACKUP_KEYS, null) ?: values().keys
        (known - lookValues().keys).forEach { key ->
            val old = backup.all[VALUE_PREFIX + key]
            if (old == null) edit.remove(key) else edit.put(key, old)
        }
        check(edit.commit())
        check(backup.edit().clear().commit())
        reload()
    }

    /**
     * Remembers the current value of every key that is not in the backup yet. The first apply
     * stores all of them; a later apply only adds keys that a newer version of the preset brought.
     * So restore always returns to the values before the first apply.
     */
    private fun saveBackup(keys: Set<String>) {
        val known = backup.getStringSet(BACKUP_KEYS, emptySet()).orEmpty()
        val added = keys - known
        if (added.isEmpty() && canRestore) return
        val current = keyboardPrefs.all
        val edit = backup.edit().putBoolean(BACKUP_PRESENT, true).putStringSet(BACKUP_KEYS, known + added)
        added.forEach { key -> current[key]?.let { edit.put(VALUE_PREFIX + key, it) } }
        check(edit.commit())
    }

    /** Scale that makes the key area [FlatStyle.HEIGHT_TO_WIDTH] of the portrait width high. */
    private fun heightScale(): Float {
        // the values differ in landscape; the scale is stored for portrait, so read the portrait ones
        val portrait = Configuration(context.resources.configuration).apply { orientation = Configuration.ORIENTATION_PORTRAIT }
        val resources = context.createConfigurationContext(portrait).resources
        val metrics = context.resources.displayMetrics
        val width = minOf(metrics.widthPixels, metrics.heightPixels)
        val height = maxOf(metrics.widthPixels, metrics.heightPixels)
        return heightScale(
            width, height,
            defaultHeight = resources.getDimension(R.dimen.config_default_keyboard_height),
            maxHeightFraction = resources.getFraction(R.fraction.config_max_keyboard_height, 1, 1),
            minHeightFraction = resources.getFraction(R.fraction.config_min_keyboard_height, 1, 1),
        )
    }

    private fun reload() {
        KeyboardIconsSet.needsReload = true
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    companion object {
        const val BACKUP_NAME = "agent_flat_preset_backup"
        const val FUNCTIONAL_LAYOUT = "functional_keys_flat"
        private const val BACKUP_PRESENT = "present"
        private const val BACKUP_KEYS = "keys"
        private const val VALUE_PREFIX = "value:"
        private const val NUMBER_ROW_HEIGHT_FACTOR = 1.33f // as in ResourceUtils.getDefaultKeyboardHeight
        private const val MIN_SCALE = 0.3f // range of the height setting
        private const val MAX_SCALE = 1.5f

        val TOOLBAR_KEYS = listOf(ToolbarKey.CLIPBOARD, ToolbarKey.EMOJI, ToolbarKey.AGENT)
        val PINNED_KEYS = listOf(ToolbarKey.DICTATE)
        val CLIPBOARD_KEYS = listOf(ToolbarKey.CLEAR_CLIPBOARD, ToolbarKey.SETTINGS)

        /**
         * Same format as the toolbar settings write: the enabled keys first and in order, then all others.
         * Only the clipboard list knows the key that closes the clipboard view.
         */
        private fun toolbarPref(enabled: List<ToolbarKey>, withCloseHistory: Boolean = false): String =
            (enabled.map { it to true } + ToolbarKey.entries
                .filterNot { it in enabled || (it == ToolbarKey.CLOSE_HISTORY && !withCloseHistory) }.map { it to false })
                .joinToString(Separators.ENTRY) { (key, on) -> key.name + Separators.KV + on }

        private fun portraitKey(prefix: String, conditions: Int) = createPrefKeyForBooleanSettings(prefix, 0, conditions)

        private fun SharedPreferences.Editor.put(key: String, value: Any) {
            when (value) {
                is String -> putString(key, value)
                is Boolean -> putBoolean(key, value)
                is Float -> putFloat(key, value)
                else -> error("unsupported preference type")
            }
        }

        /**
         * Mirrors ResourceUtils.getDefaultKeyboardHeight with a number row for a portrait screen.
         * A negative [minHeightFraction] is relative to the width, as in the resource.
         */
        fun heightScale(width: Int, height: Int, defaultHeight: Float, maxHeightFraction: Float, minHeightFraction: Float): Float {
            val maxHeight = maxHeightFraction * height
            val minHeight = if (minHeightFraction < 0) -minHeightFraction * width else minHeightFraction * height
            val base = (defaultHeight * NUMBER_ROW_HEIGHT_FACTOR).coerceAtMost(maxHeight).coerceAtLeast(minHeight).toInt()
            if (base <= 0) return 1f
            return (FlatStyle.HEIGHT_TO_WIDTH * width / base).coerceIn(MIN_SCALE, MAX_SCALE)
        }
    }
}
