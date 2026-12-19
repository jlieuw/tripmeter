import SwiftUI

/// One trip: label with its flags, the distance as large as fits, the unit and a reset hint.
struct TripPanel: View {
    let label: LocalizedStringKey
    let value: String
    let unit: String
    let stopped: Bool
    let paused: Bool
    let reversed: Bool
    let hint: LocalizedStringKey

    var body: some View {
        PanelFrame {
            VStack(spacing: 0) {
                HStack(alignment: .firstTextBaseline) {
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Text(label).font(.system(size: 16)).foregroundStyle(Theme.label)
                        if stopped { flag("flag_stopped") }
                        if paused { flag("flag_paused") }
                        if reversed { flag("flag_reversed") }
                    }
                    .lineLimit(1)
                    Spacer(minLength: 4)
                    Text(verbatim: unit)
                        .font(.system(size: 16))
                        .foregroundStyle(Theme.label)
                        .fixedSize()
                }
                AutoSizeNumber(text: value)
                Text(hint)
                    .font(.system(size: 12))
                    .foregroundStyle(Theme.label)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
            }
        }
    }

    private func flag(_ key: LocalizedStringKey) -> some View {
        Text(key).font(.system(size: 14)).foregroundStyle(Theme.accent)
    }
}
