// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi

/** What is known about the speech pack of a language. [percent]: how much of it has arrived; [code]: what the recognizer answered. */
data class SpeechPack(val state: State, val percent: Int? = null, val code: Int = 0) {
    enum class State {
        ASKING, READY, MISSING, LOADING,
        /** The system loads it when it sees fit and tells nothing more. */
        PLANNED,
        /** The recognizer has no pack of this language. */
        UNSUPPORTED,
        /** The recognizer does not say what it has. */
        UNKNOWN,
        FAILED,
    }
}

/**
 * Stage 135: which speech packs of the on-device recognizer are on the phone, and loading one. For the settings only: the recognizer
 * may ask in a window of its own whether it may load, and that needs an app in front. A pack is loaded after a tap on "load", never
 * by itself. One recognizer serves all of it. The recognizers of an app share a connection and a destroyed one takes it along: so this
 * one stays while a pack loads, and one that a dictation used in the meantime is kept too ([keep]). Main thread only.
 */
object SpeechPacks {
    /** What the page waits for: gone with it. */
    private val main = Handler(Looper.getMainLooper())
    /** What a download tells: heard without the page too. */
    private val told = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private val kept = mutableListOf<SpeechRecognizer>()
    private var languages: SpeechLanguages? = null
    private var tags = emptyList<String>()
    private var packs = emptyMap<String, SpeechPack>()
    private var page: ((Map<String, SpeechPack>) -> Unit)? = null
    /** On their way, as far as anybody told, with the name the recognizer has for the pack: the connection stays for them. */
    private val loading = HashMap<String, String>()
    /** What the phone had of the language when its download began, maybe with another region: that is not the pack on its way. */
    private val had = HashMap<String, String?>()
    /** When something was heard of a download last. Without an entry the lists decide what the page shows. */
    private val heard = HashMap<String, Long>()
    /** Asked for, and this recognizer does not tell whether it loads: without its lists saying so that is a hope for a while only. */
    private val hoped = HashSet<String>()
    /** Loaded while the page is open: the lists may take a moment to know. */
    private val arrived = HashSet<String>()
    private var question = 0
    private var next: Runnable? = null
    private var wanted: SpeechReport? = null
    private var wantedAt = 0L

    /** "Load" was tapped on the page of the dictation: the settings, opened by the same tap, load the pack that [report] misses. */
    fun want(report: SpeechReport?) {
        wanted = report
        wantedAt = SystemClock.elapsedRealtime()
    }

    /** Whether a [recognizer] that a dictation is done with has to stay for now: a pack loads, and the download might end with the connection. */
    fun keep(recognizer: SpeechRecognizer): Boolean = loading.isNotEmpty().also { if (it) kept += recognizer }

    /** Whether the pack for [tag] is on its way for certain: the recognizer said how far it is, and not long ago. */
    fun isLoading(tag: String): Boolean {
        val pack = packs[tag] ?: return false
        return pack.percent != null && heard[tag]?.let { !isSilent(tag, pack, it) } == true
    }

