import SwiftUI
import PitchXShared

struct TournamentListView: View {
    private let bridge = IosAppBridge()
    @State private var tournaments: [Tournament] = []
    @State private var showCreate = false
    @State private var deleteTarget: Tournament?
    @State private var selectedTournamentId: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.darkBg.ignoresSafeArea()
                if tournaments.isEmpty {
                    emptyState
                } else {
                    List {
                        ForEach(tournaments, id: \.id) { t in
                            tournamentCard(t)
                                .listRowBackground(PitchXTheme.darkBg)
                                .listRowSeparator(.hidden)
                                .swipeActions(edge: .trailing) {
                                    Button("Delete", role: .destructive) { deleteTarget = t }
                                }
                        }
                    }
                    .listStyle(.plain)
                    .scrollContentBackground(.hidden)
                    .refreshable { await reload() }
                }
            }
            .navigationTitle("Tournaments")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button { showCreate = true } label: {
                        Image(systemName: "plus.circle.fill")
                            .foregroundColor(PitchXTheme.neonGreen)
                            .font(.title3)
                    }
                }
            }
            .navigationDestination(item: $selectedTournamentId) { tid in
                TournamentDetailView(tournamentId: tid)
            }
            .sheet(isPresented: $showCreate, onDismiss: { Task { await reload() } }) {
                CreateTournamentView { createdId in
                    showCreate = false
                    selectedTournamentId = createdId
                }
            }
            .alert("Delete Tournament?", isPresented: Binding(get: { deleteTarget != nil }, set: { if !$0 { deleteTarget = nil } })) {
                Button("Delete", role: .destructive) {
                    if let target = deleteTarget {
                        Task {
                            _ = try? await bridge.deleteTournament(tournamentId: target.id)
                            await reload()
                        }
                    }
                }
                Button("Cancel", role: .cancel) { deleteTarget = nil }
            } message: {
                Text("Delete \"\(deleteTarget?.name ?? "")\" and its fixtures?")
            }
            .task { await reload() }
        }
    }

    private var emptyState: some View {
        VStack(spacing: 14) {
            Spacer()
            Image(systemName: "trophy.fill")
                .font(.system(size: 40))
                .foregroundColor(PitchXTheme.neonGreen)
            Text("No tournaments yet")
                .font(.title3.bold())
                .foregroundColor(PitchXTheme.textPrimary)
            Button("Create Tournament") { showCreate = true }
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

    private func tournamentCard(_ t: Tournament) -> some View {
        Button {
            selectedTournamentId = t.id
        } label: {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(t.format.name.replacingOccurrences(of: "_", with: " "))
                        .font(.caption2.bold())
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(PitchXTheme.keypadBg)
                        .foregroundColor(PitchXTheme.neonGreen)
                        .cornerRadius(6)
                    Text(t.preset.displayName)
                        .font(.caption2.bold())
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(PitchXTheme.keypadBg)
                        .foregroundColor(PitchXTheme.textSecondary)
                        .cornerRadius(6)
                    Spacer()
                    Text("\(t.teams.count) teams")
                        .font(.caption)
                        .foregroundColor(PitchXTheme.textSecondary)
                }
                Text(t.name)
                    .font(.headline)
                    .foregroundColor(PitchXTheme.textPrimary)
            }
            .padding()
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(PitchXTheme.cardBg)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(Color(hex: 0x262B33), lineWidth: 1))
            .cornerRadius(16)
        }
    }

    private func reload() async {
        tournaments = (try? await bridge.loadTournaments()) ?? []
    }
}
