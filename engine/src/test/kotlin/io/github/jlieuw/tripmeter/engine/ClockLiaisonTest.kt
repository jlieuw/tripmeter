package io.github.jlieuw.tripmeter.engine

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClockLiaisonTest {
    @Test fun offset_simple() = assertEquals(Duration.ofSeconds(30), RallyClock.offsetFor(LocalTime.of(10, 0, 30), LocalDateTime.of(2026, 5, 1, 10, 0, 0)))
    @Test fun offset_wraps_across_midnight() = assertEquals(Duration.ofSeconds(15), RallyClock.offsetFor(LocalTime.of(0, 0, 5), LocalDateTime.of(2026, 5, 1, 23, 59, 50)))
    @Test fun offset_negative_wrap() = assertEquals(Duration.ofSeconds(-15), RallyClock.offsetFor(LocalTime.of(23, 59, 50), LocalDateTime.of(2026, 5, 2, 0, 0, 5)))
    @Test fun last_tc_nearest_occurrence_previous_day() = assertEquals(LocalDateTime.of(2026, 5, 1, 23, 50), Liaison.nearestOccurrence(LocalTime.of(23, 50), LocalDateTime.of(2026, 5, 2, 0, 5)))
    @Test fun next_tc_crosses_midnight() { val s = LiaisonState(LocalDateTime.of(2026, 5, 1, 23, 50).toEpochSecond(ZoneOffset.UTC), 0, 1800); assertEquals(LocalDateTime.of(2026, 5, 2, 0, 20), Liaison.nextTc(s)) }
    @Test fun next_tc_null_when_missing() = assertNull(Liaison.nextTc(LiaisonState(allowedSeconds = 60)))
    @Test fun seconds_to_tc_ceil_and_negative() { val n = LocalDateTime.of(2026, 5, 1, 15, 17); assertEquals(1L, Liaison.secondsToTc(n, n.minusNanos(400_000_000))); assertEquals(-5L, Liaison.secondsToTc(n, n.plusSeconds(5))) }
    @Test fun hold_repeat_schedule() { assertEquals(listOf(0, 4, 8, 12, 14, 16), (0..16).filter(HoldRepeat::firesOnTick)); assertTrue((31..40).all(HoldRepeat::firesOnTick)) }
    @Test fun next_second_alignment() = assertEquals(260L, RallyClock.msUntilNextSecond(1_000_750))
}
