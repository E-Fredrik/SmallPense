package com.cukupsampaigajian.notifications

import com.cukupsampaigajian.data.repository.TransactionRepository
import com.cukupsampaigajian.data.service.IncomingNotification
import com.cukupsampaigajian.data.service.NotificationHandler
import com.cukupsampaigajian.enum.TransactionSource
import kotlin.math.abs
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class NotificationSpendingRecorder(
    private val repository: TransactionRepository
) : NotificationHandler {
    private val mutex = Mutex()
    private val recentlyRecorded = mutableMapOf<ParsedSpending, Long>()

    override suspend fun handle(notification: IncomingNotification) {
        val spending = SpendingNotificationParser.parse(notification) ?: return
        val postedAt = notification.postedAtMillis

        mutex.withLock {
            recentlyRecorded.values.removeAll { abs(postedAt - it) > DUPLICATE_WINDOW_MILLIS }
            if (spending in recentlyRecorded) return

            repository.add(
                amount = spending.amountRupiah,
                categoryId = categoryIdFor(spending.category),
                merchant = spending.merchant ?: spending.category ?: spending.sourceApp,
                source = TransactionSource.NOTIFICATION,
                occurredOn = spending.date
            )
            recentlyRecorded[spending] = postedAt
        }
    }

    private fun categoryIdFor(bankCategory: String?): String =
        when (bankCategory?.lowercase()) {
            "makanan" -> "makan"
            "transportasi" -> "transport"
            "belanja bulanan" -> "belanja"
            else -> "lainnya"
        }

    private companion object {
        const val DUPLICATE_WINDOW_MILLIS = 120_000L
    }
}
