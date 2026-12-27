package com.takecontrol.applock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** After a reboot or app update, pick the active session back up. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = LockRepository.get(context)
        val s = repo.active.value ?: return
        if (repo.remainingMs(s) <= 0) {
            repo.finalizeIfExpired()?.let { Notifier.completed(context, it) }
        } else {
            repo.rescheduleAlarm()
            LockService.start(context)
        }
    }
}

/** Backup wake-up at the end time so the session is closed even if the service was killed. */
class SessionAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = LockRepository.get(context)
        repo.finalizeIfExpired()?.let { Notifier.completed(context, it) }
        LockService.stop(context)
    }
}
