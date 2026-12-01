import SwiftUI
import PitchXShared

struct ScorecardView: View {
    let matchId: String
    private let bridge = IosAppBridge()

    @State private var bundle: IosScorecardBundle?
    @State private var selectedInningsIdx = 0

    var body: some View {
        ZStack {
            PitchXTheme.darkBg.ignoresSafeArea()
            if let bundle {
                let scorecard = bundle.scorecard
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        if let res = scorecard.resultDescription {
                            Text(res)
                                .font(.subheadline.bold())
                                .foregroundColor(PitchXTheme.neonGreen)
                                .padding()
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(PitchXTheme.cardBg)
                                .cornerRadius(12)
                        }

                        if let mvp = bundle.analytics.mvp {
                            HStack {
                                VStack(alignment: .leading) {
                                    Text("PLAYER OF THE MATCH")
                                        .font(.caption2.bold())
                                        .foregroundColor(PitchXTheme.neonGreen)
                                    Text(mvp.playerName)
                                        .font(.headline)
                                        .foregroundColor(PitchXTheme.textPrimary)
                                }
                                Spacer()
                                Text("\(String(format: "%.1f", mvp.points)) pts")
                                    .font(.headline.bold())
                                    .foregroundColor(PitchXTheme.neonGreen)
                            }
                            .padding()
                            .background(PitchXTheme.cardBg)
                            .cornerRadius(12)
                        }

                        if !scorecard.innings.isEmpty {
                            Picker("Innings", selection: $selectedInningsIdx) {
                                ForEach(scorecard.innings.indices, id: \.self) { idx in
                                    Text("\(scorecard.innings[idx].inningsNumber). \(scorecard.innings[idx].battingTeamName)").tag(idx)
                                }
                            }
                            .pickerStyle(.segmented)

                            let active = scorecard.innings[min(selectedInningsIdx, scorecard.innings.count - 1)]
                            battingSection(active)
                            bowlingSection(active)
                            if selectedInningsIdx < bundle.analytics.inningsAnalytics.count {
                                let ia = bundle.analytics.inningsAnalytics[selectedInningsIdx]
                                fowAndPartnerships(ia)
                            }
                        } else {
                            Text("Match has not started yet.")
                                .foregroundColor(PitchXTheme.textSecondary)
                        }
                    }
                    .padding()
                }
            } else {
                ProgressView().tint(PitchXTheme.neonGreen)
            }
        }
        .navigationTitle(bundle?.scorecard.title ?? "Scorecard")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            bundle = try? await bridge.loadScorecard(matchId: matchId)
        }
    }

    private func battingSection(_ inn: InningsScorecardUiModel) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("BATTING • \(inn.totalRuns)/\(inn.wicketsFallen) (\(inn.oversFormatted) ov)")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            ForEach(inn.batters.filter { $0.status != .didNotBat }, id: \.playerId) { row in
                HStack {
                    VStack(alignment: .leading) {
                        Text(row.name)
                            .font(.subheadline.bold())
                            .foregroundColor(row.status == .notOut ? PitchXTheme.neonGreen : PitchXTheme.textPrimary)
                        Text(row.statusLabel)
                            .font(.caption2)
                            .foregroundColor(PitchXTheme.textSecondary)
                    }
                    Spacer()
                    Text("\(row.runs) (\(row.balls))")
                        .font(.subheadline.bold())
                        .foregroundColor(PitchXTheme.textPrimary)
                }
                Divider().background(PitchXTheme.divider)
            }
            Text("Extras: \(inn.extras.totalExtras) (wd \(inn.extras.wides), nb \(inn.extras.noBalls), b \(inn.extras.byes), lb \(inn.extras.legByes))")
                .font(.caption)
                .foregroundColor(PitchXTheme.textSecondary)
            if !inn.didNotBatNames.isEmpty {
                Text("Did not bat: \(inn.didNotBatNames.joined(separator: ", "))")
                    .font(.caption)
                    .foregroundColor(PitchXTheme.textSecondary)
            }
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func bowlingSection(_ inn: InningsScorecardUiModel) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("BOWLING")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            ForEach(inn.bowlers, id: \.playerId) { row in
                HStack {
                    Text(row.name)
                        .font(.subheadline.bold())
                        .foregroundColor(PitchXTheme.textPrimary)
                    Spacer()
                    Text("\(row.overs)-\(row.maidens)-\(row.runs)-\(row.wickets)")
                        .font(.subheadline)
                        .foregroundColor(PitchXTheme.neonGreen)
                }
                Divider().background(PitchXTheme.divider)
            }
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func fowAndPartnerships(_ ia: InningsAnalyticsUiModel) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if !ia.fallOfWickets.isEmpty {
                Text("FALL OF WICKETS")
                    .font(.caption.bold())
                    .foregroundColor(PitchXTheme.neonGreen)
                Text(ia.fallOfWickets.map { "\($0.wicketNumber)-\($0.scoreAtFall) (\($0.dismissedBatterName), \($0.overNotation))" }.joined(separator: " • "))
                    .font(.caption)
                    .foregroundColor(PitchXTheme.textSecondary)
            }
            if !ia.partnerships.isEmpty {
                Text("PARTNERSHIPS")
                    .font(.caption.bold())
                    .foregroundColor(PitchXTheme.neonGreen)
                ForEach(Array(ia.partnerships.enumerated()), id: \.offset) { _, p in
                    HStack {
                        Text("\(p.batter1Name) & \(p.batter2Name)")
                            .font(.caption)
                            .foregroundColor(PitchXTheme.textPrimary)
                        Spacer()
                        Text("\(p.totalRuns) (\(p.totalBalls)b)")
                            .font(.caption.bold())
                            .foregroundColor(PitchXTheme.neonGreen)
                    }
                }
            }
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }
}
