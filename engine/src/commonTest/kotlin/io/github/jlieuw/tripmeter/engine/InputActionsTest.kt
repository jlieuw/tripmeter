package io.github.jlieuw.tripmeter.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InputActionsTest {
    private val km = DistanceUnit.KM
    private val mi = DistanceUnit.MI

    @Test fun plus10_km_both_trips() =
        assertEquals(listOf(setOf(TripId.TRIP1, TripId.TRIP2) to TripOpSpec.Add(10.0)), plan(setOf(InputAction.PLUS_10), km, km))

    @Test fun minus100_miles() =
        assertEquals(TripOpSpec.Add(-160.9344), plan(setOf(InputAction.MINUS_100), mi, mi).single().second)

    @Test fun reset_trip1_only() =
        assertEquals(listOf(setOf(TripId.TRIP1) to TripOpSpec.Reset), plan(setOf(InputAction.RESET_TRIP1), km, km))

    @Test fun mismatched_units_one_entry_per_trip() =
        assertEquals(
            listOf(setOf(TripId.TRIP1) to TripOpSpec.Add(10.0), setOf(TripId.TRIP2) to TripOpSpec.Add(16.09344)),
            plan(setOf(InputAction.PLUS_10), km, mi),
        )

    @Test fun pause_both_trips() =
        assertEquals(listOf(setOf(TripId.TRIP1, TripId.TRIP2) to TripOpSpec.TogglePause), plan(setOf(InputAction.PAUSE_TRIPS), km, km))

    @Test fun applyTo_togglePause_flips_each_trip() {
        val r = OdoReading(0.0, 0)
        val running = TripOps.initialRunning(r, null)
        val paused = TripOps.setPaused(running, r, true, null)
        assertTrue(TripOpSpec.TogglePause.applyTo(running, r, null).config.paused)
        assertFalse(TripOpSpec.TogglePause.applyTo(paused, r, null).config.paused)
    }
}
