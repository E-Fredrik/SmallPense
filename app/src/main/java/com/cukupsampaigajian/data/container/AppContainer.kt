package com.cukupsampaigajian.data.container

import android.content.Context
import com.cukupsampaigajian.BuildConfig
import com.cukupsampaigajian.data.local.AppDatabase
import com.cukupsampaigajian.data.local.LocalPreferences
import com.cukupsampaigajian.data.repository.AuthProfileRepository
import com.cukupsampaigajian.data.repository.CategoryRepository
import com.cukupsampaigajian.data.repository.DefaultAuthProfileRepository
import com.cukupsampaigajian.data.repository.DefaultCategoryRepository
import com.cukupsampaigajian.data.repository.DefaultSavingsRepository
import com.cukupsampaigajian.data.repository.DefaultSuggestionRepository
import com.cukupsampaigajian.data.repository.DefaultTelegramLinkRepository
import com.cukupsampaigajian.data.repository.DefaultTransactionRepository
import com.cukupsampaigajian.data.repository.DefaultWhatsappLinkRepository
import com.cukupsampaigajian.data.repository.SavingsRepository
import com.cukupsampaigajian.data.repository.SuggestionRepository
import com.cukupsampaigajian.data.repository.TelegramLinkRepository
import com.cukupsampaigajian.data.repository.TransactionRepository
import com.cukupsampaigajian.data.repository.WhatsappLinkRepository
import com.cukupsampaigajian.data.service.GreedyCutPlannerService
import com.cukupsampaigajian.data.service.NotificationParserService
import com.cukupsampaigajian.data.service.SpendingForecasterService
import com.cukupsampaigajian.data.service.SupabaseClientProvider

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val localPreferences: LocalPreferences = LocalPreferences(context)
    private val supabase = SupabaseClientProvider.createOrNull()

    val authProfileRepository: AuthProfileRepository = DefaultAuthProfileRepository(localPreferences, supabase)
    val categoryRepository: CategoryRepository = DefaultCategoryRepository(database.categoryDao())
    val transactionRepository: TransactionRepository = DefaultTransactionRepository(database.transactionDao(), supabase)
    val savingsRepository: SavingsRepository = DefaultSavingsRepository(database.savingsGoalDao())
    val suggestionRepository: SuggestionRepository = DefaultSuggestionRepository(supabase)
    val whatsappLinkRepository: WhatsappLinkRepository = DefaultWhatsappLinkRepository(supabase)

    val telegramLinkRepository: TelegramLinkRepository = DefaultTelegramLinkRepository(supabase, BuildConfig.TELEGRAM_BOT_USERNAME)
    val forecaster: SpendingForecasterService = SpendingForecasterService()
    val cutPlanner: GreedyCutPlannerService = GreedyCutPlannerService()
    val notificationParser: NotificationParserService = NotificationParserService()
}
