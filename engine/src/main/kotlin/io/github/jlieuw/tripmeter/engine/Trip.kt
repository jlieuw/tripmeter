package io.github.jlieuw.tripmeter.engine

data class TripConfig(val reversed: Boolean = false, val paused: Boolean = false)

data class TripData(
    val odoA: OdoReading,
    val accumulatedDistanceM: Double,
    val accumulatedTimeMs: Long,
    val stopped: Boolean,
    val maxSpeedMps: Double?,
    val geoA: GeoPoint?,
    val geoB: GeoPoint?,
)

data class Trip(val config: TripConfig = TripConfig(), val data: TripData? = null) {
    private fun frozen(d: TripData, r: OdoReading) = config.paused || d.stopped || r.timeMs <= d.odoA.timeMs

    fun distanceAt(r: OdoReading): Double {
        val d = data ?: return 0.0
        if (frozen(d, r)) return d.accumulatedDistanceM
        val delta = r.distanceM - d.odoA.distanceM
        return d.accumulatedDistanceM + if (config.reversed) -delta else delta
    }

    fun elapsedMsAt(r: OdoReading): Long {
        val d = data ?: return 0L
        if (frozen(d, r)) return d.accumulatedTimeMs
        return d.accumulatedTimeMs + (r.timeMs - d.odoA.timeMs)
    }

    fun averageSpeedMpsAt(r: OdoReading): Double {
        val ms = elapsedMsAt(r)
        return if (ms == 0L) 0.0 else distanceAt(r) / (ms / 1000.0)
    }
}

/** Pure trip operations; each returns a new [Trip]. See spec section 6. */
object TripOps {
    private fun fresh(r: OdoReading, geo: GeoPoint?) =
        TripData(r, 0.0, 0L, stopped = false, maxSpeedMps = null, geoA = geo, geoB = null)

    fun initialRunning(r: OdoReading, geo: GeoPoint?): Trip = Trip(TripConfig(), fresh(r, geo))

    private fun rebased(t: Trip, r: OdoReading, geo: GeoPoint?): TripData {
        val d = t.data!!
        return d.copy(
            odoA = r,
            accumulatedDistanceM = t.distanceAt(r),
            accumulatedTimeMs = t.elapsedMsAt(r),
            geoB = geo ?: d.geoB,
        )
    }

    fun reset(t: Trip, r: OdoReading, geo: GeoPoint?): Trip {
        val d = t.data ?: fresh(r, geo)
        return t.copy(data = d.copy(odoA = r, accumulatedDistanceM = 0.0, accumulatedTimeMs = 0L, maxSpeedMps = null, geoA = geo, geoB = geo ?: d.geoB))
    }

    fun add(t: Trip, r: OdoReading, deltaM: Double, geo: GeoPoint?): Trip {
        if (t.data == null) return t
        val d = rebased(t, r, geo)
        return t.copy(data = d.copy(accumulatedDistanceM = d.accumulatedDistanceM + deltaM))
    }

    fun set(t: Trip, r: OdoReading, distanceM: Double, elapsedMs: Long?, geo: GeoPoint?): Trip {
        val base = if (t.data == null) t.copy(data = fresh(r, geo)) else t
        val d = rebased(base, r, geo)
        return base.copy(data = d.copy(accumulatedDistanceM = distanceM, accumulatedTimeMs = elapsedMs ?: d.accumulatedTimeMs))
    }

    fun setReversed(t: Trip, r: OdoReading, reversed: Boolean, geo: GeoPoint?): Trip {
        if (t.data == null) return t.copy(config = t.config.copy(reversed = reversed))
        return t.copy(config = t.config.copy(reversed = reversed), data = rebased(t, r, geo))
    }

    fun setPaused(t: Trip, r: OdoReading, paused: Boolean, geo: GeoPoint?): Trip {
        if (t.data == null) return t.copy(config = t.config.copy(paused = paused))
        return t.copy(config = t.config.copy(paused = paused), data = rebased(t, r, geo))
    }

    fun start(t: Trip, r: OdoReading, geo: GeoPoint?): Trip {
        val base = if (t.data == null) t.copy(data = fresh(r, geo)) else t
        return base.copy(data = rebased(base, r, geo).copy(stopped = false, maxSpeedMps = null, geoA = geo, geoB = null))
    }

    fun stop(t: Trip, r: OdoReading, geo: GeoPoint?): Trip {
        if (t.data == null) return t
        return t.copy(data = rebased(t, r, geo).copy(stopped = true))
    }

    fun onPosition(t: Trip, geo: GeoPoint, speedMps: Double?): Trip {
        val d = t.data ?: return t
        if (d.stopped) return t
        var n = d
        if (n.geoA == null) n = n.copy(geoA = geo)
        if (!t.config.paused && (n.maxSpeedMps ?: 0.0) < (speedMps ?: 0.0)) n = n.copy(maxSpeedMps = speedMps)
        return if (n === d) t else t.copy(data = n)
    }
}
