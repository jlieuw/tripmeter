import SwiftUI

/// Single-line bold monospaced number, as large as fits its box (Android `AutoSizeNumber`).
struct AutoSizeNumber: View {
    let text: String
    var color: Color = Theme.value

    var body: some View {
        GeometryReader { geo in
            // Start from the box height (the line height is about 1.2 em) and let the text shrink
            // further when it is too wide.
            Text(verbatim: text)
                .font(.system(size: max(10, geo.size.height / 1.2), weight: .bold, design: .monospaced))
                .monospacedDigit()
                .foregroundStyle(color)
                .lineLimit(1)
                .minimumScaleFactor(0.01)
                .frame(width: geo.size.width, height: geo.size.height)
        }
    }
}

/// A value area without a box: separation comes from [HLine] / [VLine] between panels.
struct PanelFrame<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        content
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// Label and unit on top, a large number below (Android `LabeledValuePanel`).
struct ValuePanel: View {
    let label: LocalizedStringKey
    let value: String
    let unit: String

    var body: some View {
        PanelFrame {
            VStack(spacing: 0) {
                HStack(alignment: .firstTextBaseline) {
                    // The label yields space and truncates; the unit always stays on one line.
                    Text(label)
                        .font(.system(size: 16))
                        .foregroundStyle(Theme.label)
                        .lineLimit(1)
                        .truncationMode(.tail)
                    Spacer(minLength: 4)
                    Text(verbatim: unit)
                        .font(.system(size: 16))
                        .foregroundStyle(Theme.label)
                        .lineLimit(1)
                        .fixedSize()
                }
                AutoSizeNumber(text: value)
            }
        }
    }
}
