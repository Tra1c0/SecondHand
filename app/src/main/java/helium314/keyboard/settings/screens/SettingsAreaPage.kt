// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import helium314.keyboard.latin.R
import helium314.keyboard.settings.SettingsDestination
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Stage 134: the page of an area, made from its plan ([SettingsPlan]): the bar with back and search, the hero, what stands
 * above the groups, then the groups, of which one is open at a time. [at] is a group or a row to open and show, given by
 * the search and by links from elsewhere.
 */
@Composable
fun AreaPlanScreen(area: SettingsArea, onNavigate: (String) -> Unit, onClickBack: () -> Unit, at: String? = null) {
    val context = LocalContext.current
    val version = rememberPrefVersion()
    val look = remember(version.intValue) { BlockSettingsLook.current(context) }
    val navigate = rememberUpdatedState(onNavigate)
    val scope = remember(context, look, version) { PlanScope(context, look, version) { navigate.value(it) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, scope) {
        // permissions, files and what other pages wrote can have changed while the page was away
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { scope.away = false; scope.changed() }
            if (event == Lifecycle.Event.ON_STOP) scope.away = true
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    AgentSettingsTheme(look) {
        CompositionLocalProvider(LocalPrefVersion provides version) { AreaPage(remember(area) { SettingsPlan.of(area) }, scope, at, onClickBack) }
    }
}

/** Where the parts of an open page are, for the scrolling along with a group. */
private class Places(groups: Int) {
    var content: LayoutCoordinates? = null
    val groups = arrayOfNulls<LayoutCoordinates>(groups)
    /** The row the page was opened at. */
    var row: LayoutCoordinates? = null

    /** Distance of [part] from the top of the scrolled content, px. */
    fun top(part: LayoutCoordinates?): Float? {
        val content = content?.takeIf { it.isAttached } ?: return null
        return content.localPositionOf(part?.takeIf { it.isAttached } ?: return null, Offset.Zero).y
    }
}

@Composable
private fun AreaPage(plan: AreaPlan, scope: PlanScope, at: String?, onClickBack: () -> Unit) {
    val look = scope.look
    val groups = plan.groups
    val target = remember(at) { plan.place(at) }
    var openGroup by rememberSaveable { mutableStateOf(target?.first?.id) }
    var seldomOpen by rememberSaveable { mutableStateOf(target?.second?.seldom == true) }
    var arrived by rememberSaveable { mutableStateOf(target == null) }
    var hit by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()
    val states = remember { groups.map { FoldState(it.id == openGroup) } }
    val places = remember { Places(groups.size) }
    val coroutines = rememberCoroutineScope()
    val motion = rememberBlockMotion()
    val near = with(LocalDensity.current) { NEAR_TOP.u.toPx() }

    fun toggle(index: Int) {
        val before = groups.indexOfFirst { it.id == openGroup }
        seldomOpen = false
        if (before == index) { openGroup = null; return }
        openGroup = groups[index].id
        // an open group above takes its rows away while this one grows: the page scrolls to where the head will be
        val above = if (before in 0 until index) states[before].bodyHeight * states[before].height.value else 0f
        val top = (places.top(places.groups[index]) ?: return) - above
        if (top - scroll.value !in 0f..near) coroutines.launch { scroll.glide(top, motion) }
    }

    LaunchedEffect(Unit) {
        if (arrived) return@LaunchedEffect
        val row = target?.second
        var top: Float? = null
        for (frame in 0 until ARRIVAL_FRAMES) {
            withFrameNanos { }
            top = places.top(if (row != null) places.row else places.groups[groups.indexOf(target?.first)])
            if (top != null) break
        }
        // a row stands in the upper third, its group stays readable above it
        scroll.scrollTo(((top ?: 0f) - if (row != null) scroll.viewportSize * 0.3f else 0f).toInt().coerceAtLeast(0))
        arrived = true
        if (row != null) {
            hit = row.id
            delay(HIT_MS)
            hit = null
        }
    }

    plan.around(scope)
    Column(Modifier.fillMaxSize().background(look.ground).windowInsetsPadding(WindowInsets.safeDrawing).testTag(AREA_TAG + plan.area.route)) {
        BlockBar(look, stringResource(R.string.agent_settings_title), onClickBack, onSearch = { scope.open(SettingsDestination.Search) },
            Modifier.padding(start = BlockSizes.MARGIN.u, end = BlockSizes.MARGIN.u, top = 14.u, bottom = 10.u))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
            Column(Modifier.onGloballyPositioned { places.content = it }.padding(horizontal = BlockSizes.MARGIN.u)) {
                BlockHero(look, plan.area)
                Spacer(Modifier.height(14.u))
                plan.head?.let { it.content(scope); Spacer(Modifier.height(14.u)) }
                groups.forEachIndexed { index, group ->
                    key(group.id) {
                        val open = openGroup == group.id
                        BlockGroup(
                            look, stringResource(group.title), group.summary(scope, group), group.icon, open, index == 0, index == groups.lastIndex,
                            states[index], states.getOrNull(index - 1), PLAN_GROUP_TAG + group.id, { toggle(index) },
                            Modifier.onGloballyPositioned { places.groups[index] = it },
                        ) { GroupRows(group, scope, states[index], open && seldomOpen, { seldomOpen = !seldomOpen }, hit, target?.second?.id) { places.row = it } }
                    }
                }
                Spacer(Modifier.height(PAGE_END.u))
            }
        }
    }
}

/** Scrolls to [to] on the curve and in the time of a group that opens, so that both move as one. */
private suspend fun ScrollState.glide(to: Float, motion: Boolean) {
    if (motion) {
        val from = value.toFloat()
        scroll { animate(0f, 1f, animationSpec = tween(FOLD_MS, easing = BlockCurves.EASE)) { f, _ -> scrollBy(from + (to - from) * f - value) } }
    } else withFrameNanos { }
    withFrameNanos { }
    scrollTo(to.toInt().coerceAtLeast(0))
}

/** The rows of an open group: the often used ones, then the button for the seldom used ones and those. */
@Composable
private fun GroupRows(group: PlanGroup, scope: PlanScope, state: FoldState, seldomOpen: Boolean, onSeldom: () -> Unit, hit: String?, target: String?,
                      onTarget: (LayoutCoordinates) -> Unit) {
    val rows = remember(group) { group.rows.filter { it.shown(scope.context) } }
    val (seldom, often) = rows.partition { it.seldom }
    val more = remember { FoldState(seldomOpen) }
    Column {
        PlanRows(often, scope, state, hit, target, onTarget)
        if (seldom.isNotEmpty()) BlockSeldom(scope.look, seldom.size, seldomOpen, more, PLAN_SELDOM_TAG + group.id, onSeldom) {
            PlanRows(seldom, scope, more, hit, target, onTarget)
        }
    }
}

@Composable
private fun PlanRows(rows: List<PlanRow>, scope: PlanScope, state: FoldState, hit: String?, target: String?, onTarget: (LayoutCoordinates) -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(ROWS_CORNER.u)), verticalArrangement = Arrangement.spacedBy(BlockSizes.JOINT.u)) {
        rows.forEachIndexed { n, row ->
            key(row.id) {
                Box(Modifier.risingRow(state, n).then(if (row.id == target) Modifier.onGloballyPositioned(onTarget) else Modifier)) { PlanRowContent(row, scope, hit == row.id) }
            }
        }
    }
}

