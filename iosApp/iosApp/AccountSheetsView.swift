import SwiftUI
import UIKit
import WebKit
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
    @Environment(\.scenePhase) private var scenePhase
    private let bridge = IosAppBridge()
    let userId: String
    let onImported: () -> Void

    @State private var profileUrl = ""
    @State private var step = 1
    @State private var showBrowserSheet = false
    @State private var clipboardDetectedText: String?
    @State private var rawInput = ""
    @State private var draft = StatDraftModel(format: .tennis)
    @State private var preview: CricHeroesImportPreview?
    @State private var statusMsg: String?
    @State private var statusIsOk = false

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        stepPillsBar
                        if clipboardDetectedText != nil { clipboardBanner }
                        if step < 3 { linkStepSection } else { reviewStepSection }
                    }
                    .padding(16)
                }
            }
            .navigationTitle("Import from CricHeroes")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
            .onAppear { checkClipboard() }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { checkClipboard() }
            }
            .sheet(isPresented: $showBrowserSheet) {
                CricHeroesWebViewSheet(urlString: profileUrl) { extracted in
                    showBrowserSheet = false
                    applyExtractedText(extracted, successText: "Extracted stats from CricHeroes. Review and save.")
                }
            }
        }
    }

    private var stepPillsBar: some View {
        HStack(spacing: 6) {
            ForEach([(1, "1. Paste Link"), (2, "2. Extract"), (3, "3. Review")], id: \.0) { num, label in
                let active = step == num
                Button {
                    if num != 2 { step = num; statusMsg = nil }
                } label: {
                    Text(label)
                        .font(.caption2.bold())
                        .foregroundColor(active ? .black : PitchXTheme.textSecondary)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                        .background(active ? PitchXTheme.voltGreen : PitchXTheme.cardElevated)
                        .cornerRadius(10)
                }
            }
        }
    }

    private var clipboardBanner: some View {
        Button {
            if let clip = clipboardDetectedText {
                clipboardDetectedText = nil
                applyExtractedText(clip, successText: "Auto-filled stats from clipboard. Review and save.")
            }
        } label: {
            Text("Stats detected on clipboard — Tap to Auto-Fill")
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.voltGreen)
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.voltGreen, lineWidth: 1))
                .cornerRadius(14)
        }
    }

    private var linkStepSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("Paste your CricHeroes profile URL to extract career stats automatically.")
                .font(.caption)
                .foregroundColor(PitchXTheme.textSecondary)

            TextField("https://cricheroes.com/player-profile/...", text: $profileUrl)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()
                .padding(12)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(14)

            HStack(spacing: 8) {
                Button("Paste Link") {
                    if let clip = UIPasteboard.general.string?.trimmingCharacters(in: .whitespacesAndNewlines), !clip.isEmpty {
                        profileUrl = clip
                        statusMsg = nil
                    }
                }
                .font(.subheadline.bold())
                .foregroundColor(PitchXTheme.textPrimary)
                .padding(.horizontal, 14)
                .frame(height: 48)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(14)

                Button("Open & Extract Stats") {
                    let clean = profileUrl.trimmingCharacters(in: .whitespacesAndNewlines)
                    if bridge.isValidCricHeroesUrl(url: clean) {
                        profileUrl = clean
                        statusMsg = nil
                        step = 2
                        showBrowserSheet = true
                    } else {
                        statusIsOk = false
                        statusMsg = "Enter a valid cricheroes.com or cricheroes.in profile link"
                    }
                }
                .font(.subheadline.bold())
                .foregroundColor(.black)
                .frame(maxWidth: .infinity)
                .frame(height: 48)
                .background(PitchXTheme.voltGreen)
                .cornerRadius(14)
            }

            if let statusMsg {
                Text(statusMsg).font(.caption).foregroundColor(statusIsOk ? PitchXTheme.voltGreen : PitchXTheme.accentRed)
            }

            Button("Or enter / paste JSON & CSV manually →") {
                statusMsg = nil
                step = 3
            }
            .font(.caption)
            .foregroundColor(PitchXTheme.textSecondary)
            .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    private var reviewStepSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Picker("Format", selection: $draft.format) {
                Text("Leather").tag(MatchPreset.leather)
                Text("Tennis").tag(MatchPreset.tennis)
                Text("Box").tag(MatchPreset.box)
            }
            .pickerStyle(.segmented)

            TextEditor(text: $rawInput)
                .frame(minHeight: 72)
                .padding(8)
                .scrollContentBackground(.hidden)
                .background(PitchXTheme.cardElevated)
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(14)

            if !rawInput.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                Button("Re-Parse Text & Detect Milestones") {
                    applyExtractedText(rawInput, successText: "Parsed stats & detected milestones.")
                }
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.textPrimary)
                .frame(maxWidth: .infinity)
                .frame(height: 38)
                .background(PitchXTheme.cardSurface)
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(12)
            }

            statFieldsGrid(draft: $draft)

            if let statusMsg {
                Text(statusMsg).font(.caption).foregroundColor(statusIsOk ? PitchXTheme.voltGreen : PitchXTheme.accentRed)
            }

            if let preview {
                previewCardView(preview)
            }

            Button("Save Imported Stats") {
                Task {
                    let rec = draft.toDomain(userId: userId, source: .cricheroesImport)
                    if let confirmedPreview = try? await bridge.previewCricHeroesImport(rawInput: nil, manualFallback: rec) {
                        _ = try? await bridge.confirmCricHeroesImport(preview: confirmedPreview)
                        onImported()
                        dismiss()
                    } else {
                        statusIsOk = false
                        statusMsg = "Could not save imported stats"
                    }
                }
            }
            .font(.headline.bold())
            .foregroundColor(.black)
            .frame(maxWidth: .infinity)
            .frame(height: 50)
            .background(PitchXTheme.voltGreen)
            .cornerRadius(16)
        }
    }

    private func previewCardView(_ preview: CricHeroesImportPreview) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("DETECTED STATS & MILESTONES")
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
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardElevated)
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(PitchXTheme.voltGreen, lineWidth: 1))
        .cornerRadius(18)
    }

    private func checkClipboard() {
        guard let clip = UIPasteboard.general.string?.trimmingCharacters(in: .whitespacesAndNewlines), !clip.isEmpty else {
            clipboardDetectedText = nil
            return
        }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        clipboardDetectedText = bridge.parseCricHeroesRawText(userId: userId, rawText: clip, nowEpochMs: nowMs) != nil ? clip : nil
    }

    private func applyExtractedText(_ raw: String, successText: String) {
        rawInput = raw
        step = 3
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        if let parsed = bridge.parseCricHeroesRawText(userId: userId, rawText: raw, nowEpochMs: nowMs) {
            preview = parsed
            if let first = parsed.records.first {
                draft = StatDraftModel.fromRecord(first, format: first.format ?? .tennis)
            }
            statusIsOk = true
            statusMsg = successText
        } else {
            preview = nil
            statusIsOk = false
            statusMsg = "Could not detect stats cleanly — edit fields or paste JSON/CSV."
        }
    }
}

