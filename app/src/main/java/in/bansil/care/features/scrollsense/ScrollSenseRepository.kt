package `in`.bansil.care.features.scrollsense

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Context.scrollSenseDataStore by preferencesDataStore(name = "bansilcare_scrollsense")

enum class ScrollPlatform(
    val id: String,
    val displayName: String,
    val packageNames: Set<String>,
    val avgSecondsPerVideo: Int,
    val isExactSignatureSupported: Boolean
) {
    INSTAGRAM_REELS("ig_reels", "Instagram Reels", setOf("com.instagram.android"), 18, true),
    YOUTUBE_SHORTS("yt_shorts", "YouTube Shorts", setOf("com.google.android.youtube"), 22, true),
    TIKTOK("tiktok", "TikTok For You", setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), 20, true),
    FACEBOOK_REELS("fb_reels", "Facebook Reels", setOf("com.facebook.katana"), 18, false),
    SNAPCHAT_SPOTLIGHT("snap_spotlight", "Snapchat Spotlight", setOf("com.snapchat.android"), 15, false);

    companion object {
        fun fromPackage(packageName: String): ScrollPlatform? =
            entries.firstOrNull { packageName in it.packageNames }
    }
}

data class MoodThresholds(
    val balancedMin: Int = 50,
    val tiredMin: Int = 100,
    val overloadedMin: Int = 150,
    val restMin: Int = 200
)

data class ScrollMood(
    val emoji: String,
    val label: String,
    val encouragement: String
)

data class ScrollSenseConfig(
    val trackingEnabled: Boolean = false,
    val restartProtection: Boolean = true,

    // Daily Limits
    val totalDailyLimit: Int = 150,
    val platformLimits: Map<ScrollPlatform, Int> = mapOf(
        ScrollPlatform.INSTAGRAM_REELS to 60,
        ScrollPlatform.YOUTUBE_SHORTS to 60,
        ScrollPlatform.TIKTOK to 60,
        ScrollPlatform.FACEBOOK_REELS to 40,
        ScrollPlatform.SNAPCHAT_SPOTLIGHT to 40
    ),

    // Gentle Interruption (Option B) Settings
    val reminderFrequencyVideos: Int = 25,
    val snoozeMinutes: Int = 10,
    val snoozedUntilMillis: Long = 0L,

    // Floating ScrollSense Bar Options
    val floatingBarEnabled: Boolean = false,
    val showAppIcon: Boolean = true,
    val showScrollCount: Boolean = true,
    val showMoodEmoji: Boolean = true,
    val showLimitProgress: Boolean = true,
    val minimizeToBubble: Boolean = false,
    val hideOutsideSupportedFeeds: Boolean = true,

    // Mood Thresholds
    val moodThresholds: MoodThresholds = MoodThresholds()
)

data class ScrollSessionRecord(
    val platformId: String,
    val startMillis: Long,
    val endMillis: Long,
    val videoCount: Int
)

data class DailyScrollStats(
    val dateKey: String,
    val platformCounts: Map<ScrollPlatform, Int>,
    val sessionCount: Int,
    val longestSessionVideos: Int,
    val longestSessionMillis: Long
) {
    val totalVideos: Int get() = platformCounts.values.sum()

    val estimatedViewingSeconds: Long
        get() = platformCounts.entries.sumOf { (platform, count) ->
            count.toLong() * platform.avgSecondsPerVideo
        }
}

class ScrollSenseRepository(private val context: Context) {

    private object Keys {
        val TRACKING_ENABLED = booleanPreferencesKey("tracking_enabled")
        val RESTART_PROTECTION = booleanPreferencesKey("restart_protection")
        val TOTAL_DAILY_LIMIT = intPreferencesKey("total_daily_limit")
        val REMINDER_FREQ = intPreferencesKey("reminder_freq_videos")
        val SNOOZE_MINS = intPreferencesKey("snooze_minutes")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until_ms")

