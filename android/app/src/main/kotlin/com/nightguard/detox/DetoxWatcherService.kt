package com.nightguard.detox

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.BlockInsightsTracker
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.enforcement.ProtectionNotificationManager

class DetoxWatcherService : Service() {

    companion object {
        private const val TAG = "DetoxWatcherService"
    }

    private var isRunning = false
    private val handler = Handler(Looper.getMainLooper())
    private var watcherRunnable: Runnable? = null

    private var lastResumedPackage = ""
    private var lastResumedClass = ""
    private var lastTriggeredTime = 0L

    override fun onCreate() {
        super.onCreate()
        ProtectionNotificationManager.ensureChannel(this)
        ProtectionNotificationManager.updateWatcher(this, true)
        val notification = ProtectionNotificationManager.buildNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                ProtectionNotificationManager.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(ProtectionNotificationManager.NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ProtectionNotificationManager.updateWatcher(this, true)
        if (!isRunning) {
            isRunning = true
            startWatching()
        }
        return START_STICKY
    }

    private fun startWatching() {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

        val runnable = object : Runnable {
            override fun run() {
                if (DetoxAccessibilityService.instance != null) {
                    handler.postDelayed(this, 2000L)
                    return
                }

                val now = System.currentTimeMillis()
                val events = usm.queryEvents(now - 60_000L, now)
                val event = UsageEvents.Event()

                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                        lastResumedPackage = event.packageName ?: ""
                        lastResumedClass = event.className ?: ""
                    } else if (event.eventType == UsageEvents.Event.ACTIVITY_PAUSED &&
                        event.packageName == lastResumedPackage &&
                        event.className == lastResumedClass
                    ) {
                        lastResumedPackage = ""
                        lastResumedClass = ""
                    }
                }

                if (lastResumedPackage.isNotEmpty()) {
                    checkIfRestricted(lastResumedPackage, lastResumedClass)
                }

                handler.postDelayed(this, 500L)
            }
        }
        watcherRunnable = runnable
        handler.post(runnable)
    }

    private fun checkIfRestricted(pkg: String, cls: String) {
        if (DetoxAccessibilityService.isDoingSettingPermissionRequest) return

        val prefs = DetoxPreferences(this).also { it.reconcileCooldowns() }
        val preventUninstall = prefs.isPreventUninstallEnabled

        val isSettings = pkg == "com.android.settings"
        val isPermissionController = pkg == "com.google.android.permissioncontroller" ||
            pkg == "com.android.permissioncontroller"
        val isPackageInstaller =
            pkg == "com.google.android.packageinstaller" || pkg == "com.android.packageinstaller"

        val isPermissionScreen = isPermissionController || (isSettings && (
            cls.contains("ToggleAccessibility", ignoreCase = true) ||
                cls.contains("AccessibilityDetails", ignoreCase = true) ||
                cls.contains("DrawOverlayDetails", ignoreCase = true) ||
                cls.contains("UsageAccessDetails", ignoreCase = true) ||
                cls.contains("AlarmsAndReminders", ignoreCase = true) ||
                cls.contains("HighPowerDetail", ignoreCase = true)
            ))

        val isUninstalling = preventUninstall &&
            isPackageInstaller &&
            cls.contains("UninstallerActivity", ignoreCase = true)
        val isDeviceAdmin = preventUninstall && isSettings && (
            cls.contains("DeviceAdmin", ignoreCase = true) ||
                cls.contains("DeviceAdminAdd", ignoreCase = true) ||
                cls.contains("DeviceAdminSettings", ignoreCase = true)
            )
        val isAppInfo = preventUninstall && isSettings && (
            cls.contains("InstalledAppDetails", ignoreCase = true) ||
                cls.contains("AppInfo", ignoreCase = true)
            )

        if (!isPermissionScreen && !isUninstalling && !isDeviceAdmin && !isAppInfo) return

        val now = System.currentTimeMillis()
        if (now - lastTriggeredTime < 500L) return
        lastTriggeredTime = now

        Log.d(TAG, "Restricted screen detected: $pkg / $cls")
        prefs.recordBlockEvent(now, source = BlockInsightsTracker.SOURCE_TAMPER)
        DetoxServiceController.navigateToHome(this)
        DetoxAccessibilityService.instance?.lockScreenIfSupported()
        DetoxServiceController.handleBlockEnforcement(this, isTamper = true)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.d(TAG, "Task removed; watcher remains active")
    }

    override fun onDestroy() {
        isRunning = false
        watcherRunnable?.let { handler.removeCallbacks(it) }
        ProtectionNotificationManager.updateWatcher(this, false)
        ProtectionNotificationManager.stopForegroundAndRefresh(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
