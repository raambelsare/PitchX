import SwiftUI
import PitchXShared

struct MatchSetupView: View {
    @Environment(\.dismiss) private var dismiss
    private let bridge = IosAppBridge()
    let onMatchCreated: (String) -> Void

    @State private var preset: MatchPreset
    @State private var teamAName = "Team Alpha"
    @State private var teamBName = "Team Beta"

    init(
        initialPreset: MatchPreset = .box,
        initialTeamA: String = "Team Alpha",
        initialTeamB: String = "Team Beta",
        onMatchCreated: @escaping (String) -> Void
    ) {
        self.onMatchCreated = onMatchCreated
        _preset = State(initialValue: initialPreset)
        _teamAName = State(initialValue: initialTeamA)
        _teamBName = State(initialValue: initialTeamB)
    }
    @State private var teamAPlayers = ["A1", "A2", "A3", "A4", "A5", "A6"]
    @State private var teamBPlayers = ["B1", "B2", "B3", "B4", "B5", "B6"]
    @State private var tossWinnerIsTeamA = true
    @State private var electedToBat = true
    @State private var errorMessage: String?
    @State private var isSubmitting = false

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        presetPicker
                        teamCard(title: "Team A", name: $teamAName, players: $teamAPlayers)
                        teamCard(title: "Team B", name: $teamBName, players: $teamBPlayers)
                        tossCard
                        if let errorMessage {
                            Text(errorMessage)
                                .font(.caption)
                                .foregroundColor(PitchXTheme.accentRed)
                        }
                        Button(isSubmitting ? "Creating..." : "Start Match") { submit() }
                            .font(.headline.bold())
                            .foregroundColor(.black)
                            .frame(maxWidth: .infinity)
                            .frame(height: 52)
                            .background(PitchXTheme.voltGreen)
                            .cornerRadius(16)
                            .disabled(isSubmitting)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 16)
                }
            }
            .navigationTitle("New Match")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }

    private var presetPicker: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("PRESET")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            Picker("Preset", selection: $preset) {
                Text("Leather").tag(MatchPreset.leather)
                Text("Tennis").tag(MatchPreset.tennis)
                Text("Box").tag(MatchPreset.box)
                Text("Custom").tag(MatchPreset.custom)
            }
            .pickerStyle(.segmented)
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func teamCard(title: String, name: Binding<String>, players: Binding<[String]>) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(title.uppercased())
                    .font(.caption.bold())
                    .foregroundColor(PitchXTheme.neonGreen)
                Spacer()
                Button("+ Player") {
                    players.wrappedValue.append("\(title.prefix(1))\(players.wrappedValue.count + 1)")
                }
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            }
            TextField("Team Name", text: name)
                .padding(10)
                .background(PitchXTheme.keypadBg)
                .cornerRadius(8)
            ForEach(players.wrappedValue.indices, id: \.self) { idx in
                HStack {
                    TextField("Player \(idx + 1)", text: players[idx])
                        .padding(8)
                        .background(PitchXTheme.keypadBg)
                        .cornerRadius(8)
                    if players.wrappedValue.count > 2 {
                        Button("✕") { players.wrappedValue.remove(at: idx) }
                            .foregroundColor(PitchXTheme.accentRed)
                    }
                }
            }
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private var tossCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("TOSS")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.neonGreen)
            Picker("Winner", selection: $tossWinnerIsTeamA) {
                Text(teamAName.isEmpty ? "Team A" : teamAName).tag(true)
                Text(teamBName.isEmpty ? "Team B" : teamBName).tag(false)
            }
            .pickerStyle(.segmented)
            Picker("Decision", selection: $electedToBat) {
                Text("Bat First").tag(true)
                Text("Bowl First").tag(false)
            }
            .pickerStyle(.segmented)
        }
        .padding(16)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func submit() {
        let cleanA = teamAPlayers.map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        let cleanB = teamBPlayers.map { $0.trimmingCharacters(in: .whitespaces) }.filter { !$0.isEmpty }
        if teamAName.trimmingCharacters(in: .whitespaces).isEmpty || teamBName.trimmingCharacters(in: .whitespaces).isEmpty {
            errorMessage = "Both team names are required"
            return
        }
        if cleanA.count < 2 || cleanB.count < 2 {
            errorMessage = "Each team needs at least 2 players"
            return
        }
        isSubmitting = true
        errorMessage = nil
        Task {
            if let matchId = try? await bridge.createMatch(
                preset: preset,
                teamAName: teamAName,
                teamBName: teamBName,
                teamAPlayers: cleanA,
                teamBPlayers: cleanB,
                tossWinnerIsTeamA: tossWinnerIsTeamA,
                electedToBat: electedToBat
            ) {
                isSubmitting = false
                onMatchCreated(matchId)
            } else {
                isSubmitting = false
                errorMessage = "Failed to create match"
            }
        }
    }
}
