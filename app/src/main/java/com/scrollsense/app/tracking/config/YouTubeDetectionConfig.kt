package com.scrollsense.app.tracking.config

import com.scrollsense.app.domain.model.SupportedPlatform

/**
 * Isolated detection rule configuration for YouTube Shorts.
 *
 * Confirmed from physical device Accessibility Inspector observations:
 * - Pager container: com.google.android.youtube:id/reel_recycler (android.support.v7.widget.RecyclerView)
 * - Active page container: com.google.android.youtube:id/reel_player_page_container
 * - Shorts seek bar: com.google.android.youtube:id/reel_time_bar
 */
object YouTubeDetectionConfig {
    val defaultConfig = PlatformDetectionConfig(
        platform = SupportedPlatform.YOUTUBE,
        isConfirmed = true,
        unsupportedReason = null,
        targetActivityHints = emptySet(),
        targetSurfaceViewIds = setOf(
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_time_bar",
        ),
        excludedSurfaceViewIds = emptySet(),
        pagerViewIds = setOf("com.google.android.youtube:id/reel_recycler"),
        pagerClassNames = setOf("android.support.v7.widget.RecyclerView"),
        pageContainerViewId = "com.google.android.youtube:id/reel_player_page_container",
    )
}
