package com.nightguard.detox.guard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.nightguard.detox.DetoxAccessibilityService
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.permission.SystemPermissionManager
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.Calendar

/**
 * MethodChannel handler (`com.nightguard.detox/screen_guard`) connecting Flutter UI
 * to Android 11+ silent Accessibility capture or Android 9-10 MediaProjection fallback.
 */
class ScreenGuardMethodCallHandler(
    private val activity: Activity,
    private val prefs: DetoxPreferences = DetoxPreferences(activity)
) : MethodChannel.MethodCallHandler {

    companion object {
        const val CHANNEL_NAME = "com.nightguard.detox/screen_guard"
        const val REQUEST_CODE_MEDIA_PROJECTION = 9401
    }

    private var pendingStartResult: MethodChannel.Result? = null

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        try {
            when (call.method) {
                "getScreenGuardStatus" -> result.success(buildStatusMap())

                "startScreenGuard" -> handleStartScreenGuard(result)

                "stopScreenGuard" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    val currentlyRunning = ScreenGuardController.getStatsSnapshot(activity, prefs).isRunning
                    if (!prefs.isScreenGuardEnabled && !currentlyRunning) {
                        result.success(true)
                        return
                    }
                    if (!prefs.isScreenGuardEnabled) {
                        prefs.isScreenGuardEnabled = true
                    }
                    prefs.startScreenGuardDisableCooldown()
                    result.success(true)
                }

                "cancelScreenGuardDisable" -> {
                    prefs.reconcileCooldowns()
                    prefs.cancelScreenGuardDisableCooldown()
                    result.success(true)
                }

                "setStrictMode" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    prefs.isScreenGuardStrictMode = call.argument<Boolean>("enabled") ?: false
                    result.success(true)
                }

                "openOemBatterySettings" -> {
                    result.success(OemAutostartHelper.openAutostartOrBatterySettings(activity))
                }

                else -> result.notImplemented()
            }
        } catch (t: Throwable) {
            runCatching {
                result.error("INTERNAL_ERROR", t.message ?: "Unexpected Screen Guard error.", null)
            }
        }
    }

    private fun handleStartScreenGuard(result: MethodChannel.Result) {
        val snapshot = ScreenGuardController.getStatsSnapshot(activity, prefs)
        if (snapshot.isRunning) {
            result.success(true)
            return
        }
        if (!Settings.canDrawOverlays(activity)) {
            result.error(
                "OVERLAY_PERMISSION_REQUIRED",
                "Display Over Other Apps permission is required before starting AI Screen Guard.",
                null
            )
            return
        }
        if (!ModelAssetStager.areModelsBundled(activity)) {
            result.error(
                "MODELS_MISSING",
                "AI Screen Guard files are unavailable. Please reinstall the app.",
                null
            )
            return
        }

        val permissionManager = SystemPermissionManager(activity)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val isAccessibilityReady = permissionManager.isAccessibilityServiceEnabled() &&
                DetoxAccessibilityService.instance != null
            if (!isAccessibilityReady) {
                result.error(
                    "ACCESSIBILITY_PERMISSION_REQUIRED",
                    "Enable Night Guard Accessibility Service in Protection Setup for silent screen protection.",
                    null
                )
                return
            }
            prefs.cancelScreenGuardDisableCooldown()
            prefs.isScreenGuardEnabled = true
            val started = ScreenGuardController.startAccessibilityMode(activity.applicationContext)
            result.success(started)
            return
        }

        val hasForegroundDetector = permissionManager.isAccessibilityServiceEnabled() ||
            permissionManager.hasUsageStatsPermission()
        if (!hasForegroundDetector) {
            result.error(
                "FOREGROUND_DETECTOR_REQUIRED",
                "Enable Accessibility Service or Usage Access in Protection Setup so AI Screen Guard can detect active apps.",
                null
            )
            return
        }

        pendingStartResult?.error("CANCELLED", "Superseded by another start request.", null)
        pendingStartResult = result

        DetoxAccessibilityService.beginSettingPermissionRequest()
        val projectionManager =
            activity.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(
                projectionManager.createScreenCaptureIntent(),
                REQUEST_CODE_MEDIA_PROJECTION
            )
        } catch (e: Exception) {
            DetoxAccessibilityService.endSettingPermissionRequest()
            pendingStartResult = null
            result.error(
                "PROJECTION_PROMPT_FAILED",
                e.message ?: "Unable to request screen capture permission.",
                null
            )
        }
    }

    fun handleActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        if (requestCode != REQUEST_CODE_MEDIA_PROJECTION) return false
        DetoxAccessibilityService.endSettingPermissionRequest()

        val result = pendingStartResult
        pendingStartResult = null
        if (result == null) return true

        return try {
            if (resultCode != Activity.RESULT_OK || data == null) {
                runCatching { result.success(false) }
                return true
            }

            prefs.cancelScreenGuardDisableCooldown()
            prefs.isScreenGuardEnabled = true
            ScreenGuardService.cancelInterruptedNotification(activity)
            ScreenGuardController.awaitProjectionStart(timeoutMs = 3_500L) { started, error ->
                if (started) {
                    runCatching { result.success(true) }
                } else {
                    prefs.isScreenGuardEnabled = false
                    runCatching {
                        result.error(
                            "START_FAILED",
                            error ?: "Failed to start AI Screen Guard.",
                            null
                        )
                    }
                }
            }

            val startIntent = Intent(activity, ScreenGuardService::class.java).apply {
                action = ScreenGuardService.ACTION_START
                putExtra(ScreenGuardService.EXTRA_RESULT_CODE, resultCode)
                putExtra(ScreenGuardService.EXTRA_RESULT_DATA, data)
            }
            try {
                ContextCompat.startForegroundService(activity, startIntent)
            } catch (e: Exception) {
                ScreenGuardController.notifyProjectionStartResult(
                    started = false,
                    error = e.message ?: "Failed to start AI Screen Guard."
                )
            }
            true
        } catch (t: Throwable) {
            runCatching {
                result.error("INTERNAL_ERROR", t.message ?: "Failed to process screen capture result.", null)
            }
            true
        }
    }

    private fun reconcileStaleActiveState() {
        if (!prefs.isActive) return
        val now = Calendar.getInstance()
        val activeEnd = DetoxScheduleEvaluator.activeEndMillis(
            windows = prefs.getScheduleWindows(),
            quickLockEndMillis = prefs.quickLockEndTimeMillis,
            now = now
        )
        if (activeEnd == null) {
            prefs.quickLockEndTimeMillis = 0L
            prefs.isActive = false
            DetoxServiceController.stopOverlay(activity)
        }
    }

    private fun buildStatusMap(): Map<String, Any> {
        val stats = ScreenGuardController.getStatsSnapshot(activity, prefs)
        return mapOf(
            "isRunning" to stats.isRunning,
            "isPausedScreenOff" to stats.isPausedScreenOff,
            "isStrictMode" to stats.isStrictMode,
            "modelsReady" to stats.modelsReady,
            "modelLoaded" to stats.modelLoaded,
            "captureMode" to stats.captureMode,
            "pollingIntervalMs" to stats.pollingIntervalMs,
            "framesCaptured" to stats.framesCaptured,
            "framesSkippedDiff" to stats.framesSkippedDiff,
            "framesSkippedSecure" to stats.framesSkippedSecure,
            "framesEvaluated" to stats.framesEvaluated,
            "blocksTriggered" to stats.blocksTriggered,
            "lastInferenceMs" to stats.lastInferenceMs,
            "lastMaxScore" to stats.lastMaxScore.toDouble(),
            "lastTopLabel" to stats.lastTopLabel,
            "lastForegroundApp" to stats.lastForegroundApp,
            "lastScreenSecure" to stats.lastScreenSecure,
            "lastStopReason" to stats.lastStopReason,
            "wasInterrupted" to stats.wasInterrupted,
            "disableUnlockAtMillis" to stats.disableUnlockAtMillis,
            "oemManufacturer" to stats.oemManufacturer
        )
    }
}
