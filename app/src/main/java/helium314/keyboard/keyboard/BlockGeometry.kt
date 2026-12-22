// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.Path
import android.graphics.RectF
import kotlin.math.min

/**
 * Where the stones lie: plain numbers so that the rules can be tested without a canvas. All
 * coordinates are keyboard coordinates in pixels; `unit` is [BlockStyle.unit].
 */
object BlockGeometry {
    class Box(val x: Float, val y: Float, val width: Float, val height: Float,
        val spacer: Boolean = false, val digit: Boolean = false, val functional: Boolean = false)

    /**
     * The cell of a key: from the middle of the joint to its left neighbour to the middle of the
     * joint to its right one, and the same between rows. The outer cells of a row reach the side
     * margin of the plate, those of the first and last row reach [BlockStyle.ROW_OVERHANG] beyond
     * their keys. Spacers have no cell; their room goes to the keys beside them, except the gap of a
     * split keyboard (stage 126), which stays open.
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
            // the digits above the letters, not the top row of a number pad
            val numberRow = r == 0 && rows.size > 2 && row.size >= 7 && row.all { it.value.digit }
            val gaps = row.zipWithNext { (_, a), (_, b) -> b.x - (a.x + a.width) }
            val joint = maxOf(0f, gaps.minOrNull() ?: 0f)
            fun half(gap: Float) = (if (gap > BlockStyle.SPLIT_GAP / BlockStyle.UNIT_WIDTH * width) joint else gap) / 2
            row.forEachIndexed { i, (index, box) ->
                val left = if (i == 0) minOf(margin, box.x) else box.x - half(gaps[i - 1])
                val right = if (i == row.lastIndex) maxOf(width - margin, box.x + box.width)
                    else box.x + box.width + half(gaps[i])
                // a key shorter than the others of its row keeps its own bottom
                val ownBottom = if (box.y + box.height < bottomOfRow - 0.5f) box.y + box.height + (bottom - bottomOfRow) else bottom
                result[index] = Cell(left, top, right, ownBottom, first = i == 0, last = i == row.lastIndex,
                    topRow = r == 0, bottomRow = r == rows.lastIndex, numberRow = numberRow, functional = box.functional)
            }
        }
        return result.toList()
    }

    /** The stone of a cell: half a joint smaller on every side. */
    fun stone(cell: Cell, unit: Float, out: RectF = RectF()): RectF {
        val g = BlockStyle.GAP * unit / 2
        out.set(cell.left + g, cell.top + g, cell.right - g, cell.bottom - g)
        return out
    }

    /**
     * For the first or last key of a row whose cell reaches far beyond the key (a and l on
     * QWERTZ): the whole stone around the key, which starts [BlockStyle.HALF_STONE_OUTSET]
     * outside it. Null for every other key.
     */
    fun mainStone(cell: Cell, keyLeft: Float, keyRight: Float, unit: Float, out: RectF = RectF()): RectF? {
        val stone = stone(cell, unit, out)
        val min = BlockStyle.HALF_STONE_MIN * unit
        val outset = BlockStyle.HALF_STONE_OUTSET * unit
        val atLeft = cell.first && keyLeft - cell.left > min
        val atRight = cell.last && cell.right - keyRight > min
        if (!atLeft && !atRight) return null
        stone.set(
            if (atLeft) keyLeft - outset + BlockStyle.GAP * unit / 2 else stone.left,
            stone.top,
            if (atRight) keyRight + outset - BlockStyle.GAP * unit / 2 else stone.right,
            stone.bottom,
        )
        return stone
    }

    /** The half stone between the edge of the plate and [main], one joint away from it. */
    fun halfStone(cell: Cell, main: RectF, unit: Float, out: RectF = RectF()): RectF {
        val stone = stone(cell, unit, out)
        val gap = BlockStyle.GAP * unit
        if (main.left > stone.left + gap) stone.right = main.left - gap
        else stone.left = main.right + gap
        return stone
    }

    /**
     * Corner radii of a stone (sized [width] × [height]) as [Path.addRoundRect] takes them: the
     * inner radius, the outer one at the four corners of the plate, or [round] everywhere if it is
     * larger; [progress] runs from the corners at rest (0) to that (1) and may overshoot. Where
     * two corners of a side would overlap, all radii shrink together, as CSS does it.
     */
    fun radii(cell: Cell, unit: Float, round: Float, out: FloatArray, progress: Float = 1f,
              width: Float = cell.right - cell.left - BlockStyle.GAP * unit,
              height: Float = cell.bottom - cell.top - BlockStyle.GAP * unit) {
        val inner = BlockStyle.INNER_RADIUS
        val outer = BlockStyle.OUTER_RADIUS
        fun corner(rest: Float) = (rest + (maxOf(rest, round) - rest) * progress) * unit
        val tl = corner(if (cell.topRow && cell.first) outer else inner)
        val tr = corner(if (cell.topRow && cell.last) outer else inner)
        val br = corner(if (cell.bottomRow && cell.last) outer else inner)
        val bl = corner(if (cell.bottomRow && cell.first) outer else inner)
        val scale = min(1f, min(min(width / (tl + tr), width / (bl + br)), min(height / (tl + bl), height / (tr + br))))
        out[0] = tl * scale; out[1] = tl * scale
        out[2] = tr * scale; out[3] = tr * scale
        out[4] = br * scale; out[5] = br * scale
        out[6] = bl * scale; out[7] = bl * scale
    }
}
