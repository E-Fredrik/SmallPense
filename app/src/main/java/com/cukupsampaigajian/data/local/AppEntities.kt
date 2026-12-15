package com.cukupsampaigajian.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val isFixed: Boolean,
    val floorPerDay: Long
)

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

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val targetAmount: Long,
    val savedAmount: Long,
    val dueOn: String?
)
