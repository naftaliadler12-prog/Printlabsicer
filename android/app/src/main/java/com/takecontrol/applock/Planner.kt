package com.takecontrol.applock

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

/**
 * "Tell the app what you want to do." Always works offline via [LocalPlanner]; if the user adds
 * their own Anthropic API key in Settings, [ClaudePlanner] is tried first and the local planner is
 * the fallback. Either way the result is only a SUGGESTION: the user approves it before any lock starts.
 */
object Planner {
    suspend fun recommend(text: String, apps: List<AppItem>, apiKey: String): Plan {
        val now = Calendar.getInstance()
        val goal = text.trim().take(60)
        if (apiKey.isNotBlank()) {
            try {
                return ClaudePlanner.plan(text, apps, apiKey, now).copy(goal = goal)
            } catch (_: Exception) {
                return LocalPlanner.plan(text, apps, now)
                    .copy(goal = goal, note = "Claude couldn't be reached, so this plan was made on your device.")
            }
        }
        return LocalPlanner.plan(text, apps, now).copy(goal = goal)
    }
}

object LocalPlanner {
    private enum class Goal { SLEEP, STUDY, WORK, SOCIAL, GAMES, VIDEO, NEWS, GENERAL }

    private val untilRe = Regex("""\b(?:until|till|til|by|before)\s+(\d{1,2})(?::(\d{2}))?\s*(a\.?m\.?|p\.?m\.?)?""")
    private val hourMinRe = Regex("""(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hours?)\b(?:\s*(?:and\s*)?(\d+)\s*(?:m|mins?|minutes?)\b)?""")
    private val minRe = Regex("""(\d+)\s*(?:m|mins?|minutes?)\b""")

    private val numberWords = mapOf(
        "one" to "1", "two" to "2", "three" to "3", "four" to "4", "five" to "5", "six" to "6",
        "seven" to "7", "eight" to "8", "nine" to "9", "ten" to "10", "twelve" to "12",
        "fifteen" to "15", "twenty" to "20", "thirty" to "30", "sixty" to "60", "ninety" to "90",
    )

    private fun normalize(text: String): String {
        var t = text.lowercase(Locale.ROOT)
        t = t.replace(Regex("""forty[\s-]?five"""), "45")
        t = t.replace(Regex("""(an?\s+)?hour\s+and\s+a\s+half"""), "90 minutes")
        t = t.replace(Regex("""half\s+(an?\s+)?hour"""), "30 minutes")
        t = t.replace(Regex("""\ban?\s+hour\b"""), "1 hour")
        t = t.replace(Regex("""\bnoon\b"""), "12 pm").replace(Regex("""\bmidnight\b"""), "12 am")
        numberWords.forEach { (w, d) -> t = t.replace(Regex("""\b$w\b"""), d) }
        return t
    }

    private fun detectGoal(t: String): Goal = when {
        Regex("""\b(sleep|nap|bed|bedtime|rest|wind down)\b""").containsMatchIn(t) -> Goal.SLEEP
        Regex("""\b(study|studying|exam|homework|revise|revision|learn|class|school|read|reading)\b""").containsMatchIn(t) -> Goal.STUDY
        Regex("""\b(work|working|deep work|write|writing|code|coding|project|meeting|focus)\b""").containsMatchIn(t) -> Goal.WORK
        Regex("""\b(social media|social|instagram|tiktok|facebook|snapchat|twitter)\b""").containsMatchIn(t) -> Goal.SOCIAL
        Regex("""\b(game|games|gaming)\b""").containsMatchIn(t) -> Goal.GAMES
        Regex("""\b(video|videos|youtube|netflix|binge|streaming)\b""").containsMatchIn(t) -> Goal.VIDEO
        Regex("""\b(news|doomscroll|doomscrolling)\b""").containsMatchIn(t) -> Goal.NEWS
        else -> Goal.GENERAL
    }

    private fun categoriesFor(g: Goal): Set<AppCategory> = when (g) {
        Goal.SLEEP, Goal.STUDY, Goal.WORK ->
            setOf(AppCategory.SOCIAL, AppCategory.GAME, AppCategory.VIDEO, AppCategory.NEWS)
        Goal.SOCIAL -> setOf(AppCategory.SOCIAL)
        Goal.GAMES -> setOf(AppCategory.GAME)
        Goal.VIDEO -> setOf(AppCategory.VIDEO)
        Goal.NEWS -> setOf(AppCategory.NEWS)
        Goal.GENERAL -> setOf(AppCategory.SOCIAL, AppCategory.GAME, AppCategory.VIDEO)
    }

    private fun defaultMinutes(g: Goal) = when (g) {
        Goal.SLEEP -> 480
        Goal.STUDY -> 60
        Goal.WORK -> 90
        Goal.GENERAL -> 30
        else -> 60
    }

