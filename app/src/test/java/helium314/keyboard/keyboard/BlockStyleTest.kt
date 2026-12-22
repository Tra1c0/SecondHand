// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.Color
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.common.ColorType
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Colours and geometry of the Block look (see [BlockStyle] and [BlockGeometry]). */
@RunWith(RobolectricTestRunner::class)
class BlockStyleTest {
    private fun hex(color: Int) = String.format("#%06X", color and 0xFFFFFF)

    @Test fun oklchMatchesKnownSrgbColours() {
        assertEquals("#FFFFFF", hex(BlockStyle.oklch(1.0, 0.0, 0.0)))
        assertEquals("#000000", hex(BlockStyle.oklch(0.0, 0.0, 0.0)))
        // CSS Color 4: oklch(62.8% 0.2577 29.23) is sRGB red
        assertEquals("#FF0000", hex(BlockStyle.oklch(0.627955, 0.257683, 29.2339)))
        // a colour outside sRGB keeps its lightness instead of clipping
        val wide = BlockStyle.oklch(0.7, 0.4, 150.0)
        assertTrue(abs(BlockStyle.oklabLightness(wide) - 0.7) < 0.01)
    }

    @Test fun everyLookHasTheSameLightnessSteps() {
        BlockStyle.Look.entries.forEach { look ->
            val p = BlockStyle.palette(look)
            val steps = listOf(p.ground to 0.172, p.functionalKey to 0.248, p.key to 0.306, p.pressed to 0.367,
                p.dim to 0.792, p.lit to 0.879, p.ink to 0.954, p.onLit to 0.239)
            steps.forEach { (color, l) ->
                assertTrue(abs(BlockStyle.oklabLightness(color) - l) < 0.006, "$look ${hex(color)} lightness ${BlockStyle.oklabLightness(color)} != $l")
            }
        }
    }

    @Test fun labelsAreReadableOnTheirStones() {
        BlockStyle.Look.entries.forEach { look ->
            val p = BlockStyle.palette(look)
            fun contrast(a: Int, b: Int) = ColorUtils.calculateContrast(a, b)
            assertTrue(contrast(p.ink, p.key) >= 7, "$look ink on key")
            assertTrue(contrast(p.ink, p.functionalKey) >= 7, "$look ink on functional key")
            assertTrue(contrast(p.ink, p.pressed) >= 4.5, "$look ink on pressed key")
            assertTrue(contrast(p.onLit, p.lit) >= 7, "$look text on light")
            assertTrue(contrast(p.dim, p.key) >= 4.5, "$look hint on key")
        }
    }

    @Test fun colorsFillTheKeyboardFromThePalette() {
        val colors = BlockStyle.colors(BlockStyle.Look.TINTE, KeyboardTheme.STYLE_FLAT, true, null)
        val p = BlockStyle.palette(BlockStyle.Look.TINTE)
        assertTrue(BlockStyle.isActive(colors))
        assertTrue(FlatStyle.isActive(colors))
        assertEquals(p, BlockStyle.paletteOf(colors))
        assertEquals(p.ground, colors.get(ColorType.MAIN_BACKGROUND))
        assertEquals(p.key, colors.get(ColorType.KEY_BACKGROUND))
        assertEquals(p.functionalKey, colors.get(ColorType.FUNCTIONAL_KEY_BACKGROUND))
        assertEquals(p.lit, colors.get(ColorType.ACTION_KEY_BACKGROUND))
        assertEquals(p.onLit, colors.get(ColorType.ACTION_KEY_ICON))
        assertEquals(p.dim, colors.get(ColorType.KEY_HINT_TEXT))
        ColorType.entries.forEach { assertEquals(0xFF, Color.alpha(colors.get(it)), "$it is opaque") }
        assertFalse(BlockStyle.isActive(FlatStyle.colors(KeyboardTheme.STYLE_FLAT, true, null)))
        assertNull(BlockStyle.look(KeyboardTheme.THEME_FLAT_BLACK))
        assertEquals(BlockStyle.Look.WEIN, BlockStyle.look("block_wein"))
    }

