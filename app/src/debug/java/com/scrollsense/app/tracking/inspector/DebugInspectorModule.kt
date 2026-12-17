package com.scrollsense.app.tracking.inspector

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollsense.app.presentation.inspector.InspectorScreen
import com.scrollsense.app.presentation.inspector.InspectorViewModel
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugInspectorFeatureEntry @Inject constructor() : InspectorFeatureEntry {
    override val isAvailable: Boolean = true

    @Composable
    override fun InspectorContent() {
        val viewModel: InspectorViewModel = hiltViewModel()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        InspectorScreen(
            uiState = uiState,
            onSelectEvent = viewModel::selectEvent,
            onToggleDeveloperTextMode = viewModel::setDeveloperTextModeEnabled,
            onClearEvents = viewModel::clearEvents,
            onBuildReport = viewModel::buildLocalDiagnosticReport,
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DebugInspectorModule {

    @Binds
    @Singleton
    abstract fun bindInspectorBridge(
        impl: DebugAccessibilityInspectorBridge,
    ): AccessibilityInspectorBridge

    @Binds
    @Singleton
    abstract fun bindInspectorFeatureEntry(
        impl: DebugInspectorFeatureEntry,
    ): InspectorFeatureEntry
}
