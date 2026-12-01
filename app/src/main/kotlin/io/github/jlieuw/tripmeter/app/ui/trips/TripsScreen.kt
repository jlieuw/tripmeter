package io.github.jlieuw.tripmeter.app.ui.trips

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.TripmeterApp
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.ui.controls.TripEditInput
import io.github.jlieuw.tripmeter.app.ui.controls.parseTripEdit
import io.github.jlieuw.tripmeter.app.ui.theme.AccentColor
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.TripOps
import io.github.jlieuw.tripmeter.engine.elapsedFromAverage
import io.github.jlieuw.tripmeter.engine.tripInputToMeters
import kotlinx.coroutines.launch

/**
 * Per trip: distance unit override, Start/Stop, and setting an exact distance (optionally with an
 * average speed, which sets the elapsed time). Replaces the former Setup and Edit sheets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as TripmeterApp
    val settings by app.settingsState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.trips)) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 24.sp) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            TripSection(app, settings, TripId.TRIP1)
            HorizontalDivider()
            TripSection(app, settings, TripId.TRIP2)
        }
    }
}

@Composable
private fun TripSection(app: TripmeterApp, settings: Settings, id: TripId) {
    val repo = app.repo
    val trips by repo.trips.collectAsState()
    val scope = rememberCoroutineScope()
    val stopped = trips[id]?.data?.stopped == true
    val override = if (id == TripId.TRIP1) settings.trip1Unit else settings.trip2Unit
    val unit = if (id == TripId.TRIP1) settings.effectiveTrip1Unit else settings.effectiveTrip2Unit

    // Field state per trip (distinct keys), kept across rotation.
    var distance by rememberSaveable(id.name + "distance") { mutableStateOf("") }
    var average by rememberSaveable(id.name + "average") { mutableStateOf("") }
    // Errors are shown after a failed Apply and update live while the user corrects the input.
    var attempted by rememberSaveable(id.name + "attempted") { mutableStateOf(false) }
    val invalid = if (attempted) parseTripEdit(distance, average) as? TripEditInput.Invalid else null

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(if (id == TripId.TRIP1) R.string.trip_1 else R.string.trip_2),
                style = MaterialTheme.typography.titleLarge,
            )
            if (stopped) Text(stringResource(R.string.flag_stopped), color = AccentColor)
        }

        Text(stringResource(R.string.unit), color = MaterialTheme.colorScheme.onSurfaceVariant)
        val options = listOf<DistanceUnit?>(null, DistanceUnit.KM, DistanceUnit.MI)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, opt ->
                SegmentedButton(
                    selected = override == opt,
                    onClick = {
                        scope.launch {
                            app.settings.update { if (id == TripId.TRIP1) it.copy(trip1Unit = opt) else it.copy(trip2Unit = opt) }
                        }
                    },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(opt?.label ?: stringResource(R.string.unit_default)) }
            }
        }

        OutlinedButton(
            onClick = {
                Analytics.event(AnalyticsEvent.TRIP_START_STOP, "state" to if (stopped) "start" else "stop")
                repo.apply(setOf(id)) { t, r, geo -> if (stopped) TripOps.start(t, r, geo) else TripOps.stop(t, r, geo) }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (stopped) R.string.start else R.string.stop)) }

        Text(stringResource(R.string.set_distance), color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = distance,
            onValueChange = { v -> distance = v.filter { it in "0123456789.,-" } },
            label = { Text(stringResource(R.string.distance_with_unit, unit.label)) },
            isError = invalid?.distanceError != null,
            supportingText = invalid?.distanceError?.let { e -> { Text(e) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = average,
            onValueChange = { v -> average = v.filter { it in "0123456789.," } },
            label = { Text(stringResource(R.string.average_optional, settings.speedUnit.label)) },
            isError = invalid?.averageError != null,
            supportingText = invalid?.averageError?.let { e -> { Text(e) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                when (val input = parseTripEdit(distance, average)) {
                    TripEditInput.Empty -> Unit
                    is TripEditInput.Invalid -> attempted = true // keep the input, show errors
                    is TripEditInput.Valid -> {
                        Analytics.event(AnalyticsEvent.TRIP_DISTANCE_SET, "with_average" to if (input.average != null) "yes" else "no")
                        repo.apply(setOf(id)) { t, r, geo ->
                            val distM = input.distance?.let { tripInputToMeters(it, unit) } ?: t.distanceAt(r)
                            val elapsed = input.average?.let { elapsedFromAverage(distM, it, settings.speedUnit) }
                            TripOps.set(t, r, distM, elapsed, geo)
                        }
                        distance = ""
                        average = ""
                        attempted = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.apply)) }
    }
}
