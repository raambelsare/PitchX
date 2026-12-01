import SwiftUI
import PitchXShared

struct HomeDashboardView: View {
    private let bridge = IosAppBridge()
    @State private var dashboard: DashboardUiModel?
    @State private var authStatus: IosAuthStatus?
    @State private var showSetup = false
    @State private var setupPreset: MatchPreset = .box
    @State private var showCreateTournament = false
    @State private var showAuth = false
    @State private var showInfoAlert = false
    @State private var infoAlertMessage = ""
    @State private var selectedScoringMatchId: String?
    @State private var selectedScorecardMatchId: String?
    @State private var selectedTournamentId: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.darkBg.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        headerRow
                        quickActionsCard
                        if let dash = dashboard {
                            if !dash.liveMatches.isEmpty {
                                liveNowSection(dash.liveMatches)
                            }
                            statsStrip(dash.quickStats)
                            if !dash.activeTournaments.isEmpty {
                                activeTournamentsSection(dash.activeTournaments)
                            }
                            if dash.liveMatches.isEmpty && dash.recentCompletedMatches.isEmpty {
                                quickStartPresetsSection
                            } else {
                                recentResultsSection(dash.recentCompletedMatches)
                            }
                        } else {
                            ProgressView().tint(PitchXTheme.neonGreen)
                                .frame(maxWidth: .infinity, minHeight: 120)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 24)
                }
                .refreshable { await reload() }
            }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $selectedScoringMatchId) { matchId in
                ScoringView(matchId: matchId)
            }
            .navigationDestination(item: $selectedScorecardMatchId) { matchId in
                ScorecardView(matchId: matchId)
            }
            .navigationDestination(item: $selectedTournamentId) { tid in
                TournamentDetailView(tournamentId: tid)
            }
            .sheet(isPresented: $showSetup, onDismiss: { Task { await reload() } }) {
                MatchSetupView(initialPreset: setupPreset) { createdId in
                    showSetup = false
                    selectedScoringMatchId = createdId
                }
            }
            .sheet(isPresented: $showCreateTournament, onDismiss: { Task { await reload() } }) {
                CreateTournamentView { createdId in
                    showCreateTournament = false
                    selectedTournamentId = createdId
                }
            }
            .sheet(isPresented: $showAuth, onDismiss: { Task { await reload() } }) {
                AuthView()
            }
            .alert("PitchX", isPresented: $showInfoAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(infoAlertMessage)
            }
            .task { await reload() }
        }
    }

    private var headerRow: some View {
        HStack(alignment: .center) {
            HStack(alignment: .center, spacing: 8) {
                Text("PitchX")
                    .font(.system(size: 26, weight: .heavy))
                    .foregroundColor(PitchXTheme.textPrimary)
                Text("2.0")
                    .font(.caption2.bold())
                    .padding(.horizontal, 7)
                    .padding(.vertical, 3)
                    .background(PitchXTheme.keypadBg)
                    .foregroundColor(PitchXTheme.neonGreen)
                    .cornerRadius(6)
            }
            Spacer()
            HStack(alignment: .center, spacing: 8) {
                Text(authStatus?.isConfigured == true ? "Synced" : "Offline")
                    .font(.caption2.bold())
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(PitchXTheme.keypadBg)
                    .foregroundColor(PitchXTheme.neonGreen)
                    .cornerRadius(8)
                Button(authStatus?.isSignedIn == true ? "Account" : "Sign In") {
                    showAuth = true
                }
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.textSecondary)
                .padding(.horizontal, 10)
                .padding(.vertical, 5)
                .background(PitchXTheme.cardBg)
                .overlay(RoundedRectangle(cornerRadius: 8).stroke(Color(hex: 0x262B33), lineWidth: 1))
                .cornerRadius(8)
            }
        }
    }

    private var quickActionsCard: some View {
        VStack(spacing: 12) {
            Button {
                setupPreset = .box
                showSetup = true
            } label: {
                HStack(alignment: .center, spacing: 8) {
                    Image(systemName: "play.fill")
                    Text("Start Match")
                }
                .font(.headline.bold())
                .foregroundColor(.black)
                .frame(maxWidth: .infinity)
                .frame(height: 52)
                .background(PitchXTheme.neonGreen)
                .cornerRadius(14)
            }
            HStack(spacing: 12) {
                secondaryAction("New Tournament") {
                    showCreateTournament = true
                }
                secondaryAction("Watch Live") {
                    infoAlertMessage = "Sign in with Supabase configured to watch live public matches."
                    showInfoAlert = true
                }
            }
        }
    }

    private func secondaryAction(_ title: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundColor(PitchXTheme.textPrimary)
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .background(PitchXTheme.cardBg)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(Color(hex: 0x262B33), lineWidth: 1))
                .cornerRadius(14)
        }
    }

    private func liveNowSection(_ liveMatches: [MatchSummary]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("LIVE NOW")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(liveMatches, id: \.matchId) { match in
                        Button {
                            selectedScoringMatchId = match.matchId
                        } label: {
                            VStack(alignment: .leading, spacing: 6) {
                                Text(match.title)
                                    .font(.subheadline.bold())
                                    .foregroundColor(PitchXTheme.textPrimary)
                                Text("\(match.battingTeamName ?? "") \(match.currentRuns ?? 0)/\(match.wicketsFallen ?? 0) (\(match.oversFormatted ?? "0.0"))")
                                    .font(.caption.weight(.semibold))
                                    .foregroundColor(PitchXTheme.neonGreen)
                                Text("Resume →")
                                    .font(.caption.bold())
                                    .foregroundColor(PitchXTheme.neonGreen)
                            }
                            .padding(16)
                            .frame(width: 220, alignment: .leading)
                            .background(PitchXTheme.cardBg)
                            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x262B33), lineWidth: 1))
                            .cornerRadius(16)
                        }
                    }
                }
            }
        }
    }

    private func statsStrip(_ stats: DashboardStats) -> some View {
        HStack(spacing: 12) {
            statPill(label: "Matches", value: "\(stats.totalMatches)")
            statPill(label: "Tournaments", value: "\(stats.tournamentCount)")
            statPill(label: "Players", value: "\(stats.totalPlayers)")
        }
    }

    private func statPill(label: String, value: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.title3.bold())
                .monospacedDigit()
                .foregroundColor(PitchXTheme.neonGreen)
            Text(label)
                .font(.caption2)
                .foregroundColor(PitchXTheme.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(12)
        .background(PitchXTheme.cardBg)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x262B33), lineWidth: 1))
        .cornerRadius(16)
    }

    private var quickStartPresetsSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("QUICK START A MATCH")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            presetCard("Leather Ball", "20 Overs • Official ICC Rules & Free Hit", .leather)
            presetCard("Tennis Ball", "10 Overs • Turf & Gully Cricket", .tennis)
            presetCard("Box Cricket", "6 Overs • 5 Balls/Over • Last Man Standing", .box)
        }
    }

    private func presetCard(_ title: String, _ subtitle: String, _ preset: MatchPreset) -> some View {
        Button {
            setupPreset = preset
            showSetup = true
        } label: {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(title)
                        .font(.subheadline.bold())
                        .foregroundColor(PitchXTheme.textPrimary)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundColor(PitchXTheme.textSecondary)
                }
                Spacer()
                Image(systemName: "play.fill")
                    .foregroundColor(PitchXTheme.neonGreen)
            }
            .padding(16)
            .background(PitchXTheme.cardBg)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x262B33), lineWidth: 1))
            .cornerRadius(16)
        }
    }

    private func activeTournamentsSection(_ tournaments: [Tournament]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("ACTIVE TOURNAMENTS")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(tournaments, id: \.id) { t in
                Button {
                    selectedTournamentId = t.id
                } label: {
                    HStack(alignment: .center) {
                        Text(t.name)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(PitchXTheme.textPrimary)
                        Spacer()
                        Text("\(t.teams.count) teams →")
                            .font(.caption.bold())
                            .foregroundColor(PitchXTheme.neonGreen)
                    }
                    .padding(16)
                    .background(PitchXTheme.cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x262B33), lineWidth: 1))
                    .cornerRadius(16)
                }
            }
        }
    }

    private func recentResultsSection(_ matches: [MatchSummary]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("RECENT RESULTS")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(matches, id: \.matchId) { match in
                Button {
                    selectedScorecardMatchId = match.matchId
                } label: {
                    HStack(alignment: .center) {
                        Text(match.title)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(PitchXTheme.textPrimary)
                        Spacer()
                        Text("Scorecard →")
                            .font(.caption.bold())
                            .foregroundColor(PitchXTheme.neonGreen)
                    }
                    .padding(16)
                    .background(PitchXTheme.cardBg)
                    .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x262B33), lineWidth: 1))
                    .cornerRadius(16)
                }
            }
        }
    }

    private func reload() async {
        dashboard = try? await bridge.loadDashboard()
        authStatus = try? await bridge.getAuthStatus()
    }
}
