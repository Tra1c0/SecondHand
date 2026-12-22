// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.DrawableCompat
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.common.Constants
import java.util.IdentityHashMap
import kotlin.math.min

/**
 * Draws the keys of the Block look as stones of one plate (see [BlockStyle]). Every stone fills
 * the key's cell, the area up to the middle of the joint to its neighbours, minus half a joint, so
 * that the narrow joints are the only background between keys. Only the main keyboard draws
 * stones; [KeyboardView] asks [forView] once and falls back to its drawables without a painter.
 */
class BlockKeyPainter(private val palette: BlockStyle.Palette) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val radii = FloatArray(8)
    private var cellsOf: Keyboard? = null
    private var cellsWidth = 0
    private val cells = IdentityHashMap<Key, BlockGeometry.Cell>()

    /**
     * Draws the stone of [key] on [canvas], which is translated to the key's draw position as in
     * [KeyboardView.onDrawKeyBackground]. Returns false if it drew nothing (no keyboard yet).
     */
    fun drawStone(key: Key, canvas: Canvas, keyboard: Keyboard?): Boolean {
        val cell = cellOf(key, keyboard) ?: return false
        val unit = keyboard!!.mOccupiedWidth / BlockStyle.UNIT_WIDTH
        val dx = key.drawX.toFloat()
        val dy = key.y.toFloat()
        val stone = BlockGeometry.stone(cell, unit)
        val kind = kindOf(key, keyboard)
        val pressed = key.isPressedOrLocked
        val main = BlockGeometry.mainStone(cell, key.x.toFloat(), (key.x + key.width).toFloat(), unit)
        if (main != null && kind == Kind.CHAR) {
            // the outer key of a short row: a half stone at the edge and a whole stone around the letter
            fill.color = palette.functionalKey
            val half = BlockGeometry.halfStone(cell, main, unit)
            drawRound(canvas, half, dx, dy, BlockStyle.INNER_RADIUS * unit)
            fill.color = if (pressed) palette.pressed else palette.key
            drawRound(canvas, main, dx, dy, BlockStyle.INNER_RADIUS * unit)
            return true
        }
        fill.color = colorOf(kind, pressed, cell)
        BlockGeometry.radii(cell, unit, roundness(kind, pressed), radii)
        drawStone(canvas, stone, dx, dy)
        return true
    }

    /** Text colour of [key]: dark on a lit stone, [themeColor] otherwise. */
    fun labelColor(key: Key, keyboard: Keyboard?, themeColor: Int): Int =
        if (keyboard != null && isLit(kindOf(key, keyboard), key.isPressedOrLocked)) palette.onLit else themeColor

    /** Gives the icon of a lit stone (Enter, active shift, a pressed function key) the dark colour. */
    fun tintIcon(key: Key, keyboard: Keyboard?, icon: Drawable) {
        if (keyboard == null || !isLit(kindOf(key, keyboard), key.isPressedOrLocked)) return
        DrawableCompat.setTintList(icon, null)
        DrawableCompat.setTint(icon, palette.onLit)
    }

    /** What a key looks like at rest; follows the classes of the preview. */
    enum class Kind { CHAR, FUNCTION, OTHER, SPACE, ENTER, SHIFT_ON }

    private fun kindOf(key: Key, keyboard: Keyboard): Kind {
        val code = key.code
        return when {
            key.hasActionKeyBackground() || code == Constants.CODE_ENTER -> Kind.ENTER
            code == KeyCode.SHIFT -> if (keyboard.mId.element.isAlphabetShiftedManually) Kind.SHIFT_ON else Kind.FUNCTION
            code == Constants.CODE_SPACE -> Kind.SPACE
            code == KeyCode.DELETE || code == KeyCode.SYMBOL_ALPHA || code == KeyCode.SYMBOL || code == KeyCode.ALPHA -> Kind.FUNCTION
            code > 0 -> Kind.CHAR
            else -> Kind.OTHER
        }
    }

    private fun isLit(kind: Kind, pressed: Boolean) =
        kind == Kind.ENTER || kind == Kind.SHIFT_ON || (pressed && kind != Kind.CHAR)

    private fun colorOf(kind: Kind, pressed: Boolean, cell: BlockGeometry.Cell): Int = when {
        kind == Kind.ENTER -> if (pressed) WHITE else palette.lit
        kind == Kind.SHIFT_ON -> palette.lit
        pressed && kind == Kind.CHAR -> palette.pressed
        pressed -> palette.lit
        cell.numberRow || kind == Kind.FUNCTION || (kind == Kind.CHAR && cell.functional) -> palette.functionalKey
        else -> palette.key
    }

    private fun roundness(kind: Kind, pressed: Boolean): Float = when {
        kind == Kind.ENTER || kind == Kind.SHIFT_ON -> BlockStyle.PILL_RADIUS
        pressed && kind != Kind.CHAR -> BlockStyle.PRESSED_RADIUS
        else -> 0f
    }

    private fun drawStone(canvas: Canvas, stone: RectF, dx: Float, dy: Float) {
        rect.set(stone.left - dx, stone.top - dy, stone.right - dx, stone.bottom - dy)
        path.reset()
        path.addRoundRect(rect, radii, Path.Direction.CW)
        canvas.drawPath(path, fill)
    }

    private fun drawRound(canvas: Canvas, stone: RectF, dx: Float, dy: Float, radius: Float) {
        rect.set(stone.left - dx, stone.top - dy, stone.right - dx, stone.bottom - dy)
        val r = min(radius, min(rect.width(), rect.height()) / 2)
        canvas.drawRoundRect(rect, r, r, fill)
    }

    private fun cellOf(key: Key, keyboard: Keyboard?): BlockGeometry.Cell? {
        if (keyboard == null) return null
        if (keyboard !== cellsOf || keyboard.mOccupiedWidth != cellsWidth) {
            cells.clear()
            val keys = keyboard.sortedKeys
            val boxes = keys.map { BlockGeometry.Box(it.x.toFloat(), it.y.toFloat(), it.width.toFloat(), it.height.toFloat(),
                spacer = it.isSpacer, digit = it.code in '0'.code..'9'.code, functional = it.hasFunctionalBackground()) }
            val result = BlockGeometry.cells(boxes, keyboard.mOccupiedWidth.toFloat(), keyboard.mOccupiedHeight.toFloat(),
                keyboard.mOccupiedWidth / BlockStyle.UNIT_WIDTH)
            keys.forEachIndexed { i, k -> result[i]?.let { cells[k] = it } }
            cellsOf = keyboard
            cellsWidth = keyboard.mOccupiedWidth
        }
        return cells[key]
    }

    companion object {
        private const val WHITE = -0x1

        /** A painter for the main keyboard while a Block look is chosen, otherwise null. */
        @JvmStatic
        fun forView(view: KeyboardView, colors: Colors): BlockKeyPainter? {
            if (view !is MainKeyboardView) return null
            val palette = BlockStyle.paletteOf(colors) ?: return null
            return BlockKeyPainter(palette)
        }
    }
}

