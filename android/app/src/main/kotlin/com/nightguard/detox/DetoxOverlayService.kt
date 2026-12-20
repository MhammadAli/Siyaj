package com.nightguard.detox

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.bridge.DetoxEventStreamHandler
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.enforcement.ProtectionNotificationManager
import com.nightguard.detox.platform.overlay.OverlaySessionPolicy
import com.nightguard.detox.platform.overlay.OverlayTimerController
import com.nightguard.detox.platform.overlay.PenaltyCompletionAction
import java.util.Calendar

class DetoxOverlayService : Service() {

    companion object {
        private const val TAG = "DetoxOverlayService"
        private const val PENALTY_DURATION_MS = 5_000L

        @Volatile
        var isRunning = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: DetoxPreferences
    private lateinit var timerController: OverlayTimerController
    private var overlayView: View? = null

    private var isPenaltyMode = false
    private var penaltyEndTime: Long = 0L
    private var customWarningMessage: String? = null
    private var customWarningTitle: String? = null

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate")
        try {
            prefs = DetoxPreferences(this)
            timerController = OverlayTimerController(
                settings = prefs,
                onPenaltyFinished = ::handlePenaltyFinished
            )
            val sessionActive = OverlaySessionPolicy.hasActiveDetoxSession(prefs)
            ProtectionNotificationManager.ensureChannel(this)
            ProtectionNotificationManager.updateOverlay(this, active = true, isSession = sessionActive)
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
            val penalty = intent?.getBooleanExtra(DetoxServiceController.EXTRA_PENALTY_MODE, false) ?: false
            val sessionActive = OverlaySessionPolicy.hasActiveDetoxSession(prefs)

            if (intent == null && !sessionActive) {
                Log.d(TAG, "Restarted with null intent and no active detox session; stopping.")
                stopSelf()
                return START_NOT_STICKY
            }

            if (penalty) {
                isPenaltyMode = true
                penaltyEndTime = System.currentTimeMillis() + PENALTY_DURATION_MS
                customWarningMessage = intent?.getStringExtra(DetoxServiceController.EXTRA_WARNING_MESSAGE)
                customWarningTitle = intent?.getStringExtra(DetoxServiceController.EXTRA_WARNING_TITLE)
            } else {
                isPenaltyMode = false
                penaltyEndTime = 0L
                customWarningMessage = null
                customWarningTitle = null
            }

            ProtectionNotificationManager.updateOverlay(this, active = true, isSession = !isPenaltyMode || sessionActive)

            if (overlayView == null) {
                isRunning = true
                showOverlay()
            } else {
                isRunning = true
                startTimer()
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onStartCommand error", t)
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_STICKY
    }

    private fun handlePenaltyFinished() {
        runCatching {
            val now = Calendar.getInstance()
            when (OverlaySessionPolicy.onPenaltyCompleted(prefs, now)) {
                PenaltyCompletionAction.RESUME_SESSION -> {
                    Log.d(TAG, "Penalty finished during active detox session; returning to session overlay.")
                    isPenaltyMode = false
                    penaltyEndTime = 0L
                    customWarningMessage = null
                    customWarningTitle = null
                    ProtectionNotificationManager.updateOverlay(this, active = true, isSession = true)
                    if (overlayView == null) {
                        showOverlay()
                    } else {
                        startTimer()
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

    private fun showOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Cannot draw overlays, permission denied.")
            isRunning = false
            runCatching { stopSelf() }
            return
        }
        if (overlayView != null) {
            startTimer()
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

    private fun startTimer() {
        timerController.start(
            isPenaltyMode = isPenaltyMode,
            penaltyEndTimeMillis = penaltyEndTime,
            customWarningTitle = customWarningTitle,
            customWarningMessage = customWarningMessage
        )
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy")
        isRunning = false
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
            ProtectionNotificationManager.updateOverlay(this, active = false, isSession = false)
            ProtectionNotificationManager.stopForegroundAndRefresh(this)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
