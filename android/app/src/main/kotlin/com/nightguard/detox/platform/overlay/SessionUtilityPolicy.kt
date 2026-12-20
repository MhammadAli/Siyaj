package com.nightguard.detox.platform.overlay

import java.util.Locale

enum class SessionUtilityApp {
    PHONE,
    CONTACTS,
    CLOCK
}

object SessionUtilityPolicy {

    val CORE_TELECOM_PACKAGES: Set<String> = setOf(
        "com.android.server.telecom",
        "com.android.incallui",
        "com.android.phone",
        "com.samsung.android.incallui",
        "com.huawei.incallui",
        "com.hihonor.incallui",
        "com.miui.incallui",
        "com.oplus.incallui",
        "com.coloros.incallui",
        "com.oneplus.incallui",
        "com.vivo.incallui"
    )

    val KNOWN_CONTACTS_PACKAGES: List<String> = listOf(
        "com.google.android.contacts",
        "com.samsung.android.app.contacts",
        "com.android.contacts",
        "com.huawei.contacts",
        "com.hihonor.contacts",
        "com.miui.contacts",
        "com.oplus.contacts",
        "com.coloros.contacts",
        "com.oneplus.contacts",
        "com.vivo.contacts",
        "com.sonyericsson.android.socialphonebook"
    )

    val KNOWN_CLOCK_PACKAGES: List<String> = listOf(
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.android.deskclock",
        "com.huawei.deskclock",
        "com.hihonor.deskclock",
        "com.coloros.alarmclock",
        "com.oplus.alarmclock",
        "com.oneplus.deskclock",
        "com.miui.clock",
        "com.android.bbkclock",
        "com.vivo.clock",
        "com.asus.deskclock",
        "com.lge.clock",
        "com.htc.android.worldclock",
        "com.sonyericsson.organizer"
    )

    fun normalizePackage(packageName: String?): String? {
        return packageName?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
    }

    fun isAllowedDuringEscape(packageName: String?, allowedPackages: Set<String>): Boolean {
        val pkg = normalizePackage(packageName) ?: return false
        return pkg in allowedPackages ||
            pkg in CORE_TELECOM_PACKAGES ||
            pkg.contains("incallui")
    }

    fun isDialerOrCallPackage(packageName: String?, dialerPackages: Set<String>): Boolean {
        val pkg = normalizePackage(packageName) ?: return false
        return pkg in dialerPackages ||
            pkg in CORE_TELECOM_PACKAGES ||
            pkg.contains("incallui") ||
            pkg.contains("dialer")
    }

    fun isClockPackageCandidate(packageName: String?): Boolean {
        val pkg = normalizePackage(packageName) ?: return false
        return pkg in KNOWN_CLOCK_PACKAGES ||
            pkg.contains("deskclock") ||
            pkg.contains("clockpackage") ||
            pkg.contains("alarmclock") ||
            pkg.endsWith(".clock")
    }
}
