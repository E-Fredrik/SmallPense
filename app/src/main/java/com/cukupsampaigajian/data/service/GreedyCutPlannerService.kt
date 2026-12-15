package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.CutItem
import com.cukupsampaigajian.ui.model.CutPlan
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.Transaction
import com.cukupsampaigajian.utils.CurrencyFormatter
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.roundToLong

class GreedyCutPlannerService {

    fun plan(
        forecast: ForecastResult,
        categories: List<Category>,
        transactions: List<Transaction>,
        cycleStart: LocalDate,
        rejectedCategoryIds: Set<String> = emptySet(),
        today: LocalDate = LocalDate.now()
    ): CutPlan {
        if (forecast.gapToPayday <= 0L) {
            return CutPlan(
                cuts = emptyList(),
                coveredGap = 0L,
                shortfall = 0L,
                rejectedCategoryIds = rejectedCategoryIds
            )
        }

        val elapsedDays = (ChronoUnit.DAYS.between(cycleStart, today).toInt() + 1).coerceAtLeast(1)
        val remainingDays = ChronoUnit.DAYS.between(today, forecast.paydayDate).toInt().coerceAtLeast(1)

        val candidates = categories
            .filter { !it.isFixed && it.id !in rejectedCategoryIds }
            .mapNotNull { category ->
                val spent = transactions
                    .filter { !it.deleted && it.categoryId == category.id && !it.occurredOn.isBefore(cycleStart) }
                    .sumOf { it.amount }
                val currentDaily = (spent.toDouble() / elapsedDays.toDouble()).roundToLong()
                if (currentDaily <= category.floorPerDay) return@mapNotNull null
                val maxCapCutPerDay = (currentDaily * MAX_CUT_RATIO).roundToLong()
                val aboveFloorPerDay = (currentDaily - category.floorPerDay).coerceAtLeast(0L)
                val dailyRoom = min(maxCapCutPerDay, aboveFloorPerDay)
                if (dailyRoom <= 0L) return@mapNotNull null
                Candidate(
                    category = category,
                    currentDaily = currentDaily,
                    dailyRoom = dailyRoom,
                    totalRoom = dailyRoom * remainingDays
                )
            }
            .sortedByDescending { it.totalRoom }

        var remainingGap = forecast.gapToPayday
        val selectedCuts = mutableListOf<CutItem>()

        for (candidate in candidates) {
            if (remainingGap <= 0L) break
            val takeTotal = min(candidate.totalRoom, remainingGap)
            val dailyCut = ((takeTotal + remainingDays - 1) / remainingDays).coerceAtMost(candidate.dailyRoom)
            val actualTotal = dailyCut * remainingDays
            val suggestedDaily = (candidate.currentDaily - dailyCut).coerceAtLeast(candidate.category.floorPerDay)
            selectedCuts.add(
                CutItem(
                    categoryId = candidate.category.id,
                    categoryName = candidate.category.name,
                    currentDailySpend = candidate.currentDaily,
                    suggestedDailyLimit = suggestedDaily,
                    floorPerDay = candidate.category.floorPerDay,
                    totalCycleSaving = actualTotal,
                    reason = "Kurangi ${CurrencyFormatter.formatRupiah(dailyCut)}/hari agar hemat ${CurrencyFormatter.formatRupiah(actualTotal)} sampai gajian."
                )
            )
            remainingGap = (remainingGap - actualTotal).coerceAtLeast(0L)
        }

        val covered = (forecast.gapToPayday - remainingGap).coerceAtLeast(0L)
        return CutPlan(
            cuts = selectedCuts,
            coveredGap = covered,
            shortfall = remainingGap,
            rejectedCategoryIds = rejectedCategoryIds
        )
    }

    private data class Candidate(
        val category: Category,
        val currentDaily: Long,
        val dailyRoom: Long,
        val totalRoom: Long
    )

    companion object {
        private const val MAX_CUT_RATIO = 0.25
    }
}
