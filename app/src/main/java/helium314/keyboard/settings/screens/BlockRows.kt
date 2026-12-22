// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import helium314.keyboard.latin.R
import kotlinx.coroutines.launch
import kotlin.math.abs

/*
 * Stage 134: the rows of the settings as stones, and what they open. Every row of every page is drawn here: the plan of the
 * area pages (SettingsPlan), the kit's rows and the generic Preference rows of the tool pages. Lengths are in units of the
 * design's 390 wide frame (BlockSizes).
 */

/**
 * What the page says about the row it draws: the [tag] of its stone, its explanation ([about], for rows that do not carry one
 * themselves), why it cannot be used now ([reason], shown instead), whether the search has just jumped to it ([hit]: the
 * stone lights up) and what a generic row shows at its end ([value]). Null outside of a plan.
 */
@Immutable
class RowPlace(val tag: String, val about: String? = null, val reason: String? = null, val hit: Boolean = false, val value: String? = null) {
    fun with(value: String?) = RowPlace(tag, about, reason, hit, value)
    /** The place of a further row that belongs to this one. */
    fun part(tag: String) = RowPlace(tag, null, reason, hit)
}

val LocalRowPlace = staticCompositionLocalOf<RowPlace?> { null }

/** Whether the row drawn here can be used. */
@Composable
internal fun rowUsable(enabled: Boolean = true) = enabled && LocalRowPlace.current?.reason == null

/**
 * One row: optional icon, title and explanation, something at the end ([end]) and something below ([below], a slider).
 * [action] gets the interaction source and whether the row can be used; pressed, the stone rounds and brightens.
 */
@Composable
internal fun BlockRow(
    look: BlockSettingsLook, title: String, about: String?, modifier: Modifier = Modifier, enabled: Boolean = true,
    @DrawableRes icon: Int? = null, iconColor: Color = look.dim, minHeight: Float = 58f,
    action: (MutableInteractionSource, Boolean) -> Modifier = { _, _ -> Modifier },
    below: (@Composable (Color) -> Unit)? = null,
    end: (@Composable RowScope.(Color) -> Unit)? = null,
) {
    val place = LocalRowPlace.current
    val usable = rowUsable(enabled)
    val hit = place?.hit == true
    val text = place?.reason ?: about ?: place?.about
    val light = rememberStoneLight()
    BlockStone(
        look, Corners(BlockSizes.INNER), (if (place != null) modifier.testTag(place.tag) else modifier).fillMaxWidth()
            .alpha(if (usable) 1f else DISABLED_ROW_ALPHA),
        light = light, lit = hit, shine = false, roundTo = ROW_PRESSED, pressColor = look.raised, action = { action(it, usable) },
    ) { ink ->
        Column(Modifier.fillMaxWidth().heightIn(min = maxOf(minHeight.u, AgentSettingsTokens.MinTouch)).padding(horizontal = 14.u, vertical = 10.u),
            verticalArrangement = Arrangement.Center) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    BlockIcon(icon, if (hit) ink else iconColor, 20f)
                    Spacer(Modifier.width(11.u))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.u)) {
                    Text(title, style = blockText(15.5f, 600, 98, lineHeight = 1.25f), color = ink)
                    if (!text.isNullOrEmpty()) Text(text, style = blockText(13.2f, 460, 90, lineHeight = 1.28f), color = if (hit) look.hintOnLit else look.dim)
                }
                if (end != null) {
                    Spacer(Modifier.width(12.u))
                    end(ink)
                }
            }
            below?.invoke(ink)
        }
    }
}

/** Corner radius of a pressed row. */
private const val ROW_PRESSED = 26f

/** A row with a switch; the whole stone is the switch (Role.Switch). Rows not [enabled] are dimmed and show [summary] as their reason. */
@Composable
internal fun BlockSwitchRow(
    look: BlockSettingsLook, @DrawableRes icon: Int?, title: String, summary: String?, checked: Boolean, enabled: Boolean,
    modifier: Modifier = Modifier, onChange: (Boolean) -> Unit,
) = BlockRow(
    look, title, summary, modifier, enabled, icon, ruleIconColor(checked, look),
    action = { source, usable -> Modifier.toggleable(checked, source, null, usable, Role.Switch, onChange) },
) { BlockSwitch(checked, look) }

/** A row that opens something: title, summary, then [value] and a caret. One button for TalkBack ("<title> öffnen"). */
@Composable
internal fun BlockLinkRow(
    look: BlockSettingsLook, @DrawableRes icon: Int?, title: String, summary: String?, value: String?, enabled: Boolean,
    modifier: Modifier = Modifier, @DrawableRes caret: Int = R.drawable.block_ic_forward, onClick: () -> Unit,
) {
    val label = stringResource(R.string.agent_settings_open, title)
    BlockRow(
        look, title, summary, modifier, enabled, icon,
        action = { source, usable -> Modifier.clickable(source, null, usable, onClickLabel = label, role = Role.Button, onClick = onClick) },
    ) { ink ->
        if (!value.isNullOrEmpty()) {
            RowValue(value, look, ink)
            Spacer(Modifier.width(6.u))
        }
        BlockIcon(caret, look.dim, 16f)
    }
}

