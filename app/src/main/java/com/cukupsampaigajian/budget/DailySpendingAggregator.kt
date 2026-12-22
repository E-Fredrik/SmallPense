package com.cukupsampaigajian.budget

import java.time.LocalDate

data class BudgetTransaction(
    val date: LocalDate,
    val categoryId: String,
    val amountRupiah: Long
) {
    init {
        require(categoryId.isNotBlank()) { "Category id must not be blank" }
        require(amountRupiah >= 0L) { "Amount must be non-negative" }
    }
}

data class DailySpendingSummary(
    val date: LocalDate,
    val fixedRupiah: Long,
    val variableRupiah: Long,
    val byCategoryRupiah: Map<String, Long>,
    val isConfirmedZero: Boolean
) {
    val totalRupiah: Long
        get() = fixedRupiah + variableRupiah
}

class DailySpendingAggregator(
    private val categoryRepository: CategoryRepository
) {
    fun aggregate(
        transactions: List<BudgetTransaction>,
        startDate: LocalDate,
        endDate: LocalDate,
        confirmedZeroDates: Set<LocalDate> = emptySet()
    ): List<DailySpendingSummary> {
        require(!endDate.isBefore(startDate)) { "endDate must not be before startDate" }

        val groupedByDate = transactions
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
            .groupBy { it.date }

        val results = mutableListOf<DailySpendingSummary>()
        var current = startDate
        while (!current.isAfter(endDate)) {
            val dayTransactions = groupedByDate[current].orEmpty()
            if (dayTransactions.isNotEmpty()) {
                val byCategory = mutableMapOf<String, Long>()
                var fixedTotal = 0L
                var variableTotal = 0L
                for (tx in dayTransactions) {
                    byCategory[tx.categoryId] = (byCategory[tx.categoryId] ?: 0L) + tx.amountRupiah
                    val isFixed = categoryRepository.getCategory(tx.categoryId)?.isFixed == true
                    if (isFixed) {
                        fixedTotal += tx.amountRupiah
                    } else {
                        variableTotal += tx.amountRupiah
                    }
                }
                results.add(
                    DailySpendingSummary(
                        date = current,
                        fixedRupiah = fixedTotal,
                        variableRupiah = variableTotal,
                        byCategoryRupiah = byCategory,
                        isConfirmedZero = false
                    )
                )
            } else if (current in confirmedZeroDates) {
                results.add(
                    DailySpendingSummary(
                        date = current,
                        fixedRupiah = 0L,
                        variableRupiah = 0L,
                        byCategoryRupiah = emptyMap(),
                        isConfirmedZero = true
                    )
                )
            }
            current = current.plusDays(1)
        }
        return results
    }
}
