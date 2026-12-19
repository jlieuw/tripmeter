import SwiftUI
import TripmeterEngine
import UIKit

/// The Average speed mode: Trip 1 and Trip 2, average speed (Trip 2) and current speed, with the
/// status bar on top and the trip toolbar at the bottom (Android `AverageSpeedMode.kt` in
/// `MainScreen.kt`). Units are the Android defaults: km and km/h.
struct AverageSpeedScreen: View {
    let model: AppModel

    var body: some View {
        VStack(spacing: 0) {
            StatusBar(status: model.status, onRequestPermission: model.requestPermission)
            values
                .contentShape(Rectangle())
                // Tap = reset Trip 1, long press = reset Trip 2 (the Android defaults). Only this
                // area reacts: the status bar and toolbar are outside it.
                .onTapGesture {
                    model.execute([.resetTrip1])
                }
                .onLongPressGesture(minimumDuration: longPressTimeout / .seconds(1)) {
                    // A short buzz confirms the long press did something.
                    UIImpactFeedbackGenerator(style: .medium).impactOccurred()
                    model.execute([.resetTrip2])
                }
            TripToolbar(model: model)
        }
        .background(Theme.background.ignoresSafeArea())
    }

    /// Trips (weight 5) over average speed | speed (weight 3), re-evaluated on every `now` change.
    private var values: some View {
        let reading = model.reading()
        let trip1 = model.trips[TripId.trip1]
        let trip2 = model.trips[TripId.trip2]
        let speedUnit = SpeedUnit.kmh.label
        let average = trip2.map { Format.shared.speed(mps: $0.averageSpeedMpsAt(r: reading), u: .kmh, extraDecimal: false) } ?? ""
        let speed = Format.shared.speed(mps: model.speedMps, u: .kmh, extraDecimal: false)

        return GeometryReader { geo in
            let lines: CGFloat = 1
            let available = max(0, geo.size.height - lines)
            VStack(spacing: 0) {
                TripsArea(
                    trip1: panel(trip1, label: "trip_1", hint: "hint_tap_reset", reading: reading),
                    trip2: panel(trip2, label: "trip_2", hint: "hint_long_press_reset", reading: reading)
                )
                .frame(height: available * 5 / 8)
                HLine()
                HStack(spacing: 0) {
                    ValuePanel(label: "average_speed", value: average, unit: speedUnit)
                    VLine()
                    ValuePanel(label: "speed", value: speed, unit: speedUnit)
                }
                .frame(height: available * 3 / 8)
            }
        }
    }

    private func panel(_ trip: Trip?, label: LocalizedStringKey, hint: LocalizedStringKey, reading: OdoReading) -> TripPanel {
        TripPanel(
            label: label,
            value: trip.map { Format.shared.trip(m: $0.distanceAt(r: reading), u: .km) } ?? "",
            unit: DistanceUnit.km.label,
            stopped: trip?.data?.stopped == true,
            paused: trip?.config.paused == true,
            reversed: trip?.config.reversed == true,
            hint: hint
        )
    }
}

/// Stacks the trips when the area is taller than wide, otherwise side by side, with a line between
/// (Android `OrientationFlex`).
private struct TripsArea: View {
    let trip1: TripPanel
    let trip2: TripPanel

    var body: some View {
        GeometryReader { geo in
            if geo.size.height > geo.size.width {
                VStack(spacing: 0) {
                    trip1
                    HLine()
                    trip2
                }
            } else {
                HStack(spacing: 0) {
                    trip1
                    VLine()
                    trip2
                }
            }
        }
    }
}
