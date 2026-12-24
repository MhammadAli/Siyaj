package com.nightguard.detox

import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine.RepeatBlockState
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine.StrikeOutcome
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine.StrikeSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatBlockCooldownEngineTest {

    private val baseWall = 1_700_000_000_000L
    private val baseElapsed = 1_000_000L

    private fun triggerCooldown(
        initialState: RepeatBlockState,
        startOffsetMs: Long
    ): Pair<RepeatBlockState, StrikeOutcome.CooldownTriggered> {
        var state = initialState
        var lastOutcome: StrikeOutcome? = null
        for (i in 0 until 5) {
            val offset = startOffsetMs + i * 15_000L
            val result = RepeatBlockCooldownEngine.recordStrike(
                state = state,
                nowWallMs = baseWall + offset,
                nowElapsedMs = baseElapsed + offset
            )
            state = result.first
            lastOutcome = result.second
        }
        return state to (lastOutcome as StrikeOutcome.CooldownTriggered)
    }

    @Test
    fun `strikes 1 to 3 are normal, strike 4 warns, strike 5 triggers 5m cooldown`() {
        var state = RepeatBlockState()

        for (i in 1..3) {
            val offset = (i - 1) * 15_000L
            val (next, outcome) = RepeatBlockCooldownEngine.recordStrike(
                state,
                baseWall + offset,
                baseElapsed + offset
            )
            state = next
            val recorded = outcome as StrikeOutcome.StrikeRecorded
            assertEquals(i, recorded.strikeCount)
            assertEquals(5 - i, recorded.strikesRemaining)
            assertFalse(recorded.isWarning)
            assertEquals(5, recorded.nextCooldownMinutes)
        }

        val (after4, outcome4) = RepeatBlockCooldownEngine.recordStrike(
            state,
            baseWall + 45_000L,
            baseElapsed + 45_000L
        )
        state = after4
        val warn = outcome4 as StrikeOutcome.StrikeRecorded
        assertEquals(4, warn.strikeCount)
        assertEquals(1, warn.strikesRemaining)
        assertTrue(warn.isWarning)
        assertEquals(5, warn.nextCooldownMinutes)
        assertEquals(
            "Warning: 4 of 5 recent blocks. 1 more triggers a 5-minute cool-down.",
            RepeatBlockCooldownEngine.formatWarningSubtitle(warn.strikeCount, warn.nextCooldownMinutes)
        )

        val (after5, outcome5) = RepeatBlockCooldownEngine.recordStrike(
            state,
            baseWall + 60_000L,
            baseElapsed + 60_000L
        )
        val triggered = outcome5 as StrikeOutcome.CooldownTriggered
        assertEquals(5L * 60_000L, triggered.durationMs)
        assertEquals(5, triggered.durationMinutes)
        assertEquals(1, triggered.escalationLevel)
        assertTrue(after5.strikes.isEmpty())
        assertNotNull(after5.activeCooldownAnchor)
    }

    @Test
    fun `deduplicates rapid events under 10s and preserves strike 4 warning count`() {
        var state = RepeatBlockState()
        for (i in 0 until 4) {
            val offset = i * 10_000L
            state = RepeatBlockCooldownEngine.recordStrike(
                state,
                baseWall + offset,
                baseElapsed + offset
            ).first
        }

        val (dedupedState, dedupOutcome) = RepeatBlockCooldownEngine.recordStrike(
            state,
            baseWall + 39_999L,
            baseElapsed + 39_999L
        )
        val dedup = dedupOutcome as StrikeOutcome.Deduplicated
        assertEquals(4, dedup.strikeCount)
        assertEquals(5, dedup.nextCooldownMinutes)
        assertEquals(4, dedupedState.strikes.size)

        val (_, triggerOutcome) = RepeatBlockCooldownEngine.recordStrike(
            dedupedState,
            baseWall + 40_000L,
            baseElapsed + 40_000L
        )
        assertTrue(triggerOutcome is StrikeOutcome.CooldownTriggered)
    }

    @Test
    fun `prunes strikes outside 5-minute rolling window`() {
        var state = RepeatBlockState()
        // Strike 1 at t = 0
        state = RepeatBlockCooldownEngine.recordStrike(state, baseWall, baseElapsed).first
        // Strikes 2, 3, 4 at t = 60s, 120s, 180s
        state = RepeatBlockCooldownEngine.recordStrike(state, baseWall + 60_000L, baseElapsed + 60_000L).first
        state = RepeatBlockCooldownEngine.recordStrike(state, baseWall + 120_000L, baseElapsed + 120_000L).first
        state = RepeatBlockCooldownEngine.recordStrike(state, baseWall + 180_000L, baseElapsed + 180_000L).first

        // At t = 300s (exactly 5m after Strike 1), Strike 1 expires so this counts as Strike 4
        val (_, outcome) = RepeatBlockCooldownEngine.recordStrike(
            state,
            baseWall + 300_000L,
            baseElapsed + 300_000L
        )
        val recorded = outcome as StrikeOutcome.StrikeRecorded
        assertEquals(4, recorded.strikeCount)
        assertTrue(recorded.isWarning)
    }

    @Test
    fun `returns AlreadyInCooldown while active and does not record extra strikes`() {
        val (cooldownState, _) = triggerCooldown(RepeatBlockState(), 0L)

        val (after, outcome) = RepeatBlockCooldownEngine.recordStrike(
            cooldownState,
            baseWall + 90_000L,
            baseElapsed + 90_000L
        )
        val already = outcome as StrikeOutcome.AlreadyInCooldown
        assertEquals(5, already.cooldownDurationMinutes)
        assertEquals(4L * 60_000L + 30_000L, already.remainingMs)
        assertTrue(after.strikes.isEmpty())
    }

    @Test
    fun `resists forward wall-clock jumps within the same boot session`() {
        val (cooldownState, _) = triggerCooldown(RepeatBlockState(), 0L)
        // Triggered at offset = 60_000L; jump wall clock forward 10 days while elapsed moves only 1 minute
        val forgedWall = baseWall + 10L * 24L * 60L * 60L * 1_000L
        val realElapsed = baseElapsed + 120_000L

        val reconciled = RepeatBlockCooldownEngine.reconcile(cooldownState, forgedWall, realElapsed)
        assertNotNull(reconciled.activeCooldownAnchor)
        assertEquals(
            4L * 60_000L,
            RepeatBlockCooldownEngine.remainingCooldownMs(reconciled, forgedWall, realElapsed)
        )

        // Strike timestamps also resist wall-clock jump
        val strikeState = RepeatBlockCooldownEngine.recordStrike(
            RepeatBlockState(),
            baseWall,
            baseElapsed
        ).first
        val strikeReconciled = RepeatBlockCooldownEngine.reconcile(
            strikeState,
            forgedWall,
            baseElapsed + 30_000L
        )
        assertEquals(1, strikeReconciled.strikes.size)
    }

    @Test
    fun `handles device reboot fallback accurately when elapsedRealtime resets`() {
        val (cooldownState, _) = triggerCooldown(RepeatBlockState(), 0L)
        // Triggered at t = 60s. Reboot happens at t = 180s (2 minutes into 5-minute cooldown).
        val afterRebootWall = baseWall + 180_000L
        val afterRebootElapsed = 10_000L

        val reanchored = RepeatBlockCooldownEngine.reconcile(
            cooldownState,
            afterRebootWall,
            afterRebootElapsed
        )
        assertNotNull(reanchored.activeCooldownAnchor)
        assertEquals(
            3L * 60_000L,
            RepeatBlockCooldownEngine.remainingCooldownMs(reanchored, afterRebootWall, afterRebootElapsed)
        )

        // After remaining 3 minutes monotonically, cooldown ends cleanly
        val doneElapsed = afterRebootElapsed + 3L * 60_000L
        val finished = RepeatBlockCooldownEngine.reconcile(reanchored, afterRebootWall + 180_000L, doneElapsed)
        assertNull(finished.activeCooldownAnchor)
        assertEquals(1, finished.escalationLevel)
        assertEquals(0L, RepeatBlockCooldownEngine.remainingCooldownMs(finished, afterRebootWall + 180_000L, doneElapsed))
    }

    @Test
    fun `escalates progressively 5m to 15m to 30m cap and warns with next duration`() {
        // 1st cooldown: 5m (triggered at offset 60s, ends at offset 360s)
        val (s1, o1) = triggerCooldown(RepeatBlockState(), 0L)
        assertEquals(5, o1.durationMinutes)
        assertEquals(1, o1.escalationLevel)

        // Strike 4 of 2nd cycle warns 15 minutes
        var s2 = RepeatBlockCooldownEngine.reconcile(s1, baseWall + 400_000L, baseElapsed + 400_000L)
        assertNull(s2.activeCooldownAnchor)
        for (i in 0 until 3) {
            s2 = RepeatBlockCooldownEngine.recordStrike(
                s2,
                baseWall + 420_000L + i * 15_000L,
                baseElapsed + 420_000L + i * 15_000L
            ).first
        }
        val (s2After4, warn2) = RepeatBlockCooldownEngine.recordStrike(
            s2,
            baseWall + 465_000L,
            baseElapsed + 465_000L
        )
        assertTrue((warn2 as StrikeOutcome.StrikeRecorded).isWarning)
        assertEquals(15, warn2.nextCooldownMinutes)

        // 2nd cooldown: 15m (triggered at offset 480s, ends at offset 1380s)
        val (s2Done, o2) = RepeatBlockCooldownEngine.recordStrike(
            s2After4,
            baseWall + 480_000L,
            baseElapsed + 480_000L
        )
        val triggered2 = o2 as StrikeOutcome.CooldownTriggered
        assertEquals(15, triggered2.durationMinutes)
        assertEquals(2, triggered2.escalationLevel)

        // 3rd cooldown: 30m (triggered at offset 1460s, ends at offset 3260s)
        val (s3Done, o3) = triggerCooldown(s2Done, 1_400_000L)
        assertEquals(30, o3.durationMinutes)
        assertEquals(3, o3.escalationLevel)

        // 4th cooldown: capped at 30m
        val (_, o4) = triggerCooldown(s3Done, 3_300_000L)
        assertEquals(30, o4.durationMinutes)
        assertEquals(3, o4.escalationLevel)
    }

    @Test
    fun `resets escalation after 2 hours clean even when reconcile runs lazily well after expiry`() {
        // 1st cooldown triggers at t = 60s and ends at t = 360s
        val (s1, o1) = triggerCooldown(RepeatBlockState(), 0L)
        assertEquals(5, o1.durationMinutes)

        // Reconcile is NOT called until 2h 06m 00s after start (= exactly 2h clean after actual end at t=360s)
        val lazyOffset = 360_000L + RepeatBlockCooldownEngine.ESCALATION_RESET_CLEAN_MS
        val resetState = RepeatBlockCooldownEngine.reconcile(
            s1,
            baseWall + lazyOffset,
            baseElapsed + lazyOffset
        )
        assertNull(resetState.activeCooldownAnchor)
        assertEquals(0, resetState.escalationLevel)

        // Next cooldown should be back to 5 minutes
        val (_, nextTrigger) = triggerCooldown(resetState, lazyOffset + 10_000L)
        assertEquals(5, nextTrigger.durationMinutes)
        assertEquals(1, nextTrigger.escalationLevel)
    }

    @Test
    fun `serializes and deserializes strikes safely ignoring malformed entries`() {
        val original = listOf(
            StrikeSample(wallMs = 1_700_000_000_000L, elapsedMs = 123_456L),
            StrikeSample(wallMs = 1_700_000_015_000L, elapsedMs = 138_456L)
        )
        val serialized = RepeatBlockCooldownEngine.serializeStrikes(original)
        assertEquals(original, RepeatBlockCooldownEngine.deserializeStrikes(serialized))

        val noisy = "badtoken,,:100,200:,1700000000000:123456,not:numbers,1700000015000:138456"
        assertEquals(original, RepeatBlockCooldownEngine.deserializeStrikes(noisy))
        assertTrue(RepeatBlockCooldownEngine.deserializeStrikes(null).isEmpty())
        assertTrue(RepeatBlockCooldownEngine.deserializeStrikes("   ").isEmpty())
    }
}
