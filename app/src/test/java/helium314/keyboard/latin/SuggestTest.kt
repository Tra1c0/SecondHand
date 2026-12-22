// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import androidx.core.content.edit
import helium314.keyboard.ShadowBinaryDictionaryUtils
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.EmojiSuggestions
import helium314.keyboard.agent.RejectedCorrections
import helium314.keyboard.agent.TypoMemory
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo.KIND_SHORTCUT
import helium314.keyboard.latin.SuggestedWords.SuggestedWordInfo.KIND_WHITELIST
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.utils.SuggestionResults
import helium314.keyboard.latin.utils.prefs
import dev.agentkeyboard.core.SwappedLetters
import kotlin.test.assertNotEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLog
import java.util.*
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("NonAsciiCharacters")
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowLocaleManagerCompat::class,
    ShadowInputMethodManager2::class,
    ShadowBinaryDictionaryUtils::class,
    ShadowFacilitator::class,
])
class SuggestTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val suggest get() = latinIME.mInputLogic.mSuggest

    private val confidenceModest = 0.24f
    private val confidenceAggressive = 0.65f
    private val confidenceVeryAggressive = 0.9f

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
    }

    @BeforeTest fun reset() {
        helium314.keyboard.agent.LearningWrites.runInlineForTest() // stage 64d: writes at once, none waits across a test
        latinIME.prefs().edit { clear() }
        currentTypingLocale = Locale.ENGLISH
        tapTypingSuggestions = suggestionResults(emptyList())
        glideTypingSuggestions = suggestionResults(emptyList())
        nextWordSuggestions = suggestionResults(emptyList())
        RejectedCorrections.clear(latinIME)
        TypoMemory.clear(latinIME)
        EmojiSuggestions.setTableForTest(null) // no emojis unless a test loads the table
        mainLocalesKnowingWord = emptyMap()
        mainFrequencyOfWord = emptyMap()
        mainLookups = 0
    }

    @Test fun `'on' to 'in' if 'in' was used before in this context`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "on",
            listOf(suggestion("on", 1800000, locale), suggestion("in", 600000, locale)),
            suggestion("in", 240, locale),
            null, // never typed "on" in this context
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because first suggestion score is too low
    }

    @Test fun `'ill' to 'I'll' if 'ill' not used before in this context, and I'll is whitelisted`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            null,
            null,
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
        // correction because both empty scores are 0, which should be fine (next check is comparing empty scores)
    }

    @Test fun `not 'ill' to 'I'll' if only 'ill' was used before in this context`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            null,
            suggestion("ill", 200, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because first empty score not high enough
    }

    @Test fun `'ill' to 'I'll' if both have same ngram score`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            suggestion("I'll", 200, locale),
            suggestion("ill", 200, locale),
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `no 'ill' to 'I'll' if 'ill' has somewhat better ngram score`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            suggestion("I'll", 200, locale),
            suggestion("ill", 211, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
    }

    @Test fun `no English 'I' for Polish 'i' when typing in Polish`() {
        val result = shouldBeAutoCorrected(
            "i",
            listOf(suggestion("I", Int.MAX_VALUE, Locale.ENGLISH), suggestion("i", 1500000, Locale("pl"))),
            null,
            null,
            Locale("pl"),
            confidenceVeryAggressive
        )
        assert(!result.last()) // should not be corrected
        // not even checking at modest and aggressive thresholds, this is a locale thing
        // if very aggressive, still no correction because locale matches with typed word only
    }

    @Test fun `English 'I' instead of Polish 'i' when typing in English`() {
        val result = shouldBeAutoCorrected(
            "i",
            listOf(suggestion("I", Int.MAX_VALUE, Locale.ENGLISH), suggestion("i", 1500000, Locale("pl"))),
            null,
            null,
            Locale.ENGLISH,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `no English 'in' instead of French 'un' when typing in French`() {
        val result = shouldBeAutoCorrected(
            "un",
            listOf(suggestion("in", Int.MAX_VALUE, Locale.ENGLISH), suggestion("un", 1500000, Locale.FRENCH)),
            null,
            null,
            Locale.FRENCH,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because of locale matching
    }

    @Test fun `no 'né' instead of 'ne'`() {
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, Locale.FRENCH), suggestion("né", 1900000-1, Locale.FRENCH)),
            null,
            null,
            Locale.FRENCH,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because score is lower
    }

    @Test fun `'né' instead of 'ne' if 'né' in ngram context`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, locale), suggestion("né", 1900000-1, locale)),
            suggestion("né", 200, locale),
            null,
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `'né' instead of 'ne' if 'né' has clearly better score in ngram context`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, locale), suggestion("né", 1900000-1, locale)),
            suggestion("né", 215, locale),
            suggestion("ne", 200, locale),
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `no 'né' instead of 'ne' if both with same score in ngram context`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, locale), suggestion("né", 1900000-1, locale)),
            suggestion("né", 200, locale),
            suggestion("ne", 200, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
    }

    @Test fun `no 'ne' instead of 'né'`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "né",
            listOf(suggestion("ne", 600000, locale), suggestion("né", 1600000, locale)),
            suggestion("né", 200, locale),
            suggestion("ne", 200, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not even allowed to check because of low score for ne
    }

    @Test fun `shortcuts might be autocorrected by default`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "gd",
            listOf(suggestion("good", 700000, locale, true)),
            null,
            null,
            locale,
            confidenceAggressive
        )
        assert(result.last()) // should be corrected

        val result2 = shouldBeAutoCorrected(
            "gd",
            listOf(suggestion("good", 300000, locale, true)),
            null,
            null,
            locale,
            confidenceModest
        )
        assert(!result2.last()) // should not be corrected
    }

    @Test fun `shortcuts are not autocorrected when setting is off`() {
        val prefs = latinIME.prefs()
        prefs.edit { putBoolean(Settings.PREF_AUTOCORRECT_SHORTCUTS, false) }
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "gd",
            listOf(suggestion("good", 12000000, locale, true)),
            null,
            null,
            locale,
            confidenceAggressive
        )
        assert(!result.last()) // should not be corrected
    }

    @Test fun `typed word is first suggestion`() { // first suggestion will not be shown to the user
        tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 123, currentTypingLocale)))
        val results = getSuggestedWords(false, "henlo", CapsMode.OFF)
        assertEquals(listOf("henlo", "hello"), results.mSuggestedWordInfoList.map { it.mWord })

        tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 123, currentTypingLocale)))
        val results2 = getSuggestedWords(false, "hello", CapsMode.OFF)
        assertEquals(listOf("hello"), results2.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `typed word is second suggestion if autocorrect is pending`() {
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("hello", 650000, currentTypingLocale), // 600000 is the limit
            suggestion("hell", 620000, currentTypingLocale),
            suggestion("hem", 100000, currentTypingLocale),
        ))
        val results = getSuggestedWords(false, "henlo", CapsMode.OFF)
        assert(results.mWillAutoCorrect)
        assertEquals(5, results.mSuggestedWordInfoList.size)
        assertEquals("henlo", results.mSuggestedWordInfoList[0].mWord) // typed word, not shown
        assertEquals("hello", results.mSuggestedWordInfoList[1].mWord) // autocorrection is first suggestion
        assertEquals("henlo", results.mSuggestedWordInfoList[2].mWord) // if autocorrection is pending, typed word is next suggestion
        assertEquals("hell", results.mSuggestedWordInfoList[3].mWord)
        assertEquals("hem", results.mSuggestedWordInfoList[4].mWord)
    }

    @Test fun `CenterSuggestionTextToEnter has typed text or autocorrect as first suggestion`() {
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("surge", 1000),
            suggestion("sure", 935),
            suggestion("siege", 925),
        ))
        val results = getSuggestedWords(false, "suge", CapsMode.OFF)
        assertEquals(listOf("suge", "surge", "sure", "siege"), results.mSuggestedWordInfoList.map { it.mWord })

        latinIME.prefs().edit { putBoolean(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, true) }
        // first suggestion duplicated because the first element in the list is not shown to the user
        val results2 = getSuggestedWords(false, "suge", CapsMode.OFF)
        assertEquals(listOf("suge", "suge", "surge", "sure", "siege"), results2.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `empty typed word gives next word suggestions`() {
        nextWordSuggestions = suggestionResults(listOf(
            suggestion("another", 24, currentTypingLocale),
            suggestion("next", 123, currentTypingLocale),
        ))
        val results = getSuggestedWords(false, "", CapsMode.OFF)
        assertEquals(listOf("next", "another"), results.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `single letter suggestions are suppressed dependent on score of other suggestions`() {
        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("a", 100),
            suggestion("next", 95), // more than 94% -> moved to top
        ))
        val results = getSuggestedWords(true, "", CapsMode.OFF)
        assertEquals(listOf("next", "a"), results.mSuggestedWordInfoList.map { it.mWord })
        assertEquals(2, results.mSuggestedWordInfoList.size)
        assertEquals(93, results.mSuggestedWordInfoList[1].mScore) // score is 93% of original

        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("a", 100),
            suggestion("next", 90),
        ))
        val results2 = getSuggestedWords(true, "", CapsMode.OFF)
        assertEquals(listOf("a", "next"), results2.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `prefer next word suggestions`() {
        // This behavior uses personal history; the private fork requires opt-in.
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("ab", 1000),
            suggestion("next", 935),
            suggestion("something", 925), // not used because less than 93%
        ))
        nextWordSuggestions = suggestionResults(listOf(
            suggestion("next", 180),
            suggestion("something", 175),
            suggestion("ab", 160), // not used because less than 170
        ))
        val results = getSuggestedWords(true, "", CapsMode.OFF)
        assertEquals(listOf("next", "ab", "something"), results.mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf(935, 1000, 925), results.mSuggestedWordInfoList.map { it.mScore })

        nextWordSuggestions = suggestionResults(listOf(
            suggestion("next", 180),
            suggestion("something", 175),
            suggestion("ab", 172), // now it's used
        ))
        assertEquals("ab", getSuggestedWords(true, "", CapsMode.OFF).mSuggestedWordInfoList[0].mWord)
    }

    @Test fun `single quotes at end are attached to suggestions`() {
        // the single quote is a word connector, so it's part of the typed word if at the end (or in the middle, but we're not interested in that)
        // the suggestions are for the normal word without ', and then the ' is attached
        // this has weird effects, because there are suggestions where the ' does not fit
        //  e.g. for emoji suggestions and languages where ' isn't used in words
        // todo: improve the situation on this!
        //  disable for shortcuts?
        //  maybe also could be removed from word connectors for a bunch of languages

        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("ab", 1000),
            suggestion("next", 935),
            suggestion("something", 925),
            suggestion("🎄", 924),
        ))
        val results = getSuggestedWords(false, "someword'", CapsMode.OFF)
        assertEquals(listOf("someword'", "ab'", "next'", "something'", "🎄'"), results.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `tap typing suggestions depend on typed word capitalization, ignoring automatic caps modes`() {
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        listOf(CapsMode.OFF, CapsMode.AUTO, CapsMode.AUTO_LOCKED).forEach { mode ->
            // not capitalized -> original suggestions
            assertEquals(listOf("but", "buy", "bit", "😢", "Butter"),
                getSuggestedWords(false, "but", mode).mSuggestedWordInfoList.map { it.mWord })

            // capitalized -> capitalized suggestions
            assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
                getSuggestedWords(false, "But", mode).mSuggestedWordInfoList.map { it.mWord })

            // more than one uppercase character, but not all -> original suggestions
            assertEquals(listOf("BuT", "but", "buy", "bit", "😢", "Butter"),
                getSuggestedWords(false, "BuT", mode).mSuggestedWordInfoList.map { it.mWord })

            // full uppercase typed word -> uppercase suggestions
            assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
                getSuggestedWords(false, "BUT", mode).mSuggestedWordInfoList.map { it.mWord })
        }
    }

    @Test fun `next word and glide typing suggestions use automatic caps modes`() {
        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))
        assertEquals(listOf("but", "buy", "bit", "😢", "Butter"),
            getSuggestedWords(true, "", CapsMode.OFF).mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
            getSuggestedWords(true, "", CapsMode.AUTO).mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(true, "", CapsMode.AUTO_LOCKED).mSuggestedWordInfoList.map { it.mWord })

        nextWordSuggestions = glideTypingSuggestions
        assertEquals(listOf("but", "buy", "bit", "😢", "Butter"),
            getSuggestedWords(false, "", CapsMode.OFF).mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
            getSuggestedWords(false, "", CapsMode.AUTO).mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(false, "", CapsMode.AUTO_LOCKED).mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `no autocorrect if more than one uppercase character in typed word, but not all uppercase`() {
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 650000),
            suggestion("bit", 620000),
            suggestion("buy", 500000),
            suggestion("😢", 100000),
            suggestion("Butter", 80000),
        ))

        val result = getSuggestedWords(false, "bur", CapsMode.OFF)
        assert(result.mWillAutoCorrect)
        assertEquals(listOf("bur", "but", "bur", "bit", "buy", "😢", "Butter"), result.mSuggestedWordInfoList.map { it.mWord })

        val result2 = getSuggestedWords(false, "Bur", CapsMode.OFF)
        assert(result2.mWillAutoCorrect)
        assertEquals(listOf("Bur", "But", "Bur", "Bit", "Buy", "😢", "Butter"), result2.mSuggestedWordInfoList.map { it.mWord })

        val result3 = getSuggestedWords(false, "BUr", CapsMode.OFF)
        assert(!result3.mWillAutoCorrect)
        assertEquals(listOf("BUr", "but", "bit", "buy", "😢", "Butter"), result3.mSuggestedWordInfoList.map { it.mWord })

        // fork, stage 91 (AdaptKey D-404): a word of two to five capitals is never replaced automatically, the corrections are offered
        val result4 = getSuggestedWords(false, "BUR", CapsMode.OFF)
        assert(!result4.mWillAutoCorrect)
        assert(result4.mSuggestedWordInfoList.map { it.mWord }.containsAll(listOf("BUR", "BUT", "BIT", "BUY")))
    }

    @Test fun `suggestions use manual caps modes`() {
        // added in https://github.com/HeliBorg/HeliBoard/pull/1807 / cb0eae695f0cbd061e5bbcc416d6e14d18d869d8
        // manual caps mode can be set any time, even if there are already suggestions
        // on the phone this will give different suggestions because there is different proximityInfo (coming from keyboard, which is different when shifted)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "but", CapsMode.MANUAL)
        assert(!result.mWillAutoCorrect)
        assertEquals(listOf("but", "But", "Buy", "Bit", "😢", "Butter"), result.mSuggestedWordInfoList.map { it.mWord })

        // caps lock -> uppercase suggestions
        assertEquals(listOf("but", "BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(false, "but", CapsMode.MANUAL_LOCKED).mSuggestedWordInfoList.map { it.mWord })

        // same for glide typing
        glideTypingSuggestions = tapTypingSuggestions
        val result2 = getSuggestedWords(true, "", CapsMode.MANUAL)
        assert(!result2.mWillAutoCorrect)
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"), result2.mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(true, "", CapsMode.MANUAL_LOCKED).mSuggestedWordInfoList.map { it.mWord })

        // same for next word suggestions
        nextWordSuggestions = tapTypingSuggestions
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
            getSuggestedWords(false, "", CapsMode.MANUAL).mSuggestedWordInfoList.map { it.mWord })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(false, "", CapsMode.MANUAL_LOCKED).mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `autocorrect will "correct" capitalization with manual caps modes`() {
        enableAutocorrect(confidenceAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "but", CapsMode.MANUAL)
        assert(result.mWillAutoCorrect)
        assertEquals(listOf("but", "But", "Buy", "Bit", "😢", "Butter"), result.mSuggestedWordInfoList.map { it.mWord })

        // caps lock -> uppercase suggestions
        val result2 = getSuggestedWords(false, "but", CapsMode.MANUAL_LOCKED)
        assert(result2.mWillAutoCorrect)
        assertEquals(listOf("but", "BUT", "BUY", "BIT", "😢", "BUTTER"), result2.mSuggestedWordInfoList.map { it.mWord })

        glideTypingSuggestions = tapTypingSuggestions
        val result3 = getSuggestedWords(true, "", CapsMode.MANUAL)
        // mWillAutoCorrect is true on phone, because after glide typing is done, the result is set as typed word
        // when pressing shift to capitalize it, autocorrect will only work if the typed word changes when capitalized. this does not work without typed word
        //assert(result3.mWillAutoCorrect)
        assertEquals("but", result3.typedWordInfo.mWord)
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"), result3.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun `no caps mode autocorrect if word has many uppercase letters`() {
        // bug report in https://github.com/HeliBorg/HeliBoard/issues/2162
        enableAutocorrect(confidenceAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "buT", CapsMode.MANUAL)
        assert(!result.mWillAutoCorrect)
        assertEquals(listOf("buT", "BuT", "But", "Buy", "Bit", "😢", "Butter"), result.mSuggestedWordInfoList.map { it.mWord })

        // caps lock -> uppercase suggestions
        val result2 = getSuggestedWords(false, "buT", CapsMode.MANUAL_LOCKED)
        assert(!result2.mWillAutoCorrect)
        assertEquals(listOf("buT", "BUT", "BUY", "BIT", "😢", "BUTTER"), result2.mSuggestedWordInfoList.map { it.mWord })
    }

    // fork, stage 35
    private fun loadEmojiKeywords() = EmojiSuggestions.setTableForTest(
        latinIME.assets.open("emoji_keywords.bin").use { dev.agentkeyboard.core.EmojiKeywords.read(it) })

    private fun isEmoji(word: String) = StringUtils.mightBeEmoji(word.codePointAt(0))

    @Test fun emojiSuggestionsGoBehindTheFirstTwoWords() {
        currentTypingLocale = Locale.GERMAN
        loadEmojiKeywords()
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("Katze", 1000), suggestion("Katzenfutter", 900), suggestion("Kater", 800)))
        // typed word (not shown), two words, the emojis of the word form, the rest
        assertEquals(listOf("Katzen", "Katze", "Katzenfutter", "🐈", "🐱", "Kater"),
            getSuggestedWords(false, "Katzen", CapsMode.OFF).mSuggestedWordInfoList.map { it.mWord })
        // without a table (not loaded yet) nothing changes
        EmojiSuggestions.setTableForTest(null)
        assertEquals(listOf("Katzen", "Katze", "Katzenfutter", "Kater"),
            getSuggestedWords(false, "Katzen", CapsMode.OFF).mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun emojiSuggestionsNeverBecomeTheAutocorrection() {
        loadEmojiKeywords()
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 650000)))
        val result = getSuggestedWords(false, "helo", CapsMode.OFF) // a typo of the keyword "hello"
        val words = result.mSuggestedWordInfoList.map { it.mWord }
        assertTrue(result.mWillAutoCorrect)
        assertEquals("hello", words[SuggestedWords.INDEX_OF_AUTO_CORRECTION])
        assertTrue(words.any { isEmoji(it) }, "$words")
        assertTrue(words.indexOfFirst { isEmoji(it) } > SuggestedWords.INDEX_OF_AUTO_CORRECTION + 1, "$words")

        // only an emoji to offer: it is shown, but no autocorrection points at it
        currentTypingLocale = Locale.GERMAN
        tapTypingSuggestions = suggestionResults(emptyList())
        val alone = getSuggestedWords(false, "Kaze", CapsMode.OFF)
        assertFalse(alone.mWillAutoCorrect)
        assertEquals(listOf("Kaze", "🐈", "🐱"), alone.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun emojiSuggestionsWithTheTypedWordInTheMiddle() {
        currentTypingLocale = Locale.GERMAN
        loadEmojiKeywords()
        latinIME.prefs().edit { putBoolean(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, true) }
        val result = getSuggestedWords(false, "Kaze", CapsMode.OFF)
        assertFalse(result.mWillAutoCorrect)
        // the typed word is shown in the middle, the emojis only beside it
        assertEquals(listOf("Kaze", "Kaze", "🐈", "🐱"), result.mSuggestedWordInfoList.map { it.mWord })
    }

    @Test fun emojiSuggestionsAskTheLanguageOfTheDictionaryThatKnowsTheWord() {
        currentTypingLocale = Locale.GERMAN
        loadEmojiKeywords()
        // German main language, the English dictionary knows "love": English keywords
        tapTypingSuggestions = suggestionResults(listOf(suggestion("love", 1500000, Locale.ENGLISH), suggestion("lobe", 900, Locale.GERMAN)))
        assertTrue(getSuggestedWords(false, "love", CapsMode.OFF).mSuggestedWordInfoList.any { it.mWord == "❤️" })
        // the German dictionary knows "Tag": no English price tag
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Tag", 1500000, Locale.GERMAN), suggestion("Tage", 900, Locale.GERMAN)))
        assertTrue(getSuggestedWords(false, "Tag", CapsMode.OFF).mSuggestedWordInfoList.none { it.mWord == "🏷️" })
        // a word no dictionary knows asks German and English
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Party", 900, Locale.GERMAN)))
        assertTrue(getSuggestedWords(false, "partyy", CapsMode.OFF).mSuggestedWordInfoList.any { isEmoji(it.mWord) })
    }

    @Test fun emojiSuggestionsCountHeliBoardsOwnEmojis() {
        currentTypingLocale = Locale.GERMAN
        loadEmojiKeywords()
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("Katze", 1000), suggestion("Katzenfutter", 900), suggestion("🐱", 700)))
        val words = getSuggestedWords(false, "Katzen", CapsMode.OFF).mSuggestedWordInfoList.map { it.mWord }
        assertEquals(listOf("Katzen", "Katze", "Katzenfutter", "🐱", "🐈"), words) // at most two, the dictionary's first
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("Katze", 1000), suggestion("🐱", 700), suggestion("😺", 600)))
        assertEquals(2, getSuggestedWords(false, "Katzen", CapsMode.OFF).mSuggestedWordInfoList.count { isEmoji(it.mWord) })
    }

    @Test fun emojiSuggestionsNotForPredictionsAndNotForRealWordsByTypo() {
        currentTypingLocale = Locale.GERMAN
        loadEmojiKeywords()
        nextWordSuggestions = suggestionResults(listOf(suggestion("Katze", 100)))
        assertTrue(getSuggestedWords(false, "", CapsMode.OFF).mSuggestedWordInfoList.none { isEmoji(it.mWord) })
        // "habe" is a dictionary word: no typo guess "Hase"
        tapTypingSuggestions = suggestionResults(listOf(suggestion("habe", 1500000), suggestion("haben", 900)))
        assertTrue(getSuggestedWords(false, "habe", CapsMode.OFF).mSuggestedWordInfoList.none { isEmoji(it.mWord) })
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Hase", 900)))
        assertTrue(getSuggestedWords(false, "Hade", CapsMode.OFF).mSuggestedWordInfoList.any { isEmoji(it.mWord) })
    }

    // fork, stage 20a
    @Test fun `known word is not replaced by its umlaut variant unless the user allows it`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        fun mochte(): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(
                suggestion("möchte", 650000), // above the limit
                suggestion("mochte", 300000), // the typed word is a known word, below the limit
            ))
            return getSuggestedWords(false, "mochte", CapsMode.OFF)
        }
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, false) }
        assert(mochte().mWillAutoCorrect) // upstream behaviour: replaced

        latinIME.prefs().edit { remove(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS) } // default: keep
        val kept = mochte()
        assertFalse(kept.mWillAutoCorrect)
        assertTrue(kept.mSuggestedWordInfoList.any { it.mWord == "möchte" }) // still offered

        // an unknown word with an umlaut variant is still corrected
        tapTypingSuggestions = suggestionResults(listOf(suggestion("möchte", 650000)))
        assert(getSuggestedWords(false, "mochte", CapsMode.OFF).mWillAutoCorrect)

        // a word of another active language does not count as known: English "fur" still becomes "für"
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("für", 650000, Locale.GERMAN),
            suggestion("fur", 300000, Locale.ENGLISH),
        ))
        assert(getSuggestedWords(false, "fur", CapsMode.OFF).mWillAutoCorrect)
    }

    @Test fun `known words can be protected completely`() {
        enableAutocorrect(confidenceVeryAggressive)
        fun hell(): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 650000), suggestion("hell", 300000)))
            return getSuggestedWords(false, "hell", CapsMode.OFF)
        }
        assert(hell().mWillAutoCorrect)
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, true) }
        assertFalse(hell().mWillAutoCorrect)
        // words that are not in the dictionary are still corrected
        tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 650000)))
        assert(getSuggestedWords(false, "henlo", CapsMode.OFF).mWillAutoCorrect)
    }

    @Test fun `an undone correction is not applied again while remembering is on`() {
        enableAutocorrect(confidenceVeryAggressive)
        fun henlo(): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 650000)))
            return getSuggestedWords(false, "henlo", CapsMode.OFF)
        }
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
        RejectedCorrections.remember(latinIME, "henlo", "hello", Settings.getValues())
        assertFalse(henlo().mWillAutoCorrect)
        assertTrue(henlo().mSuggestedWordInfoList.any { it.mWord == "hello" })
        // case does not matter; control: another typo is still corrected
        assertFalse(getSuggestedWords(false, "Henlo", CapsMode.OFF).mWillAutoCorrect)
        assert(getSuggestedWords(false, "Hrllo", CapsMode.OFF).mWillAutoCorrect)
        // switched off: the pair is ignored again, but kept
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, false) }
        assert(henlo().mWillAutoCorrect)
        assertEquals(1, RejectedCorrections.all(latinIME).size)
    }

    // fork, stage 20b
    @Test fun `a learned typo is corrected automatically, also to a word no dictionary offered`() {
        enableAutocorrect(confidenceModest)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("nichts", 200000), suggestion("nicht", 150000)))
        assertFalse(getSuggestedWords(false, "nciht", CapsMode.OFF).mWillAutoCorrect) // too unsure on its own

        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        repeat(3) { TypoMemory.confirm(latinIME, "nciht", "nicht", null, Settings.getValues()) }
        val learned = getSuggestedWords(false, "nciht", CapsMode.OFF)
        assert(learned.mWillAutoCorrect)
        assertEquals("nicht", learned.mSuggestedWordInfoList[1].mWord) // the autocorrection
        assertEquals("Nicht", getSuggestedWords(false, "nciht", CapsMode.MANUAL).mSuggestedWordInfoList[1].mWord)

        tapTypingSuggestions = suggestionResults(emptyList()) // no dictionary knows it
        repeat(3) { TypoMemory.confirm(latinIME, "lgtm", "looks good", null, Settings.getValues()) }
        val own = getSuggestedWords(false, "lgtm", CapsMode.OFF)
        assert(own.mWillAutoCorrect)
        assertEquals("looks good", own.mSuggestedWordInfoList[1].mWord)

        // autocorrect off: nothing is applied
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        assertFalse(getSuggestedWords(false, "lgtm", CapsMode.OFF).mWillAutoCorrect)
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, true) }

        // switched off: learned pairs are not used
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, false) }
        assertFalse(getSuggestedWords(false, "lgtm", CapsMode.OFF).mWillAutoCorrect)

        // an undone pair wins over a learned one
        latinIME.prefs().edit {
            putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true)
            putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true)
        }
        RejectedCorrections.remember(latinIME, "lgtm", "looks good", Settings.getValues())
        assertFalse(getSuggestedWords(false, "lgtm", CapsMode.OFF).mWillAutoCorrect)
    }

    @Test fun `a learned pair for a real word needs its context and respects never change correct words`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceModest)
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        repeat(3) { TypoMemory.confirm(latinIME, "mochte", "möchte", "ich", Settings.getValues()) }
        // "mochte" is a main dictionary word, its best-ranked occurrence comes from another source
        tapTypingSuggestions = suggestionResults(listOf(
            SuggestedWordInfo("mochte", "", 400000, KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION, Dictionary.DICTIONARY_USER_TYPED, 0, 0),
            suggestion("mochte", 300000),
            suggestion("möchte", 250000),
        ))
        fun after(previous: String) = suggest.getSuggestedWords(composer("mochte"), NgramContext(NgramContext.WordInfo(previous)),
            keyboard(), Settings.getValues().mSettingsValuesForSuggestion, true, 0, 0)
        assert(after("ich").mWillAutoCorrect)
        assertFalse(after("er").mWillAutoCorrect) // other context: the real word stays

        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, true) }
        assertFalse(after("ich").mWillAutoCorrect)
    }

    // fork, stage 48
    @Test fun `a known word never gets only another case automatically`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        // German verb and noun, the noun ranked first (dictionary or typing history)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Essen", 650000), suggestion("essen", 300000)))
        val essen = getSuggestedWords(false, "essen", CapsMode.OFF)
        assertFalse(essen.mWillAutoCorrect)
        assertTrue(essen.mSuggestedWordInfoList.any { it.mWord == "Essen" }) // still offered
        // a real typo is still corrected, also to a capitalized word
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Essen", 650000)))
        assert(getSuggestedWords(false, "Esen", CapsMode.OFF).mWillAutoCorrect)
        // an unknown lowercase form is not correctly spelled: "berlin" becomes "Berlin"
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Berlin", 650000)))
        assert(getSuggestedWords(false, "berlin", CapsMode.OFF).mWillAutoCorrect)
        // review M1: another active language knowing the lowercase form does not block it ("hand" -> "Hand")
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Hand", 650000), suggestion("hand", 300000, Locale.ENGLISH)))
        assert(getSuggestedWords(false, "hand", CapsMode.OFF).mWillAutoCorrect)
        // the same language does block it
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Hand", 650000), suggestion("hand", 300000)))
        assertFalse(getSuggestedWords(false, "hand", CapsMode.OFF).mWillAutoCorrect)

        // English: "may" stays, the whitelisted "i" -> "I" of the dictionary stays automatic
        currentTypingLocale = Locale.ENGLISH
        tapTypingSuggestions = suggestionResults(listOf(suggestion("May", 650000), suggestion("may", 300000)))
        assertFalse(getSuggestedWords(false, "may", CapsMode.OFF).mWillAutoCorrect)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("I", Int.MAX_VALUE), suggestion("i", 300000)))
        assert(getSuggestedWords(false, "i", CapsMode.OFF).mWillAutoCorrect)
    }

    private fun composer(word: String) = WordComposer().apply {
        StringUtils.toCodePointArray(word).forEach {
            val e = Event.createEventForCodePointFromAlreadyTypedText(it, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE)
            applyProcessedEvent(processEvent(e))
        }
        adviseCapitalizedModeBeforeFetchingSuggestions(CapsMode.OFF)
    }

    private fun keyboard() = Keyboard(KeyboardParams().apply {
        GRID_HEIGHT = 1; GRID_WIDTH = 1; mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
    })

    @Test fun `normal autocorrect works with manual caps modes`() {
        enableAutocorrect(confidenceAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 650000),
            suggestion("bit", 620000),
            suggestion("buy", 500000),
            suggestion("😢", 100000),
            suggestion("Butter", 80000),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "bur", CapsMode.MANUAL)
        assert(result.mWillAutoCorrect)
        assertEquals(listOf("bur", "But", "Bur", "Bit", "Buy", "😢", "Butter"), result.mSuggestedWordInfoList.map { it.mWord })

        // caps lock -> uppercase suggestions
        // fork, stage 91 (AdaptKey D-404, G-05): a word typed with caps lock stays as typed, the uppercase corrections are offered
        val result2 = getSuggestedWords(false, "bur", CapsMode.MANUAL_LOCKED)
        val words2 = result2.mSuggestedWordInfoList.map { it.mWord }
        // what is set is the typed word in capitals, never another word; the corrections stay in the strip
        assertEquals(listOf("bur", "BUR", "BUT", "BIT", "BUY", "😢", "BUTTER"), words2, "caps lock")

        // score too low will correct to capitalized typed word (except if using very aggressive threshold)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 6500),
            suggestion("bit", 6200),
            suggestion("buy", 5000),
            suggestion("😢", 1000),
            suggestion("Butter", 800),
        ))
        val result3 = getSuggestedWords(false, "bur", CapsMode.MANUAL)
        assert(result3.mWillAutoCorrect)
        assertEquals(listOf("bur", "Bur", "But", "Bit", "Buy", "😢", "Butter"), result3.mSuggestedWordInfoList.map { it.mWord })

        val result4 = getSuggestedWords(false, "bur", CapsMode.MANUAL_LOCKED)
        assert(result4.mWillAutoCorrect)
        assertEquals(listOf("bur", "BUR", "BUT", "BIT", "BUY", "😢", "BUTTER"), result4.mSuggestedWordInfoList.map { it.mWord })
    }

    // fork, stage 46: an own word of the memory (slang kept three times) is never corrected automatically
    @Test fun `own word of the memory stays as typed and the correction stays a suggestion`() {
        enableAutocorrect(confidenceVeryAggressive)
        fun krass(): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("kraft", 650000)))
            return getSuggestedWords(false, "krass", CapsMode.OFF)
        }
        assert(krass().mWillAutoCorrect) // upstream behaviour: replaced
        helium314.keyboard.agent.Memory.resetForTest()
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
            .getSharedPreferences(helium314.keyboard.agent.Memory.FILE, android.content.Context.MODE_PRIVATE)
            .edit { putString(helium314.keyboard.agent.Memory.OWN_WORDS, "v1\no;krass") }
        assert(krass().mWillAutoCorrect, { "only with the memory switched on" })
        latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY, true) }
        val kept = krass()
        assertFalse(kept.mWillAutoCorrect)
        assertTrue(kept.mSuggestedWordInfoList.any { it.mWord == "kraft" }) // still offered
        // also not by a learned typo pair
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        repeat(3) { TypoMemory.confirm(latinIME, "krass", "kraft", null, Settings.getValues()) }
        assertFalse(krass().mWillAutoCorrect)
        // removed on the page: corrected again
        assertTrue(helium314.keyboard.agent.Memory.removeOwnWord(latinIME, "krass"))
        assert(krass().mWillAutoCorrect)
        helium314.keyboard.agent.Memory.resetForTest()
    }

    // review of stage 46 (N2): the own word as a completion stays behind a real automatic correction
    @Test fun `own word completion never takes the place of the automatic correction`() {
        enableAutocorrect(confidenceVeryAggressive)
        helium314.keyboard.agent.Memory.resetForTest()
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
            .getSharedPreferences(helium314.keyboard.agent.Memory.FILE, android.content.Context.MODE_PRIVATE)
            .edit { putString(helium314.keyboard.agent.Memory.OWN_WORDS, "v1\no;krassomat") }
        latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY, true) }
        // the memory offers own words only in a text field (the settings of this test have none by default)
        latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale, InputAttributes(
            android.view.inputmethod.EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false, latinIME.packageName))
        tapTypingSuggestions = suggestionResults(listOf(suggestion("kraft", 650000)))
        val words = getSuggestedWords(false, "kras", CapsMode.OFF)
        assertTrue(words.mWillAutoCorrect)
        assertEquals("kraft", words.mSuggestedWordInfoList[SuggestedWords.INDEX_OF_AUTO_CORRECTION].mWord)
        val own = words.mSuggestedWordInfoList.indexOfFirst { it.mWord == "krassomat" }
        assertTrue(own > SuggestedWords.INDEX_OF_AUTO_CORRECTION, words.mSuggestedWordInfoList.map { it.mWord }.toString())
        assertTrue(words.mSuggestedWordInfoList[own].isKindOf(SuggestedWordInfo.KIND_COMPLETION))
        helium314.keyboard.agent.Memory.resetForTest()
    }

    // review N1 (Block 2): the slang rule recovers typos toward own words, it never replaces a word a dictionary knows
    @Test fun `learned slang typo rule leaves known words alone`() {
        enableAutocorrect(confidenceVeryAggressive)
        helium314.keyboard.agent.Memory.resetForTest()
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
            .getSharedPreferences(helium314.keyboard.agent.Memory.FILE, android.content.Context.MODE_PRIVATE)
            .edit { putString(helium314.keyboard.agent.Memory.OWN_WORDS, "v1\no;nen\no;digga") }
        latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY, true) }
        // the memory gives its words only in a text field (the settings of this test have none by default)
        latinIME.mSettings.loadSettings(latinIME, latinIME.mSettings.current.mLocale, InputAttributes(
            android.view.inputmethod.EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false, latinIME.packageName))
        try {
            // control: an unknown word one edit from an own word is recovered
            tapTypingSuggestions = suggestionResults(emptyList())
            assertEquals("digga", getSuggestedWords(false, "diggaa", CapsMode.OFF).correction())
            // a word of the main dictionary in the results stays as typed
            tapTypingSuggestions = suggestionResults(listOf(suggestion("nein", 1500000)))
            assertNull(getSuggestedWords(false, "nein", CapsMode.OFF).correction(), "word in the results")
            // also when the engine did not list it, but an active main dictionary knows it
            tapTypingSuggestions = suggestionResults(emptyList())
            mainLocalesKnowingWord = mapOf("nein" to listOf(currentTypingLocale))
            assertNull(getSuggestedWords(false, "nein", CapsMode.OFF).correction(), "word of a main dictionary")
            assertNull(getSuggestedWords(false, "Nein", CapsMode.OFF).correction(), "capitalised at the start")
        } finally {
            helium314.keyboard.agent.Memory.resetForTest()
        }
    }

    // fork, stage 51: the "fur" rule of 20a/49 holds until the owner kept "fur" in German as a word of
    // another language; then it stays, only in German, and a remembered word is offered, never the correction
    @Test fun `stage 51 English fur becomes für until the owner kept it in German`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        fun inLanguage(locale: Locale) = latinIME.mSettings.loadSettings(latinIME, locale, InputAttributes(
            android.view.inputmethod.EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false, latinIME.packageName))
        inLanguage(Locale.GERMAN)
        fun fur(): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("für", 650000, Locale.GERMAN), suggestion("fur", 300000, Locale.ENGLISH)))
            return getSuggestedWords(false, "fur", CapsMode.OFF)
        }
        assert(fur().mWillAutoCorrect)
        val foreign = helium314.keyboard.agent.ForeignWords
        try {
            helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME).getSharedPreferences(foreign.FILE, android.content.Context.MODE_PRIVATE)
                .edit { putString("data", """{"candidates":[],"remembered":[{"lang":"de","word":"fur","from":"en","seen":1},""" +
                    """{"lang":"de","word":"gracias","from":"es","seen":2}]}""") }
            foreign.resetForTest()
            val kept = fur()
            assertFalse(kept.mWillAutoCorrect)
            assertTrue(kept.mSuggestedWordInfoList.any { it.mWord == "für" }) // still offered
            // a remembered word is offered behind the automatic correction, never in its place
            tapTypingSuggestions = suggestionResults(listOf(suggestion("Grab", 650000, Locale.GERMAN)))
            val words = getSuggestedWords(false, "gra", CapsMode.OFF)
            assertTrue(words.mWillAutoCorrect)
            assertEquals("Grab", words.mSuggestedWordInfoList[SuggestedWords.INDEX_OF_AUTO_CORRECTION].mWord)
            val offered = words.mSuggestedWordInfoList.indexOfFirst { it.mWord == "gracias" }
            assertTrue(offered > SuggestedWords.INDEX_OF_AUTO_CORRECTION, words.mSuggestedWordInfoList.map { it.mWord }.toString())
            // only in German
            inLanguage(Locale.forLanguageTag("es"))
            assert(fur().mWillAutoCorrect)
            // and only with "Personalisierte Vorschläge"
            inLanguage(Locale.GERMAN)
            assertFalse(fur().mWillAutoCorrect)
            latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
            inLanguage(Locale.GERMAN)
            assert(fur().mWillAutoCorrect)
        } finally {
            foreign.clear(latinIME)
        }
    }

    // fork, stage 60: the language of the sentence so far (owner report 2026-11-16: English is turned into German)
    @Test fun `stage 60 a typed word of another language stays when the sentence so far is of that language`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        val de = listOf(Locale.GERMAN)
        val en = listOf(Locale.ENGLISH)
        mainLocalesKnowingWord = mapOf("the" to en, "cat" to en, "soft" to en, "gib" to de, "mir" to de, "in" to de + en, "xyz" to emptyList(), "fur" to en)
        fun fur(vararg previous: String): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("für", 650000, Locale.GERMAN), suggestion("fur", 300000, Locale.ENGLISH)))
            val words = previous.map { if (it == "<S>") NgramContext.WordInfo.BEGINNING_OF_SENTENCE_WORD_INFO else NgramContext.WordInfo(it) }
            return getSuggestedWords(false, "fur", CapsMode.OFF, if (words.isEmpty()) NgramContext.EMPTY_PREV_WORDS_INFO else NgramContext(*words.toTypedArray()))
        }
        // English only: stays, the German word is still offered
        val english = fur("soft", "cat", "the")
        assertFalse(english.mWillAutoCorrect)
        assertTrue(english.mSuggestedWordInfoList.any { it.mWord == "für" })
        assertFalse(fur("cat").mWillAutoCorrect)
        assertFalse(fur("Soft", "<S>").mWillAutoCorrect) // capital of the sentence start, the start itself is no word
        assertFalse(fur("in", "cat").mWillAutoCorrect) // a neutral word and an English one
        assertFalse(fur("xyz", "cat").mWillAutoCorrect) // unknown words are neutral
        // no evidence: the old rule
        assert(fur().mWillAutoCorrect)
        assert(fur("<S>").mWillAutoCorrect)
        assert(fur("in").mWillAutoCorrect)
        assert(fur("in", "xyz").mWillAutoCorrect)
        assert(fur("xyz", "<S>").mWillAutoCorrect)
        // a German word anywhere in the sentence: the old rule
        assert(fur("gib").mWillAutoCorrect)
        assert(fur("cat", "gib").mWillAutoCorrect)
        assert(fur("gib", "cat", "the").mWillAutoCorrect)
        // only the three previous words count
        mainLocalesKnowingWord += mapOf("a" to listOf(Locale.GERMAN, Locale.ENGLISH))
        assert(fur("a", "a", "a", "cat").mWillAutoCorrect)
        // a new sentence: the English one before does not count
        assert(fur("<S>", "cat").mWillAutoCorrect)
        // a typed word both main dictionaries know is not a case of this rule
        mainLocalesKnowingWord += mapOf("fur" to de + en)
        assert(fur("cat").mWillAutoCorrect)
        // the gate asks the dictionaries, not the first occurrence in the results (a history entry of either group)
        mainLocalesKnowingWord += mapOf("fur" to en)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("für", 650000, Locale.GERMAN),
            SuggestedWordInfo("fur", "", 300000, SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION, Dictionary.DICTIONARY_USER_TYPED, 0, 0)))
        assertFalse(getSuggestedWords(false, "fur", CapsMode.OFF, NgramContext(NgramContext.WordInfo("cat"))).mWillAutoCorrect)
    }

    // second round: the cases that leave the rule out
    @Test fun `stage 60 the gate`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        val de = listOf(Locale.GERMAN)
        val en = listOf(Locale.ENGLISH)
        mainLocalesKnowingWord = mapOf("cat" to en)
        fun fur(first: SuggestedWordInfo = suggestion("für", 650000, Locale.GERMAN)): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(first, suggestion("fur", 300000, Locale.ENGLISH)))
            return getSuggestedWords(false, "fur", CapsMode.OFF, NgramContext(NgramContext.WordInfo("cat")))
        }
        mainLocalesKnowingWord += mapOf("fur" to en)
        assertFalse(fur().mWillAutoCorrect) // control: English word in an English sentence
        mainLocalesKnowingWord += mapOf("fur" to de) // known only to the correction's language
        assert(fur().mWillAutoCorrect)
        mainLocalesKnowingWord += mapOf("fur" to emptyList()) // known to no main dictionary (a real typo)
        assert(fur().mWillAutoCorrect)
        mainLocalesKnowingWord += mapOf("fur" to en)
        // a correction without a locale (memory, foreign words, emoji) stays outside the rule
        val phony = SuggestedWordInfo("für", "", 650000, SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION,
            Dictionary.DICTIONARY_USER_TYPED, 0, 0)
        assert(fur(phony).mWillAutoCorrect)
        // three languages: a word known to English and Spanish is evidence for an English typed word, one known to Spanish alone is not
        val es = listOf(Locale("es"))
        mainLocalesKnowingWord += mapOf("both" to en + es, "gracias" to es, "dewort" to de + es)
        fun after(previous: String): Boolean {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("für", 650000, Locale.GERMAN), suggestion("fur", 300000, Locale.ENGLISH)))
            return getSuggestedWords(false, "fur", CapsMode.OFF, NgramContext(NgramContext.WordInfo(previous))).mWillAutoCorrect
        }
        assertFalse(after("both"))
        assert(after("gracias"))
        assert(after("dewort")) // known to German (and Spanish): the German side
    }

    @Test fun `stage 71 an informal word stays as typed`() {
        enableAutocorrect(confidenceVeryAggressive)
        fun typed(word: String, correction: String, locale: Locale): SuggestedWords {
            currentTypingLocale = locale
            tapTypingSuggestions = suggestionResults(listOf(suggestion(correction, 650000, locale), suggestion(word, 300000, locale)))
            return getSuggestedWords(false, word, CapsMode.OFF, NgramContext(NgramContext.WordInfo("das")))
        }
        // control: a typo of the same word is still corrected
        assertTrue(typed("gecovrt", "gecovert", Locale.GERMAN).mWillAutoCorrect, "control: a typo is corrected")
        // the word itself (slang of the list) stays, the engine's suggestion stays a suggestion
        val kept = typed("gecovert", "gecoverte", Locale.GERMAN)
        assertFalse(kept.mWillAutoCorrect, "listed word")
        assertTrue((0 until kept.size()).any { kept.getWord(it) == "gecoverte" }, "the suggestion stays in the strip")
        assertFalse(typed("Lowkey", "Lockey", Locale.ENGLISH).mWillAutoCorrect, "listed English word")
        // stretched letters are emphasis
        assertFalse(typed("neeee", "neue", Locale.GERMAN).mWillAutoCorrect, "stretched letters")
        // quotes around the word do not matter
        assertFalse(typed("'lowkey'", "'lockey'", Locale.ENGLISH).mWillAutoCorrect, "quoted word")
        // the list stops other words, not the owner's wishes: a correction that only changes the case is stage 48's business ...
        currentTypingLocale = Locale.GERMAN
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Lowkey", 650000, Locale.GERMAN)))
        assertTrue(getSuggestedWords(false, "lowkey", CapsMode.OFF, NgramContext(NgramContext.WordInfo("das"))).mWillAutoCorrect, "case only")
        // ... and so is the expansion of a personal shortcut (control first: the same shortcut for a word that is not on the list)
        fun shortcut(word: String): Boolean {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("ziemlich", 700000, Locale.GERMAN, true)))
            return getSuggestedWords(false, word, CapsMode.OFF, NgramContext(NgramContext.WordInfo("das"))).mWillAutoCorrect
        }
        assertTrue(shortcut("xlkq"), "control: a shortcut is expanded")
        assertTrue(shortcut("nich"), "a listed word that is a personal shortcut is expanded")
        // (that the list covers German and English typing only is tested in InformalWordsTest and InformalWordsStoreTest:
        // this harness keeps the keyboard's own language fixed)
    }

    @Test fun `stage 60 Spanish as second language`() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        mainLocalesKnowingWord = mapOf("gracias" to listOf(Locale("es")), "danke" to listOf(Locale.GERMAN), "hola" to listOf(Locale("es")))
        fun hola(previous: String): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("hold", 650000, Locale.GERMAN), suggestion("hola", 300000, Locale("es"))))
            return getSuggestedWords(false, "hola", CapsMode.OFF, NgramContext(NgramContext.WordInfo(previous)))
        }
        assertFalse(hola("gracias").mWillAutoCorrect)
        assert(hola("danke").mWillAutoCorrect)
    }

    // review of stage 51 (N5): results of another main language (a language command switched the settings,
    // the dictionaries follow later) tell nothing about the keyboard language: the word counts as known
    @Test fun `stage 51 review results of another main language never make a word of another language`() {
        enableAutocorrect(confidenceVeryAggressive)
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true) }
        latinIME.mSettings.loadSettings(latinIME, Locale.GERMAN, InputAttributes(
            android.view.inputmethod.EditorInfo().apply { inputType = android.text.InputType.TYPE_CLASS_TEXT }, false, latinIME.packageName))
        val foreign = helium314.keyboard.agent.ForeignWords
        val worker = foreign.worker
        var checks = 0
        foreign.worker = java.util.concurrent.Executor { checks++ } // only counted
        fun committed(): Int {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("gracias", 1500000, Locale.forLanguageTag("es"))))
            getSuggestedWords(false, "gracias", CapsMode.OFF)
            val before = checks
            foreign.onWordCommitted(latinIME, Settings.getValues(), android.view.inputmethod.EditorInfo().apply {
                inputType = android.text.InputType.TYPE_CLASS_TEXT; packageName = latinIME.packageName }, "gracias", "gracias", { "gracias" }, 7)
            return checks - before
        }
        try {
            foreign.clear(latinIME)
            currentTypingLocale = Locale.ENGLISH // the facilitator is still on English, the keyboard on German
            assertEquals(0, committed()) // before: checked as a word German does not know
            currentTypingLocale = Locale.GERMAN
            assertEquals(1, committed())
        } finally {
            foreign.worker = worker
            foreign.clear(latinIME)
        }
    }

    // review of stage 46 (M1): a remembered abbreviation is never corrected (nor expanded) automatically
    @Test fun `remembered abbreviation stays as typed`() {
        enableAutocorrect(confidenceVeryAggressive)
        fun mfg(): SuggestedWords {
            tapTypingSuggestions = suggestionResults(listOf(suggestion("mag", 650000)))
            return getSuggestedWords(false, "mfg", CapsMode.OFF)
        }
        assert(mfg().mWillAutoCorrect) // upstream behaviour: replaced
        helium314.keyboard.agent.Memory.resetForTest()
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
            .getSharedPreferences(helium314.keyboard.agent.Memory.FILE, android.content.Context.MODE_PRIVATE)
            .edit { putString(helium314.keyboard.agent.Memory.SHORTCUTS, "v1\n2;CREATED;mfg;mit freundlichen Grüßen") }
        latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY, true) }
        val kept = mfg()
        assertFalse(kept.mWillAutoCorrect)
        assertTrue(kept.mSuggestedWordInfoList.none { it.mWord.contains(' ') }, "no expansion in the strip of the engine")
        helium314.keyboard.agent.Memory.resetForTest()
    }

    @Test fun contextualAutocorrectKeepsTheFiniteFormAndSelectsTheFormThatFits() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        val context = NgramContext(NgramContext.WordInfo("nachträglich"), NgramContext.WordInfo("ich"), NgramContext.WordInfo("dass"))

        tapTypingSuggestions = suggestionResults(listOf(suggestion("korrigieren", 850000)))
        val valid = getSuggestedWords(false, "korrigiere", CapsMode.OFF, context) { error("No editor read needed") }
        assertFalse(valid.mWillAutoCorrect)
        assertTrue(valid.mSuggestedWordInfoList.any { it.mWord == "korrigieren" })

        tapTypingSuggestions = suggestionResults(listOf(suggestion("korrigieren", 850000), suggestion("korrigiere", 800000)))
        val typo = getSuggestedWords(false, "korrigeire", CapsMode.OFF, context) { "" }
        assertTrue(typo.mWillAutoCorrect)
        assertEquals("korrigiere", typo.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION))

        tapTypingSuggestions = suggestionResults(listOf(suggestion("korrigiere", 850000), suggestion("korrigieren", 800000)))
        val beforeModal = getSuggestedWords(false, "korrigeiren", CapsMode.OFF, context) { " muss." }
        assertTrue(beforeModal.mWillAutoCorrect)
        assertEquals("korrigieren", beforeModal.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION))
    }

    @Test fun contextualAutocorrectUsesOtherVerbEndingsAndCanBeSwitchedOff() {
        currentTypingLocale = Locale.GERMAN
        enableAutocorrect(confidenceVeryAggressive)
        val context = NgramContext(NgramContext.WordInfo("heute"), NgramContext.WordInfo("du"))
        tapTypingSuggestions = suggestionResults(listOf(suggestion("arbeiten", 850000), suggestion("arbeitest", 800000)))
        val contextual = getSuggestedWords(false, "arbeietst", CapsMode.OFF, context) { "" }
        assertTrue(contextual.mWillAutoCorrect)
        assertEquals("arbeitest", contextual.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION))

        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT, false) }
        try {
            val legacy = getSuggestedWords(false, "arbeietst", CapsMode.OFF, context) { error("Setting is disabled") }
            assertTrue(legacy.mWillAutoCorrect)
            assertEquals("arbeiten", legacy.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION))
        } finally {
            latinIME.prefs().edit { remove(AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT) }
        }
    }

    // fork, stage 75: "idr" -> "dir". The native dictionary cannot run here: the frequencies are those of the real main
    // dictionaries, the engine's results are fixed.
    private val deFrequencies = mapOf("dir" to 108, "mir" to 125, "dich" to 112, "die" to 211, "und" to 213, "nicht" to 183,
        "sie" to 184, "sei" to 154, "bei" to 186, "ich" to 139, "ebd" to 101)
    private val enFrequencies = mapOf("the" to 222, "and" to 212, "for" to 196, "you" to 171, "are" to 186, "hub" to 119, "sub" to 131)
    private val andNgram get() = NgramContext(NgramContext.WordInfo("und"))

    private fun swapped(typed: String, locale: Locale = Locale.GERMAN, caps: CapsMode = CapsMode.OFF,
                        engine: List<SuggestedWordInfo> = emptyList(), known: Map<String, List<Locale>> = emptyMap(),
                        confidence: Float = confidenceVeryAggressive): SuggestedWords {
        currentTypingLocale = locale
        enableAutocorrect(confidence)
        mainFrequencyOfWord = mapOf("de" to deFrequencies, "en" to enFrequencies)
        mainLocalesKnowingWord = known
        tapTypingSuggestions = suggestionResults(engine)
        return getSuggestedWords(false, typed, caps, andNgram)
    }

    private fun knownTo(vararg words: String, locale: Locale = Locale.GERMAN) = words.associateWith { listOf(locale) }

    private fun SuggestedWords.correction(): String? =
        if (mWillAutoCorrect) getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION) else null

    @Test fun `stage 75 a swapped pair of letters in a very common word is corrected`() {
        // the finding: the strip showed IDE, ist, die, never dir
        val engine = listOf(suggestion("IDE", 300000, Locale.GERMAN), suggestion("ist", 280000, Locale.GERMAN), suggestion("die", 250000, Locale.GERMAN))
        assertEquals("dir", swapped("idr", engine = engine).correction())
        assertEquals("dir", swapped("idr").correction(), "also when the engine offered nothing")
        assertEquals("die", swapped("dei").correction())
        assertEquals("nicht", swapped("nciht").correction())
        assertEquals("mir", swapped("mri").correction())
        // the normal path is not broken: the engine's own hit for "udn" is the same word
        assertEquals("und", swapped("udn", engine = listOf(suggestion("und", 650000, Locale.GERMAN))).correction())
        assertEquals("und", swapped("udn").correction())
        assertEquals("the", swapped("teh", Locale.ENGLISH).correction())
        // the typed word stays selectable
        assertTrue(swapped("idr").mSuggestedWordInfoList.any { it.mWord == "idr" })
    }

    @Test fun `stage 75 capitalisation follows the typed word, a capital inside the word stops the rule`() {
        assertEquals("Dir", swapped("Idr", caps = CapsMode.MANUAL).correction())
        assertEquals("dir", swapped("idr", caps = CapsMode.OFF).correction())
        // a capital after the first letter: unchanged
        assertNull(swapped("idR", caps = CapsMode.OFF).correction())
        assertNull(swapped("IDR", caps = CapsMode.MANUAL_LOCKED).correction())
        assertNull(swapped("BSi", caps = CapsMode.OFF).correction())
    }

    @Test fun `stage 75 a valid word, an ambiguity and an uncommon candidate change nothing`() {
        assertEquals("dir", swapped("idr").correction()) // control
        // both words exist: "sie" is never turned into "sei" nor the other way round (also with a better engine hit)
        assertNull(swapped("sie", known = knownTo("sie", "sei"), engine = listOf(suggestion("sie", 1500000, Locale.GERMAN))).correction())
        assertNull(swapped("sei", known = knownTo("sie", "sei"), engine = listOf(suggestion("sei", 1500000, Locale.GERMAN))).correction())
        assertNull(swapped("bei", known = knownTo("bei")).correction())
        // a typed word that only the personal dictionary knows
        val personal = SuggestedWordInfo("idr", "", 200000, KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION,
            Dictionary.PhonyDictionary(Dictionary.TYPE_USER), 0, 0)
        assertNull(swapped("idr", engine = listOf(personal)).correction())
        // two qualifying swaps: "ide" can become "die" and "ied"
        assertEquals("die", swapped("ide").correction(), "control: one swap qualifies")
        mainFrequencyOfWord = mapOf("de" to mapOf("die" to 211, "ied" to 150))
        assertNull(getSuggestedWords(false, "ide", CapsMode.OFF, andNgram).correction())
        // the candidate is a word, but not a very common one
        mainFrequencyOfWord = mapOf("de" to mapOf("dir" to 60))
        assertNull(getSuggestedWords(false, "idr", CapsMode.OFF, andNgram).correction())
        // the candidate cannot be judged
        mainFrequencyOfWord = emptyMap()
        assertNull(getSuggestedWords(false, "idr", CapsMode.OFF, andNgram).correction())
    }

    // the reviewer's finding: a noun that exists only capitalised is unknown in lower case, so "ort" became "rot"
    @Test fun `stage 75 a word that exists only capitalised stays as typed`() {
        // frequencies of the swaps are taken as very common here (the real ones differ); only the typed word is under test
        val common = mapOf("rot" to 150, "erst" to 150, "bis" to 150, "eher" to 150)
        fun typed(word: String, known: Map<String, List<Locale>> = emptyMap(), engine: List<SuggestedWordInfo> = emptyList()): String? {
            swapped(word, known = known, engine = engine)
            mainFrequencyOfWord = mapOf("de" to deFrequencies + common)
            return getSuggestedWords(false, word, CapsMode.OFF, andNgram).correction()
        }
        // control: unknown, the swap is common
        assertEquals("rot", typed("ort"))
        // the engine's first suggestion is the capitalised word
        // (the engine's own case correction "Ort" may stay, the swap "rot" must not appear)
        for ((word, capital) in listOf("ort" to "Ort", "rest" to "Rest", "bsi" to "BSI")) {
            val c = typed(word, engine = listOf(suggestion(capital, 600000, Locale.GERMAN)))
            assertTrue(c == null || c == capital, "$word -> $c")
        }
        // the dictionary knows the capitalised or upper case form, the engine says nothing
        assertNull(typed("ort", known = knownTo("Ort")))
        assertNull(typed("rest", known = knownTo("Rest")))
        assertNull(typed("bsi", known = knownTo("BSI")))
        assertNull(typed("ehre", known = knownTo("Ehre")))
        // only a main-dictionary result knows it (the engine's first suggestion is something else)
        assertNotEquals("rot", typed("ort", engine = listOf(suggestion("ost", 300000, Locale.GERMAN), suggestion("Ort", 200000, Locale.GERMAN))))
    }

    @Test fun `stage 75 the engine's own correction wins, the same word is fine`() {
        val engine = listOf(suggestion("dich", 700000, Locale.GERMAN))
        // the engine corrects "idr" to another word than the swap: the engine's wins
        assertEquals("dich", swapped("idr", engine = engine).correction())
        // the engine corrects to the swap itself
        assertEquals("dir", swapped("idr", engine = listOf(suggestion("dir", 700000, Locale.GERMAN))).correction())
        // and a case-only change of the typed word is not replaced by the swap
        mainFrequencyOfWord = mapOf("de" to deFrequencies + mapOf("rot" to 150))
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Ort", 700000, Locale.GERMAN)))
        val c = getSuggestedWords(false, "ort", CapsMode.OFF, andNgram).correction()
        assertTrue(c == null || c == "Ort", "ort -> $c")
    }

    @Test fun `stage 75 only the keyboard language is judged, a word of any active language stays`() {
        val titel = knownTo("Titel", locale = Locale.GERMAN)
        val title = mapOf("en" to mapOf("title" to 200, "foot" to 200))
        // German keyboard, "titel" is a German word, "title" an English one: stays
        mainFrequencyOfWord = title
        assertNull(swapped("titel", known = titel).correction())
        // "tilte" is unknown, its only swap is the English "title": not corrected on the German keyboard
        swapped("tilte")
        mainFrequencyOfWord = title + ("de" to deFrequencies)
        assertNull(getSuggestedWords(false, "tilte", CapsMode.OFF, andNgram).correction())
        // the same word in the English keyboard language is corrected
        currentTypingLocale = Locale.ENGLISH
        assertEquals("title", getSuggestedWords(false, "tilte", CapsMode.OFF, andNgram).correction())
        // the German swap on the German keyboard still works, "teh" on the English one
        assertEquals("dir", swapped("idr").correction())
        assertEquals("the", swapped("teh", Locale.ENGLISH).correction())
        // a word known to another active language is never changed ("the" typed on the German keyboard: swap "teh" is no word anyway)
        assertNull(swapped("sie", known = knownTo("sie", locale = Locale.ENGLISH)).correction())
    }

    @Test fun `stage 75 thresholds per language`() {
        // German 105: dir 108 in, ebd 101 out
        assertEquals("dir", swapped("idr").correction())
        assertNull(swapped("deb").correction(), "ebd 101 is below 105")
        // English 150: "the" 222 in, "hub" 119 and "sub" 131 out
        assertEquals("the", swapped("teh", Locale.ENGLISH).correction())
        assertNull(swapped("uhb", Locale.ENGLISH).correction())
        assertNull(swapped("usb", Locale.ENGLISH).correction())
        assertEquals("you", swapped("yuo", Locale.ENGLISH).correction())
        // another language: 130
        assertEquals(130, SwappedLetters.minFrequency("fr"))
        mainFrequencyOfWord = mapOf("fr" to mapOf("les" to 129, "des" to 130))
        currentTypingLocale = Locale.FRENCH
        assertNull(getSuggestedWords(false, "lse", CapsMode.OFF, andNgram).correction())
        assertEquals("des", getSuggestedWords(false, "dse", CapsMode.OFF, andNgram).correction())
    }

    @Test fun `stage 75 only words of three to five letters, only letters, and no lookup for the others`() {
        assertEquals("dir", swapped("idr").correction()) // control
        mainFrequencyOfWord = mapOf("de" to deFrequencies + mapOf("di" to 200, "nicths" to 200, "-ir" to 200, "d'r" to 200, "ird" to 200))
        mainLookups = 0
        for (word in listOf("id", "nciths", "i-r", "id'", "xidr1")) {
            assertNull(getSuggestedWords(false, word, CapsMode.OFF, andNgram).correction(), word)
        }
        assertEquals(0, mainLookups, "the rule asks no dictionary for a word it cannot change")
    }

    @Test fun `stage 75 slang and own words stay as typed`() {
        // "alde" is on the list of informal words; its swap "lade" (real frequency 52) is made very common here on
        // purpose, so that only the protection of the listed word can keep it
        swapped("alde")
        mainFrequencyOfWord = mapOf("de" to deFrequencies + mapOf("lade" to 150))
        assertNull(getSuggestedWords(false, "alde", CapsMode.OFF, andNgram).correction(), "listed slang word")
        mainFrequencyOfWord = mapOf("de" to deFrequencies + mapOf("lade" to 52))
        assertNull(getSuggestedWords(false, "alde", CapsMode.OFF, andNgram).correction(), "and with the real frequency")
        // an own word of the memory (here a remembered abbreviation)
        latinIME.prefs().edit { putBoolean(AgentPreferences.MEMORY, true) }
        helium314.keyboard.agent.Memory.resetForTest()
        helium314.keyboard.agent.AgentStorageContexts.keyboard(latinIME)
            .getSharedPreferences(helium314.keyboard.agent.Memory.FILE, android.content.Context.MODE_PRIVATE)
            .edit { putString(helium314.keyboard.agent.Memory.SHORTCUTS, "v1\n2;CREATED;idr;ich denke richtig") }
        try {
            assertNull(swapped("idr").correction(), "an own word of the memory")
        } finally {
            helium314.keyboard.agent.Memory.resetForTest()
        }
    }

    @Test fun `stage 75 the switch, autocorrect off, the gentlest strength, gestures and a learned pair`() {
        assertEquals("dir", swapped("idr").correction()) // control
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_SWAPPED_LETTERS, false) }
        assertNull(swapped("idr").correction(), "switched off")
        latinIME.prefs().edit { remove(AgentPreferences.AUTOCORRECT_SWAPPED_LETTERS) }
        assertEquals("dir", swapped("idr").correction(), "default is on")
        // the rule is deterministic and narrow: it fires at the gentlest strength too
        assertEquals("dir", swapped("idr", confidence = confidenceModest).correction(), "gentlest strength")

        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        assertNull(getSuggestedWords(false, "idr", CapsMode.OFF, andNgram).correction(), "autocorrect off")
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, true) }

        // glide typing has its own path and never gets the rule
        assertFalse(getSuggestedWords(true, "idr", CapsMode.OFF).mSuggestedWordInfoList.any { it.mWord == "dir" })

        // a learned typo pair for the same typed word wins
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true) }
        repeat(3) { TypoMemory.confirm(latinIME, "idr", "ihr", null, Settings.getValues()) }
        assertEquals("ihr", swapped("idr").correction())
    }

    @Test fun `stage 75 the correction can be reverted and is not applied again once rejected`() {
        val words = swapped("idr")
        assertEquals("dir", words.correction())
        // the first suggestion after the typed word is the automatic correction (what InputLogic takes)
        assertEquals("dir", words.getInfo(SuggestedWords.INDEX_OF_AUTO_CORRECTION).mWord)
        // with remembering on, a rejected pair is not applied again anywhere, "dir" stays a suggestion
        latinIME.prefs().edit { putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true) }
        RejectedCorrections.remember(latinIME, "idr", "dir", Settings.getValues())
        val again = swapped("idr", engine = listOf(suggestion("dir", 300000, Locale.GERMAN)))
        assertNull(again.correction())
        assertTrue(again.mSuggestedWordInfoList.any { it.mWord == "dir" })
    }

    private fun getSuggestedWords(gesture: Boolean, typedWord: String, capsMode: CapsMode,
                                  ngramContext: NgramContext = NgramContext.EMPTY_PREV_WORDS_INFO,
                                  followingText: () -> CharSequence? = { null }): SuggestedWords {
        val wc = WordComposer()
        if (gesture) wc.setBatchInputPointers(InputPointers(1))
        if (typedWord.isNotEmpty()) {
            StringUtils.toCodePointArray(typedWord).forEach {
                val e = Event.createEventForCodePointFromAlreadyTypedText(it, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE)
                wc.applyProcessedEvent(wc.processEvent(e))
            }
        }
        // we ignore the special treatment of CapsMode.AUTO here (depends on settings, input type, and text before cursor)
        if (gesture)
            wc.setCapitalizedModeAtStartComposingTime(capsMode) // done in inputlogic when entering batch mode
        wc.adviseCapitalizedModeBeforeFetchingSuggestions(capsMode) // done in inputLogic before getSuggestedWords

        val params = KeyboardParams()
        val elementId = when (capsMode) {
            CapsMode.MANUAL_LOCKED -> KeyboardElement.ALPHABET_SHIFT_LOCKED
            CapsMode.MANUAL -> KeyboardElement.ALPHABET_MANUAL_SHIFTED
            CapsMode.AUTO -> KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED
            else -> KeyboardElement.ALPHABET // off
        }
        params.GRID_HEIGHT = 1
        params.GRID_WIDTH = 1
        params.mId = KeyboardLayoutSet.getFakeKeyboardId(elementId)

        suggest.clearNextWordSuggestionsCache()
        return suggest.getSuggestedWords(
            wc, ngramContext, Keyboard(params), Settings.getValues().mSettingsValuesForSuggestion,
            Settings.getValues().mAutoCorrectEnabled, 0, 0, followingText
        )
    }

    private fun enableAutocorrect(autoCorrectThreshold: Float) {
        latinIME.prefs().edit {
            putBoolean(Settings.PREF_AUTO_CORRECTION, true)
            putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, autoCorrectThreshold)
            putBoolean(Settings.PREF_MORE_AUTO_CORRECTION, true)
        }
        suggest.setAutoCorrectionThreshold(Settings.getValues().mAutoCorrectionThreshold)
    }

    private fun shouldBeAutoCorrected(word: String, // typed word
                              suggestions: List<SuggestedWordInfo>, // suggestions ordered by score, including suggestion for typed word if in dictionary
                              firstSuggestionForEmpty: SuggestedWordInfo?, // first suggestion if typed word would be empty (null if none)
                              typedWordSuggestionForEmpty: SuggestedWordInfo?, // suggestion for actually typed word if typed word would be empty (null if none)
                              typingLocale: Locale, // used for checking whether suggestion locale is the same, relevant e.g. for English i -> I shortcut, but we want Polish i
                              autoCorrectThreshold: Float
    ): List<Boolean> {
        enableAutocorrect(autoCorrectThreshold)
        currentTypingLocale = typingLocale
        val suggestionsContainer = ArrayList<SuggestedWordInfo>().apply { addAll(suggestions) }
        val suggestionResults = SuggestionResults(suggestions.size, false, false)
        suggestions.forEach { suggestionResults.add(it) }

        // store the original SuggestedWordInfo for typed word, as it will be removed
        // we may want to re-add it in case auto-correction happens, so that the original word can at least be selected
        val typedWordFirstOccurrenceWordInfo: SuggestedWordInfo? = suggestionsContainer.firstOrNull { it.mWord == word }

        val firstOccurrenceOfTypedWordInSuggestions =
            SuggestedWordInfo.removeDupsAndTypedWord(word, suggestionsContainer)

        return suggest.shouldBeAutoCorrected(
            StringUtils.getTrailingSingleQuotesCount(word),
            word,
            suggestionsContainer.firstOrNull(), // todo: get from suggestions? mostly it's just removing the typed word, right?
            { firstSuggestionForEmpty to typedWordSuggestionForEmpty },
            true, // doesn't make sense otherwise
            WordComposer.getComposerForTest(false),
            suggestionResults,
            firstOccurrenceOfTypedWordInSuggestions,
            typedWordFirstOccurrenceWordInfo
        ).toList()
    }
}

