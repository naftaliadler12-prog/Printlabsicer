package com.takecontrol.applock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single source of truth for the focus session. Persisted in SharedPreferences so an active
 * lock survives process death and reboots. Enforcement never depends on a timer firing:
 * every check recomputes "is there time left?", so locks end exactly on time even if the
 * process was asleep.
 */
class LockRepository private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("applock_state", Context.MODE_PRIVATE)

    private val bootCountNow: Int = try {
        Settings.Global.getInt(app.contentResolver, "boot_count", -1)
    } catch (_: Exception) { -1 }

    private val _active = MutableStateFlow(readActive())
    val active: StateFlow<Session?> = _active.asStateFlow()

    private val _history = MutableStateFlow(readHistory())
    val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    private val _theme = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _theme.asStateFlow()

    private val _apiKey = MutableStateFlow(prefs.getString(KEY_API, "") ?: "")
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _theme.value = mode
    }

    fun setApiKey(key: String) {
        prefs.edit().putString(KEY_API, key.trim()).apply()
        _apiKey.value = key.trim()
    }

    /** Milliseconds left. Uses the monotonic clock within a boot; wall clock after a reboot. */
    fun remainingMs(s: Session): Long {
        val r = if (s.bootCount >= 0 && s.bootCount == bootCountNow) {
            s.startElapsed + s.plannedMs - SystemClock.elapsedRealtime()
        } else {
            s.endAt - System.currentTimeMillis()
        }
        return r.coerceAtLeast(0L)
    }

    /** The one question the accessibility service asks on every window change. */
    fun isLocked(pkg: String): Boolean {
        val s = _active.value ?: return false
        return pkg in s.packages && remainingMs(s) > 0
    }

    @Synchronized
    fun start(packages: Set<String>, labels: List<String>, durationMs: Long, goal: String?): Session {
        val now = System.currentTimeMillis()
        val s = Session(
            id = now, startAt = now, endAt = now + durationMs,
            startElapsed = SystemClock.elapsedRealtime(), bootCount = bootCountNow,
            packages = packages, labels = labels, goal = goal,
        )
        prefs.edit().putString(KEY_ACTIVE, s.toJson().toString()).commit()
        _active.value = s
        scheduleAlarm(s)
        return s
    }

    /** Ends the session early. Returns the history entry, or null if nothing was active. */
    @Synchronized
    fun stopEarly(): HistoryEntry? {
        val s = _active.value ?: return null
        return close(s, completed = false)
    }

    /** If the timer has run out, records the session and unlocks. Returns the entry only to the caller that closed it. */
    @Synchronized
    fun finalizeIfExpired(): HistoryEntry? {
        val s = _active.value ?: return null
        return if (remainingMs(s) <= 0) close(s, completed = true) else null
    }

    fun rescheduleAlarm() { _active.value?.let { scheduleAlarm(it) } }

    private fun close(s: Session, completed: Boolean): HistoryEntry {
        val endedAt = s.startAt + (s.plannedMs - remainingMs(s))
        val entry = HistoryEntry(s.id, s.startAt, endedAt, s.plannedMs, s.labels, s.goal, completed)
        val list = (listOf(entry) + _history.value).take(200)
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).remove(KEY_ACTIVE).commit()
        _history.value = list
        _active.value = null
        cancelAlarm()
        return entry
    }

    private fun readActive(): Session? = try {
        prefs.getString(KEY_ACTIVE, null)?.let { Session.fromJson(JSONObject(it)) }
    } catch (_: Exception) { null }

    private fun readHistory(): List<HistoryEntry> = try {
        val arr = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
        (0 until arr.length()).map { HistoryEntry.fromJson(arr.getJSONObject(it)) }
    } catch (_: Exception) { emptyList() }

    // A backup wake-up so history/notification are finalised even if the service was killed.
    // Enforcement does NOT rely on this; see remainingMs().
    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        app, 1, Intent(app, SessionAlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleAlarm(s: Session) {
        val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + remainingMs(s) + 500, alarmIntent())
    }

    private fun cancelAlarm() {
        (app.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(alarmIntent())
    }

    companion object {
        private const val KEY_ACTIVE = "active"
        private const val KEY_HISTORY = "history"
        private const val KEY_THEME = "theme"
        private const val KEY_API = "api_key"

        @Volatile private var instance: LockRepository? = null
        fun get(ctx: Context): LockRepository =
            instance ?: synchronized(this) { instance ?: LockRepository(ctx).also { instance = it } }
    }
}
