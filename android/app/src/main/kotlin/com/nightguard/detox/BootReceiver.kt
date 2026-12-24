package com.nightguard.detox

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.nightguard.detox.data.preferences.DetoxPreferences
import com.nightguard.detox.platform.enforcement.DetoxScheduler
import com.nightguard.detox.platform.enforcement.DetoxServiceController

class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d(TAG, "BootReceiver invoked with action: $action")

        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val prefs = DetoxPreferences(context)
        prefs.reconcileCooldowns()
        val hasEnabledSchedule = prefs.isScheduled || prefs.getScheduleWindows().any { it.isEnabled }
        val hasActiveQuickLock = prefs.quickLockEndTimeMillis > System.currentTimeMillis()
        val hasActiveCooldown = prefs.hasActiveRepeatBlockCooldown()

        if (hasEnabledSchedule || hasActiveQuickLock) {
            Log.d(TAG, "Detox schedule/lock present. Rescheduling alarms after boot/update.")
            DetoxScheduler(context).schedule()

            if (prefs.isActive) {
                Log.d(TAG, "Detox is active upon boot. Restoring overlay.")
                DetoxServiceController.startSessionOverlay(context)
            }
        } else {
            Log.d(TAG, "Detox is not scheduled. No action needed.")
        }

        if (hasActiveCooldown) {
            Log.d(TAG, "Repeat-block cool-down active upon boot. Rescheduling alarm.")
            DetoxScheduler(context).scheduleCooldownEnd(prefs.getRepeatBlockCooldownRemainingMillis())
            if (!prefs.isActive) {
                DetoxServiceController.startCooldownOverlay(context)
            }
        }

        DetoxServiceController.startWatcherIfPermitted(context)
    }
}
