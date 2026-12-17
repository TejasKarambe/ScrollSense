package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

/**
 * Isolated detection rule configuration for Facebook Reels.
 */
object FacebookDetectionConfig {
    val defaultConfig = PlatformDetectionConfig(
        platform = SupportedPlatform.FACEBOOK,
        isConfirmed = false,
        unsupportedReason = "Confirmed Facebook Reels accessibility signals have not been verified on a physical device yet.",
        targetActivityHints = emptySet(),
        targetSurfaceViewIds = emptySet(),
        excludedSurfaceViewIds = emptySet(),
        pagerViewIds = emptySet(),
        pagerClassNames = emptySet(),
    )
}
