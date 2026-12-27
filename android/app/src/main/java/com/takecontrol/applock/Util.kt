package com.takecontrol.applock

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 24:10 or 1:05:30 */
fun formatCountdown(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) + 999) / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** 2h 15m */
fun formatDuration(ms: Long): String {
    val mins = ms.coerceAtLeast(0L) / 60_000
    val h = mins / 60
    val m = mins % 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

fun formatMinutesLabel(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} hr"
    else -> "${min / 60}h ${min % 60}m"
}

fun formatClock(epochMs: Long): String = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(epochMs))

fun formatDay(epochMs: Long): String = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(epochMs))

/** Local emergency number used for the dial shortcut on the lock screen (dialer is never blocked anyway). */
fun localEmergencyNumber(): String = when (Locale.getDefault().country) {
    "US", "CA" -> "911"
    "GB" -> "999"
    "AU" -> "000"
    "NZ" -> "111"
    else -> "112"
}
