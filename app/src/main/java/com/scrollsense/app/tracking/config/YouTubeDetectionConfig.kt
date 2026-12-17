package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

/**
 * Isolated detection rule configuration for YouTube Shorts.
 */
object YouTubeDetectionConfig {
    val defaultConfig = PlatformDetectionConfig(
        platform = SupportedPlatform.YOUTUBE,
        isConfirmed = false,
        unsupportedReason = "Confirmed YouTube Shorts accessibility signals have not been verified on a physical device yet.",
        targetActivityHints = emptySet(),
        targetSurfaceViewIds = emptySet(),
        excludedSurfaceViewIds = emptySet(),
        pagerViewIds = emptySet(),
        pagerClassNames = emptySet(),
    )
}
