import SwiftUI
import PitchXShared

struct MatchListView: View {
    private let bridge = IosAppBridge()
    @State private var matches: [MatchSummary] = []
    @State private var showSetup = false
    @State private var showAuth = false
    @State private var deleteTarget: MatchSummary?
    @State private var selectedScoringMatchId: String?
    @State private var selectedScorecardMatchId: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.darkBg.ignoresSafeArea()
                if matches.isEmpty {
                    emptyState
                } else {
                    List {
                        ForEach(matches, id: \.matchId) { item in
                            matchCard(item)
                                .listRowBackground(PitchXTheme.oledBlack)
                                .listRowSeparator(.hidden)
                                .swipeActions(edge: .trailing) {
                                    Button("Delete", role: .destructive) { deleteTarget = item }
                                }
                        }
                    }
                    .listStyle(.plain)
                    .scrollContentBackground(.hidden)
                    .safeAreaInset(edge: .bottom) { Color.clear.frame(height: 88) }
                    .refreshable { await reload() }
                }
            }
            .navigationTitle("PitchX")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Account") { showAuth = true }
                        .foregroundColor(PitchXTheme.textSecondary)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showSetup = true } label: {
                        Image(systemName: "plus.circle.fill")
                            .foregroundColor(PitchXTheme.neonGreen)
                            .font(.title3)
                    }
                }
            }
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
            .sheet(isPresented: $showAuth) { AuthView() }
            .alert("Delete Match?", isPresented: Binding(get: { deleteTarget != nil }, set: { if !$0 { deleteTarget = nil } })) {
                Button("Delete", role: .destructive) {
                    if let target = deleteTarget {
                        Task {
                            _ = try? await bridge.deleteMatch(matchId: target.matchId)
                            await reload()
                        }
                    }
                }
                Button("Cancel", role: .cancel) { deleteTarget = nil }
            } message: {
                Text("Delete \"\(deleteTarget?.title ?? "")\"?")
            }
            .task { await reload() }
        }
    }

    private var emptyState: some View {
        VStack(spacing: 14) {
            Spacer()
            Image(systemName: "sportscourt.fill")
                .font(.system(size: 40))
                .foregroundColor(PitchXTheme.neonGreen)
            Text("No matches yet")
                .font(.title2.bold())
                .foregroundColor(PitchXTheme.textPrimary)
            Text("Tap + to set up teams, rules, and start scoring.")
                .font(.subheadline)
                .multilineTextAlignment(.center)
                .foregroundColor(PitchXTheme.textSecondary)
            Button("Create Match") { showSetup = true }
                .font(.headline.bold())
                .foregroundColor(.black)
                .frame(height: 48)
                .padding(.horizontal, 28)
                .background(PitchXTheme.neonGreen)
                .cornerRadius(14)
            Spacer()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(.horizontal, 16)
    }

    private func matchCard(_ item: MatchSummary) -> some View {
        Button {
            if item.status == .completed {
                selectedScorecardMatchId = item.matchId
            } else {
                selectedScoringMatchId = item.matchId
            }
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(item.status.name.replacingOccurrences(of: "_", with: " "))
                        .font(.caption2.bold())
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(PitchXTheme.keypadBg)
                        .foregroundColor(item.status == .inProgress ? PitchXTheme.neonGreen : PitchXTheme.textSecondary)
                        .cornerRadius(6)
                    Spacer()
                    Text("\(item.maxOvers) Overs")
                        .font(.caption)
                        .foregroundColor(PitchXTheme.textSecondary)
                }
                Text(item.title)
                    .font(.headline)
                    .foregroundColor(PitchXTheme.textPrimary)
                if let runs = item.currentRuns, let wkts = item.wicketsFallen {
                    Text("\(item.battingTeamName ?? "") \(runs)/\(wkts) (\(item.oversFormatted ?? "0.0") ov)")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(PitchXTheme.neonGreen)
                }
            }
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(24)
        }
    }

    private func reload() async {
        matches = (try? await bridge.loadMatchSummaries()) ?? []
    }
}
