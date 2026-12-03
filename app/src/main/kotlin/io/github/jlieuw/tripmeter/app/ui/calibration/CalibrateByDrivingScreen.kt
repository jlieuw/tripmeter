package io.github.jlieuw.tripmeter.app.ui.calibration

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.TripmeterApp
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.engine.Calibration
import io.github.jlieuw.tripmeter.engine.CalibrationPhase
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.GpsStatus
import io.github.jlieuw.tripmeter.engine.LocationStatus
import io.github.jlieuw.tripmeter.engine.gpsStatusOf
import io.github.jlieuw.tripmeter.app.ui.theme.AppColors

/** Formats elapsed milliseconds as H:MM:SS, or M:SS under an hour. */
internal fun formatElapsed(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(Locale.US, h, m, sec) else "%d:%02d".format(Locale.US, m, sec)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrateByDrivingScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as TripmeterApp
    val repo = app.repo
    val vm: CalibrationViewModel = viewModel()
    val settings by app.settingsState.collectAsState()
    val session = vm.session
    val phase by session.phase.collectAsState()
    val locStatus by repo.locationStatus.collectAsState()
    val lastFix by repo.lastFix.collectAsState()
    val scope = rememberCoroutineScope()

    val stopping by vm.stopping.collectAsState()
    // Periodic tick: refreshes the live distance, elapsed time and GPS chip.
    var nowTick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowTick = SystemClock.elapsedRealtime()
            delay(200)
        }
    }

    val loc = lastFix
    val available = locStatus !in setOf(LocationStatus.DISABLED, LocationStatus.NOT_ASKED, LocationStatus.DENIED)
    val gps = gpsStatusOf(
        available,
        loc?.takeIf { it.hasAccuracy() }?.accuracy?.toDouble(),
        loc?.takeIf { it.hasSpeed() }?.speed?.toDouble(),
        loc?.let { nowTick - it.elapsedRealtimeNanos / 1_000_000 },
    )
    val unit = settings.distanceUnit

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calibrate_by_driving)) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 24.sp) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (phase == CalibrationPhase.RESULT) {
                ResultContent(
                    measuredM = session.measuredM,
                    settings = settings,
                    onDiscard = { vm.discard() },
                    onApply = { f ->
                        Analytics.event(AnalyticsEvent.DISTANCE_CALIBRATION, "method" to "driving")
                        scope.launch {
                            app.settings.update { it.copy(calibrationFactor = f) }
                            onBack()
                        }
                    },
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GpsChip(gps)
                    session.startedAtMs?.let { Text(formatElapsed(nowTick - it), style = MaterialTheme.typography.titleLarge) }
                }
                Text(
                    stringResource(if (phase == CalibrationPhase.READY) R.string.at_start_point else R.string.measured),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val shown = if (phase == CalibrationPhase.READY) 0.0 else session.measuredM
                Text(Format.calibrationMeasured(shown, unit) + " " + unit.label, fontSize = 48.sp)
                Spacer(Modifier.weight(1f))
                if (stopping) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() }
                } else if (phase == CalibrationPhase.READY) {
                    BigButton(stringResource(R.string.start_caps), Color(0xFF2E7D32)) { vm.start() }
                } else {
                    BigButton(stringResource(R.string.stop_caps), Color(0xFFC62828)) {
                        vm.stop()
                    }
                }
            }
        }
    }
}

@Composable
private fun BigButton(text: String, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(96.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
    ) { Text(text, fontSize = 32.sp) }
}

@Composable
private fun GpsChip(status: GpsStatus) {
    val (label, bg) = when (status) {
        GpsStatus.READY -> stringResource(R.string.gps_ready) to AppColors.gpsReady
        GpsStatus.WEAK -> stringResource(R.string.gps_weak) to AppColors.gpsWeak
        GpsStatus.NONE -> stringResource(R.string.gps_none) to AppColors.gpsNone
    }
    Text(
        label,
        color = AppColors.value,
        modifier = Modifier.background(bg, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun ColumnScope.ResultContent(measuredM: Double, settings: Settings, onDiscard: () -> Unit, onApply: (Double) -> Unit) {
    val unit = settings.distanceUnit
    var real by rememberSaveable { mutableStateOf("") }
    val realValue = Format.parseDecimal(real)
    val newFactor = realValue?.let { Calibration.factor(it * unit.factor, measuredM) }

    Text(stringResource(R.string.measured), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(Format.calibrationMeasured(measuredM, unit) + " " + unit.label, fontSize = 40.sp)
    OutlinedTextField(
        value = real,
        onValueChange = { v -> real = v.filter { it in "0123456789.," } },
        label = { Text(stringResource(R.string.real_distance_with_unit, unit.label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    Text(stringResource(R.string.new_calibration_factor), color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(newFactor?.let { Format.factor(it) } ?: "–", fontSize = 40.sp)
    Text(stringResource(R.string.was_value, Format.factor(settings.calibrationFactor)), color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (newFactor != null && Calibration.outOfRange(newFactor)) {
        Text(stringResource(R.string.calibration_out_of_range), color = MaterialTheme.colorScheme.error)
    }
    Spacer(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.discard)) }
        Button(onClick = { onApply(newFactor!!) }, enabled = newFactor != null, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.apply)) }
    }
}
