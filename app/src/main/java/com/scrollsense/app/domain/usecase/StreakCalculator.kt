package com.scrollsense.app.domain.usecase

import java.time.LocalDate
import javax.inject.Inject

data class StreakResult(
    val currentStreak: Int,
    val bestStreak: Int,
)

/**
 * Calculates consecutive tracked local days strictly under the daily limit.
 * Days with missing tracking data never count as successful days.
 */
class StreakCalculator @Inject constructor() {

    fun calculate(
        today: LocalDate,
        dailyLimit: Int,
        dailyTotals: Map<LocalDate, Int>,
        trackedDates: Set<LocalDate>,
    ): StreakResult {
        if (dailyLimit <= 0 || trackedDates.isEmpty()) {
            return StreakResult(currentStreak = 0, bestStreak = 0)
        }

        // Best streak across all tracked local dates
        val sortedTracked = trackedDates.sorted()
        var best = 0
        var run = 0
        var previousDate: LocalDate? = null

        for (date in sortedTracked) {
            val count = dailyTotals[date] ?: 0
            val underLimit = count < dailyLimit
            if (!underLimit) {
                run = 0
                previousDate = date
                continue
            }
            run = if (previousDate != null && previousDate.plusDays(1) == date) {
                run + 1
            } else {
                1
            }
            if (run > best) {
                best = run
            }
            previousDate = date
        }

        // Current streak walking backwards from today (or yesterday if today hasn't had any session yet,
        // wait: if today has tracking data and is >= limit, streak is 0; if today has no tracking data,
        // check yesterday so an active streak isn't broken mid-morning before first reel, unless yesterday also lacks tracking).
        var current = 0
        var cursor = if (today in trackedDates) {
            today
        } else {
            today.minusDays(1)
        }

        while (cursor in trackedDates) {
            val count = dailyTotals[cursor] ?: 0
            if (count < dailyLimit) {
                current++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }

        return StreakResult(
            currentStreak = current,
            bestStreak = maxOf(best, current),
        )
    }
}