private var currentTypingLocale = Locale.ENGLISH
private var tapTypingSuggestions = suggestionResults(emptyList())
private var glideTypingSuggestions = suggestionResults(emptyList())
private var nextWordSuggestions = suggestionResults(emptyList())
/** Stage 60: the languages whose main dictionary knows a (lower case) word, for the previous words of a sentence. */
private var mainLocalesKnowingWord = emptyMap<String, List<Locale>>()
/** Stage 75: per language code, the main-dictionary frequency (0..255) of a lower case word; unknown words give no frequency. */
private var mainFrequencyOfWord = emptyMap<String, Map<String, Int>>()
/** Stage 75: how many main-dictionary lookups (known languages, frequency) the shadow answered. */
private var mainLookups = 0

fun suggestion(word: String, score: Int, locale: Locale = currentTypingLocale, shortcut: Boolean = false) =
    SuggestedWordInfo(
        word,
        "", // irrelevant

        // typically IntMax for whitelisted, 1.5M for exact match, 600k for close match
        // when previous word context is empty, scores are usually 200+ if word is known and somewhat often used, 0 if unknown
        score,
        if (score == Int.MAX_VALUE) KIND_WHITELIST
            else if (shortcut) KIND_SHORTCUT // whitelist & shortcut only counts a whitelist
            else KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION, // shortcuts seem to never have this flag
        TestDict(locale),
        0, // irrelevant
        0 // irrelevant?
    )

