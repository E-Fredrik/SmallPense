package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.local.TransactionDao
import com.cukupsampaigajian.data.local.TransactionEntity
import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.util.UUID

interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>
    fun observeByCycle(startDate: LocalDate, endDate: LocalDate): Flow<List<Transaction>>
    suspend fun add(
        amount: Long,
        categoryId: String,
        merchant: String,
        source: TransactionSource,
        occurredOn: LocalDate
    ): Transaction
    suspend fun update(transaction: Transaction)
    suspend fun softDelete(id: String)
    suspend fun restore(id: String)
}

class DefaultTransactionRepository(
    private val dao: TransactionDao,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : TransactionRepository {

    override fun observeAll(): Flow<List<Transaction>> =
        dao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeByCycle(startDate: LocalDate, endDate: LocalDate): Flow<List<Transaction>> =
        dao.observeByRange(startDate.toString(), endDate.toString()).map { list ->
            list.map { it.toDomain() }
        }

    override suspend fun add(
        amount: Long,
        categoryId: String,
        merchant: String,
        source: TransactionSource,
        occurredOn: LocalDate
    ): Transaction {
        require(amount > 0L) { "Amount must be positive" }
        val entity = TransactionEntity(
            id = newId(),
            amount = amount,
            categoryId = categoryId,
            merchant = merchant.trim(),
            source = source.wireValue,
            occurredOn = occurredOn.toString(),
            updatedAtEpochMs = nowMillis(),
            deleted = false,
            synced = false
        )
        dao.upsert(entity)
        return entity.toDomain()
    }

    override suspend fun update(transaction: Transaction) {
        require(transaction.amount > 0L) { "Amount must be positive" }
        dao.upsert(
            TransactionEntity(
                id = transaction.id,
                amount = transaction.amount,
                categoryId = transaction.categoryId,
                merchant = transaction.merchant.trim(),
                source = transaction.source.wireValue,
                occurredOn = transaction.occurredOn.toString(),
                updatedAtEpochMs = nowMillis(),
                deleted = transaction.deleted,
                synced = false
            )
        )
    }

    override suspend fun softDelete(id: String) {
        dao.softDelete(id, nowMillis())
    }

    override suspend fun restore(id: String) {
        dao.restore(id, nowMillis())
    }

    private fun TransactionEntity.toDomain(): Transaction = Transaction(
        id = id,
        amount = amount,
        categoryId = categoryId,
        merchant = merchant,
        source = TransactionSource.fromWire(source),
        occurredOn = LocalDate.parse(occurredOn),
        updatedAtEpochMs = updatedAtEpochMs,
        deleted = deleted
    )
}
