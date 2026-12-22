// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.agent

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.PointF
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.ImageView
import helium314.keyboard.latin.suggestions.BarDrag
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import dev.agentkeyboard.core.RgbColors
import dev.agentkeyboard.core.Seen
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.FlatStyle
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.StripIconColors
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.getStringResourceOrName
import java.util.Locale

/**
 * Fork, stage 85: the panel of all tools in the key area, in every style. The left key of the fixed bar opens it;
 * the strip above stays visible and usable, touches there pass through this view (as with [FlatMenuView], whose
 * layout it follows: pills 48 dp high in two columns, 24 dp side margins, 8 dp gaps). A tap on a pill closes the
 * panel first and then reports the tool, so the tool runs exactly like its key in the bar. A tool that the field
 * does not allow is dimmed and does not react. In the Block look its rows come up one after the other (stage 131).
 *
 * Stage 86: a button "Anpassen" at the top starts the edit mode of the bar ([onEditRequested]). While [editListener] is
 * set, the panel shows the hint "Zum Personalisieren halten und ziehen" instead, a tap on a pill adds the tool to the
 * bar or takes it out ([EditListener.onTap]), holding a pill starts a drag ([EditListener.onDrag]), and a tool dropped on
 * the panel is reported to [dropListener]. Tools that are in the bar are shown dimmed ([setMarked]).
 */
