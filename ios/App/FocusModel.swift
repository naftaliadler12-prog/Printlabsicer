import SwiftUI
import FamilyControls
import DeviceActivity
import ManagedSettings
import UserNotifications

@MainActor
final class FocusModel: ObservableObject {
    /// DeviceActivity schedules must span at least 15 minutes; shorter locks can't be ended reliably by iOS.
    static let minMinutes = Limits.minMinutes
    static let presets = [5, 15, 30, 60, 120, 240]

    @Published var authorized = AuthorizationCenter.shared.authorizationStatus == .approved
    @Published var selection: FamilyActivitySelection { didSet { SessionStore.selection = selection } }
    @Published var minutes = 30
    @Published var goal: String?
    @Published var active: FocusSession?
    @Published var history: [FocusSession]
    @Published var now = Date()
    @Published var error: String?

    private let center = DeviceActivityCenter()
    private let activityName = DeviceActivityName("focus")
    private var ticker: Timer?

    init() {
        selection = SessionStore.selection ?? FamilyActivitySelection()
        active = SessionStore.active
        history = SessionStore.history
        ticker = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
        reload()
    }

    var hasSelection: Bool {
        !(selection.applicationTokens.isEmpty && selection.categoryTokens.isEmpty && selection.webDomainTokens.isEmpty)
    }
    var remaining: TimeInterval { max(0, (active?.endsAt ?? now).timeIntervalSince(now)) }
    var totalFocus: TimeInterval { history.reduce(0) { $0 + $1.focusedSeconds } }
    var todayFocus: TimeInterval {
        let start = Calendar.current.startOfDay(for: Date())
        return history.filter { $0.startedAt >= start }.reduce(0) { $0 + $1.focusedSeconds }
    }

    // MARK: Permission

    func requestAuthorization() async {
        do { try await AuthorizationCenter.shared.requestAuthorization(for: .individual) }
        catch { self.error = "Screen Time access wasn't granted (\(error.localizedDescription)). AppLock can't lock apps without it." }
        authorized = AuthorizationCenter.shared.authorizationStatus == .approved
    }

    // MARK: Lifecycle

    func reload() {
        authorized = AuthorizationCenter.shared.authorizationStatus == .approved
        active = SessionStore.active
        history = SessionStore.history
        if let a = active, Date() >= a.endsAt { finish(completed: true) }
        // Safety net: no active session means no shield, ever.
        if active == nil { ShieldController.clear() }
    }

    private func tick() {
        now = Date()
        if let a = active, now >= a.endsAt { finish(completed: true) }
    }

    // MARK: Start / stop

    func startLock() {
        error = nil
        guard active == nil else { return }
        guard authorized else { error = "Allow Screen Time access first. Without it iOS can't lock apps."; return }
        let sel = ShieldController.sanitized(selection)
        guard !(sel.applicationTokens.isEmpty && sel.categoryTokens.isEmpty && sel.webDomainTokens.isEmpty) else {
            error = "Choose at least one app or category to lock."; return
        }
        guard minutes >= Self.minMinutes else {
            error = "iOS can only schedule locks of 15 minutes or longer."; return
        }

        let cal = Calendar.current
        let start = cal.dateInterval(of: .minute, for: Date())?.start ?? Date()
        let rawEnd = Date().addingTimeInterval(Double(minutes) * 60)
        let end = cal.dateInterval(of: .minute, for: rawEnd.addingTimeInterval(59))?.start ?? rawEnd  // round up to a whole minute

        let session = FocusSession(startedAt: Date(), endsAt: end, appCount: sel.applicationTokens.count,
                                   categoryCount: sel.categoryTokens.count + sel.webDomainTokens.count, goal: goal)
        // The monitor extension reads these, so write them BEFORE scheduling.
        SessionStore.selection = sel
        SessionStore.active = session
        ShieldController.apply(sel)

        let comps: Set<Calendar.Component> = [.year, .month, .day, .hour, .minute, .second]
        let schedule = DeviceActivitySchedule(
            intervalStart: cal.dateComponents(comps, from: start),
            intervalEnd: cal.dateComponents(comps, from: end),
            repeats: false
        )
        do {
            try center.startMonitoring(activityName, during: schedule)
        } catch {
            // Don't pretend: if iOS wouldn't schedule the automatic unlock, don't lock at all.
            ShieldController.clear()
            SessionStore.active = nil
            self.error = "iOS couldn't schedule this lock (\(error.localizedDescription)). Nothing was locked."
            return
        }

        selection = sel
        active = session
        goal = nil
        scheduleEndNotification(at: end)
    }

    func stopLock() {
        center.stopMonitoring([activityName])
        ShieldController.clear()
        SessionStore.finish(completed: false)
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: ["focus-end"])
        active = nil
        history = SessionStore.history
    }

    private func finish(completed: Bool) {
        center.stopMonitoring([activityName])
        ShieldController.clear()
        SessionStore.finish(completed: completed)   // no-op if the extension already did it
        active = nil
        history = SessionStore.history
    }

    private func scheduleEndNotification(at end: Date) {
        let c = UNUserNotificationCenter.current()
        c.requestAuthorization(options: [.alert, .sound]) { granted, _ in
            guard granted else { return }
            let content = UNMutableNotificationContent()
            content.title = "Focus session complete"
            content.body = "Your apps are unlocked. Nice work."
            content.sound = .default
            let trigger = UNTimeIntervalNotificationTrigger(timeInterval: max(1, end.timeIntervalSinceNow), repeats: false)
            c.add(UNNotificationRequest(identifier: "focus-end", content: content, trigger: trigger))
        }
    }
}
