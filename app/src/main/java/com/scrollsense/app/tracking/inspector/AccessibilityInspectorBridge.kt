package com.scrollsense.app.tracking.inspector

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Composable

/**
 * Bridge between [com.scrollsense.app.tracking.ScrollSenseAccessibilityService]
 * and the debug-only Accessibility Inspector.
 *
 * In release builds this is bound to a no-op implementation so diagnostic
 * logs and traversal never run in production.
 */
interface AccessibilityInspectorBridge {
    fun onAccessibilityEvent(
        event: AccessibilityEvent,
        rootNodeProvider: () -> AccessibilityNodeInfo?,
    )
}

/**
 * Provides optional debug-only Inspector navigation UI without compiling
 * diagnostic screens into release builds.
 */
interface InspectorFeatureEntry {
    val isAvailable: Boolean

    @Composable
    fun InspectorContent()
}