class ToolGridView(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {
    /** One pill: the tool and whether the current field allows it. */
    class Tool(val key: ToolbarKey, val available: Boolean = true, val reason: helium314.keyboard.latin.utils.BarTools.Reason? = null)

    /** What the panel asks of the edit mode of the bar (stage 86). */
    interface EditListener {
        /** A tap on a pill: the tool goes into the bar or out of it. */
        fun onTap(key: ToolbarKey)
        /** The last change can be taken back ("Rückgängig"). */
        fun canUndo(): Boolean
        fun onUndo()
        /** "Zurücksetzen" was confirmed in the panel: the standard bar comes back. */
        fun onReset()
        /** Actions for screen readers on the pill of [key]: the label and what it does (true when it did something). */
        fun actions(key: ToolbarKey): List<Pair<Int, () -> Boolean>>
    }

    /** A pill of a tool that the field does not allow was tapped: the owner of the panel says why (stage 88). */
    var onUnavailable: ((ToolbarKey, helium314.keyboard.latin.utils.BarTools.Reason?) -> Unit)? = null
    /** Called after the panel has closed itself because a pill was tapped. */
    var onTool: ((ToolbarKey) -> Unit)? = null
    /** The button "Anpassen" was tapped; the owner of the panel starts the edit mode. */
    var onEditRequested: (() -> Unit)? = null
    /** Non-null while the bar is being edited. */
    var editListener: EditListener? = null
        private set
    /**
     * Stage 88: the touch logic of the edit mode (see [BarDrag]); this view is the container that takes the touches of the bar
     * slots and of a drag, and draws the floating copy of the dragged tool above the bar and the panel.
     */
    var dragLogic: BarDrag? = null
    /** The tool of the bar slot under a point of this view (its coordinates), or null. */
    var slotAt: ((Float, Float) -> ToolbarKey?)? = null
    /** The events of the touch logic, after the logic has handled them; the owner updates the bar. */
    var onDragEvents: ((List<BarDrag.Event>) -> Unit)? = null
    /** Where the slot of [key] is in the bar after a drop (centre, in the coordinates of this view), for the floating copy to glide to. */
    var slotCentre: ((ToolbarKey) -> PointF?)? = null
    private var hintText: CharSequence? = null
    private var marked = emptySet<ToolbarKey>()
    private var lastTools = emptyList<Tool>()
    private var pillBackground = 0
    private var gridGround = Seen.of(0)
    private var liftedKey: ToolbarKey? = null
    private var keyColour = 0
    private var keyText = 0
    private var keyIcon = 0
    /** The palette of the Block look, or null in every other look (stage 115c): the tools are stones in joined columns then. */
    private var block: helium314.keyboard.keyboard.BlockStyle.Palette? = null
    /** Tests draw the panel in the colours of a design that is not the current one. */
    internal var colorsOverride: helium314.keyboard.latin.common.Colors? = null
    private val reasons = HashMap<ToolbarKey, helium314.keyboard.latin.utils.BarTools.Reason?>()
    /** Called whenever the panel goes away, for whatever reason. */
    var onClosed: (() -> Unit)? = null

    val isOpen: Boolean get() = visibility == VISIBLE

    private val content = LinearLayout(context)
    private val scroll = ScrollView(context)
    private val pills = LinkedHashMap<ToolbarKey, Button>()

    init {
        visibility = GONE
        // one finger at a time: a second finger on another pill must not act (stage 88, B7)
        isMotionEventSplittingEnabled = false
        scroll.isMotionEventSplittingEnabled = false
        content.isMotionEventSplittingEnabled = false
        content.orientation = LinearLayout.VERTICAL
        // swallow touches between the pills so that they do not reach the keys underneath
        content.isClickable = true
        content.isSoundEffectsEnabled = false
        scroll.isFillViewport = true
        scroll.isVerticalScrollBarEnabled = false
        scroll.addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun setVisibility(visibility: Int) {
        super.setVisibility(visibility)
        (parent as? AgentKeyboardFrame)?.updateOverlayAccessibility()
    }

    /** Why the pill of [key] is in the "off" look, or null when the tool is available (stage 88). */
    fun reason(key: ToolbarKey) = reasons[key]

    /** The pill of [key], or null when the panel does not list it. */
    fun pill(key: ToolbarKey): Button? = pills[key]

    /** The tools in the order of the panel, as built by the last [open]. */
    val listed: List<ToolbarKey> get() = pills.keys.toList()

    /** The hint line of the edit mode, null for the standard one. */
    val hint: TextView? get() = content.findViewById(R.id.agent_tool_grid_hint)

    /** Switches the edit mode on (with the listener) or off (null); the pills are built again. */
    fun setEditing(listener: EditListener?) {
        if (listener == null) { cancelTouch(); dragLogic = null; slotAt = null; onDragEvents = null; slotCentre = null }
        editListener = listener
        hintText = null
        if (listener == null) marked = emptySet()
        if (lastTools.isNotEmpty()) build(lastTools)
    }

    /** A line instead of the standard hint, e.g. that the bar is full; null for the standard hint again. */
    fun setHint(text: CharSequence?) {
        hintText = text
        hint?.text = text ?: context.getString(R.string.agent_grid_edit_hint)
    }

    /** The tools that are in the bar are dimmed in the panel while it is edited. */
    fun setMarked(keys: Set<ToolbarKey>) {
        marked = keys
        if (editListener == null) return
        refreshActions()
        pills.forEach { (key, pill) -> applyMark(key, pill) }
    }

    /** Shows [tools] below the strip, which is [stripHeight] pixels high. */
    fun open(stripHeight: Int, tools: List<Tool>) {
        build(tools)
        (scroll.layoutParams as LayoutParams).topMargin = stripHeight
        scroll.scrollTo(0, 0)
        scroll.requestLayout()
        visibility = VISIBLE
        if (block != null) BlockPanel.enter((0 until content.childCount).map(content::getChildAt)) // stage 131
    }

    fun close() {
        if (!isOpen) return
        cancelTouch()
        visibility = GONE
        editListener = null // the edit mode ends with the panel; what was dropped is saved already
        onClosed?.invoke()
    }

    /**
     * A child takes the gesture (the scroll view catching a fling with a touch, or scrolling) and asks not to be intercepted: from then on
     * this container sees neither moves nor the end of it. So the touch is over for the edit mode at once, before the hold timer
     * could pick a tool up under a finger that is only stopping the panel (stage 88, review).
     */
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        val logic = dragLogic
        if (disallowIntercept && logic != null && logic.phase == BarDrag.Phase.PRESSED) endTouch(logic)
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    override fun onDetachedFromWindow() {
        cancelTouch()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility != VISIBLE) close() // the keyboard was hidden
    }

    // ---- stage 88: the touches of the edit mode ----

    private var trackedPointer = -1
    private var floating: ImageView? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val holdTimer = Runnable {
        // (no check of the scroll position here: every way a child takes the gesture goes through requestDisallowInterceptTouchEvent, see there)
        val logic = dragLogic ?: return@Runnable
        handle(logic.tick(SystemClock.uptimeMillis()))
    }

    /** Forgets a touch (whatever state it was in); a drag in progress is given back like a cancel. */
    private fun endTouch(logic: BarDrag) {
        handler.removeCallbacks(holdTimer)
        trackedPointer = -1
        val events = logic.cancel()
        if (events.isNotEmpty()) handle(events)
    }

    private fun targetAt(x: Float, y: Float): BarDrag.Target? {
        slotAt?.invoke(x, y)?.let { return BarDrag.Target.Slot(it) }
        if (y < scroll.top) return null // the strip: only the slots count, the left key and the rest pass through
        for ((key, pill) in pills) if (rectOf(pill).contains(x, y)) return BarDrag.Target.Pill(key)
        return null
    }

    /** The bounds of [view] (a pill) in the coordinates of this view, scrolled. */
    private fun rectOf(view: View): RectF {
        var x = 0f
        var y = 0f
        var v: View = view
        while (v !== this) {
            val parent = v.parent as? View ?: break
            x += v.left - parent.scrollX
            y += v.top - parent.scrollY
            v = parent
        }
        return RectF(x, y, x + view.width, y + view.height)
    }

    /** Scrolls the panel so that the pill of [key] is in view (a finger does this by scrolling; the tests need it too). */
    fun revealPill(key: ToolbarKey) {
        val pill = pills[key] ?: return
        val r = rectOf(pill)
        if (r.top >= scroll.top && r.bottom <= height) return
        scroll.scrollBy(0, (r.top - scroll.top - dp(GAP_DP)).toInt())
    }

    /** The centre of the pill of [key] in the coordinates of this view, or null when it is not listed or scrolled out of sight. */
    fun pillCentre(key: ToolbarKey): PointF? {
        val pill = pills[key] ?: return null
        val r = rectOf(pill)
        if (r.bottom < scroll.top || r.top > height) return null
        val iconCentre = if (block != null) blockIconStart(pill) + units(BLOCK_ICON / 2) else dp(ICON_START_DP + 12f).toFloat()
        return PointF(r.left + iconCentre, r.centerY())
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val logic = dragLogic ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // a new gesture never fails on an old state: the end of the last one may have gone to the scroll view or a child
                endTouch(logic)
                val on = targetAt(ev.x, ev.y) ?: return false
                if (!logic.down(ev.getPointerId(0), ev.x, ev.y, ev.eventTime, on)) return false
                trackedPointer = ev.getPointerId(0)
                handler.postDelayed(holdTimer, (logic.holdDueAt() - ev.eventTime).coerceAtLeast(0L))
                return on is BarDrag.Target.Slot // a pill still works as a button (tap) and as a scroller until the drag starts
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> {
                if (trackedPointer < 0) return false
                val dragging = logic.phase == BarDrag.Phase.DRAGGING
                val events = feed(logic, ev)
                // a short touch on a pill is done here (the pill's own click would need a post that a view without a window never runs, and a cancelled child cannot click twice)
                return dragging || logic.phase == BarDrag.Phase.DRAGGING || events.any { it is BarDrag.Event.Tapped }
            }
        }
        return logic.phase == BarDrag.Phase.DRAGGING
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val logic = dragLogic ?: return super.onTouchEvent(ev)
        if (trackedPointer < 0) return false // nothing of ours: the touch passes to what is behind (the strip, the left key)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_UP -> { feed(logic, ev) }
        }
        return true // a second finger and the rest of a gesture that started here are ours (and ignored)
    }

    private fun feed(logic: BarDrag, ev: MotionEvent): List<BarDrag.Event> {
        val index = ev.findPointerIndex(trackedPointer)
        val pointerUp = ev.actionMasked == MotionEvent.ACTION_POINTER_UP
        if (ev.actionMasked == MotionEvent.ACTION_POINTER_UP && ev.getPointerId(ev.actionIndex) != trackedPointer) return emptyList() // another finger lifts: ignored
        if (index < 0) return emptyList()
        val x = ev.getX(index)
        val y = ev.getY(index)
        val events = when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> logic.move(trackedPointer, x, y, ev.eventTime)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> logic.up(trackedPointer, x, y, ev.eventTime)
            else -> logic.cancel()
        }
        if (logic.phase != BarDrag.Phase.PRESSED) handler.removeCallbacks(holdTimer)
        if (logic.phase == BarDrag.Phase.IDLE) trackedPointer = -1
        if (pointerUp && logic.phase != BarDrag.Phase.IDLE) return events
        handle(events)
        return events
    }

    private fun handle(events: List<BarDrag.Event>) {
        val logic = dragLogic ?: return
        if (events.isNotEmpty()) onDragEvents?.invoke(events)
        for (e in events) when (e) {
            is BarDrag.Event.PickedUp -> startFloating(e.key, e.fromBar)
            is BarDrag.Event.Dropped -> endFloating(e.key, e.toBar)
            is BarDrag.Event.Cancelled -> removeFloating()
            else -> Unit
        }
        if (logic.phase == BarDrag.Phase.DRAGGING) moveFloating(logic.x, logic.y)
    }

    private val floatingSize get() = dp(FLOAT_DP)

    private fun startFloating(key: ToolbarKey, fromBar: Boolean) {
        removeFloating()
        val colors = colorsOverride ?: Settings.getValues()?.mColors
        // the copy is the pill in the hand: the same opaque surface and icon colour as the pill (computed against the ground of the grid), so
        // that the icon is readable on the disc whatever is behind it (the grid, the bar) and whatever alpha the design's key colour has (88c, review A)
        val look = PillColors.normal(keyColour, gridGround, keyText, keyIcon)
        val disc = look.fill
        val ring = RgbColors.over(colors?.get(ColorType.ACTION_KEY_BACKGROUND) ?: FlatStyle.ACCENT, Seen.of(disc).argb)
        val icon = look.icon
        val view = ImageView(context)
        view.setImageDrawable(KeyboardIconsSet.instance.getNewDrawable(key.name, context)?.mutate()?.apply { setTint(icon) })
        view.scaleType = ImageView.ScaleType.FIT_CENTER
        val pad = dp(10f)
        view.setPadding(pad, pad, pad, pad)
        view.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(disc); setStroke(dp(2f), ring) }
        view.elevation = dp(10f).toFloat()
        view.outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        view.isClickable = false
        view.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        view.scaleX = SCALE; view.scaleY = SCALE
        view.contentDescription = null
        addView(view, LayoutParams(floatingSize, floatingSize))
        floating = view
        view.tag = key
        liftedKey = key
        pills[key]?.alpha = LIFTED_ALPHA // the pill of the tool being dragged stays as an empty place
        moveFloating(dragLogic?.x ?: 0f, dragLogic?.y ?: 0f)
    }

    /** The floating copy is centred under the finger (a pill is wide, so an offset from its centre would put the copy far from the finger), kept inside the keyboard window. */
    private fun moveFloating(x: Float, y: Float) {
        val view = floating ?: return
        val half = floatingSize / 2f
        view.x = x.coerceIn(half, (width - half).coerceAtLeast(half)) - half
        view.y = y.coerceIn(half, (height - half).coerceAtLeast(half)) - half
        view.visibility = VISIBLE
    }

    private fun endFloating(key: ToolbarKey, toBar: Boolean) {
        val view = floating ?: return
        floating = null
        liftedKey = null
        pills[key]?.let { applyMark(key, it) } // the pill's look follows the bar again
        val half = floatingSize / 2f
        val target = (if (toBar) slotCentre?.invoke(key) else pillCentre(key))
        if (target == null || !isAttachedToWindow) { removeView(view); return }
        view.animate().cancel()
        view.animate().x(target.x - half).y(target.y - half).scaleX(0.8f).scaleY(0.8f).alpha(0.2f).setDuration(GLIDE_MS)
            .withEndAction { removeView(view) }.start()
    }

    private fun removeFloating() {
        val view = floating ?: return
        floating = null
        view.animate().cancel()
        removeView(view)
        liftedKey = null
        (view.tag as? ToolbarKey)?.let { key -> pills[key]?.let { applyMark(key, it) } }
    }

    /** The floating copy while a drag is going on (tests and the owner look at it). */
    val floatingCopy: View? get() = floating

    /** Stops tracking a touch and removes the floating copy; nothing is saved here (the model drops its drag state). */
    fun cancelTouch() {
        handler.removeCallbacks(holdTimer)
        trackedPointer = -1
        dragLogic?.cancel()
        removeFloating()
    }

    private fun dp(value: Float) = Math.round(value * resources.displayMetrics.density)

    /** Pixels of [value] units of the Block preview. */
    private fun units(value: Float) = helium314.keyboard.latin.suggestions.BlockStrip.px(context, value)
    private fun unitsPx(value: Float) = Math.round(units(value))

    private fun build(tools: List<Tool>) {
        lastTools = tools
        content.removeAllViews()
        pills.clear()
        reasons.clear()
        val colors = colorsOverride ?: Settings.getValues()?.mColors
        val block = helium314.keyboard.latin.suggestions.BlockStrip.palette(colors)
        this.block = block
        val background = block?.ground ?: colors?.get(ColorType.MAIN_BACKGROUND) ?: FlatStyle.BACKGROUND
        val pill = block?.key ?: colors?.get(ColorType.KEY_BACKGROUND) ?: FlatStyle.KEY
        val text = block?.ink ?: colors?.get(ColorType.KEY_TEXT) ?: FlatStyle.LABEL
        val icon = block?.lit ?: colors?.get(ColorType.KEY_ICON) ?: FlatStyle.FUNCTIONAL_LABEL
        pillBackground = pill
        // the grid paints its ground OPAQUE (a translucent design colour over black: nothing else is known to be behind it), so that what the
        // colours are computed against is what is drawn (88c, review D); the pills are computed against the surface they really have
        val ground = Seen.of(background)
        gridGround = ground
        keyColour = pill; keyText = text; keyIcon = icon
        val look = if (block != null) normalLook() else PillColors.normal(pill, ground, text, icon)
        // the hint and the question stand on the GROUND, not on a pill: their own text colour (the design's key text moved until it reads on the ground)
        val groundText = StripIconColors.ensureContrast(text, ground)

        scroll.setBackgroundColor(ground.argb)
        if (block != null) content.setPadding(unitsPx(BlockPanel.EDGE), unitsPx(BLOCK_TOP), unitsPx(BlockPanel.EDGE), unitsPx(BlockPanel.EDGE))
        else content.setPadding(dp(SIDE_DP), dp(SIDE_DP), dp(SIDE_DP), dp(SIDE_DP))
        // the header keeps the layout it asks for (the "customize" button: as high as Undo/Reset, as wide as its content, centred)
        val headerView = header(look.text, look.icon, look.fill, groundText)
        val headerParams = (headerView.layoutParams as? LinearLayout.LayoutParams)
            ?: LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        content.addView(headerView, headerParams.apply { bottomMargin = if (block != null) unitsPx(BLOCK_HEADER_GAP) else dp(GAP_DP) })
        val rows = tools.chunked(COLUMNS)
        val height = if (block != null) unitsPx(BLOCK_ROW - BlockPanel.GAP) else dp(PILL_HEIGHT_DP)
        val gap = if (block != null) unitsPx(BlockPanel.GAP) else dp(GAP_DP)
        rows.forEachIndexed { rowIndex, rowTools ->
            // no baseline alignment: a pill with a two-line name has a lower first baseline and would be pushed down, out of its row (88c)
            val row = LinearLayout(context).apply { isMotionEventSplittingEnabled = false; isBaselineAligned = false }
            rowTools.forEachIndexed { column, tool ->
                val params = LinearLayout.LayoutParams(0, height, 1f)
                if (column > 0) params.marginStart = gap
                // Block: the stones of the first and the last row take the corners of the plate; a last tool alone is as wide as the plate
                val corners = BlockPanel.corners(column, rowTools.size, rowIndex == 0, rowIndex == rows.lastIndex)
                val button = pillButton(tool, pill, text, icon, column, corners)
                pills[tool.key] = button
                row.addView(button, params)
            }
            // a last row with one pill keeps the column width of the others (not in the Block look: there it spans both columns)
            if (rowTools.size < COLUMNS && block == null) repeat(COLUMNS - rowTools.size) {
                row.addView(View(context), LinearLayout.LayoutParams(0, height, 1f).apply { marginStart = gap })
            }
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            if (rowIndex > 0) params.topMargin = gap
            content.addView(row, params)
        }
    }

    /** Block: what a tool looks like at rest. */
    private fun normalLook(): PillColors.Look {
        val p = block!!
        return PillColors.Look(p.key, p.ink, p.lit, p.key)
    }

    /** Block: where the icon of a tool starts in its stone; the preview keeps the icons where the unjoined pills had them. */
    private fun blockIconStart(pill: View): Float {
        val column = (pill.getTag(R.id.block_panel_column) as? Int) ?: 0
        return units((if (column == 0) BLOCK_ICON_FIRST else BLOCK_ICON_SECOND) - BLOCK_ICON / 2)
    }

    /** The hint line while editing, else the button that starts the edit mode. */
    private fun header(textColor: Int, iconColor: Int, pillColor: Int, groundText: Int): View {
        val listener = editListener
        if (listener != null) {
            val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            box.addView(TextView(context).apply {
                id = R.id.agent_tool_grid_hint
                text = hintText ?: context.getString(R.string.agent_grid_edit_hint)
                setTextColor(groundText)
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, TEXT_DP)
                gravity = Gravity.CENTER
                setPadding(0, dp(GAP_DP), 0, dp(GAP_DP))
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            // "Rückgängig" and "Zurücksetzen" (with the question in the panel itself, no system dialog)
            val actions = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            val ask = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; visibility = GONE; id = R.id.agent_tool_grid_reset_ask }
            fun gap() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(EDIT_HEIGHT_DP)).apply { marginStart = dp(GAP_DP); marginEnd = dp(GAP_DP) }
            actions.addView(smallButton(R.id.agent_tool_grid_undo, R.string.agent_bar_edit_undo, textColor, pillColor) {
                if (listener.canUndo()) { listener.onUndo(); refreshActions() }
            }, gap())
            actions.addView(smallButton(R.id.agent_tool_grid_reset, R.string.agent_bar_edit_reset, textColor, pillColor) {
                actions.visibility = GONE; ask.visibility = VISIBLE
            }, gap())
            ask.addView(TextView(context).apply {
                setTextColor(groundText); setTextSize(TypedValue.COMPLEX_UNIT_DIP, TEXT_DP)
                text = context.getString(R.string.agent_bar_reset_ask)
                accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            }, gap())
            ask.addView(smallButton(R.id.agent_tool_grid_reset_yes, R.string.agent_bar_reset_yes, textColor, pillColor) {
                ask.visibility = GONE; actions.visibility = VISIBLE; listener.onReset(); refreshActions()
            }, gap())
            ask.addView(smallButton(R.id.agent_tool_grid_reset_no, R.string.agent_bar_reset_no, textColor, pillColor) {
                ask.visibility = GONE; actions.visibility = VISIBLE
            }, gap())
            box.addView(actions)
            box.addView(ask)
            return box
        }
        val p = block
        if (p != null) return Button(context, null, 0).apply {
            // Block: a lit pill with the word only, as in the preview; white under the finger like the microphone
            id = R.id.agent_tool_grid_edit
            text = context.getString(R.string.agent_grid_edit)
            isAllCaps = false
            setTextColor(p.onLit)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, units(BLOCK_EDIT_TEXT))
            typeface = BlockStyle.strongTypeface()
            gravity = Gravity.CENTER
            isSoundEffectsEnabled = false
            background = roundedBackground(p.lit, units(BLOCK_EDIT_HEIGHT) / 2f, Color.WHITE)
            minimumWidth = 0; minimumHeight = 0
            setPadding(unitsPx(BLOCK_EDIT_PADDING), 0, unitsPx(BLOCK_EDIT_PADDING), 0)
            setOnClickListener { onEditRequested?.invoke() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, unitsPx(BLOCK_EDIT_HEIGHT)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
        return Button(context, null, 0).apply {
            id = R.id.agent_tool_grid_edit
            text = context.getString(R.string.agent_grid_edit)
            isAllCaps = false
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, TEXT_DP)
            typeface = FlatStyle.labelTypeface
            gravity = Gravity.CENTER
            isSoundEffectsEnabled = false
            background = roundedBackground(pillColor, dp(EDIT_HEIGHT_DP) / 2f)
            minimumWidth = 0; minimumHeight = 0
            setPadding(dp(ICON_START_DP), 0, dp(ICON_START_DP), 0)
            val edit = androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_edit)?.mutate()?.apply { setTint(iconColor) }
                ?.let { InsetDrawable(it, 0, 0, dp(GAP_DP), 0) }
            setCompoundDrawablesRelativeWithIntrinsicBounds(edit, null, null, null)
            setOnClickListener { onEditRequested?.invoke() }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(EDIT_HEIGHT_DP)).apply { gravity = Gravity.CENTER_HORIZONTAL }
        }
    }

    private fun smallButton(buttonId: Int, textRes: Int, textColor: Int, pillColor: Int, action: () -> Unit) = Button(context, null, 0).apply {
        id = buttonId
        text = context.getString(textRes)
        isAllCaps = false
        setTextColor(StripIconColors.ensureContrast(textColor, Seen.of(pillColor))) // pillColor is a Look's fill: opaque
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, TEXT_DP)
        typeface = if (block != null) BlockStyle.textTypeface() else FlatStyle.labelTypeface
        gravity = Gravity.CENTER // a button without a style has its text at the top
        isSoundEffectsEnabled = false
        background = roundedBackground(pillColor, dp(EDIT_HEIGHT_DP) / 2f, block?.pressed ?: ColorUtils.blendARGB(pillColor, Color.WHITE, 0.15f))
        minimumWidth = 0; minimumHeight = 0
        setPadding(dp(ICON_START_DP), 0, dp(ICON_START_DP), 0)
        setOnClickListener { action() }
    }

    /** "Rückgängig" looks off while there is nothing to take back. */
    fun refreshActions() {
        val undo = content.findViewById<View>(R.id.agent_tool_grid_undo) ?: return
        undo.alpha = if (editListener?.canUndo() == true) 1f else 0.4f
    }

    private fun applyMark(key: ToolbarKey, pill: Button) {
        val label = key.name.lowercase(Locale.ROOT).getStringResourceOrName("", context)
        val inBar = key in marked
        // a tool in the bar has a duller pill (not an alpha: the text stays readable)
        val p = block
        val look = when {
            p != null && inBar -> PillColors.Look(p.functionalKey, p.ink, p.lit, p.functionalKey)
            p != null -> normalLook()
            inBar -> PillColors.inBar(keyColour, gridGround, keyText, keyIcon)
            else -> PillColors.normal(keyColour, gridGround, keyText, keyIcon)
        }
        stylePill(pill, key, look, outlined = inBar)
        pill.alpha = if (key == liftedKey) LIFTED_ALPHA else 1f // the pill of the tool in the hand stays an empty place
        pill.contentDescription = if (inBar) context.getString(R.string.agent_bar_in_bar, label) else label
    }

    /** Surface, text and icon of a pill (the icon is rebuilt: its tint cannot be changed from outside). */
    private fun stylePill(button: Button, key: ToolbarKey, look: PillColors.Look, outlined: Boolean = false) {
        val p = block
        if (p != null) { styleStone(button, key, look, p, outlined); return }
        button.setTextColor(look.text)
        button.background = roundedBackground(look.fill, dp(PILL_HEIGHT_DP) / 2f, look.pressed, if (outlined) look.text else 0)
        val start = KeyboardIconsSet.instance.getNewDrawable(key.name, context)?.mutate()?.apply { setTint(look.icon) }
            ?.let { InsetDrawable(it, 0, 0, dp(ICON_GAP_DP), 0) }
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(start, null, null, null)
    }

    /**
     * Block: the tool is a stone ([BlockPanel.Stone]) with the corners of the plate it takes; under the finger it rounds, the light runs
     * out from the finger and text and icon turn dark. The icon is 24 units, the text starts 14 units after it.
     */
    private fun styleStone(button: Button, key: ToolbarKey, look: PillColors.Look, p: BlockStyle.Palette, outlined: Boolean) {
        val stone = (button.background as? BlockPanel.Stone)
            ?: BlockPanel.Stone(context, p, button.getTag(R.id.block_panel_corners) as? Int ?: 0, BlockPanel.TOOL_PRESSED_RADIUS).also { button.background = it }
        stone.fill = look.fill
        stone.stroke = if (outlined) ColorUtils.setAlphaComponent(look.text, 0x99) else 0
        val size = unitsPx(BLOCK_ICON)
        val icon = KeyboardIconsSet.instance.getNewDrawable(key.name, context)?.mutate()?.apply { setBounds(0, 0, size, size) }
        // the gap lies between icon and text: on the left of the icon when the start is on the right (insets are not relative)
        val gap = unitsPx(BLOCK_TEXT_START - BLOCK_ICON)
        val rtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val start = icon?.let { InsetDrawable(it, if (rtl) gap else 0, 0, if (rtl) 0 else gap, 0).apply { setBounds(0, 0, unitsPx(BLOCK_TEXT_START), size) } }
        button.setCompoundDrawablesRelative(start, null, null, null)
        stone.onInk = { f ->
            button.setTextColor(BlockMotion.mix(look.text, p.onLit, f))
            icon?.setTint(BlockMotion.mix(look.icon, p.onLit, f))
        }
        val f = stone.inkNow
        button.setTextColor(BlockMotion.mix(look.text, p.onLit, f))
        icon?.setTint(BlockMotion.mix(look.icon, p.onLit, f))
    }

    private fun pillButton(tool: Tool, pillColor: Int, textColor: Int, iconColor: Int, column: Int, corners: Int): Button {
        val key = tool.key
        val button = Button(context, null, 0) // no default style: no shadow, no minimum size, no caps
        val label = key.name.lowercase(Locale.ROOT).getStringResourceOrName("", context)
        val off = !tool.available && editListener == null
        button.tag = key
        button.setTag(R.id.block_panel_column, column)
        button.setTag(R.id.block_panel_corners, corners)
        button.text = label
        button.isAllCaps = false
        button.setTextSize(TypedValue.COMPLEX_UNIT_DIP, maxTextDp())
        button.typeface = if (block != null) BlockStyle.face(BLOCK_TEXT_WEIGHT, BLOCK_TEXT_WIDTH) else FlatStyle.labelTypeface
        // a long name ("Diktieren (auf dem Gerät)") is never cut off: it shrinks (down to 10 dp) and may take two lines
        button.maxLines = 2
        button.ellipsize = android.text.TextUtils.TruncateAt.END
        // the display breaks lines by the same rule as fitText measures with: simple, no hyphenation (a TextView's defaults differ by version)
        simpleBreaks(button)
        button.addOnLayoutChangeListener { v, l, _, r, _, ol, _, or, _ -> if (r - l != or - ol || (v as Button).textSize == 0f) fitText(v as Button) }
        button.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        button.isSoundEffectsEnabled = false
        if (block != null) button.setPaddingRelative(Math.round(blockIconStart(button)), 0, unitsPx(BLOCK_TEXT_END), 0)
        else button.setPadding(dp(ICON_START_DP), 0, dp(TEXT_END_DP), 0)
        button.compoundDrawablePadding = 0
        val look = if (block != null) normalLook() else PillColors.normal(pillColor, gridGround, textColor, iconColor)
        stylePill(button, key, if (off) PillColors.unavailable(look) else look)
        val editing = editListener
        if (editing != null) {
            // customizing is about the layout of the bar: also a tool the field does not allow can be moved
            button.setOnClickListener { editing.onTap(key) }
            editing.actions(key).forEach { (labelRes, action) ->
                androidx.core.view.ViewCompat.addAccessibilityAction(button, context.getString(labelRes)) { _, _ -> action() }
            }
            applyMark(key, button)
            return button
        }
        reasons[key] = if (tool.available) null else (tool.reason ?: helium314.keyboard.latin.utils.BarTools.Reason.PRIVATE_FIELD)
        // a tool the field does not allow stays tappable for the touch system: the tap says why (stage 88)
        button.contentDescription = if (tool.available) label else context.getString(R.string.agent_bar_tool_unavailable, label)
        button.setOnClickListener { act(key) }
        return button
    }

    /**
     * The name always fits: the largest size from [TEXT_DP] down to [MIN_TEXT_DP] at which it takes one or two lines in the room that
     * is left beside the icon; only below that it is shortened with "…". (The framework's auto size does not do this reliably for a text
     * beside a compound drawable, and a view without a window never runs it.)
     */
    private fun fitText(button: Button) {
        val start = button.compoundDrawablesRelative[0]
        // a Block icon has its bounds set (it is drawn smaller than it is), the others are drawn at their own size
        val icon = if (block != null) start?.bounds?.width() ?: 0 else start?.intrinsicWidth ?: 0
        val room = button.width - button.paddingLeft - button.paddingRight - icon
        if (room <= 0) return
        val paint = android.text.TextPaint(button.paint)
        var dpSize = maxTextDp()
        var fitting = MIN_TEXT_DP
        while (dpSize >= MIN_TEXT_DP) {
            paint.textSize = dpSize * resources.displayMetrics.density
            val layout = layoutOf(button, paint, room)
            if (layout.lineCount <= 2 && (0 until layout.lineCount).all { layout.getLineWidth(it) <= room }) { fitting = dpSize; break }
            dpSize -= 0.5f
        }
        val px = fitting * resources.displayMetrics.density
        if (button.textSize != px) button.setTextSize(TypedValue.COMPLEX_UNIT_PX, px)
    }

    /** The size a name starts from: the preview's 14.5 units in the Block look. */
    private fun maxTextDp() = if (block != null) BLOCK_TEXT * helium314.keyboard.latin.suggestions.BlockStrip.DP_PER_UNIT else TEXT_DP

    /** Simple line breaking, no hyphenation. (Layout.BREAK_STRATEGY_SIMPLE and LineBreaker.BREAK_STRATEGY_SIMPLE are both 0; lint only knows the second, API 29.) */
    @android.annotation.SuppressLint("WrongConstant")
    private fun simpleBreaks(button: Button) {
        if (android.os.Build.VERSION.SDK_INT < 23) return // before: simple anyway
        button.breakStrategy = android.text.Layout.BREAK_STRATEGY_SIMPLE
        button.hyphenationFrequency = android.text.Layout.HYPHENATION_FREQUENCY_NONE
    }

    /** The layout the button itself will make for its text at [paint]'s size in [room] px: the same break rule as the display (see pillButton). */
    @android.annotation.SuppressLint("WrongConstant") // Layout.BREAK_STRATEGY_SIMPLE == LineBreaker.BREAK_STRATEGY_SIMPLE (0), see simpleBreaks
    private fun layoutOf(button: Button, paint: android.text.TextPaint, room: Int): android.text.StaticLayout {
        val text = button.text
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            return android.text.StaticLayout.Builder.obtain(text, 0, text.length, paint, room)
                .setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE).setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE)
                .setIncludePad(button.includeFontPadding).setLineSpacing(button.lineSpacingExtra, button.lineSpacingMultiplier).build()
        }
        @Suppress("DEPRECATION")
        return android.text.StaticLayout(text, paint, room, android.text.Layout.Alignment.ALIGN_NORMAL, button.lineSpacingMultiplier, button.lineSpacingExtra, button.includeFontPadding)
    }

    private fun act(key: ToolbarKey) {
        if (key in reasons && reasons[key] != null) { onUnavailable?.invoke(key, reasons[key]); return } // "off": say why, stay open
        close()
        onTool?.invoke(key)
    }

    private fun roundedBackground(color: Int, radius: Float, pressedColor: Int = ColorUtils.blendARGB(color, Color.WHITE, 0.15f), outline: Int = 0) = GradientDrawable().apply {
        cornerRadius = radius
        // a tool that is in the bar has a thin outline in the colour of its text (a second cue besides the duller surface)
        if (outline != 0) setStroke(dp(1.5f), ColorUtils.setAlphaComponent(outline, 0x99))
        val pressed = pressedColor
        setColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(pressed, color)))
    }

    companion object {
        const val COLUMNS = 2
        private const val SIDE_DP = 24f
        private const val GAP_DP = 8f
        private const val PILL_HEIGHT_DP = 48f
        private const val TEXT_DP = 16f
        private const val MIN_TEXT_DP = 10f
        private const val ICON_START_DP = 14f
        private const val TEXT_END_DP = 10f
        private const val ICON_GAP_DP = 10f
        private const val EDIT_HEIGHT_DP = 40f
        private const val FLOAT_DP = 52f
        private const val SCALE = 1.15f
        private const val LIFTED_ALPHA = 0.3f
        private const val GLIDE_MS = 140L

        // the Block look, in units of its preview (stage 115c)
        /** Top of the button "Anpassen" (its centre is 46.15 units below the strip) and the room from it to the first row (72.9). */
        private const val BLOCK_TOP = 27.15f
        private const val BLOCK_HEADER_GAP = 7.775f
        private const val BLOCK_EDIT_HEIGHT = 38f
        private const val BLOCK_EDIT_PADDING = 20f
        private const val BLOCK_EDIT_TEXT = 15f
        /** One row with its joint (182 px of the 1200 px preview). */
        private const val BLOCK_ROW = 182f * 0.325f
        private const val BLOCK_ICON = 24f
        /** Centre of the icon from the start of the stone, in the first and the second column. */
        private const val BLOCK_ICON_FIRST = 49.6f
        private const val BLOCK_ICON_SECOND = 32.375f
        /** The text starts this far after the start of the icon (26 units from its centre) and ends 2 units before the edge. */
        private const val BLOCK_TEXT_START = 38f
        private const val BLOCK_TEXT_END = 2f
        private const val BLOCK_TEXT = 14.5f
        private const val BLOCK_TEXT_WEIGHT = 550
        private const val BLOCK_TEXT_WIDTH = 89
    }
}