/**
 * Where the stones lie: plain numbers so that the rules can be tested without a canvas. All
 * coordinates are keyboard coordinates in pixels; [unit] is the keyboard width divided by
 * [BlockStyle.UNIT_WIDTH].
 */
object BlockGeometry {
    class Box(val x: Float, val y: Float, val width: Float, val height: Float,
        val spacer: Boolean = false, val digit: Boolean = false, val functional: Boolean = false)

    /**
     * The cell of a key: from the middle of the joint to its left neighbour to the middle of the
     * joint to its right one, and the same between rows. The outer cells of a row reach the side
     * margin of the plate, those of the first and last row reach [BlockStyle.ROW_OVERHANG] beyond
     * their keys. Spacers have no cell; their room goes to the keys beside them.
     */
    class Cell(val left: Float, val top: Float, val right: Float, val bottom: Float,
        val first: Boolean, val last: Boolean, val topRow: Boolean, val bottomRow: Boolean,
        val numberRow: Boolean, val functional: Boolean)

    fun cells(keys: List<Box>, width: Float, height: Float, unit: Float): List<Cell?> {
        val real = keys.withIndex().filter { !it.value.spacer }
        // a row is every key with the same top; rows are ordered from the top
        val rows = real.groupBy { it.value.y }.toSortedMap().values.map { row -> row.sortedBy { it.value.x } }
        val result = arrayOfNulls<Cell>(keys.size)
        val margin = BlockStyle.SIDE_MARGIN * unit
        val overhang = BlockStyle.ROW_OVERHANG * unit
        rows.forEachIndexed { r, row ->
            val y = row.first().value.y
            val bottomOfRow = row.maxOf { it.value.y + it.value.height }
            val top = if (r == 0) maxOf(0f, y - overhang)
                else (rows[r - 1].maxOf { it.value.y + it.value.height } + y) / 2
            val bottom = if (r == rows.lastIndex) minOf(height, bottomOfRow + overhang)
                else (bottomOfRow + rows[r + 1].first().value.y) / 2
            val numberRow = r == 0 && rows.size > 2 && row.all { it.value.digit }
            row.forEachIndexed { i, (index, box) ->
                val left = if (i == 0) minOf(margin, box.x) else (row[i - 1].value.let { it.x + it.width } + box.x) / 2
                val right = if (i == row.lastIndex) maxOf(width - margin, box.x + box.width)
                    else (box.x + box.width + row[i + 1].value.x) / 2
                // a key lower than its row (e.g. on a number pad) keeps its own bottom
                val ownBottom = if (box.y + box.height < bottomOfRow - 0.5f) box.y + box.height + (bottom - bottomOfRow) else bottom
                result[index] = Cell(left, top, right, ownBottom, first = i == 0, last = i == row.lastIndex,
                    topRow = r == 0, bottomRow = r == rows.lastIndex, numberRow = numberRow, functional = box.functional)
            }
        }
        return result.toList()
    }

