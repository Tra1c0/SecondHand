// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.view.animation.AnimationUtils
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import android.widget.TextView
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.keyboard.BlockStyle
import helium314.keyboard.keyboard.FlatStyle
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Colors
import helium314.keyboard.latin.settings.Settings
import kotlin.math.min

/**
 * Stage 115c: the strip of the Block look (preview "SecondHand: Block"), on top of the fixed bar ([FixedBar]) and its places,
 * which stay as they are. The preview was drawn from the app at 1200 px (3.25 px per dp) and scaled by 0.325, so one of its
 * units is [DP_PER_UNIT] dp.
 *
 * - The left key is a stone; its four squares turn into the cross while the grid is open and into a chevron while the middle
 *   shows words or chips ([MorphIcon]). Open, the stone is lit and nearly square.
 * - A pressed slot gets a stone that is wider than it is high ([SlotStone]); the microphone circle at the end is lit and turns
 *   white under the finger.
 * - The middle word is written strong; only a word that the next space puts in place of the typed one stands on a stone, which
 *   grows out of the middle ([wordStone], stage 129). A tapped word lights up ([flashTap]), the chip of a correction lights up
 *   when it appears ([flashCorrection]).
 * - When words take the place of the tools, the tools shrink away and the words come up from below ([Switch]); back, the tools
 *   spring in. The words vanish at once then: the strip clears them before it knows what comes next.
 *
 * Nothing here delays input: the movements run beside the taps. A tap follows the place where a word or tool is drawn, so for
 * about the first 100 ms of a change the edge of a slot does not answer yet. With system animations off every state shows at once.
 */
internal object BlockStrip {
    /** Dp per unit of the preview. */
    const val DP_PER_UNIT = 1f / (0.325f * 3.25f)

    fun px(context: Context, units: Float) = units * DP_PER_UNIT * context.resources.displayMetrics.density

    fun palette(colors: Colors?): BlockStyle.Palette? = colors?.let(BlockStyle::paletteOf)

    fun palette(): BlockStyle.Palette? = palette(Settings.getValues()?.mColors)

    fun motion(context: Context) = FlatStyle.animationsEnabled(context)

    /** Whether tools and words change places with a movement ([Switch]): it fades with the transition alpha, public from Android 10. */
    fun canSwitch(context: Context) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && motion(context)

    // sizes of the preview, in its units
    const val SLOT_HEIGHT = 36f
    const val SLOT_WIDTH = 36f
    const val SLOT_PRESSED_WIDTH = 46f
    const val SLOT_RADIUS = 18f
    const val OPEN_RADIUS = 11f
    const val ICON = 22f
    const val WORD_HEIGHT = 34f
    const val WORD_RADIUS = 17f
    /** The word stones of neighbouring slots keep this much room between them. */
    const val WORD_SPACING = 1f
    /** A word without a stone: how much narrower the stone starts that grows under it. */
    const val WORD_STONE_START = 36f
    /** How far the words come up and the tools shrink. */
    const val WORD_RISE = 10f
    const val SLOT_SHRINK = 0.55f

    // durations of the preview, ms
    const val COLOUR = 200L
    const val SHAPE = 260L
    const val MORPH = 300L
    const val WORD_COLOUR = 180L
    const val TOOLS_FADE = 130L
    const val TOOLS_SCALE = 240L
    const val WORDS_FADE = 160L
    const val WORDS_RISE = 260L
    const val WORDS_STAGGER = 30L
    const val TAP_FLASH = 360L
    const val TAP_HOLD = 0.4f
    const val CORRECTION_FLASH = 620L
    const val CORRECTION_HOLD = 0.55f
    const val CORRECTION_SCALE = 1.06f

    /** CSS `ease`, the timing of a colour transition without its own curve. */
    val CSS_EASE: Interpolator = PathInterpolator(0.25f, 0.1f, 0.25f, 1f)
    val SPRING = Interpolator { BlockMotion.spring(it) }

