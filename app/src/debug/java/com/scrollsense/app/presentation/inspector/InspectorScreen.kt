package com.scrollsense.app.presentation.inspector

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.ScrollSenseSecondaryButton
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.SettingSwitchRow
import com.scrollsense.app.presentation.components.StatusInfoRow
import com.scrollsense.app.presentation.theme.Spacing
import com.scrollsense.app.tracking.inspector.DiagnosticReportFormatter
import com.scrollsense.app.tracking.inspector.InspectedEventRecord
import com.scrollsense.app.tracking.inspector.InspectedNodeSnapshot

@Composable
fun InspectorScreen(
    uiState: InspectorUiState,
    onSelectEvent: (Long) -> Unit,
    onToggleDeveloperTextMode: (Boolean) -> Unit,
    onClearEvents: () -> Unit,
    onBuildReport: () -> String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var copiedFeedback by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Accessibility Inspector",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Debug-only local viewer for ${SupportedPlatform.INSTAGRAM.packageName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            ScrollSenseCard {
                StatusInfoRow(
                    label = "Accessibility service",
                    value = if (uiState.isAccessibilityEnabled) "Enabled" else "Not enabled",
                    valueColor = if (uiState.isAccessibilityEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                StatusInfoRow(
                    label = "Captured events",
                    value = uiState.events.size.toString(),
                )
                HorizontalDivider(
                    thickness = Spacing.hairline,
                    color = MaterialTheme.colorScheme.outline,
                )
                SettingSwitchRow(
                    title = "Developer text inspection",
                    subtitle = if (uiState.developerTextModeEnabled) {
                        "Temporary raw text capture active in RAM only (passwords remain redacted)."
                    } else {
                        "Text redacted by default. Toggle on temporarily for local layout debugging."
                    },
                    checked = uiState.developerTextModeEnabled,
                    onCheckedChange = {
                        copiedFeedback = false
                        onToggleDeveloperTextMode(it)
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    ScrollSenseSecondaryButton(
                        text = "Clear Events",
                        onClick = {
                            copiedFeedback = false
                            onClearEvents()
                        },
                        enabled = uiState.events.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                    ScrollSenseSecondaryButton(
                        text = if (copiedFeedback) "Copied" else "Copy Report",
                        onClick = {
                            val clipboard = context.getSystemService(ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("ScrollSense Diagnostic Report", onBuildReport())
                            )
                            copiedFeedback = true
                        },
                        enabled = uiState.events.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            SectionHeader(title = "Recent Events (Chronological)")
        }

        if (uiState.events.isEmpty()) {
            item {
                ScrollSenseCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "No Instagram accessibility events recorded yet.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Enable ScrollSense in Accessibility Settings, open Instagram, and navigate Feeds, Reels, Explore, Search, Profile, Comments, DMs, and Stories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(
                items = uiState.events,
                key = { it.sequenceNumber },
            ) { record ->
                val isSelected = uiState.selectedEvent?.sequenceNumber == record.sequenceNumber
                EventRowCard(
                    record = record,
                    selected = isSelected,
                    onClick = { onSelectEvent(record.sequenceNumber) },
                )
            }

            uiState.selectedEvent?.let { selected ->
                item {
                    SectionHeader(title = "Selected Event Detail (#${selected.sequenceNumber})")
                }
                item {
                    EventMetadataCard(record = selected)
                }
                item {
                    ScrollSenseCard {
                        DetailListBlock(
                            title = "Resource IDs (${selected.resourceIds.size})",
                            items = selected.resourceIds,
                        )
                        DetailListBlock(
                            title = "View class names (${selected.classNames.size})",
                            items = selected.classNames,
                        )
                        DetailListBlock(
                            title = "Content descriptions (${selected.contentDescriptions.size})",
                            items = selected.contentDescriptions,
                        )
                    }
                }
                selected.rootNode?.let { root ->
                    item {
                        ScrollSenseCard {
                            Text(
                                text = if (selected.truncatedByLimits) {
                                    "Child hierarchy (truncated by safety limits)"
                                } else {
                                    "Child hierarchy"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            NodeHierarchyView(
                                node = root,
                                showDeveloperText = uiState.developerTextModeEnabled,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventRowCard(
    record: InspectedEventRecord,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = Spacing.hairline,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                shape = MaterialTheme.shapes.medium,
            )
            .clickable(onClick = onClick),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "#${record.sequenceNumber} • ${record.eventTypeName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = DiagnosticReportFormatter.formatTimestamp(record.timestampMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "Class: ${record.windowClassName} • Nodes: ${record.totalNodesCaptured} • IDs: ${record.resourceIds.size}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EventMetadataCard(
    record: InspectedEventRecord,
) {
    ScrollSenseCard {
        StatusInfoRow(label = "Current package", value = record.packageName)
        StatusInfoRow(label = "Window class", value = record.windowClassName)
        StatusInfoRow(label = "Event type", value = record.eventTypeName)
        StatusInfoRow(
            label = "Timestamp",
            value = DiagnosticReportFormatter.formatTimestamp(record.timestampMillis),
        )
        StatusInfoRow(
            label = "Root node",
            value = if (record.rootAvailable) "Available" else "Unavailable",
        )
        StatusInfoRow(
            label = "Scrollable nodes",
            value = record.scrollableNodesCount.toString(),
        )
        StatusInfoRow(
            label = "Indices (from/to/count)",
            value = "${record.fromIndex} / ${record.toIndex} / ${record.itemCount}",
        )
        StatusInfoRow(
            label = "Scroll offset (x, y)",
            value = "${record.scrollX}, ${record.scrollY}",
        )
    }
}

@Composable
private fun DetailListBlock(
    title: String,
    items: List<String>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (items.isEmpty()) {
            Text(
                text = "(none)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            items.forEach { item ->
                Text(
                    text = "• $item",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NodeHierarchyView(
    node: InspectedNodeSnapshot,
    showDeveloperText: Boolean,
) {
    val indent = "  ".repeat(node.depth)
    val idLabel = node.viewIdResourceName?.let { " [$it]" }.orEmpty()
    val scrollLabel = if (node.isScrollable) " {scrollable}" else ""
    val descLabel = node.contentDescription?.let { " desc=\"$it\"" }.orEmpty()
    val displayedText = if (showDeveloperText && !node.isPassword) {
        node.developerText ?: node.textSummary
    } else {
        node.textSummary
    }
    val textLabel = displayedText?.let { " text=\"$it\"" }.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(
            text = "$indent${node.className}$idLabel$scrollLabel$descLabel$textLabel",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
        )
        node.children.forEach { child ->
            NodeHierarchyView(
                node = child,
                showDeveloperText = showDeveloperText,
            )
        }
    }
}
