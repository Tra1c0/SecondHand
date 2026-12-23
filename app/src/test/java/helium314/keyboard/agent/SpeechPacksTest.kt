// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.speech.ModelDownloadListener
import android.speech.RecognitionSupport
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import helium314.keyboard.latin.R
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSpeechRecognizer
import org.robolectric.shadows.ShadowSpeechRecognizerImpl
import java.time.Duration
import java.util.concurrent.Executor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Robolectric knows only the download that tells nothing; this one keeps the listener, so that a test can play the recognizer. */
@Implements(className = "android.speech.SpeechRecognizerImpl", minSdk = 34, isInAndroidSdk = false)
class ShadowSpeechDownload : ShadowSpeechRecognizerImpl() {
    @Implementation(minSdk = 34)
    protected fun triggerModelDownload(intent: Intent, executor: Executor, listener: ModelDownloadListener) {
        asked += assertNotNull(intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        listeners += { act -> executor.execute { listener.act() } }
    }

    @Implementation
    protected fun cancel() {
        cancelled++
        if (cancelFails) throw IllegalStateException("not connected")
    }

    companion object {
        var cancelled = 0
        var cancelFails = false
        /** The languages whose packs were asked for with a listener, and how to tell each of them something. */
        val asked = mutableListOf<String>()
        val listeners = mutableListOf<(ModelDownloadListener.() -> Unit) -> Unit>()
        fun reset() { asked.clear(); listeners.clear(); cancelled = 0; cancelFails = false }
    }
}

/**
 * Stage 135: the owner's phone refuses German because its speech pack is missing. The settings say so for each language and load it,
 * after a tap only. The rules of the platform come from the code of Android 16: the lists may never come, a download may tell
 * nothing, a refused window of the recognizer is not reported, and a destroyed recognizer takes the connection of all along.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowSpeechDownload::class])
class SpeechPacksTest {
    private val app = RuntimeEnvironment.getApplication()
    private var shown = emptyMap<String, SpeechPack>()
    private val looper get() = shadowOf(Looper.getMainLooper())

    @Before fun setUp() {
        ShadowSpeechRecognizer.reset()
        ShadowSpeechDownload.reset()
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        SpeechPacks.want(null)
        pass(SpeechConnection.rest()) // the recognizer of the test before is gone
    }

    @After fun tearDown() {
        SpeechPacks.close()
        pass(11 * 60_000L) // whatever the test left loading is given up
        SpeechPacks.want(null)
        ShadowSpeechRecognizer.reset()
        ShadowSpeechDownload.reset()
    }

    private fun pass(ms: Long) = looper.idleFor(Duration.ofMillis(ms))
    private fun recognizer(): SpeechRecognizer = assertNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer(), "nobody is asked")
    private fun shadow(): ShadowSpeechRecognizer = shadowOf(recognizer())
    private fun open(vararg tags: String = arrayOf("de-DE", "en-US", "es-ES")) { SpeechPacks.open(app, tags.toList()) { shown = it }; looper.idle() }
    private fun close() { SpeechPacks.close(); looper.idle() }
    private fun load(tag: String) { SpeechPacks.load(app, tag); looper.idle() }
    private fun tell(download: Int = ShadowSpeechDownload.listeners.lastIndex, act: ModelDownloadListener.() -> Unit) { ShadowSpeechDownload.listeners[download](act); looper.idle() }
    private fun states() = shown.mapValues { it.value.state.name }
    private fun state(tag: String = "de-DE") = shown.getValue(tag)
    private fun has(installed: List<String> = emptyList(), pending: List<String> = emptyList(), supported: List<String> = emptyList()) {
        shadow().triggerSupportResult(RecognitionSupport.Builder().setInstalledOnDeviceLanguages(installed)
            .setPendingOnDeviceLanguages(pending).setSupportedOnDeviceLanguages(supported).build())
        looper.idle()
    }

    @Test fun everyLanguageShowsWhatThePhoneHas() {
        open("de-DE", "en-US", "es-ES", "eo-001")
        assertEquals(setOf("ASKING"), states().values.toSet())
        has(installed = listOf("en-US"), pending = listOf("es-ES"), supported = listOf("de-DE", "es-ES", "fr-FR"))
        assertEquals(mapOf("de-DE" to "MISSING", "en-US" to "READY", "es-ES" to "PLANNED", "eo-001" to "UNSUPPORTED"), states())
        assertEquals(emptyList(), ShadowSpeechDownload.asked, "nothing is loaded without a tap")
    }

    /** Google's recognizer names nothing before the first pack is there, others never answer. Both are no reason not to try. */
    @Test fun aRecognizerThatNamesNothingIsNoNo() {
        open()
        has()
        assertEquals(setOf("UNKNOWN"), states().values.toSet())
        close()
        pass(3_000)
        open()
        pass(2_000)
        assertEquals(setOf("ASKING"), states().values.toSet())
        pass(1_000)
        assertEquals(setOf("UNKNOWN"), states().values.toSet())
        pass(10_000) // the service was only starting: it is asked again
        has(installed = listOf("en-US"), supported = listOf("de-DE", "es-ES"))
        assertEquals(mapOf("de-DE" to "MISSING", "en-US" to "READY", "es-ES" to "MISSING"), states())
        close()
        pass(3_000)
        open()
        has()
        load("de-DE")
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        close()
        pass(601_000)
        open() // it answers with an error first and with the lists after it
        shadow().triggerSupportError(SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT)
        looper.idle()
        has(installed = listOf("de-DE"))
        assertEquals("READY", state().state.name)
    }

