// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import helium314.keyboard.keyboard.emoji.EmojiSections.Companion.FIRST
import helium314.keyboard.keyboard.emoji.EmojiSections.Companion.HEADING
import helium314.keyboard.keyboard.emoji.EmojiSections.Companion.LAST
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Stages 97 and 132: positions of the continuous emoji list, every section with its heading. */
class EmojiSectionsTest {
    // recents (1 page), smileys (3 pages), people (2 pages)
    private val counts = intArrayOf(1, 3, 2)

    @Test fun everySectionStartsWithItsHeading() {
        val s = EmojiSections(false, counts)
        // 0 heading, 1 recents, 2 heading, 3..5 smileys, 6 heading, 7..8 people
        assertEquals(0, s.scrollTarget(0, 0))
        assertEquals(2, s.scrollTarget(1, 0))
        assertEquals(4, s.scrollTarget(1, 1))
        assertEquals(6, s.scrollTarget(2, 0))
        assertArrayEquals(intArrayOf(0, 0), s.at(0))
        assertArrayEquals(intArrayOf(0, 0), s.at(1))
        assertArrayEquals(intArrayOf(1, 0), s.at(2))
        assertArrayEquals(intArrayOf(1, 0), s.at(3))
        assertArrayEquals(intArrayOf(1, 2), s.at(5))
        assertArrayEquals(intArrayOf(2, 1), s.at(8))
        assertNull(s.at(9))
        assertEquals(listOf(HEADING, FIRST or LAST, HEADING, FIRST, 0, LAST, HEADING, FIRST, LAST), (0..8).map(s::edges))
    }

    @Test fun theMatchingEmojisBelongToTheFirstTab() {
        val s = EmojiSections(true, counts)
        // 0 heading, 1 matches, 2 heading, 3 recents, 4 heading, 5..7 smileys
        assertEquals(0, s.scrollTarget(0, 0))
        assertEquals(4, s.scrollTarget(1, 0))
        assertEquals(6, s.scrollTarget(1, 1))
        assertArrayEquals(intArrayOf(0, 0), s.at(1))
        assertArrayEquals(intArrayOf(0, 0), s.at(3))
        assertArrayEquals(intArrayOf(1, 0), s.at(4))
        assertEquals(listOf(HEADING, FIRST or LAST, HEADING, FIRST or LAST, HEADING, FIRST), (0..5).map(s::edges))
    }

    @Test fun withoutRecentEmojisThereIsNoHeadingForThem() {
        val s = EmojiSections(false, intArrayOf(0, 3, 2))
        assertEquals(0, s.scrollTarget(0, 0))
        assertEquals(0, s.scrollTarget(1, 0))
        assertEquals(4, s.scrollTarget(2, 0))
        assertArrayEquals(intArrayOf(1, 0), s.at(0))
        assertEquals(HEADING, s.edges(0))
        assertEquals(FIRST, s.edges(1))
    }
}
