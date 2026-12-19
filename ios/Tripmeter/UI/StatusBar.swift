import SwiftUI
import TripmeterEngine
import UIKit

/// What the status bar shows for a location status (Android `StatusBar.kt` `messageFor`).
struct StatusMessage {
    enum Action { case requestPermission, openSettings }

    let text: LocalizedStringKey
    let button: LocalizedStringKey?
    let action: Action?

    /// nil when the status is OK (bar hidden).
    static func forStatus(_ s: LocationStatus) -> StatusMessage? {
        switch s {
        case .ok:
            return nil
        case .searching:
            return StatusMessage(text: "status_searching", button: nil, action: nil)
        case .disabled:
            // iOS has no deep link to Location Services; the app's Settings page is the closest.
            return StatusMessage(text: "status_location_off", button: "status_enable", action: .openSettings)
        case .notAsked:
            return StatusMessage(text: "status_permission_denied", button: "status_allow", action: .requestPermission)
        case .denied:
            return StatusMessage(text: "status_permission_denied", button: "status_allow", action: .openSettings)
        case .reduced:
            return StatusMessage(text: "status_precise_required", button: "status_resolve", action: .openSettings)
        case .poor:
            return StatusMessage(text: "status_poor", button: nil, action: nil)
        case .unavailable:
            return StatusMessage(text: "status_unavailable", button: nil, action: nil)
        default:
            // Unreachable: only needed because the Kotlin enum is bridged as a class, so the
            // switch cannot be exhaustive.
            return nil
        }
    }
}

/// GPS / permission message bar; hidden when the status is OK.
struct StatusBar: View {
    let status: LocationStatus
    let onRequestPermission: () -> Void

    var body: some View {
        if let m = StatusMessage.forStatus(status) {
            HStack {
                Text(m.text)
                    .foregroundStyle(Theme.onWarningBar)
                    .frame(maxWidth: .infinity, alignment: .leading)
                if let button = m.button, let action = m.action {
                    Button {
                        perform(action)
                    } label: {
                        Text(button).fontWeight(.medium)
                    }
                    .tint(Theme.accent)
                    .frame(minHeight: 44)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 4)
            .frame(minHeight: 40)
            .background(Theme.warningBar)
        }
    }

    private func perform(_ action: StatusMessage.Action) {
        switch action {
        case .requestPermission:
            onRequestPermission()
        case .openSettings:
            if let url = URL(string: UIApplication.openSettingsURLString) {
                UIApplication.shared.open(url)
            }
        }
    }
}
