package com.scrollsense.app.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.scrollsense.app.domain.model.SupportedPlatform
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
            val selectedPlatforms = prefs[Keys.SELECTED_PLATFORMS]
                ?.mapNotNull { name -> SupportedPlatform.entries.firstOrNull { it.name == name } }
                ?.toSet()
                ?: SupportedPlatform.entries.toSet()

            val dailyLimit = (prefs[Keys.DAILY_LIMIT] ?: UserPreferences.DEFAULT_DAILY_LIMIT)
                .coerceIn(UserPreferences.MIN_DAILY_LIMIT, UserPreferences.MAX_DAILY_LIMIT)

            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: ThemeMode.SYSTEM

            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                selectedPlatforms = selectedPlatforms,
                dailyLimit = dailyLimit,
                acceptedDisclosureVersion = prefs[Keys.DISCLOSURE_VERSION] ?: 0,
                themeMode = themeMode,
                floatingCounterEnabled = prefs[Keys.FLOATING_COUNTER_ENABLED] ?: false,
            )
        }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun updatePlatformSelected(platform: SupportedPlatform, selected: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.SELECTED_PLATFORMS]
                ?: SupportedPlatform.entries.map { it.name }.toSet()
            prefs[Keys.SELECTED_PLATFORMS] = if (selected) {
                current + platform.name
            } else {
                current - platform.name
            }
        }
    }

    suspend fun updateDailyLimit(limit: Int) {
        val clamped = limit.coerceIn(UserPreferences.MIN_DAILY_LIMIT, UserPreferences.MAX_DAILY_LIMIT)
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_LIMIT] = clamped
        }
    }

    suspend fun updateDisclosureVersion(version: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DISCLOSURE_VERSION] = version.coerceAtLeast(0)
        }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun updateFloatingCounterEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.FLOATING_COUNTER_ENABLED] = enabled
        }
    }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SELECTED_PLATFORMS = stringSetPreferencesKey("selected_platforms")
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val DISCLOSURE_VERSION = intPreferencesKey("accessibility_disclosure_version")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FLOATING_COUNTER_ENABLED = booleanPreferencesKey("floating_counter_enabled")
    }
}
