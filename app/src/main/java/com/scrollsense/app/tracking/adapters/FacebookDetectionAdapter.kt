package com.scrollsense.app.tracking.adapters

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.config.FacebookDetectionConfig
import com.scrollsense.app.tracking.config.PlatformDetectionConfig
import com.scrollsense.app.tracking.engine.AccessibilityEventSnapshot

/**
 * Isolated detection adapter for Facebook Reels.
 * Excludes ordinary posts, Marketplace, Groups, and Comments.
 */
class FacebookDetectionAdapter(
    private val config: PlatformDetectionConfig = FacebookDetectionConfig.defaultConfig,
) : PlatformDetectionAdapter {

    override val platform: SupportedPlatform = SupportedPlatform.FACEBOOK

    override val supportStatus: PlatformSupportStatus =
        if (config.isConfirmed) {
            PlatformSupportStatus.Supported
        } else {
            PlatformSupportStatus.Unsupported(
                config.unsupportedReason ?: "Facebook Reels signals are not confirmed yet."
            )
        }

    override fun evaluateSurface(snapshot: AccessibilityEventSnapshot): SurfaceEvaluation {
        if (snapshot.packageName != platform.packageName) return SurfaceEvaluation.Uncertain
        return evaluateAgainstConfig(snapshot, config)
    }
}
