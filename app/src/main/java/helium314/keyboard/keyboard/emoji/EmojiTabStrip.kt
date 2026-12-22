// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.LinearLayout
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.BlockStrip
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Fork, stage 132: the categories above the emoji list. A tap jumps to a category as before; a finger that moves along the strip leafs
 * through all of them. In the Block look they lie on one slab, and a lit stone slides to the category the list is in. At the end stands the
 * button for more rows ([EmojiOverview]) where there is room for them. A category is an [ImageView] with its category as tag.
 */
internal class EmojiTabStrip(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {
    /** The finger moved onto another category. */
    var onLeaf: ((EmojiCategory.Category) -> Unit)? = null

    private val palette = BlockStrip.palette()
    private val unit = BlockStrip.px(context, 1f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var marked: View? = null
    private var overview: ImageView? = null
    private var overviewStone: BlockStrip.Stone? = null

    // the lit stone moves from where it is; everything follows from the time
    private var from = Float.NaN
    private var at = 0L
    private var moves = false

    private var downX = 0f
    private var downY = 0f
    private var leafing = false
    private var touched = false
    private var afterLift: (() -> Unit)? = null

    init {
        setWillNotDraw(false)
        if (palette != null) setPadding(((BlockPanel.EDGE + RIM) * unit).toInt(), 0, (BlockPanel.EDGE * unit).toInt(), 0)
    }

    private val tabs get() = (0 until childCount).map(::getChildAt).filter { it.tag is EmojiCategory.Category }

    fun addTab(category: EmojiCategory.Category, icon: Int, description: String): ImageView {
        val colors = Settings.getValues().mColors
        val tab = ImageView(context)
        if (palette == null) {
            colors.setBackground(tab, ColorType.STRIP_BACKGROUND)
            colors.setColor(tab, ColorType.EMOJI_CATEGORY)
            tab.setImageResource(icon)
            tab.scaleType = ImageView.ScaleType.CENTER
        } else {
            tab.setImageResource(blockIcon(category) ?: icon)
            tab.scaleType = ImageView.ScaleType.FIT_CENTER
        }
        tab.contentDescription = description
        tab.tag = category
        addView(tab, tabs.size, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        return tab
    }

    /** The button that shows more rows and takes them back; [onClick] is told of a tap. */
    fun addOverviewButton(onClick: OnClickListener) {
        val button = ImageView(context)
        button.setImageResource(R.drawable.block_ic_caret_double_up)
        button.scaleType = ImageView.ScaleType.FIT_CENTER
        button.isFocusable = true
        button.setOnClickListener(onClick)
        if (palette != null) overviewStone = BlockStrip.leftStone(context, palette).also { button.background = it }
        else Settings.getValues().mColors.setBackground(button, ColorType.STRIP_BACKGROUND)
        overview = button
        addView(button, LayoutParams((BlockStrip.SLOT_WIDTH * unit).toInt(), ViewGroup.LayoutParams.MATCH_PARENT).apply {
            marginStart = ((OVERVIEW_GAP + RIM) * unit).toInt()
        })
        BlockStrip.unclip(this, this) // the pressed stone is wider than its place
    }

    fun showOverview(available: Boolean, on: Boolean) {
        val button = overview ?: return
        button.visibility = if (available) View.VISIBLE else View.GONE
        button.contentDescription = context.getString(if (on) R.string.emoji_overview_less else R.string.emoji_overview_more)
        overviewStone?.open = on
        val turn = if (on) 180f else 0f
        button.animate().cancel()
        if (button.isShown && button.rotation != turn && BlockStrip.motion(context))
            button.animate().rotation(turn).setDuration(BlockStrip.MORPH).setInterpolator(BlockStrip.SPRING).start()
        else button.rotation = turn
        if (palette != null) tint(button, if (on) palette.onLit else palette.ink)
        else Settings.getValues().mColors.setColor(button, ColorType.EMOJI_CATEGORY)
    }

    /** The list is in [category]. */
    fun mark(category: EmojiCategory.Category) {
        val tab = findViewWithTag<View>(category)
        if (tab === marked) return
        val old = marked
        if (palette == null) {
            (old as? ImageView)?.let { Settings.getValues().mColors.setColor(it, ColorType.EMOJI_CATEGORY) }
            (tab as? ImageView)?.let { Settings.getValues().mColors.setColor(it, ColorType.EMOJI_CATEGORY_SELECTED) }
        } else {
            from = markerX(now())
            at = now()
            moves = !from.isNaN() && isShown && BlockStrip.motion(context)
            invalidate()
        }
        old?.isSelected = false
        tab?.isSelected = true // read out by TalkBack
        marked = tab
    }

    private fun now() = AnimationUtils.currentAnimationTimeMillis()

    /** The middle of the lit stone at [time], or NaN while there is none. */
    private fun markerX(time: Long): Float {
        val tab = marked?.takeIf { it.width > 0 } ?: return Float.NaN
        val target = (tab.left + tab.right) / 2f
        if (!moves || from.isNaN()) return target
        return BlockMotion.lerp(from, target, BlockMotion.spring(BlockMotion.progress(time - at, SLIDE)))
    }

    /** Where the lit stone is now (tests). */
    internal val markerNow get() = markerX(now())

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (palette == null) return
        val room = max(0, (h - (BlockStrip.ICON * unit).toInt()) / 2)
        for (i in 0 until childCount) getChildAt(i).setPadding(0, room, 0, room)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = palette ?: return
        val all = tabs
        if (all.isEmpty()) return
        val time = now()
        val half = BlockStrip.SLOT_HEIGHT * unit / 2f
        val middle = height / 2f
        val left = all.minOf { it.left } - RIM * unit
        val right = all.maxOf { it.right } + RIM * unit
        paint.color = p.functionalKey
        canvas.drawRoundRect(left, middle - half, right, middle + half, half, half, paint)
        val x = markerX(time)
        val tabWidth = all.first().width.toFloat()
        if (!x.isNaN()) {
            val w = max(tabWidth, 2f * half) / 2f
            val cx = x.coerceIn(left + w, max(left + w, right - w))
            paint.color = p.lit
            canvas.drawRoundRect(cx - w, middle - half, cx + w, middle + half, half, half, paint)
        }
        // an icon turns dark as far as the lit stone is under it
        for (tab in all) {
            val cover = if (x.isNaN()) 0f else 1f - min(1f, abs((tab.left + tab.right) / 2f - x) / tabWidth)
            tint(tab as ImageView, BlockMotion.mix(p.ink, p.onLit, cover))
        }
        if (moves && time - at < SLIDE) postInvalidateOnAnimation() else moves = false
    }

    private fun tint(view: ImageView, color: Int) {
        if (view.getTag(R.id.block_strip_ink) == color) return
        view.setTag(R.id.block_strip_ink, color)
        view.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
    }

    // ---- leafing with the finger ----

    /**
     * Does [action] of a long press once the finger is lifted, or not at all if it moves along the strip first: someone may rest on the
     * clock before he leafs, and its long press deletes the recent emojis. At once without a finger (TalkBack).
     */
    fun afterLongPress(action: () -> Unit) { if (touched) afterLift = action else action() }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            touched = true
            afterLift = null
        }
        val handled = super.dispatchTouchEvent(e)
        if (leafing || e.actionMasked == MotionEvent.ACTION_CANCEL) afterLift = null
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) {
            touched = false
            afterLift?.let { afterLift = null; it() }
        }
        return handled
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x
                downY = e.y
                leafing = false
            }
            MotionEvent.ACTION_MOVE -> {
                val tab = tabs.firstOrNull { downX >= it.left && downX < it.right }
                if (tab != null && abs(e.x - downX) > slop && abs(e.x - downX) > abs(e.y - downY)) {
                    leafing = true
                    leafTo(e.x)
                }
            }
        }
        return leafing
    }

    @SuppressLint("ClickableViewAccessibility") // the tabs themselves are clicked, this is only the finger moving over them
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> return true // beside the tabs: nothing below may get it
            MotionEvent.ACTION_MOVE -> if (leafing) leafTo(e.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> leafing = false
        }
        return true
    }

    private fun leafTo(x: Float) {
        val all = tabs
        val tab = all.minByOrNull { abs((it.left + it.right) / 2f - x) } ?: return
        if (tab !== marked) onLeaf?.invoke(tab.tag as EmojiCategory.Category)
    }

    companion object {
        private const val SLIDE = 240L
        private const val OVERVIEW_GAP = 6f
        /** The slab goes on this far beside the tabs, so that the lit stone, wider than a tab, stands in the middle of the outer ones too. */
        private const val RIM = 3f

        /** The icons of the Block look; the one of the emoticons is already drawn of signs. */
        private fun blockIcon(category: EmojiCategory.Category): Int? = when (category) {
            EmojiCategory.Category.RECENTS -> R.drawable.block_ic_clock
            EmojiCategory.Category.SMILEYS -> R.drawable.block_ic_smiley
            EmojiCategory.Category.PEOPLE -> R.drawable.block_ic_hand_waving
            EmojiCategory.Category.NATURE -> R.drawable.block_ic_paw_print
            EmojiCategory.Category.FOOD -> R.drawable.block_ic_hamburger
            EmojiCategory.Category.TRAVEL_PLACES -> R.drawable.block_ic_car_profile
            EmojiCategory.Category.ACTIVITIES -> R.drawable.block_ic_soccer_ball
            EmojiCategory.Category.OBJECTS -> R.drawable.block_ic_lightbulb
            EmojiCategory.Category.SYMBOLS -> R.drawable.block_ic_hash
            EmojiCategory.Category.FLAGS -> R.drawable.block_ic_flag
            EmojiCategory.Category.EMOTICONS -> null
        }
    }
}