        val FLOATING_BAR = booleanPreferencesKey("floating_bar_enabled")
        val SHOW_APP_ICON = booleanPreferencesKey("show_app_icon")
        val SHOW_SCROLL_COUNT = booleanPreferencesKey("show_scroll_count")
        val SHOW_MOOD_EMOJI = booleanPreferencesKey("show_mood_emoji")
        val SHOW_LIMIT_PROGRESS = booleanPreferencesKey("show_limit_progress")
        val MINIMIZE_BUBBLE = booleanPreferencesKey("minimize_to_bubble")
        val HIDE_OUTSIDE_FEEDS = booleanPreferencesKey("hide_outside_feeds")

        val MOOD_BALANCED = intPreferencesKey("mood_balanced")
        val MOOD_TIRED = intPreferencesKey("mood_tired")
        val MOOD_OVERLOADED = intPreferencesKey("mood_overloaded")
        val MOOD_REST = intPreferencesKey("mood_rest")

        val SESSION_COUNT_TODAY = intPreferencesKey("session_count_today")
        val LONGEST_SESSION_VIDEOS = intPreferencesKey("longest_session_videos")
        val LONGEST_SESSION_MS = longPreferencesKey("longest_session_ms")
        val ACTIVE_DATE_KEY = stringPreferencesKey("active_date_key")
        val WEEKLY_HISTORY_CSV = stringPreferencesKey("weekly_history_csv") // yyyy-MM-dd:total:ig:yt:tt:fb:sc
    }

    private fun platformCountKey(platform: ScrollPlatform) = intPreferencesKey("count_today_${platform.id}")
    private fun platformLimitKey(platform: ScrollPlatform) = intPreferencesKey("limit_${platform.id}")

    val configFlow: Flow<ScrollSenseConfig> = context.scrollSenseDataStore.data.map { prefs ->
        val limits = ScrollPlatform.entries.associateWith { p ->
            prefs[platformLimitKey(p)] ?: 60
        }
        ScrollSenseConfig(
            trackingEnabled = prefs[Keys.TRACKING_ENABLED] ?: false,
            restartProtection = prefs[Keys.RESTART_PROTECTION] ?: true,
            totalDailyLimit = prefs[Keys.TOTAL_DAILY_LIMIT] ?: 150,
            platformLimits = limits,
            reminderFrequencyVideos = prefs[Keys.REMINDER_FREQ] ?: 25,
            snoozeMinutes = prefs[Keys.SNOOZE_MINS] ?: 10,
            snoozedUntilMillis = prefs[Keys.SNOOZED_UNTIL] ?: 0L,
            floatingBarEnabled = prefs[Keys.FLOATING_BAR] ?: false,
            showAppIcon = prefs[Keys.SHOW_APP_ICON] ?: true,
            showScrollCount = prefs[Keys.SHOW_SCROLL_COUNT] ?: true,
            showMoodEmoji = prefs[Keys.SHOW_MOOD_EMOJI] ?: true,
            showLimitProgress = prefs[Keys.SHOW_LIMIT_PROGRESS] ?: true,
            minimizeToBubble = prefs[Keys.MINIMIZE_BUBBLE] ?: false,
            hideOutsideSupportedFeeds = prefs[Keys.HIDE_OUTSIDE_FEEDS] ?: true,
            moodThresholds = MoodThresholds(
                balancedMin = prefs[Keys.MOOD_BALANCED] ?: 50,
                tiredMin = prefs[Keys.MOOD_TIRED] ?: 100,
                overloadedMin = prefs[Keys.MOOD_OVERLOADED] ?: 150,
                restMin = prefs[Keys.MOOD_REST] ?: 200
            )
        )
    }

    val todayStatsFlow: Flow<DailyScrollStats> = context.scrollSenseDataStore.data.map { prefs ->
        val today = currentDateKey()
        val storedDate = prefs[Keys.ACTIVE_DATE_KEY] ?: today
        val counts = if (storedDate == today) {
            ScrollPlatform.entries.associateWith { p -> prefs[platformCountKey(p)] ?: 0 }
        } else {
            ScrollPlatform.entries.associateWith { 0 }
        }
        DailyScrollStats(
            dateKey = today,
            platformCounts = counts,
            sessionCount = if (storedDate == today) (prefs[Keys.SESSION_COUNT_TODAY] ?: 0) else 0,
            longestSessionVideos = if (storedDate == today) (prefs[Keys.LONGEST_SESSION_VIDEOS] ?: 0) else 0,
            longestSessionMillis = if (storedDate == today) (prefs[Keys.LONGEST_SESSION_MS] ?: 0L) else 0L
        )
    }

