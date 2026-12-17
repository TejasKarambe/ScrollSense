package com.scrollsense.app.tracking.engine

import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.notifications.WellbeingNotificationManager
import kotlinx.coroutines.flow.first
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CountManager @Inject constructor(
    private val usageRepository: UsageRepository,
    private val preferencesRepository: PreferencesRepository,
    private val trackingStateManager: TrackingStateManager,
    private val notificationManager: WellbeingNotificationManager,
    private val blockingManager: BlockingManager,
    private val dateProvider: DateProvider,
) {

    suspend fun recordConfirmedTransition(
        platform: SupportedPlatform,
        timestampMillis: Long,
    ) {
        val zone = dateProvider.currentZoneId()
        val localDate = Instant.ofEpochMilli(timestampMillis).atZone(zone).toLocalDate().toString()
        val currentSessionId = trackingStateManager.state.value.currentSessionId

        val updatedSessionId = usageRepository.recordTransition(
            packageName = platform.packageName,
            localDate = localDate,
            timestampMillis = timestampMillis,
            activeSessionId = currentSessionId,
        )

        trackingStateManager.setCurrentSession(
            sessionId = updatedSessionId,
            transitionTimestampMillis = timestampMillis,
        )

        val todayTotal = usageRepository.observeDailyTotal(localDate).first()
        val dailyLimit = preferencesRepository.preferences.first().dailyLimit
        notificationManager.evaluateUsageThresholds(
            todayCount = todayTotal,
            dailyLimit = dailyLimit,
            localDate = localDate,
        )
        blockingManager.onTransitionCounted(
            todayCount = todayTotal,
            dailyLimit = dailyLimit,
            localDate = localDate,
            transitionTimestampMillis = timestampMillis,
        )
    }

    suspend fun closeActiveSession(timestampMillis: Long) {
        val activeSessionId = trackingStateManager.state.value.currentSessionId
        if (activeSessionId != null) {
            usageRepository.closeSession(activeSessionId, timestampMillis)
        }
        trackingStateManager.clearSession()
    }
}
