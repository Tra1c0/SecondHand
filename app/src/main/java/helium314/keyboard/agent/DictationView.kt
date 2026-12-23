// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Color
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.updateLayoutParams
import androidx.core.widget.TextViewCompat
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.clipboard.FlatClipboard
import helium314.keyboard.latin.R
import helium314.keyboard.latin.suggestions.BlockStrip

/**
 * Stage 135: the page of the dictation, in place of the keys. One plate of stones: the large one shows what is heard, the row below it
 * what can be done now, the next step lit at its end. The line above says what the microphone does; while it is on, that line is the lit
 * bar ([BlockListenBar]). Nothing here writes into the field: the text goes there with a tap on "insert" only.
 * On a keyboard that is too low for all of it the page scrolls, and it begins with that line.
 */
class DictationView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : ScrollView(context, attrs) {
    var onClose: (() -> Unit)? = null
    var onDone: (() -> Unit)? = null
    var onInsert: (() -> Unit)? = null
    var onCopy: (() -> Unit)? = null
    internal var onHelp: ((DictationProblem.Help) -> Unit)? = null

    private val palette = BlockStrip.palette() ?: BlockStyle.palette(BlockLooks.DEFAULT)
    private val status = label(R.id.agent_dictation_status, STATUS_TEXT, BlockStyle.face(550, 100), palette.dim)
    internal val bar = BlockListenBar(context, palette)
    private val words = label(R.id.agent_dictation_text, WORDS_TEXT, BlockStyle.face(500, 100), palette.ink)
    private val note = label(R.id.agent_dictation_note, STATUS_TEXT, BlockStyle.face(550, 100), palette.dim)
    private val detail = label(R.id.agent_dictation_detail, STATUS_TEXT, BlockStyle.face(550, 100), palette.dim)
    private val scroll = ScrollView(context)

    private val also = stone(R.id.agent_dictation_also) { alsoHelp?.let { onHelp?.invoke(it) } }
    private val cancel = stone(R.id.agent_dictation_cancel, R.string.agent_tool_cancel) { onClose?.invoke() }
    private val copy = stone(R.id.agent_dictation_copy, R.string.agent_selection_copy) { onCopy?.invoke() }
    private val insert = stone(R.id.agent_dictation_insert, R.string.agent_dictation_insert) { onInsert?.invoke() }
    private val done = stone(R.id.agent_dictation_done, R.string.agent_dictation_done) { onDone?.invoke() }
    private val help = stone(R.id.agent_dictation_help) { mainHelp?.let { onHelp?.invoke(it) } }
    private val steps = listOf(also, cancel, copy, insert, done, help)

    private var mainHelp: DictationProblem.Help? = null
    private var alsoHelp: DictationProblem.Help? = null
    private var offered = emptyList<Button>()
    private var offeredAt = 0L
    private var openedAt = 0L
    /** The words grow at their end: the last ones stay in sight. */
    private var following = false

    private val plates = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private val row = LinearLayout(context).apply { isBaselineAligned = false }
    private val headerHeight = resources.getDimensionPixelSize(R.dimen.config_suggestions_strip_height)
    /** The page has another state: it is shown from its line on when it does not fit. */
    private var fromTheLine = false

