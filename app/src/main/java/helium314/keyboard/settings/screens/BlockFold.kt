// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import helium314.keyboard.keyboard.BlockMotion
import helium314.keyboard.latin.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * Stage 134: the groups of an area page. Closed, a group is one stone with its name and what is set in it. Opened, the stone
 * grows, comes away from its neighbours and its rows spring up one after the other. Everything is read in the layout and
 * draw phase, so a moving group recomposes nothing.
 */

/** How far a group (or its seldom used part) has unfolded; 0 closed, 1 open. */
@Stable
internal class FoldState(open: Boolean) {
    /** Share of the body's height that is shown. */
    val height = Animatable(if (open) 1f else 0f)
    /** Corners, distance to the neighbours, colour, caret; overshoots with the spring. */
    val shape = Animatable(if (open) 1f else 0f)
    /** Time since it opened, ms. The rows start [RISE_STEP] ms after one another. */
    val rise = Animatable(if (open) RISE_END else 0f)
    /** The rows fade while it closes. */
    val fade = Animatable(if (open) 1f else 0f)
    /** Height of the whole body in px, once measured. */
    var bodyHeight = 0
    /** The rows are there: open, or still closing. */
    val shown by derivedStateOf { height.value > 0f || height.targetValue > 0f }

    suspend fun move(open: Boolean, motion: Boolean) {
        val to = if (open) 1f else 0f
        if (!motion) {
            height.snapTo(to); shape.snapTo(to); fade.snapTo(to); rise.snapTo(if (open) RISE_END else 0f)
            return
        }
        coroutineScope {
            launch { height.animateTo(to, tween(FOLD_MS, easing = BlockCurves.EASE)) }
            launch { shape.animateTo(to, tween(SHAPE_MS, easing = BlockCurves.SPRING)) }
            if (open) {
                fade.snapTo(1f)
                launch { if (rise.value < RISE_END) rise.animateTo(RISE_END, tween((RISE_END - rise.value).roundToInt(), easing = LinearEasing)) }
            } else launch {
                fade.animateTo(0f, tween(ROWS_OUT))
                rise.snapTo(0f)
            }
        }
    }
}

/** The group opens on this curve and in this time; the page scrolls along with it. */
internal const val FOLD_MS = 320
private const val SHAPE_MS = 340
private const val ROWS_OUT = 140
private const val RISE_STEP = 34f
private const val RISE_FADE = 220f
private const val RISE_MOVE = 420f
/** After this many rows all others come together. */
private const val RISE_ROWS = 12
private const val RISE_END = RISE_STEP * RISE_ROWS + RISE_MOVE
/** How far below its place a row starts. */
private const val RISE_FROM = 14f
/** Distance of an open group to its neighbours. */
private const val OPEN_GAP = 10f

/** Row [n] of an opening part: it comes up from below and appears. */
internal fun Modifier.risingRow(state: FoldState, n: Int) = graphicsLayer {
    val time = state.rise.value - n.coerceAtMost(RISE_ROWS) * RISE_STEP
    alpha = BlockCurves.CSS.transform((time / RISE_FADE).coerceIn(0f, 1f))
    translationY = (1f - BlockMotion.spring((time / RISE_MOVE).coerceIn(0f, 1f))) * RISE_FROM.u.toPx()
}

/**
 * A group of an area page: the stone with [icon], [title] and [summary], a button that unfolds [rows] below it. [first] and
 * [last] are round at the plate's edge; [above] is the group before it, whose distance counts too.
 */
@Composable
internal fun BlockGroup(
    look: BlockSettingsLook, title: String, summary: String, @DrawableRes icon: Int, open: Boolean, first: Boolean, last: Boolean,
    state: FoldState, above: FoldState?, tag: String, onToggle: () -> Unit, modifier: Modifier = Modifier, rows: @Composable () -> Unit,
) {
    val motion = rememberBlockMotion()
    LaunchedEffect(open, motion) { state.move(open, motion) }
    val closed = Corners(if (first) BlockSizes.OUTER else BlockSizes.INNER, if (first) BlockSizes.OUTER else BlockSizes.INNER,
        if (last) BlockSizes.OUTER else BlockSizes.INNER, if (last) BlockSizes.OUTER else BlockSizes.INNER)
    Column(
        modifier.fillMaxWidth()
            .layout { measurable, constraints ->
                val apart = max(state.shape.value, above?.shape?.value ?: 0f)
                val gap = if (first) 0 else (BlockSizes.JOINT + (OPEN_GAP - BlockSizes.JOINT) * apart).u.roundToPx()
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height + gap) { placeable.place(0, gap) }
            }
            .graphicsLayer {
                shape = closed.toward(BlockSizes.OUTER, state.shape.value).shape()
                clip = true
            }
            .drawBehind { drawRect(lerp(look.stone, look.head, state.shape.value.coerceIn(0f, 1f))) },
    ) {
        GroupHead(look, title, summary, icon, open, state, tag, onToggle)
        FoldBody(state) { Box(Modifier.padding(start = 6.u, end = 6.u, bottom = 6.u)) { rows() } }
    }
}

