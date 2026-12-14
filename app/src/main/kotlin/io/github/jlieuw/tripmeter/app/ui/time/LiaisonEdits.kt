package io.github.jlieuw.tripmeter.app.ui.time

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import io.github.jlieuw.tripmeter.engine.DistanceUnit
import io.github.jlieuw.tripmeter.engine.Format
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LiaisonState
import io.github.jlieuw.tripmeter.engine.tripInputToMeters

/** Stores the occurrence of [picked] nearest to [rallyNow] as the Last TC (rally time, UTC-encoded). */
fun LiaisonState.withLastTc(picked: LocalTime, rallyNow: LocalDateTime): LiaisonState {
    val dt = Liaison.nearestOccurrence(picked, rallyNow).toInstant(TimeZone.UTC)
    return copy(lastTcEpochSecond = dt.epochSeconds, lastTcNano = dt.nanosecondsOfSecond)
}

fun LiaisonState.withAllowedSeconds(seconds: Long): LiaisonState = copy(allowedSeconds = seconds)

fun LiaisonState.withIdealDistanceM(m: Double?): LiaisonState = copy(idealDistanceM = m)

/** Ideal distance typed in [unit] (comma or dot), in metres; null when blank, unparsable or not positive. */
fun parseIdealDistanceInput(text: String, unit: DistanceUnit): Double? {
    val v = Format.parseDecimal(text) ?: return null
    return if (v > 0) tripInputToMeters(v, unit) else null
}

/** Stored ideal distance as dialog text in [unit]: up to 3 decimals, no trailing zeros, '.' separator. */
fun formatIdealDistanceForInput(m: Double, unit: DistanceUnit): String =
    BigDecimal(m / 1000.0 / unit.factor).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
