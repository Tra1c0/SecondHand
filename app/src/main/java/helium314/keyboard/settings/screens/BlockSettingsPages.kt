// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CompletableDeferred
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import kotlinx.coroutines.launch

/*
 * Stage 115c, part 4: the parts of the two settings pages in the Block look (see BlockSettingsKit). The kit's
 * SectionCard, SettingRow, BackHeader, AreaHero and ChoiceCards draw these while LocalBlockLook is set.
 */

// ---- Area pages ----

/** Round back stone with the name of the page above it. */
@Composable
internal fun BlockBackHeader(look: BlockSettingsLook, onBack: () -> Unit, label: String, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.agent_settings_back)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        BlockRoundButton(look, R.drawable.block_ic_back, description, onBack, Modifier.testTag(BACK_TAG))
        Spacer(Modifier.width(8.u))
        Text(label, style = blockText(15f, 500), color = look.dim)
    }
}

/** A round stone of 48 units with an icon (search, back), at least 48 dp to touch. */
@Composable
internal fun BlockRoundButton(look: BlockSettingsLook, @DrawableRes icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BlockStone(
        look, Corners(BlockSizes.PILL), modifier.size(maxOf(48.u, AgentSettingsTokens.MinTouch)), shine = false,
        action = { source -> Modifier.clickable(source, null, role = Role.Button, onClick = onClick).semantics { contentDescription = description } },
    ) { BlockIcon(icon, look.ink, 22f, Modifier.align(Alignment.Center)) }
}

/** The hero of an area page: the colour of its tile, title and subtitle at the bottom. */
@Composable
internal fun BlockHero(look: BlockSettingsLook, area: SettingsArea, modifier: Modifier = Modifier) {
    val (background, text) = look.tile(area)
    Column(
        modifier.fillMaxWidth().heightIn(min = 127.5f.u)
            // one stop for TalkBack: title (heading) and subtitle
            .semantics(mergeDescendants = true) { heading() }.testTag(HERO_TAG)
            .clip(RoundedCornerShape(BlockSizes.OUTER.u))
            .drawWithContent { drawRect(background); drawContent() }
            .padding(start = 20.u, end = 20.u, bottom = 22.u),
        verticalArrangement = Arrangement.spacedBy(9.u, Alignment.Bottom),
    ) {
        Text(stringResource(area.title), style = blockText(29f, 750, 112, spacing = -0.015f), color = text)
        Text(stringResource(area.subtitle), style = blockText(14f, 550, 92), color = text)
    }
}

/**
 * A section: a darker head stone with its title, then its rows as stones with joints between them. Only the four outer
 * corners of the section are round; the rows draw their inner corners.
 */
@Composable
internal fun BlockSection(look: BlockSettingsLook, title: String?, modifier: Modifier = Modifier, note: String? = null,
                          noteTag: String = "", content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(BlockSizes.OUTER.u)), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        if (title != null) Column(
            Modifier.fillMaxWidth().heightIn(min = 49.4f.u).clip(RoundedCornerShape(BlockSizes.INNER.u))
                .drawWithContent { drawRect(look.head); drawContent() }.padding(horizontal = 20.u, vertical = 10.u),
            verticalArrangement = Arrangement.spacedBy(3.u, Alignment.CenterVertically),
        ) {
            Text(title, style = blockText(19f, 750, 108), color = look.ink, modifier = Modifier.semantics { heading() })
            // below the title: a sentence beside it left the title no width (one letter per line)
            if (note != null) Text(note, style = blockText(13.5f, 500, 88), color = look.dim, modifier = Modifier.testTag(noteTag))
        }
        content()
    }
}

/** Icon, title and summary of a row: the icon 13 units from the start, the text 44. */
@Composable
private fun BlockRowText(look: BlockSettingsLook, @DrawableRes icon: Int?, iconColor: Color, title: String, summary: String?, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) BlockIcon(icon, iconColor, 20f) else Spacer(Modifier.width(20.u))
        Spacer(Modifier.width(11.u))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.u)) {
            Text(title, style = blockText(15.5f, 650, 96, lineHeight = 1.18f), color = look.ink)
            if (!summary.isNullOrEmpty()) Text(summary, style = blockText(12.8f, 470, 86, lineHeight = 1.17f), color = look.dim)
        }
    }
}

