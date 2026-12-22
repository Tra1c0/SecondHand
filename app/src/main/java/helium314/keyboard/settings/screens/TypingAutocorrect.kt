// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings

/**
 * Stage 38c: the three autocorrect levels of the typing page, mapped onto existing preferences.
 * A level matches when the preferences are as listed; picking a level writes exactly these keys.
 * - OFF: `auto_correction` off (everything else is kept for when it is switched on again).
 * - GENTLE: `auto_correction` on, "Richtige Wörter nie ändern" on, "Umlaut-Wörter behalten" on,
 *   confidence in HeliBoard's band "Mäßig" (at most 0.40; outside it is set to the default 0.24).
 * - BOLD: `auto_correction` on, "Richtige Wörter nie ändern" off, confidence in the band
 *   "Sehr stark" (above 0.80; outside it is set to 0.9). The umlaut rule stays as it is.
 * Other combinations (for example HeliBoard's defaults) match no level ("Eigene Einstellung").
 */
object TypingAutocorrect {
    enum class Level { OFF, GENTLE, BOLD }

    /** Upper end of HeliBoard's confidence label "Mäßig" (TextCorrectionScreen). */
    const val MODEST_MAX = 0.40f
    /** Above this HeliBoard's confidence label is "Sehr stark". */
    const val VERY_STRONG_ABOVE = 0.80f
    const val GENTLE_CONFIDENCE = Defaults.PREF_AUTO_CORRECT_CONFIDENCE
    const val BOLD_CONFIDENCE = 0.9f

    private fun confidence(prefs: SharedPreferences) =
        prefs.getFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, Defaults.PREF_AUTO_CORRECT_CONFIDENCE)
    private fun keepValid(prefs: SharedPreferences) = prefs.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, false)
    private fun keepUmlaut(prefs: SharedPreferences) = prefs.getBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, true)

    /** The level the preferences describe, or null for a custom combination. */
    fun current(prefs: SharedPreferences): Level? {
        if (!prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)) return Level.OFF
        val c = confidence(prefs)
        return when {
            keepValid(prefs) && keepUmlaut(prefs) && c <= MODEST_MAX -> Level.GENTLE
            !keepValid(prefs) && c > VERY_STRONG_ABOVE -> Level.BOLD
            else -> null
        }
    }

    fun apply(prefs: SharedPreferences, level: Level) {
        val c = confidence(prefs)
        prefs.edit {
            when (level) {
                Level.OFF -> putBoolean(Settings.PREF_AUTO_CORRECTION, false)
                Level.GENTLE -> {
                    putBoolean(Settings.PREF_AUTO_CORRECTION, true)
                    putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, true)
                    putBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, true)
                    if (c > MODEST_MAX) putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, GENTLE_CONFIDENCE)
                }
                Level.BOLD -> {
                    putBoolean(Settings.PREF_AUTO_CORRECTION, true)
                    putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, false)
                    if (c <= VERY_STRONG_ABOVE) putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, BOLD_CONFIDENCE)
                }
            }
        }
    }
}
