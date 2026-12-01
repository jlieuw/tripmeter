package io.github.jlieuw.tripmeter.engine

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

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

    /**
     * Whole-minute offset: picked HH:MM minus device HH:MM, wrapped into (-12h, +12h].
     * Seconds on both sides are ignored, so the rally clock's seconds stay equal to the phone's.
     */
    fun minuteOffsetFor(picked: LocalTime, deviceNow: LocalDateTime): Duration =
        offsetFor(picked.truncatedTo(ChronoUnit.MINUTES), deviceNow.truncatedTo(ChronoUnit.MINUTES))

    /**
     * Total rally clock offset so the clock shows IPT0 (equipe 0) time on the crew's corrected schedule:
     * official time − [equipe] minutes (1 minute per equipe) − [deviationMinutes] (+ = recorded late).
     */
    fun ipt0Offset(officialOffset: Duration, equipe: Int, deviationMinutes: Int): Duration =
        officialOffset.minusMinutes(equipe.toLong() + deviationMinutes)

    fun msUntilNextSecond(nowEpochMs: Long, phaseMs: Long = 0): Long =
        1000 - Math.floorMod(nowEpochMs - phaseMs, 1000L) + 10
}
