package io.github.jlieuw.tripmeter.app.ui.time

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import io.github.jlieuw.tripmeter.engine.Liaison
import io.github.jlieuw.tripmeter.engine.LiaisonState

/** Stores the occurrence of [picked] nearest to [rallyNow] as the Last TC (rally time, UTC-encoded). */
fun LiaisonState.withLastTc(picked: LocalTime, rallyNow: LocalDateTime): LiaisonState {
    val dt = Liaison.nearestOccurrence(picked, rallyNow)
    return copy(lastTcEpochSecond = dt.toEpochSecond(ZoneOffset.UTC), lastTcNano = dt.nano)
}

fun LiaisonState.withAllowedSeconds(seconds: Long): LiaisonState = copy(allowedSeconds = seconds)
