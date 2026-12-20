package com.nightguard.detox.guard

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.util.Log
import androidx.core.content.ContextCompat
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import com.nightguard.detox.platform.permission.BankingAppDetector
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Coordinates AI Screen Guard across Android 11+ (silent Accessibility capture) and Android 9-10
 * (MediaProjection fallback) on a single background-priority thread without wake locks.
 */
object ScreenGuardController {

    private const val TAG = "ScreenGuardController"
    private val lock = Any()
    private val startWaiterLock = Any()
    private val statsRef = AtomicReference(GuardStats())
    private val wakeSignal = Channel<Unit>(Channel.CONFLATED)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val workerExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            runnable.run()
        }, "ScreenGuardWorker").apply { isDaemon = true }
    }
    private val workerDispatcher = workerExecutor.asCoroutineDispatcher()

    private val scope = CoroutineScope(SupervisorJob() + workerDispatcher)

    @Volatile private var pollingJob: Job? = null
    @Volatile private var isRunning = false
    @Volatile private var isAccessibilityMode = false
    @Volatile private var isPausedScreenOff = false
    @Volatile private var lastDelayMs = BlockDecisionEngine.NORMAL_INTERVAL_MS
    @Volatile private var lastCaptureTimeMs = 0L
    @Volatile private var lastStopReason: String = ""

    private var appContext: Context? = null
    private var prefs: DetoxPreferences? = null
    private var powerManager: PowerManager? = null
    private var batteryManager: BatteryManager? = null
    private var capturer: ScreenFrameCapturer? = null
    private var tier2Judge: Tier2Judge? = null
    private var pipeline: ScreenGuardPipeline? = null
    private var screenReceiverRegistered = false

    private var pendingStartCallback: ((Boolean, String?) -> Unit)? = null
    private var pendingStartTimeoutRunnable: Runnable? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            try {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> handleScreenOff()
                    Intent.ACTION_USER_PRESENT -> handleUserPresent()
                    Intent.ACTION_SCREEN_ON -> {
                        val km = appContext?.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                        if (km?.isKeyguardLocked != true) {
                            handleUserPresent()
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "screenReceiver error", t)
            }
        }
    }

    fun getStatsSnapshot(context: Context, settings: DetoxSettingsRepository): GuardStats {
        settings.reconcileCooldowns()
        if (isRunning && !settings.isScreenGuardEnabled) {
            ScreenGuardService.cancelInterruptedNotification(context)
            stop(context.applicationContext, reason = "")
        }
        val current = statsRef.get()
        val interrupted = !current.isRunning &&
            settings.isScreenGuardEnabled &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        val disableUnlockAt = if (settings.isScreenGuardEnabled) {
            settings.getScreenGuardDisableUnlockAtMillis()
        } else {
            0L
        }
        val resolvedReason = when {
            current.isRunning -> ""
            current.lastStopReason.isNotBlank() -> current.lastStopReason
            interrupted -> "AI Screen Guard was paused in the background. Tap Start to resume."
            else -> ""
        }
        return current.copy(
            isStrictMode = settings.isScreenGuardStrictMode,
            modelsReady = ModelAssetStager.areModelsBundled(context),
            lastStopReason = resolvedReason,
            wasInterrupted = interrupted,
            disableUnlockAtMillis = disableUnlockAt,
            oemManufacturer = OemAutostartHelper.manufacturerDisplayName()
        )
    }

    fun awaitProjectionStart(
        timeoutMs: Long = 3_500L,
        callback: (started: Boolean, error: String?) -> Unit
    ) {
        synchronized(startWaiterLock) {
            pendingStartTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingStartCallback = callback
            val timeoutRunnable = Runnable {
                notifyProjectionStartResult(
                    started = false,
                    error = "Timed out waiting for screen protection to start."
                )
            }
            pendingStartTimeoutRunnable = timeoutRunnable
            mainHandler.postDelayed(timeoutRunnable, timeoutMs)
        }
    }

    internal fun notifyProjectionStartResult(started: Boolean, error: String? = null) {
        val cb: ((Boolean, String?) -> Unit)?
        synchronized(startWaiterLock) {
            pendingStartTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingStartTimeoutRunnable = null
            cb = pendingStartCallback
            pendingStartCallback = null
        }
        if (cb != null) {
            mainHandler.post { cb(started, error) }
        }
    }

    fun notifyForegroundAppChanged(packageName: String) {
        try {
            if (isRunning && !isPausedScreenOff && AppFilterGate.shouldScanPackage(packageName)) {
                wakeSignal.trySend(Unit)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "notifyForegroundAppChanged error", t)
        }
    }

    fun startAccessibilityMode(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val oldResources: Triple<ScreenFrameCapturer?, ScreenGuardPipeline?, Tier2Judge?>
        synchronized(lock) {
            if (isRunning && isAccessibilityMode) return true
            oldResources = stopLocked(reason = "")
            lastStopReason = ""
            isAccessibilityMode = true
            startWithCapturerLocked(context.applicationContext, AccessibilityScreenshotCapturer())
        }
        releaseAsync(oldResources)
        return true
    }

    fun startProjectionMode(
        context: Context,
        resultCode: Int,
        resultData: Intent,
        onProjectionStopped: () -> Unit
    ) {
        val ctx = context.applicationContext
        val oldResources: Triple<ScreenFrameCapturer?, ScreenGuardPipeline?, Tier2Judge?>
        synchronized(lock) {
            oldResources = stopLocked(reason = "")
        }
        releaseAsync(oldResources)

        val projectionCapturer = ProjectionCapturer(ctx) {
            stop(ctx, reason = "AI Screen Guard was paused in the background. Tap Start to resume.")
            onProjectionStopped()
        }
        try {
            projectionCapturer.start(resultCode, resultData)
        } catch (e: Exception) {
            runCatching { projectionCapturer.release() }
            val reason = "Startup failed: ${e.message ?: e.javaClass.simpleName}"
            lastStopReason = reason
            notifyProjectionStartResult(false, reason)
            publishStats(running = false)
            throw e
        }

        synchronized(lock) {
            lastStopReason = ""
            isAccessibilityMode = false
            startWithCapturerLocked(ctx, projectionCapturer)
        }
        notifyProjectionStartResult(true, null)
    }

    fun stopIfAccessibilityMode() {
        val oldResources: Triple<ScreenFrameCapturer?, ScreenGuardPipeline?, Tier2Judge?>?
        synchronized(lock) {
            oldResources = if (isAccessibilityMode) stopLocked(reason = "") else null
        }
        if (oldResources != null) {
            releaseAsync(oldResources)
        }
    }

    fun stop(context: Context? = null, reason: String? = null) {
        val oldResources: Triple<ScreenFrameCapturer?, ScreenGuardPipeline?, Tier2Judge?>
        synchronized(lock) {
            oldResources = stopLocked(reason = reason)
        }
        releaseAsync(oldResources)
        context?.applicationContext?.let {
            runCatching { it.stopService(Intent(it, ScreenGuardService::class.java)) }
        }
    }

    private fun startWithCapturerLocked(ctx: Context, newCapturer: ScreenFrameCapturer) {
        val preferences = DetoxPreferences(ctx)
        BankingAppDetector.seedFromSettings(preferences)
        scope.launch {
            runCatching { BankingAppDetector.refreshAndPersist(ctx, preferences) }
        }
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val judge = Tier2Judge(ctx)

        appContext = ctx
        prefs = preferences
        powerManager = pm
        batteryManager = bm
        capturer = newCapturer
        tier2Judge = judge
        pipeline = ScreenGuardPipeline(
            settings = preferences,
            appFilterGate = AppFilterGate(ctx, preferences),
            capturer = newCapturer,
            frameDiffGate = FrameDiffGate(),
            preprocessor = ImagePreprocessor(),
            tier2Judge = judge,
            decisionEngine = BlockDecisionEngine(),
            overlayBlocker = BlockOverlayManager(ctx)
        )

        registerScreenReceiverLocked(ctx)
        isRunning = true
        isPausedScreenOff = !pm.isInteractive
        if (isPausedScreenOff) {
            workerExecutor.execute {
                if (isPausedScreenOff) {
                    runCatching { newCapturer.pause() }
                }
            }
        } else {
            startPollingLoopLocked()
        }
        publishStats(running = true)
    }

    private fun handleScreenOff() {
        try {
            val c: ScreenFrameCapturer?
            val p: ScreenGuardPipeline?
            val j: Tier2Judge?
            synchronized(lock) {
                if (!isRunning) return
                isPausedScreenOff = true
                pollingJob?.cancel()
                pollingJob = null
                c = capturer
                p = pipeline
                j = tier2Judge
                publishStats(running = true)
            }
            workerExecutor.execute {
                if (isPausedScreenOff) {
                    runCatching { c?.pause() }
                }
                p?.resetTransientState()
                runCatching { j?.releaseSession() }
                publishStats(running = isRunning)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "handleScreenOff error", t)
        }
    }

    private fun handleUserPresent() {
        try {
            val p = prefs
            if (p != null) {
                p.reconcileCooldowns()
                if (!p.isScreenGuardEnabled) {
                    appContext?.let { ScreenGuardService.cancelInterruptedNotification(it) }
                    stop(appContext, reason = "")
                    return
                }
            }
            val c: ScreenFrameCapturer?
            synchronized(lock) {
                if (!isRunning) return
                isPausedScreenOff = false
                c = capturer
                workerExecutor.execute {
                    if (!isPausedScreenOff && isRunning) {
                        runCatching { c?.resume() }
                    }
                }
                startPollingLoopLocked()
                publishStats(running = true)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "handleUserPresent error", t)
        }
    }

    private fun startPollingLoopLocked() {
        if (pollingJob?.isActive == true) return
        val activePipeline = pipeline ?: return
        val pm = powerManager ?: return

        pollingJob = scope.launch {
            while (isActive && isRunning && !isPausedScreenOff) {
                val p = prefs
                if (p != null) {
                    p.reconcileCooldowns()
                    if (!p.isScreenGuardEnabled) {
                        appContext?.let { ScreenGuardService.cancelInterruptedNotification(it) }
                        stop(appContext, reason = "")
                        break
                    }
                }
                if (!pm.isInteractive) {
                    handleScreenOff()
                    break
                }
                val isPowerSave = isBatteryConstrained()
                lastCaptureTimeMs = System.currentTimeMillis()
                val delayMs = runCatching { activePipeline.runTick(isPowerSave) }.getOrElse { err ->
                    Log.e(TAG, "Scan tick error", err)
                    if (isPowerSave) BlockDecisionEngine.POWER_SAVE_INTERVAL_MS else BlockDecisionEngine.NORMAL_INTERVAL_MS
                }
                lastDelayMs = delayMs
                publishStats(running = true)

                val wokeEarly = withTimeoutOrNull(delayMs) { wakeSignal.receive() } != null
                if (wokeEarly) {
                    val elapsed = System.currentTimeMillis() - lastCaptureTimeMs
                    val settleDelay = (1_200L - elapsed).coerceAtLeast(650L)
                    delay(settleDelay)
                }
            }
        }
    }

    private fun isBatteryConstrained(): Boolean {
        if (powerManager?.isPowerSaveMode == true) return true
        val level = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        return level in 1..19
    }

    private fun registerScreenReceiverLocked(ctx: Context) {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(ctx, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true
    }

    private fun stopLocked(reason: String?): Triple<ScreenFrameCapturer?, ScreenGuardPipeline?, Tier2Judge?> {
        isRunning = false
        isAccessibilityMode = false
        isPausedScreenOff = false
        if (reason != null) {
            lastStopReason = reason
        }
        pollingJob?.cancel()
        pollingJob = null
        if (screenReceiverRegistered) {
            runCatching { appContext?.unregisterReceiver(screenReceiver) }
            screenReceiverRegistered = false
        }
        val oldCapturer = capturer
        val oldPipeline = pipeline
        val oldJudge = tier2Judge
        capturer = null
        pipeline = null
        tier2Judge = null
        publishStats(running = false)
        return Triple(oldCapturer, oldPipeline, oldJudge)
    }

    private fun releaseAsync(resources: Triple<ScreenFrameCapturer?, ScreenGuardPipeline?, Tier2Judge?>) {
        val (oldCapturer, oldPipeline, oldJudge) = resources
        if (oldCapturer == null && oldPipeline == null && oldJudge == null) return
        workerExecutor.execute {
            runCatching { oldCapturer?.release() }
            oldPipeline?.resetTransientState()
            runCatching { oldJudge?.close() }
        }
    }

    private fun publishStats(running: Boolean) {
        val ctx = appContext
        val p = prefs
        val pipe = pipeline
        val interrupted = !running &&
            (p?.isScreenGuardEnabled == true) &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        statsRef.set(
            GuardStats(
                isRunning = running,
                isPausedScreenOff = isPausedScreenOff,
                isStrictMode = p?.isScreenGuardStrictMode ?: false,
                modelsReady = ctx?.let { ModelAssetStager.areModelsBundled(it) } ?: false,
                modelLoaded = tier2Judge?.isLoaded ?: false,
                captureMode = capturer?.captureModeName ?: "",
                pollingIntervalMs = lastDelayMs,
                framesCaptured = pipe?.framesCaptured ?: 0L,
                framesSkippedDiff = pipe?.framesSkippedDiff ?: 0L,
                framesSkippedSecure = pipe?.framesSkippedSecure ?: 0L,
                framesEvaluated = pipe?.framesEvaluated ?: 0L,
                blocksTriggered = pipe?.blocksTriggered ?: 0L,
                lastInferenceMs = pipe?.lastInferenceMs ?: 0L,
                lastMaxScore = pipe?.lastMaxScore ?: 0f,
                lastTopLabel = pipe?.lastTopLabel ?: "",
                lastForegroundApp = pipe?.lastForegroundApp ?: "",
                lastScreenSecure = pipe?.lastScreenSecure ?: false,
                lastStopReason = if (running) "" else lastStopReason,
                wasInterrupted = interrupted,
                disableUnlockAtMillis = if (p?.isScreenGuardEnabled == true) {
                    p.getScreenGuardDisableUnlockAtMillis()
                } else {
                    0L
                },
                oemManufacturer = OemAutostartHelper.manufacturerDisplayName()
            )
        )
    }
}
