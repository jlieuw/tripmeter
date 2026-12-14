package io.github.jlieuw.tripmeter.engine

import kotlin.time.Duration
import kotlinx.datetime.LocalTime
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Duration.Companion.minutes

class FormatTest {
    @Test fun trip_truncates() { assertEquals("1.23", Format.trip(1239.9, DistanceUnit.KM)); assertEquals("0.00", Format.trip(9.99, DistanceUnit.KM)) }
    @Test fun trip_handles_float_noise() = assertEquals("1.10", Format.trip(1100.0, DistanceUnit.KM))
    @Test fun trip_negative() = assertEquals("-0.20", Format.trip(-200.0, DistanceUnit.KM))
    @Test fun trip_miles() = assertEquals("1.00", Format.trip(1609.344, DistanceUnit.MI))
    @Test fun speed_decimals() { assertEquals("72.0", Format.speed(20.0, SpeedUnit.KMH, false)); assertEquals("72.00", Format.speed(20.0, SpeedUnit.KMH, true)) }
    @Test fun parse_decimal_accepts_comma_and_minus() { assertEquals(-1.25, Format.parseDecimal(" -1,25 ")!!, 1e-12); assertEquals(3.5, Format.parseDecimal("3.5")!!, 1e-12); assertNull(Format.parseDecimal("")); assertNull(Format.parseDecimal("abc")) }
    @Test fun allowed_time_omits_zero_parts() { assertEquals("1h 5m 30s", Format.allowedTime((3930).seconds)); assertEquals("45m", Format.allowedTime((45).minutes)); assertEquals("0s", Format.allowedTime(Duration.ZERO)) }
    @Test fun tc_time() { assertEquals("14:32", Format.tcTime(LocalTime(14, 32))); assertEquals("14:32:05", Format.tcTime(LocalTime(14, 32, 5))) }
    @Test fun deviation_minutes() { assertEquals("+1", Format.deviationMinutes(1)); assertEquals("−2", Format.deviationMinutes(-2)); assertEquals("0", Format.deviationMinutes(0)) }
    @Test fun countdown() { assertEquals("18:48", Format.countdown(1128)); assertEquals("1:02:03", Format.countdown(3723)); assertEquals("-00:05", Format.countdown(-5)) }
    @Test fun elapsed_from_average() { assertEquals(50_000L, elapsedFromAverage(1000.0, 72.0, SpeedUnit.KMH)); assertEquals(0L, elapsedFromAverage(1000.0, 0.0, SpeedUnit.KMH)) }
    @Test fun elapsed_from_average_ignores_distance_sign() = assertEquals(50_000L, elapsedFromAverage(-1000.0, 72.0, SpeedUnit.KMH))
    @Test fun elapsed_from_average_rejects_tiny_average() { assertEquals(0L, elapsedFromAverage(1000.0, 0.09, SpeedUnit.KMH)); assertEquals(0L, elapsedFromAverage(1000.0, -5.0, SpeedUnit.KMH)); assertEquals(36_000_000L, elapsedFromAverage(1000.0, 0.1, SpeedUnit.KMH)) }
    @Test fun parse_decimal_rejects_non_finite() { assertNull(Format.parseDecimal("NaN")); assertNull(Format.parseDecimal("Infinity")) }
}
