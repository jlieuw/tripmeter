package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CalibrationTest {
    @Test fun press_point_interpolates() { val p = Calibration.pressPoint(500, TimedPoint(GeoPoint(52.0, 5.0), 0), TimedPoint(GeoPoint(52.001, 5.0), 1000))!!; assertEquals(52.0005, p.lat, 1e-9) }
    @Test fun press_point_clamps() = assertEquals(52.001, Calibration.pressPoint(2000, TimedPoint(GeoPoint(52.0, 5.0), 0), TimedPoint(GeoPoint(52.001, 5.0), 1000))!!.lat, 1e-9)
    @Test fun press_point_gap_over_3s_uses_before() = assertEquals(52.0, Calibration.pressPoint(0, TimedPoint(GeoPoint(52.0, 5.0), 0), TimedPoint(GeoPoint(52.001, 5.0), 4000))!!.lat, 1e-9)
    @Test fun press_point_only_after() = assertEquals(52.001, Calibration.pressPoint(0, null, TimedPoint(GeoPoint(52.001, 5.0), 100))!!.lat, 1e-9)
    @Test fun factor_maths() { assertEquals(1.0526, Calibration.factor(1.0, 950.0)!!, 0.0); assertNull(Calibration.factor(0.0, 950.0)); assertTrue(Calibration.outOfRange(1.25)); assertFalse(Calibration.outOfRange(1.2)) }
    @Test fun gps_status() { assertEquals(GpsStatus.READY, gpsStatusOf(true, 5.0, 0.0, 20_000)); assertEquals(GpsStatus.WEAK, gpsStatusOf(true, 15.0, 0.0, 0)); assertEquals(GpsStatus.NONE, gpsStatusOf(true, 5.0, 10.0, 11_000)); assertEquals(GpsStatus.WEAK, gpsStatusOf(true, 5.0, 10.0, 5_000)); assertEquals(GpsStatus.NONE, gpsStatusOf(false, 5.0, 0.0, 0)) }
    @Test fun live_status() { assertEquals(LocationStatus.OK, liveLocationStatus(null, 10.0, 5.0, 1000)); assertEquals(LocationStatus.POOR, liveLocationStatus(null, 30.0, 5.0, 1000)); assertEquals(LocationStatus.UNAVAILABLE, liveLocationStatus(null, 5.0, 5.0, 11_000)); assertEquals(LocationStatus.DENIED, liveLocationStatus(LocationStatus.DENIED, null, null, null)) }

    @Test fun session_measures_straight_line() {
        var now = 0L
        val session = CalibrationSession { now }
        assertEquals(CalibrationPhase.READY, session.phase.value)
        val track = Tracks.straightLine()
        session.start()
        assertEquals(CalibrationPhase.DRIVING, session.phase.value)
        for ((f, t) in track) { now = t; session.onFix(f, t) }
        assertEquals(1000.0, session.measuredM, 5.0)
        session.stop()
        val (lf, lt) = track.last()
        val extra = lf.copy(lat = lf.lat + Math.toDegrees(20.0 / Geo.EARTH_RADIUS_M))
        now = lt + 1000; session.onFix(extra, now)
        session.finish()
        assertEquals(1000.0, session.measuredM, 5.0)
        assertEquals(CalibrationPhase.RESULT, session.phase.value)
        assertEquals(0L, session.startedAtMs)
        session.discard()
        assertEquals(CalibrationPhase.READY, session.phase.value)
        assertNull(session.startedAtMs)
    }
}
