import SwiftUI

enum BentoSparklineStyle {
    case bars, wave, dots, pulse
}

enum PitchXTab: String, CaseIterable {
    case home = "Home"
    case matches = "Matches"
    case tournaments = "Tournaments"
    case account = "Account"

    var systemImage: String {
        switch self {
        case .home: return "house.fill"
        case .matches: return "cricket.ball.fill"
        case .tournaments: return "trophy.fill"
        case .account: return "person.crop.circle.fill"
        }
    }

    var fallbackImage: String {
        switch self {
        case .home: return "house.fill"
        case .matches: return "sportscourt.fill"
        case .tournaments: return "trophy.fill"
        case .account: return "person.crop.circle.fill"
        }
    }
}

struct BentoHeroCard: View {
    let eyebrow: String
    let heroTitle: String
    let iconName: String
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 24) {
                HStack {
                    ZStack {
                        Circle()
                            .fill(Color.white.opacity(0.16))
                            .frame(width: 38, height: 38)
                        Image(systemName: iconName)
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundColor(PitchXTheme.voltGreen)
                    }
                    Spacer()
                    ZStack {
                        Circle()
                            .fill(Color.white)
                            .frame(width: 38, height: 38)
                        Image(systemName: "arrow.up.right")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundColor(.black)
                    }
                }

                HStack(alignment: .bottom) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(eyebrow)
                            .font(.caption.weight(.medium))
                            .foregroundColor(Color.white.opacity(0.78))
                        Text(heroTitle)
                            .font(.title2.weight(.heavy))
                            .foregroundColor(.white)
                            .multilineTextAlignment(.leading)
                    }
                    Spacer()
                    HStack(spacing: 4) {
                        ForEach(0..<5, id: \.self) { idx in
                            Circle()
                                .fill(idx == 4 ? PitchXTheme.voltGreen : Color.white.opacity(0.32))
                                .frame(width: CGFloat(4 + idx), height: CGFloat(4 + idx))
                        }
                    }
                }
            }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                LinearGradient(
                    colors: [PitchXTheme.meshEmerald, PitchXTheme.meshTeal, PitchXTheme.meshEnd],
                    startPoint: .topLeading,
                    endPoint: .bottomTrailing
                )
            )
            .overlay(RoundedRectangle(cornerRadius: 28).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(28)
        }
    }
}

struct BentoStatTile: View {
    let titleLine1: String
    let titleLine2: String
    let value: String
    let iconName: String
    let sparkline: BentoSparklineStyle
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .center, spacing: 8) {
                    ZStack {
                        Circle()
                            .fill(PitchXTheme.cardElevated)
                            .frame(width: 36, height: 36)
                        Image(systemName: iconName)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundColor(PitchXTheme.voltGreen)
                    }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(titleLine1)
                            .font(.caption.weight(.semibold))
                            .foregroundColor(PitchXTheme.textPrimary)
                            .lineLimit(1)
                        Text(titleLine2)
                            .font(.caption2)
                            .foregroundColor(PitchXTheme.textSecondary)
                            .lineLimit(1)
                    }
                    Spacer()
                    Image(systemName: "chevron.right")
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(PitchXTheme.textSecondary)
                }

                HStack(alignment: .bottom) {
                    Text(value)
                        .font(.system(size: 28, weight: .heavy))
                        .monospacedDigit()
                        .foregroundColor(PitchXTheme.voltGreen)
                    Spacer()
                    BentoSparklineView(style: sparkline)
                        .frame(width: 48, height: 22)
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(24)
        }
    }
}

struct BentoSparklineView: View {
    let style: BentoSparklineStyle

