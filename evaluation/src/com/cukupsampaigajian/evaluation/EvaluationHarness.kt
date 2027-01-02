package com.cukupsampaigajian.evaluation

import com.cukupsampaigajian.forecast.DailySpendPoint
import com.cukupsampaigajian.forecast.SpendingForecaster
import com.cukupsampaigajian.planner.CategorySpendInput
import com.cukupsampaigajian.planner.GreedyCutPlanner
import kotlin.math.abs
import kotlin.random.Random

const val CYCLE_DAYS = 30

data class PayCycle(
    val spend: List<Long>,
    val weekendDays: Set<Int>,
    val budgetRupiah: Long
)

data class Projection(
    val runOutDay: Int?,
    val spendByPaydayRupiah: Long
)

fun interface Forecast {
    fun project(cycle: PayCycle, knownDays: Int): Projection
}

data class ForecastError(
    val cases: Int,
    val runOutDayMae: Double,
    val paydaySpendMae: Double
)

data class PlannerComparison(
    val cases: Int,
    val sameCoverage: Int,
    val sameCategoryCount: Int,
    val coverable: Int
)

val ridgeForecast = Forecast { cycle, knownDays ->
    val history = (0 until knownDays).map { DailySpendPoint(it, it in cycle.weekendDays, cycle.spend[it]) }
    val result = SpendingForecaster().fitAndProject(history, CYCLE_DAYS, cycle.budgetRupiah, cycle.weekendDays)
    Projection(result.runOutDayIndex, result.projectedSpendByPaydayRupiah)
}

val naiveAverageForecast = Forecast { cycle, knownDays ->
    val known = cycle.spend.take(knownDays)
    val average = known.sum() / knownDays
    val projected = known + List(CYCLE_DAYS - knownDays) { average }
    Projection(runOutDay(projected, cycle.budgetRupiah), projected.sum())
}

fun runOutDay(spend: List<Long>, budgetRupiah: Long): Int? {
    var total = 0L
    val day = spend.indexOfFirst {
        total += it
        total > budgetRupiah
    }
    return day.takeIf { it >= 0 }
}

fun simulateCycles(count: Int, seed: Int): List<PayCycle> {
    val random = Random(seed)
    return List(count) {
        val firstWeekday = random.nextInt(7)
        val weekendDays = (0 until CYCLE_DAYS).filter { (it + firstWeekday) % 7 >= 5 }.toSet()
        val baseDaily = random.nextLong(20_000L, 80_000L)
        val weekendFactor = random.nextDouble(1.0, 2.0)
        val spend = (0 until CYCLE_DAYS).map { day ->
            val weekend = if (day in weekendDays) weekendFactor else 1.0
            val noise = random.nextDouble(0.7, 1.3)
            val spike = if (random.nextDouble() < 0.05) 3.0 else 1.0
            (baseDaily * weekend * noise * spike).toLong()
        }
        PayCycle(spend, weekendDays, (spend.sum() * random.nextDouble(0.7, 1.3)).toLong())
    }
}

fun forecastError(cycles: List<PayCycle>, knownDays: Int, forecast: Forecast): ForecastError {
    val errors = cycles.mapNotNull { cycle ->
        val actualRunOut = runOutDay(cycle.spend, cycle.budgetRupiah)
        if (actualRunOut != null && actualRunOut < knownDays) return@mapNotNull null
        val projection = forecast.project(cycle, knownDays)
        val dayError = abs((projection.runOutDay ?: CYCLE_DAYS) - (actualRunOut ?: CYCLE_DAYS))
        dayError to abs(projection.spendByPaydayRupiah - cycle.spend.sum())
    }
    return ForecastError(
        cases = errors.size,
        runOutDayMae = errors.map { it.first }.average(),
        paydaySpendMae = errors.map { it.second }.average()
    )
}

fun comparePlanner(cases: Int, seed: Int): PlannerComparison {
    val random = Random(seed)
    val planner = GreedyCutPlanner()
    var sameCoverage = 0
    var sameCategoryCount = 0
    var coverable = 0
    repeat(cases) {
        val categories = List(random.nextInt(2, 7)) { index ->
            val current = random.nextLong(5_000L, 80_000L)
            CategorySpendInput("c$index", "c$index", random.nextDouble() < 0.2, current, random.nextLong(0L, current))
        }
        val remainingDays = random.nextInt(1, 21)
        val maxDailyCuts = categories
            .filterNot { it.isFixed }
            .map { minOf(it.currentDailyRupiah - it.dailyFloorRupiah, it.currentDailyRupiah * 25 / 100) }
        val maxSaving = maxDailyCuts.sum() * remainingDays
        val shortfall = (maxSaving * random.nextDouble(0.1, 1.5)).toLong() + 1
        val best = smallestSubsetSize(maxDailyCuts, remainingDays, shortfall)
        val plan = planner.planCuts(categories, shortfall, remainingDays)

        if (plan.isFullyCovered == (best != null)) sameCoverage++
        if (best != null) {
            coverable++
            if (plan.cuts.size == best) sameCategoryCount++
        }
    }
    return PlannerComparison(cases, sameCoverage, sameCategoryCount, coverable)
}

private fun smallestSubsetSize(dailyCuts: List<Long>, remainingDays: Int, shortfall: Long): Int? =
    (0 until (1 shl dailyCuts.size))
        .filter { mask ->
            dailyCuts.indices.sumOf { if (mask and (1 shl it) != 0) dailyCuts[it] else 0L } * remainingDays >= shortfall
        }
        .minOfOrNull { Integer.bitCount(it) }
