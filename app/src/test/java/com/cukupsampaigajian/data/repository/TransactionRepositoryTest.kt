package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.dto.TransactionDto
import com.cukupsampaigajian.data.dto.TransactionUpsertDto
import com.cukupsampaigajian.data.local.TransactionDao
import com.cukupsampaigajian.data.local.TransactionEntity
import com.cukupsampaigajian.data.remote.TransactionRemoteDataSource
import com.cukupsampaigajian.data.remote.TransactionSyncEngine
import com.cukupsampaigajian.enum.TransactionSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

private class FakeTransactionDao : TransactionDao {
    val rows = MutableStateFlow<List<TransactionEntity>>(emptyList())

    private fun sorted(list: List<TransactionEntity>) =
        list.sortedWith(compareByDescending<TransactionEntity> { it.occurredOn }.thenByDescending { it.updatedAtEpochMs })

    override fun observeActive(): Flow<List<TransactionEntity>> =
        rows.map { sorted(it.filter { row -> !row.deleted }) }

    override fun observeByRange(startIso: String, endIso: String): Flow<List<TransactionEntity>> =
        rows.map { sorted(it.filter { row -> !row.deleted && row.occurredOn >= startIso && row.occurredOn <= endIso }) }

    override suspend fun getById(id: String): TransactionEntity? = rows.value.firstOrNull { it.id == id }

    override suspend fun getAll(): List<TransactionEntity> = rows.value

    override suspend fun getUnsynced(): List<TransactionEntity> = rows.value.filter { !it.synced }

    override suspend fun upsert(item: TransactionEntity) {
        rows.value = rows.value.filter { it.id != item.id } + item
    }

    override suspend fun upsertAll(items: List<TransactionEntity>) {
        val incoming = items.associateBy { it.id }
        rows.value = rows.value.filter { it.id !in incoming } + items
    }

    override suspend fun markSyncedIfUnchanged(id: String, updatedAt: Long) {
        rows.value = rows.value.map {
            if (it.id == id && it.updatedAtEpochMs == updatedAt) it.copy(synced = true) else it
        }
    }

    override suspend fun softDelete(id: String, updatedAt: Long) {
        rows.value = rows.value.map { if (it.id == id) it.copy(deleted = true, updatedAtEpochMs = updatedAt, synced = false) else it }
    }

    override suspend fun restore(id: String, updatedAt: Long) {
        rows.value = rows.value.map { if (it.id == id) it.copy(deleted = false, updatedAtEpochMs = updatedAt, synced = false) else it }
    }
}

private class FakeTransactionRemoteDataSource(
    var userId: String? = "user-1",
    var failNext: Boolean = false,
    var onUpsert: (suspend (List<TransactionUpsertDto>) -> Unit)? = null
) : TransactionRemoteDataSource {
    val remoteRows = linkedMapOf<String, TransactionDto>()

    override suspend fun currentUserId(): String? = userId

    override suspend fun upsertTransactions(dtos: List<TransactionUpsertDto>) {
        if (failNext) throw IllegalStateException("network offline")
        onUpsert?.invoke(dtos)
        for (dto in dtos) {
            val existingCreatedAt = remoteRows[dto.id]?.createdAt ?: dto.updatedAt
            remoteRows[dto.id] = TransactionDto(
                id = dto.id,
                userId = dto.userId,
                amount = dto.amount,
                categoryId = dto.categoryId,
                merchant = dto.merchant,
                source = dto.source,
                occurredOn = dto.occurredOn,
                createdAt = existingCreatedAt,
                updatedAt = dto.updatedAt,
                deleted = dto.deleted
            )
        }
    }

    override suspend fun fetchTransactions(userId: String): List<TransactionDto> {
        if (failNext) throw IllegalStateException("network offline")
        return remoteRows.values.filter { it.userId == userId }
    }
}

class TransactionRepositoryTest {
    private val dao = FakeTransactionDao()
    private var clock = 1_000L
    private var nextId = 0
    private val repo = DefaultTransactionRepository(dao, { clock }, { "id-${nextId++}" })
    private val day = LocalDate.of(2026, 12, 21)

    @Test
    fun addStoresTrimmedMerchantAndMarksUnsynced() = runBlocking {
        val added = repo.add(25_000L, "makan", "  Warung Bu Tini  ", TransactionSource.MANUAL, day)
        assertEquals("id-0", added.id)
        assertEquals("Warung Bu Tini", added.merchant)
        val stored = dao.getById("id-0")!!
        assertEquals("manual", stored.source)
        assertEquals("2026-12-21", stored.occurredOn)
        assertFalse(stored.synced)
        assertEquals(listOf(added), repo.observeAll().first())
    }

