package com.scrollsense.app.presentation.home

import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.core.system.SystemInfoProvider
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.AppSystemInfo
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.DatabaseStatusRepository
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.usecase.LoadDevelopmentStatusUseCase
import com.scrollsense.app.notifications.NotificationStatusChecker
import com.scrollsense.app.overlay.OverlayPermissionChecker
import com.scrollsense.app.tracking.AccessibilityStatusChecker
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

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

    private class FakePermissionManager : PermissionManager {
        val state = MutableStateFlow(false)
        override val isAccessibilityEnabledFlow: StateFlow<Boolean> = state
        override fun isAccessibilityEnabled(): Boolean = state.value
        override fun openAccessibilitySettings(): Boolean = true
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
    }

    @Test
    fun `reflects live accessibility permission changes including later disable`() = runTest(testDispatcher) {
        val permissionManager = FakePermissionManager()
        val viewModel = createViewModel(permissionManager, shouldThrow = false)
        val collectJob = launch { viewModel.uiState.collect() }

        advanceUntilIdle()
        val initial = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(AccessibilityServiceStatus.NotEnabled, initial.summary.accessibilityStatus)

        permissionManager.state.value = true
        advanceUntilIdle()
        val granted = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(AccessibilityServiceStatus.Enabled, granted.summary.accessibilityStatus)

        permissionManager.state.value = false
        advanceUntilIdle()
        val disabledAgain = viewModel.uiState.value as HomeUiState.Ready
        assertEquals(AccessibilityServiceStatus.NotEnabled, disabledAgain.summary.accessibilityStatus)

        collectJob.cancel()
    }

    @Test
    fun `emits Error state when status loading fails`() = runTest(testDispatcher) {
        val permissionManager = FakePermissionManager()
        val viewModel = createViewModel(permissionManager, shouldThrow = true)
        val collectJob = launch { viewModel.uiState.collect() }

        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state is HomeUiState.Error)
        assertEquals("Simulated failure", (state as HomeUiState.Error).message)

        collectJob.cancel()
    }

    private fun createViewModel(
        permissionManager: FakePermissionManager,
        shouldThrow: Boolean,
    ): HomeViewModel {
        val useCase = LoadDevelopmentStatusUseCase(
            systemInfoProvider = object : SystemInfoProvider {
                override fun getSystemInfo() = AppSystemInfo("0.1.0", 1, "15", 35, "Test")
            },
            accessibilityStatusChecker = object : AccessibilityStatusChecker {
                override fun checkStatus() = AccessibilityServiceStatus.NotEnabled
            },
            databaseStatusRepository = object : DatabaseStatusRepository {
                override suspend fun initializeAndVerify(): DatabaseInitStatus {
                    if (shouldThrow) error("Simulated failure")
                    return DatabaseInitStatus.Initialized(1, "scrollsense.db")
                }
            },
            overlayPermissionChecker = object : OverlayPermissionChecker {
                override fun canDrawOverlays() = false
            },
            notificationStatusChecker = object : NotificationStatusChecker {
                override fun areNotificationsEnabled() = true
            },
        )
        return HomeViewModel(
            loadDevelopmentStatus = useCase,
            permissionManager = permissionManager,
            preferencesRepository = FakePreferencesRepository(),
        )
    }
}