    @Test fun aTapLoadsThePackAndShowsHowFarItIs() {
        open()
        has(installed = listOf("en-US"), supported = listOf("de-AT", "es-ES"))
        load("de-DE")
        assertEquals(listOf("de-AT"), ShadowSpeechDownload.asked, "the pack as the recognizer names it")
        assertEquals(SpeechPack(SpeechPack.State.LOADING), state())
        tell { onProgress(12) }
        assertEquals(SpeechPack(SpeechPack.State.LOADING, percent = 12), state())
        pass(10_000) // the lists are looked at from time to time; they know nothing of it
        has(installed = listOf("en-US"), supported = listOf("de-AT", "es-ES"))
        assertEquals(SpeechPack(SpeechPack.State.LOADING, percent = 12), state())
        tell { onProgress(97) }
        tell { onSuccess() }
        assertEquals("READY", state().state.name)
        assertEquals("MISSING", state("es-ES").state.name)
        load("es-ES")
        pass(10_000) // the lists do not know the new pack yet
        has(installed = listOf("en-US"), supported = listOf("de-AT", "es-ES"))
        assertEquals("READY", state().state.name, "the one that arrived stays, whatever the lists say")
        tell { onError(SpeechRecognizer.ERROR_NETWORK) }
        assertEquals(SpeechPack(SpeechPack.State.FAILED, code = 2), state("es-ES"))
        load("es-ES") // once more
        assertEquals(SpeechPack(SpeechPack.State.LOADING), state("es-ES"))
    }

    /** The recognizer is kept while a pack loads: a destroyed one takes the connection along, and with it the download. */
    @Test fun leavingThePageDoesNotEndTheDownload() {
        open()
        has(supported = listOf("de-DE"))
        val loader = recognizer()
        load("de-DE")
        close()
        pass(60_000)
        assertFalse(shadow().isDestroyed)
        open()
        assertSame(loader, recognizer())
        tell { onProgress(40) }
        assertEquals(40, state().percent)
        close()
        tell { onProgress(80) }
        open()
        assertEquals(80, state().percent, "where it was")
        close()
        val news = ShadowSpeechDownload.listeners.last()
        news { onSuccess() } // on its way in the moment the page comes and goes
        open()
        close()
        assertFalse(shadow().isDestroyed)
        pass(2_000)
        assertTrue(shadow().isDestroyed, "nothing is left to do")
    }