    private fun now() = AnimationUtils.currentAnimationTimeMillis()

    /** Colours mixed as CSS does: premultiplied, so that a transparent end only fades the other colour in or out. */
    fun mix(from: Int, to: Int, f: Float): Int {
        val t = f.coerceIn(0f, 1f)
        val a0 = Color.alpha(from) / 255f
        val a1 = Color.alpha(to) / 255f
        val a = a0 + (a1 - a0) * t
        if (a <= 0f) return Color.TRANSPARENT
        fun ch(c0: Int, c1: Int) = ((c0 * a0 + (c1 * a1 - c0 * a0) * t) / a).toInt().coerceIn(0, 255)
        return Color.argb((a * 255f + 0.5f).toInt().coerceIn(0, 255), ch(Color.red(from), Color.red(to)),
            ch(Color.green(from), Color.green(to)), ch(Color.blue(from), Color.blue(to)))
    }

    // ---- the left key's icon ----

    /** What the left key shows; the four squares of [GRID] move into each other shape. */
    enum class Shape { GRID, CLOSE, BACK, FORWARD }

    /**
     * Four rounded squares of a 24 unit box, as the preview draws the grid key, each moved, turned and squeezed like its CSS
     * transform (translate, rotate, scale about its own centre); between two shapes every value runs on the spring.
     */
    class MorphIcon(private val size: Int, private val context: Context) : Drawable() {
        private class Bar(val tx: Float, val ty: Float, val rotate: Float, val sx: Float, val sy: Float)

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        var shape = Shape.GRID
            private set
        private var from = target(Shape.GRID)
        private var at = 0L
        /** Whether the change in progress moves (system animations are read at each change). */
        private var motion = false

        fun show(next: Shape) {
            if (next == shape) return
            val time = now()
            val moving = BlockStrip.motion(context)
            from = if (moving) current(time) else target(next)
            motion = moving
            shape = next
            at = time
            invalidateSelf()
        }

        /** Whether a change of shape is still moving (tests). */
        val moving get() = motion && now() - at < MORPH

        private fun current(time: Long): Array<Bar> {
            val f = BlockMotion.spring(BlockMotion.progress(time - at, if (motion) MORPH else 0L))
            val to = target(shape)
            return Array(4) { i ->
                val a = from[i]; val b = to[i]
                Bar(BlockMotion.lerp(a.tx, b.tx, f), BlockMotion.lerp(a.ty, b.ty, f), BlockMotion.lerp(a.rotate, b.rotate, f),
                    BlockMotion.lerp(a.sx, b.sx, f), BlockMotion.lerp(a.sy, b.sy, f))
            }
        }

        override fun draw(canvas: Canvas) {
            val time = now()
            val bars = current(time)
            val b = bounds
            val s = min(b.width(), b.height()) / BOX
            val left = b.exactCenterX() - BOX / 2f * s
            val top = b.exactCenterY() - BOX / 2f * s
            for (i in 0..3) {
                val bar = bars[i]
                canvas.save()
                canvas.translate(left + (CENTRES[i * 2] + bar.tx) * s, top + (CENTRES[i * 2 + 1] + bar.ty) * s)
                canvas.rotate(bar.rotate)
                canvas.scale(bar.sx, bar.sy)
                canvas.drawRoundRect(-HALF * s, -HALF * s, HALF * s, HALF * s, CORNER * s, CORNER * s, paint)
                canvas.restore()
            }
            if (motion && time - at < MORPH) invalidateSelf()
        }

        override fun getIntrinsicWidth() = size
        override fun getIntrinsicHeight() = size
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT

