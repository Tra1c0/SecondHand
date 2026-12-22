// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import helium314.keyboard.latin.R

/* Stage 134: runtime permissions on the area pages. A keyboard service cannot show the system's dialog, so the settings ask. */

internal fun PlanScope.granted(permission: String) = read { ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED }

/** Asks for [permission] with the system's dialog; [onResult] gets whether it is granted now. */
@Composable
internal fun PlanScope.rememberPermissionRequest(permission: String, onResult: (Boolean) -> Unit = {}): () -> Unit {
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { changed(); onResult(it) }
    return { request.launch(permission) }
}

/**
 * The row of a permission: missing, a tap asks for it. Android shows its dialog only a few times; once refused, or to take
 * the permission back, the tap opens the page of the app in the system settings.
 */
@Composable
internal fun PlanScope.PermissionRow(@StringRes title: Int, permission: String, missing: String? = null) {
    val granted = granted(permission)
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberPermissionRequest(permission) { refused = !it }
    BlockLinkRow(look, null, stringResource(title), if (granted) null else if (refused) stringResource(R.string.plan_permission_refused) else missing,
        stringResource(if (granted) R.string.plan_permission_granted else R.string.plan_permission_missing), true) {
        if (granted || refused) openAppSettings(context) else ask()
    }
}

/** The page of this app in the system settings, with its permissions. */
internal fun openAppSettings(context: Context) {
    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
}
