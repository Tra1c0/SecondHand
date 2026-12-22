// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.rail

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** What one step of a delete swipe takes. [CANCEL]: nothing is marked and lifting deletes nothing. */
enum class RailLevel { CANCEL, LETTER, WORD, SENTENCE, ALL }

/**
 * Stage 133: where everything lies while a finger swipes on the space bar or the delete key (docs/WISCH-KONZEPT.md, section 5).
 * The row of the key becomes a rail as wide as the keyboard and higher than a row; the other rows share what is left, so the
 * keyboard never grows. All values are pixels from the top left corner of the keyboard; [unit] is the length of the design
 * (390 units are one keyboard width).
 *
 * With [delete] there is room for the edges of three plates above the rail ([EDGES]), and the space from the top of the
 * keyboard to the rail is the height of the three steps (word, sentence, everything).
 */
class RailLayout private constructor(
    val unit: Float,
    val width: Float,
    /** The key's row, counted from the top. */
    val row: Int,
    val delete: Boolean,
    private val tops: FloatArray,
    private val bottom: Float,
    private val railTops: FloatArray,
    private val railBottoms: FloatArray,
    /** The rail without the edges above it. */
    val railTop: Float,
    val railBottom: Float,
) {
    val rows get() = tops.size
    val keyboardTop get() = tops[0]
    val keyboardBottom get() = bottom

    /** Top and bottom of row [i] while the rail is open (the rail's own row: with the edges). */
    fun openTop(i: Int) = railTops[i]
    fun openBottom(i: Int) = railBottoms[i]

    /** Top and bottom of row [i] at rest. */
    fun restTop(i: Int) = tops[i]
    fun restBottom(i: Int) = if (i == tops.size - 1) bottom else tops[i + 1]

    /** The row at rest whose top is [top] (null: none). */
    fun rowOf(top: Float): Int? = tops.indexOfFirst { abs(it - top) < 0.5f }.takeIf { it >= 0 }

    /** Height of one of the three steps above the rail; 0 where there are none. */
    val stepHeight: Float = if (delete) ((railTop - tops[0]) / STEPS).takeIf { it >= MIN_STEP * unit } ?: 0f else 0f
    val hasSteps get() = stepHeight > 0f

    /** Top of the step of [level] (word is the lowest). */
    fun stepTop(level: RailLevel): Float = railTop - (level.ordinal - RailLevel.LETTER.ordinal) * stepHeight

    /** The finger is at an end of the rail closer than this. */
    val edgeWidth get() = EDGE * unit
    /** How far up the rail reaches for a finger at [y] on the space bar: it grows with the finger, up to the top of the keyboard. */
    fun grownTop(y: Float): Float = if (delete) railTop else min(railTop, max(tops[0], y - GROW * unit))

    companion object {
        const val HEIGHT = 84f
        /** Room for the three edges above the rail of the delete key. */
        const val EDGES = 17f
        /** The rail takes at most this share of the rows (keyboards with few or low rows). */
        const val MAX_SHARE = 0.36f
        const val STEPS = 3
        /** A step lower than this could not be hit; then there are none. */
        const val MIN_STEP = 18f
        const val EDGE = 34f
        const val GROW = 44f

        /**
         * [tops]: the top of every row, from the top; [bottom] the end of the last one; [row] the row of the key. Null for a keyboard
         * with fewer than three rows, which has no room for a rail.
         */
        fun of(tops: FloatArray, bottom: Float, width: Float, row: Int, unit: Float, delete: Boolean): RailLayout? {
            if (tops.size < 3 || row !in tops.indices || unit <= 0f) return null
            val total = bottom - tops[0]
            val own = (if (row == tops.size - 1) bottom else tops[row + 1]) - tops[row]
            // the edges need a row to lie over
            val edges = if (delete && row > 0) EDGES * unit else 0f
            val height = max(own, min(HEIGHT * unit, total * MAX_SHARE))
            val scale = (total - height - edges) / (total - own)
            val from = FloatArray(tops.size)
            val to = FloatArray(tops.size)
            var y = tops[0]
            for (i in tops.indices) {
                from[i] = y
                val rest = (if (i == tops.size - 1) bottom else tops[i + 1]) - tops[i]
                y += if (i == row) height + edges else rest * scale
                to[i] = y
            }
            to[tops.size - 1] = bottom
            return RailLayout(unit, width, row, delete, tops.copyOf(), bottom, from, to, from[row] + edges, to[row])
        }
    }
}

