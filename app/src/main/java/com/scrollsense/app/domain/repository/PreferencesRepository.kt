package com.scrollsense.app.domain.repository

import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setDailyLimit(limit: Int)
    suspend fun setThemeMode(themeMode: ThemeMode)
}
