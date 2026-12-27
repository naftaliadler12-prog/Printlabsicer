import SwiftUI
import FamilyControls
import ManagedSettings

struct HomeView: View {
    @EnvironmentObject var model: FocusModel
    @State private var confirmStop = false
    var goFocus: () -> Void
    var goInsights: () -> Void
    var openSettings: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    if !model.authorized { permissionBanner }
                    Group {
                        if let a = model.active { activeHero(a) } else { idleHero }
                    }
                    .transition(.opacity.combined(with: .move(edge: .bottom)))

                    HStack(spacing: 12) {
                        stat("Total focus", formatDuration(model.totalFocus))
                        stat("Today", formatDuration(model.todayFocus))
                        stat("Sessions", "\(model.history.count)")
                    }

                    if model.active != nil { lockedSection }

                    VStack(alignment: .leading, spacing: 6) {
                        Text("Available").font(.headline)
                        Text("Every app you didn't select stays usable. Emergency calls and the Phone app are never locked.")
                            .font(.footnote).foregroundStyle(.secondary)
                    }

                    HStack { Text("Previous sessions").font(.headline); Spacer()
                        Button("See all", action: goInsights).font(.subheadline) }
                    if model.history.isEmpty {
                        Text("Your finished focus sessions will show up here.").foregroundStyle(.secondary)
                    } else {
                        ForEach(model.history.prefix(3)) { SessionRow(session: $0) }
                    }
                }
                .padding(20)
                .animation(.spring(response: 0.5, dampingFraction: 0.85), value: model.active?.id)
            }
            .background(Theme.background.ignoresSafeArea())
            .navigationTitle("Take control")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(action: openSettings) { Image(systemName: "gearshape") }
                }
            }
            .confirmationDialog("End this session?", isPresented: $confirmStop, titleVisibility: .visible) {
                Button("End session", role: .destructive) { model.stopLock() }
                Button("Keep focusing", role: .cancel) {}
            } message: { Text("Your apps will unlock right away.") }
        }
    }

    private var permissionBanner: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label("Locking isn't enabled yet", systemImage: "exclamationmark.triangle.fill").font(.headline)
            Text("iOS needs your permission (Screen Time) before AppLock can lock apps. Nothing is locked until you allow it.")
                .font(.subheadline)
            Button("Allow Screen Time access") { Task { await model.requestAuthorization() } }
                .buttonStyle(.borderedProminent)
        }
        .card()
    }

    private func activeHero(_ a: FocusSession) -> some View {
        VStack(spacing: 16) {
            HStack(spacing: 8) {
                Circle().fill(.green).frame(width: 8, height: 8)
                Text("FOCUS SESSION ACTIVE").font(.caption2.weight(.semibold)).tracking(1)
            }
            .padding(.horizontal, 12).padding(.vertical, 6)
            .background(.white.opacity(0.14), in: Capsule())

            ZStack {
                CountdownRing(progress: a.plannedSeconds > 0 ? model.remaining / a.plannedSeconds : 0)
                VStack {
                    Text(formatCountdown(model.remaining)).font(.system(size: 44, weight: .bold, design: .rounded)).monospacedDigit()
                    Text("remaining").font(.footnote).opacity(0.7)
                }
            }
            .frame(width: 230, height: 230)

            if let g = a.goal, !g.isEmpty { Text(g).fontWeight(.medium).multilineTextAlignment(.center) }
            Text("\(a.itemCount) locked · unlocks at \(a.endsAt.clock)").font(.footnote).opacity(0.8)

            Button { confirmStop = true } label: {
                Label("End session", systemImage: "stop.fill").fontWeight(.semibold).frame(maxWidth: .infinity).padding(.vertical, 14)
            }
            .overlay(Capsule().stroke(.white.opacity(0.5)))
        }
        .foregroundStyle(.white)
        .frame(maxWidth: .infinity)
        .padding(22)
        .background(Theme.heroGradient, in: RoundedRectangle(cornerRadius: 32, style: .continuous))
    }

    private var idleHero: some View {
        VStack(alignment: .leading, spacing: 10) {
            Image(systemName: "shield.fill").font(.title).padding(12)
                .background(.white.opacity(0.16), in: RoundedRectangle(cornerRadius: 16))
            Text("Ready to focus?").font(.title.bold())
            Text("Pick the apps that pull you away and lock them for a while. Everything else, including emergency calls, stays available.")
                .opacity(0.85)
            Button(action: goFocus) {
                Text("Start a focus session").fontWeight(.bold).foregroundStyle(Theme.blueDeep)
                    .frame(maxWidth: .infinity).padding(.vertical, 16)
                    .background(.white, in: Capsule())
            }
            .padding(.top, 8)
        }
        .foregroundStyle(.white)
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Theme.heroGradient, in: RoundedRectangle(cornerRadius: 32, style: .continuous))
    }

    private var lockedSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Locked now").font(.headline)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(Array(model.selection.applicationTokens), id: \.self) { token in
                        Label(token).labelStyle(.titleAndIcon).padding(10)
                            .background(Theme.card, in: Capsule())
                    }
                    ForEach(Array(model.selection.categoryTokens), id: \.self) { token in
                        Label(token).labelStyle(.titleAndIcon).padding(10)
                            .background(Theme.card, in: Capsule())
                    }
                }
            }
        }
    }

    private func stat(_ title: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(value).font(.title3.bold()).lineLimit(1).minimumScaleFactor(0.7)
            Text(title).font(.caption).foregroundStyle(.secondary)
        }
        .card()
    }
}

struct SessionRow: View {
    let session: FocusSession
    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(session.goal?.isEmpty == false ? session.goal! : "Focus session").fontWeight(.semibold).lineLimit(1)
                Text("\(session.startedAt.dayLabel) · \(session.startedAt.clock) · \(session.itemCount) locked")
                    .font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(formatDuration(session.focusedSeconds)).fontWeight(.bold)
                Text(session.completed ? "Completed" : "Ended early").font(.caption)
                    .foregroundStyle(session.completed ? Theme.blue : .secondary)
            }
        }
        .card()
    }
}
