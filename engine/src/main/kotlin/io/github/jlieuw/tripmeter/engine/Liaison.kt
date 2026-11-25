package io.github.jlieuw.tripmeter.engine

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong
import kotlin.math.abs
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
    /** The occurrence of [time] within +-12 h of [rallyNow] (ties go to the earlier one). */
    fun nearestOccurrence(time: LocalTime, rallyNow: LocalDateTime): LocalDateTime {
        val base = rallyNow.toLocalDate().atTime(time)
        return listOf(base.minusDays(1), base, base.plusDays(1))
            .minWith(compareBy<LocalDateTime> { abs(Duration.between(it, rallyNow).toNanos()) }.thenBy { it })
    }

    fun lastTc(s: LiaisonState): LocalDateTime? =
        s.lastTcEpochSecond?.let { LocalDateTime.ofEpochSecond(it, s.lastTcNano, ZoneOffset.UTC) }

    fun nextTc(s: LiaisonState): LocalDateTime? {
        val last = lastTc(s) ?: return null
        val allowed = s.allowedSeconds ?: return null
        return last.plusSeconds(allowed)
    }

    fun secondsToTc(next: LocalDateTime, rallyNow: LocalDateTime): Long =
        ceil(Duration.between(rallyNow, next).toMillis() / 1000.0).toLong()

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
        return last.plus((allowed * 1000.0 * travelledM / ideal).roundToLong(), ChronoUnit.MILLIS)
    }

    /** Schedule status at [travelledM] and [rallyNow]; only the clock minute counts for the penalty. */
    fun schedule(s: LiaisonState, travelledM: Double, rallyNow: LocalDateTime): Schedule? {
        val ideal = idealTimeAt(s, travelledM) ?: return null
        val minutes = Duration.between(ideal.truncatedTo(ChronoUnit.MINUTES), rallyNow.truncatedTo(ChronoUnit.MINUTES)).toMinutes()
        var deviation = (Duration.between(rallyNow, ideal).toMillis() / 1000.0).roundToLong()
        // Rounding must not contradict a lost minute: show at least 1 s on the penalty side.
        if (minutes > 0 && deviation >= 0) deviation = -1
        if (minutes < 0 && deviation <= 0) deviation = 1
        return Schedule(minutes, deviation)
    }
}
