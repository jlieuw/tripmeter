package io.github.jlieuw.tripmeter.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RawOdometerTest {
    @Test fun straight_line_1km() { val o = RawOdometer(); feed(o, Tracks.straightLine()); assertEquals(1000.0, o.total + lastChord(o, Tracks.straightLine()), 5.0) }
    @Test fun stationary_jitter_never_commits() { val o = RawOdometer(); val steps = feed(o, Tracks.stationary()); assertTrue(steps.none { it is RawStep.Moved && it.committed }) }
    @Test fun quarter_circle_beats_chord() { val o = RawOdometer(); feed(o, Tracks.quarterCircle()); assertTrue(o.total > 283.0) }
    @Test fun accuracy_60_ignored() { val o = RawOdometer(); o.add(fix(acc = 5.0), 0); assertEquals(RawStep.Ignored, o.add(fix(acc = 60.0), 1000)) }
    @Test fun factor_105_adds_5_percent() { val a = RawOdometer(); val b = RawOdometer().apply { factor = 1.05 }; feed(a, Tracks.straightLine()); feed(b, Tracks.straightLine()); assertEquals(a.total * 1.05, b.total, 1e-6) }
    @Test fun first_fix_started_then_reset_reanchors() { val o = RawOdometer(); assertEquals(RawStep.Started, o.add(fix(), 0)); o.resetLocation(); assertEquals(RawStep.Reanchored, o.add(fix(), 1000)) }
}
