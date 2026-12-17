package com.scrollsense.app.data.local.datastore

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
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
    fun `default preferences match expected baseline`() = runTest {
        val store = createStore(backgroundScope, "defaults.preferences_pb")
        val prefs = store.preferencesFlow.first()

        assertEquals(UserPreferences.DEFAULT_DAILY_LIMIT, prefs.dailyLimit)
        assertEquals(ThemeMode.SYSTEM, prefs.themeMode)
    }

    @Test
    fun `updates clamp daily limit and persist theme mode`() = runTest {
        val store = createStore(backgroundScope, "updates.preferences_pb")

        store.updateDailyLimit(1_000)
        assertEquals(UserPreferences.MAX_DAILY_LIMIT, store.preferencesFlow.first().dailyLimit)

        store.updateDailyLimit(1)
        assertEquals(UserPreferences.MIN_DAILY_LIMIT, store.preferencesFlow.first().dailyLimit)

        store.updateThemeMode(ThemeMode.DARK)
        assertEquals(ThemeMode.DARK, store.preferencesFlow.first().themeMode)

        store.updateThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, store.preferencesFlow.first().themeMode)
    }

    @Test
    fun `application context datastore file path resolves cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val target = context.preferencesDataStoreFile("scrollsense_preferences")
        assertEquals("scrollsense_preferences.preferences_pb", target.name)
    }
}
