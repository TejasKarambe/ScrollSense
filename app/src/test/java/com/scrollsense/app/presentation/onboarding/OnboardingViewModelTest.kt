package com.scrollsense.app.presentation.onboarding

import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.core.system.InstalledAppsChecker
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakePreferencesRepository : PreferencesRepository {
        val state = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = state

        override suspend fun setOnboardingCompleted(completed: Boolean) {
            state.update { it.copy(onboardingCompleted = completed) }
        }

        override suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean) {
            state.update { current ->
                val updated = if (selected) {
                    current.selectedPlatforms + platform
                } else {
                    current.selectedPlatforms - platform
                }
                current.copy(selectedPlatforms = updated)
            }
        }

        override suspend fun setDailyLimit(limit: Int) {
            state.update { it.copy(dailyLimit = limit) }
        }

        override suspend fun setAcceptedDisclosureVersion(version: Int) {
            state.update { it.copy(acceptedDisclosureVersion = version) }
        }

        override suspend fun setThemeMode(themeMode: ThemeMode) {
            state.update { it.copy(themeMode = themeMode) }
        }

        override suspend fun setFloatingCounterEnabled(enabled: Boolean) {
            state.update { it.copy(floatingCounterEnabled = enabled) }
        }

        override suspend fun setNotificationsEnabled(enabled: Boolean) {
            state.update { it.copy(notificationsEnabled = enabled) }
        }

        override suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {}
        override suspend fun markApproachingNotified(localDate: String) {}
        override suspend fun markLimitReachedNotified(localDate: String) {}
        override suspend fun markSummaryNotified(localDate: String) {}
        override suspend fun setLastKnownServiceConnected(connected: Boolean) {}
    }

    private class FakePermissionManager : PermissionManager {
        val state = MutableStateFlow(false)
        var settingsOpenedCount = 0

        override val isAccessibilityEnabledFlow: StateFlow<Boolean> = state
        override fun isAccessibilityEnabled(): Boolean = state.value
        override fun openAccessibilitySettings(): Boolean {
            settingsOpenedCount++
            return true
        }
        override fun disableAccessibilityService(): Boolean {
            state.value = false
            return true
        }
        override fun refreshPermissionStatus() {}
    }

    private val fakeInstalledAppsChecker = object : InstalledAppsChecker {
        override fun getInstalledPlatforms() = setOf(
            SupportedPlatform.INSTAGRAM,
            SupportedPlatform.YOUTUBE,
        )
        override fun isPackageInstalled(packageName: String) =
            packageName == SupportedPlatform.INSTAGRAM.packageName ||
                packageName == SupportedPlatform.YOUTUBE.packageName
    }

    @Test
    fun `navigates steps persists apps daily limit and handles disclosure acceptance`() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository()
        val permissions = FakePermissionManager()
        val viewModel = OnboardingViewModel(prefs, fakeInstalledAppsChecker, permissions)
        val collectJob = launch { viewModel.uiState.collect() }

        advanceUntilIdle()
        assertEquals(OnboardingStep.WELCOME, viewModel.uiState.value.step)
        assertEquals(100, viewModel.uiState.value.dailyLimit)

        viewModel.onNextStep()
        advanceUntilIdle()
        assertEquals(OnboardingStep.APP_SELECTION, viewModel.uiState.value.step)
        assertTrue(viewModel.uiState.value.platformItems.first { it.platform == SupportedPlatform.INSTAGRAM }.isInstalled)
        assertFalse(viewModel.uiState.value.platformItems.first { it.platform == SupportedPlatform.FACEBOOK }.isInstalled)

        viewModel.onTogglePlatform(SupportedPlatform.SNAPCHAT, false)
        advanceUntilIdle()
        assertFalse(SupportedPlatform.SNAPCHAT in prefs.state.value.selectedPlatforms)

        viewModel.onNextStep()
        advanceUntilIdle()
        assertEquals(OnboardingStep.DAILY_GOAL, viewModel.uiState.value.step)
        viewModel.onAdjustDailyLimit(-20)
        advanceUntilIdle()
        assertEquals(80, viewModel.uiState.value.dailyLimit)

        viewModel.onNextStep()
        advanceUntilIdle()
        assertEquals(OnboardingStep.ACCESSIBILITY_DISCLOSURE, viewModel.uiState.value.step)

        // Cannot open settings before explicit affirmative acknowledgment
        viewModel.onAcceptDisclosureAndOpenSettings()
        advanceUntilIdle()
        assertEquals(0, permissions.settingsOpenedCount)
        assertEquals(0, prefs.state.value.acceptedDisclosureVersion)

        // Accept disclosure and open settings
        viewModel.onDisclosureAcknowledgedChanged(true)
        advanceUntilIdle()
        viewModel.onAcceptDisclosureAndOpenSettings()
        advanceUntilIdle()
        assertEquals(1, permissions.settingsOpenedCount)
        assertEquals(UserPreferences.CURRENT_DISCLOSURE_VERSION, prefs.state.value.acceptedDisclosureVersion)

        // Grant permission and finish
        permissions.state.value = true
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isAccessibilityEnabled)
        viewModel.onFinishOnboarding()
        advanceUntilIdle()
        assertTrue(prefs.state.value.onboardingCompleted)

        collectJob.cancel()
    }

    @Test
    fun `disclosure rejection completes onboarding without accepting disclosure or opening settings`() = runTest(testDispatcher) {
        val prefs = FakePreferencesRepository()
        val permissions = FakePermissionManager()
        val viewModel = OnboardingViewModel(prefs, fakeInstalledAppsChecker, permissions)
        val collectJob = launch { viewModel.uiState.collect() }

        advanceUntilIdle()
        viewModel.onNextStep()
        viewModel.onNextStep()
        viewModel.onNextStep()
        advanceUntilIdle()

        viewModel.onNotNow()
        advanceUntilIdle()

        assertTrue(prefs.state.value.onboardingCompleted)
        assertEquals(0, prefs.state.value.acceptedDisclosureVersion)
        assertEquals(0, permissions.settingsOpenedCount)
        assertFalse(permissions.isAccessibilityEnabled())

        collectJob.cancel()
    }
}
