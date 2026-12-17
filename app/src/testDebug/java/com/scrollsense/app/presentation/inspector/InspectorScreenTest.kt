package com.scrollsense.app.presentation.inspector

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.presentation.theme.ScrollSenseTheme
import com.scrollsense.app.tracking.inspector.InspectedEventRecord
import com.scrollsense.app.tracking.inspector.InspectedNodeSnapshot
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class InspectorScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `renders empty state when no events recorded`() {
        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.LIGHT) {
                InspectorScreen(
                    uiState = InspectorUiState(),
                    onSelectEvent = {},
                    onToggleDeveloperTextMode = {},
                    onClearEvents = {},
                    onBuildReport = { "" },
                )
            }
        }

        composeRule.onNodeWithText("Accessibility Inspector").assertIsDisplayed()
        composeRule.onNodeWithText("No supported app accessibility events recorded yet.").assertIsDisplayed()
    }

    @Test
    fun `displays captured metadata redacted text and triggers clear and dev toggle`() {
        var cleared = false
        var devTextToggled = false
        val sampleRecord = InspectedEventRecord(
            sequenceNumber = 1L,
            timestampMillis = 1_700_000_000_000L,
            packageName = "com.instagram.android",
            windowClassName = "com.instagram.mainactivity.InstagramMainActivity",
            eventTypeCode = 4096,
            eventTypeName = "TYPE_VIEW_SCROLLED",
            fromIndex = 2,
            toIndex = 3,
            itemCount = 15,
            scrollX = 0,
            scrollY = 0,
            rootAvailable = true,
            totalNodesCaptured = 2,
            truncatedByLimits = false,
            resourceIds = listOf("com.instagram.android:id/clips_viewer"),
            classNames = listOf("android.widget.FrameLayout", "android.widget.TextView"),
            scrollableNodesCount = 1,
            contentDescriptions = listOf("Like"),
            rootNode = InspectedNodeSnapshot(
                depth = 0,
                className = "android.widget.FrameLayout",
                viewIdResourceName = "com.instagram.android:id/clips_viewer",
                isScrollable = true,
                isPassword = false,
                textSummary = null,
                developerText = null,
                contentDescription = null,
                reportedChildCount = 1,
                children = listOf(
                    InspectedNodeSnapshot(
                        depth = 1,
                        className = "android.widget.TextView",
                        viewIdResourceName = null,
                        isScrollable = false,
                        isPassword = false,
                        textSummary = "[REDACTED (10 chars)]",
                        developerText = null,
                        contentDescription = "Like",
                        reportedChildCount = 0,
                        children = emptyList(),
                    )
                ),
            ),
        )

        composeRule.setContent {
            ScrollSenseTheme(themeMode = ThemeMode.DARK) {
                InspectorScreen(
                    uiState = InspectorUiState(
                        events = listOf(sampleRecord),
                        selectedSequenceNumber = 1L,
                        developerTextModeEnabled = false,
                        isAccessibilityEnabled = true,
                    ),
                    onSelectEvent = {},
                    onToggleDeveloperTextMode = { devTextToggled = it },
                    onClearEvents = { cleared = true },
                    onBuildReport = { "Report" },
                )
            }
        }

        composeRule.onNodeWithText("#1 • TYPE_VIEW_SCROLLED").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("2 / 3 / 15"))
        composeRule.onNodeWithText("com.instagram.android").assertIsDisplayed()
        composeRule.onNodeWithText("com.instagram.mainactivity.InstagramMainActivity").assertIsDisplayed()
        composeRule.onNodeWithText("2 / 3 / 15").assertIsDisplayed()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Developer text inspection"))
        composeRule.onNodeWithContentDescription("Developer text inspection").performClick()
        assertTrue(devTextToggled)

        composeRule.onNodeWithText("Clear Events").performClick()
        assertTrue(cleared)
    }
}
