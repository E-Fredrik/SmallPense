package com.cukupsampaigajian.forecast

import kotlin.math.abs
import kotlin.math.roundToLong

data class DailySpendPoint(
    val dayIndex: Int,
    val isWeekend: Boolean,
    val dailyVariableSpendRupiah: Long
) {
    init {
        require(dayIndex >= 0) { "dayIndex must be non-negative" }
        require(dailyVariableSpendRupiah >= 0L) { "dailyVariableSpendRupiah must be non-negative" }
    }
}

data class ForecastResult(
    val intercept: Double,
    val slopeDay: Double,
    val slopeWeekend: Double,
    val projectedSpendByPaydayRupiah: Long,
    val runOutDayIndex: Int?,
    val rSquared: Double
)

class SpendingForecaster {

    fun fitAndProject(
        history: List<DailySpendPoint>,
        totalCycleDays: Int,
        startingVariableBudgetRupiah: Long,
        weekendDayIndices: Set<Int> = emptySet()
    ): ForecastResult {
        require(history.isNotEmpty()) { "history must not be empty" }
        require(totalCycleDays >= 1) { "totalCycleDays must be at least 1" }
        require(startingVariableBudgetRupiah >= 0L) { "startingVariableBudgetRupiah must be non-negative" }

        val sorted = history.sortedBy { it.dayIndex }
        val cumulative = LongArray(sorted.size)
        var running = 0L
        for (i in sorted.indices) {
            running += sorted[i].dailyVariableSpendRupiah
            cumulative[i] = running
        }

        val beta = fitOls(sorted, cumulative)
        val intercept = beta[0]
        val slopeDay = beta[1]
        val slopeWeekend = beta[2]

        val rSquared = computeRSquared(sorted, cumulative, beta)

        var runOutDay: Int? = null
        var projectedByPayday = 0L
        for (day in 0 until totalCycleDays) {
            val isWeekend = day in weekendDayIndices
            val predicted = predictCumulative(beta, day, isWeekend).roundToLong().coerceAtLeast(0L)
            if (runOutDay == null && predicted > startingVariableBudgetRupiah) {
                runOutDay = day
            }
            if (day == totalCycleDays - 1) {
                projectedByPayday = predicted
            }
        }

        return ForecastResult(
            intercept = intercept,
            slopeDay = slopeDay,
            slopeWeekend = slopeWeekend,
            projectedSpendByPaydayRupiah = projectedByPayday,
            runOutDayIndex = runOutDay,
            rSquared = rSquared
        )
    }

    fun timeSplitMae(
        history: List<DailySpendPoint>,
        trainFraction: Double = 0.8
    ): Double {
        require(history.size >= 2) { "Need at least 2 points for time split" }
        require(trainFraction > 0.0 && trainFraction < 1.0) { "trainFraction must be in (0, 1)" }

        val sorted = history.sortedBy { it.dayIndex }
        val splitIndex = (sorted.size * trainFraction).toInt().coerceIn(1, sorted.size - 1)

        val cumulative = LongArray(sorted.size)
        var running = 0L
        for (i in sorted.indices) {
            running += sorted[i].dailyVariableSpendRupiah
            cumulative[i] = running
        }

        val trainPoints = sorted.subList(0, splitIndex)
        val trainTargets = cumulative.sliceArray(0 until splitIndex)
        val beta = fitOls(trainPoints, trainTargets)

        var errorSum = 0.0
        val testCount = sorted.size - splitIndex
        for (i in splitIndex until sorted.size) {
            val predicted = predictCumulative(beta, sorted[i].dayIndex, sorted[i].isWeekend)
            errorSum += abs(predicted - cumulative[i].toDouble())
        }
        return errorSum / testCount
    }

    private fun predictCumulative(beta: DoubleArray, dayIndex: Int, isWeekend: Boolean): Double {
        val weekendVal = if (isWeekend) 1.0 else 0.0
        return beta[0] + beta[1] * dayIndex.toDouble() + beta[2] * weekendVal
    }

    private fun fitOls(points: List<DailySpendPoint>, targets: LongArray): DoubleArray {
        val xtx = Array(3) { DoubleArray(3) }
        val xty = DoubleArray(3)

        for (i in points.indices) {
            val x0 = 1.0
            val x1 = points[i].dayIndex.toDouble()
            val x2 = if (points[i].isWeekend) 1.0 else 0.0
            val row = doubleArrayOf(x0, x1, x2)
            val y = targets[i].toDouble()

            for (r in 0..2) {
                xty[r] += row[r] * y
                for (c in 0..2) {
                    xtx[r][c] += row[r] * row[c]
                }
            }
        }

        for (d in 0..2) {
            xtx[d][d] += 1e-6
        }

        return solveLinearSystem(xtx, xty)
    }

    private fun solveLinearSystem(a: Array<DoubleArray>, b: DoubleArray): DoubleArray {
        val n = b.size
        val aug = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) a[r][c] else b[r] } }

        for (col in 0 until n) {
            var pivotRow = col
            for (r in col + 1 until n) {
                if (abs(aug[r][col]) > abs(aug[pivotRow][col])) {
                    pivotRow = r
                }
            }
            val tmp = aug[col]
            aug[col] = aug[pivotRow]
            aug[pivotRow] = tmp

            val pivot = aug[col][col]
            if (abs(pivot) < 1e-12) continue

            for (c in col..n) {
                aug[col][c] /= pivot
            }
            for (r in 0 until n) {
                if (r == col) continue
                val factor = aug[r][col]
                for (c in col..n) {
                    aug[r][c] -= factor * aug[col][c]
                }
            }
        }

        return DoubleArray(n) { r -> aug[r][n] }
    }

    private fun computeRSquared(
        points: List<DailySpendPoint>,
        targets: LongArray,
        beta: DoubleArray
    ): Double {
        if (points.size < 2) return 1.0
        val mean = targets.average()
        var ssTot = 0.0
        var ssRes = 0.0
        for (i in points.indices) {
            val y = targets[i].toDouble()
            val yHat = predictCumulative(beta, points[i].dayIndex, points[i].isWeekend)
            ssTot += (y - mean) * (y - mean)
            ssRes += (y - yHat) * (y - yHat)
        }
        if (ssTot < 1e-9) return 1.0
        return (1.0 - ssRes / ssTot).coerceIn(0.0, 1.0)
    }
}
