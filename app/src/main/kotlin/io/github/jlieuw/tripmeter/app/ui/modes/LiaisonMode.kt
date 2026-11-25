package io.github.jlieuw.tripmeter.app.ui.modes

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.jlieuw.tripmeter.app.ui.components.LabeledValuePanel
import io.github.jlieuw.tripmeter.app.ui.components.SchedulePanel
import io.github.jlieuw.tripmeter.app.ui.components.SpeedPanel

/** Display values of the liaison rows A and B, plus the recommended average for row D. */
data class LiaisonUi(
    val lastTc: String,
    val allowed: String,
    val nextTc: String,
    val countdown: String,
    val countdownSet: Boolean,
    /** Average speed required from now on to cover the remaining ideal distance by Next TC, or "–". */
    val recommended: String,
    /** Ideal distance in Trip 2's unit, or "–". */
    val idealDistance: String,
    val idealDistanceUnit: String?,
    /** Secret-TC status ("ON TIME" / "1 MIN EARLY" / "–"), exact deviation, and whether a point would be lost. */
    val schedule: String,
    val scheduleDetail: String,
    val scheduleOff: Boolean,
)

@Composable
fun LiaisonMode(
    liaison: LiaisonUi,
    trip1: TripUi,
    trip2: TripUi,
    averageSpeed: String,
    speed: String,
    speedUnit: String,
    onOpenTimeControls: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rowsAB: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Row(Modifier.weight(1f).fillMaxSize()) {
                LabeledValuePanel("Last TC", liaison.lastTc, null, onOpenTimeControls, Modifier.weight(1f).fillMaxSize())
                LabeledValuePanel("Allowed", liaison.allowed, null, onOpenTimeControls, Modifier.weight(1f).fillMaxSize())
                LabeledValuePanel("Next TC", liaison.nextTc, null, onOpenTimeControls, Modifier.weight(1f).fillMaxSize())
            }
            Row(Modifier.weight(1f).fillMaxSize()) {
                LabeledValuePanel(
                    "Time to TC", liaison.countdown, null,
                    if (liaison.countdownSet) null else onOpenTimeControls,
                    Modifier.weight(1f).fillMaxSize(),
                )
                // Schedule gets the most room: it carries the penalty warning.
                LabeledValuePanel(
                    "Ideal dist", liaison.idealDistance, liaison.idealDistanceUnit, onOpenTimeControls,
                    Modifier.weight(0.8f).fillMaxSize(),
                )
                SchedulePanel(liaison.schedule, liaison.scheduleDetail, liaison.scheduleOff, Modifier.weight(1.2f).fillMaxSize())
            }
        }
    }
    val rowsCD: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Row(Modifier.weight(1f).fillMaxSize()) {
                TripPanel(trip1, Modifier.weight(1f).fillMaxSize())
                TripPanel(trip2, Modifier.weight(1f).fillMaxSize())
            }
            Row(Modifier.weight(1f).fillMaxSize()) {
                // Short labels: three panels share the row.
                LabeledValuePanel("Average", averageSpeed, speedUnit, null, Modifier.weight(1f).fillMaxSize())
                LabeledValuePanel("Rec. avg", liaison.recommended, speedUnit, null, Modifier.weight(1f).fillMaxSize())
                SpeedPanel(speed, speedUnit, Modifier.weight(1f).fillMaxSize())
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxHeight > maxWidth) {
            Column(Modifier.fillMaxSize()) {
                rowsAB(Modifier.weight(3f).fillMaxSize())
                rowsCD(Modifier.weight(4f).fillMaxSize())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                rowsAB(Modifier.weight(1f).fillMaxSize())
                rowsCD(Modifier.weight(1f).fillMaxSize())
            }
        }
    }
}
