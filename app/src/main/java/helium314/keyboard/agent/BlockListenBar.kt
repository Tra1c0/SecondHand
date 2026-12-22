// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.view.animation.AnimationUtils
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.R
import helium314.keyboard.latin.suggestions.BlockStrip
import kotlin.math.abs
import kotlin.math.sin

/**
 * Stage 115c, part 3: the bar of the Block look while the microphone is on, as in the preview ("Ich höre zu"): a lit stone that
 * grows from its end over [GROW] ms, the words fade in after [LABEL_DELAY] ms, and 18 bars that follow how loud the microphone
 * hears ([level], the recognizer's dB; no content). It stands in the dictation panel, which keeps listening, review and the
 * explicit insert as they are. With system animations off the bar stands at once and its bars stay still.
 */
@android.annotation.SuppressLint("ViewConstructor") // built in code only, with the palette of the look
internal class BlockListenBar(context: Context, private val palette: BlockStyle.Palette) : View(context) {
    private val unit = BlockStrip.px(context, 1f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = BlockStyle.face(650, 100)
        textSize = LABEL_TEXT * unit
        color = palette.onLit
    }
    private val label = context.getString(R.string.agent_dictation_listen_bar)
    // the label as it fits, worked out once per width, not in every frame
    private var shownLabel = label
    private var shownLabelWidth = 0f
    private var labelRoom = -1f
    private val pill = RectF()
    private val bar = RectF()
    private val levels = FloatArray(BARS) { REST }
    /** 0 (quiet) to 1 (loud), from the last level the recognizer sent. */
    private var loud = 0f
    private var shownAt = -1L
    private var motion = false

    init {
        visibility = GONE
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO // the status line above says that the microphone is on
    }

    private fun now() = AnimationUtils.currentAnimationTimeMillis()

    /** Whether the bar is up (tests). */
    val listening: Boolean get() = shownAt >= 0

    /** The heights of the bars now, 0 to 1 (tests). */
    val heights: FloatArray get() = levels.copyOf()

    /** The microphone is on: the bar grows in, unless it is up already (each heard word calls this again). */
    fun start() {
        if (listening) return
        motion = BlockStrip.motion(context)
        shownAt = now()
        loud = 0f
        levels.fill(REST)
        if (!motion) still()
        visibility = VISIBLE
        invalidate()
    }

    /** The microphone is off, or the panel shows something else. */
    fun stop() {
        shownAt = -1L
        visibility = GONE
    }

    /** How loud the microphone hears now, in the recognizer's dB (about -2 in silence, about 10 when speaking loudly). */
    fun level(rmsdB: Float) {
        loud = ((rmsdB - QUIET_DB) / (LOUD_DB - QUIET_DB)).coerceIn(0f, 1f)
    }

    /** Without motion: the bars stand still in the shape the preview shows then. */
    private fun still() {
        for (n in 0 until BARS) levels[n] = target(n, STILL_LOUDNESS, 0f)
    }

    /** The height bar [n] heads for: highest in the middle, moving with time [t] (seconds), as tall as [loudness] allows. */
    private fun target(n: Int, loudness: Float, t: Float) =
        REST + (1f - REST) * loudness * abs(sin(n * 1.7f + t * (5 + n % 4))) * (1f - abs(n - (BARS - 1) / 2f) / 14f)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, widthMeasureSpec), Math.round(HEIGHT * unit))
    }

    override fun onDraw(canvas: Canvas) {
        if (!listening) return
        val elapsed = now() - shownAt
        val grow = if (motion) BlockMotion.EASE.getInterpolation(BlockMotion.progress(elapsed, GROW)) else 1f
        val shown = if (motion) BlockMotion.progress(elapsed - LABEL_DELAY, LABEL_FADE) else 1f
        val h = PILL * unit
        val top = (height - h) / 2f
        // the stone grows from its end towards the start, as the microphone circle does in the preview
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        val w = BlockMotion.lerp(h, width.toFloat(), grow)
        if (rtl) pill.set(0f, top, w, top + h) else pill.set(width - w, top, width.toFloat(), top + h)
        paint.color = palette.lit
        canvas.drawRoundRect(pill, h / 2f, h / 2f, paint)
        if (shown > 0f) {
            val alpha = Math.round(255 * shown)
            val count = canvas.save()
            canvas.clipRect(pill)
            val inset = INSET * unit
            val barsWidth = BARS * BAR_WIDTH * unit + (BARS - 1) * BAR_GAP * unit
            // the words at the start, the bars at the end; the words give way where the bar is narrow
            val room = width - 2 * inset - barsWidth - BAR_GAP * unit * 2
            if (room > 0) {
                if (room != labelRoom) {
                    labelRoom = room
                    shownLabel = TextUtils.ellipsize(label, text, room, TextUtils.TruncateAt.END).toString()
                    shownLabelWidth = text.measureText(shownLabel)
                }
                text.alpha = alpha
                val baseline = pill.centerY() - (text.descent() + text.ascent()) / 2f
                if (rtl) canvas.drawText(shownLabel, width - inset - shownLabelWidth, baseline, text)
                else canvas.drawText(shownLabel, inset, baseline, text)
            }
            if (motion) {
                val t = elapsed / 1000f
                val loudness = MIN_LOUDNESS + (1f - MIN_LOUDNESS) * loud
                for (n in 0 until BARS) levels[n] += (target(n, loudness, t) - levels[n]) * SMOOTHING
            }
            paint.color = palette.onLit
            paint.alpha = alpha
            val barHeight = BAR_HEIGHT * unit
            var x = if (rtl) inset else width - inset - barsWidth
            for (n in 0 until BARS) {
                val bh = barHeight * levels[n]
                bar.set(x, pill.centerY() - bh / 2f, x + BAR_WIDTH * unit, pill.centerY() + bh / 2f)
                canvas.drawRoundRect(bar, BAR_RADIUS * unit, BAR_RADIUS * unit, paint)
                x += (BAR_WIDTH + BAR_GAP) * unit
            }
            paint.alpha = 255
            canvas.restoreToCount(count)
        }
        if (motion && isShown) postInvalidateOnAnimation()
    }

    companion object {
        const val BARS = 18
        const val GROW = 340L
        const val LABEL_DELAY = 140L
        const val LABEL_FADE = 160L
        private const val HEIGHT = 42f
        private const val PILL = 36f
        private const val INSET = 14f
        private const val LABEL_TEXT = 15.5f
        private const val BAR_WIDTH = 4f
        private const val BAR_GAP = 4f
        private const val BAR_HEIGHT = 26f
        private const val BAR_RADIUS = 2f
        /** The shortest a bar gets (scaleY .16 in the preview). */
        const val REST = 0.16f
        private const val SMOOTHING = 0.3f
        private const val QUIET_DB = -2f
        private const val LOUD_DB = 10f
        /** Even in silence the bars move a little: the microphone is on. */
        private const val MIN_LOUDNESS = 0.12f
        private const val STILL_LOUDNESS = 0.4f
    }
}
