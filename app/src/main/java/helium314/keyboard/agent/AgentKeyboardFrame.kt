// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.graphics.PointF
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.widget.FrameLayout
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.latin.R
import kotlin.math.hypot

/**
 * Overlays follow the engine's measured size and never enlarge the IME. They end above the
 * system navigation bar: the keyboard keeps empty padding there, an overlay would put buttons
 * under the bar where they cannot be tapped.
 */
class AgentKeyboardFrame(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    /** Height at the bottom of this frame that the navigation bar covers. */
    var overlayBottomInset = 0
        internal set(value) {
            val bounded = value.coerceAtLeast(0)
            if (field != bounded) { field = bounded; requestLayout() }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val keyboard = getChildAt(0)
        measureChildWithMargins(keyboard, widthMeasureSpec, 0, heightMeasureSpec, 0)
        setMeasuredDimension(resolveSize(keyboard.measuredWidth + paddingLeft + paddingRight, widthMeasureSpec),
            resolveSize(keyboard.measuredHeight + paddingTop + paddingBottom, heightMeasureSpec))
        val overlayHeight = (measuredHeight - paddingTop - paddingBottom - overlayBottomInset).coerceAtLeast(0)
        for (index in 1 until childCount) {
            getChildAt(index).measure(MeasureSpec.makeMeasureSpec((measuredWidth - paddingLeft - paddingRight).coerceAtLeast(0), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(overlayHeight, MeasureSpec.EXACTLY))
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val covered = coveredByNavigationBar()
        // Changing the inset requests another layout pass; post so it is not dropped mid-layout.
        if (covered != overlayBottomInset) post { overlayBottomInset = covered }
    }

    /** How far this frame reaches into the navigation bar area of its window, in pixels. */
    private fun coveredByNavigationBar(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0 // older systems inset the IME window themselves
        val bar = rootWindowInsets?.getInsets(WindowInsets.Type.navigationBars())?.bottom ?: return 0
        if (bar <= 0) return 0
        val location = IntArray(2)
        getLocationInWindow(location)
        return navigationOverlap(location[1] + height, rootView.height, bar)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateOverlayAccessibility()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        RgbLighting.setOverlayOpen(false) // a new frame reports its own overlays when it is attached
    }

    /** Where a finger was lifted last, and where the one was that closed a page. */
    private var lift = PointF()
    private var closedAt = PointF()
    private var secondTapUntil = 0L
    private var swallowing = false

    /** Stage 135: a tap has closed a page. A second one at the same place right after it is not meant for the key that lies there now. */
    fun ignoreSecondTap() {
        closedAt = lift
        secondTapUntil = SystemClock.uptimeMillis() + ViewConfiguration.getDoubleTapTimeout()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val x = event.getX(event.actionIndex)
        val y = event.getY(event.actionIndex)
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) lift = PointF(x, y)
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            // when it was touched, not when a busy keyboard gets to it
            val second = event.eventTime < secondTapUntil && hypot(x - closedAt.x, y - closedAt.y) < SAME_PLACE * resources.displayMetrics.density
            if (action == MotionEvent.ACTION_DOWN) swallowing = second
            else if (second && !swallowing) { // another finger still rests on the page: all of this touch ends, as every key below may be hit
                val end = MotionEvent.obtain(event).apply { this.action = MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(end)
                end.recycle()
                swallowing = true
            }
        }
        return swallowing || super.dispatchTouchEvent(event)
    }

    private var shownOverlays = emptyList<View>()

    /**
     * Stage 131: a page that opens over the keys comes up, and the keys open their joints again when the last one is gone (Block look,
     * animations on). The tool grid brings its rows in itself; the wheel lives only while a finger is down.
     */
    private fun moveOverlays() {
        val shown = (1 until childCount).map(::getChildAt).filter { it.visibility == View.VISIBLE && it !is AgentWheelView }
        val before = shownOverlays
        shownOverlays = shown
        shown.filter { it !in before && it !is ToolGridView }.forEach { BlockPanel.enter(it) }
        if (before.isNotEmpty() && shown.isEmpty()) findViewById<MainKeyboardView>(R.id.keyboard_view)?.takeIf { it.isShown }?.blockPainter?.rise(0L)
    }

    fun updateOverlayAccessibility() {
        moveOverlays()
        // every shown overlay covers the keys and the strip, so the light has no frames to draw while one is open
        // (stage 70, A1); the flat menu covers only the key area below the strip (N1)
        if (isAttachedToWindow) {
            val shown = (1 until childCount).map(::getChildAt).filter { it.visibility == View.VISIBLE }
            RgbLighting.setOverlayOpen(shown.any { !isKeyAreaMenu(it) }, shown.any { isKeyAreaMenu(it) })
        }
        // the menu keeps the strip usable and hides only the keys itself, see FlatStrip.toggleMenu
        val show = (1 until childCount).map(::getChildAt).any { it.visibility == View.VISIBLE && !isKeyAreaMenu(it) }
        getChildAt(0).importantForAccessibility = if (show)
            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
    }

    companion object {
        /** How far apart the two halves of a double tap may be, in dp. */
        private const val SAME_PLACE = 48f

        /** The flat menu and the tool grid (stage 85) cover only the key area; the strip above stays usable. */
        private fun isKeyAreaMenu(view: View) = view is FlatMenuView || view is ToolGridView

        /** Pure geometry: the part of [0, frameBottom] that lies below the bar's top edge. */
        internal fun navigationOverlap(frameBottom: Int, windowHeight: Int, barHeight: Int): Int =
            (frameBottom - (windowHeight - barHeight)).coerceIn(0, barHeight.coerceAtLeast(0))
    }
}
