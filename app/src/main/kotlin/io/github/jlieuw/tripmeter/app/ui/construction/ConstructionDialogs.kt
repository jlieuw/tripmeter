package io.github.jlieuw.tripmeter.app.ui.construction

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.jlieuw.tripmeter.app.R
import io.github.jlieuw.tripmeter.app.construction.ConstructionViewModel
import io.github.jlieuw.tripmeter.app.ui.theme.LabelColor
import io.github.jlieuw.tripmeter.engine.Construction
import io.github.jlieuw.tripmeter.engine.ConstructionState
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.MeasurePath
import io.github.jlieuw.tripmeter.engine.ScaleCalibration
import java.util.Locale

/** Positive distance in meters from user input, or null. */
internal fun parseDistance(text: String, km: Boolean): Double? =
    Format.parseDecimal(text)?.takeIf { it > 0 }?.let { if (km) it * 1000 else it }

/** Name and real distance for the two points just placed on the scale bar. */
@Composable
fun NewScaleDialog(defaultName: String, onConfirm: (String, Double) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var distance by rememberSaveable { mutableStateOf("") }
    var km by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    val meters = parseDistance(distance, km)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_scale)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    placeholder = { Text(defaultName) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = distance,
                    onValueChange = { distance = it },
                    label = { Text(stringResource(R.string.scale_distance)) },
                    singleLine = true,
                    isError = attempted && meters == null,
                    supportingText = if (attempted && meters == null) {
                        { Text(stringResource(R.string.invalid_distance)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = !km, onClick = { km = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                        Text(stringResource(R.string.meters))
                    }
                    SegmentedButton(selected = km, onClick = { km = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                        Text(stringResource(R.string.kilometers))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                attempted = true
                if (meters != null) onConfirm(name, meters)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Rename a scale, correct its distance, or remove it. */
@Composable
fun ScaleOptionsDialog(
    scale: ScaleCalibration,
    onSave: (String, Double) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(scale.id) { mutableStateOf(scale.name) }
    var distance by rememberSaveable(scale.id) { mutableStateOf(String.format(Locale.US, "%.1f", scale.meters).removeSuffix(".0")) }
    var attempted by rememberSaveable(scale.id) { mutableStateOf(false) }
    val meters = parseDistance(distance, km = false)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(scale.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = distance,
                    onValueChange = { distance = it },
                    label = { Text(stringResource(R.string.scale_distance_m)) },
                    singleLine = true,
                    isError = attempted && meters == null,
                    supportingText = if (attempted && meters == null) {
                        { Text(stringResource(R.string.invalid_distance)) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                TextButton(onClick = onRemove) { Text(stringResource(R.string.remove_scale), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                attempted = true
                if (meters != null) onSave(name, meters)
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Rename, recolour, rescale, redraw or delete one path. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PathOptionsSheet(vm: ConstructionViewModel, path: MeasurePath, state: ConstructionState, onDismiss: () -> Unit) {
    var name by rememberSaveable(path.id) { mutableStateOf(path.name) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.path_options), style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { vm.renamePath(path.id, name) }, enabled = name.isNotBlank() && name.trim() != path.name) {
                    Text(stringResource(R.string.rename))
                }
            }

            Text(stringResource(R.string.path_color), color = LabelColor)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (c in Construction.PALETTE) {
                    val chosen = c.argb == path.argb
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(c.argb))
                                .border(if (chosen) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { vm.setPathColor(path.id, c.argb) },
                        )
                        Text(c.name, style = MaterialTheme.typography.labelSmall, color = LabelColor)
                    }
                }
            }

            if (state.scales.size > 1) {
                Text(stringResource(R.string.path_scale), color = LabelColor)
                val current = Construction.scaleFor(path, state.scales)?.id
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (s in state.scales) {
                        FilterChip(selected = s.id == current, onClick = { vm.setPathScale(path.id, s.id) }, label = { Text(s.name) })
                    }
                }
            }

            HorizontalDivider()
            OutlinedButton(
                onClick = { vm.clearPoints(path.id); onDismiss() },
                enabled = path.points.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.clear_points)) }
            OutlinedButton(onClick = { vm.deletePath(path.id); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Name for saving the construction, or a new name for the open one. The suggestion starts selected. */
@Composable
fun NameDialog(title: String, initial: String, supporting: String?, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    modifier = Modifier.focusRequester(focus),
                )
                supporting?.let { Text(it, color = LabelColor, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.text) }, enabled = value.text.isNotBlank()) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
