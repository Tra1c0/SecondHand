// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.View
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.KeyboardTheme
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.time.Duration
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Stage 115c, part 3: the lit bar of the Block look while the microphone is on ("Ich höre zu"), drawn at the size of the reference
 * (1200 px, one unit of the preview is 1200 / 390 px): it grows from its end, the words fade in, 18 bars follow the loudness. Pictures
 * go to build/reports/block-style/. Nothing here has been seen on a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w369dp-h821dp-520dpi", shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class BlockListenBarTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val context get() = ContextThemeWrapper(latinIME, R.style.KeyboardTheme_Flat)
    private val palette = BlockStyle.palette(BlockStyle.Look.WEIN)
    private val unit = WIDTH / 390f
    private fun u(units: Float) = units * unit

    @Before fun block() = look(BlockStyle.Look.WEIN.theme)

    @After fun restoreDefaults() {
        animations(true)
        latinIME.prefs().edit().clear().commit()
        reload()
    }

    private fun look(theme: String?) {
        animations(false)
        latinIME.prefs().edit().clear().commit()
        latinIME.getSharedPreferences(FlatPreset.BACKUP_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        FlatPreset(latinIME, theme ?: KeyboardTheme.THEME_FLAT_BLACK).apply()
        reload()
    }

    private fun reload() =
        Settings.getInstance().loadSettings(latinIME, Locale.GERMANY, InputAttributes(EditorInfo(), false, latinIME.packageName))

    private fun animations(on: Boolean) = android.provider.Settings.Global.putFloat(latinIME.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, if (on) 1f else 0f)

    private fun advance(ms: Long) = ShadowSystemClock.advanceBy(Duration.ofMillis(ms))

    private fun near(a: Int, b: Int, tolerance: Int = 6) =
        abs(Color.red(a) - Color.red(b)) <= tolerance && abs(Color.green(a) - Color.green(b)) <= tolerance && abs(Color.blue(a) - Color.blue(b)) <= tolerance

    private fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

    private class Panel(val panel: AgentPanelView, val bar: BlockListenBar)

    private fun panel(): Panel {
        val panel = AgentPanelView(context)
        panel.layoutDirection = View.LAYOUT_DIRECTION_LTR
        val bar = assertNotNull(panel.listenBar, "the Block look has the bar")
        bar.layoutDirection = View.LAYOUT_DIRECTION_LTR
        return Panel(panel, bar)
    }

    private fun layOut(p: Panel) {
        p.panel.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.AT_MOST))
        p.panel.layout(0, 0, WIDTH, p.panel.measuredHeight)
    }

    private fun draw(bar: BlockListenBar, name: String? = null): Bitmap {
        val picture = Bitmap.createBitmap(bar.width, bar.height, Bitmap.Config.ARGB_8888).apply { eraseColor(palette.ground) }
        bar.draw(Canvas(picture))
        if (name != null) File("build/reports/block-style").apply { mkdirs() }.resolve(name).outputStream()
            .use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return picture
    }

    /** The width of the stone: from its first pixel on the middle row to the end of the bar. */
    private fun litWidth(picture: Bitmap): Int {
        val first = (0 until picture.width).firstOrNull { !near(picture.getPixel(it, picture.height / 2), palette.ground) } ?: return 0
        return picture.width - first
    }

    private fun count(picture: Bitmap, left: Int, right: Int, colour: Int): Int {
        var n = 0
        for (y in 0 until picture.height) for (x in left until right) if (near(picture.getPixel(x, y), colour, 10)) n++
        return n
    }

    @Test fun whileTheMicrophoneIsOnALitBarGrowsFromTheEndWithWordsAndLevelBars() {
        animations(true)
        val p = panel()
        assertEquals(View.GONE, p.bar.visibility)
        p.panel.showDictationListening("")
        layOut(p)
        assertTrue(p.bar.listening)
        assertEquals(View.VISIBLE, p.bar.visibility)
        assertTrue(abs(p.bar.height - u(42f)) <= 2f, "height of the bar: ${p.bar.height}")
        assertTrue(p.bar.width > WIDTH * 0.8f, "as wide as the panel: ${p.bar.width}")
        // at first a circle at the end
        val start = draw(p.bar, "listen-start.png")
        val w0 = litWidth(start)
        assertTrue(abs(w0 - u(36f)) <= 3f, "a circle first: $w0")
        assertTrue(near(start.getPixel(p.bar.width - u(18f).toInt(), p.bar.height / 2), palette.lit), "the circle at the end")
        assertTrue(near(start.getPixel(u(18f).toInt(), p.bar.height / 2), palette.ground), "nothing at the start yet")
        advance(120)
        val w120 = litWidth(draw(p.bar))
        assertTrue(w120 in (w0 + 1) until p.bar.width - 4, "growing: $w120")
        // a heard word repaints the panel; the bar keeps going and does not start again
        p.panel.showDictationListening("Hallo")
        advance(300)
        val full = draw(p.bar, "listen-full.png")
        assertTrue(litWidth(full) >= p.bar.width - 4, "the whole width after 340 ms: ${litWidth(full)}")
        // the words at the start in the dark ink of light, the bars at the end
        assertTrue(count(full, u(14f).toInt(), u(120f).toInt(), palette.onLit) > 100, "the words")
        val barsLeft = p.bar.width - u(14f + 18 * 4 + 17 * 4).toInt()
        assertTrue(count(full, barsLeft, p.bar.width - u(14f).toInt(), palette.onLit) > 50, "the level bars")

        // loud: the bars rise; quiet: they fall back, but still move a little
        var loudest = 0f
        p.panel.showDictationLevel(10f)
        repeat(30) { advance(16); draw(p.bar); loudest = maxOf(loudest, p.bar.heights.max()) }
        assertTrue(loudest > 0.6f, "loud: $loudest")
        p.panel.showDictationLevel(-2f)
        repeat(40) { advance(16); draw(p.bar) }
        val quiet = p.bar.heights
        assertTrue(quiet.max() < 0.35f, "quiet: ${quiet.max()}")
        assertTrue(quiet.all { it >= BlockListenBar.REST - 0.001f }, "never below the shortest bar")
        val picture = draw(p.bar, "listen-quiet.png")
        assertTrue(near(picture.getPixel(p.bar.width / 2, p.bar.height / 2), palette.lit), "lit in the middle: ${hex(picture.getPixel(p.bar.width / 2, p.bar.height / 2))}")

        // "done": the bar goes
        p.panel.showDictationProcessing()
        assertFalse(p.bar.listening)
        assertEquals(View.GONE, p.bar.visibility)
    }

    @Test fun withoutAnimationsTheBarStandsAtOnceAndItsBarsStayStill() {
        val p = panel()
        p.panel.showDictationListening("")
        layOut(p)
        val picture = draw(p.bar)
        assertTrue(litWidth(picture) >= p.bar.width - 4, "the whole width at once")
        assertTrue(count(picture, u(14f).toInt(), u(120f).toInt(), palette.onLit) > 100, "the words at once")
        val before = p.bar.heights
        assertTrue(before.max() > before.min(), "the bars have the shape of the preview")
        p.panel.showDictationLevel(10f)
        advance(200)
        draw(p.bar)
        assertTrue(before.contentEquals(p.bar.heights), "nothing moves")
    }

    @Test fun everyOtherStateTakesTheBarAway() {
        val p = panel()
        p.panel.showDictationListening("")
        p.panel.showDictationStatus(R.string.agent_panel_select_text)
        assertFalse(p.bar.listening)
        p.panel.showDictationListening("")
        p.panel.showDictationReview("Hallo")
        assertFalse(p.bar.listening)
        p.panel.showDictationListening("")
        p.panel.clear()
        assertFalse(p.bar.listening)
        assertEquals(View.GONE, p.bar.visibility)
    }

    @Test fun theFlatLookKeepsItsDictationPanel() {
        look(null)
        assertNull(AgentPanelView(context).listenBar)
    }
}

private const val WIDTH = 1200
