package io.github.jlieuw.tripmeter.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class TimedPoint(val point: GeoPoint, val timeMs: Long)

enum class CalibrationPhase { READY, DRIVING, RESULT }

object Calibration {
    /** Position at the moment of a button press, interpolated between the fixes around it. */
    fun pressPoint(pressMs: Long, before: TimedPoint?, after: TimedPoint?): GeoPoint? {
        if (after != null && after.timeMs - pressMs > 3000) return (before ?: after).point
        if (before == null) return after?.point
        if (after == null) return before.point
        val span = after.timeMs - before.timeMs
        if (span <= 0) return after.point
        val f = ((pressMs - before.timeMs).toDouble() / span).coerceIn(0.0, 1.0)
        return GeoPoint(
            before.point.lat + (after.point.lat - before.point.lat) * f,
            before.point.lon + (after.point.lon - before.point.lon) * f,
        )
    }

    fun round4(f: Double): Double = roundHalfUp(f * 10000) / 10000.0

    fun factor(realKm: Double, measuredM: Double): Double? =
        if (realKm > 0 && measuredM > 0) round4(realKm * 1000 / measuredM) else null

    fun outOfRange(f: Double): Boolean = f < 0.8 || f > 1.2
}

class CalibrationSession(val nowMs: () -> Long) {
    private val _phase = MutableStateFlow(CalibrationPhase.READY)
    val phase: StateFlow<CalibrationPhase> = _phase

    private var raw = RawOdometer()
    private var lastFix: Fix? = null
    private var lastTimed: TimedPoint? = null
    private var pressMs: Long? = null
    private var awaitingFirstFix = false
    private var stopPressMs: Long? = null
    private var beforeStop: TimedPoint? = null
    private var afterStop: TimedPoint? = null
    private var result = 0.0

    val startedAtMs: Long? get() = if (_phase.value == CalibrationPhase.READY) null else pressMs

    val measuredM: Double
        get() = when (_phase.value) {
            CalibrationPhase.RESULT -> result
            CalibrationPhase.DRIVING -> {
                val a = raw.anchor
                val l = lastTimed?.point
                raw.total + if (a != null && l != null) Geo.distance(a, l) else 0.0
            }
            CalibrationPhase.READY -> 0.0
        }

    fun onFix(fix: Fix, nowMs: Long) {
        val timed = TimedPoint(GeoPoint(fix.lat, fix.lon), nowMs)
        if (_phase.value == CalibrationPhase.DRIVING) {
            if (stopPressMs != null) {
                if (afterStop == null) afterStop = timed
                return
            }
            if (awaitingFirstFix) {
                awaitingFirstFix = false
                val press = pressMs!!
                val before = lastTimed
                val sp = Calibration.pressPoint(press, before, timed)!!
                raw = RawOdometer()
                raw.add(Fix(sp.lat, sp.lon, fix.speedMps, fix.accuracyM), press)
                raw.add(fix, nowMs)
            } else {
                raw.add(fix, nowMs)
            }
        }
        lastFix = fix
        lastTimed = timed
    }

    fun start() {
        if (_phase.value != CalibrationPhase.READY) return
        pressMs = nowMs()
        awaitingFirstFix = true
        stopPressMs = null; beforeStop = null; afterStop = null
        raw = RawOdometer()
        _phase.value = CalibrationPhase.DRIVING
    }

    fun stop() {
        if (_phase.value != CalibrationPhase.DRIVING || stopPressMs != null) return
        stopPressMs = nowMs()
        beforeStop = lastTimed
    }

    fun finish() {
        val press = stopPressMs ?: return
        if (_phase.value != CalibrationPhase.DRIVING) return
        val stopPoint = Calibration.pressPoint(press, beforeStop, afterStop)
        val a = raw.anchor ?: stopPoint
        result = raw.total + if (a != null && stopPoint != null) Geo.distance(a, stopPoint) else 0.0
        _phase.value = CalibrationPhase.RESULT
    }

    fun discard() {
        raw = RawOdometer()
        lastFix = null; lastTimed = null
        pressMs = null; awaitingFirstFix = false
        stopPressMs = null; beforeStop = null; afterStop = null
        result = 0.0
        _phase.value = CalibrationPhase.READY
    }
}
