package com.scrollsense.app.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.scrollsense.app.domain.model.AccessibilityServiceStatus
import com.scrollsense.app.domain.model.DatabaseInitStatus
import com.scrollsense.app.domain.model.DevelopmentStatusSummary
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
            onRefresh = onRefresh,
            onNavigateToSettings = onNavigateToSettings,
            modifier = modifier,
        )
    }
}

@Composable
private fun DevelopmentHomeContent(
    summary: DevelopmentStatusSummary,
    onRefresh: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val systemInfo = summary.systemInfo
    val accessibilityLabel = when (summary.accessibilityStatus) {
        AccessibilityServiceStatus.Enabled -> "Enabled"
        AccessibilityServiceStatus.NotEnabled -> "Not enabled (Phase 2)"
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
                            text = "Phase 1 – Foundation & Diagnostics",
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
                    valueColor = when (summary.accessibilityStatus) {
                        AccessibilityServiceStatus.Enabled -> MaterialTheme.colorScheme.primary
                        AccessibilityServiceStatus.NotEnabled,
                        AccessibilityServiceStatus.Unavailable -> MaterialTheme.colorScheme.onSurfaceVariant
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
            SectionHeader(title = "System Capabilities")
        }

        item {
            ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                StatusInfoRow(
                    label = "Floating overlay permission",
                    value = if (summary.overlayPermissionGranted) "Granted" else "Not granted",
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Notifications",
                    value = if (summary.notificationsEnabled) "Enabled" else "Disabled",
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                ScrollSensePrimaryButton(
                    text = "Open Preferences & Theme",
                    onClick = onNavigateToSettings,
                )
                ScrollSenseSecondaryButton(
                    text = "Refresh System Status",
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
