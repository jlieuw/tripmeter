package io.github.jlieuw.tripmeter.engine

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration

/*
 * Rally times are wall-clock values without a time zone. Arithmetic on them goes through UTC, which has
 * no daylight saving, so it is plain calendar arithmetic (as java.time's LocalDateTime.plus).
 */

internal fun LocalDateTime.plusDuration(d: Duration): LocalDateTime =
    toInstant(TimeZone.UTC).plus(d).toLocalDateTime(TimeZone.UTC)

/** Time from [earlier] to this; negative when this is before [earlier]. */
internal fun LocalDateTime.since(earlier: LocalDateTime): Duration =
    toInstant(TimeZone.UTC) - earlier.toInstant(TimeZone.UTC)

internal fun LocalTime.truncatedToMinutes(): LocalTime = LocalTime(hour, minute)

internal fun LocalDateTime.truncatedToMinutes(): LocalDateTime = LocalDateTime(date, time.truncatedToMinutes())

/** Whole milliseconds rounded down (towards minus infinity), as java.time's `Duration.toMillis`. */
internal fun Duration.floorMillis(): Long = inWholeNanoseconds.floorDiv(1_000_000L)
