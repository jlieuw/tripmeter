import SwiftUI
import UIKit

@main
struct TripmeterApp: App {
    @State private var model = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            AverageSpeedScreen(model: model)
                .preferredColorScheme(.dark)
        }
        .onChange(of: scenePhase, initial: true) { _, phase in
            // Visible, like Android's onStart/onStop: .inactive (Control Center, call banner) keeps
            // GPS running; only .background stops it (and saves a final snapshot).
            let visible = phase != .background
            model.setActive(visible)
            // Keep the screen on while the tripmeter is visible.
            UIApplication.shared.isIdleTimerDisabled = visible
        }
    }
}
