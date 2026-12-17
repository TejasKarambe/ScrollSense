package com.scrollsense.app.domain.model

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val selectedPlatforms: Set<SupportedPlatform> = SupportedPlatform.entries.toSet(),
    val dailyLimit: Int = DEFAULT_DAILY_LIMIT,
    val acceptedDisclosureVersion: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val floatingCounterEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val overlayXFraction: Float = DEFAULT_OVERLAY_X_FRACTION,
    val overlayYFraction: Float = DEFAULT_OVERLAY_Y_FRACTION,
    val lastApproachingNotificationDate: String? = null,
    val lastLimitReachedNotificationDate: String? = null,
    val lastSummaryNotificationDate: String? = null,
    val lastKnownServiceConnected: Boolean? = null,
) {
    val hasAcceptedCurrentDisclosure: Boolean
        get() = acceptedDisclosureVersion >= CURRENT_DISCLOSURE_VERSION

    companion object {
        const val DEFAULT_DAILY_LIMIT = 100
        const val MIN_DAILY_LIMIT = 5
        const val MAX_DAILY_LIMIT = 500
        const val CURRENT_DISCLOSURE_VERSION = 1
        const val DEFAULT_OVERLAY_X_FRACTION = 0.80f
        const val DEFAULT_OVERLAY_Y_FRACTION = 0.28f
    }
}
