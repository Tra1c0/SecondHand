// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.graphics.Rect
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.view.View.MeasureSpec
import android.widget.Button
import android.widget.TextView
import androidx.core.widget.addTextChangedListener
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.R
import helium314.keyboard.latin.suggestions.BlockStrip
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Stage 135: the page of the dictation on keyboards of all sizes. Its place is the one of the keys: a low keyboard, one that floats and
 * is narrow, and with a physical keyboard the bar alone. Sizes in px of the owner's phone (1200 px are 390 units). Not seen on a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // words as wide as they are
@Config(qualifiers = "de-w369dp-h821dp-520dpi")
class DictationPageSizeTest {
    private val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.KeyboardTheme_Flat)
    private val page = DictationView(context.also(BlockStyle::loadTypefaces)) // the letters of the Block look are wide
    private val words: TextView = page.findViewById(R.id.agent_dictation_text)
    private val stone = words.parent.parent as View
    private val german = SpeechReport("de-DE", 13, SpeechLanguages(listOf("en-US"), emptyList(), listOf("de-DE")), loadable = true)

    private fun layOut(width: Int = 1200, height: Int = KEYBOARD) = repeat(2) {
        page.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
        page.layout(0, 0, width, height)
    }

    /** Where a part stands in the window of the page now. */
    private fun place(view: View) = Rect(0, 0, view.width, view.height).also { page.offsetDescendantRectToMyCoords(view, it); it.offset(0, -page.scrollY) }
    private fun place(id: Int) = place(page.findViewById<View>(id))
    private val steps get() = STEPS.map { page.findViewById<Button>(it) }.filter { it.visibility == View.VISIBLE }

    @Test fun aKeyboardOfTheUsualSizeShowsAllOfItAtOnce() {
        page.showReview("Hallo Welt. ".repeat(80))
        layOut()
        assertEquals(0, page.scrollY)
        assertFalse(page.canScrollVertically(1), "only the text scrolls")
        assertTrue(stone.canScrollVertically(1))
        assertEquals(KEYBOARD - BlockStrip.px(context, BlockPanel.EDGE), place(R.id.agent_dictation_insert).bottom.toFloat(), 2f)
        assertEquals(0, place(R.id.agent_dictation_close).top.coerceAtMost(0))
        layOut(height = 700)
        layOut(height = KEYBOARD) // turned and back, another height of the keyboard
        assertEquals(KEYBOARD - BlockStrip.px(context, BlockPanel.EDGE), place(R.id.agent_dictation_insert).bottom.toFloat(), 2f)
    }

    /** Keyboards can be set down to 30 %, and "nur die Leiste zeigen" with a physical keyboard leaves the height of the bar. */
    @Test fun onALowKeyboardEverythingIsInReach() {
        for (height in listOf(560, 400, 250, BAR)) {
            page.hide()
            page.showStarting()
            layOut(height = height)
            page.showListening("Hallo")
            layOut(height = height)
            place(page.bar).let { assertTrue(it.top >= 0 && it.bottom <= height, "that the microphone is on is seen at $height: $it") }
            page.scrollTo(0, 0)
            page.showListening("Hallo Welt")
            layOut(height = height)
            assertEquals(0, page.scrollY, "a word more does not move the page")
            place(R.id.agent_dictation_close).let { assertTrue(it.top >= 0 && it.bottom <= height, "the way back at $height: $it") }

            page.showReview("Hallo Welt")
            layOut(height = height)
            assertTrue(words.height >= words.lineHeight && !stone.canScrollVertically(1), "a line at $height: ${words.height} of ${words.lineHeight}")
            page.scrollTo(0, 10_000)
            place(R.id.agent_dictation_insert).let { assertTrue(it.bottom <= height && it.top < height - 100, "insert at $height: $it") }
        }
    }

    /** A floating keyboard is half as wide as the screen at first. */
    @Test fun noWordOfAStepIsBroken() {
        val states = listOf<Pair<String, () -> Unit>>(
            "listening" to { page.showListening("Hallo") },
            "review" to { page.showReview("Hallo") },
            "kept" to { page.showKept("Hallo", R.string.agent_dictation_not_taken, again = true) },
        ) + DictationError.entries.flatMap { error -> listOf(true, false).map { voice -> "$error $voice" to { page.showProblem(DictationProblem.of(context, error, german, voice)) } } }
        for (width in listOf(1200, 900, 600)) for ((name, show) in states) {
            show()
            layOut(width)
            for (step in steps) {
                val text = step.text.toString()
                val lines = (0 until step.layout.lineCount).map { text.substring(step.layout.getLineStart(it), step.layout.getLineEnd(it)).trim() }
                assertEquals(text, lines.joinToString(" "), "$name at $width")
                assertTrue((0 until step.layout.lineCount).all { step.layout.getEllipsisCount(it) == 0 }, "$name at $width: $text")
                if (width == 1200) assertEquals(BlockStrip.px(context, 15f), step.textSize, "$name: $text")
            }
            assertEquals(1, steps.map { it.textSize }.toSet().size, "one row, one size: $name at $width")
        }
    }

    /** The longest lines end with the advice what to do. */
    @Test fun theLineIsNotCut() {
        for (width in listOf(1200, 900, 600)) for (message in listOf(R.string.agent_dictation_unclear, R.string.agent_insert_cut, R.string.agent_dictation_not_taken)) {
            page.showKept("Hallo", message, again = false)
            layOut(width)
            val line: TextView = page.findViewById(R.id.agent_dictation_status)
            assertTrue((0 until line.layout.lineCount).all { line.layout.getEllipsisCount(it) == 0 } && line.layout.height <= line.height, "${line.text} at $width")
            if (width == 1200) assertEquals(BlockStrip.px(context, 13f), line.textSize, 1f)
        }
    }

    @Test @Config(qualifiers = "en-w369dp-h821dp-520dpi")
    fun inEnglishNothingIsCutEither() {
        noWordOfAStepIsBroken()
        theLineIsNotCut()
    }

    /** The clipboard is the pattern: its line begins at the same place, and its back key and title stand at the same height. */
    @Test fun theLineBeginsWhereTheOneOfTheClipboardDoes() {
        page.showReview("Hallo")
        layOut()
        assertEquals(BlockStrip.px(context, 11.7f), place(R.id.agent_dictation_status).left.toFloat(), 1.5f)
        val density = context.resources.displayMetrics.density
        assertEquals(22 * density, place(R.id.agent_dictation_close).exactCenterY(), 2f)
    }

    /** With nothing to do the text has the whole plate: no empty ground below it, and round corners. */
    @Test fun withoutAStepTheTextHasTheWholePlate() {
        page.showReview("Hallo")
        layOut()
        val before = place(stone)
        page.showProblem(DictationProblem.of(context, dev.agentkeyboard.core.DenialReason.INCOGNITO))
        layOut()
        assertEquals(emptyList(), steps)
        assertEquals(KEYBOARD - BlockStrip.px(context, BlockPanel.EDGE), place(stone).bottom.toFloat(), 2f)
        val all = BlockPanel.TOP_START or BlockPanel.TOP_END or BlockPanel.BOTTOM_START or BlockPanel.BOTTOM_END
        assertEquals(all, (stone.background as BlockPanel.Stone).corners)
        page.showReview("Hallo")
        layOut()
        assertEquals(before, place(stone))
        assertEquals(BlockPanel.TOP_START or BlockPanel.TOP_END, (stone.background as BlockPanel.Stone).corners)
    }

    /** The next step is lit only when it can be done, and it shows a finger on it: a light on a lit stone needs another colour. */
    @Test fun theLitStepShowsThatItIsPressed() {
        fun look(id: Int) = (page.findViewById<View>(id).background as BlockPanel.Stone).let { it.fill to it.light }
        val palette = BlockStyle.palette(BlockLooks.DEFAULT)
        page.showStarting()
        assertEquals(palette.key to palette.lit, look(R.id.agent_dictation_done))
        page.showListening("")
        assertEquals(palette.lit to android.graphics.Color.WHITE, look(R.id.agent_dictation_done))
        assertEquals(palette.key to palette.lit, look(R.id.agent_dictation_cancel))
        page.showProcessing()
        assertEquals(palette.key to palette.lit, look(R.id.agent_dictation_done))
        page.showReview("Hallo")
        assertEquals(palette.lit to android.graphics.Color.WHITE, look(R.id.agent_dictation_insert))
    }

    /** A finger on the title is no tap on the text: the text would light up like a key and could not be read. */
    @Test fun theTextIsNoKey() {
        page.showReview("Hallo")
        layOut()
        val now = SystemClock.uptimeMillis()
        for ((x, y) in listOf(700f to 60f, 700f to 190f, 700f to 400f)) {
            assertTrue(page.dispatchTouchEvent(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)), "nothing behind the page is tapped")
            ShadowSystemClock.advanceBy(Duration.ofMillis(200))
            assertEquals(0f, (stone.background as BlockPanel.Stone).lightNow, "at $x, $y")
            page.dispatchTouchEvent(MotionEvent.obtain(now, now + 200, MotionEvent.ACTION_UP, x, y, 0))
        }
    }

    /** A screen reader reads a text that changes only while it is shown. */
    @Test fun thePageIsThereBeforeItsText() {
        val seen = mutableListOf<Int>()
        words.addTextChangedListener(afterTextChanged = { seen += page.visibility })
        page.showProblem(DictationProblem.of(context, DictationError.PERMISSION, null, voice = false))
        assertEquals(listOf(View.VISIBLE), seen)
    }

    private companion object {
        const val KEYBOARD = 960
        const val BAR = 130
        val STEPS = listOf(R.id.agent_dictation_also, R.id.agent_dictation_cancel, R.id.agent_dictation_copy, R.id.agent_dictation_insert, R.id.agent_dictation_done, R.id.agent_dictation_help)
    }
}
