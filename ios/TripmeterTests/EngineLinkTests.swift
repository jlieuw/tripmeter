import XCTest
import TripmeterEngine

/// Proves the app links the shared Kotlin engine: the number comes from `Format.trip` in commonMain.
final class EngineLinkTests: XCTestCase {
    func testFormatTripComesFromEngine() {
        XCTAssertEqual(Format.shared.trip(m: 1234.0, u: .km), "1.23")
    }
}
