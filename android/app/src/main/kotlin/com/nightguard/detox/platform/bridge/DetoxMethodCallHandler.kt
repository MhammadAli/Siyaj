package com.nightguard.detox.platform.bridge

import android.content.Context
import com.nightguard.detox.data.database.BlockedDomainsDatabase
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.engine.KeywordRuleNormalizer
import com.nightguard.detox.domain.engine.UrlNormalizerEngine
import com.nightguard.detox.domain.model.BlockCategory
import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.domain.model.DetoxScheduleWindow
import com.nightguard.detox.platform.enforcement.DetoxScheduler
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.permission.InstalledAppsHelper
import com.nightguard.detox.platform.permission.SystemPermissionManager
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DetoxMethodCallHandler(
    private val context: Context,
    private val prefs: DetoxPreferences = DetoxPreferences(context),
    private val scheduler: DetoxScheduler = DetoxScheduler(context),
    private val permissionManager: SystemPermissionManager = SystemPermissionManager(context)
) : MethodChannel.MethodCallHandler {

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        try {
            when (call.method) {
                "scheduleDetox" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    val startHour = call.argument<Int>("startHour") ?: 0
                    val startMinute = call.argument<Int>("startMinute") ?: 0
                    val endHour = call.argument<Int>("endHour") ?: 0
                    val endMinute = call.argument<Int>("endMinute") ?: 0

                    prefs.saveSchedule(startHour, startMinute, endHour, endMinute)
                    scheduler.schedule()
                    result.success(true)
                }

                "saveScheduleWindows" -> {
                    reconcileStaleActiveState()
                    if (prefs.isActive) {
                        result.success(false)
                        return
                    }
                    val rawWindows = call.argument<List<Map<String, Any?>>>("windows").orEmpty()
                    val parsed = rawWindows.mapIndexedNotNull { idx, map ->
                        val startH = (map["startHour"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val startM = (map["startMinute"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val endH = (map["endHour"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val endM = (map["endMinute"] as? Number)?.toInt() ?: return@mapIndexedNotNull null
                        val days = (map["daysOfWeek"] as? List<*>)
                            ?.mapNotNull { (it as? Number)?.toInt() }
                            ?.filter { it in 1..7 }
                            ?.toSet()
                            ?.ifEmpty { DetoxScheduleWindow.ALL_DAYS }
                            ?: DetoxScheduleWindow.ALL_DAYS
                        DetoxScheduleWindow(
                            id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: "win_${idx + 1}",
                            label = (map["label"] as? String)?.takeIf { it.isNotBlank() } ?: "Detox Window",
                            startHour = startH.coerceIn(0, 23),
                            startMinute = startM.coerceIn(0, 59),
                            endHour = endH.coerceIn(0, 23),
                            endMinute = endM.coerceIn(0, 59),
                            daysOfWeek = days,
                            isEnabled = (map["isEnabled"] as? Boolean) ?: true
                        ).takeIf { it.isValid }
                    }
                    prefs.saveScheduleWindows(parsed)
                    scheduler.schedule()
                    result.success(true)
                }

                "startQuickFocus" -> {
                    reconcileStaleActiveState()
                    val durationMinutes = call.argument<Int>("durationMinutes") ?: 30
                    scheduler.startQuickFocus(durationMinutes)
                    result.success(true)
                }

                "cancelDetox" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    if (prefs.isActive || prefs.hasActiveRepeatBlockCooldown()) {
                        result.success(false)
                        return
                    }
                    prefs.clearSchedule()
                    scheduler.cancelAlarms()
                    DetoxServiceController.stopOverlay(context)
                    result.success(true)
                }

                "completeOnboarding" -> {
                    prefs.isOnboardingCompleted = true
                    result.success(true)
                }

                "getDetoxState" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    DetoxServiceController.startWatcherIfPermitted(context, permissionManager)

                    val hasAccessibility = permissionManager.isAccessibilityServiceEnabled()
                    val config = prefs.getScheduleConfig()
                    val windowsPayload = prefs.getScheduleWindows().map { w ->
                        mapOf(
                            "id" to w.id,
                            "label" to w.label,
                            "startHour" to w.startHour,
                            "startMinute" to w.startMinute,
                            "endHour" to w.endHour,
                            "endMinute" to w.endMinute,
                            "daysOfWeek" to w.daysOfWeek.sorted(),
                            "isEnabled" to w.isEnabled
                        )
                    }

                    val insightsSnapshot = prefs.getInsights7dSnapshot()
                    val state = mapOf(
                        "startHour" to config.startHour,
                        "startMinute" to config.startMinute,
                        "endHour" to config.endHour,
                        "endMinute" to config.endMinute,
                        "isScheduled" to config.isScheduled,
                        "isActive" to config.isActive,
                        "scheduleWindows" to windowsPayload,
                        "quickLockEndTimeMillis" to prefs.quickLockEndTimeMillis,
                        "canScheduleExact" to permissionManager.canScheduleExactAlarms(),
                        "hasOverlayPermission" to permissionManager.canDrawOverlays(),
                        "hasAdminPermission" to true,
                        "hasUsageStatsPermission" to permissionManager.hasUsageStatsPermission(),
                        "isIgnoringBatteryOptimizations" to permissionManager.isIgnoringBatteryOptimizations(),
                        "hasAccessibilityPermission" to hasAccessibility,
                        "isAdultBlockingEnabled" to true,
                        "isDrugsBlockingEnabled" to prefs.isDrugsBlockingEnabled,
                        "isGamblingBlockingEnabled" to prefs.isGamblingBlockingEnabled,
                        "isDatingBlockingEnabled" to prefs.isDatingBlockingEnabled,
                        "drugsDisableUnlockAtMillis" to prefs.getCategoryDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_DRUGS
                        ),
                        "gamblingDisableUnlockAtMillis" to prefs.getCategoryDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_GAMBLING
                        ),
                        "datingDisableUnlockAtMillis" to prefs.getCategoryDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_DATING
                        ),
                        "isPreventUninstallEnabled" to prefs.isPreventUninstallEnabled,
                        "preventUninstallUnlockAtMillis" to prefs.getPreventUninstallUnlockAtMillis(),
                        "isBlockInstaReelsEnabled" to prefs.isBlockInstaReelsEnabled,
                        "isBlockYtShortsEnabled" to prefs.isBlockYtShortsEnabled,
                        "isBlockInstaSearchEnabled" to prefs.isBlockInstaSearchEnabled,
                        "isBlockSnapchatStoriesEnabled" to prefs.isBlockSnapchatStoriesEnabled,
                        "isBlockSnapchatWebViewEnabled" to prefs.isBlockSnapchatWebViewEnabled,
                        "isBlockTikTokEnabled" to prefs.isBlockTikTokEnabled,
                        "blockInstaReelsDisableUnlockAtMillis" to prefs.getSocialFeatureDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_REELS
                        ),
                        "blockYtShortsDisableUnlockAtMillis" to prefs.getSocialFeatureDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_BLOCK_YT_SHORTS
                        ),
                        "blockInstaSearchDisableUnlockAtMillis" to prefs.getSocialFeatureDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_SEARCH
                        ),
                        "blockSnapchatStoriesDisableUnlockAtMillis" to prefs.getSocialFeatureDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES
                        ),
                        "blockSnapchatWebViewDisableUnlockAtMillis" to prefs.getSocialFeatureDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW
                        ),
                        "blockTikTokDisableUnlockAtMillis" to prefs.getSocialFeatureDisableUnlockAtMillis(
                            DetoxPreferences.COOLDOWN_KEY_BLOCK_TIKTOK
                        ),
                        "isOnboardingCompleted" to prefs.isOnboardingCompleted,
                        "todayBlocksCount" to prefs.todayBlocksCount,
                        "totalBlocksCount" to prefs.totalBlocksCount,
                        "cleanStreakDays" to prefs.cleanStreakDays,
                        "insights7d" to mapOf(
                            "days" to insightsSnapshot.days.map { (dayKey, total) ->
                                mapOf("dayKey" to dayKey, "total" to total)
                            },
                            "byCategory" to insightsSnapshot.byCategory,
                            "byPeriod" to insightsSnapshot.byPeriod,
                            "peakPeriod" to insightsSnapshot.peakPeriod
                        ),
                        "userBlockedApps" to prefs.userBlockedApps.sorted(),
                        "userWhitelistedApps" to prefs.userWhitelistedApps.sorted(),
                        "customUserBlockedWebsites" to prefs.customUserBlockedWebsites.sorted(),
                        "userWebsiteWhitelist" to prefs.userWebsiteWhitelist.sorted(),
                        "customBlockedKeywords" to prefs.customBlockedKeywords.sorted(),
                        "customBlockedPhrases" to prefs.customBlockedPhrases.sorted(),
                        "userWhitelistedKeywords" to prefs.userWhitelistedKeywords.sorted(),
                        "userWhitelistedPhrases" to prefs.userWhitelistedPhrases.sorted(),
                        "pendingBlockedAppsUnlockAtMillis" to prefs.getPendingBlacklistRemovalUnlockAtMillis(
                            DetoxPreferences.BLACKLIST_TYPE_APP
                        ),
                        "pendingBlockedDomainsUnlockAtMillis" to prefs.getPendingBlacklistRemovalUnlockAtMillis(
                            DetoxPreferences.BLACKLIST_TYPE_DOMAIN
                        ),
                        "pendingBlockedWordsUnlockAtMillis" to prefs.getPendingBlacklistRemovalUnlockAtMillis(
                            DetoxPreferences.BLACKLIST_TYPE_WORD
                        ),
                        "pendingBlockedPhrasesUnlockAtMillis" to prefs.getPendingBlacklistRemovalUnlockAtMillis(
                            DetoxPreferences.BLACKLIST_TYPE_PHRASE
                        )
                    )
                    result.success(state)
                }

                "setCategoryBlocking" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val category = call.argument<String>("category")?.trim()?.lowercase()
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    when (category) {
                        "adult" -> {
                            if (!enabled) {
                                result.error(
                                    "ALWAYS_ENABLED",
                                    "Adult Sites protection is always enabled.",
                                    null
                                )
                            } else {
                                result.success(true)
                            }
                        }
                        "drugs", "gambling", "dating" -> {
                            if (enabled) {
                                prefs.cancelCategoryDisableCooldown(category)
                                setCategoryFlag(category, true)
                                result.success(true)
                            } else {
                                if (prefs.isActive) {
                                    result.error(
                                        "SESSION_ACTIVE",
                                        "Cannot modify content filters during an active session.",
                                        null
                                    )
                                    return
                                }
                                if (!getCategoryFlag(category)) {
                                    result.success(true)
                                    return
                                }
                                prefs.startCategoryDisableCooldown(category)
                                result.success(true)
                            }
                        }
                        else -> result.success(false)
                    }
                }

                "cancelCategoryDisable" -> {
                    prefs.reconcileCooldowns()
                    val category = call.argument<String>("category")?.trim()?.lowercase()
                    if (category == "drugs" || category == "gambling" || category == "dating") {
                        prefs.cancelCategoryDisableCooldown(category)
                        result.success(true)
                    } else {
                        result.success(false)
                    }
                }

                "setPreventUninstall" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val enabled = call.argument<Boolean>("enabled") ?: false
                    if (enabled) {
                        prefs.cancelPreventUninstallDisableCooldown()
                        prefs.isPreventUninstallEnabled = true
                        result.success(true)
                    } else {
                        if (prefs.isActive) {
                            result.error(
                                "SESSION_ACTIVE",
                                "Cannot disable Prevent Uninstall during an active session.",
                                null
                            )
                            return
                        }
                        if (!prefs.isPreventUninstallEnabled) {
                            result.success(true)
                            return
                        }
                        prefs.startPreventUninstallDisableCooldown()
                        result.success(true)
                    }
                }

                "cancelPreventUninstallDisable" -> {
                    prefs.reconcileCooldowns()
                    prefs.cancelPreventUninstallDisableCooldown()
                    result.success(true)
                }

                "setSocialFeatureBlocking" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val feature = call.argument<String>("feature")?.trim()?.lowercase()
                    val enabled = call.argument<Boolean>("enabled") ?: true
                    if (feature == null || !isSupportedSocialFeatureKey(feature)) {
                        result.success(false)
                        return
                    }
                    if (enabled) {
                        prefs.cancelSocialFeatureDisableCooldown(feature)
                        setSocialFeatureFlag(feature, true)
                        result.success(true)
                    } else {
                        if (prefs.isActive) {
                            result.error(
                                "SESSION_ACTIVE",
                                "Cannot modify social feed filters during an active session.",
                                null
                            )
                            return
                        }
                        if (!getSocialFeatureFlag(feature)) {
                            result.success(true)
                            return
                        }
                        prefs.startSocialFeatureDisableCooldown(feature)
                        result.success(true)
                    }
                }

                "cancelSocialFeatureDisable" -> {
                    prefs.reconcileCooldowns()
                    val feature = call.argument<String>("feature")?.trim()?.lowercase()
                    if (feature != null && isSupportedSocialFeatureKey(feature)) {
                        prefs.cancelSocialFeatureDisableCooldown(feature)
                        result.success(true)
                    } else {
                        result.success(false)
                    }
                }

                "getInstalledApps" -> {
                    ioScope.launch {
                        val apps = runCatching { InstalledAppsHelper.getLaunchableApps(context) }
                            .getOrDefault(emptyList())
                        withContext(Dispatchers.Main) {
                            runCatching { result.success(apps) }
                        }
                    }
                }

                "addCustomDomain" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val rawDomain = call.argument<String>("domain") ?: ""
                    val normalized = UrlNormalizerEngine.normalizeWebsiteDomain(rawDomain)
                    if (normalized.isNullOrBlank() || !UrlNormalizerEngine.isValidWebUrl(normalized)) {
                        result.error("INVALID_DOMAIN", "Enter a valid domain name (e.g. example.com).", null)
                        return
                    }
                    if (listType == "whitelist" && prefs.isActive) {
                        result.error("SESSION_ACTIVE", "Whitelisting domains is locked during an active detox session.", null)
                        return
                    }

                    val activeMask = BlockCategory.buildMask(
                        adultEnabled = true,
                        drugsEnabled = prefs.isDrugsBlockingEnabled,
                        gamblingEnabled = prefs.isGamblingBlockingEnabled,
                        datingEnabled = prefs.isDatingBlockingEnabled
                    )

                    ioScope.launch {
                        val db = BlockedDomainsDatabase.getInstance(context)
                        db.ensureInitialized()
                        ContentMatchingEngine.blockedDomainRepository = db
                        val bannedCat = ContentMatchingEngine.findBannedDomainCategory(normalized, activeMask)

                        withContext(Dispatchers.Main) {
                            if (listType == "whitelist") {
                                if (bannedCat != null) {
                                    result.error(
                                        "BANNED_DOMAIN",
                                        "Cannot whitelist '$normalized' because it is a restricted ${bannedCat.categoryCode.lowercase()} domain.",
                                        null
                                    )
                                    return@withContext
                                }
                                if (prefs.customUserBlockedWebsites.contains(normalized)) {
                                    result.error(
                                        "BLACKLISTED_ITEM",
                                        "Remove '$normalized' from your Blacklist first (24-hour waiting period applies) before whitelisting it.",
                                        null
                                    )
                                    return@withContext
                                }
                                val wl = HashSet(prefs.userWebsiteWhitelist).apply { add(normalized) }
                                prefs.userWebsiteWhitelist = wl
                                result.success(true)
                            } else {
                                if (bannedCat != null) {
                                    result.error(
                                        "ALREADY_IN_DB",
                                        "'$normalized' is already blocked under ${bannedCat.categoryCode.lowercase()} protection.",
                                        null
                                    )
                                    return@withContext
                                }
                                prefs.cancelBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_DOMAIN, normalized)
                                val bl = HashSet(prefs.customUserBlockedWebsites).apply { add(normalized) }
                                val wl = HashSet(prefs.userWebsiteWhitelist).apply { remove(normalized) }
                                prefs.customUserBlockedWebsites = bl
                                prefs.userWebsiteWhitelist = wl
                                result.success(true)
                            }
                        }
                    }
                }

                "removeCustomDomain" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val rawDomain = call.argument<String>("domain") ?: ""
                    val normalized = UrlNormalizerEngine.normalizeWebsiteDomain(rawDomain) ?: rawDomain.trim().lowercase()
                    if (listType == "blacklist" && prefs.isActive) {
                        result.error("SESSION_ACTIVE", "Removing blocked domains is locked during an active detox session.", null)
                        return
                    }
                    if (listType == "whitelist") {
                        prefs.userWebsiteWhitelist = HashSet(prefs.userWebsiteWhitelist).apply { remove(normalized) }
                    } else if (prefs.customUserBlockedWebsites.contains(normalized)) {
                        prefs.startBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_DOMAIN, normalized)
                    }
                    result.success(true)
                }

                "addCustomWord" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val rawInput = call.argument<String>("input") ?: ""
                    val entry = KeywordRuleNormalizer.normalizeInput(rawInput)
                    if (entry == null || entry.value.length < 2) {
                        result.error("INVALID_WORD", "Enter a word or phrase of at least 2 characters.", null)
                        return
                    }
                    if (listType == "whitelist") {
                        if (prefs.isActive) {
                            result.error("SESSION_ACTIVE", "Whitelisting words is locked during an active detox session.", null)
                            return
                        }
                        if (ContentMatchingEngine.isBuiltInRestrictedKeyword(rawInput)) {
                            result.error("RESTRICTED_KEYWORD", "Cannot whitelist a built-in restricted keyword.", null)
                            return
                        }
                        val isBlacklisted = if (entry.isPhrase) {
                            prefs.customBlockedPhrases.contains(entry.value)
                        } else {
                            prefs.customBlockedKeywords.contains(entry.value)
                        }
                        if (isBlacklisted) {
                            result.error(
                                "BLACKLISTED_ITEM",
                                "Remove this item from your Blacklist first (24-hour waiting period applies) before whitelisting it.",
                                null
                            )
                            return
                        }
                        if (entry.isPhrase) {
                            prefs.userWhitelistedPhrases = HashSet(prefs.userWhitelistedPhrases).apply { add(entry.value) }
                        } else {
                            prefs.userWhitelistedKeywords = HashSet(prefs.userWhitelistedKeywords).apply { add(entry.value) }
                        }
                    } else {
                        if (entry.isPhrase) {
                            prefs.cancelBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_PHRASE, entry.value)
                            prefs.customBlockedPhrases = HashSet(prefs.customBlockedPhrases).apply { add(entry.value) }
                            prefs.userWhitelistedPhrases = HashSet(prefs.userWhitelistedPhrases).apply { remove(entry.value) }
                        } else {
                            prefs.cancelBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_WORD, entry.value)
                            prefs.customBlockedKeywords = HashSet(prefs.customBlockedKeywords).apply { add(entry.value) }
                            prefs.userWhitelistedKeywords = HashSet(prefs.userWhitelistedKeywords).apply { remove(entry.value) }
                        }
                    }
                    result.success(
                        mapOf(
                            "saved" to true,
                            "normalized" to entry.value,
                            "isPhrase" to entry.isPhrase
                        )
                    )
                }

                "removeCustomWord" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val value = (call.argument<String>("value") ?: "").trim().lowercase()
                    val isPhrase = call.argument<Boolean>("isPhrase") ?: false
                    if (listType == "blacklist" && prefs.isActive) {
                        result.error("SESSION_ACTIVE", "Removing blocked words is locked during an active detox session.", null)
                        return
                    }
                    if (listType == "whitelist") {
                        if (isPhrase) {
                            prefs.userWhitelistedPhrases = HashSet(prefs.userWhitelistedPhrases).apply { remove(value) }
                        } else {
                            prefs.userWhitelistedKeywords = HashSet(prefs.userWhitelistedKeywords).apply { remove(value) }
                        }
                    } else {
                        if (isPhrase) {
                            if (prefs.customBlockedPhrases.contains(value)) {
                                prefs.startBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_PHRASE, value)
                            }
                        } else {
                            if (prefs.customBlockedKeywords.contains(value)) {
                                prefs.startBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_WORD, value)
                            }
                        }
                    }
                    result.success(true)
                }

                "setAppRule" -> {
                    reconcileStaleActiveState()
                    prefs.reconcileCooldowns()
                    val listType = call.argument<String>("listType") ?: "blacklist"
                    val packageName = (call.argument<String>("packageName") ?: "").trim()
                    val add = call.argument<Boolean>("add") ?: true
                    if (packageName.isEmpty() || packageName == context.packageName) {
                        result.error("INVALID_APP", "Invalid package selection.", null)
                        return
                    }
                    if (prefs.isActive && ((listType == "blacklist" && !add) || (listType == "whitelist" && add))) {
                        result.error("SESSION_ACTIVE", "Modifying app protection rules is locked during an active detox session.", null)
                        return
                    }
                    val blocked = HashSet(prefs.userBlockedApps)
                    val allowed = HashSet(prefs.userWhitelistedApps)
                    if (listType == "whitelist") {
                        if (add) {
                            if (blocked.contains(packageName)) {
                                result.error(
                                    "BLACKLISTED_ITEM",
                                    "Remove this app from your Blacklist first (24-hour waiting period applies) before whitelisting it.",
                                    null
                                )
                                return
                            }
                            allowed.add(packageName)
                            prefs.userWhitelistedApps = allowed
                        } else {
                            allowed.remove(packageName)
                            prefs.userWhitelistedApps = allowed
                        }
                    } else {
                        if (add) {
                            prefs.cancelBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_APP, packageName)
                            blocked.add(packageName)
                            allowed.remove(packageName)
                            prefs.userBlockedApps = blocked
                            prefs.userWhitelistedApps = allowed
                        } else if (blocked.contains(packageName)) {
                            prefs.startBlacklistRemovalCooldown(DetoxPreferences.BLACKLIST_TYPE_APP, packageName)
                        }
                    }
                    result.success(true)
                }

                "cancelBlacklistRemoval" -> {
                    prefs.reconcileCooldowns()
                    val itemType = call.argument<String>("itemType") ?: ""
                    val value = call.argument<String>("value") ?: ""
                    prefs.cancelBlacklistRemovalCooldown(itemType, value)
                    result.success(true)
                }

                "requestExactAlarmPermission" -> {
                    permissionManager.requestExactAlarmPermission()
                    result.success(null)
                }

                "requestOverlayPermission" -> {
                    permissionManager.requestOverlayPermission()
                    result.success(null)
                }

                "requestAdminPermission" -> {
                    result.success(null)
                }

                "requestUsageStatsPermission" -> {
                    permissionManager.requestUsageStatsPermission()
                    result.success(null)
                }

                "requestIgnoreBatteryOptimizations" -> {
                    permissionManager.requestIgnoreBatteryOptimizations()
                    result.success(null)
                }

                "requestAccessibilityPermission" -> {
                    permissionManager.requestAccessibilityPermission()
                    result.success(null)
                }

                else -> result.notImplemented()
            }
        } catch (t: Throwable) {
            runCatching {
                result.error("INTERNAL_ERROR", t.message ?: "Unexpected native error.", null)
            }
        }
    }

    private fun getCategoryFlag(category: String): Boolean = when (category) {
        "drugs" -> prefs.isDrugsBlockingEnabled
        "gambling" -> prefs.isGamblingBlockingEnabled
        "dating" -> prefs.isDatingBlockingEnabled
        else -> false
    }

    private fun setCategoryFlag(category: String, enabled: Boolean) {
        when (category) {
            "drugs" -> prefs.isDrugsBlockingEnabled = enabled
            "gambling" -> prefs.isGamblingBlockingEnabled = enabled
            "dating" -> prefs.isDatingBlockingEnabled = enabled
        }
    }

    private fun isSupportedSocialFeatureKey(feature: String): Boolean = when (feature) {
        DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_REELS,
        DetoxPreferences.COOLDOWN_KEY_BLOCK_YT_SHORTS,
        DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_SEARCH,
        DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES,
        DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW,
        DetoxPreferences.COOLDOWN_KEY_BLOCK_TIKTOK -> true
        else -> false
    }

    private fun getSocialFeatureFlag(feature: String): Boolean = when (feature) {
        DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_REELS -> prefs.isBlockInstaReelsEnabled
        DetoxPreferences.COOLDOWN_KEY_BLOCK_YT_SHORTS -> prefs.isBlockYtShortsEnabled
        DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_SEARCH -> prefs.isBlockInstaSearchEnabled
        DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES -> prefs.isBlockSnapchatStoriesEnabled
        DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW -> prefs.isBlockSnapchatWebViewEnabled
        DetoxPreferences.COOLDOWN_KEY_BLOCK_TIKTOK -> prefs.isBlockTikTokEnabled
        else -> false
    }

    private fun setSocialFeatureFlag(feature: String, enabled: Boolean) {
        when (feature) {
            DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_REELS -> prefs.isBlockInstaReelsEnabled = enabled
            DetoxPreferences.COOLDOWN_KEY_BLOCK_YT_SHORTS -> prefs.isBlockYtShortsEnabled = enabled
            DetoxPreferences.COOLDOWN_KEY_BLOCK_INSTA_SEARCH -> prefs.isBlockInstaSearchEnabled = enabled
            DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_STORIES -> prefs.isBlockSnapchatStoriesEnabled = enabled
            DetoxPreferences.COOLDOWN_KEY_BLOCK_SNAPCHAT_WEBVIEW -> prefs.isBlockSnapchatWebViewEnabled = enabled
            DetoxPreferences.COOLDOWN_KEY_BLOCK_TIKTOK -> prefs.isBlockTikTokEnabled = enabled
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
            prefs.reconcileCooldowns()
            if (!prefs.hasActiveRepeatBlockCooldown()) {
                DetoxServiceController.stopOverlay(context)
            }
        }
    }
}
