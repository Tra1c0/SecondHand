// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.runtime.Composable

/** Page of one area (stage 38a), made from its plan since stage 134; [at] is a group or a setting to open it at. */
@Composable
fun AgentAreaScreen(area: SettingsArea, onNavigate: (String) -> Unit, onClickBack: () -> Unit, at: String? = null) =
    AreaPlanScreen(area, onNavigate, onClickBack, at)

const val AREA_TAG = "agent_area_page_"
