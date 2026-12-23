// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.icu.util.ULocale
import android.os.Build
import android.os.Handler
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import java.util.Locale

/**
 * Stage 135: which language the recognizer is asked for. A layout may name only the language ("de", "es"), but recognizers
 * list their languages with a region ("de-DE") and may refuse a tag without one as a language they do not have.
 */
@RequiresApi(Build.VERSION_CODES.N) // speech needs Android 12 anyway
internal object SpeechLanguage {
    /**
     * The tag for the layout's [keyboard] language: with its own region, else the one of the [phone]'s languages that has one
     * for it, else the usual one of the language. Without extensions (a layout's collation or numbers are no language). For a
     * layout without a language the first one of the phone.
     */
    fun tag(keyboard: Locale, phone: List<Locale>): String {
        val layout = if (keyboard.language == SubtypeLocaleUtils.NO_LANGUAGE) phone.firstOrNull() ?: keyboard else keyboard
        val region = layout.country.ifEmpty { phone.firstOrNull { it.country.isNotEmpty() && sameLanguage(it, layout) }?.country ?: likely(layout).country }
        return runCatching { Locale.Builder().setLanguage(layout.language).setScript(layout.script).setRegion(region).build() }
            .getOrDefault(layout).toLanguageTag()
    }

    /** The language of [tag] with its usual region, for a recognizer that does not know the region and does not say which ones it knows ("de-AT": "de-DE"). */
    fun usual(tag: String): String {
        val asked = Locale.forLanguageTag(tag)
        val usual = tag(Locale.Builder().setLanguage(asked.language).setScript(asked.script).build(), emptyList())
        return if (sameLanguage(Locale.forLanguageTag(usual), asked)) usual else tag // no simplified Chinese for "zh-TW"
    }


    /** The languages of the layouts that are switched on, each once. */
    fun ofLayouts(): List<String> {
        val phone = SubtypeSettings.getSystemLocales()
        return SubtypeSettings.getEnabledSubtypes(true).map { tag(it.locale(), phone) }.distinct()
    }

    /**
     * The entry of [offered] that speaks the language of [wanted], in the spelling it is offered in, or null: the same tag, else
     * the region of the [phone], else the usual region, else the first one. Never another language or another script.
     */
    fun best(wanted: String, offered: Collection<String>, phone: List<Locale>): String? {
        val asked = parse(wanted) ?: return null
        val same = offered.mapNotNull { tag -> parse(tag)?.takeIf { sameLanguage(it, asked) }?.let { it to tag } }
        val regions = listOf(asked.country) + phone.filter { sameLanguage(it, asked) }.map { it.country } + likely(Locale.forLanguageTag(asked.language)).country
        return regions.firstNotNullOfOrNull { region -> same.firstOrNull { region.isNotEmpty() && it.first.country == region }?.second } ?: same.firstOrNull()?.second
    }

    /** A tag as a service may write it ("de-DE", "de_DE"); null for something that names no language. */
    private fun parse(tag: String): Locale? = Locale.forLanguageTag(tag.replace('_', '-')).takeIf { it.language.isNotEmpty() && it.language != "und" }

    private fun sameLanguage(a: Locale, b: Locale) = a.language == b.language && likely(a).script == likely(b).script

    private fun likely(locale: Locale): ULocale = ULocale.addLikelySubtags(ULocale.forLocale(locale))
}

/** Stage 135: the languages a recognizer tells about: those on the phone, those on their way and those it can load. */
class SpeechLanguages(val installed: List<String>, val pending: List<String>, val supported: List<String>) {
    /** Google's recognizer names nothing at all before the first pack is on the phone: that is no "no". */
    val silent: Boolean get() = installed.isEmpty() && pending.isEmpty() && supported.isEmpty()

    /** The entry that speaks the language of [tag], as the recognizer writes it, or null. */
    fun here(tag: String) = best(tag, installed)
    fun coming(tag: String) = best(tag, pending)
    /** The pack that brings the language of [tag]. */
    fun pack(tag: String) = best(tag, pending + supported)

    private fun best(tag: String, offered: List<String>) =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) null else SpeechLanguage.best(tag, offered, SubtypeSettings.getSystemLocales())
}

/**
 * Stage 135: what the recognizer said when it could not be used, for the page and the settings; nothing of what was spoken.
 * [asked] is the language that is wanted, [tried] the one it was asked for last (the phone may have it with another region), [code] the
 * number it gave then (12: it does not know the language, 13: the pack of the language is not on the phone), [first] the one for [asked].
 * [languages] is null where it did not tell them, [loadable] whether this Android can load a pack.
 */
class SpeechReport(val asked: String, val code: Int, val languages: SpeechLanguages? = null, private val loadable: Boolean = false,
                   val tried: String = asked, private val first: Int = code) {
    /** Whether the recognizer knows the language and only its pack is missing. */
    val missing: Boolean get() = first == MISSING || code == MISSING

    /** The pack that brings the language, as the recognizer names it, or null when it has none. Where it names nothing, the one of the last try. */
    val pack: String? get() = when {
        !loadable -> null
        languages == null || languages.silent -> tried
        else -> languages.pack(asked) ?: if (first == MISSING) asked else tried.takeIf { code == MISSING }
    }

    /** Whether the pack is on its way already. */
    val loading: Boolean get() = languages?.coming(asked) != null

    companion object {
        /** SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: of the recognizer, when the keyboard has the permission. */
        const val DEAF = 9
        /** SpeechRecognizer.ERROR_TOO_MANY_REQUESTS (Android 12), on Android 16 also the answer for a service that is missing or switched off. */
        const val NOBODY = 10
        /** SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED and ERROR_LANGUAGE_UNAVAILABLE (Android 12). */
        const val UNKNOWN = 12
        const val MISSING = 13
    }
}

/** Asks the recognizer which languages it has. [answer] comes once, on [main]: with them, or with null and the number of its error (0: none came). */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun SpeechRecognizer.askLanguages(tag: String, main: Handler, answer: (SpeechLanguages?, Int) -> Unit) {
    var open = true
    fun once(languages: SpeechLanguages?, error: Int = 0) {
        if (open) { open = false; answer(languages, error) }
    }
    main.postDelayed({ once(null) }, LANGUAGES_MILLIS) // the answer may never come
    try {
        checkRecognitionSupport(OnDeviceSpeechEngine.request(tag), { main.post(it) }, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) =
                once(SpeechLanguages(support.installedOnDeviceLanguages, support.pendingOnDeviceLanguages, support.supportedOnDeviceLanguages))
            // Google's service answers with an error and with the lists: the lists count
            override fun onError(error: Int) { main.postDelayed({ once(null, error) }, LISTS_AFTER_ERROR_MILLIS) }
        })
    } catch (_: Exception) { once(null) }
}

private const val LANGUAGES_MILLIS = 3_000L
private const val LISTS_AFTER_ERROR_MILLIS = 100L