        companion object {
            const val BOX = 24f
            private const val HALF = 3.8f
            private const val CORNER = 1.5f
            /** Centres of the four squares: top left, top right, bottom left, bottom right. */
            private val CENTRES = floatArrayOf(7.2f, 7.2f, 16.8f, 7.2f, 7.2f, 16.8f, 16.8f, 16.8f)

            private fun target(shape: Shape): Array<Bar> = when (shape) {
                Shape.GRID -> Array(4) { Bar(0f, 0f, 0f, 1f, 1f) }
                Shape.CLOSE -> arrayOf(Bar(1.6f, 1.6f, 45f, 1.26f, .35f), Bar(-1.6f, 1.6f, -45f, 1.26f, .35f),
                    Bar(1.6f, -1.6f, -45f, 1.26f, .35f), Bar(-1.6f, -1.6f, 45f, 1.26f, .35f))
                // the preview's words state: both columns meet in one chevron that points to the start
                Shape.BACK -> arrayOf(Bar(3.6f, 1.6f, -45f, 1.25f, .35f), Bar(-6f, 1.6f, -45f, 1.25f, .35f),
                    Bar(3.6f, -1.6f, 45f, 1.25f, .35f), Bar(-6f, -1.6f, 45f, 1.25f, .35f))
                // the same chevron pointing to the end (the tools cover content, the key brings it back)
                Shape.FORWARD -> arrayOf(Bar(6f, 1.6f, 45f, 1.25f, .35f), Bar(-3.6f, 1.6f, 45f, 1.25f, .35f),
                    Bar(6f, -1.6f, -45f, 1.25f, .35f), Bar(-3.6f, -1.6f, -45f, 1.25f, .35f))
            }
        }
    }

    // ---- stones behind the slots and words ----

