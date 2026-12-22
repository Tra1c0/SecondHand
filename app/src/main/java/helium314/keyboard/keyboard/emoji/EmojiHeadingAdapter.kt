// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.util.TypedValue
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.BlockStrip
import kotlin.math.roundToInt

/**
 * Fork, stages 97 and 132: the heading above a section of the continuous emoji list (see [EmojiSections]). One item while the section has
 * emojis, none otherwise. A view type of its own, because the list shares view types between its adapters (ConcatAdapter without isolated
 * view types; the emoji pages use the default type 0).
 */
class EmojiHeadingAdapter(private val title: String, visible: Boolean) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    var visible = visible
        private set

    fun updateVisible(value: Boolean) {
        if (value == visible) return
        visible = value
        if (value) notifyItemInserted(0) else notifyItemRemoved(0)
    }

    override fun getItemCount() = if (visible) 1 else 0

    override fun getItemViewType(position: Int) = VIEW_TYPE_HEADING

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val context = parent.context
        val block = BlockStrip.palette()
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).roundToInt()
        val view = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 12f)
            includeFontPadding = false
            if (block != null) {
                setTextColor(block.dim)
                typeface = BlockStyle.face(600, 100)
            } else setTextColor(ColorUtils.setAlphaComponent(Settings.getValues().mColors.get(ColorType.KEY_TEXT), 0xB3))
            setPadding(dp(12), dp(6), dp(12), dp(4))
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            ViewCompat.setAccessibilityHeading(this, true)
        }
        return object : RecyclerView.ViewHolder(view) {}
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        (holder.itemView as TextView).text = title
    }

    companion object {
        const val VIEW_TYPE_HEADING = 1
    }
}
