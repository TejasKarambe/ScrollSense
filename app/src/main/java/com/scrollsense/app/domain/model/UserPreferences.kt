package com.scrollsense.app.domain.model

data class UserPreferences(
    val dailyLimit: Int = DEFAULT_DAILY_LIMIT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    companion object {
        const val DEFAULT_DAILY_LIMIT = 40
        const val MIN_DAILY_LIMIT = 5
        const val MAX_DAILY_LIMIT = 500
    }
}
