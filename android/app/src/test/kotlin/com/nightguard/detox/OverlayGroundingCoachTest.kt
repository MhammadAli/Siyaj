package com.nightguard.detox

import com.nightguard.detox.platform.overlay.OverlayGroundingCoach
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayGroundingCoachTest {

    @Test
    fun `breathing cycle follows 4s inhale, 4s hold, 6s exhale and wraps every 14 seconds`() {
        val startInhale = OverlayGroundingCoach.frameForElapsedSeconds(0)
        assertEquals("Breathe in • 4s", startInhale.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.INHALE, startInhale.phase)
        assertTrue(startInhale.isInhale)

        val endInhale = OverlayGroundingCoach.frameForElapsedSeconds(3)
        assertEquals("Breathe in • 1s", endInhale.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.INHALE, endInhale.phase)
        assertTrue(endInhale.isInhale)

        val startHold = OverlayGroundingCoach.frameForElapsedSeconds(4)
        assertEquals("Hold gently • 4s", startHold.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.HOLD, startHold.phase)
        assertFalse(startHold.isInhale)

        val endHold = OverlayGroundingCoach.frameForElapsedSeconds(7)
        assertEquals("Hold gently • 1s", endHold.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.HOLD, endHold.phase)
        assertFalse(endHold.isInhale)

        val startExhale = OverlayGroundingCoach.frameForElapsedSeconds(8)
        assertEquals("Breathe out • 6s", startExhale.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.EXHALE, startExhale.phase)
        assertFalse(startExhale.isInhale)

        val endExhale = OverlayGroundingCoach.frameForElapsedSeconds(13)
        assertEquals("Breathe out • 1s", endExhale.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.EXHALE, endExhale.phase)
        assertFalse(endExhale.isInhale)

        val wrapped = OverlayGroundingCoach.frameForElapsedSeconds(14)
        assertEquals("Breathe in • 4s", wrapped.breathingCue)
        assertEquals(OverlayGroundingCoach.BreathPhase.INHALE, wrapped.phase)
        assertTrue(wrapped.isInhale)
    }

    @Test
    fun `rotates grounding prompts every 20 seconds and clamps negative input`() {
        val neg = OverlayGroundingCoach.frameForElapsedSeconds(-5)
        assertEquals(OverlayGroundingCoach.PROMPTS[0], neg.prompt)
        assertEquals("Breathe in • 4s", neg.breathingCue)

        assertEquals(
            OverlayGroundingCoach.PROMPTS[0],
            OverlayGroundingCoach.frameForElapsedSeconds(19).prompt
        )
        assertEquals(
            OverlayGroundingCoach.PROMPTS[1],
            OverlayGroundingCoach.frameForElapsedSeconds(20).prompt
        )
        assertEquals(
            OverlayGroundingCoach.PROMPTS[0],
            OverlayGroundingCoach.frameForElapsedSeconds(20L * OverlayGroundingCoach.PROMPTS.size).prompt
        )
    }
}
