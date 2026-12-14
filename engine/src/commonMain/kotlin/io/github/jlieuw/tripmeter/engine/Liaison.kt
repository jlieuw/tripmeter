package io.github.jlieuw.tripmeter.engine

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.math.roundToLong
import kotlin.math.ceil
import kotlinx.serialization.Serializable

@Serializable
data class LiaisonState(
    val lastTcEpochSecond: Long? = null,
    val lastTcNano: Int = 0,
    val allowedSeconds: Long? = null,
    /** Ideal distance of the liaison section in metres, as given by the organiser. */
    val idealDistanceM: Double? = null,
)

/**
 * Where a secret time control would score you right now.
 * [penaltyMinutes]: clock-minute difference, negative = early, positive = late.
 * [deviationSeconds]: ideal time here − now, rounded; positive = early.
 */
data class Schedule(val penaltyMinutes: Long, val deviationSeconds: Long)

object Liaison {
    /** About 1000 years: far beyond any real section, well inside what date arithmetic supports. */
    private const val MAX_OFFSET_MS = 1000L * 366 * 86_400_000L

    /** The occurrence of [time] within +-12 h of [rallyNow] (ties go to the earlier one). */
    fun nearestOccurrence(time: LocalTime, rallyNow: LocalDateTime): LocalDateTime {
        val day = rallyNow.date
        return listOf(day.minus(1, DateTimeUnit.DAY), day, day.plus(1, DateTimeUnit.DAY))
            .map { LocalDateTime(it, time) }
            .minWith(compareBy<LocalDateTime> { rallyNow.since(it).absoluteValue }.thenBy { it })
    }

    fun lastTc(s: LiaisonState): LocalDateTime? =
        s.lastTcEpochSecond?.let { Instant.fromEpochSeconds(it, s.lastTcNano).toLocalDateTime(TimeZone.UTC) }

    fun nextTc(s: LiaisonState): LocalDateTime? {
        val last = lastTc(s) ?: return null
        val allowed = s.allowedSeconds ?: return null
        return last.plusDuration(allowed.seconds)
    }

    fun secondsToTc(next: LocalDateTime, rallyNow: LocalDateTime): Long =
        ceil(next.since(rallyNow).floorMillis() / 1000.0).toLong()

    /**
     * Average speed (m/s) required from now on to cover the rest of [idealDistanceM] in [secondsLeft];
     * null when there is no ideal distance or time left, or the ideal distance is already covered.
     */
    fun requiredSpeedMps(idealDistanceM: Double?, travelledM: Double, secondsLeft: Long?): Double? {
        if (idealDistanceM == null || secondsLeft == null || secondsLeft <= 0) return null
        val remaining = idealDistanceM - travelledM
        return if (remaining <= 0) null else remaining / secondsLeft
    }

    /** Ideal passing time after [travelledM], driving the ideal distance at an even pace from Last TC. */
    fun idealTimeAt(s: LiaisonState, travelledM: Double): LocalDateTime? {
        val last = lastTc(s) ?: return null
        val allowed = s.allowedSeconds ?: return null
        val ideal = s.idealDistanceM ?: return null
        if (ideal <= 0) return null
        // Clamped so an absurd input (e.g. a near-zero ideal distance) cannot leave the supported date range.
        val offsetMs = (allowed * 1000.0 * travelledM / ideal).roundToLong().coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)
        return last.plusDuration(offsetMs.milliseconds)
    }

    /** Schedule status at [travelledM] and [rallyNow]; only the clock minute counts for the penalty. */
    fun schedule(s: LiaisonState, travelledM: Double, rallyNow: LocalDateTime): Schedule? {
        val ideal = idealTimeAt(s, travelledM) ?: return null
        val minutes = rallyNow.truncatedToMinutes().since(ideal.truncatedToMinutes()).inWholeMinutes
        var deviation = (ideal.since(rallyNow).floorMillis() / 1000.0).roundToLong()
        // Rounding must not contradict a lost minute: show at least 1 s on the penalty side.
        if (minutes > 0 && deviation >= 0) deviation = -1
        if (minutes < 0 && deviation <= 0) deviation = 1
        return Schedule(minutes, deviation)
    }
}
