package com.scrollsense.app.data.local.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PreferencesDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(scope: CoroutineScope): PreferencesDataStore {
        val dir = tempFolder.newFolder()
        val file = File(dir, "test_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file },
        )
        return PreferencesDataStore(dataStore)
    }

    @Test
    fun `default preferences match expected baseline`() = runTest {
        val store = createStore(backgroundScope)
        val prefs = store.preferencesFlow.first()

        assertEquals(UserPreferences.DEFAULT_DAILY_LIMIT, prefs.dailyLimit)
        assertFalse(prefs.floatingCounterEnabled)
        assertFalse(prefs.restrictionEnabled)
        assertEquals(SupportedPlatform.entries.toSet(), prefs.enabledPlatforms)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
    }

    @Test
    fun `updates clamp daily limit and persist toggles`() = runTest {
        val store = createStore(backgroundScope)

        store.updateDailyLimit(1_000)
        assertEquals(UserPreferences.MAX_DAILY_LIMIT, store.preferencesFlow.first().dailyLimit)

        store.updateDailyLimit(1)
        assertEquals(UserPreferences.MIN_DAILY_LIMIT, store.preferencesFlow.first().dailyLimit)

        store.updateFloatingCounterEnabled(true)
        store.updateRestrictionEnabled(true)
        store.updatePlatformEnabled(SupportedPlatform.FACEBOOK_REELS, false)
        store.updateThemeMode(ThemeMode.DARK)

        val updated = store.preferencesFlow.first()
        assertTrue(updated.floatingCounterEnabled)
        assertTrue(updated.restrictionEnabled)
        assertFalse(SupportedPlatform.FACEBOOK_REELS in updated.enabledPlatforms)
        assertEquals(ThemeMode.DARK, updated.themeMode)
    }
}
