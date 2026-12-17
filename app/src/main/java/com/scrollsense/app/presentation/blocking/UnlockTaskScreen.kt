package com.scrollsense.app.presentation.blocking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.scrollsense.app.blocking.UnlockTaskChallenge
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSensePrimaryButton
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.theme.Spacing
import java.util.Locale

@Composable
fun UnlockTaskScreen(
    uiState: UnlockTaskUiState,
    onSentenceInputChanged: (String) -> Unit,
    onArithmeticAnswerChanged: (Int, String) -> Unit,
    onRegenerateChallenge: () -> Unit,
    onSubmitSolution: () -> Unit,
    onNavigateBack: () -> Unit,
    onUnlockCompleted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(uiState.unlockSucceeded) {
        if (uiState.unlockSucceeded) {
            onUnlockCompleted()
        }
    }

    if (uiState.isLoading) {
        LoadingStateView(
            message = "Preparing unlock challenge...",
            modifier = modifier,
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Column {
                    Text(
                        text = "5-Minute Unlock Task",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Complete this challenge to pause the shield for 5 minutes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (uiState.isStrictModeActive) {
            item {
                ScrollSenseCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                ) {
                    Text(
                        text = "Strict mode is active (${formatTaskCountdown(uiState.strictRemainingMillis)} remaining). Task unlocks are disabled until strict mode ends.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        } else if (uiState.isCooldownActive) {
            item {
                ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "Cooldown active (${formatTaskCountdown(uiState.cooldownRemainingMillis)} remaining). You can verify once the cooldown finishes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item {
            ScrollSenseCard {
                when (val challenge = uiState.challenge) {
                    is UnlockTaskChallenge.SentenceChallenge -> {
                        Text(
                            text = "Type the following sentence exactly:",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = challenge.sentence,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        OutlinedTextField(
                            value = uiState.sentenceInput,
                            onValueChange = onSentenceInputChanged,
                            label = { Text("Enter sentence") },
                            singleLine = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    is UnlockTaskChallenge.ArithmeticChallenge -> {
                        Text(
                            text = "Solve all three arithmetic problems:",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        challenge.problems.forEachIndexed { index, problem ->
                            OutlinedTextField(
                                value = uiState.arithmeticAnswers.getOrElse(index) { "" },
                                onValueChange = { onArithmeticAnswerChanged(index, it) },
                                label = { Text("Problem ${index + 1}: ${problem.prompt}") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    null -> {
                        Text(
                            text = "No challenge loaded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                uiState.errorMessage?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                ScrollSensePrimaryButton(
                    text = "Verify & Unlock (+5 Min)",
                    onClick = onSubmitSolution,
                    enabled = !uiState.isStrictModeActive && !uiState.isCooldownActive,
                )

                ScrollSenseSecondaryButton(
                    text = "New Challenge",
                    onClick = onRegenerateChallenge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun formatTaskCountdown(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
