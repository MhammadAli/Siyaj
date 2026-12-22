package com.nightguard.detox.platform.accessibility

internal object AntiTamperRules {

    const val PKG_SETTINGS = "com.android.settings"
    const val PKG_GOOGLE_INSTALLER = "com.google.android.packageinstaller"
    const val PKG_ANDROID_INSTALLER = "com.android.packageinstaller"
    const val PKG_GOOGLE_PERMISSION_CONTROLLER = "com.google.android.permissioncontroller"
    const val PKG_ANDROID_PERMISSION_CONTROLLER = "com.android.permissioncontroller"

    val APP_NAME_TOKENS = listOf("siyaj", "com.nightguard.detox")

    // =========================================================================
    // ALWAYS-ACTIVE PERMISSION PROTECTION RULES
    // =========================================================================

    val PERMISSION_CONTROLLER_PACKAGES = setOf(
        PKG_GOOGLE_PERMISSION_CONTROLLER,
        PKG_ANDROID_PERMISSION_CONTROLLER
    )

    val ACCESSIBILITY_TOGGLE_CLASSES = listOf(
        "ToggleAccessibilityServicePreferenceFragment",
        "AccessibilityDetailsSettingsFragment",
        "ToggleFeaturePreferenceFragment",
        "ToggleScreenMagnificationPreferenceFragment",
        "AccessibilitySettings",
        "SpaActivity",
        "SubSettings"
    )

    val ACCESSIBILITY_CONTEXT_TEXTS = listOf(
        "use siyaj",
        "shortcut",
        "accessibility",
        "downloaded apps",
        "downloaded services",
        "installed apps",
        "installed services"
    )

    val STOP_CONFIRMATION_TEXTS = listOf(
        "stop siyaj",
        "turn off siyaj"
    )

    val PERMISSION_SETTINGS_CLASSES = listOf(
        "DrawOverlayDetails",
        "OverlaySettings",
        "UsageAccessDetails",
        "HighPowerDetail",
        "AlarmsAndReminders",
        "AppAlarmsAndReminders",
        "WriteSettings",
        "AppPermissionActivity",
        "GrantPermissionsActivity",
        "ManagePermissionsActivity",
        "SpaActivity",
        "SubSettings"
    )

    val PERMISSION_CONTEXT_TEXTS = listOf(
        "display over other apps",
        "draw over other apps",
        "appear on top",
        "usage access",
        "alarms & reminders",
        "alarms and reminders",
        "schedule exact alarms",
        "battery optimization",
        "battery usage",
        "app battery",
        "app launch",
        "special app access",
        "app permissions",
        "allow display over other apps",
        "allow setting alarms",
        "permit usage access"
    )

    val PERMISSION_ENTRY_CLICK_TOKENS = listOf(
        "permissions",
        "display over other apps",
        "draw over other apps",
        "appear on top",
        "usage access",
        "alarms & reminders",
        "alarms and reminders",
        "battery",
        "battery optimization"
    )

    val PERMISSION_REVOKE_BUTTON_TOKENS = listOf(
        "turn off",
        "stop",
        "deny",
        "don't allow",
        "revoke",
        "disable",
        "restricted",
        "optimized"
    )

    // =========================================================================
    // DATE & TIME TAMPER PROTECTION (ACTIVE DURING COOLDOWNS OR PREVENT UNINSTALL)
    // =========================================================================

    val DATE_TIME_CLASSES = listOf(
        "DateTimeSettings",
        "ZonePicker",
        "DateTime"
    )

    val DATE_TIME_TEXTS = listOf(
        "set time automatically",
        "use network-provided time",
        "set date",
        "set time",
        "date & time",
        "date and time"
    )

    // =========================================================================
    // PREVENT UNINSTALL RULES (ONLY WHEN PREVENT UNINSTALL IS ENABLED)
    // =========================================================================

    val DANGEROUS_BUTTON_TOKENS = listOf(
        "deactivate",
        "uninstall",
        "force stop",
        "turn off",
        "stop",
        "clear storage",
        "clear data"
    )

    val DEVICE_ADMIN_CLASSES = listOf(
        "DeviceAdminSettingsActivity",
        "DeviceAdminAdd",
        "DeviceAdmin",
        "SpaActivity"
    )

    val DEVICE_ADMIN_TEXTS = listOf(
        "device admin",
        "device administrator",
        "deactivate & uninstall",
        "deactivate this device admin",
        "deactivate"
    )

    val DEVICE_ADMIN_BUTTON_IDS = listOf(
        "com.android.settings:id/action_button",
        "com.android.settings:id/restricted_action",
        "android:id/button1"
    )

    val APP_DETAILS_CLASSES = listOf(
        "InstalledAppDetailsTop",
        "AppInfoDashboardFragment",
        "AppDetails",
        "InstalledAppDetails",
        "AppInfo",
        "SpaActivity",
        "SubSettings"
    )

    val UNINSTALL_APP_INFO_CONTEXT_TEXTS = listOf(
        "uninstall",
        "force stop",
        "storage & cache",
        "storage and cache",
        "clear storage",
        "clear data",
        "app info"
    )

    val APP_HEADER_VIEW_IDS = listOf(
        "com.android.settings:id/entity_header_title",
        "com.android.settings:id/app_detail_title"
    )

    val FACTORY_RESET_TEXTS = listOf(
        "reset phone",
        "reset all your preferences",
        "erase all data",
        "factory reset"
    )

    val AOSP_LAUNCHER_REMOVE_IDS = listOf(
        "com.android.launcher:id/btn_remove",
        "com.android.launcher3:id/btn_remove",
        "com.google.android.apps.nexuslauncher:id/btn_remove"
    )
}
