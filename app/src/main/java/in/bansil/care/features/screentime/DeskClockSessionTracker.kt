package `in`.bansil.care.features.screentime

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.deskClockSessionStore by preferencesDataStore(name = "bansilcare_deskclock_sessions")

object DeskClockSessionTracker {
    private val SESSIONS_KEY = stringPreferencesKey("recorded_sessions_csv")
    private var activeSessionStartMs: Long? = null

    fun onDeskClockStarted(nowMs: Long = System.currentTimeMillis()) {
        if (activeSessionStartMs == null) {
            activeSessionStartMs = nowMs
        }
    }

    suspend fun onDeskClockStopped(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val start = activeSessionStartMs ?: return
        activeSessionStartMs = null
        if (nowMs <= start) return

        context.deskClockSessionStore.edit { prefs ->
            val existing = prefs[SESSIONS_KEY].orEmpty()
            val updated = (existing.split(";").filter { it.isNotBlank() } + "$start:$nowMs")
                .takeLast(200)
                .joinToString(";")
            prefs[SESSIONS_KEY] = updated
        }
    }

    suspend fun getDeskClockDurationInWindow(
        context: Context,
        windowStartMs: Long,
        windowEndMs: Long
    ): Long {
        val raw = context.deskClockSessionStore.data.first()[SESSIONS_KEY].orEmpty()
        val pairs = raw.split(";").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val s = parts[0].toLongOrNull()
                val e = parts[1].toLongOrNull()
                if (s != null && e != null && e > s) s to e else null
            } else null
        }.toMutableList()

        activeSessionStartMs?.let { openStart ->
            if (windowEndMs > openStart) pairs.add(openStart to windowEndMs)
        }

        return calculateOverlappingMillis(pairs, windowStartMs, windowEndMs)
    }

    fun calculateOverlappingMillis(
        sessions: List<Pair<Long, Long>>,
        windowStartMs: Long,
        windowEndMs: Long
    ): Long {
        var total = 0L
        for ((start, end) in sessions) {
            val overlapStart = maxOf(start, windowStartMs)
            val overlapEnd = minOf(end, windowEndMs)
            if (overlapEnd > overlapStart) {
                total += (overlapEnd - overlapStart)
            }
        }
        return total
    }
}