    /**
     * A stone centred in its bounds whose colour, width and corner follow the state: the rest, pressed and (for the left key)
     * open look. Colours run [colourMs] on CSS ease, width and corner [SHAPE] ms on the spring, each from where it is. The
     * pressed stone is wider than the slot: its parents do not clip it.
     */
    open class Stone(
        private val context: Context,
        private val looks: (pressed: Boolean, open: Boolean) -> Look,
        private val colourMs: Long = COLOUR,
        /** Height in units, or null for the bounds' height. */
        private val heightUnits: Float? = SLOT_HEIGHT,
    ) : Drawable() {
        class Look(val color: Int, val width: Float, val radius: Float)

        private val unit = px(context, 1f)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private var pressed = false
        var open = false
            set(value) { if (field != value) { field = value; retarget() } }
        private var from = looks(false, false)
        private var to = from
        private var at = -SHAPE
        /** Whether the change in progress moves (system animations are read at each change). */
        private var motion = false
        /** Set while a picture of the slot at rest is taken ([Ghost]). */
        internal var atRest = false
        // a look whose width is negative means "the bounds' width minus that many units"
        private fun width(look: Look) = if (look.width < 0f) bounds.width() + look.width * unit else look.width * unit

        private fun retarget() {
            val time = now()
            val shown = shown(time)
            motion = BlockStrip.motion(context)
            from = shown
            to = looks(pressed, open)
            at = if (motion) time else time - SHAPE - colourMs
            invalidateSelf()
        }

        private fun shown(time: Long): Look {
            val c = CSS_EASE.getInterpolation(BlockMotion.progress(time - at, if (motion) colourMs else 0L))
            val s = BlockMotion.spring(BlockMotion.progress(time - at, if (motion) SHAPE else 0L))
            return Look(mix(from.color, to.color, c), BlockMotion.lerp(from.width, to.width, s), BlockMotion.lerp(from.radius, to.radius, s))
        }

        /** The colour the stone shows now (tests). */
        val color: Int get() = shown(now()).color

        override fun draw(canvas: Canvas) {
            val time = now()
            val look = if (atRest) looks(false, open) else shown(time)
            if (Color.alpha(look.color) != 0) {
                val w = width(look)
                val h = heightUnits?.let { it * unit } ?: bounds.height().toFloat()
                val cx = bounds.exactCenterX()
                val cy = bounds.exactCenterY()
                rect.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                val r = min(look.radius * unit, min(w, h) / 2f)
                paint.color = look.color
                canvas.drawRoundRect(rect, r, r, paint)
            }
            if (!atRest && motion && time - at < maxOf(SHAPE, colourMs)) invalidateSelf()
        }

        override fun isStateful() = true
        override fun onStateChange(state: IntArray): Boolean {
            val now = state.contains(android.R.attr.state_pressed)
            if (now == pressed) return false
            pressed = now
            retarget()
            return true
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** The stone of the left key: the plain stone, lit and nearly square while the grid is open (or the bar is edited). */
    fun leftStone(context: Context, p: BlockStyle.Palette) = Stone(context, { pressed, open ->
        when {
            open -> Stone.Look(p.lit, if (pressed) SLOT_PRESSED_WIDTH else SLOT_WIDTH, OPEN_RADIUS)
            pressed -> Stone.Look(p.pressed, SLOT_PRESSED_WIDTH, SLOT_RADIUS)
            else -> Stone.Look(p.key, SLOT_WIDTH, SLOT_RADIUS)
        }
    })

    /** A tool in the middle: no stone at rest, a wide one under the finger. */
    fun midStone(context: Context, p: BlockStyle.Palette) = Stone(context, { pressed, _ ->
        if (pressed) Stone.Look(p.pressed, SLOT_PRESSED_WIDTH, SLOT_RADIUS) else Stone.Look(p.pressed and 0x00FFFFFF, SLOT_WIDTH, SLOT_RADIUS)
    })

    /** The lit microphone circle at the end; white and wide under the finger. */
    fun micStone(context: Context, p: BlockStyle.Palette) = Stone(context, { pressed, _ ->
        if (pressed) Stone.Look(Color.WHITE, SLOT_PRESSED_WIDTH, SLOT_RADIUS) else Stone.Look(p.lit, SLOT_WIDTH, SLOT_RADIUS)
    })

    /**
     * A word: on a stone as wide as its slot while it is the coming correction ([Stone.open]), the others only under the finger.
     * The stone grows out of the middle of the slot and shrinks back into it.
     */
    fun wordStone(context: Context, p: BlockStyle.Palette) = Stone(context, { pressed, correction ->
        when {
            pressed -> Stone.Look(p.pressed, -WORD_SPACING, WORD_RADIUS)
            correction -> Stone.Look(p.key, -WORD_SPACING, WORD_RADIUS)
            else -> Stone.Look(p.key and 0x00FFFFFF, -WORD_STONE_START, WORD_RADIUS)
        }
    }, WORD_COLOUR, WORD_HEIGHT)

    // ---- the left key ----

    /** Icon, stone and colour of the left key; [shape] null keeps [icon] (incognito, the check of the edit mode). */
    fun styleLeftKey(key: android.widget.ImageButton, p: BlockStyle.Palette, morph: MorphIcon, stone: Stone, shape: Shape?,
                     icon: Drawable?, open: Boolean, direction: Int) {
        val drawable = if (shape != null) morph.also { it.show(shape) } else icon
        if (key.drawable !== drawable) key.setImageDrawable(drawable)
        // the chevron points to the start of the strip, also from right to left
        key.scaleX = direction.toFloat()
        if (key.background !== stone) key.background = stone
        stone.open = open
        val ink = if (open) p.onLit else p.ink
        if (key.getTag(R.id.block_strip_ink) != ink) {
            key.setTag(R.id.block_strip_ink, ink)
            key.colorFilter = android.graphics.PorterDuffColorFilter(ink, android.graphics.PorterDuff.Mode.SRC_IN)
        }
    }

    /** The pressed stones are wider than their slots: neither [group] nor a parent up to [upTo] may clip its children. */
    fun unclip(group: ViewGroup, upTo: View) {
        var parent: ViewGroup? = group
        while (parent != null) {
            parent.clipChildren = false
            if (parent === upTo) break
            parent = parent.parent as? ViewGroup
        }
    }

    // ---- words ----

    /**
     * After the strip laid out its words: the one at [correction] (-1: none) on a stone, because the next space puts it in place
     * of the typed word. Stage 129 (owner, 2026-12-22: "Das mittlere Vorschlagswort ist immer in dieser Blase, dadurch denke ich
     * die ganze Zeit, dass jetzt korrigiert wird"): before, the middle word always had it. It is the Block look's form of the
     * frame of the setting "Aktive Korrektur hervorheben". The faces of the look (the middle word strong) are set and measured by
     * [SuggestionStripLayoutHelper.setBlockTypefaces].
     */
    fun styleWords(words: List<TextView>, dividers: List<View>, correction: Int, p: BlockStyle.Palette) {
        words.forEachIndexed { i, word ->
            // a word out of the strip loses its stone at once (nobody sees it go), one that stays moves it
            val stone = word.background as? Stone
                ?: if (word.parent == null) return@forEachIndexed else wordStone(word.context, p).also { word.background = it }
            stone.open = i == correction && word.parent != null && !word.text.isNullOrEmpty()
        }
        dividers.forEach { it.alpha = 0f } // the stones need no dividers
    }

    /**
     * A tapped word lights up where it was, also when the strip already shows the next words in its place; a word that stays in the strip
     * takes its light along ([BlockWordFlow.flash]).
     */
    fun flashTap(word: TextView, host: ViewGroup, p: BlockStyle.Palette): Flash? {
        if (!motion(word.context) || word.width == 0 || word.text.isNullOrEmpty()) return null
        return Flash(word, host, p, TAP_FLASH, TAP_HOLD, 1f).also { it.start() }
    }

    /**
     * Draws the lit word over [host] for [duration] ms: lit for the first [hold] of it ([scale] shrinking to 1 meanwhile), then
     * the light fades away. Its own copy of the text, so the view below can show something else already.
     */
    class Flash(word: TextView, private val host: ViewGroup, p: BlockStyle.Palette, private val duration: Long,
                private val hold: Float, private val scale: Float) : Drawable() {
        val text = word.text.toString()
        /** How far the word has moved from where it was tapped, in pixels. */
        var shift = 0f
        private val unit = px(word.context, 1f)
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = p.lit }
        private val textPaint = TextPaint(word.paint).apply { color = p.onLit }
        private val layout: Layout
        private val box = RectF()
        private val textLeft: Float
        private val textTop: Float
        private val start = now()

        init {
            var x = 0f; var y = 0f
            var v: View = word
            while (v !== host) { x += v.left + v.translationX; y += v.top + v.translationY; v = v.parent as? View ?: break }
            val avail = (word.width - word.paddingLeft - word.paddingRight).coerceAtLeast(1)
            val text = TextUtils.ellipsize(word.text, textPaint, avail.toFloat(), TextUtils.TruncateAt.END)
            layout = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M)
                StaticLayout.Builder.obtain(text, 0, text.length, textPaint, avail).setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(1).setIncludePad(word.includeFontPadding).build()
            else @Suppress("DEPRECATION") StaticLayout(text, textPaint, avail, Layout.Alignment.ALIGN_CENTER, 1f, 0f, word.includeFontPadding)
            val h = WORD_HEIGHT * unit
            box.set(x + WORD_SPACING * unit / 2f, y + (word.height - h) / 2f, x + word.width - WORD_SPACING * unit / 2f, y + (word.height + h) / 2f)
            textLeft = x + word.paddingLeft
            textTop = y + word.baseline - layout.getLineBaseline(0)
            setBounds(0, 0, host.width, host.height)
        }

        fun start() { host.overlay.add(this); invalidateSelf() }

        override fun draw(canvas: Canvas) {
            val t = BlockMotion.progress(now() - start, duration)
            val firstPart = (t / hold).coerceAtMost(1f)
            val s = BlockMotion.lerp(scale, 1f, BlockMotion.EASE.getInterpolation(firstPart))
            val fade = if (t <= hold) 1f else 1f - BlockMotion.EASE.getInterpolation((t - hold) / (1f - hold))
            if (fade > 0f) {
                val alpha = (fade * 255f + 0.5f).toInt()
                canvas.save()
                canvas.translate(shift, 0f)
                canvas.scale(s, s, box.centerX(), box.centerY())
                fill.alpha = alpha
                canvas.drawRoundRect(box, WORD_RADIUS * unit, WORD_RADIUS * unit, fill)
                textPaint.alpha = alpha
                canvas.translate(textLeft, textTop)
                layout.draw(canvas)
                canvas.restore()
            }
            if (t < 1f) invalidateSelf() else host.post { host.overlay.remove(this) }
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /**
     * The chip of a correction that just happened lights up as it appears, as the preview's corrected word does: lit and a
     * little bigger, back to its size, then back to its colour.
     */
    fun flashCorrection(row: View, p: BlockStyle.Palette, restBg: Int) {
        if (!motion(row.context)) return
        val chip = firstChip(row) ?: return
        val bg = chip.background as? GradientDrawable ?: return
        // the row is reused for the next chip with the same label: a flash still running ends at rest before the next one starts
        (chip.getTag(R.id.block_strip_flash) as? Animator)?.end()
        val restText = chip.currentTextColor
        val anim = ValueAnimator.ofFloat(0f, 1f).setDuration(CORRECTION_FLASH)
        anim.interpolator = null // linear time: the parts below have their own curves
        anim.addUpdateListener {
            val t = it.animatedFraction
            val s = BlockMotion.lerp(CORRECTION_SCALE, 1f, BlockMotion.EASE.getInterpolation((t / CORRECTION_HOLD).coerceAtMost(1f)))
            val back = if (t <= CORRECTION_HOLD) 0f else BlockMotion.EASE.getInterpolation((t - CORRECTION_HOLD) / (1f - CORRECTION_HOLD))
            chip.scaleX = s; chip.scaleY = s
            bg.setColor(mix(p.lit, restBg, back))
            chip.setTextColor(mix(p.onLit, restText, back))
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                chip.scaleX = 1f; chip.scaleY = 1f; bg.setColor(restBg); chip.setTextColor(restText)
                if (chip.getTag(R.id.block_strip_flash) === animation) chip.setTag(R.id.block_strip_flash, null)
            }
        })
        chip.setTag(R.id.block_strip_flash, anim)
        anim.start()
    }

