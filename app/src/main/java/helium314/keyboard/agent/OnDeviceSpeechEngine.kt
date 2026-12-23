// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

/**
 * The system's on-device speech recognizer (SpeechRecognizer.createOnDeviceSpeechRecognizer,
 * Android 12+). There is deliberately no other implementation: where on-device recognition is
 * missing, dictation is unavailable. The general SpeechRecognizer, which the platform documents
 * as likely to stream audio to remote servers, is never created. The recognition itself is done
 * by the system's recognition service, not by this app.
 *
 * Stage 135: a refused language is not the last word. The recognizer is asked which languages the phone has; one of them
 * that speaks the wanted language is taken, else [report] says which pack is missing. All of that on one recognizer
 * ([SpeechConnection]).
 */
class OnDeviceSpeechEngine(context: Context) : SpeechEngine {
    private val context = context.applicationContext
    private val waiting = Handler(Looper.getMainLooper())
    /** The [start] that is being served; null when nobody listens. */
    private var attempt: Attempt? = null
    /** Wanted languages that the phone has under another region, so that they are asked for at once; and since when, for their own pack may come. */
    private val taken = HashMap<String, Pair<String, Long>>()

    override var report: SpeechReport? = null
        private set

    override val available: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    override fun start(languageTag: String, listener: SpeechEngine.Listener) {
        release()
        report = null
        if (!available) return listener.onError(DictationError.UNAVAILABLE)
        val attempt = Attempt(languageTag, listener).also { attempt = it }
        val rest = SpeechConnection.rest()
        if (rest > 0) waiting.postDelayed(attempt::begin, rest) else attempt.begin()
    }

    override fun stop() { attempt?.done() }

    override fun cancel() = release()

    private fun release() {
        waiting.removeCallbacksAndMessages(null)
        val old = attempt
        attempt = null // first: its late callbacks are ignored by the identity checks
        old?.drop()
    }

    /** One [start]: listens with one recognizer, and once more at most, with the language the phone has or after a lost connection. */
    private inner class Attempt(private val wanted: String, private val listener: SpeechEngine.Listener) : RecognitionListener {
        private var recognizer: SpeechRecognizer? = null
        /** It was told to stop and is kept for a download. */
        private var silenced: SpeechRecognizer? = null
        private var asked = taken[wanted]?.takeIf { SystemClock.elapsedRealtime() - it.second < TAKEN_MILLIS }?.first ?: wanted
        private var partial = ""
        /** startListening was called and the recognizer has not said that it is over. */
        private var listening = false
        /** The recognizer gave a sign of life. */
        private var alive = false
        /** Nothing more is said: the answer is due. */
        private var ending = false
        /** What the recognizer said about its languages when it refused the first one. */
        private var told: SpeechReport? = null
        private var connectedAgain = false
        /** No answer in time. */
        private val silence = Runnable { end(DictationError.FAILED, 0) }

        fun begin() {
            val created = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) null
                else runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()
            recognizer = created ?: return fail(DictationError.UNAVAILABLE, 0)
            created.setRecognitionListener(this)
            listen(asked)
        }

        private fun listen(tag: String) {
            asked = tag
            alive = false
            listening = true
            try { recognizer?.startListening(request(tag)) } catch (_: Exception) { return fail(DictationError.FAILED, 0) }
            answerDue() // a service that cannot be reached answers nothing at all
        }

        private fun answerDue() {
            waiting.removeCallbacks(silence)
            waiting.postDelayed(silence, ANSWER_MILLIS)
        }

        fun done() {
            if (!listening) return fail(DictationError.NO_SPEECH, 0) // the microphone was not on yet
            ending = true
            runCatching { recognizer?.stopListening() }
            answerDue() // stage 119: a recognizer that never answers left the panel at "processing" for ever
        }

        fun drop() {
            val old = recognizer ?: return
            recognizer = null
            // the microphone may be on: that alone switches it off. The end of the recognizer would take the connection of a download along
            val quiet = !listening || runCatching { old.cancel() }.isSuccess
            listening = false
            partial = "" // a recognizer that is kept keeps its listener, but not what was spoken
            if (quiet && SpeechPacks.keep(old)) silenced = old else SpeechConnection.end(old)
        }

        /** Whether what the recognizer says still counts. A microphone that goes on after the end is switched off: the stop can overtake a start that waits for the service. */
        private fun hears() = current.also { if (!it) silenced?.runCatching { cancel() } }

        private fun fail(error: DictationError, code: Int, said: SpeechReport = SpeechReport(wanted, code, tried = asked)) {
            report = said
            release()
            listener.onError(error)
        }

        /** The recognition is over without a result: what was heard so far is not lost with it. */
        private fun end(error: DictationError, code: Int) {
            val heard = partial
            if (heard.isBlank()) return fail(error, code)
            release()
            listener.onFinal(heard)
        }

        private val current get() = attempt === this && listening

