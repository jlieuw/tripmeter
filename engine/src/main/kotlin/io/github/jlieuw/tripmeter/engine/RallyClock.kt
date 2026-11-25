package io.github.jlieuw.tripmeter.engine

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

object RallyClock {
    private const val DAY_NANOS = 86_400L * 1_000_000_000L
    private const val HALF_DAY_NANOS = DAY_NANOS / 2

    fun rallyNow(deviceNow: LocalDateTime, offset: Duration): LocalDateTime = deviceNow.plus(offset)

    /** Picked time-of-day minus device time-of-day, wrapped into (-12h, +12h]. */
    fun offsetFor(picked: LocalTime, deviceNow: LocalDateTime): Duration {
        var diff = picked.toNanoOfDay() - deviceNow.toLocalTime().toNanoOfDay()
        while (diff > HALF_DAY_NANOS) diff -= DAY_NANOS
        while (diff <= -HALF_DAY_NANOS) diff += DAY_NANOS
        return Duration.ofNanos(diff)
    }

    fun msUntilNextSecond(nowEpochMs: Long, phaseMs: Long = 0): Long =
        1000 - Math.floorMod(nowEpochMs - phaseMs, 1000L) + 10
}
