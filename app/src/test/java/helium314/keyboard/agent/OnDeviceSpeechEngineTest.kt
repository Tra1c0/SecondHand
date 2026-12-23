// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionSupport
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSpeechRecognizer
import org.robolectric.util.ReflectionHelpers
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Stage 135 (owner: "Das Mic leitet mich auf diese Seite weiter"): his phone has a recognizer and refuses the language. What the
 * engine does about it, and that it never waits for a recognizer that does not answer. The platform rules come from the code of
 * Android 16: a refusal is code 12 (unknown) or 13 (its pack is missing), the lists may be missing or come after an error, and
 * a recognizer that is started in the moment another one of the app is destroyed loses its connection (code 11).
 */
@RunWith(RobolectricTestRunner::class)
class OnDeviceSpeechEngineTest {
    private val engine = OnDeviceSpeechEngine(RuntimeEnvironment.getApplication())
    private val events = mutableListOf<String>()
    private val listener = object : SpeechEngine.Listener {
        override fun onReady() { events += "ready" }
        override fun onWaiting() { events += "waiting" }
        override fun onPartial(text: String) { events += "partial:$text" }
        override fun onFinal(text: String) { events += "final:$text" }
        override fun onError(error: DictationError) { events += "error:$error" }
    }

    @Before fun setUp() {
        ShadowSpeechRecognizer.reset()
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        looper.idleFor(Duration.ofMillis(SpeechConnection.rest())) // the recognizer of the test before is gone
    }

    @After fun tearDown() {
        engine.cancel()
        ShadowSpeechRecognizer.reset()
    }

