package com.nightguard.detox

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.bridge.DetoxEventStreamHandler
import com.nightguard.detox.platform.enforcement.DetoxScheduler
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.enforcement.ProtectionNotificationManager
import com.nightguard.detox.platform.overlay.AllowedAppEscapeTracker
import com.nightguard.detox.platform.overlay.EscapeAction
import com.nightguard.detox.platform.overlay.EscapeState
import com.nightguard.detox.platform.overlay.OverlayDisplayMode
import com.nightguard.detox.platform.overlay.OverlayLockMode
import com.nightguard.detox.platform.overlay.OverlaySessionPolicy
import com.nightguard.detox.platform.overlay.OverlayTimerController
import com.nightguard.detox.platform.overlay.PenaltyCompletionAction
import com.nightguard.detox.platform.overlay.ResolvedUtilityApp
import com.nightguard.detox.platform.overlay.ResolvedUtilitySuite
import com.nightguard.detox.platform.overlay.SessionUtilityAppsResolver
import com.nightguard.detox.platform.overlay.SessionUtilityPolicy
import com.nightguard.detox.platform.permission.SystemPermissionManager
import java.util.Calendar

class DetoxOverlayService : Service() {

    companion object {
        private const val TAG = "DetoxOverlayService"
        private const val PENALTY_DURATION_MS = 5_000L
        private const val ESCAPE_POLL_INTERVAL_MS = 350L

        @Volatile
        var isRunning = false
            private set

        @Volatile
        var isEscapeActive = false
            private set

        @Volatile
        private var activeInstance: DetoxOverlayService? = null

        fun notifyForegroundAppChanged(packageName: String) {
            if (isEscapeActive) {
                activeInstance?.onAccessibilityForegroundPackage(packageName)
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val escapeTracker = AllowedAppEscapeTracker()

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: DetoxPreferences
    private lateinit var permissionManager: SystemPermissionManager
    private lateinit var timerController: OverlayTimerController
    private var overlayView: View? = null

    private var isPenaltyMode = false
    private var penaltyEndTime: Long = 0L
    private var customWarningMessage: String? = null
    private var customWarningTitle: String? = null
    private var customWarningSubtitle: String? = null
    private var isWarningSubtitle: Boolean = false

    private var utilitySuite: ResolvedUtilitySuite? = null
    private var escapeMonitorRunnable: Runnable? = null
    private var escapeStartWallMs: Long = 0L
    private var lastUsageQueryMs: Long = 0L
    private var lastUsageResumedPackage: String? = null
    private var screenOffReceiverRegistered = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                handleScreenOffDuringEscape()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        try {
            activeInstance = this
            prefs = DetoxPreferences(this)
            permissionManager = SystemPermissionManager(this)
            utilitySuite = runCatching { SessionUtilityAppsResolver.resolve(this) }.getOrNull()
            timerController = OverlayTimerController(
                settings = prefs,
                onPenaltyFinished = ::handlePenaltyFinished,
                onCooldownFinished = ::handleCooldownFinished,
                onSessionEndedIntoCooldown = ::handleSessionEndedIntoCooldown
            )
            val lockMode = OverlaySessionPolicy.currentLockMode(prefs)
            ProtectionNotificationManager.ensureChannel(this)
            ProtectionNotificationManager.updateOverlay(
                context = this,
                active = true,
                isSession = lockMode == OverlayLockMode.DETOX_SESSION,
                isCooldown = lockMode == OverlayLockMode.REPEAT_BLOCK_COOLDOWN
            )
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
        } catch (t: Throwable) {
            Log.e(TAG, "onCreate failed", t)
            runCatching { stopSelf() }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand")
        try {
            if (!::prefs.isInitialized) {
                prefs = DetoxPreferences(this)
            }
            if (!::permissionManager.isInitialized) {
                permissionManager = SystemPermissionManager(this)
            }

            val penalty = intent?.getBooleanExtra(DetoxServiceController.EXTRA_PENALTY_MODE, false) ?: false
            val lockMode = OverlaySessionPolicy.currentLockMode(prefs)
            val hasActiveLock = lockMode != OverlayLockMode.NONE

            if (intent == null && !hasActiveLock) {
                Log.d(TAG, "Restarted with null intent and no active detox session or cool-down; stopping.")
                stopSelf()
                return START_NOT_STICKY
            }

            stopEscapeMonitoring(resetTracker = true)

            if (penalty) {
                isPenaltyMode = true
                penaltyEndTime = System.currentTimeMillis() + PENALTY_DURATION_MS
                customWarningMessage = intent.getStringExtra(DetoxServiceController.EXTRA_WARNING_MESSAGE)
                customWarningTitle = intent.getStringExtra(DetoxServiceController.EXTRA_WARNING_TITLE)
                customWarningSubtitle = intent.getStringExtra(DetoxServiceController.EXTRA_WARNING_SUBTITLE)
                isWarningSubtitle = intent.getBooleanExtra(DetoxServiceController.EXTRA_WARNING_SUBTITLE_IS_ALERT, false)
            } else {
                clearPenaltyState()
                if (!hasActiveLock) {
                    Log.d(TAG, "Received non-penalty start with no active lock; stopping.")
                    stopSelf()
                    return START_NOT_STICKY
                }
            }

            ProtectionNotificationManager.updateOverlay(
                context = this,
                active = true,
                isSession = lockMode == OverlayLockMode.DETOX_SESSION,
                isCooldown = !isPenaltyMode && lockMode == OverlayLockMode.REPEAT_BLOCK_COOLDOWN
            )

            if (overlayView == null) {
                isRunning = true
                showOverlay()
            } else {
                isRunning = true
                startTimer()
                updateQuickAppsSection()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onStartCommand error", t)
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_STICKY
    }

    private fun clearPenaltyState() {
        isPenaltyMode = false
        penaltyEndTime = 0L
        customWarningMessage = null
        customWarningTitle = null
        customWarningSubtitle = null
        isWarningSubtitle = false
    }

    private fun handlePenaltyFinished() {
        runCatching {
            val now = Calendar.getInstance()
            when (OverlaySessionPolicy.onPenaltyCompleted(prefs, now)) {
                PenaltyCompletionAction.RESUME_SESSION -> {
                    Log.d(TAG, "Penalty finished during active detox session; returning to session overlay.")
                    clearPenaltyState()
                    ProtectionNotificationManager.updateOverlay(this, active = true, isSession = true, isCooldown = false)
                    if (overlayView == null) {
                        showOverlay()
                    } else {
                        startTimer()
                        updateQuickAppsSection()
                    }
                }

                PenaltyCompletionAction.RESUME_COOLDOWN -> {
                    Log.d(TAG, "Penalty finished during active cool-down; returning to cool-down overlay.")
                    clearPenaltyState()
                    ProtectionNotificationManager.updateOverlay(this, active = true, isSession = false, isCooldown = true)
                    if (overlayView == null) {
                        showOverlay()
                    } else {
                        startTimer()
                        updateQuickAppsSection()
                    }
                }

                PenaltyCompletionAction.CLOSE_AND_GO_HOME -> {
                    if (prefs.isActive) {
                        if (prefs.quickLockEndTimeMillis in 1..now.timeInMillis) {
                            prefs.quickLockEndTimeMillis = 0L
                        }
                        prefs.isActive = false
                        DetoxEventStreamHandler.sendEvent("SESSION_ENDED")
                    }
                    DetoxServiceController.navigateToHome(this, clearTask = false)
                    stopSelf()
                }
            }
        }
    }

    private fun handleCooldownFinished() {
        runCatching {
            prefs.reconcileCooldowns()
            DetoxScheduler(this).cancelCooldownEndAlarm()
            if (OverlaySessionPolicy.hasActiveDetoxSession(prefs)) {
                Log.d(TAG, "Cool-down finished during active detox session; switching to session overlay.")
                clearPenaltyState()
                ProtectionNotificationManager.updateOverlay(this, active = true, isSession = true, isCooldown = false)
                if (overlayView == null) {
                    showOverlay()
                } else {
                    startTimer()
                    updateQuickAppsSection()
                }
            } else {
                Log.d(TAG, "Cool-down finished; returning home and stopping overlay.")
                DetoxServiceController.navigateToHome(this, clearTask = false)
                stopSelf()
            }
        }
    }

    private fun handleSessionEndedIntoCooldown() {
        runCatching {
            val nowMs = System.currentTimeMillis()
            if (prefs.isActive) {
                if (prefs.quickLockEndTimeMillis in 1..nowMs) {
                    prefs.quickLockEndTimeMillis = 0L
                }
                prefs.isActive = false
                DetoxEventStreamHandler.sendEvent("SESSION_ENDED")
            }
            Log.d(TAG, "Detox session ended while cool-down is still active; switching to cool-down overlay.")
            clearPenaltyState()
            ProtectionNotificationManager.updateOverlay(this, active = true, isSession = false, isCooldown = true)
            if (overlayView == null) {
                showOverlay()
            } else {
                startTimer()
                updateQuickAppsSection()
            }
        }
    }

    private fun showOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Cannot draw overlays, permission denied.")
            isRunning = false
            runCatching { stopSelf() }
            return
        }
        if (overlayView != null) {
            startTimer()
            updateQuickAppsSection()
            return
        }

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val inflater = getSystemService(Context.LAYOUT_INFLATER_SERVICE) as LayoutInflater

        val wrapper = object : FrameLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }

        inflater.inflate(R.layout.overlay_detox, wrapper, true)
        overlayView = wrapper
        timerController.bindView(wrapper)

        wrapper.findViewById<View>(R.id.btn_quick_phone)?.setOnClickListener {
            utilitySuite?.phone?.let(::launchUtilityApp)
        }
        wrapper.findViewById<View>(R.id.btn_quick_contacts)?.setOnClickListener {
            utilitySuite?.contacts?.let(::launchUtilityApp)
        }
        wrapper.findViewById<View>(R.id.btn_quick_clock)?.setOnClickListener {
            utilitySuite?.clock?.let(::launchUtilityApp)
        }
        updateQuickAppsSection()

        @Suppress("DEPRECATION")
        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        wrapper.isFocusableInTouchMode = true
        wrapper.isClickable = true
        wrapper.requestFocus()

        try {
            windowManager.addView(overlayView, params)
            Log.d(TAG, "Overlay added successfully")
            startTimer()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add overlay view", e)
            overlayView = null
            isRunning = false
            runCatching { stopSelf() }
        }
    }

    private fun updateQuickAppsSection() {
        val root = overlayView ?: return
        val container = root.findViewById<View>(R.id.quick_apps_container) ?: return
        val lockMode = OverlaySessionPolicy.currentLockMode(prefs)
        if (isPenaltyMode || lockMode == OverlayLockMode.NONE) {
            container.visibility = View.GONE
            return
        }

        val suite = utilitySuite ?: runCatching { SessionUtilityAppsResolver.resolve(this) }.getOrNull().also {
            utilitySuite = it
        }
        if (suite == null || !suite.hasAnyApp()) {
            container.visibility = View.GONE
            return
        }

        container.visibility = View.VISIBLE
        root.findViewById<View>(R.id.btn_quick_phone)?.visibility =
            if (suite.phone != null) View.VISIBLE else View.GONE
        root.findViewById<View>(R.id.btn_quick_contacts)?.visibility =
            if (suite.contacts != null) View.VISIBLE else View.GONE
        root.findViewById<View>(R.id.btn_quick_clock)?.visibility =
            if (suite.clock != null) View.VISIBLE else View.GONE

        root.findViewById<TextView>(R.id.quick_apps_hint)?.apply {
            text = if (lockMode == OverlayLockMode.REPEAT_BLOCK_COOLDOWN) {
                "Exiting an allowed app returns you to Cool-Down."
            } else {
                "Exiting an allowed app returns you to Detox."
            }
            setTextColor(Color.parseColor("#64748B"))
        }
    }

    private fun launchUtilityApp(app: ResolvedUtilityApp) {
        if (isPenaltyMode || !OverlaySessionPolicy.hasActiveLock(prefs)) return

        val canMonitorExit = DetoxAccessibilityService.instance != null || permissionManager.hasUsageStatsPermission()
        if (!canMonitorExit) {
            overlayView?.findViewById<TextView>(R.id.quick_apps_hint)?.apply {
                text = "Enable Accessibility or Usage Access in Siyaj to use allowed apps."
                setTextColor(Color.parseColor("#FBBF24"))
            }
            return
        }

        val suite = runCatching { SessionUtilityAppsResolver.resolve(this) }.getOrNull() ?: utilitySuite ?: return
        utilitySuite = suite

        escapeStartWallMs = System.currentTimeMillis()
        lastUsageQueryMs = escapeStartWallMs
        lastUsageResumedPackage = null

        escapeTracker.beginLaunch(suite.allowedPackages, SystemClock.elapsedRealtime())
        isEscapeActive = true

        detachOverlayViewOnly()
        registerScreenOffReceiver()

        val launched = SessionUtilityAppsResolver.launch(this, app)
        if (!launched) {
            restoreSessionOverlay(navigateHome = false)
            overlayView?.findViewById<TextView>(R.id.quick_apps_hint)?.apply {
                text = "Unable to open this app right now."
                setTextColor(Color.parseColor("#FBBF24"))
            }
            return
        }

        startEscapeMonitor()
    }

    private fun detachOverlayViewOnly() {
        if (::timerController.isInitialized) {
            timerController.stop()
        }
        overlayView?.let { view ->
            try {
                if (::windowManager.isInitialized) {
                    windowManager.removeView(view)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to detach overlay view for utility app", e)
            }
            overlayView = null
        }
    }

    private fun onAccessibilityForegroundPackage(packageName: String) {
        mainHandler.post {
            if (!escapeTracker.isEscapeActive) return@post
            if (escapeTracker.onForegroundPackage(packageName, SystemClock.elapsedRealtime()) ==
                EscapeAction.RESTORE_OVERLAY
            ) {
                Log.d(TAG, "User exited allowed utility app to $packageName; restoring Detox overlay.")
                restoreSessionOverlay(navigateHome = true)
            }
        }
    }

    private fun startEscapeMonitor() {
        escapeMonitorRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = object : Runnable {
            override fun run() {
                if (!escapeTracker.isEscapeActive) return

                val now = Calendar.getInstance()
                if (!OverlaySessionPolicy.hasActiveLock(prefs, now)) {
                    Log.d(TAG, "Detox session / cool-down ended while user was in an allowed utility app.")
                    prefs.reconcileCooldowns()
                    DetoxScheduler(this@DetoxOverlayService).cancelCooldownEndAlarm()
                    if (prefs.isActive) {
                        if (prefs.quickLockEndTimeMillis in 1..now.timeInMillis) {
                            prefs.quickLockEndTimeMillis = 0L
                        }
                        prefs.isActive = false
                        DetoxEventStreamHandler.sendEvent("SESSION_ENDED")
                    }
                    stopEscapeMonitoring(resetTracker = true)
                    stopSelf()
                    return
                }

                val allowedPackages = utilitySuite?.allowedPackages.orEmpty()
                val fgPkg = if (DetoxAccessibilityService.instance != null) {
                    DetoxAccessibilityService.instance?.resolveActiveAppPackage()
                } else {
                    queryForegroundPackageFromUsageStats(allowedPackages)
                }

                if (escapeTracker.onForegroundPackage(fgPkg, SystemClock.elapsedRealtime()) ==
                    EscapeAction.RESTORE_OVERLAY
                ) {
                    Log.d(TAG, "Escape monitor detected exit (fg=$fgPkg); restoring Detox overlay.")
                    restoreSessionOverlay(navigateHome = true)
                    return
                }

                mainHandler.postDelayed(this, ESCAPE_POLL_INTERVAL_MS)
            }
        }
        escapeMonitorRunnable = runnable
        mainHandler.postDelayed(runnable, ESCAPE_POLL_INTERVAL_MS)
    }

    private fun queryForegroundPackageFromUsageStats(allowedPackages: Set<String>): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return lastUsageResumedPackage
        val now = System.currentTimeMillis()
        val lookbackStart = (lastUsageQueryMs - 1_500L).coerceAtLeast(escapeStartWallMs)
        val events = runCatching { usm.queryEvents(lookbackStart, now) }.getOrNull()
        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                    event.timeStamp >= escapeStartWallMs &&
                    !event.packageName.isNullOrBlank()
                ) {
                    lastUsageResumedPackage = event.packageName
                }
            }
        }