/** A row with a switch; the whole stone is the switch (Role.Switch). Rows not [enabled] are at 45 % and show [summary] as their reason. */
@Composable
internal fun BlockSwitchRow(
    look: BlockSettingsLook, @DrawableRes icon: Int?, title: String, summary: String?, checked: Boolean, enabled: Boolean,
    modifier: Modifier = Modifier, onChange: (Boolean) -> Unit,
) {
    BlockStone(
        look, Corners(BlockSizes.INNER), modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f), shine = false,
        action = { source -> Modifier.toggleable(checked, source, null, enabled, Role.Switch, onChange) },
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = maxOf(55.8f.u, AgentSettingsTokens.MinTouch))
            .padding(start = 13.u, end = 20.u, top = 10.u, bottom = 10.u), verticalAlignment = Alignment.CenterVertically) {
            BlockRowText(look, icon, ruleIconColor(checked, look), title, summary, Modifier.weight(1f))
            Spacer(Modifier.width(8.u))
            BlockSwitch(checked, look)
        }
    }
}

/** A row that opens something: icon, title, summary, then [value] and a caret. One button for TalkBack ("<title> öffnen"). */
@Composable
internal fun BlockLinkRow(
    look: BlockSettingsLook, @DrawableRes icon: Int?, title: String, summary: String?, value: String?, enabled: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val label = stringResource(R.string.agent_settings_open, title)
    BlockStone(
        look, Corners(BlockSizes.INNER), modifier.fillMaxWidth().alpha(if (enabled) 1f else DISABLED_ROW_ALPHA), shine = false,
        action = { source -> Modifier.clickable(source, null, enabled, onClickLabel = label, role = Role.Button, onClick = onClick) },
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = maxOf(55.8f.u, AgentSettingsTokens.MinTouch))
            .padding(start = 13.u, end = 16.u, top = 10.u, bottom = 10.u), verticalAlignment = Alignment.CenterVertically) {
            BlockRowText(look, icon, look.dim, title, summary, Modifier.weight(1f))
            Spacer(Modifier.width(8.u))
            if (!value.isNullOrEmpty()) {
                Text(value, style = blockText(14f, 600), color = look.dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 120.u))
                Spacer(Modifier.width(4.u))
            }
            BlockIcon(R.drawable.block_ic_forward, look.dim, 16f)
        }
    }
}

/** The light of the stones of one choice, kept across recompositions so the old choice can hand its light to the new one. */
@Stable
private class LevelLights(count: Int, selected: Int) {
    val lights = List(count) { StoneLight(it == selected, it == selected) }
}

/**
 * The levels of a choice (the autocorrect levels): a head stone, then one stone per choice with a radio. The chosen stone is
 * lit and round; choosing another one lights it from the finger while the light of the old one runs out toward it.
 * TalkBack: radio buttons in one group.
 */
@Composable
internal fun BlockLevels(
    look: BlockSettingsLook, title: String, choices: List<Choice>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier,
    note: String? = null,
    noteTag: String = "",
) {
    val state = remember(choices.size) { LevelLights(choices.size, selected) }
    BlockSection(look, title, modifier, note, noteTag) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
            choices.forEachIndexed { i, choice ->
                val light = state.lights[i]
                val chosen = i == selected
                BlockStone(
                    look, Corners(BlockSizes.INNER), Modifier.fillMaxWidth().alpha(if (choice.enabled) 1f else CHOICE_DISABLED_ALPHA)
                        .testTag(CHOICE_TAG + choice.tag),
                    light = light, lit = chosen, roundTo = BlockSizes.OUTER,
                    action = { source -> Modifier.selectable(chosen, source, null, choice.enabled, Role.RadioButton) {
                        if (selected in state.lights.indices && selected != i) {
                            // the old light runs out toward the new choice: from the middle of the edge that faces it
                            val old = state.lights[selected]
                            old.origin = Offset(old.size.width / 2f, if (i > selected) old.size.height else 0f)
                        }
                        onSelect(i)
                    } },
                ) { text ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.u, vertical = 22.u), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.u)) {
                            Text(choice.label, style = blockText(19f, 700), color = text)
                            Text(choice.hint, style = blockText(13.5f, 500, 88),
                                color = when { light.pressed -> text; chosen -> look.hintOnLit; else -> look.dim })
                        }
                        Spacer(Modifier.width(12.u))
                        BlockRadio(chosen, look)
                    }
                }
            }
        }
    }
}

