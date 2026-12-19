import CoreLocation
import TripmeterEngine

/// Foreground GPS from CoreLocation, When-In-Use only, tuned for driving.
///
/// Main-actor confined: the manager is created on the main thread, so its delegate callbacks arrive
/// there too.
@MainActor
final class LocationService: NSObject, CLLocationManagerDelegate {
    var onLocation: ((CLLocation) -> Void)?
    var onAuthorizationChange: (() -> Void)?

    private let manager = CLLocationManager()

    /// Cached `CLLocationManager.locationServicesEnabled()`, which must not be called on the main
    /// thread. Assumed on until the first check returns, so the app never flashes "location off".
    private var servicesEnabled = true

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBestForNavigation
        manager.distanceFilter = kCLDistanceFilterNone
        manager.activityType = .automotiveNavigation
        refreshServicesEnabled()
    }

    /// The permission part of the location status (nil when location may be used with full accuracy).
    var permission: LocationStatus? {
        permissionStatus(
            servicesEnabled: servicesEnabled,
            authorization: manager.authorizationStatus,
            accuracy: manager.accuracyAuthorization
        )
    }

    func start() {
        refreshServicesEnabled()
        manager.startUpdatingLocation()
    }

    func stop() {
        manager.stopUpdatingLocation()
    }

    func requestPermission() {
        manager.requestWhenInUseAuthorization()
    }

    private func refreshServicesEnabled() {
        Task.detached(priority: .utility) { [weak self] in
            let enabled = CLLocationManager.locationServicesEnabled()
            await self?.setServicesEnabled(enabled)
        }
    }

    private func setServicesEnabled(_ enabled: Bool) {
        guard enabled != servicesEnabled else { return }
        servicesEnabled = enabled
        onAuthorizationChange?()
    }

    // MARK: CLLocationManagerDelegate

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        MainActor.assumeIsolated {
            for loc in locations {
                onLocation?(loc)
            }
        }
    }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        MainActor.assumeIsolated {
            // Also called when Location Services is switched in Settings: re-check it, then report.
            refreshServicesEnabled()
            onAuthorizationChange?()
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        // Nothing to do: a missing fix shows as "searching" / "unavailable" through the fix age.
    }
}
