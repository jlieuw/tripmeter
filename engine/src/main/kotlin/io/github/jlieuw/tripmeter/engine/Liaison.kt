package io.github.jlieuw.tripmeter.engine

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.serialization.Serializable

@Serializable
data class LiaisonState(
    val lastTcEpochSecond: Long? = null,
    val lastTcNano: Int = 0,
    val allowedSeconds: Long? = null,
)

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
}
