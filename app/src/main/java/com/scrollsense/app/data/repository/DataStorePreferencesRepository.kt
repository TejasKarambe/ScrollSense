package com.scrollsense.app.data.repository

import com.scrollsense.app.data.local.datastore.PreferencesDataStore
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DataStorePreferencesRepository @Inject constructor(
    private val preferencesDataStore: PreferencesDataStore,
) : PreferencesRepository {

    override val preferences: Flow<UserPreferences> = preferencesDataStore.preferencesFlow

    override suspend fun setDailyLimit(limit: Int) {
        preferencesDataStore.updateDailyLimit(limit)
    }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        preferencesDataStore.updateThemeMode(themeMode)
    }
}
