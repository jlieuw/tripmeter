import Foundation
import TripmeterEngine

/// Loads and saves the trips as `trips.json`, in the same JSON format as Android (`TripsJson`).
struct TripStore {
    let url: URL

    init(url: URL = TripStore.defaultURL) {
        self.url = url
    }

    /// `Application Support/trips.json` in the app's container.
    static var defaultURL: URL {
        URL.applicationSupportDirectory.appendingPathComponent("trips.json")
    }

    /// The saved trips, or nil when the file is missing or cannot be read or decoded.
    func load() -> TripsSnapshot? {
        guard let data = try? Data(contentsOf: url), let text = String(data: data, encoding: .utf8) else {
            return nil
        }
        return TripsJson.shared.decode(text: text)
    }

    func save(_ s: TripsSnapshot) throws {
        try write(json: TripsJson.shared.encode(s: s))
    }

    /// Writes already-encoded JSON atomically, creating the directory when needed. Safe off the main
    /// thread (touches no engine objects), so callers encode on the main actor and write elsewhere.
    func write(json: String) throws {
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try Data(json.utf8).write(to: url, options: .atomic)
    }
}
