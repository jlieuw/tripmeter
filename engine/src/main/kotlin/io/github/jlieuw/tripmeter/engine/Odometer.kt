package io.github.jlieuw.tripmeter.engine

import kotlin.math.max
import kotlin.math.min

data class OdoFix(val distanceM: Double, val speedMps: Double, val timeMs: Long)

data class OdoReading(val distanceM: Double, val timeMs: Long)

/**
 * Turns GPS fixes into the session odometer (distance, speed) and dead-reckons readings between fixes.
 *
 * [stationaryBelowMps]: when set, a fix whose Doppler speed is below it is treated as standing still:
 * position wander is ignored (no distance, speed 0). Nothing real is lost — the next moving fix
 * measures from the last anchor. When null (default) the engine matches the reference behaviour exactly.
 */
class OdometerEngine(var stationaryBelowMps: Double? = null) {
    private val raw = RawOdometer()
    private var committedBase = 0.0
    private var floor = 0.0

    var state: OdoFix? = null
        private set

    fun setCalibrationFactor(f: Double) { raw.factor = f }

    fun resetLocation() = raw.resetLocation()

    /** Returns the new state, or null when the step was Ignored/Reanchored. */
    fun onFix(fix: Fix, nowMs: Long): OdoFix? {
        val prevState = state
        val limit = stationaryBelowMps
        if (prevState != null && limit != null && fix.speedMps != null && fix.speedMps < limit) {
            state = OdoFix(prevState.distanceM, 0.0, nowMs)
            return state
        }
        val factor = raw.factor
        val r = raw.add(fix, nowMs)
        val gpsSpeed = max(fix.speedMps ?: 0.0, 0.0) * factor
        when (r) {
            RawStep.Ignored, RawStep.Reanchored -> return null
            RawStep.Started -> {
                committedBase = 0.0
                state = OdoFix(0.0, 0.0, nowMs)
            }
            is RawStep.Moved -> {
                val prev = state!!
                val chordSpeed = if (r.dtAnchorS > 0) r.chord / r.dtAnchorS else Double.POSITIVE_INFINITY
                val dtStep = (nowMs - prev.timeMs) / 1000.0
                val stepSpeed = if (dtStep > 0) r.step / dtStep else Double.POSITIVE_INFINITY
                var v = min(min(chordSpeed, stepSpeed), gpsSpeed)
                v = if (v.isFinite()) max(v, 0.0) else 0.0
                var dist = max(committedBase + r.chord, prev.distanceM)
                if (r.committed) {
                    committedBase += r.chord + r.extra
                    dist = max(dist, committedBase)
                }
                state = OdoFix(dist, v, nowMs)
            }
        }
        return state
    }

    /** Dead-reckons up to 3 s past the last fix; never returns less than the previous read. */
    fun read(nowMs: Long): OdoReading {
        val s = state ?: return OdoReading(0.0, nowMs)
        val elapsedMs = (nowMs - s.timeMs).coerceIn(0L, 3000L)
        floor = max(floor, s.distanceM + s.speedMps * elapsedMs * 1000L / 1e6)
        return OdoReading(floor, nowMs)
    }
}
