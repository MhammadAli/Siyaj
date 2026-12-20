package com.nightguard.detox

import com.nightguard.detox.domain.engine.CooldownState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CooldownStateTest {

    @Test
    fun `24h category cooldown resists wall-clock jumps within the same boot session`() {
        val startWall = 1_700_000_000_000L
        val startElapsed = 500_000L
        val anchor = CooldownState.start(
            durationMs = CooldownState.CATEGORY_DISABLE_COOLDOWN_MS,
            nowWallMs = startWall,
            nowElapsedMs = startElapsed
        )

        // User jumps wall clock forward by 10 days, while monotonic clock only moved 1 hour
        val forgedWall = startWall + 10L * 24L * 60L * 60L * 1_000L
        val realElapsed = startElapsed + 60L * 60L * 1_000L
        val remaining = CooldownState.evaluateRemainingMs(anchor, forgedWall, realElapsed)

        assertEquals(23L * 60L * 60L * 1_000L, remaining)
    }

    @Test
    fun `72h prevent-uninstall cooldown expires only after 72h elapsed and handles reboot fallback`() {
        val startWall = 1_700_000_000_000L
        val startElapsed = 1_000_000L
        val anchor = CooldownState.start(
            durationMs = CooldownState.PREVENT_UNINSTALL_COOLDOWN_MS,
            nowWallMs = startWall,
            nowElapsedMs = startElapsed
        )

        // Reboot occurred (nowElapsed < anchorElapsed) after 24h of wall time
        val afterRebootWall = startWall + 24L * 60L * 60L * 1_000L
        val afterRebootElapsed = 10_000L
        val reanchored = CooldownState.reanchor(anchor, afterRebootWall, afterRebootElapsed)
        assertNotNull(reanchored)
        assertEquals(48L * 60L * 60L * 1_000L, reanchored!!.remainingAtAnchorMs)

        // Remaining 48h completes monotonically
        val doneElapsed = afterRebootElapsed + 48L * 60L * 60L * 1_000L
        assertEquals(0L, CooldownState.evaluateRemainingMs(reanchored, afterRebootWall, doneElapsed))
        assertNull(CooldownState.reanchor(reanchored, afterRebootWall, doneElapsed))
    }

    @Test
    fun `blacklist removal cooldown constant is 24 hours`() {
        assertEquals(24L * 60L * 60L * 1_000L, CooldownState.BLACKLIST_REMOVAL_COOLDOWN_MS)
    }

    @Test
    fun `72h screen guard disable cooldown resists wall-clock jumps within the same boot session`() {
        assertEquals(72L * 60L * 60L * 1_000L, CooldownState.SCREEN_GUARD_DISABLE_COOLDOWN_MS)
        val startWall = 1_700_000_000_000L
        val startElapsed = 200_000L
        val anchor = CooldownState.start(
            durationMs = CooldownState.SCREEN_GUARD_DISABLE_COOLDOWN_MS,
            nowWallMs = startWall,
            nowElapsedMs = startElapsed
        )

        val forgedWall = startWall + 14L * 24L * 60L * 60L * 1_000L
        val realElapsed = startElapsed + 2L * 60L * 60L * 1_000L
        val remaining = CooldownState.evaluateRemainingMs(anchor, forgedWall, realElapsed)

        assertEquals(70L * 60L * 60L * 1_000L, remaining)
    }
}
