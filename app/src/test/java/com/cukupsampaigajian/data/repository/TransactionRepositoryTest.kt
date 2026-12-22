package com.cukupsampaigajian.data.repository

import com.cukupsampaigajian.data.local.TransactionDao
import com.cukupsampaigajian.data.local.TransactionEntity
import com.cukupsampaigajian.enum.TransactionSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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

    override suspend fun upsert(item: TransactionEntity) {
        rows.value = rows.value.filter { it.id != item.id } + item
    }

    override suspend fun softDelete(id: String, updatedAt: Long) {
        rows.value = rows.value.map { if (it.id == id) it.copy(deleted = true, updatedAtEpochMs = updatedAt, synced = false) else it }
    }

    override suspend fun restore(id: String, updatedAt: Long) {
        rows.value = rows.value.map { if (it.id == id) it.copy(deleted = false, updatedAtEpochMs = updatedAt, synced = false) else it }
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
}
