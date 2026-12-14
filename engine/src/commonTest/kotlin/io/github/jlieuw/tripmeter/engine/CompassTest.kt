package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CompassTest {
    private fun near(expected: Double, actual: Double?, tol: Double = 1e-6) {
        val a = actual ?: error("expected $expected, got null")
        val d = Compass.normalize(a - expected).let { if (it > 180) 360 - it else it }
        assertTrue(d <= tol, "expected $expected, got $a")
    }

    @Test fun normalize() { assertEquals(350.0, Compass.normalize(-10.0)); assertEquals(0.0, Compass.normalize(360.0)); assertEquals(5.0, Compass.normalize(725.0)) }
    @Test fun circular_mean_wraps() = near(0.0, Compass.circularMean(listOf(359.0, 1.0)))
    @Test fun circular_mean_plain() = near(20.0, Compass.circularMean(listOf(10.0, 20.0, 30.0)))
    @Test fun circular_mean_empty_is_null() = assertNull(Compass.circularMean(emptyList()))
    @Test fun spread_small_for_tight_samples() = assertTrue(Compass.circularSpreadDeg(listOf(15.0, 16.0, 17.0)) < 1.5)

    @Test fun ray_a() { assertEquals(0.0, RayDiagram.A.angleDeg(1)); assertEquals(90.0, RayDiagram.A.angleDeg(3)); assertEquals(180.0, RayDiagram.A.angleDeg(5)); assertEquals(270.0, RayDiagram.A.angleDeg(7)) }
    @Test fun ray_b() { assertEquals(22.5, RayDiagram.B.angleDeg(1)); assertEquals(112.5, RayDiagram.B.angleDeg(3)); assertEquals(337.5, RayDiagram.B.angleDeg(8)) }

    @Test fun magnetic_uses_offset_when_calibrated() = near(19.0, Compass.magnetic(10.0, declinationDeg = -15.0, offsetDeg = 9.0))
    @Test fun magnetic_uses_declination_otherwise() = near(25.0, Compass.magnetic(10.0, declinationDeg = -15.0, offsetDeg = null))
    @Test fun magnetic_wraps() = near(355.0, Compass.magnetic(5.0, declinationDeg = 10.0, offsetDeg = null))

    @Test fun calibration_offset() = near(3.0, Compass.calibrationOffset(listOf(12.0, 13.0, 14.0, 13.0, 13.0), 16.0))
    @Test fun calibration_offset_is_signed() = assertEquals(-4.0, Compass.calibrationOffset(listOf(20.0, 20.0, 20.0, 20.0, 20.0), 16.0)!!, 1e-9)
    @Test fun calibration_needs_five_samples() = assertNull(Compass.calibrationOffset(listOf(13.0, 13.0, 13.0, 13.0), 16.0))

    @Test fun tracker_starts_without_heading() { val t = HeadingTracker(); assertFalse(t.hasHeading); assertNull(t.heading) }

    @Test fun tracker_valid_sample_sets_heading() {
        val t = HeadingTracker()
        assertTrue(t.onSample(0, speedMps = 10.0, bearingDeg = 182.0, bearingAccuracyDeg = 2.0))
        near(182.0, t.heading)
    }

    @Test fun frozen_when_slow() {
        val t = HeadingTracker()
        t.onSample(0, 10.0, 182.0, 2.0)
        assertFalse(t.onSample(5_000, 0.5, 260.0, 40.0))
        near(182.0, t.heading)
        assertTrue(t.hasHeading)
    }

    @Test fun rejects_poor_bearing_accuracy() {
        val t = HeadingTracker()
        t.onSample(0, 10.0, 182.0, 2.0)
        assertFalse(t.onSample(5_000, 10.0, 90.0, 20.0))
        near(182.0, t.heading)
    }

    @Test fun accepts_missing_accuracy() {
        val t = HeadingTracker()
        assertTrue(t.onSample(0, 10.0, 45.0, null))
        near(45.0, t.heading)
    }

    @Test fun ignores_missing_bearing_or_speed() {
        val t = HeadingTracker()
        assertFalse(t.onSample(0, null, 45.0, 1.0))
        assertFalse(t.onSample(0, 10.0, null, 1.0))
        assertNull(t.heading)
    }

    @Test fun averages_recent_window_only() {
        val t = HeadingTracker()
        t.onSample(0, 10.0, 90.0, 2.0)
        t.onSample(1_000, 10.0, 100.0, 2.0)
        near(95.0, t.heading)
        t.onSample(4_000, 10.0, 180.0, 2.0) // the older samples are outside the 2 s window
        near(180.0, t.heading)
    }

    @Test fun reset_clears() { val t = HeadingTracker(); t.onSample(0, 10.0, 45.0, 1.0); t.reset(); assertNull(t.heading) }

    @Test fun format_heading() { assertEquals("005°", Format.heading(5.4)); assertEquals("000°", Format.heading(359.6)); assertEquals("182°", Format.heading(182.0)) }
}
