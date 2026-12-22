// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import dev.agentkeyboard.core.charart.TextColumns
import dev.agentkeyboard.core.rail.RailFan
import dev.agentkeyboard.core.rail.RailLevel
import dev.agentkeyboard.core.rail.RailWords
import dev.agentkeyboard.core.rail.SwipeRail
import dev.agentkeyboard.core.rail.TextUnits
import helium314.keyboard.keyboard.FanStone
import helium314.keyboard.keyboard.RailStage
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants

/**
 * Stage 133: a swipe on the space bar or the delete key while its key is a rail (docs/WISCH-KONZEPT.md, section 5). It stands between
 * the finger's logic ([SwipeRail]), what is shown ([RailStage]) and the editor ([Host], the key listener). The letters stay with the
 * listener's [dev.agentkeyboard.core.CursorTrack]; the steps (word, sentence, everything), the cancelling, the running at an end and
 * the fan of the space bar are here. One finger at a time. Only the lengths of words reach the stage, no text.
 */
class SwipeRailControl(private val host: Host) {
    interface Host {
        /** What shows the keyboard the finger is on; null: no rail there. */
        val stage: RailStage?
        val selectionStart: Int
        val selectionEnd: Int
        fun textBefore(n: Int): CharSequence?
        fun marked(): CharSequence?
        fun select(start: Int, end: Int)
        /** The field the swipe began in is still there and may be changed. */
        val live: Boolean
        /** The cursor or the start of the marking runs on by [n] letters, negative: to the left on the screen. False: there is no more text that way. */
        fun letters(n: Int): Boolean
        /** The cursor runs on by [n] lines, negative: up. False: it is in the last one that way. */
        fun lines(n: Int): Boolean
        /** An arrow key may have been answered: goes on with what waits for it. False: nothing waits any more. */
        fun settle(): Boolean
        fun feel(what: Feel)
    }

    /** What the finger feels: a word, a sentence or a stone of the fan; another step of the rail; the steps open or the swipe is cancelled. */
    enum class Feel { STEP, LEVEL, BIG }

    /** Who takes the finger's way: the letters, the letters from a new start, or the steps. */
    enum class Way { LETTERS, LETTERS_AGAIN, TAKEN }

    private var rail: SwipeRail? = null
    private var stage: RailStage? = null
    private var pointer = -1
    private var mirrored = false
    private var startX = 0f
    private var startY = 0f
    private var x = 0f
    private var y = 0f
    /** The selection before the swipe: cancelling gives it back. */
    private var firstStart = 0
    private var firstEnd = 0
    private var kept = 0
    private var glide = 0f
    private var spans = IntArray(0)
    private var marked = 0

    /** The delete swipe asks to delete nothing: the lift must not delete. */
    val cancelled: Boolean get() = rail?.level == RailLevel.CANCEL

    val isOpen: Boolean get() = rail != null

    /** The swipe ends without a lift: what it marked is given back. */
    fun giveUp() { if (rail != null) select(firstStart) }

    /** Whether a swipe on the key with [code] gets a rail now. */
    fun available(code: Int): Boolean = host.stage?.layout(code) != null

    /**
     * Finger [pointer] swipes on the key with [code]; it is ([dx], [dy]) px from where it touched down. [multiLine]: the ends at the top
     * and the bottom run through the lines. [steps]: the text is known and may be measured. [mirrored]: text from right to left.
     */
    fun begin(pointer: Int, code: Int, dx: Int, dy: Int, multiLine: Boolean, steps: Boolean, mirrored: Boolean): Boolean {
        close()
        val stage = host.stage ?: return false
        val layout = stage.layout(code) ?: return false
        val finger = stage.finger(pointer) ?: return false
        this.pointer = pointer
        this.stage = stage
        this.mirrored = mirrored
        startX = finger.x - dx; startY = finger.y - dy
        x = finger.x; y = finger.y
        firstStart = host.selectionStart; firstEnd = host.selectionEnd
        kept = firstStart
        glide = 0f
        rail = SwipeRail(layout, startX, startY, multiLine, steps && code != Constants.CODE_SPACE)
        stage.begin(rail!!, x, y, mirrored)
        stage.words(spans, marked)
        return true
    }

