import SwiftUI
import PitchXShared

struct HomeDashboardView: View {
    private let bridge = IosAppBridge()
    @State private var dashboard: DashboardUiModel?
    @State private var showSetup = false
    @State private var selectedScoringMatchId: String?
    @State private var selectedScorecardMatchId: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.darkBg.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        quickActionsCard
                        if let dash = dashboard {
                            if !dash.liveMatches.isEmpty {
                                liveNowSection(dash.liveMatches)
                            }
                            statsStrip(dash.quickStats)
                            if !dash.recentCompletedMatches.isEmpty {
                                recentResultsSection(dash.recentCompletedMatches)
                            }
                        } else {
                            ProgressView().tint(PitchXTheme.neonGreen)
                        }
                    }
                    .padding()
                }
                .refreshable { await reload() }
            }
            .navigationTitle("PitchX")
            .navigationDestination(item: $selectedScoringMatchId) { matchId in
                ScoringView(matchId: matchId)
            }
            .navigationDestination(item: $selectedScorecardMatchId) { matchId in
                ScorecardView(matchId: matchId)
            }
            .sheet(isPresented: $showSetup, onDismiss: { Task { await reload() } }) {
                MatchSetupView { createdId in
                    showSetup = false
                    selectedScoringMatchId = createdId
                }
            }
            .task { await reload() }
        }
    }

    private var quickActionsCard: some View {
        Button {
            showSetup = true
        } label: {
            Text("Start Match")
                .font(.headline.bold())
                .foregroundColor(.black)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
                .background(PitchXTheme.neonGreen)
                .cornerRadius(12)
        }
    }

    private func liveNowSection(_ liveMatches: [MatchSummary]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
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
                            .padding()
                            .frame(width: 220, alignment: .leading)
                            .background(PitchXTheme.cardBg)
                            .cornerRadius(14)
                        }
                    }
                }
            }
        }
    }

    private func statsStrip(_ stats: DashboardStats) -> some View {
        HStack(spacing: 10) {
            statPill(label: "Matches", value: "\(stats.totalMatches)")
            statPill(label: "Tournaments", value: "\(stats.tournamentCount)")
            statPill(label: "Players", value: "\(stats.totalPlayers)")
        }
    }

    private func statPill(label: String, value: String) -> some View {
        VStack(spacing: 4) {
            Text(value)
                .font(.title3.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            Text(label)
                .font(.caption2)
                .foregroundColor(PitchXTheme.textSecondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .background(PitchXTheme.cardBg)
        .cornerRadius(12)
    }

    private func recentResultsSection(_ matches: [MatchSummary]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("RECENT RESULTS")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(matches, id: \.matchId) { match in
                Button {
                    selectedScorecardMatchId = match.matchId
                } label: {
                    HStack {
                        Text(match.title)
                            .font(.subheadline.weight(.semibold))
                            .foregroundColor(PitchXTheme.textPrimary)
                        Spacer()
                        Text("Scorecard →")
                            .font(.caption.bold())
                            .foregroundColor(PitchXTheme.neonGreen)
                    }
                    .padding()
                    .background(PitchXTheme.cardBg)
                    .cornerRadius(12)
                }
            }
        }
    }

    private func reload() async {
        dashboard = try? await bridge.loadDashboard()
    }
}
