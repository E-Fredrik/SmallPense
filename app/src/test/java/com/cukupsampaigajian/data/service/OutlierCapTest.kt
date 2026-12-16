package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OutlierCapTest {

    @Test
    fun aSingleHugeDayIsCappedAtThreeTimesTheMedian() {
        assertEquals(listOf(50_000L, 50_000L, 50_000L, 150_000L), OutlierCap.cap(listOf(50_000L, 50_000L, 50_000L, 1_500_000L)))
    }

    @Test
    fun fewerThanThreeSpendingDaysAreLeftAlone() {
        val values = listOf(0L, 0L, 2_000_000L, 100_000L)
        assertEquals(values, OutlierCap.cap(values))
    }

    @Test
    fun zeroDaysAndSteadySpendingAreNotChanged() {
        val values = listOf(0L, 50_000L, 0L, 50_000L, 50_000L)
        assertEquals(values, OutlierCap.cap(values))
    }

    @Test
    fun plannerUsesTheCappedDailyAverageForACategory() {
        val start = LocalDate.of(2026, 12, 1)
        val today = start.plusDays(8)
        val categories = listOf(Category("makan", "Makan", false, 20_000L))
        val transactions = (0..8).map { day ->
            Transaction(
                "t$day",
                if (day == 8) 1_500_000L else 50_000L,
                "makan",
                "Warteg",
                TransactionSource.MANUAL,
                start.plusDays(day.toLong()),
                day.toLong()
            )
        }
        val forecast = ForecastResult(
            runOutDate = LocalDate.of(2026, 12, 20),
            paydayDate = LocalDate.of(2026, 12, 25),
            projectedTotalSpend = 3_000_000L,
            remainingBudget = 100_000L,
            gapToPayday = 100_000L,
            dailyBurnRate = 100_000L,
            lowConfidence = false,
            observedDays = 9
        )
        val plan = GreedyCutPlannerService().plan(forecast, categories, transactions, start, emptySet(), today)
        val makan = plan.adjustable.first { it.categoryId == "makan" }
        assertTrue(makan.currentDailySpend in 60_000L..62_000L)
    }
}
