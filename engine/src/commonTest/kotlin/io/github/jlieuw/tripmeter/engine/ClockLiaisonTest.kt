package io.github.jlieuw.tripmeter.engine

import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.milliseconds

class ClockLiaisonTest {
    @Test fun offset_simple() = assertEquals((30).seconds, RallyClock.offsetFor(LocalTime(10, 0, 30), LocalDateTime(2026, 5, 1, 10, 0, 0)))
    @Test fun offset_wraps_across_midnight() = assertEquals((15).seconds, RallyClock.offsetFor(LocalTime(0, 0, 5), LocalDateTime(2026, 5, 1, 23, 59, 50)))
    @Test fun offset_negative_wrap() = assertEquals((-15).seconds, RallyClock.offsetFor(LocalTime(23, 59, 50), LocalDateTime(2026, 5, 2, 0, 0, 5)))
    @Test fun minute_offset_simple() = assertEquals((10).minutes, RallyClock.minuteOffsetFor(LocalTime(10, 10), LocalDateTime(2026, 5, 1, 10, 0, 37)))
    @Test fun minute_offset_ignores_seconds() = assertEquals((1).minutes, RallyClock.minuteOffsetFor(LocalTime(10, 0, 45), LocalDateTime(2026, 5, 1, 9, 59, 58)))
    @Test fun minute_offset_zero_keeps_phone_seconds() = assertEquals(Duration.ZERO, RallyClock.minuteOffsetFor(LocalTime(10, 0), LocalDateTime(2026, 5, 1, 10, 0, 59, 999_000_000)))
    @Test fun minute_offset_wraps_forward() = assertEquals((7).minutes, RallyClock.minuteOffsetFor(LocalTime(0, 5), LocalDateTime(2026, 5, 1, 23, 58, 30)))
    @Test fun minute_offset_wraps_backward() = assertEquals((-7).minutes, RallyClock.minuteOffsetFor(LocalTime(23, 55), LocalDateTime(2026, 5, 2, 0, 2, 10)))
    @Test fun ipt0_offset_equipe() = assertEquals((-10).minutes, RallyClock.ipt0Offset(Duration.ZERO, 10, 0))
    @Test fun ipt0_offset_late_goes_back() = assertEquals((-6).minutes, RallyClock.ipt0Offset((5).minutes, 10, 1))
    @Test fun ipt0_offset_early_goes_forward() = assertEquals((2).minutes, RallyClock.ipt0Offset(Duration.ZERO, 0, -2))
    @Test fun last_tc_nearest_occurrence_previous_day() = assertEquals(LocalDateTime(2026, 5, 1, 23, 50), Liaison.nearestOccurrence(LocalTime(23, 50), LocalDateTime(2026, 5, 2, 0, 5)))
    @Test fun next_tc_crosses_midnight() { val s = LiaisonState(LocalDateTime(2026, 5, 1, 23, 50).toInstant(TimeZone.UTC).epochSeconds, 0, 1800); assertEquals(LocalDateTime(2026, 5, 2, 0, 20), Liaison.nextTc(s)) }
    @Test fun next_tc_null_when_missing() = assertNull(Liaison.nextTc(LiaisonState(allowedSeconds = 60)))
    @Test fun seconds_to_tc_ceil_and_negative() { val n = LocalDateTime(2026, 5, 1, 15, 17); assertEquals(1L, Liaison.secondsToTc(n, n.plusDuration((-400).milliseconds))); assertEquals(-5L, Liaison.secondsToTc(n, n.plusDuration(5.seconds))) }
    @Test fun hold_repeat_schedule() { assertEquals(listOf(0, 4, 8, 12, 14, 16), (0..16).filter(HoldRepeat::firesOnTick)); assertTrue((31..40).all(HoldRepeat::firesOnTick)) }
    @Test fun next_second_alignment() = assertEquals(260L, RallyClock.msUntilNextSecond(1_000_750))

    @Test fun required_speed_at_start() = assertEquals(40.0 / 3.6, Liaison.requiredSpeedMps(30_000.0, 0.0, 45 * 60L)!!, 1e-9)
    @Test fun required_speed_rises_when_behind() {
        // 10 km done with 15 min left of 45: 20 km / 900 s = 80 km/h (behind schedule)
        assertEquals(80.0 / 3.6, Liaison.requiredSpeedMps(30_000.0, 10_000.0, 15 * 60L)!!, 1e-9)
    }
    @Test fun required_speed_dash_cases() {
        assertNull(Liaison.requiredSpeedMps(null, 0.0, 600))
        assertNull(Liaison.requiredSpeedMps(30_000.0, 0.0, null))
        assertNull(Liaison.requiredSpeedMps(30_000.0, 0.0, 0))
        assertNull(Liaison.requiredSpeedMps(30_000.0, 0.0, -5))
        assertNull(Liaison.requiredSpeedMps(30_000.0, 30_000.0, 600))
        assertNull(Liaison.requiredSpeedMps(30_000.0, 30_500.0, 600))
    }
    @Test fun required_speed_one_second_left() = assertEquals(1000.0, Liaison.requiredSpeedMps(30_000.0, 29_000.0, 1)!!, 1e-9)
    @Test fun old_json_without_ideal_distance_loads() {
        val s = Json { ignoreUnknownKeys = true }.decodeFromString<LiaisonState>("""{"lastTcEpochSecond":100,"lastTcNano":5,"allowedSeconds":600}""")
        assertEquals(LiaisonState(100L, 5, 600L, null), s)
    }
    @Test fun ideal_distance_round_trips() {
        val s = LiaisonState(100L, 0, 600L, 12_500.0)
        assertEquals(s, Json.decodeFromString<LiaisonState>(Json.encodeToString(s)))
    }
}
