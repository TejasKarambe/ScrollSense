package com.scrollsense.app.tracking.engine

import android.view.accessibility.AccessibilityEvent
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.adapters.SurfaceEvaluation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTransitionDetectorTest {

    @Test
    fun `counts 20 forward transitions and prevents duplicates across edge cases`() {
        val detector = VideoTransitionDetector(debounceMillis = 450L)
        var confirmedCount = 0
        var time = 10_000L

        // 20 forward reel transitions
        for (index in 0 until 20) {
            val decision = detector.evaluate(
                platform = SupportedPlatform.INSTAGRAM,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                evaluation = SurfaceEvaluation.TargetShortVideo(
                    pageKey = "reel_$index",
                    scrollIndex = index,
                    itemCount = 50,
                ),
                timestampMillis = time,
            )
            assertTrue(decision is TransitionDecision.ConfirmedNewVideo)
            confirmedCount++

            // Repeated event for same reel
            val repeated = detector.evaluate(
                platform = SupportedPlatform.INSTAGRAM,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                evaluation = SurfaceEvaluation.TargetShortVideo(
                    pageKey = "reel_$index",
                    scrollIndex = index,
                    itemCount = 50,
                ),
                timestampMillis = time + 100L,
            )
            assertTrue(repeated is TransitionDecision.StayedOnTarget)

            time += 1_000L
        }
        assertEquals(20, confirmedCount)

        // Reverse swipe to index 18 -> must not recount
        val reverse = detector.evaluate(
            platform = SupportedPlatform.INSTAGRAM,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            evaluation = SurfaceEvaluation.TargetShortVideo(
                pageKey = "reel_18",
                scrollIndex = 18,
                itemCount = 50,
            ),
            timestampMillis = time + 1_000L,
        )
        assertTrue(reverse is TransitionDecision.StayedOnTarget)

        // Comment scrolling -> excluded surface, does not increment
        val comments = detector.evaluate(
            platform = SupportedPlatform.INSTAGRAM,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            evaluation = SurfaceEvaluation.ExcludedNonTargetSurface("Comments sheet"),
            timestampMillis = time + 2_000L,
        )
        assertEquals(TransitionDecision.LeftTargetSurface, comments)

        // Returning to previously viewed reel_18 after comments -> must not increment
        val backFromComments = detector.evaluate(
            platform = SupportedPlatform.INSTAGRAM,
            eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            evaluation = SurfaceEvaluation.TargetShortVideo(
                pageKey = "reel_18",
                scrollIndex = 18,
                itemCount = 50,
            ),
            timestampMillis = time + 3_000L,
        )
        assertTrue(backFromComments is TransitionDecision.StayedOnTarget)

        // Half swipe / burst within debounce window even with new key -> ignored for counting
        val tooFast = detector.evaluate(
            platform = SupportedPlatform.INSTAGRAM,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            evaluation = SurfaceEvaluation.TargetShortVideo(
                pageKey = "reel_20",
                scrollIndex = 20,
                itemCount = 50,
            ),
            timestampMillis = time - 900L,
        )
        assertTrue(tooFast is TransitionDecision.StayedOnTarget)
    }
}
