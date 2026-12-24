package com.nightguard.detox.platform.accessibility

import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.Locale

class AntiTamperGuard {

    companion object {
        private const val TAG = "AntiTamperGuard"
        private val ALWAYS_SENSITIVE_PACKAGES = setOf(
            AntiTamperRules.PKG_SETTINGS,
            AntiTamperRules.PKG_GOOGLE_PERMISSION_CONTROLLER,
            AntiTamperRules.PKG_ANDROID_PERMISSION_CONTROLLER
        )

        private val PREVENT_UNINSTALL_PACKAGES = setOf(
            AntiTamperRules.PKG_GOOGLE_INSTALLER,
            AntiTamperRules.PKG_ANDROID_INSTALLER,
            "com.android.vending",
            "com.android.systemui",
            "com.miui.securitycenter",
            "com.miui.securitycore",
            "com.samsung.android.lool",
            "com.huawei.systemmanager",
            "com.huawei.appmarket",
            "com.coloros.systemclone"
        )
    }

    fun isTamperRelevantPackage(
        packageName: String?,
        className: String? = null,
        preventUninstallEnabled: Boolean = false,
        hasActiveCooldown: Boolean = false
    ): Boolean {
        val pkg = packageName?.trim()?.lowercase(Locale.ROOT) ?: ""
        if (pkg in ALWAYS_SENSITIVE_PACKAGES) {
            return true
        }
        if (!preventUninstallEnabled) {
            return false
        }
        if (pkg in PREVENT_UNINSTALL_PACKAGES || pkg.contains("launcher")) {
            return true
        }
        val cls = className ?: ""
        return cls.contains("UserSwitchDialog", ignoreCase = true) ||
            cls.contains("DesktopSettingsActivity", ignoreCase = true)
    }

    fun evaluateTamperAttempt(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        sourceNode: AccessibilityNodeInfo?,
        isDoingPermissionRequest: Boolean,
        preventUninstallEnabled: Boolean = false,
        hasActiveCooldown: Boolean = false
    ): String? {
        if (isDoingPermissionRequest) return null
        return try {
            val packageName = event.packageName?.toString()?.lowercase(Locale.ROOT) ?: ""
            val className = event.className?.toString() ?: ""
            if (!isTamperRelevantPackage(packageName, className, preventUninstallEnabled, hasActiveCooldown)) {
                return null
            }

            val screenText = event.text.joinToString(" ") { it?.toString() ?: "" }.lowercase(Locale.ROOT)
            val eventType = event.eventType

            // 1. Always protect Night Guard permissions & Accessibility Service even when Prevent Uninstall is OFF.
            checkAlwaysProtectedPermissions(packageName, className, screenText, eventType, rootNode, sourceNode)
                ?.let { return it }

            // 2. Protect Date & Time settings while any cooldown (24h/72h) or Prevent Uninstall is active.
            if (preventUninstallEnabled || hasActiveCooldown) {
                checkDateTimeTamper(packageName, className, screenText, rootNode)?.let { return it }
            }

            // 3. Enforce anti-uninstall, Force Stop, Device Admin, Factory Reset & OEM bypass guards only when enabled.
            if (!preventUninstallEnabled) {
                return null
            }

            checkPreventUninstallSettingsVectors(packageName, className, screenText, eventType, rootNode, sourceNode)
                ?: checkInstallerAndStoreVectors(packageName, className, screenText, rootNode)
                ?: checkSystemAndLauncherVectors(packageName, className, screenText, rootNode)
                ?: checkOemManagerVectors(packageName, className, screenText, rootNode)
        } catch (t: Throwable) {
            Log.e(TAG, "Tamper evaluation error", t)
            null
        }
    }

