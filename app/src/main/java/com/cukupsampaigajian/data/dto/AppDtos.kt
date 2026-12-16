package com.cukupsampaigajian.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileDto(
    @SerialName("user_id") val userId: String,
    @SerialName("payday_day") val paydayDay: Int,
    @SerialName("monthly_income") val monthlyIncome: Long,
    @SerialName("estimated_daily_spend") val estimatedDailySpend: Long = 50_000L
)

@Serializable
data class CategoryDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    @SerialName("is_fixed") val isFixed: Boolean,
    @SerialName("floor_per_day") val floorPerDay: Long
)

@Serializable
data class TransactionDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val amount: Long,
    @SerialName("category_id") val categoryId: String,
    val merchant: String,
    val source: String,
    @SerialName("occurred_on") val occurredOn: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class SavingsGoalDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val kind: String,
    @SerialName("target_amount") val targetAmount: Long,
    @SerialName("saved_amount") val savedAmount: Long,
    @SerialName("due_on") val dueOn: String? = null
)

@Serializable
data class WhatsappLinkDto(
    @SerialName("user_id") val userId: String,
    @SerialName("phone_number") val phoneNumber: String? = null,
    @SerialName("link_code") val linkCode: String? = null,
    @SerialName("code_expires_at") val codeExpiresAt: String? = null,
    @SerialName("linked_at") val linkedAt: String? = null
)

@Serializable
data class TelegramLinkDto(
    @SerialName("user_id") val userId: String,
    @SerialName("chat_id") val chatId: Long? = null,
    val username: String? = null,
    @SerialName("link_code") val linkCode: String? = null,
    @SerialName("code_expires_at") val codeExpiresAt: String? = null,
    @SerialName("linked_at") val linkedAt: String? = null,
    @SerialName("reminder_channel") val reminderChannel: String = "app"
)

@Serializable
data class ForecastSnapshotDto(
    @SerialName("user_id") val userId: String,
    @SerialName("run_out_on") val runOutOn: String,
    @SerialName("payday_on") val paydayOn: String,
    @SerialName("projected_spend") val projectedSpend: Long,
    @SerialName("low_confidence") val lowConfidence: Boolean,
    @SerialName("computed_at") val computedAt: String
)

@Serializable
data class SuggestRequestDto(
    val cuts: List<CutItemRequestDto>,
    val city: String = "Surabaya"
)

@Serializable
data class CutItemRequestDto(
    val category: String,
    @SerialName("current_daily") val currentDaily: Long,
    @SerialName("target_daily") val targetDaily: Long
)

@Serializable
data class SuggestionItemDto(
    val category: String,
    val title: String,
    val tip: String
)

@Serializable
data class SuggestResponseDto(
    val suggestions: List<SuggestionItemDto>
)