// ---- Start page ----

/** Title of the start page with the round search stone. */
@Composable
internal fun BlockStartTitle(look: BlockSettingsLook, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.agent_settings_title), style = blockText(31f, 750, 118, spacing = -0.01f), color = look.ink,
            modifier = Modifier.weight(1f).padding(start = 4.u).semantics { heading() })
        BlockRoundButton(look, R.drawable.block_ic_search, stringResource(R.string.agent_settings_search), onSearch,
            Modifier.padding(end = 4.u).testTag(SEARCH_TAG))
    }
}

/**
 * The look card as three stones: the small keyboard, the name of the look and "Ändern". [onChange] gets the centre of
 * "Ändern" in the root and a third of its width, where the colour change starts.
 */
@Composable
internal fun BlockLookCard(look: BlockSettingsLook, design: String, light: String, onChange: (Offset, Float) -> Unit) {
    var change by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Column(Modifier.fillMaxWidth().testTag(LOOK_TAG), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        Canvas(Modifier.fillMaxWidth().height(164.u).clip(Corners(28f, 28f, 6f, 6f).shape())) {
            drawRect(look.head)
            miniKeyboard(look)
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
            Column(
                Modifier.weight(1f).heightIn(min = 71.8f.u).clip(Corners(6f, 6f, 6f, 28f).shape())
                    .drawWithContent { drawRect(look.stone); drawContent() }.padding(start = 18.u, end = 12.u, top = 10.u, bottom = 10.u),
                verticalArrangement = Arrangement.spacedBy(2.u, Alignment.CenterVertically),
            ) {
                Text(stringResource(R.string.agent_settings_your_look), style = blockText(13f, 500), color = look.dim)
                // "Ändern" changes the look in place: TalkBack reads the new name
                Text(stringResource(R.string.agent_settings_look_value, design, light), style = blockText(17f, 650), color = look.ink,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag(LOOK_NAME_TAG))
            }
            BlockStone(
                look, Corners(6f, 6f, 28f, 6f),
                Modifier.widthIn(min = maxOf(98.8f.u, AgentSettingsTokens.MinTouch)).fillMaxHeight()
                    .onGloballyPositioned { change = it }.testTag(LOOK_CHANGE_TAG),
                color = look.lit, shine = false, roundTo = BlockSizes.PILL,
                action = { source -> Modifier.clickable(source, null, role = Role.Button) {
                    val bounds = change?.takeIf { it.isAttached }?.boundsInRoot()
                    onChange(bounds?.center ?: Offset.Unspecified, (bounds?.width ?: 0f) / 3f)
                } },
            ) {
                Text(stringResource(R.string.agent_settings_change), style = blockText(15f, 700), color = look.onLit,
                    textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.u))
            }
        }
    }
}

/**
 * The small keyboard of the look card: five rows (digits, three letter rows, the bottom row) as stones with joints of 2
 * units; the outer corners of the plate are round, Enter is lit. Drawn in the 358 × 164 box of the design and stretched
 * to the card's width.
 */
