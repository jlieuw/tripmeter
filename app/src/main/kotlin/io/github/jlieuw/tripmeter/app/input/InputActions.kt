package io.github.jlieuw.tripmeter.app.input

import io.github.jlieuw.tripmeter.app.analytics.Analytics
import io.github.jlieuw.tripmeter.app.analytics.AnalyticsEvent
import io.github.jlieuw.tripmeter.app.TripmeterRepository
import io.github.jlieuw.tripmeter.app.data.InputAction
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.engine.plan
import io.github.jlieuw.tripmeter.engine.applyTo

fun plan(actions: Set<InputAction>, s: Settings) = plan(actions, s.effectiveTrip1Unit, s.effectiveTrip2Unit)

/** Analytics value of an input action, e.g. "reset_trip1". */
fun InputAction.analyticsName(): String = name.lowercase()

object InputActions {
    /** Runs [actions]; with a [source] (e.g. "screen_tap") each action is also reported to analytics. */
    fun execute(actions: Set<InputAction>, repo: TripmeterRepository, settings: Settings, source: String? = null) {
        if (source != null) {
            actions.forEach { Analytics.event(AnalyticsEvent.TRIP_ACTION, "action" to it.analyticsName(), "source" to source) }
        }
        for ((ids, spec) in plan(actions, settings)) {
            repo.apply(ids) { t, r, geo -> spec.applyTo(t, r, geo) }
        }
    }
}
