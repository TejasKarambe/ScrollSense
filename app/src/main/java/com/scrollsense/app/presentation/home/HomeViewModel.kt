package com.scrollsense.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.DevelopmentStatusSummary
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.usecase.LoadDevelopmentStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val summary: DevelopmentStatusSummary,
        val preferences: UserPreferences,
    ) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val loadDevelopmentStatus: LoadDevelopmentStatusUseCase,
    private val permissionManager: PermissionManager,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val baseSummaryResult = MutableStateFlow<Result<DevelopmentStatusSummary>?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        baseSummaryResult,
        permissionManager.isAccessibilityEnabledFlow,
        preferencesRepository.preferences,
    ) { result, isAccessibilityEnabled, prefs ->
        when {
            result == null -> HomeUiState.Loading
            result.isFailure -> HomeUiState.Error(
                result.exceptionOrNull()?.message ?: "Failed to load system status."
            )
            else -> {
                val base = result.getOrThrow()
                val liveStatus = when {
                    base.accessibilityStatus == AccessibilityServiceStatus.Unavailable ->
                        AccessibilityServiceStatus.Unavailable
                    isAccessibilityEnabled -> AccessibilityServiceStatus.Enabled
                    else -> AccessibilityServiceStatus.NotEnabled
                }
                HomeUiState.Ready(
                    summary = base.copy(accessibilityStatus = liveStatus),
                    preferences = prefs,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState.Loading,
    )

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            baseSummaryResult.value = null
            permissionManager.refreshPermissionStatus()
            baseSummaryResult.value = runCatching { loadDevelopmentStatus() }
        }
    }

    fun acceptDisclosureAndOpenAccessibilitySettings() {
        viewModelScope.launch {
            preferencesRepository.setAcceptedDisclosureVersion(
                UserPreferences.CURRENT_DISCLOSURE_VERSION
            )
            permissionManager.openAccessibilitySettings()
        }
    }

    fun openAccessibilitySettings() {
        permissionManager.openAccessibilitySettings()
    }
}
