package com.nightguard.detox

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.nightguard.detox.data.database.BlockedDomainsDatabase
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.engine.BlockInsightsTracker
import com.nightguard.detox.domain.engine.ContentMatchingEngine
import com.nightguard.detox.domain.engine.RepeatBlockCooldownEngine
import com.nightguard.detox.domain.engine.SocialFeedBlockMatch
import com.nightguard.detox.domain.engine.SocialFeedBlockerEngine
import com.nightguard.detox.domain.model.ContentMatchResult
import com.nightguard.detox.guard.ModelAssetStager
import com.nightguard.detox.guard.ScreenGuardController
import com.nightguard.detox.platform.accessibility.AntiTamperGuard
import com.nightguard.detox.platform.accessibility.BrowserContentInspector
import com.nightguard.detox.platform.accessibility.PermissionRequestGuard
import com.nightguard.detox.platform.accessibility.SocialFeedInspector
import com.nightguard.detox.platform.enforcement.DetoxServiceController
import com.nightguard.detox.platform.permission.BankingAppDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DetoxAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "DetoxAccessibility"

        @Volatile
        var instance: DetoxAccessibilityService? = null
            private set

        internal val permissionRequestGuard = PermissionRequestGuard()

        var isDoingSettingPermissionRequest: Boolean
            get() = permissionRequestGuard.isActive()
            set(value) {
                if (value) {
                    permissionRequestGuard.begin()
                } else {
                    permissionRequestGuard.clear()
                }
            }

        fun beginSettingPermissionRequest(
            timeoutMs: Long = PermissionRequestGuard.DEFAULT_TIMEOUT_MS
        ) {
            permissionRequestGuard.begin(timeoutMs)
        }

        fun endSettingPermissionRequest() {
            permissionRequestGuard.clear()
        }

        @Volatile
        var currentForegroundPackage: String? = null
            private set
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)
    private val antiTamperGuard = AntiTamperGuard()
    private val socialFeedInspector = SocialFeedInspector()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingSocialHomeRunnables = mutableListOf<Runnable>()
    private lateinit var prefs: DetoxPreferences
    private lateinit var browserContentInspector: BrowserContentInspector
    private var lastTriggerTime = 0L
    private var lastSocialBlockTime = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        try {
            instance = this
            prefs = DetoxPreferences(applicationContext)
            BankingAppDetector.seedFromSettings(prefs)

            val blockedDb = BlockedDomainsDatabase.getInstance(applicationContext)
            ContentMatchingEngine.blockedDomainRepository = blockedDb

            browserContentInspector = BrowserContentInspector(
                context = applicationContext,
                settings = prefs,
                scope = serviceScope,
                onPreviewBlocked = {
                    runCatching { performGlobalAction(GLOBAL_ACTION_BACK) }
                },
                onContentBlocked = ::triggerUrlBlock
            )
            Log.d(TAG, "DetoxAccessibilityService connected")

            serviceScope.launch(Dispatchers.IO) {
                runCatching {
                    val ready = blockedDb.ensureInitialized() != null
                    Log.d(TAG, "SQLite blocklist ready=$ready")
                }.onFailure { err ->
                    Log.e(TAG, "Failed to initialize SQLite blocklist", err)
                }
                runCatching {
                    BankingAppDetector.refreshAndPersist(applicationContext, prefs)
                }.onFailure { err ->
                    Log.e(TAG, "Failed to scan banking apps", err)
                }
            }

            prefs.reconcileCooldowns()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                prefs.isScreenGuardEnabled &&
                Settings.canDrawOverlays(applicationContext) &&
                ModelAssetStager.areModelsBundled(applicationContext)
            ) {
                ScreenGuardController.startAccessibilityMode(applicationContext)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onServiceConnected error", t)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        try {
            val eventType = event.eventType
            if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
                eventType != AccessibilityEvent.TYPE_VIEW_CLICKED &&
                eventType != AccessibilityEvent.TYPE_VIEW_FOCUSED &&
                eventType != AccessibilityEvent.TYPE_VIEW_SELECTED
            ) {
                return
            }

            val eventPkg = event.packageName?.toString()?.trim()
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                !eventPkg.isNullOrEmpty() &&
                !isIgnoredWindowPackage(eventPkg)
            ) {
                val changed = currentForegroundPackage != eventPkg
                currentForegroundPackage = eventPkg
                if (changed) {
                    ScreenGuardController.notifyForegroundAppChanged(eventPkg)
                }
                if (DetoxOverlayService.isEscapeActive) {
                    DetoxOverlayService.notifyForegroundAppChanged(eventPkg)
                }
            }
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                DetoxOverlayService.isEscapeActive &&
                eventPkg == "com.android.systemui" &&
                event.className?.toString()?.contains("Recents", ignoreCase = true) == true
            ) {
                DetoxOverlayService.notifyForegroundAppChanged("com.android.systemui.recents")
            }

            val currentSettings = if (::prefs.isInitialized) prefs else null
            if (!eventPkg.isNullOrEmpty() &&
                BankingAppDetector.isProtectedBankingPackage(eventPkg, currentSettings)
            ) {
                return
            }

            if (::prefs.isInitialized &&
                !isDoingSettingPermissionRequest &&
                !eventPkg.isNullOrEmpty() &&
                eventPkg != packageName &&
                !isIgnoredWindowPackage(eventPkg) &&
                prefs.userBlockedApps.contains(eventPkg)
            ) {
                enforceBlockedApp(eventPkg)
                return
            }

            val preventUninstallEnabled = if (::prefs.isInitialized) {
                prefs.reconcileCooldowns()
                prefs.isPreventUninstallEnabled
            } else {
                false
            }
            val hasActiveCooldown = if (::prefs.isInitialized) prefs.hasAnyPendingCooldown() else false

            val eventClassName = event.className?.toString() ?: ""
            val checkTamper = !isDoingSettingPermissionRequest &&
                antiTamperGuard.isTamperRelevantPackage(
                    packageName = eventPkg,
                    className = eventClassName,
                    preventUninstallEnabled = preventUninstallEnabled,
                    hasActiveCooldown = hasActiveCooldown
                )

            val overlayAlreadyShowing = DetoxOverlayService.isRunning && !DetoxOverlayService.isEscapeActive
            val checkSocialFeed = ::prefs.isInitialized &&
                !isDoingSettingPermissionRequest &&
                !overlayAlreadyShowing &&
                socialFeedInspector.shouldInspectEvent(
                    eventType = eventType,
                    contentChangeTypes = event.contentChangeTypes,
                    packageName = eventPkg,
                    settings = prefs
                )

            val isPassiveMeta = !eventPkg.isNullOrEmpty() &&
                SocialFeedBlockerEngine.isPassiveMetaContentUpdate(
                    pkg = eventPkg,
                    eventType = eventType,
                    className = eventClassName
                )
            if (isPassiveMeta &&
                !checkTamper &&
                (!::prefs.isInitialized ||
                    (!prefs.isBlockInstaReelsEnabled && !prefs.isBlockInstaSearchEnabled))
            ) {
                return
            }

            val checkBrowser = !isPassiveMeta &&
                !overlayAlreadyShowing &&
                ::browserContentInspector.isInitialized &&
                browserContentInspector.shouldInspectEvent(eventType, eventPkg)

            if (!checkTamper && !checkSocialFeed && !checkBrowser) {
                return
            }

            val rootNode = runCatching { rootInActiveWindow }.getOrNull()
            val sourceNode = if (checkTamper || checkSocialFeed) {
                runCatching { event.source }.getOrNull()
            } else {
                null
            }
            if (checkTamper) {
                val tamperMessage = antiTamperGuard.evaluateTamperAttempt(
                    event = event,
                    rootNode = rootNode,
                    sourceNode = sourceNode,
                    isDoingPermissionRequest = isDoingSettingPermissionRequest,
                    preventUninstallEnabled = preventUninstallEnabled,
                    hasActiveCooldown = hasActiveCooldown
                )
                if (tamperMessage != null) {
                    enforceTamperBlock(tamperMessage)
                    return
                }
            }

            if (checkSocialFeed) {
                val effectivePkg = rootNode?.packageName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                    ?: eventPkg.orEmpty()
                if (effectivePkg.isNotEmpty() && effectivePkg != packageName) {
                    socialFeedInspector.inspect(
                        event = event,
                        effectivePkg = effectivePkg,
                        sourceNode = sourceNode,
                        rootNode = rootNode,
                        settings = prefs
                    )?.let { match ->
                        enforceSocialFeedBlock(match)
                        return
                    }
                }
            }

            if (isPassiveMeta) {
                return
            }

            if (checkBrowser && rootNode != null) {
                browserContentInspector.inspect(event, rootNode) {
                    runCatching { windows }.getOrNull()
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "onAccessibilityEvent error", t)
        }
    }

    fun lockScreenIfSupported() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "lockScreenIfSupported error", t)
        }
    }

    fun resolveActiveAppPackage(): String? {
        return try {
            val windowList = runCatching { windows }.getOrNull().orEmpty()
            val focusedAppPkg = windowList
                .firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused) }
                ?.root?.packageName?.toString()?.trim()
            if (!focusedAppPkg.isNullOrEmpty() && !isIgnoredWindowPackage(focusedAppPkg)) {
                return focusedAppPkg
            }

            for (window in windowList) {
                if (window.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                val pkg = window.root?.packageName?.toString()?.trim()
                if (!pkg.isNullOrEmpty() && !isIgnoredWindowPackage(pkg)) {
                    return pkg
                }
            }

            val activeRootPkg = runCatching { rootInActiveWindow?.packageName?.toString()?.trim() }.getOrNull()
            if (!activeRootPkg.isNullOrEmpty() && !isIgnoredWindowPackage(activeRootPkg)) {
                return activeRootPkg
            }

            currentForegroundPackage?.takeIf { !isIgnoredWindowPackage(it) }
        } catch (t: Throwable) {
            Log.e(TAG, "resolveActiveAppPackage error", t)
            currentForegroundPackage?.takeIf { !isIgnoredWindowPackage(it) }
        }
    }

    private fun isIgnoredWindowPackage(pkg: String): Boolean {
        if (pkg.isBlank() || pkg == "com.android.systemui") return true
        val lower = pkg.lowercase()
        return lower.contains("inputmethod") ||
            lower.contains("keyboard") ||
            lower.contains("honeyboard") ||
            lower.contains("gboard") ||
            lower.contains("swiftkey")
    }

    private fun enforceTamperBlock(message: String) {
        try {
            performGlobalAction(GLOBAL_ACTION_BACK)
            performGlobalAction(GLOBAL_ACTION_HOME)

            val now = System.currentTimeMillis()
            if (now - lastTriggerTime < 800L) return
            lastTriggerTime = now

            Log.w(TAG, "Tamper interception triggered: $message")
            if (::prefs.isInitialized) {
                prefs.recordBlockEvent(now, source = BlockInsightsTracker.SOURCE_TAMPER)
            }
            DetoxServiceController.navigateToHome(this)
            DetoxServiceController.handleBlockEnforcement(this, message = message, isTamper = true)
            lockScreenIfSupported()
        } catch (t: Throwable) {
            Log.e(TAG, "enforceTamperBlock error", t)
        }
    }

    private fun enforceBlockedApp(blockedPkg: String) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastTriggerTime < 900L) return
            lastTriggerTime = now

            Log.w(TAG, "Blocked user-blacklisted app: $blockedPkg")
            if (::prefs.isInitialized) {
                prefs.recordBlockEvent(now, source = BlockInsightsTracker.SOURCE_APP)
            }
            performGlobalAction(GLOBAL_ACTION_HOME)
            DetoxServiceController.navigateToHome(this, clearTask = false)
            DetoxServiceController.handleBlockEnforcement(
                context = this,
                title = "App Blocked",
                message = "Access to this app is restricted by your personal blocklist."
            )
        } catch (t: Throwable) {
            Log.e(TAG, "enforceBlockedApp error", t)
        }
    }

    private fun triggerUrlBlock(result: ContentMatchResult) {
        try {
            Log.w(TAG, "URL/Content blocked: ${result.category} - ${result.matchedTerm}")
            if (::prefs.isInitialized) {
                prefs.recordBlockEvent(source = BlockInsightsTracker.SOURCE_CONTENT)
            }
            performGlobalAction(GLOBAL_ACTION_BACK)
            DetoxServiceController.handleBlockEnforcement(
                context = this,
                title = result.title,
                message = result.message,
                onCooldownStarted = {
                    runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }
                }
            )
        } catch (t: Throwable) {
            Log.e(TAG, "triggerUrlBlock error", t)
        }
    }

    private fun enforceSocialFeedBlock(match: SocialFeedBlockMatch) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastSocialBlockTime < 1_500L) return
            lastSocialBlockTime = now

            Log.w(TAG, "Social feed blocked: ${match.featureKey}")
            if (::prefs.isInitialized) {
                prefs.recordBlockEvent(now, source = BlockInsightsTracker.SOURCE_SOCIAL)
            }
            performGlobalAction(GLOBAL_ACTION_BACK)
            val outcome = DetoxServiceController.handleBlockEnforcement(
                context = this,
                title = match.title,
                message = match.message,
                onCooldownStarted = {
                    runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }
                }
            )

            if (outcome !is RepeatBlockCooldownEngine.StrikeOutcome.CooldownTriggered &&
                outcome !is RepeatBlockCooldownEngine.StrikeOutcome.AlreadyInCooldown
            ) {
                lateinit var homeRunnable: Runnable
                homeRunnable = Runnable {
                    synchronized(pendingSocialHomeRunnables) {
                        pendingSocialHomeRunnables.remove(homeRunnable)
                    }
                    if (!DetoxOverlayService.isEscapeActive && currentForegroundPackage != packageName) {
                        runCatching { performGlobalAction(GLOBAL_ACTION_HOME) }
                    }
                }
                synchronized(pendingSocialHomeRunnables) {
                    pendingSocialHomeRunnables.add(homeRunnable)
                }
                mainHandler.postDelayed(homeRunnable, 350L)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "enforceSocialFeedBlock error", t)
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "DetoxAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            synchronized(pendingSocialHomeRunnables) {
                for (runnable in pendingSocialHomeRunnables) {
                    mainHandler.removeCallbacks(runnable)
                }
                pendingSocialHomeRunnables.clear()
            }
            ScreenGuardController.stopIfAccessibilityMode()
            serviceJob.cancel()
            currentForegroundPackage = null
            instance = null
            Log.d(TAG, "DetoxAccessibilityService destroyed")
        } catch (t: Throwable) {
            Log.e(TAG, "onDestroy error", t)
        }
    }
}
