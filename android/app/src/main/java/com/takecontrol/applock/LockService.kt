package com.takecontrol.applock

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Foreground service: shows the live countdown and finalises the session the moment time is up. */
class LockService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = LockRepository.get(this)
        val s = repo.active.value
        if (s == null || repo.remainingMs(s) <= 0) {
            repo.finalizeIfExpired()?.let { Notifier.completed(this, it) }
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, Notifier.ID_ACTIVE, Notifier.ongoing(this, s, repo.remainingMs(s)),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
        loop?.cancel()
        loop = scope.launch {
            while (isActive) {
                val cur = repo.active.value
                if (cur == null) break
                val left = repo.remainingMs(cur)
                if (left <= 0) {
                    repo.finalizeIfExpired()?.let { Notifier.completed(this@LockService, it) }
                    break
                }
                delay(left.coerceIn(250L, 2_000L))
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun start(ctx: Context) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, LockService::class.java))
            } catch (_: Exception) {
                // Enforcement lives in the accessibility service, so a blocked FGS start never un-locks anything.
            }
        }

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, LockService::class.java))
        }
    }
}
