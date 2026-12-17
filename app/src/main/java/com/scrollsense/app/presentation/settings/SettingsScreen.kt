package com.scrollsense.app.presentation.settings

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

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onAdjustDailyLimit: (Int) -> Unit,
    onPlatformToggled: (SupportedPlatform, Boolean) -> Unit,
    onFloatingCounterToggled: (Boolean) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRevisitOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        LoadingStateView(
            message = "Loading preferences...",
            modifier = modifier,
        )
        return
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
                    text = "Local DataStore preferences",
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
                uiState.platformItems.forEachIndexed { index, item ->
                    val statusText = if (item.isInstalled) "Installed" else "Not installed"
                    SettingSwitchRow(
                        title = "${item.platform.appName} (${item.platform.shortVideoLabel})",
                        subtitle = statusText,
                        checked = item.isSelected,
                        onCheckedChange = { checked -> onPlatformToggled(item.platform, checked) },
                    )
                    if (index < uiState.platformItems.lastIndex) {
                        HorizontalDivider(
                            thickness = Spacing.hairline,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Display & Permissions")
        }

        item {
            ScrollSenseCard {
                SettingSwitchRow(
                    title = "Floating counter preference",
                    subtitle = "Saved locally for overlay counter phase.",
                    checked = prefs.floatingCounterEnabled,
                    onCheckedChange = onFloatingCounterToggled,
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                StatusInfoRow(
                    label = "Accessibility service",
                    value = if (uiState.isAccessibilityEnabled) "Enabled" else "Not enabled",
                )
                ScrollSenseSecondaryButton(
                    text = "Open Accessibility Settings",
                    onClick = onOpenAccessibilitySettings,
                    modifier = Modifier.fillMaxWidth(),
                )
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
