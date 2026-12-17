package com.scrollsense.app.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

class PreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val preferencesFlow: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val dailyLimit = (prefs[Keys.DAILY_LIMIT] ?: UserPreferences.DEFAULT_DAILY_LIMIT)
                .coerceIn(UserPreferences.MIN_DAILY_LIMIT, UserPreferences.MAX_DAILY_LIMIT)

            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: ThemeMode.SYSTEM

            UserPreferences(
                dailyLimit = dailyLimit,
                themeMode = themeMode,
            )
        }

    suspend fun updateDailyLimit(limit: Int) {
        val clamped = limit.coerceIn(UserPreferences.MIN_DAILY_LIMIT, UserPreferences.MAX_DAILY_LIMIT)
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_LIMIT] = clamped
        }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    private object Keys {
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
