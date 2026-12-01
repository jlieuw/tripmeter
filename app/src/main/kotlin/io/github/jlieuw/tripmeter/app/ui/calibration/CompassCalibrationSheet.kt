package io.github.jlieuw.tripmeter.app.ui.calibration

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.engine.Compass
import io.github.jlieuw.tripmeter.engine.Format
import java.util.Locale
import kotlinx.coroutines.flow.SharedFlow

/** Spread above which the drive was probably not straight enough for a good calibration. */
private const val MAX_GOOD_SPREAD_DEG = 3.0

/** Calibration offset text, e.g. "+3.2°". */
fun compassOffsetText(offsetDeg: Double): String = String.format(Locale.US, "%+.1f°", offsetDeg)

/**
 * Kernkampweg calibration (SRA-A 11.1): collect GPS course samples while driving straight, then
 * offset = reference − mean course. [onSave] gets the new offset; [onClear] returns to the magnetic model.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompassCalibrationSheet(
    courseSamples: SharedFlow<Double>,
    currentOffsetDeg: Double?,
    onSave: (Double) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    var referenceText by remember { mutableStateOf(Compass.KERNKAMPWEG_DEG.toInt().toString()) }
    val reference = Format.parseDecimal(referenceText)
    var running by remember { mutableStateOf(false) }
    val samples = remember { mutableStateListOf<Double>() }

    LaunchedEffect(running) {
        if (running) courseSamples.collect { samples.add(it) }
    }

    val mean = Compass.circularMean(samples)
    val spread = Compass.circularSpreadDeg(samples)
    val offset = if (reference != null) Compass.calibrationOffset(samples, reference) else null

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.compass_calibrate_title), style = MaterialTheme.typography.titleLarge)
            Text(
                currentOffsetDeg?.let { stringResource(R.string.compass_calibrated, compassOffsetText(it)) }
                    ?: stringResource(R.string.compass_not_calibrated),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.compass_calibrate_howto), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = referenceText,
                onValueChange = { v -> referenceText = v.filter { it in "0123456789.," } },
                label = { Text(stringResource(R.string.compass_reference)) },
                singleLine = true,
                enabled = !running,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            if (running) {
                Button(onClick = { running = false }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.stop)) }
            } else {
                Button(
                    onClick = { samples.clear(); running = true },
                    enabled = reference != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.start)) }
            }
            Text(
                stringResource(
                    R.string.compass_samples,
                    samples.size,
                    mean?.let { Format.heading(it) } ?: "–",
                    String.format(Locale.US, "%.1f°", spread),
                ),
            )
            if (!running && samples.isNotEmpty()) {
                if (offset == null) {
                    Text(stringResource(R.string.compass_too_few, Compass.MIN_CALIBRATION_SAMPLES), color = MaterialTheme.colorScheme.error)
                } else {
                    Text(stringResource(R.string.compass_new_offset, compassOffsetText(offset)), style = MaterialTheme.typography.titleMedium)
                    if (spread > MAX_GOOD_SPREAD_DEG) {
                        Text(stringResource(R.string.compass_spread_warning), color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = { onSave(offset); onDismiss() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
                }
            }
            if (currentOffsetDeg != null) {
                Row(Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onClear(); onDismiss() }, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.compass_clear))
                    }
                }
            }
        }
    }
}
