package com.nightguard.detox.platform.overlay

import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Calendar

enum class OverlayLockMode {
    DETOX_SESSION,
    REPEAT_BLOCK_COOLDOWN,
    NONE
}

enum class PenaltyCompletionAction {
    RESUME_SESSION,
    RESUME_COOLDOWN,
    CLOSE_AND_GO_HOME
}

object OverlaySessionPolicy {

    fun hasActiveDetoxSession(
        settings: DetoxSettingsRepository,
        now: Calendar = Calendar.getInstance()
    ): Boolean {
        if (!settings.isActive) return false
        return DetoxScheduleEvaluator.activeEndMillis(
            windows = settings.getScheduleWindows(),
            quickLockEndMillis = settings.quickLockEndTimeMillis,
            now = now
        ) != null
    }

    fun hasActiveRepeatBlockCooldown(settings: DetoxSettingsRepository): Boolean {
        return settings.hasActiveRepeatBlockCooldown()
    }

    fun currentLockMode(
        settings: DetoxSettingsRepository,
        now: Calendar = Calendar.getInstance()
    ): OverlayLockMode {
        return when {
            hasActiveDetoxSession(settings, now) -> OverlayLockMode.DETOX_SESSION
            hasActiveRepeatBlockCooldown(settings) -> OverlayLockMode.REPEAT_BLOCK_COOLDOWN
            else -> OverlayLockMode.NONE
        }
    }

    fun hasActiveLock(
        settings: DetoxSettingsRepository,
        now: Calendar = Calendar.getInstance()
    ): Boolean = currentLockMode(settings, now) != OverlayLockMode.NONE

    fun onPenaltyCompleted(
        settings: DetoxSettingsRepository,
        now: Calendar = Calendar.getInstance()
    ): PenaltyCompletionAction {
        return when (currentLockMode(settings, now)) {
            OverlayLockMode.DETOX_SESSION -> PenaltyCompletionAction.RESUME_SESSION
            OverlayLockMode.REPEAT_BLOCK_COOLDOWN -> PenaltyCompletionAction.RESUME_COOLDOWN
            OverlayLockMode.NONE -> PenaltyCompletionAction.CLOSE_AND_GO_HOME
        }
    }
}