    var body: some View {
        switch style {
        case .bars:
            HStack(alignment: .bottom, spacing: 3) {
                ForEach(Array([0.45, 0.75, 0.55, 1.0, 0.7].enumerated()), id: \.offset) { idx, frac in
                    RoundedRectangle(cornerRadius: 2)
                        .fill(idx == 3 ? PitchXTheme.voltGreen : PitchXTheme.sparkInactive)
                        .frame(width: 6, height: 20 * frac)
                }
            }
        case .wave:
            GeometryReader { geo in
                Path { path in
                    path.move(to: CGPoint(x: 0, y: geo.size.height * 0.7))
                    path.addCurve(
                        to: CGPoint(x: geo.size.width, y: geo.size.height * 0.25),
                        control1: CGPoint(x: geo.size.width * 0.3, y: geo.size.height * 0.1),
                        control2: CGPoint(x: geo.size.width * 0.65, y: geo.size.height * 0.9)
                    )
                }
                .stroke(PitchXTheme.voltGreen, style: StrokeStyle(lineWidth: 2.2, lineCap: .round))
            }
        case .dots:
            VStack(spacing: 4) {
                ForEach(0..<2, id: \.self) { row in
                    HStack(spacing: 4) {
                        ForEach(0..<5, id: \.self) { col in
                            let active = (row == 1 && col >= 2) || (row == 0 && col == 4)
                            Circle()
                                .fill(active ? PitchXTheme.voltGreen : PitchXTheme.sparkInactive)
                                .frame(width: 5, height: 5)
                        }
                    }
                }
            }
        case .pulse:
            GeometryReader { geo in
                Path { path in
                    path.move(to: CGPoint(x: 0, y: geo.size.height * 0.65))
                    path.addLine(to: CGPoint(x: geo.size.width * 0.3, y: geo.size.height * 0.65))
                    path.addLine(to: CGPoint(x: geo.size.width * 0.45, y: geo.size.height * 0.15))
                    path.addLine(to: CGPoint(x: geo.size.width * 0.65, y: geo.size.height * 0.85))
                    path.addLine(to: CGPoint(x: geo.size.width * 0.8, y: geo.size.height * 0.4))
                    path.addLine(to: CGPoint(x: geo.size.width, y: geo.size.height * 0.4))
                }
                .stroke(PitchXTheme.voltGreen, style: StrokeStyle(lineWidth: 2.2, lineCap: .round, lineJoin: .round))
            }
        }
    }
}

struct BentoWideActionRow: View {
    let title: String
    let subtitle: String
    let iconName: String
    var accentVolt: Bool = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(alignment: .center, spacing: 12) {
                ZStack {
                    Circle()
                        .fill(PitchXTheme.cardElevated)
                        .frame(width: 42, height: 42)
                    Image(systemName: iconName)
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundColor(PitchXTheme.voltGreen)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.subheadline.bold())
                        .foregroundColor(PitchXTheme.textPrimary)
                        .lineLimit(1)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(PitchXTheme.textSecondary)
                        .lineLimit(1)
                }
                Spacer()
                ZStack {
                    Circle()
                        .fill(accentVolt ? PitchXTheme.voltGreen : PitchXTheme.textPrimary)
                        .frame(width: 38, height: 38)
                    Image(systemName: "arrow.up.right")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundColor(accentVolt ? .black : PitchXTheme.oledBlack)
                }
            }
            .padding(16)
            .background(PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(24)
        }
    }
}

struct FloatingPillNavBar: View {
    @Binding var selectedTab: PitchXTab

    var body: some View {
        HStack(spacing: 4) {
            ForEach(PitchXTab.allCases, id: \.self) { tab in
                let selected = selectedTab == tab
                Button {
                    selectedTab = tab
                } label: {
                    VStack(spacing: 4) {
                        Image(systemName: tab.fallbackImage)
                            .font(.system(size: 16, weight: .semibold))
                        Text(tab.rawValue)
                            .font(.system(size: 10, weight: .semibold))
                            .lineLimit(1)
                        Circle()
                            .fill(selected ? PitchXTheme.voltGreen : Color.clear)
                            .frame(width: 4, height: 4)
                    }
                    .foregroundColor(selected ? PitchXTheme.voltGreen : PitchXTheme.textSecondary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .background(selected ? PitchXTheme.cardElevated : Color.clear)
                    .cornerRadius(26)
                }
            }
        }
        .padding(6)
        .background(PitchXTheme.navBarSurface)
        .overlay(RoundedRectangle(cornerRadius: 32).stroke(PitchXTheme.navBarBorder, lineWidth: 1))
        .cornerRadius(32)
        .padding(.horizontal, 16)
        .padding(.bottom, 12)
    }
}
