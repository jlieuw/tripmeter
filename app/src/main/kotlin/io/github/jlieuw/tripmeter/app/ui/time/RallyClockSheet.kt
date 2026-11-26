package io.github.jlieuw.tripmeter.app.ui.time

import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.LocalTime

/** stringResource(R.string.rally_time) setter. [onSet]/[onReset] are called before [onDismiss]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RallyClockSheet(
    currentRallyNow: LocalDateTime,
    onSet: (LocalTime) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit = {},
) {
    // Initialised once, so the ticking clock does not move the wheels.
    val initial = remember { currentRallyNow.toLocalTime() }
    var h by remember { mutableIntStateOf(initial.hour) }
    var m by remember { mutableIntStateOf(initial.minute) }
    var s by remember { mutableIntStateOf(initial.second) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.rally_time), style = MaterialTheme.typography.titleLarge)
            HmsWheels(initial.hour, initial.minute, initial.second) { nh, nm, ns -> h = nh; m = nm; s = ns }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { onReset(); onDismiss() }, Modifier.weight(1f)) { Text(stringResource(R.string.reset)) }
                Button(onClick = { onSet(LocalTime.of(h, m, s)); onDismiss() }, Modifier.weight(1f)) { Text(stringResource(R.string.ok)) }
            }
        }
    }
}
