package com.nightguard.detox

import com.nightguard.detox.domain.engine.BlockInsightsTracker
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockInsightsTrackerTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun millisUtc(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance(utc).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `records all 5 sources and 4 time periods accurately and detects peakPeriod`() {
        var buckets = emptyMap<String, BlockInsightsTracker.DailyBucket>()

        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 20, 8),
            BlockInsightsTracker.SOURCE_APP,
            utc
        )
        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 21, 14),
            BlockInsightsTracker.SOURCE_SOCIAL,
            utc
        )
        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 22, 19),
            BlockInsightsTracker.SOURCE_TAMPER,
            utc
        )
        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 23, 22),
            BlockInsightsTracker.SOURCE_CONTENT,
            utc
        )
        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 24, 2),
            BlockInsightsTracker.SOURCE_AI,
            utc
        )

        val snapshot = BlockInsightsTracker.buildSnapshot(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 24, 10),
            utc
        )

        assertEquals(7, snapshot.days.size)
        assertEquals("2026-12-18", snapshot.days.first().first)
        assertEquals("2026-12-24", snapshot.days.last().first)
        assertEquals(1, snapshot.byCategory[BlockInsightsTracker.SOURCE_CONTENT])
        assertEquals(1, snapshot.byCategory[BlockInsightsTracker.SOURCE_SOCIAL])
        assertEquals(1, snapshot.byCategory[BlockInsightsTracker.SOURCE_AI])
        assertEquals(1, snapshot.byCategory[BlockInsightsTracker.SOURCE_APP])
        assertEquals(1, snapshot.byCategory[BlockInsightsTracker.SOURCE_TAMPER])
        assertEquals(1, snapshot.byPeriod[BlockInsightsTracker.PERIOD_MORNING])
        assertEquals(1, snapshot.byPeriod[BlockInsightsTracker.PERIOD_AFTERNOON])
        assertEquals(1, snapshot.byPeriod[BlockInsightsTracker.PERIOD_EVENING])
        assertEquals(2, snapshot.byPeriod[BlockInsightsTracker.PERIOD_NIGHT])
        assertEquals(BlockInsightsTracker.PERIOD_NIGHT, snapshot.peakPeriod)
    }

    @Test
    fun `prunes buckets older than 7 rolling days and returns empty peakPeriod when quiet`() {
        var buckets = emptyMap<String, BlockInsightsTracker.DailyBucket>()
        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            millisUtc(2026, Calendar.DECEMBER, 10, 23),
            BlockInsightsTracker.SOURCE_CONTENT,
            utc
        )
        val nowMs = millisUtc(2026, Calendar.DECEMBER, 24, 12)
        buckets = BlockInsightsTracker.recordEvent(
            buckets,
            nowMs,
            BlockInsightsTracker.SOURCE_SOCIAL,
            utc
        )
        assertEquals(1, buckets.size)
        assertTrue(buckets.containsKey("2026-12-24"))

        val emptySnapshot = BlockInsightsTracker.buildSnapshot(emptyMap(), nowMs, utc)
        assertEquals(7, emptySnapshot.days.size)
        assertEquals("", emptySnapshot.peakPeriod)
        assertEquals(0, emptySnapshot.days.sumOf { it.second })
    }

    @Test
    fun `clean streak resets only on content and ai sources`() {
        assertTrue(BlockInsightsTracker.shouldResetCleanStreak(BlockInsightsTracker.SOURCE_CONTENT))
        assertTrue(BlockInsightsTracker.shouldResetCleanStreak(BlockInsightsTracker.SOURCE_AI))
        assertFalse(BlockInsightsTracker.shouldResetCleanStreak(BlockInsightsTracker.SOURCE_SOCIAL))
        assertFalse(BlockInsightsTracker.shouldResetCleanStreak(BlockInsightsTracker.SOURCE_APP))
        assertFalse(BlockInsightsTracker.shouldResetCleanStreak(BlockInsightsTracker.SOURCE_TAMPER))
    }

    @Test
    fun `daysBetweenDayKeys is DST-safe and handles invalid or future anchors`() {
        // Spring forward boundary across March 2026
        assertEquals(2, BlockInsightsTracker.daysBetweenDayKeys("2026-03-07", "2026-03-09"))
        // Fall back boundary across November 2026
        assertEquals(2, BlockInsightsTracker.daysBetweenDayKeys("2026-10-31", "2026-11-02"))
        assertEquals(0, BlockInsightsTracker.daysBetweenDayKeys("2026-12-24", "2026-12-24"))
        assertEquals(0, BlockInsightsTracker.daysBetweenDayKeys("2026-12-25", "2026-12-24"))
        assertEquals(0, BlockInsightsTracker.daysBetweenDayKeys(null, "2026-12-24"))
        assertEquals(0, BlockInsightsTracker.daysBetweenDayKeys("bad-date", "2026-12-24"))
    }

    @Test
    fun `serializes and deserializes buckets safely ignoring malformed lines`() {
        val original = BlockInsightsTracker.recordEvent(
            emptyMap(),
            millisUtc(2026, Calendar.DECEMBER, 24, 23),
            BlockInsightsTracker.SOURCE_AI,
            utc
        )
        val raw = BlockInsightsTracker.serialize(original)
        assertEquals(original, BlockInsightsTracker.deserialize(raw))

        val noisy = "invalid\nbad|1|2|3|4|5|6|7|8|9\n2026-12-24|0|0|1|0|0|0|0|0|1\n2026-12-23|x|0|0|0|0|0|0|0|0"
        val parsed = BlockInsightsTracker.deserialize(noisy)
        assertEquals(original, parsed)
        assertTrue(BlockInsightsTracker.deserialize(null).isEmpty())
    }
}
