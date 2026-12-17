package com.scrollsense.app.tracking.engine

import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.UnlockOutcome
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.repository.VideoCountRecord
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.notifications.WellbeingNotificationManager
import com.scrollsense.app.tracking.adapters.SnapchatDetectionAdapter
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SnapchatSpotlightEngineTest {

    private class FakeUsageRepo : UsageRepository {
        val recordedPackages = mutableListOf<String>()
        val count = MutableStateFlow(0)

        override suspend fun recordTransition(
            packageName: String,
            localDate: String,
            timestampMillis: Long,
            activeSessionId: Long?,
        ): Long {
            recordedPackages.add(packageName)
            count.value = recordedPackages.size
            return 1L
        }

        override suspend fun closeSession(sessionId: Long, endTimeMillis: Long) {}
        override fun observeDailyTotal(localDate: String) = count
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

    @Test
    fun `counts spotlight transitions once ignores metric changes chat and stories`() = runBlocking {
        var nowMillis = 10_000L
        val usageRepo = FakeUsageRepo()
        val trackingStateManager = TrackingStateManager()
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
        val fakeNotifs = object : WellbeingNotificationManager {
            override fun ensureChannelsCreated() {}
            override fun hasNotificationPermission() = false
            override suspend fun evaluateUsageThresholds(todayCount: Int, dailyLimit: Int, localDate: String) {}
            override suspend fun notifyDailySummaryIfEligible(todayCount: Int, dailyLimit: Int, localDate: String) {}
            override suspend fun onAccessibilityConnectionChanged(connected: Boolean) {}
        }
        val dateProvider = object : DateProvider {
            override fun currentLocalDate() = LocalDate.of(2026, 12, 17)
            override fun currentTimeMillis() = nowMillis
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

        val engine = ShortVideoDetectionEngine(
            eventProcessor = AccessibilityEventProcessor(),
            adapters = setOf(SnapchatDetectionAdapter()),
            countManager = CountManager(
                usageRepository = usageRepo,
                preferencesRepository = fakePrefs,
                trackingStateManager = trackingStateManager,
                notificationManager = fakeNotifs,
                blockingManager = fakeBlocking,
                dateProvider = dateProvider,
            ),
            trackingStateManager = trackingStateManager,
            dateProvider = dateProvider,
        )

        val selected = setOf(SupportedPlatform.SNAPCHAT)
        val event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
            packageName = SupportedPlatform.SNAPCHAT.packageName
            className = "android.widget.FrameLayout"
        }

        // First Spotlight snap
        engine.onAccessibilityEvent(event, selected) {
            buildSpotlightRoot(creator = "CreatorA", caption = "First Spotlight", likesCount = "12K")
        }
        assertEquals(SupportedPlatform.SNAPCHAT, trackingStateManager.state.value.activeTargetPlatform)

        // Like/comment counts change after favorite delimiter -> still 1 count
        nowMillis += 1_000L
        engine.onAccessibilityEvent(event, selected) {
            buildSpotlightRoot(creator = "CreatorA", caption = "First Spotlight", likesCount = "12.1K")
        }
        delay(100L)
        assertEquals(1, usageRepo.recordedPackages.size)

        // Swipe to 2nd Spotlight snap -> 2 counts
        nowMillis += 1_000L
        engine.onAccessibilityEvent(event, selected) {
            buildSpotlightRoot(creator = "CreatorB", caption = "Second Spotlight", likesCount = "500")
        }
        delay(100L)
        assertEquals(2, usageRepo.recordedPackages.size)

        // Reverse swipe back to 1st Spotlight snap -> must NOT double-count
        nowMillis += 1_000L
        engine.onAccessibilityEvent(event, selected) {
            buildSpotlightRoot(creator = "CreatorA", caption = "First Spotlight", likesCount = "12.1K")
        }
        delay(100L)
        assertEquals(2, usageRepo.recordedPackages.size)

        // Chat / comment input open -> excluded immediately, bubble hides
        nowMillis += 1_000L
        engine.onAccessibilityEvent(event, selected) {
            buildSpotlightRoot(
                creator = "CreatorA",
                caption = "First Spotlight",
                likesCount = "12.1K",
                hasChatInput = true,
            )
        }
        assertNull(trackingStateManager.state.value.activeTargetPlatform)
        delay(100L)
        assertEquals(2, usageRepo.recordedPackages.size)
    }

    private fun buildSpotlightRoot(
        creator: String,
        caption: String,
        likesCount: String,
        hasChatInput: Boolean = false,
    ): AccessibilityNodeInfo {
        val root = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
        }
        val operaFrame = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
            viewIdResourceName = "com.snapchat.android:id/0_resource_name_obfuscated"
            contentDescription = "opera_content_index:"
            isVisibleToUser = true
            @Suppress("DEPRECATION")
            setBoundsInScreen(Rect(0, 0, 1080, 2100))
        }
        val inner = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
        }
        val creatorText = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.TextView"
            text = creator
        }
        val captionGroup = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.LinearLayout"
        }
        val captionText = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.TextView"
            text = caption
        }
        val favoriteGroup = AccessibilityNodeInfo.obtain().apply {
            className = "android.view.ViewGroup"
            viewIdResourceName = "com.snapchat.android:id/favorite"
        }
        val likesText = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.TextView"
            text = likesCount
        }
        val navBar = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
        }
        val spotlightTab = AccessibilityNodeInfo.obtain().apply {
            className = "android.view.ViewGroup"
            viewIdResourceName = "com.snapchat.android:id/ngs_spotlight_icon_container"
            contentDescription = "Spotlight"
        }

        shadowOf(captionGroup).addChild(captionText)
        shadowOf(favoriteGroup).addChild(likesText)
        shadowOf(inner).addChild(creatorText)
        shadowOf(inner).addChild(captionGroup)
        shadowOf(inner).addChild(favoriteGroup)
        shadowOf(operaFrame).addChild(inner)
        shadowOf(navBar).addChild(spotlightTab)
        shadowOf(root).addChild(operaFrame)
        shadowOf(root).addChild(navBar)

        if (hasChatInput) {
            shadowOf(root).addChild(
                AccessibilityNodeInfo.obtain().apply {
                    className = "android.widget.EditText"
                }
            )
        }

        return root
    }
}