@Composable
private fun GroupHead(look: BlockSettingsLook, title: String, summary: String, @DrawableRes icon: Int, open: Boolean, state: FoldState,
                      tag: String, onToggle: () -> Unit) {
    BlockStone(
        look, Corners(0f), Modifier.fillMaxWidth().testTag(tag), color = Color.Transparent, shine = false, roundTo = 0f, pressColor = look.raised,
        action = { source -> Modifier.unfolds(source, open, onToggle) },
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 72.u).padding(start = 15.u, end = 17.u, top = 13.u, bottom = 13.u),
            verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.u).drawBehind {
                    val f = state.shape.value
                    drawRoundRect(lerp(look.raised, look.lit, f.coerceIn(0f, 1f)), cornerRadius = CornerRadius((14f + 7f * f).u.toPx()))
                },
                contentAlignment = Alignment.Center,
            ) {
                // two icons on one another, so the colour turns without a recomposition per frame
                BlockIcon(icon, look.ink, 22f, Modifier.graphicsLayer { alpha = 1f - state.shape.value.coerceIn(0f, 1f) })
                BlockIcon(icon, look.onLit, 22f, Modifier.graphicsLayer { alpha = state.shape.value.coerceIn(0f, 1f) })
            }
            Spacer(Modifier.width(14.u))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.u)) {
                Text(title, style = blockText(17f, 650, 100), color = look.ink, modifier = Modifier.semantics { heading() })
                if (summary.isNotEmpty()) Text(summary, style = blockText(14f, 450, 94, lineHeight = 1.25f), color = look.dim)
            }
            Spacer(Modifier.width(10.u))
            BlockIcon(R.drawable.block_ic_caret_down, look.dim, 18f, Modifier.graphicsLayer { rotationZ = 180f * state.shape.value })
        }
    }
}

/** The part of a group that is seldom used, behind its own button: "Selten gebraucht · 7". */
@Composable
internal fun BlockSeldom(look: BlockSettingsLook, count: Int, open: Boolean, state: FoldState, tag: String, onToggle: () -> Unit, rows: @Composable () -> Unit) {
    val motion = rememberBlockMotion()
    LaunchedEffect(open, motion) { state.move(open, motion) }
    Column {
        BlockStone(
            look, Corners(BlockSizes.INNER), Modifier.fillMaxWidth().testTag(tag), color = Color.Transparent, shine = false,
            roundTo = BlockSizes.PILL, pressColor = look.raised, action = { source -> Modifier.unfolds(source, open, onToggle) },
        ) {
            Row(Modifier.fillMaxWidth().heightIn(min = maxOf(48.u, AgentSettingsTokens.MinTouch)).padding(horizontal = 14.u),
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.plan_seldom, count), style = blockText(14.5f, 600, 96), color = look.dim, modifier = Modifier.weight(1f))
                BlockIcon(R.drawable.block_ic_caret_down, look.dim, 16f, Modifier.graphicsLayer { rotationZ = 180f * state.shape.value })
            }
        }
        FoldBody(state, rows)
    }
}

/** A button that opens and closes; TalkBack says which of the two it is. */
private fun Modifier.unfolds(source: MutableInteractionSource, open: Boolean, onToggle: () -> Unit) =
    clickable(source, null, role = Role.Button, onClick = onToggle).semantics {
        if (open) collapse { onToggle(); true } else expand { onToggle(); true }
    }

/** The rows below a button: composed only while something of them is to be seen. */
@Composable
private fun FoldBody(state: FoldState, rows: @Composable () -> Unit) {
    if (!state.shown) return
    Box(
        Modifier.fillMaxWidth().clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                state.bodyHeight = placeable.height
                layout(placeable.width, (placeable.height * state.height.value).roundToInt()) { placeable.place(0, 0) }
            }
            .graphicsLayer { alpha = state.fade.value },
    ) { rows() }
}