    /** The finger is ([dx], [dy]) px from where it touched down. */
    fun move(dx: Float, dy: Float): Way {
        val rail = rail ?: return Way.LETTERS
        x = startX + dx; y = startY + dy
        val was = rail.level
        val opened = rail.open
        val changed = rail.move(x, y)
        if (changed) {
            if (rail.level == RailLevel.CANCEL) {
                kept = host.selectionStart
                select(firstStart)
            } else if (was == RailLevel.CANCEL) select(kept)
            rail.marks = host.selectionStart < host.selectionEnd
            host.feel(if (rail.level == RailLevel.CANCEL || rail.open && !opened) Feel.BIG else Feel.LEVEL)
        }
        stage?.moved(x, y)
        if (rail.running) time()
        return when (rail.level) {
            RailLevel.LETTER -> if (changed) Way.LETTERS_AGAIN else Way.LETTERS
            RailLevel.CANCEL -> Way.TAKEN
            else -> {
                val n = rail.takeUnits(x)
                if (n != 0) units(rail, n)
                Way.TAKEN
            }
        }
    }

    /** The marking begins at [start]; its end never moves. Where the end is not the one of the swipe's begin, the text has changed meanwhile: nothing is marked then. */
    private fun select(start: Int) {
        val end = host.selectionEnd
        val to = if (end == firstEnd) start else end
        if (to != host.selectionStart) host.select(to, end)
    }

    /** Moves the start of the marking by [n] words or sentences, or to the start of the text and back; the end stays. False: it did not move. */
    private fun units(rail: SwipeRail, n: Int): Boolean {
        val start = host.selectionStart
        val end = host.selectionEnd
        if (start !in 0..end) return false // unknown, or the editor counts from right to left
        var to = start
        var done = 0
        if (rail.level == RailLevel.ALL) {
            to = if (n < 0) 0 else firstStart.coerceIn(start, end)
            done = if (n < 0) -1 else 1
        } else if (n < 0) {
            val before = host.textBefore(UNIT_CHARS) ?: return false
            var p = before.length
            while (done > n && p > 0) { p = TextUnits.start(before.subSequence(0, p), rail.level); done-- }
            if (p == 0 && before.isNotEmpty() && before[0].isLowSurrogate()) p = 1 // the text read begins inside an emoji
            to = start - (before.length - p)
        } else {
            val text = host.marked() ?: return false
            if (text.length != end - start) return false // the editor and the keyboard disagree
            var p = 0
            while (done < n && p < text.length) { p += TextUnits.back(text.subSequence(p, text.length), rail.level); done++ }
            to = start + p
        }
        if (to == start || to < 0) return false
        rail.counted(done)
        host.select(to, end)
        rail.marks = to < end
        host.feel(Feel.STEP)
        stage?.moved(x, y)
        return true
    }

    /** The text around the cursor, or around the start of the marking with [selected] behind it; only lengths are kept. [visible]: the bars are wanted. */
    fun words(before: CharSequence, selected: CharSequence, after: CharSequence, visible: Boolean) {
        spans = if (visible) RailWords.spans(before, selected.toString() + after) else IntArray(0)
        marked = if (selected.isEmpty()) 0 else TextColumns.graphemes(selected.toString()).size
        if (rail != null) stage?.words(spans, marked)
    }

    /** The letters moved by [n] characters towards the end of the text (negative: to its start). */
    fun stepped(n: Int) { if (rail != null) stage?.stepped(n) }

    /** The part of the next letter the finger has already gone. */
    fun glide(part: Float) {
        glide = part
        glide()
    }

    private fun glide() {
        val rail = rail ?: return
        // the edges are the screen's, the letters the text's
        stage?.glide((glide + if (mirrored) -rail.pending else rail.pending).coerceIn(-1f, 1f))
    }

