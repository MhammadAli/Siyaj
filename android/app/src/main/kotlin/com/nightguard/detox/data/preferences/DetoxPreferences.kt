package com.nightguard.detox.data.preferences

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.nightguard.detox.domain.engine.BlockInsightsTracker
import com.nightguard.detox.domain.engine.CooldownState
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine
import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.model.DetoxScheduleWindow
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DetoxPreferences(context: Context) : DetoxSettingsRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREF_NAME = "detox_prefs"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_START_MINUTE = "start_minute"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_END_MINUTE = "end_minute"
        private const val KEY_IS_SCHEDULED = "is_scheduled"
        private const val KEY_IS_ACTIVE = "is_active"
        private const val KEY_DATING_BLOCKING = "dating_blocking_enabled"
        private const val KEY_DRUGS_BLOCKING = "drugs_blocking_enabled"
        private const val KEY_GAMBLING_BLOCKING = "gambling_blocking_enabled"
        private const val KEY_WHITE_SPACE_ALLOW = "white_space_allow"
        private const val KEY_USER_WHITELIST = "user_website_whitelist"
        private const val KEY_USER_WHITELIST_NO_EXT = "user_whitelist_no_ext"
        private const val KEY_USER_BLOCKED_WEBSITES = "user_blocked_websites"
        private const val KEY_USER_BLOCKED_KEYWORDS = "user_blocked_keywords"
        private const val KEY_SCREEN_GUARD_ENABLED = "screen_guard_enabled"
        private const val KEY_SCREEN_GUARD_STRICT_MODE = "screen_guard_strict_mode"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_TOTAL_BLOCKS_COUNT = "total_blocks_count"
        private const val KEY_TODAY_BLOCKS_COUNT = "today_blocks_count"
        private const val KEY_TODAY_BLOCKS_DAY_KEY = "today_blocks_day_key"
        private const val KEY_INSIGHTS_DAILY_7D = "insights_daily_7d"
        private const val KEY_CLEAN_STREAK_ANCHOR_DAY = "clean_streak_anchor_day"
        private const val KEY_SCHEDULE_WINDOWS = "schedule_windows_serialized"
        private const val KEY_QUICK_LOCK_END_MS = "quick_lock_end_ms"
        private const val KEY_USER_BLOCKED_APPS = "user_blocked_apps"
        private const val KEY_USER_WHITELISTED_APPS = "user_whitelisted_apps"
        private const val KEY_USER_BLOCKED_PHRASES = "user_blocked_phrases"
        private const val KEY_USER_WHITELISTED_KEYWORDS = "user_whitelisted_keywords"
        private const val KEY_USER_WHITELISTED_PHRASES = "user_whitelisted_phrases"
        private const val KEY_AUTO_DETECTED_BANKING_APPS = "auto_detected_banking_apps"
        private const val KEY_PREVENT_UNINSTALL_ENABLED = "prevent_uninstall_enabled"
        private const val KEY_BLOCK_INSTA_REELS = "block_insta_reels_enabled"
        private const val KEY_BLOCK_YT_SHORTS = "block_yt_shorts_enabled"
        private const val KEY_BLOCK_INSTA_SEARCH = "block_insta_search_enabled"
        private const val KEY_BLOCK_SNAPCHAT_STORIES = "block_snapchat_stories_enabled"
        private const val KEY_BLOCK_SNAPCHAT_WEBVIEW = "block_snapchat_webview_enabled"
        private const val KEY_BLOCK_TIKTOK = "block_tiktok_enabled"

        const val COOLDOWN_KEY_PREVENT_UNINSTALL = "prevent_uninstall"
        const val COOLDOWN_KEY_SCREEN_GUARD = "screen_guard"
        const val COOLDOWN_KEY_REPEAT_BLOCK = "repeat_block"
        const val COOLDOWN_KEY_DRUGS = "drugs"
        const val COOLDOWN_KEY_GAMBLING = "gambling"
        const val COOLDOWN_KEY_DATING = "dating"
        const val COOLDOWN_KEY_BLOCK_INSTA_REELS = "block_insta_reels"
        const val COOLDOWN_KEY_BLOCK_YT_SHORTS = "block_yt_shorts"
        const val COOLDOWN_KEY_BLOCK_INSTA_SEARCH = "block_insta_search"
        const val COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES = "block_snapchat_stories"
        const val COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW = "block_snapchat_webview"
        const val COOLDOWN_KEY_BLOCK_TIKTOK = "block_tiktok"

        const val BLACKLIST_TYPE_APP = "app"
        const val BLACKLIST_TYPE_DOMAIN = "domain"
        const val BLACKLIST_TYPE_WORD = "word"
        const val BLACKLIST_TYPE_PHRASE = "phrase"
        private const val KEY_PENDING_BLACKLIST_COOLDOWNS = "pending_blacklist_cooldown_ids"
        private const val KEY_RB_STRIKES = "repeat_block_strikes"
        private const val KEY_RB_ESCALATION_LEVEL = "repeat_block_escalation_level"
        private const val KEY_RB_LAST_COOLDOWN_END_WALL_MS = "repeat_block_last_end_wall_ms"
        private const val KEY_RB_LAST_COOLDOWN_END_ELAPSED_MS = "repeat_block_last_end_elapsed_ms"

        private val ALL_COOLDOWN_KEYS = listOf(
            COOLDOWN_KEY_PREVENT_UNINSTALL,
            COOLDOWN_KEY_SCREEN_GUARD,
            COOLDOWN_KEY_DRUGS,
            COOLDOWN_KEY_GAMBLING,
            COOLDOWN_KEY_DATING,
            COOLDOWN_KEY_BLOCK_INSTA_REELS,
            COOLDOWN_KEY_BLOCK_YT_SHORTS,
            COOLDOWN_KEY_BLOCK_INSTA_SEARCH,
            COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES,
            COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW,
            COOLDOWN_KEY_BLOCK_TIKTOK
        )
    }

    private val cooldownLock = Any()

    private fun readStringSetCopy(key: String): Set<String> {
        val raw = prefs.getStringSet(key, null) ?: return emptySet()
        return HashSet(raw)
    }

    private fun writeStringSetCopy(key: String, value: Set<String>) {
        prefs.edit().putStringSet(key, HashSet(value)).apply()
    }

    private fun currentDayKey(nowMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    override var startHour: Int
        get() = prefs.getInt(KEY_START_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_START_HOUR, value).apply()

    override var startMinute: Int
        get() = prefs.getInt(KEY_START_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_START_MINUTE, value).apply()

    override var endHour: Int
        get() = prefs.getInt(KEY_END_HOUR, 0)
        set(value) = prefs.edit().putInt(KEY_END_HOUR, value).apply()

    override var endMinute: Int
        get() = prefs.getInt(KEY_END_MINUTE, 0)
        set(value) = prefs.edit().putInt(KEY_END_MINUTE, value).apply()

    override var isScheduled: Boolean
        get() = prefs.getBoolean(KEY_IS_SCHEDULED, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_SCHEDULED, value).apply()

    override var isActive: Boolean
        get() = prefs.getBoolean(KEY_IS_ACTIVE, false)
        set(value) = prefs.edit().putBoolean(KEY_IS_ACTIVE, value).apply()

    override var isDatingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DATING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_DATING_BLOCKING, value).apply()

    override var isAdultBlockingEnabled: Boolean
        get() = true
        set(_) {
            // Adult Sites protection is always enabled.
        }

    override var isDrugsBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_DRUGS_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_DRUGS_BLOCKING, value).apply()

    override var isGamblingBlockingEnabled: Boolean
        get() = prefs.getBoolean(KEY_GAMBLING_BLOCKING, false)
        set(value) = prefs.edit().putBoolean(KEY_GAMBLING_BLOCKING, value).apply()

    override var isWhiteSpaceAllow: Boolean
        get() = prefs.getBoolean(KEY_WHITE_SPACE_ALLOW, true)
        set(value) = prefs.edit().putBoolean(KEY_WHITE_SPACE_ALLOW, value).apply()

    override var userWebsiteWhitelist: Set<String>
        get() = readStringSetCopy(KEY_USER_WHITELIST)
        set(value) = writeStringSetCopy(KEY_USER_WHITELIST, value)

    override var userWhitelistWithoutExtension: Set<String>
        get() = readStringSetCopy(KEY_USER_WHITELIST_NO_EXT)
        set(value) = writeStringSetCopy(KEY_USER_WHITELIST_NO_EXT, value)

    override var customUserBlockedWebsites: Set<String>
        get() = readStringSetCopy(KEY_USER_BLOCKED_WEBSITES)
        set(value) = writeStringSetCopy(KEY_USER_BLOCKED_WEBSITES, value)

    override var customBlockedKeywords: Set<String>
        get() = readStringSetCopy(KEY_USER_BLOCKED_KEYWORDS)
        set(value) = writeStringSetCopy(KEY_USER_BLOCKED_KEYWORDS, value)

    override var isNoVpnSafeSearchOn: Boolean
        get() = true
        set(_) {
            // SafeSearch is always enforced alongside Adult Sites protection.
        }

    override var isScreenGuardEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_GUARD_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_GUARD_ENABLED, value).apply()

    override var isScreenGuardStrictMode: Boolean
        get() = prefs.getBoolean(KEY_SCREEN_GUARD_STRICT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_SCREEN_GUARD_STRICT_MODE, value).apply()

    override var isPreventUninstallEnabled: Boolean
        get() = prefs.getBoolean(KEY_PREVENT_UNINSTALL_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_PREVENT_UNINSTALL_ENABLED, value).apply()

    override var isBlockInstaReelsEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_INSTA_REELS, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_INSTA_REELS, value).apply()

    override var isBlockYtShortsEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_YT_SHORTS, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_YT_SHORTS, value).apply()

    override var isBlockInstaSearchEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_INSTA_SEARCH, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_INSTA_SEARCH, value).apply()

    override var isBlockSnapchatStoriesEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SNAPCHAT_STORIES, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SNAPCHAT_STORIES, value).apply()

    override var isBlockSnapchatWebViewEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_SNAPCHAT_WEBVIEW, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_SNAPCHAT_WEBVIEW, value).apply()

    override var isBlockTikTokEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_TIKTOK, false)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_TIKTOK, value).apply()

    override var isOnboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, value).apply()

    override var totalBlocksCount: Int
        get() = prefs.getInt(KEY_TOTAL_BLOCKS_COUNT, 0)
        set(value) = prefs.edit().putInt(KEY_TOTAL_BLOCKS_COUNT, value).apply()

    override var todayBlocksCount: Int
        get() {
            val today = currentDayKey(System.currentTimeMillis())
            val storedDay = prefs.getString(KEY_TODAY_BLOCKS_DAY_KEY, null)
            return if (storedDay == today) prefs.getInt(KEY_TODAY_BLOCKS_COUNT, 0) else 0
        }
        set(value) {
            val today = currentDayKey(System.currentTimeMillis())
            prefs.edit()
                .putString(KEY_TODAY_BLOCKS_DAY_KEY, today)
                .putInt(KEY_TODAY_BLOCKS_COUNT, value)
                .apply()
        }

    override var quickLockEndTimeMillis: Long
        get() = prefs.getLong(KEY_QUICK_LOCK_END_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_QUICK_LOCK_END_MS, value).apply()

    override var userBlockedApps: Set<String>
        get() = readStringSetCopy(KEY_USER_BLOCKED_APPS)
        set(value) = writeStringSetCopy(KEY_USER_BLOCKED_APPS, value)

    override var userWhitelistedApps: Set<String>
        get() = readStringSetCopy(KEY_USER_WHITELISTED_APPS)
        set(value) = writeStringSetCopy(KEY_USER_WHITELISTED_APPS, value)

    override var autoDetectedBankingApps: Set<String>
        get() = readStringSetCopy(KEY_AUTO_DETECTED_BANKING_APPS)
        set(value) = writeStringSetCopy(KEY_AUTO_DETECTED_BANKING_APPS, value)

    override var customBlockedPhrases: Set<String>
        get() = readStringSetCopy(KEY_USER_BLOCKED_PHRASES)
        set(value) = writeStringSetCopy(KEY_USER_BLOCKED_PHRASES, value)

    override var userWhitelistedKeywords: Set<String>
        get() = readStringSetCopy(KEY_USER_WHITELISTED_KEYWORDS)
        set(value) = writeStringSetCopy(KEY_USER_WHITELISTED_KEYWORDS, value)

    override var userWhitelistedPhrases: Set<String>
        get() = readStringSetCopy(KEY_USER_WHITELISTED_PHRASES)
        set(value) = writeStringSetCopy(KEY_USER_WHITELISTED_PHRASES, value)

    override val cleanStreakDays: Int
        get() {
            val today = BlockInsightsTracker.dayKeyForMillis(System.currentTimeMillis())
            val anchor = prefs.getString(KEY_CLEAN_STREAK_ANCHOR_DAY, null)
            if (anchor.isNullOrBlank()) {
                prefs.edit().putString(KEY_CLEAN_STREAK_ANCHOR_DAY, today).apply()
                return 0
            }
            return BlockInsightsTracker.daysBetweenDayKeys(anchor, today)
        }

    override fun getInsights7dSnapshot(nowMs: Long): BlockInsightsTracker.InsightsSnapshot {
        val buckets = BlockInsightsTracker.deserialize(prefs.getString(KEY_INSIGHTS_DAILY_7D, null))
        return BlockInsightsTracker.buildSnapshot(buckets, nowMs)
    }

    override fun recordBlockEvent(nowMs: Long, source: String) {
        val today = currentDayKey(nowMs)
        val storedDay = prefs.getString(KEY_TODAY_BLOCKS_DAY_KEY, null)
        val nextToday = if (storedDay == today) prefs.getInt(KEY_TODAY_BLOCKS_COUNT, 0) + 1 else 1
        val nextTotal = prefs.getInt(KEY_TOTAL_BLOCKS_COUNT, 0) + 1

        val currentBuckets = BlockInsightsTracker.deserialize(prefs.getString(KEY_INSIGHTS_DAILY_7D, null))
        val updatedBuckets = BlockInsightsTracker.recordEvent(currentBuckets, nowMs, source)

        val editor = prefs.edit()
            .putString(KEY_TODAY_BLOCKS_DAY_KEY, today)
            .putInt(KEY_TODAY_BLOCKS_COUNT, nextToday)
            .putInt(KEY_TOTAL_BLOCKS_COUNT, nextTotal)
            .putString(KEY_INSIGHTS_DAILY_7D, BlockInsightsTracker.serialize(updatedBuckets))

        if (BlockInsightsTracker.shouldResetCleanStreak(source)) {
            editor.putString(KEY_CLEAN_STREAK_ANCHOR_DAY, today)
        } else if (prefs.getString(KEY_CLEAN_STREAK_ANCHOR_DAY, null).isNullOrBlank()) {
            editor.putString(KEY_CLEAN_STREAK_ANCHOR_DAY, today)
        }
        editor.apply()
    }

    override fun startPreventUninstallDisableCooldown(): Long =
        startPreventUninstallDisableCooldown(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun startPreventUninstallDisableCooldown(nowWallMs: Long, nowElapsedMs: Long): Long {
        if (!isPreventUninstallEnabled) return 0L
        synchronized(cooldownLock) {
            val existing = getPreventUninstallUnlockAtMillis(nowWallMs, nowElapsedMs)
            if (existing > 0L) return existing
            val anchor = CooldownState.start(
                durationMs = CooldownState.PREVENT_UNINSTALL_COOLDOWN_MS,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            writeAnchor(COOLDOWN_KEY_PREVENT_UNINSTALL, anchor)
            return nowWallMs + anchor.remainingAtAnchorMs
        }
    }

    override fun cancelPreventUninstallDisableCooldown() {
        synchronized(cooldownLock) {
            clearAnchor(COOLDOWN_KEY_PREVENT_UNINSTALL)
        }
    }

    override fun getPreventUninstallUnlockAtMillis(): Long =
        getPreventUninstallUnlockAtMillis(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun getPreventUninstallUnlockAtMillis(nowWallMs: Long, nowElapsedMs: Long): Long {
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            val anchor = readAnchor(COOLDOWN_KEY_PREVENT_UNINSTALL) ?: return 0L
            val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
            return if (remaining > 0L) nowWallMs + remaining else 0L
        }
    }

    override fun startScreenGuardDisableCooldown(): Long =
        startScreenGuardDisableCooldown(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun startScreenGuardDisableCooldown(nowWallMs: Long, nowElapsedMs: Long): Long {
        if (!isScreenGuardEnabled) return 0L
        synchronized(cooldownLock) {
            val existing = getScreenGuardDisableUnlockAtMillis(nowWallMs, nowElapsedMs)
            if (existing > 0L) return existing
            val anchor = CooldownState.start(
                durationMs = CooldownState.SCREEN_GUARD_DISABLE_COOLDOWN_MS,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            writeAnchor(COOLDOWN_KEY_SCREEN_GUARD, anchor)
            return nowWallMs + anchor.remainingAtAnchorMs
        }
    }

    override fun cancelScreenGuardDisableCooldown() {
        synchronized(cooldownLock) {
            clearAnchor(COOLDOWN_KEY_SCREEN_GUARD)
        }
    }

    override fun getScreenGuardDisableUnlockAtMillis(): Long =
        getScreenGuardDisableUnlockAtMillis(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun getScreenGuardDisableUnlockAtMillis(nowWallMs: Long, nowElapsedMs: Long): Long {
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            val anchor = readAnchor(COOLDOWN_KEY_SCREEN_GUARD) ?: return 0L
            val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
            return if (remaining > 0L) nowWallMs + remaining else 0L
        }
    }

    override fun startSocialFeatureDisableCooldown(featureKey: String): Long =
        startSocialFeatureDisableCooldown(featureKey, System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun startSocialFeatureDisableCooldown(featureKey: String, nowWallMs: Long, nowElapsedMs: Long): Long {
        val key = normalizeSocialFeatureKey(featureKey) ?: return 0L
        synchronized(cooldownLock) {
            val existing = getSocialFeatureDisableUnlockAtMillis(key, nowWallMs, nowElapsedMs)
            if (existing > 0L) return existing
            val anchor = CooldownState.start(
                durationMs = CooldownState.CATEGORY_DISABLE_COOLDOWN_MS,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            writeAnchor(key, anchor)
            return nowWallMs + anchor.remainingAtAnchorMs
        }
    }

    override fun cancelSocialFeatureDisableCooldown(featureKey: String) {
        val key = normalizeSocialFeatureKey(featureKey) ?: return
        synchronized(cooldownLock) {
            clearAnchor(key)
        }
    }

    override fun getSocialFeatureDisableUnlockAtMillis(featureKey: String): Long =
        getSocialFeatureDisableUnlockAtMillis(featureKey, System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun getSocialFeatureDisableUnlockAtMillis(featureKey: String, nowWallMs: Long, nowElapsedMs: Long): Long {
        val key = normalizeSocialFeatureKey(featureKey) ?: return 0L
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            val anchor = readAnchor(key) ?: return 0L
            val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
            return if (remaining > 0L) nowWallMs + remaining else 0L
        }
    }

    override fun startCategoryDisableCooldown(category: String): Long =
        startCategoryDisableCooldown(category, System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun startCategoryDisableCooldown(category: String, nowWallMs: Long, nowElapsedMs: Long): Long {
        val key = normalizeCategoryCooldownKey(category) ?: return 0L
        synchronized(cooldownLock) {
            val existing = getCategoryDisableUnlockAtMillis(key, nowWallMs, nowElapsedMs)
            if (existing > 0L) return existing
            val anchor = CooldownState.start(
                durationMs = CooldownState.CATEGORY_DISABLE_COOLDOWN_MS,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            writeAnchor(key, anchor)
            return nowWallMs + anchor.remainingAtAnchorMs
        }
    }

    override fun cancelCategoryDisableCooldown(category: String) {
        val key = normalizeCategoryCooldownKey(category) ?: return
        synchronized(cooldownLock) {
            clearAnchor(key)
        }
    }

    override fun getCategoryDisableUnlockAtMillis(category: String): Long =
        getCategoryDisableUnlockAtMillis(category, System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun getCategoryDisableUnlockAtMillis(category: String, nowWallMs: Long, nowElapsedMs: Long): Long {
        val key = normalizeCategoryCooldownKey(category) ?: return 0L
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            val anchor = readAnchor(key) ?: return 0L
            val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
            return if (remaining > 0L) nowWallMs + remaining else 0L
        }
    }

    override fun recordRepeatBlockStrike(): RepeatBlockCooldownEngine.StrikeOutcome =
        recordRepeatBlockStrike(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun recordRepeatBlockStrike(
        nowWallMs: Long,
        nowElapsedMs: Long
    ): RepeatBlockCooldownEngine.StrikeOutcome {
        synchronized(cooldownLock) {
            val current = readRepeatBlockStateLocked()
            val (next, outcome) = RepeatBlockCooldownEngine.recordStrike(current, nowWallMs, nowElapsedMs)
            if (next != current) {
                writeRepeatBlockStateLocked(next)
            }
            if (outcome is RepeatBlockCooldownEngine.StrikeOutcome.CooldownTriggered) {
                prefs.edit()
                    .putString(KEY_CLEAN_STREAK_ANCHOR_DAY, BlockInsightsTracker.dayKeyForMillis(nowWallMs))
                    .apply()
            }
            return outcome
        }
    }

    override fun getRepeatBlockCooldownRemainingMillis(): Long =
        getRepeatBlockCooldownRemainingMillis(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun getRepeatBlockCooldownRemainingMillis(nowWallMs: Long, nowElapsedMs: Long): Long {
        synchronized(cooldownLock) {
            val current = readRepeatBlockStateLocked()
            val reconciled = RepeatBlockCooldownEngine.reconcile(current, nowWallMs, nowElapsedMs)
            if (reconciled != current) {
                writeRepeatBlockStateLocked(reconciled)
            }
            return RepeatBlockCooldownEngine.remainingCooldownMs(reconciled, nowWallMs, nowElapsedMs)
        }
    }

    override fun getRepeatBlockCooldownDurationMinutes(): Int {
        synchronized(cooldownLock) {
            val current = readRepeatBlockStateLocked()
            return RepeatBlockCooldownEngine.activeCooldownDurationMinutes(current)
        }
    }

    override fun hasActiveRepeatBlockCooldown(): Boolean =
        getRepeatBlockCooldownRemainingMillis() > 0L

    private fun readRepeatBlockStateLocked(): RepeatBlockCooldownEngine.RepeatBlockState {
        return RepeatBlockCooldownEngine.RepeatBlockState(
            strikes = RepeatBlockCooldownEngine.deserializeStrikes(prefs.getString(KEY_RB_STRIKES, null)),
            escalationLevel = prefs.getInt(KEY_RB_ESCALATION_LEVEL, 0),
            lastCooldownEndWallMs = prefs.getLong(KEY_RB_LAST_COOLDOWN_END_WALL_MS, 0L),
            lastCooldownEndElapsedMs = prefs.getLong(KEY_RB_LAST_COOLDOWN_END_ELAPSED_MS, 0L),
            activeCooldownAnchor = readAnchor(COOLDOWN_KEY_REPEAT_BLOCK)
        )
    }

    private fun writeRepeatBlockStateLocked(state: RepeatBlockCooldownEngine.RepeatBlockState) {
        val editor = prefs.edit()
            .putString(KEY_RB_STRIKES, RepeatBlockCooldownEngine.serializeStrikes(state.strikes))
            .putInt(KEY_RB_ESCALATION_LEVEL, state.escalationLevel)
            .putLong(KEY_RB_LAST_COOLDOWN_END_WALL_MS, state.lastCooldownEndWallMs)
            .putLong(KEY_RB_LAST_COOLDOWN_END_ELAPSED_MS, state.lastCooldownEndElapsedMs)

        val anchor = state.activeCooldownAnchor
        if (anchor != null) {
            editor
                .putLong("cooldown_${COOLDOWN_KEY_REPEAT_BLOCK}_remaining_ms", anchor.remainingAtAnchorMs)
                .putLong("cooldown_${COOLDOWN_KEY_REPEAT_BLOCK}_wall_ms", anchor.anchorWallMs)
                .putLong("cooldown_${COOLDOWN_KEY_REPEAT_BLOCK}_elapsed_ms", anchor.anchorElapsedMs)
        } else {
            editor
                .remove("cooldown_${COOLDOWN_KEY_REPEAT_BLOCK}_remaining_ms")
                .remove("cooldown_${COOLDOWN_KEY_REPEAT_BLOCK}_wall_ms")
                .remove("cooldown_${COOLDOWN_KEY_REPEAT_BLOCK}_elapsed_ms")
        }
        editor.apply()
    }

    override fun reconcileCooldowns() {
        reconcileCooldowns(System.currentTimeMillis(), SystemClock.elapsedRealtime())
    }

    fun reconcileCooldowns(nowWallMs: Long, nowElapsedMs: Long) {
        synchronized(cooldownLock) {
            val rbCurrent = readRepeatBlockStateLocked()
            val rbNext = RepeatBlockCooldownEngine.reconcile(rbCurrent, nowWallMs, nowElapsedMs)
            if (rbNext != rbCurrent) {
                writeRepeatBlockStateLocked(rbNext)
            }

            for (key in ALL_COOLDOWN_KEYS) {
                val anchor = readAnchor(key) ?: continue
                val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
                if (remaining <= 0L) {
                    clearAnchor(key)
                    setFeatureDisabledForCooldownKey(key)
                } else if (nowElapsedMs < anchor.anchorElapsedMs) {
                    val reanchored = CooldownState.reanchor(anchor, nowWallMs, nowElapsedMs)
                    if (reanchored != null) {
                        writeAnchor(key, reanchored)
                    } else {
                        clearAnchor(key)
                        setFeatureDisabledForCooldownKey(key)
                    }
                }
            }

            val pendingIds = readStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS)
            if (pendingIds.isNotEmpty()) {
                val updatedIds = HashSet(pendingIds)
                var changed = false
                for (id in pendingIds) {
                    val anchor = readBlacklistAnchor(id)
                    if (anchor == null) {
                        updatedIds.remove(id)
                        changed = true
                        continue
                    }
                    val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
                    if (remaining <= 0L) {
                        clearBlacklistAnchor(id)
                        updatedIds.remove(id)
                        changed = true
                        removeBlacklistItemById(id)
                    } else if (nowElapsedMs < anchor.anchorElapsedMs) {
                        val reanchored = CooldownState.reanchor(anchor, nowWallMs, nowElapsedMs)
                        if (reanchored != null) {
                            writeBlacklistAnchor(id, reanchored)
                        } else {
                            clearBlacklistAnchor(id)
                            updatedIds.remove(id)
                            changed = true
                            removeBlacklistItemById(id)
                        }
                    }
                }
                if (changed) {
                    writeStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS, updatedIds)
                }
            }
        }
    }

    override fun hasAnyPendingCooldown(): Boolean =
        hasAnyPendingCooldown(System.currentTimeMillis(), SystemClock.elapsedRealtime())

    fun hasAnyPendingCooldown(nowWallMs: Long, nowElapsedMs: Long): Boolean {
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            return ALL_COOLDOWN_KEYS.any { readAnchor(it) != null } ||
                readAnchor(COOLDOWN_KEY_REPEAT_BLOCK) != null ||
                readStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS).isNotEmpty()
        }
    }

    override fun startBlacklistRemovalCooldown(itemType: String, value: String): Long =
        startBlacklistRemovalCooldown(
            itemType = itemType,
            value = value,
            nowWallMs = System.currentTimeMillis(),
            nowElapsedMs = SystemClock.elapsedRealtime()
        )

    fun startBlacklistRemovalCooldown(
        itemType: String,
        value: String,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): Long {
        val normalizedType = normalizeBlacklistItemType(itemType) ?: return 0L
        val cleanValue = normalizeBlacklistValue(normalizedType, value) ?: return 0L
        val id = "$normalizedType:$cleanValue"
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            val existing = readBlacklistAnchor(id)?.let {
                val rem = CooldownState.evaluateRemainingMs(it, nowWallMs, nowElapsedMs)
                if (rem > 0L) nowWallMs + rem else 0L
            } ?: 0L
            if (existing > 0L) return existing

            val anchor = CooldownState.start(
                durationMs = CooldownState.BLACKLIST_REMOVAL_COOLDOWN_MS,
                nowWallMs = nowWallMs,
                nowElapsedMs = nowElapsedMs
            )
            writeBlacklistAnchor(id, anchor)
            val ids = HashSet(readStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS)).apply { add(id) }
            writeStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS, ids)
            return nowWallMs + anchor.remainingAtAnchorMs
        }
    }

    override fun cancelBlacklistRemovalCooldown(itemType: String, value: String) {
        val normalizedType = normalizeBlacklistItemType(itemType) ?: return
        val cleanValue = normalizeBlacklistValue(normalizedType, value) ?: return
        val id = "$normalizedType:$cleanValue"
        synchronized(cooldownLock) {
            clearBlacklistAnchor(id)
            val ids = HashSet(readStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS))
            if (ids.remove(id)) {
                writeStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS, ids)
            }
        }
    }

    override fun getPendingBlacklistRemovalUnlockAtMillis(itemType: String): Map<String, Long> =
        getPendingBlacklistRemovalUnlockAtMillis(
            itemType = itemType,
            nowWallMs = System.currentTimeMillis(),
            nowElapsedMs = SystemClock.elapsedRealtime()
        )

    fun getPendingBlacklistRemovalUnlockAtMillis(
        itemType: String,
        nowWallMs: Long,
        nowElapsedMs: Long
    ): Map<String, Long> {
        val normalizedType = normalizeBlacklistItemType(itemType) ?: return emptyMap()
        reconcileCooldowns(nowWallMs, nowElapsedMs)
        synchronized(cooldownLock) {
            val prefix = "$normalizedType:"
            val pendingIds = readStringSetCopy(KEY_PENDING_BLACKLIST_COOLDOWNS)
            if (pendingIds.isEmpty()) return emptyMap()
            val out = LinkedHashMap<String, Long>()
            for (id in pendingIds) {
                if (!id.startsWith(prefix)) continue
                val value = id.removePrefix(prefix)
                val anchor = readBlacklistAnchor(id) ?: continue
                val remaining = CooldownState.evaluateRemainingMs(anchor, nowWallMs, nowElapsedMs)
                if (remaining > 0L) {
                    out[value] = nowWallMs + remaining
                }
            }
            return out
        }
    }

    private fun normalizeBlacklistItemType(itemType: String): String? =
        when (itemType.trim().lowercase(Locale.ROOT)) {
            BLACKLIST_TYPE_APP -> BLACKLIST_TYPE_APP
            BLACKLIST_TYPE_DOMAIN -> BLACKLIST_TYPE_DOMAIN
            BLACKLIST_TYPE_WORD -> BLACKLIST_TYPE_WORD
            BLACKLIST_TYPE_PHRASE -> BLACKLIST_TYPE_PHRASE
            else -> null
        }

    private fun normalizeBlacklistValue(itemType: String, value: String): String? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        return if (itemType == BLACKLIST_TYPE_APP) trimmed else trimmed.lowercase(Locale.ROOT)
    }

    private fun removeBlacklistItemById(id: String) {
        val sep = id.indexOf(':')
        if (sep <= 0 || sep >= id.length - 1) return
        val itemType = id.substring(0, sep)
        val value = id.substring(sep + 1)
        when (itemType) {
            BLACKLIST_TYPE_APP -> userBlockedApps = HashSet(userBlockedApps).apply { remove(value) }
            BLACKLIST_TYPE_DOMAIN -> customUserBlockedWebsites = HashSet(customUserBlockedWebsites).apply { remove(value) }
            BLACKLIST_TYPE_WORD -> customBlockedKeywords = HashSet(customBlockedKeywords).apply { remove(value) }
            BLACKLIST_TYPE_PHRASE -> customBlockedPhrases = HashSet(customBlockedPhrases).apply { remove(value) }
        }
    }

    private fun readBlacklistAnchor(id: String): CooldownState.CooldownAnchor? {
        val remKey = "bl_cd_${id}_remaining_ms"
        if (!prefs.contains(remKey)) return null
        val remaining = prefs.getLong(remKey, 0L)
        val wall = prefs.getLong("bl_cd_${id}_wall_ms", 0L)
        val elapsed = prefs.getLong("bl_cd_${id}_elapsed_ms", 0L)
        return CooldownState.CooldownAnchor(remaining, wall, elapsed)
    }

    private fun writeBlacklistAnchor(id: String, anchor: CooldownState.CooldownAnchor) {
        prefs.edit()
            .putLong("bl_cd_${id}_remaining_ms", anchor.remainingAtAnchorMs)
            .putLong("bl_cd_${id}_wall_ms", anchor.anchorWallMs)
            .putLong("bl_cd_${id}_elapsed_ms", anchor.anchorElapsedMs)
            .apply()
    }

    private fun clearBlacklistAnchor(id: String) {
        prefs.edit()
            .remove("bl_cd_${id}_remaining_ms")
            .remove("bl_cd_${id}_wall_ms")
            .remove("bl_cd_${id}_elapsed_ms")
            .apply()
    }

    private fun normalizeCategoryCooldownKey(category: String): String? {
        return when (category.trim().lowercase(Locale.ROOT)) {
            COOLDOWN_KEY_DRUGS -> COOLDOWN_KEY_DRUGS
            COOLDOWN_KEY_GAMBLING -> COOLDOWN_KEY_GAMBLING
            COOLDOWN_KEY_DATING -> COOLDOWN_KEY_DATING
            else -> null
        }
    }

    private fun normalizeSocialFeatureKey(featureKey: String): String? {
        return when (featureKey.trim().lowercase(Locale.ROOT)) {
            COOLDOWN_KEY_BLOCK_INSTA_REELS -> COOLDOWN_KEY_BLOCK_INSTA_REELS
            COOLDOWN_KEY_BLOCK_YT_SHORTS -> COOLDOWN_KEY_BLOCK_YT_SHORTS
            COOLDOWN_KEY_BLOCK_INSTA_SEARCH -> COOLDOWN_KEY_BLOCK_INSTA_SEARCH
            COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES -> COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES
            COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW -> COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW
            COOLDOWN_KEY_BLOCK_TIKTOK -> COOLDOWN_KEY_BLOCK_TIKTOK
            else -> null
        }
    }

    private fun setFeatureDisabledForCooldownKey(key: String) {
        when (key) {
            COOLDOWN_KEY_PREVENT_UNINSTALL -> isPreventUninstallEnabled = false
            COOLDOWN_KEY_SCREEN_GUARD -> isScreenGuardEnabled = false
            COOLDOWN_KEY_DRUGS -> isDrugsBlockingEnabled = false
            COOLDOWN_KEY_GAMBLING -> isGamblingBlockingEnabled = false
            COOLDOWN_KEY_DATING -> isDatingBlockingEnabled = false
            COOLDOWN_KEY_BLOCK_INSTA_REELS -> isBlockInstaReelsEnabled = false
            COOLDOWN_KEY_BLOCK_YT_SHORTS -> isBlockYtShortsEnabled = false
            COOLDOWN_KEY_BLOCK_INSTA_SEARCH -> isBlockInstaSearchEnabled = false
            COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES -> isBlockSnapchatStoriesEnabled = false
            COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW -> isBlockSnapchatWebViewEnabled = false
            COOLDOWN_KEY_BLOCK_TIKTOK -> isBlockTikTokEnabled = false
        }
    }

    private fun readAnchor(key: String): CooldownState.CooldownAnchor? {
        val remKey = "cooldown_${key}_remaining_ms"
        if (!prefs.contains(remKey)) return null
        val remaining = prefs.getLong(remKey, 0L)
        val wall = prefs.getLong("cooldown_${key}_wall_ms", 0L)
        val elapsed = prefs.getLong("cooldown_${key}_elapsed_ms", 0L)
        return CooldownState.CooldownAnchor(remaining, wall, elapsed)
    }

    private fun writeAnchor(key: String, anchor: CooldownState.CooldownAnchor) {
        prefs.edit()
            .putLong("cooldown_${key}_remaining_ms", anchor.remainingAtAnchorMs)
            .putLong("cooldown_${key}_wall_ms", anchor.anchorWallMs)
            .putLong("cooldown_${key}_elapsed_ms", anchor.anchorElapsedMs)
            .apply()
    }

    private fun clearAnchor(key: String) {
        prefs.edit()
            .remove("cooldown_${key}_remaining_ms")
            .remove("cooldown_${key}_wall_ms")
            .remove("cooldown_${key}_elapsed_ms")
            .apply()
    }

    override fun getScheduleWindows(): List<DetoxScheduleWindow> {
        val raw = prefs.getString(KEY_SCHEDULE_WINDOWS, null)
        if (!raw.isNullOrBlank()) {
            return DetoxScheduleWindow.deserializeList(raw)
        }
        if (isScheduled) {
            return listOf(
                DetoxScheduleWindow(
                    id = "default_daily",
                    label = "Daily Detox",
                    startHour = startHour,
                    startMinute = startMinute,
                    endHour = endHour,
                    endMinute = endMinute,
                    daysOfWeek = DetoxScheduleWindow.ALL_DAYS,
                    isEnabled = true
                )
            )
        }
        return emptyList()
    }

    override fun saveScheduleWindows(windows: List<DetoxScheduleWindow>) {
        val valid = windows.filter { it.isValid }
        val serialized = DetoxScheduleWindow.serializeList(valid)
        val primary = valid.firstOrNull { it.isEnabled } ?: valid.firstOrNull()
        val editor = prefs.edit().putString(KEY_SCHEDULE_WINDOWS, serialized)
        if (primary != null && valid.any { it.isEnabled }) {
            editor
                .putInt(KEY_START_HOUR, primary.startHour)
                .putInt(KEY_START_MINUTE, primary.startMinute)
                .putInt(KEY_END_HOUR, primary.endHour)
                .putInt(KEY_END_MINUTE, primary.endMinute)
                .putBoolean(KEY_IS_SCHEDULED, true)
        } else {
            editor
                .remove(KEY_START_HOUR)
                .remove(KEY_START_MINUTE)
                .remove(KEY_END_HOUR)
                .remove(KEY_END_MINUTE)
                .putBoolean(KEY_IS_SCHEDULED, false)
            if (quickLockEndTimeMillis <= System.currentTimeMillis()) {
                editor.putBoolean(KEY_IS_ACTIVE, false)
            }
        }
        editor.apply()
    }

    override fun getScheduleConfig(): DetoxScheduleConfig {
        return DetoxScheduleConfig(
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            isScheduled = isScheduled,
            isActive = isActive
        )
    }

    override fun saveSchedule(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        val window = DetoxScheduleWindow(
            id = "default_daily",
            label = "Daily Detox",
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
            daysOfWeek = DetoxScheduleWindow.ALL_DAYS,
            isEnabled = true
        )
        saveScheduleWindows(listOf(window))
    }

    override fun clearSchedule() {
        prefs.edit()
            .remove(KEY_START_HOUR)
            .remove(KEY_START_MINUTE)
            .remove(KEY_END_HOUR)
            .remove(KEY_END_MINUTE)
            .remove(KEY_SCHEDULE_WINDOWS)
            .putLong(KEY_QUICK_LOCK_END_MS, 0L)
            .putBoolean(KEY_IS_SCHEDULED, false)
            .putBoolean(KEY_IS_ACTIVE, false)
            .apply()
    }
}
