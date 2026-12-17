package com.scrollsense.app.blocking

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.scrollsense.app.blocking.model.BlockingConfig
import com.scrollsense.app.blocking.model.PersistedRestrictionState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.SupportedPlatform
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

data class BlockingPreferencesSnapshot(
    val config: BlockingConfig,
    val restrictionState: PersistedRestrictionState,
)

class BlockingPreferencesStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val snapshotFlow: Flow<BlockingPreferencesSnapshot> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val restrictedPlatforms = prefs[Keys.RESTRICTED_PLATFORMS]
                ?.mapNotNull { name -> SupportedPlatform.entries.firstOrNull { it.name == name } }
                ?.toSet()
                ?: SupportedPlatform.entries.toSet()

            val unlockMode = prefs[Keys.UNLOCK_MODE]
                ?.let { name -> UnlockMode.entries.firstOrNull { it.name == name } }
                ?: UnlockMode.TASK_ARITHMETIC

            val cooldownMinutes = (prefs[Keys.COOLDOWN_MINUTES] ?: BlockingConfig.DEFAULT_COOLDOWN_MINUTES)
                .coerceIn(BlockingConfig.MIN_COOLDOWN_MINUTES, BlockingConfig.MAX_COOLDOWN_MINUTES)

            BlockingPreferencesSnapshot(
                config = BlockingConfig(
                    restrictionEnabled = prefs[Keys.RESTRICTION_ENABLED] ?: false,
                    restrictedPlatforms = restrictedPlatforms,
                    unlockMode = unlockMode,
                    cooldownMinutes = cooldownMinutes,
                ),
                restrictionState = PersistedRestrictionState(
                    limitReachedDate = prefs[Keys.LIMIT_REACHED_DATE],
                    lastTriggeredTransitionTimestamp = prefs[Keys.LAST_TRIGGERED_TRANSITION_TS],
                    temporaryUnlockElapsedDeadlineMillis = prefs[Keys.TEMP_UNLOCK_ELAPSED_DEADLINE],
                    temporaryUnlockWallDeadlineMillis = prefs[Keys.TEMP_UNLOCK_WALL_DEADLINE],
                    cooldownUntilWallMillis = prefs[Keys.COOLDOWN_UNTIL_WALL],
                    strictModeEndTimestampMillis = prefs[Keys.STRICT_MODE_END_WALL],
                    manualUnlockedDate = prefs[Keys.MANUAL_UNLOCKED_DATE],
                ),
            )
        }

    suspend fun setRestrictionEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.RESTRICTION_ENABLED] = enabled }
    }

    suspend fun setRestrictedPlatform(platform: SupportedPlatform, restricted: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.RESTRICTED_PLATFORMS]
                ?: SupportedPlatform.entries.map { it.name }.toSet()
            prefs[Keys.RESTRICTED_PLATFORMS] = if (restricted) {
                current + platform.name
            } else {
                current - platform.name
            }
        }
    }

    suspend fun setUnlockMode(mode: UnlockMode) {
        dataStore.edit { it[Keys.UNLOCK_MODE] = mode.name }
    }

    suspend fun setCooldownMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(
            BlockingConfig.MIN_COOLDOWN_MINUTES,
            BlockingConfig.MAX_COOLDOWN_MINUTES,
        )
        dataStore.edit { it[Keys.COOLDOWN_MINUTES] = clamped }
    }

    suspend fun persistLimitReached(localDate: String, transitionTimestampMillis: Long) {
        dataStore.edit { prefs ->
            prefs[Keys.LIMIT_REACHED_DATE] = localDate
            prefs[Keys.LAST_TRIGGERED_TRANSITION_TS] = transitionTimestampMillis
        }
    }

    suspend fun clearLimitReachedState() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.LIMIT_REACHED_DATE)
            prefs.remove(Keys.TEMP_UNLOCK_ELAPSED_DEADLINE)
            prefs.remove(Keys.TEMP_UNLOCK_WALL_DEADLINE)
            prefs.remove(Keys.COOLDOWN_UNTIL_WALL)
            prefs.remove(Keys.MANUAL_UNLOCKED_DATE)
        }
    }

    suspend fun persistManualUnlockedDate(localDate: String?) {
        dataStore.edit { prefs ->
            if (localDate != null) {
                prefs[Keys.MANUAL_UNLOCKED_DATE] = localDate
            } else {
                prefs.remove(Keys.MANUAL_UNLOCKED_DATE)
            }
        }
    }

    suspend fun persistTemporaryUnlock(
        elapsedDeadlineMillis: Long,
        wallDeadlineMillis: Long,
        cooldownUntilWallMillis: Long?,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.TEMP_UNLOCK_ELAPSED_DEADLINE] = elapsedDeadlineMillis
            prefs[Keys.TEMP_UNLOCK_WALL_DEADLINE] = wallDeadlineMillis
            if (cooldownUntilWallMillis != null) {
                prefs[Keys.COOLDOWN_UNTIL_WALL] = cooldownUntilWallMillis
            } else {
                prefs.remove(Keys.COOLDOWN_UNTIL_WALL)
            }
        }
    }

    suspend fun clearTemporaryUnlock() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.TEMP_UNLOCK_ELAPSED_DEADLINE)
            prefs.remove(Keys.TEMP_UNLOCK_WALL_DEADLINE)
        }
    }

    suspend fun persistStrictModeEnd(endTimestampMillis: Long?) {
        dataStore.edit { prefs ->
            if (endTimestampMillis != null) {
                prefs[Keys.STRICT_MODE_END_WALL] = endTimestampMillis
            } else {
                prefs.remove(Keys.STRICT_MODE_END_WALL)
            }
        }
    }

    private object Keys {
        val RESTRICTION_ENABLED = booleanPreferencesKey("blocking_restriction_enabled")
        val RESTRICTED_PLATFORMS = stringSetPreferencesKey("blocking_restricted_platforms")
        val UNLOCK_MODE = stringPreferencesKey("blocking_unlock_mode")
        val COOLDOWN_MINUTES = intPreferencesKey("blocking_cooldown_minutes")
        val LIMIT_REACHED_DATE = stringPreferencesKey("blocking_limit_reached_date")
        val LAST_TRIGGERED_TRANSITION_TS = longPreferencesKey("blocking_last_triggered_transition_ts")
        val TEMP_UNLOCK_ELAPSED_DEADLINE = longPreferencesKey("blocking_temp_unlock_elapsed_deadline")
        val TEMP_UNLOCK_WALL_DEADLINE = longPreferencesKey("blocking_temp_unlock_wall_deadline")
        val COOLDOWN_UNTIL_WALL = longPreferencesKey("blocking_cooldown_until_wall")
        val STRICT_MODE_END_WALL = longPreferencesKey("blocking_strict_mode_end_wall")
        val MANUAL_UNLOCKED_DATE = stringPreferencesKey("blocking_manual_unlocked_date")
    }
}
