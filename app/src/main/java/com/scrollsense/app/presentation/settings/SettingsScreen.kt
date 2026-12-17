package com.scrollsense.app.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.scrollsense.app.domain.model.ThemeMode
import com.scrollsense.app.presentation.components.DailyLimitStepper
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.ThemeModeSelector
import com.scrollsense.app.presentation.theme.Spacing

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onAdjustDailyLimit: (Int) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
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
            SectionHeader(title = "Daily Goal Preference")
        }

        item {
            DailyLimitStepper(
                dailyLimit = prefs.dailyLimit,
                onDecrease = { onAdjustDailyLimit(-LIMIT_STEP) },
                onIncrease = { onAdjustDailyLimit(LIMIT_STEP) },
            )
        }
    }
}

private const val LIMIT_STEP = 5
