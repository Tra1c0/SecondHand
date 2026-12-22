// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import android.os.Looper
import android.text.InputType
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.SpellingGuard
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.Suggest
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.TypingRig
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import org.junit.Assume
import org.junit.runners.model.FrameworkMethod
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.internal.bytecode.InstrumentationConfiguration
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Runs a test class with HeliBoard's real suggestion engine: the native library built for the computer the test runs on
 * (`scripts/host-dictionary-library.sh`) and the shipped dictionaries. The global test shadow of [com.android.inputmethod.latin.utils.BinaryDictionaryUtils]
 * (a stand-in for the missing library) is left out. Without the library the tests of the class are skipped, not passed.
 */
class RealEngineRunner(testClass: Class<*>) : RobolectricTestRunner(testClass) {
    override fun getExtraShadows(frameworkMethod: FrameworkMethod): Array<Class<*>> =
        super.getExtraShadows(frameworkMethod).filter { it.simpleName != "ShadowBinaryDictionaryUtils" }.toTypedArray()

    // the class behind the left-out shadow must stay as it is, or its native methods are replaced by empty ones
    override fun createClassLoaderConfig(method: FrameworkMethod): InstrumentationConfiguration =
        InstrumentationConfiguration.Builder(super.createClassLoaderConfig(method))
            .doNotInstrumentClass("com.android.inputmethod.latin.utils.BinaryDictionaryUtils").build()
}

object RealEngine {
    /** The path of the library, given to Gradle as `-PhostDictionaryLibrary=…`; null: the tests are skipped. */
    private val library: File? get() = System.getProperty("secondhand.hostDictionaryLibrary")?.takeIf { it.isNotEmpty() }?.let(::File)
    private var loaded = false

    fun load() {
        val source = library
        Assume.assumeTrue("no dictionary library for this computer (see scripts/host-dictionary-library.sh)", source?.isFile == true)
        if (loaded) return
        // a copy: one file can be loaded by one class loader only
        val copy = File.createTempFile("jni_latinime", ".so").apply { deleteOnExit() }
        source!!.copyTo(copy, overwrite = true)
        System.load(copy.absolutePath)
        loaded = true
    }
}

/** The keyboard with the real engine and the owner's settings (`docs/HANDOFF.md`): one layout at a time, no second language. */
class EngineRig(val ime: LatinIME) {
    val rig = TypingRig(ime)

    fun setUp(language: String) {
        rig.setUp(realEngine = true) { ownerSettings() }
        use(language)
        // the first word of a cold JVM is slower than the time the strip waits for it
        for (l in SpellingGuard.LANGUAGES) SpellingGuard.of(ime, l)
        repeat(3) { suggest("Warmlauf") }
    }

