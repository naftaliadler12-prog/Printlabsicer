import SwiftUI

struct InsightsView: View {
    @EnvironmentObject var model: FocusModel

    private var week: [(String, TimeInterval)] {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        return (0..<7).reversed().map { back in
            let start = cal.date(byAdding: .day, value: -back, to: today)!
            let end = cal.date(byAdding: .day, value: 1, to: start)!
            let total = model.history.filter { $0.startedAt >= start && $0.startedAt < end }.reduce(0) { $0 + $1.focusedSeconds }
            return (start.formatted(.dateTime.weekday(.abbreviated)), total)
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    HStack(spacing: 12) {
                        tile("Total focus time", formatDuration(model.totalFocus))
                        tile("Sessions", "\(model.history.count)")
                        tile("Finished", "\(model.history.filter { $0.completed }.count)")
                    }
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Last 7 days").font(.headline)
                        let maxV = max(week.map { $0.1 }.max() ?? 0, 60)
                        HStack(alignment: .bottom, spacing: 10) {
                            ForEach(Array(week.enumerated()), id: \.offset) { _, d in
                                VStack(spacing: 6) {
                                    RoundedRectangle(cornerRadius: 8)
                                        .fill(d.1 > 0 ? Theme.blue : Color.gray.opacity(0.25))
                                        .frame(height: max(4, 90 * CGFloat(d.1 / maxV)))
                                    Text(d.0).font(.caption2).foregroundStyle(.secondary)
                                }.frame(maxWidth: .infinity)
                            }
                        }
                        .frame(height: 120, alignment: .bottom)
                        .animation(.easeOut(duration: 0.5), value: model.history.count)
                    }.card()
                    Text("All sessions").font(.headline)
                    if model.history.isEmpty {
                        Text("No sessions yet. Your first one will appear here.").foregroundStyle(.secondary)
                    } else {
                        ForEach(model.history) { SessionRow(session: $0) }
                    }
                }.padding(20)
            }
            .background(Theme.background.ignoresSafeArea())
            .navigationTitle("Insights")
        }
    }

    private func tile(_ t: String, _ v: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(v).font(.title3.bold()).lineLimit(1).minimumScaleFactor(0.7)
            Text(t).font(.caption).foregroundStyle(.secondary)
        }.card()
    }
}

struct SettingsView: View {
    @EnvironmentObject var model: FocusModel
    @AppStorage("theme") private var theme = "system"
    @AppStorage("anthropicKey") private var apiKey = ""
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                Section("Appearance") {
                    Picker("Theme", selection: $theme) {
                        Text("System").tag("system"); Text("Light").tag("light"); Text("Dark").tag("dark")
                    }.pickerStyle(.segmented)
                }
                Section("Permissions") {
                    HStack {
                        VStack(alignment: .leading) {
                            Text("Screen Time access")
                            Text(model.authorized ? "On: locks are enforced by iOS." : "Off: apps can NOT be locked until this is on.")
                                .font(.caption).foregroundStyle(model.authorized ? Theme.blue : .red)
                        }
                        Spacer()
                        if !model.authorized { Button("Allow") { Task { await model.requestAuthorization() } } }
                    }
                }
                Section {
                    SecureField("Anthropic API key", text: $apiKey)
                } header: { Text("AI planner (optional)") } footer: {
                    Text("Plans work offline by default. If you add your own Anthropic API key, your request text is sent to Anthropic's API to make the plan. App names are never read or sent.")
                }
                Section("Emergency access") {
                    Text("AppLock never locks the Phone app, and Emergency SOS (side button) and the lock-screen Emergency call always work, because Screen Time shields can't block them.")
                        .font(.footnote)
                }
            }
            .navigationTitle("Settings")
            .toolbar { ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } } }
        }
    }
}
