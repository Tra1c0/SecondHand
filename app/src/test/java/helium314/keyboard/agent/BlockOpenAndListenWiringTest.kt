// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSpeechRecognizer
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** An input method whose input view counts as shown, as on a device when the keyboard window appears. */
class ShownLatinIME : LatinIME() {
    override fun isInputViewShown() = true
}

/**
 * Stage 115c, part 3: the hooks of the Block look outside its views. The keyboard window appearing starts the opening of the plate
 * ([LatinIME.onWindowShown]); the loudness goes from the recognizer through the dictation to the bars of the panel.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class BlockOpenAndListenWiringTest {
    private val ime = Robolectric.setupService(ShownLatinIME::class.java)

    @Before fun block() {
        animations(true)
        ime.prefs().edit().clear().commit()
        ime.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        FlatPreset(ime, BlockStyle.Look.WEIN.theme).apply()
        reload()
    }

    @After fun restoreDefaults() {
        animations(true)
        ime.prefs().edit().clear().commit()
        reload()
        ShadowSpeechRecognizer.reset()
    }

    private fun reload() = Settings.getInstance().loadSettings(ime, Locale.GERMANY, InputAttributes(EditorInfo(), false, ime.packageName))

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(ime.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun inputView(): View {
        val switcher = KeyboardSwitcher.getInstance()
        val view = switcher.onCreateInputView(ime, true)
        switcher.reloadMainKeyboard()
        return view
    }

    @Test fun theKeyboardWindowAppearingOpensThePlate() {
        inputView()
        val painter = assertNotNull(KeyboardSwitcher.getInstance().mainKeyboardView?.blockPainter, "Block look")
        assertFalse(painter.needsNextFrame(), "nothing moves before")
        ime.onWindowShown()
        assertTrue(painter.needsNextFrame(), "the plate opens")
        ShadowSystemClock.advanceBy(Duration.ofMillis(1000))
        assertFalse(painter.needsNextFrame(), "and comes to rest")
    }

    @Test fun theControllerPassesTheLoudnessToTheBars() {
        val view = inputView()
        val controller = ime.agentEditorController
        controller.attach(view)
        val bar = assertNotNull(view.findViewById<AgentPanelView>(R.id.agent_panel).listenBar, "the bar of the Block look")
        controller.dictationUi.listening("")
        assertTrue(bar.listening)
        bar.measure(View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        bar.layout(0, 0, bar.measuredWidth, bar.measuredHeight)
        fun frames(n: Int): Float {
            var most = 0f
            repeat(n) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(16))
                bar.draw(Canvas(Bitmap.createBitmap(bar.width, bar.height, Bitmap.Config.ARGB_8888)))
                most = maxOf(most, bar.heights.max())
            }
            return most
        }
        val quiet = frames(30)
        controller.dictationUi.level(10f)
        val loud = frames(30)
        assertTrue(quiet < 0.35f && loud > 0.6f, "the bars follow the loudness: quiet $quiet, loud $loud")
    }

    @Test fun theRecognizerReportsItsLoudnessOnlyWhileItIsTheCurrentOne() {
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
        val engine = OnDeviceSpeechEngine(RuntimeEnvironment.getApplication())
        val levels = mutableListOf<Float>()
        val listener = object : SpeechEngine.Listener {
            override fun onPartial(text: String) = Unit
            override fun onFinal(text: String) = Unit
            override fun onError(error: DictationError) = Unit
            override fun onLevel(rmsdB: Float) { levels.add(rmsdB) }
        }
        engine.start("de-DE", listener)
        val first = assertNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        Shadow.extract<ShadowSpeechRecognizer>(first).triggerOnRmsChanged(4.5f)
        engine.cancel()
        Shadow.extract<ShadowSpeechRecognizer>(first).triggerOnRmsChanged(7f) // gone: nothing more from it
        assertEquals(listOf(4.5f), levels)
    }
}
