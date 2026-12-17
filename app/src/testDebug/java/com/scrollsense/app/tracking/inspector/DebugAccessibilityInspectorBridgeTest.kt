package com.scrollsense.app.tracking.inspector

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.UnlockOutcome
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.repository.VideoCountRecord
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.notifications.WellbeingNotificationManager
import com.scrollsense.app.overlay.FloatingCounterOverlayManager
import com.scrollsense.app.overlay.RestrictionOverlayManager
import com.scrollsense.app.tracking.ScrollSenseAccessibilityService
import com.scrollsense.app.tracking.adapters.InstagramDetectionAdapter
import com.scrollsense.app.tracking.engine.AccessibilityEventProcessor
import com.scrollsense.app.tracking.engine.CountManager
import com.scrollsense.app.tracking.engine.ShortVideoDetectionEngine
import com.scrollsense.app.tracking.engine.TrackingStateManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DebugAccessibilityInspectorBridgeTest {

    @Test
    fun `records events chronologically clears buffer and scrubs developer text when disabled`() {
        val bridge = DebugAccessibilityInspectorBridge()
        bridge.setDeveloperTextModeEnabled(true)

        val event1 = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = "com.instagram.android"
            className = "com.instagram.mainactivity.InstagramMainActivity"
            eventTime = 1_000L
        }
        val root1 = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
            text = "Temporary text"
        }
        bridge.onAccessibilityEvent(event1) { root1 }

        val event2 = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = "com.instagram.android"
            className = "androidx.recyclerview.widget.RecyclerView"
            fromIndex = 0
            toIndex = 1
            itemCount = 10
            eventTime = 2_000L
        }
        bridge.onAccessibilityEvent(event2) { null }

        val captured = bridge.events.value
        assertEquals(2, captured.size)
        assertEquals(1L, captured[0].sequenceNumber)
        assertEquals(2L, captured[1].sequenceNumber)
        assertTrue(captured[0].rootAvailable)
        assertEquals("Temporary text", captured[0].rootNode?.developerText)
        assertEquals(1, captured[1].toIndex)

        // Turning off developer text scrubs buffered raw text immediately
        bridge.setDeveloperTextModeEnabled(false)
        assertNull(bridge.events.value[0].rootNode?.developerText)

        bridge.clearEvents()
        assertTrue(bridge.events.value.isEmpty())
    }

    @Test
    fun `service forwards supported target package events to inspector bridge`() {
        val service = Robolectric.buildService(ScrollSenseAccessibilityService::class.java).get()
        val bridge = DebugAccessibilityInspectorBridge()
        service.inspectorBridge = bridge
        val fakePrefs = object : PreferencesRepository {
            override val preferences: Flow<UserPreferences> = MutableStateFlow(UserPreferences())
            override suspend fun setOnboardingCompleted(completed: Boolean) {}
            override suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean) {}
            override suspend fun setDailyLimit(limit: Int) {}
            override suspend fun setAcceptedDisclosureVersion(version: Int) {}
            override suspend fun setThemeMode(themeMode: ThemeMode) {}
            override suspend fun setFloatingCounterEnabled(enabled: Boolean) {}
            override suspend fun setNotificationsEnabled(enabled: Boolean) {}
            override suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {}
            override suspend fun markApproachingNotified(localDate: String) {}
            override suspend fun markLimitReachedNotified(localDate: String) {}
            override suspend fun markSummaryNotified(localDate: String) {}
            override suspend fun setLastKnownServiceConnected(connected: Boolean) {}
        }
        val fakeUsage = object : UsageRepository {
            override suspend fun recordTransition(
                packageName: String,
                localDate: String,
                timestampMillis: Long,
                activeSessionId: Long?,
            ) = 1L
            override suspend fun closeSession(sessionId: Long, endTimeMillis: Long) {}
            override fun observeDailyTotal(localDate: String) = MutableStateFlow(0)
            override fun observeDailyCountsByPlatform(localDate: String) =
                MutableStateFlow<Map<SupportedPlatform, Int>>(emptyMap())
            override fun observePackageTotalsBetween(startDate: LocalDate, endDate: LocalDate) =
                MutableStateFlow<Map<SupportedPlatform, Int>>(emptyMap())
            override fun observeDailyTotalsBetween(startDate: LocalDate, endDate: LocalDate) =
                MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
            override fun observeEventsForDate(localDate: LocalDate) =
                MutableStateFlow<List<VideoCountRecord>>(emptyList())
            override fun observeAllDailyTotals() = MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
            override fun observeTrackedDates() = MutableStateFlow<Set<LocalDate>>(emptySet())
            override fun observeMeasuredSessionDurationMillis(localDate: LocalDate) = MutableStateFlow(0L)
            override suspend fun exportLocalUsageJson() = "{}"
        }
        val fakeNotifs = object : WellbeingNotificationManager {
            override fun ensureChannelsCreated() {}
            override fun hasNotificationPermission() = false
            override suspend fun evaluateUsageThresholds(todayCount: Int, dailyLimit: Int, localDate: String) {}
            override suspend fun notifyDailySummaryIfEligible(todayCount: Int, dailyLimit: Int, localDate: String) {}
            override suspend fun onAccessibilityConnectionChanged(connected: Boolean) {}
        }
        val dateProvider = object : DateProvider {
            override fun currentLocalDate() = LocalDate.of(2026, 12, 17)
            override fun currentTimeMillis() = 1_000L
            override fun currentZoneId() = ZoneOffset.UTC
        }
        val fakeBlocking = object : BlockingManager {
            override val evaluationState = MutableStateFlow(BlockingEvaluationState())
            override suspend fun setRestrictionEnabled(enabled: Boolean) {}
            override suspend fun setRestrictedPlatform(platform: SupportedPlatform, restricted: Boolean) {}
            override suspend fun setUnlockMode(mode: UnlockMode) {}
            override suspend fun setCooldownMinutes(minutes: Int) {}
            override suspend fun onTransitionCounted(
                todayCount: Int,
                dailyLimit: Int,
                localDate: String,
                transitionTimestampMillis: Long,
            ) = false
            override suspend fun startStrictMode(durationMinutes: Int) {}
            override suspend fun grantTemporaryUnlock5Min() = UnlockOutcome.Granted
            override suspend fun performManualUnlock() = UnlockOutcome.Granted
            override suspend fun syncLimitAndDateState() {}
        }
        val trackingStateManager = TrackingStateManager()
        service.preferencesRepository = fakePrefs
        service.permissionManager = object : PermissionManager {
            override val isAccessibilityEnabledFlow: StateFlow<Boolean> = MutableStateFlow(true)
            override fun isAccessibilityEnabled() = true
            override fun openAccessibilitySettings() = true
            override fun disableAccessibilityService() = true
            override fun refreshPermissionStatus() {}
        }
        service.trackingStateManager = trackingStateManager
        service.notificationManager = fakeNotifs
        service.blockingManager = fakeBlocking
        service.overlayManager = FloatingCounterOverlayManager(
            trackingStateManager = trackingStateManager,
            preferencesRepository = fakePrefs,
            usageRepository = fakeUsage,
            blockingManager = fakeBlocking,
            dateProvider = dateProvider,
        )
        service.restrictionOverlayManager = RestrictionOverlayManager(
            trackingStateManager = trackingStateManager,
            blockingManager = fakeBlocking,
        )
        service.detectionEngine = ShortVideoDetectionEngine(
            eventProcessor = AccessibilityEventProcessor(),
            adapters = setOf(InstagramDetectionAdapter()),
            countManager = CountManager(
                usageRepository = fakeUsage,
                preferencesRepository = fakePrefs,
                trackingStateManager = trackingStateManager,
                notificationManager = fakeNotifs,
                blockingManager = fakeBlocking,
                dateProvider = dateProvider,
            ),
            trackingStateManager = trackingStateManager,
            dateProvider = dateProvider,
        )

        // Ignored non-supported package
        val settingsEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply {
            packageName = "com.android.settings"
        }
        service.onAccessibilityEvent(settingsEvent)
        assertTrue(bridge.events.value.isEmpty())

        // Ignored event type for Instagram
        val clickEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_CLICKED).apply {
            packageName = SupportedPlatform.INSTAGRAM.packageName
        }
        service.onAccessibilityEvent(clickEvent)
        assertTrue(bridge.events.value.isEmpty())

        // Accepted YouTube scroll event
        val youtubeScroll = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = SupportedPlatform.YOUTUBE.packageName
            className = "androidx.viewpager2.widget.ViewPager2"
            fromIndex = 0
            toIndex = 1
            itemCount = 10
        }
        service.onAccessibilityEvent(youtubeScroll)
        assertEquals(1, bridge.events.value.size)

        // Accepted Instagram scroll event
        val instaScroll = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = SupportedPlatform.INSTAGRAM.packageName
            className = "androidx.viewpager2.widget.ViewPager2"
            fromIndex = 1
            toIndex = 2
            itemCount = 20
        }
        service.onAccessibilityEvent(instaScroll)
        assertEquals(2, bridge.events.value.size)
        assertEquals("TYPE_VIEW_SCROLLED", bridge.events.value[1].eventTypeName)
    }
}
