import SwiftUI

@main
struct AppLockApp: App {
    @StateObject private var model = FocusModel()
    @AppStorage("theme") private var theme = "system"
    @Environment(\.scenePhase) private var phase

    private var scheme: ColorScheme? {
        switch theme { case "light": return .light; case "dark": return .dark; default: return nil }
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .preferredColorScheme(scheme)
                .tint(Theme.blue)
                .onChange(of: phase) { p in if p == .active { model.reload() } }
        }
    }
}

struct RootView: View {
    @EnvironmentObject var model: FocusModel
    @State private var tab = 0
    @State private var showSettings = false

    var body: some View {
        TabView(selection: $tab) {
            HomeView(goFocus: { tab = 1 }, goInsights: { tab = 2 }, openSettings: { showSettings = true })
                .tabItem { Label("Home", systemImage: "house.fill") }.tag(0)
            FocusView(onStarted: { tab = 0 })
                .tabItem { Label("Focus", systemImage: "lock.fill") }.tag(1)
            InsightsView()
                .tabItem { Label("Insights", systemImage: "chart.bar.fill") }.tag(2)
        }
        .sheet(isPresented: $showSettings) { SettingsView() }
    }
}
