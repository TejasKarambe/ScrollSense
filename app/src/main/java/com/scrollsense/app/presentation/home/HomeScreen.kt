package com.scrollsense.app.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.presentation.components.BrainCharacterArtwork
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSenseLogoPlaceholder
import com.scrollsense.app.presentation.components.ScrollSensePrimaryButton
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.StatusInfoRow
import com.scrollsense.app.presentation.theme.Spacing
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onOpenAccessibilitySettings: () -> Unit,
    onDisableAccessibilityForPayments: () -> Unit,
    onAcceptDisclosureAndOpenSettings: () -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToLimits: () -> Unit = {},
    onOpenUnlockTask: () -> Unit = {},
    onManualUnlock: () -> Unit = {},
) {
    if (uiState.isLoading) {
        LoadingStateView(message = "Loading ScrollSense dashboard...", modifier = modifier)
        return
    }

    var showDisclosureDialog by remember { mutableStateOf(false) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        // Header: logo, current date, settings icon
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScrollSenseLogoPlaceholder(size = 36.dp)
                    Column {
                        Text(
                            text = "ScrollSense",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = uiState.currentDate.format(dateFormatter),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onNavigateToSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Open Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Main brain section
        item {
            ScrollSenseCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    BrainCharacterArtwork(brainState = uiState.brainState)

                    Text(
                        text = uiState.todayCount.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = MaterialTheme.typography.headlineSmall.fontSize * 1.8f
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "videos today • ${uiState.brainState.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = uiState.brainState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Daily progress & measured time spent
        item {
            SectionHeader(title = "Daily Progress")
        }

        item {
            ScrollSenseCard {
                StatusInfoRow(
                    label = "Daily limit",
                    value = "${uiState.dailyLimit} videos",
                )
                StatusInfoRow(
                    label = "Remaining",
                    value = "${uiState.remainingVideos} videos",
                )
                StatusInfoRow(
                    label = "Used",
                    value = "${uiState.percentageUsed}%",
                )
                LinearProgressIndicator(
                    progress = { uiState.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Measured active time",
                    value = formatDuration(uiState.measuredSessionDurationMillis),
                )
            }
        }

        // Daily Limit & Focus Shield status
        item {
            SectionHeader(title = "Focus & Restrictions")
        }

        item {
            val blocking = uiState.blockingState
            val statusText = when {
                blocking.isStrictModeActive ->
                    "Strict mode active (${formatCountdownMillis(blocking.strictRemainingMillis)})"
                blocking.isCurrentlyRestricted -> "Limit reached — shield active"
                blocking.isTemporarilyUnlocked ->
                    "5-min break active (${formatCountdownMillis(blocking.unlockRemainingMillis)})"
                blocking.isManuallyUnlockedToday -> "Unlocked for today"
                blocking.config.restrictionEnabled -> "Armed at ${blocking.dailyLimit} videos"
                else -> "Off (tracking only)"
            }
            val valueColor = if (blocking.isCurrentlyRestricted) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            }

            ScrollSenseCard {
                StatusInfoRow(
                    label = "Restriction status",
                    value = statusText,
                    valueColor = valueColor,
                )
                blocking.warningMessage?.let { warning ->
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (blocking.isCurrentlyRestricted) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                if (blocking.isCurrentlyRestricted && !blocking.isStrictModeActive) {
                    val cooldownActive = blocking.isCooldownActive
                    val cooldownSuffix = if (cooldownActive) {
                        " (${formatCountdownMillis(blocking.cooldownRemainingMillis)})"
                    } else {
                        ""
                    }
                    if (blocking.config.unlockMode == UnlockMode.MANUAL) {
                        ScrollSensePrimaryButton(
                            text = if (cooldownActive) {
                                "Cooldown active$cooldownSuffix"
                            } else {
                                "Unlock Manually"
                            },
                            onClick = onManualUnlock,
                            enabled = !cooldownActive,
                        )
                    } else {
                        ScrollSensePrimaryButton(
                            text = if (cooldownActive) {
                                "Cooldown active$cooldownSuffix"
                            } else {
                                "Complete Task (+5 Min)"
                            },
                            onClick = onOpenUnlockTask,
                            enabled = !cooldownActive,
                        )
                    }
                }
                ScrollSenseSecondaryButton(
                    text = "Manage Limits & Strict Mode",
                    onClick = onNavigateToLimits,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Tracking status
        item {
            SectionHeader(title = "Tracking Status")
        }

        item {
            val statusLabel = when (uiState.trackingStatus) {
                TrackingBannerStatus.CONNECTED -> "Service connected"
                TrackingBannerStatus.DISCONNECTED -> "Service disconnected"
                TrackingBannerStatus.UNAVAILABLE -> "Tracking unavailable"
            }
            val statusColor = when (uiState.trackingStatus) {
                TrackingBannerStatus.CONNECTED -> MaterialTheme.colorScheme.primary
                TrackingBannerStatus.DISCONNECTED -> MaterialTheme.colorScheme.error
                TrackingBannerStatus.UNAVAILABLE -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                StatusInfoRow(
                    label = "Status",
                    value = statusLabel,
                    valueColor = statusColor,
                )
                if (uiState.trackingStatus == TrackingBannerStatus.UNAVAILABLE) {
                    Text(
                        text = "Selected applications currently lack confirmed device accessibility signals or no supported app is enabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (uiState.trackingStatus == TrackingBannerStatus.DISCONNECTED) {
                    ScrollSenseSecondaryButton(
                        text = "Enable Accessibility Tracking",
                        onClick = {
                            if (uiState.hasAcceptedDisclosure) {
                                onOpenAccessibilitySettings()
                            } else {
                                showDisclosureDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (uiState.isAccessibilityEnabled) {
                    Text(
                        text = "Payment apps like Google Pay may block payments while a sideloaded Accessibility Service is active. Pause tracking below before paying.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ScrollSenseSecondaryButton(
                        text = "Turn Off Tracking (for Payments)",
                        onClick = onDisableAccessibilityForPayments,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Application breakdown
        item {
            SectionHeader(title = "Application Breakdown")
        }

        items(
            items = uiState.platformBreakdown,
            key = { it.platform.name },
        ) { item ->
            ScrollSenseCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                    ) {
                        Text(
                            text = "${item.platform.appName} (${item.platform.shortVideoLabel})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val subtitle = when (val support = item.supportStatus) {
                            PlatformSupportStatus.Supported ->
                                if (item.isSelected) "Active" else "Paused in Settings"
                            is PlatformSupportStatus.Unsupported ->
                                "Unsupported: ${support.reason}"
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = item.count.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            title = { Text("Accessibility Disclosure") },
            text = {
                Text(
                    "ScrollSense uses Android AccessibilityService solely on your device to detect short-video transitions inside your selected apps. No passwords, messages, captions, or video content are collected."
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

private fun formatDuration(durationMillis: Long): String {
    if (durationMillis <= 0L) return "0m (no active sessions)"
    val totalSeconds = durationMillis / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}

private fun formatCountdownMillis(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