    val weeklyHistoryFlow: Flow<List<DailyScrollStats>> = context.scrollSenseDataStore.data.map { prefs ->
        parseWeeklyCsv(prefs[Keys.WEEKLY_HISTORY_CSV].orEmpty())
    }

    suspend fun updateConfig(transform: (ScrollSenseConfig) -> ScrollSenseConfig) {
        val current = configFlow.first()
        val updated = transform(current)
        context.scrollSenseDataStore.edit { prefs ->
            prefs[Keys.TRACKING_ENABLED] = updated.trackingEnabled
            prefs[Keys.RESTART_PROTECTION] = updated.restartProtection
            prefs[Keys.TOTAL_DAILY_LIMIT] = updated.totalDailyLimit
            updated.platformLimits.forEach { (p, lim) -> prefs[platformLimitKey(p)] = lim }
            prefs[Keys.REMINDER_FREQ] = updated.reminderFrequencyVideos
            prefs[Keys.SNOOZE_MINS] = updated.snoozeMinutes
            prefs[Keys.SNOOZED_UNTIL] = updated.snoozedUntilMillis
            prefs[Keys.FLOATING_BAR] = updated.floatingBarEnabled
            prefs[Keys.SHOW_APP_ICON] = updated.showAppIcon
            prefs[Keys.SHOW_SCROLL_COUNT] = updated.showScrollCount
            prefs[Keys.SHOW_MOOD_EMOJI] = updated.showMoodEmoji
            prefs[Keys.SHOW_LIMIT_PROGRESS] = updated.showLimitProgress
            prefs[Keys.MINIMIZE_BUBBLE] = updated.minimizeToBubble
            prefs[Keys.HIDE_OUTSIDE_FEEDS] = updated.hideOutsideSupportedFeeds
            prefs[Keys.MOOD_BALANCED] = updated.moodThresholds.balancedMin
            prefs[Keys.MOOD_TIRED] = updated.moodThresholds.tiredMin
            prefs[Keys.MOOD_OVERLOADED] = updated.moodThresholds.overloadedMin
            prefs[Keys.MOOD_REST] = updated.moodThresholds.restMin
        }
    }

