// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.LayoutDirection
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.ImageButton
import android.widget.ImageView
import androidx.core.graphics.drawable.DrawableCompat
import helium314.keyboard.latin.R
import helium314.keyboard.latin.suggestions.BlockStrip
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Stage 115c, part 2: the panels of the Block look, the tool grid and the clipboard, as in the preview ("SecondHand: Block"). Their
 * tools and cards are stones in two joined columns: a joint of [GAP] between them, [EDGE] to the edge of the keyboard, the plate's
 * outer corners round ([BlockStyle.OUTER_RADIUS]), the inner ones small ([BlockStyle.INNER_RADIUS]). Under the finger a stone gets
 * round corners, the light runs out from the finger over it and its text and icon turn dark, like a function key of the keyboard
 * ([BlockKeyPainter]); the press shows for at least [HOLD] ms. Lengths are in the preview's units ([BlockStrip.DP_PER_UNIT]).
 */
internal object BlockPanel {
    const val GAP = BlockStyle.GAP
    /** Room between the columns and the edge of the keyboard. */
    const val EDGE = 5f
    /** A pressed tool is nearly a pill; a pressed card takes the outer corner all round. */
    const val TOOL_PRESSED_RADIUS = 29f
    const val CARD_PRESSED_RADIUS = BlockStyle.OUTER_RADIUS
    /** The shortest time a press shows, also for a quick tap. */
    const val HOLD = 100L

    // the header of a page: a round key that goes back, then the title (as the clipboard has it)
    const val ROUND_KEY = 36f
    private const val ROUND_ICON = 22f
    const val ROUND_KEY_START = 6.54f // its centre is 24.54 units from the edge
    const val TITLE_GAP = 13.66f // the title starts 56.2 units from the edge
    const val TITLE_TEXT = 21f

