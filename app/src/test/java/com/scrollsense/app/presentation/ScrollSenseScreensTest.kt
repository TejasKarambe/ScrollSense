package com.scrollsense.app.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.AppSystemInfo
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.model.DevelopmentStatusSummary
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.presentation.home.HomeScreen
import com.scrollsense.app.presentation.home.HomeUiState
import com.scrollsense.app.presentation.settings.SettingsScreen
import com.scrollsense.app.presentation.settings.SettingsUiState
import com.scrollsense.app.presentation.theme.ScrollSenseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class ScrollSenseScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `home screen renders loading and error states with retry`() {
        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = HomeUiState.Loading,
                    onRefresh = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.onNodeWithText("Checking system status...").assertIsDisplayed()
    }

    @Test
    fun `home screen error state triggers retry callback`() {
        var retried = false
        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    uiState = HomeUiState.Error("DB failed"),
                    onRefresh = { retried = true },
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.onNodeWithText("Something went wrong").assertIsDisplayed()
        composeRule.onNodeWithText("DB failed").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun `home screen ready state renders system and database status`() {
        val summary = DevelopmentStatusSummary(
            systemInfo = AppSystemInfo(
                appVersionName = "0.1.0",
                appVersionCode = 1,
                androidRelease = "15",
                apiLevel = 35,
                deviceModel = "Pixel",
            ),
            accessibilityStatus = AccessibilityServiceStatus.NotEnabled,
            databaseStatus = DatabaseInitStatus.Initialized(1, "scrollsense.db"),
            overlayPermissionGranted = false,
            notificationsEnabled = true,
        )

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = HomeUiState.Ready(summary),
                    onRefresh = {},
                    onNavigateToSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("ScrollSense").assertIsDisplayed()
        composeRule.onNodeWithText("v0.1.0 (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Android 15 (API 35)").assertIsDisplayed()
        composeRule.onNodeWithText("Not enabled (Phase 2)").assertIsDisplayed()
        composeRule.onNodeWithText("Initialized (scrollsense.db, v1)").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Open Preferences & Theme"))
        composeRule.onNodeWithText("Open Preferences & Theme").assertIsDisplayed()
    }

    @Test
    fun `settings screen adjusts limit and selects dark theme`() {
        var limitDelta = 0
        var selectedTheme: ThemeMode? = null

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    uiState = SettingsUiState(
                        isLoading = false,
                        preferences = UserPreferences(dailyLimit = 40, themeMode = ThemeMode.LIGHT),
                    ),
                    onAdjustDailyLimit = { limitDelta = it },
                    onThemeModeSelected = { selectedTheme = it },
                )
            }
        }

        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        composeRule.onNodeWithText("+5").performClick()
        assertEquals(5, limitDelta)
    }
}