fun suggestionResults(suggestions: List<SuggestedWordInfo>, isBeginningOfSentence: Boolean = false) =
    SuggestionResults(18, isBeginningOfSentence, false).apply { addAll(suggestions) }

@Implements(DictionaryFacilitatorImpl::class)
class ShadowFacilitator {
    @Implementation
    fun getCurrentLocale(): Locale = currentTypingLocale
    @Implementation
    fun getMainLocale(): Locale = currentTypingLocale
    @Implementation
    fun hasAtLeastOneInitializedMainDictionary() = true // otherwise no autocorrect
    @Implementation
    // like production: the word as written or in lower case, nothing else (a word that exists only capitalised is not known in lower case)
    fun mainLocalesKnowing(word: String): List<Locale> {
        mainLookups++
        return (mainLocalesKnowingWord[word] ?: mainLocalesKnowingWord[word.lowercase()]).orEmpty()
    }
    @Implementation
    fun mainFrequency(word: String, language: String): Int {
        mainLookups++
        return mainFrequencyOfWord[language]?.get(word) ?: Dictionary.NOT_A_PROBABILITY
    }
    @Implementation
    // what is relevant for facilitator?
    // only detecting whether we want next word suggestions (typed word empty and not batch mode)
    fun getSuggestionResults(composedData: ComposedData, ngramContext: NgramContext, keyboard: Keyboard,
                             settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, inputStyle: Int
    ): SuggestionResults = when {
        composedData.mIsBatchMode -> glideTypingSuggestions
        composedData.mTypedWord.isEmpty() -> nextWordSuggestions
        else -> tapTypingSuggestions
    }
}

private class TestDict(locale: Locale) : Dictionary(TYPE_MAIN, locale) {
    override fun getSuggestions(
        composedData: ComposedData?,
        ngramContext: NgramContext?,
        proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion?,
        sessionId: Int,
        weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray?
    ): ArrayList<SuggestedWordInfo> {
        return ArrayList()
    }

    override fun isInDictionary(word: String?): Boolean = false
}
