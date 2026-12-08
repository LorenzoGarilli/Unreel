package app.unreel.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SavedTimeTest {
    @Test fun onlyDailyKeysOlderThanThirtyDaysAreStale() {
        val today = java.time.LocalDate.of(2026, 12, 8)
        val keys = listOf(
            "d_2026-12-08_reels", "d_2026-11-08_apps",  // today, exactly 30 days ago: kept
            "d_2026-11-07_reels", "d_2025-01-01_apps",  // older: dropped
            "total_reels", "d_bad_key", "sec_per_reel",  // not daily counters: kept
        )
        org.junit.Assert.assertEquals(
            listOf("d_2026-11-07_reels", "d_2025-01-01_apps"),
            app.unreel.data.staleDayKeys(keys, today),
        )
    }

    @Test fun reelsAreMultipliedByAverage() {
        assertEquals(0L, savedSeconds(0, 0, 20, 5))
        assertEquals(20L, savedSeconds(1, 0, 20, 5))
        assertEquals(200L, savedSeconds(10, 0, 20, 5))
        assertEquals(300L, savedSeconds(10, 0, 30, 5))
    }

    @Test fun appsAddTheirMinutes() {
        assertEquals(2 * 20L + 3 * 5 * 60L, savedSeconds(2, 3, 20, 5))
    }

    @Test fun pauseEndsByItself() {
        val s = Settings(pausedUntil = 10_000)
        assertEquals(true, s.isPaused(9_999))
        assertEquals(false, s.isPaused(10_000))
        assertEquals(false, Settings().isPaused(0))
    }

    @Test fun formatsSmallAndLargeDurations() {
        assertEquals("0 min", formatDuration(0))
        assertEquals("40 s", formatDuration(40))
        assertEquals("1 min", formatDuration(60))
        assertEquals("3 min 20 s", formatDuration(200))
        assertEquals("12 min", formatDuration(12 * 60 + 30))
        assertEquals("2 h 5 min", formatDuration(2 * 3600 + 5 * 60))
        assertEquals("1 h", formatDuration(3600))
    }
}
