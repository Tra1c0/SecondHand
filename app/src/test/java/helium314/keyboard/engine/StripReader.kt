// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.engine

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.SuggestedWords
import helium314.keyboard.latin.suggestions.BarState
import helium314.keyboard.latin.suggestions.SuggestionStripView

/** What the owner sees in the suggestion bar: read from the views, not from the list behind them. */
class StripReader(private val ime: LatinIME, private val widthPx: Int = 1200) {
    val strip: SuggestionStripView get() =
        LatinIME::class.java.getDeclaredField("mSuggestionStripView").apply { isAccessible = true }.get(ime) as SuggestionStripView
    private val barState: BarState get() =
        SuggestionStripView::class.java.getDeclaredField("barState").apply { isAccessible = true }.get(strip) as BarState
    val words: SuggestedWords get() =
        SuggestionStripView::class.java.getDeclaredField("suggestedWords").apply { isAccessible = true }.get(strip) as SuggestedWords

    /** Gives the bar the width it has on the owner's phone (needed once: without a width every word fits). */
    fun layOut() {
        val height = strip.resources.getDimensionPixelSize(R.dimen.config_suggestions_strip_height)
        strip.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        strip.layout(0, 0, widthPx, height)
    }

    /** The visible texts from left to right ("" for an empty place), or null while the tools are shown. */
    fun shown(): List<String>? {
        if (barState.show == BarState.Show.TOOLS) return null
        val area = strip.findViewById<ViewGroup>(R.id.suggestions_strip)
        return texts(area)
    }

    private fun texts(view: View): List<String> = when {
        view.visibility != View.VISIBLE -> emptyList()
        view is TextView -> listOf(view.text.toString())
        view is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    fun describe(): String = (shown()?.joinToString(" | ", "[", "]") ?: "TOOLS") +
        (if (words.mWillAutoCorrect) " auto=" + words.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION) else "") +
        (if (strip.isExternalSuggestionVisible) " chip" else "")
}
