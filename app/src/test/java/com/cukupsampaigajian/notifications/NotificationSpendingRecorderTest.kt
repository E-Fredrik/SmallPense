package com.cukupsampaigajian.notifications

import com.cukupsampaigajian.data.repository.TransactionRepository
import com.cukupsampaigajian.data.service.IncomingNotification
import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Transaction
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

private class RecordingRepository : TransactionRepository {
    val added = mutableListOf<Transaction>()
    var failNext = false

    override fun observeAll(): Flow<List<Transaction>> = flowOf(added)

    override fun observeByCycle(startDate: LocalDate, endDate: LocalDate): Flow<List<Transaction>> = flowOf(added)

    override suspend fun add(
        amount: Long,
        categoryId: String,
        merchant: String,
        source: TransactionSource,
        occurredOn: LocalDate
    ): Transaction {
        if (failNext) {
            failNext = false
            throw IllegalStateException("disk full")
        }
        val transaction = Transaction("tx-${added.size}", amount, categoryId, merchant, source, occurredOn, 0L)
        added += transaction
        return transaction
    }

    override suspend fun update(transaction: Transaction) = Unit

    override suspend fun softDelete(id: String) = Unit

    override suspend fun restore(id: String) = Unit
}

class NotificationSpendingRecorderTest {
    private val repository = RecordingRepository()
    private val recorder = NotificationSpendingRecorder(repository)
    private val start = Instant.parse("2026-12-23T03:00:00Z").toEpochMilli()

    private fun expense(amount: String = "10,000.00", category: String = "Makanan", afterSeconds: Long = 0) =
        IncomingNotification(
            "com.bca",
            "BCA mobile",
            "Financial Diary: Pengeluaran sebesar IDR $amount di kategori $category.",
            start + afterSeconds * 1_000
        )

    private fun handle(vararg notifications: IncomingNotification) =
        runBlocking { notifications.forEach { recorder.handle(it) } }

    @Test
    fun recordsAnExpenseAsANotificationTransaction() {
        handle(expense())

        assertEquals(
            listOf(
                Transaction(
                    "tx-0", 10_000L, "makan", "Makanan", TransactionSource.NOTIFICATION,
                    LocalDate.of(2026, 12, 23), 0L
                )
            ),
            repository.added
        )
    }

    @Test
    fun recordsARepostedNotificationOnlyOnce() {
        handle(expense(), expense(), expense(afterSeconds = 90))

        assertEquals(1, repository.added.size)
    }

    @Test
    fun recordsTheSamePaymentAgainAfterTheWindow() {
        handle(expense(), expense(afterSeconds = 121))

        assertEquals(2, repository.added.size)
    }

    @Test
    fun recordsDifferentAmountsAndCategoriesSeparately() {
        handle(expense(), expense(amount = "12,000.00"), expense(category = "Transportasi"))

        assertEquals(listOf("makan", "makan", "transport"), repository.added.map { it.categoryId })
    }

    @Test
    fun mapsUnknownCategoriesToLainnya() {
        handle(expense(category = "Biaya Admin"))

        assertEquals("lainnya", repository.added.single().categoryId)
    }

    @Test
    fun skipsPendingPaymentsAndRecordsThemOnceSuccessful() {
        fun gopay(text: String) = IncomingNotification("com.gojek.app", "GoPay", text, start)

        handle(
            gopay("Pembayaran Rp25.000 ke Warung Contoh sedang diproses"),
            gopay("Transaksi Rp25.000 pending"),
            gopay("Menunggu pembayaran Rp25.000"),
            gopay("Pembayaran Rp25.000 ke Warung Contoh berhasil")
        )

        assertEquals(listOf("Warung Contoh"), repository.added.map { it.merchant })
    }

    @Test
    fun allowsARetryWhenSavingFailed() {
        repository.failNext = true
        runCatching { handle(expense()) }

        handle(expense())

        assertEquals(1, repository.added.size)
    }
}
