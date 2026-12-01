package io.github.jlieuw.tripmeter.app.ui.modes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
