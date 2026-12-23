// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import androidx.annotation.StringRes
import dev.agentkeyboard.core.DenialReason
import helium314.keyboard.compat.locale
import helium314.keyboard.latin.R
import java.util.Locale

/**
 * Stage 135: why a dictation does not go on, as its page shows it: the [message], the step that helps ([help], lit) and another way
 * ([also]). In small print: the [note] on the voice keyboard and, as [detail], what the recognizer answered, so that a picture of the
 * page shows the cause; never anything of what was spoken.
 */
internal class DictationProblem(val message: String, val help: Help? = Help.AGAIN, val also: Help? = null, val detail: String? = null, val note: String? = null) {
    enum class Help(@StringRes val label: Int) {
        AGAIN(R.string.agent_dictation_again),
        ALLOW(R.string.agent_dictation_allow),
        LOAD(R.string.agent_dictation_load),
        /** The voice keyboard of the phone. */
        VOICE(R.string.agent_dictation_voice),
        /** The system's list of keyboards, where a voice keyboard can be switched on. */
        KEYBOARDS(R.string.agent_dictation_keyboards),
    }

    companion object {
        fun of(context: Context, reason: DenialReason) =
            DictationProblem(context.getString(messageOf(reason)), if (reason in CLOSED) null else Help.AGAIN)

        /** [voice]: a voice keyboard is switched on. It may send the sound to a server, so it is only offered, and the page says so. */
        fun of(context: Context, error: DictationError, report: SpeechReport?, voice: Boolean): DictationProblem {
            fun say(@StringRes id: Int) = context.getString(id)
            val language = report?.let { languageName(context, it.asked) }.orEmpty()
            val other = Help.VOICE.takeIf { voice }
            val detail = report?.let { detail(context, it) }
            val instead = say(R.string.agent_dictation_voice_note)
            val note = instead.takeIf { voice }
            return when (error) {
                DictationError.PERMISSION -> DictationProblem(say(R.string.agent_dictation_permission), Help.ALLOW)
                DictationError.LANGUAGE_MISSING -> if (report != null && (report.loading || SpeechPacks.isLoading(report.asked)))
                    DictationProblem(context.getString(R.string.agent_dictation_pack_loading, language), Help.AGAIN, other, detail, note)
                    else DictationProblem(context.getString(R.string.agent_dictation_pack_missing, language), Help.LOAD, other, detail, note)
                DictationError.LANGUAGE -> DictationProblem(
                    context.getString(if (report?.missing == true) R.string.agent_dictation_pack_missing else R.string.agent_dictation_language, language),
                    if (voice) Help.VOICE else Help.KEYBOARDS, detail = detail, note = instead)
                DictationError.UNAVAILABLE -> DictationProblem(say(R.string.agent_dictation_unavailable), if (voice) Help.VOICE else Help.KEYBOARDS, note = instead)
                // a blocked microphone sounds like silence: the number helps to tell them apart
                DictationError.NO_SPEECH -> DictationProblem(say(R.string.agent_dictation_no_speech), detail = detail.takeIf { report?.code != 0 })
                DictationError.BUSY -> {
                    // a service that is missing or switched off sounds the same: another try never helps then, so there is always another way
                    val way = other ?: Help.KEYBOARDS.takeIf { report?.code == SpeechReport.NOBODY }
                    DictationProblem(say(R.string.agent_dictation_busy), Help.AGAIN, way, detail, instead.takeIf { way != null })
                }
                DictationError.FAILED -> if (report?.code == SpeechReport.DEAF) DictationProblem(say(R.string.agent_dictation_deaf), Help.AGAIN, detail = detail)
                    else DictationProblem(say(R.string.agent_dictation_failed), Help.AGAIN, other, detail, note)
            }
        }

        @StringRes fun messageOf(reason: DenialReason): Int = when (reason) {
            DenialReason.PASSWORD, DenialReason.INCOGNITO, DenialReason.NO_LEARNING, DenialReason.LOCKED -> R.string.agent_dictation_protected
            DenialReason.COMPOSITION -> R.string.agent_dictation_composing
            DenialReason.STALE_CONTEXT -> R.string.agent_dictation_stale
            DenialReason.TOO_LARGE -> R.string.agent_dictation_too_long
            DenialReason.NO_CURSOR -> R.string.agent_dictation_no_cursor
            else -> R.string.agent_dictation_no_field
        }

        /** Fields where another try changes nothing. */
        private val CLOSED = setOf(DenialReason.PASSWORD, DenialReason.INCOGNITO, DenialReason.NO_LEARNING, DenialReason.LOCKED,
            DenialReason.NO_EDITOR, DenialReason.UNSUPPORTED_EDITOR)

        /** The language of [tag] in the language of the phone ("Deutsch"), [exact]: with its region ("Deutsch (Schweiz)"). */
        fun languageName(context: Context, tag: String, exact: Boolean = false): String {
            val phone = context.resources.configuration.locale()
            return Locale.forLanguageTag(tag).run { if (exact) getDisplayName(phone) else getDisplayLanguage(phone) }.ifEmpty { tag }
        }

        /** "Gefragt: de-DE · Meldung 13 · auf dem Telefon: en-US · Dienst: com.google.android.as". */
        private fun detail(context: Context, report: SpeechReport) = listOfNotNull(
            context.getString(R.string.agent_dictation_detail_asked, setOf(report.asked, report.tried).joinToString(", ")),
            if (report.code == 0) context.getString(R.string.agent_dictation_detail_silent) else context.getString(R.string.agent_dictation_detail_code, report.code),
            report.languages?.installed?.let {
                if (it.isEmpty()) context.getString(R.string.agent_dictation_detail_none) else context.getString(R.string.agent_dictation_detail_there, it.joinToString(", "))
            },
            service(context)?.let { context.getString(R.string.agent_dictation_detail_service, it) },
        ).joinToString(" · ")

        /** The app that recognizes speech on this phone, as the system has it set. */
        @SuppressLint("DiscouragedApi") // the setting has no public name
        private fun service(context: Context): String? {
            val id = context.resources.getIdentifier("config_defaultOnDeviceSpeechRecognitionService", "string", "android")
            return if (id == 0) null else ComponentName.unflattenFromString(context.resources.getString(id))?.packageName
        }
    }
}
