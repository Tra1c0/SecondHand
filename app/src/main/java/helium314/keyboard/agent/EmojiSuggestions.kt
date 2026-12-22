// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import dev.agentkeyboard.core.EmojiKeywords
import dev.agentkeyboard.core.spelling.SpelledWord
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValues
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tolerant emoji suggestions in the strip (stage 35): word forms, case and umlauts, word starts,
 * one typo, German and English mixed, synonyms ([EmojiKeywords]). Local only, no network.
 *
 * The keyword table (`assets/emoji_keywords.bin`, about 120 KB) is read once on a background
 * thread the first time a word is typed; until it is there, nothing is added, so typing never
 * waits for it. Each lookup is a few hash lookups and at most a short scan of sorted keys.
 *
 * Added emojis go where HeliBoard puts its own emoji suggestions: after the first two words (after a
 * pending correction), so they never become the autocorrection; at most [MAX_EMOJIS]. Off with the emoji suggestion setting, in password fields, in incognito and while
 * the device is locked.
 */
object EmojiSuggestions {
    const val MAX_EMOJIS = 2
    const val MAX_EMOJIS_ENHANCED = 5
    /** So many suggestions beside the typed word have a place in the bar. */
    private const val IN_SIGHT = 3
    private const val ASSET = "emoji_keywords.bin"

    /** Marks the emojis this adds; the type is the emoji dictionary's, so they are treated like its emojis. */
    @JvmField val DICTIONARY = Dictionary.PhonyDictionary(Dictionary.TYPE_EMOJI)

    @Volatile private var table: EmojiKeywords? = null
    private val loadStarted = AtomicBoolean(false)
    /** Session usage counts for Gboard-style recency/frequency ranking (memory only, never logged). */
    private val usageCounts = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** Records that the user picked [emoji] so future suggestions rank it higher. */
    @JvmStatic
    fun recordEmojiPicked(emoji: String, settings: SettingsValues?) {
        if (emoji.isBlank() || settings == null) return
        if (settings.mLearningPaused || settings.mIncognitoModeEnabled || settings.mInputAttributes.mIsPasswordField) return
        synchronized(usageCounts) {
            usageCounts[emoji] = ((usageCounts[emoji] ?: 0) + 1).coerceAtMost(1000)
        }
    }

    /** Starts reading the table once, off the calling thread. */
    fun ensureLoading(context: Context) {
        if (!loadStarted.compareAndSet(false, true)) return
        val app = context.applicationContext ?: context
        Thread({
            table = try {
                app.assets.open(ASSET).use { EmojiKeywords.read(it) }
            } catch (e: Exception) {
                // no table, no extra emojis; never logs typed text
                android.util.Log.w("EmojiSuggestions", "emoji keyword table not readable: ${e.javaClass.simpleName}")
                null
            }
        }, "agent-emoji-keywords").apply { isDaemon = true; start() }
    }

    private const val LOCK_CHECK_MS = 2_000L
    @Volatile private var lockCheckedAt = 0L
    @Volatile private var locked = false

