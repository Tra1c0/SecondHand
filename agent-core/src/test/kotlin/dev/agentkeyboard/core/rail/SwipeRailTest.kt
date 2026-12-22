// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.rail

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stage 133: the rail of the approved draft (docs/WISCH-KONZEPT.md, section 5), with its keyboard: 390 units wide, five rows. */
class SwipeRailTest {
    private val tops = floatArrayOf(9.1f, 54.3f, 102.2f, 150.8f, 199.4f)
    private val bottom = 250.9f
    private fun layout(delete: Boolean, unit: Float = 1f) =
        assertNotNull(RailLayout.of(FloatArray(5) { tops[it] * unit }, bottom * unit, 390f * unit, if (delete) 3 else 4, unit, delete))
    private val deleteX = 358f
    private val deleteY = 175f
    private fun deleteRail(steps: Boolean = true) = SwipeRail(layout(true), deleteX, deleteY, steps = steps)
    private fun spaceRail(multiLine: Boolean = true, x: Float = 214f) = SwipeRail(layout(false), x, 225f, multiLine)

    private fun near(expected: Float, actual: Float, by: Float = 0.1f) = assertTrue(kotlin.math.abs(expected - actual) <= by, "expected $expected, got $actual")

    // ---- where everything lies

    @Test fun theDeleteRailLiesWhereTheDraftHasIt() {
        val l = layout(true)
        near(84f, l.railBottom - l.railTop)
        near(131.7f, l.railTop, 3f) // the draft made the other rows equal, here they keep their proportions
        near(215.7f, l.railBottom, 3f)
        assertEquals(tops[0], l.openTop(0))
        assertEquals(bottom, l.openBottom(4))
        near(17f, l.railTop - l.openTop(3)) // the room for the edges
        near((l.railTop - 9.1f) / 3, l.stepHeight)
    }

    @Test fun theOtherRowsShareWhatIsLeftAndTheKeyboardKeepsItsHeight() {
        for (delete in listOf(true, false)) {
            val l = layout(delete)
            for (i in 0 until 4) assertEquals(l.openBottom(i), l.openTop(i + 1), "row $i ends where the next one starts")
            for (i in 0..4) if (i != l.row) assertTrue(l.openBottom(i) - l.openTop(i) in 30f..(l.restBottom(i) - l.restTop(i)), "row $i is lower, not gone")
        }
        val l = layout(false)
        near(166.9f, l.railTop, 0.6f)
        assertEquals(bottom, l.railBottom)
        assertFalse(l.hasSteps)
    }

    @Test fun aKeyboardWithoutNumberRowKeepsReadableRowsAndSteps() {
        val l = assertNotNull(RailLayout.of(floatArrayOf(9f, 57f, 105f, 153f), 201f, 390f, 2, 1f, true))
        assertTrue(l.hasSteps)
        assertTrue(l.openBottom(0) - l.openTop(0) > 30f)
        assertTrue(l.railBottom - l.railTop in 60f..84f)
        assertTrue(129f in l.railTop..l.railBottom, "the finger on the key lies on the rail")
    }

    @Test fun deleteInTheTopRowHasARailButNoSteps() {
        val l = assertNotNull(RailLayout.of(floatArrayOf(0f, 50f, 100f, 150f), 200f, 390f, 0, 1f, true))
        assertFalse(l.hasSteps)
        assertEquals(0f, l.railTop)
        val rail = SwipeRail(l, 358f, 25f)
        rail.move(300f, -40f)
        assertEquals(RailLevel.LETTER, rail.level)
    }

    @Test fun deleteInAHighRowNeedsTheSameWayUpForTheSteps() {
        val l = assertNotNull(RailLayout.of(floatArrayOf(0f, 50f, 100f, 150f, 200f), 250f, 390f, 1, 1f, true))
        for (y in listOf(51f, 75f)) { // the top edge and the middle of the key
            val rail = SwipeRail(l, 358f, y)
            rail.move(358f, y - 29f)
            assertEquals(RailLevel.LETTER, rail.level, "from $y")
            rail.move(358f, y - 31f)
            assertEquals(l.hasSteps, rail.level == RailLevel.WORD, "from $y")
        }
    }

    @Test fun anEndWithoutMoreTextRestsUntilTheFingerLeavesIt() {
        val rail = spaceRail()
        rail.move(10f, 225f)
        rail.tick(0); rail.tick(50)
        assertTrue(rail.running && rail.pending < 0f)
        rail.spent()
        assertFalse(rail.running)
        assertTrue(rail.pending == 0f)
        assertEquals(0, rail.stage)
        assertEquals(0, (1..100).sumOf { rail.tick(50L + it * 16) })
        rail.move(12f, 225f)
        assertFalse(rail.running, "still at the same end")
        rail.move(100f, 225f); rail.move(10f, 225f)
        assertTrue(rail.running)
    }

