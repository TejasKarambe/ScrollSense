package com.scrollsense.app.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.model.UserPreferences
import com.scrollsense.app.presentation.components.BrainCharacterArtwork
import com.scrollsense.app.presentation.components.DailyLimitStepper
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSensePrimaryButton
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.theme.Spacing

@Composable
fun OnboardingScreen(
    uiState: OnboardingUiState,
    onNextStep: () -> Unit,
    onPreviousStep: () -> Unit,
    onTogglePlatform: (SupportedPlatform, Boolean) -> Unit,
    onAdjustDailyLimit: (Int) -> Unit,
    onSetDailyLimit: (Int) -> Unit,
    onDisclosureAcknowledgedChanged: (Boolean) -> Unit,
    onAcceptDisclosureAndOpenSettings: () -> Unit,
    onNotNow: () -> Unit,
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalSteps = OnboardingStep.entries.size
    val progress = (uiState.step.ordinal + 1).toFloat() / totalSteps.toFloat()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Step ${uiState.step.ordinal + 1} of $totalSteps",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (uiState.step != OnboardingStep.WELCOME) {
                        TextButton(onClick = onPreviousStep) {
                            Text("Back")
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        },
    ) { innerPadding ->
        when (uiState.step) {
            OnboardingStep.WELCOME -> WelcomeStep(
                onNext = onNextStep,
                modifier = Modifier.padding(innerPadding),
            )
            OnboardingStep.APP_SELECTION -> AppSelectionStep(
                items = uiState.platformItems,
                onTogglePlatform = onTogglePlatform,
                onNext = onNextStep,
                modifier = Modifier.padding(innerPadding),
            )
            OnboardingStep.DAILY_GOAL -> DailyGoalStep(
                dailyLimit = uiState.dailyLimit,
                onAdjustDailyLimit = onAdjustDailyLimit,
                onSetDailyLimit = onSetDailyLimit,
                onNext = onNextStep,
                modifier = Modifier.padding(innerPadding),
            )
            OnboardingStep.ACCESSIBILITY_DISCLOSURE -> AccessibilityDisclosureStep(
                selectedPlatforms = uiState.platformItems.filter { it.isSelected }.map { it.platform },
                disclosureAcknowledged = uiState.disclosureAcknowledged,
                isAccessibilityEnabled = uiState.isAccessibilityEnabled,
                settingsLaunchError = uiState.settingsLaunchError,
                onAcknowledgedChanged = onDisclosureAcknowledgedChanged,
                onAgreeAndOpenSettings = onAcceptDisclosureAndOpenSettings,
                onNotNow = onNotNow,
                onFinish = onFinishOnboarding,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun WelcomeStep(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(Spacing.md))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            BrainCharacterArtwork()

            Text(
                text = "Welcome to ScrollSense",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "Understand and reduce short-form video consumption across Reels, Shorts, and Spotlight—privately on your own device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Text(
                    text = "How ScrollSense helps",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "• Counts short videos you scroll past locally\n• Reflects daily habits with a reactive brain companion\n• Keeps all data on your phone with zero cloud accounts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        ScrollSensePrimaryButton(
            text = "Get Started",
            onClick = onNext,
        )
    }
}

@Composable
private fun AppSelectionStep(
    items: List<PlatformSelectionItem>,
    onTogglePlatform: (SupportedPlatform, Boolean) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Choose apps to track",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "ScrollSense only observes the short-video apps you select below.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            ScrollSenseCard {
                items.forEachIndexed { index, item ->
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
                            Text(
                                text = if (item.isInstalled) "Installed on device" else "Not installed",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.isInstalled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Switch(
                            checked = item.isSelected,
                            onCheckedChange = { checked -> onTogglePlatform(item.platform, checked) },
                            modifier = Modifier.semantics {
                                contentDescription = item.platform.appName
                            },
                        )
                    }
                    if (index < items.lastIndex) {
                        HorizontalDivider(
                            thickness = Spacing.hairline,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }

        item {
            ScrollSensePrimaryButton(
                text = "Continue",
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun DailyGoalStep(
    dailyLimit: Int,
    onAdjustDailyLimit: (Int) -> Unit,
    onSetDailyLimit: (Int) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var customInput by remember(dailyLimit) { mutableStateOf(dailyLimit.toString()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Set your daily goal",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Choose how many short-form videos you want to stay under each day. The default is 100 videos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            DailyLimitStepper(
                dailyLimit = dailyLimit,
                step = 10,
                onDecrease = { onAdjustDailyLimit(-10) },
                onIncrease = { onAdjustDailyLimit(10) },
            )
        }

        item {
            ScrollSenseCard {
                Text(
                    text = "Quick presets",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    listOf(50, 100, 150, 200).forEach { preset ->
                        ScrollSenseSecondaryButton(
                            text = preset.toString(),
                            onClick = { onSetDailyLimit(preset) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { text ->
                        val digits = text.filter { it.isDigit() }.take(3)
                        customInput = digits
                        digits.toIntOrNull()?.let { parsed ->
                            if (parsed in UserPreferences.MIN_DAILY_LIMIT..UserPreferences.MAX_DAILY_LIMIT) {
                                onSetDailyLimit(parsed)
                            }
                        }
                    },
                    label = {
                        Text(
                            "Custom limit (${UserPreferences.MIN_DAILY_LIMIT}–${UserPreferences.MAX_DAILY_LIMIT})"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item {
            ScrollSensePrimaryButton(
                text = "Continue",
                onClick = onNext,
            )
        }
    }
}

@Composable
private fun AccessibilityDisclosureStep(
    selectedPlatforms: List<SupportedPlatform>,
    disclosureAcknowledged: Boolean,
    isAccessibilityEnabled: Boolean,
    settingsLaunchError: Boolean,
    onAcknowledgedChanged: (Boolean) -> Unit,
    onAgreeAndOpenSettings: () -> Unit,
    onNotNow: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedNames = if (selectedPlatforms.isEmpty()) {
        "None selected yet"
    } else {
        selectedPlatforms.joinToString(", ") { it.appName }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Accessibility permission disclosure",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Please review how ScrollSense uses Android Accessibility before enabling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            ScrollSenseCard {
                DisclosurePoint(
                    title = "Why it is required",
                    body = "Android does not provide per-video counts inside short-video feeds. AccessibilityService lets ScrollSense recognize when a new reel or short appears.",
                )
                HorizontalDivider(thickness = Spacing.hairline, color = MaterialTheme.colorScheme.outline)
                DisclosurePoint(
                    title = "Applications inspected",
                    body = "Restricted solely to your selected apps: $selectedNames.",
                )
                HorizontalDivider(thickness = Spacing.hairline, color = MaterialTheme.colorScheme.outline)
                DisclosurePoint(
                    title = "Events & UI structures processed",
                    body = "Only window state changes, content updates, scroll events, and lightweight player container view IDs needed to distinguish short-video screens from regular feeds.",
                )
                HorizontalDivider(thickness = Spacing.hairline, color = MaterialTheme.colorScheme.outline)
                DisclosurePoint(
                    title = "Why this data is processed",
                    body = "Strictly to count short videos encountered, show your daily progress, and drive optional overlay/limit features.",
                )
                HorizontalDivider(thickness = Spacing.hairline, color = MaterialTheme.colorScheme.outline)
                DisclosurePoint(
                    title = "What is NOT collected",
                    body = "ScrollSense never reads or stores passwords, messages, captions, comments, usernames, search queries, or video media.",
                )
                HorizontalDivider(thickness = Spacing.hairline, color = MaterialTheme.colorScheme.outline)
                DisclosurePoint(
                    title = "On-device privacy & control",
                    body = "All processing remains locally on this device. You can disable tracking anytime in Android Accessibility Settings or in ScrollSense Settings.",
                )
            }
        }

        if (isAccessibilityEnabled) {
            item {
                ScrollSenseCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = "Accessibility service enabled",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Permission is active. You can finish setup now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            item {
                ScrollSensePrimaryButton(
                    text = "Continue to ScrollSense",
                    onClick = onFinish,
                )
            }
        } else {
            item {
                SectionHeader(title = "Consent")
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Checkbox(
                        checked = disclosureAcknowledged,
                        onCheckedChange = onAcknowledgedChanged,
                        modifier = Modifier.semantics {
                            contentDescription = "Acknowledge accessibility disclosure"
                        },
                    )
                    Text(
                        text = "I understand and agree to local on-device accessibility processing for my selected apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (settingsLaunchError) {
                item {
                    Text(
                        text = "Could not open Android Accessibility Settings automatically. Please open System Settings > Accessibility manually.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    ScrollSensePrimaryButton(
                        text = "Agree & Open Accessibility Settings",
                        onClick = onAgreeAndOpenSettings,
                        enabled = disclosureAcknowledged,
                    )
                    ScrollSenseSecondaryButton(
                        text = "Not Now",
                        onClick = onNotNow,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DisclosurePoint(
    title: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
