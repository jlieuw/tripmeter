package io.github.jlieuw.tripmeter.app.ui.controls

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import io.github.jlieuw.tripmeter.app.input.analyticsName
import androidx.compose.ui.res.stringResource
import io.github.jlieuw.tripmeter.app.R
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.TripmeterRepository
import io.github.jlieuw.tripmeter.app.data.InputAction
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.app.input.InputActions
import io.github.jlieuw.tripmeter.app.ui.components.HLine
import io.github.jlieuw.tripmeter.app.ui.theme.AccentColor
import io.github.jlieuw.tripmeter.app.ui.theme.LabelColor
import io.github.jlieuw.tripmeter.engine.HoldRepeat
import io.github.jlieuw.tripmeter.engine.TripOps

/** Reverse · − · Pauze · +, acting on both trips. */
@Composable
fun TripToolbar(
    repo: TripmeterRepository,
    settings: Settings,
    modifier: Modifier = Modifier,
) {
    val trips by repo.trips.collectAsState()
    val reversed = trips[TripId.TRIP1]?.config?.reversed == true
    val paused = trips[TripId.TRIP1]?.config?.paused == true

    Column(modifier.fillMaxWidth()) {
        HLine()
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ToolbarButton(stringResource(R.string.reverse), reversed, onClick = {
                // Both trips take the same value: if they differ, Trip 1 leads.
                val target = !(trips.getValue(TripId.TRIP1).config.reversed)
                Analytics.event(AnalyticsEvent.TRIP_ACTION, "action" to "reverse", "source" to "toolbar_tap")
                repo.apply(setOf(TripId.TRIP1, TripId.TRIP2)) { t, r, geo -> TripOps.setReversed(t, r, target, geo) }
            })
            HoldButton("−", settings, InputAction.MINUS_10, InputAction.MINUS_100, repo)
            ToolbarButton(stringResource(R.string.pause), paused, onClick = {
                val target = !(trips.getValue(TripId.TRIP1).config.paused)
                Analytics.event(AnalyticsEvent.TRIP_ACTION, "action" to "pause_trips", "source" to "toolbar_tap")
                repo.apply(setOf(TripId.TRIP1, TripId.TRIP2)) { t, r, geo -> TripOps.setPaused(t, r, target, geo) }
            })
            HoldButton("+", settings, InputAction.PLUS_10, InputAction.PLUS_100, repo)
        }
    }
}

/**
 * `clickable` keeps an in-progress press alive when [onClick] changes (it captures the trips map,
 * which changes on every fix), and gives ripple feedback and the Button role.
 */
@Composable
private fun RowScope.ToolbarButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (active) AccentColor else LabelColor, fontSize = 14.sp) }
}

/**
 * Tap (released before the long-press timeout) applies [tap] once. Holding past the timeout starts a
 * coroutine that ticks every [HoldRepeat.TICK_MS] from tick 0 and applies [hold] when it fires; it
 * is cancelled on release. A tap therefore never also fires the hold step.
 */
@Composable
private fun RowScope.HoldButton(label: String, settings: Settings, tap: InputAction, hold: InputAction, repo: TripmeterRepository) {
    val s by rememberUpdatedState(settings)
    val scope = rememberCoroutineScope()
    val timeout = LocalViewConfiguration.current.longPressTimeoutMillis
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier.weight(1f).heightIn(min = 48.dp)
            .indication(interactions, LocalIndication.current)
            .semantics { role = Role.Button }
            .pointerInput(tap, hold) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // Press feedback only: the tap-vs-hold logic below is unchanged.
                    val press = PressInteraction.Press(down.position)
                    interactions.tryEmit(press)
                    try {
                        // null = timed out (still down), Unit = cancelled, else the up change.
                        val up: Any? = withTimeoutOrNull(timeout) { waitForUpOrCancellation() ?: Unit }
                        when (up) {
                            null -> { // still down after the timeout: hold-repeat
                                // One event per hold, not per repeat step.
                                Analytics.event(AnalyticsEvent.TRIP_ACTION, "action" to hold.analyticsName(), "source" to "toolbar_hold")
                                val job = scope.launch {
                                    var i = 0
                                    while (true) {
                                        if (HoldRepeat.firesOnTick(i)) InputActions.execute(setOf(hold), repo, s)
                                        i++
                                        delay(HoldRepeat.TICK_MS)
                                    }
                                }
                                try { waitForUpOrCancellation() } finally { job.cancel() }
                            }
                            Unit -> Unit // cancelled before the timeout: nothing
                            else -> InputActions.execute(setOf(tap), repo, s, "toolbar_tap")
                        }
                    } finally {
                        interactions.tryEmit(PressInteraction.Release(press))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) { Text(label, color = LabelColor, fontSize = 24.sp) }
}