private fun DrawScope.miniKeyboard(look: BlockSettingsLook) {
    val sx = size.width / 358f
    val sy = size.height / 164f
    val left = 27.5f; val top = 23.5f; val width = 301f; val height = 116.2f; val joint = 2f
    // weight and kind of every key: 0 letter, 1 function key, 2 Enter
    val rows = listOf(
        List(10) { 1f to 1 },
        List(11) { 1f to 0 },
        List(11) { 1f to 0 },
        listOf(1.5f to 1) + List(7) { 1f to 0 } + listOf(1.5f to 1),
        listOf(1.5f to 1, 1f to 1, 1f to 0, 4.5f to 0, 1f to 1, 1.5f to 2),
    )
    val rowHeight = (height - joint * (rows.size - 1)) / rows.size
    val rtl = layoutDirection == androidx.compose.ui.unit.LayoutDirection.Rtl
    rows.forEachIndexed { r, keys ->
        val total = keys.sumOf { it.first.toDouble() }.toFloat()
        val room = width - joint * (keys.size - 1)
        var x = left
        val y = top + r * (rowHeight + joint)
        keys.forEachIndexed { i, (weight, kind) ->
            val w = room * weight / total
            fun corner(round: Boolean) = CornerRadius((if (kind == 2) 14f else if (round) 13f else 3f) * sx, (if (kind == 2) 14f else if (round) 13f else 3f) * sy)
            val first = i == 0
            val last = i == keys.size - 1
            val topRow = r == 0
            val bottomRow = r == rows.size - 1
            val drawnLeft = if (rtl) left + width - (x - left) - w else x
            val rect = Rect(drawnLeft * sx, y * sy, (drawnLeft + w) * sx, (y + rowHeight) * sy)
            val (tl, tr, br, bl) = listOf(topRow && first, topRow && last, false, bottomRow && first).let {
                if (rtl) listOf(it[1], it[0], it[3], it[2]) else it
            }
            val path = Path().apply {
                addRoundRect(RoundRect(rect, corner(tl), corner(tr), corner(br), corner(bl)))
            }
            drawPath(path, when (kind) { 2 -> look.lit; 1 -> look.miniFunction; else -> look.miniLetter })
            x += w + joint
        }
    }
}

/** A chip of the quick toggles: on, it is lit and round; [corners] join it to its neighbours while off. */
@Composable
internal fun BlockChip(look: BlockSettingsLook, item: ChipItem, corners: Corners) {
    BlockStone(
        look, corners, Modifier.heightIn(min = maxOf(48.u, AgentSettingsTokens.MinTouch)).widthIn(min = AgentSettingsTokens.MinTouch).testTag(CHIP_TAG + item.tag),
        lit = item.checked, roundTo = BlockSizes.PILL,
        action = { source -> Modifier.toggleable(item.checked, source, null, role = Role.Switch, onValueChange = item.onToggle) },
    ) { text ->
        Text(item.label, style = blockText(14.5f, 600, 92), color = text, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 15.u, vertical = 8.u))
    }
}

/** The quick toggles: the first three joined into one bar, the others free pills below. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BlockChips(look: BlockSettingsLook, items: List<ChipItem>) {
    val joined = items.take(3)
    Column(verticalArrangement = Arrangement.spacedBy(8.u)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u), verticalArrangement = Arrangement.spacedBy(8.u)) {
            joined.forEachIndexed { i, item ->
                val start = if (i == 0) BlockSizes.PILL else BlockSizes.INNER
                val end = if (i == joined.size - 1) BlockSizes.PILL else BlockSizes.INNER
                BlockChip(look, item, Corners(start, end, end, start))
            }
        }
        if (items.size > 3) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.u), verticalArrangement = Arrangement.spacedBy(8.u)) {
            items.drop(3).forEach { BlockChip(look, it, Corners(BlockSizes.PILL)) }
        }
    }
}

/** The area tiles as one plate: joints of 2.2 units, round only at the plate's four outer corners. */
@Composable
internal fun BlockAreaPlate(look: BlockSettingsLook, rows: List<List<SettingsArea>>, onNavigate: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        rows.forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
                row.forEachIndexed { c, area ->
                    val corners = Corners.inPlate(r, 0, rows.size, 1).let { plate ->
                        // a half tile is round only on its own side of the plate
                        if (row.size == 1) plate else Corners(
                            if (c == 0) plate.topStart else BlockSizes.INNER, if (c == row.size - 1) plate.topEnd else BlockSizes.INNER,
                            if (c == row.size - 1) plate.bottomEnd else BlockSizes.INNER, if (c == 0) plate.bottomStart else BlockSizes.INNER,
                        )
                    }
                    BlockTile(look, area, corners, column = c, lastRow = r == rows.size - 1, onClick = { onNavigate(area.route) },
                        modifier = Modifier.weight(1f).fillMaxSize())
                }
            }
        }
    }
}

