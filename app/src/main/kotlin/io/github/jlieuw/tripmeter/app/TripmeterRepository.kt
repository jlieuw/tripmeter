package io.github.jlieuw.tripmeter.app

import android.app.Application
import android.content.Intent
import android.location.Location
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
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
import io.github.jlieuw.tripmeter.engine.LocationStatus
import io.github.jlieuw.tripmeter.engine.OdoReading
import io.github.jlieuw.tripmeter.engine.Trip
import io.github.jlieuw.tripmeter.engine.TripmeterCore
import io.github.jlieuw.tripmeter.engine.TripsSnapshot
import io.github.jlieuw.tripmeter.engine.anyRunning
import io.github.jlieuw.tripmeter.engine.liveLocationStatus
import io.github.jlieuw.tripmeter.engine.retryDelayMs

typealias TripId = io.github.jlieuw.tripmeter.engine.TripId

/**
 * Application-scoped owner of the location flow and the trip state, wrapping a [TripmeterCore].
 * All core calls happen under [lock]; saves run on a single-threaded IO context.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TripmeterRepository(
    private val app: Application,
    private val settings: SettingsRepository,
    private val store: StateStore,
    private val scope: CoroutineScope,
) {
    private val lock = Any()
    private val locationSource = LocationSource(app)
    private val permissionState = PermissionState(app)

    /**
     * Odometer, trips, heading and standstill. Guarded by [lock]. The standstill count starts at
     * process start too, for a service restarted by the system with the app off screen.
     */
    private val core = TripmeterCore(store.load(), SystemClock.elapsedRealtime())

    private val _trips = MutableStateFlow(core.trips)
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

    fun reading(): OdoReading = synchronized(lock) { core.reading(SystemClock.elapsedRealtime()) }

    fun speedMps(): Double = synchronized(lock) { core.speedMps(SystemClock.elapsedRealtime()) }

    /** Applies [op] to the given trips at the current reading and position, then saves. */
    fun apply(ids: Set<TripId>, op: (Trip, OdoReading, GeoPoint?) -> Trip) {
        synchronized(lock) { publishLocked(core.apply(ids, SystemClock.elapsedRealtime(), op)) }
    }

    /** Both trips toggle reversed (Trip 1 leads), then saves. */
    fun toggleReversed() {
        synchronized(lock) { publishLocked(core.toggleReversed(SystemClock.elapsedRealtime())) }
    }

    /** Both trips toggle paused (Trip 1 leads), then saves. */
    fun togglePaused() {
        synchronized(lock) { publishLocked(core.togglePaused(SystemClock.elapsedRealtime())) }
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
            courseSample = core.onFix(fix, bearing, bearingAccuracy, now)
            if (courseSample != null) _heading.value = core.heading
            _trips.value = core.trips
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
                        core.setCalibrationFactor(s.calibrationFactor)
                        core.setStationaryFilter(s.stationaryFilter)
                    }
                }
                .map { (s, wanted) -> s.forceLocationManager to wanted }
                .distinctUntilChanged()
                .flatMapLatest { (force, wanted) ->
                    if (lastForce != null && lastForce != force) synchronized(lock) { core.resetLocation() }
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
            synchronized(lock) { core.resetStandstill(SystemClock.elapsedRealtime()) }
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
        val still = synchronized(lock) { core.stillForMs(SystemClock.elapsedRealtime()) }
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
                    core.tick(SystemClock.elapsedRealtime())?.let { pendingSave.value = it }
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

    /** Must hold [lock]. Publishes the core's trips and hands [snap] to the saver. */
    private fun publishLocked(snap: TripsSnapshot) {
        _trips.value = core.trips
        pendingSave.value = snap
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
    }
}
