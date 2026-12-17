package com.scrollsense.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.BrainState
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import com.scrollsense.app.tracking.engine.TrackingStateManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class TrackingBannerStatus {
    CONNECTED,
    DISCONNECTED,
    UNAVAILABLE,
}

data class PlatformBreakdownItem(
    val platform: SupportedPlatform,
    val count: Int,
    val isSelected: Boolean,
    val supportStatus: PlatformSupportStatus,
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val currentDate: LocalDate = LocalDate.now(),
    val todayCount: Int = 0,
    val dailyLimit: Int = UserPreferences.DEFAULT_DAILY_LIMIT,
    val brainState: BrainState = BrainState.HEALTHY,
    val measuredSessionDurationMillis: Long = 0L,
    val trackingStatus: TrackingBannerStatus = TrackingBannerStatus.DISCONNECTED,
    val isAccessibilityEnabled: Boolean = false,
    val platformBreakdown: List<PlatformBreakdownItem> = emptyList(),
    val hasAcceptedDisclosure: Boolean = false,
    val blockingState: BlockingEvaluationState = BlockingEvaluationState(),
) {
    val remainingVideos: Int
        get() = (dailyLimit - todayCount).coerceAtLeast(0)

    val progressFraction: Float
        get() = if (dailyLimit <= 0) 0f else (todayCount.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f)

    val percentageUsed: Int
        get() = if (dailyLimit <= 0) 0 else ((todayCount * 100f) / dailyLimit.toFloat()).toInt().coerceAtLeast(0)
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    usageRepository: UsageRepository,
    private val preferencesRepository: PreferencesRepository,
    private val permissionManager: PermissionManager,
    trackingStateManager: TrackingStateManager,
    private val blockingManager: BlockingManager,
    dateProvider: DateProvider,
) : ViewModel() {

    private val today = dateProvider.currentLocalDate()

    val uiState: StateFlow<HomeUiState> = combine(
        usageRepository.observeDailyTotal(today.toString()),
        usageRepository.observeDailyCountsByPlatform(today.toString()),
        usageRepository.observeMeasuredSessionDurationMillis(today),
        preferencesRepository.preferences,
        combine(
            permissionManager.isAccessibilityEnabledFlow,
            trackingStateManager.state,
            blockingManager.evaluationState,
        ) { enabled, state, blockingState -> Triple(enabled, state, blockingState) },
    ) { todayCount, countsByPlatform, durationMillis, prefs, (accessibilityEnabled, trackingState, blockingState) ->
        val statuses = trackingState.supportStatuses
        val anySelectedSupported = prefs.selectedPlatforms.any {
            statuses[it] is PlatformSupportStatus.Supported
        }

        val bannerStatus = when {
            !accessibilityEnabled && !trackingState.serviceConnected -> TrackingBannerStatus.DISCONNECTED
            !anySelectedSupported -> TrackingBannerStatus.UNAVAILABLE
            else -> TrackingBannerStatus.CONNECTED
        }

        val breakdown = SupportedPlatform.entries.map { platform ->
            PlatformBreakdownItem(
                platform = platform,
                count = countsByPlatform[platform] ?: 0,
                isSelected = platform in prefs.selectedPlatforms,
                supportStatus = statuses[platform] ?: PlatformSupportStatus.Unsupported(
                    "Detection support status is unavailable."
                ),
            )
        }

        HomeUiState(
            isLoading = false,
            currentDate = today,
            todayCount = todayCount,
            dailyLimit = prefs.dailyLimit,
            brainState = BrainState.fromDailyCount(todayCount),
            measuredSessionDurationMillis = durationMillis,
            trackingStatus = bannerStatus,
            isAccessibilityEnabled = accessibilityEnabled || trackingState.serviceConnected,
            platformBreakdown = breakdown,
            hasAcceptedDisclosure = prefs.hasAcceptedCurrentDisclosure,
            blockingState = blockingState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(currentDate = today),
    )

    fun refreshPermissions() {
        permissionManager.refreshPermissionStatus()
        viewModelScope.launch {
            blockingManager.syncLimitAndDateState()
        }
    }

    fun openAccessibilitySettings() {
        permissionManager.openAccessibilitySettings()
    }

    fun disableAccessibilityForPayments() {
        permissionManager.disableAccessibilityService()
    }

    fun performManualUnlock() {
        viewModelScope.launch {
            blockingManager.performManualUnlock()
        }
    }

    fun acceptDisclosureAndOpenSettings() {
        viewModelScope.launch {
            preferencesRepository.setAcceptedDisclosureVersion(
                UserPreferences.CURRENT_DISCLOSURE_VERSION
            )
            permissionManager.openAccessibilitySettings()
        }
    }
}
