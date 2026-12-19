import CoreLocation
import XCTest
import TripmeterEngine
@testable import Tripmeter

final class LocationMappingTests: XCTestCase {
    private func location(accuracy: Double, course: Double, courseAccuracy: Double, speed: Double) -> CLLocation {
        CLLocation(
            coordinate: CLLocationCoordinate2D(latitude: 52.1, longitude: 5.2),
            altitude: 0,
            horizontalAccuracy: accuracy,
            verticalAccuracy: 1,
            course: course,
            courseAccuracy: courseAccuracy,
            speed: speed,
            speedAccuracy: 1,
            timestamp: Date()
        )
    }

    func testNegativeValuesBecomeNil() {
        let m = makeFix(location(accuracy: -1, course: -1, courseAccuracy: -1, speed: -1))
        XCTAssertNil(m.fix.speedMps)
        XCTAssertNil(m.fix.accuracyM)
        XCTAssertNil(m.bearing)
        XCTAssertNil(m.bearingAccuracy)
        XCTAssertEqual(m.fix.lat, 52.1, accuracy: 1e-9)
        XCTAssertEqual(m.fix.lon, 5.2, accuracy: 1e-9)
    }

    func testValidValuesPass() {
        let m = makeFix(location(accuracy: 5, course: 90, courseAccuracy: 3, speed: 12.5))
        XCTAssertEqual(m.fix.accuracyM?.doubleValue, 5)
        XCTAssertEqual(m.fix.speedMps?.doubleValue, 12.5)
        XCTAssertEqual(m.bearing, 90)
        XCTAssertEqual(m.bearingAccuracy, 3)
        XCTAssertEqual(m.fix.lat, 52.1, accuracy: 1e-9)
        XCTAssertEqual(m.fix.lon, 5.2, accuracy: 1e-9)
    }

    func testPermissionMapping() {
        // Location Services off wins over any authorisation.
        XCTAssertEqual(permissionStatus(servicesEnabled: false, authorization: .authorizedWhenInUse, accuracy: .fullAccuracy), .disabled)
        XCTAssertEqual(permissionStatus(servicesEnabled: false, authorization: .notDetermined, accuracy: .fullAccuracy), .disabled)
        XCTAssertEqual(permissionStatus(servicesEnabled: true, authorization: .notDetermined, accuracy: .fullAccuracy), .notAsked)
        XCTAssertEqual(permissionStatus(servicesEnabled: true, authorization: .denied, accuracy: .fullAccuracy), .denied)
        XCTAssertEqual(permissionStatus(servicesEnabled: true, authorization: .restricted, accuracy: .fullAccuracy), .denied)
        XCTAssertEqual(permissionStatus(servicesEnabled: true, authorization: .authorizedWhenInUse, accuracy: .reducedAccuracy), .reduced)
        XCTAssertEqual(permissionStatus(servicesEnabled: true, authorization: .authorizedAlways, accuracy: .reducedAccuracy), .reduced)
        XCTAssertNil(permissionStatus(servicesEnabled: true, authorization: .authorizedWhenInUse, accuracy: .fullAccuracy))
        XCTAssertNil(permissionStatus(servicesEnabled: true, authorization: .authorizedAlways, accuracy: .fullAccuracy))
    }
}
