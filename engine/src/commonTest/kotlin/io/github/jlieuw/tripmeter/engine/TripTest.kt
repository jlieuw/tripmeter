package io.github.jlieuw.tripmeter.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TripTest {
    private fun r(d: Double, t: Long) = OdoReading(d, t)

    @Test fun running_trip_follows_odometer() { val t = TripOps.initialRunning(r(100.0, 0), null); assertEquals(250.0, t.distanceAt(r(350.0, 10_000)), 1e-9) }
    @Test fun reversed_counts_down_from_set_value() { var t = TripOps.initialRunning(r(0.0, 0), null); t = TripOps.set(t, r(0.0, 0), 1000.0, null, null); t = TripOps.setReversed(t, r(0.0, 0), true, null); assertEquals(700.0, t.distanceAt(r(300.0, 1)), 1e-9); assertEquals(-200.0, t.distanceAt(r(1200.0, 2)), 1e-9) }
    @Test fun add_is_not_sign_aware_when_reversed() { var t = TripOps.setReversed(TripOps.initialRunning(r(0.0, 0), null), r(0.0, 0), true, null); t = TripOps.add(t, r(0.0, 0), 10.0, null); assertEquals(10.0, t.distanceAt(r(0.0, 0)), 1e-9) }
    @Test fun paused_freezes_distance_and_time() { val t = TripOps.setPaused(TripOps.initialRunning(r(0.0, 0), null), r(50.0, 5_000), true, null); assertEquals(50.0, t.distanceAt(r(500.0, 60_000)), 1e-9); assertEquals(5_000, t.elapsedMsAt(r(500.0, 60_000))) }
    @Test fun unpause_does_not_count_paused_distance() { var t = TripOps.setPaused(TripOps.initialRunning(r(0.0, 0), null), r(50.0, 5_000), true, null); t = TripOps.setPaused(t, r(500.0, 60_000), false, null); assertEquals(60.0, t.distanceAt(r(510.0, 61_000)), 1e-9) }
    @Test fun average_speed() { val t = TripOps.initialRunning(r(0.0, 0), null); assertEquals(20.0, t.averageSpeedMpsAt(r(200.0, 10_000)), 1e-9) }
    @Test fun average_speed_zero_elapsed() = assertEquals(0.0, TripOps.initialRunning(r(0.0, 0), null).averageSpeedMpsAt(r(0.0, 0)), 0.0)
    @Test fun set_with_elapsed_sets_time() { val t = TripOps.set(TripOps.initialRunning(r(0.0, 0), null), r(0.0, 0), 1000.0, 50_000, null); assertEquals(50_000, t.elapsedMsAt(r(0.0, 0))) }
    @Test fun reset_keeps_stopped_and_clears_max() { var t = TripOps.stop(TripOps.onPosition(TripOps.initialRunning(r(0.0, 0), null), GeoPoint(52.0, 5.0), 30.0), r(10.0, 1), null); t = TripOps.reset(t, r(20.0, 2), null); assertTrue(t.data!!.stopped); assertNull(t.data!!.maxSpeedMps); assertEquals(0.0, t.distanceAt(r(99.0, 3)), 0.0) }
    @Test fun max_speed_only_when_running_and_not_paused() { var t = TripOps.setPaused(TripOps.initialRunning(r(0.0, 0), null), r(0.0, 0), true, null); t = TripOps.onPosition(t, GeoPoint(52.0, 5.0), 40.0); assertNull(t.data!!.maxSpeedMps) }
    @Test fun snapshot_restore_preserves_reversed_paused_value() { var t = TripOps.set(TripOps.initialRunning(r(0.0, 0), null), r(0.0, 0), 1234.0, null, null); t = TripOps.setReversed(t, r(0.0, 0), true, null); t = TripOps.setPaused(t, r(100.0, 1000), true, null); val json = Json.encodeToString(t.snapshot(r(100.0, 1000))); val back = Json.decodeFromString<TripSnapshot>(json).restore(r(0.0, 0)); assertEquals(1134.0, back.distanceAt(r(0.0, 0)), 1e-9); assertTrue(back.config.reversed && back.config.paused); assertEquals(1134.0, back.distanceAt(r(500.0, 5000)), 1e-9) }
    @Test fun restored_running_trip_continues_from_saved_value() { val s = TripOps.initialRunning(r(0.0, 0), null).snapshot(r(300.0, 1000)); val back = s.restore(r(0.0, 0)); assertEquals(350.0, back.distanceAt(r(50.0, 2000)), 1e-9) }
    @Test fun reset_sets_geoA_to_current_geo_or_null() {
        val g1 = GeoPoint(52.0, 5.0); val g2 = GeoPoint(53.0, 6.0)
        var t = TripOps.initialRunning(r(0.0, 0), g1)
        t = TripOps.reset(t, r(10.0, 1), g2)
        assertEquals(g2, t.data!!.geoA)
        t = TripOps.reset(t, r(20.0, 2), null)
        assertNull(t.data!!.geoA)
    }
    @Test fun start_clears_geoB_and_sets_geoA() {
        val g1 = GeoPoint(52.0, 5.0); val g2 = GeoPoint(53.0, 6.0)
        var t = TripOps.initialRunning(r(0.0, 0), null)
        t = TripOps.stop(t, r(10.0, 1), g1)
        assertEquals(g1, t.data!!.geoB)
        t = TripOps.start(t, r(20.0, 2), g2)
        assertNull(t.data!!.geoB)
        assertEquals(g2, t.data!!.geoA)
    }
}
