package io.github.jlieuw.tripmeter.app.ui.modes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.jlieuw.tripmeter.app.ui.components.HLine
import io.github.jlieuw.tripmeter.app.ui.components.OrientationFlex
import io.github.jlieuw.tripmeter.app.ui.components.SpeedPanel
import io.github.jlieuw.tripmeter.app.ui.components.TripPanel

/** Display values of one trip panel. */
data class TripUi(
    val label: String,
    val value: String,
    val unit: String,
    val paused: Boolean = false,
    val reversed: Boolean = false,
    val hint: String? = null,
    val stopped: Boolean = false,
)

@Composable
fun TripPanel(t: TripUi, modifier: Modifier = Modifier) =
    TripPanel(t.label, t.value, t.unit, t.paused, t.reversed, t.hint, modifier, t.stopped)

@Composable
fun TripmeterMode(trip1: TripUi, trip2: TripUi, speed: String, speedUnit: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(5f).fillMaxSize()) {
            OrientationFlex(Modifier.fillMaxSize(), { TripPanel(trip1, it) }, { TripPanel(trip2, it) })
        }
        HLine()
        Box(Modifier.weight(3f).fillMaxSize()) { SpeedPanel(speed, speedUnit, Modifier.fillMaxSize()) }
    }
}