    /** An arrow key was sent: the editor answers even if the finger rests now. */
    fun waits() { if (rail != null) time() }

    // ---- a finger that rests at an end sends no moves: a timer runs the cursor on

    private val timer by lazy { Handler(Looper.getMainLooper()) }
    private var timed = false
    private val tick = object : Runnable {
        override fun run() {
            val rail = rail
            val waits = rail != null && host.settle()
            if (rail == null || !waits && !rail.running) { timed = false; return }
            val n = rail.tick(SystemClock.uptimeMillis())
            if (n != 0 && !(host.live && when {
                rail.line != 0 -> host.lines(n)
                rail.level == RailLevel.LETTER -> host.letters(n).also { if (it) rail.counted(n) }
                else -> units(rail, n)
            })) rail.spent()
            glide()
            if (timed) timer.postDelayed(this, TICK_MS)
        }
    }

    private fun time() {
        if (timed) return
        timed = true
        timer.post(tick)
    }

    // ---- the fan of the space bar

    private class Slot(val action: SpaceAction, val gesture: SpaceGesture)
    private var slots: List<Slot> = emptyList()
    private var fanX = 0f
    private var fanY = 0f
    private var fanUnit = 1f
    private var choice = -1
    private var lifted: Slot? = null

    /** The finger whose hold opened the fan; -1: none. */
    val fanPointer: Int get() = if (slots.isEmpty()) -1 else pointer

    /** Finger [pointer] holds the space bar: its actions open around it. False: there is none on a direction, so the hold stays what it was. */
    fun openFan(pointer: Int, gestures: SpaceGestureSettings): Boolean {
        if (rail != null) return false
        close()
        if (!hasFan(gestures)) return false
        val found = fanSlots(gestures)
        val stage = host.stage ?: return false
        val layout = stage.layout(Constants.CODE_SPACE) ?: return false
        val finger = stage.finger(pointer) ?: return false
        this.pointer = pointer
        this.stage = stage
        slots = found.map { Slot(it.second, it.first) }
        fanX = finger.x; fanY = finger.y; fanUnit = layout.unit
        choice = -1
        stage.openFan(found.map { (gesture, action) -> FanStone(angle(gesture), icon(action), label(action)) }, finger.x)
        return true
    }

    fun fanMoved() {
        val finger = stage?.finger(pointer) ?: return
        val now = RailFan.choose(finger.x - fanX, finger.y - fanY, slots.map { angle(it.gesture) }, fanUnit)
        if (now == choice) return
        choice = now
        if (now >= 0) host.feel(Feel.STEP)
        stage?.choose(now)
    }

    /** The touch of finger [pointer] is over (-1: every touch). What the fan chose waits for [takeLifted]: only a real lift asks for it. */
    fun end(pointer: Int) {
        lifted = null
        if (this.pointer == -1 || pointer != -1 && pointer != this.pointer) return
        val chosen = slots.getOrNull(choice)
        close()
        if (pointer != -1) lifted = chosen
    }

    /** The action the finger was on when it lifted, with its gesture; once. */
    fun takeLifted(): Pair<SpaceGesture, SpaceAction>? = lifted?.let { it.gesture to it.action }.also { lifted = null }

    private fun close() {
        stage?.end()
        stage = null
        rail = null
        pointer = -1
        slots = emptyList()
        choice = -1
        if (timed) timer.removeCallbacks(tick)
        timed = false
    }

