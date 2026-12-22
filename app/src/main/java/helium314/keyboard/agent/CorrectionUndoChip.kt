// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.view.View
import android.view.ViewGroup
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings

/**
 * Reversible one-tap undo chip shown in the suggestion strip right after an automatic correction
 * or retroactive sentence repair (Stages 104/105).
 *
 * Clears automatically as soon as the user types a new character, moves the cursor, changes fields, or taps the chip;
 * shown and acted on only while a Backspace takes the correction back (review N3).
 * Never shown in password, incognito, or locked fields, and never logs word content.
 */
object CorrectionUndoChip {
    enum class Kind { AUTOCORRECT, RETRO }

    private data class Offer(
        val original: String,
        val replacement: String,
        val kind: Kind,
        val generation: Long,
    )

    @Volatile private var current: Offer? = null
    /** The offer whose chip lit up already (stage 115c): a strip update that shows it again does not flash it again. */
    @Volatile private var flashed: Offer? = null
    /** Lights the chip up (stage 115c, Block look only); tests count the calls. */
    internal var flash: (View) -> Unit = { row ->
        helium314.keyboard.latin.suggestions.BlockStrip.palette()?.let {
            helium314.keyboard.latin.suggestions.BlockStrip.flashCorrection(row, it, KeyboardCommands.chipFill(muted = true))
        }
    }

    /** Record an undoable correction for the current editor session [generation]. */
    @JvmStatic
    fun offer(original: String, replacement: String, kind: Kind, generation: Long) {
        if (original.isEmpty() || original == replacement) return
        current = Offer(original, replacement, kind, generation)
    }

    /** Clear any pending undo chip (called on new typing, field change, or after revert). */
    @JvmStatic
    fun clear() {
        current = null
        flashed = null // keeps no words beyond the offer
    }

    @JvmStatic
    fun hasOffer(): Boolean = current != null

    /** Build the compact one-tap revert chip if an active offer matches the current field and settings. */
    @JvmStatic
    fun createChipView(ime: LatinIME, parent: ViewGroup): View? {
        val offer = current ?: return null
        val settings = Settings.getValues()
        if (!settings.mReactiveCorrectionUndoChip || !settings.mBackspaceRevertsAutocorrect) {
            current = null
            return null
        }
        if (offer.generation != ime.agentEditorGeneration) {
            current = null
            return null
        }
        if (FormatGuardChips.isBlocked(settings, ime.currentInputEditorInfo)
            || ime.agentEditorController.isBlockingInput
            || LockState.isLocked(ime)) {
            current = null
            return null
        }
        // review N3: only while its Backspace takes the correction back; a cursor move ends that
        if (!ime.canTakeBackCorrection(offer.kind == Kind.RETRO, offer.replacement)) {
            current = null
            return null
        }
        val labelText = offer.original.trim().let {
            if (it.length > 22) it.take(21) + "…" else it
        }
        val chip = KeyboardCommands.Chip(
            "↩ $labelText",
            "↩ $labelText",
            kind = KeyboardCommands.Chip.Kind.MUTED,
        ) {
            val active = current ?: return@Chip
            if (active.generation != ime.agentEditorGeneration
                || !ime.canTakeBackCorrection(active.kind == Kind.RETRO, active.replacement)) {
                current = null
                return@Chip
            }
            current = null
            ime.onEvent(
                Event.createSoftwareKeypressEvent(
                    KeyCode.DELETE, 0, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false
                )
            )
        }
        val row = KeyboardCommands.rowFor(parent, listOf(chip))
        // stage 115c: in the Block look the chip of a correction lights up once as it appears, as the corrected word of the preview
        if (flashed !== offer) {
            flashed = offer
            flash(row)
        }
        return row
    }
}
