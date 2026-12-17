package com.cukupsampaigajian.utils

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class FormattersTest {
    @Test
    fun rupiahUsesDotGrouping() {
        assertEquals("Rp 1.500.000", CurrencyFormatter.formatRupiah(1_500_000L))
    }

    @Test
    fun rupiahZero() {
        assertEquals("Rp 0", CurrencyFormatter.formatRupiah(0L))
    }

    @Test
    fun cycleStartsThisMonthOnOrAfterPayday() {
        val range = DateUtils.currentCycleRange(25, LocalDate.of(2026, 12, 25))
        assertEquals(LocalDate.of(2026, 12, 25) to LocalDate.of(2027, 1, 25), range)
    }

    @Test
    fun cycleStartsLastMonthBeforePayday() {
        val range = DateUtils.currentCycleRange(25, LocalDate.of(2026, 12, 17))
        assertEquals(LocalDate.of(2026, 11, 25) to LocalDate.of(2026, 12, 25), range)
    }

    @Test
    fun paydayIsClampedTo28() {
        val range = DateUtils.currentCycleRange(31, LocalDate.of(2026, 12, 29))
        assertEquals(LocalDate.of(2026, 12, 28) to LocalDate.of(2027, 1, 28), range)
    }
}
