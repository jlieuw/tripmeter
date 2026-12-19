import SwiftUI

/// App colours: the dark values of the Android theme (`ui/theme/Theme.kt`, `DarkAppColors`).
enum Theme {
    static let background = Color.black
    static let label = Color(hex: 0x9AA4AE)
    /// Brand amber.
    static let accent = Color(hex: 0xFFB300)
    /// Thin lines between values.
    static let separator = Color(hex: 0x2A2F35)
    /// Large values and other primary text.
    static let value = Color.white
    /// GPS / permission message bar.
    static let warningBar = Color(hex: 0x5A3A00)
    static let onWarningBar = Color.white
}

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}

/// Thin horizontal line between rows of values.
struct HLine: View {
    var body: some View {
        Theme.separator.frame(height: 1)
    }
}

/// Thin vertical line between values side by side.
struct VLine: View {
    var body: some View {
        Theme.separator.frame(width: 1)
    }
}
