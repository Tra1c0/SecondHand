// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.animation.AnimationUtils
import androidx.core.content.edit
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardView
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.BlockStrip
import helium314.keyboard.latin.utils.ResourceUtils
import helium314.keyboard.latin.utils.prefs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Fork, stage 132: the emoji page is as flat as the keyboard. The overview makes it higher, so that more rows are in sight; it stays on
 * until it is switched off. Only where there is room: not lying on its side and not for the floating keyboard, which has a height of its own.
 */
object EmojiOverview {
    private const val SCALE = 1.75f
    /** The page and the strip above it leave the rest of the screen to the app. */
    private const val MAX_SCREEN = 0.62f
    /** Less than this much more is not worth a button. */
    private const val MIN_GAIN = 0.25f

    /** So many pixels the page can get higher. */
    private fun room(context: Context): Int {
        val settings = Settings.getValues()
        val metrics = context.resources.displayMetrics
        // without the strip there is no button to switch it off
        if (settings.mIsFloatingKeyboard || !settings.isSecondaryStripVisible || metrics.widthPixels > metrics.heightPixels) return 0
        val flat = ResourceUtils.getSecondaryKeyboardHeight(context.resources, settings)
        val strip = context.resources.getDimension(R.dimen.config_suggestions_strip_height)
        val gain = min(flat * SCALE, metrics.heightPixels * MAX_SCREEN - strip) - flat
        return if (gain < flat * MIN_GAIN) 0 else gain.roundToInt()
    }

    @JvmStatic fun isAvailable(context: Context) = room(context) > 0

    @JvmStatic fun isOn(context: Context) = context.prefs().getBoolean(AgentPreferences.EMOJI_OVERVIEW, false) && isAvailable(context)

    @JvmStatic fun toggle(context: Context) = context.prefs().edit { putBoolean(AgentPreferences.EMOJI_OVERVIEW, !isOn(context)) }

    /** The pixels the page is higher than the keyboard now. */
    @JvmStatic fun extraHeight(context: Context) = if (isOn(context)) room(context) else 0
}

/**
 * Fork, stage 132: whether the emoji page opens where it was left. It starts at the top, with the emojis for the text and the last ones;
 * someone who is back at once or comes from the emoji search goes on where he was.
 */
object EmojiReturn {
    private const val SOON = 10_000L
    private const val SEARCH = 60_000L
    private const val NEVER = Long.MIN_VALUE / 2
    private var until = NEVER

    @JvmStatic fun closed() { until = maxOf(until, SystemClock.elapsedRealtime() + SOON) }

    /** The emoji search opens: the page comes back after it. */
    @JvmStatic fun searching() { until = SystemClock.elapsedRealtime() + SEARCH }

    /** The page opens: true if it goes on where it was. */
    @JvmStatic fun opened(): Boolean = (SystemClock.elapsedRealtime() <= until).also { until = NEVER }

    /** Tests: as after a long time. */
    internal fun forget() { until = NEVER }
}

/** Fork, stage 132: the slabs under the sections of the emoji list in the Block look; [edges] as in [EmojiSections.edges]. */
internal class EmojiSlabs(context: Context, palette: BlockStyle.Palette, private val edges: (Int) -> Int) : RecyclerView.ItemDecoration() {
    private val unit = BlockStrip.px(context, 1f)
    private val rim = (RIM * unit).roundToInt()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.functionalKey }
    private val path = Path()
    private val radii = FloatArray(8)

    override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val position = parent.getChildAdapterPosition(view)
        val e = if (position == RecyclerView.NO_POSITION) 0 else edges(position)
        out.set(0, if (e and EmojiSections.FIRST != 0) rim else 0, 0, if (e and EmojiSections.LAST != 0) rim else 0)
    }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val outer = BlockStyle.OUTER_RADIUS * unit
        for (i in 0 until parent.childCount) {
            val view = parent.getChildAt(i)
            val position = parent.getChildAdapterPosition(view)
            if (position == RecyclerView.NO_POSITION) continue
            val e = edges(position)
            if (e and EmojiSections.HEADING != 0) continue
            val first = e and EmojiSections.FIRST != 0
            val last = e and EmojiSections.LAST != 0
            radii.fill(if (first) outer else 0f, 0, 4)
            radii.fill(if (last) outer else 0f, 4, 8)
            path.reset()
            path.addRoundRect(0f, view.top - (if (first) rim else 0).toFloat(), parent.width.toFloat(),
                view.bottom + (if (last) rim else 0).toFloat(), radii, Path.Direction.CW)
            canvas.drawPath(path, paint)
        }
    }

    private companion object { const val RIM = 3f }
}

/**
 * Fork, stage 132: the touched emoji of the Block look stands on a lit stone and jumps up a little. A quick tap shows for [HOLD] ms.
 * Everything follows from the time.
 */
internal class EmojiPop(private val view: KeyboardView, private val palette: BlockStyle.Palette) {
    private val unit = BlockStrip.px(view.context, 1f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var key: Key? = null
    private var downAt = 0L
    private var upAt = STILL_DOWN
    private var motion = false

    private fun now() = AnimationUtils.currentAnimationTimeMillis()

    fun press(pressed: Key) {
        key?.let(view::invalidateKey)
        key = pressed
        downAt = now()
        upAt = STILL_DOWN
        motion = BlockStrip.motion(view.context)
    }

    fun release(released: Key) {
        if (key === released && upAt == STILL_DOWN) upAt = if (motion) maxOf(now(), downAt + HOLD) else now()
    }

    /** How far the emoji is up, 0 at rest. */
    private fun up(time: Long): Float {
        if (!motion) return if (time < upAt) 1f else 0f
        val rise = BlockMotion.spring(BlockMotion.progress(time - downAt, RISE))
        return if (time < upAt) rise else BlockMotion.lerp(rise, 0f, BlockMotion.progress(time - upAt, FALL))
    }

    /** Draws the stone under [drawn]; the canvas is at the place of the key. */
    fun drawStone(drawn: Key, canvas: Canvas) {
        if (drawn !== key) return
        val time = now()
        val up = up(time)
        if (up > 0f) {
            val size = BlockMotion.lerp(0.7f, 1f, up) / 2f
            val cx = drawn.drawWidth / 2f
            val cy = drawn.height / 2f
            val halfW = drawn.drawWidth * size - unit
            val halfH = drawn.height * size - unit
            paint.color = palette.lit
            paint.alpha = (255 * min(1f, up)).toInt()
            canvas.drawRoundRect(cx - halfW, cy - halfH, cx + halfW, cy + halfH, RADIUS * unit, RADIUS * unit, paint)
        }
        if (motion && (time - downAt < RISE || (upAt != STILL_DOWN && time - upAt < FALL))) view.postInvalidateOnAnimation()
        else if (up <= 0f) key = null
    }

    /** Makes [drawn] larger while it is up; returns the count to restore, or -1. */
    fun beginEmoji(drawn: Key, canvas: Canvas): Int {
        if (drawn !== key) return -1
        val scale = 1f + GROWTH * up(now())
        val count = canvas.save()
        canvas.scale(scale, scale, drawn.drawWidth / 2f, drawn.height / 2f)
        return count
    }

    companion object {
        private const val RISE = 160L
        private const val HOLD = 120L
        private const val FALL = 180L
        private const val GROWTH = 0.12f
        private const val RADIUS = 13f
        private const val STILL_DOWN = Long.MAX_VALUE

        @JvmStatic fun forView(view: KeyboardView): EmojiPop? = BlockStrip.palette()?.let { EmojiPop(view, it) }
    }
}
