package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OdometerTest {
    @Test fun read_caps_extrapolation_at_3s() {
        val e = OdometerEngine()
        Tracks.straightLine().filter { (_, t) -> t <= 10_000L }.forEach { (f, t) -> e.onFix(f, t) }
        val s = e.state!!
        assertEquals(s.distanceM + s.speedMps * 3.0, e.read(s.timeMs + 10_000).distanceM, 1e-9)
    }

    @Test fun read_is_monotonic() {
        val e = OdometerEngine()
        val reads = ArrayList<OdoReading>()
        for ((f, t) in Tracks.straightLine()) {
            e.onFix(f, t)
            for (k in 0 until 10) reads += e.read(t + k * 100L)
        }
        assertTrue(reads.zipWithNext().all { (a, b) -> b.distanceM >= a.distanceM })
    }

    @Test fun read_before_any_state() {
        assertEquals(OdoReading(0.0, 123L), OdometerEngine().read(123L))
    }

    @Test fun gap_commits_chord_and_speed_is_finite() {
        val e = OdometerEngine()
        val states = Tracks.withGap().mapNotNull { (f, t) -> e.onFix(f, t) }
        assertTrue(states.all { it.speedMps.isFinite() && it.speedMps >= 0 })
        assertTrue(states.zipWithNext().all { (a, b) -> b.distanceM >= a.distanceM })
        assertEquals(1000.0, states.last().distanceM, 10.0)
    }

    @Test fun started_resets_to_zero() {
        val e = OdometerEngine()
        assertEquals(0.0, e.onFix(fix(), 0)!!.distanceM, 0.0)
    }
}