/**
 * The generic row of a settings page (preferences/Preference): [value] at its end keeps its own content, a page icon becomes
 * the caret. In a plan a row without one opens a dialog: it shows the value of its [RowPlace] and the caret.
 */
@Composable
internal fun BlockPreference(look: BlockSettingsLook, name: String, onClick: () -> Unit, modifier: Modifier, description: String?,
                             value: @Composable (RowScope.() -> Unit)?) {
    val place = LocalRowPlace.current
    if (value == null && place != null) return BlockLinkRow(look, null, name, description, place.value, true, modifier, onClick = onClick)
    BlockRow(
        look, name, description, modifier,
        action = { source, usable -> Modifier.clickable(source, null, usable, role = Role.Button, onClick = onClick) },
        end = if (value == null) null else { _ ->
            CompositionLocalProvider(LocalTextStyle provides blockText(14f, 600, 96, lineHeight = 1.2f).copy(textAlign = TextAlign.End), LocalContentColor provides look.lit) {
                Row(Modifier.widthIn(max = 170.u), horizontalArrangement = Arrangement.spacedBy(8.u, Alignment.End), verticalAlignment = Alignment.CenterVertically) { value() }
            }
        },
    )
}

/** The value at the end of a row: at most a good third of the row, wrapped to two lines. */
@Composable
internal fun RowValue(value: String, look: BlockSettingsLook, ink: Color, modifier: Modifier = Modifier) {
    val color = if (LocalRowPlace.current?.hit == true) ink else look.lit
    Text(value, style = blockText(14f, 600, 96, lineHeight = 1.2f), color = color, textAlign = TextAlign.End, maxLines = 2,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = modifier.widthIn(max = 150.u))
}

/**
 * A row whose value is one of a few: a tap opens a sheet with [choices] (name to value), the chosen one lit. [onDefault]
 * adds "Standard" to the sheet, for a value that follows another setting until it is chosen.
 */
@Composable
internal fun <T> BlockChoiceRow(
    look: BlockSettingsLook, title: String, about: String?, choices: List<Pair<String, T>>, selected: T?, modifier: Modifier = Modifier,
    enabled: Boolean = true, onDefault: (() -> Unit)? = null, onSelect: (T) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    BlockLinkRow(look, null, title, about, choices.firstOrNull { it.second == selected }?.first, enabled, modifier, R.drawable.block_ic_caret_down) { open = true }
    if (open) BlockChoiceSheet(look, title, choices, selected, { open = false }, onDefault, onSelect)
}

/** The sheet of a [BlockChoiceRow]. */
@Composable
internal fun <T> BlockChoiceSheet(
    look: BlockSettingsLook, title: String, choices: List<Pair<String, T>>, selected: T?, onDismiss: () -> Unit,
    onDefault: (() -> Unit)? = null, onSelect: (T) -> Unit,
) = BlockSheet(look, title, onDismiss) { close ->
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        val default = if (onDefault == null) emptyList() else listOf<Pair<String, T?>?>(null)
        val all: List<Pair<String, T?>?> = default + choices
        all.forEachIndexed { i, choice ->
            val chosen = choice != null && choice.second == selected
            BlockStone(
                look, Corners(BlockSizes.INNER), Modifier.fillMaxWidth().testTag(SHEET_CHOICE_TAG + (choice?.first ?: "default")),
                lit = chosen, roundTo = ROW_PRESSED,
                action = { source -> Modifier.selectable(chosen, source, null, true, Role.RadioButton) {
                    @Suppress("UNCHECKED_CAST")
                    if (choice == null) onDefault?.invoke() else onSelect(choice.second as T)
                    close()
                } },
            ) { ink ->
                Row(Modifier.fillMaxWidth().heightIn(min = 54.u).padding(horizontal = 16.u, vertical = 10.u), verticalAlignment = Alignment.CenterVertically) {
                    Text(choice?.first ?: stringResource(R.string.button_default), style = blockText(15.5f, 600, 98), color = ink, modifier = Modifier.weight(1f))
                    if (chosen) BlockIcon(R.drawable.block_ic_check, ink, 18f)
                }
            }
        }
    }
}

/**
 * A sheet from the bottom edge: [title], then [content], which gets the function that closes the sheet. It rises on the
 * design's curve and goes down again; a tap beside it or Back closes it.
 */
