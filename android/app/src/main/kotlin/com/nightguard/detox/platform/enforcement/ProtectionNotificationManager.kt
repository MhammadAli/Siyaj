package com.nightguard.detox.platform.enforcement

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.nightguard.detox.MainActivity

/**
 * Unifies DetoxWatcherService, ScreenGuardService, and DetoxOverlayService
 * under a single low-priority ongoing notification.
 */
object ProtectionNotificationManager {

    private const val TAG = "ProtectionNotification"
    const val CHANNEL_ID = "night_guard_protection_channel"
    const val NOTIFICATION_ID = 1001

    private val stateLock = Any()

    @Volatile var isWatcherActive = false
    @Volatile var isScreenGuardActive = false
    @Volatile var isOverlayActive = false
    @Volatile var isDetoxSessionActive = false
    @Volatile var isCooldownActive = false

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Siyaj Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active Siyaj protection services"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun buildNotification(context: Context): Notification {
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val (title, body) = synchronized(stateLock) {
            if (isDetoxSessionActive) {
                "Siyaj • Detox Active" to "Scheduled detox lockdown is currently active."
            } else if (isCooldownActive) {
                "Siyaj • Cool-Down Active" to "Repeated blocks detected. Take a short breather."
            } else {
                val activeShields = buildList {
                    if (isScreenGuardActive) add("AI Screen Guard")
                    if (isWatcherActive) add("Anti-tamper shield")
                    if (isOverlayActive) add("Content overlay")
                }
                val summary = if (activeShields.isEmpty()) {
                    "Background protection is active."
                } else {
                    "Active: ${activeShields.joinToString(" • ")}"
                }
                "Siyaj Protection" to summary
            }
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(android.R.drawable.ic_secure)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun refreshOrCancel(context: Context) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val hasActive = synchronized(stateLock) {
                isWatcherActive || isScreenGuardActive || isOverlayActive || isDetoxSessionActive || isCooldownActive
            }
            if (hasActive) {
                nm.notify(NOTIFICATION_ID, buildNotification(context))
            } else {
                nm.cancel(NOTIFICATION_ID)
            }
        }.onFailure { err ->
            Log.w(TAG, "refreshOrCancel failed", err)
        }
    }

    fun updateWatcher(context: Context, active: Boolean) {
        synchronized(stateLock) { isWatcherActive = active }
        if (active) refreshOrCancel(context)
    }

    fun updateScreenGuard(context: Context, active: Boolean) {
        synchronized(stateLock) { isScreenGuardActive = active }
        if (active) refreshOrCancel(context)
    }

    fun updateOverlay(context: Context, active: Boolean, isSession: Boolean, isCooldown: Boolean = false) {
        synchronized(stateLock) {
            isOverlayActive = active
            isDetoxSessionActive = active && isSession
            isCooldownActive = active && isCooldown
        }
        if (active) refreshOrCancel(context)
    }

    fun stopForegroundAndRefresh(service: Service) {
        runCatching {
            val hasOtherActive = synchronized(stateLock) {
                isWatcherActive || isScreenGuardActive || isOverlayActive || isDetoxSessionActive || isCooldownActive
            }
            if (hasOtherActive) {
                ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_DETACH)
                refreshOrCancel(service)
            } else {
                ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
                (service.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                    ?.cancel(NOTIFICATION_ID)
            }
        }.onFailure { err ->
            Log.w(TAG, "stopForegroundAndRefresh failed", err)
        }
    }
}
