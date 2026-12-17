package com.scrollsense.app.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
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
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                overlayXFraction = (prefs[Keys.OVERLAY_X_FRACTION]
                    ?: UserPreferences.DEFAULT_OVERLAY_X_FRACTION).coerceIn(0f, 1f),
                overlayYFraction = (prefs[Keys.OVERLAY_Y_FRACTION]
                    ?: UserPreferences.DEFAULT_OVERLAY_Y_FRACTION).coerceIn(0f, 1f),
                lastApproachingNotificationDate = prefs[Keys.LAST_APPROACHING_DATE],
                lastLimitReachedNotificationDate = prefs[Keys.LAST_LIMIT_REACHED_DATE],
                lastSummaryNotificationDate = prefs[Keys.LAST_SUMMARY_DATE],
                lastKnownServiceConnected = prefs[Keys.LAST_KNOWN_SERVICE_CONNECTED],
            )
        }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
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
        dataStore.edit { it[Keys.DAILY_LIMIT] = clamped }
    }

    suspend fun updateDisclosureVersion(version: Int) {
        dataStore.edit { it[Keys.DISCLOSURE_VERSION] = version.coerceAtLeast(0) }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    suspend fun updateFloatingCounterEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.FLOATING_COUNTER_ENABLED] = enabled }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateOverlayPosition(xFraction: Float, yFraction: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.OVERLAY_X_FRACTION] = xFraction.coerceIn(0f, 1f)
            prefs[Keys.OVERLAY_Y_FRACTION] = yFraction.coerceIn(0f, 1f)
        }
    }

    suspend fun updateLastApproachingDate(localDate: String) {
        dataStore.edit { it[Keys.LAST_APPROACHING_DATE] = localDate }
    }

    suspend fun updateLastLimitReachedDate(localDate: String) {
        dataStore.edit { it[Keys.LAST_LIMIT_REACHED_DATE] = localDate }
    }

    suspend fun updateLastSummaryDate(localDate: String) {
        dataStore.edit { it[Keys.LAST_SUMMARY_DATE] = localDate }
    }

    suspend fun updateLastKnownServiceConnected(connected: Boolean) {
        dataStore.edit { it[Keys.LAST_KNOWN_SERVICE_CONNECTED] = connected }
    }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SELECTED_PLATFORMS = stringSetPreferencesKey("selected_platforms")
        val DAILY_LIMIT = intPreferencesKey("daily_limit")
        val DISCLOSURE_VERSION = intPreferencesKey("accessibility_disclosure_version")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FLOATING_COUNTER_ENABLED = booleanPreferencesKey("floating_counter_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val OVERLAY_X_FRACTION = floatPreferencesKey("overlay_x_fraction")
        val OVERLAY_Y_FRACTION = floatPreferencesKey("overlay_y_fraction")
        val LAST_APPROACHING_DATE = stringPreferencesKey("last_approaching_notification_date")
        val LAST_LIMIT_REACHED_DATE = stringPreferencesKey("last_limit_reached_notification_date")
        val LAST_SUMMARY_DATE = stringPreferencesKey("last_summary_notification_date")
        val LAST_KNOWN_SERVICE_CONNECTED = booleanPreferencesKey("last_known_service_connected")
    }
}
