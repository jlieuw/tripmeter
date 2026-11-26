package io.github.jlieuw.tripmeter.app.ui

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.jlieuw.tripmeter.app.TripmeterApp
import io.github.jlieuw.tripmeter.app.location.PermissionState
import io.github.jlieuw.tripmeter.engine.LocationStatus

private val BarColor = Color(0xFF5A3A00)

private enum class ActionKind { ENABLE, ALLOW, RESOLVE }

private data class StatusMessage(@StringRes val text: Int, @StringRes val action: Int?, val kind: ActionKind?)

private fun messageFor(s: LocationStatus): StatusMessage? = when (s) {
    LocationStatus.OK -> null
    LocationStatus.SEARCHING -> StatusMessage(R.string.status_searching, null, null)
    LocationStatus.DISABLED -> StatusMessage(R.string.status_location_off, R.string.status_enable, ActionKind.ENABLE)
    LocationStatus.NOT_ASKED, LocationStatus.DENIED ->
        StatusMessage(R.string.status_permission_denied, R.string.status_allow, ActionKind.ALLOW)
    LocationStatus.REDUCED ->
        StatusMessage(R.string.status_precise_required, R.string.status_resolve, ActionKind.RESOLVE)
    LocationStatus.POOR -> StatusMessage(R.string.status_poor, null, null)
    LocationStatus.UNAVAILABLE -> StatusMessage(R.string.status_unavailable, null, null)
}

/** Shows the spec section 11 message for [status]; hidden when OK. */
@Composable
fun StatusBar(
    status: LocationStatus,
    onEnable: () -> Unit,
    onAllow: () -> Unit,
    onResolve: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val m = messageFor(status) ?: return
    Row(
        modifier.fillMaxWidth().background(BarColor).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(stringResource(m.text), color = Color.White, modifier = Modifier.weight(1f))
        if (m.action != null) {
            val onClick = when (m.kind!!) {
                ActionKind.ENABLE -> onEnable
                ActionKind.ALLOW -> onAllow
                ActionKind.RESOLVE -> onResolve
            }
            TextButton(onClick = onClick) { Text(stringResource(m.action)) }
        }
    }
}

class LocationActions(val enable: () -> Unit, val allow: () -> Unit, val resolve: () -> Unit)

private fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/** Permission and settings actions for the status bar, wired to the activity result API. */
@Composable
fun rememberLocationActions(): LocationActions {
    val context = LocalContext.current
    val app = context.applicationContext as TripmeterApp
    val permissionState = remember { PermissionState(context) }
    val launchedAt = remember { longArrayOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val fast = SystemClock.elapsedRealtime() - launchedAt[0] < 200
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val activity = context.findActivity()
        val permanent = activity != null &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
        app.repo.refreshPermission()
        if (!granted && (fast || permanent)) context.openAppSettings()
    }
    return remember(context, launcher) {
        LocationActions(
            enable = {
                context.startActivity(
                    Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
            allow = {
                permissionState.markAsked()
                launchedAt[0] = SystemClock.elapsedRealtime()
                launcher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                )
            },
            resolve = { context.openAppSettings() },
        )
    }
}
