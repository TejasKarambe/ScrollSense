package com.scrollsense.app.core.permission

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.scrollsense.app.tracking.ScrollSenseAccessibilityService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

interface PermissionManager {
    val isAccessibilityEnabledFlow: StateFlow<Boolean>
    fun isAccessibilityEnabled(): Boolean
    fun openAccessibilitySettings(): Boolean
    fun disableAccessibilityService(): Boolean
    fun refreshPermissionStatus()
}

@Singleton
class AndroidPermissionManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : PermissionManager {

    private val expectedComponent = ComponentName(
        context,
        ScrollSenseAccessibilityService::class.java,
    )

    private val _isAccessibilityEnabledFlow = MutableStateFlow(checkAccessibilityEnabled())
    override val isAccessibilityEnabledFlow: StateFlow<Boolean> =
        _isAccessibilityEnabledFlow.asStateFlow()

    override fun isAccessibilityEnabled(): Boolean {
        val enabled = checkAccessibilityEnabled()
        _isAccessibilityEnabledFlow.value = enabled
        return enabled
    }

    override fun openAccessibilitySettings(): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    override fun disableAccessibilityService(): Boolean {
        val disabled = ScrollSenseAccessibilityService.requestDisableSelf()
        refreshPermissionStatus()
        return disabled
    }

    override fun refreshPermissionStatus() {
        _isAccessibilityEnabledFlow.value = checkAccessibilityEnabled()
    }

    private fun checkAccessibilityEnabled(): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val enabledViaManager = manager
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { info ->
                val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
                serviceInfo.packageName == expectedComponent.packageName &&
                    serviceInfo.name == expectedComponent.className
            } == true

        if (enabledViaManager) return true

        val accessibilityEnabled = Settings.Secure.getInt(
            context.contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED,
            0,
        ) == 1
        if (!accessibilityEnabled) return false

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()

        val shortName = expectedComponent.flattenToShortString()
        val fullName = expectedComponent.flattenToString()
        return enabledServices.split(':').any { entry ->
            entry.equals(shortName, ignoreCase = true) ||
                entry.equals(fullName, ignoreCase = true)
        }
    }
}
