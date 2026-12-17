package com.scrollsense.app.data.repository

import com.scrollsense.app.data.local.datastore.PreferencesDataStore
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DataStorePreferencesRepository @Inject constructor(
    private val preferencesDataStore: PreferencesDataStore,
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = preferencesDataStore.preferencesFlow

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        preferencesDataStore.updateOnboardingCompleted(completed)
    }

    override suspend fun setPlatformSelected(platform: SupportedPlatform, selected: Boolean) {
        preferencesDataStore.updatePlatformSelected(platform, selected)
    }

    override suspend fun setDailyLimit(limit: Int) {
        preferencesDataStore.updateDailyLimit(limit)
    }

    override suspend fun setAcceptedDisclosureVersion(version: Int) {
        preferencesDataStore.updateDisclosureVersion(version)
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        preferencesDataStore.updateThemeMode(themeMode)
    }

    override suspend fun setFloatingCounterEnabled(enabled: Boolean) {
        preferencesDataStore.updateFloatingCounterEnabled(enabled)
    }

    override suspend fun setNotificationsEnabled(enabled: Boolean) {
        preferencesDataStore.updateNotificationsEnabled(enabled)
    }

    override suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {
        preferencesDataStore.updateOverlayPosition(xFraction, yFraction)
    }

    override suspend fun markApproachingNotified(localDate: String) {
        preferencesDataStore.updateLastApproachingDate(localDate)
    }

    override suspend fun markLimitReachedNotified(localDate: String) {
        preferencesDataStore.updateLastLimitReachedDate(localDate)
    }

    override suspend fun markSummaryNotified(localDate: String) {
        preferencesDataStore.updateLastSummaryDate(localDate)
    }

    override suspend fun setLastKnownServiceConnected(connected: Boolean) {
        preferencesDataStore.updateLastKnownServiceConnected(connected)
    }
}
