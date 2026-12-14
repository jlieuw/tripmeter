package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Random

class StationaryFilterTest {
    private val mLat = 1.0 / 111_195.0
    private val mLon = 1.0 / (111_195.0 * Math.cos(Math.toRadians(52.0)))

    /** Parked at (lat, lon): positions wander uniformly within ±[radius] m, Doppler speed [speed]. */
    private fun parked(
        lat: Double, lon: Double, radius: Double, acc: Double, speed: Double?,
        fromMs: Long, seconds: Int, seed: Long,
    ): List<Pair<Fix, Long>> {
        val rnd = Random(seed)
        return (0 until seconds).map { s ->
            Fix(
                lat + (rnd.nextDouble() * 2 - 1) * radius * mLat,
                lon + (rnd.nextDouble() * 2 - 1) * radius * mLon,
                speed, acc,
            ) to fromMs + s * 1000L
        }
    }

    /** Drives north at 20 m/s for [metres] starting at (lat, lon). */
    private fun drive(lat: Double, lon: Double, metres: Int, fromMs: Long): List<Pair<Fix, Long>> =
        (0..metres / 20).map { i -> Fix(lat + i * 20 * mLat, lon, 20.0, 5.0) to fromMs + i * 1000L }

    private fun OdometerEngine.feed(track: List<Pair<Fix, Long>>) = track.forEach { (f, t) -> onFix(f, t) }

    @Test fun parked_with_small_wobble_adds_no_distance() {
        val e = OdometerEngine(stationaryBelowMps = 1.0)
        e.feed(parked(52.0, 5.0, 8.0, 10.0, 0.3, 0, 600, 1))
        assertEquals(0.0, e.state!!.distanceM, 0.0)
        assertEquals(0.0, e.read(600_000).distanceM, 0.0)
    }

    @Test fun parked_with_wobble_larger_than_reported_accuracy_adds_no_distance() {
        // Without the filter this scenario adds kilometres while standing still.
        val unfiltered = OdometerEngine().apply { feed(parked(52.0, 5.0, 15.0, 20.0, 0.5, 0, 600, 1)) }
        assertTrue(unfiltered.state!!.distanceM > 1000.0)
        val e = OdometerEngine(stationaryBelowMps = 1.0)
        e.feed(parked(52.0, 5.0, 15.0, 20.0, 0.5, 0, 600, 1))
        assertEquals(0.0, e.state!!.distanceM, 0.0)
    }

    @Test fun driving_is_unchanged_by_the_filter() {
        val plain = OdometerEngine().apply { feed(Tracks.straightLine()) }
        val filtered = OdometerEngine(stationaryBelowMps = 1.0).apply { feed(Tracks.straightLine()) }
        assertEquals(plain.state, filtered.state)
    }

    @Test fun stop_and_go_counts_only_the_driving() {
        val e = OdometerEngine(stationaryBelowMps = 1.0)
        e.feed(drive(52.0, 5.0, 500, 0))
        val stopLat = 52.0 + 500 * mLat
        val beforeStop = e.read(25_000).distanceM
        e.feed(parked(stopLat, 5.0, 8.0, 10.0, 0.2, 26_000, 120, 3))
        assertEquals(beforeStop, e.read(146_000).distanceM, 0.0) // nothing added while parked
        assertEquals(0.0, e.state!!.speedMps, 0.0)
        e.feed(drive(stopLat, 5.0, 500, 147_000))
        assertEquals(1000.0, e.state!!.distanceM, 10.0)
    }

    @Test fun fixes_without_speed_are_not_filtered() {
        val plain = OdometerEngine().apply { feed(parked(52.0, 5.0, 8.0, 10.0, null, 0, 300, 5)) }
        val filtered = OdometerEngine(stationaryBelowMps = 1.0).apply { feed(parked(52.0, 5.0, 8.0, 10.0, null, 0, 300, 5)) }
        assertEquals(plain.state, filtered.state)
    }

    @Test fun first_fix_starts_the_odometer_even_when_stationary() {
        val e = OdometerEngine(stationaryBelowMps = 1.0)
        assertEquals(OdoFix(0.0, 0.0, 0), e.onFix(Fix(52.0, 5.0, 0.0, 5.0), 0))
    }
}
