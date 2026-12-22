package com.cukupsampaigajian.budget

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailySpendingAggregatorTest {

    private val repo = InMemoryCategoryRepository()
    private val aggregator = DailySpendingAggregator(repo)

    @Test
    fun groupsByDayAndCategoryAndSplitsFixedVsVariable() {
        val day1 = LocalDate.of(2026, 12, 1)
        val day2 = LocalDate.of(2026, 12, 2)
        val transactions = listOf(
            BudgetTransaction(day1, "makan", 25_000L),
            BudgetTransaction(day1, "makan", 15_000L),
            BudgetTransaction(day1, "kost", 800_000L),
            BudgetTransaction(day2, "transport", 12_000L),
            BudgetTransaction(day2, "pulsa", 50_000L)
        )

        val result = aggregator.aggregate(transactions, day1, day2)

        assertEquals(2, result.size)

        assertEquals(day1, result[0].date)
        assertEquals(800_000L, result[0].fixedRupiah)
        assertEquals(40_000L, result[0].variableRupiah)
        assertEquals(840_000L, result[0].totalRupiah)
        assertEquals(40_000L, result[0].byCategoryRupiah["makan"])
        assertEquals(800_000L, result[0].byCategoryRupiah["kost"])
        assertFalse(result[0].isConfirmedZero)

        assertEquals(day2, result[1].date)
        assertEquals(50_000L, result[1].fixedRupiah)
        assertEquals(12_000L, result[1].variableRupiah)
        assertFalse(result[1].isConfirmedZero)
    }

    @Test
    fun omitsUnconfirmedEmptyDaysAndFillsConfirmedZeroDays() {
        val day1 = LocalDate.of(2026, 12, 1)
        val day2 = LocalDate.of(2026, 12, 2)
        val day3 = LocalDate.of(2026, 12, 3)
        val transactions = listOf(
            BudgetTransaction(day1, "makan", 20_000L)
        )

        val result = aggregator.aggregate(
            transactions = transactions,
            startDate = day1,
            endDate = day3,
            confirmedZeroDates = setOf(day3)
        )

        assertEquals(2, result.size)
        assertEquals(day1, result[0].date)
        assertEquals(day3, result[1].date)
        assertEquals(0L, result[1].fixedRupiah)
        assertEquals(0L, result[1].variableRupiah)
        assertTrue(result[1].byCategoryRupiah.isEmpty())
        assertTrue(result[1].isConfirmedZero)
    }

    @Test
    fun ignoresTransactionsOutsideCycleRange() {
        val start = LocalDate.of(2026, 12, 5)
        val end = LocalDate.of(2026, 12, 10)
        val transactions = listOf(
            BudgetTransaction(LocalDate.of(2026, 12, 4), "makan", 30_000L),
            BudgetTransaction(LocalDate.of(2026, 12, 6), "makan", 20_000L),
            BudgetTransaction(LocalDate.of(2026, 12, 11), "makan", 50_000L)
        )

        val result = aggregator.aggregate(transactions, start, end)

        assertEquals(1, result.size)
        assertEquals(LocalDate.of(2026, 12, 6), result[0].date)
        assertEquals(20_000L, result[0].variableRupiah)
    }
}
