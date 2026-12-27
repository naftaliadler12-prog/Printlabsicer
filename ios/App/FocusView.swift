import SwiftUI
import FamilyControls
import ManagedSettings

struct FocusView: View {
    @EnvironmentObject var model: FocusModel
    @AppStorage("anthropicKey") private var apiKey = ""
    @State private var showPicker = false
    @State private var showCustom = false
    @State private var aiText = ""
    @State private var aiLoading = false
    @State private var plan: Plan?
    var onStarted: () -> Void

    private let suggestions = ["Study 45 minutes", "Sleep 2 hours", "No social media until 5 PM", "Homework 1 hour"]

    var body: some View {
        NavigationStack {
            ZStack(alignment: .bottom) {
                ScrollView {
                    VStack(alignment: .leading, spacing: 22) {
                        if model.active != nil {
                            Text("A focus session is running. Check the countdown on Home.").card()
                        } else {
                            if !model.authorized { authCard }
                            assistantCard
                            durationSection
                            appsSection
                            if let e = model.error { Text(e).font(.footnote).foregroundStyle(.red) }
                        }
                        Spacer(minLength: 120)
                    }
                    .padding(20)
                }
                if model.active == nil { startBar }
            }
            .background(Theme.background.ignoresSafeArea())
            .navigationTitle("Focus")
            .familyActivityPicker(isPresented: $showPicker, selection: $model.selection)
        }
    }

    // MARK: sections

    private var authCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label("Allow Screen Time access", systemImage: "hourglass").font(.headline)
            Text("Apple requires your permission before an app can lock other apps. You can revoke it any time in Settings → Screen Time.")
                .font(.subheadline)
            Button("Allow access") { Task { await model.requestAuthorization() } }.buttonStyle(.borderedProminent)
        }.card()
    }

    private var assistantCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Label("Tell AppLock what you want to do", systemImage: "sparkles").font(.headline)
            TextField("e.g. I want to study for 45 minutes", text: $aiText, axis: .vertical)
                .lineLimit(1...3).padding(12)
                .background(Theme.background, in: RoundedRectangle(cornerRadius: 16))
                .submitLabel(.send).onSubmit(ask)
            Text("Tip: tap the microphone on the keyboard to speak.").font(.caption).foregroundStyle(.secondary)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack { ForEach(suggestions, id: \.self) { s in
                    Button(s) { aiText = "I want to " + s.lowercased() + "." }.buttonStyle(.bordered).controlSize(.small)
                } }
            }
            Button(action: ask) {
                Group { if aiLoading { ProgressView() } else { Text("Suggest a plan").fontWeight(.semibold) } }
                    .frame(maxWidth: .infinity).padding(.vertical, 6)
            }
            .buttonStyle(.borderedProminent)
            .disabled(aiText.trimmingCharacters(in: .whitespaces).isEmpty || aiLoading)

            if let p = plan {
                Divider()
                VStack(alignment: .leading, spacing: 8) {
                    Text("Suggested plan · \(p.source)").font(.caption).foregroundStyle(.secondary)
                    Text(p.reason)
                    if let n = p.note { Text(n).font(.footnote).foregroundStyle(.secondary) }
                    Text("iOS doesn't let apps see which apps you have, so pick these categories in the next step:")
                        .font(.footnote).foregroundStyle(.secondary)
                    Text(p.categories.joined(separator: " · ")).fontWeight(.semibold).foregroundStyle(Theme.blue)
                    HStack {
                        Button("Approve: \(formatMinutes(p.minutes)) & choose apps") {
                            model.minutes = p.minutes; model.goal = String(aiText.prefix(60)); plan = nil; showPicker = true
                        }.buttonStyle(.borderedProminent)
                        Button("Dismiss") { plan = nil }.buttonStyle(.bordered)
                    }
                }
            }
        }.card()
    }

    private func ask() {
        let text = aiText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty, !aiLoading else { return }
        aiLoading = true
        Task {
            let p = await Planner.recommend(text, apiKey: apiKey)
            plan = p; aiLoading = false
        }
    }

    private var durationSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("How long?").font(.headline)
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 96), spacing: 8)], spacing: 8) {
                ForEach(FocusModel.presets, id: \.self) { m in
                    let tooShort = m < FocusModel.minMinutes
                    Button { model.minutes = m; showCustom = false } label: {
                        Text(formatMinutes(m)).fontWeight(.semibold).frame(maxWidth: .infinity).padding(.vertical, 10)
                    }
                    .buttonStyle(.bordered)
                    .tint(model.minutes == m && !showCustom ? Theme.blue : .gray)
                    .opacity(tooShort ? 0.35 : 1).disabled(tooShort)
                }
                Button { showCustom = true } label: {
                    Text("Custom").fontWeight(.semibold).frame(maxWidth: .infinity).padding(.vertical, 10)
                }
                .buttonStyle(.bordered).tint(showCustom ? Theme.blue : .gray)
            }
            Text("iOS can only schedule locks of 15 minutes or longer, so 5 minutes isn't available on iPhone.")
                .font(.caption).foregroundStyle(.secondary)
            if showCustom {
                Stepper("Custom: \(formatMinutes(model.minutes))", value: $model.minutes, in: FocusModel.minMinutes...1440, step: 5)
                    .card()
            }
        }
    }

    private var appsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Choose apps").font(.headline)
                Spacer()
                Button(model.hasSelection ? "Change" : "Select") { showPicker = true }.fontWeight(.semibold)
            }
            if model.hasSelection {
                VStack(alignment: .leading, spacing: 8) {
                    ForEach(Array(model.selection.applicationTokens), id: \.self) { Label($0).labelStyle(.titleAndIcon) }
                    ForEach(Array(model.selection.categoryTokens), id: \.self) { Label($0).labelStyle(.titleAndIcon) }
                    ForEach(Array(model.selection.webDomainTokens), id: \.self) { Label($0).labelStyle(.titleAndIcon) }
                }.card()
            } else {
                Button { showPicker = true } label: {
                    Label("Select apps, categories or websites", systemImage: "plus.circle.fill")
                        .frame(maxWidth: .infinity).padding(.vertical, 18)
                }.buttonStyle(.bordered)
            }
            Text("Apple shows the real list of your installed apps (with icons) in its own picker. You can tick many at once, or whole categories.")
                .font(.caption).foregroundStyle(.secondary)
        }
    }

    private var startBar: some View {
        VStack(spacing: 8) {
            Text(model.hasSelection ? "\(model.selection.applicationTokens.count + model.selection.categoryTokens.count) selected · \(formatMinutes(model.minutes))" : "Nothing selected")
                .font(.footnote).foregroundStyle(.secondary)
            Button {
                model.startLock()
                if model.active != nil { onStarted() }
            } label: {
                Text(!model.hasSelection ? "SELECT APPS TO LOCK" : !model.authorized ? "ALLOW ACCESS FIRST" : "START LOCK")
                    .font(.headline.weight(.heavy)).tracking(1.2)
                    .frame(maxWidth: .infinity).padding(.vertical, 18)
                    .foregroundStyle(.white)
                    .background(model.hasSelection && model.authorized ? Theme.blue : Color.gray.opacity(0.5), in: Capsule())
            }
            .disabled(!model.hasSelection || !model.authorized)
        }
        .padding(.horizontal, 20).padding(.vertical, 14)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 28, style: .continuous))
        .padding(.horizontal, 8)
    }
}