    /** A 1200 px keyboard as in the preview: 10 keys a row, the second row with a spacer at each end. */
    private val unit = 1200f / BlockStyle.UNIT_WIDTH
    private fun row(y: Float, height: Float, count: Int, left: Float = 15f, pitch: Float = 117f, digits: Boolean = false) =
        (0 until count).map { BlockGeometry.Box(left + it * pitch, y, pitch - 13f, height, digit = digits) }
    private val keys = buildList {
        addAll(row(50f, 120f, 10, digits = true))
        addAll(row(180f, 150f, 10))
        add(BlockGeometry.Box(6f, 340f, 60f, 150f, spacer = true))
        addAll(row(340f, 150f, 9, left = 74f))
        add(BlockGeometry.Box(1134f, 340f, 60f, 150f, spacer = true))
        addAll(row(500f, 150f, 7, left = 15f, pitch = 167f))
    }
    private val cells = BlockGeometry.cells(keys, 1200f, 793f, unit)

    @Test fun cellsMeetInTheMiddleOfTheJointsAndReachThePlateEdges() {
        val digits = cells.subList(0, 10).map { it!! }
        digits.zipWithNext { a, b -> assertEquals(a.right, b.left) }
        assertEquals((15f + 104f + 132f) / 2, digits[0].right)
        assertEquals(BlockStyle.SIDE_MARGIN * unit, digits[0].left, 0.01f)
        assertEquals(1200f - BlockStyle.SIDE_MARGIN * unit, digits[9].right, 0.01f)
        assertEquals(50f - BlockStyle.ROW_OVERHANG * unit, digits[0].top, 0.01f)
        assertEquals((170f + 180f) / 2, digits[0].bottom)
        assertTrue(digits.all { it.numberRow && it.topRow })
        assertTrue(cells.subList(10, 20).none { it!!.numberRow })
        // spacers have no cell; the outer keys of their row take the room
        assertNull(cells[20])
        assertNull(cells[keys.indexOfLast { it.spacer }])
        assertEquals(BlockStyle.SIDE_MARGIN * unit, cells[21]!!.left, 0.01f)
        val last = cells.last()!!
        assertTrue(last.bottomRow && last.last)
        assertEquals(650f + BlockStyle.ROW_OVERHANG * unit, last.bottom, 0.01f)
    }

    /** Stage 126 (review): the stones beside the gap of a split keyboard filled it up to its middle. */
    @Test fun theGapOfASplitKeyboardStaysOpen() {
        val left = row(180f, 150f, 5, pitch = 90f)
        val gap = BlockGeometry.Box(465f, 180f, 270f, 150f, spacer = true)
        val right = row(180f, 150f, 5, left = 748f, pitch = 90f)
        val split = BlockGeometry.cells(left + gap + right, 1200f, 500f, unit).filterNotNull()
        assertEquals(left[4].x + left[4].width + 13f / 2, split[4].right, 0.01f)
        assertEquals(748f - 13f / 2, split[5].left, 0.01f)
        assertEquals(split[3].right, split[4].left)
        // half a key of room inside a row still goes to the keys beside it
        val narrow = BlockGeometry.cells(row(180f, 150f, 5) + row(180f, 150f, 4, left = 640f), 1200f, 500f, unit).map { it!! }
        assertEquals(narrow[4].right, narrow[5].left)
    }

    @Test fun stonesAreOneJointApart() {
        val a = BlockGeometry.stone(cells[0]!!, unit)
        val b = BlockGeometry.stone(cells[1]!!, unit)
        assertEquals(BlockStyle.GAP * unit, b.left - a.right, 0.01f)
        val below = BlockGeometry.stone(cells[10]!!, unit)
        assertEquals(BlockStyle.GAP * unit, below.top - a.bottom, 0.01f)
    }

    @Test fun onlyTheOuterKeysOfAShortRowGetAHalfStone() {
        val q = keys[10]
        assertNull(BlockGeometry.mainStone(cells[10]!!, q.x, q.x + q.width, unit))
        val a = keys[21]
        val main = assertNotNull(BlockGeometry.mainStone(cells[21]!!, a.x, a.x + a.width, unit))
        assertEquals(a.x - BlockStyle.HALF_STONE_OUTSET * unit + BlockStyle.GAP * unit / 2, main.left, 0.01f)
        val half = BlockGeometry.halfStone(cells[21]!!, main, unit)
        assertEquals(BlockStyle.GAP * unit, main.left - half.right, 0.01f)
        assertEquals(BlockGeometry.stone(cells[21]!!, unit).left, half.left)
        val l = keys[29]
        val lastMain = assertNotNull(BlockGeometry.mainStone(cells[29]!!, l.x, l.x + l.width, unit))
        val lastHalf = BlockGeometry.halfStone(cells[29]!!, lastMain, unit)
        assertEquals(BlockStyle.GAP * unit, lastHalf.left - lastMain.right, 0.01f)
        assertNull(BlockGeometry.mainStone(cells[22]!!, keys[22].x, keys[22].x + keys[22].width, unit))
    }

