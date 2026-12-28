package com.takecontrol.applock

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/**
 * The enforcement point. Android calls us every time a new window comes to the front.
 * If that window belongs to an app in the active session, we immediately send the user home
 * and show the lock screen. This is the same mechanism Android's own accessibility tools use;
 * it only reads the foreground package name (canRetrieveWindowContent = false).
 *
 * Emergency calling is protected twice: dialer/telecom/emergency packages are on SafeList
 * (never blocked, never offered in the picker) and we only ever act on packages the user
 * explicitly selected.
 */
class LockAccessibilityService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private var lastBlockAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Resume any session that was active before a reboot/update.
        val repo = LockRepository.get(this)
        repo.active.value?.let { if (repo.remainingMs(it) > 0) LockService.start(this) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val repo = LockRepository.get(this)
        val session = repo.active.value ?: return

        if (repo.remainingMs(session) <= 0) {
            repo.finalizeIfExpired()?.let { Notifier.completed(this, it) }
            return
        }
        val cls = event.className?.toString() ?: ""
        val tamper = isTamperScreen(pkg, cls)
        if (!tamper) {
            if (pkg !in session.packages) return
            if (SafeList.isNeverBlock(this, pkg)) return
        }

        val now = System.currentTimeMillis()
        if (now - lastBlockAt < 700) return
        lastBlockAt = now
        block(pkg, repo.remainingMs(session))
    }

    private fun block(pkg: String, remainingMs: Long) {
        // 1) Take the locked app off screen immediately. This works regardless of background-launch rules.
        performGlobalAction(GLOBAL_ACTION_HOME)
        // 2) Explain why. A toast is always allowed, even from the background.
        val label = labelOf(pkg)
        Toast.makeText(this, "$label is locked for ${formatCountdown(remainingMs)}", Toast.LENGTH_SHORT).show()
        // 3) Show the full "temporarily locked" screen once the launcher has settled.
        main.postDelayed({
            try {
                startActivity(
                    Intent(this, LockedActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        .putExtra(LockedActivity.EXTRA_PKG, pkg)
                )
            } catch (_: Exception) { /* the app is already off screen; the toast has explained */ }
        }, 180)
    }

    /**
     * During a session there is no way to end it early, so also keep the user out of the system
     * screens that could switch AppLock off: accessibility settings, app details (force stop /
     * uninstall) and the uninstall dialog. Best effort: screen names vary by phone maker.
     * Emergency calling is unaffected.
     */
    private fun isTamperScreen(pkg: String, cls: String): Boolean {
        val c = cls.lowercase()
        val settings = pkg.contains("settings") && pkg != "com.android.providers.settings"
        if (settings && (c.contains("accessib") || c.contains("installedappdetails") || c.contains("appinfo") ||
                c.contains("applicationinfo") || c.contains("deviceadmin"))) return true
        if (pkg.contains("packageinstaller") && c.contains("uninstall")) return true
        return false
    }

    private fun labelOf(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) { pkg }

    override fun onInterrupt() {}

    companion object {
        /** True only if the user has really switched our service on in system settings. */
        fun isEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(
                ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = ComponentName(ctx, LockAccessibilityService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
