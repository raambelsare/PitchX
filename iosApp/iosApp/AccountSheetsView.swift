import SwiftUI
import PitchXShared

struct StatDraftModel {
    var format: MatchPreset = .box
    var matches = "0"
    var innings = "0"
    var runs = "0"
    var highScore = "0"
    var fifties = "0"
    var hundreds = "0"
    var fours = "0"
    var sixes = "0"
    var wickets = "0"
    var bestBowling = "0/0"
    var economy = "0.0"
    var catches = "0"

    func toDomain(userId: String, source: CareerStatSource) -> CareerStatRecord {
        CareerStatRecord(
            id: "\(source.name.lowercased())_\(format.name)",
            userId: userId,
            source: source,
            format: format,
            matches: Int32(matches) ?? 0,
            innings: Int32(innings) ?? 0,
            runsScored: Int32(runs) ?? 0,
            highScore: Int32(highScore) ?? 0,
            fifties: Int32(fifties) ?? 0,
            hundreds: Int32(hundreds) ?? 0,
            fours: Int32(fours) ?? 0,
            sixes: Int32(sixes) ?? 0,
            wicketsTaken: Int32(wickets) ?? 0,
            bestBowling: bestBowling.isEmpty ? "0/0" : bestBowling,
            economyRate: Double(economy) ?? 0.0,
            catches: Int32(catches) ?? 0,
            updatedAt: 0
        )
    }

    static func fromRecord(_ rec: CareerStatRecord?, format: MatchPreset) -> StatDraftModel {
        guard let rec else { return StatDraftModel(format: format) }
        return StatDraftModel(
            format: format,
            matches: "\(rec.matches)",
            innings: "\(rec.innings)",
            runs: "\(rec.runsScored)",
            highScore: "\(rec.highScore)",
            fifties: "\(rec.fifties)",
            hundreds: "\(rec.hundreds)",
            fours: "\(rec.fours)",
            sixes: "\(rec.sixes)",
            wickets: "\(rec.wicketsTaken)",
            bestBowling: rec.bestBowling,
            economy: String(format: "%.2f", rec.economyRate),
            catches: "\(rec.catches)"
        )
    }
}

struct CareerStatsUploadView: View {
    @Environment(\.dismiss) private var dismiss
    private let bridge = IosAppBridge()
    let userId: String
    let existingRecords: [CareerStatRecord]
    let onSaved: () -> Void

    @State private var draft = StatDraftModel()
    @State private var isSaving = false

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        Picker("Format", selection: $draft.format) {
                            Text("Leather").tag(MatchPreset.leather)
                            Text("Tennis").tag(MatchPreset.tennis)
                            Text("Box").tag(MatchPreset.box)
                        }
                        .pickerStyle(.segmented)
                        .onChange(of: draft.format) { _, next in
                            let match = existingRecords.first { $0.source == .manual && $0.format == next }
                            draft = StatDraftModel.fromRecord(match, format: next)
                        }

                        statFieldsGrid(draft: $draft)

                        Button(isSaving ? "Saving..." : "Save Career Stats") {
                            isSaving = true
                            Task {
                                _ = try? await bridge.upsertCareerStatRecord(record: draft.toDomain(userId: userId, source: .manual))
                                isSaving = false
                                onSaved()
                                dismiss()
                            }
                        }
                        .font(.headline.bold())
                        .foregroundColor(.black)
                        .frame(maxWidth: .infinity)
                        .frame(height: 50)
                        .background(PitchXTheme.voltGreen)
                        .cornerRadius(16)
                        .disabled(isSaving)
                    }
                    .padding(16)
                }
            }
            .navigationTitle("Upload Career Stats")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
            .onAppear {
                let match = existingRecords.first { $0.source == .manual && $0.format == draft.format }
                draft = StatDraftModel.fromRecord(match, format: draft.format)
            }
        }
    }
}

struct CricHeroesImportView: View {
    @Environment(\.dismiss) private var dismiss
    private let bridge = IosAppBridge()
    let userId: String
    let onImported: () -> Void

    @State private var rawInput = ""
    @State private var draft = StatDraftModel(format: .tennis)
    @State private var preview: CricHeroesImportPreview?
    @State private var errorMsg: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        Text("Paste CricHeroes JSON/CSV export or enter totals below.")
                            .font(.caption)
                            .foregroundColor(PitchXTheme.textSecondary)

