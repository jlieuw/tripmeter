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
            let active = phase == .active
            model.setActive(active)
            // Keep the screen on while the tripmeter is visible.
            UIApplication.shared.isIdleTimerDisabled = active
        }
    }
}
