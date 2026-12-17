package com.scrollsense.app.tracking.engine

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class TrackingState(
    val serviceConnected: Boolean = false,
    val selectedPlatforms: Set<SupportedPlatform> = SupportedPlatform.entries.toSet(),
    val supportStatuses: Map<SupportedPlatform, PlatformSupportStatus> = emptyMap(),
    val activeTargetPlatform: SupportedPlatform? = null,
    val currentSessionId: Long? = null,
    val lastConfirmedTransitionMillis: Long? = null,
) {
    val hasAnySupportedSelectedPlatform: Boolean
        get() = selectedPlatforms.any { supportStatuses[it] is PlatformSupportStatus.Supported }
}

@Singleton
class TrackingStateManager @Inject constructor() {

    private val _state = MutableStateFlow(TrackingState())
    val state: StateFlow<TrackingState> = _state.asStateFlow()

    fun setServiceConnected(connected: Boolean) {
        _state.update { current ->
            if (connected) {
                current.copy(serviceConnected = true)
            } else {
                current.copy(
                    serviceConnected = false,
                    activeTargetPlatform = null,
                    currentSessionId = null,
                )
            }
        }
    }

    fun updateSelectedPlatforms(platforms: Set<SupportedPlatform>) {
        _state.update { it.copy(selectedPlatforms = platforms) }
    }

    fun updateSupportStatuses(statuses: Map<SupportedPlatform, PlatformSupportStatus>) {
        _state.update { it.copy(supportStatuses = statuses) }
    }

    fun setActiveTargetPlatform(platform: SupportedPlatform?) {
        _state.update { it.copy(activeTargetPlatform = platform) }
    }

    fun setCurrentSession(sessionId: Long?, transitionTimestampMillis: Long?) {
        _state.update { current ->
            current.copy(
                currentSessionId = sessionId,
                lastConfirmedTransitionMillis = transitionTimestampMillis ?: current.lastConfirmedTransitionMillis,
            )
        }
    }

    fun clearSession() {
        _state.update {
            it.copy(
                activeTargetPlatform = null,
                currentSessionId = null,
            )
        }
    }
}
