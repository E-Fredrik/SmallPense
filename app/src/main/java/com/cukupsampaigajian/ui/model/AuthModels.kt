package com.cukupsampaigajian.ui.model

import java.time.LocalDate

data class UserProfile(
    val userId: String,
    val paydayDay: Int,
    val monthlyIncome: Long,
    val estimatedDailySpend: Long,
    val targetEndBalance: Long = 0L
)

data class PayCycle(
    val startDate: LocalDate,
    val paydayDate: LocalDate,
    val monthlyIncome: Long,
    val estimatedDailySpend: Long
)
