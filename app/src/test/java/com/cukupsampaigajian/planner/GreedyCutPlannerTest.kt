package com.cukupsampaigajian.planner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GreedyCutPlannerTest {

    private val planner = GreedyCutPlanner()

    @Test
    fun neverTouchesFixedCategoriesOrCutsBelowFloorAndRespectsCap() {
        val categories = listOf(
            CategorySpendInput("kost", "Kost", isFixed = true, currentDailyRupiah = 100_000L, dailyFloorRupiah = 0L),
            CategorySpendInput("makan", "Makan", isFixed = false, currentDailyRupiah = 50_000L, dailyFloorRupiah = 20_000L),
            CategorySpendInput("hiburan", "Hiburan", isFixed = false, currentDailyRupiah = 40_000L, dailyFloorRupiah = 0L)
        )

        val result = planner.planCuts(
            categories = categories,
            shortfallRupiah = 500_000L,
            remainingDays = 10
        )

        assertTrue(result.cuts.none { it.categoryId == "kost" })
        val hiburanCut = result.cuts.first { it.categoryId == "hiburan" }
        assertEquals(30_000L, hiburanCut.targetDailyRupiah)
        assertEquals(10_000L, hiburanCut.dailyCutRupiah)
        val makanCut = result.cuts.first { it.categoryId == "makan" }
        assertEquals(37_500L, makanCut.targetDailyRupiah)
        assertTrue(makanCut.targetDailyRupiah >= 20_000L)
        assertFalse(result.isFullyCovered)
    }

    @Test
    fun picksLargestSlackFirstAndReportsRemainingShortfallWhenExhausted() {
        val categories = listOf(
            CategorySpendInput("jajan", "Jajan", isFixed = false, currentDailyRupiah = 20_000L, dailyFloorRupiah = 10_000L),
            CategorySpendInput("belanja", "Belanja", isFixed = false, currentDailyRupiah = 30_000L, dailyFloorRupiah = 0L)
        )

        val result = planner.planCuts(
            categories = categories,
            shortfallRupiah = 500_000L,
            remainingDays = 10,
            maxCutPercent = 100
        )

        assertEquals("belanja", result.cuts[0].categoryId)
        assertEquals(400_000L, result.totalSavedRupiah)
        assertEquals(100_000L, result.remainingShortfallRupiah)
        assertFalse(result.isFullyCovered)
    }

    @Test
    fun returnsEmptyCutsWhenShortfallIsZero() {
        val categories = listOf(
            CategorySpendInput("makan", "Makan", isFixed = false, currentDailyRupiah = 50_000L, dailyFloorRupiah = 15_000L)
        )

        val result = planner.planCuts(categories, shortfallRupiah = 0L, remainingDays = 10)

        assertTrue(result.cuts.isEmpty())
        assertEquals(0L, result.totalSavedRupiah)
        assertTrue(result.isFullyCovered)
    }
}
