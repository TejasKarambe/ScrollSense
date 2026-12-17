package com.scrollsense.app.data.local.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PreferencesDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createStore(scope: CoroutineScope, fileName: String): PreferencesDataStore {
        val dir = tempFolder.newFolder()
        val file = File(dir, fileName)
        val dataStore = PreferenceDataStoreFactory.createWithPath(
            scope = scope,
            produceFile = { file.absolutePath.toPath() },
        )
        return PreferencesDataStore(dataStore)
    }

    @Test
    fun `default preferences match phase 2 baseline`() = runTest {
        val store = createStore(backgroundScope, "defaults.preferences_pb")
        val prefs = store.preferencesFlow.first()

        assertFalse(prefs.onboardingCompleted)
        assertEquals(SupportedPlatform.entries.toSet(), prefs.selectedPlatforms)
        assertEquals(100, prefs.dailyLimit)
        assertEquals(0, prefs.acceptedDisclosureVersion)
        assertFalse(prefs.hasAcceptedCurrentDisclosure)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
        assertFalse(prefs.floatingCounterEnabled)
    }

    @Test
    fun `updates persist onboarding platforms limit disclosure theme and floating counter`() = runTest {
        val store = createStore(backgroundScope, "updates.preferences_pb")

        store.updateOnboardingCompleted(true)
        store.updatePlatformSelected(SupportedPlatform.FACEBOOK, false)
        store.updateDailyLimit(1_000)
        assertEquals(UserPreferences.MAX_DAILY_LIMIT, store.preferencesFlow.first().dailyLimit)

        store.updateDailyLimit(1)
        assertEquals(UserPreferences.MIN_DAILY_LIMIT, store.preferencesFlow.first().dailyLimit)

        store.updateDailyLimit(120)
        store.updateDisclosureVersion(UserPreferences.CURRENT_DISCLOSURE_VERSION)
        store.updateThemeMode(ThemeMode.DARK)
        store.updateFloatingCounterEnabled(true)

        val updated = store.preferencesFlow.first()
        assertTrue(updated.onboardingCompleted)
        assertFalse(SupportedPlatform.FACEBOOK in updated.selectedPlatforms)
        assertTrue(SupportedPlatform.INSTAGRAM in updated.selectedPlatforms)
        assertEquals(120, updated.dailyLimit)
        assertEquals(UserPreferences.CURRENT_DISCLOSURE_VERSION, updated.acceptedDisclosureVersion)
        assertTrue(updated.hasAcceptedCurrentDisclosure)
        assertEquals(ThemeMode.DARK, updated.themeMode)
        assertTrue(updated.floatingCounterEnabled)
    }
}