    init {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
        setBackgroundColor(palette.ground)
        plates.setPadding(0, 0, 0, units(BlockPanel.EDGE))
        addView(plates, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, Math.round(FlatClipboard.STRIP_TOP_DP * resources.displayMetrics.density), 0, 0)
        }
        val back = ImageButton(context, null, 0).apply {
            id = R.id.agent_dictation_close
            contentDescription = context.getString(R.string.agent_clipboard_back)
            setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_arrow_back)?.mutate()?.apply { setTint(palette.ink) })
            // it may stand where the microphone was tapped
            setOnClickListener { act(openedAt) { onClose?.invoke() } }
        }
        header.addView(BlockPanel.roundKey(back, palette), LinearLayout.LayoutParams(units(BlockPanel.ROUND_KEY), units(BlockPanel.ROUND_KEY)).apply { marginStart = units(BlockPanel.ROUND_KEY_START) })
        header.addView(label(View.NO_ID, BlockPanel.TITLE_TEXT, BlockStyle.face(700, 112), palette.ink).apply {
            setText(R.string.agent_dictation_title)
            isSingleLine = true
            ViewCompat.setAccessibilityHeading(this, true)
        }, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = units(BlockPanel.TITLE_GAP) })
        plates.addView(header, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, headerHeight))

        status.accessibilityLiveRegion = ACCESSIBILITY_LIVE_REGION_POLITE
        status.gravity = Gravity.CENTER_VERTICAL
        status.maxLines = 3 // on a narrow keyboard, written smaller: the end of the line says what to do
        TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(status, units(STATUS_TEXT_LEAST), units(STATUS_TEXT), 1, TypedValue.COMPLEX_UNIT_PX)
        status.ellipsize = TextUtils.TruncateAt.END
        val line = FrameLayout(context)
        val start = units(STATUS_START) - units(BlockPanel.EDGE) // the line stands in by the edge already
        line.addView(status, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply { marginStart = start; marginEnd = start })
        line.addView(bar, FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL))
        plates.addView(line, plate(units(LINE)))

        val side = units(WORDS_PADDING)
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(side, side, side, side)
        }
        words.setHintTextColor(palette.dim)
        words.setLineSpacing(0f, WORDS_LINE)
        words.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> if (following) scroll.scrollTo(0, content.height) }
        content.addView(words, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 1f))
        // the small print stands at the foot of the stone
        listOf(note, detail).forEach { content.addView(it, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = units(SMALL_PRINT_GAP) }) }
        scroll.isFillViewport = true
        scroll.isNestedScrollingEnabled = true // at its end the page goes on, when that scrolls too
        scroll.overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
        scroll.isVerticalScrollBarEnabled = false // it would stand on the round corner; the fading edge says that there is more
        scroll.isVerticalFadingEdgeEnabled = true
        scroll.setFadingEdgeLength(side)
        scroll.background = BlockPanel.Stone(context, palette, BlockPanel.TOP_START or BlockPanel.TOP_END, BlockPanel.TOOL_PRESSED_RADIUS)
        scroll.addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        plates.addView(scroll, plate(units(WORDS_LEAST)))

        steps.forEach { row.addView(it, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)) }
        plates.addView(row, plate(units(STEP)).apply { topMargin = units(BlockPanel.GAP) })
        hide()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        fitSteps(MeasureSpec.getSize(widthMeasureSpec))
        // the text has all the room that the other parts leave, and one line at least
        val others = headerHeight + units(LINE) + (if (row.visibility == GONE) 0 else units(BlockPanel.GAP) + units(STEP)) + units(BlockPanel.EDGE)
        val height = maxOf(MeasureSpec.getSize(heightMeasureSpec) - others, units(WORDS_LEAST))
        if (scroll.layoutParams.height != height) {
            scroll.layoutParams.height = height
            scroll.forceLayout()
            plates.forceLayout()
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        if (!fromTheLine) return
        fromTheLine = false
        scrollTo(0, if (plates.height > height) headerHeight else 0)
    }

    private fun units(value: Float) = Math.round(BlockStrip.px(context, value))

    private fun plate(height: Int) = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, height).apply {
        marginStart = units(BlockPanel.EDGE)
        marginEnd = units(BlockPanel.EDGE)
    }

    private fun label(id: Int, size: Float, face: android.graphics.Typeface, color: Int) = TextView(context).apply {
        this.id = id
        setTextSize(TypedValue.COMPLEX_UNIT_PX, BlockStrip.px(context, size))
        typeface = face
        setTextColor(color)
        isFocusable = false
    }

    private fun stone(id: Int, @StringRes text: Int = 0, click: () -> Unit) = Button(context, null, 0).apply {
        this.id = id
        if (text != 0) setText(text)
        isAllCaps = false
        gravity = Gravity.CENTER
        maxLines = STEP_LINES
        ellipsize = TextUtils.TruncateAt.END
        setTextSize(TypedValue.COMPLEX_UNIT_PX, BlockStrip.px(context, STEP_TEXT))
        typeface = BlockStyle.face(650, 100)
        val side = units(STEP_PADDING)
        setPadding(side, 0, side, 0)
        background = BlockPanel.Stone(context, palette, 0, BlockPanel.TOOL_PRESSED_RADIUS)
        // the steps change under the finger ("insert" stands where "done" stood): the second half of a double tap is no decision
        setOnClickListener { act(offeredAt, click) }
    }

    /** A tap on something that is there [since] that time. When it closes the page, a second one at once does not reach the key below. */
    private fun act(since: Long, click: () -> Unit) {
        if (SystemClock.uptimeMillis() - since < SECOND_TAP_MILLIS) return
        click()
        if (visibility != VISIBLE) (parent as? AgentKeyboardFrame)?.ignoreSecondTap()
    }

    /** No word of a step is broken or left out: on a keyboard of this [width] that is too narrow all of them are written smaller. */
    private fun fitSteps(width: Int) {
        if (offered.isEmpty()) return
        val room = (width - 2 * units(BlockPanel.EDGE) - (offered.size - 1) * units(BlockPanel.GAP)) / offered.size - 2 * units(STEP_PADDING) - 1
        val paint = TextPaint(done.paint)
        paint.textSize = BlockStrip.px(context, STEP_TEXT)
        val least = BlockStrip.px(context, STEP_TEXT_LEAST)
        fun fits(text: CharSequence): Boolean {
            val words = text.split(' ')
            var lines = 1
            var line = ""
            for (word in words) {
                if (paint.measureText(word) > room) return false
                val longer = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(longer) <= room) line = longer else { lines++; line = word }
            }
            return lines <= STEP_LINES && lines * paint.fontSpacing <= units(STEP)
        }
        while (paint.textSize > least && !offered.all { fits(it.text) }) paint.textSize -= 1f
        offered.filter { it.textSize != paint.textSize }.forEach { it.setTextSize(TypedValue.COMPLEX_UNIT_PX, paint.textSize) }
    }

    /** What can be done now, from the start of the row to its end; [lit] is the next step. With nothing to do the text has the whole plate. */
    private fun offer(vararg shown: Button, lit: Button? = shown.lastOrNull()) {
        row.visibility = if (shown.isEmpty()) View.GONE else View.VISIBLE
        (scroll.background as BlockPanel.Stone).corners = BlockPanel.TOP_START or BlockPanel.TOP_END or
            (if (shown.isEmpty()) BlockPanel.BOTTOM_START or BlockPanel.BOTTOM_END else 0)
        if (shown.toList() != offered) {
            offeredAt = SystemClock.uptimeMillis()
            if (offered.isEmpty()) openedAt = offeredAt
            offered = shown.toList()
            fromTheLine = true
            requestLayout()
        }
        steps.forEach { step ->
            step.visibility = if (step in shown) View.VISIBLE else View.GONE
            if (step !in shown) return@forEach
            step.isEnabled = true
            step.alpha = 1f
            val stone = step.background as BlockPanel.Stone
            stone.corners = (if (step === shown.first()) BlockPanel.BOTTOM_START else 0) or (if (step === shown.last()) BlockPanel.BOTTOM_END else 0)
            stone.fill = if (step === lit) palette.lit else palette.key
            stone.light = if (step === lit) Color.WHITE else palette.lit // as the Enter key and the microphone
            val ink = if (step === lit) palette.onLit else palette.ink
            stone.onInk = { step.setTextColor(BlockMotion.mix(ink, palette.onLit, it)) }
            step.setTextColor(BlockMotion.mix(ink, palette.onLit, stone.inkNow))
            step.updateLayoutParams<LinearLayout.LayoutParams> { marginStart = if (step === shown.first()) 0 else units(BlockPanel.GAP) }
        }
    }

    private fun usable(step: Button, usable: Boolean) {
        step.isEnabled = usable
        step.alpha = if (usable) 1f else OFF_ALPHA
    }

    /** The page as every state starts from it. [text] is what the large stone shows, read aloud unless it is still being spoken. */
    private fun page(@StringRes state: Int, text: String, listening: Boolean = false) {
        visibility = View.VISIBLE // first: a screen reader is told nothing about a text that is not shown
        following = listening
        if (!listening) bar.stop()
        // under the bar the line keeps its words for a screen reader
        status.setTextColor(if (bar.listening) Color.TRANSPARENT else palette.dim)
        if (status.text.toString() != context.getString(state)) status.setText(state)
        ViewCompat.setAccessibilityLiveRegion(words, if (listening) ViewCompat.ACCESSIBILITY_LIVE_REGION_NONE else ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE)
        words.hint = if (listening && bar.listening && text.isEmpty()) context.getString(R.string.agent_dictation_hint) else null // it would keep its height
        words.text = text
        small(note, null)
        small(detail, null)
        keepScreenOn = listening // a screen timeout must not leave the microphone running unseen
        if (!listening) scroll.scrollTo(0, 0)
    }

    /** The recognizer is asked for; what is said now would be lost. */
    fun showStarting() {
        bar.stop()
        page(R.string.agent_dictation_starting, "", listening = true)
        offer(cancel, done, lit = null)
        usable(done, false)
    }

    /** The microphone is on. Each heard word calls this again. */
    fun showListening(partial: String) {
        if (!bar.listening) offer(cancel, done)
        bar.start()
        page(R.string.agent_dictation_listening, partial, listening = true)
    }

    /** How loud the microphone hears (the recognizer's dB): the bars follow it. */
    fun showLevel(rmsdB: Float) = bar.level(rmsdB)

    /** "Done" was tapped: the final text is still to come. */
    fun showProcessing() {
        val heard = words.text.toString()
        bar.stop()
        page(R.string.agent_dictation_processing, heard, listening = true)
        offer(cancel, done, lit = null)
        usable(done, false)
    }

    /** The microphone is off and [text] was heard; it goes into the field with a tap. */
    fun showReview(text: String) {
        page(R.string.agent_dictation_review, text)
        way(also, DictationProblem.Help.AGAIN)
        offer(also, copy, insert)
    }

    /** The field did not take [text], or it is unclear whether it did ([message]); it can still be copied. [again]: and spoken once more. */
    fun showKept(text: String, @StringRes message: Int, again: Boolean) {
        page(message, text)
        way(also, DictationProblem.Help.AGAIN)
        if (again) offer(also, copy) else offer(copy)
    }

    internal fun showProblem(problem: DictationProblem) {
        page(R.string.agent_dictation_off, problem.message)
        small(note, problem.note)
        small(detail, problem.detail)
        way(also, problem.also)
        way(help, problem.help)
        offer(*listOfNotNull(also.takeIf { problem.also != null }, help.takeIf { problem.help != null }).toTypedArray())
    }

    private fun small(print: TextView, text: String?) {
        print.text = text
        print.visibility = if (text == null) View.GONE else View.VISIBLE
    }

    private fun way(button: Button, way: DictationProblem.Help?) {
        if (button === also) alsoHelp = way else mainHelp = way
        if (way != null) button.setText(way.label)
    }

    /** Closes the page and forgets its text. */
    fun hide() {
        bar.stop()
        following = false
        offered = emptyList()
        words.text = ""
        small(note, null)
        small(detail, null)
        keepScreenOn = false
        visibility = View.GONE
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        (parent as? AgentKeyboardFrame)?.updateOverlayAccessibility()
    }

    private companion object {
        // lengths in units of the Block design (BlockStrip.px)
        const val LINE = 42f // the height of the bar
        const val STATUS_TEXT = 13f // this and the next as the line above the cards of the clipboard
        const val STATUS_TEXT_LEAST = 9f
        const val STATUS_START = 11.7f
        const val WORDS_TEXT = 17f
        const val WORDS_LINE = 1.12f
        const val WORDS_PADDING = 16f
        const val WORDS_LEAST = 60f // one line with its padding

        const val SMALL_PRINT_GAP = 8f
        const val STEP = 52f
        const val STEP_TEXT = 15f
        const val STEP_TEXT_LEAST = 8f
        const val STEP_LINES = 3
        const val STEP_PADDING = 8f
        const val OFF_ALPHA = 0.4f
        const val SECOND_TAP_MILLIS = 400L
    }
}
