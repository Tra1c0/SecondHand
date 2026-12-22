// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import helium314.keyboard.agent.SpaceAction
import helium314.keyboard.agent.SpaceGesture
import helium314.keyboard.latin.R

/* The names of the space bar's gestures and of what they do. */

internal fun SpaceGesture.titleResource() = when (this) {
    SpaceGesture.SWIPE_LEFT -> R.string.agent_space_swipe_left
    SpaceGesture.SWIPE_RIGHT -> R.string.agent_space_swipe_right
    SpaceGesture.SWIPE_UP -> R.string.agent_space_swipe_up
    SpaceGesture.SWIPE_DOWN -> R.string.agent_space_swipe_down
    SpaceGesture.HOLD -> R.string.agent_space_hold
    SpaceGesture.DOUBLE_TAP -> R.string.agent_space_double_tap
}

internal fun SpaceAction.labelResource() = when (this) {
    SpaceAction.NONE -> R.string.agent_space_action_none
    SpaceAction.MOVE_CURSOR -> R.string.agent_space_action_move_cursor
    SpaceAction.SWITCH_LANGUAGE -> R.string.agent_space_action_switch_language
    SpaceAction.SWITCH_INPUT_METHOD -> R.string.agent_space_action_switch_input_method
    SpaceAction.ACTION_WHEEL -> R.string.agent_space_action_wheel
    SpaceAction.ACTION_PANEL -> R.string.agent_space_action_panel
    SpaceAction.DICTATION -> R.string.agent_space_action_dictation
    SpaceAction.CLIPBOARD -> R.string.agent_space_action_clipboard
    SpaceAction.EMOJI -> R.string.agent_space_action_emoji
    SpaceAction.COMMAND_LIST -> R.string.agent_space_action_command_list
    SpaceAction.UNDO -> R.string.agent_space_action_undo
    SpaceAction.REDO -> R.string.agent_space_action_redo
    SpaceAction.SELECT_ALL -> R.string.agent_space_action_select_all
    SpaceAction.TOGGLE_NUMPAD -> R.string.agent_space_action_numpad
    SpaceAction.TOGGLE_SYMBOLS -> R.string.agent_space_action_symbols
    SpaceAction.TOGGLE_DPAD -> R.string.agent_space_action_dpad
    SpaceAction.TOUCHPAD_MODE -> R.string.agent_space_action_touchpad
    SpaceAction.HIDE_KEYBOARD -> R.string.agent_space_action_hide
}
