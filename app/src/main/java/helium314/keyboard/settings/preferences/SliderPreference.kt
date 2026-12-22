// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.preferences

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.dialogs.SliderDialog
import androidx.core.content.edit
import helium314.keyboard.settings.screens.BlockSliderRow
import helium314.keyboard.settings.screens.LocalBlockLook
import helium314.keyboard.settings.screens.LocalPrefVersion
import helium314.keyboard.settings.screens.LocalRowPlace
import kotlin.math.roundToInt

@Suppress("UNCHECKED_CAST") // it's sort of checked
@Composable
/** Slider preference for Int or Float (weird casting stuff, but should be fine) */
fun <T: Number> SliderPreference(
    name: String,
    modifier: Modifier = Modifier,
    key: String,
    description: @Composable (T) -> String,
    default: T,
    range: ClosedFloatingPointRange<Float>,
    stepSize: Int? = null,
    inRow: Boolean = true, // fork (stage 134): false where a smaller value deletes something: then the dialog with its OK stays
    onValueChanged: (Float?) -> Unit = { },
    onConfirmed: (T) -> Unit = { },
) {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val b = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    if ((b?.value ?: 0) < 0)
        Log.v("irrelevant", "stupid way to trigger recomposition on preference change")
    LocalPrefVersion.current?.intValue // fork (stage 134): the counter of the reordered pages
    val initialValue = if (default is Int || default is Float)
        getPrefOfType(prefs, key, default)
    else throw IllegalArgumentException("only float and int are supported")

    // fork (stage 134): the slider stands in the row; it writes when the finger lifts, the default removes the key as the dialog does.
    // A default outside the range (the emoji version: what the device can show) needs the button of the dialog.
    LocalBlockLook.current?.takeIf { inRow && default.toFloat() in range }?.let { look ->
        fun typed(value: Float) = (if (default is Int) value.roundToInt() else value) as T
        BlockSliderRow(
            look, name, null, initialValue.toFloat(), default.toFloat(), range, { description(typed(it)) }, modifier, integer = default is Int,
            steps = stepSize?.let { ((range.endInclusive - range.start) / it - 1).toInt() } ?: 0, onLive = { onValueChanged(it) },
        ) { value ->
            prefs.edit {
                when {
                    value == null -> remove(key)
                    default is Int -> putInt(key, value.roundToInt())
                    else -> putFloat(key, value)
                }
            }
            onConfirmed(if (value == null) default else typed(value))
        }
        return
    }
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val place = LocalRowPlace.current // fork (stage 134): on the reordered pages the value stands at the end of the row
    CompositionLocalProvider(LocalRowPlace provides place?.with(description(initialValue))) {
        Preference(
            name = name,
            onClick = { showDialog = true },
            modifier = modifier,
            description = if (place == null) description(initialValue) else null
        )
    }
    if (showDialog)
        SliderDialog(
            onDismissRequest = { showDialog = false },
            onDone = {
                if (default is Int) {
                    prefs.edit { putInt(key, it.toInt()) }
                    onConfirmed(it.toInt() as T)
                } else {
                    prefs.edit { putFloat(key, it) }
                    onConfirmed(it as T)
                }
            },
            initialValue = initialValue.toFloat(),
            title = if (place == null) null else ({ Text(name) }), // fork (stage 134)
            range = range,
            positionString = {
                @Suppress("UNCHECKED_CAST")
                description((if (default is Int) it.toInt() else it) as T)
            },
            onValueChanged = onValueChanged,
            showDefault = true,
            onDefault = { prefs.edit { remove(key) }; onConfirmed(default) },
            intermediateSteps = stepSize?.let {
                // this is not nice, but slider wants it like this...
                ((range.endInclusive - range.start) / it - 1).toInt()
            },
            defaultValue = default.toFloat(),
            integerValues = default is Int,
        )
}
