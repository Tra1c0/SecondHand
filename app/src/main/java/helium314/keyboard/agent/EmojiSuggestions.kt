// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import dev.agentkeyboard.core.EmojiKeywords
import dev.agentkeyboard.core.EmojiModel
import dev.agentkeyboard.core.spelling.SpelledWord
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValues
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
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
 *
 * Stage 136: the row "Passt zum Text" on the emoji page ([forText]) reads the whole message with a model of its own ([EmojiModel],
 * `assets/emoji_model.bin`, made by tools/emoji_model) and knows what the owner took before ([EmojiMemory]).
 */
object EmojiSuggestions {
    const val MAX_EMOJIS = 2
    const val MAX_EMOJIS_ENHANCED = 5
    /** So many suggestions beside the typed word have a place in the bar. */
    private const val IN_SIGHT = 3
    private const val ASSET = "emoji_keywords.bin"
    private const val MODEL_ASSET = "emoji_model.bin"

    /** Marks the emojis this adds; the type is the emoji dictionary's, so they are treated like its emojis. */
    @JvmField val DICTIONARY = Dictionary.PhonyDictionary(Dictionary.TYPE_EMOJI)

    @Volatile private var table: EmojiKeywords? = null
    /** About 5 MB; null until it is read. */
    @Volatile private var model: EmojiModel? = null
    /** Reads the two files, then learns; one after the other, and the thread ends when there is nothing to do. */
    private val worker = ThreadPoolExecutor(0, 1, 30, TimeUnit.SECONDS, LinkedBlockingQueue()) { Thread(it, "agent-emoji").apply { isDaemon = true } }
    /** Replaced in tests. */
    private var run: (Runnable) -> Unit = worker::execute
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

    /** Starts reading the table and the model once, off the calling thread. */
    fun ensureLoading(context: Context) {
        if (!loadStarted.compareAndSet(false, true)) return
        val app = context.applicationContext ?: context
        run {
            table = read(app, ASSET) { EmojiKeywords.read(it) }
            model = read(app, MODEL_ASSET) { input -> EmojiModel.read(input.readBytes()).also { EmojiMemory.prepare(app, it) } }
        }
    }

    /** Null when it cannot be read: then there are no emojis from it. Never logs typed text. */
    private fun <T> read(context: Context, asset: String, from: (java.io.InputStream) -> T): T? = try {
        context.assets.open(asset).use(from)
    } catch (e: Exception) {
        android.util.Log.w("EmojiSuggestions", "$asset not readable: ${e.javaClass.simpleName}")
        null
    }

    /** Runs [then] off the main thread, as soon as the model is read; not at all when it cannot be read. */
    internal fun withModel(context: Context, then: (EmojiModel) -> Unit) {
        ensureLoading(context)
        run { model?.let(then) }
    }

    /** The page asked before the model was read: runs [then] on the main thread when it is; not at all where the row is off. */
    @JvmStatic fun whenReady(context: Context, settings: SettingsValues, then: Runnable) {
        if (model == null && isOn(settings)) withModel(context) { android.os.Handler(android.os.Looper.getMainLooper()).post(then) }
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
        model = null
        run = worker::execute
        lockCheckedAt = 0L
        usageCounts.clear()
    }

    /** Tests: the row uses [read] (null = none) and learns on the calling thread; after [setTableForTest]. */
    internal fun setModelForTest(read: EmojiModel?) {
        model = read
        run = { it.run() }
    }

    /** Tests: what would run off the main thread goes to [to]. */
    internal fun runForTest(to: (Runnable) -> Unit) { run = to }

    /** Tests: ask the lock state again on the next hit. */
    fun forgetLockStateForTest() { lockCheckedAt = 0L }

    fun isOn(settings: SettingsValues): Boolean =
        settings.mSuggestEmojis && !settings.mIncognitoModeEnabled && !settings.mInputAttributes.mIsPasswordField

    /** So much text before the cursor is read for the row; a longer message is known by its end. */
    const val TEXT_LENGTH = 600

    /** [before] without the word that [TEXT_LENGTH] has cut. */
    @JvmStatic fun message(before: CharSequence): String =
        if (before.length < TEXT_LENGTH) before.toString() else before.toString().dropWhile { !it.isWhitespace() }

    /**
     * Stage 136: up to [limit] emojis for the message in [text], for the first row of the emoji page: what the whole message means, and what
     * the owner took for such words before. Empty when nothing fits or the model is still being read ([whenReady]). On the device only, with
     * the limits of the suggestions in the strip ([isOn], locked device); where they apply, [text] is not even read.
     * Null: the text could not be read.
     */
    fun forText(mainLocale: Locale?, settings: SettingsValues, context: Context, limit: Int, text: () -> CharSequence?): List<String>? {
        if (!isOn(settings) || limit <= 0) return emptyList()
        ensureLoading(context)
        val model = model
        if (model == null || isLocked(context)) return emptyList()
        val layout = mainLocale?.language.orEmpty()
        val reading = model.read(message(text() ?: return null), layout)
        return model.best(reading, limit, EmojiMemory.taste(context, settings, model, reading)) { !SupportedEmojis.isUnsupported(it) }
    }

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