@Composable
internal fun BlockSheet(look: BlockSettingsLook, title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val motion = rememberBlockMotion()
    val up = remember { Animatable(if (motion) 0f else 1f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (closing) return
        closing = true
        if (!motion) onDismiss() else scope.launch { up.animateTo(0f, tween(SHEET_OUT, easing = BlockCurves.LIGHT)); onDismiss() }
    }
    Dialog(::close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        LaunchedEffect(Unit) { up.animateTo(1f, tween(SHEET_IN, easing = BlockCurves.EASE)) }
        val beside = stringResource(R.string.agent_settings_sheet_close)
        CompositionLocalProvider(LocalRowPlace provides null) {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }.semantics { contentDescription = beside }) {
                Column(
                    Modifier.align(Alignment.BottomCenter).widthIn(max = 560.u).fillMaxWidth()
                        .graphicsLayer {
                            translationY = (1f - up.value) * size.height
                            shape = Corners(BlockSizes.OUTER, BlockSizes.OUTER, 0f, 0f).shape()
                            clip = true
                        }
                        .drawBehind { drawRect(look.head) }
                        .pointerInput(Unit) { detectTapGestures { } } // a tap on the sheet itself does not close it
                        .testTag(SHEET_TAG).navigationBarsPadding().padding(start = 6.u, end = 6.u, bottom = 10.u),
                ) {
                    Text(title, style = blockText(19f, 750, 106), color = look.ink,
                        modifier = Modifier.padding(start = 14.u, end = 14.u, top = 20.u, bottom = 14.u).semantics { heading() })
                    Column(Modifier.weight(1f, fill = false).clip(RoundedCornerShape(ROWS_CORNER.u)).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) { content(::close) }
                }
            }
        }
    }
}

private const val SHEET_IN = 320
private const val SHEET_OUT = 160

/** Corners of the first and last row of a group and of a sheet. */
internal const val ROWS_CORNER = 22f

/**
 * A row with a slider: [text] shows the value while the finger moves. The stored value ([value]) changes when the finger
 * lifts ([onDone]); a value on [default] is given as null, so that the setting follows its default again. [onLive] is for
 * the feedback on the way (vibration, sound).
 */
@Composable
internal fun BlockSliderRow(
    look: BlockSettingsLook, title: String, about: String?, value: Float, default: Float?, range: ClosedFloatingPointRange<Float>,
    text: @Composable (Float) -> String, modifier: Modifier = Modifier, enabled: Boolean = true, integer: Boolean = false, steps: Int = 0,
    onLive: (Float) -> Unit = {}, onDone: (Float?) -> Unit,
) {
    var shown by remember(value) { mutableFloatStateOf(value) }
    val now = text(shown)
    BlockRow(
        look, title, about, modifier, enabled,
        below = {
            AgentSlider(
                shown, { shown = it; onLive(it) }, Modifier.fillMaxWidth().semantics { contentDescription = title; stateDescription = now },
                range, steps, default, integer, enabled = rowUsable(enabled),
                onValueChangeFinished = {
                    val step = if (integer) 0.5f else (range.endInclusive - range.start) / 2000f
                    onDone(if (default != null && abs(shown - default) < step) null else shown)
                },
            )
        },
    ) { ink -> RowValue(now, look, ink) }
}

/** One segment of [BlockSegments]. */
class Segment(val label: String, val tag: String, val enabled: Boolean = true)

/**
 * Two to four choices side by side; the chosen one is lit and round (level of the autocorrection, what the bar shows).
 * Choosing another one lights it from the finger, while the light of the old one runs out toward it.
 */
@Composable
internal fun BlockSegments(
    look: BlockSettingsLook, label: String, segments: List<Segment>, selected: Int, modifier: Modifier = Modifier,
    color: Color = look.stone, onSelect: (Int) -> Unit,
) {
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val lights = remember(segments.size) { List(segments.size) { StoneLight(it == selected, it == selected) } }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup().semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        segments.forEachIndexed { i, segment ->
            val start = if (i == 0) BlockSizes.PILL else BlockSizes.INNER
            val end = if (i == segments.size - 1) BlockSizes.PILL else BlockSizes.INNER
            val chosen = i == selected
            // four side by side are narrow: the longest word sets the share, so that none is broken in two
            val share = if (segments.size > 3) segment.label.split(' ').maxOf { it.length }.coerceAtLeast(6).toFloat() else 1f
            BlockStone(
                look, Corners(start, end, end, start), Modifier.weight(share).fillMaxHeight().heightIn(min = 52.u).testTag(CHOICE_TAG + segment.tag)
                    .alpha(if (segment.enabled) 1f else DISABLED_ROW_ALPHA),
                color = color, light = lights[i], lit = chosen, roundTo = ROW_PRESSED,
                action = { source -> Modifier.selectable(chosen, source, null, segment.enabled, Role.RadioButton) {
                    // from the middle of the edge that faces the new choice
                    if (i != selected) lights.getOrNull(selected)?.let { it.origin = Offset(if (i > selected == ltr) it.size.width else 0f, it.size.height / 2f) }
                    onSelect(i)
                } },
            ) { ink ->
                Text(segment.label, style = blockText(15f, 650, 96, lineHeight = 1.15f), color = ink, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 6.u, vertical = 6.u))
            }
        }
    }
}

/** [BlockSegments] in a row of a group: the name and what the choice means, the segments below. */
@Composable
internal fun BlockSegmentRow(look: BlockSettingsLook, title: String, about: String?, segments: List<Segment>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) =
    BlockRow(look, title, about, modifier, below = { _ ->
        BlockSegments(look, title, segments, selected, Modifier.padding(top = 10.u, bottom = 4.u), look.raised, onSelect)
    })

const val SHEET_TAG = "agent_settings_sheet"
const val SHEET_CHOICE_TAG = "agent_sheet_choice_"
