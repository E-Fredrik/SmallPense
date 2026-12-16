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
        val weight = min(1.0, elapsedDays.toDouble() / 7.0)
        val userEstimate = cycle.estimatedDailySpend.coerceAtLeast(1L).toDouble()
        val ridgeWeights = if (observedDays >= 5 && smoothedDailyTotals.size >= 5) {
            fitRidgeMultipleLinearRegression(smoothedDailyTotals, userEstimate)
        } else {
            null
        }
        val observedMean = if (smoothedDailyTotals.isNotEmpty()) {
            smoothedDailyTotals.map { it.second.toDouble() }.average()
        } else {
            userEstimate
        }

        fun predictDay(dayIndex: Int, targetDate: LocalDate, prevSpend: Double): Double {
            if (ridgeWeights == null) {
                return (weight * observedMean + (1.0 - weight) * userEstimate).coerceAtLeast(1.0)
            }
            val isWeekend = if (targetDate.dayOfWeek == DayOfWeek.SATURDAY || targetDate.dayOfWeek == DayOfWeek.SUNDAY) 1.0 else 0.0
            val rawPred = ridgeWeights[0] +
                ridgeWeights[1] * dayIndex.toDouble() +
                ridgeWeights[2] * isWeekend +
                ridgeWeights[3] * prevSpend
            return (weight * rawPred.coerceAtLeast(0.0) + (1.0 - weight) * userEstimate).coerceAtLeast(1.0)
        }

        var projectedAdditionalVariable = 0L
        var prevVal = smoothedDailyTotals.lastOrNull()?.second?.toDouble() ?: userEstimate
        val futurePreds = mutableListOf<Double>()
        for (i in 1..remainingDays) {
            val futureDay = today.plusDays(i.toLong())
            val pred = predictDay(elapsedDays + i, futureDay, prevVal)
            projectedAdditionalVariable += pred.roundToLong()
            futurePreds.add(pred)
            prevVal = pred
        }

        val blendedDailyRate = if (futurePreds.isNotEmpty()) {
            futurePreds.average().roundToLong().coerceAtLeast(1L)
        } else {
            userEstimate.roundToLong().coerceAtLeast(1L)
        }

        val totalSpentSoFar = fixedSpend + variableSpendSoFar
        val projectedTotalSpend = totalSpentSoFar + projectedAdditionalVariable + plannedSavings
        val remainingBudget = (cycle.monthlyIncome - totalSpentSoFar - plannedSavings).coerceAtLeast(0L)
        val gapToPayday = (projectedTotalSpend - cycle.monthlyIncome).coerceAtLeast(0L)

        val runOutDate = if (remainingBudget <= 0L) {
            today
        } else {
            var balance = remainingBudget.toDouble()
            var cursor = today
            var steps = 0
            var simPrev = smoothedDailyTotals.lastOrNull()?.second?.toDouble() ?: userEstimate
            while (balance > 0.0 && steps < totalCycleDays + 30) {
                cursor = cursor.plusDays(1)
                steps++
                val dayRate = predictDay(elapsedDays + steps, cursor, simPrev)
                balance -= dayRate
                simPrev = dayRate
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

    private fun fitRidgeMultipleLinearRegression(
        dailyTotals: List<Pair<LocalDate, Long>>,
        userEstimate: Double,
        alpha: Double = 1.0
    ): DoubleArray? {
        val xtx = Array(4) { DoubleArray(4) }
        val xty = DoubleArray(4)
        for (idx in dailyTotals.indices) {
            val (day, amount) = dailyTotals[idx]
            val prevSpend = if (idx > 0) dailyTotals[idx - 1].second.toDouble() else userEstimate
            val isWeekend = if (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) 1.0 else 0.0
            val x = doubleArrayOf(1.0, (idx + 1).toDouble(), isWeekend, prevSpend)
            val y = amount.toDouble()
            for (r in 0..3) {
                xty[r] += x[r] * y
                for (c in 0..3) {
                    xtx[r][c] += x[r] * x[c]
                }
            }
        }
        for (i in 1..3) {
            xtx[i][i] += alpha
        }
        return solveLinearSystem(xtx, xty)
    }

    private fun solveLinearSystem(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = b.size
        val aug = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) a[r][c] else b[r] } }
        for (col in 0 until n) {
            var pivot = col
            for (row in col + 1 until n) {
                if (kotlin.math.abs(aug[row][col]) > kotlin.math.abs(aug[pivot][col])) {
                    pivot = row
                }
            }
            if (kotlin.math.abs(aug[pivot][col]) < 1e-9) return null
            val tmp = aug[col]
            aug[col] = aug[pivot]
            aug[pivot] = tmp
            val div = aug[col][col]
            for (c in col..n) aug[col][c] /= div
            for (row in 0 until n) {
                if (row != col) {
                    val factor = aug[row][col]
                    for (c in col..n) aug[row][c] -= factor * aug[col][c]
                }
            }
        }
        return DoubleArray(n) { r -> aug[r][n] }
    }
}
