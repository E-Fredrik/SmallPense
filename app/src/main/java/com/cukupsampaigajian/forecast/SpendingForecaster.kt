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
    val slopePrevDaySpend: Double,
    val projectedSpendByPaydayRupiah: Long,
    val runOutDayIndex: Int?,
    val rSquared: Double,
    val lowConfidence: Boolean = false,
    val regressionWeight: Double = 1.0
)

class SpendingForecaster(
    private val ridgeAlpha: Double = 1.0
) {

    fun fitAndProject(
        history: List<DailySpendPoint>,
        totalCycleDays: Int,
        startingVariableBudgetRupiah: Long,
        weekendDayIndices: Set<Int> = emptySet(),
        userDailyEstimateRupiah: Long? = null
    ): ForecastResult {
        require(totalCycleDays >= 1) { "totalCycleDays must be at least 1" }
        require(startingVariableBudgetRupiah >= 0L) { "startingVariableBudgetRupiah must be non-negative" }
        if (userDailyEstimateRupiah != null) {
            require(userDailyEstimateRupiah >= 0L) { "userDailyEstimateRupiah must be non-negative" }
        }

        val n = history.distinctBy { it.dayIndex }.size
        val lowConfidence = n < 7
        val w = when {
            userDailyEstimateRupiah == null -> 1.0
            n < 5 -> 0.0
            n < 7 -> (n / 7.0).coerceIn(0.0, 1.0)
            else -> 1.0
        }

        if (history.isEmpty()) {
            val estimate = userDailyEstimateRupiah ?: 0L
            var cumulative = 0L
            var runOutDay: Int? = null
            for (day in 0 until totalCycleDays) {
                cumulative += estimate
                if (runOutDay == null && cumulative > startingVariableBudgetRupiah) {
                    runOutDay = day
                }
            }
            return ForecastResult(
                intercept = estimate.toDouble(),
                slopeDay = 0.0,
                slopeWeekend = 0.0,
                slopePrevDaySpend = 0.0,
                projectedSpendByPaydayRupiah = cumulative,
                runOutDayIndex = runOutDay,
                rSquared = 1.0,
                lowConfidence = true,
                regressionWeight = 0.0
            )
        }

        val sorted = imputeGaps(history.sortedBy { it.dayIndex }, weekendDayIndices)
        val beta = fitRidge(sorted)
        val rSquared = computeRSquared(sorted, beta)

        var cumulativeProjected = 0L
        var runOutDay: Int? = null
        var prevDaySpend = 0.0

        val historyByDay = sorted.associateBy { it.dayIndex }

        for (day in 0 until totalCycleDays) {
            val actual = historyByDay[day]
            val dailySpend = if (actual != null) {
                actual.dailyVariableSpendRupiah
            } else {
                val isWeekend = day in weekendDayIndices
                val regDaily = predictDaily(beta, day, isWeekend, prevDaySpend).coerceAtLeast(0.0)
                val blended = if (userDailyEstimateRupiah == null) {
                    regDaily
                } else {
                    w * regDaily + (1.0 - w) * userDailyEstimateRupiah.toDouble()
                }
                blended.roundToLong().coerceAtLeast(0L)
            }
            cumulativeProjected += dailySpend
            prevDaySpend = dailySpend.toDouble()
            if (runOutDay == null && cumulativeProjected > startingVariableBudgetRupiah) {
                runOutDay = day
            }
        }

        return ForecastResult(
            intercept = beta[0],
            slopeDay = beta[1],
            slopeWeekend = beta[2],
            slopePrevDaySpend = beta[3],
            projectedSpendByPaydayRupiah = cumulativeProjected,
            runOutDayIndex = runOutDay,
            rSquared = rSquared,
            lowConfidence = lowConfidence,
            regressionWeight = w
        )
    }

    private fun imputeGaps(
        sorted: List<DailySpendPoint>,
        weekendDayIndices: Set<Int>
    ): List<DailySpendPoint> {
        if (sorted.size <= 1) return sorted
        val byDay = sorted.associateBy { it.dayIndex }
        val minDay = sorted.first().dayIndex
        val maxDay = sorted.last().dayIndex
        val result = mutableListOf<DailySpendPoint>()
        for (day in minDay..maxDay) {
            val existing = byDay[day]
            if (existing != null) {
                result.add(existing)
            } else {
                val trailing = result.takeLast(3)
                val avg = if (trailing.isEmpty()) 0L else trailing.map { it.dailyVariableSpendRupiah }.average().roundToLong()
                result.add(DailySpendPoint(dayIndex = day, isWeekend = day in weekendDayIndices, dailyVariableSpendRupiah = avg))
            }
        }
        return result
    }

    fun timeSplitMae(
        history: List<DailySpendPoint>,
        trainFraction: Double = 0.8
    ): Double {
        require(history.size >= 2) { "Need at least 2 points for time split" }
        require(trainFraction > 0.0 && trainFraction < 1.0) { "trainFraction must be in (0, 1)" }

        val sorted = history.sortedBy { it.dayIndex }
        val splitIndex = (sorted.size * trainFraction).toInt().coerceIn(1, sorted.size - 1)

        val trainPoints = sorted.subList(0, splitIndex)
        val beta = fitRidge(trainPoints)

        var errorSum = 0.0
        val testCount = sorted.size - splitIndex
        var prevSpend = sorted[splitIndex - 1].dailyVariableSpendRupiah.toDouble()
        for (i in splitIndex until sorted.size) {
            val predicted = predictDaily(beta, sorted[i].dayIndex, sorted[i].isWeekend, prevSpend)
                .coerceAtLeast(0.0)
            errorSum += abs(predicted - sorted[i].dailyVariableSpendRupiah.toDouble())
            prevSpend = sorted[i].dailyVariableSpendRupiah.toDouble()
        }
        return errorSum / testCount
    }

    private fun predictDaily(
        beta: DoubleArray,
        dayIndex: Int,
        isWeekend: Boolean,
        prevDaySpend: Double
    ): Double {
        val weekendVal = if (isWeekend) 1.0 else 0.0
        return beta[0] +
            beta[1] * dayIndex.toDouble() +
            beta[2] * weekendVal +
            beta[3] * prevDaySpend
    }

    private fun fitRidge(points: List<DailySpendPoint>): DoubleArray {
        val xtx = Array(4) { DoubleArray(4) }
        val xty = DoubleArray(4)

        for (i in points.indices) {
            val prevSpend = if (i > 0) points[i - 1].dailyVariableSpendRupiah.toDouble() else 0.0
            val row = doubleArrayOf(
                1.0,
                points[i].dayIndex.toDouble(),
                if (points[i].isWeekend) 1.0 else 0.0,
                prevSpend
            )
            val y = points[i].dailyVariableSpendRupiah.toDouble()

            for (r in 0..3) {
                xty[r] += row[r] * y
                for (c in 0..3) {
                    xtx[r][c] += row[r] * row[c]
                }
            }
        }

        for (d in 1..3) {
            xtx[d][d] += ridgeAlpha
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

    private fun computeRSquared(points: List<DailySpendPoint>, beta: DoubleArray): Double {
        if (points.size < 2) return 1.0
        val mean = points.map { it.dailyVariableSpendRupiah.toDouble() }.average()
        var ssTot = 0.0
        var ssRes = 0.0
        for (i in points.indices) {
            val prevSpend = if (i > 0) points[i - 1].dailyVariableSpendRupiah.toDouble() else 0.0
            val y = points[i].dailyVariableSpendRupiah.toDouble()
            val yHat = predictDaily(beta, points[i].dayIndex, points[i].isWeekend, prevSpend)
            ssTot += (y - mean) * (y - mean)
            ssRes += (y - yHat) * (y - yHat)
        }
        if (ssTot < 1e-9) return 1.0
        return (1.0 - ssRes / ssTot).coerceIn(0.0, 1.0)
    }
}
