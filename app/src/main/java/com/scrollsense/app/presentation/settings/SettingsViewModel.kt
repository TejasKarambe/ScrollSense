package com.scrollsense.app.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.core.system.InstalledAppsChecker
import com.scrollsense.app.di.IoDispatcher
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.notifications.WellbeingNotificationManager
import com.scrollsense.app.presentation.onboarding.PlatformSelectionItem
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import com.scrollsense.app.tracking.engine.TrackingStateManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SettingsPlatformRow(
    val item: PlatformSelectionItem,
    val supportStatus: PlatformSupportStatus,
)

data class SettingsUiState(
    val isLoading: Boolean = true,
    val preferences: UserPreferences = UserPreferences(),
    val platformRows: List<SettingsPlatformRow> = emptyList(),
    val isAccessibilityEnabled: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val exportStatusMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val usageRepository: UsageRepository,
    private val installedAppsChecker: InstalledAppsChecker,
    private val permissionManager: PermissionManager,
    private val notificationManager: WellbeingNotificationManager,
    trackingStateManager: TrackingStateManager,
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val installedPlatforms = MutableStateFlow(installedAppsChecker.getInstalledPlatforms())
    private val notificationPermissionGranted = MutableStateFlow(notificationManager.hasNotificationPermission())
    private val exportMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferences,
        installedPlatforms,
        permissionManager.isAccessibilityEnabledFlow,
        trackingStateManager.state,
        combine(notificationPermissionGranted, exportMessage) { notifPerm, exportMsg -> notifPerm to exportMsg },
    ) { prefs, installed, accessibilityEnabled, trackingState, (notifPerm, exportMsg) ->
        val rows = SupportedPlatform.entries.map { platform ->
            SettingsPlatformRow(
                item = PlatformSelectionItem(
                    platform = platform,
                    isInstalled = platform in installed,
                    isSelected = platform in prefs.selectedPlatforms,
                ),
                supportStatus = trackingState.supportStatuses[platform]
                    ?: PlatformSupportStatus.Unsupported("Pending device confirmation"),
            )
        }
        SettingsUiState(
            isLoading = false,
            preferences = prefs,
            platformRows = rows,
            isAccessibilityEnabled = accessibilityEnabled,
            hasNotificationPermission = notifPerm,
            exportStatusMessage = exportMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    fun refreshPermissions() {
        permissionManager.refreshPermissionStatus()
        installedPlatforms.value = installedAppsChecker.getInstalledPlatforms()
        notificationPermissionGranted.value = notificationManager.hasNotificationPermission()
    }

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

    fun onNotificationsToggled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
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

    fun disableAccessibilityService() {
        permissionManager.disableAccessibilityService()
    }

    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                runCatching {
                    val json = usageRepository.exportLocalUsageJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file.")
                }
            }
            exportMessage.value = result.fold(
                onSuccess = { "Local usage data exported successfully." },
                onFailure = { err -> "Export failed: ${err.message ?: "unknown error"}" },
            )
        }
    }
}
