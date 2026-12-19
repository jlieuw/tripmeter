import CoreLocation
import TripmeterEngine

/// Maps a CoreLocation fix to the engine's [Fix] plus course and course accuracy. CoreLocation marks
/// an unknown value with a negative number; those become nil and are never fed to the engine.
func makeFix(_ loc: CLLocation) -> (fix: Fix, bearing: Double?, bearingAccuracy: Double?) {
    let fix = Fix(
        lat: loc.coordinate.latitude,
        lon: loc.coordinate.longitude,
        speedMps: nonNegative(loc.speed).map { KotlinDouble(value: $0) },
        accuracyM: nonNegative(loc.horizontalAccuracy).map { KotlinDouble(value: $0) }
    )
    return (fix, nonNegative(loc.course), nonNegative(loc.courseAccuracy))
}

/// The permission part of the location status: nil when location may be used with full accuracy.
func permissionStatus(
    servicesEnabled: Bool,
    authorization: CLAuthorizationStatus,
    accuracy: CLAccuracyAuthorization
) -> LocationStatus? {
    guard servicesEnabled else { return .disabled }
    switch authorization {
    case .notDetermined:
        return .notAsked
    case .denied, .restricted:
        return .denied
    case .authorizedWhenInUse, .authorizedAlways:
        return accuracy == .reducedAccuracy ? .reduced : nil
    @unknown default:
        return .denied
    }
}

private func nonNegative(_ v: Double) -> Double? {
    v >= 0 && v.isFinite ? v : nil
}
