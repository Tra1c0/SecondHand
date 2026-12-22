// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard

import android.view.animation.PathInterpolator
import androidx.core.graphics.ColorUtils

/**
 * Timing of the Block look's movements, as in the preview: durations in milliseconds and the
 * same curves. Nothing here waits for anything: the keyboard takes input at once, the movement
 * follows (the preview's rule "Tippen wartet nie"). With system animations off every duration is
 * zero, so every state is shown at once.
 */
object BlockMotion {
    /** The preview's main curve, cubic-bezier(.2,.8,.2,1). */
    val EASE = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)
    /** Light running out and back, cubic-bezier(.45,0,.55,1). */
    val LIGHT = PathInterpolator(0.45f, 0f, 0.55f, 1f)
    /** Fading out late, cubic-bezier(.5,0,.9,.5). */
    val FADE = PathInterpolator(0.5f, 0f, 0.9f, 0.5f)
    /** CSS ease-out. */
    val EASE_OUT = PathInterpolator(0f, 0f, 0.58f, 1f)

    /** The preview's spring, linear(0,.3 11%,.76 25%,1 37%,1.05 48%,1.03 62%,1 82%,1): overshoots by 5 %. */
    private val SPRING_X = floatArrayOf(0f, 0.11f, 0.25f, 0.37f, 0.48f, 0.62f, 0.82f, 1f)
    private val SPRING_Y = floatArrayOf(0f, 0.3f, 0.76f, 1f, 1.05f, 1.03f, 1f, 1f)

    fun spring(t: Float): Float {
        if (t <= 0f) return 0f
        if (t >= 1f) return 1f
        var i = 1
        while (SPRING_X[i] < t) i++
        val f = (t - SPRING_X[i - 1]) / (SPRING_X[i] - SPRING_X[i - 1])
        return SPRING_Y[i - 1] + (SPRING_Y[i] - SPRING_Y[i - 1]) * f
    }

    // durations of the preview
    const val LIGHT_IN = 120L
    const val LIGHT_OUT = 220L
    const val ROUND_IN = 140L
    const val ROUND_OUT = 300L
    const val INK_IN = 50L
    const val INK_OUT_DELAY = 90L
    const val INK_OUT = 90L
    const val CAP_IN = 50L
    const val CAP_OUT = 160L
    const val PRESSED_OUT = 160L
    const val WAVE = 240L
    /** Delay of the shift wave per unit of distance from the shift key. */
    const val WAVE_DELAY_PER_UNIT = 0.32f
    const val MORPH = 240L
    const val ROLL_IN = 200L
    const val ROLL_IN_DELAY = 70L
    const val ROLL_DELAY_PER_UNIT = 0.2f
    const val NUDGE = 150L
    const val REPEAT_AFTER = 380L
    const val SWING = 70L
    /** Opening the keyboard: the plate opens its joints row by row from the bottom, each row after this delay, 34 ms apart. */
    const val RISE_DELAY = 210L
    const val RISE_ROW_STEP = 34L
    const val RISE_OPEN = 220L

    /** Progress 0..1 of a movement that started [elapsed] ms ago and lasts [duration] ms. */
    fun progress(elapsed: Long, duration: Long): Float =
        if (duration <= 0L || elapsed >= duration) 1f else if (elapsed <= 0L) 0f else elapsed.toFloat() / duration

    fun mix(from: Int, to: Int, f: Float): Int = ColorUtils.blendARGB(from, to, f.coerceIn(0f, 1f))

    fun lerp(from: Float, to: Float, f: Float) = from + (to - from) * f
}