    /** The owner's settings from `docs/HANDOFF.md`, where they differ from the defaults. */
    private fun ownerSettings() = ime.prefs().edit(commit = true) {
        putBoolean(Settings.PREF_AUTO_CORRECTION, true)
        putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, 0.24f)
        putBoolean(AgentPreferences.AUTOCORRECT_KEEP_VALID_WORDS, true)
        putBoolean(AgentPreferences.AUTOCORRECT_KEEP_UMLAUT_VARIANTS, true)
        putBoolean(AgentPreferences.AUTOCORRECT_SWAPPED_LETTERS, true)
        putBoolean(AgentPreferences.AUTOCORRECT_SENTENCE_CONTEXT, true)
        putBoolean(AgentPreferences.AUTOCORRECT_LEARN_TYPOS, true)
        putBoolean(AgentPreferences.AUTOCORRECT_REMEMBER_REJECTED, true)
        putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, true)
        putBoolean(Settings.PREF_ADD_TO_PERSONAL_DICTIONARY, true)
        putBoolean(Settings.PREF_BIGRAM_PREDICTIONS, true)
        putBoolean(Settings.PREF_SUGGEST_EMOJIS, true)
        putBoolean(AgentPreferences.ADAPT_TOUCH, true)
    }

    /** Switches to the owner's layout of [language] (de qwertz, en-US qwertz, es qwerty+) and waits for its dictionaries. */
    fun use(language: String) {
        val locale = language.constructLocale()
        val subtype = SubtypeSettings.getResourceSubtypesForLocale(locale).first()
        for (other in listOf("de", "en-US", "es"))
            SubtypeSettings.addEnabledSubtype(ime.prefs(), SubtypeSettings.getResourceSubtypesForLocale(other.constructLocale()).first())
        ime.switchToSubtype(subtype)
        rig.idle()
        KeyboardSwitcher.getInstance().reloadMainKeyboard()
        waitForDictionaries()
        rig.startField("")
    }

    fun waitForDictionaries() {
        val until = System.currentTimeMillis() + 20_000
        do {
            shadowOf(Looper.getMainLooper()).idle()
            facilitator.waitForLoadingMainDictionaries(1, TimeUnit.SECONDS)
        } while (!facilitator.hasAtLeastOneInitializedMainDictionary() && System.currentTimeMillis() < until)
        check(facilitator.hasAtLeastOneInitializedMainDictionary()) { "the main dictionary did not load" }
    }

    val bar = StripReader(ime)

    /** A field that holds [text], the cursor at its end; a chat field (several lines, autocorrection allowed). */
    fun field(text: String) {
        rig.startField(text, inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        bar.layOut()
        rig.settle()
    }

    /** Taps the middle of the key of [c] (shift first for a capital letter), then lets the delayed work run. */
    fun tap(c: Char) {
        val keyboard = KeyboardSwitcher.getInstance().keyboard
        val key = keyboard?.getKey(c.code) ?: keyboard?.getKey(c.lowercaseChar().code) ?: keyboard?.getKey(c.uppercaseChar().code)
        tapCode(c.code, key?.let { it.x + it.width / 2 } ?: Constants.NOT_A_COORDINATE, key?.let { it.y + it.height / 2 } ?: Constants.NOT_A_COORDINATE)
    }

    fun tapCode(code: Int, x: Int = Constants.NOT_A_COORDINATE, y: Int = Constants.NOT_A_COORDINATE) {
        rig.down(code)
        ime.mKeyboardActionListener.onCodeInput(code, x, y, false)
        ime.mKeyboardActionListener.onReleaseKey(code, false)
        rig.settle()
    }

    /** Changes a switch and starts the field again, as the settings page does. */
    fun preference(key: String, on: Boolean) {
        ime.prefs().edit(commit = true) { putBoolean(key, on) }
        field(ShadowInputMethodService.text)
    }

    /** The user taps into the text: the app reports the new cursor. */
    fun moveCursor(position: Int) {
        val oldStart = ShadowInputMethodService.selectionStart
        val oldEnd = ShadowInputMethodService.selectionEnd
        ShadowInputMethodService.selectionStart = position
        ShadowInputMethodService.selectionEnd = position
        ime.onUpdateSelection(oldStart, oldEnd, position, position, ShadowInputMethodService.composingStart, ShadowInputMethodService.composingEnd)
        rig.settle()
    }

    /** The app ends the composition by itself (it re-renders its field): the text stays, the underline goes. */
    fun appFinishesComposing() {
        ShadowInputMethodService.composingStart = -1
        ShadowInputMethodService.composingEnd = -1
        val at = ShadowInputMethodService.selectionStart
        ime.onUpdateSelection(at, at, at, at, -1, -1)
        rig.settle()
    }

    /** The app starts the same field again with its text (`restartInput`), as Compose and web fields do. */
    fun restartSameField() {
        rig.startField(ShadowInputMethodService.text, restarting = true, inputType = ShadowInputMethodService.currentInputType)
        rig.settle()
    }

    /** The engine's own answer for [typed] (word, score, dictionary, kind) and the frequencies the main dictionaries give it. */
    fun raw(typed: String): String {
        val results = answer(typed)
        val known = (facilitator as DictionaryFacilitatorImpl)
        val frequencies = listOf(typed, typed.replaceFirstChar { it.uppercase() }, typed.lowercase()).distinct()
            .joinToString { "$it=" + known.mainFrequency(it, facilitator.mainLocale.language) }
        return "  main: $frequencies\n" + results.joinToString("") {
            "    ${it.mWord} ${it.mScore} ${it.mSourceDict.mDictType}_${it.mSourceDict.mLocale} kind=${it.mKindAndFlags and 0xff}\n" }
    }

    fun answer(typed: String, ngram: NgramContext = NgramContext.EMPTY_PREV_WORDS_INFO): List<SuggestedWords.SuggestedWordInfo> {
        val composer = WordComposer()
        val codes = StringUtils.toCodePointArray(typed)
        composer.setComposingWord(codes, ime.getCoordinatesForCurrentKeyboard(codes))
        return facilitator.getSuggestionResults(composer.composedDataSnapshot, ngram, KeyboardSwitcher.getInstance().keyboard!!,
            Settings.getValues().mSettingsValuesForSuggestion, 0, SuggestedWords.INPUT_STYLE_TYPING).toList()
    }

    /** What the keyboard makes of [typed], typed key by key on the current layout after the words [previous] (no field, no learning). */
    fun suggest(typed: String, previous: List<String> = emptyList()): SuggestedWords {
        val composer = WordComposer()
        val keyboard = KeyboardSwitcher.getInstance().keyboard!!
        val codes = StringUtils.toCodePointArray(typed)
        val places = ime.getCoordinatesForCurrentKeyboard(codes)
        codes.forEachIndexed { i, code ->
            composer.applyProcessedEvent(composer.processEvent(
                Event.createSoftwareKeypressEvent(code, 0, places[2 * i], places[2 * i + 1], false)))
        }
        composer.adviseCapitalizedModeBeforeFetchingSuggestions(CapsMode.OFF)
        val ngram = if (previous.isEmpty()) NgramContext.EMPTY_PREV_WORDS_INFO
            else NgramContext(*previous.reversed().map { NgramContext.WordInfo(it) }.toTypedArray())
        return rig.suggest.getSuggestedWords(composer, ngram, keyboard, Settings.getValues().mSettingsValuesForSuggestion,
            Settings.getValues().mAutoCorrectEnabled, SuggestedWords.INPUT_STYLE_TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
    }

    companion object {
        fun correction(words: SuggestedWords): String? =
            if (words.mWillAutoCorrect) words.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION) else null

        /** The words behind the typed one that the three places of the bar have room for. */
        fun visible(words: SuggestedWords): List<String> = (1 until minOf(4, words.size())).map { words.getWord(it) }
    }

    fun state(): String = "'" + ShadowInputMethodService.text.takeLast(30) + "' {" + ShadowInputMethodService.composingText + "} " + bar.describe()

    val facilitator: DictionaryFacilitator get() = Suggest::class.java.getDeclaredField("mDictionaryFacilitator")
        .apply { isAccessible = true }.get(rig.suggest) as DictionaryFacilitator
}