    /** The number says why it did not work, and the owner is asked for a picture of it. */
    @Test fun aFailureStaysToBeRead() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        tell { onError(SpeechRecognizer.ERROR_NETWORK) }
        load("es-ES") // the lists are still looked at for this one
        repeat(3) {
            pass(10_000)
            tell { onProgress(5) }
            has(supported = listOf("de-DE", "es-ES"))
            assertEquals(SpeechPack(SpeechPack.State.FAILED, code = 2), state())
        }
        tell { onSuccess() }
        close()
        pass(3_000)
        open()
        has(supported = listOf("de-DE"))
        assertEquals("MISSING", state().state.name)
    }

    /** A blocked question of the recognizer, a service that cannot be bound: nobody is told, and the row must not say "is being loaded" for ever. */
    @Test fun aDownloadThatTellsNothingIsGivenUp() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        repeat(2) {
            pass(10_000)
            has(supported = listOf("de-DE"))
            assertEquals(SpeechPack(SpeechPack.State.LOADING), state())
        }
        pass(10_000)
        has(supported = listOf("de-DE"))
        assertEquals(SpeechPack(SpeechPack.State.FAILED), state())
        tell { onProgress(5) } // it was only slow
        repeat(12) {
            assertEquals(5, state().percent)
            pass(10_000)
            has(supported = listOf("de-DE"))
        }
        assertEquals(SpeechPack(SpeechPack.State.FAILED), state(), "stuck")

        load("de-DE")
        pass(41_000) // the lists tell nothing either
        assertEquals(SpeechPack(SpeechPack.State.FAILED), state())
        load("de-DE")
        repeat(3) { pass(10_000); has(pending = listOf("de-DE")) }
        assertEquals("PLANNED", state().state.name)
        load("de-DE")
        repeat(3) { pass(10_000); has(supported = listOf("de-DE")) }
        assertEquals(SpeechPack(SpeechPack.State.FAILED), state())
        pass(10_000)
        has(installed = listOf("de-DE"))
        assertEquals("READY", state().state.name, "it came after all, and nobody said so")
    }

    /**
     * The owner's most likely way: load the pack, try the microphone, come back. The recognizers of the app share one connection: the end
     * of a dictation would take it along, and the download that hangs on it.
     */
    @Test fun aDictationInBetweenDoesNotEndTheDownload() {
        val heard = mutableListOf<String>()
        fun dictate(tag: String = "de-DE", end: (OnDeviceSpeechEngine) -> Unit): SpeechRecognizer {
            val engine = OnDeviceSpeechEngine(app)
            engine.start(tag, object : SpeechEngine.Listener {
                override fun onFinal(text: String) { heard += text }
                override fun onError(error: DictationError) { heard += "$error" }
                override fun onPartial(text: String) = Unit
            })
            pass(SpeechConnection.REST_MILLIS)
            val used = recognizer()
            end(engine)
            looper.idle()
            return used
        }
        val refuse: (OnDeviceSpeechEngine) -> Unit = {
            shadow().triggerOnError(13); looper.idle()
            has(installed = listOf("en-US"), supported = listOf("de-DE"))
        }
        open()
        has(supported = listOf("de-DE"))
        val loader = recognizer()
        assertTrue(shadowOf(dictate(end = refuse)).isDestroyed, "nothing loads")
        pass(SpeechConnection.REST_MILLIS)

        load("de-DE") // the lists say that the connection is lost, or the download does
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        tell { onError(SpeechConnection.LOST) }
        assertTrue(shadowOf(loader).isDestroyed)
        assertEquals(SpeechPack(SpeechPack.State.LOADING), state())
        pass(SpeechConnection.REST_MILLIS)
        val second = recognizer()
        assertFalse(shadowOf(second).isDestroyed)
        assertEquals(listOf("de-DE", "de-DE"), ShadowSpeechDownload.asked)
        tell { onProgress(12) }
        close()
        val used = dictate(end = refuse)
        assertEquals(listOf("LANGUAGE_MISSING", "LANGUAGE_MISSING"), heard)
        assertFalse(shadowOf(used).isDestroyed, "the connection stays")
        assertFalse(shadowOf(second).isDestroyed)
        // in a language that is there already
        val well = dictate("en-US") {
            shadow().triggerOnReadyForSpeech(Bundle())
            shadow().triggerOnResults(Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("hello")) })
        }
        assertEquals("hello", heard.last())
        assertFalse(shadowOf(well).isDestroyed)
        val stopped = dictate("en-US") { shadow().triggerOnReadyForSpeech(Bundle()); it.cancel() }
        assertFalse(shadowOf(stopped).isDestroyed)
        tell { onProgress(60) }
        open()
        assertEquals(60, state().percent)
        tell { onSuccess() }
        assertEquals("READY", state().state.name)
        close()
        pass(2_000)
        for (each in listOf(used, well, stopped, second)) assertTrue(shadowOf(each).isDestroyed)
    }

    /** Whatever loads: a dictation that is cancelled switches the microphone off at once, and a recognizer that cannot do that has to go. */
    @Test fun aCancelledDictationIsOverWhateverLoads() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        close()
        for (broken in listOf(false, true)) {
            ShadowSpeechDownload.cancelled = 0
            ShadowSpeechDownload.cancelFails = broken
            val engine = OnDeviceSpeechEngine(app)
            engine.start("en-US", object : SpeechEngine.Listener {
                override fun onFinal(text: String) = Unit
                override fun onError(error: DictationError) = Unit
                override fun onPartial(text: String) = Unit
            })
            pass(SpeechConnection.REST_MILLIS)
            val used = recognizer()
            shadow().triggerOnReadyForSpeech(Bundle())
            engine.cancel()
            assertEquals(1, ShadowSpeechDownload.cancelled)
            // the stop overtook the start: a microphone that comes on after all is switched off again
            shadow().triggerOnReadyForSpeech(Bundle())
            assertEquals(if (ShadowSpeechDownload.cancelFails) 1 else 2, ShadowSpeechDownload.cancelled)
            assertEquals(broken, shadowOf(used).isDestroyed)
        }
    }

    /** Without the page a slow download has its time from the last thing it told, not from the tap. */
    @Test fun aSlowDownloadIsNotCutOff() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        close()
        pass(9 * 60_000L)
        tell { onProgress(50) }
        pass(9 * 60_000L)
        assertFalse(shadow().isDestroyed)
        pass(60_000L)
        assertTrue(shadow().isDestroyed)
        tell { onProgress(60) } // the service goes on without the connection: that must not hold later recognizers for ever
        pass(10 * 60_000L)
        assertFalse(SpeechPacks.keep(recognizer()))
    }

    /** The phone has German of Austria, and the pack for Germany is on its way: that one is not "ready" yet. */
    @Test fun anotherRegionIsNotThePackOnItsWay() {
        SpeechPacks.want(SpeechReport("de-DE", 13, SpeechLanguages(listOf("de-AT"), emptyList(), listOf("de-DE")), loadable = true))
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        tell { onProgress(20) }
        pass(10_000)
        has(installed = listOf("de-AT"), supported = listOf("de-DE"))
        assertEquals(20, state().percent)
        close()
        pass(3_000)
        assertFalse(shadow().isDestroyed)
        open()
        has(installed = listOf("de-AT", "de_DE"))
        assertEquals("READY", state().state.name)
    }

    /** The same before the recognizer told how far it is, with its own window in front in between: the page left and came back. */
    @Test fun anotherRegionIsNotThePackAfterTheQuestionEither() {
        SpeechPacks.want(SpeechReport("de-DE", 13, SpeechLanguages(listOf("de-AT"), emptyList(), listOf("de-DE")), loadable = true))
        open()
        close()
        open()
        has(installed = listOf("de-AT"), supported = listOf("de-DE"))
        assertEquals("MISSING", state().state.name)
        close()
        pass(3_000)
        assertFalse(shadow().isDestroyed, "the connection stays for the download")
        open()
        has(installed = listOf("de-AT", "de-DE"))
        assertEquals("READY", state().state.name)
    }

    /** A pack that was not there before the tap counts, whatever region the recognizer writes behind it. */
    @Test fun aPlannedPackMayArriveUnderAnotherRegion() {
        open("de-AT")
        has()
        load("de-AT")
        tell { onScheduled() }
        pass(10_000)
        assertEquals("PLANNED", state("de-AT").state.name)
        has(installed = listOf("de-DE"))
        assertEquals("READY", state("de-AT").state.name)
    }

    /** The microphone is tried while the pack loads: the page says so, and its button does not load it a second time. */
    @Test fun aPackOnItsWayIsNotLoadedTwice() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        assertFalse(SpeechPacks.isLoading("de-DE"), "nobody has said so yet")
        tell { onProgress(12) }
        close()
        assertTrue(SpeechPacks.isLoading("de-DE"))
        val report = SpeechReport("de-DE", 13, SpeechLanguages(listOf("en-US"), emptyList(), listOf("de-DE")), loadable = true)
        assertEquals(app.getString(R.string.agent_dictation_pack_loading, DictationProblem.languageName(app, "de-DE")),
            DictationProblem.of(app, DictationError.LANGUAGE_MISSING, report, voice = false).message)
        SpeechPacks.want(report)
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        assertEquals(12, state().percent)
        pass(121_000)
        assertFalse(SpeechPacks.isLoading("de-DE"), "stuck")
    }

    /** The page of the settings is closed long before a download has ended: nothing of it is held. */
    @Test fun thePageIsNotHeldByADownload() {
        val activity = object : android.content.ContextWrapper(app) { override fun getApplicationContext() = app }
        SpeechPacks.open(activity, listOf("de-DE")) { shown = it }
        looper.idle()
        has(supported = listOf("de-DE"))
        SpeechPacks.load(activity, "de-DE")
        looper.idle()
        close()
        for (name in listOf("page", "next")) assertNull(org.robolectric.util.ReflectionHelpers.getField(SpeechPacks, name), name)
    }

    /** The recognizer asks in its own window, and the owner goes back to his chat before the first per cent: the download goes on. */
    @Test fun aDownloadWithoutAnyProgressYetIsNotForgotten() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        close() // its window is in front
        open()
        has(supported = listOf("de-DE"))
        close()
        pass(60_000)
        assertFalse(shadow().isDestroyed)
        tell { onProgress(3) }
        open()
        assertEquals(3, state().percent)
    }

    /** The service was restarted: only the answer tells it, and the question is asked once more. */
    @Test fun aLostConnectionIsNoAnswer() {
        open()
        val first = recognizer()
        shadow().triggerSupportError(11)
        pass(100)
        assertEquals("ASKING", state().state.name)
        pass(SpeechConnection.REST_MILLIS)
        assertNotSame(first, recognizer())
        assertTrue(shadowOf(first).isDestroyed)
        val second = recognizer()
        shadow().triggerSupportError(11) // once only
        pass(100 + SpeechConnection.REST_MILLIS)
        assertSame(second, recognizer())
        assertEquals("UNKNOWN", state().state.name)
    }

    /** A recognizer that has German as "de-DE" only does not say so before its first pack. */
    @Test fun withoutListsTheUsualRegionIsLoaded() {
        open("de-AT")
        has()
        load("de-AT")
        assertEquals(listOf("de-AT"), ShadowSpeechDownload.asked)
        tell { onError(12) }
        assertEquals(listOf("de-AT", "de-DE"), ShadowSpeechDownload.asked)
        assertEquals("LOADING", state("de-AT").state.name)
        tell { onError(12) }
        assertEquals(SpeechPack(SpeechPack.State.FAILED, code = 12), state("de-AT"))
        assertEquals(2, ShadowSpeechDownload.asked.size)
    }

    @Test fun aPageThatComesBackAtOnceKeepsItsRecognizer() {
        open()
        val first = recognizer()
        close()
        pass(500)
        open()
        assertSame(first, recognizer())
        assertFalse(shadow().isDestroyed)
        close()
        pass(2_000)
        assertTrue(shadow().isDestroyed)
        open()
        assertSame(first, recognizer(), "the shared connection of the last one is still ending")
        pass(SpeechConnection.REST_MILLIS)
        assertNotSame(first, recognizer())
    }

    @Test fun aDownloadThatNeverEndsIsGivenUp() {
        open()
        load("de-DE")
        close()
        pass(9 * 60_000L)
        assertFalse(shadow().isDestroyed)
        pass(60_000L)
        assertTrue(shadow().isDestroyed)
    }

    /** The recognizer asks in a window of its own; a "no" there is told to nobody. The page comes back, and the lists say how it is. */
    @Test fun aRefusedWindowOfTheRecognizerLeavesNothingHanging() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        close() // its window is in front
        open()
        has(supported = listOf("de-DE"))
        assertEquals("MISSING", state().state.name)
        load("de-DE")
        close()
        open()
        has(pending = listOf("de-DE"), supported = listOf("de-DE"))
        assertEquals("PLANNED", state().state.name)
        tell { onProgress(3) } // said yes: it goes on
        assertEquals(3, state().percent)
    }

    /** The connection is gone and with it the one who told: the lists are looked at until the pack is there. */
    @Test fun aDownloadAfterALostConnectionIsSeen() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        tell { onProgress(12) }
        close()
        open()
        shadow().triggerSupportError(11)
        pass(100 + SpeechConnection.REST_MILLIS)
        has(supported = listOf("de-DE"))
        assertEquals("MISSING", state().state.name)
        pass(10_000)
        has(installed = listOf("de-DE"))
        assertEquals("READY", state().state.name)
    }

    /** "Planned" is only a hope when the recognizer does not tell what it does: it asks in its window, and the window may be blocked. */
    @Test fun whatNobodyPlannedIsNotPlannedForEver() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        tell { onError(SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS) }
        repeat(11) { pass(10_000); has(supported = listOf("de-DE")) }
        assertEquals("PLANNED", state().state.name)
        pass(10_000)
        has(supported = listOf("de-DE"))
        assertEquals(SpeechPack(SpeechPack.State.FAILED), state())
        load("de-DE")
        tell { onScheduled() } // this one was planned
        repeat(20) { pass(10_000); has(supported = listOf("de-DE")) }
        assertEquals("PLANNED", state().state.name)
    }

    /** The recognizer refused German and did not tell its languages: nothing is said about the others before it was asked. */
    @Test fun aReportWithoutListsSaysNothingAboutTheOthers() {
        SpeechPacks.want(SpeechReport("de-DE", 13, null, loadable = true))
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        assertEquals("ASKING", state("es-ES").state.name)
        pass(10_000)
        has(installed = listOf("es-ES"), supported = listOf("de-DE"))
        assertEquals("READY", state("es-ES").state.name)
    }

    /** A recognizer that never reached its service still holds the request and would send it with the next one. */
    @Test fun afterAFailedConnectionTheNextTapGetsANewRecognizer() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        val first = recognizer()
        shadow().triggerOnError(10)
        looper.idle()
        assertEquals(SpeechPack(SpeechPack.State.FAILED, code = 10), state())
        pass(SpeechConnection.REST_MILLIS)
        load("de-DE")
        assertNotSame(first, recognizer())
        assertTrue(shadowOf(first).isDestroyed)
    }

    /** It asks in its window and then loads without a word: the lists are looked at until the pack is there. */
    @Test fun aSilentDownloadAfterTheWindowIsSeen() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        tell { onError(SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS) }
        close()
        open()
        has(supported = listOf("de-DE"))
        assertEquals("MISSING", state().state.name)
        repeat(2) { pass(10_000); has(supported = listOf("de-DE")) }
        pass(10_000)
        has(installed = listOf("de-DE"))
        assertEquals("READY", state().state.name)
    }

    @Test fun aRecognizerThatLoadsSilentlyIsLookedAtUntilThePackIsThere() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        assertNull(shadow().latestModelDownloadIntent)
        tell { onError(SpeechRecognizer.ERROR_CANNOT_LISTEN_TO_DOWNLOAD_EVENTS) } // nothing was started: once more without a listener
        assertEquals("de-DE", shadow().latestModelDownloadIntent?.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals("PLANNED", state().state.name)
        pass(10_000)
        has(supported = listOf("de-DE"))
        assertEquals("PLANNED", state().state.name)
        pass(10_000)
        has(installed = listOf("de-DE"))
        assertEquals("READY", state().state.name)
    }

    @Test fun aPackTheSystemLoadsLaterIsPlanned() {
        open()
        has(supported = listOf("de-DE"))
        load("de-DE")
        tell { onScheduled() } // "there will be no further updates on this listener"
        assertEquals("PLANNED", state().state.name)
        pass(10_000)
        has(pending = listOf("de-DE"))
        assertEquals("PLANNED", state().state.name)
        pass(10_000)
        has(installed = listOf("de-DE"))
        assertEquals("READY", state().state.name)
    }

    /** Only the listener of the recognizer itself hears that it cannot be reached. */
    @Test fun aRecognizerThatCannotBeReachedIsSaid() {
        open()
        load("de-DE")
        shadow().triggerOnError(10)
        looper.idle()
        assertEquals(SpeechPack(SpeechPack.State.FAILED, code = 10), state())
    }

    /** The tap on the page of the dictation is the consent: the settings, opened by it, load that pack at once, and only then. */
    @Test fun theTapOnThePageOfTheDictationLoadsOnce() {
        val lists = SpeechLanguages(listOf("en-US"), emptyList(), listOf("de-DE", "es-ES"))
        SpeechPacks.want(SpeechReport("de-DE", 13, lists, loadable = true))
        pass(1_000)
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        assertEquals(mapOf("de-DE" to "LOADING", "en-US" to "READY", "es-ES" to "MISSING"), states())
        tell { onSuccess() }
        pass(20_000)
        assertEquals("READY", state().state.name)
        close()
        pass(3_000)
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        close()

        SpeechPacks.want(SpeechReport("de-DE", 13, lists, loadable = true))
        pass(31_000)
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked, "a tap of long ago")
        close()
        SpeechPacks.want(SpeechReport("fr-FR", 13, lists, loadable = true))
        open()
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked, "a language without a layout")
    }
}
