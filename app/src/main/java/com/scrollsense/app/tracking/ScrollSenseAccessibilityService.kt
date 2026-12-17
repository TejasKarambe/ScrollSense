package com.scrollsense.app.tracking

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.repository.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * AccessibilityService declaration for Phase 2.
 *
 * Scopes package monitoring strictly to user-selected supported apps.
 * Video event counting is intentionally deferred to the counting phase.
 */
@AndroidEntryPoint
class ScrollSenseAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var preferencesRepository: PreferencesRepository

    @Inject
    lateinit var permissionManager: PermissionManager

    private var serviceScope: CoroutineScope? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        permissionManager.refreshPermissionStatus()

        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        serviceScope = scope

        scope.launch {
            preferencesRepository.preferences
                .map { it.selectedPlatforms }
                .collectLatest { selectedPlatforms ->
                    applyPackageFilter(selectedPlatforms)
                }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Video counting logic will be implemented in the tracking phase.
    }

    override fun onInterrupt() {
        // No active speech or continuous feedback resources to release.
    }

    override fun onDestroy() {
        serviceScope?.cancel()
        serviceScope = null
        permissionManager.refreshPermissionStatus()
        super.onDestroy()
    }

    internal fun applyPackageFilter(selectedPlatforms: Set<SupportedPlatform>) {
        val currentInfo = serviceInfo ?: return
        currentInfo.packageNames = resolvePackageNames(selectedPlatforms)
        serviceInfo = currentInfo
    }

    internal companion object {
        const val NO_PACKAGES_SENTINEL = "com.scrollsense.app.no_selected_packages"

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
