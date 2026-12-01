import SwiftUI
import PitchXShared

struct TournamentDetailView: View {
    let tournamentId: String
    private let bridge = IosAppBridge()

    @State private var bundle: IosTournamentDetailBundle?
    @State private var selectedTab = 0
    @State private var activeFixtureForSetup: TournamentFixture?
    @State private var selectedScoringMatchId: String?
    @State private var selectedScorecardMatchId: String?

    var body: some View {
        ZStack {
            PitchXTheme.oledBlack.ignoresSafeArea()
            if let bundle {
                VStack(spacing: 12) {
                    Picker("Section", selection: $selectedTab) {
                        Text("Fixtures").tag(0)
                        Text("Points Table").tag(1)
                        Text("Leaderboards").tag(2)
                    }
                    .pickerStyle(.segmented)
                    .padding(.horizontal)

                    ScrollView {
                        VStack(spacing: 12) {
                            if selectedTab == 0 {
                                fixturesSection(bundle)
                            } else if selectedTab == 1 {
                                pointsTableSection(bundle.pointsTable)
                            } else {
                                leaderboardsSection(bundle.leaderboards)
                            }
                        }
                        .padding()
                    }
                    .refreshable { await reload() }
                }
            } else {
                ProgressView().tint(PitchXTheme.neonGreen)
            }
        }
        .navigationTitle(bundle?.tournament.name ?? "Tournament")
        .navigationBarTitleDisplayMode(.inline)
        .navigationDestination(item: $selectedScoringMatchId) { matchId in
            ScoringView(matchId: matchId)
        }
        .navigationDestination(item: $selectedScorecardMatchId) { matchId in
            ScorecardView(matchId: matchId)
        }
        .sheet(item: $activeFixtureForSetup, onDismiss: { Task { await reload() } }) { fixture in
            MatchSetupView(
                initialPreset: bundle?.tournament.preset ?? .box,
                initialTeamA: fixture.teamAName,
                initialTeamB: fixture.teamBName
            ) { createdMatchId in
                Task {
                    _ = try? await bridge.linkFixtureToMatch(
                        fixtureId: fixture.id,
                        tournamentId: tournamentId,
                        matchId: createdMatchId
                    )
                    activeFixtureForSetup = nil
                    selectedScoringMatchId = createdMatchId
                }
            }
        }
        .task { await reload() }
    }

    private func fixturesSection(_ bundle: IosTournamentDetailBundle) -> some View {
        ForEach(bundle.fixtures, id: \.id) { fix in
            let matchId = fix.matchId
            let status = matchId.flatMap { bundle.matchStatuses[$0] }
            let actionLabel = status == .completed ? "Scorecard" : (matchId != nil ? "Resume" : "Start Match")
            Button {
                if let matchId {
                    if status == .completed { selectedScorecardMatchId = matchId }
                    else { selectedScoringMatchId = matchId }
                } else {
                    activeFixtureForSetup = fix
                }
            } label: {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text("Round \(fix.roundNumber)")
                            .font(.caption2)
                            .foregroundColor(PitchXTheme.textSecondary)
                        Text("\(fix.teamAName) vs \(fix.teamBName)")
                            .font(.subheadline.bold())
                            .foregroundColor(PitchXTheme.textPrimary)
                    }
                    Spacer()
                    Text(actionLabel)
                        .font(.caption.bold())
                        .foregroundColor(PitchXTheme.neonGreen)
                }
                .padding(16)
                .background(PitchXTheme.cardSurface)
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(24)
            }
        }
    }

    private func pointsTableSection(_ rows: [PointsTableRow]) -> some View {
        VStack(spacing: 8) {
            HStack {
                Text("#").frame(width: 20, alignment: .leading)
                Text("TEAM").frame(maxWidth: .infinity, alignment: .leading)
                Text("P").frame(width: 22)
                Text("W").frame(width: 22)
                Text("L").frame(width: 22)
                Text("T").frame(width: 22)
                Text("PTS").frame(width: 28)
                Text("NRR").frame(width: 56, alignment: .trailing)
            }
            .font(.caption2.bold())
            .foregroundColor(PitchXTheme.textSecondary)

            Divider().background(PitchXTheme.divider)

            ForEach(Array(rows.enumerated()), id: \.offset) { idx, row in
                HStack {
                    Text("\(idx + 1)").frame(width: 20, alignment: .leading)
                        .foregroundColor(PitchXTheme.textSecondary)
                    Text(row.teamName).frame(maxWidth: .infinity, alignment: .leading)
                        .fontWeight(.semibold)
                        .foregroundColor(PitchXTheme.textPrimary)
                    Text("\(row.played)").frame(width: 22)
                    Text("\(row.won)").frame(width: 22)
                    Text("\(row.lost)").frame(width: 22)
                    Text("\(row.tied)").frame(width: 22)
                    Text("\(row.points)").frame(width: 28)
                        .fontWeight(.bold)
                        .foregroundColor(PitchXTheme.neonGreen)
                    Text(String(format: "%+.3f", row.netRunRate)).frame(width: 56, alignment: .trailing)
                }
                .font(.caption)
                .foregroundColor(PitchXTheme.textSecondary)
                Divider().background(PitchXTheme.divider)
            }
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func leaderboardsSection(_ boards: TournamentLeaderboards) -> some View {
        VStack(spacing: 12) {
            leaderboardCard("MOST RUNS", boards.mostRuns)
            leaderboardCard("MOST WICKETS", boards.mostWickets)
            leaderboardCard("MOST SIXES", boards.mostSixes)
            leaderboardCard("BEST ECONOMY", boards.bestEconomy)
        }
    }

    private func leaderboardCard(_ title: String, _ entries: [LeaderboardEntry]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            if entries.isEmpty {
                Text("No stats yet")
                    .font(.caption)
                    .foregroundColor(PitchXTheme.textSecondary)
            } else {
                ForEach(Array(entries.enumerated()), id: \.offset) { idx, entry in
                    HStack {
                        Text("\(idx + 1). \(entry.playerName) (\(entry.teamName))")
                            .font(.caption)
                            .foregroundColor(PitchXTheme.textPrimary)
                        Spacer()
                        Text(entry.primaryStat)
                            .font(.caption.bold())
                            .foregroundColor(PitchXTheme.neonGreen)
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

    private func reload() async {
        bundle = try? await bridge.loadTournamentDetail(tournamentId: tournamentId)
    }
}

extension TournamentFixture: @retroactive Identifiable {}
