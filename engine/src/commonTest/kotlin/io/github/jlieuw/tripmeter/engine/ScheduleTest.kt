package io.github.jlieuw.tripmeter.engine

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.Test
import kotlin.time.Duration.Companion.minutes

class ScheduleTest {
    private val last = LocalDateTime(2026, 5, 1, 10, 0, 0)
    private val st = LiaisonState(last.toInstant(TimeZone.UTC).epochSeconds, 0, 45 * 60L, 30_000.0)

    @Test fun ideal_time_even_pace() = assertEquals(last.plusDuration(15.minutes), Liaison.idealTimeAt(st, 10_000.0))

    @Test fun at_last_tc_on_schedule() = assertEquals(Schedule(0, 0), Liaison.schedule(st, 0.0, last))

    @Test fun same_minute_is_on_time() {
        // ideal here = 10:15:50; now 10:15:10 → 40 s early, same minute
        val travelled = 30_000.0 * (15 * 60 + 50) / (45 * 60)
        assertEquals(Schedule(0, 40), Liaison.schedule(st, travelled, LocalDateTime(2026, 5, 1, 10, 15, 10)))
    }

    @Test fun minute_boundary_counts_not_seconds() {
        // ideal 10:15:50, now 10:16:05 → only 15 s late but minute 16 vs 15
        val travelled = 30_000.0 * (15 * 60 + 50) / (45 * 60)
        assertEquals(Schedule(1, -15), Liaison.schedule(st, travelled, LocalDateTime(2026, 5, 1, 10, 16, 5)))
    }

    @Test fun multi_minute_early_and_late() {
        // ideal 10:15:00, now 10:12:30 → minute 12 vs 15 = 3 MIN EARLY, 2:30 early
        assertEquals(Schedule(-3, 150), Liaison.schedule(st, 10_000.0, LocalDateTime(2026, 5, 1, 10, 12, 30)))
        assertEquals(Schedule(3, -180), Liaison.schedule(st, 10_000.0, LocalDateTime(2026, 5, 1, 10, 18, 0)))
    }

    @Test fun negative_trip_is_late_not_crash() = assertEquals(Schedule(1, -45), Liaison.schedule(st, -500.0, last))

    @Test fun schedule_dash_cases() {
        assertNull(Liaison.schedule(st.copy(idealDistanceM = null), 0.0, last))
        assertNull(Liaison.schedule(st.copy(idealDistanceM = 0.0), 0.0, last))
        assertNull(Liaison.schedule(st.copy(allowedSeconds = null), 0.0, last))
        assertNull(Liaison.schedule(st.copy(lastTcEpochSecond = null), 0.0, last))
    }

    @Test fun formats() {
        // Short enough to stay as large as "OP TIJD" in a third of the row.
        assertEquals("OP TIJD", Format.scheduleStatus(0))
        assertEquals("1 VROEG", Format.scheduleStatus(-1))
        assertEquals("2 LAAT", Format.scheduleStatus(2))
        assertEquals("10 VROEG", Format.scheduleStatus(-10))
        assertEquals("op schema", Format.scheduleDeviation(0))
        assertEquals("0:38 te vroeg", Format.scheduleDeviation(38))
        assertEquals("12:05 te laat", Format.scheduleDeviation(-725))
    }

    @Test fun deviation_never_says_on_schedule_when_a_minute_is_lost() {
        // ideal 10:15:59.600, now 10:16:00.000 → 0.4 s late, rounds to 0 s, but minute 16 vs 15
        val travelled = 30_000.0 * (15 * 60 + 59.6) / (45 * 60)
        val sch = Liaison.schedule(st, travelled, LocalDateTime(2026, 5, 1, 10, 16, 0))!!
        assertEquals(1L, sch.penaltyMinutes)
        assertEquals("0:01 te laat", Format.scheduleDeviation(sch.deviationSeconds))
    }

    @Test fun deviation_never_says_on_schedule_when_a_minute_is_early() {
        // ideal 10:16:00.300, now 10:15:59.900 → 0.4 s early, rounds to 0 s, but minute 15 vs 16
        val travelled = 30_000.0 * (16 * 60 + 0.3) / (45 * 60)
        val sch = Liaison.schedule(st, travelled, LocalDateTime(2026, 5, 1, 10, 15, 59, 900_000_000))!!
        assertEquals(-1L, sch.penaltyMinutes)
        assertEquals("0:01 te vroeg", Format.scheduleDeviation(sch.deviationSeconds))
    }

    // Guard: an implausibly tiny ideal distance must not throw while composing every tick.
    @Test fun absurd_ideal_distance_does_not_crash() {
        val tiny = st.copy(idealDistanceM = 1e-10)
        Liaison.schedule(tiny, -500.0, last)
        Liaison.schedule(tiny, 500.0, last)
    }
}