    @Test
    fun addRejectsNonPositiveAmount() = runBlocking {
        listOf(0L, -1L).forEach { amount ->
            try {
                repo.add(amount, "makan", "x", TransactionSource.MANUAL, day)
                throw AssertionError("expected rejection for $amount")
            } catch (_: IllegalArgumentException) {
            }
        }
        assertTrue(repo.observeAll().first().isEmpty())
    }

    @Test
    fun updateKeepsIdBumpsTimestampAndMarksUnsynced() = runBlocking {
        val added = repo.add(10_000L, "jajan", "Kopi", TransactionSource.NOTIFICATION, day)
        dao.upsert(dao.getById(added.id)!!.copy(synced = true))
        clock = 2_000L
        repo.update(added.copy(amount = 12_500L, merchant = " Kopi Susu "))
        val stored = dao.getById(added.id)!!
        assertEquals(12_500L, stored.amount)
        assertEquals("Kopi Susu", stored.merchant)
        assertEquals(2_000L, stored.updatedAtEpochMs)
        assertFalse(stored.synced)
        assertEquals(1, dao.rows.value.size)
    }

    @Test
    fun softDeleteHidesRowButKeepsItAndRestoreBringsItBack() = runBlocking {
        val added = repo.add(10_000L, "makan", "Soto", TransactionSource.MANUAL, day)
        clock = 3_000L
        repo.softDelete(added.id)
        assertTrue(repo.observeAll().first().isEmpty())
        val hidden = dao.getById(added.id)!!
        assertTrue(hidden.deleted)
        assertFalse(hidden.synced)
        assertEquals(3_000L, hidden.updatedAtEpochMs)
        clock = 4_000L
        repo.restore(added.id)
        assertEquals(listOf(added.id), repo.observeAll().first().map { it.id })
    }

    @Test
    fun observeByCycleIncludesBothEndsAndSkipsOthers() = runBlocking {
        repo.add(1_000L, "a", "start", TransactionSource.MANUAL, LocalDate.of(2026, 11, 25))
        repo.add(2_000L, "a", "inside", TransactionSource.MANUAL, LocalDate.of(2026, 12, 10))
        repo.add(3_000L, "a", "end", TransactionSource.MANUAL, LocalDate.of(2026, 12, 25))
        repo.add(4_000L, "a", "before", TransactionSource.MANUAL, LocalDate.of(2026, 11, 24))
        repo.add(5_000L, "a", "after", TransactionSource.MANUAL, LocalDate.of(2026, 12, 26))
        val merchants = repo.observeByCycle(LocalDate.of(2026, 11, 25), LocalDate.of(2026, 12, 25)).first().map { it.merchant }
        assertEquals(listOf("end", "inside", "start"), merchants)
    }

    @Test
    fun observeAllOrdersNewestDayFirstThenLatestUpdate() = runBlocking {
        repo.add(1_000L, "a", "old day", TransactionSource.MANUAL, LocalDate.of(2026, 12, 1))
        clock = 2_000L
        repo.add(1_000L, "a", "new day early", TransactionSource.MANUAL, LocalDate.of(2026, 12, 20))
        clock = 3_000L
        repo.add(1_000L, "a", "new day late", TransactionSource.MANUAL, LocalDate.of(2026, 12, 20))
        assertEquals(listOf("new day late", "new day early", "old day"), repo.observeAll().first().map { it.merchant })
    }

    @Test
    fun syncNowPushesUnsyncedAndPullsRemoteRows() = runBlocking {
        val remote = FakeTransactionRemoteDataSource()
        val engine = TransactionSyncEngine(dao, remote, nowMillis = { 9_000L })
        val local = repo.add(25_000L, "makan", "Warung", TransactionSource.MANUAL, day)
        remote.remoteRows["remote-1"] = TransactionDto(
            id = "remote-1",
            userId = "user-1",
            amount = 15_000L,
            categoryId = "jajan",
            merchant = "Kopi",
            source = "telegram",
            occurredOn = "2026-12-23",
            createdAt = Instant.ofEpochMilli(2_000L).toString(),
            updatedAt = Instant.ofEpochMilli(2_000L).toString(),
            deleted = false
        )

        val result = engine.syncNow()

        assertNull(result.error)
        assertEquals(1, result.pushedCount)
        assertEquals(1, result.pulledCount)
        assertTrue(dao.getById(local.id)!!.synced)
        assertEquals("Kopi", dao.getById("remote-1")!!.merchant)
        assertTrue(dao.getById("remote-1")!!.synced)
        assertEquals(25_000L, remote.remoteRows[local.id]!!.amount)
        assertEquals(9_000L, engine.status.value.lastSyncedAtEpochMs)
    }

