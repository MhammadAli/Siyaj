package com.nightguard.detox.platform.overlay

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.util.Log

data class ResolvedUtilityApp(
    val type: SessionUtilityApp,
    val packageName: String,
    val primaryIntent: Intent,
    val fallbackIntent: Intent?
)

data class ResolvedUtilitySuite(
    val phone: ResolvedUtilityApp?,
    val contacts: ResolvedUtilityApp?,
    val clock: ResolvedUtilityApp?,
    val allowedPackages: Set<String>,
    val dialerPackages: Set<String>
) {
    fun hasAnyApp(): Boolean = phone != null || contacts != null || clock != null
}

object SessionUtilityAppsResolver {

    private const val TAG = "SessionUtilityApps"

    fun resolve(context: Context): ResolvedUtilitySuite {
        val pm = context.packageManager
        val ownPackage = SessionUtilityPolicy.normalizePackage(context.packageName)
        val telecomManager = runCatching {
            context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        }.getOrNull()

        val systemDialer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { telecomManager?.systemDialerPackage }.getOrNull()
        } else {
            null
        }
        val defaultDialer = runCatching { telecomManager?.defaultDialerPackage }.getOrNull()

        val systemDialMatches = queryActivitiesCompat(
            pm,
            Intent(Intent.ACTION_DIAL),
            PackageManager.MATCH_SYSTEM_ONLY
        ).filter { info ->
            val pkg = SessionUtilityPolicy.normalizePackage(info.activityInfo?.packageName)
            pkg != null && pkg != ownPackage
        }

        val phone = resolvePhone(pm, ownPackage, systemDialer, defaultDialer, systemDialMatches)
        val contacts = resolveContacts(pm, ownPackage)
        val clock = resolveClock(pm, ownPackage)

        val dialerPackages = buildSet {
            SessionUtilityPolicy.normalizePackage(phone?.packageName)?.let(::add)
            SessionUtilityPolicy.normalizePackage(systemDialer)?.let(::add)
            SessionUtilityPolicy.normalizePackage(defaultDialer)?.let(::add)
            for (match in systemDialMatches) {
                SessionUtilityPolicy.normalizePackage(match.activityInfo?.packageName)?.let(::add)
            }
        }

        val allowedPackages = buildSet {
            SessionUtilityPolicy.normalizePackage(phone?.packageName)?.let(::add)
            SessionUtilityPolicy.normalizePackage(contacts?.packageName)?.let(::add)
            SessionUtilityPolicy.normalizePackage(clock?.packageName)?.let(::add)
            addAll(dialerPackages)
            addAll(SessionUtilityPolicy.CORE_TELECOM_PACKAGES)
        }

