package com.scrollsense.app.domain.usecase

import com.scrollsense.app.core.system.SystemInfoProvider
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.AppSystemInfo
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.repository.DatabaseStatusRepository
import com.scrollsense.app.notifications.NotificationStatusChecker
import com.scrollsense.app.overlay.OverlayPermissionChecker
import com.scrollsense.app.tracking.AccessibilityStatusChecker
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadDevelopmentStatusUseCaseTest {

    @Test
    fun `aggregates real system and repository status checks`() = runTest {
        val expectedSystemInfo = AppSystemInfo(
            appVersionName = "0.1.0",
            appVersionCode = 1,
            androidRelease = "15",
            apiLevel = 35,
            deviceModel = "Test Device",
        )
        val useCase = LoadDevelopmentStatusUseCase(
            systemInfoProvider = object : SystemInfoProvider {
                override fun getSystemInfo() = expectedSystemInfo
            },
            accessibilityStatusChecker = object : AccessibilityStatusChecker {
                override fun checkStatus() = AccessibilityServiceStatus.NotEnabled
            },
            databaseStatusRepository = object : DatabaseStatusRepository {
                override suspend fun initializeAndVerify() = DatabaseInitStatus.Initialized(1, "scrollsense.db")
            },
            overlayPermissionChecker = object : OverlayPermissionChecker {
                override fun canDrawOverlays() = false
            },
            notificationStatusChecker = object : NotificationStatusChecker {
                override fun areNotificationsEnabled() = true
            },
        )

        val result = useCase()

        assertEquals(expectedSystemInfo, result.systemInfo)
        assertEquals(AccessibilityServiceStatus.NotEnabled, result.accessibilityStatus)
        assertEquals(DatabaseInitStatus.Initialized(1, "scrollsense.db"), result.databaseStatus)
        assertFalse(result.overlayPermissionGranted)
        assertTrue(result.notificationsEnabled)
    }
}
