package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.Transaction
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GreedyCutPlannerServiceTest {

    private val planner = GreedyCutPlannerService()

    @Test
    fun plannerExcludesFixedCostsAndRespectsFloorsAndReject() {
        val start = LocalDate.of(2026, 12, 1)
        val today = LocalDate.of(2026, 12, 10)
        val payday = LocalDate.of(2027, 1, 1)
        val categories = listOf(
            Category("kost", "Kost", true, 0L),
            Category("makan", "Makan", false, 20_000L),
            Category("jajan", "Jajan", false, 5_000L)
        )
        val txs = listOf(
            Transaction("1", 1_000_000L, "kost", "Kost", TransactionSource.MANUAL, start, 1L),
            Transaction("2", 500_000L, "makan", "Warteg", TransactionSource.MANUAL, start.plusDays(1), 2L),
            Transaction("3", 400_000L, "jajan", "Kopi", TransactionSource.MANUAL, start.plusDays(2), 3L)
        )
        val forecast = ForecastResult(
            runOutDate = LocalDate.of(2026, 12, 24),
            paydayDate = payday,
            projectedTotalSpend = 2_300_000L,
            remainingBudget = 100_000L,
            gapToPayday = 300_000L,
            dailyBurnRate = 90_000L,
            lowConfidence = false,
            observedDays = 10
        )

        val plan = planner.plan(forecast, categories, txs, start, emptySet(), today)
        assertTrue(plan.cuts.none { it.categoryId == "kost" })
        assertTrue(plan.cuts.all { it.suggestedDailyLimit >= it.floorPerDay })

        val replanned = planner.plan(forecast, categories, txs, start, setOf("makan"), today)
        assertTrue(replanned.cuts.none { it.categoryId == "makan" })
    }
}
