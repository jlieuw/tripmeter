package io.github.jlieuw.tripmeter.app.ui.time

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LiaisonState

private enum class Editing { NONE, LAST_TC, ALLOWED }

/** "Time Controls": Last TC and Allowed Time cards, each with a Set button opening a wheel dialog. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeControlsSheet(
    state: LiaisonState,
    rallyNow: LocalDateTime,
    onSetLastTc: (LocalTime) -> Unit,
    onSetAllowed: (Duration) -> Unit,
    onDismiss: () -> Unit = {},
) {
    var editing by remember { mutableStateOf(Editing.NONE) }
    val lastText = Liaison.lastTc(state)?.let { Format.tcTime(it.toLocalTime()) } ?: "Tap to set"
    val allowedText = state.allowedSeconds?.let { Format.allowedTime(Duration.ofSeconds(it)) } ?: "Tap to set"

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Time Controls", style = MaterialTheme.typography.titleLarge)
            ValueCard("Last TC", lastText) { editing = Editing.LAST_TC }
            ValueCard("Allowed Time", allowedText) { editing = Editing.ALLOWED }
        }
    }

    when (editing) {
        Editing.LAST_TC -> {
            val init = remember { rallyNow.toLocalTime() }
            var h by remember { mutableIntStateOf(init.hour) }
            var m by remember { mutableIntStateOf(init.minute) }
            var s by remember { mutableIntStateOf(init.second) }
            WheelDialog(
                title = "Last TC",
                onCancel = { editing = Editing.NONE },
                onSet = { onSetLastTc(LocalTime.of(h, m, s)); editing = Editing.NONE },
            ) { HmsWheels(init.hour, init.minute, init.second) { nh, nm, ns -> h = nh; m = nm; s = ns } }
        }
        Editing.ALLOWED -> {
            val init = remember { state.allowedSeconds ?: 0L }
            val ih = (init / 3600).toInt().coerceAtMost(23)
            val im = (init / 60 % 60).toInt()
            val isec = (init % 60).toInt()
            var h by remember { mutableIntStateOf(ih) }
            var m by remember { mutableIntStateOf(im) }
            var s by remember { mutableIntStateOf(isec) }
            WheelDialog(
                title = "Allowed Time",
                onCancel = { editing = Editing.NONE },
                onSet = { onSetAllowed(Duration.ofSeconds(h * 3600L + m * 60L + s)); editing = Editing.NONE },
            ) { DurationWheels(ih, im, isec) { nh, nm, ns -> h = nh; m = nm; s = ns } }
        }
        Editing.NONE -> Unit
    }
}

@Composable
private fun ValueCard(title: String, value: String, onSet: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(value, style = MaterialTheme.typography.headlineSmall)
            }
            Button(onClick = onSet) { Text("Set") }
        }
    }
}

@Composable
private fun WheelDialog(title: String, onCancel: () -> Unit, onSet: () -> Unit, wheels: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = wheels,
        confirmButton = { TextButton(onClick = onSet) { Text("Set") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}
