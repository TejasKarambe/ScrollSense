package com.scrollsense.app.tracking.adapters

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.config.PlatformDetectionConfig
import com.scrollsense.app.tracking.config.SnapchatDetectionConfig
import com.scrollsense.app.tracking.engine.AccessibilityEventSnapshot

/**
 * Isolated detection adapter for Snapchat Spotlight.
 * Excludes chats, camera, stories, and profiles.
 */
class SnapchatDetectionAdapter(
    private val config: PlatformDetectionConfig = SnapchatDetectionConfig.defaultConfig,
) : PlatformDetectionAdapter {

    override val platform: SupportedPlatform = SupportedPlatform.SNAPCHAT

    override val supportStatus: PlatformSupportStatus =
        if (config.isConfirmed) {
            PlatformSupportStatus.Supported
        } else {
            PlatformSupportStatus.Unsupported(
                config.unsupportedReason ?: "Snapchat Spotlight signals are not confirmed yet."
            )
        }

    override fun evaluateSurface(snapshot: AccessibilityEventSnapshot): SurfaceEvaluation {
        if (snapshot.packageName != platform.packageName) return SurfaceEvaluation.Uncertain
        return evaluateAgainstConfig(snapshot, config)
    }
}
