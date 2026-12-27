package com.takecontrol.applock

import org.json.JSONArray
import org.json.JSONObject

enum class AppCategory { SOCIAL, GAME, VIDEO, AUDIO, NEWS, PRODUCTIVITY, OTHER }
enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppItem(val packageName: String, val label: String, val category: AppCategory)

/** A recommendation from the planner. The user must approve it before anything is locked. */
data class Plan(
    val minutes: Int,
    val packages: Set<String>,
    val reason: String,
    val source: String,
    val note: String? = null,
    val goal: String? = null,
)

private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

data class Session(
    val id: Long,
    val startAt: Long,
    val endAt: Long,
    /** SystemClock.elapsedRealtime() at start; immune to the user changing the wall clock. */
    val startElapsed: Long,
    /** Boot counter at start; elapsedRealtime is only comparable within one boot. */
    val bootCount: Int,
    val packages: Set<String>,
    val labels: List<String>,
    val goal: String?,
) {
    val plannedMs: Long get() = endAt - startAt

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("startAt", startAt).put("endAt", endAt)
        .put("startElapsed", startElapsed).put("bootCount", bootCount)
        .put("packages", JSONArray(packages.toList()))
        .put("labels", JSONArray(labels))
        .put("goal", goal ?: JSONObject.NULL)

    companion object {
        fun fromJson(o: JSONObject) = Session(
            id = o.getLong("id"), startAt = o.getLong("startAt"), endAt = o.getLong("endAt"),
            startElapsed = o.getLong("startElapsed"), bootCount = o.getInt("bootCount"),
            packages = o.getJSONArray("packages").strings().toSet(),
            labels = o.getJSONArray("labels").strings(),
            goal = if (o.isNull("goal")) null else o.getString("goal"),
        )
    }
}

data class HistoryEntry(
    val id: Long,
    val startAt: Long,
    val endedAt: Long,
    val plannedMs: Long,
    val labels: List<String>,
    val goal: String?,
    val completed: Boolean,
) {
    val focusedMs: Long get() = (endedAt - startAt).coerceIn(0L, plannedMs)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("startAt", startAt).put("endedAt", endedAt).put("plannedMs", plannedMs)
        .put("labels", JSONArray(labels)).put("goal", goal ?: JSONObject.NULL).put("completed", completed)

    companion object {
        fun fromJson(o: JSONObject) = HistoryEntry(
            id = o.getLong("id"), startAt = o.getLong("startAt"), endedAt = o.getLong("endedAt"),
            plannedMs = o.getLong("plannedMs"), labels = o.getJSONArray("labels").strings(),
            goal = if (o.isNull("goal")) null else o.getString("goal"),
            completed = o.getBoolean("completed"),
        )
    }
}
