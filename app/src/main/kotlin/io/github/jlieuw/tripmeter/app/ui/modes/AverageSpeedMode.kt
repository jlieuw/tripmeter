package io.github.jlieuw.tripmeter.app.ui.modes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.jlieuw.tripmeter.app.ui.components.AverageSpeedPanel
import io.github.jlieuw.tripmeter.app.ui.components.HLine
import io.github.jlieuw.tripmeter.app.ui.components.OrientationFlex
import io.github.jlieuw.tripmeter.app.ui.components.VLine
import io.github.jlieuw.tripmeter.app.ui.components.SpeedPanel

@Composable
fun AverageSpeedMode(
    trip1: TripUi,
    trip2: TripUi,
    averageSpeed: String,
    speed: String,
    speedUnit: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(5f).fillMaxSize()) {
            OrientationFlex(Modifier.fillMaxSize(), { TripPanel(trip1, it) }, { TripPanel(trip2, it) })
        }
        HLine()
        Row(Modifier.weight(3f).fillMaxSize()) {
            AverageSpeedPanel(averageSpeed, speedUnit, Modifier.weight(1f).fillMaxSize())
            VLine()
            SpeedPanel(speed, speedUnit, Modifier.weight(1f).fillMaxSize())
        }
    }
}
