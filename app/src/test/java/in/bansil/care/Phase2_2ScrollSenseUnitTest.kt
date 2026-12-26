package `in`.bansil.care

import `in`.bansil.care.features.scrollsense.DailyScrollStats
import `in`.bansil.care.features.scrollsense.ScrollPlatform
import `in`.bansil.care.features.scrollsense.ScrollSenseRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2_2ScrollSenseUnitTest {

    @Test
    fun moodThresholdsEvaluateAccurateEmojiAndLabels() {
        assertEquals("😊", ScrollSenseRepository.evaluateMood(0).emoji)
        assertEquals("Fresh", ScrollSenseRepository.evaluateMood(49).label)
        assertEquals("🙂", ScrollSenseRepository.evaluateMood(50).emoji)
        assertEquals("😐", ScrollSenseRepository.evaluateMood(100).emoji)
        assertEquals("😵", ScrollSenseRepository.evaluateMood(150).emoji)
        assertEquals("🥱", ScrollSenseRepository.evaluateMood(200).emoji)
    }

    @Test
    fun gentleInterruptionRespectsDailyLimitSnoozeAndFrequency() {
        val now = 1_000_000L
        // Below limit -> never triggers
        assertFalse(ScrollSenseRepository.shouldTriggerGentleInterruption(49, 50, 25, now, 0L))
        // At exact limit -> triggers
        assertTrue(ScrollSenseRepository.shouldTriggerGentleInterruption(50, 50, 25, now, 0L))
        // During active snooze -> suppressed
        assertFalse(ScrollSenseRepository.shouldTriggerGentleInterruption(50, 50, 25, now, now + 60_000L))
        // After snooze at next interval (50 + 25 = 75) -> triggers
        assertTrue(ScrollSenseRepository.shouldTriggerGentleInterruption(75, 50, 25, now + 120_000L, now + 60_000L))
    }

    @Test
    fun dailyScrollStatsSumsAllSupportedPlatformsAndEstimatedTime() {
        val stats = DailyScrollStats(
            dateKey = "2026-12-26",
            platformCounts = mapOf(
                ScrollPlatform.INSTAGRAM_REELS to 10, // 10 * 18s = 180s
                ScrollPlatform.YOUTUBE_SHORTS to 5    // 5 * 22s = 110s
            ),
            sessionCount = 2,
            longestSessionVideos = 10,
            longestSessionMillis = 180_000L
        )
        assertEquals(15, stats.totalVideos)
        assertEquals(290L, stats.estimatedViewingSeconds)
    }
}
