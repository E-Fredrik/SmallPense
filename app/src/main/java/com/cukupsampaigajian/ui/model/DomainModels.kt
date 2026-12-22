package com.cukupsampaigajian.ui.model

import com.cukupsampaigajian.enum.TransactionSource
import java.time.LocalDate

data class Transaction(
    val id: String,
    val amount: Long,
    val categoryId: String,
    val merchant: String,
    val source: TransactionSource,
    val occurredOn: LocalDate,
    val updatedAtEpochMs: Long,
    val deleted: Boolean = false
)
