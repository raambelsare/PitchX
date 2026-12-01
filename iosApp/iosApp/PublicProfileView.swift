import SwiftUI
import UIKit
import PitchXShared

struct PublicUserProfileView: View {
    let userId: String
    private let bridge = IosAppBridge()
    @State private var bundle: PublicPlayerProfileBundle?
    @State private var shareImage: UIImage?
    @State private var isLoading = true

    var body: some View {
        ZStack {
            PitchXTheme.oledBlack.ignoresSafeArea()
            if isLoading {
                ProgressView().tint(PitchXTheme.voltGreen)
            } else if let bundle {
                ScrollView {
                    PublicProfileContentView(
                        profile: bundle.profile,
                        verifiedStats: bundle.verifiedStats,
                        importedStats: bundle.importedStats,
                        certificates: bundle.certificates,
                        showFollowButton: true,
                        isFollowing: bundle.isFollowing,
                        onToggleFollow: {
                            Task {
                                _ = try? await bridge.toggleFollow(targetUserId: bundle.profile.userId)
                                self.bundle = try? await bridge.loadPublicProfile(userId: userId)
                            }
                        },
                        onShareCertificate: { cert in
                            shareImage = CertificateShareRenderer.render(certificate: cert, playerName: bundle.profile.displayName)
                        }
                    )
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 104)
                }
            } else {
                Text("Profile unavailable offline")
                    .foregroundColor(PitchXTheme.textSecondary)
            }
        }
        .navigationTitle(bundle?.profile.displayName ?? "Player Profile")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: Binding(get: { shareImage != nil }, set: { if !$0 { shareImage = nil } })) {
            if let shareImage {
                ActivityShareSheet(items: [shareImage])
            }
        }
        .task {
            isLoading = true
            bundle = try? await bridge.loadPublicProfile(userId: userId)
            isLoading = false
        }
    }
}

