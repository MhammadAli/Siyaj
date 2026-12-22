package com.nightguard.detox.platform.overlay

import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import com.nightguard.detox.R
import com.nightguard.detox.domain.model.DetoxScheduleConfig
import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.domain.repository.DetoxSettingsRepository
import java.util.Calendar

class OverlayTimerController(
    private val settings: DetoxSettingsRepository,
    private val onPenaltyFinished: () -> Unit
) {

    private val handler = Handler(Looper.getMainLooper())
    private var timerRunnable: Runnable? = null

    private var titleText: TextView? = null
    private var countdownText: TextView? = null
    private var endsAtText: TextView? = null
    private var subtitleText: TextView? = null

    fun bindView(rootView: View) {
        titleText = rootView.findViewById(R.id.title_text)
        countdownText = rootView.findViewById(R.id.countdown_text)
        endsAtText = rootView.findViewById(R.id.ends_at_text)
        subtitleText = rootView.findViewById(R.id.subtitle_text)
    }

    fun start(
        isPenaltyMode: Boolean,
        penaltyEndTimeMillis: Long,
        customWarningTitle: String?,
        customWarningMessage: String?
    ) {
        stop()

        if (isPenaltyMode) {
            titleText?.text = customWarningTitle ?: "ACCESS RESTRICTED"
            titleText?.setTextColor(Color.parseColor("#F87171"))
            endsAtText?.text = customWarningMessage ?: "UNINSTALL PENALTY ACTIVE"
            endsAtText?.setTextColor(Color.parseColor("#FCA5A5"))
            subtitleText?.text = "Protected by Siyaj."
        } else {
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
        }

        val runnable = object : Runnable {
            override fun run() {
                val now = Calendar.getInstance()
                if (isPenaltyMode) {
                    val diffMillis = penaltyEndTimeMillis - now.timeInMillis
                    countdownText?.text = DetoxScheduleConfig.formatCountdown(diffMillis)
                    if (diffMillis <= 0L) {
                        onPenaltyFinished()
                        return
                    }
                } else {
                    val activeEndMs = DetoxScheduleEvaluator.activeEndMillis(
                        windows = settings.getScheduleWindows(),
                        quickLockEndMillis = settings.quickLockEndTimeMillis,
                        now = now
                    )
                    val diffMillis = if (activeEndMs != null) {
                        (activeEndMs - now.timeInMillis).coerceAtLeast(0L)
                    } else {
                        settings.getScheduleConfig().remainingMillisUntilEnd(now)
                    }
                    countdownText?.text = DetoxScheduleConfig.formatCountdown(diffMillis)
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
    }
}
