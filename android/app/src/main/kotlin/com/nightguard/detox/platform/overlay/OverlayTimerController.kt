package com.nightguard.detox.platform.overlay

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.View
import android.widget.TextView
import com.nightguard.detox.R
import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Calendar

enum class OverlayDisplayMode {
    PENALTY,
    DETOX_SESSION,
    REPEAT_BLOCK_COOLDOWN
}

class OverlayTimerController(
    private val settings: DetoxSettingsRepository,
    private val onPenaltyFinished: () -> Unit,
    private val onCooldownFinished: () -> Unit = {},
    private val onSessionEndedIntoCooldown: () -> Unit = {}
) {

    private val handler = Handler(Looper.getMainLooper())
    private val visualAnimator = OverlayVisualAnimator()
    private var powerManager: PowerManager? = null
    private var timerRunnable: Runnable? = null

    private var titleText: TextView? = null
    private var countdownText: TextView? = null
    private var endsAtText: TextView? = null
    private var subtitleText: TextView? = null
    private var groundingCard: View? = null
    private var breathingPhaseText: TextView? = null
    private var groundingPromptText: TextView? = null

    fun bindView(rootView: View) {
        titleText = rootView.findViewById(R.id.title_text)
        countdownText = rootView.findViewById(R.id.countdown_text)
        endsAtText = rootView.findViewById(R.id.ends_at_text)
        subtitleText = rootView.findViewById(R.id.subtitle_text)
        groundingCard = rootView.findViewById(R.id.grounding_card)
        breathingPhaseText = rootView.findViewById(R.id.breathing_phase_text)
        groundingPromptText = rootView.findViewById(R.id.grounding_prompt_text)
        powerManager = rootView.context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        visualAnimator.bindView(rootView)
    }

    fun start(
        mode: OverlayDisplayMode,
        penaltyEndTimeMillis: Long,
        customWarningTitle: String?,
        customWarningMessage: String?,
        customWarningSubtitle: String? = null,
        isWarningSubtitle: Boolean = false
    ) {
        stop()

        when (mode) {
            OverlayDisplayMode.PENALTY -> {
                titleText?.text = customWarningTitle ?: "ACCESS RESTRICTED"
                titleText?.setTextColor(Color.parseColor("#F87171"))
                endsAtText?.text = customWarningMessage ?: "UNINSTALL PENALTY ACTIVE"
                endsAtText?.setTextColor(Color.parseColor("#FCA5A5"))
                subtitleText?.text = customWarningSubtitle ?: "Protected by Siyaj."
                subtitleText?.setTextColor(
                    Color.parseColor(if (isWarningSubtitle) "#FBBF24" else "#94A3B8")
                )
                groundingCard?.visibility = View.GONE
                visualAnimator.showPenaltyGateSlam(isStrikeWarning = isWarningSubtitle)
            }

            OverlayDisplayMode.DETOX_SESSION -> {
                val now = Calendar.getInstance()
                val activeEndMs = DetoxScheduleEvaluator.activeEndMillis(
                    windows = settings.getScheduleWindows(),
                    quickLockEndMillis = settings.quickLockEndTimeMillis,
                    now = now
                )
                val endLabel = if (activeEndMs != null) {
                    DetoxScheduleEvaluator.formatEndTime12h(activeEndMs)
                } else {
                    settings.getScheduleConfig().formatEndTime12h()
                }
                titleText?.text = "DETOX ACTIVE"
                titleText?.setTextColor(Color.parseColor("#FBBF24"))
                endsAtText?.text = "Session ends at $endLabel"
                endsAtText?.setTextColor(Color.parseColor("#E2E8F0"))
                subtitleText?.text = "Device is locked down. Rest well."
                subtitleText?.setTextColor(Color.parseColor("#94A3B8"))
                groundingCard?.visibility = View.VISIBLE
                visualAnimator.showBreathingFence()
            }

            OverlayDisplayMode.REPEAT_BLOCK_COOLDOWN -> {
                val initialRemaining = settings.getRepeatBlockCooldownRemainingMillis()
                val durationMinutes = settings.getRepeatBlockCooldownDurationMinutes()
                val endLabel = DetoxScheduleEvaluator.formatEndTime12h(
                    System.currentTimeMillis() + initialRemaining
                )
                titleText?.text = "COOL-DOWN ACTIVE"
                titleText?.setTextColor(Color.parseColor("#818CF8"))
                endsAtText?.text = "$durationMinutes-minute cool-down • Ends at $endLabel"
                endsAtText?.setTextColor(Color.parseColor("#E2E8F0"))
                subtitleText?.text = "Repeated blocks detected. Take a short breather and reset."
                subtitleText?.setTextColor(Color.parseColor("#94A3B8"))
                groundingCard?.visibility = View.VISIBLE
                visualAnimator.showBreathingFence()
            }
        }

        var elapsedTicks = 0L
        val runnable = object : Runnable {
            override fun run() {
                val now = Calendar.getInstance()
                if (mode != OverlayDisplayMode.PENALTY) {
                    val frame = OverlayGroundingCoach.frameForElapsedSeconds(elapsedTicks++)
                    breathingPhaseText?.text = frame.breathingCue
                    breathingPhaseText?.setTextColor(
                        Color.parseColor(if (frame.isInhale) "#818CF8" else "#94A3B8")
                    )
                    groundingPromptText?.text = frame.prompt
                    visualAnimator.onBreathingTick(
                        phase = frame.phase,
                        isScreenInteractive = powerManager?.isInteractive != false
                    )
                }
                when (mode) {
                    OverlayDisplayMode.PENALTY -> {
                        val diffMillis = penaltyEndTimeMillis - now.timeInMillis
                        countdownText?.text = DetoxScheduleConfig.formatCountdown(diffMillis)
                        if (diffMillis <= 0L) {
                            onPenaltyFinished()
                            return
                        }
                    }

                    OverlayDisplayMode.DETOX_SESSION -> {
                        val activeEndMs = DetoxScheduleEvaluator.activeEndMillis(
                            windows = settings.getScheduleWindows(),
                            quickLockEndMillis = settings.quickLockEndTimeMillis,
                            now = now
                        )
                        if (activeEndMs == null && settings.hasActiveRepeatBlockCooldown()) {
                            onSessionEndedIntoCooldown()
                            return
                        }
                        val diffMillis = if (activeEndMs != null) {
                            (activeEndMs - now.timeInMillis).coerceAtLeast(0L)
                        } else {
                            settings.getScheduleConfig().remainingMillisUntilEnd(now)
                        }
                        countdownText?.text = DetoxScheduleConfig.formatCountdown(diffMillis)
                    }

                    OverlayDisplayMode.REPEAT_BLOCK_COOLDOWN -> {
                        val remainingMillis = settings.getRepeatBlockCooldownRemainingMillis()
                        countdownText?.text = DetoxScheduleConfig.formatCountdown(remainingMillis)
                        if (remainingMillis <= 0L) {
                            onCooldownFinished()
                            return
                        }
                    }
                }
                handler.postDelayed(this, 1000L)
            }
        }
        timerRunnable = runnable
        handler.post(runnable)
    }

    fun stop() {
        timerRunnable?.let { handler.removeCallbacks(it) }
        timerRunnable = null
        visualAnimator.stop()
    }
}
