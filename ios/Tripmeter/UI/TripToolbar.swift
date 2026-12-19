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
///
/// The tap decision is made in `onEnded` from press state that only `onEnded` and the start of the
/// next press clear. The `@GestureState` reset (which SwiftUI may apply before or after `onEnded`)
/// only stops the repeat and marks the press interrupted, so the tap never depends on that order.
private struct HoldButton: View {
    let label: String
    let tap: InputAction
    let hold: InputAction
    let model: AppModel

    @Environment(\.scenePhase) private var scenePhase
    /// Resets to false by itself when the gesture ends or is cancelled by the system.
    @GestureState private var touching = false
    @State private var size: CGSize = .zero
    /// A press is in progress (set on touch-down inside; cleared by onEnded or the next press).
    @State private var pressed = false
    /// Waits for the timeout, then repeats the hold step. nil when not running.
    @State private var repeatTask: Task<Void, Never>?
    /// The press turned into a hold: release does not also tap.
    @State private var holding = false
    /// The finger left the button, or the scene went inactive: release does nothing.
    @State private var cancelled = false
    /// The gesture state was reset; if onEnded never follows (system cancel), the next touch starts
    /// a fresh press.
    @State private var interrupted = false

    var body: some View {
        Text(verbatim: label)
            .font(.system(size: 24))
            .foregroundStyle(Theme.label)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(touching && pressed && !cancelled ? Theme.separator : Color.clear)
            .contentShape(Rectangle())
            .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
            .gesture(
                DragGesture(minimumDistance: 0)
                    .updating($touching) { _, state, _ in state = true }
                    .onChanged { v in
                        if !pressed || interrupted {
                            // First event of a new gesture.
                            if inside(v.location) { begin() }
                        } else if !inside(v.location) {
                            cancelPress()
                        }
                    }
                    .onEnded { v in
                        // Decide first, from state the gesture-state reset never clears.
                        let tapped = pressed && !holding && !cancelled && inside(v.location)
                        stopRepeat()
                        pressed = false
                        holding = false
                        cancelled = false
                        interrupted = false
                        if tapped { model.execute([tap]) }
                    }
            )
            .onChange(of: touching) { _, now in
                // Gesture ended or was cancelled by the system: stop repeating. The tap decision is
                // left to onEnded (if it has not already run).
                if !now && pressed {
                    stopRepeat()
                    interrupted = true
                }
            }
            .onChange(of: scenePhase) { _, phase in
                if phase != .active { cancelPress() }
            }
            .onDisappear { cancelPress() }
            .accessibilityElement()
            .accessibilityLabel(Text(verbatim: label))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { model.execute([tap]) }
    }

    private func inside(_ p: CGPoint) -> Bool {
        p.x >= 0 && p.y >= 0 && p.x <= size.width && p.y <= size.height
    }

    private func begin() {
        stopRepeat()
        pressed = true
        holding = false
        cancelled = false
        interrupted = false
        let hold = hold
        let model = model
        repeatTask = Task { @MainActor in
            do {
                try await Task.sleep(for: longPressTimeout)
                // The sleep only throws if cancelled before its timer fired: re-check, so a release
                // that raced the wake-up never starts a hold step.
                guard !Task.isCancelled else { return }
                holding = true
                var i: Int32 = 0
                while true {
                    if HoldRepeat.shared.firesOnTick(i: i) { model.execute([hold]) }
                    i += 1
                    try await Task.sleep(for: .milliseconds(HoldRepeat.shared.TICK_MS))
                    guard !Task.isCancelled else { return }
                }
            } catch {
                // Cancelled: released, left the button, or the scene went inactive.
            }
        }
    }

    private func stopRepeat() {
        repeatTask?.cancel()
        repeatTask = nil
    }

    /// Stops the press in progress; its release then does nothing.
    private func cancelPress() {
        stopRepeat()
        if pressed {
            cancelled = true
            // Without a gesture reset (e.g. onDisappear) the next touch must still start a fresh press.
            interrupted = true
        }
    }
}
