package com.scrollsense.app.tracking.adapters

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.config.PlatformDetectionConfig
import com.scrollsense.app.tracking.config.YouTubeDetectionConfig
import com.scrollsense.app.tracking.engine.AccessibilityEventSnapshot

/**
 * Isolated detection adapter for YouTube Shorts.
 * Excludes normal watch pages, Home, Search, and Comments.
 */
class YouTubeDetectionAdapter(
    private val config: PlatformDetectionConfig = YouTubeDetectionConfig.defaultConfig,
) : PlatformDetectionAdapter {

    override val platform: SupportedPlatform = SupportedPlatform.YOUTUBE

    override val supportStatus: PlatformSupportStatus =
        if (config.isConfirmed) {
            PlatformSupportStatus.Supported
        } else {
            PlatformSupportStatus.Unsupported(
                config.unsupportedReason ?: "YouTube Shorts signals are not confirmed yet."
            )
        }

    override fun evaluateSurface(snapshot: AccessibilityEventSnapshot): SurfaceEvaluation {
        if (snapshot.packageName != platform.packageName) return SurfaceEvaluation.Uncertain
        return evaluateAgainstConfig(snapshot, config)
    }
}
