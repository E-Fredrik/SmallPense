package com.cukupsampaigajian.ui.uistates

import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.CutPlan
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.SavingsGoal
import com.cukupsampaigajian.enum.ReminderChannel
import com.cukupsampaigajian.ui.model.Suggestion
import com.cukupsampaigajian.ui.model.TelegramLinkStatus
import com.cukupsampaigajian.ui.model.Transaction
import com.cukupsampaigajian.ui.model.UserProfile
import com.cukupsampaigajian.ui.model.WhatsappLinkStatus

data class MainUiState(
    val isLoading: Boolean = true,
    val isOnboardingComplete: Boolean = false,
    val isSignedIn: Boolean = false,
    val userEmail: String? = null,
    val authLoading: Boolean = false,
    val authError: String? = null,
    val authNotice: String? = null,
    val pendingVerificationEmail: String? = null,
    val profile: UserProfile? = null,
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val forecast: ForecastResult? = null,
    val cutPlan: CutPlan? = null,
    val suggestions: List<Suggestion> = emptyList(),
    val isLoadingSuggestions: Boolean = false,
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val whatsappStatus: WhatsappLinkStatus = WhatsappLinkStatus(false, null, null, null),
    val telegramStatus: TelegramLinkStatus = TelegramLinkStatus(false, null, null, null, null, ReminderChannel.APP),
    val captureEnabled: Boolean = true,
    val lastDeletedTransactionId: String? = null,
    val errorMessage: String? = null
)
