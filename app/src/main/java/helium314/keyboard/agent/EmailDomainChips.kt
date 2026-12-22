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
    private const val LOOKBACK = 64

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
        val cached = conn.getTextBeforeCursor(LOOKBACK, 0)?.toString() ?: return null
        if (!cached.contains('@')) return null
        val completions = SmartFieldDetector.emailDomainCompletions(cached, limit = 4)
        if (completions.isEmpty()) return null
        val position = conn.expectedSelectionStart
        val chips = completions.map { (label, suffix) ->
            // review N2: "@" and the typed part of the domain, as written, become the whole domain in one commit
            // (the old commit of the suffix alone replaced a word still composed: "max@" became "gmail.com")
            val typed = cached.takeLast(label.length - suffix.length)
            KeyboardCommands.Chip(label, label) {
                if (ime.agentEditorGeneration != generation) return@Chip
                if (ime.agentEditorController.isBlockingInput || LockState.isLocked(ime)) return@Chip
                ime.agentEditorController.completeTypedText(typed, label, position)
            }
        }
        return KeyboardCommands.rowFor(parent, chips)
    }
}
