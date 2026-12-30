package com.cukupsampaigajian.forecast

import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunOutCalculatorTest {

    private val calculator = RunOutCalculator()

    @Test
    fun computesRunOutDateAndShortfallWhenOverspending() {
        val start = LocalDate.of(2026, 12, 1)
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 50_000L)
        }

        val summary = calculator.compute(
            cycleStartDate = start,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L,
            history = history
        )

        assertEquals(LocalDate.of(2026, 12, 21), summary.runOutDate)
        assertEquals(1_500_000L, summary.projectedSpendByPaydayRupiah)
        assertEquals(500_000L, summary.shortfallRupiah)
        assertFalse(summary.moneyLastsUntilPayday)
    }

    @Test
    fun handlesMoneyLastingUntilPayday() {
        val start = LocalDate.of(2026, 12, 1)
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 20_000L)
        }

        val summary = calculator.compute(
            cycleStartDate = start,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L,
            history = history
        )

        assertNull(summary.runOutDate)
        assertEquals(600_000L, summary.projectedSpendByPaydayRupiah)
        assertEquals(0L, summary.shortfallRupiah)
        assertTrue(summary.moneyLastsUntilPayday)
    }

    @Test
    fun computeAndPublishSendsSummaryToSnapshotSink() = runBlocking {
        val start = LocalDate.of(2026, 12, 1)
        val history = (0 until 10).map { day ->
            DailySpendPoint(dayIndex = day, isWeekend = false, dailyVariableSpendRupiah = 40_000L)
        }
        var published: RunOutSummary? = null

        val result = calculator.computeAndPublish(
            cycleStartDate = start,
            totalCycleDays = 30,
            startingVariableBudgetRupiah = 1_000_000L,
            history = history,
            snapshotSink = ForecastSnapshotSink { published = it }
        )

        assertEquals(result, published)
        assertEquals(200_000L, published?.shortfallRupiah)
    }
}
