package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.ui.model.PayCycle
import com.cukupsampaigajian.ui.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class AuthProfileRepositoryTest {

    @Test
    fun payCycleUsesCurrentMonthStartWhenOnOrAfterPayday() {
        val profile = UserProfile("u1", paydayDay = 25, monthlyIncome = 3_000_000L, estimatedDailySpend = 60_000L)
        val today = LocalDate.of(2026, 12, 26)
        val thisMonthPayday = today.withDayOfMonth(profile.paydayDay)
        val cycle = PayCycle(
            startDate = thisMonthPayday,
            paydayDate = thisMonthPayday.plusMonths(1),
            monthlyIncome = profile.monthlyIncome,
            estimatedDailySpend = profile.estimatedDailySpend
        )
        assertEquals(LocalDate.of(2026, 12, 25), cycle.startDate)
        assertEquals(LocalDate.of(2027, 1, 25), cycle.paydayDate)
    }

    @Test
    fun payCycleUsesPreviousMonthStartWhenBeforePayday() {
        val today = LocalDate.of(2026, 12, 18)
        val thisMonthPayday = today.withDayOfMonth(25)
        val cycle = PayCycle(
            startDate = thisMonthPayday.minusMonths(1),
            paydayDate = thisMonthPayday,
            monthlyIncome = 3_000_000L,
            estimatedDailySpend = 60_000L
        )
        assertEquals(LocalDate.of(2026, 11, 25), cycle.startDate)
        assertEquals(LocalDate.of(2026, 12, 25), cycle.paydayDate)
    }
}
