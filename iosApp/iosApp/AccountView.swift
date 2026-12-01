import SwiftUI
import UIKit
import PitchXShared

enum AccountModeTab: String, CaseIterable {
    case edit = "Edit Profile"
    case preview = "Public Preview"
}

struct AccountView: View {
    private let bridge = IosAppBridge()
    @State private var mode: AccountModeTab = .edit
    @State private var bundle: IosAccountBundle?
    @State private var displayName = ""
    @State private var username = ""
    @State private var bio = ""
    @State private var city = ""
    @State private var battingStyle = ""
    @State private var bowlingStyle = ""
    @State private var statusMessage: String?

    @State private var showAuthSheet = false
    @State private var showUploadSheet = false
    @State private var showImportSheet = false
    @State private var openSettings = false
    @State private var shareItems: [Any]?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                VStack(spacing: 10) {
                    modeToggleBar
                    ScrollView {
                        VStack(alignment: .leading, spacing: 14) {
                            if mode == .edit {
                                editModeBody
                            } else if let bundle {
                                let p = currentDraftProfile(base: bundle.profile)
                                PublicProfileContentView(
                                    profile: p,
                                    verifiedStats: bundle.verifiedStats,
                                    importedStats: bundle.statRecords,
                                    certificates: bundle.certificates,
                                    showFollowButton: false,
                                    isFollowing: false,
                                    onToggleFollow: {},
                                    onShareCertificate: { cert in
                                        shareItems = [CertificateShareRenderer.render(certificate: cert, playerName: p.displayName)]
                                    }
                                )
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.top, 6)
                        .padding(.bottom, 104)
                    }
                    .safeAreaInset(edge: .bottom) { Color.clear.frame(height: 24) }
                }
            }
            .navigationTitle("Account")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { openSettings = true } label: {
                        Image(systemName: "gearshape.fill")
                            .foregroundColor(PitchXTheme.voltGreen)
                    }
                }
            }
            .navigationDestination(isPresented: $openSettings) {
                SettingsView()
            }
            .sheet(isPresented: $showAuthSheet, onDismiss: { Task { await reload() } }) { AuthView() }
            .sheet(isPresented: $showUploadSheet, onDismiss: { Task { await reload() } }) {
                CareerStatsUploadView(
                    userId: bundle?.profile.userId ?? "local_user",
                    existingRecords: bundle?.statRecords ?? []
                ) { Task { await reload() } }
            }
            .sheet(isPresented: $showImportSheet, onDismiss: { Task { await reload() } }) {
                CricHeroesImportView(userId: bundle?.profile.userId ?? "local_user") {
                    Task { await reload() }
                }
            }
            .sheet(isPresented: Binding(get: { shareItems != nil }, set: { if !$0 { shareItems = nil } })) {
                if let shareItems { ActivityShareSheet(items: shareItems) }
            }
            .task { await reload() }
        }
    }

    private var modeToggleBar: some View {
        HStack {
            Spacer()
            HStack(spacing: 4) {
                ForEach(AccountModeTab.allCases, id: \.self) { m in
                    let active = mode == m
                    Button { mode = m } label: {
                        Text(m.rawValue)
                            .font(.caption.bold())
                            .foregroundColor(active ? .black : PitchXTheme.textSecondary)
                            .padding(.horizontal, 18)
                            .padding(.vertical, 8)
                            .background(active ? PitchXTheme.voltGreen : Color.clear)
                            .cornerRadius(20)
                    }
                }
            }
            .padding(4)
            .background(PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(24)
            Spacer()
        }
        .padding(.top, 4)
    }

    private var editModeBody: some View {
        VStack(alignment: .leading, spacing: 14) {
            let signedIn = bundle?.authStatus.isSignedIn == true
            BentoWideActionRow(
                title: signedIn ? "Cloud Synced" : "Cloud Sign In",
                subtitle: signedIn ? (bundle?.authStatus.userLabel ?? "Signed in") : "Tap to sign in for cloud sync & social feed",
                iconName: "arrow.triangle.2.circlepath"
            ) {
                showAuthSheet = true
            }

            if let statusMessage {
                Text(statusMessage)
                    .font(.caption.bold())
                    .foregroundColor(PitchXTheme.voltGreen)
            }

            VStack(alignment: .leading, spacing: 10) {
                Text("EDIT PROFILE")
                    .font(.caption2.bold())
                    .foregroundColor(PitchXTheme.voltGreen)
                inputRow("Display Name", $displayName)
                inputRow("Username", $username)
                inputRow("Bio", $bio)
                inputRow("City", $city)
                HStack(spacing: 8) {
                    inputRow("Batting Style", $battingStyle)
                    inputRow("Bowling Style", $bowlingStyle)
                }
                Button("Save Profile") {
                    guard let base = bundle?.profile else { return }
                    Task {
                        _ = try? await bridge.saveProfile(profile: currentDraftProfile(base: base))
                        statusMessage = "Profile saved"
                        await reload()
                    }
                }
                .font(.headline.bold())
                .foregroundColor(.black)
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .background(PitchXTheme.voltGreen)
                .cornerRadius(16)
            }
            .padding(16)
            .background(PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(24)

            BentoWideActionRow(
                title: "Upload Career Stats",
                subtitle: "Add Leather, Tennis or Box totals manually",
                iconName: "sportscourt.fill"
            ) { showUploadSheet = true }

            BentoWideActionRow(
                title: "Import from CricHeroes",
                subtitle: "Paste JSON/CSV export or quick-enter totals",
                iconName: "trophy.fill",
                accentVolt: true
            ) { showImportSheet = true }
        }
    }

    private func inputRow(_ placeholder: String, _ text: Binding<String>) -> some View {
        TextField(placeholder, text: text)
            .padding(10)
            .background(PitchXTheme.cardElevated)
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(12)
    }

    private func currentDraftProfile(base: UserProfile) -> UserProfile {
        UserProfile(
            userId: base.userId,
            username: username,
            displayName: displayName,
            bio: bio,
            city: city,
            battingStyle: battingStyle,
            bowlingStyle: bowlingStyle,
            isProfilePublic: base.isProfilePublic,
            showImportedStats: base.showImportedStats,
            allowFollowers: base.allowFollowers
        )
    }

    private func reload() async {
        if let loaded = try? await bridge.loadAccountBundle(preset: nil) {
            bundle = loaded
            displayName = loaded.profile.displayName
            username = loaded.profile.username
            bio = loaded.profile.bio
            city = loaded.profile.city
            battingStyle = loaded.profile.battingStyle
            bowlingStyle = loaded.profile.bowlingStyle
        }
    }
}
