package com.takecontrol.applock

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object Notifier {
    const val CH_ACTIVE = "focus_active"
    const val CH_DONE = "focus_done"
    const val ID_ACTIVE = 2001
    const val ID_DONE = 2002

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CH_ACTIVE, "Active focus session", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "Shows the countdown while apps are locked" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_DONE, "Focus session finished", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Tells you when your apps are unlocked" }
        )
    }

    private fun openApp(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun ongoing(ctx: Context, s: Session, remainingMs: Long): Notification {
        ensureChannels(ctx)
        val n = s.packages.size
        return NotificationCompat.Builder(ctx, CH_ACTIVE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Focus session active")
            .setContentText("$n ${if (n == 1) "app is" else "apps are"} locked · emergency calls always work")
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(System.currentTimeMillis() + remainingMs)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp(ctx))
            .build()
    }

    fun completed(ctx: Context, e: HistoryEntry) {
        ensureChannels(ctx)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val n = NotificationCompat.Builder(ctx, CH_DONE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Focus session complete")
            .setContentText("You focused for ${formatDuration(e.focusedMs)}. Your apps are unlocked.")
            .setAutoCancel(true)
            .setContentIntent(openApp(ctx))
            .build()
        try { NotificationManagerCompat.from(ctx).notify(ID_DONE, n) } catch (_: SecurityException) {}
    }
}