@Composable
private fun PlanRowContent(row: PlanRow, scope: PlanScope, hit: Boolean) {
    val reason = row.needs(scope)?.let { stringResource(it) }
    CompositionLocalProvider(LocalRowPlace provides RowPlace(PLAN_ROW_TAG + row.id, row.about?.let { stringResource(it) }, reason, hit)) { row.content(scope, row) }
}

/** The name above a control at the top of a page, as "Schnell umschalten" on the start page. */
@Composable
internal fun HeadLabel(look: BlockSettingsLook, text: String) =
    Text(text, style = blockText(14f, 500), color = look.dim, modifier = Modifier.padding(start = 6.u, bottom = 8.u).semantics { heading() })

/** The bar of a page: the round back stone, the name of the page above, at the end the search stone (or [end]). */
@Composable
internal fun BlockBar(look: BlockSettingsLook, title: String, onBack: () -> Unit, onSearch: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BlockRoundButton(look, R.drawable.block_ic_back, stringResource(R.string.agent_settings_back), onBack, Modifier.testTag(BACK_TAG))
        Spacer(Modifier.width(8.u))
        Text(title, style = blockText(15f, 550, 100), color = look.ink, modifier = Modifier.weight(1f))
        BlockRoundButton(look, R.drawable.block_ic_search, stringResource(R.string.agent_settings_search), onSearch, Modifier.testTag(SEARCH_TAG))
    }
}

/** The bar of a page of tools: the same stones, with the name of the page. */
@Composable
internal fun BlockTitleBar(look: BlockSettingsLook, title: @Composable () -> Unit, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = BlockSizes.MARGIN.u, end = BlockSizes.MARGIN.u, top = 14.u, bottom = 10.u), verticalAlignment = Alignment.CenterVertically) {
        BlockRoundButton(look, R.drawable.block_ic_back, stringResource(R.string.agent_settings_back), onBack, Modifier.testTag(BACK_TAG))
        Spacer(Modifier.width(12.u))
        Box(Modifier.weight(1f).semantics { heading() }) { ProvideTextStyle(blockText(21f, 720, 108, lineHeight = 1.15f).copy(color = look.ink), title) }
        actions()
    }
}

/** A text field in the colours of the look: a stone without a line below it. */
@Composable
internal fun BlockSettingsLook.fieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = stone, unfocusedContainerColor = stone, disabledContainerColor = stone,
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
    focusedTextColor = ink, unfocusedTextColor = ink, cursorColor = lit, focusedPlaceholderColor = dim, unfocusedPlaceholderColor = dim,
)
internal val BlockSettingsLook.fieldShape: Shape get() = RoundedCornerShape(24.dp)

/** Everything the settings show in the look the keyboard has: the pages, those of HeliBoard too, and their dialogs. */
@Composable
internal fun BlockSettingsTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val version = rememberPrefVersion()
    AgentSettingsTheme(remember(version.intValue) { BlockSettingsLook.current(context) }, content)
}

/** A head this near below the bar stays where it is when its group opens. */
private const val NEAR_TOP = 72f
/** Space below the last group. */
private const val PAGE_END = 60f
/** So long is a row lit that the search jumped to, ms. */
private const val HIT_MS = 900L
private const val ARRIVAL_FRAMES = 30

const val PLAN_ROW_TAG = "setting_"
const val PLAN_GROUP_TAG = "setting_group_"
const val PLAN_SELDOM_TAG = "setting_seldom_"
