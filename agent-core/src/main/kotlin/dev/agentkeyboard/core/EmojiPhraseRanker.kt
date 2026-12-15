// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core

import java.util.Locale

/**
 * Gboard-style emoji phrase matching and personalized ranking (Block 3).
 * Matches common two-word German & English phrases to expressive emoji groups and ranks
 * emoji candidates by phrase relevance + personal usage frequency/recency.
 */
object EmojiPhraseRanker {
    private val PHRASE_EMOJIS: Map<String, List<String>> = mapOf(
        // German phrases
        "alles gute" to listOf("🎂", "🎉", "🥳", "🎁", "🎈"),
        "herzlichen glückwunsch" to listOf("🎉", "🎂", "🥳", "👏", "🥂"),
        "keine ahnung" to listOf("🤷", "🤷‍♂️", "🤷‍♀️", "🤔"),
        "guten morgen" to listOf("☀️", "☕", "🌅", "😊"),
        "gute nacht" to listOf("🌙", "😴", "✨", "💤"),
        "viel glück" to listOf("🍀", "🤞", "✨", "💪"),
        "vielen dank" to listOf("🙏", "❤️", "😊", "🤗"),
        "tut mir" to listOf("😔", "🙏", "💔"),
        "mir leid" to listOf("😔", "🙏", "😢", "💔"),
        "kein problem" to listOf("👍", "👌", "😊", "🙌"),
        "alles klar" to listOf("👍", "👌", "✅"),
        "bis bald" to listOf("👋", "😊", "🙌"),
        "bis gleich" to listOf("👋", "🏃", "😊"),
        "bis morgen" to listOf("👋", "🌙", "😊"),
        "bin unterwegs" to listOf("🏃", "🚗", "💨"),
        "viel spaß" to listOf("🎉", "😄", "🙌", "🥳"),
        "gute besserung" to listOf("💐", "❤️‍🩹", "🍵", "🤗"),
        "ich liebe" to listOf("❤️", "🥰", "😘", "💖"),
        "schönen tag" to listOf("☀️", "😊", "🌸"),
        "schönes wochenende" to listOf("🎉", "☀️", "😎", "🥂"),
        "frohe weihnachten" to listOf("🎄", "🎅", "🎁", "✨"),
        "frohes neues" to listOf("🎆", "🥂", "🎉", "✨"),
        "keine sorge" to listOf("😌", "👍", "🤗"),
        // English phrases
        "happy birthday" to listOf("🎂", "🎉", "🥳", "🎈", "🎁"),
        "good morning" to listOf("☀️", "☕", "🌅", "😊"),
        "good night" to listOf("🌙", "😴", "✨", "💤"),
        "thank you" to listOf("🙏", "❤️", "😊", "🤗"),
        "no problem" to listOf("👍", "👌", "😊", "🙌"),
        "see you" to listOf("👋", "😊", "🙌"),
        "on my" to listOf("🏃", "🚗", "💨"),
        "my way" to listOf("🏃", "🚗", "💨"),
        "love you" to listOf("❤️", "🥰", "😘", "💖"),
        "have fun" to listOf("🎉", "😄", "🙌", "🥳"),
        "good luck" to listOf("🍀", "🤞", "✨", "💪"),
        "get well" to listOf("💐", "❤️‍🩹", "🍵", "🤗"),
        "im sorry" to listOf("😔", "🙏", "💔"),
        "i'm sorry" to listOf("😔", "🙏", "💔"),
        "merry christmas" to listOf("🎄", "🎅", "🎁", "✨"),
        "happy new" to listOf("🎆", "🥂", "🎉", "✨"),
        "well done" to listOf("👏", "🎉", "🔥", "💪"),
        "lets go" to listOf("🔥", "🚀", "💪", "🙌"),
        "let's go" to listOf("🔥", "🚀", "💪", "🙌"),
    )

    /** Returns phrase-matched emojis for the pair ([prevWord], [currentWord]), or empty list. */
    @JvmStatic
    fun phraseEmojis(prevWord: String?, currentWord: String): List<String> {
        if (prevWord.isNullOrBlank() || currentWord.isBlank()) return emptyList()
        val key = "${prevWord.trim().lowercase(Locale.GERMAN)} ${currentWord.trim().lowercase(Locale.GERMAN)}"
        return PHRASE_EMOJIS[key] ?: emptyList()
    }

    /**
     * Ranks [phraseMatches] + [keywordMatches] up to [limit]:
     * - Phrase matches come first (ordered by personal usage count desc, then curated order).
     * - Keyword matches follow (boosting frequently used emojis while preserving relevance order).
     */
    @JvmStatic
    fun rank(
        phraseMatches: List<String>,
        keywordMatches: List<String>,
        usageCounts: Map<String, Int>,
        limit: Int,
    ): List<String> {
        if (limit <= 0) return emptyList()
        val seen = LinkedHashSet<String>()
        val result = ArrayList<String>(limit)

        val sortedPhrase = phraseMatches.withIndex()
            .sortedWith(compareByDescending<IndexedValue<String>> { usageCounts[it.value] ?: 0 }.thenBy { it.index })
            .map { it.value }
        for (e in sortedPhrase) {
            if (result.size >= limit) return result
            if (seen.add(e)) result.add(e)
        }

        val sortedKeywords = keywordMatches.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<String>> { (usageCounts[it.value] ?: 0) > 0 }
                    .thenByDescending { usageCounts[it.value] ?: 0 }
                    .thenBy { it.index }
            )
            .map { it.value }
        for (e in sortedKeywords) {
            if (result.size >= limit) return result
            if (seen.add(e)) result.add(e)
        }
        return result
    }
}
