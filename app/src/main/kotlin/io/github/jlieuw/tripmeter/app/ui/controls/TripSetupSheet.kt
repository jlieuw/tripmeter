package io.github.jlieuw.tripmeter.app.ui.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.TripmeterRepository
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.data.SettingsRepository
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.TripOps

/** Per trip: distance unit override (Default / km / mi) and a Start/Stop toggle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripSetupSheet(repo: TripmeterRepository, settingsRepo: SettingsRepository, settings: Settings, onDismiss: () -> Unit) {
    val trips by repo.trips.collectAsState()
    val scope = rememberCoroutineScope()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TripId.entries.forEach { id ->
                val override = if (id == TripId.TRIP1) settings.trip1Unit else settings.trip2Unit
                val stopped = trips[id]?.data?.stopped == true
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (id == TripId.TRIP1) "Trip 1" else "Trip 2")
                    val options = listOf<DistanceUnit?>(null, DistanceUnit.KM, DistanceUnit.MI)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        options.forEachIndexed { i, opt ->
                            SegmentedButton(
                                selected = override == opt,
                                onClick = {
                                    scope.launch {
                                        settingsRepo.update { if (id == TripId.TRIP1) it.copy(trip1Unit = opt) else it.copy(trip2Unit = opt) }
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                            ) { Text(opt?.label ?: "Default") }
                        }
                    }
                    Button(onClick = {
                        repo.apply(setOf(id)) { t, r, geo -> if (stopped) TripOps.start(t, r, geo) else TripOps.stop(t, r, geo) }
                    }) { Text(if (stopped) "Start" else "Stop") }
                }
            }
        }
    }
}
