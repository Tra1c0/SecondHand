// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.SharedPreferences
import android.os.Vibrator
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import helium314.keyboard.agent.AgentPreferences
import helium314.keyboard.agent.CursorTrackText
import helium314.keyboard.agent.CursorTrackVerdict
import helium314.keyboard.agent.SpaceAction
import helium314.keyboard.agent.SpaceGesture
import helium314.keyboard.agent.SpaceGestures
import helium314.keyboard.agent.SwipeRailControl
import helium314.keyboard.agent.SymbolDrawing
import helium314.keyboard.agent.TouchModel
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.dialogs.ConfirmationDialog

/* Stage 134: "Gesten & Gefühl". */

private fun PlanScope.trackpad() = read { CursorTrackVerdict.trackpadOn(it) }
/** Whether a swipe on the space bar is the rail (stage 133); its actions then stand in the fan of a hold. */
private fun PlanScope.rail() = trackpad() && CursorTrackVerdict.rail(context)
private fun PlanScope.swipeRuns(action: SpaceAction) = !rail() && read { SpaceGestures.read(it) }.let { all -> SpaceGesture.entries.any { it.isSwipe && all[it] == action } }

private val needsTrackpad: PlanScope.() -> Int? = { if (trackpad()) null else R.string.plan_needs_rail }
private val needsTouchpad: PlanScope.() -> Int? = { if (swipeRuns(SpaceAction.TOUCHPAD_MODE)) null else R.string.plan_needs_touchpad }
/** Gesture typing runs only while drawn symbols are off (stage 31). */
private val needsWriting: PlanScope.() -> Int? = { if (read(::swipeChoice) == SWIPE_WRITES) null else R.string.plan_needs_writing }
private val needsFloatingWord: PlanScope.() -> Int? = {
    needsWriting() ?: if (on(Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, Defaults.PREF_GESTURE_FLOATING_PREVIEW_TEXT)) null else R.string.plan_needs_floating_word
}
private val needsVibration: PlanScope.() -> Int? = { if (on(Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON)) null else R.string.plan_needs_vibration }

private val hasGestureLib: (Context) -> Boolean = { JniUtils.sHaveGestureLib }
private val hasVibrator: (Context) -> Boolean = { ContextCompat.getSystemService(it, Vibrator::class.java)?.hasVibrator() == true } // ContextCompat: also on API 21/22

/** A switch of the gesture typing: registered only with its library, used only while it is chosen. */
private fun writingRow(key: String, @StringRes title: Int, default: Boolean, @StringRes about: Int? = null, seldom: Boolean = true, needs: PlanScope.() -> Int? = needsWriting) =
    settingRow(key, title, about, seldom, default, shown = hasGestureLib, needs = needs)

