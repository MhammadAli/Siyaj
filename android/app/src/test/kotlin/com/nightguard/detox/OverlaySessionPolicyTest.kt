package com.nightguard.detox

import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.model.DetoxScheduleWindow
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import com.nightguard.detox.platform.overlay.OverlayLockMode
import com.nightguard.detox.platform.overlay.OverlaySessionPolicy
import com.nightguard.detox.platform.overlay.PenaltyCompletionAction
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlaySessionPolicyTest {

    private class FakeSettingsRepository(
        override var isActive: Boolean = false,
        override var quickLockEndTimeMillis: Long = 0L,
        private val windows: List<DetoxScheduleWindow> = emptyList(),
        private val repeatBlockCooldownRemainingMs: Long = 0L
    ) : DetoxSettingsRepository {
        override var startHour: Int = 0
        override var startMinute: Int = 0
        override var endHour: Int = 0
        override var endMinute: Int = 0
        override var isScheduled: Boolean = false
        override var isDatingBlockingEnabled: Boolean = false
        override var isAdultBlockingEnabled: Boolean = true
        override var isDrugsBlockingEnabled: Boolean = false
        override var isGamblingBlockingEnabled: Boolean = false
        override var isWhiteSpaceAllow: Boolean = true
        override var isNoVpnSafeSearchOn: Boolean = true
        override var isScreenGuardEnabled: Boolean = false
        override var isScreenGuardStrictMode: Boolean = false
        override var userWebsiteWhitelist: Set<String> = emptySet()
        override var userWhitelistWithoutExtension: Set<String> = emptySet()
        override var customUserBlockedWebsites: Set<String> = emptySet()
        override var customBlockedKeywords: Set<String> = emptySet()

        override fun getScheduleConfig(): DetoxScheduleConfig = DetoxScheduleConfig(
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            isScheduled = isScheduled,
            isActive = isActive
        )

        override fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
            this.startHour = startHour
            this.startMinute = startMinute
            this.endHour = endHour
            this.endMinute = endMinute
            this.isScheduled = true
        }

        override fun clearSchedule() {
            isScheduled = false
            isActive = false
            quickLockEndTimeMillis = 0L
        }

        override fun getScheduleWindows(): List<DetoxScheduleWindow> = windows

        override fun getRepeatBlockCooldownRemainingMillis(): Long = repeatBlockCooldownRemainingMs
    }

    private fun calendarAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun `returns RESUME_SESSION when scheduled window is active`() {
        val sameDayWindow = DetoxScheduleWindow(
            id = "focus",
            label = "Afternoon Focus",
            startHour = 13,
            startMinute = 0,
            endHour = 17,
            endMinute = 0,
            daysOfWeek = DetoxScheduleWindow.ALL_DAYS
        )
        val sameDaySettings = FakeSettingsRepository(
            isActive = true,
            windows = listOf(sameDayWindow)
        )
        val afternoon = calendarAt(2026, Calendar.DECEMBER, 20, 14, 30)

        assertTrue(OverlaySessionPolicy.hasActiveDetoxSession(sameDaySettings, afternoon))
        assertEquals(
            PenaltyCompletionAction.RESUME_SESSION,
            OverlaySessionPolicy.onPenaltyCompleted(sameDaySettings, afternoon)
        )

        val overnightWindow = DetoxScheduleWindow(
            id = "bedtime",
            label = "Bedtime Detox",
            startHour = 22,
            startMinute = 0,
            endHour = 7,
            endMinute = 0,
            daysOfWeek = DetoxScheduleWindow.ALL_DAYS
        )
        val overnightSettings = FakeSettingsRepository(
            isActive = true,
            windows = listOf(overnightWindow)
        )
        val lateNight = calendarAt(2026, Calendar.DECEMBER, 20, 23, 15)
        val earlyMorning = calendarAt(2026, Calendar.DECEMBER, 21, 3, 45)

        assertTrue(OverlaySessionPolicy.hasActiveDetoxSession(overnightSettings, lateNight))
        assertEquals(
            PenaltyCompletionAction.RESUME_SESSION,
            OverlaySessionPolicy.onPenaltyCompleted(overnightSettings, lateNight)
        )
        assertTrue(OverlaySessionPolicy.hasActiveDetoxSession(overnightSettings, earlyMorning))
        assertEquals(
            PenaltyCompletionAction.RESUME_SESSION,
            OverlaySessionPolicy.onPenaltyCompleted(overnightSettings, earlyMorning)
        )
    }

    @Test
    fun `returns RESUME_SESSION when quick focus lock is active`() {
        val now = calendarAt(2026, Calendar.DECEMBER, 20, 16, 0)
        val settings = FakeSettingsRepository(
            isActive = true,
            quickLockEndTimeMillis = now.timeInMillis + 5 * 60_000L
        )

        assertTrue(OverlaySessionPolicy.hasActiveDetoxSession(settings, now))
        assertEquals(
            PenaltyCompletionAction.RESUME_SESSION,
            OverlaySessionPolicy.onPenaltyCompleted(settings, now)
        )
    }

    @Test
    fun `returns CLOSE_AND_GO_HOME when no session is active`() {
        val window = DetoxScheduleWindow(
            id = "focus",
            label = "Afternoon Focus",
            startHour = 13,
            startMinute = 0,
            endHour = 17,
            endMinute = 0,
            daysOfWeek = DetoxScheduleWindow.ALL_DAYS
        )
        val now = calendarAt(2026, Calendar.DECEMBER, 20, 14, 30)
        val settings = FakeSettingsRepository(
            isActive = false,
            quickLockEndTimeMillis = now.timeInMillis + 5 * 60_000L,
            windows = listOf(window)
        )

        assertFalse(OverlaySessionPolicy.hasActiveDetoxSession(settings, now))
        assertEquals(
            PenaltyCompletionAction.CLOSE_AND_GO_HOME,
            OverlaySessionPolicy.onPenaltyCompleted(settings, now)
        )
    }

    @Test
    fun `returns CLOSE_AND_GO_HOME when active flag is stale after session ended`() {
        val window = DetoxScheduleWindow(
            id = "bedtime",
            label = "Bedtime Detox",
            startHour = 22,
            startMinute = 0,
            endHour = 7,
            endMinute = 0,
            daysOfWeek = DetoxScheduleWindow.ALL_DAYS
        )
        val now = calendarAt(2026, Calendar.DECEMBER, 20, 12, 0)
        val settings = FakeSettingsRepository(
            isActive = true,
            quickLockEndTimeMillis = now.timeInMillis - 1_000L,
            windows = listOf(window)
        )

        assertFalse(OverlaySessionPolicy.hasActiveDetoxSession(settings, now))
        assertEquals(
            PenaltyCompletionAction.CLOSE_AND_GO_HOME,
            OverlaySessionPolicy.onPenaltyCompleted(settings, now)
        )
    }

    @Test
    fun `returns REPEAT_BLOCK_COOLDOWN and RESUME_COOLDOWN when cooldown active without detox session`() {
        val now = calendarAt(2026, Calendar.DECEMBER, 20, 14, 30)
        val settings = FakeSettingsRepository(
            isActive = false,
            repeatBlockCooldownRemainingMs = 5L * 60_000L
        )

        assertFalse(OverlaySessionPolicy.hasActiveDetoxSession(settings, now))
        assertTrue(OverlaySessionPolicy.hasActiveRepeatBlockCooldown(settings))
        assertTrue(OverlaySessionPolicy.hasActiveLock(settings, now))
        assertEquals(
            OverlayLockMode.REPEAT_BLOCK_COOLDOWN,
            OverlaySessionPolicy.currentLockMode(settings, now)
        )
        assertEquals(
            PenaltyCompletionAction.RESUME_COOLDOWN,
            OverlaySessionPolicy.onPenaltyCompleted(settings, now)
        )
    }

    @Test
    fun `prioritizes DETOX_SESSION over REPEAT_BLOCK_COOLDOWN when both are active`() {
        val now = calendarAt(2026, Calendar.DECEMBER, 20, 16, 0)
        val settings = FakeSettingsRepository(
            isActive = true,
            quickLockEndTimeMillis = now.timeInMillis + 10L * 60_000L,
            repeatBlockCooldownRemainingMs = 5L * 60_000L
        )

        assertTrue(OverlaySessionPolicy.hasActiveLock(settings, now))
        assertEquals(
            OverlayLockMode.DETOX_SESSION,
            OverlaySessionPolicy.currentLockMode(settings, now)
        )
        assertEquals(
            PenaltyCompletionAction.RESUME_SESSION,
            OverlaySessionPolicy.onPenaltyCompleted(settings, now)
        )
    }
}
