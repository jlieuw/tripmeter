import CoreLocation
import Foundation
import Observation
import os
import TripmeterEngine

private let saveLog = Logger(subsystem: "io.github.jlieuw.tripmeter", category: "AppModel")

/// The app's state: one engine core fed by CoreLocation, the monotonic clock, and `trips.json`.
///
/// The Kotlin core is not thread-safe, so it is only touched on the main actor. Saving encodes the
/// JSON here and only writes the file on a serial background queue.
@MainActor
@Observable
final class AppModel {
    /// Monotonic ms, refreshed every 100 ms while active; drives the UI.
    private(set) var now: Int64

    private(set) var trips: [TripId: Trip]

    /// Permission part of the status (nil when fine), refreshed when authorisation changes.
    private var permission: LocationStatus?

    @ObservationIgnored private let core: TripmeterCore
    @ObservationIgnored private let location = LocationService()
    @ObservationIgnored private let store: TripStore
    @ObservationIgnored private let saveQueue = DispatchQueue(label: "io.github.jlieuw.tripmeter.save", qos: .utility)
    @ObservationIgnored private var frameTimer: Timer?
    @ObservationIgnored private var tickTimer: Timer?
    /// Whether the scene is active (visible); location only runs then.
    @ObservationIgnored private var isActive = false

    /// CoreLocation may first deliver a cached fix from before the app was away; older ones are dropped.
    private static let maxFixAgeS: TimeInterval = 10

    init(store: TripStore = TripStore()) {
        let now = Clock.nowMs()
        self.store = store
        let core = TripmeterCore(saved: store.load(), nowMs: now)
        core.setCalibrationFactor(f: 1.0)
        core.setStationaryFilter(on: true)
        self.core = core
        self.now = now
        self.trips = core.trips
        self.permission = location.permission

        location.onLocation = { [weak self] loc in self?.onLocation(loc) }
        location.onAuthorizationChange = { [weak self] in self?.refreshPermission() }
    }

    var speedMps: Double { core.speedMps(nowMs: now) }

    var status: LocationStatus { core.locationStatus(permission: permission, nowMs: now) }

    /// The odometer reading at [now], for showing the trips.
    func reading() -> OdoReading { core.reading(nowMs: now) }

    /// Starts or stops location and the timers; follows the scene phase (active = visible).
    func setActive(_ active: Bool) {
        isActive = active
        if active {
            permission = location.permission
            location.start()
            startTimers()
            refreshNow()
        } else {
            location.stop()
            stopTimers()
            refreshNow()
            if let snap = core.tick(nowMs: now) { save(snap) }
        }
    }

    func requestPermission() {
        location.requestPermission()
    }

    func execute(_ actions: Set<InputAction>) {
        refreshNow()
        save(core.execute(actions: actions, trip1Unit: .km, trip2Unit: .km, nowMs: now))
    }

    func toggleReversed() {
        refreshNow()
        save(core.toggleReversed(nowMs: now))
    }

    func togglePaused() {
        refreshNow()
        save(core.togglePaused(nowMs: now))
    }

    // MARK: Private

    private func onLocation(_ loc: CLLocation) {
        guard -loc.timestamp.timeIntervalSinceNow <= Self.maxFixAgeS else { return }
        refreshNow()
        let m = makeFix(loc)
        _ = core.onFix(
            fix: m.fix,
            bearingDeg: m.bearing.map { KotlinDouble(value: $0) },
            bearingAccuracyDeg: m.bearingAccuracy.map { KotlinDouble(value: $0) },
            nowMs: now
        )
        trips = core.trips
    }

    /// Called when authorisation or Location Services changes. Once the user has granted access
    /// (for example from the in-app prompt) while the app is visible, (re)starts location updates
    /// without waiting for a scene-phase change.
    private func refreshPermission() {
        let p = location.permission
        permission = p
        if isActive && p != .notAsked && p != .denied {
            location.start()
        }
    }

    private func refreshNow() {
        now = Clock.nowMs()
    }

    private func tick() {
        refreshNow()
        if let snap = core.tick(nowMs: now) { save(snap) }
    }

    private func startTimers() {
        guard frameTimer == nil else { return }
        // Common modes: the display and the 1 s saves keep running while a gesture is tracking.
        let frame = Timer(timeInterval: 0.1, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.refreshNow() }
        }
        let tick = Timer(timeInterval: 1.0, repeats: true) { [weak self] _ in
            MainActor.assumeIsolated { self?.tick() }
        }
        RunLoop.main.add(frame, forMode: .common)
        RunLoop.main.add(tick, forMode: .common)
        frameTimer = frame
        tickTimer = tick
    }

    private func stopTimers() {
        frameTimer?.invalidate()
        tickTimer?.invalidate()
        frameTimer = nil
        tickTimer = nil
    }

    /// Updates the observed trips, then writes [snap] off the main thread (encoded here: the Kotlin
    /// objects stay on the main actor).
    private func save(_ snap: TripsSnapshot) {
        trips = core.trips
        let json = TripsJson.shared.encode(s: snap)
        let store = store
        saveQueue.async {
            do {
                try store.write(json: json)
            } catch {
                saveLog.error("Saving trips failed: \(error.localizedDescription, privacy: .public)")
            }
        }
    }
}
