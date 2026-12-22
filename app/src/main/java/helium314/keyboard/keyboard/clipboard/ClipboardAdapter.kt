// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.keyboard.clipboard

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.latin.ClipboardHistoryEntry
import helium314.keyboard.latin.ClipboardHistoryManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings

class ClipboardAdapter(
       val clipboardLayoutParams: ClipboardLayoutParams,
       val keyEventListener: OnKeyEventListener
) : RecyclerView.Adapter<ClipboardAdapter.ViewHolder>() {

    var clipboardHistoryManager: ClipboardHistoryManager? = null

    var pinnedIconResId = 0
    var itemBackgroundId = 0
    var itemTypeFace: Typeface? = null
    var itemTextColor = 0
    var itemTextSize = 0f
    /** Cards of the Flat style, see [FlatClipboard]. */
    var flatStyle = false
    /** Guard verdicts per entry id (stage 44), so a card is sorted once per visit. */
    private val kinds = HashMap<Long, dev.agentkeyboard.core.clip.ClipKind>()
    private val vaultRegion = helium314.keyboard.agent.ClipVault.region(Settings.getValues())
    /** Stage 40: Smart Paste chips on text cards for this visit of the view, or null for none. */
    var smartPaste: helium314.keyboard.agent.SmartPasteChips.History? = null

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.clipboard_entry_key, parent, false)
        return ViewHolder(view, parent)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.setContent(getItem(position))
        // stage 115c: in the Block look the cards of the first row take the corners of the plate (rows of a shelf before them count)
        if (flatStyle) FlatClipboard.placeCard(holder.itemView, holder.layoutPosition, holder.columns())
    }

    private fun getItem(position: Int) = clipboardHistoryManager?.getHistoryEntry(position)

    override fun getItemCount() = clipboardHistoryManager?.getHistorySize() ?: 0

    inner class ViewHolder(
            view: View,
            private val list: ViewGroup
    ) : RecyclerView.ViewHolder(view), View.OnClickListener, View.OnTouchListener, View.OnLongClickListener {

        private val pinnedIconView: ImageView
        private val contentTextView: TextView
        private val contentImageView: ImageView

        init {
            view.apply {
                setOnClickListener(this@ViewHolder)
                setOnTouchListener(this@ViewHolder)
                setOnLongClickListener(this@ViewHolder)
                setBackgroundResource(itemBackgroundId)
                isHapticFeedbackEnabled = false
            }
            Settings.getValues().mColors.setBackground(view, ColorType.KEY_BACKGROUND)
            pinnedIconView = view.findViewById<ImageView>(R.id.clipboard_entry_pinned_icon).apply {
                visibility = View.GONE
                setImageResource(pinnedIconResId)
            }
            contentTextView = view.findViewById<TextView>(R.id.clipboard_entry_text_content).apply {
                typeface = itemTypeFace
                setTextColor(itemTextColor)
                setTextSize(TypedValue.COMPLEX_UNIT_PX, itemTextSize)
            }
            contentImageView = view.findViewById(R.id.clipboard_entry_image_content)
            clipboardLayoutParams.setItemProperties(view)
            val colors = Settings.getValues().mColors
            colors.setColor(pinnedIconView, ColorType.CLIPBOARD_PIN)
            if (flatStyle) FlatClipboard.styleCard(view, contentTextView, contentImageView, colors, list.width)
        }

        fun setContent(historyEntry: ClipboardHistoryEntry?) {
            if (historyEntry == null) return
            itemView.tag = historyEntry.id
            if (historyEntry.filename != null) {
                historyEntry.setImageAndDescription(contentImageView, contentTextView)
                if (flatStyle) FlatClipboard.squareImage(contentImageView, list.width, columnCount(), list.paddingLeft + list.paddingRight, Settings.getValues().mColors)
            } else {
                val text = historyEntry.text?.take(1000) // truncate displayed text for performance reasons
                contentTextView.contentDescription = null
                if (text == null) contentTextView.text = null
                else {
                    // stage 44: labels for personal data, masks for secrets pinned before the guard
                    val kind = kinds.getOrPut(historyEntry.id) {
                        dev.agentkeyboard.core.clip.ClipGuard.classify(text, region = vaultRegion).kind
                    }
                    val (shown, description) = helium314.keyboard.agent.ClipVaultSection.historyText(itemView.context, text, kind)
                    contentTextView.text = shown
                    contentTextView.contentDescription = description
                }
            }
            // stage 40: actions for a recognised text (map, call, IBAN, parcel, event, mail, link without tracking)
            helium314.keyboard.agent.SmartPasteChips.bindHistoryRow(contentTextView, historyEntry.id,
                historyEntry.text.takeIf { historyEntry.filename == null }, historyEntry.timeStamp, smartPaste)
            pinnedIconView.visibility = if (historyEntry.isPinned) View.VISIBLE else View.GONE
            contentImageView.visibility = if (historyEntry.filename != null) View.VISIBLE else View.GONE
            contentTextView.visibility = if (contentTextView.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

        fun columns() = columnCount()

        private fun columnCount() =
            ((list as? androidx.recyclerview.widget.RecyclerView)?.layoutManager as? androidx.recyclerview.widget.StaggeredGridLayoutManager)?.spanCount ?: 2

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                keyEventListener.onKeyDown(view.tag as Long)
            }
            return false
        }

        override fun onClick(view: View) {
            keyEventListener.onKeyUp(view.tag as Long)
        }

        override fun onLongClick(view: View): Boolean {
            clipboardHistoryManager?.toggleClipPinned(view.tag as Long)
            return true
        }
    }
}
