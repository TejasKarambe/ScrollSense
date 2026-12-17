package com.scrollsense.app.domain.model

data class AppSystemInfo(
    val appVersionName: String,
    val appVersionCode: Int,
    val androidRelease: String,
    val apiLevel: Int,
    val deviceModel: String,
)

sealed interface AccessibilityServiceStatus {
    data object NotEnabled : AccessibilityServiceStatus
    data object Enabled : AccessibilityServiceStatus
    data object Unavailable : AccessibilityServiceStatus
}

sealed interface DatabaseInitStatus {
    data class Initialized(
        val schemaVersion: Int,
        val databaseName: String,
    ) : DatabaseInitStatus

    data class Failed(
        val reason: String,
    ) : DatabaseInitStatus
}

data class DevelopmentStatusSummary(
    val systemInfo: AppSystemInfo,
    val accessibilityStatus: AccessibilityServiceStatus,
    val databaseStatus: DatabaseInitStatus,
    val overlayPermissionGranted: Boolean,
    val notificationsEnabled: Boolean,
)
