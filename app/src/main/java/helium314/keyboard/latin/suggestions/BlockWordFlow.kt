// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.OneShotPreDrawListener
import androidx.core.view.isVisible
import helium314.keyboard.keyboard.BlockMotion
import kotlin.math.abs

/**
 * Stage 131 (owner, 2026-12-22: "Die vorschlägeleiste ist noch nicht ganz ausgereift und mir fehlen ein paar Animationen […] wie in den
 * Einstellungen die übergänge lebendig und verspielt"): the words of the Block strip move when their list changes, instead of being
 * replaced at once.
 *
 * - A word that is in both lists glides from its old place to the new one on the spring ("schreiben", picked in the middle, to the left).
 * - A new word comes up: far and one after the other for the next word, a short way at once while a word is typed.
 * - The typed word itself, which only grows or shrinks by a letter, and a word that only changes its case never move.
 *
 * The strip calls [remember] before it takes its old words out and [play] when the new ones are in. Words are moved for at most a third
 * of a second; other words put everything at rest first, and so does a finger that touches the strip: Android looks for the touched view
 * where it is drawn, so a tap on the way would hit the word that is passing by. With system animations off, and below Android 10, nothing
 * moves ([BlockStrip.canSwitch]).
 */
internal class BlockWordFlow(private val host: ViewGroup) {
    private class Word(val text: String, val centre: Float)
    private class Move(val view: View, val dx: Float, val dy: Float, val delay: Long, val duration: Long, val fade: Long)

    private var before = emptyList<Word>()
    /** The words the waiting change starts from, while [pending]. */
    private var drawn = emptyList<Word>()
    /** The words the running movement brings in. */
    private var playing = emptyList<String>()
    private var pending: OneShotPreDrawListener? = null
    private var moves = emptyList<Move>()
    private var animator: ValueAnimator? = null
    /** The light of the word that was just tapped: it goes along when its word glides. */
    var flash: BlockStrip.Flash? = null

    /** Whether words are moving (tests). */
    val running get() = animator != null

    /** The words as they stand now, before the strip clears them. Nothing is remembered while the strip shows something else. */
    fun remember() {
        // two changes before one drawing: the words in between were never seen, and their views still have older places
        if (pending != null) { before = drawn; return }
        val shown = if (host.isVisible && host.width > 0) (0 until host.childCount).map { host.getChildAt(it) } else emptyList()
        before = shown.filterIsInstance<TextView>().filter { it.isVisible && it.width > 0 && !it.text.isNullOrBlank() }.map { Word(it.text.toString(), centre(it) + it.translationX) }
    }

    /** The strip has got [words]; [typed] is the word being typed, null when they are for the next word. */
    fun play(words: List<TextView>, typed: String?) {
        val old = before
        before = emptyList()
        // the strip is often set twice for one key or tap: the same words again go on with their movement
        val texts = words.filter { it.parent === host && !it.text.isNullOrBlank() }.map { it.text.toString() }
        if ((animator != null || pending != null) && texts == playing) return
        settle()
        playing = texts
        if (old.isEmpty() || !BlockStrip.canSwitch(host.context)) return
        // the places are known once the strip is laid out, right before it is drawn with the new words
        drawn = old
        pending = OneShotPreDrawListener.add(host) { pending = null; start(old, words, typed) }
    }

    /** Everything at its place at once. */
    fun settle() {
        pending?.removeListener()
        pending = null
        animator?.cancel()
        animator = null
        moves.forEach { rest(it.view); carryFlash(it, 0f) }
        moves = emptyList()
    }

    private fun centre(view: View) = view.left + view.width / 2f

    private fun start(old: List<Word>, words: List<TextView>, typed: String?) {
        val next = typed == null
        val unit = BlockStrip.px(host.context, 1f)
        var fresh = 0
        val shown = words.filter { it.parent === host && it.isVisible && !it.text.isNullOrBlank() }.sortedBy { it.left }
        // a gliding word crosses the places of the next ones: they wait until it is past
        val lead = if (shown.any { view -> old.any { it.text == view.text.toString() && abs(it.centre - centre(view)) >= 1f } }) LEAD else 0L
        moves = shown.mapNotNull { view ->
            val text = view.text.toString()
            val centre = centre(view)
            val same = old.firstOrNull { it.text == text }
            // the typed word one letter later, or with its capital
            val grown = old.any { abs(it.centre - centre) < 1f && (it.text.startsWith(text, ignoreCase = true) || text.startsWith(it.text, ignoreCase = true)) }
            when {
                text == typed -> null
                same != null && abs(same.centre - centre) < 1f || grown && (!next || same == null) -> null
                same != null -> Move(view, same.centre - centre, 0f, 0L, if (next) GLIDE else TYPING, 0L)
                next -> Move(view, 0f, BlockStrip.WORD_RISE * unit, lead + BlockStrip.WORDS_STAGGER * fresh++, BlockStrip.WORDS_RISE, BlockStrip.WORDS_FADE)
                else -> Move(view, 0f, TYPING_RISE * unit, 0L, TYPING, TYPING_FADE)
            }
        }
        if (moves.isEmpty()) return
        val total = moves.maxOf { it.delay + it.duration }
        show(0L)
        animator = ValueAnimator.ofFloat(0f, 1f).setDuration(total).apply {
            interpolator = null // linear time: every word has its own delay and curve
            addUpdateListener { show((it.animatedFraction * total).toLong()) }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { if (animator === animation) settle() }
            })
            start()
        }
    }

    private fun show(time: Long) = moves.forEach { move ->
        val away = 1f - BlockMotion.spring(BlockMotion.progress(time - move.delay, move.duration))
        move.view.translationX = move.dx * away
        move.view.translationY = move.dy * away
        if (move.fade > 0L) fade(move.view, BlockMotion.lerp(if (move.duration == TYPING) TYPING_ALPHA else 0f, 1f, BlockMotion.progress(time - move.delay, move.fade)))
        carryFlash(move, away)
    }

    private fun carryFlash(move: Move, away: Float) {
        if (move.dx != 0f && flash?.text == (move.view as TextView).text.toString()) flash?.shift = move.dx * away - move.dx
    }

    private fun rest(view: View) {
        view.translationX = 0f
        view.translationY = 0f
        fade(view, 1f)
    }

    private fun fade(view: View, value: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) view.transitionAlpha = value
    }

    companion object {
        const val GLIDE = 260L
        const val LEAD = 70L
        /** While a word is typed the new words come up a short way and are readable from the first frame. */
        const val TYPING = 140L
        const val TYPING_FADE = 90L
        const val TYPING_RISE = 4f
        const val TYPING_ALPHA = 0.35f
    }
}
