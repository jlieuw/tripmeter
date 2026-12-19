import XCTest
import TripmeterEngine
@testable import Tripmeter

final class TripStoreTests: XCTestCase {
    private var dir: URL!

    override func setUpWithError() throws {
        dir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
    }

    override func tearDownWithError() throws {
        try? FileManager.default.removeItem(at: dir)
    }

    private var fileURL: URL { dir.appendingPathComponent("trips.json") }

    func testRoundTrip() throws {
        let snapshot = try XCTUnwrap(TripmeterCore(saved: nil, nowMs: 0).tick(nowMs: 1000))
        let store = TripStore(url: fileURL)
        try store.save(snapshot)
        XCTAssertEqual(store.load(), snapshot)
    }

    func testMissingFileLoadsNil() {
        XCTAssertNil(TripStore(url: fileURL).load())
    }

    func testCorruptFileLoadsNil() throws {
        try Data("{not json".utf8).write(to: fileURL)
        XCTAssertNil(TripStore(url: fileURL).load())
    }
}