/** One area tile: its colour, its glyph, title and subtitle at the bottom. Pressed, its corners round. */
@Composable
private fun BlockTile(look: BlockSettingsLook, area: SettingsArea, corners: Corners, column: Int, lastRow: Boolean, onClick: () -> Unit,
                      modifier: Modifier) {
    val (background, text) = look.tile(area)
    val minHeight = when { !area.wide -> 157.8f; area == SettingsArea.AI -> 117.8f; else -> 113.9f }
    BlockStone(
        look, corners, modifier.heightIn(min = minHeight.u).testTag(TILE_TAG + area.route), color = background, ink = text, onLight = text,
        shine = false, roundTo = BlockSizes.OUTER,
        action = { source -> Modifier.clickable(source, null, role = Role.Button, onClick = onClick) },
    ) {
        val start = (16f + if (column > 0) 3.9f else 0f).u
        val bottom = (15f + if (lastRow) 0f else 3.9f).u
        if (area.wide) {
            // side by side, so that large text never runs under the glyph
            Row(Modifier.fillMaxWidth().heightIn(min = minHeight.u), verticalAlignment = Alignment.CenterVertically) {
                TileText(area, text, Modifier.weight(1f).align(Alignment.Bottom).padding(start = start, end = 12.u, bottom = bottom, top = 12.u))
                TileGlyph(area, text, Modifier.padding(end = 18.u))
            }
        } else {
            TileGlyph(area, text, Modifier.align(Alignment.TopEnd).padding(top = 15.u, end = 16.u))
            TileText(area, text, Modifier.align(Alignment.BottomStart).padding(start = start, end = 10.u, bottom = bottom, top = 60.u))
        }
    }
}

@Composable
private fun TileText(area: SettingsArea, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.u)) {
        Text(stringResource(area.title), style = blockText(20f, 750, 108, lineHeight = 1.12f, spacing = -0.005f), color = color)
        Text(stringResource(area.tileSubtitle), style = blockText(13.5f, 550, 92, lineHeight = 1.28f), color = color)
    }
}

private val WAVE by lazy { PathParser().parsePathString("M8 44C22 4 40 4 44 30s22 26 38-14").toPath() }

/** The glyph of a tile: a letter, the wave of the gestures, the bars of the AI, the database of the system. Decorative. */
@Composable
private fun TileGlyph(area: SettingsArea, color: Color, modifier: Modifier) {
    val wide = area.wide
    val letters = when (area) {
        SettingsArea.LOOK -> "Aa"; SettingsArea.TYPING -> "ä"; SettingsArea.KEYS -> "ñ"; SettingsArea.BAR -> "@"; else -> null
    }
    val glyphColor = color.copy(alpha = color.alpha * 0.9f)
    when {
        letters != null -> Text(letters, style = blockText(if (wide) 62f else 38f, 800, 125, lineHeight = 1f), color = glyphColor,
            modifier = modifier.clearAndSetSemantics { })
        area == SettingsArea.SYSTEM -> BlockIcon(R.drawable.block_ic_database, glyphColor, 62f, modifier)
        area == SettingsArea.GESTURES -> Canvas(modifier.size(57.u, 38.u)) {
            val k = size.width / 90f
            withScale(k) { drawPath(WAVE, glyphColor, style = Stroke(10f, cap = StrokeCap.Round)) }
        }
        else -> Canvas(modifier.size(78.u, 52.u)) { // AI: six bars of a level meter
            val k = size.width / 90f
            listOf(14f, 34f, 54f, 26f, 44f, 18f).forEachIndexed { i, h ->
                drawRoundRect(glyphColor, Offset((2f + 15f * i) * k, (30f - h / 2f) * k), Size(9f * k, h * k), CornerRadius(4.5f * k))
            }
        }
    }
}

private inline fun DrawScope.withScale(k: Float, crossinline block: DrawScope.() -> Unit) = scale(k, k, pivot = Offset.Zero) { block() }

