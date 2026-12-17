package com.scrollsense.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.scrollsense.app.MainActivity
import com.scrollsense.app.R
import com.scrollsense.app.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

interface WellbeingNotificationManager {
    fun ensureChannelsCreated()
    fun hasNotificationPermission(): Boolean
    suspend fun evaluateUsageThresholds(todayCount: Int, dailyLimit: Int, localDate: String)
    suspend fun notifyDailySummaryIfEligible(todayCount: Int, dailyLimit: Int, localDate: String)
    suspend fun onAccessibilityConnectionChanged(connected: Boolean)
}

@Singleton
class AndroidWellbeingNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: PreferencesRepository,
) : WellbeingNotificationManager {

    override fun ensureChannelsCreated() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Daily Limit Alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies when approaching or reaching your daily short-video limit."
        }

        val summaryChannel = NotificationChannel(
            CHANNEL_SUMMARY,
            "Daily Usage Summaries",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Daily short-video consumption summary."
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE_STATUS,
            "Tracking Status",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies if Accessibility tracking is disabled or restored."
        }

        manager.createNotificationChannels(
            listOf(alertsChannel, summaryChannel, serviceChannel)
        )
    }

    override fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    override suspend fun evaluateUsageThresholds(
        todayCount: Int,
        dailyLimit: Int,
        localDate: String,
    ) {
        if (dailyLimit <= 0 || todayCount <= 0) return
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.notificationsEnabled || !hasNotificationPermission()) return

        ensureChannelsCreated()

        if (todayCount >= dailyLimit) {
            if (prefs.lastLimitReachedNotificationDate != localDate) {
                postNotification(
                    id = ID_LIMIT_REACHED,
                    channelId = CHANNEL_ALERTS,
                    title = "Daily limit reached ($todayCount/$dailyLimit)",
                    body = "You have reached today's short-video limit. Consider taking a break.",
                )
                preferencesRepository.markLimitReachedNotified(localDate)
            }
        } else if (todayCount * 100 >= dailyLimit * APPROACHING_PERCENT) {
            if (prefs.lastApproachingNotificationDate != localDate) {
                val remaining = (dailyLimit - todayCount).coerceAtLeast(0)
                postNotification(
                    id = ID_LIMIT_APPROACHING,
                    channelId = CHANNEL_ALERTS,
                    title = "Approaching daily limit ($todayCount/$dailyLimit)",
                    body = "$remaining short videos remaining in today's goal.",
                )
                preferencesRepository.markApproachingNotified(localDate)
            }
        }
    }

    override suspend fun notifyDailySummaryIfEligible(
        todayCount: Int,
        dailyLimit: Int,
        localDate: String,
    ) {
        val prefs = preferencesRepository.preferences.first()
        if (!prefs.notificationsEnabled || !hasNotificationPermission()) return
        if (prefs.lastSummaryNotificationDate == localDate) return

        ensureChannelsCreated()
        postNotification(
            id = ID_DAILY_SUMMARY,
            channelId = CHANNEL_SUMMARY,
            title = "Today's ScrollSense summary",
            body = "$todayCount of $dailyLimit short videos watched today.",
        )
        preferencesRepository.markSummaryNotified(localDate)
    }

    override suspend fun onAccessibilityConnectionChanged(connected: Boolean) {
        val prefs = preferencesRepository.preferences.first()
        val previous = prefs.lastKnownServiceConnected
        preferencesRepository.setLastKnownServiceConnected(connected)

        if (previous == null || previous == connected) return
        if (!prefs.notificationsEnabled || !hasNotificationPermission()) return

        ensureChannelsCreated()
        if (!connected) {
            postNotification(
                id = ID_SERVICE_STATUS,
                channelId = CHANNEL_SERVICE_STATUS,
                title = "ScrollSense tracking disconnected",
                body = "Accessibility permission was turned off. Re-enable it to resume tracking.",
            )
        } else {
            postNotification(
                id = ID_SERVICE_STATUS,
                channelId = CHANNEL_SERVICE_STATUS,
                title = "ScrollSense tracking restored",
                body = "Accessibility service is connected again.",
            )
        }
    }

    private fun postNotification(
        id: Int,
        channelId: String,
        title: String,
        body: String,
    ) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; fail safely.
        }
    }

    companion object {
        const val CHANNEL_ALERTS = "scrollsense_alerts"
        const val CHANNEL_SUMMARY = "scrollsense_summary"
        const val CHANNEL_SERVICE_STATUS = "scrollsense_service_status"

        const val ID_LIMIT_APPROACHING = 1001
        const val ID_LIMIT_REACHED = 1002
        const val ID_DAILY_SUMMARY = 1003
        const val ID_SERVICE_STATUS = 1004

        const val APPROACHING_PERCENT = 80
    }
}
