import DeviceActivity
import ManagedSettings
import FamilyControls

/// Runs in its own process, scheduled by iOS itself. This is what unlocks the apps at the exact end
/// time even if AppLock was force-quit or the phone restarted.
class DeviceActivityMonitorExtension: DeviceActivityMonitor {

    override func intervalDidStart(for activity: DeviceActivityName) {
        super.intervalDidStart(for: activity)
        // Re-assert the shield if a session is still running (e.g. after a restart).
        guard let s = SessionStore.active, s.endsAt > Date(), let selection = SessionStore.selection else { return }
        ShieldController.apply(selection)
    }

    override func intervalDidEnd(for activity: DeviceActivityName) {
        super.intervalDidEnd(for: activity)
        ShieldController.clear()
        SessionStore.finish(completed: true)
    }
}
