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
        today: LocalDate = LocalDate.now(),
        manualDailyLimits: Map<String, Long> = emptyMap()
    ): CutPlan {
        val elapsedDays = (ChronoUnit.DAYS.between(cycleStart, today).toInt() + 1).coerceAtLeast(1)
        val remainingDays = ChronoUnit.DAYS.between(today, forecast.paydayDate).toInt().coerceAtLeast(1)

        val spendings = categories
            .filter { !it.isFixed }
            .mapNotNull { category ->
                val perDay = (0 until elapsedDays).map { offset ->
                    val day = cycleStart.plusDays(offset.toLong())
                    transactions
                        .filter { !it.deleted && it.categoryId == category.id && it.occurredOn == day }
                        .sumOf { it.amount }
                }
                val currentDaily = (OutlierCap.cap(perDay).sum().toDouble() / elapsedDays.toDouble()).roundToLong()
                if (currentDaily <= category.floorPerDay) null else Spending(category, currentDaily)
            }

        val manualItems = spendings
            .filter { it.category.id in manualDailyLimits }
            .map { spending ->
                val requested = manualDailyLimits.getValue(spending.category.id)
                val limit = if (requested <= 0L) 0L else requested.coerceIn(spending.category.floorPerDay, spending.currentDaily)
                val dailyCut = spending.currentDaily - limit
                spending.toItem(
                    suggestedDailyLimit = limit,
                    totalCycleSaving = dailyCut * remainingDays,
                    reason = if (dailyCut > 0L) {
                        "Batas harian kamu ${CurrencyFormatter.formatRupiah(limit)}, hemat ${CurrencyFormatter.formatRupiah(dailyCut * remainingDays)} sampai gajian."
                    } else {
                        "Tidak dikurangi."
                    },
                    isManual = true
                )
            }
        val manualSaving = manualItems.sumOf { it.totalCycleSaving }
        var remainingGap = (forecast.gapToPayday - manualSaving).coerceAtLeast(0L)

        val candidates = spendings
            .filter { it.category.id !in rejectedCategoryIds && it.category.id !in manualDailyLimits }
            .map { spending ->
                val maxCapCutPerDay = (spending.currentDaily * MAX_CUT_RATIO).roundToLong()
                val aboveFloorPerDay = (spending.currentDaily - spending.category.floorPerDay).coerceAtLeast(0L)
                val dailyRoom = min(maxCapCutPerDay, aboveFloorPerDay)
                Candidate(spending, dailyRoom, dailyRoom * remainingDays)
            }
            .filter { it.dailyRoom > 0L }
            .sortedByDescending { it.totalRoom }

        val greedyItems = mutableListOf<CutItem>()
        for (candidate in candidates) {
            if (remainingGap <= 0L) break
            val takeTotal = min(candidate.totalRoom, remainingGap)
            val dailyCut = ((takeTotal + remainingDays - 1) / remainingDays).coerceAtMost(candidate.dailyRoom)
            val actualTotal = dailyCut * remainingDays
            greedyItems.add(
                candidate.spending.toItem(
                    suggestedDailyLimit = (candidate.spending.currentDaily - dailyCut)
                        .coerceAtLeast(candidate.spending.category.floorPerDay),
                    totalCycleSaving = actualTotal,
                    reason = "Kurangi ${CurrencyFormatter.formatRupiah(dailyCut)}/hari agar hemat ${CurrencyFormatter.formatRupiah(actualTotal)} sampai gajian.",
                    isManual = false
                )
            )
            remainingGap = (remainingGap - actualTotal).coerceAtLeast(0L)
        }

        val cuts = manualItems.filter { it.totalCycleSaving > 0L } + greedyItems
        val covered = min(forecast.gapToPayday.coerceAtLeast(0L), manualSaving + greedyItems.sumOf { it.totalCycleSaving })
        val byCategory = (manualItems + greedyItems).associateBy { it.categoryId }
        val adjustable = spendings.map { spending ->
            byCategory[spending.category.id] ?: spending.toItem(
                suggestedDailyLimit = spending.currentDaily,
                totalCycleSaving = 0L,
                reason = "",
                isManual = false
            )
        }

        return CutPlan(
            cuts = cuts,
            coveredGap = covered,
            shortfall = remainingGap,
            rejectedCategoryIds = rejectedCategoryIds,
            adjustable = adjustable
        )
    }

    private fun Spending.toItem(
        suggestedDailyLimit: Long,
        totalCycleSaving: Long,
        reason: String,
        isManual: Boolean
    ) = CutItem(
        categoryId = category.id,
        categoryName = category.name,
        currentDailySpend = currentDaily,
        suggestedDailyLimit = suggestedDailyLimit,
        floorPerDay = category.floorPerDay,
        totalCycleSaving = totalCycleSaving,
        reason = reason,
        isManual = isManual
    )

    private data class Spending(
        val category: Category,
        val currentDaily: Long
    )

    private data class Candidate(
        val spending: Spending,
        val dailyRoom: Long,
        val totalRoom: Long
    )

    companion object {
        private const val MAX_CUT_RATIO = 0.25
    }
}
