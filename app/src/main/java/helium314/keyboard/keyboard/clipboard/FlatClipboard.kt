// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.clipboard

import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockPanel
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.FlatStyle
import helium314.keyboard.latin.suggestions.BlockStrip
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.utils.ToolbarKey

/**
 * Clipboard view of the Flat style, measured on the reference screenshot (3.25 px per dp):
 * a header in the strip (back button in a circle, title, the clipboard toolbar keys in circles),
 * a section label, and two columns of cards with 8 dp corners down to the lower edge. There is no
 * bottom key row; the back button returns to the keys.
 *
 * Stage 115c: in the Block look the cards are stones in two joined columns ([BlockPanel]), the round keys stones of the key colour,
 * the title wide and bold, the section label dim; the sizes are the preview's, in its units.
 */
internal object FlatClipboard {
    /** Round keys after the title; more would push the title out of a phone-wide header. */
    const val MAX_HEADER_KEYS = 3
    private const val BUTTON_DP = 34f
    private const val EDGE_DP = 6f
    private const val STRIP_TOP_DP = 4f // as in FlatStrip, so that the header sits where the toolbar sits
    private const val TITLE_GAP_DP = 13f
    private const val TITLE_TEXT_DP = 22f
    private const val ACTION_GAP_DP = 16f
    private const val LABEL_HEIGHT_DP = 25f
    private const val LABEL_START_DP = 11f
    private const val LABEL_TEXT_DP = 13f
    private const val CARD_RADIUS_DP = 8f
    private const val CARD_SIDE_PX_PER_WIDTH = 15f / 1200f // half of the 30 px gap between the columns
    private const val CARD_VERTICAL_DP = 4f
    private const val CARD_PADDING_DP = 12f
    private const val CARD_TEXT_DP = 16f

    // the Block look, in units of its preview
    private const val BLOCK_BUTTON = 36f
    private const val BLOCK_ICON = 22f
    private const val BLOCK_EDGE_START = 6.54f // the back key's centre is 24.54 units from the edge
    private const val BLOCK_EDGE_END = 6.3f
    private const val BLOCK_TITLE_GAP = 13.66f // the title starts 56.2 units from the edge
    private const val BLOCK_TITLE_TEXT = 21f
    private const val BLOCK_ACTION_GAP = 17.2f
    private const val BLOCK_LABEL_HEIGHT = 26f
    private const val BLOCK_LABEL_START = 11.7f
    private const val BLOCK_LABEL_TEXT = 13f
    /** The first cards start 72.8 units below the top: 4.55 below the label, half a joint of it is the card's own margin. */
    private const val BLOCK_LIST_TOP = 4.55f - BlockPanel.GAP / 2
    private const val BLOCK_CARD_TEXT = 15f
    private const val BLOCK_CARD_PADDING = 12.675f

    private fun View.dp(value: Float) = Math.round(value * resources.displayMetrics.density)
    private fun View.units(value: Float) = Math.round(BlockStrip.px(context, value))

    /** The palette of the Block look, or null in the Flat style. */
    private fun block(colors: Colors) = BlockStrip.palette(colors)

