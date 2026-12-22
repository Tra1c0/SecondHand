// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.graphics.Canvas
import helium314.keyboard.keyboard.internal.AbstractDrawingPreview

/**
 * Draws the caps of pressed letters of the Block look (see [BlockKeyPainter.drawCaps]) on the
 * preview overlay of the input view, so that a cap can rise above the top row without a popup
 * window. Replaces the key preview popup while a Block look is chosen: the overlay is drawn in the
 * same frame as the keyboard, so the letter moves from the key to the cap without a gap.
 */
class BlockCapPreview(private val painter: BlockKeyPainter) : AbstractDrawingPreview() {
    init {
        setPreviewEnabled(true)
    }

    fun invalidate() = invalidateDrawingView()

    override fun drawPreview(canvas: Canvas) {
        if (!isPreviewEnabled) return
        painter.drawCaps(canvas)
    }

    override fun setPreviewPosition(tracker: PointerTracker) {}

    override fun onDeallocateMemory() {}
}