    private fun checkAlwaysProtectedPermissions(
        packageName: String,
        className: String,
        screenText: String,
        eventType: Int,
        rootNode: AccessibilityNodeInfo?,
        sourceNode: AccessibilityNodeInfo?
    ): String? {
        val mentionsNightGuard = screenMentionsNightGuard(screenText, rootNode)

        if (packageName in AntiTamperRules.PERMISSION_CONTROLLER_PACKAGES) {
            if (mentionsNightGuard) {
                return "Siyaj permissions cannot be revoked."
            }
            return null
        }

        if (packageName != AntiTamperRules.PKG_SETTINGS) return null

        val isAccessibilityToggleClass = AntiTamperRules.ACCESSIBILITY_TOGGLE_CLASSES.any {
            className.contains(it, ignoreCase = true)
        }
        val isAccessibilityContext = AntiTamperRules.ACCESSIBILITY_CONTEXT_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        }
        val isStopConfirmation = AntiTamperRules.STOP_CONFIRMATION_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        }
        if (isStopConfirmation || (mentionsNightGuard && isAccessibilityToggleClass && isAccessibilityContext)) {
            return "Disabling Accessibility Service is locked by Siyaj."
        }

        val isPermissionClass = AntiTamperRules.PERMISSION_SETTINGS_CLASSES.any {
            className.contains(it, ignoreCase = true)
        }
        val isPermissionContext = AntiTamperRules.PERMISSION_CONTEXT_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        }
        if (mentionsNightGuard && isPermissionClass && isPermissionContext) {
            return "Siyaj system permissions are locked."
        }

        val clickedOrFocused = eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED
        if (clickedOrFocused) {
            val sourceText = (sourceNode?.text?.toString() ?: screenText).lowercase(Locale.ROOT)
            val mentionsNightGuardInSource = containsNightGuard(screenText) || nodeMentionsNightGuard(sourceNode)

            // Block opening Night Guard inside Accessibility / Special App Access lists
            if (mentionsNightGuardInSource && (isAccessibilityContext || isPermissionContext)) {
                return "Siyaj system permissions are locked."
            }

            // Block tapping permission entries inside Night Guard's App Info screen
            if (mentionsNightGuard &&
                AntiTamperRules.PERMISSION_ENTRY_CLICK_TOKENS.any { sourceText.contains(it) }
            ) {
                return "Siyaj system permissions are locked."
            }

            // Block tapping revoke/disable buttons on any permission screen mentioning Night Guard
            if (mentionsNightGuard &&
                isPermissionContext &&
                AntiTamperRules.PERMISSION_REVOKE_BUTTON_TOKENS.any { sourceText.contains(it) }
            ) {
                return "Siyaj system permissions are locked."
            }
        }

        return null
    }

    private fun checkDateTimeTamper(
        packageName: String,
        className: String,
        screenText: String,
        rootNode: AccessibilityNodeInfo?
    ): String? {
        if (packageName != AntiTamperRules.PKG_SETTINGS) return null
        val isDateTimeClass = AntiTamperRules.DATE_TIME_CLASSES.any {
            className.contains(it, ignoreCase = true)
        }
        val isDateTimeContext = AntiTamperRules.DATE_TIME_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        }
        if (isDateTimeClass && isDateTimeContext) {
            return "Date & Time settings are locked while protection cooldowns are active."
        }
        return null
    }

    private fun checkPreventUninstallSettingsVectors(
        packageName: String,
        className: String,
        screenText: String,
        eventType: Int,
        rootNode: AccessibilityNodeInfo?,
        sourceNode: AccessibilityNodeInfo?
    ): String? {
        if (packageName == AntiTamperRules.PKG_SETTINGS) {
            val clickedOrFocused = eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED
            if (clickedOrFocused && (containsNightGuard(screenText) || nodeMentionsNightGuard(sourceNode))) {
                return "Settings modification for Siyaj is locked."
            }
        }

        if ((packageName == AntiTamperRules.PKG_SETTINGS ||
                packageName == AntiTamperRules.PKG_GOOGLE_INSTALLER ||
                packageName == AntiTamperRules.PKG_ANDROID_INSTALLER) &&
            eventType == AccessibilityEvent.TYPE_VIEW_CLICKED
        ) {
            val buttonText = (sourceNode?.text?.toString() ?: screenText).lowercase(Locale.ROOT)
            val isDangerousButton = AntiTamperRules.DANGEROUS_BUTTON_TOKENS.any { buttonText.contains(it) }
            if (isDangerousButton && screenMentionsNightGuard(screenText, rootNode)) {
                return "Tampering with Siyaj is restricted."
            }
        }

        if (packageName != AntiTamperRules.PKG_SETTINGS) return null

        val mentionsNightGuard = screenMentionsNightGuard(screenText, rootNode)

        val isDeviceAdminClass = className == "com.android.settings.SubSettings" ||
            AntiTamperRules.DEVICE_ADMIN_CLASSES.any { className.contains(it, ignoreCase = true) }
        val mentionsDeviceAdmin = AntiTamperRules.DEVICE_ADMIN_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        }
        val hasActionBtnNode = AntiTamperRules.DEVICE_ADMIN_BUTTON_IDS.any { hasViewId(rootNode, it) }

        if ((isDeviceAdminClass && mentionsDeviceAdmin && mentionsNightGuard) ||
            (mentionsNightGuard && (screenText.contains("deactivate") || containsNodeText(rootNode, "deactivate"))) ||
            (hasActionBtnNode && mentionsNightGuard)
        ) {
            return "Device Administrator deactivation is locked by Siyaj."
        }

        val isAppDetailsClass = AntiTamperRules.APP_DETAILS_CLASSES.any {
            className.contains(it, ignoreCase = true)
        }
        val isAppInfoContext = AntiTamperRules.UNINSTALL_APP_INFO_CONTEXT_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        }
        if (mentionsNightGuard && isAppDetailsClass && isAppInfoContext) {
            return "Siyaj cannot be uninstalled or stopped while Prevent Uninstall is enabled."
        }

        for (headerId in AntiTamperRules.APP_HEADER_VIEW_IDS) {
            val headerNodes = safeFindByViewId(rootNode, headerId)
            if (headerNodes.any { containsNightGuard(it.text?.toString()?.lowercase(Locale.ROOT) ?: "") }) {
                return "Siyaj cannot be uninstalled or stopped while Prevent Uninstall is enabled."
            }
        }

        val isFactoryReset = AntiTamperRules.FACTORY_RESET_TEXTS.any {
            screenText.contains(it) || containsNodeText(rootNode, it)
        } || hasViewId(rootNode, "com.android.settings:id/initiate_master_clear")
        if (isFactoryReset) {
            return "Factory reset is restricted by Siyaj."
        }

        if (screenText.contains("privatespace") || containsNodeText(rootNode, "privatespace")) {
            return "Accessing PrivateSpace is restricted by Siyaj."
        }

        return null
    }

    private fun checkInstallerAndStoreVectors(
        packageName: String,
        className: String,
        screenText: String,
        rootNode: AccessibilityNodeInfo?
    ): String? {
        if (packageName == AntiTamperRules.PKG_GOOGLE_INSTALLER ||
            packageName == AntiTamperRules.PKG_ANDROID_INSTALLER
        ) {
            if (screenMentionsNightGuard(screenText, rootNode) &&
                (screenText.contains("uninstall") ||
                    containsNodeText(rootNode, "uninstall") ||
                    className.contains("UninstallerActivity", ignoreCase = true))
            ) {
                return "Uninstalling Siyaj is restricted."
            }
        }

        if (packageName == "com.android.vending") {
            val mentionsApp = screenMentionsNightGuard(screenText, rootNode)
            if (mentionsApp && (screenText.contains("uninstall") || containsNodeText(rootNode, "uninstall"))) {
                return "Uninstalling Siyaj via Google Play is restricted."
            }
            if (hasViewId(rootNode, "com.android.vending:id/my_account") &&
                screenText.contains("manage") &&
                mentionsApp
            ) {
                return "Uninstalling Siyaj via Google Play is restricted."
            }
        }

        return null
    }

    private fun checkSystemAndLauncherVectors(
        packageName: String,
        className: String,
        screenText: String,
        rootNode: AccessibilityNodeInfo?
    ): String? {
        if (className == "com.android.systemui.user.ui.dialog.UserSwitchDialog" ||
            className.contains("UserSwitchDialog", ignoreCase = true) ||
            (packageName == "com.android.systemui" &&
                hasViewId(rootNode, "com.android.systemui:id/multi_user_switch"))
        ) {
            return "Switching user profiles is restricted by Siyaj."
        }

        if ((packageName == "com.sec.android.app.launcher" ||
                packageName == "com.sec.android.app.desktoplauncher") &&
            hasViewId(rootNode, "com.sec.android.app.launcher:id/multi_select_uninstall")
        ) {
            return "Uninstalling Siyaj is restricted."
        }

        if ((packageName == "com.android.launcher3" ||
                packageName == "com.google.android.apps.nexuslauncher" ||
                className.contains("DesktopSettingsActivity", ignoreCase = true)) &&
            AntiTamperRules.AOSP_LAUNCHER_REMOVE_IDS.any { hasViewId(rootNode, it) }
        ) {
            return "Uninstalling Siyaj is restricted."
        }

        if ((packageName == "com.huawei.android.launcher" ||
                packageName == "com.qqlabs.minimalistlauncher" ||
                packageName.contains("launcher", ignoreCase = true)) &&
            (screenText.contains("uninstall") || containsNodeText(rootNode, "uninstall")) &&
            screenMentionsNightGuard(screenText, rootNode)
        ) {
            return "Uninstalling Siyaj is restricted."
        }

        return null
    }

    private fun checkOemManagerVectors(
        packageName: String,
        className: String,
        screenText: String,
        rootNode: AccessibilityNodeInfo?
    ): String? {
        if (packageName == "com.miui.securitycenter" || packageName == "com.miui.securitycore") {
            val detailNodes = safeFindByViewId(rootNode, "com.miui.securitycenter:id/app_manager_details_applabel")
            if (detailNodes.isNotEmpty()) {
                val appLabel = detailNodes[0].text?.toString()?.lowercase(Locale.ROOT) ?: ""
                if (containsNightGuard(appLabel) || containsNightGuard(screenText)) {
                    return "Tampering via device manager is restricted by Siyaj."
                }
            }
            if (className.contains("XSpaceSettingActivity", ignoreCase = true) ||
                hasViewId(rootNode, "com.miui.securitycore:id/creteSpace")
            ) {
                return "Tampering via Second Space is restricted by Siyaj."
            }
        }

        if (packageName == "com.samsung.android.lool") {
            val isCleaning = screenText.contains("storage") ||
                screenText.contains("clean") ||
                hasViewId(rootNode, "com.samsung.android.lool:id/storage_clean_button")
            if (isCleaning && screenMentionsNightGuard(screenText, rootNode)) {
                return "Tampering via Device Care is restricted by Siyaj."
            }
        }

        if (packageName == "com.huawei.systemmanager") {
            if (hasViewId(rootNode, "com.huawei.systemmanager:id/super_save_mode_switch")) {
                return "Bypassing restrictions via Ultra Power Saving is restricted."
            }
            if (screenMentionsNightGuard(screenText, rootNode)) {
                return "Tampering via Huawei Optimizer is restricted by Siyaj."
            }
        }

        if (packageName == "com.huawei.appmarket" &&
            (screenText.contains("uninstall") || containsNodeText(rootNode, "uninstall")) &&
            screenMentionsNightGuard(screenText, rootNode)
        ) {
            return "Uninstalling Siyaj via AppGallery is restricted."
        }

        if (packageName == "com.coloros.systemclone") {
            return "Tampering via System Clone is restricted by Siyaj."
        }

        return null
    }

    private fun containsNightGuard(text: String): Boolean =
        AntiTamperRules.APP_NAME_TOKENS.any { text.contains(it, ignoreCase = true) }

    private fun screenMentionsNightGuard(screenText: String, rootNode: AccessibilityNodeInfo?): Boolean {
        return containsNightGuard(screenText) ||
            AntiTamperRules.APP_NAME_TOKENS.any { containsNodeText(rootNode, it) }
    }

    private fun nodeMentionsNightGuard(node: AccessibilityNodeInfo?, depth: Int = 0): Boolean {
        if (node == null || depth > 4) return false
        val text = node.text?.toString()
        if (text != null && containsNightGuard(text)) return true
        val desc = node.contentDescription?.toString()
        if (desc != null && containsNightGuard(desc)) return true

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (nodeMentionsNightGuard(child, depth + 1)) return true
        }
        return false
    }

    private fun containsNodeText(rootNode: AccessibilityNodeInfo?, targetText: String): Boolean {
        if (rootNode == null) return false
        return try {
            !rootNode.findAccessibilityNodeInfosByText(targetText).isNullOrEmpty()
        } catch (_: Exception) {
            false
        }
    }

    private fun hasViewId(rootNode: AccessibilityNodeInfo?, viewId: String): Boolean =
        safeFindByViewId(rootNode, viewId).isNotEmpty()

    private fun safeFindByViewId(
        rootNode: AccessibilityNodeInfo?,
        viewId: String
    ): List<AccessibilityNodeInfo> {
        if (rootNode == null) return emptyList()
        return try {
            rootNode.findAccessibilityNodeInfosByViewId(viewId) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
