import SwiftUI
import PitchXShared

enum HomeTopTab: String, CaseIterable {
    case dashboard = "Dashboard"
    case feed = "Feed"
}

struct HomeDashboardView: View {
    @Binding var selectedTab: PitchXTab
    private let bridge = IosAppBridge()

    @State private var topTab: HomeTopTab = .dashboard
    @State private var dashboard: DashboardUiModel?
    @State private var authStatus: IosAuthStatus?
    @State private var feedBundle: IosFeedBundle?
    @State private var showSetup = false
    @State private var setupPreset: MatchPreset = .box
    @State private var showCreateTournament = false
    @State private var showFindPlayers = false
    @State private var showWatchAlert = false
    @State private var selectedScoringMatchId: String?
    @State private var selectedScorecardMatchId: String?
    @State private var selectedTournamentId: String?
    @State private var selectedPublicUserId: String?

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 14) {
                        headerRow
                        topToggleBar
                        if topTab == .dashboard {
                            dashboardContent
                        } else {
                            feedContent
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 104)
                }
                .safeAreaInset(edge: .bottom) { Color.clear.frame(height: 24) }
                .refreshable { await reload() }
            }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(item: $selectedScoringMatchId) { matchId in
                ScoringView(matchId: matchId)
            }
            .navigationDestination(item: $selectedScorecardMatchId) { matchId in
                ScorecardView(matchId: matchId)
            }
            .navigationDestination(item: $selectedTournamentId) { tid in
                TournamentDetailView(tournamentId: tid)
            }
            .navigationDestination(item: $selectedPublicUserId) { uid in
                PublicUserProfileView(userId: uid)
            }
            .sheet(isPresented: $showSetup, onDismiss: { Task { await reload() } }) {
                MatchSetupView(initialPreset: setupPreset) { createdId in
                    showSetup = false
                    selectedScoringMatchId = createdId
                }
            }
            .sheet(isPresented: $showCreateTournament, onDismiss: { Task { await reload() } }) {
                CreateTournamentView { createdId in
                    showCreateTournament = false
                    selectedTournamentId = createdId
                }
            }
            .sheet(isPresented: $showFindPlayers, onDismiss: { Task { await reloadFeed() } }) {
                FindPlayersSheetView(
                    followingIds: feedBundle?.followingIds ?? [],
                    onSelectUser: { uid in
                        showFindPlayers = false
                        selectedPublicUserId = uid
                    }
                )
            }
            .alert("Watch Live Match", isPresented: $showWatchAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Sign in with Supabase configured in Account to pull live public matches.")
            }
            .task { await reload() }
        }
    }

    private var headerRow: some View {
        ZStack(alignment: .center) {
            HStack(alignment: .center) {
                HStack(spacing: 6) {
                    Image(systemName: "arrow.triangle.2.circlepath")
                        .font(.system(size: 12, weight: .bold))
                    Text(authStatus?.isConfigured == true ? "Synced" : "Offline")
                        .font(.caption2.bold())
                }
                .foregroundColor(PitchXTheme.voltGreen)
                .padding(.horizontal, 10)
                .padding(.vertical, 7)
                .background(PitchXTheme.cardSurface)
                .overlay(Capsule().stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .clipShape(Capsule())

                Spacer()

                Button {
                    selectedTab = .account
                } label: {
                    ZStack {
                        Circle()
                            .fill(PitchXTheme.cardSurface)
                            .frame(width: 40, height: 40)
                            .overlay(Circle().stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                        Image(systemName: "person.fill")
                            .font(.system(size: 17, weight: .semibold))
                            .foregroundColor(authStatus?.isSignedIn == true ? PitchXTheme.voltGreen : PitchXTheme.textPrimary)
                    }
                }
            }

            HStack(spacing: 8) {
                Image("PitchXLogo")
                    .resizable()
                    .scaledToFit()
                    .frame(width: 28, height: 28)
                    .clipShape(RoundedRectangle(cornerRadius: 8))
                    .overlay(RoundedRectangle(cornerRadius: 8).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                Text("PitchX")
                    .font(.system(size: 22, weight: .heavy))
                    .foregroundColor(PitchXTheme.textPrimary)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 44)
    }

    private var topToggleBar: some View {
        HStack {
            Spacer()
            HStack(spacing: 4) {
                ForEach(HomeTopTab.allCases, id: \.self) { tab in
                    let selected = topTab == tab
                    Button {
                        topTab = tab
                        if tab == .feed { Task { await reloadFeed() } }
                    } label: {
                        Text(tab.rawValue)
                            .font(.caption.bold())
                            .foregroundColor(selected ? .black : PitchXTheme.textSecondary)
                            .padding(.horizontal, 20)
                            .padding(.vertical, 8)
                            .background(selected ? PitchXTheme.voltGreen : Color.clear)
                            .cornerRadius(20)
                    }
                }
            }
            .padding(4)
            .background(PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(24)
            Spacer()
        }
    }

    @ViewBuilder
    private var dashboardContent: some View {
        if let dash = dashboard {
            heroCardSlot(dash.liveMatches.first)
            statsBentoGrid(dash.quickStats)
            quickStartSection
            if !dash.activeTournaments.isEmpty {
                activeTournamentsSection(dash.activeTournaments)
            }
            if !dash.recentCompletedMatches.isEmpty {
                recentResultsSection(dash.recentCompletedMatches)
            }
        } else {
            heroCardSlot(nil)
            ProgressView().tint(PitchXTheme.voltGreen)
                .frame(maxWidth: .infinity, minHeight: 100)
        }
    }

    private var feedContent: some View {
        VStack(spacing: 14) {
            Button { showFindPlayers = true } label: {
                HStack(spacing: 10) {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(PitchXTheme.voltGreen)
                    Text("Find & Follow Players")
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(PitchXTheme.textPrimary)
                    Spacer()
                    Text("\(feedBundle?.followingIds.count ?? 0) following")
                        .font(.caption.bold())
                        .foregroundColor(PitchXTheme.voltGreen)
                }
                .padding(14)
                .background(PitchXTheme.cardSurface)
                .overlay(RoundedRectangle(cornerRadius: 20).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(20)
            }

            let items = feedBundle?.items ?? []
            let followingEmpty = (feedBundle?.followingIds.isEmpty ?? true)
            if items.isEmpty || followingEmpty {
                VStack(spacing: 12) {
                    Image(systemName: "person.2.fill")
                        .font(.system(size: 36))
                        .foregroundColor(PitchXTheme.voltGreen)
                    Text("Follow teammates to see their matches, stats & scorecards here")
                        .font(.subheadline)
                        .multilineTextAlignment(.center)
                        .foregroundColor(PitchXTheme.textSecondary)
                    Button("Find Players") { showFindPlayers = true }
                        .font(.subheadline.bold())
                        .foregroundColor(.black)
                        .frame(height: 46)
                        .padding(.horizontal, 24)
                        .background(PitchXTheme.voltGreen)
                        .cornerRadius(16)
                }
                .padding(24)
                .frame(maxWidth: .infinity)
                .background(PitchXTheme.cardSurface)
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                .cornerRadius(24)
            } else {
                ForEach(items, id: \.matchId) { item in
                    feedMatchCard(item)
                }
            }
        }
    }

    private func feedMatchCard(_ item: FeedMatchItem) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(item.format.name)
                    .font(.caption2.bold())
                    .foregroundColor(PitchXTheme.voltGreen)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(PitchXTheme.cardElevated)
                    .cornerRadius(8)
                Spacer()
                Text("MATCH FEED")
                    .font(.caption2.bold())
                    .foregroundColor(PitchXTheme.textSecondary)
            }
            Text(item.title)
                .font(.headline.bold())
                .foregroundColor(PitchXTheme.textPrimary)
            if !item.teamAScore.isEmpty || !item.teamBScore.isEmpty {
                Text("\(item.teamAScore) • \(item.teamBScore)")
                    .font(.caption)
                    .foregroundColor(PitchXTheme.textSecondary)
            }
            Text(item.resultSummary)
                .font(.caption.bold())
                .foregroundColor(PitchXTheme.voltGreen)
            if !item.participants.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(item.participants, id: \.playerId) { p in
                            if let uid = p.linkedUserId {
                                Button {
                                    selectedPublicUserId = uid
                                } label: {
                                    participantChipLabel(p, isLinked: true)
                                }
                            } else {
                                participantChipLabel(p, isLinked: false)
                            }
                        }
                    }
                }
            }
            Button {
                selectedScorecardMatchId = item.matchId
            } label: {
                Text("View Scorecard")
                    .font(.caption.bold())
                    .foregroundColor(PitchXTheme.voltGreen)
                    .frame(maxWidth: .infinity)
                    .frame(height: 42)
                    .background(PitchXTheme.cardElevated)
                    .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                    .cornerRadius(14)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(PitchXTheme.cardSurface)
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
        .cornerRadius(24)
    }

    private func participantChipLabel(_ p: LinkedParticipant, isLinked: Bool) -> some View {
        Text("\(p.playerName) (\(p.runsScored)r, \(p.wicketsTaken)w)")
            .font(.caption2.weight(isLinked ? .semibold : .regular))
            .foregroundColor(isLinked ? PitchXTheme.textPrimary : PitchXTheme.textSecondary)
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(isLinked ? PitchXTheme.cardElevated : PitchXTheme.cardSurface)
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(isLinked ? PitchXTheme.voltGreen.opacity(0.5) : PitchXTheme.hairlineBorder, lineWidth: 1))
            .cornerRadius(12)
    }

    private func heroCardSlot(_ live: MatchSummary?) -> some View {
        if let live {
            let score = "\(live.battingTeamName ?? "") \(live.currentRuns ?? 0)/\(live.wicketsFallen ?? 0) (\(live.oversFormatted ?? "0.0"))"
            return BentoHeroCard(eyebrow: "LIVE • \(live.title)", heroTitle: "Resume: \(score)", iconName: "sportscourt.fill") {
                selectedScoringMatchId = live.matchId
            }
        } else {
            return BentoHeroCard(eyebrow: "PitchX Live Scorer", heroTitle: "Start Match", iconName: "sportscourt.fill") {
                setupPreset = .box
                showSetup = true
            }
        }
    }

    private func statsBentoGrid(_ stats: DashboardStats) -> some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                BentoStatTile(titleLine1: "Matches", titleLine2: "Scored", value: "\(stats.totalMatches)", iconName: "sportscourt.fill", sparkline: .bars) {
                    selectedTab = .matches
                }
                BentoStatTile(titleLine1: "Active", titleLine2: "Tournaments", value: "\(stats.tournamentCount)", iconName: "trophy.fill", sparkline: .wave) {
                    selectedTab = .tournaments
                }
            }
            HStack(spacing: 12) {
                BentoStatTile(titleLine1: "Players", titleLine2: "Tracked", value: "\(stats.totalPlayers)", iconName: "person.2.fill", sparkline: .dots) {
                    selectedTab = .matches
                }
                BentoStatTile(titleLine1: "Watch", titleLine2: "Live Cloud", value: "\(stats.liveCount)", iconName: "eye.fill", sparkline: .pulse) {
                    showWatchAlert = true
                }
            }
        }
    }

    private var quickStartSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("QUICK START")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            BentoWideActionRow(title: "Leather Ball", subtitle: "20 Overs • Official ICC Rules & Free Hit", iconName: "sportscourt.fill") {
                setupPreset = .leather
                showSetup = true
            }
            BentoWideActionRow(title: "Tennis Ball", subtitle: "10 Overs • Turf & Gully Cricket", iconName: "play.fill") {
                setupPreset = .tennis
                showSetup = true
            }
            BentoWideActionRow(title: "Box Cricket", subtitle: "6 Overs • 5 Balls/Over • Last Man Standing", iconName: "play.fill") {
                setupPreset = .box
                showSetup = true
            }
            BentoWideActionRow(title: "New Tournament", subtitle: "Create Round-Robin or Knockout League", iconName: "trophy.fill", accentVolt: true) {
                showCreateTournament = true
            }
        }
    }

    private func activeTournamentsSection(_ tournaments: [Tournament]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("ACTIVE TOURNAMENTS")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(tournaments, id: \.id) { t in
                BentoWideActionRow(title: t.name, subtitle: "\(t.format.name.replacingOccurrences(of: "_", with: " ")) • \(t.teams.count) teams", iconName: "trophy.fill") {
                    selectedTournamentId = t.id
                }
            }
        }
    }

    private func recentResultsSection(_ matches: [MatchSummary]) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("RECENT RESULTS")
                .font(.caption2.bold())
                .foregroundColor(PitchXTheme.textSecondary)
            ForEach(matches, id: \.matchId) { m in
                BentoWideActionRow(title: m.title, subtitle: "\(m.maxOvers) Overs • Completed", iconName: "sportscourt.fill") {
                    selectedScorecardMatchId = m.matchId
                }
            }
        }
    }

    private func reload() async {
        dashboard = try? await bridge.loadDashboard()
        authStatus = try? await bridge.getAuthStatus()
        if topTab == .feed { await reloadFeed() }
    }

    private func reloadFeed() async {
        feedBundle = try? await bridge.loadSocialFeed()
    }
}

