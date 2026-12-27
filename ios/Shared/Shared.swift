import Foundation
import FamilyControls
import ManagedSettings

/// Everything the app and its extensions need to agree on. Lives in the App Group so the
/// DeviceActivity monitor extension can end the lock even when the app isn't running.
enum Shared {
    static let appGroup = "group.com.takecontrol.applock"
    static var defaults: UserDefaults { UserDefaults(suiteName: appGroup) ?? .standard }
}

struct FocusSession: Codable, Identifiable, Equatable {
    var id = UUID()
    var startedAt: Date
    var endsAt: Date
    var endedAt: Date? = nil
    var completed: Bool = false
    var appCount: Int
    var categoryCount: Int
    var goal: String? = nil

    var plannedSeconds: TimeInterval { endsAt.timeIntervalSince(startedAt) }
    var focusedSeconds: TimeInterval {
        let end = min(endedAt ?? Date(), endsAt)
        return max(0, end.timeIntervalSince(startedAt))
    }
    var itemCount: Int { appCount + categoryCount }
}

enum SessionStore {
    private static let activeKey = "active"
    private static let historyKey = "history"
    private static let selectionKey = "selection"
    private static var d: UserDefaults { Shared.defaults }

    static var active: FocusSession? {
        get { d.data(forKey: activeKey).flatMap { try? JSONDecoder().decode(FocusSession.self, from: $0) } }
        set {
            if let v = newValue, let data = try? JSONEncoder().encode(v) { d.set(data, forKey: activeKey) }
            else { d.removeObject(forKey: activeKey) }
        }
    }

    static var history: [FocusSession] {
        get { d.data(forKey: historyKey).flatMap { try? JSONDecoder().decode([FocusSession].self, from: $0) } ?? [] }
        set { if let data = try? JSONEncoder().encode(newValue) { d.set(data, forKey: historyKey) } }
    }

    static var selection: FamilyActivitySelection? {
        get { d.data(forKey: selectionKey).flatMap { try? JSONDecoder().decode(FamilyActivitySelection.self, from: $0) } }
        set {
            if let v = newValue, let data = try? JSONEncoder().encode(v) { d.set(data, forKey: selectionKey) }
            else { d.removeObject(forKey: selectionKey) }
        }
    }

    /// Moves the active session into history. Safe to call from both the app and the extension: only the first call does anything.
    static func finish(completed: Bool, at date: Date = Date()) {
        guard var s = active else { return }
        s.completed = completed
        s.endedAt = completed ? s.endsAt : min(date, s.endsAt)
        history = Array(([s] + history).prefix(200))
        active = nil
    }
}

enum ShieldController {
    static let store = ManagedSettingsStore(named: ManagedSettingsStore.Name("focus"))

    /// Turns the selection into OS-level shields. Apps, categories and web domains in the
    /// selection become un-openable until `clear()` is called.
    static func apply(_ selection: FamilyActivitySelection) {
        let apps = selection.applicationTokens
        let cats = selection.categoryTokens
        let webs = selection.webDomainTokens
        store.shield.applications = apps.isEmpty ? nil : apps
        store.shield.webDomains = webs.isEmpty ? nil : webs
        if cats.isEmpty {
            store.shield.applicationCategories = nil
            store.shield.webDomainCategories = nil
        } else {
            store.shield.applicationCategories = .specific(cats)
            store.shield.webDomainCategories = .specific(cats)
        }
    }

    static func clear() { store.clearAllSettings() }

    /// Defence in depth for emergency access: never shield the Phone app, even if the user picked it.
    static func sanitized(_ selection: FamilyActivitySelection) -> FamilyActivitySelection {
        var out = selection
        out.applicationTokens = selection.applicationTokens.filter {
            Application(token: $0).bundleIdentifier != "com.apple.mobilephone"
        }
        return out
    }
}
