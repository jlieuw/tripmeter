package io.github.jlieuw.tripmeter.app.ui.time

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LiaisonState

class LiaisonEditsTest {
    @Test
    fun picksPreviousDayAcrossMidnight() {
        val now = LocalDateTime(2026, 11, 26, 0, 5, 0)
        val s = LiaisonState().withLastTc(LocalTime(23, 50), now)
        assertEquals(LocalDateTime(2026, 11, 25, 23, 50, 0), Liaison.lastTc(s))
    }

    @Test
    fun allowedSeconds() {
        assertEquals(3930L, LiaisonState().withAllowedSeconds(3930).allowedSeconds)
    }

    @Test fun ideal_input_parsing() {
        assertEquals(12_500.0, parseIdealDistanceInput("12,5", DistanceUnit.KM)!!, 1e-9)
        assertEquals(30_000.0, parseIdealDistanceInput(" 30 ", DistanceUnit.KM)!!, 1e-9)
        assertNull(parseIdealDistanceInput("", DistanceUnit.KM))
        assertNull(parseIdealDistanceInput("0", DistanceUnit.KM))
        assertNull(parseIdealDistanceInput("-3", DistanceUnit.KM))
        assertNull(parseIdealDistanceInput("abc", DistanceUnit.KM))
    }

    @Test fun ideal_input_in_miles_is_stored_in_metres() =
        assertEquals(1609.344 * 10, parseIdealDistanceInput("10", DistanceUnit.MI)!!, 1e-6)

    @Test fun with_ideal_distance_sets_and_clears() {
        val s = LiaisonState(100L, 0, 600L).withIdealDistanceM(5000.0)
        assertEquals(5000.0, s.idealDistanceM)
        assertEquals(LiaisonState(100L, 0, 600L, null), s.withIdealDistanceM(null))
    }

    @Test fun ideal_prefill_keeps_three_decimals_and_round_trips() {
        assertEquals("12.345", formatIdealDistanceForInput(12_345.0, DistanceUnit.KM))
        assertEquals("30", formatIdealDistanceForInput(30_000.0, DistanceUnit.KM))
        assertEquals("12.5", formatIdealDistanceForInput(12_500.0, DistanceUnit.KM))
        assertEquals(12_345.0, parseIdealDistanceInput(formatIdealDistanceForInput(12_345.0, DistanceUnit.KM), DistanceUnit.KM)!!, 1e-9)
    }
}