    @Test fun aRowOrTwoHaveNoRoomForARail() {
        assertNull(RailLayout.of(floatArrayOf(0f), 50f, 390f, 0, 1f, false))
        assertNull(RailLayout.of(floatArrayOf(0f, 50f), 100f, 390f, 1, 1f, false))
    }

    // ---- the steps of the delete key

    @Test fun aSlantedSwipeStaysOnTheRailAndOnlyShowsTheEdges() {
        val rail = deleteRail()
        assertFalse(rail.move(280f, 150f))
        assertEquals(RailLevel.LETTER, rail.level)
        assertTrue(rail.peek > 0f && rail.peek < 1f)
        assertFalse(rail.open)
        assertFalse(rail.move(200f, 129f)) // 46 above the middle of the key
        assertFalse(rail.open)
    }

    @Test fun leavingTheRailAtItsTopOpensTheStepsAtWord() {
        val rail = deleteRail()
        assertTrue(rail.move(340f, rail.layout.railTop - 5f))
        assertTrue(rail.open)
        assertEquals(RailLevel.WORD, rail.level)
        // the height chooses the step
        assertTrue(rail.move(340f, rail.layout.stepTop(RailLevel.SENTENCE) + 15f))
        assertEquals(RailLevel.SENTENCE, rail.level)
        assertTrue(rail.move(340f, rail.layout.stepTop(RailLevel.ALL) + 15f))
        assertEquals(RailLevel.ALL, rail.level)
        rail.move(340f, -60f) // above the keyboard
        assertEquals(RailLevel.ALL, rail.level)
        // and back on the rail it is letters again, the steps stay
        assertTrue(rail.move(340f, 175f))
        assertEquals(RailLevel.LETTER, rail.level)
        assertTrue(rail.open)
    }

    @Test fun aFingerOnTheBorderOfTwoStepsDoesNotFlicker() {
        val rail = deleteRail()
        rail.move(340f, rail.layout.railTop - 5f)
        val border = rail.layout.stepTop(RailLevel.WORD)
        var changes = 0
        repeat(20) { if (rail.move(340f, border + if (it % 2 == 0) 5f else -5f)) changes++ }
        assertEquals(0, changes)
        assertTrue(rail.move(340f, border - 8f))
        assertEquals(RailLevel.SENTENCE, rail.level)
        assertFalse(rail.move(340f, border + 6f))
        assertTrue(rail.move(340f, border + 8f))
        assertEquals(RailLevel.WORD, rail.level)
    }

    @Test fun aPasswordFieldHasNoSteps() {
        val rail = deleteRail(steps = false)
        assertFalse(rail.move(300f, 20f))
        assertEquals(RailLevel.LETTER, rail.level)
        assertEquals(0f, rail.peek)
    }

    @Test fun unitsAreCountedFromWhereTheLevelBegan() {
        val rail = deleteRail()
        rail.move(340f, rail.layout.railTop - 5f)
        assertEquals(0, rail.takeUnits(340f))
        assertEquals(0, rail.takeUnits(315f))
        assertEquals(-1, rail.takeUnits(313f)) // 26 per word
        assertEquals(-2, rail.takeUnits(262f))
        assertEquals(1, rail.takeUnits(289f))
        rail.counted(-2)
        assertEquals(-2, rail.count)
        rail.move(289f, rail.layout.stepTop(RailLevel.SENTENCE) + 15f)
        assertEquals(0, rail.count, "a new level counts from zero")
        assertEquals(0, rail.takeUnits(250f))
        assertEquals(-1, rail.takeUnits(248f)) // 40 per sentence
    }

    // ---- cancelling: down below the rail

    @Test fun pullingDownBelowTheRailCancelsAndComingBackGivesTheCountBack() {
        val rail = deleteRail()
        rail.move(340f, rail.layout.railTop - 5f)
        rail.move(250f, rail.layout.railTop - 5f)
        rail.counted(-3)
        assertTrue(rail.move(250f, rail.layout.railBottom + 7f))
        assertEquals(RailLevel.CANCEL, rail.level)
        assertEquals(0, rail.count)
        assertEquals(0, rail.takeUnits(100f))
        assertFalse(rail.move(250f, rail.layout.railBottom - 3f), "a little play")
        assertTrue(rail.move(250f, rail.layout.railBottom - 5f))
        assertEquals(RailLevel.LETTER, rail.level)
        // and from the steps back to the same step
        rail.move(250f, rail.layout.railTop - 20f)
        rail.counted(-2)
        rail.move(250f, rail.layout.railBottom + 7f)
        rail.move(250f, rail.layout.railTop - 20f)
        assertEquals(RailLevel.WORD, rail.level)
        assertEquals(-2, rail.count)
    }

    @Test fun theStoneBelowComesOutBeforeItCancels() {
        val rail = deleteRail()
        rail.move(300f, 180f)
        assertEquals(0f, rail.tuck)
        rail.move(300f, rail.layout.railBottom - 8f)
        assertEquals(0.5f, rail.tuck, 0.01f)
        assertEquals(RailLevel.LETTER, rail.level)
    }

