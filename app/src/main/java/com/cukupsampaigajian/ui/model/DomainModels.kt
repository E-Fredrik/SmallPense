package com.cukupsampaigajian.ui.model

import com.cukupsampaigajian.enum.ReminderChannel
import com.cukupsampaigajian.enum.SavingsKind
import com.cukupsampaigajian.enum.TransactionSource
import java.time.LocalDate

data class UserProfile(
    val userId: String,
    val paydayDay: Int,
    val monthlyIncome: Long,
    val estimatedDailySpend: Long
)

data class Category(
    val id: String,
    val name: String,
    val isFixed: Boolean,
    val floorPerDay: Long
)

data class Transaction(
    val id: String,
    val amount: Long,
    val categoryId: String,
    val merchant: String,
    val source: TransactionSource,
    val occurredOn: LocalDate,
    val updatedAtEpochMs: Long,
    val deleted: Boolean = false
)

data class PayCycle(
    val startDate: LocalDate,
    val paydayDate: LocalDate,
    val monthlyIncome: Long,
    val estimatedDailySpend: Long
)

data class ForecastResult(
    val runOutDate: LocalDate,
    val paydayDate: LocalDate,
    val projectedTotalSpend: Long,
    val remainingBudget: Long,
    val gapToPayday: Long,
    val dailyBurnRate: Long,
    val lowConfidence: Boolean,
    val observedDays: Int
) {
    val isOnTrack: Boolean
        get() = !runOutDate.isBefore(paydayDate)
}

data class CutItem(
    val categoryId: String,
    val categoryName: String,
    val currentDailySpend: Long,
    val suggestedDailyLimit: Long,
    val floorPerDay: Long,
    val totalCycleSaving: Long,
    val reason: String
)

data class CutPlan(
    val cuts: List<CutItem>,
    val coveredGap: Long,
    val shortfall: Long,
    val rejectedCategoryIds: Set<String>
)

data class Suggestion(
    val id: String,
    val categoryName: String,
    val title: String,
    val tip: String
)

data class SavingsGoal(
    val id: String,
    val kind: SavingsKind,
    val targetAmount: Long,
    val savedAmount: Long,
    val dueOn: LocalDate?
) {
    val progress: Float
        get() = if (targetAmount <= 0L) 0f else (savedAmount.toFloat() / targetAmount.toFloat()).coerceIn(0f, 1f)

    val remainingAmount: Long
        get() = (targetAmount - savedAmount).coerceAtLeast(0L)
}

data class WhatsappLinkStatus(
    val isLinked: Boolean,
    val phoneNumber: String?,
    val pendingCode: String?,
    val codeExpiresAtIso: String?
)

data class TelegramLinkStatus(
    val isLinked: Boolean,
    val username: String?,
    val pendingCode: String?,
    val codeExpiresAtIso: String?,
    val deepLink: String?,
    val reminderChannel: ReminderChannel
)
