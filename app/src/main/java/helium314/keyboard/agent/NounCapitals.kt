// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import dev.agentkeyboard.core.sentence.NounRule
import dev.agentkeyboard.core.sentence.SentenceContext
import dev.agentkeyboard.core.spelling.SpelledWord
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.settings.SettingsValues

/**
 * Stage 130 (owner: "die ganze leiste" is the noun, "ich leiste viel" the verb; "Vorschlägeleiste" is one word): what the article
 * and the build of a word typed in lower case say while it is typed ([NounRule], pure). What only the next word can tell is
 * corrected one word later ([RetroCorrections], rule R7). Called on the suggestion thread; words are read, never kept.
 */
class NounCapitals private constructor(
    /** The noun with its capital, when what stands before it leaves no other reading; the space bar may put it in. */
    val sure: String?,
    /** To be offered, the best first: the noun with its capital, or a compound no lexicon has, as one word and with a hyphen. */
    val offers: List<String>,
) {
    companion object {
        private val NOTHING = NounCapitals(null, emptyList())

        @JvmStatic fun judge(context: Context, facilitator: DictionaryFacilitatorImpl?, typed: String, spelled: SpelledWord?, previous: NgramContext): NounCapitals {
            if (facilitator == null || spelled == null || typed.length < MIN_LENGTH || facilitator.mainLocale.language != "de" || spelled.sentenceLanguage != null
                || !typed.all { it.isLetter() } || typed.drop(1).any { it.isUpperCase() }
                // "die strasse" is the "Straße": the slip is corrected, not its capital
                || spelled.mended != null) return NOTHING
            val lexicon = RetroCorrections.lexicon(context) ?: return NOTHING
            val rule = NounRule(lexicon, object : SentenceContext {
                override fun frequency(word: String) = facilitator.mainFrequency(word, "de")
                override fun isProtected(word: String) = false // asked by the caller, together with the undone corrections
                override fun isRejected(old: String, new: String) = false
                override fun isCompoundPart(word: String) = SpellingGuard.of(context, "de")?.isCompoundPart(word) == true
            })
            val lower = typed.lowercase()
            // a compound no lexicon knows; with a hyphen only when the spelling lexicon does not join it either
            val unknown = !spelled.isListed && !spelled.isCertain
            val compound = if (unknown || spelled.isFormedNoun) rule.compound(lower) else null
            val offers = if (compound == null) emptyList() else listOf(compound.joined, compound.hyphenated).take(if (unknown) 2 else 1).filter { it != typed }
            if (typed[0].isUpperCase()) return if (offers.isEmpty()) NOTHING else NounCapitals(null, offers)
            val words = ArrayList<String>()
            for (n in 1..previous.prevWordCount) {
                if (previous.isNthPrevWordBeginningOfSentence(n)) break
                words.add(previous.getNthPrevWord(n)?.toString()?.takeIf { it.isNotEmpty() } ?: break)
            }
            val evidence = rule.before(words, lower)
            val noun = lower.replaceFirstChar { it.uppercaseChar() }
            return when {
                evidence == NounRule.Evidence.SURE -> NounCapitals(noun, listOf(noun) + offers.drop(1)) // offered as well when the space bar may not put it in
                offers.isNotEmpty() -> NounCapitals(null, offers)
                evidence == NounRule.Evidence.LIKELY -> NounCapitals(null, listOf(noun))
                else -> NOTHING
            }
        }

        private const val MIN_LENGTH = 3
    }
}