    /** Replaces the plain row of toolbar keys in [strip] by back button, title and round action keys. */
    fun buildHeader(strip: ViewGroup, keys: List<ImageButton>, colors: Colors, onBack: View.OnClickListener) {
        val scroll = strip.parent as? HorizontalScrollView
        scroll?.isFillViewport = true
        scroll?.setPadding(0, strip.dp(STRIP_TOP_DP), 0, 0)
        strip.removeAllViews() // drops the spacer that pushed the keys to the right
        (strip as? LinearLayout)?.gravity = Gravity.CENTER_VERTICAL
        val p = block(colors)
        val button = if (p != null) strip.units(BLOCK_BUTTON) else strip.dp(BUTTON_DP)
        val circle = p?.key ?: colors.get(ColorType.KEY_BACKGROUND)
        val icon = p?.ink ?: colors.get(ColorType.KEY_TEXT)
        fun circle(key: ImageButton) = if (p != null) asStone(key, p) else asCircle(key, circle)

        val back = ImageButton(strip.context, null, 0).apply {
            id = R.id.agent_clipboard_back
            contentDescription = context.getString(R.string.agent_clipboard_back)
            setImageDrawable(ContextCompat.getDrawable(context, R.drawable.ic_arrow_back)?.mutate()?.apply { setTint(icon) })
            setOnClickListener(onBack)
        }
        strip.addView(circle(back), LinearLayout.LayoutParams(button, button).apply {
            marginStart = if (p != null) strip.units(BLOCK_EDGE_START) else strip.dp(EDGE_DP)
        })

        val title = TextView(strip.context).apply {
            id = R.id.agent_clipboard_title
            text = context.getString(R.string.agent_clipboard_title)
            setTextColor(icon)
            if (p != null) setTextSize(TypedValue.COMPLEX_UNIT_PX, BlockStrip.px(context, BLOCK_TITLE_TEXT))
            else setTextSize(TypedValue.COMPLEX_UNIT_DIP, TITLE_TEXT_DP)
            typeface = if (p != null) BlockStyle.face(700, 112) else FlatStyle.labelTypeface
            isSingleLine = true
            gravity = Gravity.CENTER_VERTICAL
        }
        strip.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = if (p != null) strip.units(BLOCK_TITLE_GAP) else strip.dp(TITLE_GAP_DP)
        })

        // The header does not scroll: back button and title must stay visible. It takes the first
        // keys of the clipboard toolbar; closing is the back button's job.
        val shown = keys.filter { it.tag != ToolbarKey.CLOSE_HISTORY }.take(MAX_HEADER_KEYS)
        shown.forEachIndexed { index, key ->
            key.drawable?.mutate()?.setTint(icon)
            strip.addView(circle(key), LinearLayout.LayoutParams(button, button).apply {
                marginStart = if (index == 0) 0 else if (p != null) strip.units(BLOCK_ACTION_GAP) else strip.dp(ACTION_GAP_DP)
                if (index == shown.lastIndex) marginEnd = if (p != null) strip.units(BLOCK_EDGE_END) else strip.dp(EDGE_DP)
            })
        }
    }

    private fun asCircle(button: ImageButton, color: Int): ImageButton {
        button.scaleType = ImageView.ScaleType.CENTER
        button.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
        return button
    }

    /** Block: a round key is a stone of the key colour, darker under the finger, with a 22 unit icon. */
    private fun asStone(button: ImageButton, p: BlockStyle.Palette): ImageButton {
        button.scaleType = ImageView.ScaleType.FIT_CENTER
        val inset = button.units((BLOCK_BUTTON - BLOCK_ICON) / 2)
        button.setPadding(inset, inset, inset, inset)
        button.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(android.content.res.ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(p.pressed, p.key)))
        }
        return button
    }

    /** Adds the section label above the list and hides the bottom key row. Returns the height the label takes. */
    fun arrangeList(view: LinearLayout, bottomRow: View, colors: Colors): Int {
        bottomRow.visibility = View.GONE
        val p = block(colors)
        val height = if (p != null) view.units(BLOCK_LABEL_HEIGHT) else view.dp(LABEL_HEIGHT_DP)
        val label = TextView(view.context).apply {
            id = R.id.agent_clipboard_section
            text = context.getString(R.string.agent_clipboard_recent)
            setTextColor(p?.dim ?: colors.get(ColorType.TOOL_BAR_KEY))
            if (p != null) setTextSize(TypedValue.COMPLEX_UNIT_PX, BlockStrip.px(context, BLOCK_LABEL_TEXT))
            else setTextSize(TypedValue.COMPLEX_UNIT_DIP, LABEL_TEXT_DP)
            typeface = if (p != null) BlockStyle.face(550, 100) else FlatStyle.labelTypeface
            gravity = Gravity.CENTER_VERTICAL
            setPadding(if (p != null) units(BLOCK_LABEL_START) else dp(LABEL_START_DP), 0, 0, 0)
        }
        view.addView(label, 0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height))
        return height
    }

    /** The side padding of the list in the Block look (null in the Flat style): the columns stand 5 units from the edge. */
    fun listSide(list: View, colors: Colors): Int? = if (block(colors) != null) list.units(BlockPanel.EDGE - BlockPanel.GAP / 2) else null

    /** The top padding of the list in the Block look (null in the Flat style). */
    fun listTop(list: View, colors: Colors): Int? = if (block(colors) != null) list.units(BLOCK_LIST_TOP) else null

    /** Room on each side of a card: in the Block look half a joint, so that the columns are joined. */
    private fun cardSide(view: View, listWidth: Int, colors: Colors?): Int =
        if (colors != null && block(colors) != null) view.units(BlockPanel.GAP / 2) else Math.round(listWidth * CARD_SIDE_PX_PER_WIDTH)

    /** One rounded rectangle per card; pictures are clipped to it. */
    fun styleCard(card: View, text: TextView, image: ImageView, colors: Colors, listWidth: Int) {
        val p = block(colors)
        if (p != null) {
            // Block: a stone; under the finger it rounds, the light runs out from the finger and the text turns dark
            val stone = BlockPanel.Stone(card.context, p, 0, BlockPanel.CARD_PRESSED_RADIUS)
            stone.onInk = { f -> text.setTextColor(BlockMotion.mix(p.ink, p.onLit, f)) }
            card.background = stone
        } else card.background = GradientDrawable().apply {
            cornerRadius = card.dp(CARD_RADIUS_DP).toFloat()
            setColor(colors.get(ColorType.KEY_BACKGROUND))
        }
        card.clipToOutline = true
        val side = cardSide(card, listWidth, colors)
        val vertical = if (p != null) side else card.dp(CARD_VERTICAL_DP)
        (card.layoutParams as RecyclerView.LayoutParams).apply {
            marginStart = side; marginEnd = side
            topMargin = vertical; bottomMargin = vertical
        }
        if (p != null) text.setTextSize(TypedValue.COMPLEX_UNIT_PX, BlockStrip.px(card.context, BLOCK_CARD_TEXT))
        else text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, CARD_TEXT_DP)
        text.setTextColor(p?.ink ?: colors.get(ColorType.KEY_TEXT))
        text.typeface = if (p != null) BlockStyle.face(500, 94) else FlatStyle.labelTypeface
        val padding = if (p != null) card.units(BLOCK_CARD_PADDING) else card.dp(CARD_PADDING_DP)
        text.setPadding(padding, padding, padding, padding)
        // the content column has margins in the layout; cards manage their own insets
        (text.parent as? View)?.let { column ->
            (column.layoutParams as ViewGroup.MarginLayoutParams).setMargins(0, 0, 0, 0)
        }
        image.adjustViewBounds = false
        image.scaleType = ImageView.ScaleType.CENTER_CROP
        if (p != null && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            // before Android 13 a view is not clipped to the stone's shape (BlockPanel.Stone.getOutline): the picture is clipped on its
            // own, with the corner the card has when pressed, so that it never shows beyond the stone
            val radius = BlockStrip.px(card.context, BlockPanel.CARD_PRESSED_RADIUS)
            image.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) =
                    outline.setRoundRect(0, 0, view.width, view.height, minOf(radius, minOf(view.width, view.height) / 2f))
            }
            image.clipToOutline = true
        }
    }

    /**
     * Block: the cards of the first row take the upper corners of the plate. [position] is the card's place in the list, which fills
     * its first row from the start.
     */
    fun placeCard(card: View, position: Int, columns: Int) {
        val stone = card.background as? BlockPanel.Stone ?: return
        val corners = if (position in 0 until columns) BlockPanel.corners(position, columns, firstRow = true, lastRow = false) else 0
        if (stone.corners == corners) return
        stone.corners = corners
        card.invalidateOutline()
    }

    /**
     * Block: keeps the corners right when cards change places without being bound again (a new clip pushes the others down, a
     * deleted one pulls them up): before the cards are drawn, each takes the corners of the place it is laid out at. Cards on their
     * way out (no position) keep theirs.
     */
    fun cornerKeeper(colors: Colors): RecyclerView.ItemDecoration? = if (block(colors) == null) null else object : RecyclerView.ItemDecoration() {
        override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
            val count = (parent.layoutManager as? androidx.recyclerview.widget.StaggeredGridLayoutManager)?.spanCount ?: return
            for (i in 0 until parent.childCount) {
                val child = parent.getChildAt(i)
                val position = parent.getChildLayoutPosition(child)
                if (position != RecyclerView.NO_POSITION && position >= 0) placeCard(child, position, count)
            }
        }
    }

    /** Pictures fill a square card: as wide as a column, cropped around the centre. */
    fun squareImage(image: ImageView, listWidth: Int, columns: Int, listPadding: Int, colors: Colors? = null) {
        if (image.drawable !is BitmapDrawable) { // a file type icon, not a picture: keep it small
            image.scaleType = ImageView.ScaleType.CENTER_INSIDE
            image.layoutParams = image.layoutParams.apply { width = ViewGroup.LayoutParams.WRAP_CONTENT; height = ViewGroup.LayoutParams.WRAP_CONTENT }
            return
        }
        image.scaleType = ImageView.ScaleType.CENTER_CROP
        val side = cardSide(image, listWidth, colors)
        val size = ((listWidth - listPadding) / columns - 2 * side).coerceAtLeast(1)
        image.layoutParams = image.layoutParams.apply { width = size; height = size }
    }

    // ---- suggestion chip in the strip ----

    /** Longest clip label that is shown on the chip of a picture; longer or missing labels become "Image". */
    const val MAX_CHIP_LABEL = 24
    private const val CHIP_COLOR = 0xFF191919.toInt()
    private const val CHIP_HEIGHT_DP = 34f
    private const val CHIP_THUMBNAIL_DP = 26f
    private const val CHIP_INSET_DP = 4f
    private const val CHIP_TEXT_DP = 16f

    /**
     * Dark pill with a round thumbnail in front of the label. There is no close cross; a long press
     * on the chip calls [onDismiss].
     */
    fun styleChip(
        chip: ViewGroup, text: TextView, image: ImageView, close: View, hasImage: Boolean,
        imageLabel: String?, onDismiss: () -> Unit,
    ) {
        chip.background = GradientDrawable().apply {
            cornerRadius = chip.dp(CHIP_HEIGHT_DP) / 2f
            setColor(CHIP_COLOR)
        }
        chip.layoutParams?.height = chip.dp(CHIP_HEIGHT_DP)
        chip.setPadding(0, 0, 0, 0)
        close.visibility = View.GONE
        val dismiss = View.OnLongClickListener { onDismiss(); true }
        text.setOnLongClickListener(dismiss)
        image.setOnLongClickListener(dismiss)

        text.setTextColor(FlatStyle.LABEL)
        text.setTextSize(TypedValue.COMPLEX_UNIT_DIP, CHIP_TEXT_DP)
        text.typeface = FlatStyle.labelTypeface
        text.setPadding(chip.dp(10f), 0, chip.dp(14f), 0)
        // the label view wraps its text, so start and centre look the same; start also draws in render tests
        text.gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
        if (!hasImage) return

        text.setCompoundDrawablesRelative(null, null, null, null)
        text.text = imageLabel ?: chip.context.getString(R.string.agent_clipboard_image)
        val size = chip.dp(CHIP_THUMBNAIL_DP)
        chip.removeView(image)
        chip.addView(image, 0, LinearLayout.LayoutParams(size, size).apply { marginStart = chip.dp(CHIP_INSET_DP) })
        image.setPadding(0, 0, 0, 0)
        image.adjustViewBounds = false
        image.scaleType = ImageView.ScaleType.CENTER_CROP
        image.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(CHIP_COLOR) }
        image.clipToOutline = true
    }
}
