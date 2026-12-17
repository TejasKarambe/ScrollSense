package com.scrollsense.app.tracking.engine

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.util.DateProvider
import com.scrollsense.app.tracking.adapters.PlatformDetectionAdapter
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShortVideoDetectionEngine @Inject constructor(
    private val eventProcessor: AccessibilityEventProcessor,
    private val adapters: Set<@JvmSuppressWildcards PlatformDetectionAdapter>,
    private val countManager: CountManager,
    private val trackingStateManager: TrackingStateManager,
    private val dateProvider: DateProvider,
) {
    private val detector = VideoTransitionDetector()
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val adapterByPackage = adapters.associateBy { it.platform.packageName }
    private var lastObservedPackage: String? = null
    private var uncertainHideJob: Job? = null

    init {
        trackingStateManager.updateSupportStatuses(
            adapters.associate { it.platform to it.supportStatus }
        )
    }

    fun supportStatuses(): Map<SupportedPlatform, PlatformSupportStatus> {
        return adapters.associate { it.platform to it.supportStatus }
    }

    fun onAccessibilityEvent(
        event: AccessibilityEvent,
        selectedPlatforms: Set<SupportedPlatform>,
        rootNodeProvider: () -> AccessibilityNodeInfo?,
    ) {
        val now = dateProvider.currentTimeMillis()
        val packageName = event.packageName?.toString() ?: return

        if (lastObservedPackage != null && lastObservedPackage != packageName) {
            val previous = lastObservedPackage!!
            detector.onPackageLeft(previous)
            uncertainHideJob?.cancel()
            engineScope.launch {
                countManager.closeActiveSession(now)
            }
        }
        lastObservedPackage = packageName

        val adapter = adapterByPackage[packageName]
        if (adapter == null || adapter.platform !in selectedPlatforms) {
            uncertainHideJob?.cancel()
            trackingStateManager.setActiveTargetPlatform(null)
            return
        }

        if (adapter.supportStatus is PlatformSupportStatus.Unsupported) {
            uncertainHideJob?.cancel()
            trackingStateManager.setActiveTargetPlatform(null)
            return
        }

        val snapshot = eventProcessor.process(
            event = event,
            rootNodeProvider = rootNodeProvider,
            timestampMillis = now,
            pageContainerViewId = adapter.pageContainerViewId,
            pageContainerContentDescription = adapter.pageContainerContentDescription,
            markerContentDescriptions = adapter.markerContentDescriptions,
            stopCaptureBeforeViewId = adapter.stopCaptureBeforeViewId,
            captureTextInPageContainer = adapter.captureTextInPageContainer,
        ) ?: return

        val evaluation = adapter.evaluateSurface(snapshot)
        when (val decision = detector.evaluate(adapter.platform, snapshot.eventType, evaluation, now)) {
            is TransitionDecision.ConfirmedNewVideo -> {
                uncertainHideJob?.cancel()
                trackingStateManager.setActiveTargetPlatform(decision.platform)
                engineScope.launch {
                    countManager.recordConfirmedTransition(
                        platform = decision.platform,
                        timestampMillis = decision.timestampMillis,
                    )
                }
            }
            is TransitionDecision.StayedOnTarget -> {
                uncertainHideJob?.cancel()
                trackingStateManager.setActiveTargetPlatform(decision.platform)
            }
            TransitionDecision.LeftTargetSurface -> {
                uncertainHideJob?.cancel()
                trackingStateManager.setActiveTargetPlatform(null)
                engineScope.launch {
                    countManager.closeActiveSession(now)
                }
            }
            TransitionDecision.Ignored -> {
                // Brief grace period avoids overlay flicker during scroll animations,
                // while clearing reliably if the user navigated to a non-target screen.
                if (trackingStateManager.state.value.activeTargetPlatform != null &&
                    uncertainHideJob?.isActive != true
                ) {
                    uncertainHideJob = engineScope.launch {
                        delay(UNCERTAIN_CLEAR_DELAY_MS)
                        trackingStateManager.setActiveTargetPlatform(null)
                    }
                }
            }
        }
    }

    fun onServiceDisconnected() {
        val now = dateProvider.currentTimeMillis()
        uncertainHideJob?.cancel()
        detector.resetAll()
        lastObservedPackage = null
        engineScope.launch {
            countManager.closeActiveSession(now)
        }
    }

    fun onActiveWindowPackageChanged(currentWindowPackage: String?) {
        val active = trackingStateManager.state.value.activeTargetPlatform ?: return
        if (currentWindowPackage != active.packageName) {
            val now = dateProvider.currentTimeMillis()
            uncertainHideJob?.cancel()
            detector.onPackageLeft(active.packageName)
            lastObservedPackage = null
            engineScope.launch {
                countManager.closeActiveSession(now)
            }
        }
    }

    private companion object {
        const val UNCERTAIN_CLEAR_DELAY_MS = 1_200L
    }
}
