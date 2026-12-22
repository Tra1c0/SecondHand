// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.animation.AnimationUtils
import helium314.keyboard.keyboard.internal.KeyDrawParams
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.Constants
import java.util.IdentityHashMap
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Draws the keys of the Block look as stones of one plate (see [BlockStyle]) and moves them as
 * the preview does (see [BlockMotion]). Every stone fills the key's cell, the area up to the
 * middle of the joint to its neighbours, minus half a joint, so that the narrow joints are the
 * only background between keys. Only the main keyboard draws stones; [KeyboardView] asks
 * [forView] once and falls back to its drawables without a painter.
 *
 * Movements: a pressed letter gets a lighter stone and a lit cap above it that carries the letter
 * ([drawCaps], drawn over the whole input view); a pressed function key fills with light from the
 * finger and rounds off; the letters of a new shift state come in as a wave from the shift key; a
 * new page (symbols, numbers) moves its stones from the old ones and rolls its labels in; the
 * delete icon nudges and swings while repeating. Input never waits for any of this.
 *
 * The popup of a long press ([popup]) is a row of stones in the pressed colour with round ends;
 * the chosen one is lit and round.
 */
class BlockKeyPainter(
    private val view: KeyboardView,
    private val palette: BlockStyle.Palette,
    /** False with system animations off: every state shows at once. */
    private val motion: Boolean,
    /** Paints a popup keyboard instead of the main one. */
    private val popup: Boolean = false,
) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val capText = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val lightPath = Path()
    private val rect = RectF()
    private val other = RectF()
    private val radii = FloatArray(8)
    private var cellsOf: Keyboard? = null
    private var cellsWidth = 0
    private var cellsHeight = 0
    private val popupEnds = IdentityHashMap<Key, Int>()
    private var tintedIcon: Drawable? = null
    private var tintedIconFilter: ColorFilter? = null
    private val cells = IdentityHashMap<Key, BlockGeometry.Cell>()
    private var unit = 1f

    /** A key under a finger or coming back from it. */
    private class Press(var key: Key) {
        /** A letter (cap, lighter stone) rather than a function key (light, round, dark ink). */
        var char = false
        var pressed = false
        var at = 0L
        var px = 0f
        var py = 0f
        var cap = false
        var heldAt = -1L
        // the values when the state last changed, so that a movement turns back from where it is
        var light0 = 0f
        var round0 = 0f
        var ink0 = 0f
        var cap0 = 0f
        var capAlpha0 = 0f
        var bg0 = 0f
        var shift0 = 0f
        // what the keyboard view drew as label, for the cap
        var label: String? = null
        var textSize = 0f
        var typeface: Typeface? = null
        var labelX = 0f
        var baseline = 0f
    }
    private val presses = IdentityHashMap<Key, Press>()
    /** Keys of an old keyboard whose press moved to the new one while the finger stayed down. */
    private val moved = IdentityHashMap<Key, Key>()
    // the last point of each finger, by pointer id
    private val touchX = FloatArray(MAX_POINTERS) { Float.NaN }
    private val touchY = FloatArray(MAX_POINTERS) { Float.NaN }

    // the shift wave and the page change
    private var waveAt = -1L
    private var waveX = 0f
    private var waveY = 0f
    private var morphAt = -1L
    private var morphX = 0f
    private var morphY = 0f
    private val oldStones = ArrayList<RectF>()
    private val morphFrom = IdentityHashMap<Key, RectF?>()
    // opening the keyboard: when it began, and the tops of the rows (from the top) to find how far a row is from the bottom
    private var riseAt = -1L
    private var riseDelay = BlockMotion.RISE_DELAY
    private val rowTops = ArrayList<Float>()

    /** The rail of a swipe on the space bar or the delete key, its steps and the fan (stage 133). */
    val rail: BlockRailPainter? = if (popup) null else BlockRailPainter(view, palette, motion, this)
    /** How much of the key being drawn is there while the rail is open. */
    private var veil = 1f

    /** The overlay that draws the caps, set by [MainKeyboardView]. */
    var capView: BlockCapPreview? = null

    private var frameRequested = false
    private val nextFrame = Runnable {
        frameRequested = false
        view.invalidateAllKeys()
        capView?.invalidate()
    }

    private fun now() = AnimationUtils.currentAnimationTimeMillis()
    private fun elapsed(since: Long) = if (motion) now() - since else Long.MAX_VALUE / 2

    // ---------------------------------------------------------------- input from the keyboard view

    /** Where finger [pointer] is, in keyboard coordinates; the light of a function key starts there. */
    fun touchAt(pointer: Int, x: Float, y: Float) {
        if (pointer !in 0 until MAX_POINTERS) return
        touchX[pointer] = x
        touchY[pointer] = y
    }

    /** Where finger [pointer] was last, in keyboard coordinates; null if it is not down here. */
    fun finger(pointer: Int): PointF? =
        if (pointer !in 0 until MAX_POINTERS || touchX[pointer].isNaN()) null else PointF(touchX[pointer], touchY[pointer])

    /** The rows of the keyboard shown now, for the rail of the key with [code]. */
    class Rows(val tops: FloatArray, val bottom: Float, val width: Float, val row: Int, val unit: Float)

    fun rowsOf(code: Int): Rows? {
        val keyboard = view.keyboard ?: return null
        val key = keyboard.sortedKeys.firstOrNull { it.code == code && !it.isSpacer } ?: return null
        val cell = cellOf(key, keyboard) ?: return null
        val row = rowTops.indexOf(cell.top)
        if (row < 0) return null
        return Rows(rowTops.toFloatArray(), cells.values.maxOf { it.bottom }, keyboard.mOccupiedWidth.toFloat(), row, unitOf(keyboard))
    }

    /** The rail takes the place of the key with [code]: its stone goes to [out], its press ends without a movement of its own. */
    fun takeKey(code: Int, out: RectF) {
        val keyboard = view.keyboard ?: return
        val key = keyboard.sortedKeys.firstOrNull { it.code == code && !it.isSpacer } ?: return
        BlockGeometry.stone(cellOf(key, keyboard) ?: return, unitOf(keyboard), out)
        presses.keys.removeAll { it.code == code }
    }

    /** Something of the rail changed: draw again. */
    fun changed() { if (motion) requestFrame() else view.invalidateAllKeys() }

    fun touchEnded(pointer: Int) {
        if (pointer !in 0 until MAX_POINTERS) return
        touchX[pointer] = Float.NaN
        touchY[pointer] = Float.NaN
    }

    fun onPressed(key: Key, withCap: Boolean) {
        val press = presses.getOrPut(key) { Press(key) }
        capture(press)
        press.pressed = true
        press.at = now()
        press.char = kindOf(key, view.keyboard) == Kind.CHAR
        press.cap = withCap && press.char
        press.heldAt = -1L
        // the finger on this key; with none (a key pressed by code) the light starts in the middle
        press.px = key.x + key.width / 2f
        press.py = key.y + key.height / 2f
        for (i in 0 until MAX_POINTERS) {
            val x = touchX[i]
            val y = touchY[i]
            if (x.isNaN() || x < key.x - key.horizontalGap || x > key.x + key.width + key.horizontalGap ||
                y < key.y - key.verticalGap || y > key.y + key.height + key.verticalGap) continue
            press.px = x
            press.py = y
            break
        }
        requestFrame()
    }

    /** The view left its window (a new input view, or the move to a floating keyboard): no press and no cap outlives it. */
    fun onDetached() {
        presses.clear()
        moved.clear()
        morphAt = -1L
        waveAt = -1L
        rail?.drop()
        view.removeCallbacks(nextFrame)
        frameRequested = false
        capView?.invalidate()
    }

    /** The popup takes over a long press: caps go at once, their letters are back on the keys. */
    fun dropCaps() {
        val t = now()
        presses.values.forEach { if (it.cap) it.heldAt = t }
        requestFrame()
    }

    fun onReleased(key: Key, animated: Boolean) {
        val press = presses[moved.remove(key) ?: key] ?: return
        capture(press)
        press.pressed = false
        press.at = if (animated) now() else Long.MIN_VALUE / 4
        requestFrame()
    }

    /**
     * The keyboard opens (stage 115c): its keys start as one closed plate in the key colour, and row by row from the bottom the
     * joints open and the stones take their colours ([BlockMotion.RISE_DELAY]). The labels are there all the time; nothing
     * waits for this. Without system animations nothing happens. [delay]: until the first row opens; none when the keys come back
     * from the emoji page, the clipboard or the tools (stage 131), where no window slides in first.
     */
    @JvmOverloads
    fun rise(delay: Long = BlockMotion.RISE_DELAY) {
        if (!motion || popup) return
        riseDelay = delay
        riseAt = now()
        requestFrame()
    }

    /** How far the stones of the row of [cell] have opened: 0 closed, 1 open (also when the keyboard does not open). */
    private fun open(cell: BlockGeometry.Cell): Float {
        if (riseAt < 0) return 1f
        val row = rowTops.indexOf(cell.top)
        val fromBottom = if (row < 0) 0 else rowTops.size - 1 - row
        val delay = riseDelay + fromBottom * BlockMotion.RISE_ROW_STEP
        return BlockMotion.EASE.getInterpolation(BlockMotion.progress(elapsed(riseAt) - delay, BlockMotion.RISE_OPEN))
    }

    /**
     * A stone of [cell] while the keyboard opens, [f] of the way: [stone] is larger by up to [BlockStyle.RISE_OUTSET] units on
     * every side, its corners [BlockStyle.RISE_RADIUS] units (those of the plate keep theirs). Changes [stone] and [radii].
     */
    private fun closeUp(stone: RectF, cell: BlockGeometry.Cell, f: Float) {
        if (f >= 1f) return
        val out = BlockStyle.RISE_OUTSET * unit * (1f - f)
        stone.inset(-out, -out)
        val plate = booleanArrayOf(cell.topRow && cell.first, cell.topRow && cell.last, cell.bottomRow && cell.last, cell.bottomRow && cell.first)
        for (i in 0 until 4) {
            val closed = if (plate[i]) BlockStyle.OUTER_RADIUS * unit else BlockStyle.RISE_RADIUS * unit
            val r = BlockMotion.lerp(closed, radii[2 * i], f)
            radii[2 * i] = r
            radii[2 * i + 1] = r
        }
    }

    fun onKeyboardChanged(old: Keyboard?, new: Keyboard) {
        if (old == null || old === new) return
        rail?.onKeyboardChanged(old.mOccupiedWidth == new.mOccupiedWidth && old.mOccupiedHeight == new.mOccupiedHeight && old.mId.element.isAlphabet == new.mId.element.isAlphabet)
        // a key still under a finger keeps its press on the key at the same place of the new keyboard
        // (shift turns "a" into "A"); its release comes with the old key
        val held = presses.values.filter { it.pressed }
        val movedBefore = HashMap(moved)
        presses.clear()
        moved.clear()
        for (p in held) {
            val cx = p.key.x + p.key.width / 2f
            val cy = p.key.y + p.key.height / 2f
            val match = new.sortedKeys.firstOrNull {
                !it.isSpacer && abs(it.x + it.width / 2f - cx) < it.width / 2f && abs(it.y + it.height / 2f - cy) < it.height / 2f
            } ?: continue
            movedBefore.forEach { (from, to) -> if (to === p.key) moved[from] = match }
            moved[p.key] = match
            p.key = match
            p.char = kindOf(match, new) == Kind.CHAR
            p.cap = p.cap && p.char
            presses[match] = p
        }
        if (!motion) return
        val oldElement = old.mId.element
        val newElement = new.mId.element
        if (oldElement.isAlphabet && newElement.isAlphabet) {
            if (oldElement.isAlphabetShifted == newElement.isAlphabetShifted) return
            val shift = new.sortedKeys.firstOrNull { it.code == KeyCode.SHIFT } ?: return
            waveAt = now()
            waveX = shift.x + shift.width / 2f
            waveY = shift.y + shift.height / 2f
        } else if (old.mOccupiedWidth == new.mOccupiedWidth && old.mOccupiedHeight == new.mOccupiedHeight) {
            // the stones move from where the old page had them
            oldStones.clear()
            val oldUnit = unitOf(old)
            val oldCells = cellsFor(old)
            old.sortedKeys.forEach { key -> oldCells[key]?.let { oldStones.add(BlockGeometry.stone(it, oldUnit)) } }
            morphFrom.clear()
            val switch = new.sortedKeys.firstOrNull { it.code == KeyCode.SYMBOL_ALPHA || it.code == KeyCode.ALPHA || it.code == KeyCode.SYMBOL }
            morphX = switch?.let { it.x + it.width / 2f } ?: (new.mOccupiedWidth / 2f)
            morphY = switch?.let { it.y + it.height / 2f } ?: (new.mOccupiedHeight / 2f)
            morphAt = now()
        }
        requestFrame()
    }

    // ---------------------------------------------------------------- values at this moment

    private fun light(p: Press): Float = if (p.pressed)
        BlockMotion.lerp(p.light0, 1f, BlockMotion.LIGHT.getInterpolation(BlockMotion.progress(elapsed(p.at), BlockMotion.LIGHT_IN)))
    else BlockMotion.lerp(p.light0, 0f, BlockMotion.LIGHT.getInterpolation(BlockMotion.progress(elapsed(p.at), BlockMotion.LIGHT_OUT)))

    private fun round(p: Press): Float = if (p.pressed)
        BlockMotion.lerp(p.round0, 1f, BlockMotion.spring(BlockMotion.progress(elapsed(p.at), BlockMotion.ROUND_IN)))
    else BlockMotion.lerp(p.round0, 0f, BlockMotion.spring(BlockMotion.progress(elapsed(p.at), BlockMotion.ROUND_OUT)))

    private fun ink(p: Press): Float = if (p.pressed)
        BlockMotion.lerp(p.ink0, 1f, BlockMotion.progress(elapsed(p.at), BlockMotion.INK_IN))
    else BlockMotion.lerp(p.ink0, 0f, BlockMotion.progress(elapsed(p.at) - BlockMotion.INK_OUT_DELAY, BlockMotion.INK_OUT))

    private fun pressedBg(p: Press): Float = if (p.pressed) 1f
        else BlockMotion.lerp(p.bg0, 0f, BlockMotion.EASE_OUT.getInterpolation(BlockMotion.progress(elapsed(p.at), BlockMotion.PRESSED_OUT)))

    private fun cap(p: Press): Float = if (p.pressed)
        BlockMotion.lerp(p.cap0, 1f, BlockMotion.EASE_OUT.getInterpolation(BlockMotion.progress(elapsed(p.at), BlockMotion.CAP_IN)))
    else BlockMotion.lerp(p.cap0, 0f, BlockMotion.EASE.getInterpolation(BlockMotion.progress(elapsed(p.at), BlockMotion.CAP_OUT)))

    private fun capAlpha(p: Press): Float = when {
        !p.cap || p.heldAt >= 0 -> 0f
        p.pressed -> 1f
        else -> p.capAlpha0 * (1f - BlockMotion.FADE.getInterpolation(BlockMotion.progress(elapsed(p.at), BlockMotion.CAP_OUT)))
    }

    /** Offset of the delete icon in units: a nudge, then a swing while the key repeats. */
    private fun shift(p: Press): Float {
        val t = elapsed(p.at)
        if (!p.pressed) return BlockMotion.lerp(p.shift0, 0f, BlockMotion.EASE.getInterpolation(BlockMotion.progress(t, BlockMotion.NUDGE)))
        if (!motion) return 0f
        if (t < BlockMotion.REPEAT_AFTER) return BlockMotion.lerp(p.shift0, -3f, BlockMotion.EASE.getInterpolation(BlockMotion.progress(t, BlockMotion.NUDGE)))
        val step = (t - BlockMotion.REPEAT_AFTER) / BlockMotion.SWING
        val f = BlockMotion.EASE.getInterpolation(((t - BlockMotion.REPEAT_AFTER) % BlockMotion.SWING).toFloat() / BlockMotion.SWING)
        val from = if (step == 0L) -3f else if (step % 2 == 0L) -3.6f else -1.6f
        val to = if (step % 2 == 0L) -1.6f else -3.6f
        return BlockMotion.lerp(from, to, f)
    }

    private fun capture(p: Press) {
        p.light0 = light(p)
        p.round0 = round(p)
        p.ink0 = ink(p)
        p.cap0 = cap(p)
        p.capAlpha0 = capAlpha(p)
        p.bg0 = pressedBg(p)
        p.shift0 = if (p.key.code == KeyCode.DELETE) shift(p) else 0f
    }

    private fun settled(p: Press): Boolean = !p.pressed && if (p.char) pressedBg(p) == 0f && capAlpha(p) == 0f
        else light(p) == 0f && round(p) == 0f && ink(p) == 0f && (p.key.code != KeyCode.DELETE || shift(p) == 0f)

    /** True while something moves. */
    fun needsNextFrame(): Boolean {
        presses.values.removeAll { settled(it) }
        val railMoves = rail?.needsFrame() == true
        if (!motion) return false
        val t = now()
        if (waveAt >= 0 && t - waveAt > BlockMotion.WAVE + maxDelay(BlockMotion.WAVE_DELAY_PER_UNIT)) waveAt = -1L
        if (morphAt >= 0 && t - morphAt > BlockMotion.ROLL_IN_DELAY + BlockMotion.ROLL_IN + maxDelay(BlockMotion.ROLL_DELAY_PER_UNIT)) {
            morphAt = -1L
            morphFrom.clear()
            oldStones.clear()
        }
        // rows are counted when the stones are drawn; until then a keyboard of up to eight rows is assumed
        if (riseAt >= 0 && t - riseAt > riseDelay + maxOf(rowTops.size, 8) * BlockMotion.RISE_ROW_STEP + BlockMotion.RISE_OPEN) riseAt = -1L
        return railMoves || waveAt >= 0 || morphAt >= 0 || riseAt >= 0 || presses.values.any {
            !it.pressed || it.key.code == KeyCode.DELETE || elapsed(it.at) < (if (it.char) BlockMotion.CAP_IN else BlockMotion.ROUND_IN)
        }
    }

    /** Waves cross the keyboard in the same time on every width, so they count in shares of the width. */
    private fun delayUnit() = maxOf(1, view.keyboard?.mOccupiedWidth ?: 0) / BlockStyle.UNIT_WIDTH
    /** Longest delay of a wave or roll, for a keyboard 1.2 times as high as wide at most. */
    private fun maxDelay(perUnit: Float) = (BlockStyle.UNIT_WIDTH * 1.6f * perUnit).toLong()

    /**
     * After a change of state: the caps redraw in the same frame as the key the view has just
     * invalidated (a letter must never be missing from both), then frame after frame while
     * something moves.
     */
    private fun requestFrame() {
        capView?.invalidate()
        nextFrame()
    }

    private fun nextFrame() {
        if (frameRequested || !motion) return
        frameRequested = true
        view.postOnAnimation(nextFrame)
    }

    /** Called at the end of drawing the keyboard and the caps: asks for the next frame while something moves. */
    fun afterDraw() {
        if (needsNextFrame()) nextFrame()
    }

    // ---------------------------------------------------------------- stones

    /**
     * Draws the stone of [key] on [canvas], which is translated to the key's draw position as in
     * [KeyboardView.onDrawKeyBackground]. Returns false if it drew nothing (no keyboard yet).
     */
    fun drawStone(key: Key, canvas: Canvas, keyboard: Keyboard?): Boolean {
        if (popup) return keyboard != null && drawPopupStone(key, canvas, keyboard)
        val cell = cellOf(key, keyboard) ?: return false
        unit = unitOf(keyboard!!)
        val open = open(cell)
        val rail = rail?.takeIf { it.active } ?: return drawStone(key, canvas, keyboard, cell, open)
        // stage 133: the rail is open: the row is lower, or the key gives way
        val veil = rail.veil(key, cell)
        if (veil <= 0f) return true
        val place = rail.place(cell)
        val size = rail.size(cell, veil)
        val count = canvas.save()
        if (size != 1f) canvas.scale(size, size, (place.left + place.right) / 2 - key.drawX, (place.top + place.bottom) / 2 - key.y)
        this.veil = veil
        drawStone(key, canvas, keyboard, place, open)
        this.veil = 1f
        canvas.restoreToCount(count)
        return true
    }

    /** Colour of the next stone, as far as its key is there. */
    private fun tint(colour: Int) {
        fill.color = colour
        if (veil < 1f) fill.alpha = (fill.alpha * veil).toInt()
    }

    private fun drawStone(key: Key, canvas: Canvas, keyboard: Keyboard, cell: BlockGeometry.Cell, open: Float): Boolean {
        val dx = key.drawX.toFloat()
        val dy = key.y.toFloat()
        val kind = kindOf(key, keyboard)
        val press = presses[key]
        val morph = morphStone(key, cell)
        if (morph == null && kind == Kind.CHAR &&
            BlockGeometry.mainStone(cell, key.x.toFloat(), (key.x + key.width).toFloat(), unit, other) != null) {
            // the outer key of a short row: a half stone at the edge and a whole stone around the letter
            // the half stone lies at the edge of the plate and takes its corners there
            tint(BlockMotion.mix(palette.key, palette.functionalKey, open))
            BlockGeometry.halfStone(cell, other, unit, rect)
            BlockGeometry.radii(cell, unit, 0f, radii, 0f, rect.width(), rect.height())
            closeUp(rect, cell, open)
            path.reset()
            path.addRoundRect(rect.left - dx, rect.top - dy, rect.right - dx, rect.bottom - dy, radii, Path.Direction.CW)
            canvas.drawPath(path, fill)
            tint(BlockMotion.mix(palette.key, palette.pressed, press?.let { pressedBg(it) } ?: 0f))
            val out = BlockStyle.RISE_OUTSET * unit * (1f - open)
            other.inset(-out, -out)
            drawRound(canvas, other, dx, dy, BlockMotion.lerp(BlockStyle.RISE_RADIUS, BlockStyle.INNER_RADIUS, open) * unit)
            return true
        }
        val stone = morph ?: BlockGeometry.stone(cell, unit, rect)
        var round = 0f
        var progress = 0f
        if (kind == Kind.ENTER || kind == Kind.SHIFT_ON) {
            round = BlockStyle.PILL_RADIUS
            progress = 1f
        } else if (kind != Kind.CHAR && press != null) {
            round = BlockStyle.PRESSED_RADIUS
            progress = round(press)
        }
        BlockGeometry.radii(cell, unit, round, radii, progress, stone.width(), stone.height())
        closeUp(stone, cell, open)
        path.reset()
        path.addRoundRect(stone.left - dx, stone.top - dy, stone.right - dx, stone.bottom - dy, radii, Path.Direction.CW)
        val hushed = rail?.hushed() ?: 0f // the fan is open: nothing else is lit
        tint(BlockMotion.mix(palette.key, when (kind) {
            Kind.ENTER, Kind.SHIFT_ON -> BlockMotion.mix(palette.lit, palette.functionalKey, hushed)
            Kind.SPACE -> BlockMotion.mix(palette.key, palette.functionalKey, hushed)
            Kind.CHAR -> BlockMotion.mix(restColor(kind, cell), palette.pressed, press?.let { pressedBg(it) } ?: 0f)
            else -> restColor(kind, cell)
        }, open))
        canvas.drawPath(path, fill)
        // the light of a function key runs out from the finger
        val light = if (kind == Kind.CHAR || kind == Kind.SHIFT_ON || press == null) 0f else light(press)
        if (light > 0f) {
            tint(if (kind == Kind.ENTER) WHITE else palette.lit)
            if (light >= 1f) canvas.drawPath(path, fill)
            else {
                val l = stone.left - dx
                val t = stone.top - dy
                val r = stone.right - dx
                val b = stone.bottom - dy
                val px = (press!!.px - dx).coerceIn(l, r)
                val py = (press.py - dy).coerceIn(t, b)
                val reach = max(max(hypot(px - l, py - t), hypot(px - r, py - t)), max(hypot(px - l, py - b), hypot(px - r, py - b)))
                lightPath.reset()
                lightPath.addCircle(px, py, reach * light, Path.Direction.CW)
                lightPath.op(path, Path.Op.INTERSECT)
                canvas.drawPath(lightPath, fill)
            }
        }
        return true
    }

    /** During a page change, the stone between the old page's nearest stone and this one; else null. */
    private fun morphStone(key: Key, cell: BlockGeometry.Cell): RectF? {
        if (morphAt < 0 || oldStones.isEmpty()) return null
        val target = BlockGeometry.stone(cell, unit, rect)
        val from = morphFrom.getOrPut(key) {
            var best: RectF? = null
            var bestArea = 0f
            for (old in oldStones) {
                val w = minOf(old.right, target.right) - maxOf(old.left, target.left)
                val h = minOf(old.bottom, target.bottom) - maxOf(old.top, target.top)
                if (w > 0 && h > 0 && w * h > bestArea) {
                    bestArea = w * h
                    best = old
                }
            }
            best
        } ?: return null
        val f = BlockMotion.EASE.getInterpolation(BlockMotion.progress(now() - morphAt, BlockMotion.MORPH))
        if (f >= 1f) return null
        target.set(BlockMotion.lerp(from.left, target.left, f), BlockMotion.lerp(from.top, target.top, f),
            BlockMotion.lerp(from.right, target.right, f), BlockMotion.lerp(from.bottom, target.bottom, f))
        return target
    }

    /**
     * A key of the popup: a stone 2.2 units inside the key, the inner radius, round (21 units) at
     * both ends of its row; the chosen key is lit and round all over.
     */
    private fun drawPopupStone(key: Key, canvas: Canvas, keyboard: Keyboard): Boolean {
        if (key.isSpacer) return true
        if (cellsOf !== keyboard) {
            popupEnds.clear()
            keyboard.sortedKeys.filter { !it.isSpacer }.groupBy { it.y }.values.forEach { row ->
                row.minByOrNull { it.x }?.let { popupEnds[it] = (popupEnds[it] ?: 0) or FIRST }
                row.maxByOrNull { it.x }?.let { popupEnds[it] = (popupEnds[it] ?: 0) or LAST }
            }
            cellsOf = keyboard
        }
        val u = minOf(key.width / 40f, key.height / 46f)
        val g = BlockStyle.GAP * u / 2
        val w = key.drawWidth.toFloat()
        val h = key.height.toFloat()
        val inner = BlockStyle.INNER_RADIUS * u
        val round = minOf(21f * u, minOf(w, h) / 2 - g)
        val ends = popupEnds[key] ?: 0
        val chosen = key.isPressedOrLocked
        val left = if (chosen || ends and FIRST != 0) round else inner
        val right = if (chosen || ends and LAST != 0) round else inner
        radii[0] = left; radii[1] = left; radii[6] = left; radii[7] = left
        radii[2] = right; radii[3] = right; radii[4] = right; radii[5] = right
        path.reset()
        path.addRoundRect(g, g, w - g, h - g, radii, Path.Direction.CW)
        fill.color = if (chosen) palette.lit else palette.pressed
        canvas.drawPath(path, fill)
        return true
    }

    private fun drawRound(canvas: Canvas, stone: RectF, dx: Float, dy: Float, radius: Float) {
        val r = minOf(radius, minOf(stone.width(), stone.height()) / 2)
        canvas.drawRoundRect(stone.left - dx, stone.top - dy, stone.right - dx, stone.bottom - dy, r, r, fill)
    }

    private fun restColor(kind: Kind, cell: BlockGeometry.Cell): Int =
        if (cell.numberRow || kind == Kind.FUNCTION || (kind == Kind.CHAR && cell.functional)) palette.functionalKey else palette.key

    // ---------------------------------------------------------------- labels and icons

    /**
     * Before the label of [key] is drawn: squeezes it for the shift wave or rolls it in after a
     * page change, by transforming [canvas] (translated to the key) and the label's alpha. Returns
     * the save count to restore, or -1 if nothing changed.
     */
    fun beginLabel(key: Key, canvas: Canvas, params: KeyDrawParams): Int {
        if (popup) return -1
        val keyboard = view.keyboard ?: return -1
        val rail = rail?.takeIf { it.active } ?: return beginOwnLabel(key, keyboard, canvas, params)
        // stage 133: the label goes with its stone; it is not squeezed, only smaller where the key gives way
        val cell = cellOf(key, keyboard) ?: return -1
        val veil = rail.veil(key, cell)
        val place = rail.place(cell)
        val dx = (place.left + place.right - cell.left - cell.right) / 2
        val dy = (place.top + place.bottom - cell.top - cell.bottom) / 2
        val size = rail.size(cell, veil) * rail.labelSize(cell, place)
        val count = canvas.save()
        canvas.translate(dx, dy)
        if (size != 1f) canvas.scale(size, size, key.drawWidth / 2f, key.height / 2f)
        beginOwnLabel(key, keyboard, canvas, params)
        params.mAnimAlpha = (params.mAnimAlpha * veil * rail.labelShare(cell, place) * (1f - rail.hushed())).toInt()
        return count
    }

    /** The label of [key] is not there at all now: it gave way to the rail, or the fan is open. */
    fun hidesLabel(key: Key): Boolean {
        val rail = rail?.takeIf { it.active } ?: return false
        val cell = cellOf(key, view.keyboard) ?: return false
        return rail.hushed() > 0.95f || rail.veil(key, cell) < 0.05f
    }

    /** Share of the alpha a label drawn outside of the key's own way (the language on the space bar) has left. */
    fun labelShare(key: Key): Float {
        val rail = rail?.takeIf { it.active } ?: return 1f
        val cell = cellOf(key, view.keyboard) ?: return 1f
        return rail.veil(key, cell) * (1f - rail.hushed())
    }

    private fun beginOwnLabel(key: Key, keyboard: Keyboard, canvas: Canvas, params: KeyDrawParams): Int {
        val t = now()
        val cx = key.x + key.width / 2f
        val cy = key.y + key.height / 2f
        if (waveAt >= 0 && kindOf(key, keyboard) == Kind.CHAR) {
            val delay = (hypot(cx - waveX, cy - waveY) / delayUnit() * BlockMotion.WAVE_DELAY_PER_UNIT).toLong()
            val p = BlockMotion.progress(t - waveAt - delay, BlockMotion.WAVE)
            if (p >= 1f) return -1
            val count = canvas.save()
            canvas.scale(1f, BlockMotion.lerp(0.66f, 1f, BlockMotion.spring(p)), key.drawWidth / 2f, key.height / 2f)
            params.mAnimAlpha = (255 * p).toInt()
            return count
        }
        if (morphAt >= 0) {
            val delay = BlockMotion.ROLL_IN_DELAY + (hypot(cx - morphX, cy - morphY) / delayUnit() * BlockMotion.ROLL_DELAY_PER_UNIT).toLong()
            val p = BlockMotion.EASE.getInterpolation(BlockMotion.progress(t - morphAt - delay, BlockMotion.ROLL_IN))
            if (p >= 1f) return -1
            val count = canvas.save()
            canvas.translate(0f, (1f - p) * 15f * unit)
            params.mAnimAlpha = (255 * p).toInt()
            return count
        }
        return -1
    }

    /**
     * True if the cap of [key] carries its label now; the keyboard view then leaves the label
     * out. Remembers how the view would draw it ([paint] as set up for the label, position
     * relative to the key) so that the cap draws the same letter.
     */
    fun takesLabel(key: Key, label: String, paint: Paint, x: Float, baseline: Float): Boolean {
        val press = presses[key] ?: return false
        if (!press.cap || capAlpha(press) <= 0f) return false
        press.label = label
        press.textSize = paint.textSize
        press.typeface = paint.typeface
        press.labelX = x
        press.baseline = baseline
        return true
    }

    /** The hint letter hides while the cap is up. */
    fun hidesHint(key: Key): Boolean = presses[key]?.let { it.cap && capAlpha(it) > 0f } ?: false || rail?.hidesHints == true

    /** Draws what lies over the keys: the rail, its steps and the fan (stage 133). */
    fun drawOver(canvas: Canvas) {
        val rail = rail?.takeIf { it.active } ?: return
        val count = canvas.save()
        canvas.translate(view.paddingLeft.toFloat(), view.paddingTop.toFloat())
        rail.draw(canvas)
        canvas.restoreToCount(count)
    }

    /** Horizontal offset of the icon of [key] in pixels (the delete key nudges). */
    fun iconShift(key: Key): Float {
        if (key.code != KeyCode.DELETE) return 0f
        val press = presses[key] ?: return 0f
        return shift(press) * unit
    }

    /** Text colour of [key]: dark on a lit stone, [themeColor] otherwise. */
    fun labelColor(key: Key, keyboard: Keyboard?, themeColor: Int): Int =
        if (keyboard == null) themeColor else rising(key, keyboard, BlockMotion.mix(themeColor, palette.onLit, inkOf(key, keyboard)))

    /**
     * While the keyboard opens, Enter and an active shift are still key-coloured stones: their label is light (ink) until their
     * row opens, then [colour], the dark one of a lit stone.
     */
    private fun rising(key: Key, keyboard: Keyboard, colour: Int): Int {
        if (riseAt < 0 || popup) return colour
        val kind = kindOf(key, keyboard)
        if (kind != Kind.ENTER && kind != Kind.SHIFT_ON) return colour
        val cell = cellOf(key, keyboard) ?: return colour
        return BlockMotion.mix(palette.ink, colour, open(cell))
    }

    /**
     * Gives the icon of a lit stone (Enter, active shift, a pressed function key) the dark colour
     * for this one draw. Icons are shared drawables coloured by a filter of the theme: the filter
     * is replaced only here and [restoreIcon] puts it back right after drawing.
     */
    fun tintIcon(key: Key, keyboard: Keyboard?, icon: Drawable, themeColor: Int) {
        if (keyboard == null) return
        val ink = inkOf(key, keyboard)
        val colour = rising(key, keyboard, BlockMotion.mix(themeColor, palette.onLit, ink))
        if (ink <= 0f && colour == themeColor) return
        tintedIcon = icon
        tintedIconFilter = icon.colorFilter
        icon.colorFilter = PorterDuffColorFilter(colour, PorterDuff.Mode.SRC_IN)
    }

    fun restoreIcon() {
        val icon = tintedIcon ?: return
        icon.colorFilter = tintedIconFilter
        tintedIcon = null
        tintedIconFilter = null
    }

    private fun inkOf(key: Key, keyboard: Keyboard): Float = if (popup) (if (key.isPressedOrLocked) 1f else 0f)
        else when (kindOf(key, keyboard)) {
        Kind.ENTER, Kind.SHIFT_ON -> 1f
        Kind.CHAR -> 0f
        else -> presses[key]?.let { ink(it) } ?: 0f
    }

    // ---------------------------------------------------------------- caps

    /**
     * Draws the caps of pressed letters on the overlay of the whole input view; [canvas] is
     * translated to the keyboard view. A cap is a lit column 42 units wide that rises 46 units
     * above the key, with a ring in the ground colour, and carries the letter 1.36 times larger.
     */
    fun drawCaps(canvas: Canvas) {
        val keyboard = view.keyboard ?: return
        val padLeft = view.paddingLeft.toFloat()
        val padTop = view.paddingTop.toFloat()
        for (press in presses.values) {
            val alpha = capAlpha(press)
            if (alpha <= 0f) continue
            val key = press.key
            val cell = cellOf(key, keyboard) ?: continue
            val c = cap(press)
            val stone = BlockGeometry.mainStone(cell, key.x.toFloat(), (key.x + key.width).toFloat(), unit, other)
                ?: BlockGeometry.stone(cell, unit, other)
            val cx = key.drawX + (if (press.label != null) press.labelX else key.drawWidth / 2f)
            rect.set(
                BlockMotion.lerp(stone.left, cx - 21f * unit, c),
                BlockMotion.lerp(stone.top, stone.top - 46f * unit, c),
                BlockMotion.lerp(stone.right, cx + 21f * unit, c),
                stone.bottom,
            )
            rect.offset(padLeft, padTop)
            val radius = BlockMotion.lerp(BlockStyle.INNER_RADIUS * unit, 21f * unit, c)
            val ring = BlockStyle.GAP * unit * c
            val a = (alpha * 255).toInt()
            fill.color = palette.ground
            fill.alpha = a
            canvas.drawRoundRect(rect.left - ring, rect.top - ring, rect.right + ring, rect.bottom + ring, radius + ring, radius + ring, fill)
            fill.color = palette.lit
            fill.alpha = a
            canvas.drawRoundRect(rect, radius, radius, fill)
            // the letter does not fade with the cap: it goes back to its key and takes its colour
            // there, where the keyboard draws it again once the cap is gone
            val label = press.label ?: continue
            capText.typeface = if (press.typeface === BlockStyle.labelTypeface()) BlockStyle.capTypeface(c) else press.typeface
            capText.textSize = press.textSize
            capText.color = BlockMotion.mix(palette.ink, palette.onLit, alpha)
            val x = key.drawX + press.labelX + padLeft
            val count = canvas.save()
            val scale = BlockMotion.lerp(1f, 1.36f, c)
            canvas.translate(0f, -42f * unit * c)
            canvas.scale(scale, scale, x, key.y + key.height / 2f + padTop)
            canvas.drawText(label, x, key.y + press.baseline + padTop, capText)
            canvas.restoreToCount(count)
        }
        afterDraw()
    }

    // ---------------------------------------------------------------- kinds and cells

    /** What a key looks like at rest; follows the classes of the preview. */
    enum class Kind { CHAR, FUNCTION, OTHER, SPACE, ENTER, SHIFT_ON }

    private fun kindOf(key: Key, keyboard: Keyboard?): Kind {
        val code = key.code
        return when {
            key.hasActionKeyBackground() || code == Constants.CODE_ENTER -> Kind.ENTER
            code == KeyCode.SHIFT -> if (keyboard?.mId?.element?.isAlphabetShiftedManually == true) Kind.SHIFT_ON else Kind.FUNCTION
            code == Constants.CODE_SPACE -> Kind.SPACE
            code == KeyCode.DELETE || code == KeyCode.SYMBOL_ALPHA || code == KeyCode.SYMBOL || code == KeyCode.ALPHA -> Kind.FUNCTION
            code > 0 -> Kind.CHAR
            else -> Kind.OTHER
        }
    }

    private fun unitOf(keyboard: Keyboard) = BlockStyle.unit(keyboard.mOccupiedWidth, keyboard.mMostCommonKeyHeight)

    private fun cellOf(key: Key, keyboard: Keyboard?): BlockGeometry.Cell? {
        if (keyboard == null) return null
        if (keyboard !== cellsOf || keyboard.mOccupiedWidth != cellsWidth || keyboard.mOccupiedHeight != cellsHeight) {
            cells.clear()
            cells.putAll(cellsFor(keyboard))
            cellsOf = keyboard
            cellsWidth = keyboard.mOccupiedWidth
            cellsHeight = keyboard.mOccupiedHeight
            unit = unitOf(keyboard)
            rowTops.clear()
            rowTops.addAll(cells.values.mapTo(HashSet()) { it.top }.sorted())
        }
        return cells[key]
    }

    private fun cellsFor(keyboard: Keyboard): IdentityHashMap<Key, BlockGeometry.Cell> {
        val keys = keyboard.sortedKeys
        val boxes = keys.map {
            BlockGeometry.Box(it.x.toFloat(), it.y.toFloat(), it.width.toFloat(), it.height.toFloat(),
                spacer = it.isSpacer, digit = it.code in '0'.code..'9'.code, functional = it.hasFunctionalBackground())
        }
        val result = BlockGeometry.cells(boxes, keyboard.mOccupiedWidth.toFloat(), keyboard.mOccupiedHeight.toFloat(),
            unitOf(keyboard))
        val map = IdentityHashMap<Key, BlockGeometry.Cell>()
        keys.forEachIndexed { i, k -> result[i]?.let { map[k] = it } }
        return map
    }

    companion object {
        private const val WHITE = -0x1
        private const val FIRST = 1
        private const val LAST = 2
        private const val MAX_POINTERS = 16

        /**
         * A painter for the main keyboard, the bottom row of the emoji panel (a plate of one row,
         * stage 115c) or a popup keyboard while a Block look is chosen in the flat style,
         * otherwise null: more suggestions keep their drawables.
         */
        @JvmStatic
        fun forView(view: KeyboardView, colors: Colors): BlockKeyPainter? {
            if (!FlatStyle.isActive(colors)) return null
            val palette = BlockStyle.paletteOf(colors) ?: return null
            return when (view) {
                is MainKeyboardView -> BlockKeyPainter(view, palette, FlatStyle.animationsEnabled(view.context))
                is PopupKeysKeyboardView -> BlockKeyPainter(view, palette, motion = false, popup = true)
                else -> null
            }
        }
    }
}
