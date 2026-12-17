package com.scrollsense.app.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.scrollsense.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class MainActivityNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `first launch completes onboarding navigates home and switches theme`() {
        composeRule.waitForIdle()

        // Screen 1: Welcome (wait for initial DataStore read)
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Welcome to ScrollSense")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Welcome to ScrollSense").assertIsDisplayed()
        composeRule.onNodeWithText("Get Started").performClick()
        composeRule.waitForIdle()

        // Screen 2: Application selection
        composeRule.onNodeWithText("Choose apps to track").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Facebook").performClick()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.waitForIdle()

        // Screen 3: Daily goal (default 100)
        composeRule.onNodeWithText("Set your daily goal").assertIsDisplayed()
        composeRule.onNodeWithText("100 videos per day").assertIsDisplayed()
        composeRule.onNodeWithText("+10").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("110 videos per day")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("110 videos per day").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.waitForIdle()

        // Screen 4: Accessibility disclosure -> Not Now
        composeRule.onNodeWithText("Accessibility permission disclosure").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Not Now"))
        composeRule.onNodeWithText("Not Now").performClick()
        composeRule.waitForIdle()

        // Home screen with Room & permission status (wait for IO initialization)
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("Initialized (scrollsense.db, v1)")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("ScrollSense").assertIsDisplayed()
        composeRule.onNodeWithText("Initialized (scrollsense.db, v1)").assertIsDisplayed()
        composeRule.onNodeWithText("Not enabled").assertIsDisplayed()

        // Navigate to Settings and switch theme
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("APPEARANCE").assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithText("Dark").assertIsSelected()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Dark").assertIsSelected()

        // Navigate back to Home
        composeRule.onNodeWithText("Home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Environment Status", ignoreCase = true).assertIsDisplayed()
    }
}