    private fun minutesUntil(now: Calendar, hour24: Int, minute: Int): Int {
        val c = now.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, hour24); c.set(Calendar.MINUTE, minute)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        if (!c.after(now)) c.add(Calendar.DAY_OF_YEAR, 1)
        return ((c.timeInMillis - now.timeInMillis) / 60_000.0).let { Math.ceil(it).toInt() }
    }

    internal fun parseMinutes(t: String, now: Calendar): Int? {
        untilRe.find(t)?.let { m ->
            val h = m.groupValues[1].toInt()
            val min = m.groupValues[2].ifEmpty { "0" }.toInt()
            val ap = m.groupValues[3].replace(".", "")
            if (h > 23 || min > 59) return@let
            val candidates = when {
                ap == "am" -> listOf(h % 12)
                ap == "pm" -> listOf(h % 12 + 12)
                h in 1..12 -> listOf(h % 12, h % 12 + 12)
                else -> listOf(h)
            }
            return candidates.minOf { minutesUntil(now, it, min) }.coerceIn(1, 1440)
        }
        hourMinRe.find(t)?.let { m ->
            val total = (m.groupValues[1].toDouble() * 60).roundToInt() + (m.groupValues[2].toIntOrNull() ?: 0)
            return total.coerceIn(1, 1440)
        }
        minRe.find(t)?.let { m -> return m.groupValues[1].toInt().coerceIn(1, 1440) }
        return null
    }

    fun plan(text: String, apps: List<AppItem>, now: Calendar): Plan {
        val t = normalize(text)
        val goal = detectGoal(t)
        val named = apps.filter { a ->
            a.label.length >= 3 && Regex("""\b${Regex.escape(a.label.lowercase(Locale.ROOT))}\b""").containsMatchIn(t)
        }.map { it.packageName }.toSet()
        val cats = categoriesFor(goal)
        val byCategory =
            if (goal == Goal.GENERAL && named.isNotEmpty()) emptySet()
            else apps.filter { it.category in cats }.map { it.packageName }.toSet()
        val pkgs = named + byCategory
        val minutes = parseMinutes(t, now) ?: defaultMinutes(goal)
        val why = when (goal) {
            Goal.SLEEP -> "so you can wind down and sleep"
            Goal.STUDY -> "so you can study without distractions"
            Goal.WORK -> "so you can do deep work"
            Goal.SOCIAL -> "to keep social media out of your way"
            Goal.GAMES -> "to keep games out of your way"
            Goal.VIDEO -> "to keep video apps out of your way"
            Goal.NEWS -> "to stop news scrolling"
            Goal.GENERAL -> "to help you focus"
        }
        val reason = if (pkgs.isEmpty())
            "I couldn't find matching apps on this phone. Pick the apps you want to lock yourself."
        else "Lock ${pkgs.size} ${if (pkgs.size == 1) "app" else "apps"} for ${formatMinutesLabel(minutes)} $why. Everything else stays usable, and emergency calls always work."
        return Plan(minutes, pkgs, reason, source = "On-device")
    }
}

object ClaudePlanner {
    private const val MODEL = "claude-haiku-5-5"

    suspend fun plan(text: String, apps: List<AppItem>, apiKey: String, now: Calendar): Plan =
        withContext(Dispatchers.IO) {
            val lines = apps.joinToString("\n") { "${it.packageName}|${it.label}|${it.category.name}" }
            val system = "You are the planning engine of AppLock, an app that temporarily locks distracting apps. " +
                "Given the user's goal, decide how long to lock and which installed apps to lock. " +
                "Reply with ONLY a JSON object: {\"minutes\": <integer 1-1440>, \"packages\": [<package names copied EXACTLY from the list>], \"reason\": \"<one friendly sentence>\"}. " +
                "Lock only apps that would distract from the goal. Keep useful, essential or productivity apps usable. " +
                "Never lock phone, dialer, messaging needed for emergencies, maps or emergency apps. " +
                "If the user gives an end time (e.g. until 5 PM) convert it to minutes from the current local time."
            val clock = "%02d:%02d".format(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
            val user = "Current local time: $clock\nInstalled apps (package|label|category):\n$lines\n\nUser request: $text"
            val body = JSONObject()
                .put("model", MODEL).put("max_tokens", 1024).put("system", system)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", user)))

            val conn = (URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 15_000; readTimeout = 30_000; doOutput = true
                setRequestProperty("content-type", "application/json")
                setRequestProperty("x-api-key", apiKey)
                setRequestProperty("anthropic-version", "2023-06-01")
            }
            try {
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val resp = stream.bufferedReader().use { it.readText() }
                check(code in 200..299) { "API error $code" }
                val out = JSONObject(resp).getJSONArray("content").getJSONObject(0).getString("text")
                val j = JSONObject(out.substring(out.indexOf('{'), out.lastIndexOf('}') + 1))
                val valid = apps.map { it.packageName }.toSet()
                val arr = j.getJSONArray("packages")
                val pkgs = (0 until arr.length()).map { arr.getString(it) }.filter { it in valid }.toSet()
                Plan(
                    minutes = j.getInt("minutes").coerceIn(1, 1440),
                    packages = pkgs,
                    reason = j.optString("reason", "Here's a plan for your goal."),
                    source = "Claude",
                )
            } finally {
                conn.disconnect()
            }
        }
}
