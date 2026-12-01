import SwiftUI
import UIKit
import PitchXShared

struct SettingsView: View {
    @EnvironmentObject private var themeManager: ThemeManager
    private let bridge = IosAppBridge()

    @State private var bundle: IosAccountBundle?
    @State private var showImportSheet = false
    @State private var showAuthSheet = false
    @State private var shareItems: [Any]?

    var body: some View {
        ZStack {
            PitchXTheme.oledBlack.ignoresSafeArea()
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    appearanceCard
                    importCard
                    if let bundle, !bundle.certificates.isEmpty {
                        certificatesCard(bundle.certificates, playerName: bundle.profile.displayName)
                    }
                    if let bundle {
                        privacyCard(bundle.profile)
                        preferencesCard(bundle.preferences, isSignedIn: bundle.authStatus.isSignedIn)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .padding(.bottom, 104)
            }
        }
        .navigationTitle("Settings")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showImportSheet, onDismiss: { Task { await reload() } }) {
            CricHeroesImportView(userId: bundle?.profile.userId ?? "local_user") {
                Task { await reload() }
            }
        }
        .sheet(isPresented: $showAuthSheet, onDismiss: { Task { await reload() } }) {
            AuthView()
        }
        .sheet(isPresented: Binding(get: { shareItems != nil }, set: { if !$0 { shareItems = nil } })) {
            if let shareItems { ActivityShareSheet(items: shareItems) }
        }
        .task { await reload() }
    }

    private var appearanceCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("APPEARANCE")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            Picker("Theme", selection: Binding(
                get: { themeManager.themeMode },
                set: { themeManager.setTheme($0) }
            )) {
                Text("OLED Dark").tag(ThemeMode.oledDark)
                Text("Light").tag(ThemeMode.light)
                Text("System").tag(ThemeMode.system)
            }
            .pickerStyle(.segmented)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private var importCard: some View {
        BentoWideActionRow(
            title: "Import from CricHeroes",
            subtitle: "Import historical JSON/CSV stats & certificates",
            iconName: "trophy.fill",
            accentVolt: true
        ) {
            showImportSheet = true
        }
    }

    private func certificatesCard(_ certs: [PlayerCertificate], playerName: String) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("CERTIFICATES & MILESTONES (\(certs.count))")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 10) {
                    ForEach(certs, id: \.id) { cert in
                        VStack(alignment: .leading, spacing: 6) {
                            Text(cert.category.name).font(.caption2.bold()).foregroundColor(PitchXTheme.voltGreen)
                            Text(cert.title).font(.subheadline.bold()).foregroundColor(PitchXTheme.textPrimary)
                            Text(cert.detail).font(.caption2).foregroundColor(PitchXTheme.textSecondary).lineLimit(2)
                            Button("Share Certificate →") {
                                shareItems = [CertificateShareRenderer.render(certificate: cert, playerName: playerName)]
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

    private func privacyCard(_ profile: UserProfile) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("PRIVACY & PROFILE VISIBILITY")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            Toggle("Public Profile", isOn: Binding(
                get: { profile.isProfilePublic },
                set: { v in saveUpdatedProfile(copyProfile(profile, isPublic: v)) }
            ))
            Toggle("Show Imported & Self-Reported Stats", isOn: Binding(
                get: { profile.showImportedStats },
                set: { v in saveUpdatedProfile(copyProfile(profile, showImported: v)) }
            ))
            Toggle("Allow Followers", isOn: Binding(
                get: { profile.allowFollowers },
                set: { v in saveUpdatedProfile(copyProfile(profile, allowFollowers: v)) }
            ))
        }
        .tint(PitchXTheme.voltGreen)
        .foregroundColor(PitchXTheme.textPrimary)
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func preferencesCard(_ prefs: UserPreferences, isSignedIn: Bool) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("SCORING & APP PREFERENCES")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            Toggle("Haptic Feedback on Ball Tap", isOn: Binding(
                get: { prefs.hapticScoring },
                set: { v in savePrefs(UserPreferences(themeMode: prefs.themeMode, hapticScoring: v, autoSyncWifiOnly: prefs.autoSyncWifiOnly, notifyFollowerMatches: prefs.notifyFollowerMatches, notifyTournaments: prefs.notifyTournaments)) }
            ))
            Toggle("Wi-Fi Only Sync", isOn: Binding(
                get: { prefs.autoSyncWifiOnly },
                set: { v in savePrefs(UserPreferences(themeMode: prefs.themeMode, hapticScoring: prefs.hapticScoring, autoSyncWifiOnly: v, notifyFollowerMatches: prefs.notifyFollowerMatches, notifyTournaments: prefs.notifyTournaments)) }
            ))
            Toggle("Follower Match Notifications", isOn: Binding(
                get: { prefs.notifyFollowerMatches },
                set: { v in savePrefs(UserPreferences(themeMode: prefs.themeMode, hapticScoring: prefs.hapticScoring, autoSyncWifiOnly: prefs.autoSyncWifiOnly, notifyFollowerMatches: v, notifyTournaments: prefs.notifyTournaments)) }
            ))
            Button("Export My Data (JSON)") {
                Task {
                    let json = (try? await bridge.exportUserDataJson()) ?? "{}"
                    shareItems = [json]
                }
            }
            .font(.subheadline.bold())
            .foregroundColor(PitchXTheme.voltGreen)
            .frame(maxWidth: .infinity)
            .frame(height: 44)
            .background(PitchXTheme.cardElevated)
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(14)

            Button(isSignedIn ? "Sign Out" : "Sign In / Cloud Sync") {
                if isSignedIn {
                    Task { _ = try? await bridge.signOut(); await reload() }
                } else {
                    showAuthSheet = true
                }
            }
            .font(.subheadline.bold())
            .foregroundColor(isSignedIn ? .white : .black)
            .frame(maxWidth: .infinity)
            .frame(height: 46)
            .background(isSignedIn ? PitchXTheme.accentRed : PitchXTheme.voltGreen)
            .cornerRadius(14)
        }
        .tint(PitchXTheme.voltGreen)
        .foregroundColor(PitchXTheme.textPrimary)
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func copyProfile(
        _ p: UserProfile,
        isPublic: Bool? = nil,
        showImported: Bool? = nil,
        allowFollowers: Bool? = nil
    ) -> UserProfile {
        UserProfile(
            userId: p.userId,
            username: p.username,
            displayName: p.displayName,
            bio: p.bio,
            city: p.city,
            battingStyle: p.battingStyle,
            bowlingStyle: p.bowlingStyle,
            isProfilePublic: isPublic ?? p.isProfilePublic,
            showImportedStats: showImported ?? p.showImportedStats,
            allowFollowers: allowFollowers ?? p.allowFollowers
        )
    }

    private func saveUpdatedProfile(_ p: UserProfile) {
        Task {
            _ = try? await bridge.saveProfile(profile: p)
            await reload()
        }
    }

    private func savePrefs(_ p: UserPreferences) {
        Task {
            _ = try? await bridge.updatePreferences(preferences: p)
            await reload()
        }
    }

    private func reload() async {
        bundle = try? await bridge.loadAccountBundle(preset: nil)
    }
}
