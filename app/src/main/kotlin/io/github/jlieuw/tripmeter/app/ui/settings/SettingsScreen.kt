package io.github.jlieuw.tripmeter.app.ui.settings

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.TripmeterApp
import io.github.jlieuw.tripmeter.app.data.InputAction
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.ui.calibration.CalibrationSheet
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.SpeedUnit

@Composable
internal fun InputAction.label(): String = when (this) {
    InputAction.RESET_TRIP1 -> stringResource(R.string.input_reset_trip1)
    InputAction.RESET_TRIP2 -> stringResource(R.string.input_reset_trip2)
    InputAction.PLUS_10 -> "+10 m"
    InputAction.PLUS_100 -> "+100 m"
    InputAction.MINUS_10 -> "−10 m"
    InputAction.MINUS_100 -> "−100 m"
    InputAction.PAUSE_TRIPS -> stringResource(R.string.input_pause_trips)
}

@Composable
private fun Set<InputAction>.summary(): String =
    if (isEmpty()) stringResource(R.string.actions_none) else InputAction.entries.filter { it in this }.map { it.label() }.joinToString(", ")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, onCalibrateByDriving: () -> Unit) {
    val app = LocalContext.current.applicationContext as TripmeterApp
    val settings by app.settingsState.collectAsState()
    val scope = rememberCoroutineScope()
    var showCalibration by rememberSaveable { mutableStateOf(false) }
    var picker by rememberSaveable { mutableStateOf<String?>(null) }

    fun update(t: (Settings) -> Settings) { scope.launch { app.settings.update(t) } }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 24.sp) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            Section(stringResource(R.string.section_units))
            ChipRow(stringResource(R.string.distance_unit), DistanceUnit.entries, settings.distanceUnit, { it.label }) { u -> update { it.copy(distanceUnit = u) } }
            ChipRow(stringResource(R.string.speed_unit), SpeedUnit.entries, settings.speedUnit, { it.label }) { u -> update { it.copy(speedUnit = u) } }
            SwitchRow(stringResource(R.string.extra_speed_decimal), null, settings.extraSpeedDecimal) { v -> update { it.copy(extraSpeedDecimal = v) } }
            HorizontalDivider()
            Section(stringResource(R.string.section_calibration))
            TextRow(stringResource(R.string.calibration), Format.factor(settings.calibrationFactor)) { showCalibration = true }
            HorizontalDivider()
            Section(stringResource(R.string.section_location))
            SwitchRow(stringResource(R.string.background_gps), stringResource(R.string.background_gps_summary), settings.backgroundGps) { v ->
                Analytics.event(AnalyticsEvent.BACKGROUND_GPS, "state" to if (v) "on" else "off")
                update { it.copy(backgroundGps = v) }
                if (v && Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            SwitchRow(stringResource(R.string.force_location_manager), stringResource(R.string.force_location_manager_summary), settings.forceLocationManager) { v -> update { it.copy(forceLocationManager = v) } }
            SwitchRow(
                stringResource(R.string.stationary_filter),
                stringResource(R.string.stationary_filter_summary),
                settings.stationaryFilter,
            ) { v -> update { it.copy(stationaryFilter = v) } }
            HorizontalDivider()
            Section(stringResource(R.string.section_display))
            SwitchRow(stringResource(R.string.show_trip_toolbar), null, settings.showTripToolbar) { v -> update { it.copy(showTripToolbar = v) } }
            HorizontalDivider()
            Section(stringResource(R.string.section_privacy))
            SwitchRow(stringResource(R.string.analytics_enabled), stringResource(R.string.analytics_enabled_summary), settings.analyticsEnabled) { v ->
                if (!v) Analytics.event(AnalyticsEvent.ANALYTICS_DISABLED)
                update { it.copy(analyticsEnabled = v) }
            }
            HorizontalDivider()
            Section(stringResource(R.string.section_actions))
            TextRow(stringResource(R.string.action_screen_tap), settings.tapActions.summary()) { picker = "tap" }
            TextRow(stringResource(R.string.action_screen_long_press), settings.longPressActions.summary()) { picker = "long" }
            TextRow(stringResource(R.string.action_volume_up_tap), settings.volUpTapActions.summary()) { picker = "volUp" }
            TextRow(stringResource(R.string.action_volume_down_long_press), settings.volDownLongPressActions.summary()) { picker = "volDown" }
        }
    }

    if (showCalibration) {
        CalibrationSheet(
            factor = settings.calibrationFactor,
            onCalibrateByDriving = { showCalibration = false; onCalibrateByDriving() },
            onSetFactor = { f ->
                Analytics.event(AnalyticsEvent.DISTANCE_CALIBRATION, "method" to if (f == 1.0) "reset" else "manual")
                update { it.copy(calibrationFactor = f) }
            },
            onDismiss = { showCalibration = false },
        )
    }

    picker?.let { key ->
        val (title, current) = when (key) {
            "tap" -> stringResource(R.string.action_screen_tap) to settings.tapActions
            "long" -> stringResource(R.string.action_screen_long_press) to settings.longPressActions
            "volUp" -> stringResource(R.string.action_volume_up_tap) to settings.volUpTapActions
            else -> stringResource(R.string.action_volume_down_long_press) to settings.volDownLongPressActions
        }
        ActionPicker(title, current, onDismiss = { picker = null }) { chosen ->
            update {
                when (key) {
                    "tap" -> it.copy(tapActions = chosen)
                    "long" -> it.copy(longPressActions = chosen)
                    "volUp" -> it.copy(volUpTapActions = chosen)
                    else -> it.copy(volDownLongPressActions = chosen)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun TextRow(title: String, value: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun <T> ChipRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) }) }
        }
    }
}

@Composable
private fun ActionPicker(title: String, current: Set<InputAction>, onDismiss: () -> Unit, onChange: (Set<InputAction>) -> Unit) {
    // Local copy so toggles render immediately, independent of the datastore round trip.
    var chosen by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                InputAction.entries.forEach { a ->
                    val on = a in chosen
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            chosen = if (on) chosen - a else chosen + a
                            onChange(chosen)
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(8.dp))
                        Text(a.label())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}
