import SwiftUI
import TripmeterEngine

@main
struct TripmeterApp: App {
    var body: some Scene {
        WindowGroup {
            // Placeholder until the Average speed screen exists: shows a value formatted by the engine.
            Text(Format.shared.trip(m: 1234.0, u: .km))
                .font(.largeTitle.monospacedDigit())
        }
    }
}
