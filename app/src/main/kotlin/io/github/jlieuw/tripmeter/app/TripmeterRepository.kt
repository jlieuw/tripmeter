package io.github.jlieuw.tripmeter.app

import android.app.Application
import android.content.Intent
import android.location.Location
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import io.github.jlieuw.tripmeter.app.data.SettingsRepository
import io.github.jlieuw.tripmeter.app.data.StateStore
import io.github.jlieuw.tripmeter.app.location.LocationSource
import io.github.jlieuw.tripmeter.app.location.PermissionState
import io.github.jlieuw.tripmeter.engine.Fix
import io.github.jlieuw.tripmeter.engine.GeoPoint
import io.github.jlieuw.tripmeter.engine.HeadingTracker
import io.github.jlieuw.tripmeter.engine.LocationStatus
import io.github.jlieuw.tripmeter.engine.OdoFix
import io.github.jlieuw.tripmeter.engine.OdoReading
import io.github.jlieuw.tripmeter.engine.OdometerEngine
import io.github.jlieuw.tripmeter.engine.StandstillDetector
import io.github.jlieuw.tripmeter.engine.Trip
import io.github.jlieuw.tripmeter.engine.TripOps
import io.github.jlieuw.tripmeter.engine.TripsSnapshot
import io.github.jlieuw.tripmeter.engine.liveLocationStatus
import io.github.jlieuw.tripmeter.engine.restore
import io.github.jlieuw.tripmeter.engine.snapshot

typealias TripId = io.github.jlieuw.tripmeter.engine.TripId

/**
 * odoA time of a trip that has been restored (or created) but not yet bound to this session's
 * odometer. Such a trip is frozen (`r.timeMs <= odoA.timeMs` for every reading), so it shows its saved
 * values until the first engine state, or until a trip operation rebases it.
 */
internal const val PENDING_TIME_MS = Long.MAX_VALUE

internal val PENDING_READING = OdoReading(0.0, PENDING_TIME_MS)

/** The trips shown before the first fix: the snapshot (or fresh running trips), frozen and unbound. */
internal fun initialTrips(snapshot: TripsSnapshot?): Map<TripId, Trip> =
    if (snapshot == null) {
        TripId.entries.associateWith { TripOps.initialRunning(PENDING_READING, null) }
    } else {
        mapOf(TripId.TRIP1 to snapshot.trip1.restore(PENDING_READING), TripId.TRIP2 to snapshot.trip2.restore(PENDING_READING))
    }

/** Binds a still-pending trip to reading [r] (restore semantics: odoA = r, saved accum/time kept). */
internal fun bindPending(t: Trip, r: OdoReading): Trip {
    val d = t.data ?: return t
    return if (d.odoA.timeMs == PENDING_TIME_MS) t.copy(data = d.copy(odoA = r)) else t
}

internal fun Trip.isRunning(): Boolean {
    val d = data ?: return false
    return !d.stopped && !config.paused
}

/** A speed older than this (no new engine state) is shown as 0 instead of freezing on the last fix. */
internal const val SPEED_STALE_MS = 3000L

/** Speed to display at [nowMs]: the last engine state's speed, or 0 when there is none or it is stale. */
internal fun liveSpeedMps(state: OdoFix?, nowMs: Long): Double {
    val s = state ?: return 0.0
    return if (nowMs - s.timeMs > SPEED_STALE_MS) 0.0 else s.speedMps
}

/** Back-off before retry [attempt] (0-based) of a failed location flow: 2 s, 4 s, ... capped at 30 s. */
internal fun retryDelayMs(attempt: Long): Long = min(30_000L, 2_000L * (attempt.coerceIn(0L, 15L) + 1))

internal fun Map<TripId, Trip>.anyRunning(): Boolean = values.any { it.isRunning() }

internal fun Map<TripId, Trip>.toSnapshot(r: OdoReading): TripsSnapshot =
    TripsSnapshot(getValue(TripId.TRIP1).snapshot(r), getValue(TripId.TRIP2).snapshot(r))

