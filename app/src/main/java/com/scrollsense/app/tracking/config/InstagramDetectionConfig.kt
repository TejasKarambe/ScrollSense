package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

/**
 * Isolated detection rule configuration for Instagram Reels.
 *
 * Resource IDs and hierarchy hints remain empty and marked unconfirmed until
 * verified directly on a physical Android device via the Phase 3 Inspector.
 */
object InstagramDetectionConfig {
    val defaultConfig = PlatformDetectionConfig(
        platform = SupportedPlatform.INSTAGRAM,
        isConfirmed = false,
        unsupportedReason = "Confirmed Instagram Reels accessibility signals have not been verified on a physical device yet.",
        targetActivityHints = emptySet(),
        targetSurfaceViewIds = emptySet(),
        excludedSurfaceViewIds = emptySet(),
        pagerViewIds = emptySet(),
        pagerClassNames = emptySet(),
    )
}
