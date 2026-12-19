import XCTest
@testable import Tripmeter

final class ClockTests: XCTestCase {
    /// Monotonic milliseconds: two reads 50 ms apart differ by roughly 50.
    func testClockIsMonotonicMs() {
        let a = Clock.nowMs()
        usleep(50_000)
        let b = Clock.nowMs()
        XCTAssertTrue((45...200).contains(b - a), "difference was \(b - a) ms")
    }
}
