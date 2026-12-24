package com.nightguard.detox.platform.enforcement

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.nightguard.detox.DetoxAlarmReceiver
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.domain.model.DetoxScheduleEvaluator
import com.nightguard.detox.platform.bridge.DetoxEventStreamHandler
import java.util.Calendar

class DetoxScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = DetoxPreferences(context)

    companion object {
        private const val TAG = "DetoxScheduler"
        const val ACTION_DETOX_START = "com.nightguard.detox.ACTION_DETOX_START"
        const val ACTION_DETOX_END = "com.nightguard.detox.ACTION_DETOX_END"
        const val ACTION_COOLDOWN_END = "com.nightguard.detox.ACTION_COOLDOWN_END"
        private const val REQUEST_CODE_START = 100
        private const val REQUEST_CODE_END = 101
        private const val REQUEST_CODE_COOLDOWN_END = 102
    }

    fun schedule(isFromAlarm: Boolean = false) {
        val windows = prefs.getScheduleWindows()
        val quickLockEnd = prefs.quickLockEndTimeMillis
        val now = Calendar.getInstance()

        if (quickLockEnd > 0L && quickLockEnd <= now.timeInMillis) {
            prefs.quickLockEndTimeMillis = 0L
        }

        val activeEndMillis = DetoxScheduleEvaluator.activeEndMillis(
            windows = windows,
            quickLockEndMillis = prefs.quickLockEndTimeMillis,
            now = now
        )

        if (activeEndMillis != null) {
            if (!prefs.isActive && !isFromAlarm) {
                Log.d(TAG, "Currently inside active detox window. Triggering start.")
                triggerBroadcast(ACTION_DETOX_START)
            }
            scheduleAlarm(activeEndMillis, ACTION_DETOX_END, REQUEST_CODE_END)

            val afterEnd = (now.clone() as Calendar).apply {
                timeInMillis = activeEndMillis
            }
            val nextStartAfterEnd = DetoxScheduleEvaluator.nextStartMillis(windows, afterEnd)
            if (nextStartAfterEnd != null) {
                scheduleAlarm(nextStartAfterEnd, ACTION_DETOX_START, REQUEST_CODE_START)
            } else {
                alarmManager.cancel(buildPendingIntent(ACTION_DETOX_START, REQUEST_CODE_START))
            }
            return
        }

        if (prefs.isActive && !isFromAlarm) {
            Log.d(TAG, "Outside active window while active flag set. Triggering end.")
            triggerBroadcast(ACTION_DETOX_END)
        }

        val nextStart = DetoxScheduleEvaluator.nextStartMillis(windows, now)
        if (nextStart != null) {
            scheduleAlarm(nextStart, ACTION_DETOX_START, REQUEST_CODE_START)
        } else {
            Log.d(TAG, "No enabled schedule windows or quick lock; canceling alarms.")
            cancelAlarms()
        }
    }

    fun startQuickFocus(durationMinutes: Int) {
        val clamped = durationMinutes.coerceIn(1, 720)
        val endMillis = System.currentTimeMillis() + clamped * 60_000L
        prefs.quickLockEndTimeMillis = endMillis
        prefs.isActive = true
        DetoxServiceController.startSessionOverlay(context)
        DetoxEventStreamHandler.sendEvent("SESSION_STARTED")
        scheduleAlarm(endMillis, ACTION_DETOX_END, REQUEST_CODE_END)
    }

    fun scheduleCooldownEnd(remainingMillis: Long) {
        val endMillis = System.currentTimeMillis() + remainingMillis.coerceAtLeast(1_000L)
        scheduleAlarm(endMillis, ACTION_COOLDOWN_END, REQUEST_CODE_COOLDOWN_END)
    }

    fun cancelCooldownEndAlarm() {
        Log.d(TAG, "Canceling cooldown end alarm")
        alarmManager.cancel(buildPendingIntent(ACTION_COOLDOWN_END, REQUEST_CODE_COOLDOWN_END))
    }

    private fun scheduleAlarm(timeInMillis: Long, action: String, requestCode: Int) {
        val pendingIntent = buildPendingIntent(action, requestCode)
        alarmManager.cancel(pendingIntent)

        Log.d(TAG, "Scheduling alarm for action: $action at $timeInMillis")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            Log.w(TAG, "Exact alarm permission not granted. Falling back to inexact alarm.")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        }
    }

    fun cancelAlarms() {
        Log.d(TAG, "Canceling all alarms")
        alarmManager.cancel(buildPendingIntent(ACTION_DETOX_START, REQUEST_CODE_START))
        alarmManager.cancel(buildPendingIntent(ACTION_DETOX_END, REQUEST_CODE_END))
    }

    private fun buildPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun triggerBroadcast(action: String) {
        val intent = Intent(context, DetoxAlarmReceiver::class.java).apply {
            this.action = action
        }
        context.sendBroadcast(intent)
    }
}
