// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.BlockPanel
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
import kotlin.test.assertTrue

/**
 * Stage 115c, part 3: the lit bar of the page of the dictation while the microphone is on ("Ich höre zu"), drawn at the size of the reference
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

    private class Page(val page: DictationView, val bar: BlockListenBar)

    private fun page(): Page {
        val page = DictationView(context)
        page.layoutDirection = View.LAYOUT_DIRECTION_LTR
        page.bar.layoutDirection = View.LAYOUT_DIRECTION_LTR
        return Page(page, page.bar)
    }

    private fun layOut(p: Page, height: Int = 1000) {
        p.page.measure(View.MeasureSpec.makeMeasureSpec(WIDTH, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        p.page.layout(0, 0, WIDTH, p.page.measuredHeight)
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
        val p = page()
        assertEquals(View.GONE, p.bar.visibility)
        p.page.showListening("")
        layOut(p)
        assertTrue(p.bar.listening)
        assertEquals(View.VISIBLE, p.bar.visibility)
        assertTrue(abs(p.bar.height - u(42f)) <= 2f, "height of the bar: ${p.bar.height}")
        assertTrue(p.bar.width > WIDTH * 0.8f, "as wide as the page: ${p.bar.width}")
        // at first a circle at the end
        val start = draw(p.bar, "listen-start.png")
        val w0 = litWidth(start)
        assertTrue(abs(w0 - u(36f)) <= 3f, "a circle first: $w0")
        assertTrue(near(start.getPixel(p.bar.width - u(18f).toInt(), p.bar.height / 2), palette.lit), "the circle at the end")
        assertTrue(near(start.getPixel(u(18f).toInt(), p.bar.height / 2), palette.ground), "nothing at the start yet")
        advance(120)
        val w120 = litWidth(draw(p.bar))
        assertTrue(w120 in (w0 + 1) until p.bar.width - 4, "growing: $w120")
        // a heard word repaints the page; the bar keeps going and does not start again
        p.page.showListening("Hallo")
        advance(300)
        val full = draw(p.bar, "listen-full.png")
        assertTrue(litWidth(full) >= p.bar.width - 4, "the whole width after 340 ms: ${litWidth(full)}")
        // the words at the start in the dark ink of light, the bars at the end
        assertTrue(count(full, u(14f).toInt(), u(120f).toInt(), palette.onLit) > 100, "the words")
        val barsLeft = p.bar.width - u(14f + 18 * 4 + 17 * 4).toInt()
        assertTrue(count(full, barsLeft, p.bar.width - u(14f).toInt(), palette.onLit) > 50, "the level bars")

        // loud: the bars rise; quiet: they fall back, but still move a little
        var loudest = 0f
        p.page.showLevel(10f)
        repeat(30) { advance(16); draw(p.bar); loudest = maxOf(loudest, p.bar.heights.max()) }
        assertTrue(loudest > 0.6f, "loud: $loudest")
        p.page.showLevel(-2f)
        repeat(40) { advance(16); draw(p.bar) }
        val quiet = p.bar.heights
        assertTrue(quiet.max() < 0.35f, "quiet: ${quiet.max()}")
        assertTrue(quiet.all { it >= BlockListenBar.REST - 0.001f }, "never below the shortest bar")
        val picture = draw(p.bar, "listen-quiet.png")
        assertTrue(near(picture.getPixel(p.bar.width / 2, p.bar.height / 2), palette.lit), "lit in the middle: ${hex(picture.getPixel(p.bar.width / 2, p.bar.height / 2))}")

        // "done": the bar goes
        p.page.showProcessing()
        assertFalse(p.bar.listening)
        assertEquals(View.GONE, p.bar.visibility)
    }

    @Test fun withoutAnimationsTheBarStandsAtOnceAndItsBarsStayStill() {
        val p = page()
        p.page.showListening("")
        layOut(p)
        val picture = draw(p.bar)
        assertTrue(litWidth(picture) >= p.bar.width - 4, "the whole width at once")
        assertTrue(count(picture, u(14f).toInt(), u(120f).toInt(), palette.onLit) > 100, "the words at once")
        val before = p.bar.heights
        assertTrue(before.max() > before.min(), "the bars have the shape of the preview")
        p.page.showLevel(10f)
        advance(200)
        draw(p.bar)
        assertTrue(before.contentEquals(p.bar.heights), "nothing moves")
    }

    @Test fun everyOtherStateTakesTheBarAway() {
        val p = page()
        val states = listOf<Pair<String, () -> Unit>>(
            "starting" to { p.page.showStarting() }, "processing" to { p.page.showProcessing() }, "review" to { p.page.showReview("Hallo") },
            "kept" to { p.page.showKept("Hallo", R.string.agent_dictation_not_taken, again = true) },
            "problem" to { p.page.showProblem(DictationProblem("x")) }, "closed" to { p.page.hide() },
        )
        for ((name, show) in states) {
            p.page.showListening("")
            assertTrue(p.bar.listening, name)
            show()
            assertFalse(p.bar.listening, name)
            assertEquals(View.GONE, p.bar.visibility, name)
        }
    }

    /** Stage 135: one plate below the text: its stones fill the row and stand a joint apart, in every state and one state after the other. */
    @Test fun theStepsStandAJointApartInEveryState() {
        val p = page()
        val report = SpeechReport("de-DE", 13, SpeechLanguages(listOf("en-US"), emptyList(), listOf("de-DE")), loadable = true)
        val states = listOf<Pair<Int, () -> Unit>>(
            2 to { p.page.showStarting() }, 3 to { p.page.showReview("Hallo") }, 2 to { p.page.showListening("") }, 1 to { p.page.showProblem(DictationProblem("x")) },
            2 to { p.page.showProblem(DictationProblem.of(context, DictationError.LANGUAGE_MISSING, report, true)) }, 3 to { p.page.showReview("Hallo") },
            1 to { p.page.showKept("Hallo", R.string.agent_dictation_unclear, again = false) }, 2 to { p.page.showProcessing() },
        )
        val row = p.page.findViewById<View>(R.id.agent_dictation_done).parent as ViewGroup
        for ((index, state) in states.withIndex()) {
            state.second()
            layOut(p)
            val stones = (0 until row.childCount).map(row::getChildAt).filter { it.visibility == View.VISIBLE }
            assertEquals(state.first, stones.size, "state $index")
            assertEquals(0, stones.first().left, "state $index")
            assertTrue(abs(row.width - stones.last().right) <= 1, "state $index: ${stones.last().right} of ${row.width}")
            stones.zipWithNext { a, b -> assertEquals(Math.round(u(BlockPanel.GAP)), b.left - a.right, "state $index") }
        }
    }

    /** Stage 135: a picture of the page has to show what the recognizer answered: with the longest texts, all of it stands there without scrolling. */
    @Test @Config(qualifiers = "+de") fun theWholeProblemIsSeenAtTheUsualHeight() {
        val p = page()
        val message = context.getString(R.string.agent_dictation_pack_missing, "Deutsch")
        assertTrue(message.startsWith("Für Deutsch"), message)
        p.page.showProblem(DictationProblem(message, DictationProblem.Help.LOAD, DictationProblem.Help.VOICE,
            "Gefragt: de-DE · Meldung 13 · auf dem Telefon: en-US, es-ES · Dienst: com.google.android.tts", context.getString(R.string.agent_dictation_voice_note)))
        layOut(p, USUAL_HEIGHT)
        val detail = p.page.findViewById<TextView>(R.id.agent_dictation_detail)
        val content = detail.parent as View
        val scroll = content.parent as View
        assertTrue(content.height <= scroll.height, "${content.height} in ${scroll.height}")
        assertEquals(content.height - content.paddingBottom, detail.bottom) // at the foot of the stone
        // on a lower keyboard the rest is a scroll away
        layOut(p, 700)
        assertTrue(scroll.height > 0 && scroll.canScrollVertically(1))
    }

    /** The keyboard always has a Block look; a page built without one (a theme that is just being changed) still stands. */
    @Test fun aPageWithoutABlockLookTakesTheDefaultOne() {
        look(null)
        val p = page()
        p.page.showListening("")
        layOut(p)
        assertTrue(p.bar.listening && p.bar.height > 0)
    }
}

private const val WIDTH = 1200
/** The keys with the strip, as the keyboard stands on a phone of this size with its usual settings. */
private const val USUAL_HEIGHT = 974
