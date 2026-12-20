package com.nightguard.detox.platform.overlay

import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Calendar

enum class PenaltyCompletionAction {
    RESUME_SESSION,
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

    fun onPenaltyCompleted(
        settings: DetoxSettingsRepository,
        now: Calendar = Calendar.getInstance()
    ): PenaltyCompletionAction {
        return if (hasActiveDetoxSession(settings, now)) {
            PenaltyCompletionAction.RESUME_SESSION
        } else {
            PenaltyCompletionAction.CLOSE_AND_GO_HOME
        }
    }
}