struct PublicProfileContentView: View {
    let profile: UserProfile
    let verifiedStats: PlayerCareerStats
    let importedStats: [CareerStatRecord]
    let certificates: [PlayerCertificate]
    let showFollowButton: Bool
    let isFollowing: Bool
    let onToggleFollow: () -> Void
    let onShareCertificate: (PlayerCertificate) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            heroProfileCard
            verifiedStatsCard
            if profile.showImportedStats {
                ForEach(importedStats, id: \.id) { rec in
                    importedStatCard(rec)
                }
            }
            if !certificates.isEmpty {
                certificatesSection
            }
        }
    }

    private var heroProfileCard: some View {
        let initials = profile.displayName
            .split(separator: " ")
            .prefix(2)
            .compactMap { $0.first.map(String.init) }
            .joined()
            .uppercased()

        return VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                ZStack {
                    Circle().fill(Color.white.opacity(0.16)).frame(width: 48, height: 48)
                    Text(initials.isEmpty ? "PX" : initials)
                        .font(.headline.bold())
                        .foregroundColor(Color(hex: 0x00E676))
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(profile.displayName)
                        .font(.title3.weight(.heavy))
                        .foregroundColor(.white)
                    Text("@\(profile.username)\(profile.city.isEmpty ? "" : " • \(profile.city)")")
                        .font(.caption)
                        .foregroundColor(Color.white.opacity(0.75))
                }
                Spacer()
                if showFollowButton {
                    Button(isFollowing ? "Following" : "Follow", action: onToggleFollow)
                        .font(.caption.bold())
                        .foregroundColor(isFollowing ? .white : .black)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 7)
                        .background(isFollowing ? Color.white.opacity(0.22) : Color(hex: 0x00E676))
                        .cornerRadius(18)
                }
            }
            if !profile.bio.isEmpty {
                Text(profile.bio)
                    .font(.caption)
                    .foregroundColor(Color.white.opacity(0.86))
            }
            HStack(spacing: 8) {
                if !profile.battingStyle.isEmpty { styleTag(profile.battingStyle) }
                if !profile.bowlingStyle.isEmpty { styleTag(profile.bowlingStyle) }
                styleTag(profile.isProfilePublic ? "Public" : "Private")
            }
        }
        .padding(18)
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

    private func styleTag(_ label: String) -> some View {
        Text(label)
            .font(.caption2.bold())
            .foregroundColor(.white)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(Color.white.opacity(0.14))
            .cornerRadius(10)
    }

    private var verifiedStatsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("PITCHX VERIFIED CAREER")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            statPair("Matches", "\(verifiedStats.batting.matches)", "Runs", "\(verifiedStats.batting.runs)")
            statPair("High Score", verifiedStats.batting.highScoreLabel, "Strike Rate", String(format: "%.1f", verifiedStats.batting.strikeRate))
            statPair("Wickets", "\(verifiedStats.bowling.wickets)", "Best", verifiedStats.bowling.bestBowlingLabel)
            statPair("50s / 100s", "\(verifiedStats.batting.fifties) / \(verifiedStats.batting.hundreds)", "Catches / RO", "\(verifiedStats.catchesAndRunOuts)")
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func importedStatCard(_ rec: CareerStatRecord) -> some View {
        let badge = rec.source == .cricheroesImport ? "CRICHEROES IMPORTED" : "SELF-REPORTED"
        let fmt = rec.format?.displayName ?? "All Formats"
        return VStack(alignment: .leading, spacing: 10) {
            Text("\(badge) • \(fmt)")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            statPair("Matches", "\(rec.matches)", "Innings", "\(rec.innings)")
            statPair("Runs", "\(rec.runsScored)", "High Score", "\(rec.highScore)")
            statPair("50s / 100s", "\(rec.fifties) / \(rec.hundreds)", "4s / 6s", "\(rec.fours) / \(rec.sixes)")
            statPair("Wickets", "\(rec.wicketsTaken)", "Best / Econ", "\(rec.bestBowling) • \(String(format: "%.2f", rec.economyRate))")
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private var certificatesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("CERTIFICATES & MILESTONES (\(certificates.count))")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(certificates, id: \.id) { cert in
                        VStack(alignment: .leading, spacing: 6) {
                            Text(cert.category.name)
                                .font(.caption2.bold())
                                .foregroundColor(PitchXTheme.voltGreen)
                            Text(cert.title)
                                .font(.subheadline.bold())
                                .foregroundColor(PitchXTheme.textPrimary)
                            Text(cert.detail.isEmpty ? profile.displayName : cert.detail)
                                .font(.caption2)
                                .foregroundColor(PitchXTheme.textSecondary)
                                .lineLimit(2)
                            Button("Share Certificate →") {
                                onShareCertificate(cert)
                            }
                            .font(.caption2.bold())
                            .foregroundColor(PitchXTheme.voltGreen)
                        }
                        .padding(14)
                        .frame(width: 200, alignment: .leading)
                        .background(PitchXTheme.cardElevated)
                        .overlay(RoundedRectangle(cornerRadius: 18).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                        .cornerRadius(18)
                    }
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func statPair(_ l1: String, _ v1: String, _ l2: String, _ v2: String) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(l1).font(.caption2).foregroundColor(PitchXTheme.textSecondary)
                Text(v1).font(.subheadline.bold()).foregroundColor(PitchXTheme.textPrimary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            VStack(alignment: .leading, spacing: 2) {
                Text(l2).font(.caption2).foregroundColor(PitchXTheme.textSecondary)
                Text(v2).font(.subheadline.bold()).foregroundColor(PitchXTheme.textPrimary)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

enum CertificateShareRenderer {
    static func render(certificate: PlayerCertificate, playerName: String) -> UIImage {
        let size = CGSize(width: 900, height: 600)
        let renderer = UIGraphicsImageRenderer(size: size)
        return renderer.image { ctx in
            let cg = ctx.cgContext
            UIColor(red: 0.02, green: 0.03, blue: 0.04, alpha: 1).setFill()
            cg.fill(CGRect(origin: .zero, size: size))

            let cardRect = CGRect(x: 40, y: 40, width: 820, height: 520)
            let path = UIBezierPath(roundedRect: cardRect, cornerRadius: 36)
            UIColor(red: 0.04, green: 0.23, blue: 0.15, alpha: 1).setFill()
            path.fill()
            UIColor(red: 0, green: 0.90, blue: 0.46, alpha: 0.85).setStroke()
            path.lineWidth = 3
            path.stroke()

            let brandAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 24, weight: .heavy),
                .foregroundColor: UIColor(red: 0, green: 0.90, blue: 0.46, alpha: 1)
            ]
            "PITCHX CERTIFICATE • \(certificate.category.name)".draw(at: CGPoint(x: 84, y: 92), withAttributes: brandAttrs)

            let titleAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 52, weight: .black),
                .foregroundColor: UIColor.white
            ]
            certificate.title.draw(at: CGPoint(x: 84, y: 170), withAttributes: titleAttrs)

            let nameAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 34, weight: .bold),
                .foregroundColor: UIColor(white: 0.92, alpha: 1)
            ]
            "Awarded to \(playerName)".draw(at: CGPoint(x: 84, y: 270), withAttributes: nameAttrs)

            let detailAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 22, weight: .medium),
                .foregroundColor: UIColor(white: 0.78, alpha: 1)
            ]
            certificate.detail.draw(in: CGRect(x: 84, y: 340, width: 730, height: 120), withAttributes: detailAttrs)
        }
    }
}

struct ActivityShareSheet: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }
    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}
