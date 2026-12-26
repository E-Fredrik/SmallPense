package com.cukupsampaigajian.forecast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpendingForecasterTest {

    private val forecaster = SpendingForecaster()

    @Test
    fun fitsConstantDailySpendAndFindsRunOutDay() {
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 50_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L
        )

        assertEquals(1_500_000L, result.projectedSpendByPaydayRupiah)
        assertEquals(20, result.runOutDayIndex)
    }

    @Test
    fun fitsWeekendAndUnevenSpendWithMonotonicCumulativeProjection() {
        val weekendDays = setOf(5, 6, 12, 13, 19, 20, 26, 27)
        val history = (0 until 14).map { day ->
            val spend = if (day in weekendDays) 80_000L else 30_000L + (day % 3) * 5_000L
            DailySpendPoint(
                dayIndex = day,
                isWeekend = day in weekendDays,
                dailyVariableSpendRupiah = spend
            )
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L,
            weekendDayIndices = weekendDays
        )

        assertTrue(result.slopeWeekend > 0.0)
        assertTrue(result.projectedSpendByPaydayRupiah > 1_000_000L)
        assertTrue(result.runOutDayIndex != null && result.runOutDayIndex in 14..29)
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

        assertEquals(0.0, mae, 500.0)
    }

    @Test
    fun underFiveDaysUsesUserEstimateOnly() {
        val history = (0 until 3).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 70_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 10,
            startingVariableBudgetRupiah = 1_000_000L,
            userDailyEstimateRupiah = 30_000L
        )

        assertTrue(result.lowConfidence)
        assertEquals(0.0, result.regressionWeight, 1e-6)
        assertEquals(210_000L + 7 * 30_000L, result.projectedSpendByPaydayRupiah)
    }

    @Test
    fun fiveToSixDaysBlendsWithUserEstimate() {
        val history = (0 until 5).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 70_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 10,
            startingVariableBudgetRupiah = 1_000_000L,
            userDailyEstimateRupiah = 30_000L
        )

        assertTrue(result.lowConfidence)
        assertEquals(5.0 / 7.0, result.regressionWeight, 1e-6)
        assertTrue(result.projectedSpendByPaydayRupiah in 500_000L..700_000L)
    }

    @Test
    fun nullEstimateUsesPureRegressionEvenUnderSevenDays() {
        val history = (0 until 3).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 50_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 10,
            startingVariableBudgetRupiah = 1_000_000L,
            userDailyEstimateRupiah = null
        )

        assertTrue(result.lowConfidence)
        assertEquals(1.0, result.regressionWeight, 1e-6)
        assertTrue(result.projectedSpendByPaydayRupiah >= 450_000L)
    }

    @Test
    fun sevenOrMoreDaysDisablesLowConfidenceFlag() {
        val history = (0 until 7).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 40_000L)
        }

        val result = forecaster.fitAndProject(
            history = history,
            totalCycleDays = 10,
            startingVariableBudgetRupiah = 1_000_000L,
            userDailyEstimateRupiah = 20_000L
        )

        assertEquals(false, result.lowConfidence)
        assertEquals(1.0, result.regressionWeight, 1e-6)
    }
}
