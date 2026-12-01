import SwiftUI

enum PitchXTheme {
    static let oledBlack = Color(hex: 0x000000)
    static let cardSurface = Color(hex: 0x0B0C0F)
    static let cardElevated = Color(hex: 0x13151B)
    static let hairlineBorder = Color(hex: 0x1E212A)
    static let voltGreen = Color(hex: 0x00E676)
    static let meshEmerald = Color(hex: 0x063B27)
    static let meshTeal = Color(hex: 0x072A36)
    static let meshEnd = Color(hex: 0x090B0E)
    static let textPrimary = Color(hex: 0xFFFFFF)
    static let textSecondary = Color(hex: 0x8A909E)
    static let accentRed = Color(hex: 0xFF453A)
    static let warningAmber = Color(hex: 0xFFA000)

    // Compatibility aliases mapped to Deep OLED Bento tokens
    static let darkBg = oledBlack
    static let cardBg = cardSurface
    static let neonGreen = voltGreen
    static let keypadBg = cardElevated
    static let divider = hairlineBorder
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
