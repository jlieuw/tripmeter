package io.github.jlieuw.tripmeter.engine

enum class TripId { TRIP1, TRIP2 }

/** Button/gesture actions a user can bind. Android stores the names in DataStore, so keep them and their order. */
enum class InputAction { RESET_TRIP1, RESET_TRIP2, PLUS_10, PLUS_100, MINUS_10, MINUS_100, PAUSE_TRIPS }

sealed interface TripOpSpec {
    data object Reset : TripOpSpec
    data class Add(val meters: Double) : TripOpSpec
    /** Each trip flips its own current paused value. */
    data object TogglePause : TripOpSpec
}

private val BOTH = setOf(TripId.TRIP1, TripId.TRIP2)

/**
 * Turns [actions] into trip operations, in set-iteration order. Distance steps are scaled by each trip's
 * unit factor; trips sharing a factor are grouped into one entry (TRIP1 before TRIP2).
 */
fun plan(actions: Set<InputAction>, trip1Unit: DistanceUnit, trip2Unit: DistanceUnit): List<Pair<Set<TripId>, TripOpSpec>> = buildList {
    fun distance(baseM: Double) {
        val f1 = trip1Unit.factor
        val f2 = trip2Unit.factor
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

/** Applies this operation to trip [t] at odometer reading [r]; [geo] is the current position, if known. */
fun TripOpSpec.applyTo(t: Trip, r: OdoReading, geo: GeoPoint?): Trip = when (this) {
    TripOpSpec.Reset -> TripOps.reset(t, r, geo)
    is TripOpSpec.Add -> TripOps.add(t, r, meters, geo)
    TripOpSpec.TogglePause -> TripOps.setPaused(t, r, !t.config.paused, geo)
}
