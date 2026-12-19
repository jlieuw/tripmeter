package io.github.jlieuw.tripmeter.engine

import kotlin.math.min

/**
 * odoA time of a trip that has been restored (or created) but not yet bound to this session's
 * odometer. Such a trip is frozen (`r.timeMs <= odoA.timeMs` for every reading), so it shows its saved
 * values until the first engine state, or until a trip operation rebases it.
 */
const val PENDING_TIME_MS = Long.MAX_VALUE

val PENDING_READING = OdoReading(0.0, PENDING_TIME_MS)

/** The trips shown before the first fix: the snapshot (or fresh running trips), frozen and unbound. */
fun initialTrips(snapshot: TripsSnapshot?): Map<TripId, Trip> =
    if (snapshot == null) {
        TripId.entries.associateWith { TripOps.initialRunning(PENDING_READING, null) }
    } else {
        mapOf(TripId.TRIP1 to snapshot.trip1.restore(PENDING_READING), TripId.TRIP2 to snapshot.trip2.restore(PENDING_READING))
    }

/** Binds a still-pending trip to reading [r] (restore semantics: odoA = r, saved accum/time kept). */
fun bindPending(t: Trip, r: OdoReading): Trip {
    val d = t.data ?: return t
    return if (d.odoA.timeMs == PENDING_TIME_MS) t.copy(data = d.copy(odoA = r)) else t
}

fun Trip.isRunning(): Boolean {
    val d = data ?: return false
    return !d.stopped && !config.paused
}

/** A speed older than this (no new engine state) is shown as 0 instead of freezing on the last fix. */
const val SPEED_STALE_MS = 3000L

/** Speed to display at [nowMs]: the last engine state's speed, or 0 when there is none or it is stale. */
fun liveSpeedMps(state: OdoFix?, nowMs: Long): Double {
    val s = state ?: return 0.0
    return if (nowMs - s.timeMs > SPEED_STALE_MS) 0.0 else s.speedMps
}

/** Back-off before retry [attempt] (0-based) of a failed location flow: 2 s, 4 s, ... capped at 30 s. */
fun retryDelayMs(attempt: Long): Long = min(30_000L, 2_000L * (attempt.coerceIn(0L, 15L) + 1))

fun Map<TripId, Trip>.anyRunning(): Boolean = values.any { it.isRunning() }

fun Map<TripId, Trip>.toSnapshot(r: OdoReading): TripsSnapshot =
    TripsSnapshot(getValue(TripId.TRIP1).snapshot(r), getValue(TripId.TRIP2).snapshot(r))

/** Doppler speed below which the car counts as standing still (1 m/s = 3.6 km/h). */
const val STATIONARY_BELOW_MPS = 1.0

/**
 * The platform-neutral trip and GPS wiring: odometer engine, trips, heading tracker and standstill
 * detector, plus what to save. Platforms add the location source, clock, threading and file I/O.
 * Not thread-safe: callers confine it to one thread or a lock. Time is monotonic ms ([nowMs]).
 *
 * Mutations that change what must be persisted return the [TripsSnapshot] to save.
 */
class TripmeterCore(saved: TripsSnapshot?, nowMs: Long) {
    private val engine = OdometerEngine()
    private val headingTracker = HeadingTracker()

    /** Time without movement, for stopping background GPS on a forgotten phone. Counts from creation. */
    private val standstill = StandstillDetector().apply { reset(nowMs) }

    /** True once the first engine state of this session has bound the pending trips. */
    private var bound = false

    var trips: Map<TripId, Trip> = initialTrips(saved)
        private set

    /** The car's true course from GPS (degrees), frozen while slow or standing; null before the first. */
    val heading: Double? get() = headingTracker.heading

    var lastFix: Fix? = null
        private set

    /** Monotonic time at which [lastFix] was processed. */
    var lastFixMs: Long? = null
        private set

    fun setCalibrationFactor(f: Double) = engine.setCalibrationFactor(f)