        if (lastUsageResumedPackage == null && escapeTracker.state == EscapeState.LAUNCHING) {
            val recentEvents = runCatching { usm.queryEvents(now - 60_000L, now) }.getOrNull()
            if (recentEvents != null) {
                val event = UsageEvents.Event()
                var latestRecentPkg: String? = null
                while (recentEvents.hasNextEvent()) {
                    recentEvents.getNextEvent(event)
                    if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                        !event.packageName.isNullOrBlank()
                    ) {
                        latestRecentPkg = event.packageName
                    }
                }
                if (latestRecentPkg != null &&
                    SessionUtilityPolicy.isAllowedDuringEscape(latestRecentPkg, allowedPackages)
                ) {
                    lastUsageResumedPackage = latestRecentPkg
                }
            }
        }

        lastUsageQueryMs = now
        return lastUsageResumedPackage
    }

    private fun handleScreenOffDuringEscape() {
        mainHandler.post {
            if (!escapeTracker.isEscapeActive) return@post
            val dialers = utilitySuite?.dialerPackages.orEmpty()
            if (escapeTracker.onScreenOff(dialers) == EscapeAction.RESTORE_OVERLAY) {
                Log.d(TAG, "Screen turned off outside call; restoring Detox overlay.")
                restoreSessionOverlay(navigateHome = false)
            }
        }
    }

    private fun restoreSessionOverlay(navigateHome: Boolean) {
        stopEscapeMonitoring(resetTracker = true)
        val now = Calendar.getInstance()
        val lockMode = OverlaySessionPolicy.currentLockMode(prefs, now)
        if (lockMode == OverlayLockMode.NONE) {
            prefs.reconcileCooldowns()
            DetoxScheduler(this).cancelCooldownEndAlarm()
            if (prefs.isActive) {
                if (prefs.quickLockEndTimeMillis in 1..now.timeInMillis) {
                    prefs.quickLockEndTimeMillis = 0L
                }
                prefs.isActive = false
                DetoxEventStreamHandler.sendEvent("SESSION_ENDED")
            }
            stopSelf()
            return
        }

        if (navigateHome) {
            DetoxServiceController.navigateToHome(this, clearTask = false)
        }
        clearPenaltyState()
        ProtectionNotificationManager.updateOverlay(
            context = this,
            active = true,
            isSession = lockMode == OverlayLockMode.DETOX_SESSION,
            isCooldown = lockMode == OverlayLockMode.REPEAT_BLOCK_COOLDOWN
        )
        if (overlayView == null) {
            showOverlay()
        } else {
            startTimer()
            updateQuickAppsSection()
        }
    }

    private fun registerScreenOffReceiver() {
        if (screenOffReceiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            ContextCompat.registerReceiver(this, screenOffReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            screenOffReceiverRegistered = true
        }.onFailure { err ->
            Log.w(TAG, "Failed to register screen-off receiver", err)
        }
    }

    private fun stopEscapeMonitoring(resetTracker: Boolean) {
        escapeMonitorRunnable?.let { mainHandler.removeCallbacks(it) }
        escapeMonitorRunnable = null
        if (screenOffReceiverRegistered) {
            runCatching { unregisterReceiver(screenOffReceiver) }
            screenOffReceiverRegistered = false
        }
        if (resetTracker) {
            escapeTracker.reset()
        }
        isEscapeActive = escapeTracker.isEscapeActive
    }

    private fun startTimer() {
        val mode = when {
            isPenaltyMode -> OverlayDisplayMode.PENALTY
            OverlaySessionPolicy.hasActiveDetoxSession(prefs) -> OverlayDisplayMode.DETOX_SESSION
            else -> OverlayDisplayMode.REPEAT_BLOCK_COOLDOWN
        }
        timerController.start(
            mode = mode,
            penaltyEndTimeMillis = penaltyEndTime,
            customWarningTitle = customWarningTitle,
            customWarningMessage = customWarningMessage,
            customWarningSubtitle = customWarningSubtitle,
            isWarningSubtitle = isWarningSubtitle
        )
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        isRunning = false
        stopEscapeMonitoring(resetTracker = true)
        if (activeInstance === this) {
            activeInstance = null
        }
        try {
            if (::timerController.isInitialized) {
                timerController.stop()
            }
            overlayView?.let { view ->
                try {
                    if (::windowManager.isInitialized) {
                        windowManager.removeView(view)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to remove overlay view", e)
                }
                overlayView = null
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onDestroy error", t)
        } finally {
            ProtectionNotificationManager.updateOverlay(this, active = false, isSession = false, isCooldown = false)
            ProtectionNotificationManager.stopForegroundAndRefresh(this)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
