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
        val cached = conn.getTextBeforeCursor(LOOKBACK, 0) ?: return null
        if (!cached.contains('@')) return null
        val completions = SmartFieldDetector.emailDomainCompletions(cached, limit = 4)
        if (completions.isEmpty()) return null
        val shownFor = cached.toString().takeLastWhile { !it.isWhitespace() }
        val chips = completions.map { (label, suffix) ->
            KeyboardCommands.Chip(label, label) {
                if (ime.agentEditorGeneration != generation) return@Chip
                if (ime.agentEditorController.isBlockingInput || LockState.isLocked(ime)) return@Chip
                // stage 119: the word being typed ("max@") ends first and the address is written as a whole. Committed past InputLogic,
                // the domain replaced it ("gmail.com" was left), and a second tap added the domain again.
                val token = ime.getAgentTextBeforeCursor(LOOKBACK)?.toString().orEmpty().takeLastWhile { !it.isWhitespace() }
                if (token != shownFor) return@Chip
                ime.replaceCommandText(token, token + suffix, ime.agentCommandCursor)
            }
        }
        return KeyboardCommands.rowFor(parent, chips)
    }
}
