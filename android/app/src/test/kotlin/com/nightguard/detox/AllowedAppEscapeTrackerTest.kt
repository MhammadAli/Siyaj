package com.nightguard.detox

import com.nightguard.detox.platform.overlay.AllowedAppEscapeTracker
import com.nightguard.detox.platform.overlay.EscapeAction
import com.nightguard.detox.platform.overlay.EscapeState
import com.nightguard.detox.platform.overlay.SessionUtilityPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowedAppEscapeTrackerTest {

    @Test
    fun `stays allowed during launch grace then immediately restores overlay upon exiting allowed app`() {
        val tracker = AllowedAppEscapeTracker(launchGraceMs = 3_500L)
        tracker.beginLaunch(
            allowedPackages = setOf("com.google.android.deskclock", "com.google.android.dialer"),
            nowMs = 1_000L
        )
        assertEquals(EscapeState.LAUNCHING, tracker.state)

        // Pre-existing app briefly still reported during launch transition.
        assertEquals(
            EscapeAction.STAY_ALLOWED,
            tracker.onForegroundPackage("com.instagram.android", nowMs = 1_100L)
        )
        assertEquals(EscapeState.LAUNCHING, tracker.state)

        // User enters the allowed Clock app.
        assertEquals(
            EscapeAction.STAY_ALLOWED,
            tracker.onForegroundPackage("com.google.android.deskclock", nowMs = 1_400L)
        )
        assertEquals(EscapeState.IN_ALLOWED_APP, tracker.state)
        assertEquals("com.google.android.deskclock", tracker.currentAllowedPackage)

        // Exiting to launcher immediately restores the Detox overlay.
        assertEquals(
            EscapeAction.RESTORE_OVERLAY,
            tracker.onForegroundPackage("com.google.android.apps.nexuslauncher", nowMs = 5_000L)
        )
        assertEquals(EscapeState.LOCKED, tracker.state)
        assertFalse(tracker.isEscapeActive)
    }

    @Test
    fun `allows seamless transition from contacts to dialer to OEM incallui and restores on exit`() {
        val tracker = AllowedAppEscapeTracker(launchGraceMs = 3_500L)
        tracker.beginLaunch(
            allowedPackages = setOf("com.google.android.contacts", "com.google.android.dialer"),
            nowMs = 0L
        )

        assertEquals(
            EscapeAction.STAY_ALLOWED,
            tracker.onForegroundPackage("com.google.android.contacts", nowMs = 200L)
        )
        assertEquals(EscapeState.IN_ALLOWED_APP, tracker.state)

        assertEquals(
            EscapeAction.STAY_ALLOWED,
            tracker.onForegroundPackage("com.google.android.dialer", nowMs = 1_000L)
        )
        assertEquals(
            EscapeAction.STAY_ALLOWED,
            tracker.onForegroundPackage("com.samsung.android.incallui", nowMs = 2_000L)
        )
        assertEquals("com.samsung.android.incallui", tracker.currentAllowedPackage)

        assertEquals(
            EscapeAction.RESTORE_OVERLAY,
            tracker.onForegroundPackage("com.android.chrome", nowMs = 3_000L)
        )
        assertEquals(EscapeState.LOCKED, tracker.state)
    }

    @Test
    fun `restores overlay if allowed app never appears before launch grace timeout`() {
        val tracker = AllowedAppEscapeTracker(launchGraceMs = 3_500L)
        tracker.beginLaunch(
            allowedPackages = setOf("com.google.android.deskclock"),
            nowMs = 1_000L
        )

        assertEquals(EscapeAction.STAY_ALLOWED, tracker.onTick(nowMs = 4_499L))
        assertEquals(EscapeState.LAUNCHING, tracker.state)

        assertEquals(EscapeAction.RESTORE_OVERLAY, tracker.onTick(nowMs = 4_500L))
        assertEquals(EscapeState.LOCKED, tracker.state)
    }

    @Test
    fun `screen off restores overlay for clock and contacts but keeps active call accessible`() {
        val dialerPackages = setOf("com.google.android.dialer")
        val allowed = setOf(
            "com.google.android.deskclock",
            "com.google.android.contacts",
            "com.google.android.dialer"
        )

        // Clock -> screen off re-locks.
        val clockTracker = AllowedAppEscapeTracker()
        clockTracker.beginLaunch(allowed, nowMs = 0L)
        clockTracker.onForegroundPackage("com.google.android.deskclock", nowMs = 100L)
        assertEquals(EscapeAction.RESTORE_OVERLAY, clockTracker.onScreenOff(dialerPackages))
        assertEquals(EscapeState.LOCKED, clockTracker.state)

        // Contacts -> screen off re-locks.
        val contactsTracker = AllowedAppEscapeTracker()
        contactsTracker.beginLaunch(allowed, nowMs = 0L)
        contactsTracker.onForegroundPackage("com.google.android.contacts", nowMs = 100L)
        assertEquals(EscapeAction.RESTORE_OVERLAY, contactsTracker.onScreenOff(dialerPackages))
        assertEquals(EscapeState.LOCKED, contactsTracker.state)

        // Still launching -> screen off re-locks.
        val launchingTracker = AllowedAppEscapeTracker()
        launchingTracker.beginLaunch(allowed, nowMs = 0L)
        assertEquals(EscapeAction.RESTORE_OVERLAY, launchingTracker.onScreenOff(dialerPackages))
        assertEquals(EscapeState.LOCKED, launchingTracker.state)

        // Dialer -> stays open (proximity sensor / screen off during call).
        val dialerTracker = AllowedAppEscapeTracker()
        dialerTracker.beginLaunch(allowed, nowMs = 0L)
        dialerTracker.onForegroundPackage("com.google.android.dialer", nowMs = 100L)
        assertEquals(EscapeAction.STAY_ALLOWED, dialerTracker.onScreenOff(dialerPackages))
        assertEquals(EscapeState.IN_ALLOWED_APP, dialerTracker.state)

        // InCallUI -> stays open.
        val callTracker = AllowedAppEscapeTracker()
        callTracker.beginLaunch(allowed, nowMs = 0L)
        callTracker.onForegroundPackage("com.android.incallui", nowMs = 100L)
        assertEquals(EscapeAction.STAY_ALLOWED, callTracker.onScreenOff(dialerPackages))
        assertEquals(EscapeState.IN_ALLOWED_APP, callTracker.state)
    }

    @Test
    fun `SessionUtilityPolicy matches core telecom, OEM incallui, and clock candidates strictly`() {
        val allowed = setOf("com.google.android.dialer", "com.google.android.deskclock")

        assertTrue(SessionUtilityPolicy.isAllowedDuringEscape("com.google.android.dialer", allowed))
        assertTrue(SessionUtilityPolicy.isAllowedDuringEscape("com.android.server.telecom", allowed))
        assertTrue(SessionUtilityPolicy.isAllowedDuringEscape("com.huawei.incallui", allowed))

        assertFalse(SessionUtilityPolicy.isAllowedDuringEscape("com.android.chrome", allowed))
        assertFalse(SessionUtilityPolicy.isAllowedDuringEscape("com.android.settings", allowed))
        assertFalse(SessionUtilityPolicy.isAllowedDuringEscape("com.whatsapp", allowed))
        assertFalse(SessionUtilityPolicy.isAllowedDuringEscape("com.android.launcher3", allowed))

        assertTrue(SessionUtilityPolicy.isClockPackageCandidate("com.sec.android.app.clockpackage"))
        assertTrue(SessionUtilityPolicy.isClockPackageCandidate("com.google.android.deskclock"))
        assertTrue(SessionUtilityPolicy.isClockPackageCandidate("com.huawei.deskclock"))
        assertTrue(SessionUtilityPolicy.isClockPackageCandidate("com.miui.clock"))
        assertTrue(SessionUtilityPolicy.isClockPackageCandidate("com.coloros.alarmclock"))

        assertFalse(SessionUtilityPolicy.isClockPackageCandidate("com.android.chrome"))
        assertFalse(SessionUtilityPolicy.isClockPackageCandidate("com.whatsapp"))
    }
}
