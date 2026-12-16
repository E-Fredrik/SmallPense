package com.cukupsampaigajian.data.service

import com.cukupsampaigajian.ui.model.Category
import com.cukupsampaigajian.ui.model.ForecastResult
import com.cukupsampaigajian.ui.model.PayCycle
import com.cukupsampaigajian.ui.model.Transaction
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.math.roundToLong

class SpendingForecasterService {

    fun forecast(
        cycle: PayCycle,
        transactions: List<Transaction>,
        categories: List<Category>,
        plannedSavings: Long = 0L,
        today: LocalDate = LocalDate.now(),
        confirmedZeroDates: Set<LocalDate> = emptySet()
    ): ForecastResult {
        val fixedIds = categories.filter { it.isFixed }.map { it.id }.toSet()
        val cycleTx = transactions.filter { !it.deleted && !it.occurredOn.isBefore(cycle.startDate) && !it.occurredOn.isAfter(today) }

        val fixedSpend = cycleTx.filter { it.categoryId in fixedIds }.sumOf { it.amount }
        val variableTx = cycleTx.filter { it.categoryId !in fixedIds }
        val variableSpendSoFar = variableTx.sumOf { it.amount }

        val elapsedDays = (ChronoUnit.DAYS.between(cycle.startDate, today).toInt() + 1).coerceAtLeast(1)
        val totalCycleDays = ChronoUnit.DAYS.between(cycle.startDate, cycle.paydayDate).toInt().coerceAtLeast(1)
        val remainingDays = ChronoUnit.DAYS.between(today, cycle.paydayDate).toInt().coerceAtLeast(0)

        val dailyTotals = (0 until elapsedDays).map { offset ->
            val day = cycle.startDate.plusDays(offset.toLong())
            val spend = variableTx.filter { it.occurredOn == day }.sumOf { it.amount }
            day to spend
        }

        val observedDays = variableTx.map { it.occurredOn }.distinct().size
        val lowConfidence = elapsedDays < 7 || observedDays < 3

        val smoothedDailyTotals = imputeMissingDays(
            dailyTotals = capOutlierDays(dailyTotals),
            today = today,
            confirmedZeroDates = confirmedZeroDates
        )
        val regressionSlope = computeLinearRegressionDailyRate(smoothedDailyTotals)
        val weight = min(1.0, elapsedDays.toDouble() / 7.0)
        val userEstimate = cycle.estimatedDailySpend.coerceAtLeast(1L).toDouble()
        val blendedDailyRate = (weight * regressionSlope + (1.0 - weight) * userEstimate)
            .roundToLong()
            .coerceAtLeast(1L)

        val weekendMultiplier = computeWeekendRatio(smoothedDailyTotals)
        var projectedAdditionalVariable = 0L
        for (i in 1..remainingDays) {
            val futureDay = today.plusDays(i.toLong())
            val isWeekend = futureDay.dayOfWeek == DayOfWeek.SATURDAY || futureDay.dayOfWeek == DayOfWeek.SUNDAY
            val dayRate = if (isWeekend) (blendedDailyRate * weekendMultiplier).roundToLong() else blendedDailyRate
            projectedAdditionalVariable += dayRate
        }

        val totalSpentSoFar = fixedSpend + variableSpendSoFar
        val projectedTotalSpend = totalSpentSoFar + projectedAdditionalVariable + plannedSavings
        val remainingBudget = (cycle.monthlyIncome - totalSpentSoFar - plannedSavings).coerceAtLeast(0L)
        val gapToPayday = (projectedTotalSpend - cycle.monthlyIncome).coerceAtLeast(0L)

        val runOutDate = if (remainingBudget <= 0L) {
            today
        } else {
            var balance = remainingBudget
            var cursor = today
            var steps = 0
            while (balance > 0L && steps < totalCycleDays + 30) {
                cursor = cursor.plusDays(1)
                val isWeekend = cursor.dayOfWeek == DayOfWeek.SATURDAY || cursor.dayOfWeek == DayOfWeek.SUNDAY
                val dayRate = if (isWeekend) (blendedDailyRate * weekendMultiplier).roundToLong().coerceAtLeast(1L) else blendedDailyRate
                balance -= dayRate
                steps++
            }
            if (cursor.isAfter(cycle.paydayDate)) cycle.paydayDate else cursor
        }

        return ForecastResult(
            runOutDate = runOutDate,
            paydayDate = cycle.paydayDate,
            projectedTotalSpend = projectedTotalSpend,
            remainingBudget = remainingBudget,
            gapToPayday = gapToPayday,
            dailyBurnRate = blendedDailyRate,
            lowConfidence = lowConfidence,
            observedDays = observedDays
        )
    }

    private fun imputeMissingDays(
        dailyTotals: List<Pair<LocalDate, Long>>,
        today: LocalDate,
        confirmedZeroDates: Set<LocalDate>
    ): List<Pair<LocalDate, Long>> {
        val result = mutableListOf<Pair<LocalDate, Long>>()
        for ((day, spend) in dailyTotals) {
            if (spend > 0L || day in confirmedZeroDates || !day.isBefore(today)) {
                result.add(day to spend)
            } else {
                val window = result.takeLast(3).map { it.second }.filter { it > 0L }
                val imputed = if (window.isNotEmpty()) window.average().roundToLong() else 0L
                result.add(day to imputed)
            }
        }
        return result
    }

    private fun capOutlierDays(dailyTotals: List<Pair<LocalDate, Long>>): List<Pair<LocalDate, Long>> {
        val nonZero = dailyTotals.map { it.second }.filter { it > 0L }.sorted()
        if (nonZero.size < 3) return dailyTotals
        val mid = nonZero.size / 2
        val median = if (nonZero.size % 2 == 1) {
            nonZero[mid].toDouble()
        } else {
            (nonZero[mid - 1] + nonZero[mid]) / 2.0
        }
        val cap = (median * 3.0).roundToLong().coerceAtLeast(1L)
        return dailyTotals.map { (day, spend) -> day to min(spend, cap) }
    }

    private fun computeLinearRegressionDailyRate(dailyTotals: List<Pair<LocalDate, Long>>): Double {
        if (dailyTotals.isEmpty()) return 0.0
        var cumulative = 0L
        val points = dailyTotals.mapIndexed { index, (_, spend) ->
            cumulative += spend
            (index + 1).toDouble() to cumulative.toDouble()
        }
        val n = points.size.toDouble()
        if (points.size == 1) return points.first().second
        val sumX = points.sumOf { it.first }
        val sumY = points.sumOf { it.second }
        val sumXY = points.sumOf { it.first * it.second }
        val sumXX = points.sumOf { it.first * it.first }
        val denominator = n * sumXX - sumX * sumX
        if (denominator == 0.0) return sumY / n
        val slope = (n * sumXY - sumX * sumY) / denominator
        return slope.coerceAtLeast(0.0)
    }

    private fun computeWeekendRatio(dailyTotals: List<Pair<LocalDate, Long>>): Double {
        val weekend = dailyTotals.filter { (d, _) ->
            d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
        }.map { it.second }
        val weekday = dailyTotals.filter { (d, _) ->
            d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY
        }.map { it.second }
        if (weekend.isEmpty() || weekday.isEmpty()) return 1.0
        val avgWeekend = weekend.average()
        val avgWeekday = weekday.average()
        if (avgWeekday <= 0.0) return 1.0
        return (avgWeekend / avgWeekday).coerceIn(0.8, 1.5)
    }
}
