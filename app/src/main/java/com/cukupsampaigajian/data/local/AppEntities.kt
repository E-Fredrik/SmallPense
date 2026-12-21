package com.cukupsampaigajian.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val amount: Long,
    val categoryId: String,
    val merchant: String,
    val source: String,
    val occurredOn: String,
    val updatedAtEpochMs: Long,
    val deleted: Boolean,
    val synced: Boolean
)
