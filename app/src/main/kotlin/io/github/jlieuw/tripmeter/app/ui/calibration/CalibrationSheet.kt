package io.github.jlieuw.tripmeter.app.ui.calibration

import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.jlieuw.tripmeter.engine.Calibration
import io.github.jlieuw.tripmeter.engine.Format


/** Calibration entry point, opened from Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationSheet(
    factor: Double,
    onCalibrateByDriving: () -> Unit,
    onSetFactor: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var showEnter by rememberSaveable { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.calibration_factor), style = MaterialTheme.typography.titleMedium)
            Text(Format.factor(factor), style = MaterialTheme.typography.displaySmall)
            Button(onClick = onCalibrateByDriving, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.calibrate_by_driving)) }
            OutlinedButton(onClick = { showEnter = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.enter_factor)) }
            if (factor != 1.0) {
                OutlinedButton(onClick = { onSetFactor(1.0); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.reset_to_one))
                }
            }
        }
    }

    if (showEnter) {
        EnterFactorDialog(
            initial = Format.factor(factor),
            onSet = { onSetFactor(it); showEnter = false; onDismiss() },
            onDismiss = { showEnter = false },
        )
    }
}

@Composable
private fun EnterFactorDialog(initial: String, onSet: (Double) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    val value = Format.parseDecimal(text)
    val valid = value != null && value > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.enter_factor)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.calibration_warning))
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it in "0123456789.," } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (value != null && valid && Calibration.outOfRange(value)) {
                    Text(stringResource(R.string.calibration_out_of_range), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSet(value!!) }, enabled = valid) { Text(stringResource(R.string.set)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
