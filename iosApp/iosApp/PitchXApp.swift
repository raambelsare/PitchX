import SwiftUI
import PitchXShared

@main
struct PitchXApp: App {
    init() {
        KoinIosHelper.shared.doInitKoin(supabaseUrl: "", supabaseAnonKey: "")
    }

    var body: some Scene {
        WindowGroup {
            TabView {
                HomeDashboardView()
                    .tabItem {
                        Label("Home", systemImage: "house.fill")
                    }
                MatchListView()
                    .tabItem {
                        Label("Matches", systemImage: "sportscourt.fill")
                    }
                TournamentListView()
                    .tabItem {
                        Label("Tournaments", systemImage: "trophy.fill")
                    }
                AuthView()
                    .tabItem {
                        Label("Account", systemImage: "person.crop.circle.fill")
                    }
            }
            .tint(PitchXTheme.neonGreen)
            .preferredColorScheme(.dark)
        }
    }
}
