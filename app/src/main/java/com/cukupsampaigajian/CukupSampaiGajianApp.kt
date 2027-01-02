package com.cukupsampaigajian

import android.app.Application
import com.cukupsampaigajian.budget.CategoryRepository
import com.cukupsampaigajian.budget.InMemoryCategoryRepository
import com.cukupsampaigajian.data.local.AppDatabase
import com.cukupsampaigajian.data.local.LocalPreferences
import com.cukupsampaigajian.data.remote.SupabaseClientProvider
import com.cukupsampaigajian.data.repository.AuthProfileRepository
import com.cukupsampaigajian.data.repository.DefaultAuthProfileRepository
import com.cukupsampaigajian.data.repository.TransactionRepository
import com.cukupsampaigajian.data.repository.DefaultTransactionRepository
import com.cukupsampaigajian.data.service.NotificationPipeline
import com.cukupsampaigajian.notifications.NotificationSpendingRecorder

class CukupSampaiGajianApp : Application() {
    private val database by lazy { AppDatabase.build(this) }
    val authProfileRepository: AuthProfileRepository by lazy {
        DefaultAuthProfileRepository(LocalPreferences(this), SupabaseClientProvider.createOrNull())
    }
    val transactionRepository: TransactionRepository by lazy { DefaultTransactionRepository(database.transactionDao()) }
    val categoryRepository: CategoryRepository by lazy { InMemoryCategoryRepository() }

    override fun onCreate() {
        super.onCreate()
        NotificationPipeline.handler =
            NotificationSpendingRecorder(transactionRepository)
    }
}