struct FindPlayersSheetView: View {
    @Environment(\.dismiss) private var dismiss
    private let bridge = IosAppBridge()
    @State var followingIds: Set<String>
    let onSelectUser: (String) -> Void
    @State private var query = ""
    @State private var results: [UserProfile] = []

    var body: some View {
        NavigationStack {
            ZStack {
                PitchXTheme.oledBlack.ignoresSafeArea()
                VStack(spacing: 12) {
                    TextField("Search PitchX username", text: $query)
                        .padding(12)
                        .background(PitchXTheme.cardElevated)
                        .overlay(RoundedRectangle(cornerRadius: 14).stroke(PitchXTheme.hairlineBorder, lineWidth: 1))
                        .cornerRadius(14)
                        .onChange(of: query) { _, _ in
                            Task { await runSearch() }
                        }

                    if results.isEmpty {
                        Text("No matching public PitchX profiles yet.")
                            .font(.subheadline)
                            .foregroundColor(PitchXTheme.textSecondary)
                            .padding(.top, 24)
                        Spacer()
                    } else {
                        List(results, id: \.userId) { user in
                            let following = followingIds.contains(user.userId)
                            HStack {
                                Button {
                                    onSelectUser(user.userId)
                                } label: {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(user.displayName).font(.subheadline.bold()).foregroundColor(PitchXTheme.textPrimary)
                                        Text("@\(user.username)").font(.caption).foregroundColor(PitchXTheme.textSecondary)
                                    }
                                }
                                Spacer()
                                Button(following ? "Following" : "Follow") {
                                    Task {
                                        if let isNow = try? await bridge.toggleFollow(targetUserId: user.userId) {
                                            if isNow.boolValue { followingIds.insert(user.userId) }
                                            else { followingIds.remove(user.userId) }
                                        }
                                    }
                                }
                                .font(.caption.bold())
                                .foregroundColor(following ? PitchXTheme.textPrimary : .black)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(following ? PitchXTheme.cardSurface : PitchXTheme.voltGreen)
                                .cornerRadius(12)
                            }
                            .listRowBackground(PitchXTheme.cardSurface)
                        }
                        .listStyle(.plain)
                        .scrollContentBackground(.hidden)
                    }
                }
                .padding(16)
            }
            .navigationTitle("Find & Follow Players")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Done") { dismiss() } }
            }
            .task { await runSearch() }
        }
    }

    private func runSearch() async {
        results = (try? await bridge.searchUsers(query: query)) ?? []
    }
}