    @Test
    fun syncNowAppliesLastWriteWinsOnConflict() = runBlocking {
        val remote = FakeTransactionRemoteDataSource()
        val engine = TransactionSyncEngine(dao, remote, nowMillis = { 10_000L })

        dao.upsert(
            TransactionEntity("tx-remote-wins", 10_000L, "makan", "Old Local", "manual", "2026-12-23", 1_000L, false, false)
        )
        remote.remoteRows["tx-remote-wins"] = TransactionDto(
            id = "tx-remote-wins",
            userId = "user-1",
            amount = 20_000L,
            categoryId = "makan",
            merchant = "Newer Remote",
            source = "telegram",
            occurredOn = "2026-12-23",
            createdAt = Instant.ofEpochMilli(1_000L).toString(),
            updatedAt = Instant.ofEpochMilli(5_000L).toString(),
            deleted = false
        )

        dao.upsert(
            TransactionEntity("tx-local-wins", 30_000L, "jajan", "Newer Local", "manual", "2026-12-23", 6_000L, false, false)
        )
        remote.remoteRows["tx-local-wins"] = TransactionDto(
            id = "tx-local-wins",
            userId = "user-1",
            amount = 12_000L,
            categoryId = "jajan",
            merchant = "Older Remote",
            source = "manual",
            occurredOn = "2026-12-23",
            createdAt = Instant.ofEpochMilli(1_000L).toString(),
            updatedAt = Instant.ofEpochMilli(2_000L).toString(),
            deleted = false
        )

        val result = engine.syncNow()

        assertNull(result.error)
        assertEquals(1, result.pulledCount)
        assertEquals(1, result.pushedCount)
        assertEquals("Newer Remote", dao.getById("tx-remote-wins")!!.merchant)
        assertEquals(20_000L, dao.getById("tx-remote-wins")!!.amount)
        assertTrue(dao.getById("tx-remote-wins")!!.synced)
        assertEquals("Newer Local", remote.remoteRows["tx-local-wins"]!!.merchant)
        assertEquals(30_000L, remote.remoteRows["tx-local-wins"]!!.amount)
        assertTrue(dao.getById("tx-local-wins")!!.synced)
    }

    @Test
    fun syncNowSkipsWhenSignedOutAndKeepsUnsyncedOnFailure() = runBlocking {
        val remote = FakeTransactionRemoteDataSource(userId = null)
        val engine = TransactionSyncEngine(dao, remote)
        val local = repo.add(18_000L, "makan", "Bakso", TransactionSource.MANUAL, day)

        val skipped = engine.syncNow()
        assertTrue(skipped.skippedSignedOut)
        assertFalse(dao.getById(local.id)!!.synced)

        remote.userId = "user-1"
        remote.failNext = true
        val failed = engine.syncNow()
        assertNotNull(failed.error)
        assertEquals("network offline", engine.status.value.lastError)
        assertFalse(dao.getById(local.id)!!.synced)
    }

    @Test
    fun syncNowKeepsRowUnsyncedWhenEditedDuringPush() = runBlocking {
        val remote = FakeTransactionRemoteDataSource()
        val engine = TransactionSyncEngine(dao, remote)
        val local = repo.add(15_000L, "makan", "Nasi Goreng", TransactionSource.MANUAL, day)
        remote.onUpsert = {
            clock = 5_000L
            repo.update(local.copy(amount = 22_000L, merchant = "Nasi Goreng Spesial"))
        }

        val result = engine.syncNow()

        assertNull(result.error)
        val stored = dao.getById(local.id)!!
        assertEquals(22_000L, stored.amount)
        assertEquals(5_000L, stored.updatedAtEpochMs)
        assertFalse(stored.synced)
    }

    @Test
    fun restoreSyncsDeletedFalseAndRemainsActiveOnSubsequentSync() = runBlocking {
        val remote = FakeTransactionRemoteDataSource()
        val engine = TransactionSyncEngine(dao, remote)
        val local = repo.add(20_000L, "makan", "Mie Ayam", TransactionSource.MANUAL, day)

        val encoded = Json.encodeToString(
            TransactionUpsertDto(
                id = local.id,
                userId = "user-1",
                amount = 20_000L,
                categoryId = "makan",
                merchant = "Mie Ayam",
                source = "manual",
                occurredOn = "2026-12-21",
                updatedAt = Instant.ofEpochMilli(1_000L).toString(),
                deleted = false
            )
        )
        assertTrue(encoded.contains("\"deleted\":false"))

        clock = 2_000L
        repo.softDelete(local.id)
        engine.syncNow()
        assertTrue(remote.remoteRows[local.id]!!.deleted)

        clock = 3_000L
        repo.restore(local.id)
        engine.syncNow()
        assertFalse(remote.remoteRows[local.id]!!.deleted)

        engine.syncNow()
        assertEquals(listOf(local.id), repo.observeAll().first().map { it.id })
        assertFalse(dao.getById(local.id)!!.deleted)
        assertTrue(dao.getById(local.id)!!.synced)
    }
}
