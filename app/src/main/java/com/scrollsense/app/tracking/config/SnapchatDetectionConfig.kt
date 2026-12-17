package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

/**
 * Isolated detection rule configuration for Snapchat Spotlight.
 */
object SnapchatDetectionConfig {
    val defaultConfig = PlatformDetectionConfig(
        platform = SupportedPlatform.SNAPCHAT,
        isConfirmed = false,
        unsupportedReason = "Confirmed Snapchat Spotlight accessibility signals have not been verified on a physical device yet.",
        targetActivityHints = emptySet(),
        targetSurfaceViewIds = emptySet(),
        excludedSurfaceViewIds = emptySet(),
        pagerViewIds = emptySet(),
        pagerClassNames = emptySet(),
    )
}
