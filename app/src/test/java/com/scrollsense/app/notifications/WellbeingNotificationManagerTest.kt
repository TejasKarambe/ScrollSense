package com.scrollsense.app.notifications

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WellbeingNotificationManagerTest {

    private lateinit var app: Application
    private lateinit var notificationManager: NotificationManager

    private class FakePrefsRepo : PreferencesRepository {
        val state = MutableStateFlow(UserPreferences(notificationsEnabled = true))
        override val preferences: Flow<UserPreferences> = state
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean) {}
        override suspend fun setDailyLimit(limit: Int) {}
        override suspend fun setAcceptedDisclosureVersion(version: Int) {}
        override suspend fun setThemeMode(themeMode: ThemeMode) {}
        override suspend fun setFloatingCounterEnabled(enabled: Boolean) {}
        override suspend fun setNotificationsEnabled(enabled: Boolean) {
            state.update { it.copy(notificationsEnabled = enabled) }
        }
        override suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {}
        override suspend fun markApproachingNotified(localDate: String) {
            state.update { it.copy(lastApproachingNotificationDate = localDate) }
        }
        override suspend fun markLimitReachedNotified(localDate: String) {
            state.update { it.copy(lastLimitReachedNotificationDate = localDate) }
        }
        override suspend fun markSummaryNotified(localDate: String) {
            state.update { it.copy(lastSummaryNotificationDate = localDate) }
        }
        override suspend fun setLastKnownServiceConnected(connected: Boolean) {
            state.update { it.copy(lastKnownServiceConnected = connected) }
        }
    }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    @Test
    fun `skips notifications when permission denied and avoids duplicates when granted`() = runTest {
        val prefs = FakePrefsRepo()
        val manager = AndroidWellbeingNotificationManager(app, prefs)

        // Denied initially on API 35
        manager.evaluateUsageThresholds(todayCount = 85, dailyLimit = 100, localDate = "2026-12-17")
        assertEquals(0, shadowOf(notificationManager).allNotifications.size)

        // Grant permission
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        manager.evaluateUsageThresholds(todayCount = 85, dailyLimit = 100, localDate = "2026-12-17")
        assertEquals(1, shadowOf(notificationManager).allNotifications.size)

        // Second call same day does not repeat approaching alert
        manager.evaluateUsageThresholds(todayCount = 90, dailyLimit = 100, localDate = "2026-12-17")
        assertEquals(1, shadowOf(notificationManager).allNotifications.size)

        // Limit reached posts once
        manager.evaluateUsageThresholds(todayCount = 100, dailyLimit = 100, localDate = "2026-12-17")
        assertEquals(2, shadowOf(notificationManager).allNotifications.size)

        // Service disconnect & restore notifications
        manager.onAccessibilityConnectionChanged(connected = true)
        manager.onAccessibilityConnectionChanged(connected = false)
        assertTrue(shadowOf(notificationManager).allNotifications.any {
            it.extras.getString("android.title")?.contains("disconnected") == true
        })
        manager.onAccessibilityConnectionChanged(connected = true)
        assertTrue(shadowOf(notificationManager).allNotifications.any {
            it.extras.getString("android.title")?.contains("restored") == true
        })
    }
}
