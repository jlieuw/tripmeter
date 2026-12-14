package io.github.jlieuw.tripmeter.app.ui.time

import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LiaisonState

private enum class Editing { NONE, LAST_TC, ALLOWED, IDEAL }

/**
 * stringResource(R.string.time_controls): Last TC and Allowed Time cards (Set opens a wheel dialog) and an Ideal distance card
 * (Set opens a numeric input in [idealUnit]; Clear removes it).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeControlsSheet(
    state: LiaisonState,
    rallyNow: LocalDateTime,
    idealUnit: DistanceUnit,
    onSetLastTc: (LocalTime) -> Unit,
    onSetAllowed: (Duration) -> Unit,
    onSetIdealDistance: (Double?) -> Unit,
    onDismiss: () -> Unit = {},
) {
    var editing by remember { mutableStateOf(Editing.NONE) }
    val lastText = Liaison.lastTc(state)?.let { Format.tcTime(it.time) } ?: stringResource(R.string.tap_to_set)
    val allowedText = state.allowedSeconds?.let { Format.allowedTime(it.seconds) } ?: stringResource(R.string.tap_to_set)
    val idealText = state.idealDistanceM?.let { "${Format.trip(it, idealUnit)} ${idealUnit.label}" } ?: stringResource(R.string.tap_to_set)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.time_controls), style = MaterialTheme.typography.titleLarge)
            ValueCard(stringResource(R.string.last_tc), lastText) { editing = Editing.LAST_TC }
            ValueCard(stringResource(R.string.allowed), allowedText) { editing = Editing.ALLOWED }
            ValueCard(
                stringResource(R.string.ideal_distance), idealText,
                onClear = if (state.idealDistanceM != null) ({ onSetIdealDistance(null) }) else null,
            ) { editing = Editing.IDEAL }
        }
    }

    when (editing) {
        Editing.LAST_TC -> {
            val init = remember { rallyNow.time }
            var h by remember { mutableIntStateOf(init.hour) }
            var m by remember { mutableIntStateOf(init.minute) }
            WheelDialog(
                title = stringResource(R.string.last_tc),
                onCancel = { editing = Editing.NONE },
                onSet = { onSetLastTc(LocalTime(h, m)); editing = Editing.NONE },
            ) { HmWheels(init.hour, init.minute) { nh, nm -> h = nh; m = nm } }
        }
        Editing.ALLOWED -> {
            val init = remember { state.allowedSeconds ?: 0L }
            val ih = (init / 3600).toInt().coerceAtMost(23)
            val im = (init / 60 % 60).toInt()
            var h by remember { mutableIntStateOf(ih) }
            var m by remember { mutableIntStateOf(im) }
            WheelDialog(
                title = stringResource(R.string.allowed),
                onCancel = { editing = Editing.NONE },
                onSet = { onSetAllowed((h * 60L + m).minutes); editing = Editing.NONE },
            ) { HmDurationWheels(ih, im) { nh, nm -> h = nh; m = nm } }
        }
        Editing.IDEAL -> {
            val initialText = remember { state.idealDistanceM?.let { formatIdealDistanceForInput(it, idealUnit) } ?: "" }
            var text by remember { mutableStateOf(initialText) }
            val metres = parseIdealDistanceInput(text, idealUnit)
            AlertDialog(
                onDismissRequest = { editing = Editing.NONE },
                title = { Text(stringResource(R.string.ideal_distance_with_unit, idealUnit.label)) },
                text = {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter { it in "0123456789.," } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            // Unchanged text keeps the stored value exactly (no re-rounding).
                            if (text != initialText) onSetIdealDistance(metres)
                            editing = Editing.NONE
                        },
                        enabled = metres != null,
                    ) { Text(stringResource(R.string.set)) }
                },
                dismissButton = { TextButton(onClick = { editing = Editing.NONE }) { Text(stringResource(R.string.cancel)) } },
            )
        }
        Editing.NONE -> Unit
    }
}

@Composable
private fun ValueCard(title: String, value: String, onClear: (() -> Unit)? = null, onSet: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(value, style = MaterialTheme.typography.headlineSmall)
            }
            if (onClear != null) {
                OutlinedButton(onClick = onClear, modifier = Modifier.padding(end = 8.dp)) { Text(stringResource(R.string.clear)) }
            }
            Button(onClick = onSet) { Text(stringResource(R.string.set)) }
        }
    }
}

@Composable
private fun WheelDialog(title: String, onCancel: () -> Unit, onSet: () -> Unit, wheels: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = wheels,
        confirmButton = { TextButton(onClick = onSet) { Text(stringResource(R.string.set)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) } },
    )
}
