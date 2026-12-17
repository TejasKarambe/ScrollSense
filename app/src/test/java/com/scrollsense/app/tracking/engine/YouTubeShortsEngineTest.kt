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
import com.scrollsense.app.tracking.adapters.YouTubeDetectionAdapter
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
class YouTubeShortsEngineTest {

    private class FakeUsageRepo : UsageRepository {
        val count = MutableStateFlow(0)
        var recordedPackages = mutableListOf<String>()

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
    fun `counts each short once handles preloaded neighbors comments and reverse swipes`() = runBlocking {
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
            adapters = setOf(YouTubeDetectionAdapter()),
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

        val selected = setOf(SupportedPlatform.YOUTUBE)
        val contentChangedEvent = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED).apply {
            packageName = SupportedPlatform.YOUTUBE.packageName
            className = "android.view.ViewGroup"
        }

        // First Short (#128-style burst)
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorA",
                title = "Short One",
                commentLabel = "View 2,199 comments",
                liked = false,
            )
        }
        assertEquals(SupportedPlatform.YOUTUBE, trackingStateManager.state.value.activeTargetPlatform)

        // Repeated burst + comment count ticking + like toggle + preloaded sibling Short in RecyclerView -> still 1 count!
        nowMillis += 1_000L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorA",
                title = "Short One",
                commentLabel = "View 2,200 comments",
                liked = true,
                includePreloadedNext = true,
            )
        }
        delay(100L)
        assertEquals(1, usageRepo.recordedPackages.size)

        // Open comments sheet (EditText + comments RecyclerView) -> overlay hides immediately & stays hidden on bursts
        nowMillis += 1_000L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorA",
                title = "Short One",
                commentLabel = "View 2,200 comments",
                liked = true,
                commentsSheetOpen = true,
            )
        }
        assertNull(trackingStateManager.state.value.activeTargetPlatform)
        nowMillis += 1_000L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorA",
                title = "Short One",
                commentLabel = "View 2,200 comments",
                liked = true,
                commentsSheetOpen = true,
            )
        }
        assertNull(trackingStateManager.state.value.activeTargetPlatform)
        delay(100L)
        assertEquals(1, usageRepo.recordedPackages.size)

        // Close comments back to Short One -> bubble returns, Short One is NOT recounted
        nowMillis += 1_000L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorA",
                title = "Short One",
                commentLabel = "View 2,200 comments",
                liked = true,
            )
        }
        assertEquals(SupportedPlatform.YOUTUBE, trackingStateManager.state.value.activeTargetPlatform)
        delay(100L)
        assertEquals(1, usageRepo.recordedPackages.size)

        // Swipe to 2nd Short -> 2 counts
        nowMillis += 1_200L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorB",
                title = "Short Two",
                commentLabel = "View 50 comments",
                liked = false,
            )
        }
        delay(100L)
        assertEquals(2, usageRepo.recordedPackages.size)

        // Reverse swipe back to already-watched Short One -> must NOT double-count
        nowMillis += 1_200L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            buildShortsRoot(
                channel = "@creatorA",
                title = "Short One",
                commentLabel = "View 2,200 comments",
                liked = true,
            )
        }
        delay(100L)
        assertEquals(2, usageRepo.recordedPackages.size)

        // Navigate to YouTube Home feed (no reel_recycler / reel_player_page_container) -> hides after grace window
        nowMillis += 1_200L
        engine.onAccessibilityEvent(contentChangedEvent, selected) {
            AccessibilityNodeInfo.obtain().apply {
                className = "android.widget.FrameLayout"
                viewIdResourceName = "com.google.android.youtube:id/browse_fragment_layout_coordinator_layout"
            }
        }
        delay(1_350L)
        assertEquals(2, usageRepo.recordedPackages.size)
        assertNull(trackingStateManager.state.value.activeTargetPlatform)
    }

    private fun buildShortsRoot(
        channel: String,
        title: String,
        commentLabel: String,
        liked: Boolean,
        includePreloadedNext: Boolean = false,
        commentsSheetOpen: Boolean = false,
    ): AccessibilityNodeInfo {
        val root = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
        }
        val recycler = AccessibilityNodeInfo.obtain().apply {
            className = "android.support.v7.widget.RecyclerView"
            viewIdResourceName = "com.google.android.youtube:id/reel_recycler"
            isScrollable = true
        }
        val activePage = buildPageContainer(
            channel = channel,
            title = title,
            commentLabel = commentLabel,
            liked = liked,
            visible = true,
            bounds = Rect(0, 0, 1080, 2200),
        )
        shadowOf(recycler).addChild(activePage)

        if (includePreloadedNext) {
            val preloaded = buildPageContainer(
                channel = "@nextCreator",
                title = "Preloaded Next Short",
                commentLabel = "View 10 comments",
                liked = false,
                visible = false,
                bounds = Rect(0, 2200, 1080, 4400),
            )
            shadowOf(recycler).addChild(preloaded)
        }

        val timeBar = AccessibilityNodeInfo.obtain().apply {
            className = "android.view.ViewGroup"
            viewIdResourceName = "com.google.android.youtube:id/reel_time_bar"
        }

        shadowOf(root).addChild(recycler)
        shadowOf(root).addChild(timeBar)

        if (commentsSheetOpen) {
            val commentsRecycler = AccessibilityNodeInfo.obtain().apply {
                className = "android.support.v7.widget.RecyclerView"
                isScrollable = true
            }
            val commentInput = AccessibilityNodeInfo.obtain().apply {
                className = "android.widget.EditText"
                contentDescription = "Add a comment..."
            }
            shadowOf(root).addChild(commentsRecycler)
            shadowOf(root).addChild(commentInput)
        }

        return root
    }

    private fun buildPageContainer(
        channel: String,
        title: String,
        commentLabel: String,
        liked: Boolean,
        visible: Boolean,
        bounds: Rect,
    ): AccessibilityNodeInfo {
        val pageContainer = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.FrameLayout"
            viewIdResourceName = "com.google.android.youtube:id/reel_player_page_container"
            isVisibleToUser = visible
            @Suppress("DEPRECATION")
            setBoundsInScreen(bounds)
        }
        val group = AccessibilityNodeInfo.obtain().apply {
            className = "android.view.ViewGroup"
        }
        val channelBtn = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.Button"
            contentDescription = "Go to channel $channel"
        }
        val titleView = AccessibilityNodeInfo.obtain().apply {
            className = "android.view.View"
            contentDescription = title
        }
        val commentBtn = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.Button"
            contentDescription = commentLabel
        }
        val likeBtn = AccessibilityNodeInfo.obtain().apply {
            className = "android.widget.RadioButton"
            contentDescription = if (liked) "unlike" else "like this video"
        }
        shadowOf(group).addChild(channelBtn)
        shadowOf(group).addChild(titleView)
        shadowOf(group).addChild(commentBtn)
        shadowOf(group).addChild(likeBtn)
        shadowOf(pageContainer).addChild(group)
        return pageContainer
    }
}