    companion object {
        /** Text read before the marking to find words and sentences: as much as the keyboard's own cache of the field holds. */
        const val UNIT_CHARS = 1000
        const val TICK_MS = 16L

        /** Where the action of a gesture lies in the fan: the directions keep their side, down and hold take the two places between. */
        @JvmStatic fun angle(gesture: SpaceGesture): Float = when (gesture) {
            SpaceGesture.SWIPE_LEFT -> 180f
            SpaceGesture.SWIPE_DOWN -> 142f
            SpaceGesture.SWIPE_UP -> 90f
            SpaceGesture.HOLD -> 38f
            else -> 0f
        }

        private val order = listOf(SpaceGesture.SWIPE_LEFT, SpaceGesture.SWIPE_DOWN, SpaceGesture.SWIPE_UP, SpaceGesture.HOLD, SpaceGesture.SWIPE_RIGHT)

        /** The gestures whose action has a stone in the fan, from the left. Moving the cursor needs none: swiping does that. */
        @JvmStatic fun fanSlots(gestures: SpaceGestureSettings): List<Pair<SpaceGesture, SpaceAction>> =
            order.map { it to gestures[it] }.filter { hasStone(it.second) }

        /** Only a direction with an action makes the fan; an action of the hold alone runs at once, as before. */
        @JvmStatic fun hasFan(gestures: SpaceGestureSettings): Boolean = fanSlots(gestures).any { it.first.isSwipe }

        @JvmStatic fun hasStone(action: SpaceAction): Boolean =
            action != SpaceAction.NONE && action != SpaceAction.MOVE_CURSOR && action != SpaceAction.TOUCHPAD_MODE

        fun icon(action: SpaceAction): Int = when (action) {
            SpaceAction.SWITCH_LANGUAGE -> R.drawable.block_ic_translate
            SpaceAction.SWITCH_INPUT_METHOD -> R.drawable.block_ic_keyboard
            SpaceAction.ACTION_WHEEL -> R.drawable.block_ic_wheel
            SpaceAction.ACTION_PANEL -> R.drawable.block_ic_panel
            SpaceAction.DICTATION -> R.drawable.block_ic_microphone
            SpaceAction.CLIPBOARD -> R.drawable.block_ic_clipboard
            SpaceAction.EMOJI -> R.drawable.block_ic_smiley
            SpaceAction.COMMAND_LIST -> R.drawable.block_ic_command
            SpaceAction.UNDO -> R.drawable.block_ic_undo
            SpaceAction.REDO -> R.drawable.block_ic_redo
            SpaceAction.SELECT_ALL -> R.drawable.block_ic_selection_all
            SpaceAction.TOGGLE_NUMPAD -> R.drawable.block_ic_numpad
            SpaceAction.TOGGLE_SYMBOLS -> R.drawable.block_ic_hash
            SpaceAction.TOGGLE_DPAD -> R.drawable.block_ic_dpad
            SpaceAction.HIDE_KEYBOARD -> R.drawable.block_ic_hide
            SpaceAction.NONE, SpaceAction.MOVE_CURSOR, SpaceAction.TOUCHPAD_MODE -> R.drawable.block_ic_dots
        }

        fun label(action: SpaceAction): Int = when (action) {
            SpaceAction.SWITCH_LANGUAGE -> R.string.agent_fan_switch_language
            SpaceAction.SWITCH_INPUT_METHOD -> R.string.agent_fan_input_method
            SpaceAction.ACTION_WHEEL -> R.string.agent_fan_wheel
            SpaceAction.ACTION_PANEL -> R.string.agent_fan_panel
            SpaceAction.DICTATION -> R.string.agent_fan_dictation
            SpaceAction.CLIPBOARD -> R.string.agent_fan_clipboard
            SpaceAction.EMOJI -> R.string.agent_fan_emoji
            SpaceAction.COMMAND_LIST -> R.string.agent_fan_command_list
            SpaceAction.UNDO -> R.string.agent_fan_undo
            SpaceAction.REDO -> R.string.agent_fan_redo
            SpaceAction.SELECT_ALL -> R.string.agent_fan_select_all
            SpaceAction.TOGGLE_NUMPAD -> R.string.agent_fan_numpad
            SpaceAction.TOGGLE_SYMBOLS -> R.string.agent_fan_symbols
            SpaceAction.TOGGLE_DPAD -> R.string.agent_fan_dpad
            SpaceAction.HIDE_KEYBOARD -> R.string.agent_fan_hide
            SpaceAction.NONE, SpaceAction.MOVE_CURSOR, SpaceAction.TOUCHPAD_MODE -> R.string.agent_space_action_none
        }
    }
}