        return ResolvedUtilitySuite(
            phone = phone,
            contacts = contacts,
            clock = clock,
            allowedPackages = allowedPackages,
            dialerPackages = dialerPackages
        )
    }

    fun launch(context: Context, app: ResolvedUtilityApp): Boolean {
        return try {
            context.startActivity(Intent(app.primaryIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            Log.w(TAG, "Primary launch failed for ${app.type} (${app.packageName}), trying fallback", e)
            val fallback = app.fallbackIntent ?: return false
            try {
                context.startActivity(Intent(fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "Fallback launch failed for ${app.type} (${app.packageName})", fallbackErr)
                false
            }
        }
    }

    private fun resolvePhone(
        pm: PackageManager,
        ownPackage: String?,
        systemDialer: String?,
        defaultDialer: String?,
        systemDialMatches: List<ResolveInfo>
    ): ResolvedUtilityApp? {
        val allDialMatches = queryActivitiesCompat(pm, Intent(Intent.ACTION_DIAL), PackageManager.MATCH_DEFAULT_ONLY)
            .ifEmpty { queryActivitiesCompat(pm, Intent(Intent.ACTION_DIAL), 0) }
            .filter { info ->
                val pkg = SessionUtilityPolicy.normalizePackage(info.activityInfo?.packageName)
                pkg != null && pkg != ownPackage
            }

        val candidatePkg = listOfNotNull(
            systemDialer?.takeIf { SessionUtilityPolicy.normalizePackage(it) != ownPackage },
            systemDialMatches.firstOrNull()?.activityInfo?.packageName,
            defaultDialer?.takeIf { SessionUtilityPolicy.normalizePackage(it) != ownPackage },
            allDialMatches.firstOrNull()?.activityInfo?.packageName
        ).firstOrNull { !it.isBlank() } ?: return null

        val primaryIntent = Intent(Intent.ACTION_DIAL).apply {
            setPackage(candidatePkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = runCatching { pm.getLaunchIntentForPackage(candidatePkg) }.getOrNull()
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return ResolvedUtilityApp(
            type = SessionUtilityApp.PHONE,
            packageName = candidatePkg,
            primaryIntent = primaryIntent,
            fallbackIntent = fallbackIntent
        )
    }

    private fun resolveContacts(
        pm: PackageManager,
        ownPackage: String?
    ): ResolvedUtilityApp? {
        val mainContactsIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CONTACTS)
        val mainMatch = queryActivitiesCompat(pm, mainContactsIntent, PackageManager.MATCH_SYSTEM_ONLY)
            .firstOrNull { isValidOtherPackage(it, ownPackage) }
            ?: queryActivitiesCompat(pm, mainContactsIntent, 0)
                .firstOrNull { isValidOtherPackage(it, ownPackage) }

        if (mainMatch?.activityInfo != null) {
            val pkg = mainMatch.activityInfo.packageName
            val primaryIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_CONTACTS)
                component = ComponentName(pkg, mainMatch.activityInfo.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val fallbackIntent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ResolvedUtilityApp(
                type = SessionUtilityApp.CONTACTS,
                packageName = pkg,
                primaryIntent = primaryIntent,
                fallbackIntent = fallbackIntent
            )
        }

        val viewContactsIntent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
        val viewMatch = queryActivitiesCompat(pm, viewContactsIntent, PackageManager.MATCH_SYSTEM_ONLY)
            .firstOrNull { isValidOtherPackage(it, ownPackage) }
            ?: queryActivitiesCompat(pm, viewContactsIntent, 0)
                .firstOrNull { isValidOtherPackage(it, ownPackage) }

        if (viewMatch?.activityInfo != null) {
            val pkg = viewMatch.activityInfo.packageName
            val primaryIntent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val fallbackIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            return ResolvedUtilityApp(
                type = SessionUtilityApp.CONTACTS,
                packageName = pkg,
                primaryIntent = primaryIntent,
                fallbackIntent = fallbackIntent
            )
        }

        for (pkg in SessionUtilityPolicy.KNOWN_CONTACTS_PACKAGES) {
            if (SessionUtilityPolicy.normalizePackage(pkg) == ownPackage) continue
            val launchIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() ?: continue
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return ResolvedUtilityApp(
                type = SessionUtilityApp.CONTACTS,
                packageName = pkg,
                primaryIntent = launchIntent,
                fallbackIntent = null
            )
        }

        return null
    }

    private fun resolveClock(
        pm: PackageManager,
        ownPackage: String?
    ): ResolvedUtilityApp? {
        val alarmIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val alarmMatch = queryActivitiesCompat(pm, alarmIntent, PackageManager.MATCH_SYSTEM_ONLY)
            .firstOrNull { isValidOtherPackage(it, ownPackage) }
            ?: queryActivitiesCompat(pm, alarmIntent, 0)
                .firstOrNull { isValidOtherPackage(it, ownPackage) }

        if (alarmMatch?.activityInfo != null) {
            val pkg = alarmMatch.activityInfo.packageName
            val primaryIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val fallbackIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            return ResolvedUtilityApp(
                type = SessionUtilityApp.CLOCK,
                packageName = pkg,
                primaryIntent = primaryIntent,
                fallbackIntent = fallbackIntent
            )
        }

        for (pkg in SessionUtilityPolicy.KNOWN_CLOCK_PACKAGES) {
            if (SessionUtilityPolicy.normalizePackage(pkg) == ownPackage) continue
            val launchIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull() ?: continue
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return ResolvedUtilityApp(
                type = SessionUtilityApp.CLOCK,
                packageName = pkg,
                primaryIntent = launchIntent,
                fallbackIntent = null
            )
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherApps = queryActivitiesCompat(pm, launcherIntent, 0)
        val fallbackClock = launcherApps.firstOrNull { info ->
            val appInfo = info.activityInfo?.applicationInfo ?: return@firstOrNull false
            val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val pkg = info.activityInfo?.packageName
            isSystemApp &&
                SessionUtilityPolicy.normalizePackage(pkg) != ownPackage &&
                SessionUtilityPolicy.isClockPackageCandidate(pkg)
        }

        if (fallbackClock?.activityInfo != null) {
            val pkg = fallbackClock.activityInfo.packageName
            val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(pkg, fallbackClock.activityInfo.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return ResolvedUtilityApp(
                type = SessionUtilityApp.CLOCK,
                packageName = pkg,
                primaryIntent = launchIntent,
                fallbackIntent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }

        return null
    }

    private fun isValidOtherPackage(info: ResolveInfo, ownPackage: String?): Boolean {
        val pkg = SessionUtilityPolicy.normalizePackage(info.activityInfo?.packageName)
        return pkg != null && pkg != ownPackage
    }

    @Suppress("DEPRECATION")
    private fun queryActivitiesCompat(
        pm: PackageManager,
        intent: Intent,
        flags: Int
    ): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            } else {
                pm.queryIntentActivities(intent, flags)
            }
        }.getOrDefault(emptyList())
    }
}
