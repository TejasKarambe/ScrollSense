package com.scrollsense.app.presentation.home

import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.UnlockOutcome
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.BrainState
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.repository.VideoCountRecord
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import com.scrollsense.app.tracking.engine.TrackingStateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeUsageRepository : UsageRepository {
        val dailyTotal = MutableStateFlow(0)
        val byPlatform = MutableStateFlow<Map<SupportedPlatform, Int>>(emptyMap())
        val duration = MutableStateFlow(0L)

        override suspend fun recordTransition(
            packageName: String,
            localDate: String,
            timestampMillis: Long,
            activeSessionId: Long?,
        ) = 1L

        override suspend fun closeSession(sessionId: Long, endTimeMillis: Long) {}
        override fun observeDailyTotal(localDate: String): Flow<Int> = dailyTotal
        override fun observeDailyCountsByPlatform(localDate: String): Flow<Map<SupportedPlatform, Int>> = byPlatform
        override fun observePackageTotalsBetween(startDate: LocalDate, endDate: LocalDate) = byPlatform
        override fun observeDailyTotalsBetween(startDate: LocalDate, endDate: LocalDate) =
            MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
        override fun observeEventsForDate(localDate: LocalDate) =
            MutableStateFlow<List<VideoCountRecord>>(emptyList())
        override fun observeAllDailyTotals() = MutableStateFlow<Map<LocalDate, Int>>(emptyMap())
        override fun observeTrackedDates() = MutableStateFlow<Set<LocalDate>>(emptySet())
        override fun observeMeasuredSessionDurationMillis(localDate: LocalDate): Flow<Long> = duration
        override suspend fun exportLocalUsageJson() = "{}"
    }

    private class FakePermissionManager : PermissionManager {
        val state = MutableStateFlow(false)
        override val isAccessibilityEnabledFlow: StateFlow<Boolean> = state
        override fun isAccessibilityEnabled(): Boolean = state.value
        override fun openAccessibilitySettings(): Boolean = true
        override fun disableAccessibilityService(): Boolean {
            state.value = false
            return true
        }
        override fun refreshPermissionStatus() {}
    }

    private class FakePreferencesRepository : PreferencesRepository {
        val state = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = state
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

    @Test
    fun `updates brain state counts and tracking banner status reactively`() = runTest(testDispatcher) {
        val usageRepo = FakeUsageRepository()
        val permissionManager = FakePermissionManager()
        val trackingStateManager = TrackingStateManager().apply {
            updateSupportStatuses(
                mapOf(
                    SupportedPlatform.INSTAGRAM to PlatformSupportStatus.Supported,
                    SupportedPlatform.YOUTUBE to PlatformSupportStatus.Unsupported("Pending"),
                )
            )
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
        val viewModel = HomeViewModel(
            usageRepository = usageRepo,
            preferencesRepository = FakePreferencesRepository(),
            permissionManager = permissionManager,
            trackingStateManager = trackingStateManager,
            blockingManager = fakeBlocking,
            dateProvider = object : DateProvider {
                override fun currentLocalDate() = LocalDate.of(2026, 12, 17)
                override fun currentTimeMillis() = 1_000L
                override fun currentZoneId() = ZoneOffset.UTC
            },
        )
        val collectJob = launch { viewModel.uiState.collect() }

        advanceUntilIdle()
        assertEquals(TrackingBannerStatus.DISCONNECTED, viewModel.uiState.value.trackingStatus)
        assertEquals(BrainState.HEALTHY, viewModel.uiState.value.brainState)

        permissionManager.state.value = true
        usageRepo.dailyTotal.value = 125
        usageRepo.duration.value = 90_000L
        advanceUntilIdle()

        assertEquals(TrackingBannerStatus.CONNECTED, viewModel.uiState.value.trackingStatus)
        assertEquals(BrainState.CRACKING, viewModel.uiState.value.brainState)
        assertEquals(125, viewModel.uiState.value.todayCount)
        assertEquals(90_000L, viewModel.uiState.value.measuredSessionDurationMillis)

        collectJob.cancel()
    }
}