    /** Standing-still filter: below [STATIONARY_BELOW_MPS] when [on], none when off. */
    fun setStationaryFilter(on: Boolean) {
        engine.stationaryBelowMps = if (on) STATIONARY_BELOW_MPS else null
    }

    fun resetLocation() = engine.resetLocation()

    /**
     * Feeds one fix: heading, odometer, binding of pending trips at the first engine state, standstill
     * and trip positions. Returns [bearingDeg] when it was a valid course sample, else null.
     */
    fun onFix(fix: Fix, bearingDeg: Double?, bearingAccuracyDeg: Double?, nowMs: Long): Double? {
        val courseSample = if (headingTracker.onSample(nowMs, fix.speedMps, bearingDeg, bearingAccuracyDeg)) bearingDeg else null
        val state = engine.onFix(fix, nowMs)
        var t = trips
        if (state != null && !bound) {
            bound = true
            val r = engine.read(nowMs)
            t = t.mapValues { (_, trip) -> bindPending(trip, r) }
        }
        val geo = GeoPoint(fix.lat, fix.lon)
        standstill.onFix(geo, fix.accuracyM, nowMs)
        trips = t.mapValues { (_, trip) -> TripOps.onPosition(trip, geo, fix.speedMps) }
        lastFix = fix
        lastFixMs = nowMs
        return courseSample
    }

    fun reading(nowMs: Long): OdoReading = engine.read(nowMs)

    fun speedMps(nowMs: Long): Double = liveSpeedMps(engine.state, nowMs)

    /** Applies [op] to the given trips at the current reading and position; returns the snapshot to save. */
    fun apply(ids: Set<TripId>, nowMs: Long, op: (Trip, OdoReading, GeoPoint?) -> Trip): TripsSnapshot {
        val r = engine.read(nowMs)
        val geo = lastFix?.let { GeoPoint(it.lat, it.lon) }
        trips = trips.mapValues { (id, t) -> if (id in ids) op(t, r, geo) else t }
        return trips.toSnapshot(r)
    }

    /** Runs [actions] (see [plan]); returns the snapshot to save. */
    fun execute(actions: Set<InputAction>, trip1Unit: DistanceUnit, trip2Unit: DistanceUnit, nowMs: Long): TripsSnapshot {
        var snap: TripsSnapshot? = null
        for ((ids, spec) in plan(actions, trip1Unit, trip2Unit)) {
            snap = apply(ids, nowMs) { t, r, geo -> spec.applyTo(t, r, geo) }
        }
        return snap ?: trips.toSnapshot(engine.read(nowMs))
    }

    /** Both trips take the opposite of Trip 1's reversed flag (if they differ, Trip 1 leads). */
    fun toggleReversed(nowMs: Long): TripsSnapshot {
        val target = !trips.getValue(TripId.TRIP1).config.reversed
        return apply(BOTH_TRIPS, nowMs) { t, r, geo -> TripOps.setReversed(t, r, target, geo) }
    }

    /** Both trips take the opposite of Trip 1's paused flag (if they differ, Trip 1 leads). */
    fun togglePaused(nowMs: Long): TripsSnapshot {
        val target = !trips.getValue(TripId.TRIP1).config.paused
        return apply(BOTH_TRIPS, nowMs) { t, r, geo -> TripOps.setPaused(t, r, target, geo) }
    }

    /** The periodic save: the snapshot while any trip is running, else null. */
    fun tick(nowMs: Long): TripsSnapshot? = if (trips.anyRunning()) trips.toSnapshot(engine.read(nowMs)) else null

    fun resetStandstill(nowMs: Long) = standstill.reset(nowMs)

    fun stillForMs(nowMs: Long): Long = standstill.stillForMs(nowMs)

    /** Location status from [permission] and the last fix's accuracy, speed and age. */
    fun locationStatus(permission: LocationStatus?, nowMs: Long): LocationStatus =
        liveLocationStatus(permission, lastFix?.accuracyM, lastFix?.speedMps, lastFixMs?.let { nowMs - it })

    private companion object {
        val BOTH_TRIPS = setOf(TripId.TRIP1, TripId.TRIP2)
    }
}
