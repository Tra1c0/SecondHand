// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import helium314.keyboard.keyboard.emoji.EmojiSearchIndex
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The rules of the emoji search in the text field (":herz"), stage 117. HeliBoard counts everything behind a colon as a search, up to
 * the end of the line: a smiley switched off the autocorrection for the rest of the sentence, and a tap on an emoji deleted it.
 *
 * Here a search is a word right behind the colon that finds an emoji. It ends with the first letter or space after which nothing is
 * found, or when the owner ends it ([dismiss]). It uses the same index as the search window (German, English and Spanish on every
 * layout) and the emoji dictionary only without it.
 */
object InlineEmojiSearch {
    const val MAX_RESULTS = 18
    private const val MAX_WORDS = 3
    private const val MAX_SMILEY = 3

    /** Where the colon of a search stands that the owner ended, or -1. */
    private var dismissedMarker = -1
    private val preloading = AtomicBoolean(false)

    /** Whether [query], the text between the colon and the cursor, looks like a search: not ")", "D", "DD", "/48". */
    fun isWordQuery(query: String?): Boolean {
        if (query.isNullOrEmpty() || !query[0].isLetter()) return false
        if (!query.all { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '\'' || it == '’' || Character.getType(it) == Character.NON_SPACING_MARK.toInt() })
            return false
        val words = query.split(' ').filter { it.isNotEmpty() }
        if (words.size > MAX_WORDS || query.endsWith("  ")) return false
        val first = words[0].lowercase()
        return first.length >= 2 && first.any { it != first[0] }
    }

    /** Whether [word], typed right behind a colon, is or may be a smiley (":D", ":xD"): it is left as it is. */
    fun isSmiley(query: String?): Boolean = query != null && query.length in 1..MAX_SMILEY && query.none { it.isWhitespace() }

    /** The emojis for [query], best first; [fallback] answers when the index is not readable. */
    fun find(context: Context, query: String, languages: List<String>, fallback: (List<String>) -> List<String>): List<String> {
        if (!isWordQuery(query)) return emptyList()
        val words = query.split(' ').filter { it.isNotEmpty() }
        if (!EmojiSearchIndex.available(context)) return fallback(words)
        return EmojiSearchIndex.search(context, query, languages, wordStarts = true) { !SupportedEmojis.isUnsupported(it) }.take(MAX_RESULTS)
    }

    /** A colon was typed: the index of every language is read before the second letter needs it (stage 123: before, only the German one). */
    fun preload(context: Context) {
        dismissedMarker = -1
        if (!preloading.compareAndSet(false, true)) return
        val app = context.applicationContext ?: context
        for (language in EmojiSearchIndex.LANGUAGES)
            Thread({ EmojiSearchIndex.entries(app, language) }, "agent-emoji-search-$language").apply { isDaemon = true; start() }
    }

    /** The owner ended the search whose colon stands at [marker]; it does not come back with the next letter. */
    fun dismiss(marker: Int) { dismissedMarker = marker }
    fun isDismissed(marker: Int): Boolean = marker >= 0 && marker == dismissedMarker
    fun reset() { dismissedMarker = -1 }
}
