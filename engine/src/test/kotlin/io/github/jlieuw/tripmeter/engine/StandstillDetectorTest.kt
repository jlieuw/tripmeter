package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Random

class StandstillDetectorTest {
    private val mLat = 1.0 / 111_195.0
    private val mLon = 1.0 / (111_195.0 * Math.cos(Math.toRadians(52.0)))

    private fun p(northM: Double, eastM: Double = 0.0) = GeoPoint(52.0 + northM * mLat, 5.0 + eastM * mLon)

    @Test fun still_time_counts_from_reset_without_fixes() {
        val d = StandstillDetector()
        d.reset(10_000)
        assertEquals(0L, d.stillForMs(10_000))
        assertEquals(600_000L, d.stillForMs(610_000))
    }

    @Test fun still_time_is_zero_before_any_reset() {
        assertEquals(0L, StandstillDetector().stillForMs(1_000_000))
    }

    @Test fun drift_within_the_radius_keeps_counting() {
        val d = StandstillDetector()
        d.reset(0)
        val rnd = Random(7)
        for (s in 1..600) {
            d.onFix(p((rnd.nextDouble() * 2 - 1) * 20, (rnd.nextDouble() * 2 - 1) * 20), 15.0, s * 1000L)
        }
        assertEquals(600_000L, d.stillForMs(600_000))
    }

    @Test fun driving_restarts_the_count() {
        val d = StandstillDetector()
        d.reset(0)
        // Parked 5 min, then drives north at 20 m/s for 30 s.
        d.onFix(p(0.0), 5.0, 1_000)
        d.onFix(p(1.0), 5.0, 300_000)
        for (i in 1..30) d.onFix(p(i * 20.0), 5.0, 300_000 + i * 1000L)
        assertEquals(0L, d.stillForMs(330_000))
        assertEquals(60_000L, d.stillForMs(390_000))
    }

    @Test fun slow_movement_in_small_steps_counts_as_movement() {
        val d = StandstillDetector()
        d.reset(0)
        // Walking 1.5 m/s: each step is tiny, but the distance from the anchor grows past the radius.
        for (s in 0..60) d.onFix(p(s * 1.5), 5.0, s * 1000L)
        assertEquals(true, d.stillForMs(60_000) < 30_000)
    }

    @Test fun inaccurate_fix_needs_a_larger_jump() {
        val d = StandstillDetector()
        d.reset(0)
        d.onFix(p(0.0), 40.0, 1_000)
        // 70 m away but with 40 m accuracy: within 2 × accuracy, so not movement.
        d.onFix(p(70.0), 40.0, 2_000)
        assertEquals(2_000L, d.stillForMs(2_000))
        // 70 m away with good accuracy: movement.
        d.onFix(p(70.0), 5.0, 3_000)
        assertEquals(0L, d.stillForMs(3_000))
    }

    @Test fun reset_clears_the_anchor() {
        val d = StandstillDetector()
        d.reset(0)
        d.onFix(p(0.0), 5.0, 1_000)
        d.reset(100_000)
        // The first fix after a reset only sets the anchor, even far from the old one.
        d.onFix(p(500.0), 5.0, 101_000)
        assertEquals(1_000L, d.stillForMs(101_000))
    }
}