    /** A round key of a header: a stone of the key colour, darker under the finger, with a 22 unit icon. */
    fun roundKey(button: ImageButton, p: BlockStyle.Palette): ImageButton {
        button.scaleType = ImageView.ScaleType.FIT_CENTER
        val inset = Math.round(BlockStrip.px(button.context, (ROUND_KEY - ROUND_ICON) / 2))
        button.setPadding(inset, inset, inset, inset)
        button.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            color = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(p.pressed, p.key))
        }
        return button
    }

    // corners of a stone that are corners of the plate, in the direction of the layout
    const val TOP_START = 1
    const val TOP_END = 2
    const val BOTTOM_END = 4
    const val BOTTOM_START = 8

    /** The corners of the plate that the stone in [column] of [columns] on a row takes, for the first and the last row. */
    fun corners(column: Int, columns: Int, firstRow: Boolean, lastRow: Boolean): Int {
        var c = 0
        if (firstRow && column == 0) c = c or TOP_START
        if (firstRow && column == columns - 1) c = c or TOP_END
        if (lastRow && column == 0) c = c or BOTTOM_START
        if (lastRow && column == columns - 1) c = c or BOTTOM_END
        return c
    }

    // stage 131: a panel comes up in place of the keys, its rows one after the other from the top
    const val ENTER = 280L
    const val ENTER_FADE = 130L
    const val ENTER_STEP = 24L
    const val ENTER_RISE = 14f
    private const val ENTER_ROWS = 8
    private val entering = mutableSetOf<Animator>()

    /** Panels that are still coming up are in place at once: a finger is down, and the touched view is looked for where it is drawn. */
    @JvmStatic fun settle() = entering.toList().forEach { it.cancel() }

    /**
     * The [rows] of a panel that has just opened come up one after the other; at once with system animations off. One animator for all of
     * them, on its own clock: a panel that is hidden or taken out half way never stays see-through.
     */
    @JvmStatic fun enter(rows: List<View>) {
        val first = rows.firstOrNull() ?: return
        (first.getTag(R.id.block_panel_enter) as? Animator)?.cancel()
        if (!BlockStrip.motion(first.context)) return
        val rise = BlockStrip.px(first.context, ENTER_RISE)
        fun show(time: Float) = rows.forEachIndexed { i, row ->
            val t = time.toLong() - min(i, ENTER_ROWS) * ENTER_STEP
            row.alpha = BlockMotion.progress(t, ENTER_FADE)
            row.translationY = rise * (1f - BlockMotion.spring(BlockMotion.progress(t, ENTER)))
        }
        val total = (ENTER + min(rows.lastIndex, ENTER_ROWS) * ENTER_STEP).toFloat()
        val animator = ValueAnimator.ofFloat(0f, total).setDuration(total.toLong())
        animator.interpolator = null
        animator.addUpdateListener { show(it.animatedValue as Float) }
        animator.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                entering.remove(animation)
                rows.forEach { it.alpha = 1f; it.translationY = 0f; it.setTag(R.id.block_panel_enter, null) }
            }
        })
        first.setTag(R.id.block_panel_enter, animator)
        entering += animator
        show(0f)
        animator.start()
    }

    /** The keys and the title of the [header] over a panel come up one after the other (Block look only). */
    @JvmStatic fun enterHeader(header: ViewGroup) { if (BlockStrip.palette() != null) enter((0 until header.childCount).map(header::getChildAt)) }

    /** The whole [panel] comes up in place of the keys (Block look only). */
    @JvmStatic fun enter(panel: View) { if (BlockStrip.palette() != null) enter(listOf(panel)) }

    private fun now() = AnimationUtils.currentAnimationTimeMillis()
    private const val STILL_DOWN = Long.MAX_VALUE

    /**
     * The background of a tool or a card: a stone of the key colour with [corners] of the plate round. It follows the pressed state
     * of its view and the point the finger touches (the view's hotspot). [onInk] gets how far text and icon have turned from their
     * colours at rest to the colour on light ([BlockStyle.Palette.onLit]), 0 to 1, whenever that changes. It is reported while the
     * stone is drawn, before the view draws its text in the same frame. [stroke], if not 0, outlines the stone.
     */
    class Stone(
        context: Context,
        private val palette: BlockStyle.Palette,
        corners: Int,
        private val pressedRadius: Float,
    ) : Drawable() {
        var corners = corners
            set(value) { if (field != value) { field = value; invalidateSelf() } }
        /** The surface at rest. */
        var fill = palette.key
            set(value) { if (field != value) { field = value; invalidateSelf() } }
        /** The light of a press. A stone that is lit already needs another one to show it (stage 135). */
        var light = palette.lit
            set(value) { if (field != value) { field = value; invalidateSelf() } }
        var stroke = 0
            set(value) { if (field != value) { field = value; invalidateSelf() } }
        var onInk: ((Float) -> Unit)? = null
        private var reported = -1f

        private val unit = BlockStrip.px(context, 1f)
        private val motionOf = { BlockStrip.motion(context) }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private val lightPath = Path()
        private val strokePath = Path()
        private val rect = RectF()
        private val radii = FloatArray(8)

        private var pressed = false
        private var motion = false
        /**
         * The last press: from [downAt] to [upAt] (still down: [STILL_DOWN]), at least [HOLD] ms long; the values when it started, so
         * that a press during the way back turns from where the stone is. Everything follows from the time: nothing is scheduled.
         */
        private var downAt = Long.MIN_VALUE / 4
        private var upAt = Long.MIN_VALUE / 4
        private var light0 = 0f
        private var round0 = 0f
        private var ink0 = 0f
        private var px = Float.NaN
        private var py = Float.NaN

        /** Progress of a movement [elapsed] ms after its start; at once without motion. */
        private fun p(elapsed: Long, duration: Long) = if (motion) BlockMotion.progress(elapsed, duration) else 1f

        private fun lightIn(time: Long) = BlockMotion.lerp(light0, 1f, BlockMotion.LIGHT.getInterpolation(p(time - downAt, BlockMotion.LIGHT_IN)))
        private fun roundIn(time: Long) = BlockMotion.lerp(round0, 1f, BlockMotion.spring(p(time - downAt, BlockMotion.ROUND_IN)))
        private fun inkIn(time: Long) = BlockMotion.lerp(ink0, 1f, p(time - downAt, BlockMotion.INK_IN))

        private fun light(time: Long): Float = if (time < upAt) lightIn(time)
            else BlockMotion.lerp(lightIn(upAt), 0f, BlockMotion.LIGHT.getInterpolation(p(time - upAt, BlockMotion.LIGHT_OUT)))

        private fun round(time: Long): Float = if (time < upAt) roundIn(time)
            else BlockMotion.lerp(roundIn(upAt), 0f, BlockMotion.spring(p(time - upAt, BlockMotion.ROUND_OUT)))

        private fun ink(time: Long): Float = if (time < upAt) inkIn(time)
            else BlockMotion.lerp(inkIn(upAt), 0f, p(time - upAt - BlockMotion.INK_OUT_DELAY, BlockMotion.INK_OUT))

        /** Whether something still moves at [time]: the press coming in, the rest of a short press, the way back. */
        private fun moving(time: Long) = motion && (time - downAt < BlockMotion.ROUND_IN ||
            (upAt != STILL_DOWN && time - upAt < maxOf(BlockMotion.ROUND_OUT, BlockMotion.LIGHT_OUT, BlockMotion.INK_OUT_DELAY + BlockMotion.INK_OUT)))

        /** The light now, 0 at rest and 1 over the whole stone (tests). */
        val lightNow: Float get() = light(now())

        /** How far text and icon have turned to the colour on light now. */
        val inkNow: Float get() = ink(now())

        override fun isStateful() = true

        override fun onStateChange(state: IntArray): Boolean {
            val down = state.contains(android.R.attr.state_pressed)
            if (down == pressed) return false
            val time = now()
            if (down) {
                light0 = light(time); round0 = round(time); ink0 = ink(time)
                motion = motionOf()
                downAt = time
                upAt = STILL_DOWN
            } else {
                // a quick tap still shows: the press lasts at least HOLD ms
                upAt = if (motion) maxOf(time, downAt + HOLD) else time
            }
            pressed = down
            invalidateSelf()
            return true
        }

        override fun setHotspot(x: Float, y: Float) {
            px = x
            py = y
        }

        private fun shape(time: Long) {
            rect.set(bounds)
            // the view's own direction: DrawableCompat only knows it from Android 6
            val rtl = ((callback as? View)?.layoutDirection ?: DrawableCompat.getLayoutDirection(this)) == LayoutDirection.RTL
            val r = round(time)
            val cap = min(rect.width(), rect.height()) / 2f
            fun corner(flag: Int) = min(BlockMotion.lerp(
                (if (corners and flag != 0) BlockStyle.OUTER_RADIUS else BlockStyle.INNER_RADIUS) * unit, pressedRadius * unit, r), cap).coerceAtLeast(0f)
            // physical corners: top left, top right, bottom right, bottom left
            val tl = corner(if (rtl) TOP_END else TOP_START)
            val tr = corner(if (rtl) TOP_START else TOP_END)
            val br = corner(if (rtl) BOTTOM_START else BOTTOM_END)
            val bl = corner(if (rtl) BOTTOM_END else BOTTOM_START)
            radii[0] = tl; radii[1] = tl; radii[2] = tr; radii[3] = tr
            radii[4] = br; radii[5] = br; radii[6] = bl; radii[7] = bl
            path.reset()
            path.addRoundRect(rect, radii, Path.Direction.CW)
        }

        override fun draw(canvas: Canvas) {
            val time = now()
            shape(time)
            paint.color = fill
            canvas.drawPath(path, paint)
            val light = light(time)
            if (light > 0f) {
                paint.color = this.light
                if (light >= 1f) canvas.drawPath(path, paint)
                else {
                    val x = (if (px.isNaN()) rect.centerX() else px).coerceIn(rect.left, rect.right)
                    val y = (if (py.isNaN()) rect.centerY() else py).coerceIn(rect.top, rect.bottom)
                    // as far as the farthest corner, and a little more (the preview adds 2 units)
                    val reach = max(max(hypot(x - rect.left, y - rect.top), hypot(x - rect.right, y - rect.top)),
                        max(hypot(x - rect.left, y - rect.bottom), hypot(x - rect.right, y - rect.bottom))) + 2f * unit
                    lightPath.reset()
                    lightPath.addCircle(x, y, reach * light, Path.Direction.CW)
                    lightPath.op(path, Path.Op.INTERSECT)
                    canvas.drawPath(lightPath, paint)
                }
            }
            if (stroke != 0) {
                // inside the stone, as GradientDrawable draws it: a line on the edge would lose its outer half to the parent's clip
                val half = 0.75f * unit
                val inner = FloatArray(8) { (radii[it] - half).coerceAtLeast(0f) }
                strokePath.reset()
                strokePath.addRoundRect(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half, inner, Path.Direction.CW)
                paint.color = stroke
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2 * half
                canvas.drawPath(strokePath, paint)
                paint.style = Paint.Style.FILL
            }
            val ink = ink(time)
            if (ink != reported) {
                reported = ink
                onInk?.invoke(ink)
            }
            if (moving(time)) invalidateSelf()
        }

        /**
         * The shape of the stone. Only from Android 13 can a view be clipped to it (before, only rectangles, circles and round
         * rectangles with one radius clip): pictures in a card are clipped on their own there ([FlatClipboard.styleCard]).
         */
        override fun getOutline(outline: Outline) {
            shape(now())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                outline.setPath(path)
                return
            }
            // older Skia may judge touching arcs not convex, and setConvexPath throws then
            @Suppress("DEPRECATION")
            if (path.isConvex) outline.setConvexPath(path)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