    @Test fun onlyThePlateCornersAreRound() {
        val radii = FloatArray(8)
        fun corners(index: Int, round: Float = 0f): List<Float> {
            BlockGeometry.radii(cells[index]!!, unit, round, radii)
            return listOf(radii[0], radii[2], radii[4], radii[6]).map { it / unit }
        }
        val i = BlockStyle.INNER_RADIUS
        val r = BlockStyle.OUTER_RADIUS
        assertEquals(listOf(r, i, i, i), corners(0))
        assertEquals(listOf(i, i, i, i), corners(1))
        assertEquals(listOf(i, r, i, i), corners(9))
        val bottomFirst = keys.indexOfFirst { it.y == 500f }
        assertEquals(listOf(i, i, i, r), corners(bottomFirst))
        assertEquals(listOf(i, i, r, i), corners(keys.lastIndex))
        // a pill never gets a radius larger than half its height or width
        val pill = corners(keys.lastIndex, BlockStyle.PILL_RADIUS)
        val stone = BlockGeometry.stone(cells.last()!!, unit)
        assertTrue(pill.all { abs(it - minOf(BlockStyle.PILL_RADIUS, stone.height() / 2 / unit, stone.width() / 2 / unit)) < 0.01f })
        // overlapping corners shrink together: a stone 20 units wide with one outer corner
        val narrow = BlockGeometry.Cell(0f, 0f, (20 + BlockStyle.GAP) * unit, 100 * unit, first = true, last = false,
            topRow = true, bottomRow = false, numberRow = false, functional = false)
        BlockGeometry.radii(narrow, unit, 0f, radii)
        assertEquals(20f, (radii[0] + radii[2]) / unit, 0.01f)
        assertEquals(BlockStyle.OUTER_RADIUS / BlockStyle.INNER_RADIUS, radii[0] / radii[2], 0.01f)
    }

    @Test fun theTopRowOfANumberPadIsNoNumberRow() {
        val pad = (0 until 4).flatMap { r ->
            (0 until 3).map { c -> BlockGeometry.Box(100f + c * 300f, 20f + r * 190f, 280f, 170f, digit = true) }
        }
        assertTrue(BlockGeometry.cells(pad, 1200f, 793f, unit).none { it!!.numberRow })
    }

    @Test fun cornersRoundOffWithTheProgressOfAPress() {
        val radii = FloatArray(8)
        val cell = cells[1]!!
        BlockGeometry.radii(cell, unit, BlockStyle.PRESSED_RADIUS, radii, 0f)
        assertEquals(BlockStyle.INNER_RADIUS, radii[0] / unit, 0.01f)
        BlockGeometry.radii(cell, unit, BlockStyle.PRESSED_RADIUS, radii, 0.5f)
        assertEquals((BlockStyle.INNER_RADIUS + BlockStyle.PRESSED_RADIUS) / 2, radii[0] / unit, 0.01f)
        // the spring overshoots, the radius follows as far as the stone allows
        BlockGeometry.radii(cell, unit, BlockStyle.PRESSED_RADIUS, radii, 1.05f)
        val stone = BlockGeometry.stone(cell, unit)
        assertEquals(minOf(BlockStyle.PRESSED_RADIUS * 1.05f - BlockStyle.INNER_RADIUS * 0.05f,
            stone.width() / 2 / unit, stone.height() / 2 / unit), radii[0] / unit, 0.01f)
    }

    @Test fun theSpringOvershootsAndSettles() {
        assertEquals(0f, BlockMotion.spring(0f))
        assertEquals(1f, BlockMotion.spring(1f))
        assertEquals(1.05f, BlockMotion.spring(0.48f), 0.001f)
        assertEquals(0.76f, BlockMotion.spring(0.25f), 0.001f)
        val samples = (0..48).map { BlockMotion.spring(it / 100f) }
        samples.zipWithNext { a, b -> assertTrue(b >= a) }
        assertTrue((48..100).map { BlockMotion.spring(it / 100f) }.zipWithNext().all { (a, b) -> b <= a + 1e-6f })
    }

    @Test fun progressStartsAndEndsCleanly() {
        assertEquals(0f, BlockMotion.progress(-5, 100))
        assertEquals(0.5f, BlockMotion.progress(50, 100))
        assertEquals(1f, BlockMotion.progress(100, 100))
        assertEquals(1f, BlockMotion.progress(0, 0)) // movements off
    }
}
