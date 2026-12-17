package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

/**
 * Isolated detection rule configuration for Snapchat Spotlight.
 *
 * Confirmed from physical device Accessibility Inspector observations:
 * - Opera player container contentDescription: "opera_content_index:"
 * - Spotlight action bar favorite container: com.snapchat.android:id/favorite
 * - Spotlight tab container in bottom bar: com.snapchat.android:id/ngs_spotlight_icon_container
 */
object SnapchatDetectionConfig {
    val defaultConfig = PlatformDetectionConfig(
        platform = SupportedPlatform.SNAPCHAT,
        isConfirmed = true,
        unsupportedReason = null,
        targetActivityHints = emptySet(),
        targetSurfaceViewIds = setOf(
            "com.snapchat.android:id/favorite",
            "com.snapchat.android:id/ngs_spotlight_icon_container",
        ),
        excludedSurfaceViewIds = emptySet(),
        pagerViewIds = emptySet(),
        pagerClassNames = emptySet(),
        targetSurfaceContentDescriptions = setOf("opera_content_index:"),
        pageContainerContentDescription = "opera_content_index:",
        stopCaptureBeforeViewId = "com.snapchat.android:id/favorite",
        captureTextInPageContainer = true,
    )
}
