// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.os.Looper
import android.speech.ModelDownloadListener
import android.speech.RecognitionSupport
import android.speech.SpeechRecognizer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.lifecycle.Lifecycle
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.settings.screens.PLAN_ROW_TAG
import helium314.keyboard.settings.screens.SettingsArea
import helium314.keyboard.settings.screens.SettingsPlan
import helium314.keyboard.settings.screens.SettingsSearch
import helium314.keyboard.settings.screens.dictationAvailable
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Stage 135: the rows "Sprachpaket …" of the group "Diktat", on the owner's layouts and a recognizer that answers like the one of a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de-w390dp-h2400dp-xhdpi", shadows = [ShadowSpeechDownload::class])
class SettingsSpeechPacksTest : SettingsPageTest(SettingsArea.AI) {
    private val realCheck = dictationAvailable
    private val looper get() = shadowOf(Looper.getMainLooper())

    @Before fun aPhoneWithARecognizer() {
        dictationAvailable = { true }
        ShadowSpeechRecognizer.reset()
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        ShadowSpeechDownload.reset()
        SpeechPacks.want(null)
        looper.idleFor(Duration.ofMillis(SpeechConnection.rest()))
    }

    @After fun reset() {
        dictationAvailable = realCheck
        SpeechPacks.close()
        looper.idleFor(Duration.ofMinutes(11))
        ShadowSpeechRecognizer.reset()
        ShadowSpeechDownload.reset()
    }

    /** The owner's layouts: German and Spanish without a region. With a second one for English, which needs no second pack. */
    private fun layouts() {
        prepare()
        for (tag in listOf("de", "en-US", "es")) SubtypeSettings.addEnabledSubtype(prefs, SubtypeSettings.getResourceSubtypesForLocale(tag.constructLocale()).first())
        SubtypeSettings.addEnabledSubtype(prefs, SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype("en-US".constructLocale(), "dvorak", true))
        assertEquals(listOf("de", "en-US", "en-US", "es"), SubtypeSettings.getEnabledSubtypes().map { it.locale().toLanguageTag() })
        assertEquals(listOf("de-DE", "en-US", "es-ES"), SpeechLanguage.ofLayouts())
    }

