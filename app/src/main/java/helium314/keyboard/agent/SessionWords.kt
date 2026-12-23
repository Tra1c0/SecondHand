// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import java.util.Locale

/**
 * Stage 136: the words the owner has written with the keyboard since the field was opened. [EmojiMemory] learns only from them: what was
 * pasted, generated, put in from the vault or stood in the field before may be anything, even a password made of letters. A word that began
 * as such a one stays so when letters are added to it or taken away. In memory only, forgotten with every new field, never logged.
 * A mended word ("sparing" with one more "r"), the rest of a shortened one and two words made one ("Haustür") stay the owner's.
 */
class SessionWords {
    private val written = LinkedHashSet<String>()
    private var last = ""
    /** The word that was taken up last is not the owner's; true as long as nobody knows. */
    private var foreign = true

    /**
     * The owner writes [text], a word or a few. [resumed]: it began as a word that was [takenUp]. [secret]: nothing is to be learned at the
     * moment.
     */
    fun typed(text: CharSequence, resumed: Boolean, secret: Boolean) {
        if (!resumed) foreign = false
        if (!secret && !foreign) wordsIn(text).forEach(::keep)
    }

    /** The keyboard takes up [text], which stands in the field, to go on writing it. */
    fun takenUp(text: CharSequence) { foreign = wordsIn(text).any { !isWritten(it) && !last.startsWith(it) && !isMended(it) } }

    fun clear() {
        written.clear()
        last = ""
        foreign = true
    }

    /** [text] with a blank in place of every word that was not written here. */
    fun only(text: CharSequence): String = WORD.replace(text) { if (isWritten(lower(it.value))) it.value else " " }

    private fun wordsIn(text: CharSequence) = WORD.findAll(text).map { lower(it.value) }

    /** [word], or its two halves: a joined compound. */
    private fun isWritten(word: String) =
        word in written || (1 until word.length).any { word.substring(0, it) in written && word.substring(it) in written }

    /** [word] is the last word with one letter more, less or another. */
    private fun isMended(word: String): Boolean {
        if (last.isEmpty()) return false
        val same = word.commonPrefixWith(last).length
        val end = minOf(word.commonSuffixWith(last).length, minOf(word.length, last.length) - same)
        return maxOf(word.length, last.length) - same - end <= 1
    }

    private fun keep(word: String) {
        last = word
        written.remove(word)
        written.add(word)
        if (written.size > MOST) written.remove(written.first())
    }

    private companion object {
        const val MOST = 400
        val WORD = Regex("[\\p{L}\\p{M}\\p{N}]+")
        fun lower(word: String) = word.lowercase(Locale.ROOT)
    }
}