    @Test fun nothingRunsWhileCancelled() {
        val rail = deleteRail()
        rail.move(10f, rail.layout.railBottom + 7f)
        assertFalse(rail.running)
        assertEquals(0, rail.tick(1000))
        assertEquals(0, rail.tick(1050))
    }

    @Test fun theSpaceBarNeverCancels() {
        val rail = spaceRail()
        assertFalse(rail.move(214f, 400f))
        assertEquals(RailLevel.LETTER, rail.level)
    }

    // ---- the ends: the cursor runs on

    private fun run(rail: SwipeRail, ms: Long, from: Long = 1000): Int {
        var n = 0
        for (t in from..from + ms step 16) n += rail.tick(t)
        return n
    }

    @Test fun anEndRunsOnlyAfterSomeWayAndGetsFaster() {
        val rail = spaceRail(x = 30f) // touched down inside the edge
        rail.move(20f, 225f)
        assertFalse(rail.running)
        rail.move(8f, 225f)
        assertEquals(-1, rail.edge)
        val first = run(rail, 500)
        assertEquals(2, rail.stage)
        val second = run(rail, 500, 1516)
        assertTrue(first in -10..-4, "about 9 letters a second at first: $first")
        assertTrue(second < first, "faster then: $second")
        val third = run(rail, 1000, 2032)
        assertTrue(third in -31..-26, "at most 30 a second: $third")
        assertEquals(3, rail.stage)
        rail.move(120f, 225f)
        assertEquals(0, rail.tick(4000))
        assertEquals(0, rail.stage)
    }

    @Test fun wordsAndSentencesRunSlowerAndEverythingNotAtAll() {
        val rail = deleteRail()
        rail.move(10f, rail.layout.railTop - 5f)
        assertEquals(-1, rail.edge)
        assertTrue(run(rail, 1000) in -5..-3, "words")
        rail.move(10f, rail.layout.stepTop(RailLevel.SENTENCE) + 15f)
        assertEquals(-1, run(rail, 1000), "sentences")
        rail.move(10f, rail.layout.stepTop(RailLevel.ALL) + 15f)
        assertEquals(0, run(rail, 1000), "everything")
    }

    @Test fun theSpaceBarRunsThroughTheLinesAtItsTopAndBottomInMultiLineFieldsOnly() {
        val rail = spaceRail()
        rail.move(214f, 12f)
        assertEquals(-1, rail.line)
        assertEquals(-4, run(rail, 1010), "four lines a second")
        rail.move(214f, 249f)
        assertEquals(1, rail.line)
        assertEquals(0, rail.edge)
        rail.move(380f, 249f) // a corner: the lines go first
        assertEquals(1, rail.line)
        assertEquals(0, rail.edge)
        val single = spaceRail(multiLine = false)
        single.move(214f, 12f)
        assertFalse(single.running)
        single.move(380f, 249f)
        assertEquals(1, single.edge)
    }

    @Test fun aLongPauseBetweenTwoTicksIsNoJump() {
        val rail = spaceRail()
        rail.move(8f, 225f)
        rail.tick(1000)
        assertTrue(rail.tick(9000) >= -2)
    }

    @Test fun everythingScalesWithTheKeyboard() {
        val rail = SwipeRail(layout(true, 3f), deleteX * 3, deleteY * 3)
        rail.move(340f * 3, (rail.layout.railTop - 15f))
        assertEquals(RailLevel.WORD, rail.level)
        assertEquals(-1, rail.takeUnits(340f * 3 - 79f))
    }

    @Test fun theRailOfTheSpaceBarGrowsWithTheFinger() {
        val l = layout(false)
        assertEquals(l.railTop, l.grownTop(225f))
        assertEquals(100f, l.grownTop(144f))
        assertEquals(l.keyboardTop, l.grownTop(-20f))
        assertEquals(layout(true).railTop, layout(true).grownTop(20f))
    }

    // ---- the fan

    @Test fun theFanChoosesByDirectionAndNothingCloseByOrDownwards() {
        val all = listOf(180f, 142f, 90f, 38f, 0f)
        assertEquals(-1, RailFan.choose(10f, -20f, all, 1f))
        assertEquals(0, RailFan.choose(-60f, 0f, all, 1f))
        assertEquals(1, RailFan.choose(-50f, -45f, all, 1f))
        assertEquals(2, RailFan.choose(3f, -60f, all, 1f))
        assertEquals(3, RailFan.choose(50f, -45f, all, 1f))
        assertEquals(4, RailFan.choose(60f, 10f, all, 1f))
        assertEquals(-1, RailFan.choose(5f, 60f, all, 1f), "down is nothing")
        assertEquals(-1, RailFan.choose(60f, -60f, emptyList(), 1f))
        assertEquals(1, RailFan.choose(-60f, 0f, listOf(90f, 142f), 1f), "the nearest of those that are there")
    }
}
