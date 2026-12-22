package com.nightguard.detox

import com.nightguard.detox.platform.accessibility.AntiTamperGuard
import com.nightguard.detox.platform.accessibility.AntiTamperRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AntiTamperGuardTest {

    private val guard = AntiTamperGuard()

    @Test
    fun `isTamperRelevantPackage skips normal browsers, social, and messaging apps`() {
        val normalPackages = listOf(
            null,
            "",
            "com.twitter.android",
            "com.brave.browser",
            "com.android.chrome",
            "com.whatsapp",
            "com.instagram.android"
        )
        for (pkg in normalPackages) {
            assertFalse("Expected $pkg to be skipped", guard.isTamperRelevantPackage(pkg, preventUninstallEnabled = true))
        }
    }

    @Test
    fun `when preventUninstall is OFF only settings and permission controllers are inspected`() {
        assertTrue(guard.isTamperRelevantPackage("com.android.settings", preventUninstallEnabled = false))
        assertTrue(guard.isTamperRelevantPackage("com.google.android.permissioncontroller", preventUninstallEnabled = false))
        assertTrue(guard.isTamperRelevantPackage("com.android.permissioncontroller", preventUninstallEnabled = false))

        val uninstallPackages = listOf(
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.android.vending",
            "com.huawei.appmarket",
            "com.huawei.android.launcher",
            "com.google.android.apps.nexuslauncher"
        )
        for (pkg in uninstallPackages) {
            assertFalse(
                "Expected $pkg to allow uninstall when Prevent Uninstall is OFF",
                guard.isTamperRelevantPackage(pkg, preventUninstallEnabled = false)
            )
            assertTrue(
                "Expected $pkg to be guarded when Prevent Uninstall is ON",
                guard.isTamperRelevantPackage(pkg, preventUninstallEnabled = true)
            )
        }
    }

    @Test
    fun `when preventUninstall is ON matches settings, installers, systemui, OEM managers, and launchers`() {
        val sensitivePackages = listOf(
            "com.android.settings",
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
            "com.android.vending",
            "com.android.systemui",
            "com.huawei.systemmanager",
            "com.huawei.appmarket",
            "com.miui.securitycenter",
            "com.samsung.android.lool",
            "com.huawei.android.launcher",
            "com.google.android.apps.nexuslauncher"
        )
        for (pkg in sensitivePackages) {
            assertTrue("Expected $pkg to be inspected", guard.isTamperRelevantPackage(pkg, preventUninstallEnabled = true))
        }
        assertTrue(
            guard.isTamperRelevantPackage(
                "com.example.custom",
                "com.android.systemui.user.ui.dialog.UserSwitchDialog",
                preventUninstallEnabled = true
            )
        )
    }

    @Test
    fun `anti-tamper rules match Siyaj and not Night Guard`() {
        assertTrue(AntiTamperRules.APP_NAME_TOKENS.contains("siyaj"))
        assertTrue(AntiTamperRules.ACCESSIBILITY_CONTEXT_TEXTS.contains("use siyaj"))
        assertTrue(AntiTamperRules.STOP_CONFIRMATION_TEXTS.contains("stop siyaj"))
        assertTrue(AntiTamperRules.STOP_CONFIRMATION_TEXTS.contains("turn off siyaj"))
        assertFalse(AntiTamperRules.APP_NAME_TOKENS.any { it.contains("night guard") || it.contains("night_guard") })
        assertFalse(AntiTamperRules.ACCESSIBILITY_CONTEXT_TEXTS.any { it.contains("night guard") || it.contains("night_guard") })
        assertFalse(AntiTamperRules.STOP_CONFIRMATION_TEXTS.any { it.contains("night guard") || it.contains("night_guard") })
    }
}
