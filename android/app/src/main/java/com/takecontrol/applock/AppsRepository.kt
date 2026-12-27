package com.takecontrol.applock

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppsRepository {

    private val social = listOf(
        "instagram", "facebook", "tiktok", "musically", "twitter", "snapchat", "reddit", "pinterest",
        "linkedin", "threads", "bereal", "tumblr", "discord", "telegram", "whatsapp", "orca.messenger",
        "wechat", "viber", "bluesky", "mastodon", "x.android", "com.twitter",
    )
    private val video = listOf(
        "youtube", "netflix", "hulu", "disney", "primevideo", "amazon.avod", "twitch", "hbo", "peacock",
        "vimeo", "dailymotion", "plexapp", "paramount", "crunchyroll",
    )
    private val news = listOf("news", "flipboard", "nytimes", "cnn", "bbc", "guardian", "washingtonpost", "medium")

    @Suppress("DEPRECATION")
    private fun categoryOf(ai: ApplicationInfo): AppCategory {
        val p = ai.packageName.lowercase()
        if (social.any { p.contains(it) }) return AppCategory.SOCIAL
        if (video.any { p.contains(it) }) return AppCategory.VIDEO
        if (news.any { p.contains(it) }) return AppCategory.NEWS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (ai.category) {
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAME
                ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.VIDEO
                ApplicationInfo.CATEGORY_AUDIO -> return AppCategory.AUDIO
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.NEWS
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
            }
        }
        if (ai.flags and ApplicationInfo.FLAG_IS_GAME != 0) return AppCategory.GAME
        return AppCategory.OTHER
    }

    /** All launchable apps, minus anything on the SafeList (phone, emergency, launcher, keyboard, AppLock itself). */
    suspend fun load(ctx: Context): List<AppItem> = withContext(Dispatchers.IO) {
        val pm = ctx.packageManager
        val safe = SafeList.neverBlock(ctx)
        @Suppress("DEPRECATION")
        val resolved = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        resolved.asSequence()
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in safe && !SafeList.looksEmergencyRelated(it.packageName) }
            .map { AppItem(it.packageName, pm.getApplicationLabel(it).toString(), categoryOf(it)) }
            .sortedBy { it.label.lowercase() }
            .toList()
    }
}

object IconCache {
    private val cache = LruCache<String, ImageBitmap>(300)

    fun peek(pkg: String): ImageBitmap? = cache.get(pkg)

    suspend fun load(ctx: Context, pkg: String): ImageBitmap? {
        cache.get(pkg)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val bmp = ctx.packageManager.getApplicationIcon(pkg).toBitmap(112, 112).asImageBitmap()
                cache.put(pkg, bmp)
                bmp
            } catch (_: Exception) { null }
        }
    }
}
