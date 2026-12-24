package com.nightguard.detox.domain.repository

import com.nightguard.detox.domain.engine.BlockInsightsTracker
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine
import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.model.DetoxScheduleWindow

interface DetoxSettingsRepository {
    var startHour: Int
    var startMinute: Int
    var endHour: Int
    var endMinute: Int
    var isScheduled: Boolean
    var isActive: Boolean
    var isDatingBlockingEnabled: Boolean
    var isAdultBlockingEnabled: Boolean
    var isDrugsBlockingEnabled: Boolean
    var isGamblingBlockingEnabled: Boolean
    var isWhiteSpaceAllow: Boolean
    var isNoVpnSafeSearchOn: Boolean
    var isScreenGuardEnabled: Boolean
    var isScreenGuardStrictMode: Boolean
    var userWebsiteWhitelist: Set<String>
    var userWhitelistWithoutExtension: Set<String>
    var customUserBlockedWebsites: Set<String>
    var customBlockedKeywords: Set<String>

    var isPreventUninstallEnabled: Boolean
        get() = false
        set(_) {}

    var isBlockInstaReelsEnabled: Boolean
        get() = false
        set(_) {}

    var isBlockYtShortsEnabled: Boolean
        get() = false
        set(_) {}

    var isBlockInstaSearchEnabled: Boolean
        get() = false
        set(_) {}

    var isBlockSnapchatStoriesEnabled: Boolean
        get() = false
        set(_) {}

    var isBlockSnapchatWebViewEnabled: Boolean
        get() = false
        set(_) {}

    var isBlockTikTokEnabled: Boolean
        get() = false
        set(_) {}

    var isOnboardingCompleted: Boolean
        get() = true
        set(_) {}

    var totalBlocksCount: Int
        get() = 0
        set(_) {}

    var todayBlocksCount: Int
        get() = 0
        set(_) {}

    var quickLockEndTimeMillis: Long
        get() = 0L
        set(_) {}

    var userBlockedApps: Set<String>
        get() = emptySet()
        set(_) {}

    var userWhitelistedApps: Set<String>
        get() = emptySet()
        set(_) {}

    var autoDetectedBankingApps: Set<String>
        get() = emptySet()
        set(_) {}

    var customBlockedPhrases: Set<String>
        get() = emptySet()
        set(_) {}

    var userWhitelistedKeywords: Set<String>
        get() = emptySet()
        set(_) {}

    var userWhitelistedPhrases: Set<String>
        get() = emptySet()
        set(_) {}

    fun getScheduleConfig(): DetoxScheduleConfig

    fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int)

    fun clearSchedule()

    fun getScheduleWindows(): List<DetoxScheduleWindow> = emptyList()

    fun saveScheduleWindows(windows: List<DetoxScheduleWindow>) {}

    fun recordBlockEvent(
        nowMs: Long = System.currentTimeMillis(),
        source: String = BlockInsightsTracker.SOURCE_CONTENT
    ) {}

    val cleanStreakDays: Int
        get() = 0

    fun getInsights7dSnapshot(
        nowMs: Long = System.currentTimeMillis()
    ): BlockInsightsTracker.InsightsSnapshot = BlockInsightsTracker.buildSnapshot(emptyMap(), nowMs)

    fun recordRepeatBlockStrike(): RepeatBlockCooldownEngine.StrikeOutcome =
        RepeatBlockCooldownEngine.StrikeOutcome.StrikeRecorded(
            strikeCount = 1,
            strikesRemaining = RepeatBlockCooldownEngine.STRIKE_THRESHOLD - 1,
            isWarning = false,
            nextCooldownMinutes = 5
        )

    fun getRepeatBlockCooldownRemainingMillis(): Long = 0L

    fun getRepeatBlockCooldownDurationMinutes(): Int = 5

    fun hasActiveRepeatBlockCooldown(): Boolean = getRepeatBlockCooldownRemainingMillis() > 0L

    fun startPreventUninstallDisableCooldown(): Long = 0L

    fun cancelPreventUninstallDisableCooldown() {}

    fun getPreventUninstallUnlockAtMillis(): Long = 0L

    fun startScreenGuardDisableCooldown(): Long = 0L

    fun cancelScreenGuardDisableCooldown() {}

    fun getScreenGuardDisableUnlockAtMillis(): Long = 0L

    fun startSocialFeatureDisableCooldown(featureKey: String): Long = 0L

    fun cancelSocialFeatureDisableCooldown(featureKey: String) {}

    fun getSocialFeatureDisableUnlockAtMillis(featureKey: String): Long = 0L

    fun startCategoryDisableCooldown(category: String): Long = 0L

    fun cancelCategoryDisableCooldown(category: String) {}

    fun getCategoryDisableUnlockAtMillis(category: String): Long = 0L

    fun reconcileCooldowns() {}

    fun hasAnyPendingCooldown(): Boolean = false

    fun startBlacklistRemovalCooldown(itemType: String, value: String): Long = 0L

    fun cancelBlacklistRemovalCooldown(itemType: String, value: String) {}

    fun getPendingBlacklistRemovalUnlockAtMillis(itemType: String): Map<String, Long> = emptyMap()
}