internal val gesturesPlan by lazy { AreaPlan(SettingsArea.GESTURES, listOf(
    PlanGroup("space", R.string.plan_gestures_space, R.drawable.block_ic_hand_swipe, listOf(
        PlanRow(AgentPreferences.CURSOR_TRACKPAD, R.string.plan_rail, R.string.plan_rail_about, old = listOf(R.string.agent_gestures_trackpad), isOn = { trackpad() }) { RailRow(it) },
        PlanRow(SPACE_FAN, R.string.plan_fan, covers = SpaceGesture.entries.filter { it != SpaceGesture.DOUBLE_TAP }.map { it.key },
            old = SpaceGesture.entries.filter { it != SpaceGesture.DOUBLE_TAP }.map { it.titleResource() } + R.string.agent_gestures_space) { FanRow(it) },
        PlanRow(SpaceGesture.DOUBLE_TAP.key, R.string.plan_double_tap, R.string.plan_double_tap_about, old = listOf(R.string.agent_space_double_tap)) { DoubleTapRow(it) },
        PlanRow(Settings.PREF_DELETE_SWIPE, R.string.plan_delete_swipe, isOn = { on(Settings.PREF_DELETE_SWIPE, Defaults.PREF_DELETE_SWIPE) }) {
            Registered(it.id, it.title, if (rail()) R.string.plan_delete_swipe_about else null) // the steps are part of the rail
        },
        sliderRow(AgentPreferences.CURSOR_MAGNETISM, R.string.plan_magnetism, AgentPreferences.CURSOR_MAGNETISM_DEFAULT, 0..100, 5, R.string.plan_magnetism_about,
            old = listOf(R.string.agent_gestures_magnetism), needs = needsTrackpad) { stringResource(R.string.plan_percent, it) },
        switchRow(AgentPreferences.SWIPE_WORDS, R.string.agent_rail_words_setting, true, R.string.plan_rail_words_about, seldom = true,
            needs = { if (rail()) null else R.string.plan_needs_rail }),
        settingRow(Settings.PREF_TOUCHPAD_SENSITIVITY, R.string.plan_touchpad_speed, seldom = true, needs = needsTouchpad),
        settingRow(Settings.PREF_TOUCHPAD_EDGE_SCROLL, R.string.plan_touchpad_edge, seldom = true, default = Defaults.PREF_TOUCHPAD_EDGE_SCROLL, needs = needsTouchpad),
        settingRow(Settings.PREF_LANGUAGE_SWIPE_DISTANCE, R.string.plan_language_distance, seldom = true,
            needs = { if (swipeRuns(SpaceAction.SWITCH_LANGUAGE)) null else R.string.plan_needs_language_swipe }),
    )) {
        val fan = SwipeRailControl.hasFan(read { SpaceGestures.read(it) })
        stringResource(if (!rail()) R.string.plan_rail_none else if (fan) R.string.plan_rail_and_fan else R.string.plan_rail_only)
    },
    PlanGroup("letters", R.string.plan_gestures_letters, R.drawable.block_ic_scribble, listOf(
        PlanRow(AgentPreferences.SYMBOL_DRAWING, R.string.plan_letters_swipe, covers = listOf(Settings.PREF_GESTURE_INPUT),
            old = listOf(R.string.agent_gestures_swipe_title, R.string.agent_gestures_choice_gesture)) { LettersRow(it) },
        pageRow(SettingsDestination.AgentSymbols, R.string.plan_own_symbols, R.string.agent_gestures_own_summary, id = AGENT_SYMBOLS_ENTRY) {
            read { runCatching { SymbolDrawing.ownSymbols(context).size }.getOrDefault(0) }.toString()
        },
        pageRow(SettingsDestination.AgentSymbols, R.string.plan_symbols_calibrate, R.string.agent_gestures_calibrate_summary, id = "symbol_calibration"),
        switchRow(AgentPreferences.SYMBOL_LEARNING, R.string.plan_symbols_learn, false, R.string.plan_symbols_learn_about),
        writingRow(Settings.PREF_GESTURE_PREVIEW_TRAIL, R.string.plan_trail, Defaults.PREF_GESTURE_PREVIEW_TRAIL, R.string.plan_while_writing, seldom = false),
        writingRow(Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, R.string.plan_floating_word, Defaults.PREF_GESTURE_FLOATING_PREVIEW_TEXT, R.string.plan_while_writing),
        writingRow(Settings.PREF_GESTURE_FLOATING_PREVIEW_DYNAMIC, R.string.plan_floating_word_moves, Defaults.PREF_GESTURE_FLOATING_PREVIEW_DYNAMIC, needs = needsFloatingWord),
        writingRow(Settings.PREF_GESTURE_SPACE_AWARE, R.string.plan_space_splits, Defaults.PREF_GESTURE_SPACE_AWARE, R.string.plan_space_splits_about),
        writingRow(Settings.PREF_AUTOSPACE_BEFORE_GESTURE_TYPING, R.string.plan_space_before_swiped, Defaults.PREF_AUTOSPACE_BEFORE_GESTURE_TYPING),
        writingRow(Settings.PREF_AUTOSPACE_AFTER_GESTURE_TYPING, R.string.plan_space_after_swiped, Defaults.PREF_AUTOSPACE_AFTER_GESTURE_TYPING),
        // the line of a drawing fades like the trail of the gesture typing, so this one is there without its library too
        sliderRow(Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION, R.string.plan_trail_time, Defaults.PREF_GESTURE_TRAIL_FADEOUT_DURATION, 100..1900, 10, seldom = true,
            reload = true, needs = {
                when (read(::swipeChoice)) {
                    SWIPE_DRAWS -> null
                    SWIPE_WRITES -> if (on(Settings.PREF_GESTURE_PREVIEW_TRAIL, Defaults.PREF_GESTURE_PREVIEW_TRAIL)
                        || on(Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, Defaults.PREF_GESTURE_FLOATING_PREVIEW_TEXT)) null else R.string.plan_needs_trail
                    else -> R.string.plan_needs_letters
                }
            }) { stringResource(R.string.abbreviation_unit_milliseconds, (it + 100).toString()) },
        settingRow(Settings.PREF_GESTURE_FAST_TYPING_COOLDOWN, R.string.plan_swipe_pause, R.string.plan_swipe_pause_about, seldom = true, shown = hasGestureLib, needs = needsWriting),
    )) { stringResource(lettersNames[read(::swipeChoice)]) },
    PlanGroup("feel", R.string.plan_gestures_feel, R.drawable.block_ic_vibrate, listOf(
        settingRow(Settings.PREF_VIBRATE_ON, R.string.plan_vibration, default = Defaults.PREF_VIBRATE_ON, shown = hasVibrator),
        settingRow(Settings.PREF_VIBRATION_DURATION_SETTINGS, R.string.plan_vibration_strength, shown = hasVibrator, needs = needsVibration),
        settingRow(Settings.PREF_SOUND_ON, R.string.plan_sound, default = Defaults.PREF_SOUND_ON),
        settingRow(Settings.PREF_KEYPRESS_SOUND_VOLUME, R.string.plan_volume, needs = { if (on(Settings.PREF_SOUND_ON, Defaults.PREF_SOUND_ON)) null else R.string.plan_needs_sound }),
        settingRow(Settings.PREF_VIBRATE_IN_DND_MODE, R.string.plan_vibrate_dnd, seldom = true, default = Defaults.PREF_VIBRATE_IN_DND_MODE, shown = hasVibrator, needs = needsVibration),
    )) {
        val vibrates = on(Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON) && hasVibrator(context)
        val sounds = on(Settings.PREF_SOUND_ON, Defaults.PREF_SOUND_ON)
        stringResource(if (vibrates && sounds) R.string.plan_gestures_feel else if (vibrates) R.string.plan_vibration else if (sounds) R.string.plan_sound else R.string.plan_off)
    },
    PlanGroup("zones", R.string.plan_gestures_zones, R.drawable.block_ic_crosshair, listOf(
        PlanRow(AgentPreferences.ADAPT_TOUCH, R.string.plan_zones_adapt, R.string.plan_zones_adapt_about, old = listOf(R.string.agent_gestures_adapt),
            isOn = { on(AgentPreferences.ADAPT_TOUCH, false) }) { row ->
            BlockSwitchRow(look, null, stringResource(row.title), null, row.isOn!!(), true) {
                put(row.id, it)
                TouchModel.enabled = it
                // stage 50: the scenes work only together with this switch
                TouchModel.dynamic = it && prefs.getBoolean(AgentPreferences.ADAPT_TOUCH_DYNAMIC, false)
            }
        },
        PlanRow("touch_calibration", R.string.plan_zones_calibrate, R.string.plan_zones_calibrate_about, old = listOf(R.string.agent_gestures_touch_calibrate)) { CalibrateRow(it) },
        switchRow(AgentPreferences.ADAPT_TOUCH_DYNAMIC, R.string.plan_zones_dynamic, false, R.string.plan_zones_dynamic_about, seldom = true,
            old = listOf(R.string.agent_touch_dynamic),
            needs = { if (on(AgentPreferences.ADAPT_TOUCH, false)) null else R.string.plan_needs_zones }) {
            TouchModel.dynamic = it && prefs.getBoolean(AgentPreferences.ADAPT_TOUCH, false)
        },
        PlanRow("touch_reset", R.string.plan_zones_reset, seldom = true, old = listOf(R.string.agent_touch_reset)) { ResetZonesRow(it) },
    )) { stringResource(if (on(AgentPreferences.ADAPT_TOUCH, false)) R.string.plan_zones_on else R.string.plan_zones_off) },
)) }

