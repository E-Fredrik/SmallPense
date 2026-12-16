package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.ForecastSnapshotDto
import com.cukupsampaigajian.data.dto.TransactionDto
import com.cukupsampaigajian.data.local.TransactionDao
import com.cukupsampaigajian.data.local.TransactionEntity
import com.cukupsampaigajian.enum.TransactionSource
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.Transaction
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

interface TransactionRepository {
    fun observeAll(): Flow<List<Transaction>>
    fun observeByCycle(startDate: LocalDate, endDate: LocalDate): Flow<List<Transaction>>
    suspend fun add(amount: Long, categoryId: String, merchant: String, source: TransactionSource, occurredOn: LocalDate): Transaction
    suspend fun update(transaction: Transaction)
    suspend fun softDelete(id: String)
    suspend fun restore(id: String)
    suspend fun syncPending()
    suspend fun pullRemote()
    suspend fun uploadForecastSnapshot(result: ForecastResult)
}

class DefaultTransactionRepository(
    private val dao: TransactionDao,
    private val supabase: SupabaseClient?
) : TransactionRepository {

    override fun observeAll(): Flow<List<Transaction>> {
        return dao.observeActive().map { list -> list.map { it.toDomain() } }
    }

    override fun observeByCycle(startDate: LocalDate, endDate: LocalDate): Flow<List<Transaction>> {
        return dao.observeByRange(startDate.toString(), endDate.toString()).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun add(
        amount: Long,
        categoryId: String,
        merchant: String,
        source: TransactionSource,
        occurredOn: LocalDate
    ): Transaction {
        val now = System.currentTimeMillis()
        val entity = TransactionEntity(
            id = UUID.randomUUID().toString(),
            amount = amount,
            categoryId = categoryId,
            merchant = merchant.trim(),
            source = source.wireValue,
            occurredOn = occurredOn.toString(),
            updatedAtEpochMs = now,
            deleted = false,
            synced = false
        )
        dao.upsert(entity)
        syncPending()
        return entity.toDomain()
    }

    override suspend fun update(transaction: Transaction) {
        val entity = TransactionEntity(
            id = transaction.id,
            amount = transaction.amount,
            categoryId = transaction.categoryId,
            merchant = transaction.merchant.trim(),
            source = transaction.source.wireValue,
            occurredOn = transaction.occurredOn.toString(),
            updatedAtEpochMs = System.currentTimeMillis(),
            deleted = transaction.deleted,
            synced = false
        )
        dao.upsert(entity)
        syncPending()
    }

    override suspend fun softDelete(id: String) {
        dao.softDelete(id, System.currentTimeMillis())
        syncPending()
    }

    override suspend fun restore(id: String) {
        dao.restore(id, System.currentTimeMillis())
        syncPending()
    }

    override suspend fun syncPending() {
        val client = supabase ?: return
        val userId = client.auth.currentUserOrNull()?.id ?: return
        val unsynced = dao.getUnsynced()
        if (unsynced.isEmpty()) return
        runCatching {
            val dtos = unsynced.map { item ->
                val iso = Instant.ofEpochMilli(item.updatedAtEpochMs).toString()
                TransactionDto(
                    id = item.id,
                    userId = userId,
                    amount = item.amount,
                    categoryId = item.categoryId,
                    merchant = item.merchant,
                    source = item.source,
                    occurredOn = item.occurredOn,
                    createdAt = iso,
                    updatedAt = iso,
                    deleted = item.deleted
                )
            }
            client.from("transactions").upsert(dtos)
            dao.markSynced(unsynced.map { it.id })
        }
    }

    override suspend fun pullRemote() {
        val client = supabase ?: return
        val userId = client.auth.currentUserOrNull()?.id ?: return
        runCatching {
            val remote = client.from("transactions")
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<TransactionDto>()
            val pendingIds = dao.getUnsynced().map { it.id }.toSet()
            val entities = remote
                .filter { it.id !in pendingIds }
                .mapNotNull { dto ->
                    runCatching {
                        TransactionEntity(
                            id = dto.id,
                            amount = dto.amount,
                            categoryId = dto.categoryId,
                            merchant = dto.merchant,
                            source = dto.source,
                            occurredOn = dto.occurredOn,
                            updatedAtEpochMs = OffsetDateTime.parse(dto.updatedAt).toInstant().toEpochMilli(),
                            deleted = dto.deleted,
                            synced = true
                        )
                    }.getOrNull()
                }
            val local = dao.getAll().associateBy { it.id }
            val changed = entities.filter { local[it.id] != it }
            if (changed.isNotEmpty()) dao.upsertAll(changed)
        }
    }

    override suspend fun uploadForecastSnapshot(result: ForecastResult) {
        val client = supabase ?: return
        val userId = client.auth.currentUserOrNull()?.id ?: return
        runCatching {
            val snapshot = ForecastSnapshotDto(
                userId = userId,
                runOutOn = result.runOutDate.toString(),
                paydayOn = result.paydayDate.toString(),
                projectedSpend = result.projectedTotalSpend,
                lowConfidence = result.lowConfidence,
                computedAt = Instant.now().toString()
            )
            client.from("forecast_snapshots").upsert(snapshot)
        }
    }

    private fun TransactionEntity.toDomain(): Transaction {
        return Transaction(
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
}
