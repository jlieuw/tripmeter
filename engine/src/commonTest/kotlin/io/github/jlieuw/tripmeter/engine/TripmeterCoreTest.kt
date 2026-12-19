package io.github.jlieuw.tripmeter.engine

import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TripmeterCoreTest {
    private val mLat = 1.0 / 111_195.0
    private val mLon = 1.0 / (111_195.0 * cos(toRadians(52.0)))
    private val both = setOf(TripId.TRIP1, TripId.TRIP2)

    private val saved: TripsSnapshot = run {
        val t1 = TripOps.initialRunning(OdoReading(0.0, 0), GeoPoint(52.0, 5.0))
        val t2 = TripOps.setPaused(TripOps.initialRunning(OdoReading(0.0, 0), null), OdoReading(500.0, 50_000), true, null)
        TripsSnapshot(t1.snapshot(OdoReading(1234.0, 60_000)), t2.snapshot(OdoReading(9999.0, 99_000)))
    }

    private fun TripmeterCore.trip(id: TripId) = trips.getValue(id)

    @Test fun before_first_fix_restored_trips_show_saved_values_frozen() {
        val core = TripmeterCore(saved, 0)
        for (now in listOf(10L, 5_000L)) {
            val r = core.reading(now)
            assertEquals(1234.0, core.trip(TripId.TRIP1).distanceAt(r))
            assertEquals(60_000L, core.trip(TripId.TRIP1).elapsedMsAt(r))
            assertEquals(500.0, core.trip(TripId.TRIP2).distanceAt(r))
        }
    }

    @Test fun first_engine_state_binds_restored_trips_and_runs_from_there() {
        val core = TripmeterCore(saved, 0)
        core.onFix(fix(), null, null, 7_000)
        val t1 = core.trip(TripId.TRIP1)
        assertEquals(OdoReading(0.0, 7_000), t1.data!!.odoA)
        val later = core.reading(8_000)
        assertEquals(1234.0, t1.distanceAt(later))
        assertEquals(61_000L, t1.elapsedMsAt(later))
    }

    @Test fun ignored_fix_does_not_bind() {
        val core = TripmeterCore(saved, 0)
        core.onFix(fix(acc = 80.0), null, null, 7_000)
        assertEquals(PENDING_TIME_MS, core.trip(TripId.TRIP1).data!!.odoA.timeMs)
    }

    @Test fun no_snapshot_gives_running_trips_from_zero_at_first_fix() {
        val core = TripmeterCore(null, 0)
        assertTrue(core.trips.anyRunning())
        core.onFix(fix(), null, null, 7_000)
        val t = core.trip(TripId.TRIP1)
        assertTrue(t.isRunning())
        assertEquals(0.0, t.distanceAt(core.reading(7_000)))
    }

    @Test fun pending_trip_rebased_by_an_operation_is_shown_and_not_rebound() {
        val core = TripmeterCore(saved, 0)
        core.apply(setOf(TripId.TRIP1), 3_000) { t, r, geo -> TripOps.add(t, r, 10.0, geo) }
        assertEquals(1244.0, core.trip(TripId.TRIP1).distanceAt(core.reading(3_000)))
        core.onFix(fix(), null, null, 7_000)
        assertEquals(3_000L, core.trip(TripId.TRIP1).data!!.odoA.timeMs)
        assertEquals(OdoReading(0.0, 7_000), core.trip(TripId.TRIP2).data!!.odoA)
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
        assertEquals(saved, initialTrips(saved).toSnapshot(OdoReading(0.0, 123)))
    }

    @Test fun apply_returns_the_snapshot_to_save() {
        val core = TripmeterCore(saved, 0)
        val snap = core.apply(setOf(TripId.TRIP1), 3_000) { t, r, geo -> TripOps.add(t, r, 10.0, geo) }
        assertEquals(core.trips.toSnapshot(core.reading(3_000)), snap)
        assertEquals(1244.0, snap.trip1.data!!.accumulatedDistanceM)
        assertEquals(saved.trip2, snap.trip2)
    }

    @Test fun fix_moves_both_trips() {
        val core = TripmeterCore(null, 0)
        core.onFix(Fix(52.0, 5.0, 10.0, 5.0), null, null, 1_000)
        core.onFix(Fix(52.0 + 100 * mLat, 5.0, 10.0, 5.0), null, null, 11_000)
        val r = core.reading(11_000)
        val d1 = core.trip(TripId.TRIP1).distanceAt(r)
        assertTrue(d1 > 0.0)
        assertEquals(d1, core.trip(TripId.TRIP2).distanceAt(r))
        assertEquals(Fix(52.0 + 100 * mLat, 5.0, 10.0, 5.0), core.lastFix)
        assertEquals(11_000L, core.lastFixMs)
    }

    @Test fun accepted_course_sample_is_returned_and_sets_heading() {
        val core = TripmeterCore(null, 0)
        assertNull(core.onFix(fix(speed = 1.0), 90.0, 5.0, 1_000))
        assertNull(core.heading)
        assertEquals(90.0, core.onFix(fix(speed = 10.0), 90.0, 5.0, 2_000))
        assertEquals(90.0, core.heading!!, 1e-9)
    }

    @Test fun toggleReversed_trip1_leads() {
        val core = TripmeterCore(null, 0)
        core.apply(setOf(TripId.TRIP2), 1_000) { t, r, geo -> TripOps.setReversed(t, r, true, geo) }
        core.toggleReversed(2_000)
        assertTrue(core.trip(TripId.TRIP1).config.reversed)
        assertTrue(core.trip(TripId.TRIP2).config.reversed)
        core.toggleReversed(3_000)
        assertFalse(core.trip(TripId.TRIP1).config.reversed)
        assertFalse(core.trip(TripId.TRIP2).config.reversed)
    }

    @Test fun togglePaused_trip1_leads() {
        val core = TripmeterCore(null, 0)
        core.apply(setOf(TripId.TRIP2), 1_000) { t, r, geo -> TripOps.setPaused(t, r, true, geo) }
        val snap = core.togglePaused(2_000)
        assertTrue(snap.trip1.paused)
        assertTrue(snap.trip2.paused)
    }

    @Test fun execute_runs_the_planned_operations() {
        val core = TripmeterCore(saved, 0)
        val snap = core.execute(setOf(InputAction.PLUS_100), DistanceUnit.KM, DistanceUnit.KM, 1_000)
        assertEquals(1334.0, snap.trip1.data!!.accumulatedDistanceM)
        assertEquals(600.0, snap.trip2.data!!.accumulatedDistanceM)
    }

    @Test fun tick_returns_snapshot_only_while_running() {
        val core = TripmeterCore(null, 0)
        assertNotNull(core.tick(1_000))
        core.togglePaused(2_000)
        assertNull(core.tick(3_000))
    }

    private fun wander(core: TripmeterCore) {
        for (i in 0..5) core.onFix(Fix(52.0 + i * 30 * mLat, 5.0, 0.5, 5.0), null, null, 1_000L + i * 1_000L)
    }

    @Test fun stationary_filter_off_counts_slow_wander() {
        val off = TripmeterCore(null, 0).apply { setStationaryFilter(false) }
        wander(off)
        assertTrue(off.trip(TripId.TRIP1).distanceAt(off.reading(6_000)) > 0.0)
        val on = TripmeterCore(null, 0).apply { setStationaryFilter(true) }
        wander(on)
        assertEquals(0.0, on.trip(TripId.TRIP1).distanceAt(on.reading(6_000)))
    }

    @Test fun standstill_counts_from_construction() {
        val core = TripmeterCore(null, 1_000)
        assertEquals(4_000L, core.stillForMs(5_000))
        core.resetStandstill(5_000)
        assertEquals(0L, core.stillForMs(5_000))
    }

    @Test fun location_status_uses_last_fix_age() {
        val core = TripmeterCore(null, 0)
        assertEquals(LocationStatus.SEARCHING, core.locationStatus(null, 1_000))
        assertEquals(LocationStatus.DENIED, core.locationStatus(LocationStatus.DENIED, 1_000))
        core.onFix(fix(speed = 10.0, acc = 5.0), null, null, 1_000)
        assertEquals(liveLocationStatus(null, 5.0, 10.0, 20_000), core.locationStatus(null, 21_000))
    }
}
