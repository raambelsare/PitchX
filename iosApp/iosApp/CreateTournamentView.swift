import SwiftUI
import PitchXShared

struct CreateTournamentView: View {
    @Environment(\.dismiss) private var dismiss
    private let bridge = IosAppBridge()
    let onCreated: (String) -> Void

    @State private var name = ""
    @State private var format: TournamentFormat = .roundRobin
    @State private var preset: MatchPreset = .box
    @State private var teams = ["Team 1", "Team 2", "Team 3", "Team 4"]
    @State private var errorMessage: String?
    @State private var isSubmitting = false

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        TextField("Tournament Name", text: $name)
                            .padding(12)
                            .background(PitchXTheme.cardElevated)
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                            .cornerRadius(14)

                        Picker("Format", selection: $format) {
                            Text("Round Robin").tag(TournamentFormat.roundRobin)
                            Text("Knockout").tag(TournamentFormat.knockout)
                        }
                        .pickerStyle(.segmented)

                        Picker("Preset", selection: $preset) {
                            Text("Leather").tag(MatchPreset.leather)
                            Text("Tennis").tag(MatchPreset.tennis)
                            Text("Box").tag(MatchPreset.box)
                            Text("Custom").tag(MatchPreset.custom)
                        }
                        .pickerStyle(.segmented)

                        teamsSection

                        if let errorMessage {
                            Text(errorMessage)
                                .font(.caption)
                                .foregroundColor(PitchXTheme.accentRed)
                        }

                        Button(isSubmitting ? "Creating..." : "Create & Generate Fixtures") { submit() }
                            .font(.headline.bold())
                            .foregroundColor(.black)
                            .frame(maxWidth: .infinity)
                            .frame(height: 52)
                            .background(PitchXTheme.voltGreen)
                            .cornerRadius(16)
                            .disabled(isSubmitting)
                    }
                    .padding()
                }
            }
            .navigationTitle("New Tournament")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }

    private var teamsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("TEAMS (\(teams.count)/12)")
                    .font(.caption.bold())
                    .foregroundColor(PitchXTheme.neonGreen)
                Spacer()
                if teams.count < 12 {
                    Button("+ Add Team") { teams.append("Team \(teams.count + 1)") }
                        .font(.caption.bold())
                        .foregroundColor(PitchXTheme.neonGreen)
                }
            }
            ForEach(teams.indices, id: \.self) { idx in
                HStack {
                    TextField("Team \(idx + 1)", text: $teams[idx])
                        .padding(10)
                        .background(PitchXTheme.keypadBg)
                        .cornerRadius(8)
                    if teams.count > 2 {
                        Button("✕") { teams.remove(at: idx) }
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

    private func submit() {
        let trimmedName = name.trimmingCharacters(in: .whitespaces)
        var seen = Set<String>()
        let cleanTeams = teams
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty && seen.insert($0).inserted }

        if trimmedName.isEmpty {
            errorMessage = "Tournament name is required"
            return
        }
        if cleanTeams.count < 2 {
            errorMessage = "Add at least 2 unique teams"
            return
        }
        isSubmitting = true
        errorMessage = nil
        Task {
            if let created = try? await bridge.createTournament(name: trimmedName, format: format, preset: preset, teams: cleanTeams) {
                isSubmitting = false
                onCreated(created.id)
            } else {
                isSubmitting = false
                errorMessage = "Failed to create tournament"
            }
        }
    }
}
