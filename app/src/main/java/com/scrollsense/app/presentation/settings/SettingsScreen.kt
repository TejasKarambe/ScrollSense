package com.scrollsense.app.presentation.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.presentation.components.DailyLimitStepper
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.SettingSwitchRow
import com.scrollsense.app.presentation.components.StatusInfoRow
import com.scrollsense.app.presentation.components.ThemeModeSelector
import com.scrollsense.app.presentation.theme.Spacing
import com.scrollsense.app.tracking.adapters.PlatformSupportStatus

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onAdjustDailyLimit: (Int) -> Unit,
    onPlatformToggled: (SupportedPlatform, Boolean) -> Unit,
    onFloatingCounterToggled: (Boolean) -> Unit,
    onNotificationsToggled: (Boolean) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDisableAccessibilityService: () -> Unit,
    onRevisitOnboarding: () -> Unit,
    onExportToUri: (android.net.Uri) -> Unit,
    onRefreshPermissions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        LoadingStateView(
            message = "Loading preferences...",
            modifier = modifier,
        )
        return
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            onExportToUri(uri)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        onRefreshPermissions()
    }

    val prefs = uiState.preferences

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Local DataStore & device controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionHeader(title = "Appearance")
        }

        item {
            ScrollSenseCard {
                ThemeModeSelector(
                    selectedMode = prefs.themeMode,
                    onSelectMode = onThemeModeSelected,
                )
            }
        }

        item {
            SectionHeader(title = "Daily Goal")
        }

        item {
            DailyLimitStepper(
                dailyLimit = prefs.dailyLimit,
                step = LIMIT_STEP,
                onDecrease = { onAdjustDailyLimit(-LIMIT_STEP) },
                onIncrease = { onAdjustDailyLimit(LIMIT_STEP) },
            )
        }

        item {
            SectionHeader(title = "Selected Applications")
        }

        item {
            ScrollSenseCard {
                uiState.platformRows.forEachIndexed { index, row ->
                    val installedLabel = if (row.item.isInstalled) "Installed" else "Not installed"
                    val supportLabel = when (val status = row.supportStatus) {
                        PlatformSupportStatus.Supported -> "Supported"
                        is PlatformSupportStatus.Unsupported -> "Unsupported (${status.reason})"
                    }
                    SettingSwitchRow(
                        title = "${row.item.platform.appName} (${row.item.platform.shortVideoLabel})",
                        subtitle = "$installedLabel • $supportLabel",
                        checked = row.item.isSelected,
                        onCheckedChange = { checked -> onPlatformToggled(row.item.platform, checked) },
                    )
                    if (index < uiState.platformRows.lastIndex) {
                        HorizontalDivider(
                            thickness = Spacing.hairline,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Overlay & Notifications")
        }

        item {
            ScrollSenseCard {
                SettingSwitchRow(
                    title = "Floating counter bubble",
                    subtitle = "Displays a draggable bubble via TYPE_ACCESSIBILITY_OVERLAY on positively identified short-video screens.",
                    checked = prefs.floatingCounterEnabled,
                    onCheckedChange = onFloatingCounterToggled,
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                SettingSwitchRow(
                    title = "Wellbeing notifications",
                    subtitle = "Alerts for daily limits, summaries, and tracking status.",
                    checked = prefs.notificationsEnabled,
                    onCheckedChange = onNotificationsToggled,
                )
                StatusInfoRow(
                    label = "Notification permission",
                    value = if (uiState.hasNotificationPermission) "Granted" else "Not granted",
                )
                if (!uiState.hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ScrollSenseSecondaryButton(
                        text = "Allow Notifications",
                        onClick = {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Permissions & Data Export")
        }

        item {
            ScrollSenseCard {
                StatusInfoRow(
                    label = "Accessibility service",
                    value = if (uiState.isAccessibilityEnabled) "Enabled" else "Not enabled",
                )
                if (uiState.isAccessibilityEnabled) {
                    Text(
                        text = "Google Pay and banking apps often block payments while an Accessibility Service is active. Turn off tracking before making payments.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ScrollSenseSecondaryButton(
                        text = "Turn Off Tracking (for Payments)",
                        onClick = onDisableAccessibilityService,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ScrollSenseSecondaryButton(
                    text = "Open Accessibility Settings",
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.fillMaxWidth(),
                )
                ScrollSenseSecondaryButton(
                    text = "Export Local Data (JSON)",
                    onClick = { exportLauncher.launch("scrollsense-export.json") },
                    modifier = Modifier.fillMaxWidth(),
                )
                uiState.exportStatusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                ScrollSenseSecondaryButton(
                    text = "Review Onboarding & Disclosure",
                    onClick = onRevisitOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private const val LIMIT_STEP = 10