/**
 * Stage 133: what a finger does on the rail, without Android and without the text: which step it is on, whether it asks to
 * cancel, whether it rests at an end and how fast the cursor then runs on. The caller moves the cursor.
 *
 * [x0], [y0]: where the finger touched down. [multiLine]: the space bar may run through the lines at the top and the bottom.
 * [steps]: word, sentence and everything are offered (not in a password field).
 */
class SwipeRail(
    val layout: RailLayout,
    private val x0: Float,
    private val y0: Float,
    private val multiLine: Boolean = false,
    steps: Boolean = true,
) {
    private val u = layout.unit
    /** Word, sentence and everything are offered. */
    val hasSteps = steps && layout.hasSteps

    var level = RailLevel.LETTER; private set
    /** The finger has left the rail at its top once: the steps stay until it lifts. */
    var open = false; private set
    /** 0..1: how near the finger is to opening the steps; the edges come out by it. */
    var peek = 0f; private set
    /** 0..1: how near the finger is to cancelling; the stone below the rail looks out by it. */
    var tuck = 0f; private set
    /** -1 or 1 while the finger rests at the left or right end. */
    var edge = 0; private set
    /** -1 or 1 while the finger rests at the top or bottom end of the space bar's rail. */
    var line = 0; private set
    /** Steps done on this level, negative to the left; what the label counts. */
    var count = 0; private set
    /** 0..3: how many of the arrows at the end are lit, by speed. */
    var stage = 0; private set
    /** Something is marked, whatever this step has done: the label of a step says so. Set by the caller. */
    var marks = false

    private var anchor = x0
    private var keptLevel = RailLevel.LETTER
    private var keptCount = 0
    private var since = NONE
    private var last = 0L
    private var due = 0f
    private var spent = false

    /** The finger rests at an end: the caller asks [tick] for steps from now on. */
    val running get() = (edge != 0 || line != 0) && !spent
    /** The part of an automatic step already done, in the direction of the edge: the words glide by it. */
    val pending get() = if (edge != 0) due * edge else 0f

    /** The finger is at ([x], [y]). Returns whether the level changed. */
    fun move(x: Float, y: Float): Boolean {
        val was = level
        val wasEdge = edge
        val wasLine = line
        if (layout.delete) level = levelAt(y)
        if (level != was) {
            anchor = x
            rest()
            if (level == RailLevel.CANCEL) { keptLevel = was; keptCount = count; count = 0 }
            else count = if (was == RailLevel.CANCEL && level == keptLevel) keptCount else 0
        }
        val far = abs(x - x0) > MIN_WAY * u
        line = when {
            layout.delete || !multiLine -> 0
            y < layout.keyboardTop + LINE_TOP * u -> -1
            y > layout.keyboardBottom - LINE_BOTTOM * u && y - y0 > LINE_WAY * u -> 1
            else -> 0
        }
        edge = when {
            level == RailLevel.CANCEL || line != 0 || !far -> 0
            x < layout.edgeWidth -> -1
            x > layout.width - layout.edgeWidth -> 1
            else -> 0
        }
        if (level != was || edge != wasEdge || line != wasLine) spent = false
        if (!running) rest()
        return level != was
    }

    /** There is no more text in the direction of the end the finger rests at: nothing runs there until it has left that end. */
    fun spent() { spent = true; rest() }

    private fun rest() { since = NONE; due = 0f; stage = 0 }

    private fun levelAt(y: Float): RailLevel {
        val bottom = layout.railBottom
        if (if (level == RailLevel.CANCEL) y > bottom - CANCEL_BACK * u else y > bottom + CANCEL_AT * u) return RailLevel.CANCEL
        tuck = ((y - bottom + TUCK_FROM * u) / (TUCK_WAY * u)).coerceIn(0f, 1f)
        if (!hasSteps) return RailLevel.LETTER
        val top = layout.railTop
        if (!open) {
            // where the key is in a high row, the rail begins just above it: the finger has to go up for the steps all the same
            val left = max(y - (top - OPEN_AT * u), y - (y0 - OPEN_WAY * u))
            if (left > 0f) {
                peek = (1f - left / (PEEK_WAY * u)).coerceIn(0f, 1f)
                return RailLevel.LETTER
            }
            open = true
            peek = 1f
            return RailLevel.WORD
        }
        val h = layout.stepHeight
        val now = level.ordinal - RailLevel.LETTER.ordinal // -1 after a cancel: no play then
        val at = if (y >= top) 0 else min(RailLayout.STEPS, 1 + floor((top - y) / h).toInt())
        if (now < 0 || at == now) return step(at)
        val beyond = if (at > now) top - (at - 1) * h - y else y - (top - at * h)
        return step(if (beyond < PLAY * u) now else at)
    }

    private fun step(i: Int) = RailLevel.entries[RailLevel.LETTER.ordinal + i]

    /** On the steps: how many units the finger has gone since the last ones (negative: to the left). Letters are the [dev.agentkeyboard.core.CursorTrack]'s. */
    fun takeUnits(x: Float): Int {
        val width = when (level) {
            RailLevel.WORD -> WORD
            RailLevel.SENTENCE -> SENTENCE
            RailLevel.ALL -> ALL
            else -> return 0
        } * u
        val n = ((x - anchor) / width).toInt()
        anchor += n * width
        return n
    }

    /** The caller did [n] steps on this level. */
    fun counted(n: Int) { count += n }

    /** The automatic steps due at [now] (ms), negative to the left or up; the longer the finger rests, the faster they come. */
    fun tick(now: Long): Int {
        if (!running) return 0
        if (since == NONE) { since = now; last = now }
        val (slow, fast, rise) = when {
            line != 0 -> LINES
            level == RailLevel.WORD -> WORDS
            level == RailLevel.SENTENCE -> SENTENCES
            level == RailLevel.ALL -> return 0
            else -> LETTERS
        }
        val speed = min(fast, slow + (now - since) / rise)
        stage = if (line != 0) 0 else 1 + (if (speed > slow + (fast - slow) / 3) 1 else 0) + (if (speed > slow + (fast - slow) * 0.75f) 1 else 0)
        due += speed * min(MAX_GAP, now - last) / 1000f
        last = now
        val n = floor(due).toInt()
        due -= n
        return n * if (line != 0) line else edge
    }

    companion object {
        /** An end of the rail counts only after the finger has gone this far. */
        const val MIN_WAY = 20f
        const val LINE_TOP = 7f
        const val LINE_BOTTOM = 5f
        const val LINE_WAY = 14f
        /** The steps open when the finger is this far above the rail: a slanted swipe does not open them. */
        const val OPEN_AT = 4f
        /** And at least this far above where it touched down. */
        const val OPEN_WAY = 30f
        const val PEEK_WAY = 26f
        const val PLAY = 7f
        const val CANCEL_AT = 6f
        const val CANCEL_BACK = 4f
        const val TUCK_FROM = 22f
        const val TUCK_WAY = 28f
        const val WORD = 26f
        const val SENTENCE = 40f
        const val ALL = 34f
        private const val NONE = Long.MIN_VALUE
        /** A gap longer than this between two ticks counts as this long (ms). */
        private const val MAX_GAP = 50L
        // steps per second at first, at most, and the ms for one more
        private val LETTERS = Triple(9f, 30f, 60f)
        private val WORDS = Triple(3f, 7f, 300f)
        private val SENTENCES = Triple(1.2f, 2.2f, 900f)
        private val LINES = Triple(4f, 4f, 1000f)
    }
}

/** Stage 133: the stones around a finger that holds the space bar. Angles in degrees, 0 to the right, 90 up. */
object RailFan {
    /** The finger has chosen nothing closer than this (units) to where it held. */
    const val DEAD = 26f

    /**
     * Which of [angles] a finger points to that has gone [dx] to the right and [dy] down from where it held; -1 for none: too close,
     * or down, where no stone lies.
     */
    fun choose(dx: Float, dy: Float, angles: List<Float>, unit: Float): Int {
        val up = -dy
        if (dx * dx + up * up <= DEAD * unit * DEAD * unit || -up > abs(dx)) return -1
        val angle = Math.toDegrees(kotlin.math.atan2(max(0f, up).toDouble(), dx.toDouble()))
        return angles.indices.minByOrNull { abs(angles[it] - angle) } ?: -1
    }
}
