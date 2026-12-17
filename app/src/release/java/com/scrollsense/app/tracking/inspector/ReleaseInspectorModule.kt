package com.scrollsense.app.tracking.inspector

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Composable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoOpAccessibilityInspectorBridge @Inject constructor() : AccessibilityInspectorBridge {
    override fun onAccessibilityEvent(
        event: AccessibilityEvent,
        rootNodeProvider: () -> AccessibilityNodeInfo?,
    ) {
        // Intentionally empty in release builds.
    }
}

@Singleton
class ReleaseInspectorFeatureEntry @Inject constructor() : InspectorFeatureEntry {
    override val isAvailable: Boolean = false

    @Composable
    override fun InspectorContent() {
        // Not included in release builds.
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ReleaseInspectorModule {

    @Binds
    @Singleton
    abstract fun bindInspectorBridge(
        impl: NoOpAccessibilityInspectorBridge,
    ): AccessibilityInspectorBridge

    @Binds
    @Singleton
    abstract fun bindInspectorFeatureEntry(
        impl: ReleaseInspectorFeatureEntry,
    ): InspectorFeatureEntry
}
