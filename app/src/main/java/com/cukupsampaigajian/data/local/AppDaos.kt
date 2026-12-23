package com.cukupsampaigajian.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE deleted = 0 ORDER BY occurredOn DESC, updatedAtEpochMs DESC")
    fun observeActive(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deleted = 0 AND occurredOn >= :startIso AND occurredOn <= :endIso ORDER BY occurredOn DESC, updatedAtEpochMs DESC")
    fun observeByRange(startIso: String, endIso: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE synced = 0")
    suspend fun getUnsynced(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TransactionEntity>)

    @Query("UPDATE transactions SET synced = 1 WHERE id = :id AND updatedAtEpochMs = :updatedAt")
    suspend fun markSyncedIfUnchanged(id: String, updatedAt: Long)

    @Query("UPDATE transactions SET deleted = 1, updatedAtEpochMs = :updatedAt, synced = 0 WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)

    @Query("UPDATE transactions SET deleted = 0, updatedAtEpochMs = :updatedAt, synced = 0 WHERE id = :id")
    suspend fun restore(id: String, updatedAt: Long)
}
