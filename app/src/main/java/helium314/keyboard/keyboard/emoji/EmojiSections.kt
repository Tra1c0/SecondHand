// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

/**
 * Fork, stages 97 and 132: positions in the continuous emoji list of stage 93b. The list is one section after the other: a heading and the
 * pages of the section. Before the categories there may be the section of the emojis that match the text ([matches], one page). A category
 * without a page (no recent emojis yet) has no heading either.
 *
 * [pageCounts] are the page counts of the shown categories in their order, indices are indices into that order. The first category is that
 * of the recent emojis: its tab means the top of the list, so the matching emojis belong to it.
 */
class EmojiSections(matches: Boolean, private val pageCounts: IntArray) {
    private val lead = if (matches) 2 else 0

    private fun size(index: Int) = if (pageCounts[index] == 0) 0 else pageCounts[index] + 1

    private fun start(index: Int): Int = lead + (0 until index).sumOf(::size)

    /** Where a tab jumps to: page 0 of a category starts with its heading, other pages are the pages themselves. */
    fun scrollTarget(index: Int, page: Int): Int = when {
        page > 0 -> start(index) + 1 + page
        index == 0 -> 0
        else -> start(index)
    }

    /** The category index and the page within it of list position [position], or null past the end. A heading belongs to its first page. */
    fun at(position: Int): IntArray? {
        if (position in 0 until lead) return intArrayOf(0, 0)
        for (i in pageCounts.indices) {
            val inside = position - start(i)
            if (inside in 0 until size(i)) return intArrayOf(i, maxOf(0, inside - 1))
        }
        return null
    }

    /** What stands at [position]: a heading, or a page and whether its section begins or ends with it. */
    fun edges(position: Int): Int {
        if (position < lead) return if (position == 0) HEADING else FIRST or LAST
        val (index, page) = at(position) ?: return HEADING
        if (position == start(index)) return HEADING
        return (if (page == 0) FIRST else 0) or (if (page == pageCounts[index] - 1) LAST else 0)
    }

    companion object {
        const val FIRST = 1
        const val LAST = 2
        const val HEADING = 4
    }
}
