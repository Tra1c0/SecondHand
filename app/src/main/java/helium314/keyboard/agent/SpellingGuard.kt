// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import androidx.annotation.VisibleForTesting
import dev.agentkeyboard.core.SentenceLanguage
import dev.agentkeyboard.core.spelling.SpelledWord
import dev.agentkeyboard.core.spelling.Spelling
import dev.agentkeyboard.core.spelling.SpellingLexicon
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.utils.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Stage 113: the spelling lexicons of the app (`assets/agent/spelling_<language>.bin`) and the typed word judged with them
 * ([SpelledWord]). A language without a file has no opinion: everything is as before. Nothing is stored or logged.
 */
object SpellingGuard {
    val LANGUAGES = setOf("de", "en", "es")
    /** Tests: empty switches the guard off (what an earlier rule does alone, or a measurement of the state before stage 113). */
    @VisibleForTesting var languages: Set<String> = LANGUAGES
    private val spellings = ConcurrentHashMap<String, Spelling>()
    private val broken: MutableSet<String> = java.util.Collections.newSetFromMap(ConcurrentHashMap())

    /** Reads the lexicons before the first word needs them, not on the calling thread. */
    @JvmStatic fun preload(context: Context, languages: Collection<String>) {
        val missing = languages.filter { it in this.languages && !spellings.containsKey(it) && it !in broken }
        if (missing.isEmpty()) return
        val app = context.applicationContext
        val loader = Executors.newSingleThreadExecutor()
        loader.execute {
            missing.forEach { of(app, it) }
            if ("de" in missing) RetroCorrections.lexicon(app) // stage 130: asked while a word is typed as well
        }
        loader.shutdown()
    }

    /** For the diagnosis card: the languages whose lexicon is in memory, and those whose file could not be read. */
    fun loaded(): Pair<List<String>, List<String>> = spellings.keys.sorted() to broken.sorted()

    /** The spelling of [language], read once (suggestion thread or [preload]), or null. */
    fun of(context: Context, language: String): Spelling? {
        if (language !in languages || language in broken) return null
        spellings[language]?.let { return it }
        synchronized(this) {
            spellings[language]?.let { return it }
            return try {
                val file = context.assets.open("agent/spelling_$language.bin").use { it.readBytes() }
                Spelling(SpellingLexicon(file), language).also { spellings[language] = it }
            } catch (e: Exception) {
                Log.e("SpellingGuard", "no spelling lexicon for $language", e)
                broken.add(language)
                null
            }
        }
    }

    /** [typed] after the words of [ngramContext] on a keyboard of [language], with the [others] the owner has enabled. */
    fun judge(context: Context, typed: String, language: String, others: Collection<String>, ngramContext: NgramContext): SpelledWord? {
        if (typed.isEmpty()) return null
        val spelling = of(context, language) ?: return null
        val previous = ArrayList<String>(SentenceLanguage.MAX_PREVIOUS_WORDS)
        for (n in 1..minOf(SentenceLanguage.MAX_PREVIOUS_WORDS, ngramContext.prevWordCount)) {
            if (ngramContext.isNthPrevWordBeginningOfSentence(n)) break
            previous.add(ngramContext.getNthPrevWord(n)?.toString()?.takeIf { it.isNotEmpty() } ?: break)
        }
        return SpelledWord(typed, spelling, others.filter { it != language }.mapNotNull { of(context, it) }, previous)
    }
}
