package com.scrollsense.app.presentation

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.scrollsense.app.blocking.ArithmeticProblem
import com.scrollsense.app.blocking.UnlockTaskChallenge
import com.scrollsense.app.blocking.model.BlockingConfig
import com.scrollsense.app.blocking.model.BlockingEvaluationState
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.BrainState
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.domain.usecase.StreakResult
import com.scrollsense.app.presentation.blocking.LimitsScreen
import com.scrollsense.app.presentation.blocking.LimitsUiState
import com.scrollsense.app.presentation.blocking.UnlockTaskScreen
import com.scrollsense.app.presentation.blocking.UnlockTaskUiState
import com.scrollsense.app.presentation.home.HomeScreen
import com.scrollsense.app.presentation.home.HomeUiState
import com.scrollsense.app.presentation.home.PlatformBreakdownItem
import com.scrollsense.app.presentation.home.TrackingBannerStatus
import com.scrollsense.app.presentation.onboarding.OnboardingScreen
import com.scrollsense.app.presentation.onboarding.OnboardingStep
import com.scrollsense.app.presentation.onboarding.OnboardingUiState
import com.scrollsense.app.presentation.onboarding.PlatformSelectionItem
import com.scrollsense.app.presentation.settings.SettingsPlatformRow
import com.scrollsense.app.presentation.settings.SettingsScreen
import com.scrollsense.app.presentation.settings.SettingsUiState
import com.scrollsense.app.presentation.stats.DailySeriesPoint
import com.scrollsense.app.presentation.stats.StatsPeriod
import com.scrollsense.app.presentation.stats.StatsScreen
import com.scrollsense.app.presentation.stats.StatsUiState
import com.scrollsense.app.presentation.theme.ScrollSenseTheme
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class ScrollSenseScreensTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `home screen renders dashboard brain state progress and breakdown`() {
        var disabledForPayments = false
        val state = HomeUiState(
            isLoading = false,
            currentDate = LocalDate.of(2026, 12, 17),
            todayCount = 65,
            dailyLimit = 100,
            brainState = BrainState.TIRED,
            measuredSessionDurationMillis = 120_000L,
            trackingStatus = TrackingBannerStatus.CONNECTED,
            isAccessibilityEnabled = true,
            platformBreakdown = listOf(
                PlatformBreakdownItem(
                    platform = SupportedPlatform.INSTAGRAM,
                    count = 65,
                    isSelected = true,
                    supportStatus = PlatformSupportStatus.Supported,
                ),
                PlatformBreakdownItem(
                    platform = SupportedPlatform.YOUTUBE,
                    count = 0,
                    isSelected = true,
                    supportStatus = PlatformSupportStatus.Unsupported("Pending device confirmation"),
                ),
            ),
        )

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state,
                    onOpenAccessibilitySettings = {},
                    onDisableAccessibilityForPayments = { disabledForPayments = true },
                    onAcceptDisclosureAndOpenSettings = {},
                    onNavigateToSettings = {},
                )
            }
        }

        composeRule.onNodeWithText("ScrollSense").assertIsDisplayed()
        composeRule.onNodeWithText("65").assertIsDisplayed()
        composeRule.onNodeWithText("videos today • Tired").assertIsDisplayed()
        composeRule.onNodeWithText("35 videos").assertIsDisplayed()
        composeRule.onNodeWithText("2m 0s").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Service connected"))
        composeRule.onNodeWithText("Service connected").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Turn Off Tracking (for Payments)"))
        composeRule.onNodeWithText("Turn Off Tracking (for Payments)").performClick()
        assertTrue(disabledForPayments)
        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Unsupported: Pending device confirmation"))
        composeRule.onNodeWithText("Unsupported: Pending device confirmation").assertIsDisplayed()
    }

    @Test
    fun `stats screen switches periods and shows empty history honestly`() {
        var selectedPeriod: StatsPeriod? = null
        val state = StatsUiState(
            isLoading = false,
            selectedPeriod = StatsPeriod.WEEK,
            dailyLimit = 100,
            totalVideos = 0,
            trackedDaysCount = 0,
            dailySeries = listOf(DailySeriesPoint(LocalDate.of(2026, 12, 17), 0, false)),
            platformBreakdown = SupportedPlatform.entries.associateWith { 0 },
            streak = StreakResult(0, 0),
        )

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.DARK) {
                StatsScreen(
                    uiState = state,
                    onSelectPeriod = { selectedPeriod = it },
                )
            }
        }

        composeRule.onAllNodesWithText("0 days", useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithText("No tracked history in the past 7 days.").assertIsDisplayed()
        composeRule.onNodeWithText("Month").performClick()
        assertEquals(StatsPeriod.MONTH, selectedPeriod)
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
                        platformRows = SupportedPlatform.entries.map {
                            SettingsPlatformRow(
                                item = PlatformSelectionItem(it, isInstalled = false, isSelected = true),
                                supportStatus = PlatformSupportStatus.Unsupported("Pending"),
                            )
                        },
                    ),
                    onAdjustDailyLimit = { limitDelta = it },
                    onPlatformToggled = { _, _ -> },
                    onFloatingCounterToggled = { floatingToggled = it },
                    onNotificationsToggled = {},
                    onThemeModeSelected = { selectedTheme = it },
                    onOpenAccessibilitySettings = {},
                    onDisableAccessibilityService = {},
                    onRevisitOnboarding = {},
                    onExportToUri = {},
                    onRefreshPermissions = {},
                )
            }
        }

        composeRule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, selectedTheme)

        composeRule.onNodeWithText("+10").performClick()
        assertEquals(10, limitDelta)

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Floating counter bubble"))
        composeRule.onNodeWithContentDescription("Floating counter bubble").performClick()
        assertTrue(floatingToggled)
    }

    @Test
    fun `limits screen renders strict mode timer and restriction controls`() {
        var strictStarted = false
        var selectedMode: UnlockMode? = null

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                LimitsScreen(
                    uiState = LimitsUiState(
                        isLoading = false,
                        evaluation = BlockingEvaluationState(
                            config = BlockingConfig(
                                restrictionEnabled = true,
                                unlockMode = UnlockMode.TASK_ARITHMETIC,
                                cooldownMinutes = 5,
                            ),
                            todayCount = 100,
                            dailyLimit = 100,
                            isLimitReachedToday = true,
                            warningMessage = "Daily limit reached.",
                        ),
                        platformSupportStatuses = mapOf(
                            SupportedPlatform.YOUTUBE to PlatformSupportStatus.Supported,
                            SupportedPlatform.INSTAGRAM to PlatformSupportStatus.Unsupported("Pending logs"),
                        ),
                        selectedStrictDurationMinutes = 30,
                    ),
                    onRestrictionEnabledChanged = {},
                    onAdjustDailyLimit = {},
                    onRestrictedPlatformChanged = { _, _ -> },
                    onUnlockModeSelected = { selectedMode = it },
                    onCooldownMinutesSelected = {},
                    onStrictDurationSelected = {},
                    onStartStrictMode = { strictStarted = true },
                    onManualUnlock = {},
                    onOpenUnlockTask = {},
                )
            }
        }

        composeRule.onNodeWithText("Limits & Blocking").assertIsDisplayed()
        composeRule.onNodeWithText("100 / 100").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Type a sentence"))
        composeRule.onNodeWithText("Type a sentence").performClick()
        assertEquals(UnlockMode.TASK_SENTENCE, selectedMode)

        composeRule.onNode(hasScrollAction())
            .performScrollToNode(hasText("Start Strict Mode (30 min)"))
        composeRule.onNodeWithText("Start Strict Mode (30 min)").performClick()
        assertTrue(strictStarted)
    }

    @Test
    fun `unlock task screen displays arithmetic challenge and submits solution`() {
        var submitted = false

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                UnlockTaskScreen(
                    uiState = UnlockTaskUiState(
                        isLoading = false,
                        challenge = UnlockTaskChallenge.ArithmeticChallenge(
                            listOf(
                                ArithmeticProblem(12, 15, '+', 27),
                                ArithmeticProblem(40, 12, '-', 28),
                                ArithmeticProblem(4, 6, '×', 24),
                            )
                        ),
                        arithmeticAnswers = listOf("27", "28", "24"),
                    ),
                    onSentenceInputChanged = {},
                    onArithmeticAnswerChanged = { _, _ -> },
                    onRegenerateChallenge = {},
                    onSubmitSolution = { submitted = true },
                    onNavigateBack = {},
                    onUnlockCompleted = {},
                )
            }
        }

        composeRule.onNodeWithText("5-Minute Unlock Task").assertIsDisplayed()
        composeRule.onNodeWithText("Problem 1: 12 + 15 = ?").assertIsDisplayed()
        composeRule.onNodeWithText("Verify & Unlock (+5 Min)").performClick()
        assertTrue(submitted)
    }
}
