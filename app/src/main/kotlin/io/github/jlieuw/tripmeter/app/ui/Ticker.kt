package io.github.jlieuw.tripmeter.app.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import io.github.jlieuw.tripmeter.engine.RallyClock

/** Emits `elapsedRealtime` every [periodMs]. */
@Composable
fun rememberTick(periodMs: Long = 100): State<Long> {
    val state = remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(periodMs) {
        while (true) {
            delay(periodMs)
            state.value = SystemClock.elapsedRealtime()
        }
    }
    return state
}

/** Rally time (device time + [offset]), updated on whole seconds. */
@Composable
fun rememberRallyNow(offset: Duration): State<LocalDateTime> {
    val offsetState = rememberUpdatedState(offset)
    val state = remember { mutableStateOf(RallyClock.rallyNow(LocalDateTime.now(), offset)) }
    LaunchedEffect(Unit) {
        while (true) {
            state.value = RallyClock.rallyNow(LocalDateTime.now(), offsetState.value)
            // Rally ms = device ms + offset, so the rally second phase is -offset.
            delay(RallyClock.msUntilNextSecond(System.currentTimeMillis(), -offsetState.value.toMillis()))
        }
    }
    // Reflect an offset change immediately rather than at the next second.
    LaunchedEffect(offset) { state.value = RallyClock.rallyNow(LocalDateTime.now(), offset) }
    return state
}
