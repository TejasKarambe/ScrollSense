package com.scrollsense.app.tracking.adapters

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.engine.AccessibilityEventSnapshot

sealed interface PlatformSupportStatus {
    data object Supported : PlatformSupportStatus
    data class Unsupported(val reason: String) : PlatformSupportStatus
}

sealed interface SurfaceEvaluation {
    data class TargetShortVideo(
        val pageKey: String?,
        val scrollIndex: Int?,
        val itemCount: Int,
    ) : SurfaceEvaluation

    data class ExcludedNonTargetSurface(val reason: String) : SurfaceEvaluation
    data object Uncertain : SurfaceEvaluation
}

interface PlatformDetectionAdapter {
    val platform: SupportedPlatform
    val supportStatus: PlatformSupportStatus
    val pageContainerViewId: String?
        get() = null
    val pageContainerContentDescription: String?
        get() = null
    val markerContentDescriptions: Set<String>
        get() = emptySet()
    val stopCaptureBeforeViewId: String?
        get() = null
    val captureTextInPageContainer: Boolean
        get() = false
    fun evaluateSurface(snapshot: AccessibilityEventSnapshot): SurfaceEvaluation
}

internal fun evaluateAgainstConfig(
    snapshot: AccessibilityEventSnapshot,
    config: com.scrollsense.app.tracking.config.PlatformDetectionConfig,
): SurfaceEvaluation {
    if (!config.isConfirmed) {
        return SurfaceEvaluation.Uncertain
    }

    if (config.excludedSurfaceViewIds.any { it in snapshot.viewIds }) {
        return SurfaceEvaluation.ExcludedNonTargetSurface("Excluded non-short-video surface detected")
    }

    val hasTargetViewId = config.targetSurfaceViewIds.isNotEmpty() &&
        config.targetSurfaceViewIds.any { it in snapshot.viewIds }
    val hasTargetActivity = config.targetActivityHints.isNotEmpty() &&
        config.targetActivityHints.any { hint -> snapshot.windowClassName.contains(hint, ignoreCase = false) }
    val hasPager = (config.pagerViewIds.isEmpty() || config.pagerViewIds.any { it in snapshot.viewIds }) &&
        (config.pagerClassNames.isEmpty() || config.pagerClassNames.any { it in snapshot.classNames })

    if ((hasTargetViewId || hasTargetActivity) && hasPager) {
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