    private val looper get() = shadowOf(Looper.getMainLooper())
    private fun recognizer(): SpeechRecognizer = assertNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer(), "nobody listens")
    private fun shadow(): ShadowSpeechRecognizer = shadowOf(recognizer())
    private fun asked() = shadow().lastRecognizerIntent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE)
    private fun words(text: String) = Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) }

    private fun start(tag: String = "de-DE") {
        engine.start(tag, listener)
        looper.idle()
    }

    private fun refuse(code: Int) { shadow().triggerOnError(code); looper.idle() }

    /** The phone's lists of languages, as the service answers. */
    private fun has(installed: List<String> = emptyList(), pending: List<String> = emptyList(), supported: List<String> = emptyList()) {
        shadow().triggerSupportResult(RecognitionSupport.Builder().setInstalledOnDeviceLanguages(installed)
            .setPendingOnDeviceLanguages(pending).setSupportedOnDeviceLanguages(supported).build())
        looper.idle()
    }

    @Test fun aRefusedRegionIsReplacedByTheOneThePhoneHas() {
        for ((code, wanted, there) in listOf(Triple(12, "es-ES", "es-MX"), Triple(13, "de-DE", "de-AT"))) {
            events.clear()
            start(wanted)
            assertEquals(wanted, asked())
            val first = recognizer()
            refuse(code)
            assertEquals(emptyList(), events, "the refusal is not the last word")
            has(installed = listOf("en-US", there))
            assertSame(first, recognizer(), "a second recognizer would lose the connection the first one takes along")
            assertFalse(shadow().isDestroyed)
            assertEquals(there, asked())
            shadow().triggerOnReadyForSpeech(Bundle())
            shadow().triggerOnPartialResults(words("servus"))
            shadow().triggerOnResults(words("Servus"))
            looper.idle()
            assertEquals(listOf("ready", "partial:servus", "final:Servus"), events)
            assertTrue(shadow().isDestroyed)
            settle()
        }
    }

    @Test fun whatThePhoneHasIsAskedForAtOnceTheNextTime() {
        start("de-DE")
        refuse(13)
        has(installed = listOf("de-AT"))
        engine.cancel()
        settle()
        start("de-DE")
        assertEquals("de-AT", asked())
        refuse(13) // taken from the phone meanwhile
        has(supported = listOf("de-AT", "de-DE"))
        assertEquals(listOf("error:LANGUAGE_MISSING"), events)
        assertEquals("de-DE", assertNotNull(engine.report).pack, "the pack of the language that was wanted")
        settle()
        start("de-DE")
        assertEquals("de-DE", asked())
    }

    @Test fun aDayLaterTheWantedRegionIsAskedForAgain() {
        start("de-DE")
        refuse(13)
        has(installed = listOf("de-AT"))
        engine.cancel()
        looper.idleFor(Duration.ofHours(23))
        start("de-DE")
        assertEquals("de-AT", asked())
        engine.cancel()
        looper.idleFor(Duration.ofHours(1))
        start("de-DE")
        assertEquals("de-DE", asked(), "its pack may have come meanwhile")
    }

    @Test fun aLanguageIsTriedTwiceAtMost() {
        start()
        refuse(13)
        has(installed = listOf("de-AT"))
        refuse(13)
        assertEquals(listOf("error:LANGUAGE_MISSING"), events)
        assertTrue(shadow().isDestroyed)
    }

    /** The picture of the page has to show what was really asked for. */
    @Test fun theReportNamesTheLastTry() {
        start()
        refuse(13)
        has(installed = listOf("de-AT"))
        refuse(12)
        val report = assertNotNull(engine.report)
        assertEquals(listOf("de-DE", "de-AT"), listOf(report.asked, report.tried))
        assertEquals(12, report.code)
        assertEquals("de-DE", report.pack, "the one that the recognizer knows")
        assertEquals("error:LANGUAGE_MISSING", events.last())
        settle()
        start()
        assertEquals("de-DE", asked(), "what was refused is not taken again")
        refuse(12)
        has(installed = listOf("de-AT"))
        refuse(13)
        assertEquals("de-AT", assertNotNull(engine.report).pack, "no button that asks for the one it does not know")
        settle()
        start()
        refuse(12)
        has(installed = listOf("de-AT"))
        refuse(12)
        assertNull(assertNotNull(engine.report).pack)
        assertEquals("error:LANGUAGE", events.last())
        settle()
        start()
        refuse(13)
        has(installed = listOf("de-AT"))
        refuse(3)
        assertEquals("de-AT", assertNotNull(engine.report).tried)
    }

    /** The recognizer may say that it listens before it refuses. */
    @Test fun aRefusalAfterTheMicrophoneCameOnDoesNotShortenTheSecondTry() {
        start()
        shadow().triggerOnReadyForSpeech(Bundle())
        refuse(13)
        assertEquals(listOf("ready", "waiting"), events, "nobody listens while the languages are asked for")
        has(installed = listOf("de-AT"))
        assertEquals("de-AT", asked())
        shadow().triggerOnReadyForSpeech(Bundle())
        looper.idleFor(Duration.ofMinutes(1))
        assertEquals(listOf("ready", "waiting", "ready"), events)
        assertFalse(shadow().isDestroyed)
    }

    @Test fun afterDoneTheMicrophoneStaysOff() {
        start()
        shadow().triggerOnReadyForSpeech(Bundle())
        engine.stop()
        refuse(13)
        has(installed = listOf("de-AT"))
        assertEquals("de-DE", asked())
        assertEquals(listOf("ready", "waiting", "error:NO_SPEECH"), events)
        assertTrue(shadow().isDestroyed)
        settle()
        start()
        assertEquals("de-AT", asked(), "the next time it goes at once")
    }

    /** An Austrian phone asks for "de-AT"; a recognizer that has German as "de-DE" only does not say so before its first pack. */
    @Test fun withoutListsTheUsualRegionIsTried() {
        start("de-AT")
        refuse(12)
        has()
        assertEquals("de-DE", asked())
        assertEquals(emptyList(), events)
        refuse(13)
        assertEquals(listOf("error:LANGUAGE_MISSING"), events)
        assertEquals(listOf<String?>("de-AT", "de-DE"), assertNotNull(engine.report).run { listOf(asked, pack) })
        settle()
        events.clear()
        start("de-AT")
        refuse(13) // it knows this one
        has()
        assertEquals("de-AT", asked())
        assertEquals("de-AT", assertNotNull(engine.report).pack)
    }

    @Test fun aMissingPackIsNamedAsThePhoneNamesIt() {
        start()
        refuse(13)
        has(installed = listOf("en-US"), supported = listOf("fr-FR", "de-DE"))
        assertEquals(listOf("error:LANGUAGE_MISSING"), events)
        assertTrue(shadow().isDestroyed)
        val report = assertNotNull(engine.report)
        assertEquals("de-DE", report.asked)
        assertEquals(13, report.code)
        assertEquals("de-DE", report.pack)
        assertFalse(report.loading)
        assertEquals(listOf("en-US"), assertNotNull(report.languages).installed)
    }

    @Test fun aPackThatIsBeingLoadedIsNotMissing() {
        start()
        refuse(13)
        has(installed = listOf("en-US"), pending = listOf("de-DE"))
        assertEquals(listOf("error:LANGUAGE_MISSING"), events)
        assertTrue(assertNotNull(engine.report).loading)
    }

    /** Google's recognizer lists nothing before the first pack is loaded: no answer says nothing about the language. */
    @Test fun withoutListsTheUsualPackIsOffered() {
        for (code in listOf(12, 13)) for (answer in listOf<() -> Unit>({ has() }, { shadow().triggerSupportError(14) }, { })) {
            events.clear()
            start("es-ES")
            refuse(code)
            answer()
            looper.idleFor(Duration.ofSeconds(4))
            assertEquals(listOf("error:LANGUAGE_MISSING"), events)
            assertEquals("es-ES", assertNotNull(engine.report).pack)
            settle()
        }
    }

    @Test fun aLanguageThePhoneDoesNotKnowIsNotOffered() {
        start()
        refuse(12)
        has(installed = listOf("en-US"), supported = listOf("fr-FR", "it-IT"))
        assertEquals(listOf("error:LANGUAGE"), events)
        assertNull(assertNotNull(engine.report).pack)
    }

    /** Google's service answers twice, with an error and with the lists. */
    @Test fun theListsWinOverAnErrorThatComesFirst() {
        start()
        refuse(13)
        shadow().triggerSupportError(14)
        has(installed = listOf("de-CH"))
        looper.idleFor(Duration.ofSeconds(4))
        assertEquals("de-CH", asked())
        assertEquals(emptyList(), events)
    }

    @Test fun cancelDuringTheQuestionEndsEverything() {
        start()
        refuse(13)
        engine.cancel()
        assertTrue(shadow().isDestroyed)
        has(installed = listOf("de-AT"))
        looper.idleFor(Duration.ofSeconds(30))
        assertEquals("de-DE", asked(), "nobody listens after a cancel")
        assertEquals(emptyList(), events)
    }

    @Test fun doneBeforeAnyoneListensEndsAtOnce() {
        start()
        refuse(13) // the languages are being asked for
        engine.stop()
        assertEquals(listOf("error:NO_SPEECH"), events)
        has(installed = listOf("de-AT"))
        looper.idleFor(Duration.ofSeconds(30))
        assertEquals(listOf("error:NO_SPEECH"), events)
        assertTrue(shadow().isDestroyed)
    }

    /** A service that cannot be reached answers nothing at all: the page must not say "listening" for ever. */
    @Test fun aRecognizerWithoutASignOfLifeIsGivenUp() {
        start()
        looper.idleFor(Duration.ofSeconds(14))
        assertEquals(emptyList(), events)
        looper.idleFor(Duration.ofSeconds(2))
        assertEquals(listOf("error:FAILED"), events)
        assertTrue(shadow().isDestroyed)
    }

    @Test fun aRecognizerThatListensMayTakeItsTime() {
        start()
        shadow().triggerOnReadyForSpeech(Bundle())
        shadow().triggerOnRmsChanged(1f)
        looper.idleFor(Duration.ofMinutes(2))
        assertEquals(listOf("ready"), events)
        assertFalse(shadow().isDestroyed)
    }

    @Test fun afterTheEndOfTheSpeechAnAnswerIsDue() {
        start()
        shadow().triggerOnPartialResults(words("guten"))
        shadow().triggerOnEndOfSpeech()
        looper.idleFor(Duration.ofSeconds(10))
        shadow().triggerOnPartialResults(words("guten Morgen")) // still at work
        looper.idleFor(Duration.ofSeconds(10))
        assertEquals(listOf("ready", "partial:guten", "partial:guten Morgen"), events)
        looper.idleFor(Duration.ofSeconds(6))
        assertEquals("final:guten Morgen", events.last())
    }

    @Test fun wordsThatWereShownDoNotGetLost() {
        for (end in listOf<() -> Unit>({ shadow().triggerOnResults(words("")) }, { shadow().triggerOnResults(Bundle()) }, { refuse(7) })) {
            events.clear()
            start()
            shadow().triggerOnPartialResults(words("guten Morgen"))
            shadow().triggerOnPartialResults(words(" "))
            end()
            looper.idle()
            assertEquals(listOf("ready", "partial:guten Morgen", "partial:guten Morgen", "final:guten Morgen"), events)
            settle()
        }
    }

    /** Allowing the microphone once more is no help when the keyboard may use it and the recognizer may not. */
    @Test fun aRecognizerWithoutAMicrophoneIsNotAMissingPermissionOfTheKeyboard() {
        start()
        refuse(9)
        assertEquals(listOf("error:PERMISSION"), events)
        settle()
        events.clear()
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.RECORD_AUDIO)
        start()
        refuse(9)
        assertEquals(listOf("error:FAILED"), events)
        assertEquals(9, assertNotNull(engine.report).code)
    }

    /** Android 16 says "too many requests" (10) also when the service it is set to is missing or switched off: the page needs the number. */
    @Test fun theNumberOfTheAnswerIsKept() {
        for ((code, error) in mapOf(8 to "BUSY", 10 to "BUSY", 7 to "NO_SPEECH", 2 to "FAILED")) {
            events.clear()
            start()
            refuse(code)
            assertEquals(listOf("error:$error"), events)
            assertEquals(code, assertNotNull(engine.report).code)
            settle()
        }
    }

    @Test fun aConnectionLostBeforeTheFirstWordIsTriedOnceMore() {
        start()
        val first = recognizer()
        refuse(11)
        assertTrue(shadowOf(first).isDestroyed)
        assertSame(first, recognizer(), "a new one at once would lose its connection too")
        settle()
        assertNotSame(first, recognizer())
        assertEquals("de-DE", asked())
        assertEquals(emptyList(), events)
        refuse(11)
        settle()
        assertEquals(listOf("error:FAILED"), events)
        assertEquals(11, assertNotNull(engine.report).code)
    }

    @Test fun aConnectionLostWhileListeningIsAnError() {
        start()
        shadow().triggerOnReadyForSpeech(Bundle())
        refuse(11)
        settle()
        assertEquals(listOf("ready", "error:FAILED"), events) // starting again would drop what was said without a word
    }

    @Test fun aNewStartWaitsUntilTheOldRecognizerIsGone() {
        start()
        val first = recognizer()
        engine.cancel()
        start("en-US")
        assertSame(first, recognizer())
        settle()
        assertNotSame(first, recognizer())
        assertEquals("en-US", asked())
        engine.cancel()
        start("es-ES")
        engine.cancel() // while it waits
        val second = recognizer()
        settle()
        assertSame(second, recognizer())
    }

    /** Android 12 can neither list nor load languages. */
    @Test fun withoutTheListsOfAndroid13ARefusalIsFinal() {
        val sdk = Build.VERSION.SDK_INT
        start()
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 32)
        try {
            refuse(13)
            assertEquals(listOf("error:LANGUAGE"), events)
            assertNull(assertNotNull(engine.report).pack)
        } finally { ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", sdk) }
    }

    /** It does not say either that it has German as "de-DE" only: a phone set to Austrian German tries that one too, once. */
    @Test fun onAndroid12TheUsualRegionIsTriedToo() {
        val sdk = Build.VERSION.SDK_INT
        start("de-AT")
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 32)
        try {
            refuse(12)
            assertEquals("de-DE", asked())
            assertEquals(emptyList(), events)
            refuse(12)
            assertEquals(listOf("error:LANGUAGE"), events)
        } finally { ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", sdk) }
    }

    /** The connection of a destroyed recognizer is gone after a moment. */
    private fun settle() = looper.idleFor(Duration.ofMillis(SpeechConnection.REST_MILLIS))
}
