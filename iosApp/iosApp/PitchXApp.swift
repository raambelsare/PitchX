import SwiftUI
import PitchXShared

@main
struct PitchXApp: App {
    @StateObject private var themeManager = ThemeManager()
    @State private var selectedTab: PitchXTab = .home

    init() {
        KoinIosHelper.shared.doInitKoin(supabaseUrl: "", supabaseAnonKey: "")
    }

    var body: some Scene {
        WindowGroup {
            ZStack(alignment: .bottom) {
                PitchXTheme.oledBlack.ignoresSafeArea()
                Group {
                    switch selectedTab {
                    case .home:
                        HomeDashboardView(selectedTab: $selectedTab)
                    case .matches:
                        MatchListView()
                    case .tournaments:
                        TournamentListView()
                    case .account:
                        AccountView()
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)

                LinearGradient(
                    colors: [Color.clear, PitchXTheme.oledBlack.opacity(0.92), PitchXTheme.oledBlack],
                    startPoint: .top,
                    endPoint: .bottom
                )
                .frame(height: 120)
                .allowsHitTesting(false)
                .ignoresSafeArea(edges: .bottom)

                FloatingPillNavBar(selectedTab: $selectedTab)
            }
            .environmentObject(themeManager)
            .preferredColorScheme(themeManager.preferredColorScheme)
            .onAppear { themeManager.applyCurrentStyle() }
            .onReceive(NotificationCenter.default.publisher(for: UIApplication.didBecomeActiveNotification)) { _ in
                themeManager.applyCurrentStyle()
            }
            .task { await themeManager.refreshFromBridge() }
        }
    }
}
