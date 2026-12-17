package com.scrollsense.app.presentation.blocking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.UnlockOutcome
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import com.scrollsense.app.tracking.engine.TrackingStateManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LimitsUiState(
    val isLoading: Boolean = true,
    val evaluation: BlockingEvaluationState = BlockingEvaluationState(),
    val platformSupportStatuses: Map<SupportedPlatform, PlatformSupportStatus> = emptyMap(),
    val selectedStrictDurationMinutes: Int = 15,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class LimitsViewModel @Inject constructor(
    private val blockingManager: BlockingManager,
    private val preferencesRepository: PreferencesRepository,
    trackingStateManager: TrackingStateManager,
) : ViewModel() {

    private val selectedStrictMinutes = MutableStateFlow(15)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LimitsUiState> = combine(
        blockingManager.evaluationState,
        trackingStateManager.state,
        selectedStrictMinutes,
        feedbackMessage,
    ) { evaluation, trackingState, strictMinutes, feedback ->
        LimitsUiState(
            isLoading = false,
            evaluation = evaluation,
            platformSupportStatuses = trackingState.supportStatuses,
            selectedStrictDurationMinutes = strictMinutes,
            feedbackMessage = feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LimitsUiState(),
    )

    fun refreshState() {
        viewModelScope.launch {
            blockingManager.syncLimitAndDateState()
        }
    }

    fun setRestrictionEnabled(enabled: Boolean) {
        feedbackMessage.value = null
        viewModelScope.launch {
            blockingManager.setRestrictionEnabled(enabled)
        }
    }

    fun adjustDailyLimit(delta: Int) {
        feedbackMessage.value = null
        viewModelScope.launch {
            val current = preferencesRepository.preferences.first().dailyLimit
            val updated = (current + delta).coerceIn(
                UserPreferences.MIN_DAILY_LIMIT,
                UserPreferences.MAX_DAILY_LIMIT,
            )
            preferencesRepository.setDailyLimit(updated)
            blockingManager.syncLimitAndDateState()
        }
    }

    fun setRestrictedPlatform(platform: SupportedPlatform, restricted: Boolean) {
        feedbackMessage.value = null
        viewModelScope.launch {
            blockingManager.setRestrictedPlatform(platform, restricted)
        }
    }

    fun setUnlockMode(mode: UnlockMode) {
        feedbackMessage.value = null
        viewModelScope.launch {
            blockingManager.setUnlockMode(mode)
        }
    }

    fun setCooldownMinutes(minutes: Int) {
        feedbackMessage.value = null
        viewModelScope.launch {
            blockingManager.setCooldownMinutes(minutes)
        }
    }

    fun selectStrictDuration(minutes: Int) {
        selectedStrictMinutes.value = minutes
    }

    fun startStrictMode() {
        feedbackMessage.value = null
        val duration = selectedStrictMinutes.value
        viewModelScope.launch {
            blockingManager.startStrictMode(duration)
            feedbackMessage.value = "Strict mode started for $duration minutes."
        }
    }

    fun performManualUnlock() {
        viewModelScope.launch {
            when (val outcome = blockingManager.performManualUnlock()) {
                UnlockOutcome.Granted -> {
                    feedbackMessage.value = "Manual unlock applied for today."
                }
                is UnlockOutcome.Denied -> {
                    feedbackMessage.value = outcome.reason
                }
            }
        }
    }

    fun clearFeedback() {
        feedbackMessage.value = null
    }
}