    /** `KeyguardManager.isDeviceLocked` is a call into the system: asked at most every [LOCK_CHECK_MS]. */
    private fun isLocked(context: Context): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (lockCheckedAt == 0L || now - lockCheckedAt >= LOCK_CHECK_MS) {
            locked = helium314.keyboard.compat.isDeviceLocked(context)
            lockCheckedAt = now
        }
        return locked
    }

    /** Tests: use [keywords] (null = no table) and never load from assets; forgets the lock state. */
    fun setTableForTest(keywords: EmojiKeywords?) {
        loadStarted.set(true)
        table = keywords
        lockCheckedAt = 0L
        usageCounts.clear()
    }

    /** Tests: ask the lock state again on the next hit. */
    fun forgetLockStateForTest() { lockCheckedAt = 0L }

    fun isOn(settings: SettingsValues): Boolean =
        settings.mSuggestEmojis && !settings.mIncognitoModeEnabled && !settings.mInputAttributes.mIsPasswordField

    private const val TEXT_WORDS = 6
    private const val PER_WORD = 4
    /** So much text before the cursor holds the words [forText] looks at. */
    const val TEXT_LENGTH = 120

    /**
     * Stage 132: up to [limit] emojis for the last words of [text], for the first row of the emoji page. The newest word comes first, every
     * word gets [PER_WORD] places before one gets more. Whole words only: nobody is typing here, so no word starts and no typos. On the
     * device only, with the limits of the suggestions in the strip ([isOn], locked device); where they apply, [text] is not even read.
     * Null: the text could not be read.
     */
    fun forText(mainLocale: Locale?, settings: SettingsValues, context: Context, limit: Int, text: () -> CharSequence?): List<String>? {
        if (!isOn(settings) || limit <= 0) return emptyList()
        val keywords = table
        if (keywords == null) ensureLoading(context) // ready for the next time the page opens
        if (keywords == null || isLocked(context)) return emptyList()
        val before = text() ?: return null
        val words = WORD.findAll(before).map { it.value }.toList().takeLast(TEXT_WORDS + 1)
        val order = languages(mainLocale)
        val hits = words.indices.reversed().take(TEXT_WORDS).map { i ->
            (dev.agentkeyboard.core.EmojiPhraseRanker.phraseEmojis(words.getOrNull(i - 1), words[i]) +
                keywords.suggest(words[i], order, limit = limit, isWord = true)).filter { !SupportedEmojis.isUnsupported(it) }
        }
        return (hits.flatMap { it.take(PER_WORD) } + hits.flatMap { it.drop(PER_WORD) }).distinct().take(limit)
    }

    private val WORD = Regex("[\\p{L}'’]+")

    /** Main language first, then German and English (mixed typing), Spanish only as main language. */
    fun languages(mainLocale: Locale?): List<String> =
        (listOfNotNull(mainLocale?.language?.takeIf { it.isNotEmpty() }) + listOf("de", "en")).distinct()

    /**
     * Adds up to [MAX_EMOJIS] (or [MAX_EMOJIS_ENHANCED] when [SettingsValues.mReactiveEmojiRanking] is on)
     * for [typedWord]. [wordLanguage]: the language of the dictionary that knows it, or null; [spelled]: what its spelling says.
     *
     * Stage 115: an emoji HeliBoard's dictionary has offered too far down to be seen ("ghos": 👻 in place six) is moved here instead of
     * being counted as shown; one it has offered in sight keeps the first place when the table agrees ("dog" is not only a 🌭). With a
     * pending correction the emoji stands right after it while the typed letters are its word or the start of it, so it does not go away for
     * one letter ("Feu" 🔥, "Feue" → Feuer, "Feuer" 🔥); otherwise the place is for another word, in case the correction is wrong.
     */
    @JvmOverloads
    fun addTo(
        suggestions: MutableList<SuggestedWordInfo>, typedWord: String, mainLocale: Locale?, wordLanguage: String?,
        hasAutoCorrection: Boolean, settings: SettingsValues, context: Context?, prevWord: String? = null, spelled: SpelledWord? = null,
    ) {
        if (!isOn(settings) || typedWord.none { it.isLetter() }) return
        if (KeyboardCommands.isCommandWord(typedWord)) return
        val enhanced = settings.mReactiveEmojiRanking
        val maxEmojis = if (enhanced) MAX_EMOJIS_ENHANCED else MAX_EMOJIS
        val phraseHits = if (enhanced) {
            dev.agentkeyboard.core.EmojiPhraseRanker.phraseEmojis(prevWord, typedWord)
                .filter { emoji -> !SupportedEmojis.isUnsupported(emoji) }
        } else emptyList()

        val keywords = table
        if (keywords == null) {
            context?.let { ensureLoading(it) }
            if (phraseHits.isEmpty()) return
        }

        val known = spelled?.sentenceLanguage ?: wordLanguage?.ifEmpty { null }
        val order = (listOfNotNull(known) + languages(mainLocale) + spelled?.otherLanguages.orEmpty()).distinct()
        val keywordHits = if (keywords != null) {
            keywords.suggest(typedWord, order, limit = maxEmojis + 4, isWord = wordLanguage != null || known != null,
                    alsoIn = spelled?.otherLanguages.orEmpty(), mayGoOn = spelled != null && !spelled.isListed)
                .filter { emoji -> !SupportedEmojis.isUnsupported(emoji) }
        } else emptyList()

        val found = if (enhanced) {
            dev.agentkeyboard.core.EmojiPhraseRanker.rank(phraseHits, keywordHits, usageCounts, maxEmojis)
        } else {
            val (inSight, others) = suggestions.take(IN_SIGHT).filter { it.isEmoji }.map { it.mWord }.partition { it in keywordHits }
            (inSight + keywordHits).distinct().take(maxOf(1, maxEmojis - others.size))
        }
        if (found.isEmpty()) return
        // locked device: nothing extra (asked only after a hit, at most every LOCK_CHECK_MS)
        if (context != null && isLocked(context)) return
        if (hasAutoCorrection && suggestions.isEmpty()) return
        val correction = if (hasAutoCorrection) suggestions.first() else null
        suggestions.removeAll { it.isEmoji && it !== correction && it.mWord in found }
        val besideCorrection = correction != null && (correction.mWord.equals(typedWord, ignoreCase = true)
            || keywords?.isOnTheWayTo(typedWord, found.first(), languages(mainLocale)) == true)
        var index = minOf(if (besideCorrection) 1 else 2, suggestions.size)
        for (emoji in found) {
            suggestions.add(index++, SuggestedWordInfo(emoji, "", 0, SuggestedWordInfo.KIND_CORRECTION, DICTIONARY,
                SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
        }
    }
}
