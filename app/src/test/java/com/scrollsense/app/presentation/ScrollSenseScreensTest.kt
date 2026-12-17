package com.scrollsense.app.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.AppSystemInfo
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.model.DevelopmentStatusSummary
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.presentation.home.HomeScreen
import com.scrollsense.app.presentation.home.HomeUiState
import com.scrollsense.app.presentation.onboarding.OnboardingScreen
import com.scrollsense.app.presentation.onboarding.OnboardingStep
import com.scrollsense.app.presentation.onboarding.OnboardingUiState
import com.scrollsense.app.presentation.onboarding.PlatformSelectionItem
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
                    onOpenAccessibilitySettings = {},
                    onAcceptDisclosureAndOpenSettings = {},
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
                    onOpenAccessibilitySettings = {},
                    onAcceptDisclosureAndOpenSettings = {},
                    onNavigateToSettings = {},
                )
            }
        }
        composeRule.onNodeWithText("Something went wrong").assertIsDisplayed()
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
                    uiState = HomeUiState.Ready(summary, UserPreferences()),
                    onRefresh = {},
                    onOpenAccessibilitySettings = {},
                    onAcceptDisclosureAndOpenSettings = {},
                    onNavigateToSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("ScrollSense").assertIsDisplayed()
        composeRule.onNodeWithText("v0.1.0 (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Android 15 (API 35)").assertIsDisplayed()
        composeRule.onNodeWithText("Not enabled").assertIsDisplayed()
        composeRule.onNodeWithText("Initialized (scrollsense.db, v1)").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Open Preferences & Theme"))
        composeRule.onNodeWithText("Open Preferences & Theme").assertIsDisplayed()
    }

    @Test
    fun `onboarding disclosure requires affirmative checkbox and supports not now`() {
        var agreedAndOpened = false
        var declined = false

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                OnboardingScreen(
                    uiState = OnboardingUiState(
                        step = OnboardingStep.ACCESSIBILITY_DISCLOSURE,
                        platformItems = SupportedPlatform.entries.map {
                            PlatformSelectionItem(it, isInstalled = true, isSelected = true)
                        },
                        disclosureAcknowledged = false,
                        isAccessibilityEnabled = false,
                    ),
                    onNextStep = {},
                    onPreviousStep = {},
                    onTogglePlatform = { _, _ -> },
                    onAdjustDailyLimit = {},
                    onSetDailyLimit = {},
                    onDisclosureAcknowledgedChanged = {},
                    onAcceptDisclosureAndOpenSettings = { agreedAndOpened = true },
                    onNotNow = { declined = true },
                    onFinishOnboarding = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Agree & Open Accessibility Settings"))
        composeRule.onNodeWithText("Agree & Open Accessibility Settings").assertIsNotEnabled()
        composeRule.onNodeWithText("Not Now").performClick()
        assertTrue(declined)
        assertEquals(false, agreedAndOpened)
    }

    @Test
    fun `onboarding disclosure enables action when acknowledged`() {
        var agreedAndOpened = false

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                OnboardingScreen(
                    uiState = OnboardingUiState(
                        step = OnboardingStep.ACCESSIBILITY_DISCLOSURE,
                        platformItems = SupportedPlatform.entries.map {
                            PlatformSelectionItem(it, isInstalled = true, isSelected = true)
                        },
                        disclosureAcknowledged = true,
                        isAccessibilityEnabled = false,
                    ),
                    onNextStep = {},
                    onPreviousStep = {},
                    onTogglePlatform = { _, _ -> },
                    onAdjustDailyLimit = {},
                    onSetDailyLimit = {},
                    onDisclosureAcknowledgedChanged = {},
                    onAcceptDisclosureAndOpenSettings = { agreedAndOpened = true },
                    onNotNow = {},
                    onFinishOnboarding = {},
                )
            }
        }

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Agree & Open Accessibility Settings"))
        composeRule.onNodeWithText("Agree & Open Accessibility Settings")
            .assertIsEnabled()
            .performClick()
        assertTrue(agreedAndOpened)
    }

    @Test
    fun `settings screen adjusts limit selects dark theme and toggles floating counter`() {
        var limitDelta = 0
        var selectedTheme: ThemeMode? = null
        var floatingToggled = false

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    uiState = SettingsUiState(
                        isLoading = false,
                        preferences = UserPreferences(dailyLimit = 100, themeMode = ThemeMode.LIGHT),
                        platformItems = SupportedPlatform.entries.map {
                            PlatformSelectionItem(it, isInstalled = false, isSelected = true)
                        },
                    ),
                    onAdjustDailyLimit = { limitDelta = it },
                    onPlatformToggled = { _, _ -> },
                    onFloatingCounterToggled = { floatingToggled = it },
                    onThemeModeSelected = { selectedTheme = it },
                    onOpenAccessibilitySettings = {},
                    onRevisitOnboarding = {},
                )
            }
        }

        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        composeRule.onNodeWithText("+10").performClick()
        assertEquals(10, limitDelta)

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Floating counter preference"))
        composeRule.onNodeWithContentDescription("Floating counter preference").performClick()
        assertTrue(floatingToggled)
    }
}
