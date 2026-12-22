// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.animation.AnimationUtils
import androidx.core.content.ContextCompat
import dev.agentkeyboard.core.rail.RailLayout
import dev.agentkeyboard.core.rail.RailLevel
import dev.agentkeyboard.core.rail.SwipeRail
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * What a swipe on the space bar or the delete key shows (stage 133): the side the swipe's logic talks to
 * ([helium314.keyboard.agent.SwipeRailControl]). All places are pixels of the keyboard, without the padding of its view.
 */
interface RailStage {
    /** Where the rail of the key with [code] lies on the keyboard shown now; null: no room, or no such key. */
    fun layout(code: Int): RailLayout?
    /** Where finger [pointer] is; null if it is not on this keyboard. */
    fun finger(pointer: Int): PointF?
    /** The key becomes the rail. [rail] is read while drawing; [mirrored]: the text runs from right to left. */
    fun begin(rail: SwipeRail, x: Float, y: Float, mirrored: Boolean)
    /** The finger moved; [rail] knows it already. */
    fun moved(x: Float, y: Float)
    /** The words around the cursor ([dev.agentkeyboard.core.rail.RailWords.spans]) and how many characters are marked. */
    fun words(spans: IntArray, marked: Int)
    /** The cursor (or the start of the marking) moved by [characters]. */
    fun stepped(characters: Int)
    /** The part of the next step already gone, -1..1. */
    fun glide(steps: Float)
    /** The stones of the actions open around the finger that holds the space bar. */
    fun openFan(stones: List<FanStone>, x: Float)
    fun choose(index: Int)
    /** Everything falls back into the key. */
    fun end()
}

/** One action around the space bar: [angle] in degrees (0 right, 90 up), [icon] a drawable, [label] a string (soft hyphens may break it). */
class FanStone(val angle: Float, val icon: Int, val label: Int)

/**
 * Draws the rail, its steps and the fan of the Block look, as in the approved draft (docs/WISCH-KONZEPT.md, section 5), into the
 * canvas of the keyboard: [BlockKeyPainter] asks it where a key lies meanwhile ([place]) and how far it has faded ([veil]), and lets
 * it draw over the keys ([draw]). Lengths are units of the design ([BlockStyle.unit]). Nothing waits for a movement: the swipe works
 * from its first moment. With system animations off every state shows at once.
 */