    private fun has(installed: List<String>, supported: List<String>) {
        shadowOf(assertNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer(), "nobody is asked")).triggerSupportResult(RecognitionSupport.Builder()
            .setInstalledOnDeviceLanguages(installed).setPendingOnDeviceLanguages(emptyList()).setSupportedOnDeviceLanguages(supported).build())
        settle()
    }
    private fun tell(act: ModelDownloadListener.() -> Unit) { ShadowSpeechDownload.listeners.last()(act); settle() }
    private fun settle() { looper.idle(); compose.waitForIdle() }

    /** The row of a language is one node with all its texts. */
    private fun pack(name: String) = compose.onNode(hasText("Sprachpaket $name"))
    private fun loads(name: String) = pack(name).fetchSemanticsNode().config.contains(SemanticsActions.OnClick)
    private fun load(name: String) { pack(name).fetchSemanticsNode().config[SemanticsActions.OnClick].action!!(); settle() }

    @Test fun eachLanguageOfTheLayoutsHasItsPack() {
        layouts()
        page()
        open("dictation")
        assertTrue(listOf("Deutsch", "Englisch", "Spanisch").none(::loads), "nothing is known yet")
        has(installed = listOf("en-US"), supported = listOf("de-DE", "en-US"))
        pack("Englisch").assert(hasText("Das Diktat geht ohne Internet"))
        pack("Deutsch").assert(hasText("Noch nicht auf diesem Telefon")).assert(hasText("Laden"))
        pack("Spanisch").assert(hasText("Die Spracherkennung dieses Telefons kennt die Sprache nicht"))
        assertEquals(listOf(true, false, false), listOf("Deutsch", "Englisch", "Spanisch").map(::loads))
        assertEquals(emptyList(), ShadowSpeechDownload.asked, "nothing is loaded without a tap")

        load("Deutsch")
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        pack("Deutsch").assert(hasText("Wird geladen …"))
        assertTrue(!loads("Deutsch"), "one tap is enough")
        tell { onProgress(40) }
        pack("Deutsch").assert(hasText("40 %"))
        tell { onError(SpeechRecognizer.ERROR_NETWORK) }
        pack("Deutsch").assert(hasText("Nicht geladen, Meldung 2")).assert(hasText("Noch einmal"))
        load("Deutsch")
        tell { onSuccess() }
        pack("Deutsch").assert(hasText("Das Diktat geht ohne Internet"))
        assertEquals(listOf("de-DE", "de-DE"), ShadowSpeechDownload.asked)
    }

    @Test fun aRecognizerThatDoesNotAnswerIsSaid() {
        layouts()
        page()
        open("dictation")
        has(installed = emptyList(), supported = listOf("de-DE"))
        load("Deutsch")
        repeat(3) { looper.idleFor(Duration.ofSeconds(10)); has(installed = emptyList(), supported = listOf("de-DE")) }
        pack("Deutsch").assert(hasText("Vom Laden kam keine Rückmeldung")).assert(hasText("Noch einmal"))
        assertTrue(loads("Deutsch"))
    }

    /** Nothing of the recognizer stays when the page is left. */
    @Test fun aPageOutOfSightLetsTheRecognizerGo() {
        layouts()
        page()
        open("dictation")
        val asked = shadowOf(assertNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer()))
        has(installed = listOf("en-US"), supported = listOf("de-DE"))
        looper.idleFor(Duration.ofSeconds(5))
        assertTrue(!asked.isDestroyed, "the page is open")
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        looper.idleFor(Duration.ofSeconds(5))
        assertTrue(asked.isDestroyed)
    }

    /** Two packs of one language are told apart by their regions. */
    @Test fun twoRegionsOfOneLanguageHaveTheirNames() {
        layouts()
        val swiss = SubtypeSettings.getResourceSubtypesForLocale("de-CH".constructLocale()).first()
        SubtypeSettings.addEnabledSubtype(prefs, swiss)
        try {
            page()
            open("dictation")
            for (name in listOf("Deutsch (Deutschland)", "Deutsch (Schweiz)", "Englisch", "Spanisch")) pack(name).assertExists()
        } finally { SubtypeSettings.removeEnabledSubtype(app, swiss) }
    }

    /** The tap on "Sprachpaket laden" on the page of the dictation leads here, and the pack is on its way. */
    @Test fun theLinkOfTheDictationOpensTheRowAndLoads() {
        layouts()
        SpeechPacks.want(SpeechReport("de-DE", 13, SpeechLanguages(listOf("en-US"), emptyList(), listOf("de-DE", "es-ES")), loadable = true))
        page(at = "dictation_pack")
        settle()
        assertTrue(hasRow("dictation_pack"), "the group is open")
        assertEquals(listOf("de-DE"), ShadowSpeechDownload.asked)
        pack("Deutsch").assert(hasText("Wird geladen …"))
        pack("Spanisch").assert(hasText("Laden"))
        assertEquals(1, compose.onAllNodes(hasTestTag(PLAN_ROW_TAG + "dictation_pack")).fetchSemanticsNodes().size)
    }

    @Test fun theSearchFindsThePackByItsLanguage() {
        layouts()
        val place = SettingsPlan.route(SettingsArea.AI, "dictation_pack")
        for (term in listOf("Sprachpaket", "Spanisch")) assertTrue(place in SettingsSearch(app).find(term).map { it.route }, term)
    }

    @Test fun withoutARecognizerThereIsNothingToLoad() {
        layouts()
        dictationAvailable = { false }
        page()
        open("dictation")
        assertTrue(!hasRow("dictation_pack"))
        assertEquals(null, ShadowSpeechRecognizer.getLatestSpeechRecognizer())
    }
}
