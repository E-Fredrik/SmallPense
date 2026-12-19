package com.cukupsampaigajian.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    @SerialName("user_id") val userId: String,
    @SerialName("payday_day") val paydayDay: Int,
    @SerialName("monthly_income") val monthlyIncome: Long,
    @SerialName("estimated_daily_spend") val estimatedDailySpend: Long = 50_000L,
    @SerialName("target_end_balance") val targetEndBalance: Long = 0L
)
