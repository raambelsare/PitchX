import SwiftUI
import PitchXShared

struct ScoringView: View {
    let matchId: String
    private let bridge = IosAppBridge()

    @State private var bundle: IosScoringBundle?
    @State private var openScorecard = false
    @State private var showWicketSheet = false
    @State private var hapticScoring = true

    var body: some View {
        ZStack {
            PitchXTheme.darkBg.ignoresSafeArea()
            if let match = bundle?.matchState {
                if let inn = bundle?.activeInnings {
                    VStack(spacing: 12) {
                        scoreboardHeader(match: match, inn: inn)
                        battersAndBowlerCard(match: match, inn: inn)
                        Spacer()
                        if inn.isInningsComplete {
                            inningsCompleteCard(match: match, inn: inn)
                        } else if inn.pendingAction is PendingActionBowlerSelectionRequired {
                            selectBowlerPanel(match: match, inn: inn)
                        } else if inn.pendingAction is PendingActionNewBatterRequired {
                            selectNewBatterPanel(match: match, inn: inn)
                        } else {
                            keypadGrid(match: match, inn: inn)
                        }
                    }
                    .padding()
                } else {
                    startInningsPanel(match: match, inningsNumber: 1)
                }
            } else {
                ProgressView().tint(PitchXTheme.neonGreen)
            }
        }
        .navigationTitle(bundle?.matchState.map { "\($0.teamA.teamName) vs \($0.teamB.teamName)" } ?? "Scoring")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button("Scorecard") { openScorecard = true }
                    .foregroundColor(PitchXTheme.neonGreen)
            }
        }
        .navigationDestination(isPresented: $openScorecard) {
            ScorecardView(matchId: matchId)
        }
        .confirmationDialog("Wicket Type", isPresented: $showWicketSheet) {
            Button("Bowled") { recordWicket(.bowled) }
            Button("Caught") { recordWicket(.caught) }
            Button("LBW") { recordWicket(.lbw) }
            Button("Run Out") { recordWicket(.runOut) }
            Button("Stumped") { recordWicket(.stumped) }
            Button("Cancel", role: .cancel) {}
        }
        .task {
            hapticScoring = (try? await bridge.getPreferences().hapticScoring) ?? true
            bundle = try? await bridge.loadScoringState(matchId: matchId)
        }
    }

    private func scoreboardHeader(match: MatchState, inn: InningsState) -> some View {
        let batTeam = inn.battingTeamId == match.teamA.teamId ? match.teamA : match.teamB
        return VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(batTeam.teamName.uppercased())
                    .font(.caption.bold())
                    .foregroundColor(Color(hex: 0x00E676))
                Spacer()
                Text("CRR \(String(format: "%.2f", inn.currentRunRate))")
                    .font(.caption)
                    .foregroundColor(Color.white.opacity(0.76))
            }
            HStack(alignment: .firstTextBaseline) {
                Text("\(inn.currentRuns)/\(inn.wicketsFallen)")
                    .font(.system(size: 38, weight: .heavy))
                    .foregroundColor(.white)
                Text("(\(inn.oversFormatted) / \(match.rules.maxOvers) ov)")
                    .font(.subheadline)
                    .foregroundColor(Color.white.opacity(0.76))
            }
            if let target = inn.targetRuns {
                Text("Target: \(target.intValue) • Need \(max(0, target.intValue - Int(inn.currentRuns))) runs")
                    .font(.caption.bold())
                    .foregroundColor(Color(hex: 0xFFA000))
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            LinearGradient(
                colors: [PitchXTheme.meshEmerald, PitchXTheme.meshTeal, PitchXTheme.meshEnd],
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func battersAndBowlerCard(match: MatchState, inn: InningsState) -> some View {
        let batTeam = inn.battingTeamId == match.teamA.teamId ? match.teamA : match.teamB
        let bowlTeam = inn.bowlingTeamId == match.teamA.teamId ? match.teamA : match.teamB
        let striker = inn.batterScorecards[inn.currentStrikerId]
        let nonStriker = inn.batterScorecards[inn.currentNonStrikerId]
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("* \(batTeam.playerName(playerId: inn.currentStrikerId))")
                    .foregroundColor(PitchXTheme.neonGreen)
                    .fontWeight(.bold)
                Spacer()
                Text("\(striker?.runsScored ?? 0) (\(striker?.ballsFaced ?? 0))")
                    .foregroundColor(PitchXTheme.textPrimary)
            }
            HStack {
                Text("  \(batTeam.playerName(playerId: inn.currentNonStrikerId))")
                    .foregroundColor(PitchXTheme.textSecondary)
                Spacer()
                Text("\(nonStriker?.runsScored ?? 0) (\(nonStriker?.ballsFaced ?? 0))")
                    .foregroundColor(PitchXTheme.textSecondary)
            }
            Divider().background(PitchXTheme.divider)
            if let bowlerId = inn.currentBowlerId {
                let fig = inn.bowlerFigures[bowlerId]
                HStack {
                    Text("Bowler: \(bowlTeam.playerName(playerId: bowlerId))")
                        .font(.subheadline.bold())
                        .foregroundColor(PitchXTheme.textPrimary)
                    Spacer()
                    Text("\(fig?.oversBowledString(ballsPerOver: match.rules.ballsPerOver) ?? "0.0") - \(fig?.runsConceded ?? 0) - \(fig?.wicketsTaken ?? 0)")
                        .font(.subheadline)
                        .foregroundColor(PitchXTheme.textSecondary)
                }
            }
        }
        .padding()
        .background(PitchXTheme.cardBg)
        .cornerRadius(14)
    }

    private func keypadGrid(match: MatchState, inn: InningsState) -> some View {
        VStack(spacing: 8) {
            HStack(spacing: 8) {
                runButton("0", DeliveryOutcomeDot(dummy: KotlinUnit.shared))
                runButton("1", DeliveryOutcomeRuns(runs: 1))
                runButton("2", DeliveryOutcomeRuns(runs: 2))
                runButton("3", DeliveryOutcomeRuns(runs: 3))
            }
            HStack(spacing: 8) {
                runButton("4", DeliveryOutcomeRuns(runs: 4), highlight: true)
                runButton("6", DeliveryOutcomeRuns(runs: 6), highlight: true)
                runButton("WD", DeliveryOutcomeWide(penaltyRuns: match.rules.widePenaltyRuns, byesOrOverthrows: 0))
                runButton("NB", DeliveryOutcomeNoBall(penaltyRuns: match.rules.noBallPenaltyRuns, runsOffBat: 0, byesOrLegByes: 0))
            }
            HStack(spacing: 8) {
                runButton("B", DeliveryOutcomeBye(runs: 1))
                runButton("LB", DeliveryOutcomeLegBye(runs: 1))
                Button("OUT") { showWicketSheet = true }
                    .font(.headline.bold())
                    .foregroundColor(.white)
                    .frame(maxWidth: .infinity, minHeight: 54)
                    .background(PitchXTheme.accentRed)
                    .cornerRadius(16)
                Button("UNDO") {
                    Task {
                        bundle = try? await bridge.undoLastEvent(matchId: matchId, inningsNumber: inn.inningsNumber)
                    }
                }
                .font(.headline.bold())
                .foregroundColor(PitchXTheme.warningAmber)
                .frame(maxWidth: .infinity, minHeight: 54)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 16).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(16)
            }
        }
    }

    private func runButton(_ label: String, _ outcome: DeliveryOutcome, highlight: Bool = false) -> some View {
        Button(label) {
            guard let inn = bundle?.activeInnings else { return }
            if hapticScoring {
                UIImpactFeedbackGenerator(style: .medium).impactOccurred()
            }
            Task {
                bundle = try? await bridge.recordDelivery(
                    matchId: matchId,
                    inningsNumber: inn.inningsNumber,
                    outcome: outcome,
                    dismissal: nil
                )
            }
        }
        .font(.headline.bold())
        .foregroundColor(highlight ? .black : PitchXTheme.textPrimary)
        .frame(maxWidth: .infinity, minHeight: 54)
        .background(highlight ? PitchXTheme.voltGreen : PitchXTheme.cardElevated)
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(PitchXTheme.hairlineBorder, lineWidth: highlight ? 0 : 1))
        .cornerRadius(16)
    }

    private func recordWicket(_ type: WicketType) {
        guard let inn = bundle?.activeInnings else { return }
        let dismissal = DismissalDetails(
            dismissedBatterId: inn.currentStrikerId,
            type: type,
            assistedById: nil,
            dismissedAtEnd: .strikerEnd,
            bowlerId: type == .runOut ? nil : inn.currentBowlerId
        )
        Task {
            bundle = try? await bridge.recordDelivery(
                matchId: matchId,
                inningsNumber: inn.inningsNumber,
                outcome: DeliveryOutcomeWicket(type: type, runsOffBat: 0),
                dismissal: dismissal
            )
        }
    }

    private func startInningsPanel(match: MatchState, inningsNumber: Int) -> some View {
        let batTeam = inningsNumber == 1
            ? (match.tossResult.electedToBat ? match.teamA : match.teamB)
            : (match.tossResult.electedToBat ? match.teamB : match.teamA)
        let bowlTeam = batTeam.teamId == match.teamA.teamId ? match.teamB : match.teamA
        return VStack(spacing: 14) {
            Text("Start Innings \(inningsNumber)")
                .font(.title3.bold())
                .foregroundColor(PitchXTheme.textPrimary)
            Text("\(batTeam.teamName) batting vs \(bowlTeam.teamName)")
                .foregroundColor(PitchXTheme.textSecondary)
            Button("Start with Opening Lineup") {
                let s1 = batTeam.players.first?.id ?? ""
                let s2 = batTeam.players.dropFirst().first?.id ?? s1
                let b1 = bowlTeam.players.first?.id ?? ""
                Task {
                    bundle = try? await bridge.startInnings(
                        matchId: matchId,
                        inningsNumber: Int32(inningsNumber),
                        strikerId: s1,
                        nonStrikerId: s2,
                        bowlerId: b1
                    )
                }
            }
            .font(.headline)
            .foregroundColor(.black)
            .padding()
            .frame(maxWidth: .infinity)
            .background(PitchXTheme.neonGreen)
            .cornerRadius(10)
        }
        .padding()
        .background(PitchXTheme.cardBg)
        .cornerRadius(14)
    }

    private func selectBowlerPanel(match: MatchState, inn: InningsState) -> some View {
        let bowlTeam = inn.bowlingTeamId == match.teamA.teamId ? match.teamA : match.teamB
        return VStack(alignment: .leading, spacing: 8) {
            Text("Select Next Bowler")
                .font(.headline)
                .foregroundColor(PitchXTheme.neonGreen)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack {
                    ForEach(bowlTeam.players.filter { $0.id != inn.previousBowlerId }, id: \.id) { p in
                        Button(p.name) {
                            Task { bundle = try? await bridge.selectBowler(matchId: matchId, inningsNumber: inn.inningsNumber, bowlerId: p.id) }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(PitchXTheme.keypadBg)
                        .foregroundColor(PitchXTheme.textPrimary)
                        .cornerRadius(8)
                    }
                }
            }
        }
        .padding()
        .background(PitchXTheme.cardBg)
        .cornerRadius(12)
    }

    private func selectNewBatterPanel(match: MatchState, inn: InningsState) -> some View {
        let batTeam = inn.battingTeamId == match.teamA.teamId ? match.teamA : match.teamB
        let used = Set(inn.batterScorecards.keys)
        return VStack(alignment: .leading, spacing: 8) {
            Text("Select Next Batter")
                .font(.headline)
                .foregroundColor(PitchXTheme.neonGreen)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack {
                    ForEach(batTeam.players.filter { !used.contains($0.id) }, id: \.id) { p in
                        Button(p.name) {
                            Task { bundle = try? await bridge.selectNewBatter(matchId: matchId, inningsNumber: inn.inningsNumber, batterId: p.id) }
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(PitchXTheme.keypadBg)
                        .foregroundColor(PitchXTheme.textPrimary)
                        .cornerRadius(8)
                    }
                }
            }
        }
        .padding()
        .background(PitchXTheme.cardBg)
        .cornerRadius(12)
    }

    private func inningsCompleteCard(match: MatchState, inn: InningsState) -> some View {
        VStack(spacing: 12) {
            Text(inn.inningsNumber == 1 ? "Innings 1 Complete" : "Match Complete")
                .font(.headline)
                .foregroundColor(PitchXTheme.neonGreen)
            if inn.inningsNumber == 1 {
                startInningsPanel(match: match, inningsNumber: 2)
            } else {
                Button("View Full Scorecard") { openScorecard = true }
                    .font(.headline)
                    .foregroundColor(.black)
                    .frame(maxWidth: .infinity)
                    .padding()
                    .background(PitchXTheme.neonGreen)
                    .cornerRadius(10)
            }
        }
        .padding()
        .background(PitchXTheme.cardBg)
        .cornerRadius(14)
    }
}
