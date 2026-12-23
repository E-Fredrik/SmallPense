package com.cukupsampaigajian.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CategoryDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val name: String,
    @SerialName("is_fixed") val isFixed: Boolean = false,
    @SerialName("floor_per_day") val floorPerDay: Long = 0L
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
data class TransactionUpsertDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val amount: Long,
    @SerialName("category_id") val categoryId: String,
    val merchant: String,
    val source: String,
    @SerialName("occurred_on") val occurredOn: String,
    @SerialName("updated_at") val updatedAt: String,
    val deleted: Boolean = false
)

@Serializable
data class SavingsGoalDto(
    val id: String,
    @SerialName("user_id") val userId: String,
    val kind: String,
    @SerialName("target_amount") val targetAmount: Long = 0L,
    @SerialName("saved_amount") val savedAmount: Long = 0L,
    @SerialName("due_on") val dueOn: String? = null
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
    @SerialName("low_confidence") val lowConfidence: Boolean = false,
    @SerialName("computed_at") val computedAt: String
)