class BlockRailPainter(
    private val view: KeyboardView,
    private val palette: BlockStyle.Palette,
    private val motion: Boolean,
    private val keys: BlockKeyPainter,
) : RailStage {
    private enum class Phase { IDLE, RAIL, FAN, CLOSING }
    private var phase = Phase.IDLE
    private var again = false
    private var closedAt = 0L

    /** Something of the rail or the fan is on the keyboard. */
    val active: Boolean get() {
        if (phase == Phase.CLOSING && now() - closedAt >= CLOSED_AFTER) reset()
        return phase != Phase.IDLE
    }

    private fun now() = AnimationUtils.currentAnimationTimeMillis()

    /** A value on its way; it turns back from where it is. */
    private inner class Tween(start: Float = 0f) {
        private var from = start
        var target = start; private set
        private var at = 0L
        private var length = 0L
        private var curve: (Float) -> Float = LINEAR
        val value: Float get() {
            val p = BlockMotion.progress(now() - at, length)
            if (p < 1f) again = true
            return if (p >= 1f) target else from + (target - from) * curve(p)
        }
        fun go(to: Float, ms: Long, curve: (Float) -> Float = LINEAR, delay: Long = 0L) {
            if (to == target) return
            from = value
            target = to
            at = now() + delay
            length = if (motion) ms else 0L
            this.curve = curve
        }
        fun set(v: Float) { from = v; target = v; length = 0L }
    }

    // the rail
    private var layout: RailLayout? = null
    private var rail: SwipeRail? = null
    private var mirrored = false
    private val keyBox = RectF()
    private var x = 0f
    private var y = 0f
    private var speed = 0f
    private var movedAt = 0L
    private var drawnAt = 0L
    /** 0: everything at rest, 1: the rail is open. */
    private val spread = Tween()
    /** The lit key contracts into the stone under the finger. */
    private val grab = Tween()
    /** Closing: everything falls back into the key. */
    private val fall = Tween()
    /** Top of the space bar's rail, which grows with the finger. */
    private var top = 0f
    private var railFrom = 0
    private var railTo = 0
    private val railTone = Tween(1f)
    private val content = Tween(1f)
    private val railName = Tween()
    private var squashAt = NEVER
    private val leftArrow = Tween()
    private val rightArrow = Tween()

    private class Words(val spans: IntArray)
    private var words = Words(IntArray(0))
    private var marked = 0
    private var shift = 0
    private var glide = 0f

    /** One of the three steps above the delete key's rail, or the stone below it that cancels. */
    private inner class Plate {
        val rise = Tween()
        val tone = Tween()
        val round = Tween()
        val light = Tween()
        val name = Tween()
        var lightX = 0f
        fun reset() { rise.set(0f); tone.set(0f); round.set(0f); light.set(0f); name.set(0f) }
        fun lit(on: Boolean) {
            if (on && light.target == 0f) lightX = x
            light.go(if (on) 1f else 0f, 300, EASE)
            round.go(if (on) 1f else 0f, 200, EASE)
        }
    }
    private val plates = Array(RailLayout.STEPS) { Plate() }
    private val nothing = Plate()
    private var shownLevel = RailLevel.LETTER
    private var stepsAt = NEVER
    private var cancelAt = NEVER

    // the fan
    private var stones: List<FanStone> = emptyList()
    private val icons = ArrayList<Drawable?>()
    private val bloom = ArrayList<Tween>()
    private val chosen = ArrayList<Tween>()
    private var choice = -1
    private var fanX = 0f
    private var fanY = 0f
    private val fanAlpha = Tween()
    /** The keys lose their labels while the fan is open. */
    private val hush = Tween()

    /** How far the key at a place has faded; by place, as the keys change with the shift state while the cursor moves. */
    private class Fade { var value = 0f; var at = 0L }
    private val fades = HashMap<Long, Fade>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val clip = Path()
    private val box = RectF()
    private val other = RectF()

    private val u get() = layout?.unit ?: 1f
    /** Half a joint. */
    private val g get() = BlockStyle.GAP / 2 * u

    // ---------------------------------------------------------------- the stage

    override fun layout(code: Int): RailLayout? = keys.rowsOf(code)?.let { r ->
        RailLayout.of(r.tops, r.bottom, r.width, r.row, r.unit, delete = code != Constants.CODE_SPACE)
    }

    override fun finger(pointer: Int): PointF? = keys.finger(pointer)

    override fun begin(rail: SwipeRail, x: Float, y: Float, mirrored: Boolean) {
        reset(keepRows = true)
        this.rail = rail
        this.mirrored = mirrored
        layout = rail.layout
        this.x = x; this.y = y
        speed = 0f
        movedAt = now(); drawnAt = movedAt
        words = Words(IntArray(0)); marked = 0; shift = 0; glide = 0f
        top = rail.layout.railTop
        railFrom = palette.pressed; railTo = palette.pressed
        keys.takeKey(if (rail.layout.delete) KeyCode.DELETE else Constants.CODE_SPACE, keyBox)
        phase = Phase.RAIL
        spread.go(1f, OPEN, BlockMotion::spring)
        grab.go(1f, 260, EASE)
        keys.changed()
    }

    override fun moved(x: Float, y: Float) {
        if (phase != Phase.RAIL) return
        val rail = rail ?: return
        val t = now()
        val dt = max(4L, t - movedAt)
        val v = hypot(x - this.x, y - this.y) / u / dt * 1000f
        speed += (v - speed) * min(1f, dt / 40f)
        movedAt = t
        this.x = x; this.y = y
        if (rail.level != shownLevel) show(rail)
        keys.changed()
    }

    /** The finger came to another step: the light runs to it. */
    private fun show(rail: SwipeRail) {
        val level = rail.level
        if (rail.open && stepsAt == NEVER) {
            stepsAt = now()
            squashAt = stepsAt
            plates.forEachIndexed { i, p ->
                p.rise.go(1f, 480, POP, i * 48L)
                p.tone.go(1f, 300)
                p.name.go(1f, 300, EASE)
            }
        }
        val cancelled = level == RailLevel.CANCEL
        if (cancelled != (shownLevel == RailLevel.CANCEL)) {
            cancelAt = now()
            nothing.rise.go(if (cancelled) 1f else 0f, if (cancelled) 450 else 300, if (cancelled) POP else BlockMotion::spring)
            nothing.tone.go(if (cancelled) 1f else 0f, 300)
            nothing.lit(cancelled)
        }
        plates.forEachIndexed { i, p -> p.lit(level.ordinal == RailLevel.WORD.ordinal + i) }
        content.go(if (level == RailLevel.LETTER) 1f else 0f, 160)
        railName.go(if (rail.open && level != RailLevel.LETTER) 1f else 0f, 160)
        railFrom = BlockMotion.mix(railFrom, railTo, railTone.value)
        railTo = when (level) { RailLevel.LETTER -> palette.pressed; RailLevel.CANCEL -> palette.functionalKey; else -> palette.key }
        railTone.set(0f); railTone.go(1f, 160)
        shownLevel = level
    }

    override fun words(spans: IntArray, marked: Int) {
        words = Words(spans)
        this.marked = marked
        shift = 0
        if (phase == Phase.RAIL) keys.changed()
    }

    override fun stepped(characters: Int) {
        shift += characters
        marked = max(0, marked - characters)
        if (phase == Phase.RAIL) keys.changed()
    }

    override fun glide(steps: Float) {
        if (steps == glide) return
        glide = steps
        if (phase == Phase.RAIL) keys.changed()
    }

    override fun openFan(stones: List<FanStone>, x: Float) {
        reset(keepRows = true)
        val layout = layout(Constants.CODE_SPACE) ?: return
        this.layout = layout
        this.stones = stones
        icons.clear(); bloom.clear(); chosen.clear()
        choice = -1
        for ((i, s) in stones.withIndex()) {
            icons += ContextCompat.getDrawable(view.context, s.icon)?.mutate()
            bloom += Tween().also { it.go(1f, 260, LINEAR, i * 14L) }
            chosen += Tween()
        }
        keys.takeKey(Constants.CODE_SPACE, keyBox)
        val side = min(128f * u, layout.width / 2)
        fanX = x.coerceIn(side, layout.width - side)
        // the lowest stones are higher than a row of a low keyboard
        fanY = min(keyBox.centerY(), (view.keyboard?.mOccupiedHeight ?: 0) - (STONE_HEIGHT / 2 + 2) * u)
        fanAlpha.set(1f)
        hush.go(1f, 120)
        phase = Phase.FAN
        keys.changed()
    }

    override fun choose(index: Int) {
        if (phase != Phase.FAN || index == choice) return
        choice = index
        chosen.forEachIndexed { i, t -> t.go(if (i == index) 1f else 0f, 160, EASE) }
        keys.changed()
    }

    override fun end() {
        if (phase == Phase.IDLE || phase == Phase.CLOSING) return
        if (!motion) { reset(); keys.changed(); return }
        closedAt = now()
        if (phase == Phase.FAN) { fanAlpha.go(0f, 140); hush.go(0f, 160) }
        else { fall.go(1f, 240, EASE); spread.go(0f, 300, BlockMotion::spring) }
        phase = Phase.CLOSING
        keys.changed()
    }

    /** Nothing of the rail is left (the view goes, another keyboard has other rows). */
    fun drop() { if (phase != Phase.IDLE) reset() }

    /** The keyboard changed under the finger; with the same rows (shift) the rail stays. */
    fun onKeyboardChanged(sameSize: Boolean) { if (!sameSize) drop() }

    private fun reset(keepRows: Boolean = false) {
        // a swipe that starts while the last one falls back takes the rows from where they are
        val from = if (keepRows && phase == Phase.CLOSING && rail != null) spread.value else 0f
        phase = Phase.IDLE
        rail = null
        layout = null
        spread.set(from); grab.set(0f); fall.set(0f)
        railTone.set(1f); content.set(1f); railName.set(0f)
        leftArrow.set(0f); rightArrow.set(0f)
        plates.forEach { it.reset() }
        nothing.reset()
        shownLevel = RailLevel.LETTER
        stepsAt = NEVER; cancelAt = NEVER; squashAt = NEVER
        hush.set(0f); fanAlpha.set(0f)
        stones = emptyList()
        if (!keepRows) fades.clear()
    }

    /** Whether something still moves; asked once per frame after drawing. */
    fun needsFrame(): Boolean = (again || phase == Phase.CLOSING && motion).also { again = false }

    // ---------------------------------------------------------------- the keys meanwhile

    /** Where the cell of a key lies now, for its cell at rest. */
    fun place(cell: BlockGeometry.Cell): BlockGeometry.Cell {
        val l = layout ?: return cell
        if (stones.isNotEmpty() || rail == null) return cell
        val f = spread.value
        if (f == 0f) return cell
        var left = cell.left
        var right = cell.right
        val top: Float
        val bottom: Float
        if (l.rowOf(cell.top) == l.row) { // the other keys of the row make way to the sides, the key itself goes with the rail
            top = BlockMotion.lerp(cell.top, l.railTop, f)
            bottom = BlockMotion.lerp(cell.bottom, l.railBottom, f)
            val keyMiddle = keyBox.centerX()
            when {
                isKey(cell) -> { left = BlockMotion.lerp(left, SIDE * u, f); right = BlockMotion.lerp(right, l.width - SIDE * u, f) }
                (left + right) / 2 < keyMiddle -> { left = BlockMotion.lerp(left, SIDE * u, f); right = max(left, BlockMotion.lerp(right, 2 * SIDE * u, f)) }
                else -> { right = BlockMotion.lerp(right, l.width - SIDE * u, f); left = min(right, BlockMotion.lerp(left, l.width - 2 * SIDE * u, f)) }
            }
        } else {
            top = BlockMotion.lerp(cell.top, open(l, cell.top, false), f)
            bottom = BlockMotion.lerp(cell.bottom, open(l, cell.bottom, true), f)
        }
        return BlockGeometry.Cell(left, top, right, bottom, cell.first, cell.last, cell.topRow, cell.bottomRow, cell.numberRow, cell.functional)
    }

    private fun isKey(cell: BlockGeometry.Cell) = keyBox.centerX() > cell.left && keyBox.centerX() < cell.right && layout?.rowOf(cell.top) == layout?.row

    /** A height at rest where it lies while the rail is open; [end]: the bottom of a cell, so a border belongs to the row above. */
    private fun open(l: RailLayout, y: Float, end: Boolean): Float {
        for (i in 0 until l.rows) {
            val from = l.restTop(i)
            val to = l.restBottom(i)
            if (if (end) y > to + 0.5f else y >= to - 0.5f) continue
            return BlockMotion.lerp(l.openTop(i), l.openBottom(i), (y - from) / (to - from))
        }
        return y
    }

    /** How much of a key is there, 1: all of it. */
    fun veil(key: Key, cell: BlockGeometry.Cell): Float {
        val fade = fades.getOrPut(key.x.toLong() shl 32 or (key.y.toLong() and 0xFFFFFFFFL)) { Fade().also { it.at = now() } }
        val target = if (gone(cell)) 1f else 0f
        if (!motion) { fade.value = target; return 1f - target }
        val t = now()
        val dt = t - fade.at
        fade.at = t
        if (fade.value != target) {
            again = true
            if (t - max(stepsAt, cancelAt) >= delay(cell) || target == 0f) {
                val step = dt / if (layout?.let { it.rowOf(cell.top) == it.row } == true) ROW_FADE else FADE
                fade.value = if (target > fade.value) min(target, fade.value + step) else max(target, fade.value - step)
            }
        }
        return 1f - fade.value
    }

    private fun gone(cell: BlockGeometry.Cell): Boolean {
        val l = layout ?: return false
        val rail = rail
        if (phase != Phase.RAIL || rail == null) return false
        val row = l.rowOf(cell.top) ?: return false
        return when {
            row == l.row -> true
            row < l.row -> if (l.delete) rail.open else l.openBottom(row) > l.grownTop(y) + 4 * u
            else -> shownLevel == RailLevel.CANCEL
        }
    }

    /** The keys give way as a wave from the finger. */
    private fun delay(cell: BlockGeometry.Cell): Long {
        val l = layout ?: return 0L
        val row = l.rowOf(cell.top) ?: return 0L
        if (!l.delete || row == l.row) return 0L
        val dx = (cell.left + cell.right) / 2 - x
        val dy = if (row < l.row) (cell.top + cell.bottom) / 2 - y else 0f
        return (hypot(dx, dy) / u * WAVE).toLong()
    }

    /** Size of a key that gives way to the steps or to the stone that cancels. */
    fun size(cell: BlockGeometry.Cell, veil: Float): Float {
        val l = layout ?: return 1f
        if (veil >= 1f || !l.delete || l.rowOf(cell.top) == l.row) return 1f
        return BlockMotion.lerp(1f, 0.55f, EASE(1f - veil))
    }

    /** How much of a key's label is there where the key at [place] is narrower than its cell at rest: labels are not squeezed. */
    fun labelShare(cell: BlockGeometry.Cell, place: BlockGeometry.Cell): Float =
        ((place.right - place.left) / (cell.right - cell.left) * 1.6f - 0.6f).coerceIn(0f, 1f)

    /** Size of a key's label where the key at [place] is very low: on a low keyboard the icons would touch its edges. */
    fun labelSize(cell: BlockGeometry.Cell, place: BlockGeometry.Cell): Float =
        if (place.bottom - place.top >= cell.bottom - cell.top) 1f else min(1f, (place.bottom - place.top) / (ROW_LABEL * u))

    /** 0..1: labels are hidden while the fan is open. */
    fun hushed() = if (phase == Phase.IDLE) 0f else hush.value
    /** The hints in the corners do not fit the lower rows. */
    val hidesHints get() = active && spread.value > 0.1f

    // ---------------------------------------------------------------- drawing

    /** Draws over the keys; [canvas] is in keyboard coordinates. */
    fun draw(canvas: Canvas) {
        if (!active) return
        val l = layout ?: return
        if (stones.isNotEmpty()) { drawFan(canvas); return }
        val rail = rail ?: return
        advance(l)
        val closing = phase == Phase.CLOSING
        val t = now() - closedAt
        val alpha = if (closing) 1f - BlockMotion.progress(t - 100, 140) else 1f
        val inside = if (closing) 1f - BlockMotion.progress(t, 80) else 1f
        val fallen = fall.value
        if (l.delete) {
            if (rail.hasSteps) for (i in plates.indices.reversed()) drawStep(canvas, l, rail, i, fallen, alpha, inside)
            drawNothing(canvas, l, rail, fallen, alpha, inside)
        }
        drawRail(canvas, l, rail, fallen, alpha, inside)
    }

    private fun advance(l: RailLayout) {
        val t = now()
        val dt = (t - drawnAt).coerceIn(0L, 100L)
        drawnAt = t
        if (t - movedAt > 40 && speed > 0f) speed = (speed * 0.86f.pow(dt / 16.7f)).let { if (it < 5f) 0f else it }
        if (speed > 0f) again = true
        val target = l.grownTop(y)
        if (!motion || phase != Phase.RAIL && phase != Phase.CLOSING) top = target
        else if (abs(top - target) > 0.5f) { top += (target - top) * (1f - exp(-dt / 35f)); again = true }
        else top = target
    }

    /** From the key's stone to [box] while the rail opens, back to it while it closes. */
    private fun fromKey(box: RectF, fallen: Float) {
        val f = spreadShown(fallen)
        box.set(BlockMotion.lerp(keyBox.left, box.left, f), BlockMotion.lerp(keyBox.top, box.top, f),
            BlockMotion.lerp(keyBox.right, box.right, f), BlockMotion.lerp(keyBox.bottom, box.bottom, f))
    }

    private fun spreadShown(fallen: Float) = if (phase == Phase.CLOSING) 1f - fallen else spread.value

    private fun drawRail(canvas: Canvas, l: RailLayout, rail: SwipeRail, fallen: Float, alpha: Float, inside: Float) {
        box.set(SIDE * u, top + g, l.width - SIDE * u, l.railBottom - g)
        fromKey(box, fallen)
        box.left = max(box.left, g); box.right = min(box.right, l.width - g) // the spring stays on the keyboard
        val count = canvas.save()
        if (squashAt != NEVER && motion) {
            val p = BlockMotion.progress(now() - squashAt, SQUASH)
            if (p < 1f) {
                again = true
                val s = BlockMotion.EASE_OUT.getInterpolation(p) * 3
                val i = min(2, s.toInt())
                val f = s - i
                canvas.translate(0f, BlockMotion.lerp(SQUASH_Y[i], SQUASH_Y[i + 1], f) * u)
                canvas.scale(BlockMotion.lerp(SQUASH_SX[i], SQUASH_SX[i + 1], f), BlockMotion.lerp(SQUASH_SY[i], SQUASH_SY[i + 1], f), box.centerX(), box.centerY())
            }
        }
        val radius = min(BlockMotion.lerp(BlockStyle.PRESSED_RADIUS, 30f, spreadShown(fallen)) * u, min(box.width(), box.height()) / 2)
        paint(BlockMotion.mix(railFrom, railTo, railTone.value), alpha)
        canvas.drawRoundRect(box, radius, radius, fill)
        path.reset()
        path.addRoundRect(box, radius, radius, Path.Direction.CW)
        canvas.clipPath(path)
        val shown = content.value * inside
        if (shown > 0f) drawContent(canvas, l, rail, shown)
        val name = railName.value * inside
        if (name > 0f) drawLabel(canvas, box, unit(RailLevel.LETTER, 0), null, if (shownLevel == RailLevel.CANCEL) palette.dim else palette.ink, name, l)
        canvas.restoreToCount(count)
    }

    /** The stone under the finger, the words as bars, what is marked, and the arrows at the ends. */
    private fun drawContent(canvas: Canvas, l: RailLayout, rail: SwipeRail, alpha: Float) {
        val height = l.railBottom - top - 2 * g
        // on a low keyboard the rail is lower than in the design, and so is what lies in it
        val k = min(1f, (l.railBottom - l.railTop) / (RailLayout.HEIGHT * u)) * u
        val margin = 41 * k
        val cy = if (height <= 2 * margin) (top + l.railBottom) / 2 else y.coerceIn(top + g + margin, l.railBottom - g - margin)
        val tx = x.coerceIn(31 * k, l.width - 31 * k)
        val way = if (mirrored) -1f else 1f
        val x0 = tx - glide * LETTER * u * way
        fun at(i: Int) = x0 + (i - shift) * LETTER * u * way
        fill.color = palette.dim
        fill.alpha = (0.42f * alpha * 255).toInt()
        val spans = words.spans
        for (i in 0 until spans.size - 1 step 2) {
            var from = at(spans[i])
            var to = at(spans[i + 1])
            if (from > to) from = to.also { to = from }
            if (to < 0f || from > l.width) continue
            canvas.drawRoundRect(from + 2.5f * u, cy - 5 * k, to - 2.5f * u, cy + 5 * k, 5 * k, 5 * k, fill)
        }
        drawArrows(canvas, rail, leftArrow, -1, 6 * u, cy, k, alpha)
        if (!l.delete) drawArrows(canvas, rail, rightArrow, 1, l.width - 6 * u, cy, k, alpha)
        if (l.delete && marked > 0) {
            fill.color = palette.lit
            fill.alpha = (0.36f * alpha * 255).toInt()
            // the marking ends where the swipe began: ahead of the thumb by what is marked
            val end = min(l.width - 12 * u, x0 + marked * LETTER * u)
            canvas.drawRoundRect(tx - 24 * k, cy - 24 * k, max(tx + 24 * k, end), cy + 24 * k, 24 * k, 24 * k, fill)
        }
        val fast = if (motion) min(1f, speed / 1500f) else 0f
        val w = 28 * k * (1 + 0.42f * fast)
        val h = min(30 * k * (1 - 0.2f * fast), height / 2)
        val f = if (phase == Phase.CLOSING) 1f else grab.value
        other.set(BlockMotion.lerp(keyBox.left, tx - w, f), BlockMotion.lerp(keyBox.top, cy - h, f),
            BlockMotion.lerp(keyBox.right, tx + w, f), BlockMotion.lerp(keyBox.bottom, cy + h, f))
        paint(palette.lit, alpha)
        val r = min(28 * k, min(other.width(), other.height()) / 2)
        canvas.drawRoundRect(other, r, r, fill)
    }

    /** Three arrows at an end; next to the finger and lit by the speed while the cursor runs on that way. */
    private fun drawArrows(canvas: Canvas, rail: SwipeRail, out: Tween, side: Int, edge: Float, cy: Float, k: Float, alpha: Float) {
        val runs = rail.edge == side
        out.go(if (runs) 1f else 0f, 300, BlockMotion::spring)
        val inner = -side
        val start = edge + inner * 62 * k * out.value
        fill.color = BlockMotion.mix(railFrom, railTo, railTone.value)
        fill.alpha = (alpha * 255).toInt()
        val far = start + inner * 46 * k
        canvas.drawRoundRect(min(start, far), cy - 12 * k, max(start, far), cy + 12 * k, 12 * k, 12 * k, fill)
        line.strokeWidth = 1.9f * k
        for (i in 0 until 3) { // from the inside
            val lit = runs && i < rail.stage
            line.color = if (lit) WHITE else palette.dim
            line.alpha = ((if (lit) 1f else if (i == 0) 0.8f else 0.35f) * alpha * 255).toInt()
            val cx = far - inner * (13 + i * 10) * k
            path.reset()
            path.moveTo(cx - side * 3 * k, cy - 6.3f * k)
            path.lineTo(cx + side * 3.3f * k, cy)
            path.lineTo(cx - side * 3 * k, cy + 6.3f * k)
            canvas.drawPath(path, line)
        }
    }

    private fun drawStep(canvas: Canvas, l: RailLayout, rail: SwipeRail, i: Int, fallen: Float, alpha: Float, inside: Float) {
        val p = plates[i]
        val n = i + 1
        // the edges behind the rail
        other.set((2 + n * 11) * u, l.railTop + g - (5.2f + rail.peek * 9) * n * u, l.width - (2 + n * 11) * u, 0f)
        other.bottom = other.top + 60 * u
        val f = p.rise.value
        val row = l.stepTop(RailLevel.entries[RailLevel.WORD.ordinal + i])
        box.set(BlockMotion.lerp(other.left, 2.6f * u, f), BlockMotion.lerp(other.top, row + g, f),
            BlockMotion.lerp(other.right, l.width - 2.6f * u, f), BlockMotion.lerp(other.bottom, row + l.stepHeight - g, f))
        fromKey(box, fallen)
        val edge = when (i) { 0 -> BlockMotion.mix(palette.pressed, palette.lit, 0.22f); 1 -> BlockMotion.mix(palette.pressed, palette.lit, 0.07f); else -> palette.key }
        val radius = BlockMotion.lerp(BlockMotion.lerp(18f, 8f, f.coerceIn(0f, 1f)), 22f, p.round.value)
        drawPlate(canvas, p, BlockMotion.mix(edge, palette.key, p.tone.value), radius, alpha)
        val name = p.name.value * inside
        if (name > 0f) {
            val level = RailLevel.entries[RailLevel.WORD.ordinal + i]
            val here = rail.level == level
            drawLabel(canvas, box, unit(level, if (here) abs(rail.count) else 0), if (here) hint(level, rail.count, rail.marks) else null,
                BlockMotion.mix(palette.ink, palette.onLit, p.light.value * 2), name, l)
        }
    }

    /** The stone below the rail: it looks out when the finger comes near and takes the bottom row to say that nothing will be deleted. */
    private fun drawNothing(canvas: Canvas, l: RailLayout, rail: SwipeRail, fallen: Float, alpha: Float, inside: Float) {
        if (l.row >= l.rows - 1) return // delete in the bottom row has no row below
        val p = nothing
        val f = p.rise.value
        other.set(14 * u, l.railBottom - g - 56 * u + rail.tuck * 9 * u, l.width - 14 * u, 0f)
        other.bottom = other.top + 56 * u
        box.set(BlockMotion.lerp(other.left, 2.6f * u, f), BlockMotion.lerp(other.top, l.railBottom + g, f),
            BlockMotion.lerp(other.right, l.width - 2.6f * u, f), BlockMotion.lerp(other.bottom, l.keyboardBottom - g, f))
        fromKey(box, fallen)
        val radius = BlockMotion.lerp(BlockMotion.lerp(18f, 8f, f.coerceIn(0f, 1f)), 22f, p.round.value)
        drawPlate(canvas, p, BlockMotion.mix(BlockMotion.mix(palette.pressed, palette.lit, 0.07f), palette.key, p.tone.value), radius, alpha)
        val name = f.coerceIn(0f, 1f) * inside
        if (name > 0f) drawLabel(canvas, box, view.resources.getString(R.string.agent_rail_nothing), view.resources.getString(R.string.agent_rail_release),
            BlockMotion.mix(palette.ink, palette.onLit, p.light.value * 2), name, l)
    }

    /** A stone in [box] whose light runs out from the finger. */
    private fun drawPlate(canvas: Canvas, p: Plate, colour: Int, radius: Float, alpha: Float) {
        val r = min(radius * u, min(box.width(), box.height()) / 2)
        paint(colour, alpha)
        canvas.drawRoundRect(box, r, r, fill)
        val light = p.light.value
        if (light <= 0f) return
        paint(palette.lit, alpha)
        if (light >= 1f) { canvas.drawRoundRect(box, r, r, fill); return }
        val cx = p.lightX.coerceIn(box.left, box.right)
        path.reset()
        path.addRoundRect(box, r, r, Path.Direction.CW)
        clip.reset()
        clip.addCircle(cx, box.centerY(), hypot(max(cx - box.left, box.right - cx), box.height() / 2) * light, Path.Direction.CW)
        clip.op(path, Path.Op.INTERSECT)
        canvas.drawPath(clip, fill)
    }

    /** What the step takes and, smaller, what happens, on the side of [box] the finger does not cover. */
    private fun drawLabel(canvas: Canvas, box: RectF, name: String, note: String?, colour: Int, alpha: Float, l: RailLayout) {
        val right = x < l.width / 2
        val base = box.centerY() + (1f - alpha) * 6 * u
        val count = canvas.save()
        canvas.clipRect(box) // a stone that falls back into the key is narrower than its label
        text.textAlign = Paint.Align.LEFT
        text.color = colour
        text.alpha = (alpha * 255).toInt()
        text.typeface = BlockStyle.face(650, 104)
        text.textSize = 17 * u
        val wide = text.measureText(name)
        val start = if (right) box.right - 24 * u - wide else box.left + 24 * u
        val down = text.textSize * 0.35f
        canvas.drawText(name, start, base + down, text)
        if (note != null) {
            text.typeface = BlockStyle.face(550, 100)
            text.textSize = 14.5f * u
            text.alpha = (alpha * 0.75f * 255).toInt()
            val x = if (right) start - 10 * u - text.measureText(note) else start + wide + 10 * u
            canvas.drawText(note, x, base + down, text)
        }
        canvas.restoreToCount(count)
    }

    private fun unit(level: RailLevel, n: Int): String {
        val (one, many) = when (level) {
            RailLevel.WORD -> R.string.agent_rail_word to R.plurals.agent_rail_words
            RailLevel.SENTENCE -> R.string.agent_rail_sentence to R.plurals.agent_rail_sentences
            RailLevel.ALL -> return view.resources.getString(R.string.agent_rail_all)
            else -> return view.resources.getString(R.string.agent_rail_letter)
        }
        return if (n == 0) view.resources.getString(one) else view.resources.getQuantityString(many, n, n)
    }

    private fun hint(level: RailLevel, count: Int, marks: Boolean): String? = when {
        count == 0 && marks -> R.string.agent_rail_kept // from another step: lifting deletes it
        count == 0 -> R.string.agent_rail_pull
        count > 0 -> R.string.agent_rail_back
        level == RailLevel.ALL -> R.string.agent_rail_marked
        else -> null
    }?.let { view.resources.getString(it) }

    private fun drawFan(canvas: Canvas) {
        val alpha = fanAlpha.value
        if (alpha <= 0f) return
        // on a low keyboard the stones come closer so that none leaves it
        val reach = min(1f, (fanY - (STONE_HEIGHT / 2 + 2) * u) / (FAN * FAN_UP * u))
        for (i in stones.indices.sortedBy { if (it == choice) 1 else 0 }) {
            val s = stones[i]
            val p = bloom[i].value
            if (p <= 0f) continue
            val turn = Math.toRadians(s.angle.toDouble())
            val r = if (s.angle % 180f == 0f) 90 * u else FAN * u
            val cx = fanX + (cos(turn) * r).toFloat()
            val cy = fanY - (sin(turn) * r * FAN_UP * reach).toFloat()
            val shown = alpha * min(1f, p * 2.6f)
            val lit = chosen[i].value
            val count = canvas.save()
            val size = BlockMotion.lerp(0.4f, 1f, BlockMotion.spring(p))
            canvas.scale(size, size, cx, cy)
            box.set(cx - 37 * u, cy - STONE_HEIGHT / 2 * u, cx + 37 * u, cy + STONE_HEIGHT / 2 * u)
            val radius = BlockMotion.lerp(8f, 26f, lit) * u
            val ring = BlockStyle.GAP * u
            paint(palette.ground, shown)
            canvas.drawRoundRect(box.left - ring, box.top - ring, box.right + ring, box.bottom + ring, radius + ring, radius + ring, fill)
            paint(BlockMotion.mix(palette.pressed, palette.lit, lit), shown)
            canvas.drawRoundRect(box, radius, radius, fill)
            drawAction(canvas, s, icons[i], cx, cy, BlockMotion.mix(palette.ink, palette.onLit, lit), shown)
            canvas.restoreToCount(count)
        }
    }

    private fun drawAction(canvas: Canvas, stone: FanStone, icon: Drawable?, cx: Float, cy: Float, colour: Int, alpha: Float) {
        text.typeface = BlockStyle.face(600, 88)
        text.textSize = 13 * u
        text.textAlign = Paint.Align.CENTER
        text.color = colour
        text.alpha = (alpha * 255).toInt()
        val lines = lines(view.resources.getString(stone.label), LABEL * u)
        val widest = lines.maxOf { text.measureText(it) }
        if (widest > LABEL * u) text.textSize *= LABEL * u / widest
        val step = text.textSize * 1.08f
        val iconSize = 22 * u
        var y = cy - (iconSize + 2 * u + step * lines.size) / 2
        icon?.let {
            it.setBounds((cx - iconSize / 2).toInt(), y.toInt(), (cx + iconSize / 2).toInt(), (y + iconSize).toInt())
            it.colorFilter = PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN)
            it.alpha = (alpha * 255).toInt()
            it.draw(canvas)
        }
        y += iconSize + 2 * u
        for (s in lines) { canvas.drawText(s, cx, y + step * 0.8f, text); y += step }
    }

    /** One line, or two broken at a blank or a soft hyphen when it is too wide. */
    private fun lines(label: String, width: Float): List<String> {
        val whole = label.replace("\u00AD", "")
        if (text.measureText(whole) <= width) return listOf(whole)
        val at = label.indices.filter { label[it] == ' ' || label[it] == '\u00AD' }.minByOrNull { abs(it - label.length / 2) } ?: return listOf(whole)
        return listOf(label.substring(0, at) + if (label[at] == '\u00AD') "-" else "", label.substring(at + 1)).map { it.replace("\u00AD", "") }
    }

    private fun paint(colour: Int, alpha: Float) {
        fill.color = colour
        fill.alpha = (alpha.coerceIn(0f, 1f) * 255).toInt()
    }

    private companion object {
        const val NEVER = Long.MIN_VALUE / 4
        const val WHITE = -0x1
        const val SIDE = 2f
        /** Width of a character on the rail, as far as a slow finger goes for one step. */
        const val LETTER = 13f
        const val OPEN = 340L
        /** The stones of the fan: so far from the finger, upwards a little further, that they lie beside each other. */
        const val FAN = 94f
        const val FAN_UP = 1.1f
        const val STONE_HEIGHT = 60f
        const val LABEL = 62f
        /** Labels and icons get smaller in rows lower than this. */
        const val ROW_LABEL = 36f
        const val CLOSED_AFTER = 320L
        const val FADE = 160f
        /** The keys of the rail's own row are pushed together: they are gone before that shows. */
        const val ROW_FADE = 90f
        /** Delay of the keys that give way per unit from the finger (ms). */
        const val WAVE = 0.42f
        const val SQUASH = 420L
        val SQUASH_Y = floatArrayOf(0f, 5f, -1f, 0f)
        val SQUASH_SX = floatArrayOf(1f, 1.012f, 0.998f, 1f)
        val SQUASH_SY = floatArrayOf(1f, 0.93f, 1.02f, 1f)
        val LINEAR: (Float) -> Float = { it }
        val EASE: (Float) -> Float = { BlockMotion.EASE.getInterpolation(it) }
        private val POP_X = floatArrayOf(0f, 0.08f, 0.18f, 0.27f, 0.36f, 0.42f, 0.55f, 0.68f, 1f)
        private val POP_Y = floatArrayOf(0f, 0.18f, 0.58f, 0.9f, 1.05f, 1.07f, 1.03f, 0.99f, 1f)
        /** The steps jump up: faster than the spring and a little further over. */
        val POP: (Float) -> Float = { t ->
            var i = 1
            while (i < POP_X.size - 1 && POP_X[i] < t) i++
            BlockMotion.lerp(POP_Y[i - 1], POP_Y[i], (t - POP_X[i - 1]) / (POP_X[i] - POP_X[i - 1]))
        }
    }
}