    /** The stone of a cell: half a joint smaller on every side. */
    fun stone(cell: Cell, unit: Float): RectF {
        val g = BlockStyle.GAP * unit / 2
        return RectF(cell.left + g, cell.top + g, cell.right - g, cell.bottom - g)
    }

    /**
     * For the first or last key of a row whose cell reaches far beyond the key (a and l on
     * QWERTZ): the whole stone around the key, which starts [BlockStyle.HALF_STONE_OUTSET]
     * outside it. Null for every other key.
     */
    fun mainStone(cell: Cell, keyLeft: Float, keyRight: Float, unit: Float): RectF? {
        val stone = stone(cell, unit)
        val min = BlockStyle.HALF_STONE_MIN * unit
        val outset = BlockStyle.HALF_STONE_OUTSET * unit
        val atLeft = cell.first && keyLeft - cell.left > min
        val atRight = cell.last && cell.right - keyRight > min
        if (!atLeft && !atRight) return null
        return RectF(
            if (atLeft) keyLeft - outset + BlockStyle.GAP * unit / 2 else stone.left,
            stone.top,
            if (atRight) keyRight + outset - BlockStyle.GAP * unit / 2 else stone.right,
            stone.bottom,
        )
    }

    /** The half stone between the edge of the plate and [main], one joint away from it. */
    fun halfStone(cell: Cell, main: RectF, unit: Float): RectF {
        val stone = stone(cell, unit)
        val gap = BlockStyle.GAP * unit
        return if (main.left > stone.left + gap) RectF(stone.left, stone.top, main.left - gap, stone.bottom)
            else RectF(main.right + gap, stone.top, stone.right, stone.bottom)
    }

    /**
     * Corner radii of a stone as [Path.addRoundRect] takes them: the inner radius, the outer one
     * at the four corners of the plate, or [round] everywhere if it is larger. Where two corners
     * of a side would overlap, all radii shrink together, as CSS does it.
     */
    fun radii(cell: Cell, unit: Float, round: Float, out: FloatArray) {
        val stone = stone(cell, unit)
        val inner = BlockStyle.INNER_RADIUS
        val outer = BlockStyle.OUTER_RADIUS
        val corners = floatArrayOf(
            if (cell.topRow && cell.first) outer else inner,
            if (cell.topRow && cell.last) outer else inner,
            if (cell.bottomRow && cell.last) outer else inner,
            if (cell.bottomRow && cell.first) outer else inner,
        ).map { maxOf(it, round) * unit }
        val (tl, tr, br, bl) = corners
        val w = stone.width()
        val h = stone.height()
        val scale = minOf(1f, w / (tl + tr), w / (bl + br), h / (tl + bl), h / (tr + br))
        corners.forEachIndexed { i, c ->
            out[2 * i] = c * scale
            out[2 * i + 1] = c * scale
        }
    }
}
