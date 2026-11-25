package io.github.jlieuw.tripmeter.app.input

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import io.github.jlieuw.tripmeter.app.TripId
import io.github.jlieuw.tripmeter.app.data.InputAction
import io.github.jlieuw.tripmeter.app.data.Settings
import io.github.jlieuw.tripmeter.engine.DistanceUnit

class InputActionsTest {
    @Test fun plus10_km_both_trips() =
        assertEquals(listOf(setOf(TripId.TRIP1, TripId.TRIP2) to TripOpSpec.Add(10.0)), plan(setOf(InputAction.PLUS_10), Settings()))

    @Test fun minus100_miles() =
        assertEquals(TripOpSpec.Add(-160.9344), plan(setOf(InputAction.MINUS_100), Settings(distanceUnit = DistanceUnit.MI)).single().second)

    @Test fun reset_trip1_only() =
        assertEquals(listOf(setOf(TripId.TRIP1) to TripOpSpec.Reset), plan(setOf(InputAction.RESET_TRIP1), Settings()))

    @Test fun mismatched_units_one_entry_per_trip() =
        assertEquals(
            listOf(setOf(TripId.TRIP1) to TripOpSpec.Add(10.0), setOf(TripId.TRIP2) to TripOpSpec.Add(16.09344)),
            plan(setOf(InputAction.PLUS_10), Settings(trip2Unit = DistanceUnit.MI)),
        )

    @Test fun pause_both_trips() =
        assertEquals(listOf(setOf(TripId.TRIP1, TripId.TRIP2) to TripOpSpec.TogglePause), plan(setOf(InputAction.PAUSE_TRIPS), Settings()))
}
