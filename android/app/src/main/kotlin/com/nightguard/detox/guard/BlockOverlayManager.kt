package com.nightguard.detox.guard

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.nightguard.detox.DetoxAccessibilityService
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.BlockInsightsTracker
import com.nightguard.detox.platform.accessibility.BrowserViewIdResolver
import com.nightguard.detox.platform.enforcement.DetoxServiceController

/**
 * Bridges NSFW screen detections directly to the native WindowManager penalty overlay
 * without waking or launching the Flutter engine.
 */
class BlockOverlayManager(
    private val context: Context
) : OverlayBlocker {

    companion object {
        internal fun formatDetectionReason(result: Tier2Result): String {
            val rawLabel = result.topLabel?.trim().orEmpty()
            if (rawLabel.isEmpty()) return "Explicit visual content"
            return rawLabel
                .split('_')
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.lowercase().replaceFirstChar { ch -> ch.uppercase() }
                }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs = DetoxPreferences(context.applicationContext)

    override fun triggerBlock(result: Tier2Result, foregroundPackage: String?) {
        val reason = formatDetectionReason(result)
        val message = "Reason: $reason"

        runCatching { prefs.recordBlockEvent(source = BlockInsightsTracker.SOURCE_AI) }

        mainHandler.post {
            try {
                val accessibility = DetoxAccessibilityService.instance
                val isBrowser = foregroundPackage != null &&
                    BrowserViewIdResolver.isSupportedBrowser(foregroundPackage)

                if (accessibility != null) {
                    accessibility.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                }
                if (accessibility == null || !isBrowser) {
                    DetoxServiceController.navigateToHome(context, clearTask = false)
                }

                DetoxServiceController.handleBlockEnforcement(
                    context = context,
                    title = "Explicit Content Blocked",
                    message = message,
                    onCooldownStarted = {
                        accessibility?.let {
                            runCatching { it.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) }
                        }
                    }
                )
            } catch (t: Throwable) {
                Log.e("BlockOverlayManager", "Failed to trigger block overlay", t)
            }
        }
    }
}
