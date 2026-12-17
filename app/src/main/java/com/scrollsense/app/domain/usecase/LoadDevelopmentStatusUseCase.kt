package com.scrollsense.app.domain.usecase

import com.scrollsense.app.core.system.SystemInfoProvider
import com.scrollsense.app.domain.model.DevelopmentStatusSummary
import com.scrollsense.app.domain.repository.DatabaseStatusRepository
import com.scrollsense.app.notifications.NotificationStatusChecker
import com.scrollsense.app.overlay.OverlayPermissionChecker
import com.scrollsense.app.tracking.AccessibilityStatusChecker
import javax.inject.Inject

class LoadDevelopmentStatusUseCase @Inject constructor(
    private val systemInfoProvider: SystemInfoProvider,
    private val accessibilityStatusChecker: AccessibilityStatusChecker,
    private val databaseStatusRepository: DatabaseStatusRepository,
    private val overlayPermissionChecker: OverlayPermissionChecker,
    private val notificationStatusChecker: NotificationStatusChecker,
) {
    suspend operator fun invoke(): DevelopmentStatusSummary {
        return DevelopmentStatusSummary(
            systemInfo = systemInfoProvider.getSystemInfo(),
            accessibilityStatus = accessibilityStatusChecker.checkStatus(),
            databaseStatus = databaseStatusRepository.initializeAndVerify(),
            overlayPermissionGranted = overlayPermissionChecker.canDrawOverlays(),
            notificationsEnabled = notificationStatusChecker.areNotificationsEnabled(),
        )
    }
}
