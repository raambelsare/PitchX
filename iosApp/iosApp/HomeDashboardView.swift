import SwiftUI
import PitchXShared

struct HomeDashboardView: View {
    @Binding var selectedTab: PitchXTab
    private let bridge = IosAppBridge()

    @State private var dashboard: DashboardUiModel?
    @State private var authStatus: IosAuthStatus?
    @State private var showSetup = false
    @State private var setupPreset: MatchPreset = .box
    @State private var showCreateTournament = false
    @State private var showWatchAlert = false
    @State private var selectedScoringMatchId: String?
    @State private var selectedScorecardMatchId: String?
    @State private var selectedTournamentId: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        headerRow
                        if let dash = dashboard {
                            heroCardSlot(dash.liveMatches.first)
                            statsBentoGrid(dash.quickStats)
                            quickStartSection
                            if !dash.activeTournaments.isEmpty {
                                activeTournamentsSection(dash.activeTournaments)
                            }
                            if !dash.recentCompletedMatches.isEmpty {
                                recentResultsSection(dash.recentCompletedMatches)
                            }
                        } else {
                            heroCardSlot(nil)
                            ProgressView().tint(PitchXTheme.voltGreen)
                                .frame(maxWidth: .infinity, minHeight: 100)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 108)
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
            .alert("Watch Live Match", isPresented: $showWatchAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Sign in with Supabase configured in Account to pull live public matches.")
            }
            .task { await reload() }
        }
    }

    private var headerRow: some View {
        HStack(alignment: .center) {
            HStack(spacing: 6) {
                Image(systemName: "arrow.triangle.2.circlepath")
                    .font(.system(size: 12, weight: .bold))
                Text(authStatus?.isConfigured == true ? "Synced" : "Offline")
                    .font(.caption2.bold())
            }
            .foregroundColor(PitchXTheme.voltGreen)
            .padding(.horizontal, 10)
            .padding(.vertical, 7)
            .background(PitchXTheme.cardSurface)
            .overlay(Capsule().stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .clipShape(Capsule())

            Spacer()

            HStack(alignment: .center, spacing: 6) {
                Text("PitchX")
                    .font(.system(size: 20, weight: .heavy))
                    .foregroundColor(PitchXTheme.textPrimary)
                Text("2.0")
                    .font(.caption2.bold())
                    .padding(.horizontal, 6)
                    .padding(.vertical, 2)
                    .background(PitchXTheme.cardElevated)
                    .foregroundColor(PitchXTheme.voltGreen)
                    .cornerRadius(6)
            }

            Spacer()

            Button {
                selectedTab = .account
            } label: {
                ZStack {
                    Circle()
                        .fill(PitchXTheme.cardSurface)
                        .frame(width: 38, height: 38)
                        .overlay(Circle().stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                    Image(systemName: "person.fill")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundColor(authStatus?.isSignedIn == true ? PitchXTheme.voltGreen : PitchXTheme.textPrimary)
                }
            }
        }
    }

    private func heroCardSlot(_ live: MatchSummary?) -> some View {
        if let live {
            let score = "\(live.battingTeamName ?? "") \(live.currentRuns ?? 0)/\(live.wicketsFallen ?? 0) (\(live.oversFormatted ?? "0.0"))"
            return BentoHeroCard(eyebrow: "LIVE • \(live.title)", heroTitle: "Resume: \(score)", iconName: "sportscourt.fill") {
                selectedScoringMatchId = live.matchId
            }
        } else {
            return BentoHeroCard(eyebrow: "PitchX Live Scorer", heroTitle: "Start Match", iconName: "sportscourt.fill") {
                setupPreset = .box
                showSetup = true
            }
        }
    }

    private func statsBentoGrid(_ stats: DashboardStats) -> some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                BentoStatTile(titleLine1: "Matches", titleLine2: "Scored", value: "\(stats.totalMatches)", iconName: "sportscourt.fill", sparkline: .bars) {
                    selectedTab = .matches
                }
                BentoStatTile(titleLine1: "Active", titleLine2: "Tournaments", value: "\(stats.tournamentCount)", iconName: "trophy.fill", sparkline: .wave) {
                    selectedTab = .tournaments
                }
            }
            HStack(spacing: 12) {
                BentoStatTile(titleLine1: "Players", titleLine2: "Tracked", value: "\(stats.totalPlayers)", iconName: "person.2.fill", sparkline: .dots) {
                    selectedTab = .matches
                }
                BentoStatTile(titleLine1: "Watch", titleLine2: "Live Cloud", value: "\(stats.liveCount)", iconName: "eye.fill", sparkline: .pulse) {
                    showWatchAlert = true
                }
            }
        }
    }

    private var quickStartSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("QUICK START")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            BentoWideActionRow(title: "Leather Ball", subtitle: "20 Overs • Official ICC Rules & Free Hit", iconName: "sportscourt.fill") {
                setupPreset = .leather
                showSetup = true
            }
            BentoWideActionRow(title: "Tennis Ball", subtitle: "10 Overs • Turf & Gully Cricket", iconName: "play.fill") {
                setupPreset = .tennis
                showSetup = true
            }
            BentoWideActionRow(title: "Box Cricket", subtitle: "6 Overs • 5 Balls/Over • Last Man Standing", iconName: "play.fill") {
                setupPreset = .box
                showSetup = true
            }
            BentoWideActionRow(title: "New Tournament", subtitle: "Create Round-Robin or Knockout League", iconName: "trophy.fill", accentVolt: true) {
                showCreateTournament = true
            }
        }
    }

    private func activeTournamentsSection(_ tournaments: [Tournament]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("ACTIVE TOURNAMENTS")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(tournaments, id: \.id) { t in
                BentoWideActionRow(title: t.name, subtitle: "\(t.format.name.replacingOccurrences(of: "_", with: " ")) • \(t.teams.count) teams", iconName: "trophy.fill") {
                    selectedTournamentId = t.id
                }
            }
        }
    }

    private func recentResultsSection(_ matches: [MatchSummary]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("RECENT RESULTS")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(matches, id: \.matchId) { m in
                BentoWideActionRow(title: m.title, subtitle: "\(m.maxOvers) Overs • Completed", iconName: "sportscourt.fill") {
                    selectedScorecardMatchId = m.matchId
                }
            }
        }
    }

    private func reload() async {
        dashboard = try? await bridge.loadDashboard()
        authStatus = try? await bridge.getAuthStatus()
    }
}
