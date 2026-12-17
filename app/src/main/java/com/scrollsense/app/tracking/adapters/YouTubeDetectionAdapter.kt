package com.scrollsense.app.tracking.adapters

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.config.PlatformDetectionConfig
import com.scrollsense.app.tracking.config.YouTubeDetectionConfig
import com.scrollsense.app.tracking.engine.AccessibilityEventSnapshot

/**
 * Isolated detection adapter for YouTube Shorts.
 * Excludes normal watch pages, Home, Search, and Comments sheets.
 */
class YouTubeDetectionAdapter(
    private val config: PlatformDetectionConfig = YouTubeDetectionConfig.defaultConfig,
) : PlatformDetectionAdapter {

    override val platform: SupportedPlatform = SupportedPlatform.YOUTUBE

    override val pageContainerViewId: String? = config.pageContainerViewId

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

        // Comments bottom sheet / Search input overlay introduces an EditText or secondary RecyclerView
        // above the Shorts player; treat it as an excluded non-target surface so counting pauses
        // and the floating bubble stays cleanly hidden without flickering back on.
        if (snapshot.hasEditText || snapshot.recyclerViewCount > 1) {
            return SurfaceEvaluation.ExcludedNonTargetSurface("Comments or overlay input open")
        }

        return evaluateAgainstConfig(snapshot, config)
    }
}