                        TextEditor(text: $rawInput)
                            .frame(minHeight: 96)
                            .padding(8)
                            .scrollContentBackground(.hidden)
                            .background(PitchXTheme.cardElevated)
                            .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                            .cornerRadius(14)

                        if rawInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            Picker("Format", selection: $draft.format) {
                                Text("Leather").tag(MatchPreset.leather)
                                Text("Tennis").tag(MatchPreset.tennis)
                                Text("Box").tag(MatchPreset.box)
                            }
                            .pickerStyle(.segmented)
                            statFieldsGrid(draft: $draft)
                        }

                        if let errorMsg {
                            Text(errorMsg).font(.caption).foregroundColor(PitchXTheme.accentRed)
                        }

                        if let preview {
                            VStack(alignment: .leading, spacing: 8) {
                                Text("IMPORT PREVIEW")
                                    .font(.caption2.bold())
                                    .foregroundColor(PitchXTheme.voltGreen)
                                ForEach(preview.records, id: \.id) { r in
                                    Text("\(r.format?.displayName ?? "All"): \(r.matches) Mat, \(r.runsScored) Runs, \(r.wicketsTaken) Wkts")
                                        .font(.caption.bold())
                                        .foregroundColor(PitchXTheme.textPrimary)
                                }
                                if !preview.certificates.isEmpty {
                                    Text("\(preview.certificates.count) milestone certificate(s) detected")
                                        .font(.caption2)
                                        .foregroundColor(PitchXTheme.textSecondary)
                                }
                                Button("Confirm Import") {
                                    Task {
                                        _ = try? await bridge.confirmCricHeroesImport(preview: preview)
                                        onImported()
                                        dismiss()
                                    }
                                }
                                .font(.headline.bold())
                                .foregroundColor(.black)
                                .frame(maxWidth: .infinity)
                                .frame(height: 46)
                                .background(PitchXTheme.voltGreen)
                                .cornerRadius(14)
                            }
                            .padding(14)
                            .background(PitchXTheme.cardElevated)
                            .overlay(RoundedRectangle(cornerRadius: 18).stroke(PitchXTheme.voltGreen, lineWidth: 1))
                            .cornerRadius(18)
                        }

                        Button("Parse & Preview Import") {
                            Task {
                                let manual = rawInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                                    ? draft.toDomain(userId: userId, source: .cricheroesImport)
                                    : nil
                                preview = try? await bridge.previewCricHeroesImport(rawInput: rawInput, manualFallback: manual)
                                errorMsg = preview == nil ? "Could not parse CricHeroes stats" : nil
                            }
                        }
                        .font(.headline.bold())
                        .foregroundColor(preview == nil ? .black : PitchXTheme.textPrimary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 48)
                        .background(preview == nil ? PitchXTheme.voltGreen : PitchXTheme.cardSurface)
                        .overlay(RoundedRectangle(cornerRadius: 16).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                        .cornerRadius(16)
                    }
                    .padding(16)
                }
            }
            .navigationTitle("Import from CricHeroes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
        }
    }
}

@ViewBuilder
private func statFieldsGrid(draft: Binding<StatDraftModel>) -> some View {
    statPairField("Matches", draft.matches, "Innings", draft.innings)
    statPairField("Runs Scored", draft.runs, "High Score", draft.highScore)
    statPairField("50s", draft.fifties, "100s", draft.hundreds)
    statPairField("4s", draft.fours, "6s", draft.sixes)
    statPairField("Wickets", draft.wickets, "Best Bowling", draft.bestBowling)
    statPairField("Economy", draft.economy, "Catches", draft.catches)
}

private func statPairField(_ l1: String, _ b1: Binding<String>, _ l2: String, _ b2: Binding<String>) -> some View {
    HStack(spacing: 10) {
        VStack(alignment: .leading, spacing: 4) {
            Text(l1).font(.caption2).foregroundColor(PitchXTheme.textSecondary)
            TextField(l1, text: b1)
                .padding(10)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(12)
        }
        VStack(alignment: .leading, spacing: 4) {
            Text(l2).font(.caption2).foregroundColor(PitchXTheme.textSecondary)
            TextField(l2, text: b2)
                .padding(10)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(12)
        }
    }
}
