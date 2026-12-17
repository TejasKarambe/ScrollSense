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

    override val pageContainerContentDescription: String? = config.pageContainerContentDescription
    override val markerContentDescriptions: Set<String> = config.targetSurfaceContentDescriptions
    override val stopCaptureBeforeViewId: String? = config.stopCaptureBeforeViewId
    override val captureTextInPageContainer: Boolean = config.captureTextInPageContainer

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
        if (!config.isConfirmed) return SurfaceEvaluation.Uncertain

        if (snapshot.hasEditText) {
            return SurfaceEvaluation.ExcludedNonTargetSurface("Chat, search, or comment input open")
        }

        val hasAllRequiredIds = config.targetSurfaceViewIds.all { it in snapshot.viewIds }
        val hasOperaContainer = config.targetSurfaceContentDescriptions.all {
            it in snapshot.matchedContentDescriptions
        }

        if (hasAllRequiredIds && hasOperaContainer) {
            val scrollIndex = snapshot.toIndex.takeIf { it >= 0 }
                ?: snapshot.fromIndex.takeIf { it >= 0 }
            return SurfaceEvaluation.TargetShortVideo(
                pageKey = snapshot.structuralPageKey,
                scrollIndex = scrollIndex,
                itemCount = snapshot.itemCount,
            )
        }

        return SurfaceEvaluation.Uncertain
    }
}
