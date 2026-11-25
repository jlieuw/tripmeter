package io.github.jlieuw.tripmeter.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jlieuw.tripmeter.app.ui.theme.AccentColor
import io.github.jlieuw.tripmeter.app.ui.theme.LabelColor
import io.github.jlieuw.tripmeter.app.ui.theme.PanelColor

@Composable
private fun PanelFrame(modifier: Modifier, onClick: (() -> Unit)?, content: @Composable () -> Unit) {
    Box(
        modifier
            .padding(3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PanelColor)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) { content() }
}

@Composable
fun TripPanel(
    label: String,
    value: String,
    unit: String,
    paused: Boolean,
    reversed: Boolean,
    hint: String?,
    modifier: Modifier = Modifier,
    stopped: Boolean = false,
) {
    PanelFrame(modifier, onClick = null) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, color = LabelColor, fontSize = 16.sp)
                    if (stopped) Text("STOPPED", color = AccentColor, fontSize = 14.sp)
                    if (paused) Text("PAUSED", color = AccentColor, fontSize = 14.sp)
                    if (reversed) Text("REVERSED", color = AccentColor, fontSize = 14.sp)
                }
                Text(unit, color = LabelColor, fontSize = 16.sp)
            }
            AutoSizeNumber(value, Modifier.weight(1f).fillMaxWidth())
            if (hint != null) {
                Text(hint, color = LabelColor, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
fun LabeledValuePanel(
    label: String,
    value: String,
    unit: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    PanelFrame(modifier, onClick) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                // Label yields space and ellipsizes; the unit always stays on one line.
                Text(
                    label, color = LabelColor, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (unit != null) {
                    Text(unit, color = LabelColor, fontSize = 16.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 4.dp))
                }
            }
            AutoSizeNumber(value, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** Secret-TC schedule: large status ("ON TIME" / "1 MIN LATE"), small exact deviation underneath. */
@Composable
fun SchedulePanel(status: String, detail: String, highlight: Boolean, modifier: Modifier = Modifier) {
    PanelFrame(modifier, onClick = null) {
        Column(Modifier.fillMaxWidth()) {
            Text("Schedule", color = LabelColor, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            AutoSizeNumber(status, Modifier.weight(1f).fillMaxWidth(), color = if (highlight) AccentColor else Color.White)
            if (detail.isNotEmpty()) {
                Text(
                    detail, color = LabelColor, fontSize = 14.sp, maxLines = 1, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun SpeedPanel(value: String, unit: String, modifier: Modifier = Modifier) =
    LabeledValuePanel("Speed", value, unit, null, modifier)

@Composable
fun AverageSpeedPanel(value: String, unit: String, modifier: Modifier = Modifier) =
    LabeledValuePanel("Average speed", value, unit, null, modifier)
