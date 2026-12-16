package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ManualLimitPlannerTest {

    private val planner = GreedyCutPlannerService()
    private val start = LocalDate.of(2026, 12, 1)
    private val today = LocalDate.of(2026, 12, 10)
    private val categories = listOf(
        Category("makan", "Makan", false, 20_000L),
        Category("jajan", "Jajan", false, 5_000L),
        Category("hiburan", "Hiburan", false, 0L)
    )
    private val transactions = listOf(
        Transaction("1", 600_000L, "makan", "Warteg", TransactionSource.MANUAL, start.plusDays(1), 1L),
        Transaction("2", 300_000L, "jajan", "Kopi", TransactionSource.MANUAL, start.plusDays(2), 2L),
        Transaction("3", 400_000L, "hiburan", "Bioskop", TransactionSource.MANUAL, start.plusDays(3), 3L)
    )

    private fun forecast(gap: Long) = ForecastResult(
        runOutDate = LocalDate.of(2026, 12, 20),
        paydayDate = LocalDate.of(2026, 12, 25),
        projectedTotalSpend = 2_000_000L,
        remainingBudget = 100_000L,
        gapToPayday = gap,
        dailyBurnRate = 130_000L,
        lowConfidence = false,
        observedDays = 10
    )

    @Test
    fun withoutManualLimitsCoveredPlusShortfallEqualsGap() {
        val plan = planner.plan(forecast(500_000L), categories, transactions, start, emptySet(), today)
        assertEquals(500_000L, plan.coveredGap + plan.shortfall)
        assertTrue(plan.cuts.none { it.isManual })
    }

    @Test
    fun manualLimitIsKeptAndTheRestIsSpreadOverOtherCategories() {
        val plan = planner.plan(
            forecast(500_000L), categories, transactions, start, emptySet(), today,
            manualDailyLimits = mapOf("makan" to 30_000L)
        )
        val makan = plan.cuts.first { it.categoryId == "makan" }
        assertTrue(makan.isManual)
        assertEquals(30_000L, makan.suggestedDailyLimit)
        assertEquals(0L, plan.shortfall)
        assertTrue(plan.cuts.filter { !it.isManual }.all { it.categoryId != "makan" })
    }

    @Test
    fun manualLimitBelowTheFloorIsRaisedToTheFloor() {
        val plan = planner.plan(
            forecast(500_000L), categories, transactions, start, emptySet(), today,
            manualDailyLimits = mapOf("makan" to 1_000L)
        )
        assertEquals(20_000L, plan.cuts.first { it.categoryId == "makan" }.suggestedDailyLimit)
    }

    @Test
    fun zeroLimitDropsTheCategoryEntirelyEvenBelowItsFloor() {
        val plan = planner.plan(
            forecast(300_000L), categories, transactions, start, emptySet(), today,
            manualDailyLimits = mapOf("jajan" to 0L)
        )
        val jajan = plan.cuts.first { it.categoryId == "jajan" }
        assertTrue(jajan.isManual)
        assertEquals(0L, jajan.suggestedDailyLimit)
        assertEquals(30_000L * 15, jajan.totalCycleSaving)
    }

    @Test
    fun rejectedCategoryGetsNoCutAndStaysAdjustableAtCurrentSpend() {
        val plan = planner.plan(forecast(300_000L), categories, transactions, start, setOf("jajan"), today)
        assertTrue(plan.cuts.none { it.categoryId == "jajan" })
        val jajan = plan.adjustable.first { it.categoryId == "jajan" }
        assertEquals(jajan.currentDailySpend, jajan.suggestedDailyLimit)
        assertFalse(jajan.isManual)
        assertEquals(3, plan.adjustable.size)
    }

    @Test
    fun voluntarySavingIsAllowedWhenThereIsNoGap() {
        val plan = planner.plan(
            forecast(0L), categories, transactions, start, emptySet(), today,
            manualDailyLimits = mapOf("hiburan" to 20_000L)
        )
        val hiburan = plan.cuts.firstOrNull { it.categoryId == "hiburan" }
        assertNotNull(hiburan)
        assertTrue(hiburan!!.totalCycleSaving > 0L)
        assertEquals(0L, plan.shortfall)
    }
}
