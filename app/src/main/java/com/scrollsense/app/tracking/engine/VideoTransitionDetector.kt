package com.scrollsense.app.tracking.engine

import android.view.accessibility.AccessibilityEvent
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.tracking.adapters.SurfaceEvaluation

sealed interface TransitionDecision {
    data class ConfirmedNewVideo(
        val platform: SupportedPlatform,
        val timestampMillis: Long,
    ) : TransitionDecision

    data class StayedOnTarget(val platform: SupportedPlatform) : TransitionDecision
    data object LeftTargetSurface : TransitionDecision
    data object Ignored : TransitionDecision
}

/**
 * Pure deterministic state machine preventing duplicate video counts across:
 * - Repeated accessibility events
 * - Half swipes
 * - Reverse swipes
 * - Screen rotation / relayout events
 * - Comment scrolling & sub-screen transitions
 * - App backgrounding & returning to previously viewed videos
 */
class VideoTransitionDetector(
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
) {
    private var activePlatform: SupportedPlatform? = null
    private var maxObservedIndexByPlatform = mutableMapOf<SupportedPlatform, Int>()
    private var seenKeysByPlatform = mutableMapOf<SupportedPlatform, LinkedHashSet<String>>()
    private var lastCountedTimestampByPlatform = mutableMapOf<SupportedPlatform, Long>()
    private var lastActiveKey: String? = null

    fun evaluate(
        platform: SupportedPlatform,
        eventType: Int,
        evaluation: SurfaceEvaluation,
        timestampMillis: Long,
    ): TransitionDecision {
        return when (evaluation) {
            is SurfaceEvaluation.ExcludedNonTargetSurface -> {
                if (activePlatform == platform) {
                    activePlatform = null
                }
                TransitionDecision.LeftTargetSurface
            }

            SurfaceEvaluation.Uncertain -> {
                if (activePlatform == platform) {
                    activePlatform = null
                }
                TransitionDecision.Ignored
            }

            is SurfaceEvaluation.TargetShortVideo -> {
                handleTargetSurface(
                    platform = platform,
                    eventType = eventType,
                    evaluation = evaluation,
                    timestampMillis = timestampMillis,
                )
            }
        }
    }

    fun onPackageLeft(packageName: String) {
        if (activePlatform?.packageName == packageName) {
            activePlatform = null
        }
    }

    fun resetAll() {
        activePlatform = null
        maxObservedIndexByPlatform.clear()
        seenKeysByPlatform.clear()
        lastCountedTimestampByPlatform.clear()
        lastActiveKey = null
    }

    private fun handleTargetSurface(
        platform: SupportedPlatform,
        eventType: Int,
        evaluation: SurfaceEvaluation.TargetShortVideo,
        timestampMillis: Long,
    ): TransitionDecision {
        val wasActive = activePlatform == platform
        activePlatform = platform

        val scrollIndex = evaluation.scrollIndex
        val pageKey = evaluation.pageKey ?: scrollIndex?.let { "${platform.name}:$it" }

        // If neither index nor pageKey exists, confirm surface visibility without incrementing.
        if (pageKey == null) {
            return TransitionDecision.StayedOnTarget(platform)
        }

        val seenKeys = seenKeysByPlatform.getOrPut(platform) { LinkedHashSet() }
        val lastTimestamp = lastCountedTimestampByPlatform[platform]

        // Same active page / rotation / repeated layout content events
        if (wasActive && pageKey == lastActiveKey) {
            return TransitionDecision.StayedOnTarget(platform)
        }

        // Reverse swipe or returning to an already-viewed video in this session
        val currentMaxIndex = maxObservedIndexByPlatform[platform] ?: -1
        if (scrollIndex != null && scrollIndex <= currentMaxIndex) {
            lastActiveKey = pageKey
            return TransitionDecision.StayedOnTarget(platform)
        }
        if (pageKey in seenKeys) {
            lastActiveKey = pageKey
            return TransitionDecision.StayedOnTarget(platform)
        }

        // For non-entry scroll events without a container page key, ignore content-changed bursts
        if (wasActive &&
            eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            scrollIndex == null &&
            evaluation.pageKey == null
        ) {
            return TransitionDecision.StayedOnTarget(platform)
        }

        if (lastTimestamp != null && timestampMillis - lastTimestamp < debounceMillis) {
            lastActiveKey = pageKey
            return TransitionDecision.StayedOnTarget(platform)
        }

        // Confirmed forward transition to a new video page
        if (scrollIndex != null && scrollIndex > currentMaxIndex) {
            maxObservedIndexByPlatform[platform] = scrollIndex
        }
        seenKeys.add(pageKey)
        if (seenKeys.size > MAX_SEEN_KEYS_PER_PLATFORM) {
            val iterator = seenKeys.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
        lastActiveKey = pageKey
        lastCountedTimestampByPlatform[platform] = timestampMillis

        return TransitionDecision.ConfirmedNewVideo(
            platform = platform,
            timestampMillis = timestampMillis,
        )
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MILLIS = 450L
        const val MAX_SEEN_KEYS_PER_PLATFORM = 1_000
    }
}
