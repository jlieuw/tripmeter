package io.github.jlieuw.tripmeter.app.ui.time

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.engine.Format
import java.time.LocalDateTime
import java.time.LocalTime

private const val MAX_EQUIPE = 199
private const val MAX_DEVIATION = 60

/**
 * Rally clock setup: official time (HH:MM), equipe number and carried deviation.
 * [onApply] gets the official time only when the wheels were moved, so a minute ticking over while
 * the sheet is open (or only changing equipe/deviation) never shifts the clock.
 * [onApply]/[onReset] are called before [onDismiss].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RallyClockSheet(
    officialNow: LocalDateTime,
    equipe: Int,
    deviationMinutes: Int,
    onApply: (official: LocalTime?, equipe: Int, deviationMinutes: Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit = {},
) {
    // Initialised once, so the ticking clock does not move the wheels.
    val initial = remember { officialNow.toLocalTime() }
    var h by remember { mutableIntStateOf(initial.hour) }
    var m by remember { mutableIntStateOf(initial.minute) }
    var eq by remember { mutableIntStateOf(equipe.coerceIn(0, MAX_EQUIPE)) }
    var dev by remember { mutableIntStateOf(deviationMinutes) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.rally_time), style = MaterialTheme.typography.titleLarge)

            Text(stringResource(R.string.official_time), style = MaterialTheme.typography.labelLarge)
            HmWheels(initial.hour, initial.minute) { nh, nm -> h = nh; m = nm }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.equipe), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                NumberWheel(0..MAX_EQUIPE, eq, { eq = it }, format = "%d")
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.deviation), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { dev = (dev - 1).coerceAtLeast(-MAX_DEVIATION) }) { Text("−", fontSize = 24.sp) }
                Text(
                    Format.deviationMinutes(dev),
                    fontSize = 32.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 72.dp),
                )
                OutlinedButton(onClick = { dev = (dev + 1).coerceAtMost(MAX_DEVIATION) }) { Text("+", fontSize = 24.sp) }
            }
            Text(
                stringResource(R.string.rally_time_explained),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { onReset(); onDismiss() }, Modifier.weight(1f)) { Text(stringResource(R.string.reset)) }
                Button(
                    onClick = {
                        val moved = h != initial.hour || m != initial.minute
                        onApply(if (moved) LocalTime.of(h, m) else null, eq, dev)
                        onDismiss()
                    },
                    Modifier.weight(1f),
                ) { Text(stringResource(R.string.ok)) }
            }
        }
    }
}
