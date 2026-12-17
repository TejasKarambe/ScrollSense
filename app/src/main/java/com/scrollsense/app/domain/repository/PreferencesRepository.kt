package com.scrollsense.app.domain.repository

import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean)
    suspend fun setDailyLimit(limit: Int)
    suspend fun setAcceptedDisclosureVersion(version: Int)
    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setFloatingCounterEnabled(enabled: Boolean)
}
