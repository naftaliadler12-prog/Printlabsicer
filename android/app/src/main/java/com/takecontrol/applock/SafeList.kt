package com.takecontrol.applock

import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager

/**
 * Packages that AppLock must NEVER block, whatever the user (or the AI) selects.
 * This is what guarantees emergency calling keeps working during a focus session.
 * These apps are also hidden from the picker.
 */
object SafeList {

    private val fixed = setOf(
        "android",
        "com.android.systemui",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.samsung.android.incallui",
        "com.samsung.android.app.telephonyui",
    )

    /** Anything that smells like calling / emergency, to cover OEM dialers we can't enumerate. */
    fun looksEmergencyRelated(pkg: String): Boolean {
        val p = pkg.lowercase()
        return p.contains("dialer") || p.contains("incallui") || p.contains("telecom") ||
            p.contains("emergency") || p.contains("telephony") || p.endsWith(".phone")
    }

    fun isNeverBlock(ctx: Context, pkg: String): Boolean =
        pkg == ctx.packageName || pkg in fixed || looksEmergencyRelated(pkg) || pkg in dynamic(ctx)

    /** Home launchers, keyboards and the default dialer: blocking these would trap the user. */
    fun dynamic(ctx: Context): Set<String> {
        val out = HashSet<String>()
        try {
            val pm = ctx.packageManager
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                .forEach { out += it.activityInfo.packageName }
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.forEach { out += it.packageName }
            val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            tm.defaultDialerPackage?.let { out += it }
        } catch (_: Exception) {
        }
        return out
    }

    fun neverBlock(ctx: Context): Set<String> = fixed + ctx.packageName + dynamic(ctx)
}