    /** The page shows the packs of the languages [tags]; [onChange] gets them now and whenever something changes. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun open(context: Context, tags: List<String>, onChange: (Map<String, SpeechPack>) -> Unit) {
        val app = context.applicationContext // it is kept longer than the page
        main.removeCallbacksAndMessages(null)
        page = onChange
        this.tags = tags
        arrived.clear()
        // the page was away, maybe behind the recognizer's question: without any progress its lists tell how that ended
        heard.keys.removeAll { packs[it]?.percent == null }
        packs = tags.associateWith { packs[it] ?: SpeechPack(SpeechPack.State.ASKING) }
        onChange(packs)
        val report = wanted?.takeIf { SystemClock.elapsedRealtime() - wantedAt < WANTED_MILLIS }
        wanted = null
        if (report == null || report.asked !in tags) return ask(app)
        report.languages?.let { languages = it; show() } // without lists the other rows wait for the next question
        if (isLoading(report.asked)) ask(app) else load(app, report.asked, report.pack ?: report.asked)
    }

    /** The page is gone. What is loading goes on. */
    fun close() {
        page = null
        next = null
        main.removeCallbacksAndMessages(null)
        main.postDelayed(::release, if (loading.isEmpty()) CLOSED_MILLIS else LOADING_MILLIS)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun load(context: Context, tag: String) = load(context.applicationContext, tag, languages?.pack(tag) ?: tag)

    /** Loads the pack of the layout's language [tag], which the recognizer knows as [name]. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun load(app: Context, tag: String, name: String, again: Boolean = false) {
        news(tag, name, SpeechPack(SpeechPack.State.LOADING))
        connect(app) { loader ->
            if (loader == null || runCatching { start(app, loader, tag, name, again) }.isFailure) end(tag, SpeechPack(SpeechPack.State.FAILED))
        }
        lookAgain(app)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun start(app: Context, loader: SpeechRecognizer, tag: String, name: String, again: Boolean) {
        val request = OnDeviceSpeechEngine.request(name)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            loader.triggerModelDownload(request)
            return news(tag, name, SpeechPack(SpeechPack.State.PLANNED), sure = false)
        }
        loader.triggerModelDownload(request, { told.post(it) }, object : ModelDownloadListener {
            override fun onProgress(completedPercent: Int) = goesOn(SpeechPack(SpeechPack.State.LOADING, completedPercent.coerceIn(0, 100)))
            override fun onScheduled() = goesOn(SpeechPack(SpeechPack.State.PLANNED))
            override fun onSuccess() {
                arrived += tag
                end(tag, SpeechPack(SpeechPack.State.READY))
            }
            override fun onError(error: Int) {
                val usual = SpeechLanguage.usual(name)
                when {
                    // nothing was started: this recognizer loads without telling how it goes
                    error == SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS -> {
                        runCatching { loader.triggerModelDownload(request) }
                        goesOn(SpeechPack(SpeechPack.State.PLANNED), sure = false)
                    }
                    error == SpeechConnection.LOST && !again -> { lost(); load(app, tag, name, again = true) }
                    // it has the language with another region only and did not say so
                    error == SpeechReport.UNKNOWN && name != usual -> load(app, tag, usual)
                    else -> end(tag, SpeechPack(SpeechPack.State.FAILED, code = error))
                }
            }

            private fun goesOn(pack: SpeechPack, sure: Boolean = true) {
                news(tag, name, pack, sure)
                if (next == null) lookAgain(app) // it had been given up
            }
        })
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun ask(app: Context, again: Boolean = false) {
        val mine = ++question
        fun answer(said: SpeechLanguages?, error: Int) {
            if (mine != question) return
            if (error == SpeechConnection.LOST && !again) { lost(); return ask(app, again = true) }
            if (said != null) languages = said
            show()
            lookAgain(app)
        }
        connect(app) { asker -> if (asker == null) answer(null, 0) else asker.askLanguages(tags.firstOrNull() ?: return@connect, main, ::answer) }
    }

    /**
     * The lists are looked at again from time to time while a pack is not there but could come: nobody tells how the recognizer's own
     * question was answered, nor what became of a download after a lost connection. And until they have come once: the service may only be starting.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun lookAgain(app: Context) {
        next?.let(main::removeCallbacks)
        val open = languages == null || packs.values.any { it.state != SpeechPack.State.READY && it.state != SpeechPack.State.UNSUPPORTED }
        next = Runnable { ask(app) }.takeIf { page != null && open }?.also { main.postDelayed(it, AGAIN_MILLIS) }
    }

    private fun show() {
        packs = tags.associateWith(::look)
        packs.forEach { (tag, pack) ->
            if (pack.state == SpeechPack.State.READY) loading -= tag
            if (pack.state == SpeechPack.State.READY || pack.state == SpeechPack.State.FAILED) heard -= tag
        }
        page?.invoke(packs)
    }

    private fun look(tag: String): SpeechPack {
        val known = languages
        val before = packs[tag]
        val sign = heard[tag]
        val here = known?.here(tag)
        val name = loading[tag]
        return when {
            tag in arrived || here != null && (name == null || sameTag(name, here) || had[tag]?.let { sameTag(it, here) } != true) -> SpeechPack(SpeechPack.State.READY)
            before != null && sign != null && !isSilent(tag, before, sign) -> before
            known?.coming(tag) != null -> SpeechPack(SpeechPack.State.PLANNED)
            sign != null -> SpeechPack(SpeechPack.State.FAILED)
            before?.state == SpeechPack.State.FAILED -> before // the number stays to be read
            known == null || known.silent -> SpeechPack(SpeechPack.State.UNKNOWN)
            known.pack(tag) != null -> SpeechPack(SpeechPack.State.MISSING)
            else -> SpeechPack(SpeechPack.State.UNSUPPORTED)
        }
    }

    /** Whether two tags are the same in the spellings of two services ("de-DE", "de_DE"). */
    private fun sameTag(a: String, b: String) = a.replace('_', '-').equals(b.replace('_', '-'), ignoreCase = true)

    /** Whether more should have been heard of the [pack] of [tag] since the last [sign] of it. One that the system planned may take its time. */
    private fun isSilent(tag: String, pack: SpeechPack, sign: Long): Boolean {
        val limit = when {
            pack.state == SpeechPack.State.LOADING -> if (pack.percent == null) STARTED_MILLIS else PROGRESS_MILLIS
            tag in hoped -> PROGRESS_MILLIS
            else -> return false
        }
        return SystemClock.elapsedRealtime() - sign >= limit
    }

    private fun news(tag: String, name: String, pack: SpeechPack, sure: Boolean = true) {
        if (sure) hoped -= tag else hoped += tag
        if (tag !in loading) had[tag] = languages?.here(tag)
        loading[tag] = name
        heard[tag] = SystemClock.elapsedRealtime()
        set(tag, pack)
        if (page == null) close() // the time until it is given up begins anew
    }

    private fun end(tag: String, pack: SpeechPack) {
        loading -= tag
        heard -= tag
        set(tag, pack)
        if (page == null && loading.isEmpty()) close()
    }

    private fun set(tag: String, pack: SpeechPack) {
        packs = packs + (tag to pack)
        page?.invoke(packs)
    }

    /** Runs [use] with the recognizer, a moment later when another one has just gone; with null when there is none. */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun connect(app: Context, use: (SpeechRecognizer?) -> Unit) {
        val rest = if (recognizer == null) SpeechConnection.rest() else 0L
        if (rest > 0) { told.postDelayed({ connect(app, use) }, rest); return }
        use(recognizer ?: runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(app).also { it.setRecognitionListener(Unreachable) } }.getOrNull()
            .also { recognizer = it })
    }

