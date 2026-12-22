// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.children
import androidx.core.view.isVisible
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockPanel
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
import org.robolectric.Shadows.shadowOf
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
    override fun getCurrentInputEditorInfo(): EditorInfo = super.getCurrentInputEditorInfo() ?: EditorInfo()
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

    /** The input view in a window: only there a page or the keys count as shown. */
    private fun shownInputView() = inputView().also { Robolectric.buildActivity(android.app.Activity::class.java).setup().get().setContentView(it) }

    @Test fun theKeyboardWindowAppearingOpensThePlate() {
        inputView()
        val painter = assertNotNull(KeyboardSwitcher.getInstance().mainKeyboardView?.blockPainter, "Block look")
        assertFalse(painter.needsNextFrame(), "nothing moves before")
        ime.onWindowShown()
        assertTrue(painter.needsNextFrame(), "the plate opens")
        ShadowSystemClock.advanceBy(Duration.ofMillis(1000))
        assertFalse(painter.needsNextFrame(), "and comes to rest")
    }

    /** Stage 131: the emoji page and the clipboard come up in place of the keys, and the keys open their joints again when they are back. */
    @Test fun aPageComesUpAndTheKeysOpenAgain() {
        val view = shownInputView()
        val switcher = KeyboardSwitcher.getInstance()
        val painter = assertNotNull(switcher.mainKeyboardView?.blockPainter, "Block look")
        fun entering(page: View) = page.alpha < 0.05f && page.translationY > 0f
        fun atRest(page: View) = page.alpha == 1f && page.translationY == 0f
        val header = view.findViewById<ViewGroup>(R.id.clipboard_strip)
        for ((id, open) in listOf(R.id.emoji_palettes_view to switcher::setEmojiKeyboard, R.id.clipboard_history_view to switcher::setClipboardKeyboard)) {
            val page = view.findViewById<View>(id)
            ShadowSystemClock.advanceBy(Duration.ofMillis(1000))
            assertFalse(painter.needsNextFrame())
            open()
            assertTrue(page.isVisible && entering(page), "the page starts below and see-through")
            if (id == R.id.clipboard_history_view) assertTrue(entering(header.getChildAt(0)) && entering(header.getChildAt(1)))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700))
            assertTrue(atRest(page) && header.children.all(::atRest))
            // review of stage 131: a finger puts a page that is still coming up in place before its rows are looked for
            BlockPanel.enter(page)
            assertTrue(entering(page))
            val down = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_DOWN, 1f, 1f, 0)
            view.dispatchTouchEvent(down)
            down.recycle()
            assertTrue(atRest(page))
            open() // already open: nothing moves again
            assertTrue(atRest(page))
            switcher.resetKeyboardStateToAlphabet()
            assertFalse(page.isVisible)
            assertTrue(painter.needsNextFrame(), "the keys open their joints")
        }
    }

    /** A page over the keys (agent, prompts, calculator, characters) moves the same way; without system animations nothing does. */
    @Test fun aPageOverTheKeysComesUpAndTheKeysOpenAgain() {
        val view = shownInputView()
        val painter = assertNotNull(KeyboardSwitcher.getInstance().mainKeyboardView?.blockPainter, "Block look")
        val page = view.findViewById<View>(R.id.agent_calculator)
        page.visibility = View.VISIBLE
        assertTrue(page.alpha < 0.05f && page.translationY > 0f)
        page.visibility = View.GONE // closed half way
        assertTrue(painter.needsNextFrame())
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(700))
        assertTrue(page.alpha == 1f && page.translationY == 0f, "never left see-through")
        assertFalse(painter.needsNextFrame())
        animations(false)
        page.visibility = View.VISIBLE
        assertEquals(1f, page.alpha)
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
