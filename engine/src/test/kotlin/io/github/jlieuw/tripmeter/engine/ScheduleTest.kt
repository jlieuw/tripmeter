package io.github.jlieuw.tripmeter.engine

import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ScheduleTest {
    private val last = LocalDateTime.of(2026, 5, 1, 10, 0, 0)
    private val st = LiaisonState(last.toEpochSecond(ZoneOffset.UTC), 0, 45 * 60L, 30_000.0)

    @Test fun ideal_time_even_pace() = assertEquals(last.plusMinutes(15), Liaison.idealTimeAt(st, 10_000.0))

    @Test fun at_last_tc_on_schedule() = assertEquals(Schedule(0, 0), Liaison.schedule(st, 0.0, last))

    @Test fun same_minute_is_on_time() {
        // ideal here = 10:15:50; now 10:15:10 → 40 s early, same minute
        val travelled = 30_000.0 * (15 * 60 + 50) / (45 * 60)
        assertEquals(Schedule(0, 40), Liaison.schedule(st, travelled, LocalDateTime.of(2026, 5, 1, 10, 15, 10)))
    }

    @Test fun minute_boundary_counts_not_seconds() {
        // ideal 10:15:50, now 10:16:05 → only 15 s late but minute 16 vs 15
        val travelled = 30_000.0 * (15 * 60 + 50) / (45 * 60)
        assertEquals(Schedule(1, -15), Liaison.schedule(st, travelled, LocalDateTime.of(2026, 5, 1, 10, 16, 5)))
    }

    @Test fun multi_minute_early_and_late() {
        // ideal 10:15:00, now 10:12:30 → minute 12 vs 15 = 3 MIN EARLY, 2:30 early
        assertEquals(Schedule(-3, 150), Liaison.schedule(st, 10_000.0, LocalDateTime.of(2026, 5, 1, 10, 12, 30)))
        assertEquals(Schedule(3, -180), Liaison.schedule(st, 10_000.0, LocalDateTime.of(2026, 5, 1, 10, 18, 0)))
    }

    @Test fun negative_trip_is_late_not_crash() = assertEquals(Schedule(1, -45), Liaison.schedule(st, -500.0, last))

    @Test fun schedule_dash_cases() {
        assertNull(Liaison.schedule(st.copy(idealDistanceM = null), 0.0, last))
        assertNull(Liaison.schedule(st.copy(idealDistanceM = 0.0), 0.0, last))
        assertNull(Liaison.schedule(st.copy(allowedSeconds = null), 0.0, last))
        assertNull(Liaison.schedule(st.copy(lastTcEpochSecond = null), 0.0, last))
    }

    @Test fun formats() {
        assertEquals("ON TIME", Format.scheduleStatus(0))
        assertEquals("1 MIN EARLY", Format.scheduleStatus(-1))
        assertEquals("2 MIN LATE", Format.scheduleStatus(2))
        assertEquals("on schedule", Format.scheduleDeviation(0))
        assertEquals("0:38 early", Format.scheduleDeviation(38))
        assertEquals("12:05 late", Format.scheduleDeviation(-725))
    }
}
