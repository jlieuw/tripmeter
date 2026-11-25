package io.github.jlieuw.tripmeter.app

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import io.github.jlieuw.tripmeter.app.location.permissionStatus
import io.github.jlieuw.tripmeter.engine.GeoPoint
import io.github.jlieuw.tripmeter.engine.LocationStatus
import io.github.jlieuw.tripmeter.engine.OdoReading
import io.github.jlieuw.tripmeter.engine.Trip
import io.github.jlieuw.tripmeter.engine.TripOps
import io.github.jlieuw.tripmeter.engine.TripsSnapshot
import io.github.jlieuw.tripmeter.engine.snapshot

class TripRestoreTest {
    private val saved: TripsSnapshot = run {
        val t1 = TripOps.initialRunning(OdoReading(0.0, 0), GeoPoint(52.0, 5.0))
        val t2 = TripOps.setPaused(TripOps.initialRunning(OdoReading(0.0, 0), null), OdoReading(500.0, 50_000), true, null)
        TripsSnapshot(t1.snapshot(OdoReading(1234.0, 60_000)), t2.snapshot(OdoReading(9999.0, 99_000)))
    }

    @Test fun before_first_fix_restored_trips_show_saved_values_frozen() {
        val trips = initialTrips(saved)
        val t1 = trips.getValue(TripId.TRIP1)
        for (r in listOf(OdoReading(0.0, 10), OdoReading(0.0, 5_000))) {
            assertEquals(1234.0, t1.distanceAt(r))
            assertEquals(60_000L, t1.elapsedMsAt(r))
        }
        assertEquals(500.0, trips.getValue(TripId.TRIP2).distanceAt(OdoReading(0.0, 5_000)))
    }

    @Test fun first_fix_binds_to_reading_and_runs_from_there() {
        val r0 = OdoReading(0.0, 7_000)
        val t1 = bindPending(initialTrips(saved).getValue(TripId.TRIP1), r0)
        assertEquals(r0, t1.data!!.odoA)
        val later = OdoReading(100.0, 8_000)
        assertEquals(1334.0, t1.distanceAt(later))
        assertEquals(61_000L, t1.elapsedMsAt(later))
    }

    @Test fun no_snapshot_gives_running_trips_from_zero_at_first_fix() {
        val r0 = OdoReading(0.0, 7_000)
        val t = bindPending(initialTrips(null).getValue(TripId.TRIP1), r0)
        assertTrue(t.isRunning())
        assertEquals(0.0, t.distanceAt(r0))
        assertEquals(50.0, t.distanceAt(OdoReading(50.0, 8_000)))
    }

    @Test fun trip_rebased_by_an_operation_is_not_rebound() {
        val pending = initialTrips(saved).getValue(TripId.TRIP1)
        val op = TripOps.add(pending, OdoReading(0.0, 3_000), 10.0, null)
        assertEquals(1244.0, op.distanceAt(OdoReading(0.0, 3_000)))
        assertSame(op, bindPending(op, OdoReading(0.0, 7_000)))
    }

    @Test fun trip_without_data_stays_without_data() {
        val t = Trip()
        assertSame(t, bindPending(t, OdoReading(0.0, 1)))
        assertFalse(t.isRunning())
    }

    @Test fun any_running() {
        val r = OdoReading(0.0, 0)
        val running = TripOps.initialRunning(r, null)
        val stopped = TripOps.stop(running, r, null)
        val paused = TripOps.setPaused(running, r, true, null)
        assertFalse(mapOf(TripId.TRIP1 to stopped, TripId.TRIP2 to paused).anyRunning())
        assertFalse(mapOf(TripId.TRIP1 to Trip(), TripId.TRIP2 to paused).anyRunning())
        assertTrue(mapOf(TripId.TRIP1 to stopped, TripId.TRIP2 to running).anyRunning())
    }

    @Test fun snapshot_of_pending_trips_round_trips_saved_values() {
        val trips = initialTrips(saved)
        assertEquals(saved, trips.toSnapshot(OdoReading(0.0, 123)))
    }

    @Test fun permission_status_decision() {
        assertEquals(LocationStatus.DISABLED, permissionStatus(false, true, true, true))
        assertNull(permissionStatus(true, true, true, true))
        assertEquals(LocationStatus.REDUCED, permissionStatus(true, false, true, true))
        assertEquals(LocationStatus.NOT_ASKED, permissionStatus(true, false, false, false))
        assertEquals(LocationStatus.DENIED, permissionStatus(true, false, false, true))
    }
}