private const val SPACE_FAN = "space_fan"

// ---- Space bar and delete key ----

/** The rail of stage 133. Where it cannot work now the row says why, by the rules the keyboard itself follows (stage 87b). */
@Composable
private fun PlanScope.RailRow(row: PlanRow) {
    val on = row.isOn!!()
    val space = read { CursorTrackVerdict.space(it, CursorTrackVerdict.rail(context)) }
    val status = when {
        !on -> null
        !space.active -> CursorTrackText.spaceLine(context, space)
        !rail() -> stringResource(R.string.agent_gestures_trackpad_summary)
        else -> null
    }
    BlockSwitchRow(look, null, stringResource(row.title), status, on, true) { put(row.id, it) }
}

/** The fan as it stands above the space bar (stage 133): a tap on a place chooses its action. Without the rail the same five are the ways of a swipe. */
@Composable
private fun PlanScope.FanRow(row: PlanRow) {
    val rail = rail()
    val gestures = read { SpaceGestures.read(it) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val caption = when {
        !rail -> R.string.agent_gestures_space_caption
        !gestures.hasSwipe() -> R.string.agent_rail_caption_off
        SwipeRailControl.hasFan(gestures) -> R.string.agent_rail_caption
        else -> R.string.agent_rail_caption_hold
    }
    BlockRow(look, stringResource(if (rail) row.title else R.string.plan_space_ways), stringResource(caption), below = { _ ->
        BoxWithConstraints(Modifier.padding(top = 10.u, bottom = 4.u).fillMaxWidth().height(FAN_HEIGHT.u).clip(RoundedCornerShape(22.u)).background(look.ground).testTag(FAN_TAG)) {
            val width = maxWidth
            val stone = minOf(82.u, width * 0.22f) // on a narrow phone the places of the fan would touch
            if (rail) Box(Modifier.offset(width / 2 - 32.u, (FAN_HEIGHT * 0.8f - 19f).u).size(64.u, 38.u).background(look.lit, RoundedCornerShape(19.u)))
            (if (rail) FAN_PLACES else SWIPE_PLACES).forEach { (gesture, place) ->
                FanStone(look, gesture, gestures[gesture], rail, Modifier.offset(width * place.first - stone / 2, (FAN_HEIGHT * place.second - 27f).u).width(stone)) { editing = gesture.name }
            }
        }
    })
    editing?.let { name ->
        val gesture = SpaceGesture.valueOf(name)
        BlockChoiceSheet(look, stringResource(gesture.placeName(rail)), SpaceGestures.choices(gesture).map { stringResource(it.labelResource()) to it }, gestures[gesture], { editing = null },
            onDefault = { SpaceGestures.write(prefs, gesture, null) }) { SpaceGestures.write(prefs, gesture, it) }
    }
}

/** One place of the fan: a raised stone with its action, or the empty place with its name. */
@Composable
private fun FanStone(look: BlockSettingsLook, gesture: SpaceGesture, action: SpaceAction, rail: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val place = stringResource(gesture.placeName(rail))
    // moving the cursor needs no stone on the rail: swiping does that
    val filled = if (rail) SwipeRailControl.hasStone(action) else action != SpaceAction.NONE
    val name = stringResource(if (action == SpaceAction.MOVE_CURSOR || action == SpaceAction.TOUCHPAD_MODE) action.labelResource() else SwipeRailControl.label(action))
    val said = place + ": " + stringResource(action.labelResource())
    BlockStone(
        look, Corners(19f), modifier.height(54.u).then(if (filled) Modifier else Modifier.border(2.u, look.stone, RoundedCornerShape(19.u)))
            .semantics { contentDescription = said }.testTag(FAN_PLACE_TAG + gesture.name),
        color = if (filled) look.raised else look.ground, roundTo = 27f,
        action = { Modifier.clickable(it, null, role = Role.Button, onClick = onClick) },
    ) { ink ->
        Text(if (filled) name else stringResource(R.string.plan_fan_free, place), style = blockText(12.5f, 600, 94, lineHeight = 1.15f), color = if (filled) ink else look.dim,
            textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.Center).padding(horizontal = 5.u))
    }
}

