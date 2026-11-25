package io.github.jlieuw.tripmeter.app.ui.calibration

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.TripmeterApp
import io.github.jlieuw.tripmeter.engine.CalibrationSession

/** Holds the calibration session across configuration changes; scoped to the "calibrate" back-stack entry. */
class CalibrationViewModel(app: Application) : AndroidViewModel(app) {
    val session = CalibrationSession(nowMs = SystemClock::elapsedRealtime)

    private val _stopping = MutableStateFlow(false)
    val stopping: StateFlow<Boolean> = _stopping

    init {
        viewModelScope.launch {
            (app as TripmeterApp).repo.calibrationFixes.collect { (fix, now) -> session.onFix(fix, now) }
        }
    }

    fun start() = session.start()

    fun discard() = session.discard()

    /** Stops, waits 3 s for a post-press fix, then finishes. */
    fun stop() {
        if (_stopping.value) return
        _stopping.value = true
        session.stop()
        viewModelScope.launch {
            delay(3000)
            session.finish()
            _stopping.value = false
        }
    }
}