    private fun firstChip(view: View): TextView? = when (view) {
        is TextView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { firstChip(view.getChildAt(it)) }
        else -> null
    }

    // ---- tools and words change places ----

    /**
     * The change between the tools and what replaces them (words, chips). Started right before the strip switches the
     * visibilities: [capture] takes pictures of the tools that will go, [toWords] and [toTools] run after the switch. A new
     * change stops the one before where it is and puts every view back to rest first. The views fade with their transition
     * alpha: the strip sets their alpha itself ([FixedBar.setAvailable]), also while they move.
     */
    class Switch(private val host: ViewGroup) {
        /** Below Android 10 the transition alpha is not public: [canSwitch] is false there and nothing calls this. */
        private fun fade(view: View, value: Float) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) view.transitionAlpha = value
        }

        private val animators = mutableListOf<Animator>()
        private val ghosts = mutableListOf<Ghost>()
        private val moved = mutableListOf<View>()
        private var pictures: List<Ghost> = emptyList()

        /** Whether anything is still moving (tests). */
        val running get() = animators.any { it.isRunning || it.isStarted }

        fun cancel() {
            animators.toList().forEach { it.cancel() }
            animators.clear()
            ghosts.forEach { host.overlay.remove(it) }
            ghosts.clear()
            moved.forEach { fade(it, 1f); it.scaleX = 1f; it.scaleY = 1f; it.translationY = 0f }
            moved.clear()
        }

        /** Pictures of the [slots] that go away, before they are hidden. */
        fun capture(slots: List<View>) {
            cancel() // a change half way: the views at rest first, so that their pictures are whole
            pictures = slots.filter { it.visibility == View.VISIBLE && it.width > 0 && it.height > 0 }.mapNotNull { slot -> Ghost.of(slot, host) }
        }

        /** The tools shrink away (their pictures), [contents] come up from below one after the other. */
        fun toWords(contents: List<View>) {
            cancel()
            val unit = px(host.context, 1f)
            pictures.forEach { ghost ->
                host.overlay.add(ghost); ghosts += ghost
                animate(TOOLS_SCALE) { t ->
                    val fade = 1f - BlockMotion.progress((t * TOOLS_SCALE).toLong(), TOOLS_FADE)
                    ghost.set(fade, BlockMotion.lerp(1f, SLOT_SHRINK, BlockMotion.spring(t)))
                }.doOnEnd { host.overlay.remove(ghost); ghosts.remove(ghost) }
            }
            pictures = emptyList()
            contents.forEachIndexed { i, view ->
                moved += view
                fade(view, 0f)
                view.translationY = WORD_RISE * unit
                val delay = i * WORDS_STAGGER
                animate(WORDS_RISE, delay) { t ->
                    fade(view, BlockMotion.progress((t * WORDS_RISE).toLong(), WORDS_FADE))
                    view.translationY = WORD_RISE * unit * (1f - BlockMotion.spring(t))
                }
            }
        }

        /** The tools spring back in where they are. */
        fun toTools(slots: List<View>) {
            cancel()
            pictures = emptyList()
            slots.forEach { view ->
                moved += view
                fade(view, 0f)
                view.scaleX = SLOT_SHRINK; view.scaleY = SLOT_SHRINK
                animate(TOOLS_SCALE) { t ->
                    fade(view, BlockMotion.progress((t * TOOLS_SCALE).toLong(), TOOLS_FADE))
                    val s = BlockMotion.lerp(SLOT_SHRINK, 1f, BlockMotion.spring(t))
                    view.scaleX = s; view.scaleY = s
                }
            }
        }

        private fun animate(duration: Long, delay: Long = 0L, step: (Float) -> Unit): ValueAnimator {
            val anim = ValueAnimator.ofFloat(0f, 1f).setDuration(duration)
            anim.startDelay = delay
            anim.interpolator = null
            anim.addUpdateListener { step(it.animatedFraction) }
            anim.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { step(1f); animators.remove(animation) }
            })
            step(0f)
            animators += anim
            anim.start()
            return anim
        }

        private fun ValueAnimator.doOnEnd(action: () -> Unit) = addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) = action()
        })
    }

    /** A picture of a view laid over the strip, faded and scaled about its centre. */
    class Ghost private constructor(private val picture: Bitmap, private val left: Float, private val top: Float) : Drawable() {
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private var scale = 1f

        fun set(alpha: Float, scale: Float) {
            paint.alpha = (alpha.coerceIn(0f, 1f) * 255f + 0.5f).toInt()
            this.scale = scale
            invalidateSelf()
        }

        override fun draw(canvas: Canvas) {
            if (paint.alpha == 0) return
            canvas.save()
            canvas.scale(scale, scale, left + picture.width / 2f, top + picture.height / 2f)
            canvas.drawBitmap(picture, left, top, paint)
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT

        companion object {
            fun of(view: View, host: View): Ghost? {
                var x = 0f; var y = 0f
                var v: View = view
                while (v !== host) { x += v.left + v.translationX; y += v.top + v.translationY; v = v.parent as? View ?: return null }
                val picture = runCatching { Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
                // the slot at rest: a pressed stone (or one still fading) would come along, cut off at the cell
                val stone = view.background as? Stone
                stone?.atRest = true
                try { view.draw(Canvas(picture)) } finally { stone?.atRest = false }
                return Ghost(picture, x, y).also { it.setBounds(0, 0, host.width, host.height) }
            }
        }
    }
}