/**
 * Application-scoped owner of the location flow, the odometer engine and the trip state.
 * All engine/trip mutation happens under [lock]; saves run on a single-threaded IO context.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TripmeterRepository(
    private val app: Application,
    private val settings: SettingsRepository,
    private val store: StateStore,
    private val scope: CoroutineScope,
) {
    private val lock = Any()
    private val engine = OdometerEngine()
    private val locationSource = LocationSource(app)
    private val permissionState = PermissionState(app)

    /** True once the first engine state of this process has bound the pending trips. */
    private var bound = false

    private val _trips = MutableStateFlow(initialTrips(store.load()))
    val trips: StateFlow<Map<TripId, Trip>> = _trips.asStateFlow()

    private val _lastFix = MutableStateFlow<Location?>(null)
    val lastFix: StateFlow<Location?> = _lastFix.asStateFlow()

    private val _locationStatus = MutableStateFlow(LocationStatus.SEARCHING)
    val locationStatus: StateFlow<LocationStatus> = _locationStatus.asStateFlow()

    private val _calibrationFixes = MutableSharedFlow<Pair<Fix, Long>>(
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val calibrationFixes: SharedFlow<Pair<Fix, Long>> = _calibrationFixes.asSharedFlow()

    private val headingTracker = HeadingTracker()

    private val _heading = MutableStateFlow<Double?>(null)

    /** The car's true course from GPS (degrees), frozen while slow or standing; null before the first. */
    val heading: StateFlow<Double?> = _heading.asStateFlow()

    private val _courseSamples = MutableSharedFlow<Double>(
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Every valid GPS course sample (true degrees), for the compass calibration. */
    val courseSamples: SharedFlow<Double> = _courseSamples.asSharedFlow()

    private val fineGranted = MutableStateFlow(permissionState.hasFine())
    private val pendingSave = MutableStateFlow<TripsSnapshot?>(null)
    private val saveDispatcher = Dispatchers.IO.limitedParallelism(1)

    /**
     * Whether the background GPS service should run ([backgroundServiceWanted]); null until
     * first evaluated in this process. [BackgroundGpsService] reads it after `startForeground` and
     * stops itself when it is false, so a stop never races a pending start.
     */
    @Volatile
    var backgroundServiceWanted: Boolean? = null
        private set

    private val serviceLock = Any()

    /** True while the activity is started (on screen); GPS in the background needs the service. */
    private val visible = MutableStateFlow(false)

    /** Background GPS stopped (notification "Stop" or standstill) until the app is next on screen. */
    private val suspended = MutableStateFlow(false)

    /**
     * Time without movement, for stopping background GPS on a forgotten phone. Guarded by [lock].
     * Counts from process start too, for a service restarted by the system with the app off screen.
     */
    private val standstill = StandstillDetector().apply { reset(SystemClock.elapsedRealtime()) }

    private val serviceWantedFlow: Flow<Boolean> = combine(
        settings.settings.map { it.backgroundGps },
        fineGranted,
        _trips.map { it.anyRunning() },
        suspended,
    ) { bg, granted, running, susp -> backgroundServiceWanted(bg, granted, running, susp) }
        .distinctUntilChanged()

    init {
        refreshPermission()
        startSaver()
        startLocation()
        startBackgroundServiceControl()
        startTicker()
    }

    fun reading(): OdoReading = synchronized(lock) { engine.read(SystemClock.elapsedRealtime()) }

    fun speedMps(): Double = synchronized(lock) { liveSpeedMps(engine.state, SystemClock.elapsedRealtime()) }

    /** Applies [op] to the given trips at the current reading and position, then saves. */
    fun apply(ids: Set<TripId>, op: (Trip, OdoReading, GeoPoint?) -> Trip) {
        synchronized(lock) {
            val r = engine.read(SystemClock.elapsedRealtime())
            val geo = _lastFix.value?.let { GeoPoint(it.latitude, it.longitude) }
            _trips.value = _trips.value.mapValues { (id, t) -> if (id in ids) op(t, r, geo) else t }
            requestSaveLocked(r)
        }
    }

    /** Re-reads permission and services state; starts/stops location collection accordingly. */
    fun refreshPermission() {
        fineGranted.value = permissionState.hasFine()
        recomputeStatus()
    }

    private fun onLocation(loc: Location) {
        val now = SystemClock.elapsedRealtime()
        val fix = Fix(
            loc.latitude,
            loc.longitude,
            if (loc.hasSpeed()) loc.speed.toDouble() else null,
            if (loc.hasAccuracy()) loc.accuracy.toDouble() else null,
        )
        val bearing = if (loc.hasBearing()) loc.bearing.toDouble() else null
        val bearingAccuracy = if (loc.hasBearingAccuracy()) loc.bearingAccuracyDegrees.toDouble() else null
        var courseSample: Double? = null
        synchronized(lock) {
            if (headingTracker.onSample(now, fix.speedMps, bearing, bearingAccuracy)) {
                courseSample = bearing
                _heading.value = headingTracker.heading
            }
            val state = engine.onFix(fix, now)
            var trips = _trips.value
            if (state != null && !bound) {
                bound = true
                val r = engine.read(now)
                trips = trips.mapValues { (_, t) -> bindPending(t, r) }
            }
            val geo = GeoPoint(fix.lat, fix.lon)
            standstill.onFix(geo, fix.accuracyM, now)
            trips = trips.mapValues { (_, t) -> TripOps.onPosition(t, geo, fix.speedMps) }
            _trips.value = trips
            _lastFix.value = loc
        }
        _calibrationFixes.tryEmit(fix to now)
        courseSample?.let { _courseSamples.tryEmit(it) }
    }

    private fun startLocation() {
        var lastForce: Boolean? = null
        scope.launch {
            val on = combine(fineGranted, visible, serviceWantedFlow) { granted, vis, service ->
                locationWanted(granted, vis, service)
            }
            combine(settings.settings, on) { s, wanted -> s to wanted }
                .onEach { (s, _) ->
                    synchronized(lock) {
                        engine.setCalibrationFactor(s.calibrationFactor)
                        engine.stationaryBelowMps = if (s.stationaryFilter) STATIONARY_BELOW_MPS else null
                    }
                }
                .map { (s, wanted) -> s.forceLocationManager to wanted }
                .distinctUntilChanged()
                .flatMapLatest { (force, wanted) ->
                    if (lastForce != null && lastForce != force) synchronized(lock) { engine.resetLocation() }
                    lastForce = force
                    if (wanted) {
                        // Retry with back-off instead of silently ending location updates.
                        locationSource.fixes(force).retryWhen { e, attempt -> retryAfter("Location updates failed", e, attempt) }
                    } else {
                        emptyFlow()
                    }
                }
                .retryWhen { e, attempt -> retryAfter("Location pipeline failed", e, attempt) }
                .collect { loc ->
                    // A bad fix must not end the collector (and with it all location updates).
                    try {
                        onLocation(loc)
                    } catch (e: Exception) {
                        Log.w(TAG, "Handling a location fix failed", e)
                    }
                }
        }
    }

    /** retryWhen predicate: logs [e], waits min(30 s, 2 s × (attempt + 1)), then retries. */
    private suspend fun retryAfter(what: String, e: Throwable, attempt: Long): Boolean {
        if (e is CancellationException) return false
        Log.w(TAG, "$what (attempt ${attempt + 1}); retrying", e)
        delay(retryDelayMs(attempt))
        return true
    }

    private fun startBackgroundServiceControl() {
        scope.launch {
            serviceWantedFlow.collect { run -> setBackgroundService(run) }
        }
    }

    /**
     * Re-evaluates whether the background GPS service should run and starts/stops it accordingly.
     * Idempotent. Called when the activity comes to the foreground (where a foreground-service start
     * is allowed), so a start that failed earlier (e.g. process started in the background) is retried.
     */
    fun syncBackgroundService() {
        scope.launch {
            val run = backgroundServiceWanted(
                settings.settings.first().backgroundGps,
                permissionState.hasFine(),
                _trips.value.anyRunning(),
                suspended.value,
            )
            setBackgroundService(run)
        }
    }

    /**
     * The activity was started ([v] true) or stopped. On screen: GPS runs and a stopped background GPS
     * may start again. Off screen: GPS only runs with the background service, and the standstill
     * count starts.
     */
    fun setVisible(v: Boolean) {
        if (v) {
            suspended.value = false
            BackgroundGpsService.cancelStandstillNotice(app)
        } else {
            synchronized(lock) { standstill.reset(SystemClock.elapsedRealtime()) }
        }
        visible.value = v
        // In the foreground a foreground-service start is allowed: retry one that failed earlier.
        if (v) syncBackgroundService()
    }

    /** Stops background GPS until the app is next on screen (notification "Stop"). */
    fun suspendBackgroundGps() {
        suspended.value = true
    }

    /** Off screen with background GPS running and no movement for [STANDSTILL_STOP_MS]: stop it. */
    private fun checkStandstill() {
        val still = synchronized(lock) { standstill.stillForMs(SystemClock.elapsedRealtime()) }
        if (!suspended.value && standstillStop(visible.value, backgroundServiceWanted == true, still)) {
            suspended.value = true
            BackgroundGpsService.showStandstillNotice(app)
        }
    }

    private fun setBackgroundService(run: Boolean) = synchronized(serviceLock) {
        backgroundServiceWanted = run
        val intent = Intent(app, BackgroundGpsService::class.java)
        try {
            if (run) {
                // Already foreground: a redundant start would leave a pending startForeground that a
                // later stopService could race.
                if (!BackgroundGpsService.isForeground) ContextCompat.startForegroundService(app, intent)
            } else if (BackgroundGpsService.isForeground) {
                // Only stop a service that has reached startForeground; a start still pending stops
                // itself once it sees backgroundServiceWanted == false.
                app.stopService(intent)
            }
        } catch (e: Exception) {
            // e.g. ForegroundServiceStartNotAllowedException when the process starts in the background;
            // retried by syncBackgroundService() on the next activity start.
            Log.w(TAG, "Could not ${if (run) "start" else "stop"} background GPS service", e)
        }
    }

    /**
     * Once a second: recompute the location status, stop background GPS after a standstill, and save
     * while any trip is running.
     */
    private fun startTicker() {
        scope.launch {
            while (true) {
                delay(1000)
                refreshPermission()
                checkStandstill()
                synchronized(lock) {
                    if (_trips.value.anyRunning()) requestSaveLocked(engine.read(SystemClock.elapsedRealtime()))
                }
            }
        }
    }

    private fun recomputeStatus() {
        val loc = _lastFix.value
        val fixAgeMs = loc?.let { SystemClock.elapsedRealtime() - it.elapsedRealtimeNanos / 1_000_000 }
        _locationStatus.value = liveLocationStatus(
            permissionState.status(),
            loc?.takeIf { it.hasAccuracy() }?.accuracy?.toDouble(),
            loc?.takeIf { it.hasSpeed() }?.speed?.toDouble(),
            fixAgeMs,
        )
    }

    /** Must hold [lock]. Freezes the trips at [r] and hands the snapshot to the saver. */
    private fun requestSaveLocked(r: OdoReading) {
        pendingSave.value = _trips.value.toSnapshot(r)
    }

    /** Writes the latest requested snapshot (conflated, in order) on a single-threaded IO context. */
    private fun startSaver() {
        scope.launch(saveDispatcher) {
            pendingSave.filterNotNull().collect { snap ->
                try {
                    store.save(snap)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Any failure (I/O, serialization, ...) must not end the saver.
                    Log.w(TAG, "Saving trip state failed", e)
                }
            }
        }
    }

    private companion object {
        const val TAG = "TripmeterRepository"

        /** Doppler speed below which the car counts as standing still (1 m/s = 3.6 km/h). */
        const val STATIONARY_BELOW_MPS = 1.0
    }
}
