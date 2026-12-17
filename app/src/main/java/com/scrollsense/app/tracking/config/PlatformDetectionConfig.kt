package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

data class PlatformDetectionConfig(
    val platform: SupportedPlatform,
    val isConfirmed: Boolean,
    val unsupportedReason: String?,
    val targetActivityHints: Set<String>,
    val targetSurfaceViewIds: Set<String>,
    val excludedSurfaceViewIds: Set<String>,
    val pagerViewIds: Set<String>,
    val pagerClassNames: Set<String>,
    val pageContainerViewId: String? = null,
    val targetSurfaceContentDescriptions: Set<String> = emptySet(),
    val pageContainerContentDescription: String? = null,
    val stopCaptureBeforeViewId: String? = null,
    val captureTextInPageContainer: Boolean = false,
)
