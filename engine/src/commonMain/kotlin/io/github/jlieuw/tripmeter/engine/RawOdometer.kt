package io.github.jlieuw.tripmeter.engine

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class Fix(val lat: Double, val lon: Double, val speedMps: Double?, val accuracyM: Double?)

sealed interface RawStep {
    data object Ignored : RawStep
    data object Started : RawStep
    data object Reanchored : RawStep
    data class Moved(
        val chord: Double,
        val dtAnchorS: Double,
        val step: Double,
        val committed: Boolean,
        val extra: Double,
    ) : RawStep
}

/**
 * Anchor/chord distance accumulator with a path-beyond-chord correction for curves.
 */
class RawOdometer {
    var factor: Double = 1.0
    var total: Double = 0.0
        private set
    val anchor: GeoPoint? get() = _anchor

    private var started = false
    private var _anchor: GeoPoint? = null
    private var last: GeoPoint? = null
    private var anchorTimeMs: Long = 0
    private var lastTimeMs: Long = 0
    private val trail = ArrayList<GeoPoint>()
    private var worstAcc: Double? = null

    fun resetLocation() {
        _anchor = null
        last = null
        trail.clear()
        worstAcc = null
    }

    fun add(fix: Fix, nowMs: Long): RawStep {
        val p = GeoPoint(fix.lat, fix.lon)
        val acc = fix.accuracyM

        if ((acc ?: 0.0) > 50.0) return RawStep.Ignored

        if (!started) {
            started = true
            _anchor = p; last = p; anchorTimeMs = nowMs; lastTimeMs = nowMs
            startTrail(p, acc)
            return RawStep.Started
        }
        val a = _anchor
        val l = last
        if (a == null || l == null) {
            _anchor = p; last = p
            startTrail(p, acc)
            return RawStep.Reanchored
        }

        val rawChord = Geo.distance(a, p)
        val chord = rawChord * factor
        val dtAnchor = (nowMs - anchorTimeMs) / 1000.0
        val step = Geo.distance(l, p) * factor
        val threshold = max(acc ?: 0.0, min(dtAnchor, 1.0) * 15.0)
        noteAccuracy(acc)

        val committed = chord >= threshold
        var extra = 0.0
        if (committed) {
            extra = pathBeyondChord(rawChord, p) * factor
            total += chord + extra
            _anchor = p; anchorTimeMs = nowMs
            startTrail(p, acc)
        } else if (Geo.distance(trail.last(), p) >= 1.0) {
            trail.add(p)
            if (trail.size > 5000) {
                val kept = trail.filterIndexed { i, _ -> i % 2 == 0 }
                trail.clear()
                trail.addAll(kept)
            }
        }
        last = p; lastTimeMs = nowMs
        return RawStep.Moved(chord, dtAnchor, step, committed, extra)
    }

    private fun noteAccuracy(acc: Double?) {
        if (acc == null) return
        val w = worstAcc
        worstAcc = if (w == null) acc else max(w, acc)
    }

    private fun startTrail(p: GeoPoint, acc: Double?) {
        trail.clear()
        trail.add(p)
        worstAcc = acc
    }

    /** Extra path length beyond the straight chord (never negative). */
    private fun pathBeyondChord(chord: Double, end: GeoPoint): Double {
        val w = worstAcc
        val tol = if (w == null) 15.0 else max(w * 1.5, 5.0)
        val start = trail.first()
        var prev = start
        var len = 0.0
        for (q in forwardAlong(start, end, trail.subList(1, trail.size))) {
            val seg = Geo.distanceBetween(prev.lat, q.lat, prev.lon, q.lon)
            if (seg >= tol) { len += seg; prev = q }
        }
        return max(len + Geo.distance(prev, end) - chord, 0.0)
    }

    private companion object {
        fun rad(deg: Double): Double = deg * PI / 180.0

        /** Keep only points making monotone forward progress along a to b. */
        fun forwardAlong(a: GeoPoint, b: GeoPoint, pts: List<GeoPoint>): List<GeoPoint> {
            if (pts.isEmpty()) return emptyList()
            val cosLat = cos(rad(a.lat))
            val ex = rad(b.lon - a.lon) * Geo.EARTH_RADIUS_M * cosLat
            val ey = rad(b.lat - a.lat) * Geo.EARTH_RADIUS_M
            val len = sqrt(ex * ex + ey * ey)
            if (len <= 0) return emptyList()
            val ux = ex / len
            val uy = ey / len
            val out = ArrayList<GeoPoint>()
            var best = 0.0
            for (q in pts) {
                val qx = rad(q.lon - a.lon) * Geo.EARTH_RADIUS_M * cosLat
                val qy = rad(q.lat - a.lat) * Geo.EARTH_RADIUS_M
                val proj = qx * ux + qy * uy
                if (proj > best && proj < len) { out.add(q); best = proj }
            }
            return out
        }
    }
}
