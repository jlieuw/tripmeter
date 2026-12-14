package io.github.jlieuw.tripmeter.engine

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds

object RallyClock {
    private const val DAY_NANOS = 86_400L * 1_000_000_000L
    private const val HALF_DAY_NANOS = DAY_NANOS / 2

    fun rallyNow(deviceNow: LocalDateTime, offset: Duration): LocalDateTime = deviceNow.plusDuration(offset)

    /** Picked time-of-day minus device time-of-day, wrapped into (-12h, +12h]. */
    fun offsetFor(picked: LocalTime, deviceNow: LocalDateTime): Duration {
        var diff = picked.toNanosecondOfDay() - deviceNow.time.toNanosecondOfDay()
        while (diff > HALF_DAY_NANOS) diff -= DAY_NANOS
        while (diff <= -HALF_DAY_NANOS) diff += DAY_NANOS
        return diff.nanoseconds
    }

    /**
     * Whole-minute offset: picked HH:MM minus device HH:MM, wrapped into (-12h, +12h].
     * Seconds on both sides are ignored, so the rally clock's seconds stay equal to the phone's.
     */
    fun minuteOffsetFor(picked: LocalTime, deviceNow: LocalDateTime): Duration =
        offsetFor(picked.truncatedToMinutes(), deviceNow.truncatedToMinutes())

    /**
     * Total rally clock offset so the clock shows IPT0 (equipe 0) time on the crew's corrected schedule:
     * official time − [equipe] minutes (1 minute per equipe) − [deviationMinutes] (+ = recorded late).
     */
    fun ipt0Offset(officialOffset: Duration, equipe: Int, deviationMinutes: Int): Duration =
        officialOffset - (equipe.toLong() + deviationMinutes).minutes

    fun msUntilNextSecond(nowEpochMs: Long, phaseMs: Long = 0): Long =
        1000 - (nowEpochMs - phaseMs).mod(1000L) + 10
}
