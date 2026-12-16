// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.view.View
import android.view.ViewGroup
import dev.agentkeyboard.core.suggest.SmartFieldDetector
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings

/**
 * Reversible one-tap email domain chips shown in the suggestion strip when the user types
 * `<name>@` or `<name>@gm` (Block 4). Never shown in password, incognito, or locked fields.
 */
object EmailDomainChips {
    @Volatile private var sawAtGeneration = -1L

    @JvmStatic
    fun createChipsView(ime: LatinIME, parent: ViewGroup, conn: helium314.keyboard.latin.RichInputConnection): View? {
        val settings = Settings.getValues()
        if (!settings.mSmartFieldDetection) return null
        if (FormatGuardChips.isBlocked(settings, ime.currentInputEditorInfo)
            || ime.agentEditorController.isBlockingInput
            || LockState.isLocked(ime)) return null
        val generation = ime.agentEditorGeneration
        val cp = conn.codePointBeforeCursor
        if (cp == '@'.code) {
            sawAtGeneration = generation
        } else if (sawAtGeneration != generation) {
            return null
        } else if (!Character.isLetterOrDigit(cp) && cp != '.'.code) {
            return null
        }
        val cached = conn.getTextBeforeCursor(48, 0) ?: return null
        if (!cached.contains('@')) return null
        val completions = SmartFieldDetector.emailDomainCompletions(cached, limit = 4)
        if (completions.isEmpty()) return null
        val chips = completions.map { (label, suffix) ->
            KeyboardCommands.Chip(label, label) {
                if (ime.agentEditorGeneration != generation) return@Chip
                if (ime.agentEditorController.isBlockingInput || LockState.isLocked(ime)) return@Chip
                ime.currentInputConnection?.commitText(suffix, 1)
                ime.setNeutralSuggestionStrip()
            }
        }
        return KeyboardCommands.rowFor(parent, chips)
    }
}
