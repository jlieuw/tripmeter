package io.github.jlieuw.tripmeter.app.ui

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlin.time.Duration
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toKotlinLocalDateTime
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

/** The phone's local date and time. */
fun deviceNow(): LocalDateTime = java.time.LocalDateTime.now().toKotlinLocalDateTime()

/** Rally time (device time + [offset]), updated on whole seconds. */
@Composable
fun rememberRallyNow(offset: Duration): State<LocalDateTime> {
    val offsetState = rememberUpdatedState(offset)
    val state = remember { mutableStateOf(RallyClock.rallyNow(deviceNow(), offset)) }
    LaunchedEffect(Unit) {
        while (true) {
            state.value = RallyClock.rallyNow(deviceNow(), offsetState.value)
            // Rally ms = device ms + offset, so the rally second phase is -offset.
            delay(RallyClock.msUntilNextSecond(System.currentTimeMillis(), -offsetState.value.inWholeMilliseconds))
        }
    }
    // Reflect an offset change immediately rather than at the next second.
    LaunchedEffect(offset) { state.value = RallyClock.rallyNow(deviceNow(), offset) }
    return state
}
