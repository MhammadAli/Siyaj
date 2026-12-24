package com.nightguard.detox.platform.enforcement

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.nightguard.detox.DetoxOverlayService
import com.nightguard.detox.DetoxWatcherService
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine
import com.nightguard.detox.platform.permission.SystemPermissionManager

object DetoxServiceController {

    private const val TAG = "DetoxServiceController"

    const val EXTRA_PENALTY_MODE = "PENALTY_MODE"
    const val EXTRA_WARNING_MESSAGE = "WARNING_MESSAGE"
    const val EXTRA_WARNING_TITLE = "WARNING_TITLE"
    const val EXTRA_WARNING_SUBTITLE = "WARNING_SUBTITLE"
    const val EXTRA_WARNING_SUBTITLE_IS_ALERT = "WARNING_SUBTITLE_IS_ALERT"
    const val EXTRA_COOLDOWN_MODE = "COOLDOWN_MODE"

    fun startSessionOverlay(context: Context) {
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DetoxOverlayService::class.java)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start session overlay service", e)
        }
    }

    fun startCooldownOverlay(context: Context) {
        try {
            val intent = Intent(context, DetoxOverlayService::class.java).apply {
                putExtra(EXTRA_PENALTY_MODE, false)
                putExtra(EXTRA_COOLDOWN_MODE, true)
            }
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start cooldown overlay service", e)
        }
    }

    fun startPenaltyOverlay(
        context: Context,
        message: String? = null,
        title: String? = null,
        subtitle: String? = null,
        isWarningSubtitle: Boolean = false
    ) {
        try {
            val intent = Intent(context, DetoxOverlayService::class.java).apply {
                putExtra(EXTRA_PENALTY_MODE, true)
                if (message != null) putExtra(EXTRA_WARNING_MESSAGE, message)
                if (title != null) putExtra(EXTRA_WARNING_TITLE, title)
                if (subtitle != null) putExtra(EXTRA_WARNING_SUBTITLE, subtitle)
                putExtra(EXTRA_WARNING_SUBTITLE_IS_ALERT, isWarningSubtitle)
            }
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start penalty overlay service", e)
        }
    }

    fun handleBlockEnforcement(
        context: Context,
        title: String? = null,
        message: String? = null,
        isTamper: Boolean = false,
        onCooldownStarted: (() -> Unit)? = null
    ): RepeatBlockCooldownEngine.StrikeOutcome {
        val prefs = DetoxPreferences(context.applicationContext)
        val outcome = prefs.recordRepeatBlockStrike()
        when (outcome) {
            is RepeatBlockCooldownEngine.StrikeOutcome.CooldownTriggered -> {
                onCooldownStarted?.invoke()
                navigateToHome(context, clearTask = false)
                DetoxScheduler(context).scheduleCooldownEnd(outcome.durationMs)
                startCooldownOverlay(context)
            }

            is RepeatBlockCooldownEngine.StrikeOutcome.AlreadyInCooldown -> {
                if (isTamper) {
                    startPenaltyOverlay(
                        context = context,
                        message = message,
                        title = title
                    )
                } else if (!DetoxOverlayService.isRunning || DetoxOverlayService.isEscapeActive) {
                    navigateToHome(context, clearTask = false)
                    startCooldownOverlay(context)
                }
            }

            is RepeatBlockCooldownEngine.StrikeOutcome.StrikeRecorded -> {
                if (outcome.isWarning) {
                    val warningSub = RepeatBlockCooldownEngine.formatWarningSubtitle(
                        strikeCount = outcome.strikeCount,
                        nextCooldownMinutes = outcome.nextCooldownMinutes
                    )
                    startPenaltyOverlay(
                        context = context,
                        message = message,
                        title = title,
                        subtitle = warningSub,
                        isWarningSubtitle = true
                    )
                } else {
                    startPenaltyOverlay(
                        context = context,
                        message = message,
                        title = title
                    )
                }
            }

            is RepeatBlockCooldownEngine.StrikeOutcome.Deduplicated -> {
                if (outcome.strikeCount == RepeatBlockCooldownEngine.WARNING_STRIKE_COUNT) {
                    val warningSub = RepeatBlockCooldownEngine.formatWarningSubtitle(
                        strikeCount = outcome.strikeCount,
                        nextCooldownMinutes = outcome.nextCooldownMinutes
                    )
                    startPenaltyOverlay(
                        context = context,
                        message = message,
                        title = title,
                        subtitle = warningSub,
                        isWarningSubtitle = true
                    )
                } else {
                    startPenaltyOverlay(
                        context = context,
                        message = message,
                        title = title
                    )
                }
            }
        }
        return outcome
    }

    fun stopOverlay(context: Context) {
        try {
            context.stopService(Intent(context, DetoxOverlayService::class.java))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop overlay service", e)
        }
    }

    fun startWatcherIfPermitted(
        context: Context,
        permissionManager: SystemPermissionManager = SystemPermissionManager(context)
    ) {
        if (!permissionManager.hasUsageStatsPermission()) return
        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DetoxWatcherService::class.java)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start watcher service", e)
        }
    }

    fun navigateToHome(context: Context, clearTask: Boolean = true) {
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = if (clearTask) {
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                } else {
                    Intent.FLAG_ACTIVITY_NEW_TASK
                }
            }
            context.startActivity(homeIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to navigate to home screen", e)
        }
    }
}
