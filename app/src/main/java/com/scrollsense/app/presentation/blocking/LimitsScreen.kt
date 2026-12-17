package com.scrollsense.app.presentation.blocking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.scrollsense.app.blocking.model.UnlockMode
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.presentation.components.DailyLimitStepper
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSensePrimaryButton
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.SettingSwitchRow
import com.scrollsense.app.presentation.components.StatusInfoRow
import com.scrollsense.app.presentation.theme.Spacing
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus
import java.util.Locale

private val COOLDOWN_OPTIONS_MINUTES = listOf(0, 2, 5, 10, 15)
private val STRICT_DURATION_OPTIONS_MINUTES = listOf(15, 30, 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitsScreen(
    uiState: LimitsUiState,
    onRestrictionEnabledChanged: (Boolean) -> Unit,
    onAdjustDailyLimit: (Int) -> Unit,
    onRestrictedPlatformChanged: (SupportedPlatform, Boolean) -> Unit,
    onUnlockModeSelected: (UnlockMode) -> Unit,
    onCooldownMinutesSelected: (Int) -> Unit,
    onStrictDurationSelected: (Int) -> Unit,
    onStartStrictMode: () -> Unit,
    onManualUnlock: () -> Unit,
    onOpenUnlockTask: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        LoadingStateView(
            message = "Loading restriction settings...",
            modifier = modifier,
        )
        return
    }

    val eval = uiState.evaluation
    val config = eval.config

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Limits & Blocking",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Optional focus shield, task unlocks & strict mode",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Current restriction status
        item {
            val statusLabel = when {
                eval.isStrictModeActive ->
                    "Strict mode (${formatCountdown(eval.strictRemainingMillis)})"
                eval.isCurrentlyRestricted -> "Limit reached — active"
                eval.isTemporarilyUnlocked ->
                    "5-min break (${formatCountdown(eval.unlockRemainingMillis)})"
                eval.isManuallyUnlockedToday -> "Manually unlocked today"
                config.restrictionEnabled -> "Armed"
                else -> "Disabled"
            }

            ScrollSenseCard(
                containerColor = if (eval.isCurrentlyRestricted) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
            ) {
                StatusInfoRow(
                    label = "Current state",
                    value = statusLabel,
                    valueColor = if (eval.isCurrentlyRestricted) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
                StatusInfoRow(
                    label = "Today's count",
                    value = "${eval.todayCount} / ${eval.dailyLimit}",
                )
                eval.warningMessage?.let { warning ->
                    Text(
                        text = warning,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                uiState.feedbackMessage?.let { feedback ->
                    Text(
                        text = feedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (eval.isCurrentlyRestricted && !eval.isStrictModeActive) {
                    val cooldownActive = eval.isCooldownActive
                    val cooldownText = if (cooldownActive) {
                        "Cooldown active (${formatCountdown(eval.cooldownRemainingMillis)})"
                    } else {
                        null
                    }
                    if (config.unlockMode == UnlockMode.MANUAL) {
                        ScrollSensePrimaryButton(
                            text = cooldownText ?: "Unlock Manually",
                            onClick = onManualUnlock,
                            enabled = !cooldownActive,
                        )
                    } else {
                        ScrollSensePrimaryButton(
                            text = cooldownText ?: "Complete Unlock Task (+5 Min)",
                            onClick = onOpenUnlockTask,
                            enabled = !cooldownActive,
                        )
                    }
                }
            }
        }

        // Blocking configuration
        item {
            SectionHeader(title = "Daily Limit & Shield")
        }

        item {
            ScrollSenseCard {
                SettingSwitchRow(
                    title = "Enable daily limit restrictions",
                    subtitle = "Show an advisory focus shield over supported short-video screens after reaching your limit",
                    checked = config.restrictionEnabled,
                    onCheckedChange = onRestrictionEnabledChanged,
                )
            }
        }

        item {
            DailyLimitStepper(
                dailyLimit = eval.dailyLimit,
                step = 10,
                onDecrease = { onAdjustDailyLimit(-10) },
                onIncrease = { onAdjustDailyLimit(10) },
            )
        }

        // Target applications
        item {
            SectionHeader(title = "Target Applications")
        }

        item {
            ScrollSenseCard {
                SupportedPlatform.entries.forEach { platform ->
                    val status = uiState.platformSupportStatuses[platform]
                    val subtitle = when (status) {
                        PlatformSupportStatus.Supported ->
                            "Supported — short-video surface verified"
                        is PlatformSupportStatus.Unsupported ->
                            "Unsupported: ${status.reason}"
                        null -> "Support status unavailable"
                    }
                    SettingSwitchRow(
                        title = "${platform.appName} (${platform.shortVideoLabel})",
                        subtitle = subtitle,
                        checked = platform in config.restrictedPlatforms,
                        onCheckedChange = { checked ->
                            onRestrictedPlatformChanged(platform, checked)
                        },
                    )
                }
            }
        }

        // Unlock mode & cooldown
        item {
            SectionHeader(title = "Unlock Mode & Cooldown")
        }

        item {
            ScrollSenseCard {
                Text(
                    text = "Unlock mode after reaching limit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    UnlockMode.entries.forEach { mode ->
                        FilterChip(
                            selected = config.unlockMode == mode,
                            onClick = { onUnlockModeSelected(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }

                Text(
                    text = "Cooldown before unlock is allowed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    COOLDOWN_OPTIONS_MINUTES.forEach { minutes ->
                        FilterChip(
                            selected = config.cooldownMinutes == minutes,
                            onClick = { onCooldownMinutesSelected(minutes) },
                            label = {
                                Text(if (minutes == 0) "None" else "${minutes}m")
                            },
                        )
                    }
                }
            }
        }

        // Strict mode
        item {
            SectionHeader(title = "Strict Mode")
        }

        item {
            ScrollSenseCard {
                Text(
                    text = "Timed focus lock that keeps target short-video surfaces shielded without task or manual unlock until the timer ends. Survives app and device restarts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    STRICT_DURATION_OPTIONS_MINUTES.forEach { minutes ->
                        FilterChip(
                            selected = uiState.selectedStrictDurationMinutes == minutes,
                            onClick = { onStrictDurationSelected(minutes) },
                            enabled = !eval.isStrictModeActive,
                            label = { Text("${minutes} min") },
                        )
                    }
                }
                if (eval.isStrictModeActive) {
                    StatusInfoRow(
                        label = "Remaining strict time",
                        value = formatCountdown(eval.strictRemainingMillis),
                        valueColor = MaterialTheme.colorScheme.error,
                    )
                }
                ScrollSenseSecondaryButton(
                    text = if (eval.isStrictModeActive) {
                        "Strict Mode Active (${formatCountdown(eval.strictRemainingMillis)})"
                    } else {
                        "Start Strict Mode (${uiState.selectedStrictDurationMinutes} min)"
                    },
                    onClick = onStartStrictMode,
                    enabled = !eval.isStrictModeActive,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Safety rule: Strict mode never blocks Android Settings, disabling AccessibilityService, or uninstalling ScrollSense.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Technical limitations
        item {
            SectionHeader(title = "Technical Limitations")
        }

        item {
            ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    text = "• ScrollSense uses an advisory TYPE_ACCESSIBILITY_OVERLAY shield restricted strictly to positively identified short-video screens (never home feeds, search, or settings).\n" +
                        "• Leaving a short-video surface uses a single user-tapped GLOBAL_ACTION_BACK instead of aggressive automatic back loops.\n" +
                        "• Android vendors, picture-in-picture windows, or disabling AccessibilityService can stop the shield; guaranteed blocking is not possible without Device Owner APIs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