    suspend fun recordConfirmedScroll(platform: ScrollPlatform, sessionVideos: Int, sessionDurationMs: Long): DailyScrollStats {
        val today = currentDateKey()
        context.scrollSenseDataStore.edit { prefs ->
            val storedDate = prefs[Keys.ACTIVE_DATE_KEY]
            if (storedDate != null && storedDate != today) {
                // Roll over previous day into 7-day history before resetting
                val prevMap = ScrollPlatform.entries.associateWith { p -> prefs[platformCountKey(p)] ?: 0 }
                val archiveEntry = buildHistoryLine(storedDate, prevMap)
                val existing = prefs[Keys.WEEKLY_HISTORY_CSV].orEmpty().split(";").filter { it.isNotBlank() }
                prefs[Keys.WEEKLY_HISTORY_CSV] = (existing + archiveEntry).takeLast(14).joinToString(";")
ScrollPlatform.entries.forEach { p -> prefs[platformCountKey(p)] = 0 }
prefs[Keys.SESSION_COUNT_TODAY] = 0
prefs[Keys.LONGEST_SESSION_VIDEOS] = 0
prefs[Keys.LONGEST_SESSION_MS] = 0L
}
prefs[Keys.ACTIVE_DATE_KEY] = today
val currentCount = prefs[platformCountKey(platform)] ?: 0
prefs[platformCountKey(platform)] = currentCount + 1
if (sessionVideos == 1) {
prefs[Keys.SESSION_COUNT_TODAY] = (prefs[Keys.SESSION_COUNT_TODAY] ?: 0) + 1
}
val prevLongestVideos = prefs[Keys.LONGEST_SESSION_VIDEOS] ?: 0
if (sessionVideos > prevLongestVideos) {
prefs[Keys.LONGEST_SESSION_VIDEOS] = sessionVideos
}
val prevLongestMs = prefs[Keys.LONGEST_SESSION_MS] ?: 0L
if (sessionDurationMs > prevLongestMs) {
prefs[Keys.LONGEST_SESSION_MS] = sessionDurationMs
}
}
return todayStatsFlow.first()
}
suspend fun resetAllHistory() {
context.scrollSenseDataStore.edit { prefs ->
ScrollPlatform.entries.forEach { p -> prefs[platformCountKey(p)] = 0 }
prefs[Keys.SESSION_COUNT_TODAY] = 0
prefs[Keys.LONGEST_SESSION_VIDEOS] = 0
prefs[Keys.LONGEST_SESSION_MS] = 0L
prefs[Keys.WEEKLY_HISTORY_CSV] = ""
}
}
companion object {
fun currentDateKey(nowMs: Long = System.currentTimeMillis()): String {
return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
}
fun evaluateMood(totalCount: Int, thresholds: MoodThresholds = MoodThresholds()): ScrollMood {
return when {
totalCount >= thresholds.restMin ->
ScrollMood("🥱", "Time to Rest", "You've scrolled past ${thresholds.restMin} videos. A short offline break will recharge your focus.")
totalCount >= thresholds.overloadedMin ->
ScrollMood("😵", "Overloaded", "Heavy short-video intake detected. Consider wrapping up your current feed.")
totalCount >= thresholds.tiredMin ->
ScrollMood("😐", "Getting Tired", "Noticeable feed momentum. Check in with how your eyes and focus feel.")
totalCount >= thresholds.balancedMin ->
ScrollMood("🙂", "Balanced", "Steady pace. Keep an eye on your daily target.")
else ->
ScrollMood("😊", "Fresh", "Mindful, low-volume scrolling so far today.")
}
}
fun shouldTriggerGentleInterruption(
totalToday: Int,
dailyLimit: Int,
reminderFrequency: Int,
nowMs: Long,
snoozedUntilMs: Long
): Boolean {
if (dailyLimit <= 0 || totalToday < dailyLimit) return false
if (nowMs < snoozedUntilMs) return false
val overLimit = totalToday - dailyLimit
val freq = reminderFrequency.coerceAtLeast(5)
return overLimit == 0 || (overLimit % freq == 0)
}
private fun buildHistoryLine(dateKey: String, counts: Map<ScrollPlatform, Int>): String {
val ig = counts[ScrollPlatform.INSTAGRAM_REELS] ?: 0
val yt = counts[ScrollPlatform.YOUTUBE_SHORTS] ?: 0
val tt = counts[ScrollPlatform.TIKTOK] ?: 0
val fb = counts[ScrollPlatform.FACEBOOK_REELS] ?: 0
val sc = counts[ScrollPlatform.SNAPCHAT_SPOTLIGHT] ?: 0
return "$dateKey:$ig:$yt:$tt:$fb:$sc"
}
        fun parseWeeklyCsv(csv: String): List<DailyScrollStats> {
            return csv.split(";").filter { it.isNotBlank() }.mapNotNull { row ->
                val parts = row.split(":")
                if (parts.size == 6) {
                    val map = mapOf(
                        ScrollPlatform.INSTAGRAM_REELS to (parts[1].toIntOrNull() ?: 0),
                        ScrollPlatform.YOUTUBE_SHORTS to (parts[2].toIntOrNull() ?: 0),
                        ScrollPlatform.TIKTOK to (parts[3].toIntOrNull() ?: 0),
                        ScrollPlatform.FACEBOOK_REELS to (parts[4].toIntOrNull() ?: 0),
                        ScrollPlatform.SNAPCHAT_SPOTLIGHT to (parts[5].toIntOrNull() ?: 0)
                    )
                    DailyScrollStats(parts[0], map, 0, 0, 0L)
                } else null
            }
        }

}
}