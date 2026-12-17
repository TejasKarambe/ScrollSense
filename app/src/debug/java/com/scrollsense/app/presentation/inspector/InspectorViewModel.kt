package com.scrollsense.app.presentation.inspector

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.tracking.inspector.DebugAccessibilityInspectorBridge
import com.scrollsense.app.tracking.inspector.DiagnosticReportFormatter
import com.scrollsense.app.tracking.inspector.InspectedEventRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class InspectorUiState(
    val events: List<InspectedEventRecord> = emptyList(),
    val selectedSequenceNumber: Long? = null,
    val developerTextModeEnabled: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
) {
    val selectedEvent: InspectedEventRecord?
        get() = events.firstOrNull { it.sequenceNumber == selectedSequenceNumber } ?: events.lastOrNull()
}

@HiltViewModel
class InspectorViewModel @Inject constructor(
    private val inspectorBridge: DebugAccessibilityInspectorBridge,
    permissionManager: PermissionManager,
) : ViewModel() {

    private val selectedSequence = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<InspectorUiState> = combine(
        inspectorBridge.events,
        selectedSequence,
        inspectorBridge.developerTextModeEnabled,
        permissionManager.isAccessibilityEnabledFlow,
    ) { events, selectedSeq, devTextMode, accessibilityEnabled ->
        InspectorUiState(
            events = events,
            selectedSequenceNumber = selectedSeq,
            developerTextModeEnabled = devTextMode,
            isAccessibilityEnabled = accessibilityEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = InspectorUiState(),
    )

    fun selectEvent(sequenceNumber: Long) {
        selectedSequence.value = sequenceNumber
    }

    fun setDeveloperTextModeEnabled(enabled: Boolean) {
        inspectorBridge.setDeveloperTextModeEnabled(enabled)
    }

    fun clearEvents() {
        selectedSequence.value = null
        inspectorBridge.clearEvents()
    }

    fun buildLocalDiagnosticReport(): String {
        val state = uiState.value
        val withHierarchy = state.events
            .filter { it.rootAvailable && it.totalNodesCaptured > 0 }
            .takeLast(MAX_HIERARCHY_EVENTS)
        val recentTail = state.events.takeLast(MAX_EXPORTED_EVENTS)
        val eventsToInclude = (withHierarchy + recentTail)
            .distinctBy { it.sequenceNumber }
            .takeLast(MAX_EXPORTED_EVENTS)
            .sortedBy { it.sequenceNumber }
        if (eventsToInclude.isEmpty()) {
            return "ScrollSense Accessibility Inspector: no Instagram events recorded."
        }
        return buildString {
            appendLine("ScrollSense Phase 3 Local Diagnostic Report (Redacted=${!state.developerTextModeEnabled})")
            appendLine("Total buffered events: ${state.events.size}")
            appendLine("------------------------------------------------------------")
            eventsToInclude.forEach { record ->
                append(
                    DiagnosticReportFormatter.formatEventReport(
                        record = record,
                        includeDeveloperText = state.developerTextModeEnabled,
                    )
                )
                appendLine("------------------------------------------------------------")
            }
        }
    }

    private companion object {
        const val MAX_EXPORTED_EVENTS = 10
        const val MAX_HIERARCHY_EVENTS = 6
    }
}
