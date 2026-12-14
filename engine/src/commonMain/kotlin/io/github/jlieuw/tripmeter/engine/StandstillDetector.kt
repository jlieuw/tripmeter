package io.github.jlieuw.tripmeter.engine

import kotlin.math.max

/**
 * How long the phone has not moved, for stopping background GPS on a forgotten phone.
 *
 * Movement is a fix more than [moveRadiusM] (or twice its accuracy, if larger) from an anchor; the
 * anchor then moves to that fix. Measured from the anchor rather than per step, so slow movement in
 * small steps still counts, while GPS drift around a parked phone does not. Time without any fix
 * also counts as standing still.
 */
class StandstillDetector(private val moveRadiusM: Double = 50.0) {
    private var anchor: GeoPoint? = null
    private var sinceMs: Long? = null

    /** Starts counting from [nowMs] with no anchor: the next fix becomes the anchor. */
    fun reset(nowMs: Long) {
        anchor = null
        sinceMs = nowMs
    }

    fun onFix(p: GeoPoint, accuracyM: Double?, nowMs: Long) {
        val a = anchor
        if (a == null) {
            anchor = p
            return
        }
        if (Geo.distance(a, p) > max(moveRadiusM, 2 * (accuracyM ?: 0.0))) {
            anchor = p
            sinceMs = nowMs
        }
    }

    /** Milliseconds since the last movement (or reset); 0 before the first reset. */
    fun stillForMs(nowMs: Long): Long = sinceMs?.let { max(0L, nowMs - it) } ?: 0L
}
