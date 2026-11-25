package io.github.jlieuw.tripmeter.app.ui.controls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.TripmeterRepository
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.engine.TripOps
import io.github.jlieuw.tripmeter.engine.elapsedFromAverage
import io.github.jlieuw.tripmeter.engine.tripInputToMeters

/**
 * Sets a trip's distance (in that trip's unit) and optionally its elapsed time from an average speed
 * (in the speed unit). Blank distance with an average keeps the current distance; both blank closes.
 * Malformed input or an average below 0.1 shows an inline error and keeps the sheet open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditSheet(repo: TripmeterRepository, settings: Settings, onDismiss: () -> Unit) {
    var trip by rememberSaveable { mutableStateOf(TripId.TRIP1) }
    var distance by rememberSaveable { mutableStateOf("") }
    var average by rememberSaveable { mutableStateOf("") }
    // Errors are shown after a failed Apply and update live while the user corrects the input.
    var attempted by rememberSaveable { mutableStateOf(false) }
    val invalid = if (attempted) parseTripEdit(distance, average) as? TripEditInput.Invalid else null
    val unit = if (trip == TripId.TRIP1) settings.effectiveTrip1Unit else settings.effectiveTrip2Unit

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Edit trip")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripId.entries.forEach { id ->
                    FilterChip(selected = trip == id, onClick = { trip = id }, label = { Text(if (id == TripId.TRIP1) "Trip 1" else "Trip 2") })
                }
            }
            OutlinedTextField(
                value = distance,
                onValueChange = { v -> distance = v.filter { it in "0123456789.,-" } },
                label = { Text("Distance (${unit.label})") },
                isError = invalid?.distanceError != null,
                supportingText = invalid?.distanceError?.let { e -> { Text(e) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = average,
                onValueChange = { v -> average = v.filter { it in "0123456789.," } },
                label = { Text("Average speed (${settings.speedUnit.label}, optional)") },
                isError = invalid?.averageError != null,
                supportingText = invalid?.averageError?.let { e -> { Text(e) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    when (val input = parseTripEdit(distance, average)) {
                        TripEditInput.Empty -> onDismiss()
                        is TripEditInput.Invalid -> attempted = true // keep the sheet open, show errors
                        is TripEditInput.Valid -> {
                            repo.apply(setOf(trip)) { t, r, geo ->
                                val distM = input.distance?.let { tripInputToMeters(it, unit) } ?: t.distanceAt(r)
                                val elapsed = input.average?.let { elapsedFromAverage(distM, it, settings.speedUnit) }
                                TripOps.set(t, r, distM, elapsed, geo)
                            }
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Apply") }
        }
    }
}
