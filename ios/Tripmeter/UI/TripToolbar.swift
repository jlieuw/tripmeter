import SwiftUI
import TripmeterEngine

/// Long-press timeout for the screen and the toolbar hold buttons.
let longPressTimeout: Duration = .milliseconds(400)

/// Reverse · − · Pauze · +, acting on both trips (Android `TripToolbar.kt`).
struct TripToolbar: View {
    let model: AppModel

    var body: some View {
        let trip1 = model.trips[TripId.trip1]
        VStack(spacing: 0) {
            HLine()
            HStack(spacing: 4) {
                // Both trips take the same value: if they differ, Trip 1 leads.
                ToolbarButton(label: "reverse", active: trip1?.config.reversed == true) {
                    model.toggleReversed()
                }
                HoldButton(label: "−", tap: .minus10, hold: .minus100, model: model)
                ToolbarButton(label: "pause", active: trip1?.config.paused == true) {
                    model.togglePaused()
                }
                HoldButton(label: "+", tap: .plus10, hold: .plus100, model: model)
            }
            .padding(4)
        }
    }
}

private struct ToolbarButton: View {
    let label: LocalizedStringKey
    let active: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .font(.system(size: 14))
                .foregroundStyle(active ? Theme.accent : Theme.label)
                .frame(maxWidth: .infinity, minHeight: 48)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressHighlightStyle())
    }
}

private struct PressHighlightStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(configuration.isPressed ? Theme.separator : Color.clear)
    }
}

/// Tap (released before the long-press timeout) applies [tap] once. Holding past the timeout starts
/// a task that ticks every `HoldRepeat.TICK_MS` from tick 0 and applies [hold] when it fires; it is
/// cancelled on release, when the finger leaves the button, and when the scene stops being active.
/// A tap therefore never also fires the hold step.
private struct HoldButton: View {
    let label: String
    let tap: InputAction
    let hold: InputAction
    let model: AppModel

    @Environment(\.scenePhase) private var scenePhase
    /// Resets to false by itself when the gesture ends or is cancelled by the system.
    @GestureState private var touching = false
    @State private var size: CGSize = .zero
    /// The current press: waits for the timeout, then repeats. nil when not pressed.
    @State private var pressTask: Task<Void, Never>?
    /// The press turned into a hold: release does not also tap.
    @State private var holding = false
    /// The finger left the button (or the press was interrupted): release does nothing.
    @State private var cancelled = false

    var body: some View {
        Text(verbatim: label)
            .font(.system(size: 24))
            .foregroundStyle(Theme.label)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(pressTask != nil ? Theme.separator : Color.clear)
            .contentShape(Rectangle())
            .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
            .gesture(
                DragGesture(minimumDistance: 0)
                    .updating($touching) { _, state, _ in state = true }
                    .onChanged { v in
                        if !inside(v.location) {
                            cancel()
                        } else if pressTask == nil && !cancelled {
                            begin()
                        }
                    }
                    .onEnded { v in
                        let tapped = pressTask != nil && !holding && !cancelled && inside(v.location)
                        cancel()
                        cancelled = false
                        if tapped { model.execute([tap]) }
                    }
            )
            .onChange(of: touching) { _, now in
                // Gesture cancelled without onEnded (e.g. a system interruption).
                if !now {
                    cancel()
                    cancelled = false
                }
            }
            .onChange(of: scenePhase) { _, phase in
                if phase != .active { cancel() }
            }
            .onDisappear { cancel() }
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: label))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { model.execute([tap]) }
    }

    private func inside(_ p: CGPoint) -> Bool {
        p.x >= 0 && p.y >= 0 && p.x <= size.width && p.y <= size.height
    }

    private func begin() {
        holding = false
        let hold = hold
        let model = model
        pressTask = Task { @MainActor in
            do {
                try await Task.sleep(for: longPressTimeout)
                holding = true
                var i: Int32 = 0
                while true {
                    if HoldRepeat.shared.firesOnTick(i: i) { model.execute([hold]) }
                    i += 1
                    try await Task.sleep(for: .milliseconds(HoldRepeat.shared.TICK_MS))
                }
            } catch {
                // Cancelled: released, left the button, or the scene went inactive.
            }
        }
    }

    /// Stops any press in progress; a later release then does nothing.
    private func cancel() {
        if pressTask != nil { cancelled = true }
        pressTask?.cancel()
        pressTask = nil
        holding = false
    }
}
