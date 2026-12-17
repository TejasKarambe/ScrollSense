package com.scrollsense.app.tracking

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

interface AccessibilityStatusChecker {
    fun checkStatus(): AccessibilityServiceStatus
}

class AndroidAccessibilityStatusChecker @Inject constructor(
    @ApplicationContext private val context: Context,
) : AccessibilityStatusChecker {

    override fun checkStatus(): AccessibilityServiceStatus {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return AccessibilityServiceStatus.Unavailable

        val enabledServices = manager.getEnabledAccessibilityServiceList(
            AccessibilityServiceInfo.FEEDBACK_ALL_MASK
        )
        val isOwnServiceEnabled = enabledServices.any { info ->
            info.resolveInfo?.serviceInfo?.packageName == context.packageName
        }

        return if (isOwnServiceEnabled) {
            AccessibilityServiceStatus.Enabled
        } else {
            AccessibilityServiceStatus.NotEnabled
        }
    }
}
