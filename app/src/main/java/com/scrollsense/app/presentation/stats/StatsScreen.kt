package com.scrollsense.app.presentation.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.common.component.LineComponent
import com.scrollsense.app.presentation.components.LoadingStateView
import com.scrollsense.app.presentation.components.ScrollSenseCard
import com.scrollsense.app.presentation.components.SectionHeader
import com.scrollsense.app.presentation.components.StatusInfoRow
import com.scrollsense.app.presentation.theme.Spacing
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StatsScreen(
    uiState: StatsUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        LoadingStateView(message = "Loading statistics...", modifier = modifier)
        return
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    text = "Statistics & History",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Measured local history — missing days are never estimated",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Period selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                StatsPeriod.entries.forEach { period ->
                    val isSelected = uiState.selectedPeriod == period
                    OutlinedButton(
                        onClick = { onSelectPeriod(period) },
                        shape = MaterialTheme.shapes.medium,
                        contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                        border = BorderStroke(
                            width = Spacing.hairline,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { selected = isSelected },
                    ) {
                        Text(text = period.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Streaks
        item {
            ScrollSenseCard {
                StatusInfoRow(
                    label = "Current streak under limit",
                    value = "${uiState.streak.currentStreak} days",
                    valueColor = MaterialTheme.colorScheme.primary,
                )
                StatusInfoRow(
                    label = "Best streak under limit",
                    value = "${uiState.streak.bestStreak} days",
                )
            }
        }

        // Summary metrics
        item {
            SectionHeader(title = "${uiState.selectedPeriod.label} Summary")
        }

        item {
            ScrollSenseCard {
                StatusInfoRow(label = "Total videos", value = uiState.totalVideos.toString())
                StatusInfoRow(
                    label = "Average daily videos",
                    value = if (uiState.trackedDaysCount == 0) {
                        "No tracked days"
                    } else {
                        String.format(Locale.US, "%.1f", uiState.averageDailyVideos)
                    },
                )
                StatusInfoRow(
                    label = "Highest usage day",
                    value = uiState.highestDay?.let {
                        "${it.date.format(dateFormatter)} (${it.count})"
                    } ?: "No data",
                )
                StatusInfoRow(
                    label = "Lowest usage day",
                    value = uiState.lowestDay?.let {
                        "${it.date.format(dateFormatter)} (${it.count})"
                    } ?: "No data",
                )
                StatusInfoRow(
                    label = "Daily goal completion",
                    value = if (uiState.trackedDaysCount == 0) {
                        "No tracked days"
                    } else {
                        "${uiState.goalsCompletedDays}/${uiState.trackedDaysCount} days (${uiState.goalCompletionRatePercent}%)"
                    },
                )
            }
        }

        // Chart section
        item {
            SectionHeader(title = "Trend Chart")
        }

        item {
            ScrollSenseCard {
                when (uiState.selectedPeriod) {
                    StatsPeriod.DAY -> {
                        if (uiState.hourlyDistribution.isEmpty()) {
                            Text(
                                text = "No hourly data recorded today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            HourlyBarChart(buckets = uiState.hourlyDistribution)
                        }
                    }
                    StatsPeriod.WEEK -> {
                        if (uiState.trackedDaysCount == 0) {
                            Text(
                                text = "No tracked history in the past 7 days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            WeeklyColumnChart(
                                series = uiState.dailySeries,
                                dailyLimit = uiState.dailyLimit,
                            )
                        }
                    }
                    StatsPeriod.MONTH -> {
                        if (uiState.trackedDaysCount == 0) {
                            Text(
                                text = "No tracked history in the past 30 days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            MonthlyTrendChart(
                                series = uiState.dailySeries,
                                dailyLimit = uiState.dailyLimit,
                            )
                        }
                    }
                }
            }
        }

        // Application-wise breakdown
        item {
            SectionHeader(title = "Application Breakdown")
        }

        item {
            ScrollSenseCard {
                val entries = uiState.platformBreakdown.entries.toList()
                entries.forEachIndexed { index, (platform, count) ->
                    StatusInfoRow(
                        label = "${platform.appName} (${platform.shortVideoLabel})",
                        value = count.toString(),
                    )
                    if (index < entries.lastIndex) {
                        HorizontalDivider(
                            thickness = Spacing.hairline,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyBarChart(buckets: List<HourlyBucket>) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val primaryColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(buckets) {
        modelProducer.runTransaction {
            columnSeries {
                series(buckets.map { it.count })
            }
        }
    }

    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                    rememberLineComponent(fill = fill(primaryColor), thickness = 6.dp)
                )
            ),
            startAxis = VerticalAxis.rememberStart(),
            bottomAxis = HorizontalAxis.rememberBottom(),
        ),
        modelProducer = modelProducer,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
    )
}

@Composable
private fun WeeklyColumnChart(
    series: List<DailySeriesPoint>,
    dailyLimit: Int,
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val primaryColor = MaterialTheme.colorScheme.primary
    val limitLineColor = MaterialTheme.colorScheme.error.toArgb()

    LaunchedEffect(series) {
        modelProducer.runTransaction {
            columnSeries {
                series(series.map { it.count })
            }
        }
    }

    val limitDecoration = remember(dailyLimit, limitLineColor) {
        HorizontalLine(
            y = { dailyLimit.toDouble() },
            line = LineComponent(
                fill = com.patrykandpatrick.vico.core.common.Fill(limitLineColor),
                thicknessDp = 1.5f,
            ),
        )
    }

    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(
                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                    rememberLineComponent(fill = fill(primaryColor), thickness = 14.dp)
                )
            ),
            startAxis = VerticalAxis.rememberStart(),
            bottomAxis = HorizontalAxis.rememberBottom(),
            decorations = listOf(limitDecoration),
        ),
        modelProducer = modelProducer,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
    )
}

@Composable
private fun MonthlyTrendChart(
    series: List<DailySeriesPoint>,
    dailyLimit: Int,
) {
    val modelProducer = remember { CartesianChartModelProducer() }
    val limitLineColor = MaterialTheme.colorScheme.error.toArgb()

    LaunchedEffect(series) {
        modelProducer.runTransaction {
            lineSeries {
                series(series.map { it.count })
            }
        }
    }

    val limitDecoration = remember(dailyLimit, limitLineColor) {
        HorizontalLine(
            y = { dailyLimit.toDouble() },
            line = LineComponent(
                fill = com.patrykandpatrick.vico.core.common.Fill(limitLineColor),
                thicknessDp = 1.5f,
            ),
        )
    }

    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(),
            startAxis = VerticalAxis.rememberStart(),
            bottomAxis = HorizontalAxis.rememberBottom(),
            decorations = listOf(limitDecoration),
        ),
        modelProducer = modelProducer,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
    )
}
