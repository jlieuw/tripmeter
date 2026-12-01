package io.github.jlieuw.tripmeter.app.input

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.TripmeterRepository
import io.github.jlieuw.tripmeter.app.data.InputAction
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.engine.TripOps

sealed interface TripOpSpec {
    data object Reset : TripOpSpec
    data class Add(val meters: Double) : TripOpSpec
    /** Each trip flips its own current paused value. */
    data object TogglePause : TripOpSpec
}

private fun Settings.factorOf(id: TripId): Double =
    (if (id == TripId.TRIP1) effectiveTrip1Unit else effectiveTrip2Unit).factor

private val BOTH = setOf(TripId.TRIP1, TripId.TRIP2)

/**
 * Turns [actions] into trip operations, in set-iteration order. Distance steps are scaled by each trip's
 * effective unit factor; trips sharing a factor are grouped into one entry (TRIP1 before TRIP2).
 */
fun plan(actions: Set<InputAction>, s: Settings): List<Pair<Set<TripId>, TripOpSpec>> = buildList {
    fun distance(baseM: Double) {
        val f1 = s.factorOf(TripId.TRIP1)
        val f2 = s.factorOf(TripId.TRIP2)
        if (f1 == f2) {
            add(BOTH to TripOpSpec.Add(baseM * f1))
        } else {
            add(setOf(TripId.TRIP1) to TripOpSpec.Add(baseM * f1))
            add(setOf(TripId.TRIP2) to TripOpSpec.Add(baseM * f2))
        }
    }
    for (a in actions) when (a) {
        InputAction.RESET_TRIP1 -> add(setOf(TripId.TRIP1) to TripOpSpec.Reset)
        InputAction.RESET_TRIP2 -> add(setOf(TripId.TRIP2) to TripOpSpec.Reset)
        InputAction.PLUS_10 -> distance(10.0)
        InputAction.PLUS_100 -> distance(100.0)
        InputAction.MINUS_10 -> distance(-10.0)
        InputAction.MINUS_100 -> distance(-100.0)
        InputAction.PAUSE_TRIPS -> add(BOTH to TripOpSpec.TogglePause)
    }
}

/** Analytics value of an input action, e.g. "reset_trip1". */
fun InputAction.analyticsName(): String = name.lowercase()

object InputActions {
    /** Runs [actions]; with a [source] (e.g. "screen_tap") each action is also reported to analytics. */
    fun execute(actions: Set<InputAction>, repo: TripmeterRepository, settings: Settings, source: String? = null) {
        if (source != null) {
            actions.forEach { Analytics.event(AnalyticsEvent.TRIP_ACTION, "action" to it.analyticsName(), "source" to source) }
        }
        for ((ids, spec) in plan(actions, settings)) {
            repo.apply(ids) { t, r, geo ->
                when (spec) {
                    TripOpSpec.Reset -> TripOps.reset(t, r, geo)
                    is TripOpSpec.Add -> TripOps.add(t, r, spec.meters, geo)
                    TripOpSpec.TogglePause -> TripOps.setPaused(t, r, !t.config.paused, geo)
                }
            }
        }
    }
}
