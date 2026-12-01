import SwiftUI
import UIKit
import PitchXShared

final class ThemeManager: ObservableObject {
    @Published var themeMode: ThemeMode

    init() {
        let raw = UserDefaults.standard.string(forKey: "pitchx_theme_mode")
        let initial: ThemeMode
        if raw == ThemeMode.light.name {
            initial = .light
        } else if raw == ThemeMode.system.name {
            initial = .system
        } else {
            initial = .oledDark
        }
        self.themeMode = initial
        Self.applyWindowStyle(initial)
    }

    var preferredColorScheme: ColorScheme? {
        switch themeMode {
        case .oledDark: return .dark
        case .light: return .light
        case .system: return nil
        default: return .dark
        }
    }

    func setTheme(_ mode: ThemeMode) {
        themeMode = mode
        Self.applyWindowStyle(mode)
        Task {
            _ = try? await IosAppBridge().updateThemeMode(mode: mode)
        }
    }

    func applyCurrentStyle() {
        Self.applyWindowStyle(themeMode)
    }

    static func applyWindowStyle(_ mode: ThemeMode) {
        let style: UIUserInterfaceStyle
        switch mode {
        case .oledDark: style = .dark
        case .light: style = .light
        case .system: style = .unspecified
        default: style = .dark
        }
        DispatchQueue.main.async {
            for scene in UIApplication.shared.connectedScenes {
                guard let windowScene = scene as? UIWindowScene else { continue }
                for window in windowScene.windows {
                    window.overrideUserInterfaceStyle = style
                }
            }
        }
    }

    func refreshFromBridge() async {
        if let prefs = try? await IosAppBridge().getPreferences() {
            await MainActor.run {
                self.themeMode = prefs.themeMode
                Self.applyWindowStyle(prefs.themeMode)
            }
        }
    }
}

enum PitchXTheme {
    static let oledBlack = Color.adaptive(light: 0xF6F7F9, dark: 0x000000)
    static let cardSurface = Color.adaptive(light: 0xFFFFFF, dark: 0x0B0C0F)
    static let cardElevated = Color.adaptive(light: 0xECEFF5, dark: 0x13151B)
    static let hairlineBorder = Color.adaptive(light: 0xE2E6EE, dark: 0x1E212A)
    static let voltGreen = Color.adaptive(light: 0x00B85C, dark: 0x00E676)
    static let meshEmerald = Color(hex: 0x063B27)
    static let meshTeal = Color(hex: 0x072A36)
    static let meshEnd = Color(hex: 0x090B0E)
    static let textPrimary = Color.adaptive(light: 0x0B0D12, dark: 0xFFFFFF)
    static let textSecondary = Color.adaptive(light: 0x5A6270, dark: 0x8A909E)
    static let accentRed = Color.adaptive(light: 0xD92D20, dark: 0xFF453A)
    static let warningAmber = Color.adaptive(light: 0xD97706, dark: 0xFFA000)
    static let navBarSurface = Color.adaptive(light: 0xFFFFFF, dark: 0x0D0E12)
    static let navBarBorder = Color.adaptive(light: 0xE2E6EE, dark: 0x1F232E)
    static let sparkInactive = Color.adaptive(light: 0xD5DCE6, dark: 0x283040)

    // Compatibility aliases mapped to adaptive Bento tokens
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

    static func adaptive(light: UInt, dark: UInt) -> Color {
        Color(UIColor { traits in
            let hex = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat((hex >> 16) & 0xFF) / 255.0,
                green: CGFloat((hex >> 8) & 0xFF) / 255.0,
                blue: CGFloat(hex & 0xFF) / 255.0,
                alpha: 1.0
            )
        })
    }
}
