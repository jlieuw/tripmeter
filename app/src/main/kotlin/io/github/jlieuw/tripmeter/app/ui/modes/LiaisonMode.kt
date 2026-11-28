package io.github.jlieuw.tripmeter.app.ui.modes

import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.jlieuw.tripmeter.app.ui.components.HLine
import io.github.jlieuw.tripmeter.app.ui.components.LabeledValuePanel
import io.github.jlieuw.tripmeter.app.ui.components.VLine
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
    /** Secret-TC status ("OP TIJD" / "1 VROEG" / "–"), exact deviation, and whether a point would be lost. */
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
                LabeledValuePanel(stringResource(R.string.last_tc), liaison.lastTc, null, onOpenTimeControls, Modifier.weight(1f).fillMaxSize())
                VLine()
                LabeledValuePanel(stringResource(R.string.allowed), liaison.allowed, null, onOpenTimeControls, Modifier.weight(1f).fillMaxSize())
                VLine()
                LabeledValuePanel(stringResource(R.string.next_tc), liaison.nextTc, null, onOpenTimeControls, Modifier.weight(1f).fillMaxSize())
            }
            HLine()
            Row(Modifier.weight(1f).fillMaxSize()) {
                LabeledValuePanel(
                    stringResource(R.string.time_to_tc), liaison.countdown, null,
                    if (liaison.countdownSet) null else onOpenTimeControls,
                    Modifier.weight(1f).fillMaxSize(),
                )
                VLine()
                // Schedule gets the most room: it carries the penalty warning. The narrow ideal-distance
                // panel gets a short label with the unit in it, so nothing is cut off.
                LabeledValuePanel(
                    liaison.idealDistanceUnit?.let { stringResource(R.string.ideal_short_with_unit, it) }
                        ?: stringResource(R.string.ideal_short),
                    liaison.idealDistance, null, onOpenTimeControls,
                    Modifier.weight(0.8f).fillMaxSize(),
                )
                VLine()
                SchedulePanel(liaison.schedule, liaison.scheduleDetail, liaison.scheduleOff, Modifier.weight(1.2f).fillMaxSize())
            }
        }
    }
    val rowsCD: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Row(Modifier.weight(1f).fillMaxSize()) {
                TripPanel(trip1, Modifier.weight(1f).fillMaxSize())
                VLine()
                TripPanel(trip2, Modifier.weight(1f).fillMaxSize())
            }
            HLine()
            Row(Modifier.weight(1f).fillMaxSize()) {
                // Short labels: three panels share the row.
                LabeledValuePanel(stringResource(R.string.average), averageSpeed, speedUnit, null, Modifier.weight(1f).fillMaxSize())
                VLine()
                LabeledValuePanel(stringResource(R.string.recommended_average), liaison.recommended, speedUnit, null, Modifier.weight(1f).fillMaxSize())
                VLine()
                SpeedPanel(speed, speedUnit, Modifier.weight(1f).fillMaxSize())
            }
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxHeight > maxWidth) {
            Column(Modifier.fillMaxSize()) {
                rowsAB(Modifier.weight(3f).fillMaxSize())
                HLine()
                rowsCD(Modifier.weight(4f).fillMaxSize())
            }
        } else {
            Row(Modifier.fillMaxSize()) {
                rowsAB(Modifier.weight(1f).fillMaxSize())
                VLine()
                rowsCD(Modifier.weight(1f).fillMaxSize())
            }
        }
    }
}
