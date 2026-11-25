package rally.tripmeter.app.ui.controls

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
import rally.tripmeter.app.TripId
import rally.tripmeter.app.TripmeterRepository
import rally.tripmeter.app.data.Settings
import rally.tripmeter.engine.Format
import rally.tripmeter.engine.TripOps
import rally.tripmeter.engine.elapsedFromAverage
import rally.tripmeter.engine.tripInputToMeters

/**
 * Sets a trip's distance (in that trip's unit) and optionally its elapsed time from an average speed
 * (in the speed unit). Blank distance with an average keeps the current distance; both blank closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripEditSheet(repo: TripmeterRepository, settings: Settings, onDismiss: () -> Unit) {
    var trip by rememberSaveable { mutableStateOf(TripId.TRIP1) }
    var distance by rememberSaveable { mutableStateOf("") }
    var average by rememberSaveable { mutableStateOf("") }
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
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = average,
                onValueChange = { v -> average = v.filter { it in "0123456789.," } },
                label = { Text("Average speed (${settings.speedUnit.label}, optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    val dist = Format.parseDecimal(distance)
                    val avg = Format.parseDecimal(average)
                    if (dist != null || avg != null) {
                        repo.apply(setOf(trip)) { t, r, geo ->
                            val distM = dist?.let { tripInputToMeters(it, unit) } ?: t.distanceAt(r)
                            val elapsed = avg?.let { elapsedFromAverage(distM, it, settings.speedUnit) }
                            TripOps.set(t, r, distM, elapsed, geo)
                        }
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Apply") }
        }
    }
}