        /** Any sign of life: the microphone is on. */
        private fun sign() {
            if (alive) return
            alive = true
            if (!ending) waiting.removeCallbacks(silence)
            listener.onReady()
        }

        override fun onReadyForSpeech(params: Bundle?) { if (hears()) sign() }
        override fun onBeginningOfSpeech() { if (hears()) sign() }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
        override fun onRmsChanged(rmsdB: Float) {
            if (!hears()) return
            sign()
            listener.onLevel(rmsdB)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            if (!current) return
            best(partialResults).let { if (it.isNotBlank()) partial = it }
            sign()
            if (ending) answerDue() // still at work
            listener.onPartial(partial)
        }
        override fun onEndOfSpeech() {
            if (!current) return
            ending = true
            sign()
            answerDue()
        }
        override fun onResults(results: Bundle?) {
            if (!current) return
            listening = false
            val heard = best(results).ifBlank { partial } // the words that were shown stay
            release()
            listener.onFinal(heard)
        }
        override fun onError(error: Int) {
            if (!current) return
            listening = false
            waiting.removeCallbacks(silence)
            when {
                map(error) == DictationError.LANGUAGE -> refused(error)
                error == SpeechConnection.LOST && !alive && !ending && !connectedAgain -> {
                    connectedAgain = true
                    drop()
                    waiting.postDelayed(::begin, SpeechConnection.REST_MILLIS)
                }
                map(error) != DictationError.PERMISSION -> end(map(error), error)
                // the keyboard may use the microphone: then the recognizer does not get it, for example because it is off in the quick settings
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED -> end(DictationError.FAILED, error)
                else -> fail(DictationError.PERMISSION, error)
            }
        }

        /** The recognizer does not take the language: which ones does the phone have? Asked once, and one of them is tried at most. */
        private fun refused(code: Int) {
            taken.remove(wanted)
            if (alive) listener.onWaiting() // it said "ready" and refused after that
            alive = false
            val before = told
            when {
                before != null -> give(SpeechReport(wanted, code, before.languages, loads, tried = asked, first = before.code))
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> recognizer?.askLanguages(asked, waiting) { languages, _ ->
                    if (attempt === this) tryAnother(SpeechReport(wanted, code, languages, loads, tried = asked))
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> tryAnother(SpeechReport(wanted, code, tried = asked))
            }
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private fun tryAnother(said: SpeechReport) {
            told = said
            val languages = said.languages
            // a recognizer that knows the language only with another region may not say so (none does before Android 13): then the usual one
            val other = if (languages != null && !languages.silent) languages.here(wanted) else SpeechLanguage.usual(wanted).takeIf { said.code == SpeechReport.UNKNOWN }
            if (other == null || other == asked) return give(said)
            taken[wanted] = other to SystemClock.elapsedRealtime()
            if (ending) fail(DictationError.NO_SPEECH, said.code) else listen(other) // done speaking already: the microphone stays off
        }

        private fun give(said: SpeechReport) = fail(if (said.pack != null) DictationError.LANGUAGE_MISSING else DictationError.LANGUAGE, said.code, said)
    }

    companion object {
        /** How long the recognizer may work after the user is done speaking, and how long it may take to give a sign of life. */
        internal const val ANSWER_MILLIS = 15_000L
        /** A day: then the wanted region is asked for again. */
        private const val TAKEN_MILLIS = 86_400_000L

        /** Whether this Android can load a pack. */
        private val loads get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        /** What the recognizer is asked with, the same for listening, for its languages and for loading a pack. */
        internal fun request(languageTag: String): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)

        private fun best(results: Bundle?): String =
            results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

        internal fun map(error: Int): DictationError = when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> DictationError.PERMISSION
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> DictationError.NO_SPEECH
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechReport.NOBODY -> DictationError.BUSY
            SpeechReport.UNKNOWN, SpeechReport.MISSING -> DictationError.LANGUAGE
            else -> DictationError.FAILED
        }
    }
}

/**
 * Stage 135: the recognizers of an app share one connection to the recognition service, and a destroyed one takes it along a moment
 * later: a new one that was made before that answers "disconnected". So the next one waits until the last one is really gone.
 */
internal object SpeechConnection {
    /** When a recognizer was destroyed last (uptime). */
    private var goneAt = -1L

    fun end(recognizer: SpeechRecognizer) {
        runCatching { recognizer.destroy() }
        goneAt = SystemClock.uptimeMillis()
    }

    /** How long a new recognizer still has to wait. */
    fun rest(): Long {
        val since = SystemClock.uptimeMillis() - goneAt
        return if (goneAt >= 0 && since in 0 until REST_MILLIS) REST_MILLIS - since else 0L
    }

    const val REST_MILLIS = 250L
    /** SpeechRecognizer.ERROR_SERVER_DISCONNECTED (Android 12). */
    const val LOST = 11
}
