package com.scrollsense.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.core.system.InstalledAppsChecker
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.presentation.onboarding.PlatformSelectionItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val platformItems: List<PlatformSelectionItem> = emptyList(),
    val isAccessibilityEnabled: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val installedAppsChecker: InstalledAppsChecker,
    private val permissionManager: PermissionManager,
) : ViewModel() {

    private val installedPlatforms = MutableStateFlow(installedAppsChecker.getInstalledPlatforms())

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        installedPlatforms,
        permissionManager.isAccessibilityEnabledFlow,
    ) { prefs, installed, accessibilityEnabled ->
        val items = SupportedPlatform.entries.map { platform ->
            PlatformSelectionItem(
                platform = platform,
                isInstalled = platform in installed,
                isSelected = platform in prefs.selectedPlatforms,
            )
        }
        SettingsUiState(
            isLoading = false,
            preferences = prefs,
            platformItems = items,
            isAccessibilityEnabled = accessibilityEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun adjustDailyLimit(delta: Int) {
        val current = uiState.value.preferences.dailyLimit
        val updated = (current + delta).coerceIn(
            UserPreferences.MIN_DAILY_LIMIT,
            UserPreferences.MAX_DAILY_LIMIT,
        )
        viewModelScope.launch {
            preferencesRepository.setDailyLimit(updated)
        }
    }

    fun onPlatformToggled(platform: SupportedPlatform, selected: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPlatformSelected(platform, selected)
        }
    }

    fun onFloatingCounterToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setFloatingCounterEnabled(enabled)
        }
    }

    fun onThemeModeSelected(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun onRevisitOnboarding() {
        viewModelScope.launch {
            preferencesRepository.setOnboardingCompleted(false)
        }
    }

    fun openAccessibilitySettings() {
        permissionManager.openAccessibilitySettings()
    }
}