/** A footer pill as a round stone. */
@Composable
internal fun BlockFooterPill(look: BlockSettingsLook, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BlockStone(
        look, Corners(BlockSizes.PILL), modifier.heightIn(min = AgentSettingsTokens.MinTouch).widthIn(min = AgentSettingsTokens.MinTouch),
        roundTo = BlockSizes.PILL, action = { source -> Modifier.clickable(source, null, role = Role.Button, onClick = onClick) },
    ) { ink ->
        Text(text, style = blockText(13.5f, 550, 92), color = ink, modifier = Modifier.align(Alignment.Center).padding(horizontal = 14.u))
    }
}

// ---- The colour change ----

/** Duration of the colour change of "Ändern", ms. */
internal const val RECOLOUR_MS = 520

/**
 * The colour change of the start page: the page in the new look grows in a circle from "Ändern" over a picture of the old
 * one, which does not react meanwhile. Without animations, or if no picture comes, the new look shows at once.
 */
@Stable
internal class Recolour {
    var host: LayoutCoordinates? = null
    /** Asks the host for a picture of the page at its next frame. */
    var request by mutableStateOf<CompletableDeferred<ImageBitmap?>?>(null)
    /** The old page while the circle grows; null otherwise. */
    var picture by mutableStateOf<ImageBitmap?>(null)
    /** In the page, px. */
    var centre = Offset.Zero
    var from = 0f
    var to = 0f
    val progress = Animatable(0f)
    var running by mutableStateOf(false)
}

@Composable
internal fun rememberRecolour() = remember { Recolour() }

/** Draws the page and, while [recolour] runs, the picture of the old page outside the growing circle; swallows touches meanwhile. */
internal fun Modifier.recolourHost(recolour: Recolour): Modifier = this
    .onGloballyPositioned { recolour.host = it }
    .pointerInput(recolour) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (recolour.running) event.changes.forEach { it.consume() }
            }
        }
    }
    .drawWithContent {
        recolour.request?.takeUnless { it.isCompleted }?.let { request ->
            // drawn once more, in software, into a bitmap: the stones inside as they are now, not as their layers become
            request.complete(runCatching {
                val image = ImageBitmap(size.width.roundToInt(), size.height.roundToInt())
                draw(this, layoutDirection, Canvas(image), size) { this@drawWithContent.drawContent() }
                image
            }.getOrNull())
        }
        drawContent()
        val picture = recolour.picture ?: return@drawWithContent
        val radius = recolour.from + (recolour.to - recolour.from) * recolour.progress.value
        val circle = Path().apply { addOval(Rect(recolour.centre, radius)) }
        clipPath(circle, ClipOp.Difference) { drawImage(picture) }
    }

/** Starts the colour change at [centreInRoot] with [startRadius]; [change] switches the look. */
@Composable
internal fun rememberRecolourStarter(recolour: Recolour, motion: Boolean): (Offset, Float, () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    return remember(recolour, motion) {
        { centreInRoot, startRadius, change ->
            val host = recolour.host?.takeIf { it.isAttached }
            if (!motion || host == null || !centreInRoot.isValidOffset() || recolour.running) change()
            else {
                recolour.running = true
                scope.launch {
                    try {
                        val request = CompletableDeferred<ImageBitmap?>()
                        recolour.request = request
                        val picture = withTimeoutOrNull(PICTURE_WAIT_MS) { request.await() }
                        recolour.request = null
                        if (picture == null || !host.isAttached) {
                            change()
                            return@launch
                        }
                        val centre = centreInRoot - host.positionInRoot()
                        recolour.centre = centre
                        recolour.from = startRadius
                        recolour.to = farthest(centre, Size(host.size.width.toFloat(), host.size.height.toFloat()))
                        recolour.progress.snapTo(0f)
                        recolour.picture = picture
                        change()
                        recolour.progress.animateTo(1f, tween(RECOLOUR_MS, easing = BlockCurves.RECOLOUR))
                    } finally {
                        recolour.request = null
                        recolour.picture = null
                        recolour.running = false
                    }
                }
            }
        }
    }
}

/** How long the change waits for the picture of the old page before it shows the new look at once. */
private const val PICTURE_WAIT_MS = 250L

private fun Offset.isValidOffset() = this != Offset.Unspecified && x.isFinite() && y.isFinite()
