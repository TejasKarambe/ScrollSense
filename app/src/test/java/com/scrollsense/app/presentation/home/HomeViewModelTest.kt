package com.scrollsense.app.presentation.home

import com.scrollsense.app.core.system.SystemInfoProvider
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.AppSystemInfo
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.repository.DatabaseStatusRepository
import com.scrollsense.app.domain.usecase.LoadDevelopmentStatusUseCase
import com.scrollsense.app.notifications.NotificationStatusChecker
import com.scrollsense.app.overlay.OverlayPermissionChecker
import com.scrollsense.app.tracking.AccessibilityStatusChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

    @Test
    fun `emits Ready state after loading system status`() = runTest(testDispatcher) {
        val viewModel = createViewModel(shouldThrow = false)
        assertTrue(viewModel.uiState.value is HomeUiState.Loading)

        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state is HomeUiState.Ready)
    }

    @Test
    fun `emits Error state when status loading fails`() = runTest(testDispatcher) {
        val viewModel = createViewModel(shouldThrow = true)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is HomeUiState.Error)
        assertEquals("Simulated failure", (state as HomeUiState.Error).message)
    }

    private fun createViewModel(shouldThrow: Boolean): HomeViewModel {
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
        return HomeViewModel(useCase)
    }
}
