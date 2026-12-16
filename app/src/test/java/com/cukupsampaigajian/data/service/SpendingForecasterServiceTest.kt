package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.PayCycle
import com.cukupsampaigajian.ui.model.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SpendingForecasterServiceTest {

    private val forecaster = SpendingForecasterService()
    private val categories = listOf(
        Category("kost", "Kost", true, 0L),
        Category("makan", "Makan", false, 20_000L)
    )

    @Test
    fun coldStartMarksLowConfidence() {
        val start = LocalDate.of(2026, 12, 1)
        val cycle = PayCycle(start, start.plusMonths(1), 2_000_000L, 50_000L)
        val result = forecaster.forecast(
            cycle = cycle,
            transactions = emptyList(),
            categories = categories,
            today = start.plusDays(2)
        )
        assertTrue(result.lowConfidence)
    }

    @Test
    fun highSpendPredictsRunOutBeforePayday() {
        val start = LocalDate.of(2026, 12, 1)
        val cycle = PayCycle(start, start.plusMonths(1), 1_000_000L, 50_000L)
        val txs = (0..7).map { day ->
            Transaction(
                id = "tx-$day",
                amount = 100_000L,
                categoryId = "makan",
                merchant = "Warteg",
                source = TransactionSource.MANUAL,
                occurredOn = start.plusDays(day.toLong()),
                updatedAtEpochMs = day.toLong()
            )
        }
        val result = forecaster.forecast(
            cycle = cycle,
            transactions = txs,
            categories = categories,
            today = start.plusDays(7)
        )
        assertFalse(result.isOnTrack)
        assertTrue(result.gapToPayday > 0L)
    }

    @Test
    fun singleOutlierDayDoesNotInflateDailyBurnRate() {
        val start = LocalDate.of(2026, 12, 1)
        val cycle = PayCycle(start, start.plusMonths(1), 5_000_000L, 50_000L)
        val txs = (0..7).map { day ->
            Transaction(
                id = "tx-$day",
                amount = if (day == 4) 1_500_000L else 50_000L,
                categoryId = "makan",
                merchant = if (day == 4) "Darurat" else "Warteg",
                source = TransactionSource.MANUAL,
                occurredOn = start.plusDays(day.toLong()),
                updatedAtEpochMs = day.toLong()
            )
        }
        val result = forecaster.forecast(
            cycle = cycle,
            transactions = txs,
            categories = categories,
            today = start.plusDays(7)
        )
        assertTrue(result.dailyBurnRate < 100_000L)
        assertTrue(result.remainingBudget == 5_000_000L - (7 * 50_000L + 1_500_000L))
    }
}
