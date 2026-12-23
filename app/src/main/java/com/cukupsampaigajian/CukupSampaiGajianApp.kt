package com.cukupsampaigajian

import android.app.Application
import com.cukupsampaigajian.data.local.AppDatabase
import com.cukupsampaigajian.data.repository.DefaultTransactionRepository
import com.cukupsampaigajian.data.service.NotificationPipeline
import com.cukupsampaigajian.notifications.NotificationSpendingRecorder

class CukupSampaiGajianApp : Application() {
    private val database by lazy { AppDatabase.build(this) }

    override fun onCreate() {
        super.onCreate()
        NotificationPipeline.handler =
            NotificationSpendingRecorder(DefaultTransactionRepository(database.transactionDao()))
    }
}
