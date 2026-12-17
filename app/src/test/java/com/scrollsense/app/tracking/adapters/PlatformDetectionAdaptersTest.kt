package com.scrollsense.app.tracking.adapters

import android.view.accessibility.AccessibilityEvent
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.config.PlatformDetectionConfig
import com.scrollsense.app.tracking.engine.AccessibilityEventSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformDetectionAdaptersTest {

    @Test
    fun `confirmed youtube and snapchat adapters report Supported and unconfirmed adapters report Unsupported`() {
        val youtube = YouTubeDetectionAdapter()
        val snapchat = SnapchatDetectionAdapter()
        assertEquals(PlatformSupportStatus.Supported, youtube.supportStatus)
        assertEquals(PlatformSupportStatus.Supported, snapchat.supportStatus)

        val unconfirmedAdapters = listOf(
            InstagramDetectionAdapter(),
            FacebookDetectionAdapter(),
        )
        unconfirmedAdapters.forEach { adapter ->
            assertTrue(adapter.supportStatus is PlatformSupportStatus.Unsupported)
            val evaluation = adapter.evaluateSurface(
                snapshotFor(adapter.platform.packageName, emptySet())
            )
            assertEquals(SurfaceEvaluation.Uncertain, evaluation)
        }
    }

    @Test
    fun `confirmed adapters isolate target short-video surfaces and exclude non-target surfaces`() {
        val ytConfig = PlatformDetectionConfig(
            platform = SupportedPlatform.YOUTUBE,
            isConfirmed = true,
            unsupportedReason = null,
            targetActivityHints = emptySet(),
            targetSurfaceViewIds = setOf("test:id/shorts_player"),
            excludedSurfaceViewIds = setOf("test:id/comments_list", "test:id/normal_watch"),
            pagerViewIds = setOf("test:id/shorts_pager"),
            pagerClassNames = setOf("androidx.viewpager2.widget.ViewPager2"),
        )
        val ytAdapter = YouTubeDetectionAdapter(ytConfig)
        assertEquals(PlatformSupportStatus.Supported, ytAdapter.supportStatus)

        val targetEval = ytAdapter.evaluateSurface(
            snapshotFor(
                packageName = SupportedPlatform.YOUTUBE.packageName,
                viewIds = setOf("test:id/shorts_player", "test:id/shorts_pager"),
                classNames = setOf("androidx.viewpager2.widget.ViewPager2"),
                toIndex = 3,
            )
        )
        assertTrue(targetEval is SurfaceEvaluation.TargetShortVideo)

        val commentsEval = ytAdapter.evaluateSurface(
            snapshotFor(
                packageName = SupportedPlatform.YOUTUBE.packageName,
                viewIds = setOf("test:id/shorts_player", "test:id/shorts_pager", "test:id/comments_list"),
                classNames = setOf("androidx.viewpager2.widget.ViewPager2"),
                toIndex = 3,
            )
        )
        assertTrue(commentsEval is SurfaceEvaluation.ExcludedNonTargetSurface)

        val homeEval = ytAdapter.evaluateSurface(
            snapshotFor(
                packageName = SupportedPlatform.YOUTUBE.packageName,
                viewIds = setOf("test:id/home_feed"),
                classNames = setOf("androidx.recyclerview.widget.RecyclerView"),
            )
        )
        assertEquals(SurfaceEvaluation.Uncertain, homeEval)
    }

    private fun snapshotFor(
        packageName: String,
        viewIds: Set<String>,
        classNames: Set<String> = emptySet(),
        toIndex: Int = -1,
    ) = AccessibilityEventSnapshot(
        packageName = packageName,
        windowClassName = "TestActivity",
        eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
        timestampMillis = 1_000L,
        fromIndex = 0,
        toIndex = toIndex,
        itemCount = 20,
        scrollX = 0,
        scrollY = 0,
        viewIds = viewIds,
        classNames = classNames,
        hasScrollablePager = true,
        structuralPageKey = if (toIndex >= 0) "$packageName|$toIndex" else null,
    )
}