private struct CricHeroesWebViewSheet: View {
    @Environment(\.dismiss) private var dismiss
    let urlString: String
    let onExtracted: (String) -> Void

    @State private var isLoading = true
    @State private var detectedText = ""
    @State private var webViewRef: WKWebView?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                VStack(spacing: 0) {
                    if isLoading {
                        ProgressView()
                            .tint(PitchXTheme.voltGreen)
                            .padding(.vertical, 8)
                    }
                    CricHeroesWKWebView(
                        urlString: urlString,
                        isLoading: $isLoading,
                        detectedText: $detectedText,
                        webViewRef: $webViewRef
                    )
                }
            }
            .navigationTitle(detectedText.isEmpty ? "CricHeroes Profile" : "Stats Ready")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Close") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Copy Stats & Return") {
                        guard let webView = webViewRef else {
                            onExtracted(detectedText)
                            return
                        }
                        webView.evaluateJavaScript("document.body ? document.body.innerText : ''") { res, _ in
                            let raw = (res as? String) ?? detectedText
                            DispatchQueue.main.async { onExtracted(raw.isEmpty ? detectedText : raw) }
                        }
                    }
                    .foregroundColor(PitchXTheme.voltGreen)
                    .bold()
                }
            }
        }
    }
}

private struct CricHeroesWKWebView: UIViewRepresentable {
    let urlString: String
    @Binding var isLoading: Bool
    @Binding var detectedText: String
    @Binding var webViewRef: WKWebView?

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> WKWebView {
        let webView = WKWebView()
        webView.navigationDelegate = context.coordinator
        webView.backgroundColor = .black
        DispatchQueue.main.async { webViewRef = webView }
        if let url = URL(string: urlString) {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    final class Coordinator: NSObject, WKNavigationDelegate {
        private let parent: CricHeroesWKWebView
        init(_ parent: CricHeroesWKWebView) { self.parent = parent }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
            DispatchQueue.main.async { self.parent.isLoading = true }
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            DispatchQueue.main.async { self.parent.isLoading = false }
            webView.evaluateJavaScript("document.body ? document.body.innerText : ''") { result, _ in
                if let text = result as? String, !text.isEmpty {
                    DispatchQueue.main.async { self.parent.detectedText = text }
                }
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
