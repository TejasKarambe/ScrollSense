package com.scrollsense.app.tracking

import android.content.Context
import android.view.accessibility.AccessibilityManager
import com.scrollsense.app.core.permission.PermissionManager
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface AccessibilityStatusChecker {
    fun checkStatus(): AccessibilityServiceStatus
}

class AndroidAccessibilityStatusChecker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
) : AccessibilityStatusChecker {

    override fun checkStatus(): AccessibilityServiceStatus {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return AccessibilityServiceStatus.Unavailable

        if (!manager.isEnabled && !permissionManager.isAccessibilityEnabled()) {
            return AccessibilityServiceStatus.NotEnabled
        }

        return if (permissionManager.isAccessibilityEnabled()) {
            AccessibilityServiceStatus.Enabled
        } else {
            AccessibilityServiceStatus.NotEnabled
        }
    }
}
