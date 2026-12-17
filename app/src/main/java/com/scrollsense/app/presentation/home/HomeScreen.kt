package com.scrollsense.app.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.model.DevelopmentStatusSummary
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.presentation.components.ErrorStateView
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSenseLogoPlaceholder
import com.scrollsense.app.presentation.components.ScrollSensePrimaryButton
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.StatusInfoRow
import com.scrollsense.app.presentation.theme.Spacing

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRefresh: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onAcceptDisclosureAndOpenSettings: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        is HomeUiState.Loading -> LoadingStateView(modifier = modifier)
        is HomeUiState.Error -> ErrorStateView(
            message = uiState.message,
            onRetry = onRefresh,
            modifier = modifier,
        )
        is HomeUiState.Ready -> DevelopmentHomeContent(
            summary = uiState.summary,
            preferences = uiState.preferences,
            onRefresh = onRefresh,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onAcceptDisclosureAndOpenSettings = onAcceptDisclosureAndOpenSettings,
            onNavigateToSettings = onNavigateToSettings,
            modifier = modifier,
        )
    }
}

@Composable
private fun DevelopmentHomeContent(
    summary: DevelopmentStatusSummary,
    preferences: UserPreferences,
    onRefresh: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onAcceptDisclosureAndOpenSettings: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDisclosureDialog by remember { mutableStateOf(false) }

    val systemInfo = summary.systemInfo
    val accessibilityEnabled = summary.accessibilityStatus == AccessibilityServiceStatus.Enabled
    val accessibilityLabel = when (summary.accessibilityStatus) {
        AccessibilityServiceStatus.Enabled -> "Enabled"
        AccessibilityServiceStatus.NotEnabled -> "Not enabled"
        AccessibilityServiceStatus.Unavailable -> "Unavailable"
    }
    val databaseLabel = when (val db = summary.databaseStatus) {
        is DatabaseInitStatus.Initialized -> "Initialized (${db.databaseName}, v${db.schemaVersion})"
        is DatabaseInitStatus.Failed -> "Failed (${db.reason})"
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            ScrollSenseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScrollSenseLogoPlaceholder()
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                        Text(
                            text = "ScrollSense",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Local digital wellbeing foundation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Environment Status")
        }

        item {
            ScrollSenseCard {
                StatusInfoRow(
                    label = "Application version",
                    value = "v${systemInfo.appVersionName} (${systemInfo.appVersionCode})",
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Android version",
                    value = "Android ${systemInfo.androidRelease} (API ${systemInfo.apiLevel})",
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Device",
                    value = systemInfo.deviceModel,
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Accessibility service",
                    value = accessibilityLabel,
                    valueColor = if (accessibilityEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Database status",
                    value = databaseLabel,
                    valueColor = when (summary.databaseStatus) {
                        is DatabaseInitStatus.Initialized -> MaterialTheme.colorScheme.primary
                        is DatabaseInitStatus.Failed -> MaterialTheme.colorScheme.error
                    },
                )
            }
        }

        item {
            SectionHeader(title = "Configuration Summary")
        }

        item {
            ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                StatusInfoRow(
                    label = "Daily goal",
                    value = "${preferences.dailyLimit} videos",
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Selected apps",
                    value = "${preferences.selectedPlatforms.size} of 4",
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Disclosure consent",
                    value = if (preferences.hasAcceptedCurrentDisclosure) {
                        "Accepted (v${preferences.acceptedDisclosureVersion})"
                    } else {
                        "Not accepted"
                    },
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (!accessibilityEnabled) {
                    ScrollSensePrimaryButton(
                        text = "Enable Accessibility Service",
                        onClick = {
                            if (preferences.hasAcceptedCurrentDisclosure) {
                                onOpenAccessibilitySettings()
                            } else {
                                showDisclosureDialog = true
                            }
                        },
                    )
                } else {
                    ScrollSensePrimaryButton(
                        text = "Manage Accessibility Settings",
                        onClick = onOpenAccessibilitySettings,
                    )
                }
                ScrollSenseSecondaryButton(
                    text = "Open Preferences & Theme",
                    onClick = onNavigateToSettings,
                    modifier = Modifier.fillMaxWidth(),
                )
                ScrollSenseSecondaryButton(
                    text = "Refresh System Status",
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            title = { Text("Accessibility Disclosure") },
            text = {
                Text(
                    "ScrollSense uses Android AccessibilityService solely on your device to detect short-video playback in your selected apps. It does not collect passwords, messages, captions, usernames, or video content."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisclosureDialog = false
                        onAcceptDisclosureAndOpenSettings()
                    }
                ) {
                    Text("Agree & Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosureDialog = false }) {
                    Text("Not Now")
                }
            },
        )
    }
}