/** Where the places of the fan stand in the field, in parts of its width and height (the angles of [SwipeRailControl.angle], drawn a little flatter). */
private val FAN_PLACES = listOf(
    SpaceGesture.SWIPE_LEFT to (0.13f to 0.72f), SpaceGesture.SWIPE_DOWN to (0.27f to 0.28f), SpaceGesture.SWIPE_UP to (0.5f to 0.18f),
    SpaceGesture.HOLD to (0.73f to 0.28f), SpaceGesture.SWIPE_RIGHT to (0.87f to 0.72f),
)
private val SWIPE_PLACES = listOf(
    SpaceGesture.SWIPE_LEFT to (0.15f to 0.5f), SpaceGesture.SWIPE_UP to (0.5f to 0.17f), SpaceGesture.HOLD to (0.5f to 0.5f),
    SpaceGesture.SWIPE_DOWN to (0.5f to 0.83f), SpaceGesture.SWIPE_RIGHT to (0.85f to 0.5f),
)
private const val FAN_HEIGHT = 176f

private fun SpaceGesture.placeName(rail: Boolean) = when (this) {
    SpaceGesture.SWIPE_LEFT -> if (rail) R.string.plan_fan_left else R.string.agent_gestures_key_left
    SpaceGesture.SWIPE_DOWN -> if (rail) R.string.plan_fan_down else R.string.agent_gestures_key_down
    SpaceGesture.SWIPE_UP -> if (rail) R.string.plan_fan_up else R.string.agent_gestures_key_up
    SpaceGesture.HOLD -> if (rail) R.string.plan_fan_hold else R.string.agent_gestures_key_hold
    SpaceGesture.SWIPE_RIGHT -> if (rail) R.string.plan_fan_right else R.string.agent_gestures_key_right
    SpaceGesture.DOUBLE_TAP -> R.string.plan_double_tap
}

