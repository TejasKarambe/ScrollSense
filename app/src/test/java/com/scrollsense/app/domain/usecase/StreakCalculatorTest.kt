package com.scrollsense.app.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakCalculatorTest {

    private val calculator = StreakCalculator()
    private val today = LocalDate.of(2026, 12, 17)

    @Test
    fun `missing tracking data does not count as a successful day`() {
        val trackedDates = setOf(
            today.minusDays(4),
            today.minusDays(3),
            // minusDays(2) has NO tracking data -> breaks streak
            today.minusDays(1),
            today,
        )
        val totals = mapOf(
            today.minusDays(4) to 20,
            today.minusDays(3) to 30,
            today.minusDays(1) to 15,
            today to 10,
        )

        val result = calculator.calculate(
            today = today,
            dailyLimit = 100,
            dailyTotals = totals,
            trackedDates = trackedDates,
        )

        assertEquals(2, result.currentStreak)
        assertEquals(2, result.bestStreak)
    }

    @Test
    fun `exceeding limit resets current streak while preserving best streak`() {
        val trackedDates = setOf(
            today.minusDays(4),
            today.minusDays(3),
            today.minusDays(2),
            today.minusDays(1),
            today,
        )
        val totals = mapOf(
            today.minusDays(4) to 40,
            today.minusDays(3) to 50,
            today.minusDays(2) to 60,
            today.minusDays(1) to 100, // reached limit (not strictly under)
            today to 12,
        )

        val result = calculator.calculate(
            today = today,
            dailyLimit = 100,
            dailyTotals = totals,
            trackedDates = trackedDates,
        )

        assertEquals(1, result.currentStreak)
        assertEquals(3, result.bestStreak)
    }

    @Test
    fun `empty history returns zero streak`() {
        val result = calculator.calculate(
            today = today,
            dailyLimit = 100,
            dailyTotals = emptyMap(),
            trackedDates = emptySet(),
        )
        assertEquals(0, result.currentStreak)
        assertEquals(0, result.bestStreak)
    }
}
