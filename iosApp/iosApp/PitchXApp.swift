import SwiftUI
import PitchXShared

@main
struct PitchXApp: App {
    init() {
        KoinIosHelper.shared.doInitKoin(supabaseUrl: "", supabaseAnonKey: "")
    }

    var body: some Scene {
        WindowGroup {
            MatchListView()
                .preferredColorScheme(.dark)
        }
    }
}
