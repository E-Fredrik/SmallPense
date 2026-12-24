package com.cukupsampaigajian.forecast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendingForecasterTest {

    private val forecaster = SpendingForecaster()

    @Test
    fun fitsKnownLinearSpendAndFindsRunOutDay() {
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 50_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L
        )

        assertEquals(50_000.0, result.slopeDay, 1.0)
        assertEquals(1_500_000L, result.projectedSpendByPaydayRupiah)
        assertEquals(20, result.runOutDayIndex)
        assertTrue(result.rSquared > 0.99)
    }

    @Test
    fun returnsNullRunOutDayWhenMoneyLasts() {
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 20_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L
        )

        assertNull(result.runOutDayIndex)
        assertEquals(600_000L, result.projectedSpendByPaydayRupiah)
    }

    @Test
    fun timeSplitEvaluatesWithoutShuffling() {
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 30_000L)
        }

        val mae = forecaster.timeSplitMae(history, trainFraction = 0.8)

        assertEquals(0.0, mae, 5.0)
    }
}
