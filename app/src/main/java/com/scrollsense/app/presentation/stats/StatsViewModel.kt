package com.scrollsense.app.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollsense.app.domain.model.SupportedPlatform
import com.scrollsense.app.domain.repository.PreferencesRepository
import com.scrollsense.app.domain.repository.UsageRepository
import com.scrollsense.app.domain.usecase.StreakCalculator
import com.scrollsense.app.domain.usecase.StreakResult
import com.scrollsense.app.domain.util.DateProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

enum class StatsPeriod(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
}

data class DailySeriesPoint(
    val date: LocalDate,
    val count: Int,
    val hasData: Boolean,
)

data class HourlyBucket(
    val hour: Int,
    val count: Int,
)

data class StatsUiState(
    val isLoading: Boolean = true,
    val selectedPeriod: StatsPeriod = StatsPeriod.WEEK,
    val dailyLimit: Int = 100,
    val totalVideos: Int = 0,
    val averageDailyVideos: Float = 0f,
    val highestDay: DailySeriesPoint? = null,
    val lowestDay: DailySeriesPoint? = null,
    val goalsCompletedDays: Int = 0,
    val trackedDaysCount: Int = 0,
    val goalCompletionRatePercent: Int = 0,
    val dailySeries: List<DailySeriesPoint> = emptyList(),
    val hourlyDistribution: List<HourlyBucket> = emptyList(),
    val platformBreakdown: Map<SupportedPlatform, Int> = emptyMap(),
    val streak: StreakResult = StreakResult(0, 0),
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    usageRepository: UsageRepository,
    preferencesRepository: PreferencesRepository,
    private val streakCalculator: StreakCalculator,
    private val dateProvider: DateProvider,
) : ViewModel() {

    private val today = dateProvider.currentLocalDate()
    private val monthStart = today.minusDays(29)
    private val selectedPeriod = MutableStateFlow(StatsPeriod.WEEK)

    val uiState: StateFlow<StatsUiState> = combine(
        selectedPeriod,
        usageRepository.observeAllDailyTotals(),
        usageRepository.observeTrackedDates(),
        usageRepository.observeEventsForDate(today),
        combine(
            usageRepository.observePackageTotalsBetween(today, today),
            usageRepository.observePackageTotalsBetween(today.minusDays(6), today),
            usageRepository.observePackageTotalsBetween(monthStart, today),
            preferencesRepository.preferences,
        ) { dayPkgs, weekPkgs, monthPkgs, prefs ->
            Triple(dayPkgs, weekPkgs, monthPkgs) to prefs
        },
    ) { period, allTotals, trackedDates, todayEvents, (pkgMaps, prefs) ->
        val (dayPkgs, weekPkgs, monthPkgs) = pkgMaps
        val rangeStart = when (period) {
            StatsPeriod.DAY -> today
            StatsPeriod.WEEK -> today.minusDays(6)
            StatsPeriod.MONTH -> monthStart
        }

        val daysInRange = generateSequence(rangeStart) { d ->
            if (d < today) d.plusDays(1) else null
        }.toList()

        val series = daysInRange.map { date ->
            val hasData = date in trackedDates
            DailySeriesPoint(
                date = date,
                count = if (hasData) (allTotals[date] ?: 0) else 0,
                hasData = hasData,
            )
        }

        val trackedPoints = series.filter { it.hasData }
        val total = trackedPoints.sumOf { it.count }
        val avg = if (trackedPoints.isEmpty()) 0f else total.toFloat() / trackedPoints.size.toFloat()
        val highest = trackedPoints.maxByOrNull { it.count }
        val lowest = trackedPoints.minByOrNull { it.count }
        val completedDays = trackedPoints.count { it.count < prefs.dailyLimit }
        val completionRate = if (trackedPoints.isEmpty()) {
            0
        } else {
            ((completedDays * 100f) / trackedPoints.size.toFloat()).toInt()
        }

        val zone = dateProvider.currentZoneId()
        val hourlyBuckets = if (todayEvents.isEmpty()) {
            emptyList()
        } else {
            val countsByHour = todayEvents.groupingBy { event ->
                Instant.ofEpochMilli(event.timestamp).atZone(zone).hour
            }.eachCount()
            (0..23).map { hour -> HourlyBucket(hour = hour, count = countsByHour[hour] ?: 0) }
        }

        val activePlatformMap = when (period) {
            StatsPeriod.DAY -> dayPkgs
            StatsPeriod.WEEK -> weekPkgs
            StatsPeriod.MONTH -> monthPkgs
        }

        val streak = streakCalculator.calculate(
            today = today,
            dailyLimit = prefs.dailyLimit,
            dailyTotals = allTotals,
            trackedDates = trackedDates,
        )

        StatsUiState(
            isLoading = false,
            selectedPeriod = period,
            dailyLimit = prefs.dailyLimit,
            totalVideos = total,
            averageDailyVideos = avg,
            highestDay = highest,
            lowestDay = lowest,
            goalsCompletedDays = completedDays,
            trackedDaysCount = trackedPoints.size,
            goalCompletionRatePercent = completionRate,
            dailySeries = series,
            hourlyDistribution = hourlyBuckets,
            platformBreakdown = SupportedPlatform.entries.associateWith { activePlatformMap[it] ?: 0 },
            streak = streak,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatsUiState(),
    )

    fun selectPeriod(period: StatsPeriod) {
        selectedPeriod.value = period
    }
}
