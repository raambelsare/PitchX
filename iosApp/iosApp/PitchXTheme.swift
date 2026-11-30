import SwiftUI

enum PitchXTheme {
    static let darkBg = Color(hex: 0x0F1115)
    static let cardBg = Color(hex: 0x1A1D24)
    static let neonGreen = Color(hex: 0x00E676)
    static let accentRed = Color(hex: 0xFF5252)
    static let keypadBg = Color(hex: 0x242933)
    static let textPrimary = Color(hex: 0xFFFFFF)
    static let textSecondary = Color(hex: 0xB0B8C4)
    static let divider = Color(hex: 0x2C3240)
    static let warningAmber = Color(hex: 0xFFA000)
}

extension Color {
    init(hex: UInt, alpha: Double = 1.0) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0,
            opacity: alpha
        )
    }
}