/** Without an action of its own the second tap writes "period + space" when that is on. */
@Composable
private fun PlanScope.DoubleTapRow(row: PlanRow) {
    val gesture = SpaceGesture.DOUBLE_TAP
    val period = on(Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD, Defaults.PREF_KEY_USE_DOUBLE_SPACE_PERIOD)
    val choices = SpaceGestures.choices(gesture).map { action ->
        (if (action == SpaceAction.NONE && period) stringResource(R.string.plan_double_tap_period) else stringResource(action.labelResource())) to action
    }
    BlockChoiceRow(look, stringResource(row.title), null, choices, read { SpaceGestures.resolve(it, gesture) }) { SpaceGestures.write(prefs, gesture, it) }
}

// ---- Swiping over the letters ----

private val lettersNames = listOf(R.string.plan_letters_nothing, R.string.plan_letters_draw, R.string.plan_letters_write)
private const val SWIPE_DRAWS = 1
private const val SWIPE_WRITES = 2

/** Nothing, drawn symbols or gesture typing, on the two existing switches; gesture typing needs its library. */
@Composable
private fun PlanScope.LettersRow(row: PlanRow) {
    val choice = read(::swipeChoice)
    val hasLib = JniUtils.sHaveGestureLib
    val hint = stringResource(listOf(R.string.agent_gestures_choice_none_hint, R.string.agent_gestures_choice_draw_hint, R.string.plan_letters_write_about)[choice])
    BlockSegmentRow(look, stringResource(row.title), if (hasLib) hint else hint + "\n" + stringResource(R.string.plan_letters_no_library),
        lettersNames.mapIndexed { i, name -> Segment(stringResource(name), SWIPE_TAGS[i], i != SWIPE_WRITES || hasLib) }, choice) { writeSwipeChoice(prefs, it) }
}

/** 0 nothing, 1 drawn symbols, 2 gesture typing (only with the library, as in SettingsValues). */
internal fun swipeChoice(prefs: SharedPreferences): Int = when {
    prefs.getBoolean(AgentPreferences.SYMBOL_DRAWING, false) -> SWIPE_DRAWS
    JniUtils.sHaveGestureLib && prefs.getBoolean(Settings.PREF_GESTURE_INPUT, Defaults.PREF_GESTURE_INPUT) -> SWIPE_WRITES
    else -> 0
}

/** Drawn symbols win over gesture typing (stage 31), so choosing them keeps the stored gesture typing value. */
internal fun writeSwipeChoice(prefs: SharedPreferences, choice: Int) = prefs.edit {
    when (choice) {
        0 -> { putBoolean(AgentPreferences.SYMBOL_DRAWING, false); putBoolean(Settings.PREF_GESTURE_INPUT, false) }
        SWIPE_DRAWS -> putBoolean(AgentPreferences.SYMBOL_DRAWING, true)
        SWIPE_WRITES -> if (JniUtils.sHaveGestureLib) { putBoolean(AgentPreferences.SYMBOL_DRAWING, false); putBoolean(Settings.PREF_GESTURE_INPUT, true) }
    }
}

// ---- Hit zones ----

@Composable
private fun PlanScope.CalibrateRow(row: PlanRow) {
    var open by rememberSaveable { mutableStateOf(false) }
    BlockLinkRow(look, null, stringResource(row.title), null, null, true) {
        // as on the learning page: the stored zones first, else applying would drop the keys not typed
        runCatching { TouchModel.loadStored(context) }
        open = true
    }
    if (open) CalibrationDialog(onDone = { open = false; changed() })
}

/** Forgets the learned zones, after a question. With none learned there is nothing to forget. */
@Composable
private fun PlanScope.ResetZonesRow(row: PlanRow) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val learned = read { runCatching { TouchModel.loadStored(context); TouchModel.all().count { it.value.third >= TouchModel.MIN_SAMPLES } }.getOrDefault(0) }
    BlockLinkRow(look, null, stringResource(row.title), if (learned == 0) stringResource(R.string.plan_zones_none) else stringResource(R.string.agent_touch_learned, learned), null, learned > 0) { asking = true }
    if (asking) ConfirmationDialog(
        onDismissRequest = { asking = false },
        onConfirmed = {
            asking = false
            reportIfLeft(context) { TouchModel.clear(context) }
            changed()
        },
        content = { Text(stringResource(R.string.agent_touch_reset_confirm)) },
        confirmButtonText = stringResource(R.string.agent_touch_reset),
    )
}

private val SWIPE_TAGS = listOf("swipe_none", "swipe_draw", "swipe_gesture")
const val FAN_TAG = "space_fan_field"
const val FAN_PLACE_TAG = "space_fan_"
