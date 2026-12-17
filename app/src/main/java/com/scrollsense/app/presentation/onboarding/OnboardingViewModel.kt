package com.scrollsense.app.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.core.system.InstalledAppsChecker
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class OnboardingStep {
    WELCOME,
    APP_SELECTION,
    DAILY_GOAL,
    ACCESSIBILITY_DISCLOSURE,
}

data class PlatformSelectionItem(
    val platform: SupportedPlatform,
    val isInstalled: Boolean,
    val isSelected: Boolean,
)

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val platformItems: List<PlatformSelectionItem> = emptyList(),
    val dailyLimit: Int = UserPreferences.DEFAULT_DAILY_LIMIT,
    val disclosureAcknowledged: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val settingsLaunchError: Boolean = false,
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val installedAppsChecker: InstalledAppsChecker,
    private val permissionManager: PermissionManager,
) : ViewModel() {

    private val currentStep = MutableStateFlow(OnboardingStep.WELCOME)
    private val disclosureAcknowledged = MutableStateFlow(false)
    private val settingsLaunchError = MutableStateFlow(false)
    private val installedPlatforms = MutableStateFlow(installedAppsChecker.getInstalledPlatforms())

    val uiState: StateFlow<OnboardingUiState> = combine(
        currentStep,
        preferencesRepository.preferences,
        installedPlatforms,
        disclosureAcknowledged,
        permissionManager.isAccessibilityEnabledFlow,
    ) { step, prefs, installed, acknowledged, accessibilityEnabled ->
        val items = SupportedPlatform.entries.map { platform ->
            PlatformSelectionItem(
                platform = platform,
                isInstalled = platform in installed,
                isSelected = platform in prefs.selectedPlatforms,
            )
        }
        OnboardingUiState(
            step = step,
            platformItems = items,
            dailyLimit = prefs.dailyLimit,
            disclosureAcknowledged = acknowledged || prefs.hasAcceptedCurrentDisclosure,
            isAccessibilityEnabled = accessibilityEnabled,
            settingsLaunchError = settingsLaunchError.value,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = OnboardingUiState(),
    )

    fun onNextStep() {
        val steps = OnboardingStep.entries
        val nextIndex = (currentStep.value.ordinal + 1).coerceAtMost(steps.lastIndex)
        currentStep.value = steps[nextIndex]
    }

    fun onPreviousStep() {
        val steps = OnboardingStep.entries
        val prevIndex = (currentStep.value.ordinal - 1).coerceAtLeast(0)
        currentStep.value = steps[prevIndex]
    }

    fun onTogglePlatform(platform: SupportedPlatform, selected: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPlatformSelected(platform, selected)
        }
    }

    fun onAdjustDailyLimit(delta: Int) {
        val updated = (uiState.value.dailyLimit + delta).coerceIn(
            UserPreferences.MIN_DAILY_LIMIT,
            UserPreferences.MAX_DAILY_LIMIT,
        )
        viewModelScope.launch {
            preferencesRepository.setDailyLimit(updated)
        }
    }

    fun onSetDailyLimit(limit: Int) {
        val clamped = limit.coerceIn(
            UserPreferences.MIN_DAILY_LIMIT,
            UserPreferences.MAX_DAILY_LIMIT,
        )
        viewModelScope.launch {
            preferencesRepository.setDailyLimit(clamped)
        }
    }

    fun onDisclosureAcknowledgedChanged(acknowledged: Boolean) {
        disclosureAcknowledged.value = acknowledged
        settingsLaunchError.value = false
    }

    fun onAcceptDisclosureAndOpenSettings() {
        if (!uiState.value.disclosureAcknowledged) return
        viewModelScope.launch {
            preferencesRepository.setAcceptedDisclosureVersion(
                UserPreferences.CURRENT_DISCLOSURE_VERSION
            )
            val opened = permissionManager.openAccessibilitySettings()
            settingsLaunchError.value = !opened
        }
    }

    fun onNotNow() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun onFinishOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(true)
        }
    }

    fun refreshPermissions() {
        permissionManager.refreshPermissionStatus()
        installedPlatforms.value = installedAppsChecker.getInstalledPlatforms()
    }
}
