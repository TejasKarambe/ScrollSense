package com.scrollsense.app.tracking

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollsense.app.blocking.BlockingManager
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.notifications.WellbeingNotificationManager
import com.scrollsense.app.overlay.FloatingCounterOverlayManager
import com.scrollsense.app.overlay.RestrictionOverlayManager
import com.scrollsense.app.tracking.engine.ShortVideoDetectionEngine
import com.scrollsense.app.tracking.engine.TrackingStateManager
import com.scrollsense.app.tracking.inspector.AccessibilityInspectorBridge
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import javax.inject.Inject

/**
 * ScrollSense AccessibilityService coordinating package filtering,
 * floating counter overlay lifecycle, debug-only inspection, and the
 * multi-app detection engine.
 */
@AndroidEntryPoint
class ScrollSenseAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var permissionManager: PermissionManager

    @Inject
    lateinit var inspectorBridge: AccessibilityInspectorBridge

    @Inject
    lateinit var detectionEngine: ShortVideoDetectionEngine

    @Inject
    lateinit var trackingStateManager: TrackingStateManager

    @Inject
    lateinit var overlayManager: FloatingCounterOverlayManager

    @Inject
    lateinit var restrictionOverlayManager: RestrictionOverlayManager

    @Inject
    lateinit var blockingManager: BlockingManager

    @Inject
    lateinit var notificationManager: WellbeingNotificationManager

    private var serviceScope: CoroutineScope? = null

    @Volatile
    private var selectedPlatformsCache: Set<SupportedPlatform> = SupportedPlatform.entries.toSet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = WeakReference(this)
        permissionManager.refreshPermissionStatus()
        trackingStateManager.setServiceConnected(true)
        overlayManager.attach(this)
        restrictionOverlayManager.attach(this)

        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        serviceScope = scope

        scope.launch {
            blockingManager.syncLimitAndDateState()
            notificationManager.onAccessibilityConnectionChanged(connected = true)
        }

        scope.launch {
            preferencesRepository.preferences
                .map { it.selectedPlatforms }
                .collectLatest { selectedPlatforms ->
                    selectedPlatformsCache = selectedPlatforms
                    trackingStateManager.updateSelectedPlatforms(selectedPlatforms)
                    applyPackageFilter(selectedPlatforms)
                }
        }

        // Automatically clear active target & hide floating overlay if the user exits
        // a monitored short-video app to Home or another non-monitored app.
        scope.launch {
            trackingStateManager.state
                .map { it.activeTargetPlatform }
                .collectLatest { activePlatform ->
                    while (isActive && activePlatform != null) {
                        delay(ACTIVE_WINDOW_CHECK_INTERVAL_MS)
                        val root = safeRootInActiveWindow()
                        val activePkg = root?.packageName?.toString()
                        safeRecycle(root)
                        if (activePkg != activePlatform.packageName) {
                            detectionEngine.onActiveWindowPackageChanged(activePkg)
                            break
                        }
                    }
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val packageName = event.packageName?.toString() ?: return
        val eventType = event.eventType

        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED
        ) {
            return
        }

        if (SupportedPlatform.entries.any { it.packageName == packageName }) {
            inspectorBridge.onAccessibilityEvent(event) {
                safeRootOrEventSource(event)
            }
        }

        detectionEngine.onAccessibilityEvent(
            event = event,
            selectedPlatforms = selectedPlatformsCache,
            rootNodeProvider = { safeRootOrEventSource(event) },
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlayManager.onConfigurationChanged(this)
    }

    override fun onInterrupt() {
        // No active speech or continuous feedback resources to release.
    }

    override fun onDestroy() {
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        overlayManager.detach()
        restrictionOverlayManager.detach()
        trackingStateManager.setServiceConnected(false)
        detectionEngine.onServiceDisconnected()
        serviceScope?.launch {
            notificationManager.onAccessibilityConnectionChanged(connected = false)
        }
        serviceScope?.cancel()
        serviceScope = null
        permissionManager.refreshPermissionStatus()
        super.onDestroy()
    }

    private fun safeRootInActiveWindow(): AccessibilityNodeInfo? = try {
        rootInActiveWindow
    } catch (_: SecurityException) {
        null
    }

    private fun safeRootOrEventSource(event: AccessibilityEvent): AccessibilityNodeInfo? {
        val eventPackage = event.packageName?.toString()
        safeRootInActiveWindow()?.let { activeRoot ->
            if (isRootCompatibleWithPackage(activeRoot.packageName, eventPackage)) {
                return activeRoot
            }
            safeRecycle(activeRoot)
        }

        safeFindRootInWindows(event, eventPackage)?.let { windowRoot ->
            return windowRoot
        }

        var current: AccessibilityNodeInfo? = try {
            @Suppress("DEPRECATION")
            event.source
        } catch (_: SecurityException) {
            null
        } ?: return null

        if (!isRootCompatibleWithPackage(current?.packageName, eventPackage)) {
            safeRecycle(current)
            return null
        }

        var hops = 0
        while (hops < MAX_PARENT_HOPS) {
            val parent = try {
                current?.parent
            } catch (_: IllegalStateException) {
                null
            } ?: break
            if (parent === current) break
            if (!isRootCompatibleWithPackage(parent.packageName, eventPackage)) {
                safeRecycle(parent)
                break
            }
            safeRecycle(current)
            current = parent
            hops++
        }
        return current
    }

    private fun safeFindRootInWindows(
        event: AccessibilityEvent,
        eventPackage: String?,
    ): AccessibilityNodeInfo? {
        val windowList = try {
            windows
        } catch (_: SecurityException) {
            null
        } ?: return null

        val matchingWindowId = event.windowId
        var packageFallback: AccessibilityNodeInfo? = null
        for (window in windowList) {
            val root = try {
                window.root
            } catch (_: SecurityException) {
                null
            } ?: continue
            if (!isRootCompatibleWithPackage(root.packageName, eventPackage)) {
                safeRecycle(root)
                continue
            }
            if (matchingWindowId > 0 && window.id == matchingWindowId) {
                safeRecycle(packageFallback)
                return root
            }
            if (packageFallback == null) {
                packageFallback = root
            } else {
                safeRecycle(root)
            }
        }
        return packageFallback
    }

    private fun safeRecycle(node: AccessibilityNodeInfo?) {
        if (node != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                @Suppress("DEPRECATION")
                node.recycle()
            } catch (_: IllegalStateException) {
                // Already recycled.
            }
        }
    }

    internal fun applyPackageFilter(selectedPlatforms: Set<SupportedPlatform>) {
        val currentInfo = serviceInfo ?: return
        currentInfo.packageNames = resolvePackageNames(selectedPlatforms)
        serviceInfo = currentInfo
    }

    internal companion object {
        const val NO_PACKAGES_SENTINEL = "com.scrollsense.app.no_selected_packages"
        private const val ACTIVE_WINDOW_CHECK_INTERVAL_MS = 800L
        private const val MAX_PARENT_HOPS = 16

        @Volatile
        private var activeInstance: WeakReference<ScrollSenseAccessibilityService>? = null

        fun requestDisableSelf(): Boolean {
            val service = activeInstance?.get() ?: return false
            service.disableSelf()
            activeInstance = null
            return true
        }

        fun isRootCompatibleWithPackage(
            rootPackage: CharSequence?,
            eventPackage: String?,
        ): Boolean {
            if (eventPackage.isNullOrBlank() || rootPackage == null) return true
            return rootPackage.toString() == eventPackage
        }

        fun resolvePackageNames(selectedPlatforms: Set<SupportedPlatform>): Array<String> {
            // Android treats null or empty packageNames as matching ALL packages;
            // use an inert sentinel package when the user deselects all platforms.
            return if (selectedPlatforms.isEmpty()) {
                arrayOf(NO_PACKAGES_SENTINEL)
            } else {
                selectedPlatforms.map { it.packageName }.toTypedArray()
            }
        }
    }
}