    /** The recognizer is not connected any more: it answers nothing else and hears nothing of a download. What became of that, the lists tell the next one. */
    private fun lost() {
        loading.clear()
        heard.clear()
        drop()
    }

    private fun drop() {
        (kept + listOfNotNull(recognizer)).forEach(SpeechConnection::end)
        kept.clear()
        recognizer = null
    }

    private fun release() {
        lost()
        packs = emptyMap() // the next page asks anew
        languages = null
    }

    /** When the recognizer cannot be reached, only its listener is told, not the one of a download. The next try needs a new one: this one still holds the old requests. */
    private object Unreachable : RecognitionListener {
        override fun onError(error: Int) {
            loading.keys.toList().forEach { end(it, SpeechPack(SpeechPack.State.FAILED, code = error)) }
            drop()
        }
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onResults(results: Bundle?) = Unit
        override fun onPartialResults(partialResults: Bundle?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /** How long the tap on the page of the dictation counts: the settings are open by then. */
    private const val WANTED_MILLIS = 30_000L
    private const val AGAIN_MILLIS = 10_000L
    /** How long a download may tell nothing after the tap, and between two of its steps. */
    private const val STARTED_MILLIS = 25_000L
    private const val PROGRESS_MILLIS = 120_000L
    /** A page that comes back at once finds its recognizer again. */
    private const val CLOSED_MILLIS = 2_000L
    /** How long the connection stays for a download without the page, from the last thing heard of it. */
    private const val LOADING_MILLIS = 10 * 60_000L
}
