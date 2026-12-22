// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.prefs

/**
 * Stage 127: the four Block looks are the only designs of the keyboard. The old ones (colour themes, day/night pairs, the
 * Flat template, own designs) have no way into the settings any more; [ensure] moves what is stored to a Block look, so an
 * update, a restored backup and a fresh install all end here. HeliBoard's own theme code stays as it is, but is not reached.
 */
object BlockLooks {
    /** The look of a fresh install, and of one that showed no Block look before. */
    val DEFAULT = BlockStyle.look(BlockStyle.DEFAULT_THEME)!!

    /** Portrait key height (HeliBoard's scale preference) and the range its slider offers. */
    val HEIGHT_KEY: String = createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, 0, 2)
    val HEIGHT_RANGE = 0.3f..1.5f

    /** The look that is chosen now. */
    fun current(prefs: SharedPreferences): BlockStyle.Look =
        BlockStyle.look(prefs.getString(Settings.PREF_THEME_COLORS, Defaults.PREF_THEME_COLORS)) ?: DEFAULT

    /** Chooses [look]. Only the colours change: sizes, rows and the strip stay as they are. */
    fun select(context: Context, look: BlockStyle.Look) {
        context.prefs().edit {
            putString(Settings.PREF_THEME_COLORS, look.theme)
            putString(Settings.PREF_THEME_COLORS_NIGHT, look.theme)
        }
        KeyboardSwitcher.getInstance().setThemeNeedsReload()
    }

    /**
     * Makes sure that a Block look is set; runs at every start of the app and after a restored backup, and changes nothing once
     * it is. A look that is set already keeps every size; one that replaces another design also brings the sizes it is drawn
     * for. Strip, rows, layouts and fonts stay as they are. The stored own designs are not read any more and not deleted.
     */
    fun ensure(context: Context) {
        val prefs = context.prefs()
        // the night colours only count while they are shown: they stay behind when another design is chosen for the day
        val byNight = prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, true)
        val stored = BlockStyle.look(prefs.getString(Settings.PREF_THEME_COLORS, null))
            ?: BlockStyle.look(prefs.getString(Settings.PREF_THEME_COLORS_NIGHT, null)).takeIf { byNight }
        val preset = FlatPreset(context, (stored ?: DEFAULT).theme)
        val look = preset.lookValues()
        val all = prefs.all
        if (look.all { (key, value) -> all[key] == value }) return
        // a phone whose storage is full must not lose its keyboard over the look: nothing is thrown, the next start tries again
        preset.write(if (stored != null) look else look + preset.sizeValues(), wait = false)
    }
}
