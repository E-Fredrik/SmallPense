package com.cukupsampaigajian.data.remote

import com.cukupsampaigajian.data.dto.TransactionDto
import com.cukupsampaigajian.data.local.TransactionDao
import com.cukupsampaigajian.data.local.TransactionEntity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.OffsetDateTime

interface TransactionRemoteDataSource {
    suspend fun currentUserId(): String?
    suspend fun upsertTransactions(dtos: List<TransactionDto>)
    suspend fun fetchTransactions(userId: String): List<TransactionDto>
}

class SupabaseTransactionRemoteDataSource(
    private val supabase: SupabaseClient?
) : TransactionRemoteDataSource {

    override suspend fun currentUserId(): String? =
        supabase?.auth?.currentUserOrNull()?.id

    override suspend fun upsertTransactions(dtos: List<TransactionDto>) {
        val client = supabase ?: return
        if (dtos.isEmpty()) return
        client.from("transactions").upsert(dtos)
    }

    override suspend fun fetchTransactions(userId: String): List<TransactionDto> {
        val client = supabase ?: return emptyList()
        return client.from("transactions")
            .select {
                filter {
                    eq("user_id", userId)
                }
            }
            .decodeList()
    }
}

data class SyncStatus(
    val isSyncing: Boolean = false,
    val lastSyncedAtEpochMs: Long? = null,
    val lastError: String? = null
)

data class SyncResult(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val skippedSignedOut: Boolean = false,
    val error: String? = null
)

class TransactionSyncEngine(
    private val dao: TransactionDao,
    private val remote: TransactionRemoteDataSource,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    fun launchBackgroundSync(scope: CoroutineScope): Job =
        scope.launch(ioDispatcher) { syncNow() }

    suspend fun syncNow(): SyncResult = mutex.withLock {
        val userId = remote.currentUserId()
            ?: return SyncResult(skippedSignedOut = true)

        _status.value = _status.value.copy(isSyncing = true, lastError = null)
        return runCatching {
            val pulled = pullAndMergeLocked(userId)
            val pushed = pushUnsyncedLocked(userId)
            _status.value = SyncStatus(
                isSyncing = false,
                lastSyncedAtEpochMs = nowMillis(),
                lastError = null
            )
            SyncResult(pushedCount = pushed, pulledCount = pulled)
        }.getOrElse { failure ->
            val message = failure.message ?: failure.javaClass.simpleName
            _status.value = _status.value.copy(isSyncing = false, lastError = message)
            SyncResult(error = message)
        }
    }

    suspend fun syncPending(): SyncResult = mutex.withLock {
        val userId = remote.currentUserId()
            ?: return SyncResult(skippedSignedOut = true)

        _status.value = _status.value.copy(isSyncing = true, lastError = null)
        return runCatching {
            val pushed = pushUnsyncedLocked(userId)
            _status.value = SyncStatus(
                isSyncing = false,
                lastSyncedAtEpochMs = nowMillis(),
                lastError = null
            )
            SyncResult(pushedCount = pushed)
        }.getOrElse { failure ->
            val message = failure.message ?: failure.javaClass.simpleName
            _status.value = _status.value.copy(isSyncing = false, lastError = message)
            SyncResult(error = message)
        }
    }

    suspend fun pullRemote(): SyncResult = mutex.withLock {
        val userId = remote.currentUserId()
            ?: return SyncResult(skippedSignedOut = true)

        _status.value = _status.value.copy(isSyncing = true, lastError = null)
        return runCatching {
            val pulled = pullAndMergeLocked(userId)
            _status.value = SyncStatus(
                isSyncing = false,
                lastSyncedAtEpochMs = nowMillis(),
                lastError = null
            )
            SyncResult(pulledCount = pulled)
        }.getOrElse { failure ->
            val message = failure.message ?: failure.javaClass.simpleName
            _status.value = _status.value.copy(isSyncing = false, lastError = message)
            SyncResult(error = message)
        }
    }

    private suspend fun pullAndMergeLocked(userId: String): Int {
        val remoteRows = remote.fetchTransactions(userId)
        val localById = dao.getAll().associateBy { it.id }
        val toUpsert = mutableListOf<TransactionEntity>()

        for (dto in remoteRows) {
            val remoteUpdatedAt = parseEpochMillis(dto.updatedAt) ?: continue
            val candidate = TransactionEntity(
                id = dto.id,
                amount = dto.amount,
                categoryId = dto.categoryId,
                merchant = dto.merchant,
                source = dto.source,
                occurredOn = dto.occurredOn,
                updatedAtEpochMs = remoteUpdatedAt,
                deleted = dto.deleted,
                synced = true
            )
            val local = localById[dto.id]
            val remoteWins = when {
                local == null -> true
                remoteUpdatedAt > local.updatedAtEpochMs -> true
                remoteUpdatedAt == local.updatedAtEpochMs && local.synced && local != candidate -> true
                else -> false
            }
            if (remoteWins) {
                toUpsert.add(candidate)
            }
        }

        if (toUpsert.isNotEmpty()) {
            dao.upsertAll(toUpsert)
        }
        return toUpsert.size
    }

    private suspend fun pushUnsyncedLocked(userId: String): Int {
        val unsynced = dao.getUnsynced()
        if (unsynced.isEmpty()) return 0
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
        remote.upsertTransactions(dtos)
        dao.markSynced(unsynced.map { it.id })
        return unsynced.size
    }

    private fun parseEpochMillis(isoTimestamp: String): Long? =
        runCatching { OffsetDateTime.parse(isoTimestamp).toInstant().toEpochMilli() }.getOrNull()
}
